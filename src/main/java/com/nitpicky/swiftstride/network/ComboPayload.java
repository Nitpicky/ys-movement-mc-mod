package com.nitpicky.swiftstride.network;

import com.nitpicky.swiftstride.SwiftStride;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: the player started a sword combo step, swinging toward (dirX, dirZ). */
public record ComboPayload(int step, float dirX, float dirZ) implements CustomPacketPayload {
    public static final Type<ComboPayload> TYPE = new Type<>(SwiftStride.id("combo"));
    public static final StreamCodec<ByteBuf, ComboPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ComboPayload::step,
            ByteBufCodecs.FLOAT, ComboPayload::dirX,
            ByteBufCodecs.FLOAT, ComboPayload::dirZ,
            ComboPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
