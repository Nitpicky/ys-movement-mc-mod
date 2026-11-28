package com.nitpicky.swiftstride.network;

import com.nitpicky.swiftstride.SwiftStride;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: the player used an air jump (resets fall distance, plays effects). */
public record DoubleJumpPayload() implements CustomPacketPayload {
    public static final DoubleJumpPayload INSTANCE = new DoubleJumpPayload();
    public static final Type<DoubleJumpPayload> TYPE = new Type<>(SwiftStride.id("double_jump"));
    public static final StreamCodec<ByteBuf, DoubleJumpPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
