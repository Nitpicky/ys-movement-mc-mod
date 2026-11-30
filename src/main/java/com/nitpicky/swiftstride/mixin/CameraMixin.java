package com.nitpicky.swiftstride.mixin;

import com.nitpicky.swiftstride.client.ActionCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Over-the-shoulder offset for the action camera, applied once vanilla has pulled the camera back. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Inject(method = "setup", at = @At("TAIL"))
    private void swiftstride$shoulder(BlockGetter level, Entity entity, boolean detached, boolean thirdPersonReverse,
                                      float partialTick, CallbackInfo ci) {
        Vec3 pos = ActionCamera.shoulderPosition((Camera) (Object) this, entity, partialTick);
        if (pos != null) setPosition(pos);
    }
}
