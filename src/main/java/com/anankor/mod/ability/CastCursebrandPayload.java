package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Client-to-server request to activate the Cursebrand ability.
 * Contains no client-trusted target IDs, damage, duration, or Flux values.
 */
public record CastCursebrandPayload() implements CustomPacketPayload {
    public static final CastCursebrandPayload INSTANCE = new CastCursebrandPayload();

    public static final Type<CastCursebrandPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(anankor.MODID, "cast_cursebrand"));

    public static final StreamCodec<ByteBuf, CastCursebrandPayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
