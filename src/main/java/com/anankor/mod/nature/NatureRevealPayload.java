package com.anankor.mod.nature;

import com.anankor.mod.anankor;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server-to-client signal indicating that the receiving player's Nature
 * was just assigned for the first time and the reveal screen should be shown.
 */
public record NatureRevealPayload() implements CustomPacketPayload {
    public static final NatureRevealPayload INSTANCE = new NatureRevealPayload();

    public static final Type<NatureRevealPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(anankor.MODID, "nature_reveal"));

    public static final StreamCodec<ByteBuf, NatureRevealPayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
