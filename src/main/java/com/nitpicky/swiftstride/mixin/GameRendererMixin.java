package com.nitpicky.swiftstride.mixin;

import com.nitpicky.swiftstride.client.SmartCursor;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets the smart cursor pick a block once vanilla has done its own pick. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "pick(F)V", at = @At("TAIL"))
    private void swiftstride$smartCursor(float partialTick, CallbackInfo ci) {
        SmartCursor.refine(partialTick);
    }
}
