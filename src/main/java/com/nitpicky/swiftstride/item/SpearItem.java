package com.nitpicky.swiftstride.item;

import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;

/**
 * Spear. Fights like a sword stat-wise (damage, durability, sweeping enchant support), but in
 * the action camera its attack plays the spear combo instead of the sword combo.
 */
public class SpearItem extends SwordItem {
    public SpearItem(Tier tier, Properties properties) {
        super(tier, properties);
    }
}
