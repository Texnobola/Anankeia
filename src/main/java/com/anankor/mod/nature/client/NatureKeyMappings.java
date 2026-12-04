package com.anankor.mod.nature.client;

import com.anankor.mod.anankor;
import com.anankor.mod.nature.NatureAttachments;
import com.anankor.mod.nature.PlayerNatureData;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

/**
 * Registers client keybindings for opening the Nature Profile screen.
 */
@EventBusSubscriber(modid = anankor.MODID, value = Dist.CLIENT)
public final class NatureKeyMappings {
    public static final KeyMapping.Category ANANKOR_CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(anankor.MODID, "general"));

    public static final KeyMapping OPEN_NATURE_PROFILE = new KeyMapping(
            "key.anankor.nature_profile",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_N,
            ANANKOR_CATEGORY
    );

    private NatureKeyMappings() {
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.registerCategory(ANANKOR_CATEGORY);
        event.register(OPEN_NATURE_PROFILE);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }

        while (OPEN_NATURE_PROFILE.consumeClick()) {
            PlayerNatureData data = player.getData(NatureAttachments.PLAYER_NATURE);
            minecraft.setScreenAndShow(new NatureProfileScreen(data));
        }
    }
}
