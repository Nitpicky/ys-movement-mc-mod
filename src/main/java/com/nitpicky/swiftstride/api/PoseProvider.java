package com.nitpicky.swiftstride.api;

import net.minecraft.world.entity.player.Player;

/** Lets another mod take over the cartoon animation, e.g. for its attacks. */
public interface PoseProvider {
    /**
     * Fill {@code out} and return true to use it for this frame, or return false.
     * {@code base} is the normal run or air pose, for blending in and out.
     * The pose is written for a right-handed player; Swift Stride mirrors it for left-handers.
     */
    boolean pose(Player player, float partialTick, ActionPose out, ActionPose base);
}
