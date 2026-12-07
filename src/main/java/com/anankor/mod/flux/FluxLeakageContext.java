package com.anankor.mod.flux;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Authoritative technical metadata for a Flux leakage event when a future
 * non-neutral policy produces wasted or dispersed Flux.
 *
 * <p>A future Environmental Flux system may consume this metadata through
 * {@link FluxLeakageSink} using {@code (level, position, leakedFlux)} once dispersal
 * and absorption rules are finalized.
 */
public record FluxLeakageContext(
        ServerPlayer sourcePlayer,
        ServerLevel level,
        Vec3 position,
        FluxUsageContext usageContext,
        float leakedFlux,
        EnvironmentalReception environmentalReception
) {
    public Identifier sourceId() {
        return usageContext.sourceId();
    }

    /**
     * Future classification indicating whether dispersed Flux is marked eligible for environmental reception.
     * Note: {@link #ACCEPTED} only reflects classification metadata; it does not imply an active
     * environmental reservoir currently exists or deposited any Flux.
     */
    public enum EnvironmentalReception {
        UNSPECIFIED,
        ACCEPTED,
        REJECTED
    }
}
