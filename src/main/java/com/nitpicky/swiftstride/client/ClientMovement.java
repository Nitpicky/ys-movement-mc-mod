package com.nitpicky.swiftstride.client;

import com.nitpicky.swiftstride.Config;
import com.nitpicky.swiftstride.network.DodgePayload;
import com.nitpicky.swiftstride.network.DoubleJumpPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Client-side movement: the fast, snappy run, dodge roll motion and air jumps.
 *
 * <p>Player movement is client-authoritative in Minecraft, so we steer it here.
 * {@link MovementInputUpdateEvent} fires right after the keys are read and before the
 * player moves this tick. When we are in control we set the velocity ourselves and zero the
 * vanilla input, so vanilla's own acceleration adds nothing and the player moves exactly by
 * our velocity.
 */
public final class ClientMovement {
    private ClientMovement() {}

    private static final double BASE_MOVEMENT_SPEED = 0.1;
    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);
    private static final double RAD_TO_DEG = 180.0 / Math.PI;

    /** Our intended horizontal displacement per tick. */
    private static double velX, velZ;
    /** What we expect the player's velocity to read next tick if nothing external touched it. */
    private static double expectedX, expectedZ;
    private static boolean controlling;

    /** World-space wish direction from the last input update (length 0..1). */
    private static double wishX, wishZ;

    private static int dodgeTicksLeft;
    private static double dodgeDirX, dodgeDirZ;
    private static long lastDodgeTick = Long.MIN_VALUE / 2;
    private static boolean airDodgeUsed;
    private static long clientTicks;
    /** A dodge pressed near the end of the current one, started as soon as it ends. */
    private static boolean dodgeQueued;
    private static final int DODGE_BUFFER_TICKS = 5;

    private static int airJumpsUsed;

    /** Vanilla's double-tap window for sprinting, in ticks. */
    private static final int DOUBLE_TAP_TICKS = 7;
    private static final double VANILLA_SPRINT_BONUS = 1.3;
    private static boolean wasForwardDown;
    private static int forwardTapTimer;
    private static int noInputTicks;
    private static boolean wasJumpDown;

    public static void register(IEventBus bus) {
        bus.addListener(ClientMovement::onMovementInput);
        bus.addListener(ClientMovement::onClientTick);
        bus.addListener(ClientMovement::onLogout);
    }

    public static boolean isDodging() {
        return dodgeTicksLeft > 0;
    }

    private static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        controlling = false;
        dodgeTicksLeft = 0;
        dodgeQueued = false;
        airJumpsUsed = 0;
        wasJumpDown = false;
    }

    // ------------------------------------------------------------------ input -> velocity

    private static void onMovementInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) return;
        Input input = event.getInput();

        boolean camera = ActionCamera.isDecoupled();
        float refYaw = camera ? ActionCamera.cameraYaw() : player.getYRot();

        // Wish direction in world space (same rotation vanilla uses in Entity#getInputVector).
        double strafe = input.leftImpulse;
        double forward = input.forwardImpulse;
        double lenSq = strafe * strafe + forward * forward;
        if (lenSq > 1.0) {
            double len = Math.sqrt(lenSq);
            strafe /= len;
            forward /= len;
        }
        double sin = Mth.sin(refYaw * DEG_TO_RAD);
        double cos = Mth.cos(refYaw * DEG_TO_RAD);
        wishX = strafe * cos - forward * sin;
        wishZ = forward * cos + strafe * sin;
        boolean hasWish = wishX * wishX + wishZ * wishZ > 1.0E-4;

        if (camera) {
            if (hasWish) {
                ActionCamera.setTargetFacing((float) (Mth.atan2(-wishX, wishZ) * RAD_TO_DEG));
            }
            // For anything vanilla still handles (swimming, sneaking, ladders...) re-express the
            // camera-relative input relative to where the character faces.
            float face = player.getYRot();
            double fs = Mth.sin(face * DEG_TO_RAD);
            double fc = Mth.cos(face * DEG_TO_RAD);
            input.leftImpulse = (float) (wishX * fc + wishZ * fs);
            input.forwardImpulse = (float) (-wishX * fs + wishZ * fc);
        }

        boolean wantSprint = updateSprintInput(player, hasWish);

        boolean jumpDown = input.jumping;
        boolean jumpPressed = jumpDown && !wasJumpDown;
        wasJumpDown = jumpDown;

        if (player.onGround()) {
            airJumpsUsed = 0;
            airDodgeUsed = false;
        }

        if (!canControl(player)) {
            controlling = false;
            dodgeTicksLeft = 0;
            return;
        }

        Vec3 dm = player.getDeltaMovement();
        if (!controlling) {
            velX = dm.x;
            velZ = dm.z;
            controlling = true;
        } else if (sq(dm.x - expectedX) + sq(dm.z - expectedZ) > 0.02 * 0.02) {
            // Something outside our control changed the velocity (knockback, a wall, a piston...).
            velX = dm.x;
            velZ = dm.z;
        }

        // Keep vanilla's sprint flag in sync so sprint FOV, particles, hunger and sprint-hit
        // knockback still work. Vanilla's own +30% is divided back out: the speed is ours.
        if (wantSprint && !player.isSprinting()) player.setSprinting(true);
        if (!wantSprint && player.isSprinting()) player.setSprinting(false);
        boolean sprinting = player.isSprinting();
        double speedScale = player.getAttributeValue(Attributes.MOVEMENT_SPEED) / BASE_MOVEMENT_SPEED;
        if (sprinting) speedScale /= VANILLA_SPRINT_BONUS;
        double runSpeed = (sprinting ? Config.SPRINT_SPEED.get() : Config.RUN_SPEED.get()) * speedScale;
        double vy = dm.y;

        boolean onGround = player.onGround();

        if (dodgeTicksLeft > 0) {
            int total = Config.DODGE_TICKS.get();
            double progress = 1.0 - (double) dodgeTicksLeft / total;
            double speed = Mth.lerp(progress, Config.DODGE_START_SPEED.get(), Config.DODGE_END_SPEED.get());
            velX = dodgeDirX * speed;
            velZ = dodgeDirZ * speed;
            dodgeTicksLeft--;
            if (onGround && input.jumping) {
                // Jump out of the roll: the roll's speed carries into the jump.
                dodgeTicksLeft = 0;
            } else {
                input.jumping = false;
                if (!onGround) vy = Math.max(vy, -0.05); // air dash floats instead of dropping
            }
        } else {
            steer(player, onGround, hasWish, runSpeed, sprinting);
            if (!onGround && vy < 0 && !player.hasEffect(MobEffects.SLOW_FALLING)) {
                // Heavier on the way down: a quick, punchy jump arc rather than a floaty one.
                vy -= Config.FALL_GRAVITY.get();
            }

            if (jumpPressed && !onGround) {
                vy = tryAirJump(player, vy, runSpeed);
                if (vy != dm.y) {
                    // Swallow this press so vanilla doesn't also try to start elytra flight.
                    input.jumping = false;
                }
            }
        }

        player.setDeltaMovement(velX, vy, velZ);
        input.leftImpulse = 0F;
        // A tiny forward impulse (adds no real speed) stops vanilla from cancelling the sprint flag.
        input.forwardImpulse = sprinting ? 1.0E-4F : 0F;

        // Vanilla multiplies horizontal velocity by this after moving.
        float f = player.onGround() ? blockFriction(player) * 0.91F : 0.91F;
        expectedX = velX * f;
        expectedZ = velZ * f;
    }

    /**
     * Momentum model. Speed and direction are handled separately: the direction swings toward
     * the input at a limited rate (so turns drift and carve instead of snapping), and speed above
     * the run speed bleeds off slowly, so dodges and jumps keep their momentum.
     */
    private static void steer(LocalPlayer player, boolean onGround, boolean hasWish, double runSpeed, boolean sprinting) {
        double speed = Math.sqrt(velX * velX + velZ * velZ);
        double grip = 1.0;
        if (onGround) {
            float friction = blockFriction(player);
            if (friction > 0.6F) grip = Mth.clamp((1.0F - friction) / 0.4F, 0.05F, 1.0F); // ice keeps its slide
        }

        if (!hasWish) {
            double decel = (onGround ? Config.GROUND_DECELERATION.get() : Config.AIR_DECELERATION.get()) * grip;
            double newSpeed = Math.max(0.0, speed - decel);
            if (speed > 1.0E-6) {
                velX *= newSpeed / speed;
                velZ *= newSpeed / speed;
            }
            return;
        }

        double wishLen = Math.min(1.0, Math.sqrt(wishX * wishX + wishZ * wishZ));
        double dirX = wishX / wishLen;
        double dirZ = wishZ / wishLen;
        double target = runSpeed * wishLen;

        // Rotate the current heading toward the input.
        double turnRate = (onGround ? Config.GROUND_TURN_RATE.get() : Config.AIR_TURN_RATE.get()) * grip;
        if (sprinting) turnRate *= Config.SPRINT_TURN_FACTOR.get(); // a sprint carves wider turns
        double headX = dirX, headZ = dirZ;
        if (speed > 0.02) {
            double curAngle = Math.atan2(velZ, velX);
            double wantAngle = Math.atan2(dirZ, dirX);
            double diff = Mth.wrapDegrees((wantAngle - curAngle) * RAD_TO_DEG);
            if (Math.abs(diff) > 100.0) {
                // Hard reversal: scrub speed while swinging around.
                speed = Math.max(0.0, speed - Config.REVERSE_BRAKE.get() * grip);
            }
            double step = Mth.clamp(diff, -turnRate, turnRate) / RAD_TO_DEG;
            double angle = curAngle + step;
            headX = Math.cos(angle);
            headZ = Math.sin(angle);
        }

        if (speed < target) {
            double accel = (onGround ? Config.GROUND_ACCELERATION.get() : Config.AIR_ACCELERATION.get()) * grip;
            speed = Math.min(target, speed + accel);
        } else {
            double decay = onGround ? Config.GROUND_MOMENTUM_DECAY.get() : Config.AIR_MOMENTUM_DECAY.get();
            speed = Math.max(target, speed - decay);
        }
        velX = headX * speed;
        velZ = headZ * speed;
    }

    /**
     * Sprint is started the vanilla way: hold the sprint key (respects toggle sprint) or
     * double-tap forward. It lasts until you let go of the movement keys, sneak, use an item
     * or run out of food.
     */
    private static boolean updateSprintInput(LocalPlayer player, boolean hasWish) {
        Minecraft mc = Minecraft.getInstance();
        boolean forwardDown = mc.options.keyUp.isDown();
        boolean tapped = false;
        if (forwardDown && !wasForwardDown) {
            tapped = forwardTapTimer > 0;
            forwardTapTimer = DOUBLE_TAP_TICKS;
        } else if (forwardTapTimer > 0) {
            forwardTapTimer--;
        }
        wasForwardDown = forwardDown;

        noInputTicks = hasWish ? 0 : noInputTicks + 1;
        boolean canSprint = (player.getFoodData().getFoodLevel() > 6 || player.getAbilities().mayfly)
                && !player.isShiftKeyDown() && !player.isUsingItem();
        if (!canSprint || noInputTicks > 1) return false;
        if (player.isSprinting()) return true;
        return hasWish && (mc.options.keySprint.isDown() || tapped);
    }

    private static double tryAirJump(LocalPlayer player, double vy, double runSpeed) {
        if (!Config.DOUBLE_JUMP_ENABLED.get() || player.getAbilities().mayfly) return vy;
        if (airJumpsUsed >= Config.AIR_JUMPS.get()) return vy;
        airJumpsUsed++;
        // Let the air jump redirect you, like a proper action-game double jump.
        if (wishX * wishX + wishZ * wishZ > 1.0E-4) {
            double cur = Math.sqrt(velX * velX + velZ * velZ);
            double speed = Math.max(cur, runSpeed * 0.85);
            velX = wishX * speed;
            velZ = wishZ * speed;
        }
        player.resetFallDistance();
        PacketDistributor.sendToServer(DoubleJumpPayload.INSTANCE);
        return Config.DOUBLE_JUMP_VELOCITY.get();
    }

    /** States where vanilla movement should stay in charge. */
    private static boolean canControl(LocalPlayer player) {
        return player.isAlive()
                && !player.isSpectator()
                && !player.getAbilities().flying
                && !player.isPassenger()
                && !player.isFallFlying()
                && !player.isInWater()
                && !player.isInLava()
                && !player.isSwimming()
                && !player.onClimbable()
                && !player.isShiftKeyDown()
                && !player.isUsingItem()
                && !player.isSleeping();
    }

    private static float blockFriction(LocalPlayer player) {
        BlockPos below = player.getOnPos();
        return player.level().getBlockState(below).getFriction(player.level(), below, player);
    }

    private static double sq(double d) {
        return d * d;
    }

    // ------------------------------------------------------------------ dodge

    private static void onClientTick(ClientTickEvent.Post event) {
        clientTicks++;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        while (SwiftStrideClient.DODGE.consumeClick()) {
            if (player != null && mc.screen == null) tryDodge(player);
        }
        if (dodgeQueued && dodgeTicksLeft == 0) {
            dodgeQueued = false;
            if (player != null) tryDodge(player);
        }
    }

    private static void tryDodge(LocalPlayer player) {
        if (dodgeTicksLeft > 0) {
            // Pressed during the roll: chain straight into the next one.
            if (dodgeTicksLeft <= DODGE_BUFFER_TICKS) dodgeQueued = true;
            return;
        }
        if (!canControl(player)) return;
        if (clientTicks - lastDodgeTick < Config.DODGE_COOLDOWN_TICKS.get()) return;
        if (!player.onGround()) {
            if (!Config.AIR_DODGE.get() || airDodgeUsed) return;
            airDodgeUsed = true;
        }

        double dx = wishX;
        double dz = wishZ;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-2) {
            // No direction held: roll the way the character faces.
            float yaw = player.getYRot();
            dx = -Mth.sin(yaw * DEG_TO_RAD);
            dz = Mth.cos(yaw * DEG_TO_RAD);
        } else {
            dx /= len;
            dz /= len;
        }

        dodgeDirX = dx;
        dodgeDirZ = dz;
        dodgeTicksLeft = Config.DODGE_TICKS.get();
        lastDodgeTick = clientTicks;

        if (ActionCamera.isDecoupled()) {
            ActionCamera.snapFacing((float) (Mth.atan2(-dx, dz) * RAD_TO_DEG));
        }
        DodgeAnimations.start(player.getId(), (float) dx, (float) dz);
        PacketDistributor.sendToServer(new DodgePayload((float) dx, (float) dz));
    }
}
