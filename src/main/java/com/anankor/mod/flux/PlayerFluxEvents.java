package com.anankor.mod.flux;

import com.anankor.mod.anankor;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Delegates server-side player tick events to {@link FluxGenerationService}.
 */
@EventBusSubscriber(modid = anankor.MODID)
public final class PlayerFluxEvents {
    private PlayerFluxEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.level().isClientSide()) {
            FluxGenerationService.tickPassiveGeneration(player);
        }
    }
}
