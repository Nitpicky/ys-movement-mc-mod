package com.nitpicky.swiftstride.server;

import com.nitpicky.swiftstride.Config;
import com.nitpicky.swiftstride.network.DodgeAnimPayload;
import com.nitpicky.swiftstride.network.FlashMovePayload;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server-side authority for dodges: cooldowns, invincibility frames, the perfect-dodge
 * time slow ("Flash Move") and air-jump bookkeeping.
 */
public final class DodgeServer {
    private DodgeServer() {}

    /** Ticks of slack when checking the client's dodge cooldown, to absorb network jitter. */
    private static final int COOLDOWN_LENIENCY = 2;

    private static final class State {
        long dodgeStart = Long.MIN_VALUE / 2;
        long lastFlash = Long.MIN_VALUE / 2;
        long flashEnd = Long.MIN_VALUE / 2;
        int airJumps;
        int airDodges;
    }

    private static final class SlowedProjectile {
        final Vec3 originalVelocity;
        final long end;
        Vec3 lastSet;

        SlowedProjectile(Vec3 originalVelocity, long end) {
            this.originalVelocity = originalVelocity;
            this.end = end;
        }
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    /** Enemies slowed by a Flash Move, mapped to the server tick their slow ends. */
    private static final Map<Entity, Long> SLOWED_MOBS = new WeakHashMap<>();
    private static final Map<Projectile, SlowedProjectile> SLOWED_PROJECTILES = new WeakHashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(DodgeServer::onIncomingDamage);
        bus.addListener(DodgeServer::onPlayerTick);
        bus.addListener(DodgeServer::onServerTick);
        bus.addListener(DodgeServer::onLogout);
    }

    private static State state(Player player) {
        return STATES.computeIfAbsent(player.getUUID(), id -> new State());
    }

    private static long now(ServerPlayer player) {
        return player.server.getTickCount();
    }

    // ------------------------------------------------------------------ dodge

    public static void onDodge(ServerPlayer player, float dirX, float dirZ) {
        if (!player.isAlive() || player.isSpectator()) return;
        State s = state(player);
        long now = now(player);
        if (now - s.dodgeStart < Config.DODGE_COOLDOWN_TICKS.get() - COOLDOWN_LENIENCY) return;
        if (!player.onGround()) {
            int limit = Config.AIR_DODGES.get();
            if (limit >= 0 && s.airDodges >= limit) return;
            s.airDodges++;
        }
        s.dodgeStart = now;
        NeoForge.EVENT_BUS.post(new com.nitpicky.swiftstride.api.DodgeEvent(player));

        float len = Mth.sqrt(dirX * dirX + dirZ * dirZ);
        if (len < 1.0E-4F || !Float.isFinite(len)) {
            dirX = 0;
            dirZ = 1;
        } else {
            dirX /= len;
            dirZ /= len;
        }

        ServerLevel level = player.serverLevel();
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.35F, 1.6F);
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.1, player.getZ(),
                4, 0.25, 0.05, 0.25, 0.02);
        PacketDistributor.sendToPlayersTrackingEntity(player, new DodgeAnimPayload(player.getId(), dirX, dirZ));

        // Dodging right as an attack is about to land also counts as a perfect dodge.
        if (Config.FLASH_ENABLED.get() && isThreatened(player)) {
            triggerFlash(player, s, now);
        }
    }

    private static boolean inIFrames(State s, long now) {
        return now - s.dodgeStart <= Config.DODGE_IFRAME_TICKS.get();
    }

    private static boolean inPerfectWindow(State s, long now) {
        return now - s.dodgeStart <= Config.FLASH_WINDOW_TICKS.get();
    }

    private static boolean isDodgeable(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return source.getEntity() != null
                || source.getDirectEntity() != null
                || source.is(DamageTypeTags.IS_PROJECTILE)
                || source.is(DamageTypeTags.IS_EXPLOSION);
    }

    /** Looks for an attack that is about to land: a projectile on course, a charged bow, a swelling creeper, or an enemy in melee reach. */
    private static boolean isThreatened(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 center = player.getBoundingBox().getCenter();

        AABB projectileArea = player.getBoundingBox().inflate(12.0);
        for (Projectile p : level.getEntitiesOfClass(Projectile.class, projectileArea)) {
            if (p.getOwner() == player) continue;
            Vec3 v = p.getDeltaMovement();
            double speedSq = v.lengthSqr();
            if (speedSq < 0.04) continue;
            Vec3 rel = center.subtract(p.position());
            double t = rel.dot(v) / speedSq; // ticks until closest approach
            if (t < 0 || t > 12) continue;
            Vec3 closest = p.position().add(v.scale(t));
            if (closest.distanceToSqr(center) < 1.6 * 1.6) return true;
        }

        AABB mobArea = player.getBoundingBox().inflate(20.0);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, mobArea)) {
            if (!mob.isAlive() || mob.getTarget() != player) continue;
            double distSq = mob.distanceToSqr(player);
            if (mob instanceof Creeper creeper) {
                if (creeper.getSwellDir() > 0 && distSq < 5.0 * 5.0) return true;
                continue;
            }
            if (mob.isUsingItem() && mob.getTicksUsingItem() >= 12 && mob.hasLineOfSight(player)) return true;
            if (mob.isWithinMeleeAttackRange(player)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ flash move

    private static void triggerFlash(ServerPlayer player, State s, long now) {
        if (now - s.lastFlash < Config.FLASH_COOLDOWN_TICKS.get()) return;
        int duration = Config.FLASH_DURATION_TICKS.get();
        s.lastFlash = now;
        s.flashEnd = now + duration;

        ServerLevel level = player.serverLevel();
        double radius = Config.FLASH_RADIUS.get();
        AABB area = player.getBoundingBox().inflate(radius);
        double radiusSq = radius * radius;
        int amplifier = Config.FLASH_SLOW_AMPLIFIER.get();

        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (e == player || !e.isAlive() || e instanceof Player) continue;
            if (e.distanceToSqr(player) > radiusSq) continue;
            boolean hostile = e instanceof Enemy || (e instanceof Mob m && m.getTarget() == player);
            if (!hostile) continue;
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, duration, amplifier, false, true), player);
            e.setDeltaMovement(e.getDeltaMovement().multiply(0.1, 1.0, 0.1));
            SLOWED_MOBS.put(e, now + duration);
        }

        double factor = Config.FLASH_PROJECTILE_SPEED.get();
        for (Projectile p : level.getEntitiesOfClass(Projectile.class, area)) {
            if (p.getOwner() == player || p.distanceToSqr(player) > radiusSq) continue;
            Vec3 v = p.getDeltaMovement();
            if (v.lengthSqr() < 0.01 || SLOWED_PROJECTILES.containsKey(p)) continue;
            SlowedProjectile sp = new SlowedProjectile(v, now + duration);
            sp.lastSet = v.scale(factor);
            p.setDeltaMovement(sp.lastSet);
            p.hurtMarked = true;
            SLOWED_PROJECTILES.put(p, sp);
        }

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.8F, 1.8F);
        level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0, player.getZ(),
                30, 0.6, 0.6, 0.6, 0.15);
        PacketDistributor.sendToPlayer(player, new FlashMovePayload(duration));
    }

    private static boolean isFlashActive(ServerPlayer player) {
        State s = STATES.get(player.getUUID());
        return s != null && now(player) < s.flashEnd;
    }

    // ------------------------------------------------------------------ double jump

    public static void onDoubleJump(ServerPlayer player) {
        if (!Config.DOUBLE_JUMP_ENABLED.get() || !player.isAlive() || player.getAbilities().mayfly) return;
        State s = state(player);
        if (player.onGround() || s.airJumps >= Config.AIR_JUMPS.get()) return;
        s.airJumps++;
        player.resetFallDistance();
        ServerLevel level = player.serverLevel();
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(),
                6, 0.3, 0.05, 0.3, 0.01);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.25F, 1.8F);
    }

    // ------------------------------------------------------------------ events

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        DamageSource source = event.getSource();

        if (target instanceof ServerPlayer player) {
            State s = STATES.get(player.getUUID());
            if (s == null) return;
            long now = now(player);

            // Slowed enemies are frozen out of attacking for the duration.
            Entity attacker = source.getEntity();
            if (Config.FLASH_STOPS_ATTACKS.get() && attacker != null && isSlowed(attacker, now)) {
                event.setCanceled(true);
                return;
            }

            if (inIFrames(s, now) && isDodgeable(source)) {
                if (Config.FLASH_ENABLED.get() && inPerfectWindow(s, now)) {
                    triggerFlash(player, s, now);
                }
                event.setCanceled(true);
            }
            return;
        }

        // Bonus damage on your hits during your own Flash Move.
        if (source.getEntity() instanceof ServerPlayer attacker && isFlashActive(attacker)) {
            event.setAmount(event.getAmount() * Config.FLASH_DAMAGE_MULTIPLIER.get().floatValue());
        }
    }

    private static boolean isSlowed(Entity e, long now) {
        Long end = SLOWED_MOBS.get(e);
        return end != null && now < end;
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.onGround()) {
            State s = STATES.get(player.getUUID());
            if (s != null) {
                s.airJumps = 0;
                s.airDodges = 0;
            }
        }
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long now = server.getTickCount();

        Iterator<Map.Entry<Entity, Long>> mobs = SLOWED_MOBS.entrySet().iterator();
        while (mobs.hasNext()) {
            Map.Entry<Entity, Long> entry = mobs.next();
            Entity e = entry.getKey();
            if (e == null || e.isRemoved() || now >= entry.getValue()) {
                mobs.remove();
                continue;
            }
            // Bleed off momentum so flyers, knockback and leaps slow down too, not just walking.
            Vec3 v = e.getDeltaMovement();
            e.setDeltaMovement(v.x * 0.3, v.y > 0 ? v.y * 0.5 : v.y, v.z * 0.3);
        }

        double factor = Config.FLASH_PROJECTILE_SPEED.get();
        Iterator<Map.Entry<Projectile, SlowedProjectile>> projectiles = SLOWED_PROJECTILES.entrySet().iterator();
        while (projectiles.hasNext()) {
            Map.Entry<Projectile, SlowedProjectile> entry = projectiles.next();
            Projectile p = entry.getKey();
            SlowedProjectile sp = entry.getValue();
            if (p == null || p.isRemoved()) {
                projectiles.remove();
                continue;
            }
            Vec3 current = p.getDeltaMovement();
            // If it hit something (stuck in a block, bounced), stop managing it.
            boolean stillFlying = current.distanceToSqr(sp.lastSet) < Math.max(0.05, sp.lastSet.lengthSqr());
            if (!stillFlying) {
                projectiles.remove();
                continue;
            }
            if (now >= sp.end) {
                p.setDeltaMovement(sp.originalVelocity);
                p.hurtMarked = true;
                projectiles.remove();
                continue;
            }
            sp.lastSet = sp.originalVelocity.scale(factor);
            p.setDeltaMovement(sp.lastSet);
            p.hurtMarked = true;
        }
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        STATES.remove(event.getEntity().getUUID());
    }
}
