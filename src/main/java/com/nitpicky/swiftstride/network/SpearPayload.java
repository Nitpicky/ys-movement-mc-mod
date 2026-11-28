package com.nitpicky.swiftstride.network;

import com.nitpicky.swiftstride.SwiftStride;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client to server: the spear loop entered a new phase.
 * {@code step} is the thrust number for THRUST, and for LANDED whether the press that led to
 * this dive was perfectly on the beat (1) or not (0). {@code targetId} is the vault/dive target.
 */
public record SpearPayload(int phase, int step, int targetId, float dirX, float dirZ) implements CustomPacketPayload {
    public static final Type<SpearPayload> TYPE = new Type<>(SwiftStride.id("spear"));
    public static final StreamCodec<ByteBuf, SpearPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SpearPayload::phase,
            ByteBufCodecs.VAR_INT, SpearPayload::step,
            ByteBufCodecs.VAR_INT, SpearPayload::targetId,
            ByteBufCodecs.FLOAT, SpearPayload::dirX,
            ByteBufCodecs.FLOAT, SpearPayload::dirZ,
            SpearPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
