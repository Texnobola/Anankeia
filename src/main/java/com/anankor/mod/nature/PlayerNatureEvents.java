package com.anankor.mod.nature;

import com.anankor.mod.anankor;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Handles server-side Nature attachment loading and synchronization across login,
 * respawn, and dimension transitions.
 *
 * <p>Ordinary players without an existing assignment remain unassigned until the canonical
 * Birth/Race/Fate/Lineage formula is implemented. Login never rolls or overwrites Natures.
 */
@EventBusSubscriber(modid = anankor.MODID)
public final class PlayerNatureEvents {
    private PlayerNatureEvents() {
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        NatureAssignmentService.ensureLoadedAndSync(player);
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        NatureAssignmentService.syncToClient(player);
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        NatureAssignmentService.syncToClient(player);
    }
}
