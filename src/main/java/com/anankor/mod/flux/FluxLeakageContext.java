package com.anankor.mod.flux;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Authoritative technical metadata for a Flux leakage event when a future
 * non-neutral policy produces wasted or dispersed Flux.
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
     * Future classification indicating whether the local environment absorbs dispersed Flux.
     */
    public enum EnvironmentalReception {
        UNSPECIFIED,
        ACCEPTED,
        REJECTED
    }
}
