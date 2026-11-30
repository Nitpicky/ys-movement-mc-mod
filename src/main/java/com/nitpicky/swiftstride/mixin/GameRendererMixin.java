package com.nitpicky.swiftstride.mixin;

import com.nitpicky.swiftstride.client.ActionCamera;
import com.nitpicky.swiftstride.client.SmartCursor;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Whenever the game works out what you're looking at (every tick, and wherever else it does),
 * the player briefly looks from its eyes at the crosshair point; then the smart cursor refines it.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "pick(F)V", at = @At("HEAD"))
    private void swiftstride$aimAtCrosshair(float partialTick, CallbackInfo ci) {
        ActionCamera.beforePick(partialTick);
    }

    @Inject(method = "pick(F)V", at = @At("TAIL"))
    private void swiftstride$smartCursor(float partialTick, CallbackInfo ci) {
        ActionCamera.afterPick();
        SmartCursor.refine(partialTick);
    }
}
