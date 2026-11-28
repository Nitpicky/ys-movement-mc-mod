package com.nitpicky.swiftstride.network;

import com.nitpicky.swiftstride.SwiftStride;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: your perfect dodge triggered; show the time-slow screen effect. */
public record FlashMovePayload(int durationTicks) implements CustomPacketPayload {
    public static final Type<FlashMovePayload> TYPE = new Type<>(SwiftStride.id("flash_move"));
    public static final StreamCodec<ByteBuf, FlashMovePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FlashMovePayload::durationTicks,
            FlashMovePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
