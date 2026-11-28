package com.nitpicky.swiftstride.client;

import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Vector3f;

/**
 * Lock-on. Press the key to lock the nearest enemy in front of the camera; press again to let go.
 * While locked, the camera keeps the target in view, the character faces it when standing still,
 * and sword swings home in on it. A marker spins over the target.
 */
public final class LockOn {
    private LockOn() {}

    private static final double ACQUIRE_RANGE = 20.0;
    private static final double KEEP_RANGE = 28.0;
    private static final float ACQUIRE_CONE_DEGREES = 75F;
    private static final int LOST_SIGHT_TICKS = 40;

    private static LivingEntity target;
    private static int noSightTicks;
    private static double fov = 70.0;

    public static void register(IEventBus bus) {
        bus.addListener(ClientTickEvent.Post.class, e -> tick());
        bus.addListener(EventPriority.LOWEST, ViewportEvent.ComputeFov.class, e -> {
            if (e.usedConfiguredFov()) fov = e.getFOV();
        });
        bus.addListener(RenderGuiEvent.Post.class, LockOn::onRenderGui);
        bus.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> target = null);
    }

    /** The locked target, or null. */
    public static LivingEntity target() {
        return target;
    }

    /** Yaw (degrees) from the player to the target, or NaN when nothing is locked. */
    public static float yawToTarget(Entity from, float partialTick) {
        if (target == null) return Float.NaN;
        Vec3 a = from.getPosition(partialTick), b = target.getPosition(partialTick);
        double dx = b.x - a.x, dz = b.z - a.z;
        if (dx * dx + dz * dz < 1.0E-4) return Float.NaN;
        return (float) (Mth.atan2(-dx, dz) * (180.0 / Math.PI));
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        while (SwiftStrideClient.LOCK_ON.consumeClick()) {
            if (player == null || mc.screen != null) continue;
            if (target != null) {
                release();
            } else if (ActionCamera.isDecoupled()) {
                target = findTarget(mc, player);
                noSightTicks = 0;
                if (target == null) player.displayClientMessage(Component.translatable("message.swiftstride.lock_none"), true);
            }
        }
        if (target == null) return;
        if (player == null || !ActionCamera.isDecoupled() || !target.isAlive() || target.isRemoved()
                || target.level() != player.level() || target.distanceToSqr(player) > KEEP_RANGE * KEEP_RANGE) {
            release();
            return;
        }
        noSightTicks = player.hasLineOfSight(target) ? 0 : noSightTicks + 1;
        if (noSightTicks > LOST_SIGHT_TICKS) release();
    }

    private static void release() {
        target = null;
        noSightTicks = 0;
    }

    private static LivingEntity findTarget(Minecraft mc, LocalPlayer player) {
        if (mc.level == null) return null;
        float camYaw = ActionCamera.cameraYaw();
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity living) || e == player || !living.isAlive() || living.isInvisible()) continue;
            if (e instanceof ArmorStand || player.isAlliedTo(e)) continue;
            if (!(e instanceof Mob)) continue; // mobs only, not other players
            double dist = e.distanceTo(player);
            if (dist > ACQUIRE_RANGE) continue;
            double dx = e.getX() - player.getX(), dz = e.getZ() - player.getZ();
            float yaw = (float) (Mth.atan2(-dx, dz) * (180.0 / Math.PI));
            float off = Math.abs(Mth.wrapDegrees(yaw - camYaw));
            if (off > ACQUIRE_CONE_DEGREES && dist > 3.0) continue;
            if (!player.hasLineOfSight(e)) continue;
            // prefer what's near the middle of the screen, then what's close; hostiles first
            double score = off + dist * 3.0 + (e instanceof Enemy ? 0.0 : 60.0);
            if (score < bestScore) {
                bestScore = score;
                best = living;
            }
        }
        return best;
    }

    private static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (target == null || mc.options.hideGui || mc.player == null) return;
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        Camera cam = mc.gameRenderer.getMainCamera();
        Vec3 p = target.getPosition(pt).add(0, target.getBbHeight() * 0.6, 0);
        Vec3 v = p.subtract(cam.getPosition());
        Vector3f look = cam.getLookVector(), up = cam.getUpVector(), left = cam.getLeftVector();
        double z = v.x * look.x() + v.y * look.y() + v.z * look.z();
        if (z < 0.1) return;
        double x = -(v.x * left.x() + v.y * left.y() + v.z * left.z());
        double y = v.x * up.x() + v.y * up.y() + v.z * up.z();
        GuiGraphics g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        double f = (h / 2.0) / Math.tan(Math.toRadians(fov) / 2.0);
        float sx = (float) (w / 2.0 + x / z * f), sy = (float) (h / 2.0 - y / z * f);

        float time = (mc.level.getGameTime() + pt);
        float size = 7F + 1.2F * Mth.sin(time * 0.35F);
        g.pose().pushPose();
        g.pose().translate(sx, sy, 0F);
        g.pose().mulPose(Axis.ZP.rotationDegrees(45F + time * 4F));
        int s = Math.round(size), t = 2;
        int col = 0xE0FF5A43, shade = 0x80000000;
        // drop shadow, then the red diamond outline
        frame(g, s + 1, t + 1, shade);
        frame(g, s, t, col);
        g.pose().popPose();
    }

    private static void frame(GuiGraphics g, int s, int t, int col) {
        g.fill(-s, -s, s, -s + t, col);
        g.fill(-s, s - t, s, s, col);
        g.fill(-s, -s + t, -s + t, s - t, col);
        g.fill(s - t, -s + t, s, s - t, col);
    }
}
