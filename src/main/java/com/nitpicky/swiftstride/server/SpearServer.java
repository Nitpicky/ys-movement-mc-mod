package com.nitpicky.swiftstride.server;

import com.nitpicky.swiftstride.combat.SpearMoves;
import com.nitpicky.swiftstride.network.SpearAnimPayload;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server side of the spear loop. The client drives the movement (like the rest of this mod's
 * movement); the server checks each hit is plausible, deals the damage, keeps the target pinned
 * so the loop can continue, spares the player fall damage from the aerial part, and relays the
 * phase to nearby players for animation.
 */
public final class SpearServer {
    private SpearServer() {}

    private static final double THRUST_REACH = 4.2;
    private static final double THRUST_ARC_COS = Math.cos(Math.toRadians(30));
    private static final double LAND_RANGE = 4.5;
    private static final int MIN_LAND_GAP_TICKS = 4;

    private static final class State {
        long thrustHitAt = -1;
        int thrustStep;
        float dirX, dirZ;
        long lastLandHit = Long.MIN_VALUE / 2;
        boolean airborne;
        long lastActivity;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(SpearServer::onPlayerTick);
        bus.addListener(SpearServer::onFall);
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> STATES.remove(e.getEntity().getUUID()));
    }

    public static void onPhase(ServerPlayer player, int phase, int step, int targetId, float dirX, float dirZ) {
        if (!player.isAlive() || player.isSpectator()) return;
        if (phase != SpearMoves.NONE && phase != SpearMoves.FALL && !SpearMoves.isSpear(player.getMainHandItem())) return;
        State s = STATES.computeIfAbsent(player.getUUID(), u -> new State());
        long now = player.serverLevel().getGameTime();
        s.lastActivity = now;

        switch (phase) {
            case SpearMoves.THRUST -> {
                float len = Mth.sqrt(dirX * dirX + dirZ * dirZ);
                if (len < 1.0E-4F || !Float.isFinite(len)) {
                    float yaw = player.getYRot() * Mth.DEG_TO_RAD;
                    dirX = -Mth.sin(yaw);
                    dirZ = Mth.cos(yaw);
                } else {
                    dirX /= len;
                    dirZ /= len;
                }
                s.thrustStep = Mth.clamp(step, 1, SpearMoves.THRUSTS);
                s.thrustHitAt = now + SpearMoves.THRUST_HIT_TICK;
                s.dirX = dirX;
                s.dirZ = dirZ;
            }
            case SpearMoves.VAULT -> s.airborne = true;
            case SpearMoves.LAUNCH -> landHit(player, s, targetId, SpearMoves.VAULT_DAMAGE, false, now);
            case SpearMoves.LANDED -> landHit(player, s, targetId, SpearMoves.DIVE_DAMAGE, false, now);
            default -> {}
        }
        if (phase != SpearMoves.NONE && phase != SpearMoves.THRUST) s.airborne = true;
        com.nitpicky.swiftstride.combat.SpearSounds.phase(player.level(), player, phase, step);
        PacketDistributor.sendToPlayersTrackingEntity(player, new SpearAnimPayload(player.getId(), phase, step));
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        State s = STATES.get(player.getUUID());
        if (s == null) return;
        long now = player.serverLevel().getGameTime();
        if (s.thrustHitAt >= 0 && now >= s.thrustHitAt) {
            s.thrustHitAt = -1;
            if (SpearMoves.isSpear(player.getMainHandItem())) thrustHit(player, s);
        }
        if (s.airborne) {
            player.resetFallDistance();
            if (player.onGround() && now - s.lastActivity > 6) s.airborne = false;
        }
    }

    /** Belt and braces: no fall damage while the aerial part is in progress. */
    private static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        State s = STATES.get(player.getUUID());
        if (s != null && s.airborne) event.setDamageMultiplier(0F);
    }

    private static float baseDamage(ServerPlayer player) {
        return (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

    private static void thrustHit(ServerPlayer player, State s) {
        ServerLevel level = player.serverLevel();
        ItemStack stack = player.getMainHandItem();
        DamageSource source = player.damageSources().playerAttack(player);
        float base = baseDamage(player) * SpearMoves.THRUST_DAMAGE[s.thrustStep - 1];
        AABB box = player.getBoundingBox().inflate(THRUST_REACH, 1.0, THRUST_REACH);
        boolean any = false;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive()
                && e.isPickable() && !player.isAlliedTo(e) && !(e instanceof ArmorStand stand && stand.isMarker()))) {
            double dx = target.getX() - player.getX(), dz = target.getZ() - player.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist - target.getBbWidth() * 0.5 > THRUST_REACH) continue;
            if (dist > 0.8 && (dx * s.dirX + dz * s.dirZ) / dist < THRUST_ARC_COS) continue;
            if (!player.hasLineOfSight(target)) continue;
            if (damage(player, target, source, stack, base, level)) {
                any = true;
                target.knockback(0.12, -s.dirX, -s.dirZ);
            }
        }
        if (any) stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_WEAK,
                SoundSource.PLAYERS, 1.0F, 1.1F + 0.1F * s.thrustStep);
    }

    private static void landHit(ServerPlayer player, State s, int targetId, float mult, boolean perfect, long now) {
        if (now - s.lastLandHit < MIN_LAND_GAP_TICKS) return;
        ServerLevel level = player.serverLevel();
        Entity e = level.getEntity(targetId);
        if (!(e instanceof LivingEntity target) || !target.isAlive() || target == player) return;
        if (player.distanceTo(target) > LAND_RANGE + target.getBbHeight()) return;
        s.lastLandHit = now;
        ItemStack stack = player.getMainHandItem();
        DamageSource source = player.damageSources().playerAttack(player);
        if (damage(player, target, source, stack, baseDamage(player) * mult, level)) {
            stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        }
        // pin it in place so the next dive still finds it
        target.setDeltaMovement(0, Math.min(0, target.getDeltaMovement().y), 0);
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 6, false, false));
        double y = target.getY() + target.getBbHeight();
        level.sendParticles(perfect ? ParticleTypes.ENCHANTED_HIT : ParticleTypes.CRIT,
                target.getX(), y, target.getZ(), perfect ? 16 : 10, 0.3, 0.1, 0.3, 0.3);
        // the pierce, for everyone (the smash itself is part of SpearSounds)
        level.playSound(null, target.getX(), y, target.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS,
                0.8F, perfect ? 1.25F : 1.0F);
    }

    private static boolean damage(ServerPlayer player, LivingEntity target, DamageSource source, ItemStack stack,
                                  float amount, ServerLevel level) {
        float dmg = SpearMoves.TEST_DAMAGE > 0F ? SpearMoves.TEST_DAMAGE
                : EnchantmentHelper.modifyDamage(level, stack, target, source, amount);
        target.invulnerableTime = 0;
        if (!target.hurt(source, dmg)) return false;
        EnchantmentHelper.doPostAttackEffects(level, target, source);
        player.setLastHurtMob(target);
        return true;
    }
}
