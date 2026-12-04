package com.anankor.mod.flux.client;

import com.anankor.mod.anankor;
import com.anankor.mod.flux.FluxApi;
import com.anankor.mod.flux.PlayerFluxData;
import com.anankor.mod.nature.Nature;
import com.anankor.mod.nature.NatureAttachments;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * Client-side Flux HUD overlay rendered unobtrusively in the top-left corner.
 * Reads synchronized Flux and Nature attachments for presentation only.
 */
@EventBusSubscriber(modid = anankor.MODID, value = Dist.CLIENT)
public final class FluxHudOverlay {
    private static final Identifier FLUX_HUD_ID = Identifier.fromNamespaceAndPath(anankor.MODID, "flux_hud");
    private static final Identifier BAR_FRAME_TEXTURE = Identifier.fromNamespaceAndPath(
            anankor.MODID, "textures/gui/flux/flux_bar_frame.png");
    private static final Identifier BAR_FILL_TEXTURE = Identifier.fromNamespaceAndPath(
            anankor.MODID, "textures/gui/flux/flux_bar_fill.png");
    private static final Identifier NONE_ICON_TEXTURE = Identifier.fromNamespaceAndPath(
            anankor.MODID, "textures/gui/flux/flux_icon_none.png");

    private static final Map<Nature, Identifier> NATURE_ICONS = new EnumMap<>(Nature.class);

    static {
        for (Nature nature : Nature.values()) {
            NATURE_ICONS.put(nature, Identifier.fromNamespaceAndPath(
                    anankor.MODID, "textures/gui/flux/flux_icon_" + nature.getId() + ".png"));
        }
    }

    private static final int HUD_X = 10;
    private static final int HUD_Y = 10;
    private static final int ICON_SIZE = 12;
    private static final int FRAME_WIDTH = 104;
    private static final int FRAME_HEIGHT = 14;
    private static final int FILL_WIDTH = 100;
    private static final int FILL_HEIGHT = 8;
    private static final int FILL_OFFSET_X = 2;
    private static final int FILL_OFFSET_Y = 3;

    private static float displayedRatio = -1.0f;
    private static float trailingRatio = -1.0f;
    private static long lastRenderNanos = 0L;

    private FluxHudOverlay() {
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, FLUX_HUD_ID, FluxHudOverlay::render);
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.player.isSpectator()) {
            resetSmoothing();
            return;
        }

        PlayerFluxData flux = FluxApi.getData(minecraft.player);
        Optional<Nature> nature = minecraft.player.getData(NatureAttachments.PLAYER_NATURE).primaryNature();

        float maxFlux = flux.maxFlux();
        float currentFlux = flux.currentFlux();
        float targetRatio = maxFlux > 0.0f ? Mth.clamp(currentFlux / maxFlux, 0.0f, 1.0f) : 0.0f;

        long nowNanos = System.nanoTime();
        float dtSeconds = lastRenderNanos == 0L ? 0.016f : Mth.clamp((nowNanos - lastRenderNanos) / 1_000_000_000.0f, 0.001f, 0.1f);
        lastRenderNanos = nowNanos;

        if (displayedRatio < 0.0f) {
            displayedRatio = targetRatio;
            trailingRatio = targetRatio;
        } else {
            float lerpStep = 1.0f - (float) Math.exp(-10.0 * dtSeconds);
            displayedRatio = Mth.lerp(lerpStep, displayedRatio, targetRatio);
            if (Math.abs(displayedRatio - targetRatio) < 0.001f) {
                displayedRatio = targetRatio;
            }

            if (trailingRatio < displayedRatio) {
                trailingRatio = displayedRatio;
            } else {
                float trailStep = 1.0f - (float) Math.exp(-3.5 * dtSeconds);
                trailingRatio = Mth.lerp(trailStep, trailingRatio, displayedRatio);
                if (Math.abs(trailingRatio - displayedRatio) < 0.001f) {
                    trailingRatio = displayedRatio;
                }
            }
        }

        int iconX = HUD_X;
        int iconY = HUD_Y;
        Identifier iconTexture = nature.map(NATURE_ICONS::get).orElse(NONE_ICON_TEXTURE);
        graphics.blit(RenderPipelines.GUI_TEXTURED, iconTexture, iconX, iconY, 0.0f, 0.0f,
                ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE, 0xFFFFFFFF);

        Font font = minecraft.font;
        String valueText = Math.round(currentFlux) + " / " + Math.round(maxFlux);
        int textX = iconX + ICON_SIZE + 5;
        int textY = iconY + 2;
        int textColor = getTextColor(nature.orElse(null));
        graphics.text(font, valueText, textX, textY, textColor, true);

        int barX = HUD_X;
        int barY = HUD_Y + ICON_SIZE + 3;
        graphics.blit(RenderPipelines.GUI_TEXTURED, BAR_FRAME_TEXTURE, barX, barY, 0.0f, 0.0f,
                FRAME_WIDTH, FRAME_HEIGHT, FRAME_WIDTH, FRAME_HEIGHT, 0xFFFFFFFF);

        int innerX = barX + FILL_OFFSET_X;
        int innerY = barY + FILL_OFFSET_Y;

        int trailingWidth = Mth.clamp(Math.round(trailingRatio * FILL_WIDTH), 0, FILL_WIDTH);
        int fillWidth = Mth.clamp(Math.round(displayedRatio * FILL_WIDTH), 0, FILL_WIDTH);

        if (trailingWidth > fillWidth) {
            int trailColor = getTrailingColor(nature.orElse(null));
            graphics.fill(innerX + fillWidth, innerY, innerX + trailingWidth, innerY + FILL_HEIGHT, trailColor);
        }

        if (fillWidth > 0) {
            int fillTint = getFillTint(nature.orElse(null), targetRatio, nowNanos);
            graphics.enableScissor(innerX, innerY, innerX + fillWidth, innerY + FILL_HEIGHT);
            graphics.blit(RenderPipelines.GUI_TEXTURED, BAR_FILL_TEXTURE, innerX, innerY, 0.0f, 0.0f,
                    FILL_WIDTH, FILL_HEIGHT, FILL_WIDTH, FILL_HEIGHT, fillTint);
            graphics.disableScissor();

            if (Math.abs(displayedRatio - targetRatio) > 0.004f && fillWidth < FILL_WIDTH) {
                graphics.fill(innerX + fillWidth - 1, innerY, innerX + fillWidth, innerY + FILL_HEIGHT, 0xCCFFFFFF);
            }
        }
    }

    private static void resetSmoothing() {
        displayedRatio = -1.0f;
        trailingRatio = -1.0f;
        lastRenderNanos = 0L;
    }

    private static int getFillTint(Nature nature, float targetRatio, long nowNanos) {
        int baseColor = getBaseNatureColor(nature);
        if (Math.abs(displayedRatio - targetRatio) > 0.004f) {
            float pulse = 0.5f + 0.5f * Mth.sin((nowNanos / 1_000_000_000.0f) * 10.0f);
            return brighten(baseColor, 0.12f * pulse);
        }
        return baseColor;
    }

    private static int getBaseNatureColor(Nature nature) {
        if (nature == null) {
            return 0xFF9FB2C8;
        }
        return switch (nature) {
            case FIRE -> 0xFFF26A2E;
            case WATER -> 0xFF39AEE8;
            case EARTH -> 0xFF6AB84E;
            case SPACE -> 0xFFB06AE8;
            case ELECTRICITY -> 0xFFF2D03B;
            case LIGHT -> 0xFFF7EA9C;
            case DARK -> 0xFF7D58B8;
        };
    }

    private static int getTrailingColor(Nature nature) {
        int base = getBaseNatureColor(nature);
        return (0x88 << 24) | (base & 0x00FFFFFF);
    }

    private static int getTextColor(Nature nature) {
        if (nature == null) {
            return 0xFFDCE6F2;
        }
        return switch (nature) {
            case FIRE -> 0xFFFFDFC4;
            case WATER -> 0xFFD4F3FF;
            case EARTH -> 0xFFE2F7D4;
            case SPACE -> 0xFFF0DBFF;
            case ELECTRICITY -> 0xFFFFF6BF;
            case LIGHT -> 0xFFFFFCE0;
            case DARK -> 0xFFE6DCFA;
        };
    }

    private static int brighten(int argb, float amount) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;

        r = Mth.clamp(Math.round(r + (255 - r) * amount), 0, 255);
        g = Mth.clamp(Math.round(g + (255 - g) * amount), 0, 255);
        b = Mth.clamp(Math.round(b + (255 - b) * amount), 0, 255);

        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
