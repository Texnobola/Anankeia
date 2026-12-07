package com.anankor.mod.flux;

import com.anankor.mod.anankor;
import net.minecraft.resources.Identifier;

import java.util.Objects;

/**
 * Immutable description of a Flux usage request passed through the consumption pipeline.
 * Identifies the operation with a stable resource identifier and its unadjusted base cost.
 */
public record FluxUsageContext(
        Identifier sourceId,
        float requestedBaseCost,
        UsageKind usageKind
) {
    public static final Identifier UNSPECIFIED_SOURCE_ID =
            Identifier.fromNamespaceAndPath(anankor.MODID, "unspecified");

    public FluxUsageContext {
        sourceId = Objects.requireNonNull(sourceId, "sourceId");
        usageKind = usageKind == null ? UsageKind.UNSPECIFIED : usageKind;
    }

    public static FluxUsageContext of(Identifier sourceId, float requestedBaseCost) {
        return new FluxUsageContext(sourceId, requestedBaseCost, UsageKind.UNSPECIFIED);
    }

    public static FluxUsageContext abilityActivation(Identifier sourceId, float requestedBaseCost) {
        return new FluxUsageContext(sourceId, requestedBaseCost, UsageKind.ABILITY_ACTIVATION);
    }

    public static FluxUsageContext channeledTick(Identifier sourceId, float requestedBaseCost) {
        return new FluxUsageContext(sourceId, requestedBaseCost, UsageKind.CHANNELED_TICK);
    }

    public static FluxUsageContext unspecified(float requestedBaseCost) {
        return new FluxUsageContext(UNSPECIFIED_SOURCE_ID, requestedBaseCost, UsageKind.UNSPECIFIED);
    }

    public enum UsageKind {
        ABILITY_ACTIVATION,
        CHANNELED_TICK,
        UNSPECIFIED
    }
}
