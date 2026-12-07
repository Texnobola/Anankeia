package com.anankor.mod.flux;

/**
 * Extension sink notified on the server only when a successful Flux consumption
 * actually yields positive leaked Flux.
 */
@FunctionalInterface
public interface FluxLeakageSink {
    FluxLeakageSink NO_OP = context -> {
    };

    void handleLeakage(FluxLeakageContext context);
}
