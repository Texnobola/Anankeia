package com.anankor.mod.nature;

import com.anankor.mod.anankor;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Handles server-side initial Nature assignment when a player first joins a world.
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

        PlayerNatureData currentData = player.getData(NatureAttachments.PLAYER_NATURE);
        if (currentData.hasNature()) {
            return;
        }

        Nature[] natures = Nature.values();
        Nature assigned = natures[player.getRandom().nextInt(natures.length)];
        player.setData(NatureAttachments.PLAYER_NATURE, PlayerNatureData.of(assigned));
        PacketDistributor.sendToPlayer(player, NatureRevealPayload.INSTANCE);
    }
}
