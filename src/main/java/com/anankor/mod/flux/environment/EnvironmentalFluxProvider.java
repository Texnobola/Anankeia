package com.anankor.mod.flux.environment;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Replaceable spatial query strategy supplying {@link EnvironmentalFluxSample} values
 * for a server dimension and block position.
 *
 * <p>The spatial granularity and underlying storage model (for example region fields,
 * reservoir volumes, replenishment, depletion, or Suffocated Flux state) remain intentionally
 * behind this interface until canon mechanics are finalized.
 */
@FunctionalInterface
public interface EnvironmentalFluxProvider {
    /**
     * Neutral unconfigured provider used when no Environmental Flux simulation is active.
     * Always reports {@link EnvironmentalFluxSample#unavailable()} rather than assuming {@code NORMAL}.
     */
    EnvironmentalFluxProvider UNCONFIGURED = (level, pos) -> EnvironmentalFluxSample.unavailable();

    EnvironmentalFluxSample getConcentration(ServerLevel level, BlockPos pos);
}
