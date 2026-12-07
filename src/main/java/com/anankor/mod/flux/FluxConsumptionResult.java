package com.anankor.mod.flux;

import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Structured outcome of an authoritative Flux consumption attempt.
 *
 * <p>Accounting semantics:
 * <ul>
 *   <li>{@code requestedBaseCost}: original base cost requested by the ability or caller.</li>
 *   <li>{@code calculatedCharge}: total cost resolved by the active consumption policy.</li>
 *   <li>{@code actualConsumed}: total Flux deducted from the player's storage ({@code 0} when rejected).</li>
 *   <li>{@code leakedFlux}: portion of {@code actualConsumed} lost as leakage ({@code 0 <= leakedFlux <= actualConsumed}),
 *       not an extra charge on top of {@code actualConsumed}.</li>
 *   <li>{@link #refundableAmount()}: non-leaked portion of {@code actualConsumed} eligible for cancellation refunds.</li>
 * </ul>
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
    public FluxConsumptionResult {
        Objects.requireNonNull(context, "context");
        if (succeeded) {
            if (!Float.isFinite(calculatedCharge) || calculatedCharge < 0.0F) {
                throw new IllegalArgumentException("Invalid calculatedCharge in successful result: " + calculatedCharge);
            }
            if (!Float.isFinite(actualConsumed) || actualConsumed < 0.0F) {
                throw new IllegalArgumentException("Invalid actualConsumed in successful result: " + actualConsumed);
            }
            if (!Float.isFinite(leakedFlux) || leakedFlux < 0.0F || leakedFlux > actualConsumed) {
                throw new IllegalArgumentException(
                        "Invalid leakedFlux in successful result: " + leakedFlux + " (actualConsumed=" + actualConsumed + ")"
                );
            }
            rejectionReason = null;
        } else {
            Objects.requireNonNull(rejectionReason, "rejectionReason");
            actualConsumed = 0.0F;
            leakedFlux = 0.0F;
        }
    }

    public static FluxConsumptionResult succeeded(
            FluxUsageContext context,
            float calculatedCharge,
            float actualConsumed,
            float leakedFlux
    ) {
        Objects.requireNonNull(context, "context");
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
            @Nullable FluxUsageContext context,
            float calculatedCharge,
            RejectionReason reason
    ) {
        FluxUsageContext safeContext = context != null ? context : FluxUsageContext.unspecified(0.0F);
        float requested = context != null ? context.requestedBaseCost() : 0.0F;
        return new FluxConsumptionResult(
                false,
                safeContext,
                requested,
                calculatedCharge,
                0.0F,
                0.0F,
                reason
        );
    }

    public boolean hasLeakage() {
        return succeeded && Float.isFinite(leakedFlux) && leakedFlux > 0.0F;
    }

    /**
     * Returns the non-leaked portion of {@code actualConsumed} eligible for refunding
     * if an incomplete operation is cancelled ({@code 0} on rejection).
     */
    public float refundableAmount() {
        if (!succeeded) {
            return 0.0F;
        }
        return Math.max(0.0F, actualConsumed - leakedFlux);
    }

    public enum RejectionReason {
        INVALID_CONTEXT,
        INVALID_COST,
        CLIENT_SIDE,
        INSUFFICIENT_FLUX
    }
}
