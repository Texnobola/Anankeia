package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Registers start-charge and release-charge payloads for Radiant Lance.
 */
@EventBusSubscriber(modid = anankor.MODID)
public final class RadiantLanceNetwork {
    private RadiantLanceNetwork() {
    }

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(
                StartRadiantLanceChargePayload.TYPE,
                StartRadiantLanceChargePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        RadiantLanceAbility.startCharge(serverPlayer);
                    }
                }
        );
        registrar.playToServer(
                ReleaseRadiantLancePayload.TYPE,
                ReleaseRadiantLancePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        RadiantLanceAbility.releaseCharge(serverPlayer);
                    }
                }
        );
    }
}
