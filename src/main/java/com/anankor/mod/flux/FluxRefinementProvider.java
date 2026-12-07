package com.anankor.mod.flux;

import net.minecraft.server.level.ServerPlayer;

/**
 * Extension point allowing a future refinement system to expose player-specific
 * Flux usage efficiency data without hardcoding unfinalized levels, formulas,
 * or capacity coupling.
 */
@FunctionalInterface
public interface FluxRefinementProvider {
    /**
     * Default unconfigured provider indicating no refinement rules are active.
     */
    FluxRefinementProvider NEUTRAL = (player, context) -> FluxEfficiencyProfile.NEUTRAL;

    FluxEfficiencyProfile getEfficiencyProfile(ServerPlayer player, FluxUsageContext context);

    /**
     * Snapshot of player efficiency data supplied to consumption policies.
     * When {@code configured} is {@code false}, consumers must behave neutrally
     * without assuming any illustrative waste percentage.
     */
    record FluxEfficiencyProfile(boolean configured, float wasteFactor) {
        public static final FluxEfficiencyProfile NEUTRAL = new FluxEfficiencyProfile(false, 0.0f);

        public FluxEfficiencyProfile {
            if (!configured || !Float.isFinite(wasteFactor) || wasteFactor < 0.0f) {
                wasteFactor = 0.0f;
            }
        }
    }
}
