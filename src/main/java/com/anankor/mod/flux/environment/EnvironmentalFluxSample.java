package com.anankor.mod.flux.environment;

import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Immutable result of querying Environmental Flux concentration at a world position.
 *
 * <p>Strictly separates data availability from the five established tiers:
 * an available sample holds exactly one non-null {@link EnvironmentalFluxConcentration},
 * whereas an unavailable sample holds {@code null} and never falls back to {@link EnvironmentalFluxConcentration#NORMAL}.
 */
public record EnvironmentalFluxSample(
        boolean available,
        @Nullable EnvironmentalFluxConcentration concentration
) {
    public static final EnvironmentalFluxSample UNAVAILABLE = new EnvironmentalFluxSample(false, null);

    public EnvironmentalFluxSample {
        if (available && concentration == null) {
            throw new IllegalArgumentException("Available EnvironmentalFluxSample must specify a concentration tier.");
        }
        if (!available && concentration != null) {
            throw new IllegalArgumentException("Unavailable EnvironmentalFluxSample must not specify a concentration tier.");
        }
    }

    public static EnvironmentalFluxSample unavailable() {
        return UNAVAILABLE;
    }

    public static EnvironmentalFluxSample of(@Nullable EnvironmentalFluxConcentration concentration) {
        if (concentration == null) {
            throw new IllegalArgumentException("EnvironmentalFluxSample.of requires a non-null concentration tier.");
        }
        return new EnvironmentalFluxSample(true, concentration);
    }

    public Optional<EnvironmentalFluxConcentration> concentrationOptional() {
        return Optional.ofNullable(concentration);
    }
}
