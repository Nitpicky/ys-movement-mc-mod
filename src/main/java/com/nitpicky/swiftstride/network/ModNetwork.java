package com.nitpicky.swiftstride.network;

import com.nitpicky.swiftstride.server.ComboServer;
import com.nitpicky.swiftstride.server.DodgeServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetwork {
    private ModNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");

        registrar.playToServer(DodgePayload.TYPE, DodgePayload.CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) {
                DodgeServer.onDodge(player, payload.dirX(), payload.dirZ());
            }
        });
        registrar.playToServer(ComboPayload.TYPE, ComboPayload.CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) {
                ComboServer.onCombo(player, payload.dirX(), payload.dirZ());
            }
        });
        registrar.playToServer(SpearPayload.TYPE, SpearPayload.CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) {
                com.nitpicky.swiftstride.server.SpearServer.onPhase(player, payload.phase(), payload.step(),
                        payload.targetId(), payload.dirX(), payload.dirZ());
            }
        });
        registrar.playToServer(DoubleJumpPayload.TYPE, DoubleJumpPayload.CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) {
                DodgeServer.onDoubleJump(player);
            }
        });

        // Client handlers are called through lambdas so the client classes are only loaded on the client.
        registrar.playToClient(DodgeAnimPayload.TYPE, DodgeAnimPayload.CODEC,
                (payload, ctx) -> com.nitpicky.swiftstride.client.ClientPayloads.onDodgeAnim(payload));
        registrar.playToClient(ComboAnimPayload.TYPE, ComboAnimPayload.CODEC,
                (payload, ctx) -> com.nitpicky.swiftstride.client.ClientPayloads.onComboAnim(payload));
        registrar.playToClient(SpearAnimPayload.TYPE, SpearAnimPayload.CODEC,
                (payload, ctx) -> com.nitpicky.swiftstride.client.ClientPayloads.onSpearAnim(payload));
        registrar.playToClient(FlashMovePayload.TYPE, FlashMovePayload.CODEC,
                (payload, ctx) -> com.nitpicky.swiftstride.client.ClientPayloads.onFlashMove(payload));
    }
}
