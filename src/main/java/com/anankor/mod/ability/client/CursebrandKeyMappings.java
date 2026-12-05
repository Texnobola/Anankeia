package com.anankor.mod.ability.client;

import com.anankor.mod.ability.CastCursebrandPayload;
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
 * Registers the client keybinding for Cursebrand activation.
 */
@EventBusSubscriber(modid = anankor.MODID, value = Dist.CLIENT)
public final class CursebrandKeyMappings {
    public static final KeyMapping CAST_CURSEBRAND = new KeyMapping(
            "key.anankor.cursebrand",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_O,
            NatureKeyMappings.ANANKOR_CATEGORY
    );

    private CursebrandKeyMappings() {
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(CAST_CURSEBRAND);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.getConnection() == null || player.isSpectator()) {
            while (CAST_CURSEBRAND.consumeClick()) {
                // Drain queued presses while inactive
            }
            return;
        }

        while (CAST_CURSEBRAND.consumeClick()) {
            ClientPacketDistributor.sendToServer(CastCursebrandPayload.INSTANCE);
        }
    }
}
