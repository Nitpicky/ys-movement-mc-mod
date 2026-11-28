package com.nitpicky.swiftstride.server;

import com.nitpicky.swiftstride.Config;
import com.nitpicky.swiftstride.combat.SwordCombo;
import com.nitpicky.swiftstride.network.ComboAnimPayload;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server side of the sword combo. The server decides which step a swing is (so a client
 * can't skip to the finisher), lands the hit on that step's hit tick, and tells nearby
 * players to animate it.
 */
public final class ComboServer {
    private ComboServer() {}

    /** Grace after a step ends during which the next press still continues the chain. */
    private static final int CHAIN_GRACE_TICKS = 6;
    /** Allow presses a little early to absorb latency. */
    private static final int EARLY_LENIENCY = 3;

    private static final class State {
        int step;
        long stepStart = Long.MIN_VALUE / 2;
        long hitAt = -1;
        float dirX, dirZ;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(ComboServer::onPlayerTick);
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> STATES.remove(e.getEntity().getUUID()));
    }

    public static void onCombo(ServerPlayer player, float dirX, float dirZ) {
        if (!Config.SWORD_COMBO_ENABLED.get() || !player.isAlive() || player.isSpectator()) return;
        if (!SwordCombo.isSword(player.getMainHandItem())) return;
        State s = STATES.computeIfAbsent(player.getUUID(), u -> new State());
        long now = player.serverLevel().getGameTime();

        int next = 1;
        if (s.step > 0) {
            long since = now - s.stepStart;
            int dur = SwordCombo.DURATION[s.step - 1];
            if (since < dur - EARLY_LENIENCY) return; // still mid-swing: ignore spam
            if (s.step < SwordCombo.STEPS && since <= dur + CHAIN_GRACE_TICKS) next = s.step + 1;
        }

        float len = Mth.sqrt(dirX * dirX + dirZ * dirZ);
        if (len < 1.0E-4F || !Float.isFinite(len)) {
            float yaw = player.getYRot() * Mth.DEG_TO_RAD;
            dirX = -Mth.sin(yaw);
            dirZ = Mth.cos(yaw);
        } else {
            dirX /= len;
            dirZ /= len;
        }
        s.step = next;
        s.stepStart = now;
        s.hitAt = now + SwordCombo.HIT_TICK[next - 1];
        s.dirX = dirX;
        s.dirZ = dirZ;
        PacketDistributor.sendToPlayersTrackingEntity(player, new ComboAnimPayload(player.getId(), next));
    }

    /** A dodge cancels the swing in progress (and its pending hit). */
    public static void cancel(ServerPlayer player) {
        State s = STATES.get(player.getUUID());
        if (s != null) {
            s.step = 0;
            s.hitAt = -1;
        }
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        State s = STATES.get(player.getUUID());
        if (s == null || s.hitAt < 0) return;
        if (player.serverLevel().getGameTime() < s.hitAt) return;
        s.hitAt = -1;
        if (!player.isAlive() || !SwordCombo.isSword(player.getMainHandItem())) return;
        hit(player, s.step, s.dirX, s.dirZ);
    }

    private static void hit(ServerPlayer player, int step, float dirX, float dirZ) {
        ServerLevel level = player.serverLevel();
        boolean around = SwordCombo.hitsAllAround(step);
        double reach = Config.SWORD_REACH.get() * (around ? 1.15 : 1.0);
        double cosHalfArc = Math.cos(Math.toRadians(Config.SWORD_ARC_DEGREES.get() * 0.5));
        ItemStack stack = player.getMainHandItem();
        DamageSource source = player.damageSources().playerAttack(player);
        float base = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE)
                * SwordCombo.DAMAGE[step - 1] * Config.SWORD_DAMAGE_SCALE.get().floatValue();
        float knock = SwordCombo.KNOCKBACK[step - 1];

        AABB box = player.getBoundingBox().inflate(reach, 1.0, reach);
        boolean any = false;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive()
                && e.isPickable() && !player.isAlliedTo(e) && !(e instanceof ArmorStand stand && stand.isMarker()))) {
            double dx = target.getX() - player.getX();
            double dz = target.getZ() - player.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist - target.getBbWidth() * 0.5 > reach) continue;
            // anything practically on top of the player is always in the arc
            if (!around && dist > 0.8 && (dx * dirX + dz * dirZ) / dist < cosHalfArc) continue;
            if (!player.hasLineOfSight(target)) continue;

            float damage = EnchantmentHelper.modifyDamage(level, stack, target, source, base);
            target.invulnerableTime = 0; // combo hits come faster than vanilla's hurt cooldown
            if (target.hurt(source, damage)) {
                any = true;
                double kx = around ? -dx / Math.max(dist, 1.0E-3) : -dirX;
                double kz = around ? -dz / Math.max(dist, 1.0E-3) : -dirZ;
                target.knockback(knock, kx, kz);
                EnchantmentHelper.doPostAttackEffects(level, target, source);
                player.setLastHurtMob(target);
                level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(),
                        6, 0.25, 0.25, 0.25, 0.25);
            }
        }
        if (any) stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);

        double sx = player.getX() + dirX * 1.3, sy = player.getY(0.55), sz = player.getZ() + dirZ * 1.3;
        if (around) {
            for (int i = 0; i < 6; i++) {
                double a = i * Math.PI / 3.0;
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, player.getX() + Math.cos(a) * 1.6, sy,
                        player.getZ() + Math.sin(a) * 1.6, 1, 0, 0, 0, 0);
            }
        } else {
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, sx, sy, sz, 1, 0, 0, 0, 0);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                around ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS, 1.0F, 0.85F + 0.1F * step);
    }
}
