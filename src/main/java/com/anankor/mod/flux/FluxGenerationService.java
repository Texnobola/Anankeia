package com.anankor.mod.flux;

import net.minecraft.server.level.ServerPlayer;

/**
 * Authoritative server-side service governing personal Flux passive generation.
 *
 * <p>Personal Flux generation depends strictly on the player's own effective generation
 * rate rather than pool capacity, current Flux, or ambient environmental Flux.
 */
public final class FluxGenerationService {
    public static final int DEFAULT_TICK_INTERVAL = 5;
    public static final int TICKS_PER_SECOND = 20;

    private FluxGenerationService() {
    }

    /**
     * Executes scheduled passive personal Flux generation on a server tick.
     * Avoids per-player timers by evaluating at fixed {@link #DEFAULT_TICK_INTERVAL} ticks.
     *
     * @return the actual amount of Flux added during this tick.
     */
    public static float tickPassiveGeneration(ServerPlayer player) {
        if (player.level().isClientSide() || !player.isAlive()
                || player.tickCount <= 0
                || player.tickCount % DEFAULT_TICK_INTERVAL != 0) {
            return 0.0f;
        }
        return applyGenerationForTicks(player, DEFAULT_TICK_INTERVAL);
    }

    /**
     * Applies personal Flux generation for an explicit elapsed tick count on the server.
     * Useful for progression hooks and deterministic simulation without client execution.
     *
     * @return the actual amount of Flux added, clamped cleanly at maximum capacity.
     */
    public static float applyGenerationForTicks(ServerPlayer player, int elapsedTicks) {
        if (player.level().isClientSide() || !player.isAlive() || elapsedTicks <= 0) {
            return 0.0f;
        }

        PlayerFluxData data = FluxApi.getData(player);
        if (data.isFull()) {
            return 0.0f;
        }

        float amount = calculateGenerationForTicks(data, elapsedTicks);
        if (amount <= 0.0f) {
            return 0.0f;
        }
        return FluxApi.addFlux(player, amount);
    }

    /**
     * Pure calculation of personal Flux generated over {@code elapsedTicks}.
     * Rejects non-positive ticks and invalid or non-finite effective rates.
     */
    public static float calculateGenerationForTicks(PlayerFluxData data, int elapsedTicks) {
        if (elapsedTicks <= 0) {
            return 0.0f;
        }

        float ratePerSecond = data.effectiveGenerationPerSecond();
        if (!Float.isFinite(ratePerSecond) || ratePerSecond <= 0.0f) {
            return 0.0f;
        }

        double generated = (double) ratePerSecond * ((double) elapsedTicks / (double) TICKS_PER_SECOND);
        if (!Double.isFinite(generated) || generated <= 0.0) {
            return 0.0f;
        }
        return generated >= Float.MAX_VALUE ? Float.MAX_VALUE : (float) generated;
    }
}
