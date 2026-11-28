package com.nitpicky.swiftstride.network;

import com.nitpicky.swiftstride.SwiftStride;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: another player started a dodge roll, so play the roll animation for them. */
public record DodgeAnimPayload(int entityId, float dirX, float dirZ) implements CustomPacketPayload {
    public static final Type<DodgeAnimPayload> TYPE = new Type<>(SwiftStride.id("dodge_anim"));
    public static final StreamCodec<ByteBuf, DodgeAnimPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DodgeAnimPayload::entityId,
            ByteBufCodecs.FLOAT, DodgeAnimPayload::dirX,
            ByteBufCodecs.FLOAT, DodgeAnimPayload::dirZ,
            DodgeAnimPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
