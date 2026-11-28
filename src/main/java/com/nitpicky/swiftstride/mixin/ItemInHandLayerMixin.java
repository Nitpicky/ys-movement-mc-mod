package com.nitpicky.swiftstride.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.nitpicky.swiftstride.client.CartoonAnimator;
import com.nitpicky.swiftstride.combat.SpearMoves;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tilts the spear in the hand during the spear loop, so it points where the pose needs it. */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
    private static final float HAND_OFFSET = 10F / 16F;

    @Inject(method = "renderArmWithItem", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/ArmedModel;translateToHand(Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
            shift = At.Shift.AFTER))
    private void swiftstride$tiltSpear(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm,
                                       PoseStack pose, MultiBufferSource buffer, int light, CallbackInfo ci) {
        if (!SpearMoves.isSpear(stack)) return;
        if (!(((RenderLayer<?, ?>) (Object) this).getParentModel() instanceof HumanoidModel<?> model)) return;
        ModelPart part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        float tilt = CartoonAnimator.spearItemTilt(entity, part.xRot);
        if (Float.isNaN(tilt)) return;
        // turn about the hand, not the shoulder
        pose.translate(0F, HAND_OFFSET, 0F);
        pose.mulPose(Axis.XP.rotation(tilt));
        pose.translate(0F, -HAND_OFFSET, 0F);
    }
}
