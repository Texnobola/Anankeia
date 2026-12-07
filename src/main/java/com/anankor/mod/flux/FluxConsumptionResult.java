package com.anankor.mod.flux;

import org.jspecify.annotations.Nullable;

/**
 * Structured outcome of an authoritative Flux consumption attempt.
 */
public record FluxConsumptionResult(
        boolean succeeded,
        FluxUsageContext context,
        float requestedBaseCost,
        float calculatedCharge,
        float actualConsumed,
        float leakedFlux,
        @Nullable RejectionReason rejectionReason
) {
    public static FluxConsumptionResult succeeded(
            FluxUsageContext context,
            float calculatedCharge,
            float actualConsumed,
            float leakedFlux
    ) {
        return new FluxConsumptionResult(
                true,
                context,
                context.requestedBaseCost(),
                calculatedCharge,
                actualConsumed,
                leakedFlux,
                null
        );
    }

    public static FluxConsumptionResult rejected(
            FluxUsageContext context,
            float calculatedCharge,
            RejectionReason reason
    ) {
        FluxUsageContext safeContext = context != null ? context : FluxUsageContext.unspecified(0.0f);
        float requested = context != null ? context.requestedBaseCost() : 0.0f;
        return new FluxConsumptionResult(
                false,
                safeContext,
                requested,
                calculatedCharge,
                0.0f,
                0.0f,
                reason
        );
    }

    public boolean hasLeakage() {
        return succeeded && Float.isFinite(leakedFlux) && leakedFlux > 0.0f;
    }

    public enum RejectionReason {
        INVALID_CONTEXT,
        INVALID_COST,
        CLIENT_SIDE,
        INSUFFICIENT_FLUX
    }
}
