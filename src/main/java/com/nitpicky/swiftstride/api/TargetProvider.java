package com.nitpicky.swiftstride.api;

import net.minecraft.world.entity.Entity;

/** A locked-on target that the action camera keeps in view and idle facing turns to. */
public interface TargetProvider {
    /** Yaw (degrees) from {@code from} to the target, or NaN when nothing is locked. */
    float yawToTarget(Entity from, float partialTick);
}
