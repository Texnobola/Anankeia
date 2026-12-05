package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Registers network payloads for the Cursebrand ability.
 */
@EventBusSubscriber(modid = anankor.MODID)
public final class CursebrandNetwork {
    private CursebrandNetwork() {
    }

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(
                CastCursebrandPayload.TYPE,
                CastCursebrandPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        CursebrandAbility.tryActivate(serverPlayer);
                    }
                }
        );
    }
}
