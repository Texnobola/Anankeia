package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Client-to-server request to activate the Chain Lightning ability.
 * Contains no client-trusted targets, direction, damage, or resource values.
 */
public record CastChainLightningPayload() implements CustomPacketPayload {
    public static final CastChainLightningPayload INSTANCE = new CastChainLightningPayload();

    public static final Type<CastChainLightningPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(anankor.MODID, "cast_chain_lightning"));

    public static final StreamCodec<ByteBuf, CastChainLightningPayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
