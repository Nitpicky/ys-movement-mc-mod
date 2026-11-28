package com.nitpicky.swiftstride.client;

import com.nitpicky.swiftstride.Config;
import com.nitpicky.swiftstride.combat.SwordCombo;
import com.nitpicky.swiftstride.network.ComboPayload;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Client side of the sword combo: turns the attack key into combo steps while a sword is held
 * in the action camera, drives the lunge (see {@link ClientMovement}) and keeps the per-player
 * animation clocks that {@link CartoonAnimator} reads.
 */
public final class SwordComboClient {
    private SwordComboClient() {}

    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);
    private static final double RAD_TO_DEG = 180.0 / Math.PI;
    /** Presses after this many ticks into a step are buffered for the next one. */
    private static final int BUFFER_FROM_TICK = 2;
    private static final int FINISHER_RECOVERY_TICKS = 6;

    private static int step;      // 0 = not attacking
    private static int ticks;
    private static boolean queued;
    private static double dirX, dirZ;
    private static int recovery;

    private record Anim(int step, long startTick) {}
    private static final Int2ObjectOpenHashMap<Anim> ANIMS = new Int2ObjectOpenHashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(InputEvent.InteractionKeyMappingTriggered.class, SwordComboClient::onInteract);
        bus.addListener(ClientTickEvent.Post.class, e -> tick());
        bus.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            cancel();
            ANIMS.clear();
        });
    }

    /** True when the attack key should play the combo instead of a vanilla swing. */
    public static boolean handlesAttack(Player player) {
        return player != null && Config.SWORD_COMBO_ENABLED.get() && ActionCamera.isDecoupled()
                && SwordCombo.isSword(player.getMainHandItem()) && !player.isSpectator()
                && !player.isPassenger() && !player.isFallFlying() && !player.isSwimming()
                && !player.getAbilities().flying;
    }

    public static boolean isAttacking() {
        return step > 0;
    }

    public static double dirX() {
        return dirX;
    }

    public static double dirZ() {
        return dirZ;
    }

    /** Forward speed for this tick of the swing: a quick burst that dies out by the hit. */
    public static double lungeSpeed() {
        if (step == 0) return 0.0;
        double k = Mth.clamp(ticks / 4.0, 0.0, 1.0);
        double ease = k * k * (3.0 - 2.0 * k);
        return SwordCombo.LUNGE[step - 1] * Config.SWORD_LUNGE_SCALE.get() * (1.0 - ease);
    }

    /** A dodge cancels the swing. */
    public static void cancel() {
        if (step > 0) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) ANIMS.remove(mc.player.getId());
        }
        step = 0;
        ticks = 0;
        queued = false;
    }

    private static void onInteract(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (!handlesAttack(player)) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        press(player);
    }

    private static void press(LocalPlayer player) {
        if (step == 0) {
            if (recovery == 0) start(player, 1);
        } else if (ticks >= BUFFER_FROM_TICK && step < SwordCombo.STEPS) {
            queued = true;
        }
    }

    private static void start(LocalPlayer player, int n) {
        double dx = ClientMovement.wishX(), dz = ClientMovement.wishZ();
        float lock = LockOn.yawToTarget(player, 1F);
        if (!Float.isNaN(lock)) { // locked on: every swing goes at the target
            dx = -Mth.sin(lock * DEG_TO_RAD);
            dz = Mth.cos(lock * DEG_TO_RAD);
        }
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-2) {
            float yaw = player.getYRot() * DEG_TO_RAD;
            dx = -Mth.sin(yaw);
            dz = Mth.cos(yaw);
        } else {
            dx /= len;
            dz /= len;
        }
        step = n;
        ticks = 0;
        queued = false;
        dirX = dx;
        dirZ = dz;
        ActionCamera.snapFacing((float) (Mth.atan2(-dx, dz) * RAD_TO_DEG));
        startAnim(player.getId(), n);
        PacketDistributor.sendToServer(new ComboPayload(n, (float) dx, (float) dz));
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (recovery > 0) recovery--;
        if (step == 0) return;
        if (player == null || !handlesAttack(player) || !player.isAlive()) {
            cancel();
            return;
        }
        ticks++;
        if (ticks >= SwordCombo.DURATION[step - 1]) {
            if (queued && step < SwordCombo.STEPS) {
                start(player, step + 1);
            } else {
                if (step == SwordCombo.STEPS) recovery = FINISHER_RECOVERY_TICKS;
                step = 0;
                ticks = 0;
                queued = false;
            }
        }
    }

    // ---- animation clocks (all players) -----------------------------------------------

    public static void startAnim(int entityId, int step) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || step < 1 || step > SwordCombo.STEPS) return;
        ANIMS.put(entityId, new Anim(step, mc.level.getGameTime()));
    }

    public static void stopAnim(int entityId) {
        ANIMS.remove(entityId);
    }

    /** Current combo step for this player (1..4), or 0 when not swinging. */
    public static int animStep(Player player) {
        Anim a = ANIMS.get(player.getId());
        return a == null ? 0 : a.step();
    }

    /** Progress 0..1 through the current step, or -1 when not swinging. */
    public static float animProgress(Player player, float partialTick) {
        Anim a = ANIMS.get(player.getId());
        if (a == null) return -1F;
        float p = ((player.level().getGameTime() - a.startTick()) + partialTick) / SwordCombo.DURATION[a.step() - 1];
        if (p >= 1F || p < 0F) {
            if (p >= 1F) ANIMS.remove(player.getId());
            return -1F;
        }
        return p;
    }
}
