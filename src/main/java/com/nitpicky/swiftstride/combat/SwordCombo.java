package com.nitpicky.swiftstride.combat;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;

/** The sword combo's step table, shared by client (movement, animation) and server (hits). */
public final class SwordCombo {
    private SwordCombo() {}

    public static final int STEPS = 4;
    /** Length of each step in ticks. The next press is buffered and fires when the step ends. */
    public static final int[] DURATION = {8, 8, 9, 14};
    /** Tick within the step on which the blade connects. */
    public static final int[] HIT_TICK = {3, 3, 4, 6};
    public static final float[] DAMAGE = {1.0F, 1.0F, 1.25F, 1.8F};
    public static final float[] KNOCKBACK = {0.2F, 0.2F, 0.4F, 0.9F};
    /** Forward lunge at the start of each step, blocks per tick. */
    public static final double[] LUNGE = {0.34, 0.34, 0.44, 0.22};
    /** Step 4 is a spin: it hits all the way around. */
    public static boolean hitsAllAround(int step) {
        return step == 4;
    }

    public static boolean isSword(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() instanceof com.nitpicky.swiftstride.item.SpearItem) return false;
        return stack.getItem() instanceof SwordItem || stack.is(ItemTags.SWORDS);
    }
}
