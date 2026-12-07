package com.anankor.mod.flux;

import net.minecraft.server.level.ServerPlayer;

/**
 * Policy interface governing how a requested base Flux cost translates into
 * an effective charge (and optional future leakage) for a specific server player.
 */
@FunctionalInterface
public interface FluxConsumptionPolicy {
    /**
     * Neutral default policy that preserves the original requested cost with zero leakage calculation.
     */
    FluxConsumptionPolicy NEUTRAL = (player, context, refinementProvider) ->
            Calculation.exact(context.requestedBaseCost());

    Calculation calculate(
            ServerPlayer player,
            FluxUsageContext context,
            FluxRefinementProvider refinementProvider
    );

    /**
     * Result of cost evaluation prior to storage deduction.
     */
    record Calculation(float effectiveCharge, float leakedFlux) {
        public static Calculation exact(float charge) {
            return new Calculation(charge, 0.0f);
        }

        public boolean hasLeakage() {
            return Float.isFinite(leakedFlux) && leakedFlux > 0.0f;
        }
    }
}
