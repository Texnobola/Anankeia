package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server-to-client visual broadcast for rendering the curved Water Whip sweep for nearby players.
 * Purely visual; carries no authoritative targeting or damage data.
 */
public record WaterWhipVisualPayload(
        double originX,
        double originY,
        double originZ,
        float yawDegrees,
        float pitchDegrees
) implements CustomPacketPayload {
    public static final Type<WaterWhipVisualPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(anankor.MODID, "water_whip_visual"));

    public static final StreamCodec<ByteBuf, WaterWhipVisualPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, WaterWhipVisualPayload::originX,
            ByteBufCodecs.DOUBLE, WaterWhipVisualPayload::originY,
            ByteBufCodecs.DOUBLE, WaterWhipVisualPayload::originZ,
            ByteBufCodecs.FLOAT, WaterWhipVisualPayload::yawDegrees,
            ByteBufCodecs.FLOAT, WaterWhipVisualPayload::pitchDegrees,
            WaterWhipVisualPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
