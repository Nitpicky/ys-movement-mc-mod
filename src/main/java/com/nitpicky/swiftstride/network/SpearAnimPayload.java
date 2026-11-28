package com.nitpicky.swiftstride.network;

import com.nitpicky.swiftstride.SwiftStride;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: another player's spear loop entered a new phase, so animate it. */
public record SpearAnimPayload(int entityId, int phase, int step) implements CustomPacketPayload {
    public static final Type<SpearAnimPayload> TYPE = new Type<>(SwiftStride.id("spear_anim"));
    public static final StreamCodec<ByteBuf, SpearAnimPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SpearAnimPayload::entityId,
            ByteBufCodecs.VAR_INT, SpearAnimPayload::phase,
            ByteBufCodecs.VAR_INT, SpearAnimPayload::step,
            SpearAnimPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
