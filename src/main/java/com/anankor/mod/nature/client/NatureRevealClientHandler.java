package com.anankor.mod.nature.client;

import com.anankor.mod.nature.NatureAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Client-only handler for opening the Nature reveal screen from synced player data.
 */
public final class NatureRevealClientHandler {
    private NatureRevealClientHandler() {
    }

    public static void handleReveal() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }

        player.getData(NatureAttachments.PLAYER_NATURE)
                .primaryNature()
                .ifPresent(nature -> minecraft.setScreenAndShow(new NatureRevealScreen(nature)));
    }
}
