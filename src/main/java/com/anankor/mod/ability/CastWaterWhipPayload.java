package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Client-to-server request to activate the Water Whip ability.
 * Contains no client-trusted gameplay values.
 */
public record CastWaterWhipPayload() implements CustomPacketPayload {
    public static final CastWaterWhipPayload INSTANCE = new CastWaterWhipPayload();

    public static final Type<CastWaterWhipPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(anankor.MODID, "cast_water_whip"));

    public static final StreamCodec<ByteBuf, CastWaterWhipPayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
