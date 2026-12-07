package com.anankor.mod.flux;

import com.anankor.mod.flux.FluxConsumptionResult.RejectionReason;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Immutable projection produced by {@link FluxApi#previewConsumption}.
 *
 * <p>Unlike {@link FluxConsumptionResult}, a preview never mutates player storage,
 * never deducts Flux, and never dispatches leakage events; it reports only whether
 * the request is valid and affordable, the calculated charge, and any projected leakage.
 */
public record FluxConsumptionPreview(
        boolean affordable,
        FluxUsageContext context,
        float requestedBaseCost,
        float calculatedCharge,
        float projectedLeakage,
        @Nullable RejectionReason rejectionReason
) {
    public FluxConsumptionPreview {
        Objects.requireNonNull(context, "context");
        if (affordable) {
            if (!Float.isFinite(calculatedCharge) || calculatedCharge < 0.0F) {
                throw new IllegalArgumentException("Invalid calculatedCharge in preview: " + calculatedCharge);
            }
            if (!Float.isFinite(projectedLeakage) || projectedLeakage < 0.0F || projectedLeakage > calculatedCharge) {
                throw new IllegalArgumentException(
                        "Invalid projectedLeakage in preview: " + projectedLeakage + " (calculatedCharge=" + calculatedCharge + ")"
                );
            }
            rejectionReason = null;
        } else {
            Objects.requireNonNull(rejectionReason, "rejectionReason");
            projectedLeakage = 0.0F;
        }
    }

    public static FluxConsumptionPreview affordable(
            FluxUsageContext context,
            float calculatedCharge,
            float projectedLeakage
    ) {
        Objects.requireNonNull(context, "context");
        return new FluxConsumptionPreview(
                true,
                context,
                context.requestedBaseCost(),
                calculatedCharge,
                projectedLeakage,
                null
        );
    }

    public static FluxConsumptionPreview rejected(
            @Nullable FluxUsageContext context,
            float calculatedCharge,
            RejectionReason reason
    ) {
        FluxUsageContext safeContext = context != null ? context : FluxUsageContext.unspecified(0.0F);
        float requested = context != null ? context.requestedBaseCost() : 0.0F;
        return new FluxConsumptionPreview(
                false,
                safeContext,
                requested,
                calculatedCharge,
                0.0F,
                reason
        );
    }

    public boolean hasProjectedLeakage() {
        return affordable && Float.isFinite(projectedLeakage) && projectedLeakage > 0.0F;
    }

    public float projectedNonLeakedFlux() {
        return affordable ? Math.max(0.0F, calculatedCharge - projectedLeakage) : 0.0F;
    }
}
