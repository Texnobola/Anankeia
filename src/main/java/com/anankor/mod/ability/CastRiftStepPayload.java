package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Client-to-server request to activate the Rift Step ability.
 * Contains no client-trusted destination, direction, or resource values.
 */
public record CastRiftStepPayload() implements CustomPacketPayload {
    public static final CastRiftStepPayload INSTANCE = new CastRiftStepPayload();

    public static final Type<CastRiftStepPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(anankor.MODID, "cast_rift_step"));

    public static final StreamCodec<ByteBuf, CastRiftStepPayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
