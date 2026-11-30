package com.nitpicky.swiftstride.client;

import com.nitpicky.swiftstride.api.ActionController;
import com.nitpicky.swiftstride.api.SwiftStrideApi;
import com.nitpicky.swiftstride.api.TargetProvider;
import com.nitpicky.swiftstride.ClientConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent.ComputeFov;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Third-person orbit camera with camera-relative movement.
 *
 * <p>The mouse orbits the camera instead of turning the character. We keep our own camera yaw;
 * the player's real yaw is the direction the character faces, which turns toward the running
 * direction. How it works each frame:
 * <ol>
 *   <li>{@link RenderFrameEvent.Pre}: vanilla has just applied mouse movement to the player's yaw.
 *       The difference from the facing we last set is mouse input, so it goes into the camera yaw.
 *       Then the player's yaw is temporarily set to the camera yaw, so the block/entity pick
 *       (what you attack or mine) follows the centre of the screen.</li>
 *   <li>{@link ViewportEvent.ComputeCameraAngles}: fired inside camera setup, before the camera
 *       is pulled back, so setting the yaw here places the camera behind the camera yaw. The
 *       player's yaw is then restored to its facing before entities are rendered.</li>
 * </ol>
 * Pitch is left to vanilla, so looking up and down works as usual.
 */
public final class ActionCamera {
    private ActionCamera() {}

    private static boolean active;
    /** True while the camera is decoupled from the character this frame (not riding, sleeping, gliding...). */
    private static boolean decoupled;
    private static boolean swapped;
    private static float cameraYaw;
    private static float facing;
    private static float targetFacing;
    private static float lastSetYaw;
    private static float realPitch;
    private static long lastMouseNanos;
    /** Seconds without mouse input before the camera starts swinging behind you. */
    private static final float AUTO_FOLLOW_DELAY = 0.6F;
    /** Seconds for the auto-follow to fade fully in once it starts. */
    private static final float AUTO_FOLLOW_RAMP = 0.8F;
    /** Time constant (seconds) for easing the auto-follow swing speed. */
    private static final float AUTO_FOLLOW_SMOOTHING = 0.35F;
    private static float followRate;
    /** Time constant (seconds) for the camera swinging to keep a locked target in view. */
    private static final float LOCK_SMOOTHING = 0.15F;

    /** Smoothed camera distance (world units) and when it was last updated. */
    private static float smoothedDistance = -1F;
    private static long lastZoomNanos;
    /** Probe radius at the camera end, wider than vanilla's 0.1 so we start easing in early. */
    private static final double ZOOM_PROBE = 0.3;
    private static final float ZOOM_IN_SPEED = 14F;
    private static final float ZOOM_OUT_SPEED = 3.5F;
    private static long lastFrameNanos;
    private static LocalPlayer trackedPlayer;
    private static CameraType previousCameraType = CameraType.FIRST_PERSON;
    private static boolean pendingDefaultEnable;

    // ---- aiming from the crosshair
    /** How far the crosshair ray looks for something to aim at. */
    private static final double AIM_RANGE = 96.0;
    private static final float RAD_TO_DEG = (float) (180.0 / Math.PI);
    /** Camera position relative to the player's eyes, from the last frame (the pick runs before this frame's camera). */
    private static Vec3 cameraOffset;
    private static Vec3 aimOrigin = Vec3.ZERO, aimDir = new Vec3(0, 0, 1), aimPoint = Vec3.ZERO;
    private static float aimYaw, aimPitch;
    private static boolean aimValid;
    /** The block under the crosshair, seen from the camera (may be out of reach or hidden from the eyes). */
    private static BlockHitResult crosshairBlock;
    private static float swapYaw;
    private static boolean tickSwapped;
    private static float tickSavedPitch;

    // ---- building zoom
    private static float zoomK;
    private static long lastBuildNanos;

    public static void register(IEventBus bus) {
        bus.addListener(ActionCamera::onRenderFramePre);
        bus.addListener(ActionCamera::onRenderFramePost);
        bus.addListener(ActionCamera::onCameraAngles);
        bus.addListener(ActionCamera::onCameraDistance);
        bus.addListener(ActionCamera::onClientTick);
        bus.addListener(ActionCamera::onLogin);
        bus.addListener(ActionCamera::onLogout);
        bus.addListener(ActionCamera::onRenderGui);
        bus.addListener(ActionCamera::onFov);
        bus.addListener(ActionCamera::onClientTickPre);
        bus.addListener(ActionCamera::onClientTickPost);
    }

    /** Camera is on and the character is steered relative to it this frame. */
    private static float lockYaw(LocalPlayer player, float partialTick) {
        TargetProvider tp = SwiftStrideApi.targetProvider();
        return tp == null ? Float.NaN : tp.yawToTarget(player, partialTick);
    }

    private static boolean controllerHandlesAttack(LocalPlayer player) {
        for (ActionController c : SwiftStrideApi.controllers()) if (c.handlesAttack(player)) return true;
        return false;
    }

    public static boolean isDecoupled() {
        return active && decoupled;
    }

    public static float cameraYaw() {
        return cameraYaw;
    }

    /** Sets the direction the character should turn toward. */
    public static void setTargetFacing(float yaw) {
        targetFacing = nearestEquivalent(facing, yaw);
    }

    /** Turns the character instantly (used for dodges and interacting). */
    public static void snapFacing(float yaw) {
        facing = nearestEquivalent(facing, yaw);
        targetFacing = facing;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && isDecoupled() && !swapped) applyFacing(player);
    }

    public static void toggle() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;
        if (!active) {
            enable(mc, player);
        } else {
            active = false;
            restoreIfSwapped(player);
            // First person should look where the camera was looking.
            player.setYRot(cameraYaw);
            player.yRotO = cameraYaw;
            CameraType back = previousCameraType == CameraType.THIRD_PERSON_BACK ? CameraType.FIRST_PERSON : previousCameraType;
            mc.options.setCameraType(back);
        }
    }

    private static void enable(Minecraft mc, LocalPlayer player) {
        previousCameraType = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        resetTo(player);
        active = true;
    }

    private static void resetTo(LocalPlayer player) {
        trackedPlayer = player;
        cameraYaw = player.getYRot();
        facing = cameraYaw;
        targetFacing = cameraYaw;
        lastSetYaw = cameraYaw;
        lastFrameNanos = 0;
        swapped = false;
        followRate = 0F;
        smoothedDistance = -1F;
        lastZoomNanos = 0;
    }

    private static boolean canDecouple(LocalPlayer player) {
        return player.isAlive() && !player.isPassenger() && !player.isSleeping() && !player.isFallFlying();
    }

    private static void onRenderFramePre(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        decoupled = false;
        if (player == null || !active) return;

        // F5 or another mod changed the camera: step out of the action camera.
        if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
            active = false;
            return;
        }
        if (player != trackedPlayer) resetTo(player); // respawn or dimension change

        if (!canDecouple(player)) {
            resetTo(player);
            return;
        }
        decoupled = true;

        // Anything that moved the player's yaw since we last set it is mouse input.
        float mouseDelta = player.getYRot() - lastSetYaw;
        cameraYaw += mouseDelta;

        long nanos = System.nanoTime();
        float dt = lastFrameNanos == 0 ? 0F : Math.min((nanos - lastFrameNanos) / 1.0E9F, 0.1F);
        lastFrameNanos = nanos;
        if (mc.isPaused()) dt = 0F;
        if (Math.abs(mouseDelta) > 0.01F) lastMouseNanos = nanos;

        // Swing in behind the character while it runs across the screen, as long as the
        // mouse is left alone. Strongest when running sideways, zero when running at or away
        // from the camera, so running toward the camera doesn't flip it around.
        // The swing speed itself is eased (it ramps in after the mouse goes idle and glides
        // between speeds) so the camera never jerks into or out of a follow.
        double follow = ClientConfig.CAMERA_AUTO_FOLLOW_ENABLED.get() ? ClientConfig.CAMERA_AUTO_FOLLOW.get() : 0.0;
        boolean moving = player.getDeltaMovement().horizontalDistanceSqr() > 0.01;
        float idle = (nanos - lastMouseNanos) / 1.0E9F - AUTO_FOLLOW_DELAY;
        float desiredRate = 0F;
        if (follow > 0 && moving && idle > 0F) {
            float diff = Mth.wrapDegrees(facing - cameraYaw);
            float side = Mth.sin(diff * (float) (Math.PI / 180.0)); // signed, 0 at 0 and 180 degrees
            float rampIn = Mth.clamp(idle / AUTO_FOLLOW_RAMP, 0F, 1F);
            rampIn = rampIn * rampIn * (3F - 2F * rampIn); // smoothstep
            desiredRate = (float) follow * side * rampIn;
        }
        if (Math.abs(mouseDelta) > 0.01F) followRate = 0F;
        float lockYaw = lockYaw(player, event.getPartialTick().getGameTimeDeltaPartialTick(true));
        if (!Float.isNaN(lockYaw)) {
            // Locked on: the camera swings to keep the target ahead; the mouse doesn't turn it.
            cameraYaw -= mouseDelta;
            followRate = 0F;
            cameraYaw += Mth.wrapDegrees(lockYaw - cameraYaw) * (1F - (float) Math.exp(-dt / LOCK_SMOOTHING));
        } else {
            followRate += (desiredRate - followRate) * (1F - (float) Math.exp(-dt / AUTO_FOLLOW_SMOOTHING));
            cameraYaw += followRate * dt;
        }

        if (ClientConfig.FACE_CAMERA_ON_INTERACT.get() && mc.screen == null
                && ((mc.options.keyAttack.isDown() && !controllerHandlesAttack(mc.player))
                    || mc.options.keyUse.isDown())) {
            facing = nearestEquivalent(facing, aimFix() && aimValid ? aimYaw : cameraYaw);
            targetFacing = facing;
        } else {
            float maxStep = (float) (ClientConfig.TURN_SPEED.get() * dt);
            float diff = Mth.wrapDegrees(targetFacing - facing);
            facing += Mth.clamp(diff, -maxStep, maxStep);
        }

        updateZoom(mc, player, dt, nanos);

        // Aim the pick ray at what the crosshair shows until the camera is set up: from the eyes
        // to the point the camera's centre ray hits, so blocks, entities and items line up with it.
        realPitch = player.getXRot();
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        computeAim(player, pt);
        float pickYaw = cameraYaw, pickPitch = cameraPitch();
        if (aimFix() && aimValid) {
            pickYaw = aimYaw;
            pickPitch = aimPitch;
        }
        swapYaw = pickYaw;
        player.setYRot(pickYaw);
        player.yRotO = pickYaw;
        player.setXRot(pickPitch);
        player.xRotO = pickPitch;
        swapped = true;
    }

    private static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !isDecoupled() || event.getCamera().getEntity() != player) return;
        if (swapped && Float.isNaN(lockYaw(player, 1F))) {
            // Mouse movement that arrived after the frame started still belongs to the camera.
            cameraYaw += player.getYRot() - swapYaw;
        }
        event.setYaw(cameraYaw);
        event.setPitch(cameraPitch());
        restoreIfSwapped(player);
    }

    private static void onRenderFramePost(RenderFrameEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) restoreIfSwapped(player);
    }

    private static void restoreIfSwapped(LocalPlayer player) {
        if (!swapped) return;
        swapped = false;
        player.setXRot(realPitch);
        player.xRotO = realPitch;
        applyFacing(player);
    }

    private static void applyFacing(LocalPlayer player) {
        player.setYRot(facing);
        player.yRotO = facing;
        player.yBodyRot = facing;
        player.yBodyRotO = facing;
        player.yHeadRot = facing;
        player.yHeadRotO = facing;
        lastSetYaw = facing;
    }

    /**
     * Eases the camera in and out when walls get between it and the character. We probe a bit
     * wider than vanilla's own collision check, so the camera usually starts gliding in before
     * vanilla would have to snap it, and glides back out slowly once the way is clear.
     */
    private static void onCameraDistance(CalculateDetachedCameraDistanceEvent event) {
        if (!active || event.isCameraFlipped()) return;
        float scale = Math.max(0.05F, event.getEntityScalingFactor());
        float desired = Mth.lerp(zoomK, ClientConfig.CAMERA_DISTANCE.get().floatValue(), ClientConfig.BUILD_ZOOM_DISTANCE.get().floatValue()) * scale;

        Camera camera = event.getCamera();
        float target = clipDistance(camera, desired);

        long nanos = System.nanoTime();
        float dt = lastZoomNanos == 0 ? 0F : Math.min((nanos - lastZoomNanos) / 1.0E9F, 0.1F);
        lastZoomNanos = nanos;
        if (smoothedDistance < 0F || dt == 0F) {
            smoothedDistance = target;
        } else {
            float speed = target < smoothedDistance ? ZOOM_IN_SPEED : ZOOM_OUT_SPEED;
            smoothedDistance += (target - smoothedDistance) * (1F - (float) Math.exp(-speed * dt));
        }
        // Vanilla still clamps to its own (thinner) collision check after this, so the camera
        // can never end up inside a wall even while easing.
        event.setDistance(smoothedDistance / scale);
    }

    private static float clipDistance(Camera camera, float maxDistance) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return maxDistance;
        Vec3 origin = camera.getPosition();
        Vector3f fwd = camera.getLookVector();
        Vec3 back = new Vec3(-fwd.x(), -fwd.y(), -fwd.z());
        float best = maxDistance;
        for (int i = 0; i < 8; i++) {
            double ox = ((i & 1) * 2 - 1) * ZOOM_PROBE;
            double oy = ((i >> 1 & 1) * 2 - 1) * ZOOM_PROBE;
            double oz = ((i >> 2 & 1) * 2 - 1) * ZOOM_PROBE;
            // A cone: thin at the head (so hugging a wall doesn't start the probe inside it),
            // wider at the camera end (so walls are seen a little before vanilla would snap).
            Vec3 from = origin.add(ox * 0.33, oy * 0.33, oz * 0.33);
            Vec3 to = origin.add(back.scale(maxDistance)).add(ox, oy, oz);
            HitResult hit = mc.level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, camera.getEntity()));
            if (hit.getType() != HitResult.Type.MISS) {
                float d = (float) Math.sqrt(hit.getLocation().distanceToSqr(origin));
                if (d < best) best = d;
            }
        }
        return Math.max(0.3F, best - 0.15F);
    }

    /** Called by the key binding and the config: turns the auto-follow on or off and saves it. */
    public static void toggleAutoFollow() {
        boolean enabled = !ClientConfig.CAMERA_AUTO_FOLLOW_ENABLED.get();
        ClientConfig.CAMERA_AUTO_FOLLOW_ENABLED.set(enabled);
        ClientConfig.CAMERA_AUTO_FOLLOW_ENABLED.save();
        followRate = 0F;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            player.displayClientMessage(Component.translatable(enabled
                    ? "message.swiftstride.auto_follow_on" : "message.swiftstride.auto_follow_off"), true);
        }
    }

    /** Distance from the camera to the middle of the character, for the fade when it gets close. */
    public static double cameraDistanceTo(LocalPlayer player) {
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        return camera.getPosition().distanceTo(player.getBoundingBox().getCenter());
    }

    public static boolean isActive() {
        return active;
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (SwiftStrideClient.TOGGLE_CAMERA.consumeClick()) {
            toggle();
        }
        while (SwiftStrideClient.TOGGLE_AUTO_FOLLOW.consumeClick()) {
            toggleAutoFollow();
        }
        if (pendingDefaultEnable && mc.player != null) {
            pendingDefaultEnable = false;
            if (!active) enable(mc, mc.player);
        }
    }

    private static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        pendingDefaultEnable = ClientConfig.CAMERA_ON_BY_DEFAULT.get();
    }

    private static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (active) {
            active = false;
            Minecraft.getInstance().options.setCameraType(
                    previousCameraType == CameraType.THIRD_PERSON_BACK ? CameraType.FIRST_PERSON : previousCameraType);
        }
        trackedPlayer = null;
        swapped = false;
    }

    /** Small aim dot: vanilla hides the crosshair outside first person. */
    private static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!isDecoupled() || !ClientConfig.SHOW_CROSSHAIR.get() || mc.options.hideGui || mc.screen != null) return;
        int cx = event.getGuiGraphics().guiWidth() / 2;
        int cy = event.getGuiGraphics().guiHeight() / 2;
        event.getGuiGraphics().fill(cx - 1, cy - 1, cx + 1, cy + 1, 0xC0FFFFFF);
    }

    // ------------------------------------------------------------------ aiming

    private static boolean aimFix() {
        return ClientConfig.AIM_FROM_CROSSHAIR.get();
    }

    /**
     * Casts the camera's centre ray (from where the camera was last frame, relative to the eyes)
     * and works out the yaw and pitch from the eyes to whatever it hits.
     */
    private static void computeAim(LocalPlayer player, float pt) {
        Minecraft mc = Minecraft.getInstance();
        aimValid = false;
        crosshairBlock = null;
        if (mc.level == null) return;
        Vec3 eye = player.getEyePosition(pt);
        Vec3 origin = cameraOffset == null ? eye : eye.add(cameraOffset);
        Vec3 dir = Vec3.directionFromRotation(cameraPitch(), cameraYaw);
        Vec3 end = origin.add(dir.scale(AIM_RANGE));
        BlockHitResult block = mc.level.clip(new ClipContext(origin, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        Vec3 hit = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        EntityHitResult entity = ProjectileUtil.getEntityHitResult(player, origin, hit,
                new AABB(origin, hit).inflate(1.0), e -> e != player && !e.isSpectator() && e.isPickable(),
                origin.distanceToSqr(hit));
        if (entity != null) hit = entity.getLocation();
        else if (block.getType() == HitResult.Type.BLOCK) crosshairBlock = block;
        aimOrigin = origin;
        aimDir = dir;
        aimPoint = hit;
        Vec3 to = hit.subtract(eye);
        // Something right at (or behind) the eyes: aim straight down the camera ray instead.
        if (to.dot(dir) < 0.5) to = dir;
        double horiz = Math.sqrt(to.x * to.x + to.z * to.z);
        aimYaw = nearestEquivalent(cameraYaw, (float) (Mth.atan2(-to.x, to.z) * RAD_TO_DEG));
        aimPitch = Mth.clamp((float) (-Mth.atan2(to.y, horiz) * RAD_TO_DEG), -90F, 90F);
        aimValid = true;
    }

    private static boolean pickSwapped;
    private static float pickSavedYaw, pickSavedYawO, pickSavedPitch, pickSavedPitchO;

    /** Before any pick: look from the eyes at the crosshair point, whatever the rotation is right now. */
    public static void beforePick(float pt) {
        LocalPlayer player = Minecraft.getInstance().player;
        pickSwapped = false;
        if (player == null || !isDecoupled() || !aimFix()) return;
        computeAim(player, pt);
        if (!aimValid) return;
        pickSavedYaw = player.getYRot();
        pickSavedYawO = player.yRotO;
        pickSavedPitch = player.getXRot();
        pickSavedPitchO = player.xRotO;
        player.setYRot(aimYaw);
        player.yRotO = aimYaw;
        player.setXRot(aimPitch);
        player.xRotO = aimPitch;
        pickSwapped = true;
    }

    public static void afterPick() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!pickSwapped || player == null) return;
        pickSwapped = false;
        player.setYRot(pickSavedYaw);
        player.yRotO = pickSavedYawO;
        player.setXRot(pickSavedPitch);
        player.xRotO = pickSavedPitchO;
    }

    /** Where the camera's centre ray starts and points, and what it hits; valid while decoupled. */
    public static Vec3 aimOrigin() { return aimOrigin; }
    public static Vec3 aimDir() { return aimDir; }
    public static Vec3 aimPoint() { return aimPoint; }
    public static BlockHitResult crosshairBlock() { return crosshairBlock; }

    /**
     * Item use, bow release and anything else the game does during a tick reads the player's real
     * rotation (and sends it to the server). While you attack or use something, that rotation is
     * the crosshair aim for the tick, then goes back to the character's facing.
     */
    private static void onClientTickPre(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        tickSwapped = false;
        if (player == null || !isDecoupled() || swapped || !aimFix() || !aimValid || mc.screen != null) return;
        boolean interacting = player.isUsingItem() || mc.options.keyUse.isDown()
                || (mc.options.keyAttack.isDown() && !controllerHandlesAttack(player));
        if (!interacting) return;
        tickSavedPitch = player.getXRot();
        facing = nearestEquivalent(facing, aimYaw);
        targetFacing = facing;
        player.setYRot(aimYaw);
        player.yRotO = aimYaw;
        player.setXRot(aimPitch);
        player.xRotO = aimPitch;
        tickSwapped = true;
    }

    private static void onClientTickPost(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!tickSwapped || player == null) return;
        tickSwapped = false;
        player.setXRot(tickSavedPitch);
        player.xRotO = tickSavedPitch;
        applyFacing(player);
    }

    // ------------------------------------------------------------------ shoulder and building zoom

    private static void updateZoom(Minecraft mc, LocalPlayer player, float dt, long nanos) {
        ClientConfig.BuildZoom mode = ClientConfig.BUILD_ZOOM.get();
        boolean holdingBlock = player.getMainHandItem().getItem() instanceof BlockItem;
        if (mc.screen == null && mc.hitResult instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK
                && (mc.options.keyAttack.isDown() || (holdingBlock && mc.options.keyUse.isDown()))) {
            lastBuildNanos = nanos;
        }
        boolean want = switch (mode) {
            case OFF -> false;
            case HOLDING_BLOCK -> holdingBlock;
            case AFTER_BUILDING -> lastBuildNanos != 0 && (nanos - lastBuildNanos) / 1.0E9 < ClientConfig.BUILD_ZOOM_HOLD.get();
        };
        float k = 1F - (float) Math.exp(-dt * ClientConfig.BUILD_ZOOM_SPEED.get());
        zoomK += ((want ? 1F : 0F) - zoomK) * k;
    }

    private static void onFov(ComputeFov event) {
        if (!isDecoupled() || zoomK < 1.0E-3) return;
        float scale = Mth.lerp(zoomK, 1F, ClientConfig.BUILD_ZOOM_FOV.get().floatValue());
        event.setFOV(event.getFOV() * scale);
    }

    /**
     * Called at the end of camera setup: slides the camera over the shoulder (and up), stopping
     * short of walls, and remembers where it ended up relative to the eyes for next frame's aim.
     * Returns the new position, or null to leave it.
     */
    public static Vec3 shoulderPosition(Camera camera, Entity entity, float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (!isDecoupled() || entity != mc.player || mc.level == null || mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
            cameraOffset = null;
            return null;
        }
        Vec3 pos = camera.getPosition();
        float side = Mth.lerp(zoomK, ClientConfig.SHOULDER_OFFSET.get().floatValue(), ClientConfig.BUILD_ZOOM_SHOULDER.get().floatValue());
        float up = ClientConfig.SHOULDER_HEIGHT.get().floatValue();
        Vector3f left = camera.getLeftVector();
        Vec3 shift = new Vec3(-left.x() * side, up, -left.z() * side);
        Vec3 target = pos.add(shift);
        double len = shift.length();
        if (len > 1.0E-3) {
            HitResult hit = mc.level.clip(new ClipContext(pos, target.add(shift.scale(0.25 / len)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
            if (hit.getType() != HitResult.Type.MISS) {
                double d = Math.max(0.0, pos.distanceTo(hit.getLocation()) - 0.25);
                target = pos.add(shift.scale(d / len));
            }
        }
        cameraOffset = target.subtract(((LocalPlayer) entity).getEyePosition(pt));
        return target;
    }

    /** Camera pitch: where you aim plus the elevation offset, so the camera sits above the character. */
    private static float cameraPitch() {
        return Mth.clamp(realPitch + ClientConfig.CAMERA_ELEVATION.get().floatValue(), -90F, 90F);
    }

    /** Returns the angle equal to {@code yaw} (mod 360) that is closest to {@code reference}. */
    private static float nearestEquivalent(float reference, float yaw) {
        return reference + Mth.wrapDegrees(yaw - reference);
    }
}
