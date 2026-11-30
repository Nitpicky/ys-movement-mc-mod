package com.nitpicky.swiftstride.api;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.IntConsumer;

/**
 * Hooks for other mods (such as a combat mod) to work with Swift Stride's movement, camera and
 * animation. Register during mod construction or client setup. Client-only parts are marked.
 */
public final class SwiftStrideApi {
    private SwiftStrideApi() {}

    private static final List<ActionController> CONTROLLERS = new CopyOnWriteArrayList<>();
    private static final List<PoseProvider> POSES = new CopyOnWriteArrayList<>();
    private static final List<IntConsumer> DODGE_ANIM = new CopyOnWriteArrayList<>();
    private static volatile TargetProvider target;

    /** Client. */
    public static void registerController(ActionController c) {
        CONTROLLERS.add(c);
    }

    /** Client. Providers are asked in registration order; the first to return true wins. */
    public static void registerPoseProvider(PoseProvider p) {
        POSES.add(p);
    }

    /** Client. Called with the entity id whenever any player's dodge animation starts. */
    public static void onDodgeAnimation(IntConsumer listener) {
        DODGE_ANIM.add(listener);
    }

    /** Client. The lock-on target source (one at a time). */
    public static void setTargetProvider(TargetProvider p) {
        target = p;
    }

    public static List<ActionController> controllers() {
        return CONTROLLERS;
    }

    public static List<PoseProvider> poseProviders() {
        return POSES;
    }

    public static List<IntConsumer> dodgeAnimationListeners() {
        return DODGE_ANIM;
    }

    public static TargetProvider targetProvider() {
        return target;
    }

    // ---- client queries, safe to call from other mods ----------------------------------

    /** Client. True while the action camera is on (character turns independently of the camera). */
    public static boolean isActionCamera() {
        return com.nitpicky.swiftstride.client.ActionCamera.isDecoupled();
    }

    /** Client. Camera yaw in degrees. */
    public static float cameraYaw() {
        return com.nitpicky.swiftstride.client.ActionCamera.cameraYaw();
    }

    /** Client. Turn the character to face this yaw right away. */
    public static void snapFacing(float yaw) {
        com.nitpicky.swiftstride.client.ActionCamera.snapFacing(yaw);
    }

    /** Client. The direction the movement keys point in world space (not normalised; 0,0 when idle). */
    public static double wishX() {
        return com.nitpicky.swiftstride.client.ClientMovement.wishX();
    }

    public static double wishZ() {
        return com.nitpicky.swiftstride.client.ClientMovement.wishZ();
    }
}
