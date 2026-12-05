package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Client-to-server notification that the player released the Radiant Lance charge key.
 * Server computes actual elapsed charge duration, Flux spent, scaling, and target hit.
 */
public record ReleaseRadiantLancePayload() implements CustomPacketPayload {
    public static final ReleaseRadiantLancePayload INSTANCE = new ReleaseRadiantLancePayload();

    public static final Type<ReleaseRadiantLancePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(anankor.MODID, "release_radiant_lance"));

    public static final StreamCodec<ByteBuf, ReleaseRadiantLancePayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
