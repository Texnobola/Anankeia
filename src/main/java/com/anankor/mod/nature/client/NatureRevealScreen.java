package com.anankor.mod.nature.client;

import com.anankor.mod.nature.Nature;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Handcrafted Minecraft voxel-cinematic introduction for a player's newly assigned Nature.
 */
public class NatureRevealScreen extends Screen {
    private static final float FADE_IN_DURATION = 0.70f;
    private static final float AWAKEN_START = 2.65f;
    private static final float AWAKEN_DURATION = 0.75f;
    private static final float HOLD_AFTER_AWAKEN = 3.00f;
    private static final float FADE_OUT_DURATION = 0.85f;

    private final Component headingText;
    private final Component awakenedText;
    private final FireNatureRevealRenderer fireRenderer;
    private final NatureSceneRenderer sceneRenderer;

    private long startNanos;
    private boolean closingStarted;
    private float closingStartSeconds;

    public NatureRevealScreen(Nature nature) {
        super(Component.translatable("screen.anankor.nature_reveal.heading"));
        this.headingText = Component.translatable("screen.anankor.nature_reveal.heading");
        String natureName = Component.translatable(nature.getTranslationKey()).getString().toUpperCase(Locale.ROOT);
        this.awakenedText = Component.translatable("screen.anankor.nature_reveal.awakened");

        if (nature == Nature.FIRE) {
            this.fireRenderer = new FireNatureRevealRenderer(natureName);
            this.sceneRenderer = null;
        } else {
            this.fireRenderer = null;
            this.sceneRenderer = createSceneRenderer(nature, natureName);
        }
    }

    private static NatureSceneRenderer createSceneRenderer(Nature nature, String natureName) {
        return switch (nature) {
            case WATER -> new WaterNatureRevealRenderer(natureName);
            case EARTH -> new EarthNatureRevealRenderer(natureName);
            case SPACE -> new SpaceNatureRevealRenderer(natureName);
            case ELECTRICITY -> new ElectricityNatureRevealRenderer(natureName);
            case LIGHT -> new LightNatureRevealRenderer(natureName);
            case DARK -> new DarkNatureRevealRenderer(natureName);
            case FIRE -> throw new IllegalStateException("FIRE uses FireNatureRevealRenderer");
        };
    }

    @Override
    protected void init() {
        super.init();
        if (startNanos == 0L) {
            startNanos = System.nanoTime();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return getElapsedSeconds() >= AWAKEN_START;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (getElapsedSeconds() >= AWAKEN_START && !closingStarted) {
            beginClose(getElapsedSeconds());
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (getElapsedSeconds() >= AWAKEN_START && !closingStarted) {
            beginClose(getElapsedSeconds());
            return true;
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Rendered manually in extractRenderState.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        float elapsed = getElapsedSeconds();
        float autoCloseAt = AWAKEN_START + AWAKEN_DURATION + HOLD_AFTER_AWAKEN;
        if (!closingStarted && elapsed >= autoCloseAt) {
            beginClose(elapsed);
        }

        float masterAlpha = computeMasterAlpha(elapsed);
        if (closingStarted && elapsed - closingStartSeconds >= FADE_OUT_DURATION) {
            onClose();
            return;
        }

        if (fireRenderer != null) {
            fireRenderer.render(graphics, font, width, height, elapsed, masterAlpha, headingText, awakenedText);
        } else if (sceneRenderer != null) {
            sceneRenderer.render(graphics, font, width, height, elapsed, masterAlpha, headingText, awakenedText);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private float getElapsedSeconds() {
        return (System.nanoTime() - startNanos) / 1_000_000_000.0f;
    }

    private void beginClose(float elapsed) {
        closingStarted = true;
        closingStartSeconds = elapsed;
    }

    private float computeMasterAlpha(float elapsed) {
        float fadeIn = easeOutCubic(Mth.clamp(elapsed / FADE_IN_DURATION, 0.0f, 1.0f));
        if (!closingStarted) {
            return fadeIn;
        }
        float fadeOut = easeInOutSine(Mth.clamp((elapsed - closingStartSeconds) / FADE_OUT_DURATION, 0.0f, 1.0f));
        return fadeIn * (1.0f - fadeOut);
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0f - t;
        return 1.0f - inv * inv * inv;
    }

    private static float easeInOutSine(float t) {
        return -(Mth.cos(Mth.PI * t) - 1.0f) / 2.0f;
    }
}
