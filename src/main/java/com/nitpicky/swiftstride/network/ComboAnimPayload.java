package com.nitpicky.swiftstride.network;

import com.nitpicky.swiftstride.SwiftStride;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: another player started a sword combo step, so animate it. */
public record ComboAnimPayload(int entityId, int step) implements CustomPacketPayload {
    public static final Type<ComboAnimPayload> TYPE = new Type<>(SwiftStride.id("combo_anim"));
    public static final StreamCodec<ByteBuf, ComboAnimPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ComboAnimPayload::entityId,
            ByteBufCodecs.VAR_INT, ComboAnimPayload::step,
            ComboAnimPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
