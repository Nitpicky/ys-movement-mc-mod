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
    public static final ModConfigSpec.DoubleValue SPRINT_SPEED;
    public static final ModConfigSpec.DoubleValue SPRINT_TURN_FACTOR;
    public static final ModConfigSpec.DoubleValue GROUND_ACCELERATION;
    public static final ModConfigSpec.DoubleValue GROUND_DECELERATION;
    public static final ModConfigSpec.DoubleValue AIR_ACCELERATION;
    public static final ModConfigSpec.DoubleValue AIR_DECELERATION;
    public static final ModConfigSpec.DoubleValue GROUND_TURN_RATE;
    public static final ModConfigSpec.DoubleValue AIR_TURN_RATE;
    public static final ModConfigSpec.DoubleValue REVERSE_BRAKE;
    public static final ModConfigSpec.DoubleValue GROUND_MOMENTUM_DECAY;
    public static final ModConfigSpec.DoubleValue AIR_MOMENTUM_DECAY;

    // --- Double jump ---
    public static final ModConfigSpec.BooleanValue DOUBLE_JUMP_ENABLED;
    public static final ModConfigSpec.IntValue AIR_JUMPS;
    public static final ModConfigSpec.DoubleValue DOUBLE_JUMP_VELOCITY;
    public static final ModConfigSpec.DoubleValue FALL_GRAVITY;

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
                .defineInRange("baseRunSpeed", 0.30, 0.05, 2.0);
        SPRINT_SPEED = BUILDER.comment("Sprint speed in blocks per tick. Sprint starts like vanilla: the sprint key or double-tapping forward.")
                .defineInRange("sprintSpeed", 0.42, 0.05, 2.0);
        SPRINT_TURN_FACTOR = BUILDER.comment("Turn rate multiplier while sprinting. Below 1 makes sprint turns carve wider.")
                .defineInRange("sprintTurnFactor", 0.6, 0.05, 1.0);
        GROUND_ACCELERATION = BUILDER.comment("Speed gained per tick on the ground until you reach run speed.")
                .defineInRange("groundAcceleration", 0.07, 0.005, 2.0);
        GROUND_DECELERATION = BUILDER.comment("Speed lost per tick on the ground with no input. Lower slides further before stopping.")
                .defineInRange("groundDeceleration", 0.045, 0.005, 2.0);
        GROUND_TURN_RATE = BUILDER.comment("How many degrees per tick your heading swings toward the input on the ground. Lower drifts wider through turns, 180 snaps instantly.")
                .defineInRange("groundTurnRate", 28.0, 1.0, 180.0);
        REVERSE_BRAKE = BUILDER.comment("Extra speed lost per tick while turning more than 100 degrees (reversing direction).")
                .defineInRange("reverseBrake", 0.05, 0.0, 2.0);
        GROUND_MOMENTUM_DECAY = BUILDER.comment("How fast speed above run speed (after a dodge or fall) bleeds off on the ground, per tick.")
                .defineInRange("groundMomentumDecay", 0.012, 0.0, 2.0);
        AIR_ACCELERATION = BUILDER.comment("Speed gained per tick in the air while holding a direction.")
                .defineInRange("airAcceleration", 0.03, 0.0, 2.0);
        AIR_DECELERATION = BUILDER.comment("Speed lost per tick in the air with no input.")
                .defineInRange("airDeceleration", 0.006, 0.0, 2.0);
        AIR_TURN_RATE = BUILDER.comment("Degrees per tick your heading swings toward the input in the air.")
                .defineInRange("airTurnRate", 12.0, 0.0, 180.0);
        AIR_MOMENTUM_DECAY = BUILDER.comment("How fast speed above run speed bleeds off in the air, per tick.")
                .defineInRange("airMomentumDecay", 0.003, 0.0, 2.0);
        BUILDER.pop();

        BUILDER.push("doubleJump");
        DOUBLE_JUMP_ENABLED = BUILDER.comment("Allow jumping again in mid-air. Disabled automatically for players who can fly (creative).")
                .define("enabled", true);
        AIR_JUMPS = BUILDER.comment("Number of extra jumps allowed before touching the ground.")
                .defineInRange("airJumps", 1, 0, 10);
        DOUBLE_JUMP_VELOCITY = BUILDER.comment("Upward velocity of the air jump (vanilla jump is 0.42).")
                .defineInRange("velocity", 0.50, 0.1, 3.0);
        FALL_GRAVITY = BUILDER.comment("Extra downward pull per tick while falling (vanilla gravity is 0.08). Makes jumps snappier. 0 = vanilla.")
                .defineInRange("fallGravity", 0.03, 0.0, 1.0);
        BUILDER.pop();

        BUILDER.push("dodge");
        DODGE_TICKS = BUILDER.comment("Length of the dodge roll in ticks (20 ticks = 1 second).")
                .defineInRange("durationTicks", 8, 1, 40);
        DODGE_START_SPEED = BUILDER.comment("Speed at the start of the roll, blocks per tick.")
                .defineInRange("startSpeed", 0.90, 0.05, 4.0);
        DODGE_END_SPEED = BUILDER.comment("Speed at the end of the roll, blocks per tick. Anything above run speed carries on as momentum.")
                .defineInRange("endSpeed", 0.55, 0.0, 4.0);
        DODGE_COOLDOWN_TICKS = BUILDER.comment("Ticks between dodges, counted from the start of the previous dodge. Equal to the duration lets you chain rolls back to back; pressing dodge in the last few ticks of a roll queues the next one.")
                .defineInRange("cooldownTicks", 8, 0, 200);
        DODGE_IFRAME_TICKS = BUILDER.comment("Invincibility ticks from the start of the roll. Attacks, projectiles and explosions are ignored.")
                .defineInRange("iframeTicks", 7, 0, 60);
        AIR_DODGE = BUILDER.comment("Allow dodging while airborne (once per jump). An air dodge is a level dash that holds your height.")
                .define("allowAirDodge", true);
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
