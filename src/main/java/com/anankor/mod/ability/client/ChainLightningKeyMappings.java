package com.anankor.mod.ability.client;

import com.anankor.mod.ability.CastChainLightningPayload;
import com.anankor.mod.anankor;
import com.anankor.mod.nature.client.NatureKeyMappings;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Registers the client keybinding for Chain Lightning activation.
 */
@EventBusSubscriber(modid = anankor.MODID, value = Dist.CLIENT)
public final class ChainLightningKeyMappings {
    public static final KeyMapping CAST_CHAIN_LIGHTNING = new KeyMapping(
            "key.anankor.chain_lightning",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_J,
            NatureKeyMappings.ANANKOR_CATEGORY
    );

    private ChainLightningKeyMappings() {
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(CAST_CHAIN_LIGHTNING);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.getConnection() == null || player.isSpectator()) {
            while (CAST_CHAIN_LIGHTNING.consumeClick()) {
                // Drain queued presses while inactive
            }
            return;
        }

        while (CAST_CHAIN_LIGHTNING.consumeClick()) {
            ClientPacketDistributor.sendToServer(CastChainLightningPayload.INSTANCE);
        }
    }
}
