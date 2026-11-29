package com.nitpicky.swiftstride.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nitpicky.swiftstride.ClientConfig;
import com.nitpicky.swiftstride.api.ActionPose;
import com.nitpicky.swiftstride.api.PoseProvider;
import com.nitpicky.swiftstride.api.SwiftStrideApi;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Quaternionf;

/**
 * Bouncy, rigid-part cartoon animation for players (preview take G).
 *
 * <p>Nothing bends: every part stays a vanilla box. The expression comes from a whole-body
 * bounce and lean (applied on the pose stack), and from the head and shoulders riding that
 * bounce a beat late so they lift out of their sockets and settle back (applied to the model
 * parts after vanilla's setupAnim, via {@code PlayerModelMixin}). All motion follows designed
 * curves; there is no physics simulation.
 *
 * <p>Pose values are kept in "body space": y is up, z is forward, distances are model pixels,
 * positive pitch tips the top forward. They are converted to Minecraft's model space (y down,
 * -z forward) only when written to the model.
 */
public final class CartoonAnimator {
    private CartoonAnimator() {}

    private static final float TAU = (float) (Math.PI * 2.0);
    private static final float HIP_PX = 12F;
    private static final float PX_TO_BLOCKS = 0.9375F / 16F; // players render at 15/16 scale
    private static final float IMPACT_TICKS = 3F;

    private static final class State {
        boolean wasOnGround = true;
        long impactTick = Long.MIN_VALUE;
        boolean wasRolling;
    }

    private static final Int2ObjectOpenHashMap<State> STATES = new Int2ObjectOpenHashMap<>();
    /** Poses for the players being rendered right now, read by the model mixin. */
    private static final Int2ObjectOpenHashMap<ActionPose> ACTIVE = new Int2ObjectOpenHashMap<>();
    private static final IntOpenHashSet PUSHED = new IntOpenHashSet();

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, false, RenderPlayerEvent.Pre.class, CartoonAnimator::onRenderPre);
        bus.addListener(EventPriority.HIGHEST, true, RenderPlayerEvent.Post.class, CartoonAnimator::onRenderPost);
        bus.addListener(ClientTickEvent.Post.class, e -> tick());
        bus.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            STATES.clear();
            ACTIVE.clear();
            PUSHED.clear();
        });
    }

    // ---- curves -------------------------------------------------------------------------

    private static float ease(float x) {
        return ActionPose.ease(x);
    }

    private static float bump(float x) {
        return ActionPose.bump(x);
    }

    private static float settle(float x) {
        return ActionPose.settle(x);
    }

    // ---- state --------------------------------------------------------------------------

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        for (Player p : mc.level.players()) {
            State s = STATES.computeIfAbsent(p.getId(), id -> new State());
            boolean onGround = p.onGround();
            boolean rolling = DodgeAnimations.rollProgress(p, 0F) >= 0F;
            if (onGround && !s.wasOnGround) s.impactTick = now;          // landed
            if (s.wasRolling && !rolling && onGround) s.impactTick = now; // came out of a ground roll
            s.wasOnGround = onGround;
            s.wasRolling = rolling;
        }
        if (STATES.size() > 256) STATES.clear();
    }

    private static boolean skip(Player p) {
        return p.isSleeping() || p.isPassenger() || p.isFallFlying() || p.isSwimming() || p.isVisuallySwimming()
                || p.isAutoSpinAttack() || p.isCrouching() || p.getAbilities().flying || p.onClimbable();
    }

    // ---- pose building ------------------------------------------------------------------

    private static ActionPose build(Player p, float partialTick) {
        ActionPose pose = new ActionPose();
        float rollR = ClientConfig.ROLL_ANIMATION.get() ? DodgeAnimations.rollProgress(p, partialTick) : -1F;
        boolean air = !p.onGround();
        ActionPose base = new ActionPose();
        if (air) airPose(base, p, partialTick); else runPose(base, p, partialTick);
        boolean taken = false;
        for (PoseProvider provider : SwiftStrideApi.poseProviders()) {
            if (provider.pose(p, partialTick, pose, base)) {
                taken = true;
                break;
            }
            pose = new ActionPose(); // a provider that declined may have written to it
        }
        if (taken) {
            if (p.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT) pose.mirror();
        } else if (rollR >= 0F) {
            boolean rollAir = air || DodgeAnimations.rollStartedInAir(p);
            if (rollAir) dashPose(pose, rollR); else rollPose(pose, rollR, false);
            pose.lerpTo(base, Math.max(1F - ease(rollR / 0.1F), ease((rollR - 0.8F) / 0.2F)));
        } else if (air) {
            airPose(pose, p, partialTick);
        } else {
            runPose(pose, p, partialTick);
        }

        State s = STATES.get(p.getId());
        if (s != null && s.impactTick != Long.MIN_VALUE) {
            float since = (p.level().getGameTime() - s.impactTick) + partialTick;
            if (since >= 0F && since < IMPACT_TICKS) {
                // landing: head and shoulders sink into the body, then spring back out once
                float k = settle(since / IMPACT_TICKS);
                pose.headY -= 1.8F * k;
                pose.armY -= 1.0F * k;
                pose.pivY -= 1.2F * k;
            }
        }
        return pose;
    }

    private static void runPose(ActionPose o, Player p, float partialTick) {
        float w = Mth.clamp(p.walkAnimation.speed(partialTick) * 1.4F, 0F, 1F);
        if (w <= 0.001F) return;
        float sp = p.isSprinting() ? 1F : 0F;
        // phase lined up with vanilla's limbSwing so feet stay in step with the ground
        float ph = p.walkAnimation.position(partialTick) * 0.6662F + (float) Math.PI * 0.5F;
        float sw = Mth.sin(ph);
        float b = Math.abs(Mth.sin(ph));           // two bounces per stride
        float bl = Math.abs(Mth.sin(ph - 0.75F));  // the same bounce, a beat late

        o.influence = w;
        o.pivY = (1.3F + 0.5F * sp) * b * w;
        o.headY = (1.0F + 0.3F * sp) * (bl - b) * w;   // head lifts off as the body drops
        o.armY = 0.7F * (bl - b) * w;                  // shoulders ride the same late bounce
        o.pivRx = (0.10F + 0.12F * sp) * w;            // lean into the run
        o.headRx = (-0.10F - 0.08F * sp) * w;          // eyes stay forward
        float aw = 0.95F + 0.25F * sp, lw = 0.75F + 0.2F * sp;
        o.armLRx = -sw * aw; o.armRRx = sw * aw;
        o.armLRz = 0.08F; o.armRRz = -0.08F;
        o.legLRx = sw * lw; o.legRRx = -sw * lw;
        o.bodyRy = 0.10F * sw * w;
        o.headRy = -0.08F * sw * w;
        // the forward arm slides a little out of the shoulder at the end of its swing
        o.armLZ = 0.9F * sq(Math.max(0F, sw)) * w;
        o.armRZ = 0.9F * sq(Math.max(0F, -sw)) * w;
    }

    private static void airPose(ActionPose o, Player p, float partialTick) {
        // progress through the jump arc from vertical speed: 0 at take-off, 1 at landing speed
        float vy = (float) (p.getY() - p.yo);
        float j = Mth.clamp((0.42F - vy) / 0.84F, 0F, 1F);
        float up = 1F - ease(j / 0.4F), fall = ease((j - 0.55F) / 0.4F), top = 1F - up - fall;

        o.influence = 1F;
        o.pivRx = mix(up, top, fall, 0.15F, 0F, -0.08F);
        o.legLRx = mix(up, top, fall, -1.0F, -0.8F, -0.35F);   // knee drive, then legs come under
        o.legRRx = mix(up, top, fall, 0.4F, -0.35F, 0.1F);
        o.legLRz = mix(up, top, fall, 0F, 0.08F, 0.12F);
        o.legRRz = -o.legLRz;
        o.armLRx = mix(up, top, fall, -1.9F, -0.5F, -1.0F);    // arms swing up-forward on the push-off
        o.armRRx = mix(up, top, fall, -1.6F, -0.3F, -0.8F);
        o.armLRz = mix(up, top, fall, 0.15F, 0.85F, 0.7F);     // open out to balance
        o.armRRz = -o.armLRz;
        o.headRx = mix(up, top, fall, -0.25F, 0.05F, 0.25F);   // look up, then down at the landing spot
        o.armY = 1.4F * up;                                    // arms shoot up out of the shoulders
        o.headY = -1.0F * bump(j / 0.3F) + 0.9F * top;          // head trails the take-off, floats at the top
    }

    /** Hop, reach, curl into a ball and turn over around the ball's centre (not the hips). */
    private static void rollPose(ActionPose o, float r, boolean air) {
        final float c = 6F; // turning centre, px above the hips
        float reach = ease(r / 0.16F) * (1F - ease((r - 0.2F) / 0.2F));
        float tk = ease((r - 0.12F) / 0.18F) * (1F - ease((r - 0.72F) / 0.16F));
        float turn = ease((r - 0.1F) / 0.75F);
        float ang = turn * TAU;
        float hop = air ? 0F : 2.6F * bump(r / 0.28F);
        float cy = (HIP_PX + c) - (air ? 2F : 5F) * tk + hop;

        float a = ang + 0.45F * reach * (1F - turn);
        if (a > Math.PI) a -= TAU; // so blending back to upright goes forward, not back round
        o.influence = 1F;
        o.pivRx = a;
        o.pivY = cy - c * Mth.cos(ang) - HIP_PX;
        o.pivZ = -c * Mth.sin(ang);
        o.armLRx = o.armRRx = -1.75F * reach - 1.5F * tk * (1F - reach); // reach ahead, then wrap the shins
        o.armY = 1.6F * reach;                                           // reach out past the shoulders
        o.armLZ = o.armRZ = 1.0F * reach;
        o.legLRx = -2.2F * tk; o.legRRx = -2.05F * tk;                   // knees to chest
        o.headRx = -0.4F * reach + 0.8F * tk;                            // chin in
        o.headY = -1.6F * tk;                                            // head pulled into the body
    }

    /** Air roll: a straight dash. Body tips into the direction, arms and legs swept back behind. */
    private static void dashPose(ActionPose o, float r) {
        float d = ease(r / 0.15F) * (1F - ease((r - 0.7F) / 0.3F));
        o.influence = 1F;
        o.pivRx = 0.8F * d;                       // lean hard into the dash
        o.headRx = -0.65F * d;                    // keep looking where it's going
        o.headY = 0.6F * d;                       // head stretches ahead of the body
        o.armLRx = o.armRRx = 0.95F * d;          // arms swept back
        o.armLRz = 0.3F * d; o.armRRz = -0.3F * d;
        o.armLZ = o.armRZ = -1.3F * d;            // and dragged out of the shoulders, behind
        o.armY = -0.4F * d;
        o.legLRx = 0.65F * d; o.legRRx = 0.3F * d; // legs trail
        o.legLRz = 0.06F * d; o.legRRz = -0.06F * d;
    }

    /**
     * Extra pitch (radians, about the hand) for the main-hand item so it points at the pose's
     * itemPitch whatever the arm and body are doing, or NaN to leave the item alone. Assumes a
     * handheld item points straight ahead when the arm hangs down.
     */
    public static float itemTilt(LivingEntity entity, float armXRot) {
        ActionPose o = ACTIVE.get(entity.getId());
        if (o == null || !o.aimItem) return Float.NaN;
        return -o.itemPitch - armXRot - o.pivRx;
    }

    private static float mix(float up, float top, float fall, float a, float b, float c) {
        return a * up + b * top + c * fall;
    }

    private static float sq(float x) {
        return x * x;
    }

    // ---- rendering ----------------------------------------------------------------------

    private static void onRenderPre(RenderPlayerEvent.Pre event) {
        Player p = event.getEntity();
        ACTIVE.remove(p.getId());
        if (!ClientConfig.CARTOON_ANIMATIONS.get() || skip(p)) return;
        float pt = event.getPartialTick();
        ActionPose pose = build(p, pt);
        ACTIVE.put(p.getId(), pose);

        if (pose.pivRx == 0F && pose.pivY == 0F && pose.pivZ == 0F && pose.pivRy == 0F) return;
        float yaw = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
        float fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
        PoseStack ps = event.getPoseStack();
        ps.pushPose();
        ps.translate(fx * pose.pivZ * PX_TO_BLOCKS, (HIP_PX + pose.pivY) * PX_TO_BLOCKS, fz * pose.pivZ * PX_TO_BLOCKS);
        if (pose.pivRy != 0F) ps.mulPose(new Quaternionf().rotationY(pose.pivRy));
        // axis = up x forward turned so a positive angle tips the top toward the facing
        ps.mulPose(new Quaternionf().rotationAxis(pose.pivRx, fz, 0F, -fx));
        ps.translate(0F, -HIP_PX * PX_TO_BLOCKS, 0F);
        PUSHED.add(p.getId());
    }

    private static void onRenderPost(RenderPlayerEvent.Post event) {
        int id = event.getEntity().getId();
        ACTIVE.remove(id);
        if (PUSHED.remove(id)) event.getPoseStack().popPose();
    }

    /** Called from the model mixin at the end of PlayerModel.setupAnim. */
    public static void applyToModel(PlayerModel<?> model, LivingEntity entity) {
        ActionPose o = ACTIVE.get(entity.getId());
        if (o == null) return;
        boolean armsBusy = !o.forceArms && (model.attackTime > 0F || entity.isUsingItem());
        float t = o.influence;

        // body space -> model space: y and z flip, so yaw/roll and y/z offsets change sign
        model.body.yRot -= o.bodyRy;
        model.head.xRot += o.headRx;
        model.head.yRot -= o.headRy;
        model.head.y -= o.headY;
        if (!armsBusy) {
            model.leftArm.xRot = Mth.lerp(t, model.leftArm.xRot, o.armLRx);
            model.rightArm.xRot = Mth.lerp(t, model.rightArm.xRot, o.armRRx);
            model.leftArm.zRot = Mth.lerp(t, model.leftArm.zRot, -o.armLRz);
            model.rightArm.zRot = Mth.lerp(t, model.rightArm.zRot, -o.armRRz);
            model.leftArm.yRot = Mth.lerp(t, model.leftArm.yRot, -o.armLRy);
            model.rightArm.yRot = Mth.lerp(t, model.rightArm.yRot, -o.armRRy);
            model.leftArm.z = -o.armLZ;
            model.rightArm.z = -o.armRZ;
        }
        model.leftArm.y -= o.armY;
        model.rightArm.y -= o.armY;
        model.leftLeg.xRot = Mth.lerp(t, model.leftLeg.xRot, o.legLRx);
        model.rightLeg.xRot = Mth.lerp(t, model.rightLeg.xRot, o.legRRx);
        model.leftLeg.zRot = Mth.lerp(t, model.leftLeg.zRot, -o.legLRz);
        model.rightLeg.zRot = Mth.lerp(t, model.rightLeg.zRot, -o.legRRz);

        copy(model.hat, model.head);
        copy(model.jacket, model.body);
        copy(model.leftSleeve, model.leftArm);
        copy(model.rightSleeve, model.rightArm);
        copy(model.leftPants, model.leftLeg);
        copy(model.rightPants, model.rightLeg);
    }

    private static void copy(ModelPart to, ModelPart from) {
        to.copyFrom(from);
    }
}
