package com.anankor.mod.flux;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Public API for querying, consuming, restoring, and modifying player Flux
 * storage capacity and passive generation rate.
 *
 * <p>Note on future efficiency integration: usage efficiency/leakage concerns waste
 * during Flux expenditure and belongs at a dedicated consumption-modifier extension point
 * rather than in passive generation rate calculations.
 */
public final class FluxApi {
    private FluxApi() {
    }

    public static PlayerFluxData getData(Player player) {
        return player.getData(FluxAttachments.PLAYER_FLUX);
    }

    public static float getCurrentFlux(Player player) {
        return getData(player).currentFlux();
    }

    public static float getMaxFlux(Player player) {
        return getData(player).maxFlux();
    }

    public static float getBaseMaxFlux(Player player) {
        return getData(player).baseMaxFlux();
    }

    public static float getBonusMaxFlux(Player player) {
        return getData(player).bonusMaxFlux();
    }

    public static float getBaseGenerationPerSecond(Player player) {
        return getData(player).baseGenerationPerSecond();
    }

    public static float getBonusGenerationPerSecond(Player player) {
        return getData(player).bonusGenerationPerSecond();
    }

    public static float getEffectiveGenerationPerSecond(Player player) {
        return getData(player).effectiveGenerationPerSecond();
    }

    public static boolean hasFlux(Player player, float amount) {
        return Float.isFinite(amount) && amount >= 0.0f && getCurrentFlux(player) >= amount;
    }

    /**
     * Authoritatively checks and consumes Flux on the server with no overdraft allowed.
     *
     * @return true if the player had enough Flux and it was deducted.
     */
    public static boolean consumeFlux(ServerPlayer player, float amount) {
        if (!Float.isFinite(amount) || amount < 0.0f) {
            return false;
        }
        if (amount == 0.0f) {
            return true;
        }
        PlayerFluxData current = getData(player);
        if (current.currentFlux() < amount) {
            return false;
        }
        player.setData(FluxAttachments.PLAYER_FLUX, current.withCurrentFlux(current.currentFlux() - amount));
        return true;
    }

    /**
     * Restores Flux on the server, clamped to the player's maximum Flux.
     *
     * @return the actual amount of Flux added.
     */
    public static float addFlux(ServerPlayer player, float amount) {
        if (!Float.isFinite(amount) || amount <= 0.0f) {
            return 0.0f;
        }
        PlayerFluxData current = getData(player);
        float max = current.maxFlux();
        if (current.currentFlux() >= max) {
            return 0.0f;
        }
        float nextFlux = (float) Math.min(max, (double) current.currentFlux() + (double) amount);
        PlayerFluxData updated = current.withCurrentFlux(nextFlux);
        if (updated.currentFlux() <= current.currentFlux()) {
            return 0.0f;
        }
        player.setData(FluxAttachments.PLAYER_FLUX, updated);
        return updated.currentFlux() - current.currentFlux();
    }

    public static void setCurrentFlux(ServerPlayer player, float amount) {
        if (!Float.isFinite(amount)) {
            return;
        }
        PlayerFluxData current = getData(player);
        PlayerFluxData updated = current.withCurrentFlux(amount);
        if (!updated.equals(current)) {
            player.setData(FluxAttachments.PLAYER_FLUX, updated);
        }
    }

    public static void setBaseMaxFlux(ServerPlayer player, float baseMaxFlux) {
        if (!Float.isFinite(baseMaxFlux) || baseMaxFlux < 0.0f) {
            return;
        }
        PlayerFluxData current = getData(player);
        PlayerFluxData updated = current.withBaseMaxFlux(baseMaxFlux);
        if (!updated.equals(current)) {
            player.setData(FluxAttachments.PLAYER_FLUX, updated);
        }
    }

    public static void setBonusMaxFlux(ServerPlayer player, float bonusMaxFlux) {
        if (!Float.isFinite(bonusMaxFlux)) {
            return;
        }
        PlayerFluxData current = getData(player);
        PlayerFluxData updated = current.withBonusMaxFlux(bonusMaxFlux);
        if (!updated.equals(current)) {
            player.setData(FluxAttachments.PLAYER_FLUX, updated);
        }
    }

    public static void setBaseGenerationPerSecond(ServerPlayer player, float baseGenerationPerSecond) {
        if (!Float.isFinite(baseGenerationPerSecond) || baseGenerationPerSecond < 0.0f) {
            return;
        }
        PlayerFluxData current = getData(player);
        PlayerFluxData updated = current.withBaseGenerationPerSecond(baseGenerationPerSecond);
        if (!updated.equals(current)) {
            player.setData(FluxAttachments.PLAYER_FLUX, updated);
        }
    }

    public static void setBonusGenerationPerSecond(ServerPlayer player, float bonusGenerationPerSecond) {
        if (!Float.isFinite(bonusGenerationPerSecond)) {
            return;
        }
        PlayerFluxData current = getData(player);
        PlayerFluxData updated = current.withBonusGenerationPerSecond(bonusGenerationPerSecond);
        if (!updated.equals(current)) {
            player.setData(FluxAttachments.PLAYER_FLUX, updated);
        }
    }
}
