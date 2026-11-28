package com.nitpicky.swiftstride.client;

import com.nitpicky.swiftstride.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Screen tint and field-of-view pulse while a perfect dodge's time slow is active. */
public final class FlashEffect {
    private FlashEffect() {}

    private static long startTick = Long.MIN_VALUE / 2;
    private static int duration;

    public static void register(IEventBus bus) {
        bus.addListener(FlashEffect::onFov);
        bus.addListener(FlashEffect::onRenderGui);
    }

    public static void start(int durationTicks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        startTick = mc.level.getGameTime();
        duration = Math.max(1, durationTicks);
    }

    /** 0 when inactive, otherwise seconds-ish age in ticks. Returns -1 when inactive. */
    private static float age(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return -1F;
        float age = (mc.level.getGameTime() - startTick) + partialTick;
        return age >= 0 && age < duration ? age : -1F;
    }

    private static void onFov(ViewportEvent.ComputeFov event) {
        if (!ClientConfig.FLASH_SCREEN_EFFECT.get()) return;
        float age = age((float) event.getPartialTick());
        if (age < 0) return;
        // Quick punch-in over the first few ticks, then ease back out.
        float punch = age < 3F ? age / 3F : Math.max(0F, 1F - (age - 3F) / 10F);
        event.setFOV(event.getFOV() * (1.0 - 0.08 * punch));
    }

    private static void onRenderGui(RenderGuiEvent.Post event) {
        if (!ClientConfig.FLASH_SCREEN_EFFECT.get()) return;
        float age = age(event.getPartialTick().getGameTimeDeltaPartialTick(true));
        if (age < 0) return;
        float fadeIn = Mth.clamp(age / 2F, 0F, 1F);
        float fadeOut = Mth.clamp((duration - age) / 10F, 0F, 1F);
        int alpha = (int) (0x38 * Math.min(fadeIn, fadeOut));
        if (alpha <= 0) return;
        int color = (alpha << 24) | 0x5078D0;
        event.getGuiGraphics().fill(0, 0, event.getGuiGraphics().guiWidth(), event.getGuiGraphics().guiHeight(), color);
    }
}
