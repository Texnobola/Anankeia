package com.anankor.mod.ability.client;

import com.anankor.mod.ability.CastWaterWhipPayload;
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
 * Registers the client keybinding for Water Whip activation.
 */
@EventBusSubscriber(modid = anankor.MODID, value = Dist.CLIENT)
public final class WaterWhipKeyMappings {
    public static final KeyMapping CAST_WATER_WHIP = new KeyMapping(
            "key.anankor.water_whip",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_H,
            NatureKeyMappings.ANANKOR_CATEGORY
    );

    private WaterWhipKeyMappings() {
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(CAST_WATER_WHIP);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.getConnection() == null || player.isSpectator()) {
            while (CAST_WATER_WHIP.consumeClick()) {
                // Drain queued presses while inactive
            }
            return;
        }

        while (CAST_WATER_WHIP.consumeClick()) {
            ClientPacketDistributor.sendToServer(CastWaterWhipPayload.INSTANCE);
        }
    }
}
