package com.nitpicky.swiftstride.api;

import net.minecraft.util.Mth;

/**
 * One frame of Swift Stride's cartoon animation. Values are in "body space": y is up, z is
 * forward, distances are model pixels, positive pitch tips the top forward. Rotations are
 * radians. Parts never bend; they swing, shift out of their sockets and the whole body bounces.
 */
public class ActionPose {

    public float influence;          // 0 = leave vanilla's limb rotations, 1 = use ours
    public boolean forceArms;        // override the arms even while vanilla is swinging/using
    public boolean aimItem;          // tilt the main-hand item so it points at itemPitch
    public float itemPitch;          // radians above horizontal, body space
    public float pivRx, pivY, pivZ;  // whole body: pitch around the hips, raise and forward shift (px)
    public float pivRy;              // whole body: turn about the vertical (positive = toward the left)
    public float bodyRy;
    public float headRx, headRy, headY;
    public float armLRx, armLRz, armRRx, armRRz, armY, armLZ, armRZ;
    public float armLRy, armRRy;
    public float legLRx, legLRz, legRRx, legRRz;

    public void lerpTo(ActionPose o, float t) {
        influence += (o.influence - influence) * t;
        pivRx += (o.pivRx - pivRx) * t; pivY += (o.pivY - pivY) * t; pivZ += (o.pivZ - pivZ) * t;
        bodyRy += (o.bodyRy - bodyRy) * t;
        pivRy += (o.pivRy - pivRy) * t;
        armLRy += (o.armLRy - armLRy) * t; armRRy += (o.armRRy - armRRy) * t;
        headRx += (o.headRx - headRx) * t; headRy += (o.headRy - headRy) * t; headY += (o.headY - headY) * t;
        armLRx += (o.armLRx - armLRx) * t; armLRz += (o.armLRz - armLRz) * t;
        armRRx += (o.armRRx - armRRx) * t; armRRz += (o.armRRz - armRRz) * t;
        armY += (o.armY - armY) * t; armLZ += (o.armLZ - armLZ) * t; armRZ += (o.armRZ - armRZ) * t;
        legLRx += (o.legLRx - legLRx) * t; legLRz += (o.legLRz - legLRz) * t;
        legRRx += (o.legRRx - legRRx) * t; legRRz += (o.legRRz - legRRz) * t;
    }

    /** Swap left and right (for left-handed players). */
    public void mirror() {
        float t;
        t = armLRx; armLRx = armRRx; armRRx = t;
        t = armLRz; armLRz = -armRRz; armRRz = -t;
        t = armLRy; armLRy = -armRRy; armRRy = -t;
        t = armLZ; armLZ = armRZ; armRZ = t;
        t = legLRx; legLRx = legRRx; legRRx = t;
        t = legLRz; legLRz = -legRRz; legRRz = -t;
        pivRy = -pivRy; bodyRy = -bodyRy; headRy = -headRy;
    }

    // ---- curves -------------------------------------------------------------------------

    /** Smoothstep, clamped to [0, 1]. */
    public static float ease(float x) {
        if (x <= 0F) return 0F;
        if (x >= 1F) return 1F;
        return x * x * (3F - 2F * x);
    }

    /** 0 -> 1 -> 0 across [0, 1]. */
    public static float bump(float x) {
        return x <= 0F || x >= 1F ? 0F : Mth.sin((float) Math.PI * x);
    }

    /** 1 at 0, one clean overshoot, 0 at 1. */
    public static float settle(float x) {
        if (x <= 0F) return 1F;
        if (x >= 1F) return 0F;
        float k = 1F - x;
        return Mth.cos(x * (float) Math.PI * 1.5F) * k * k;
    }
}
