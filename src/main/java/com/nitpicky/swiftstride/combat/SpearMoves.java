package com.nitpicky.swiftstride.combat;

import com.nitpicky.swiftstride.item.SpearItem;
import net.minecraft.world.item.ItemStack;

/**
 * The spear's aerial loop, shared by client and server.
 *
 * <p>Three thrusts, then a vault onto the target that kicks you far up and back (Dragoon style,
 * lower under a ceiling). Hang briefly: attack to dive back onto the target, or fall. Once on
 * the target, attack before you slip off to be knocked back up into another hang, and attack
 * again there to dive. Every loop is a tick quicker than the last, up to a top speed.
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
    /** The first hang: attack in the last {@link #HANG_EARLY} ticks of the kick-off or within this many ticks of reaching the top, or fall. */
    public static final int HANG_TICKS = 6;
    public static final int HANG_EARLY = 5;
    public static final int DIVE_TICKS = 6;
    /** Dive presses this many ticks before the top of a bounce count too; the dive starts at the top. */
    public static final int LOOP_HANG_EARLY = 4;

    // Each loop is a tick quicker than the last, down to a fixed top speed. Loop 1 = first dive.
    /** Ticks on the target to press attack, from the moment you land. */
    public static int landTicks(int loop) {
        return Math.max(4, 9 - loop);       // 8, 7, 6, 5, 4...
    }

    /** Ticks to be knocked back up to the top. */
    public static int bounceTicks(int loop) {
        return Math.max(6, 10 - loop);      // 9, 8, 7, 6...
    }

    /** Ticks at the top of a bounce before you fall. */
    public static int loopHangTicks(int loop) {
        return Math.max(2, 6 - loop);       // 5, 4, 3, 2...
    }

    /** Testing: every spear hit deals exactly this much (0 = normal damage). */
    public static final float TEST_DAMAGE = 1.0F;
    public static final float VAULT_DAMAGE = 1.5F;
    public static final float DIVE_DAMAGE = 1.2F;

    /** Kick-off point in open air: blocks up and back from the target's head. */
    public static final double HANG_UP = 9.5, HANG_BACK = 6.0;
    public static final double BOUNCE_UP = 8.0, BOUNCE_BACK = 4.5;
    public static final double VAULT_ARC = 3.2;

    /** How far a target may be for the vault. */
    public static final double VAULT_RANGE = 6.0;

    public static boolean isSpear(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof SpearItem;
    }
}
