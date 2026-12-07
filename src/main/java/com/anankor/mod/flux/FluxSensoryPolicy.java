package com.anankor.mod.flux;

import net.minecraft.server.level.ServerPlayer;

/**
 * Extension point controlling whether a specific observer possesses the sensory
 * capability required to perceive dispersed Flux leakage.
 */
@FunctionalInterface
public interface FluxSensoryPolicy {
    /**
     * Unconfigured default: sensory perception rules are not yet implemented, so no player sees leakage.
     */
    FluxSensoryPolicy UNCONFIGURED = (observer, leakageContext) -> false;

    boolean canPerceiveLeakage(ServerPlayer observer, FluxLeakageContext leakageContext);
}
