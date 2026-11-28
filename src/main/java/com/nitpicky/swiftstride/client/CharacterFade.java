package com.nitpicky.swiftstride.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nitpicky.swiftstride.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/**
 * Fades your own character out when the camera is pushed in close to it (against a wall,
 * in a tunnel), so it doesn't fill the screen.
 *
 * <p>The player model already renders with a translucent render type; vanilla just always
 * passes full alpha. We cancel the normal render and render again through a buffer wrapper
 * that scales every vertex's alpha.
 */
public final class CharacterFade {
    private CharacterFade() {}

    /** Below this camera distance (blocks) the character starts to fade. */
    private static final double FADE_START = 2.2;
    /** At this distance and below the character is at minimum opacity. */
    private static final double FADE_END = 0.8;
    private static final float MIN_ALPHA = 0.15F;

    private static boolean rerendering;

    public static void register(IEventBus bus) {
        // HIGH so we run before the roll animation listener (LOWEST); the roll still applies on
        // the re-render because that inner Pre event goes through normally.
        bus.addListener(EventPriority.HIGH, false, RenderPlayerEvent.Pre.class, CharacterFade::onRenderPre);
    }

    private static void onRenderPre(RenderPlayerEvent.Pre event) {
        if (rerendering || !ClientConfig.FADE_WHEN_CLOSE.get()) return;
        Minecraft mc = Minecraft.getInstance();
        if (!(event.getEntity() instanceof LocalPlayer player) || player != mc.player) return;
        if (!ActionCamera.isActive() || mc.options.getCameraType().isFirstPerson()) return;

        double distance = ActionCamera.cameraDistanceTo(player);
        if (distance >= FADE_START) return;
        float t = (float) Mth.clamp((distance - FADE_END) / (FADE_START - FADE_END), 0.0, 1.0);
        float alpha = MIN_ALPHA + (1F - MIN_ALPHA) * t;

        MultiBufferSource source = event.getMultiBufferSource();
        MultiBufferSource faded = type -> new AlphaScaledConsumer(source.getBuffer(type), alpha);

        event.setCanceled(true);
        rerendering = true;
        try {
            event.getRenderer().render((AbstractClientPlayer) player, 0F, event.getPartialTick(),
                    event.getPoseStack(), faded, event.getPackedLight());
        } finally {
            rerendering = false;
        }
    }

    /** Passes everything through, scaling the alpha of each vertex colour. */
    private record AlphaScaledConsumer(VertexConsumer delegate, float alpha) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            delegate.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alphaIn) {
            delegate.setColor(red, green, blue, Math.round(alphaIn * alpha));
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            delegate.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            delegate.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            delegate.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            delegate.setNormal(x, y, z);
            return this;
        }
    }
}
