package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Client-to-server request to activate the Fireball ability.
 * Contains no client-trusted gameplay values (direction, position, cost, and damage are resolved server-side).
 */
public record CastFireballPayload() implements CustomPacketPayload {
    public static final CastFireballPayload INSTANCE = new CastFireballPayload();

    public static final Type<CastFireballPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(anankor.MODID, "cast_fireball"));

    public static final StreamCodec<ByteBuf, CastFireballPayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
