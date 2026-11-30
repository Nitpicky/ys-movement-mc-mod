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
            .defineInRange("shoulderCameraDistance", 3.4, 1.0, 16.0);
    public static final ModConfigSpec.DoubleValue CAMERA_ELEVATION = BUILDER
            .comment("Degrees the camera looks down past where you aim, which lifts it above the character. 0 = level, like a shooter.")
            .defineInRange("cameraElevationDegrees", 0.0, 0.0, 45.0);
    public static final ModConfigSpec.DoubleValue SHOULDER_OFFSET = BUILDER
            .comment("Blocks the camera sits to the side of the character, over its shoulder. Positive = right shoulder, negative = left, 0 = centred.")
            .defineInRange("shoulderOffset", 0.75, -2.0, 2.0);
    public static final ModConfigSpec.DoubleValue SHOULDER_HEIGHT = BUILDER
            .comment("Blocks the camera sits above the character's eyes.")
            .defineInRange("shoulderHeight", 0.35, -1.0, 3.0);
    public static final ModConfigSpec.BooleanValue AIM_FROM_CROSSHAIR = BUILDER
            .comment("Breaking, placing, using items and shooting all aim at what the crosshair shows, not along the character's own facing.")
            .define("aimFromCrosshair", true);

    public enum CursorMode { CROSSHAIR, SNAP, SMART }
    public static final ModConfigSpec.EnumValue<CursorMode> CURSOR_MODE = BUILDER
            .comment("Which block you break or place when the crosshair is on nothing in reach. The block under the crosshair always wins when it is in reach.",
                    "CROSSHAIR: nothing, like vanilla. SNAP: the block in reach closest to the crosshair. SMART: Terraria-style, along a line from you toward the crosshair (placing builds bridges and stairs toward it).")
            .defineEnum("cursorMode", CursorMode.SMART);
    public static final ModConfigSpec.DoubleValue SNAP_ANGLE = BUILDER
            .comment("Degrees from the crosshair a block may be for SNAP to pick it.")
            .defineInRange("snapAngle", 14.0, 1.0, 45.0);
    public static final ModConfigSpec.DoubleValue SMART_WIDTH = BUILDER
            .comment("Blocks either side of the SMART line that still count when breaking.")
            .defineInRange("smartCursorWidth", 0.45, 0.0, 1.0);

    public enum BuildZoom { OFF, HOLDING_BLOCK, AFTER_BUILDING }
    public static final ModConfigSpec.EnumValue<BuildZoom> BUILD_ZOOM = BUILDER
            .comment("When the camera moves in for building. HOLDING_BLOCK: while a block is in your main hand. AFTER_BUILDING: for a moment after you place or break.")
            .defineEnum("buildZoom", BuildZoom.HOLDING_BLOCK);
    public static final ModConfigSpec.DoubleValue BUILD_ZOOM_DISTANCE = BUILDER
            .comment("Camera distance while zoomed for building.")
            .defineInRange("buildZoomDistance", 2.0, 0.5, 16.0);
    public static final ModConfigSpec.DoubleValue BUILD_ZOOM_SHOULDER = BUILDER
            .comment("Shoulder offset while zoomed for building (same sign rule as shoulderOffset).")
            .defineInRange("buildZoomShoulder", 0.55, -2.0, 2.0);
    public static final ModConfigSpec.DoubleValue BUILD_ZOOM_FOV = BUILDER
            .comment("Field of view multiplier while zoomed for building (1 = unchanged).")
            .defineInRange("buildZoomFovScale", 0.86, 0.3, 1.5);
    public static final ModConfigSpec.DoubleValue BUILD_ZOOM_HOLD = BUILDER
            .comment("Seconds the AFTER_BUILDING zoom stays in after your last place or break.")
            .defineInRange("buildZoomHoldSeconds", 1.5, 0.0, 10.0);
    public static final ModConfigSpec.DoubleValue BUILD_ZOOM_SPEED = BUILDER
            .comment("How fast the building zoom eases in and out.")
            .defineInRange("buildZoomSpeed", 6.0, 0.5, 30.0);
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
