package com.nitpicky.swiftstride.combat;

import com.nitpicky.swiftstride.item.SpearItem;
import net.minecraft.world.item.ItemStack;

/**
 * The spear's aerial loop, shared by client and server.
 *
 * <p>Three thrusts, then a vault onto the target that kicks you far up and back (Dragoon style,
 * lower under a ceiling). Hang briefly: attack to dive back onto the target, or fall. Each
 * dive lands on a beat: attack on it to be knocked back up and dive straight in again.
 */
public final class SpearMoves {
    private SpearMoves() {}

    // phases, also sent over the network for animation
    public static final int NONE = 0, THRUST = 1, VAULT = 2, LAUNCH = 3, HANG = 4, DIVE = 5,
            LANDED = 6, BOUNCE = 7, FALL = 8;

    public static final int THRUSTS = 3;
    public static final int THRUST_TICKS = 6;
    public static final int THRUST_HIT_TICK = 2;
    public static final float[] THRUST_DAMAGE = {1.0F, 1.0F, 1.3F};
    public static final int VAULT_TICKS = 10;
    public static final int LAUNCH_TICKS = 10;
    public static final int HANG_TICKS = 15;
    public static final int DIVE_TICKS = 6;
    /**
     * Ticks after a dive lands where the press is perfectly on the beat. The window either side
     * starts wide on the first loop and narrows by a tick each loop, down to a floor.
     */
    public static final int BEAT_TICK = 8;
    public static final int BEAT_WINDOW_START = 5;
    public static final int BEAT_WINDOW_MIN = 2;
    public static final int BEAT_PERFECT = 1;

    /** Tolerance (ticks either side of the beat) for the given loop, 1 = first dive. */
    public static int beatWindow(int loop) {
        return Math.max(BEAT_WINDOW_MIN, BEAT_WINDOW_START - (loop - 1));
    }
    public static final int BOUNCE_UP_TICKS = 8;
    public static final int APEX_TICKS = 2;

    public static final float VAULT_DAMAGE = 1.5F;
    public static final float DIVE_DAMAGE = 1.2F;
    public static final float DIVE_PERFECT_DAMAGE = 1.6F;

    /** Kick-off point in open air: blocks up and back from the target's head. */
    public static final double HANG_UP = 9.5, HANG_BACK = 6.0;
    public static final double BOUNCE_UP = 8.0, BOUNCE_BACK = 4.5;
    public static final double VAULT_ARC = 3.2;

    /** How far a target may be for the vault. */
    public static final double VAULT_RANGE = 6.0;

    public static int duration(int phase) {
        return switch (phase) {
            case THRUST -> THRUST_TICKS;
            case VAULT -> VAULT_TICKS;
            case LAUNCH -> LAUNCH_TICKS;
            case HANG -> HANG_TICKS;
            case DIVE -> DIVE_TICKS;
            case LANDED -> BEAT_TICK + BEAT_WINDOW_START + 1;
            case BOUNCE -> BOUNCE_UP_TICKS + APEX_TICKS;
            default -> 20;
        };
    }

    public static boolean isSpear(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof SpearItem;
    }
}
