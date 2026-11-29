package com.nitpicky.swiftstride;

import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Lets players walk up one-block ledges like stairs (config: stepAndJump.stepUp). Runs on both sides. */
public final class StepUp {
    private StepUp() {}

    /** Vanilla's step height is 0.6; this brings it to a full block. */
    private static final AttributeModifier MODIFIER = new AttributeModifier(SwiftStride.id("step_up"), 0.4,
            AttributeModifier.Operation.ADD_VALUE);

    public static void register(IEventBus bus) {
        bus.addListener(PlayerTickEvent.Pre.class, e -> apply(e.getEntity()));
    }

    private static void apply(Player player) {
        AttributeInstance step = player.getAttribute(Attributes.STEP_HEIGHT);
        if (step == null) return;
        boolean want = Config.SPEC.isLoaded() && Config.STEP_UP.get();
        boolean has = step.hasModifier(MODIFIER.id());
        if (want && !has) step.addTransientModifier(MODIFIER);
        else if (!want && has) step.removeModifier(MODIFIER.id());
    }
}
