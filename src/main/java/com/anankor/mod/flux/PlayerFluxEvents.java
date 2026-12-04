package com.anankor.mod.flux;

import com.anankor.mod.anankor;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Handles server-controlled passive Flux regeneration.
 */
@EventBusSubscriber(modid = anankor.MODID)
public final class PlayerFluxEvents {
    private static final int REGEN_INTERVAL_TICKS = 5;
    private static final float BASE_REGEN_PER_SECOND = 5.0f;

    private PlayerFluxEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().isClientSide()) {
            return;
        }
        if (!player.isAlive() || player.tickCount <= 0 || player.tickCount % REGEN_INTERVAL_TICKS != 0) {
            return;
        }

        PlayerFluxData data = FluxApi.getData(player);
        if (data.isFull()) {
            return;
        }

        float regenAmount = BASE_REGEN_PER_SECOND * (REGEN_INTERVAL_TICKS / 20.0f);
        FluxApi.addFlux(player, regenAmount);
    }
}
