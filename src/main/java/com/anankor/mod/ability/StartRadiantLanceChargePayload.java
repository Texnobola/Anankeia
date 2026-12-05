package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Client-to-server request to begin charging the Radiant Lance ability.
 * Contains no client-trusted charge duration, damage, target, or resource values.
 */
public record StartRadiantLanceChargePayload() implements CustomPacketPayload {
    public static final StartRadiantLanceChargePayload INSTANCE = new StartRadiantLanceChargePayload();

    public static final Type<StartRadiantLanceChargePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(anankor.MODID, "start_radiant_lance_charge"));

    public static final StreamCodec<ByteBuf, StartRadiantLanceChargePayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
