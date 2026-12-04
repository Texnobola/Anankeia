package com.anankor.mod.nature;

import com.anankor.mod.anankor;
import com.anankor.mod.nature.client.NatureRevealClientHandler;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Registers network payloads for the Nature system.
 */
@EventBusSubscriber(modid = anankor.MODID)
public final class NatureNetwork {
    private NatureNetwork() {
    }

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(
                NatureRevealPayload.TYPE,
                NatureRevealPayload.STREAM_CODEC,
                (payload, context) -> NatureRevealClientHandler.handleReveal()
        );
    }
}
