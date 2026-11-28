package com.nitpicky.swiftstride.client;

import com.nitpicky.swiftstride.network.ComboAnimPayload;
import com.nitpicky.swiftstride.network.DodgeAnimPayload;
import com.nitpicky.swiftstride.network.SpearAnimPayload;
import com.nitpicky.swiftstride.network.FlashMovePayload;

/** Handlers for server-to-client payloads. Runs on the client main thread. */
public final class ClientPayloads {
    private ClientPayloads() {}

    public static void onDodgeAnim(DodgeAnimPayload payload) {
        DodgeAnimations.start(payload.entityId(), payload.dirX(), payload.dirZ());
        SwordComboClient.stopAnim(payload.entityId());
    }

    public static void onSpearAnim(SpearAnimPayload payload) {
        SpearComboClient.setAnim(payload.entityId(), payload.phase(), payload.step());
    }

    public static void onComboAnim(ComboAnimPayload payload) {
        SwordComboClient.startAnim(payload.entityId(), payload.step());
    }

    public static void onFlashMove(FlashMovePayload payload) {
        FlashEffect.start(payload.durationTicks());
    }
}
