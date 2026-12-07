package com.anankor.mod.flux.environment;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Authoritative server-side facade for querying Environmental Flux concentration.
 *
 * <p>Keeps Environmental Flux strictly isolated from Personal Flux storage, generation,
 * consumption, and Nature assignments, and returns {@link EnvironmentalFluxSample#unavailable()}
 * whenever called from client-side levels, with invalid arguments, or with no active provider.
 */
public final class EnvironmentalFluxService {
    private static volatile EnvironmentalFluxProvider provider = EnvironmentalFluxProvider.UNCONFIGURED;

    private EnvironmentalFluxService() {
    }

    /**
     * Configures the active server-side Environmental Flux provider without exposing
     * mutable internal provider references to external callers.
     */
    public static void setProvider(EnvironmentalFluxProvider newProvider) {
        provider = Objects.requireNonNull(newProvider, "provider");
    }

    /**
     * Restores the neutral {@link EnvironmentalFluxProvider#UNCONFIGURED} provider.
     */
    public static void resetProvider() {
        provider = EnvironmentalFluxProvider.UNCONFIGURED;
    }

    public static boolean isConfigured() {
        return provider != EnvironmentalFluxProvider.UNCONFIGURED;
    }

    /**
     * Queries Environmental Flux concentration using the active provider on a {@link ServerLevel}.
     */
    public static EnvironmentalFluxSample queryConcentration(@Nullable ServerLevel level, @Nullable BlockPos pos) {
        return queryConcentration(level, pos, provider);
    }

    /**
     * Level-safe server-authoritative query overload. Client-side or null levels always return
     * {@link EnvironmentalFluxSample#unavailable()} without fabricating environmental data.
     */
    public static EnvironmentalFluxSample queryConcentration(@Nullable Level level, @Nullable BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel) || level.isClientSide()) {
            return EnvironmentalFluxSample.unavailable();
        }
        return queryConcentration(serverLevel, pos, provider);
    }

    /**
     * Evaluates an Environmental Flux query against an explicit provider on the server.
     * Passes an immutable {@link BlockPos} and coerces null provider responses to unavailable.
     */
    public static EnvironmentalFluxSample queryConcentration(
            @Nullable ServerLevel level,
            @Nullable BlockPos pos,
            @Nullable EnvironmentalFluxProvider activeProvider
    ) {
        if (level == null || pos == null || level.isClientSide() || activeProvider == null) {
            return EnvironmentalFluxSample.unavailable();
        }
        EnvironmentalFluxSample sample = activeProvider.getConcentration(level, pos.immutable());
        return sample != null ? sample : EnvironmentalFluxSample.unavailable();
    }
}
