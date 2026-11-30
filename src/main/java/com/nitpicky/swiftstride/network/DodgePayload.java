package com.nitpicky.swiftstride.network;

import com.nitpicky.swiftstride.SwiftStride;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: the player started a dodge roll in the given horizontal direction. */
public record DodgePayload(float dirX, float dirZ) implements CustomPacketPayload {
    public static final Type<DodgePayload> TYPE = new Type<>(SwiftStride.id("dodge"));
    public static final StreamCodec<ByteBuf, DodgePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, DodgePayload::dirX,
            ByteBufCodecs.FLOAT, DodgePayload::dirZ,
            DodgePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
