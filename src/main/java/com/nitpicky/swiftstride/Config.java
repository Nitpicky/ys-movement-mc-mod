package com.nitpicky.swiftstride;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Gameplay tuning. This is a SERVER config, so it lives in the world's serverconfig folder
 * and is synced to every client that joins. Movement runs on the client, so the client reads
 * these values too.
 */
public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    // --- Run ---
    public static final ModConfigSpec.DoubleValue RUN_SPEED;
    public static final ModConfigSpec.DoubleValue GROUND_ACCELERATION;
    public static final ModConfigSpec.DoubleValue GROUND_DECELERATION;
    public static final ModConfigSpec.DoubleValue AIR_ACCELERATION;
    public static final ModConfigSpec.DoubleValue AIR_DECELERATION;

    // --- Double jump ---
    public static final ModConfigSpec.BooleanValue DOUBLE_JUMP_ENABLED;
    public static final ModConfigSpec.IntValue AIR_JUMPS;
    public static final ModConfigSpec.DoubleValue DOUBLE_JUMP_VELOCITY;

    // --- Dodge ---
    public static final ModConfigSpec.IntValue DODGE_TICKS;
    public static final ModConfigSpec.DoubleValue DODGE_START_SPEED;
    public static final ModConfigSpec.DoubleValue DODGE_END_SPEED;
    public static final ModConfigSpec.IntValue DODGE_COOLDOWN_TICKS;
    public static final ModConfigSpec.IntValue DODGE_IFRAME_TICKS;
    public static final ModConfigSpec.BooleanValue AIR_DODGE;

    // --- Perfect dodge (Flash Move) ---
    public static final ModConfigSpec.BooleanValue FLASH_ENABLED;
    public static final ModConfigSpec.IntValue FLASH_WINDOW_TICKS;
    public static final ModConfigSpec.IntValue FLASH_DURATION_TICKS;
    public static final ModConfigSpec.IntValue FLASH_COOLDOWN_TICKS;
    public static final ModConfigSpec.DoubleValue FLASH_RADIUS;
    public static final ModConfigSpec.IntValue FLASH_SLOW_AMPLIFIER;
    public static final ModConfigSpec.DoubleValue FLASH_PROJECTILE_SPEED;
    public static final ModConfigSpec.DoubleValue FLASH_DAMAGE_MULTIPLIER;
    public static final ModConfigSpec.BooleanValue FLASH_STOPS_ATTACKS;

    static {
        BUILDER.push("run");
        RUN_SPEED = BUILDER.comment("Ground run speed in blocks per tick at base movement speed (vanilla walk is about 0.22, sprint about 0.28). Scales with Speed/Slowness effects.")
                .defineInRange("runSpeed", 0.32, 0.05, 2.0);
        GROUND_ACCELERATION = BUILDER.comment("How much speed you gain per tick on the ground. Higher feels snappier.")
                .defineInRange("groundAcceleration", 0.10, 0.005, 2.0);
        GROUND_DECELERATION = BUILDER.comment("How much speed you lose per tick on the ground when you let go or turn around.")
                .defineInRange("groundDeceleration", 0.16, 0.005, 2.0);
        AIR_ACCELERATION = BUILDER.comment("Steering strength in the air.")
                .defineInRange("airAcceleration", 0.05, 0.0, 2.0);
        AIR_DECELERATION = BUILDER.comment("How fast you lose horizontal speed in the air with no input.")
                .defineInRange("airDeceleration", 0.015, 0.0, 2.0);
        BUILDER.pop();

        BUILDER.push("doubleJump");
        DOUBLE_JUMP_ENABLED = BUILDER.comment("Allow jumping again in mid-air. Disabled automatically for players who can fly (creative).")
                .define("enabled", true);
        AIR_JUMPS = BUILDER.comment("Number of extra jumps allowed before touching the ground.")
                .defineInRange("airJumps", 1, 0, 10);
        DOUBLE_JUMP_VELOCITY = BUILDER.comment("Upward velocity of the air jump (vanilla jump is 0.42).")
                .defineInRange("velocity", 0.50, 0.1, 3.0);
        BUILDER.pop();

        BUILDER.push("dodge");
        DODGE_TICKS = BUILDER.comment("Length of the dodge roll in ticks (20 ticks = 1 second).")
                .defineInRange("durationTicks", 7, 1, 40);
        DODGE_START_SPEED = BUILDER.comment("Speed at the start of the roll, blocks per tick.")
                .defineInRange("startSpeed", 0.90, 0.05, 4.0);
        DODGE_END_SPEED = BUILDER.comment("Speed at the end of the roll, blocks per tick.")
                .defineInRange("endSpeed", 0.30, 0.0, 4.0);
        DODGE_COOLDOWN_TICKS = BUILDER.comment("Ticks between dodges, counted from the start of the previous dodge.")
                .defineInRange("cooldownTicks", 12, 0, 200);
        DODGE_IFRAME_TICKS = BUILDER.comment("Invincibility ticks from the start of the roll. Attacks, projectiles and explosions are ignored.")
                .defineInRange("iframeTicks", 8, 0, 60);
        AIR_DODGE = BUILDER.comment("Allow dodging while airborne (once per jump).")
                .define("airDodge", false);
        BUILDER.pop();

        BUILDER.push("perfectDodge");
        FLASH_ENABLED = BUILDER.comment("Dodging at the last moment slows time for nearby enemies.")
                .define("enabled", true);
        FLASH_WINDOW_TICKS = BUILDER.comment("If an attack would have hit you within this many ticks of starting a dodge, it counts as a perfect dodge.")
                .defineInRange("windowTicks", 5, 0, 40);
        FLASH_DURATION_TICKS = BUILDER.comment("How long enemies stay slowed.")
                .defineInRange("durationTicks", 60, 1, 600);
        FLASH_COOLDOWN_TICKS = BUILDER.comment("Minimum ticks between two perfect dodges.")
                .defineInRange("cooldownTicks", 100, 0, 2400);
        FLASH_RADIUS = BUILDER.comment("Radius around the player that gets slowed.")
                .defineInRange("radius", 10.0, 1.0, 64.0);
        FLASH_SLOW_AMPLIFIER = BUILDER.comment("Slowness amplifier given to slowed enemies (5 = Slowness VI, almost frozen).")
                .defineInRange("slownessAmplifier", 5, 0, 10);
        FLASH_PROJECTILE_SPEED = BUILDER.comment("Projectiles in range move at this fraction of their speed while time is slowed.")
                .defineInRange("projectileSpeedFactor", 0.1, 0.0, 1.0);
        FLASH_DAMAGE_MULTIPLIER = BUILDER.comment("Damage multiplier for the player's hits while time is slowed.")
                .defineInRange("damageMultiplier", 1.5, 1.0, 10.0);
        FLASH_STOPS_ATTACKS = BUILDER.comment("Slowed enemies cannot damage the player until the effect ends.")
                .define("slowedEnemiesCannotAttack", true);
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {}
}
