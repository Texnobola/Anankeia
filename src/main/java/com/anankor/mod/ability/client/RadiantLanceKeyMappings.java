package com.anankor.mod.ability.client;

import com.anankor.mod.ability.ReleaseRadiantLancePayload;
import com.anankor.mod.ability.StartRadiantLanceChargePayload;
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
 * Registers the hold-to-charge, release-to-fire client keybinding for Radiant Lance.
 */
@EventBusSubscriber(modid = anankor.MODID, value = Dist.CLIENT)
public final class RadiantLanceKeyMappings {
    public static final KeyMapping CAST_RADIANT_LANCE = new KeyMapping(
            "key.anankor.radiant_lance",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_U,
            NatureKeyMappings.ANANKOR_CATEGORY
    );

    private static boolean chargingInputActive;

    private RadiantLanceKeyMappings() {
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(CAST_RADIANT_LANCE);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;

        if (player == null || minecraft.getConnection() == null) {
            chargingInputActive = false;
            while (CAST_RADIANT_LANCE.consumeClick()) {
                // Drain queued presses while disconnected
            }
            return;
        }

        boolean unavailable = minecraft.isPaused() || player.isSpectator() || !player.isAlive();
        if (unavailable) {
            if (chargingInputActive) {
                chargingInputActive = false;
                ClientPacketDistributor.sendToServer(ReleaseRadiantLancePayload.INSTANCE);
            }
            while (CAST_RADIANT_LANCE.consumeClick()) {
                // Drain queued presses while paused or inactive
            }
            return;
        }

        if (!chargingInputActive) {
            boolean pressed = CAST_RADIANT_LANCE.isDown() || CAST_RADIANT_LANCE.consumeClick();
            while (CAST_RADIANT_LANCE.consumeClick()) {
                // Clear extra buffered clicks
            }
            if (pressed) {
                chargingInputActive = true;
                ClientPacketDistributor.sendToServer(StartRadiantLanceChargePayload.INSTANCE);
            }
        } else {
            while (CAST_RADIANT_LANCE.consumeClick()) {
                // Prevent queued clicks while holding
            }
            if (!CAST_RADIANT_LANCE.isDown()) {
                chargingInputActive = false;
                ClientPacketDistributor.sendToServer(ReleaseRadiantLancePayload.INSTANCE);
            }
        }
    }
}
