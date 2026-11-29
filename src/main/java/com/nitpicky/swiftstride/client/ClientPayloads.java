package com.nitpicky.swiftstride.client;

import com.nitpicky.swiftstride.network.DodgeAnimPayload;
import com.nitpicky.swiftstride.network.FlashMovePayload;

/** Handlers for server-to-client payloads. Runs on the client main thread. */
public final class ClientPayloads {
    private ClientPayloads() {}

    public static void onDodgeAnim(DodgeAnimPayload payload) {
        DodgeAnimations.start(payload.entityId(), payload.dirX(), payload.dirZ());
        for (java.util.function.IntConsumer l : com.nitpicky.swiftstride.api.SwiftStrideApi.dodgeAnimationListeners()) {
            l.accept(payload.entityId());
        }
    }

    public static void onFlashMove(FlashMovePayload payload) {
        FlashEffect.start(payload.durationTicks());
    }
}
