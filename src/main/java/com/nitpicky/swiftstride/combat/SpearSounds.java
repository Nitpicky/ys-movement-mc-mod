package com.nitpicky.swiftstride.combat;

import static com.nitpicky.swiftstride.combat.SpearMoves.*;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Sound design for the spear loop. Called on both sides with the acting player: the client
 * plays it at once for that player, the server plays it for everyone else nearby (Level#playSound
 * with a player skips that player on the server and plays only for them on the client).
 *
 * <ul>
 *   <li>Thrusts: quick air swishes, the third a heavier throw.</li>
 *   <li>Vault: a springy leap.</li>
 *   <li>Landing on the target: a heavy aerial smash, then a gust as you're blown up and back.</li>
 *   <li>Hang: silence, so the next sound is the dive.</li>
 *   <li>Dive: a rushing plunge.</li>
 *   <li>Dive lands: the smash again (heavier when the press was on the dot). The client then rings
 *       a bell exactly on the beat, rising in pitch with each loop.</li>
 *   <li>Back up: a gust; a chime on top for a perfect.</li>
 *   <li>Dropped: a low dull note.</li>
 * </ul>
 */
public final class SpearSounds {
    private SpearSounds() {}

    public static void phase(Level level, Player player, int phase, int step) {
        double x = player.getX(), y = player.getY(), z = player.getZ();
        switch (phase) {
            case THRUST -> {
                if (step >= THRUSTS) {
                    level.playSound(player, x, y, z, SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.8F, 1.25F);
                } else {
                    level.playSound(player, x, y, z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.45F,
                            1.55F + 0.15F * step);
                }
            }
            case VAULT -> {
                level.playSound(player, x, y, z, SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 1.0F, 1.0F);
                level.playSound(player, x, y, z, SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.6F, 0.8F);
            }
            case LAUNCH -> {
                level.playSound(player, x, y, z, SoundEvents.MACE_SMASH_AIR, SoundSource.PLAYERS, 1.0F, 1.0F);
                level.playSound(player, x, y, z, SoundEvents.WIND_CHARGE_BURST, SoundSource.PLAYERS, 0.8F, 0.9F);
            }
            case DIVE -> level.playSound(player, x, y, z, SoundEvents.TRIDENT_RIPTIDE_1, SoundSource.PLAYERS, 0.8F, 1.35F);
            case LANDED -> {
                if (step == 1) {
                    level.playSound(player, x, y, z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.0F, 1.0F);
                } else {
                    level.playSound(player, x, y, z, SoundEvents.MACE_SMASH_AIR, SoundSource.PLAYERS, 1.0F, 1.1F);
                }
            }
            case BOUNCE -> {
                level.playSound(player, x, y, z, SoundEvents.WIND_CHARGE_BURST, SoundSource.PLAYERS, 0.7F, 1.15F);
                if (step == 1) level.playSound(player, x, y, z, SoundEvents.NOTE_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.5F);
            }
            case FALL -> {
                level.playSound(player, x, y, z, SoundEvents.NOTE_BLOCK_BASS, SoundSource.PLAYERS, 1.0F, 0.55F);
                level.playSound(player, x, y, z, SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 0.8F, 0.8F);
            }
            default -> {}
        }
    }

    /** The beat itself, client only: a bell that climbs a whole tone per loop (capped). */
    public static void beat(Level level, Player player, int loops) {
        float pitch = (float) Math.min(2.0, 0.8 * Math.pow(2.0, Math.min(loops - 1, 12) * 2.0 / 12.0));
        level.playSound(player, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_BELL,
                SoundSource.PLAYERS, 0.9F, pitch);
    }
}
