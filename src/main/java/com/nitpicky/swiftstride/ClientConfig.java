package com.nitpicky.swiftstride;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Per-player camera and presentation settings. */
public final class ClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue CAMERA_ON_BY_DEFAULT = BUILDER
            .comment("Start in the action camera when joining a world.")
            .define("actionCameraOnByDefault", true);
    public static final ModConfigSpec.DoubleValue CAMERA_DISTANCE = BUILDER
            .comment("Distance of the action camera behind the player (vanilla third person is 4).")
            .defineInRange("cameraDistance", 6.5, 1.0, 16.0);
    public static final ModConfigSpec.DoubleValue CAMERA_ELEVATION = BUILDER
            .comment("Degrees the camera looks down past where you aim, which lifts it above the character.")
            .defineInRange("cameraElevation", 12.0, 0.0, 45.0);
    public static final ModConfigSpec.BooleanValue CAMERA_AUTO_FOLLOW_ENABLED = BUILDER
            .comment("Let the camera swing in behind you on its own while you run. Also toggled in game with the 'Toggle camera auto-follow' key.")
            .define("cameraAutoFollowEnabled", true);
    public static final ModConfigSpec.DoubleValue CAMERA_AUTO_FOLLOW = BUILDER
            .comment("Top speed of the auto-follow swing, in degrees per second, reached when running straight across the screen.")
            .defineInRange("cameraAutoFollowSpeed", 80.0, 0.0, 720.0);
    public static final ModConfigSpec.BooleanValue FADE_WHEN_CLOSE = BUILDER
            .comment("Fade the character out when the camera gets pushed in close to it.")
            .define("fadeCharacterWhenClose", true);
    public static final ModConfigSpec.DoubleValue TURN_SPEED = BUILDER
            .comment("How fast the character turns to face its running direction, in degrees per second.")
            .defineInRange("turnSpeed", 1080.0, 90.0, 10000.0);
    public static final ModConfigSpec.BooleanValue FACE_CAMERA_ON_INTERACT = BUILDER
            .comment("Turn the character to face where the camera looks when attacking, mining or using items.")
            .define("faceCameraWhenInteracting", true);
    public static final ModConfigSpec.BooleanValue SHOW_CROSSHAIR = BUILDER
            .comment("Draw a small aim dot in the action camera (attacks and mining aim where the camera looks).")
            .define("showCrosshair", true);
    public static final ModConfigSpec.BooleanValue ROLL_ANIMATION = BUILDER
            .comment("Spin the player model during a dodge roll.")
            .define("rollAnimation", true);
    public static final ModConfigSpec.BooleanValue CARTOON_ANIMATIONS = BUILDER
            .comment("Bouncy cartoon body animation for running, jumping and rolling (rigid parts that pop out of their sockets). Off uses vanilla poses and a plain spin for the roll.")
            .define("cartoonAnimations", true);
    public static final ModConfigSpec.BooleanValue FLASH_SCREEN_EFFECT = BUILDER
            .comment("Tint the screen and pulse the field of view on a perfect dodge.")
            .define("flashScreenEffect", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {}
}
