package com.nitpicky.swiftstride.client;

import static com.nitpicky.swiftstride.combat.SpearMoves.*;

import com.nitpicky.swiftstride.combat.SpearMoves;
import com.nitpicky.swiftstride.combat.SpearSounds;
import com.nitpicky.swiftstride.network.SpearPayload;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Client side of the spear loop (see {@link SpearMoves}). Runs the phase machine, works out the
 * flight path for each phase (capped by ceilings and walls so it works in caves), and hands
 * {@link ClientMovement} the velocity that follows it.
 */
public final class SpearComboClient {
    private SpearComboClient() {}

    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);
    private static final double RAD_TO_DEG = 180.0 / Math.PI;
    private static final double LOSE_TARGET_RANGE = 16.0;

    private static int phase = NONE;
    private static int t;
    private static int step;
    private static boolean queued;
    private static int recovery;
    /** Dives landed in this loop, 1 on the first. */
    private static int loops;
    private static double dirX, dirZ;
    private static LivingEntity target;
    private static Vec3 from = Vec3.ZERO;
    private static Vec3 hang = Vec3.ZERO;
    private static Vec3 bounce = Vec3.ZERO;
    private static double vaultArc;

    private record Anim(int phase, int step, long startTick) {}
    private static final Int2ObjectOpenHashMap<Anim> ANIMS = new Int2ObjectOpenHashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(InputEvent.InteractionKeyMappingTriggered.class, SpearComboClient::onInteract);
        bus.addListener(ClientTickEvent.Post.class, e -> tick());
        bus.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            phase = NONE;
            target = null;
            ANIMS.clear();
        });
    }

    public static boolean handlesAttack(Player player) {
        return player != null && ActionCamera.isDecoupled() && SpearMoves.isSpear(player.getMainHandItem())
                && !player.isSpectator() && !player.isPassenger() && !player.isFallFlying()
                && !player.isSwimming() && !player.getAbilities().flying;
    }

    /** True while the loop is steering the player (thrusts included). */
    public static boolean isControlling() {
        return phase != NONE && phase != FALL;
    }

    /** Dodging lets go of the loop; you keep your momentum and fall normally. */
    public static void cancel() {
        if (phase == NONE) return;
        boolean air = phase != THRUST;
        setPhase(air ? FALL : NONE, 0);
    }

    // ---- input --------------------------------------------------------------------------

    private static void onInteract(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (!handlesAttack(player)) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        press(player);
    }

    private static void press(LocalPlayer player) {
        switch (phase) {
            case NONE -> {
                if (recovery == 0) startThrust(player, 1);
            }
            case THRUST -> {
                if (t >= 2) queued = true;
            }
            case LAUNCH -> {
                if (t >= LAUNCH_TICKS - HANG_EARLY) queued = true; // dives as soon as it reaches the top
            }
            case HANG -> startDive(player);
            case LANDED -> startBounce(player);
            case BOUNCE -> {
                if (t >= SpearMoves.bounceTicks(loops) - LOOP_HANG_EARLY) queued = true;
            }
            default -> {}
        }
    }

    // ---- phases -------------------------------------------------------------------------

    private static void setPhase(int p, int s) {
        phase = p;
        step = s;
        t = 0;
        queued = false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        from = player.position();
        setAnim(player.getId(), p, s);
        if (p == VAULT) loops = 0;
        if (p == LANDED) loops++;
        SpearSounds.phase(player.level(), player, p, s);
        PacketDistributor.sendToServer(new SpearPayload(p, s, target == null ? -1 : target.getId(),
                (float) dirX, (float) dirZ));
    }

    private static void startThrust(LocalPlayer player, int n) {
        float lock = LockOn.yawToTarget(player, 1F);
        double dx = ClientMovement.wishX(), dz = ClientMovement.wishZ();
        if (!Float.isNaN(lock)) {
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
        dirX = dx;
        dirZ = dz;
        ActionCamera.snapFacing((float) (Mth.atan2(-dx, dz) * RAD_TO_DEG));
        setPhase(THRUST, n);
    }

    private static boolean startVault(LocalPlayer player) {
        LivingEntity tgt = pickTarget(player);
        if (tgt == null) return false;
        target = tgt;
        Vec3 top = top(tgt);
        Vec3 d = top.subtract(player.position());
        double h = Math.sqrt(d.x * d.x + d.z * d.z);
        if (h > 1.0E-3) {
            dirX = d.x / h;
            dirZ = d.z / h;
        }
        ActionCamera.snapFacing((float) (Mth.atan2(-dirX, dirZ) * RAD_TO_DEG));
        // arc as high as the room allows over the higher of the two ends
        double base = Math.max(player.getY(), top.y);
        vaultArc = Math.max(0.6, Math.min(VAULT_ARC, headroom(player, new Vec3(player.getX(), base, player.getZ()), VAULT_ARC)));
        setPhase(VAULT, 0);
        return true;
    }

    private static void startLaunch(LocalPlayer player) {
        hang = kickPoint(player, HANG_UP, HANG_BACK);
        setPhase(LAUNCH, 0);
    }

    private static void startDive(LocalPlayer player) {
        setPhase(DIVE, 0);
    }

    private static void startBounce(LocalPlayer player) {
        bounce = kickPoint(player, BOUNCE_UP, BOUNCE_BACK);
        setPhase(BOUNCE, loops);
    }

    private static void fail(LocalPlayer player) {
        // knocked off the target: a small hop backward, then a normal fall
        player.setDeltaMovement(-dirX * 0.3, 0.35, -dirZ * 0.3);
        setPhase(FALL, 0);
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (recovery > 0) recovery--;
        if (player == null || phase == NONE) return;
        t++;
        if (phase == FALL) {
            if (player.onGround() || t > 200) {
                target = null;
                recovery = 4;
                setPhase(NONE, 0);
            }
            return;
        }
        if (!handlesAttack(player) || !player.isAlive()) {
            cancel();
            return;
        }
        if (phase != THRUST && (target == null || !target.isAlive() || target.isRemoved()
                || target.distanceToSqr(player) > LOSE_TARGET_RANGE * LOSE_TARGET_RANGE)) {
            // the path velocity can be several blocks a tick: don't fling the player when the target goes
            Vec3 v = player.getDeltaMovement();
            double h = Math.sqrt(v.x * v.x + v.z * v.z), hs = h > 0.25 ? 0.25 / h : 1.0;
            player.setDeltaMovement(v.x * hs, Mth.clamp(v.y, -0.4, 0.2), v.z * hs);
            setPhase(FALL, 0);
            return;
        }
        switch (phase) {
            case THRUST -> {
                if (t >= THRUST_TICKS) {
                    if (queued && step < THRUSTS) startThrust(player, step + 1);
                    else if (queued && startVault(player)) { /* vaulting */ }
                    else if (queued) startThrust(player, 1);
                    else setPhase(NONE, 0);
                }
            }
            case VAULT -> {
                if (t >= VAULT_TICKS) startLaunch(player); // the vault's landing hit is sent with LAUNCH
            }
            case LAUNCH -> {
                if (t >= LAUNCH_TICKS) {
                    if (queued) startDive(player);
                    else setPhase(HANG, 0);
                }
            }
            case HANG -> { // step 0: the first hang, otherwise the loop it follows
                if (t >= (step == 0 ? HANG_TICKS : SpearMoves.loopHangTicks(step))) setPhase(FALL, 0);
            }
            case DIVE -> {
                if (t >= DIVE_TICKS || player.position().distanceToSqr(top(target)) < 0.36) {
                    setPhase(LANDED, loops + 1);
                }
            }
            case LANDED -> {
                if (t >= SpearMoves.landTicks(loops)) fail(player); // slipped off
            }
            case BOUNCE -> {
                if (t >= SpearMoves.bounceTicks(loops)) {
                    if (queued) startDive(player);
                    else setPhase(HANG, loops);
                }
            }
            default -> {}
        }
    }

    // ---- movement -----------------------------------------------------------------------

    /**
     * Velocity for this tick, or null to leave movement alone. A NaN y keeps the current
     * vertical speed (gravity carries on).
     */
    public static Vec3 velocity(LocalPlayer player) {
        int k1 = t + 1;
        Vec3 pos = player.position();
        switch (phase) {
            case THRUST -> {
                double s = 0.2 * (1.0 - ease(t / 3.0)) * (step == THRUSTS ? 1.4 : 1.0);
                return new Vec3(dirX * s, Double.NaN, dirZ * s);
            }
            case VAULT -> {
                double k = Math.min(1.0, (double) k1 / VAULT_TICKS);
                Vec3 end = top(target);
                Vec3 p = lerp(from, end, ease(k)).add(0, vaultArc * Math.sin(Math.PI * k), 0);
                return p.subtract(pos);
            }
            case LAUNCH -> {
                double k = Math.min(1.0, (double) k1 / LAUNCH_TICKS);
                double e = 1 - (1 - k) * (1 - k);
                return lerp(from, hang, e).subtract(pos);
            }
            case HANG -> {
                return (step == 0 ? hang : bounce).add(0, 0.04 * Math.sin(t * 0.8), 0).subtract(pos);
            }
            case DIVE -> {
                double k = Math.min(1.0, (double) k1 / DIVE_TICKS);
                return lerp(from, top(target), k * k).subtract(pos);
            }
            case LANDED -> {
                return top(target).subtract(pos);
            }
            case BOUNCE -> {
                double k = Math.min(1.0, (double) k1 / SpearMoves.bounceTicks(loops));
                double e = 1 - (1 - k) * (1 - k);
                return lerp(from, bounce, e).subtract(pos);
            }
            default -> {
                return null;
            }
        }
    }

    // ---- geometry -----------------------------------------------------------------------

    private static Vec3 top(LivingEntity e) {
        return e.position().add(0, e.getBbHeight() + 0.05, 0);
    }

    /** Up and back from the target's head, shortened by any ceiling or wall in the way. */
    private static Vec3 kickPoint(LocalPlayer player, double up, double back) {
        Vec3 top = top(target);
        double h = Math.max(1.2, headroom(player, top, up));
        Vec3 high = top.add(0, h, 0);
        Vec3 dir = new Vec3(-dirX, 0, -dirZ);
        Vec3 far = high.add(dir.scale(back + 0.6));
        BlockHitResult hit = player.level().clip(new ClipContext(high, far, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        double b = back;
        if (hit.getType() != HitResult.Type.MISS) b = Math.max(0.5, hit.getLocation().distanceTo(high) - 0.6);
        return high.add(dir.scale(b));
    }

    /** How far up from {@code at} the player can go before its head meets a ceiling, up to {@code want}. */
    private static double headroom(LocalPlayer player, Vec3 at, double want) {
        double headH = player.getBbHeight() + 0.2;
        Vec3 start = at.add(0, headH, 0);
        BlockHitResult hit = player.level().clip(new ClipContext(start, start.add(0, want, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.MISS) return want;
        return Math.max(0.0, hit.getLocation().y - start.y);
    }

    private static LivingEntity pickTarget(LocalPlayer player) {
        LivingEntity locked = LockOn.target();
        if (locked != null && locked.distanceTo(player) <= VAULT_RANGE) return locked;
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Entity e : player.level().getEntities(player, player.getBoundingBox().inflate(VAULT_RANGE))) {
            if (!(e instanceof Mob mob) || !mob.isAlive() || player.isAlliedTo(mob)) continue;
            double dx = mob.getX() - player.getX(), dz = mob.getZ() - player.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > VAULT_RANGE) continue;
            double dot = dist < 1.0E-3 ? 1.0 : (dx * dirX + dz * dirZ) / dist;
            if (dot < 0.5 || !player.hasLineOfSight(mob)) continue;
            double score = dist - dot * 2.0;
            if (score < bestScore) {
                bestScore = score;
                best = mob;
            }
        }
        return best;
    }

    private static Vec3 lerp(Vec3 a, Vec3 b, double k) {
        return new Vec3(Mth.lerp(k, a.x, b.x), Mth.lerp(k, a.y, b.y), Mth.lerp(k, a.z, b.z));
    }

    private static double ease(double x) {
        if (x <= 0) return 0;
        if (x >= 1) return 1;
        return x * x * (3 - 2 * x);
    }

    // ---- animation clocks (all players) -----------------------------------------------

    public static void setAnim(int entityId, int phase, int step) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (phase == NONE) ANIMS.remove(entityId);
        else ANIMS.put(entityId, new Anim(phase, step, mc.level.getGameTime()));
    }

    public static int animPhase(Player player) {
        Anim a = ANIMS.get(player.getId());
        return a == null ? NONE : a.phase();
    }

    public static int animStep(Player player) {
        Anim a = ANIMS.get(player.getId());
        return a == null ? 0 : a.step();
    }

    /** Ticks since the current phase started (with partial tick), or -1. */
    public static float animAge(Player player, float partialTick) {
        Anim a = ANIMS.get(player.getId());
        if (a == null) return -1F;
        float age = (player.level().getGameTime() - a.startTick()) + partialTick;
        if (a.phase() == FALL && age > 200) {
            ANIMS.remove(player.getId());
            return -1F;
        }
        if (a.phase() == THRUST && age > THRUST_TICKS + 2) {
            ANIMS.remove(player.getId());
            return -1F;
        }
        return age;
    }
}
