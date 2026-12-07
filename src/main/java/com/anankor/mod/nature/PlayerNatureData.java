package com.anankor.mod.nature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Persistent Nature data stored on a player.
 * Backed by an immutable list to support multiple Natures in the future.
 */
public record PlayerNatureData(List<Nature> natures) {
    public static final PlayerNatureData EMPTY = new PlayerNatureData(List.of());

    private static final Codec<Nature> NATURE_CODEC = Codec.STRING.comapFlatMap(
            id -> {
                for (Nature nature : Nature.values()) {
                    if (nature.getId().equals(id)) {
                        return DataResult.success(nature);
                    }
                }
                return DataResult.error(() -> "Unknown Nature id: " + id);
            },
            Nature::getId
    );

    public static final MapCodec<PlayerNatureData> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    NATURE_CODEC.listOf()
                            .optionalFieldOf("natures", List.of())
                            .forGetter(PlayerNatureData::natures)
            ).apply(instance, PlayerNatureData::new)
    );

    private static final StreamCodec<ByteBuf, Nature> NATURE_STREAM_CODEC =
            ByteBufCodecs.idMapper(index -> {
                Nature[] values = Nature.values();
                if (index < 0 || index >= values.length) {
                    throw new IllegalArgumentException("Unknown Nature ordinal: " + index);
                }
                return values[index];
            }, Nature::ordinal);

    public static final StreamCodec<ByteBuf, PlayerNatureData> STREAM_CODEC =
            StreamCodec.composite(
                    NATURE_STREAM_CODEC.apply(ByteBufCodecs.list()),
                    PlayerNatureData::natures,
                    PlayerNatureData::new
            );

    public PlayerNatureData {
        natures = List.copyOf(natures);
    }

    public static PlayerNatureData of(Nature nature) {
        return new PlayerNatureData(List.of(nature));
    }

    public boolean hasNature() {
        return !natures.isEmpty();
    }

    public Optional<Nature> primaryNature() {
        return natures.isEmpty() ? Optional.empty() : Optional.of(natures.getFirst());
    }
}
