package com.nitpicky.swiftstride.client;

import com.nitpicky.swiftstride.ClientConfig;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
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
    private static long lastFrameNanos;
    private static LocalPlayer trackedPlayer;
    private static CameraType previousCameraType = CameraType.FIRST_PERSON;
    private static boolean pendingDefaultEnable;

    public static void register(IEventBus bus) {
        bus.addListener(ActionCamera::onRenderFramePre);
        bus.addListener(ActionCamera::onRenderFramePost);
        bus.addListener(ActionCamera::onCameraAngles);
        bus.addListener(ActionCamera::onCameraDistance);
        bus.addListener(ActionCamera::onClientTick);
        bus.addListener(ActionCamera::onLogin);
        bus.addListener(ActionCamera::onLogout);
        bus.addListener(ActionCamera::onRenderGui);
    }

    /** Camera is on and the character is steered relative to it this frame. */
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
        double follow = ClientConfig.CAMERA_AUTO_FOLLOW.get();
        boolean moving = player.getDeltaMovement().horizontalDistanceSqr() > 0.01;
        if (follow > 0 && moving && (nanos - lastMouseNanos) / 1.0E9F > AUTO_FOLLOW_DELAY) {
            float diff = Mth.wrapDegrees(facing - cameraYaw);
            float side = Math.abs(Mth.sin(diff * (float) (Math.PI / 180.0)));
            cameraYaw += Math.signum(diff) * (float) (follow * dt) * side;
        }

        if (ClientConfig.FACE_CAMERA_ON_INTERACT.get() && mc.screen == null
                && (mc.options.keyAttack.isDown() || mc.options.keyUse.isDown())) {
            facing = nearestEquivalent(facing, cameraYaw);
            targetFacing = facing;
        } else {
            float maxStep = (float) (ClientConfig.TURN_SPEED.get() * dt);
            float diff = Mth.wrapDegrees(targetFacing - facing);
            facing += Mth.clamp(diff, -maxStep, maxStep);
        }

        // Aim the pick ray down the centre of the screen until the camera is set up.
        player.setYRot(cameraYaw);
        player.yRotO = cameraYaw;
        realPitch = player.getXRot();
        float camPitch = cameraPitch();
        player.setXRot(camPitch);
        player.xRotO = camPitch;
        swapped = true;
    }

    private static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !isDecoupled() || event.getCamera().getEntity() != player) return;
        if (swapped) {
            // Mouse movement that arrived after the frame started still belongs to the camera.
            cameraYaw += player.getYRot() - cameraYaw;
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

    private static void onCameraDistance(CalculateDetachedCameraDistanceEvent event) {
        if (active && !event.isCameraFlipped()) {
            event.setDistance(ClientConfig.CAMERA_DISTANCE.get().floatValue());
        }
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (SwiftStrideClient.TOGGLE_CAMERA.consumeClick()) {
            toggle();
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

    /** Camera pitch: where you aim plus the elevation offset, so the camera sits above the character. */
    private static float cameraPitch() {
        return Mth.clamp(realPitch + ClientConfig.CAMERA_ELEVATION.get().floatValue(), -90F, 90F);
    }

    /** Returns the angle equal to {@code yaw} (mod 360) that is closest to {@code reference}. */
    private static float nearestEquivalent(float reference, float yaw) {
        return reference + Mth.wrapDegrees(yaw - reference);
    }
}
