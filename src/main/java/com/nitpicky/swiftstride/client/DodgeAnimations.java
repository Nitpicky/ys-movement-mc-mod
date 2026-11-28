package com.nitpicky.swiftstride.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nitpicky.swiftstride.ClientConfig;
import com.nitpicky.swiftstride.Config;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Quaternionf;

/** Spins player models through a forward roll while they dodge. */
public final class DodgeAnimations {
    private DodgeAnimations() {}

    private record Roll(long startTick, float dirX, float dirZ, boolean inAir) {}

    private static final Int2ObjectOpenHashMap<Roll> ROLLS = new Int2ObjectOpenHashMap<>();
    /** Entity ids whose pose stack we pushed in Pre and must pop in Post. */
    private static final IntOpenHashSet PUSHED = new IntOpenHashSet();

    public static void register(IEventBus bus) {
        // Lowest priority and skip cancelled events, so Post is guaranteed to follow our push.
        bus.addListener(EventPriority.LOWEST, false, RenderPlayerEvent.Pre.class, DodgeAnimations::onRenderPre);
        bus.addListener(EventPriority.HIGHEST, true, RenderPlayerEvent.Post.class, DodgeAnimations::onRenderPost);
        bus.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            ROLLS.clear();
            PUSHED.clear();
        });
    }

    public static void start(int entityId, float dirX, float dirZ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var entity = mc.level.getEntity(entityId);
        boolean inAir = entity != null && !entity.onGround();
        ROLLS.put(entityId, new Roll(mc.level.getGameTime(), dirX, dirZ, inAir));
    }

    /** Roll progress 0..1 for this player, or -1 when not rolling. Drops finished rolls. */
    public static float rollProgress(Player player, float partialTick) {
        Roll roll = ROLLS.get(player.getId());
        if (roll == null) return -1F;
        float duration = Math.max(1, Config.DODGE_TICKS.get());
        float progress = ((player.level().getGameTime() - roll.startTick()) + partialTick) / duration;
        if (progress >= 1F || progress < 0F) {
            ROLLS.remove(player.getId());
            return -1F;
        }
        return progress;
    }

    public static boolean rollStartedInAir(Player player) {
        Roll roll = ROLLS.get(player.getId());
        return roll != null && roll.inAir();
    }

    private static void onRenderPre(RenderPlayerEvent.Pre event) {
        if (!ClientConfig.ROLL_ANIMATION.get() || ClientConfig.CARTOON_ANIMATIONS.get()) return;
        Player player = event.getEntity();
        Roll roll = ROLLS.get(player.getId());
        if (roll == null) return;

        float duration = Math.max(1, Config.DODGE_TICKS.get());
        float age = (player.level().getGameTime() - roll.startTick()) + event.getPartialTick();
        float progress = age / duration;
        if (progress >= 1F || progress < 0F) {
            ROLLS.remove(player.getId());
            return;
        }
        // Ease out so the roll snaps through the first half.
        float eased = 1F - (1F - progress) * (1F - progress);
        float angle = eased * (float) (Math.PI * 2.0);

        // Axis = up x direction, so the top of the model tips toward the roll direction.
        float ax = roll.dirZ();
        float az = -roll.dirX();
        float len = (float) Math.sqrt(ax * ax + az * az);
        if (len < 1.0E-4F) return;

        PoseStack pose = event.getPoseStack();
        float half = player.getBbHeight() * 0.5F;
        pose.pushPose();
        pose.translate(0F, half, 0F);
        pose.mulPose(new Quaternionf().rotationAxis(angle, ax / len, 0F, az / len));
        pose.translate(0F, -half, 0F);
        PUSHED.add(player.getId());
    }

    private static void onRenderPost(RenderPlayerEvent.Post event) {
        if (PUSHED.remove(event.getEntity().getId())) {
            event.getPoseStack().popPose();
        }
    }
}
