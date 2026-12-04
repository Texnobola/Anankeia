package com.anankor.mod.flux;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/**
 * Persistent Flux resource state stored on a player.
 * Separates base maximum Flux (progression) and bonus maximum Flux (modifiers).
 */
public record PlayerFluxData(float currentFlux, float baseMaxFlux, float bonusMaxFlux) {
    public static final float DEFAULT_BASE_MAX_FLUX = 100.0f;
    public static final PlayerFluxData DEFAULT =
            new PlayerFluxData(DEFAULT_BASE_MAX_FLUX, DEFAULT_BASE_MAX_FLUX, 0.0f);

    public static final MapCodec<PlayerFluxData> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.FLOAT.optionalFieldOf("current_flux", DEFAULT_BASE_MAX_FLUX)
                            .forGetter(PlayerFluxData::currentFlux),
                    Codec.FLOAT.optionalFieldOf("base_max_flux", DEFAULT_BASE_MAX_FLUX)
                            .forGetter(PlayerFluxData::baseMaxFlux),
                    Codec.FLOAT.optionalFieldOf("bonus_max_flux", 0.0f)
                            .forGetter(PlayerFluxData::bonusMaxFlux)
            ).apply(instance, PlayerFluxData::new)
    );

    public static final StreamCodec<ByteBuf, PlayerFluxData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT,
            PlayerFluxData::currentFlux,
            ByteBufCodecs.FLOAT,
            PlayerFluxData::baseMaxFlux,
            ByteBufCodecs.FLOAT,
            PlayerFluxData::bonusMaxFlux,
            PlayerFluxData::new
    );

    public PlayerFluxData {
        baseMaxFlux = Float.isFinite(baseMaxFlux) ? Math.max(0.0f, baseMaxFlux) : DEFAULT_BASE_MAX_FLUX;
        bonusMaxFlux = Float.isFinite(bonusMaxFlux) ? bonusMaxFlux : 0.0f;
        float effectiveMax = computeEffectiveMax(baseMaxFlux, bonusMaxFlux);
        currentFlux = Float.isFinite(currentFlux) ? Mth.clamp(currentFlux, 0.0f, effectiveMax) : 0.0f;
    }

    public float maxFlux() {
        return computeEffectiveMax(baseMaxFlux, bonusMaxFlux);
    }

    public boolean isFull() {
        return currentFlux >= maxFlux();
    }

    public PlayerFluxData withCurrentFlux(float newCurrentFlux) {
        return new PlayerFluxData(newCurrentFlux, baseMaxFlux, bonusMaxFlux);
    }

    public PlayerFluxData withBaseMaxFlux(float newBaseMaxFlux) {
        return new PlayerFluxData(currentFlux, newBaseMaxFlux, bonusMaxFlux);
    }

    public PlayerFluxData withBonusMaxFlux(float newBonusMaxFlux) {
        return new PlayerFluxData(currentFlux, baseMaxFlux, newBonusMaxFlux);
    }

    private static float computeEffectiveMax(float base, float bonus) {
        double sum = (double) base + (double) bonus;
        if (!Double.isFinite(sum) || sum <= 0.0) {
            return 0.0f;
        }
        return sum >= Float.MAX_VALUE ? Float.MAX_VALUE : (float) sum;
    }
}
