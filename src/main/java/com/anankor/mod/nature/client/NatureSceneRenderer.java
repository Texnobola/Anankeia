package com.anankor.mod.nature.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Common interface for dedicated per-Nature voxel-cinematic reveal renderers.
 */
interface NatureSceneRenderer {
    void render(
            GuiGraphicsExtractor graphics,
            Font font,
            int width,
            int height,
            float elapsed,
            float masterAlpha,
            Component headingText,
            Component awakenedText
    );
}
