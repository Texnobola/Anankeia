package com.anankor.mod.flux;

import com.anankor.mod.flux.FluxConsumptionPolicy.Calculation;
import com.anankor.mod.flux.FluxConsumptionResult.RejectionReason;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Objects;

/**
 * Public API for querying, consuming, restoring, and modifying player Flux
 * storage capacity, passive generation rate, and usage consumption pipeline policies.
 */
public final class FluxApi {
    private static volatile FluxConsumptionPolicy consumptionPolicy = FluxConsumptionPolicy.NEUTRAL;
    private static volatile FluxRefinementProvider refinementProvider = FluxRefinementProvider.NEUTRAL;
    private static volatile FluxLeakageSink leakageSink = FluxLeakageSink.NO_OP;
    private static volatile FluxSensoryPolicy sensoryPolicy = FluxSensoryPolicy.UNCONFIGURED;

    private FluxApi() {
    }

    public static FluxConsumptionPolicy getConsumptionPolicy() {
        return consumptionPolicy;
    }

    public static void setConsumptionPolicy(FluxConsumptionPolicy policy) {
        consumptionPolicy = Objects.requireNonNull(policy, "policy");
    }

    public static FluxRefinementProvider getRefinementProvider() {
        return refinementProvider;
    }

    public static void setRefinementProvider(FluxRefinementProvider provider) {
        refinementProvider = Objects.requireNonNull(provider, "provider");
    }

    public static FluxLeakageSink getLeakageSink() {
        return leakageSink;
    }

    public static void setLeakageSink(FluxLeakageSink sink) {
        leakageSink = Objects.requireNonNull(sink, "sink");
    }

    public static FluxSensoryPolicy getSensoryPolicy() {
        return sensoryPolicy;
    }

    public static void setSensoryPolicy(FluxSensoryPolicy policy) {
        sensoryPolicy = Objects.requireNonNull(policy, "policy");
    }

    /**
     * Restores all pipeline extension points to their neutral, unconfigured defaults.
     */
    public static void resetPipelineDefaults() {
        consumptionPolicy = FluxConsumptionPolicy.NEUTRAL;
        refinementProvider = FluxRefinementProvider.NEUTRAL;
        leakageSink = FluxLeakageSink.NO_OP;
        sensoryPolicy = FluxSensoryPolicy.UNCONFIGURED;
    }

    public static boolean canPerceiveLeakage(ServerPlayer observer, FluxLeakageContext leakageContext) {
        if (observer == null || leakageContext == null || observer.level().isClientSide()) {
            return false;
        }
        return sensoryPolicy.canPerceiveLeakage(observer, leakageContext);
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
     * Checks affordability of a contextual Flux usage request using the active pipeline policy
     * without deducting Flux or triggering leakage hooks.
     */
    public static boolean canAfford(ServerPlayer player, FluxUsageContext context) {
        return previewConsumption(player, context).affordable();
    }

    public static FluxConsumptionPreview previewConsumption(ServerPlayer player, FluxUsageContext context) {
        return previewConsumption(player, context, consumptionPolicy, refinementProvider);
    }

    public static FluxConsumptionPreview previewConsumption(
            ServerPlayer player,
            FluxUsageContext context,
            FluxConsumptionPolicy policy,
            FluxRefinementProvider provider
    ) {
        Evaluation eval = evaluateConsumption(player, context, policy, provider);
        if (eval.rejectionReason() != null) {
            return FluxConsumptionPreview.rejected(context, eval.rejectedCharge(), eval.rejectionReason());
        }
        Calculation calculation = eval.calculation();
        return FluxConsumptionPreview.affordable(
                context,
                calculation.effectiveCharge(),
                calculation.leakedFlux()
        );
    }

    /**
     * Backward-compatible raw Flux consumption method delegating through the neutral pipeline.
     *
     * @return true if the player had enough Flux and it was deducted.
     */
    public static boolean consumeFlux(ServerPlayer player, float amount) {
        return consumeFlux(player, FluxUsageContext.unspecified(amount)).succeeded();
    }

    /**
     * Authoritatively evaluates and consumes Flux on the server for a named usage context
     * using the active policy, refinement provider, and leakage sink.
     */
    public static FluxConsumptionResult consumeFlux(ServerPlayer player, FluxUsageContext context) {
        return consumeFlux(player, context, consumptionPolicy, refinementProvider, leakageSink);
    }

    /**
     * Authoritative contextual Flux consumption entry point accepting explicit pipeline collaborators.
     * Enforces server-side execution, non-negative finite cost validation, atomic non-overdraft deduction,
     * and leakage notification only when positive leaked Flux is actually produced.
     */
    public static FluxConsumptionResult consumeFlux(
            ServerPlayer player,
            FluxUsageContext context,
            FluxConsumptionPolicy policy,
            FluxRefinementProvider provider,
            FluxLeakageSink sink
    ) {
        Evaluation eval = evaluateConsumption(player, context, policy, provider);
        if (eval.rejectionReason() != null) {
            return FluxConsumptionResult.rejected(context, eval.rejectedCharge(), eval.rejectionReason());
        }

        Calculation calculation = eval.calculation();
        float effectiveCharge = calculation.effectiveCharge();
        float actualConsumed = 0.0f;

        if (effectiveCharge > 0.0f) {
            PlayerFluxData current = eval.currentData();
            float beforeFlux = current.currentFlux();
            PlayerFluxData updated = current.withCurrentFlux(beforeFlux - effectiveCharge);
            player.setData(FluxAttachments.PLAYER_FLUX, updated);
            actualConsumed = Math.max(0.0f, beforeFlux - updated.currentFlux());
        }

        float actualLeaked = Math.min(calculation.leakedFlux(), actualConsumed);
        if (actualLeaked > 0.0f && sink != null && player.level() instanceof ServerLevel serverLevel) {
            sink.handleLeakage(new FluxLeakageContext(
                    player,
                    serverLevel,
                    player.position(),
                    context,
                    actualLeaked,
                    FluxLeakageContext.EnvironmentalReception.UNSPECIFIED
            ));
        }

        return FluxConsumptionResult.succeeded(context, effectiveCharge, actualConsumed, actualLeaked);
    }

    private static Evaluation evaluateConsumption(
            ServerPlayer player,
            FluxUsageContext context,
            FluxConsumptionPolicy policy,
            FluxRefinementProvider provider
    ) {
        if (context == null || player == null) {
            return Evaluation.reject(RejectionReason.INVALID_CONTEXT, 0.0f);
        }
        if (player.level().isClientSide()) {
            return Evaluation.reject(RejectionReason.CLIENT_SIDE, 0.0f);
        }

        float requestedBaseCost = context.requestedBaseCost();
        if (!Float.isFinite(requestedBaseCost) || requestedBaseCost < 0.0f) {
            return Evaluation.reject(RejectionReason.INVALID_COST, 0.0f);
        }

        FluxConsumptionPolicy effectivePolicy = policy != null ? policy : FluxConsumptionPolicy.NEUTRAL;
        FluxRefinementProvider effectiveProvider = provider != null ? provider : FluxRefinementProvider.NEUTRAL;
        Calculation calculation = effectivePolicy.calculate(player, context, effectiveProvider);
        if (calculation == null) {
            return Evaluation.reject(RejectionReason.INVALID_COST, 0.0f);
        }

        float effectiveCharge = calculation.effectiveCharge();
        float leakedFlux = calculation.leakedFlux();
        if (!Float.isFinite(effectiveCharge) || effectiveCharge < 0.0f
                || !Float.isFinite(leakedFlux) || leakedFlux < 0.0f
                || leakedFlux > effectiveCharge) {
            return Evaluation.reject(RejectionReason.INVALID_COST, 0.0f);
        }

        PlayerFluxData current = getData(player);
        if (effectiveCharge > 0.0f && current.currentFlux() < effectiveCharge) {
            return Evaluation.reject(RejectionReason.INSUFFICIENT_FLUX, effectiveCharge);
        }

        return Evaluation.accept(new Calculation(effectiveCharge, leakedFlux), current);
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

    private record Evaluation(
            RejectionReason rejectionReason,
            float rejectedCharge,
            Calculation calculation,
            PlayerFluxData currentData
    ) {
        private static Evaluation reject(RejectionReason reason, float rejectedCharge) {
            return new Evaluation(reason, rejectedCharge, null, null);
        }

        private static Evaluation accept(Calculation calculation, PlayerFluxData data) {
            return new Evaluation(null, 0.0f, calculation, data);
        }
    }
}
