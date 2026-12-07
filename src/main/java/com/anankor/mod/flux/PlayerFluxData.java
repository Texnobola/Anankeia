package com.anankor.mod.flux;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/**
 * Persistent personal Flux resource state stored on a player.
 * Keeps storage capacity ({@code baseMaxFlux}, {@code bonusMaxFlux}) and passive
 * generation rate ({@code baseGenerationPerSecond}, {@code bonusGenerationPerSecond})
 * completely independent, while preserving compatibility with legacy saves lacking generation fields.
 */
public record PlayerFluxData(
        float currentFlux,
        float baseMaxFlux,
        float bonusMaxFlux,
        float baseGenerationPerSecond,
        float bonusGenerationPerSecond
) {
    public static final float DEFAULT_BASE_MAX_FLUX = 100.0f;

    /**
     * Transitional implementation default matching prior behavior.
     * Not a universal canon limit; individual players may hold distinct rates.
     */
    public static final float DEFAULT_BASE_GENERATION_PER_SECOND = 5.0f;

    public static final PlayerFluxData DEFAULT = new PlayerFluxData(
            DEFAULT_BASE_MAX_FLUX,
            DEFAULT_BASE_MAX_FLUX,
            0.0f,
            DEFAULT_BASE_GENERATION_PER_SECOND,
            0.0f
    );

    public static final MapCodec<PlayerFluxData> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.FLOAT.optionalFieldOf("current_flux", DEFAULT_BASE_MAX_FLUX)
                            .forGetter(PlayerFluxData::currentFlux),
                    Codec.FLOAT.optionalFieldOf("base_max_flux", DEFAULT_BASE_MAX_FLUX)
                            .forGetter(PlayerFluxData::baseMaxFlux),
                    Codec.FLOAT.optionalFieldOf("bonus_max_flux", 0.0f)
                            .forGetter(PlayerFluxData::bonusMaxFlux),
                    Codec.FLOAT.optionalFieldOf("base_generation_per_second", DEFAULT_BASE_GENERATION_PER_SECOND)
                            .forGetter(PlayerFluxData::baseGenerationPerSecond),
                    Codec.FLOAT.optionalFieldOf("bonus_generation_per_second", 0.0f)
                            .forGetter(PlayerFluxData::bonusGenerationPerSecond)
            ).apply(instance, PlayerFluxData::new)
    );

    public static final StreamCodec<ByteBuf, PlayerFluxData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT,
            PlayerFluxData::currentFlux,
            ByteBufCodecs.FLOAT,
            PlayerFluxData::baseMaxFlux,
            ByteBufCodecs.FLOAT,
            PlayerFluxData::bonusMaxFlux,
            ByteBufCodecs.FLOAT,
            PlayerFluxData::baseGenerationPerSecond,
            ByteBufCodecs.FLOAT,
            PlayerFluxData::bonusGenerationPerSecond,
            PlayerFluxData::new
    );

    /**
     * Legacy-compatible 3-argument constructor defaulting generation to
     * {@link #DEFAULT_BASE_GENERATION_PER_SECOND} with zero bonus generation.
     */
    public PlayerFluxData(float currentFlux, float baseMaxFlux, float bonusMaxFlux) {
        this(currentFlux, baseMaxFlux, bonusMaxFlux, DEFAULT_BASE_GENERATION_PER_SECOND, 0.0f);
    }

    public PlayerFluxData {
        baseMaxFlux = Float.isFinite(baseMaxFlux) ? Math.max(0.0f, baseMaxFlux) : DEFAULT_BASE_MAX_FLUX;
        bonusMaxFlux = Float.isFinite(bonusMaxFlux) ? bonusMaxFlux : 0.0f;
        float effectiveMax = computeNonNegativeSum(baseMaxFlux, bonusMaxFlux);
        currentFlux = Float.isFinite(currentFlux) ? Mth.clamp(currentFlux, 0.0f, effectiveMax) : 0.0f;
        baseGenerationPerSecond = Float.isFinite(baseGenerationPerSecond)
                ? Math.max(0.0f, baseGenerationPerSecond)
                : DEFAULT_BASE_GENERATION_PER_SECOND;
        bonusGenerationPerSecond = Float.isFinite(bonusGenerationPerSecond) ? bonusGenerationPerSecond : 0.0f;
    }

    public float maxFlux() {
        return computeNonNegativeSum(baseMaxFlux, bonusMaxFlux);
    }

    public float effectiveGenerationPerSecond() {
        return computeNonNegativeSum(baseGenerationPerSecond, bonusGenerationPerSecond);
    }

    public boolean isFull() {
        return currentFlux >= maxFlux();
    }

    public PlayerFluxData withCurrentFlux(float newCurrentFlux) {
        return new PlayerFluxData(
                newCurrentFlux,
                baseMaxFlux,
                bonusMaxFlux,
                baseGenerationPerSecond,
                bonusGenerationPerSecond
        );
    }

    public PlayerFluxData withBaseMaxFlux(float newBaseMaxFlux) {
        return new PlayerFluxData(
                currentFlux,
                newBaseMaxFlux,
                bonusMaxFlux,
                baseGenerationPerSecond,
                bonusGenerationPerSecond
        );
    }

    public PlayerFluxData withBonusMaxFlux(float newBonusMaxFlux) {
        return new PlayerFluxData(
                currentFlux,
                baseMaxFlux,
                newBonusMaxFlux,
                baseGenerationPerSecond,
                bonusGenerationPerSecond
        );
    }

    public PlayerFluxData withBaseGenerationPerSecond(float newBaseGenerationPerSecond) {
        return new PlayerFluxData(
                currentFlux,
                baseMaxFlux,
                bonusMaxFlux,
                newBaseGenerationPerSecond,
                bonusGenerationPerSecond
        );
    }

    public PlayerFluxData withBonusGenerationPerSecond(float newBonusGenerationPerSecond) {
        return new PlayerFluxData(
                currentFlux,
                baseMaxFlux,
                bonusMaxFlux,
                baseGenerationPerSecond,
                newBonusGenerationPerSecond
        );
    }

    private static float computeNonNegativeSum(float base, float bonus) {
        double sum = (double) base + (double) bonus;
        if (!Double.isFinite(sum) || sum <= 0.0) {
            return 0.0f;
        }
        return sum >= Float.MAX_VALUE ? Float.MAX_VALUE : (float) sum;
    }
}
