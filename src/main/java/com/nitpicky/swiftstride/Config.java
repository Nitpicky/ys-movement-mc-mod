package com.nitpicky.swiftstride;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Gameplay tuning. This is a SERVER config, so it lives in the world's serverconfig folder
 * and is synced to every client that joins. Movement runs on the client, so the client reads
 * these values too.
 */
public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    // --- Movement ---
    public static final ModConfigSpec.DoubleValue RUN_SPEED;
    public static final ModConfigSpec.DoubleValue SPRINT_SPEED;
    public static final ModConfigSpec.DoubleValue GROUND_ACCELERATION;
    public static final ModConfigSpec.DoubleValue RUN_STOP_DECELERATION;
    public static final ModConfigSpec.DoubleValue SPRINT_STOP_DECELERATION;
    public static final ModConfigSpec.DoubleValue SPRINT_TURN_RATE;
    public static final ModConfigSpec.DoubleValue SPRINT_REVERSE_BRAKE;
    public static final ModConfigSpec.DoubleValue SPRINT_REVERSE_TURN_RATE;
    public static final ModConfigSpec.DoubleValue ROLL_STEER_RATE;
    public static final ModConfigSpec.DoubleValue ROLL_STEER_BRAKE;
    public static final ModConfigSpec.DoubleValue MOMENTUM_DECAY;
    public static final ModConfigSpec.DoubleValue MOMENTUM_DECAY_TURNING;
    public static final ModConfigSpec.DoubleValue AIR_ACCELERATION;
    public static final ModConfigSpec.DoubleValue AIR_DECELERATION;
    public static final ModConfigSpec.DoubleValue AIR_TURN_RATE;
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
    public static final ModConfigSpec.IntValue AIR_DODGES;
    public static final ModConfigSpec.DoubleValue AIR_DODGE_SPEED_FACTOR;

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

    public static final ModConfigSpec.BooleanValue SWORD_COMBO_ENABLED;
    public static final ModConfigSpec.DoubleValue SWORD_DAMAGE_SCALE;
    public static final ModConfigSpec.DoubleValue SWORD_REACH;
    public static final ModConfigSpec.DoubleValue SWORD_ARC_DEGREES;
    public static final ModConfigSpec.DoubleValue SWORD_LUNGE_SCALE;

    static {
        // Section renamed (run -> movement -> locomotion) so values from older builds don't override the new defaults.
        BUILDER.push("locomotion");
        RUN_SPEED = BUILDER.comment("Normal run speed in blocks per tick at base movement speed (vanilla walk is about 0.22, sprint about 0.28). Scales with Speed/Slowness effects.")
                .defineInRange("runSpeed", 0.30, 0.05, 2.0);
        SPRINT_SPEED = BUILDER.comment("Sprint speed in blocks per tick. Sprint starts like vanilla: the sprint key or double-tapping forward.")
                .defineInRange("sprintSpeed", 0.42, 0.05, 2.0);
        GROUND_ACCELERATION = BUILDER.comment("Speed gained per tick on the ground until you reach run or sprint speed.")
                .defineInRange("groundAcceleration", 0.10, 0.005, 2.0);
        RUN_STOP_DECELERATION = BUILDER.comment("Speed lost per tick when you let go while running. High = stops almost at once.")
                .defineInRange("runStopDeceleration", 0.06, 0.005, 2.0);
        SPRINT_STOP_DECELERATION = BUILDER.comment("Speed lost per tick when you let go while sprinting. Lower slides further.")
                .defineInRange("sprintStopDeceleration", 0.035, 0.005, 2.0);
        SPRINT_TURN_RATE = BUILDER.comment("Degrees per tick a sprint can turn (a normal run turns instantly). Lower carves wider.")
                .defineInRange("sprintTurnRate", 22.0, 1.0, 180.0);
        SPRINT_REVERSE_BRAKE = BUILDER.comment("Extra speed lost per tick while a sprint turns more than 90 degrees, so a U-turn bites instead of sliding.")
                .defineInRange("sprintReverseBrake", 0.14, 0.0, 2.0);
        SPRINT_REVERSE_TURN_RATE = BUILDER.comment("Degrees per tick a sprint turns during a U-turn (more than 90 degrees). Higher = tighter U-turn.")
                .defineInRange("sprintReverseTurnRate", 65.0, 1.0, 180.0);
        MOMENTUM_DECAY = BUILDER.comment("Speed above run/sprint speed (left over from a roll) lost per tick while you keep going the same way.")
                .defineInRange("momentumDecay", 0.05, 0.0, 2.0);
        MOMENTUM_DECAY_TURNING = BUILDER.comment("Speed above run/sprint speed lost per tick when you steer against it. Full value when reversing, scaled down for smaller turns.")
                .defineInRange("momentumDecayTurning", 0.35, 0.0, 2.0);
        AIR_ACCELERATION = BUILDER.comment("Speed gained per tick in the air while holding a direction.")
                .defineInRange("airAcceleration", 0.03, 0.0, 2.0);
        AIR_DECELERATION = BUILDER.comment("Speed lost per tick in the air with no input.")
                .defineInRange("airDeceleration", 0.006, 0.0, 2.0);
        AIR_TURN_RATE = BUILDER.comment("Degrees per tick your heading swings toward the input in the air.")
                .defineInRange("airTurnRate", 12.0, 0.0, 180.0);
        AIR_MOMENTUM_DECAY = BUILDER.comment("Speed above run/sprint speed lost per tick in the air.")
                .defineInRange("airMomentumDecay", 0.01, 0.0, 2.0);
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

        // Section renamed (dodge -> roll -> dodgeRoll) so values from older builds don't override the new defaults.
        BUILDER.push("dodgeRoll");
        DODGE_TICKS = BUILDER.comment("Length of the dodge roll in ticks (20 ticks = 1 second).")
                .defineInRange("durationTicks", 6, 1, 40);
        DODGE_START_SPEED = BUILDER.comment("Speed at the start of the roll, blocks per tick.")
                .defineInRange("startSpeed", 1.10, 0.05, 4.0);
        DODGE_END_SPEED = BUILDER.comment("Speed at the end of the roll, blocks per tick. Anything above run speed carries on as momentum.")
                .defineInRange("endSpeed", 0.35, 0.0, 4.0);
        DODGE_COOLDOWN_TICKS = BUILDER.comment("Ticks between dodges, counted from the start of the previous dodge. Equal to the duration lets you chain rolls back to back; pressing dodge in the last few ticks of a roll queues the next one.")
                .defineInRange("cooldownTicks", 6, 0, 200);
        DODGE_IFRAME_TICKS = BUILDER.comment("Invincibility ticks from the start of the roll. Attacks, projectiles and explosions are ignored.")
                .defineInRange("iframeTicks", 6, 0, 60);
        AIR_DODGES = BUILDER.comment("How many rolls you can do in the air before landing. -1 = unlimited, 0 disables air rolls.")
                .defineInRange("airRolls", -1, -1, 100);
        ROLL_STEER_RATE = BUILDER.comment("Degrees per tick you can bend a roll toward the direction you hold.")
                .defineInRange("steerRate", 14.0, 0.0, 180.0);
        ROLL_STEER_BRAKE = BUILDER.comment("Fraction of the roll's speed lost per tick when holding directly against it (scaled down for smaller angles).")
                .defineInRange("steerBrake", 0.35, 0.0, 1.0);
        AIR_DODGE_SPEED_FACTOR = BUILDER.comment("Air rolls move at this fraction of a ground roll's speed.")
                .defineInRange("airRollSpeedFactor", 0.5, 0.05, 2.0);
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

        BUILDER.comment("Sword combo: with a sword in the main hand and the action camera on, attack plays a",
                "4-hit combo that hits everything in an arc in front and carries you forward.").push("swordCombo");
        SWORD_COMBO_ENABLED = BUILDER.define("enabled", true);
        SWORD_DAMAGE_SCALE = BUILDER.comment("Multiplies the sword's attack damage for every combo hit.")
                .defineInRange("damageScale", 1.0, 0.0, 10.0);
        SWORD_REACH = BUILDER.comment("How far the slashes reach, in blocks.")
                .defineInRange("reach", 3.0, 1.0, 8.0);
        SWORD_ARC_DEGREES = BUILDER.comment("Width of the slash arc in front of the player (the finisher hits all around).")
                .defineInRange("arcDegrees", 140.0, 10.0, 360.0);
        SWORD_LUNGE_SCALE = BUILDER.comment("How far each swing carries the player forward (0 = stand in place).")
                .defineInRange("lungeScale", 1.0, 0.0, 3.0);
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {}
}
