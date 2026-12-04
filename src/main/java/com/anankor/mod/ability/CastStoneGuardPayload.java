package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Client-to-server request to activate the Stone Guard ability.
 * Contains no client-trusted state or damage values.
 */
public record CastStoneGuardPayload() implements CustomPacketPayload {
    public static final CastStoneGuardPayload INSTANCE = new CastStoneGuardPayload();

    public static final Type<CastStoneGuardPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(anankor.MODID, "cast_stone_guard"));

    public static final StreamCodec<ByteBuf, CastStoneGuardPayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
