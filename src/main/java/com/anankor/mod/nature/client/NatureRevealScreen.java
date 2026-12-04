package com.anankor.mod.nature.client;

import com.anankor.mod.nature.Nature;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Fullscreen cinematic reveal for a player's newly assigned Nature.
 */
public class NatureRevealScreen extends Screen {
    private static final float FADE_IN_DURATION = 0.75f;
    private static final float HEADING_START = 0.45f;
    private static final float HEADING_FADE_DURATION = 0.65f;
    private static final float NAME_START = 1.25f;
    private static final float LETTER_INTERVAL = 0.16f;
    private static final float LETTER_ANIM_DURATION = 0.32f;
    private static final float AWAKEN_DELAY_AFTER_NAME = 0.55f;
    private static final float AWAKEN_FADE_DURATION = 0.75f;
    private static final float HOLD_AFTER_AWAKEN = 2.60f;
    private static final float FADE_OUT_DURATION = 0.85f;

    private final Nature nature;
    private final NatureTheme theme;
    private final String natureName;
    private final List<AmbientMote> motes = new ArrayList<>();

    private long startNanos;
    private boolean closingStarted;
    private float closingStartSeconds;

    public NatureRevealScreen(Nature nature) {
        super(Component.translatable("screen.anankor.nature_reveal.heading"));
        this.nature = nature;
        this.theme = NatureTheme.forNature(nature);
        this.natureName = Component.translatable(nature.getTranslationKey())
                .getString()
                .toUpperCase(Locale.ROOT);
    }

    @Override
    protected void init() {
        super.init();
        if (startNanos == 0L) {
            startNanos = System.nanoTime();
        }
        initMotes();
    }

    private void initMotes() {
        motes.clear();
        Random random = new Random(nature.ordinal() * 9973L + 17L);
        int count = 48;
        for (int i = 0; i < count; i++) {
            motes.add(new AmbientMote(
                    random.nextFloat(),
                    random.nextFloat(),
                    (random.nextFloat() - 0.5f) * 0.03f,
                    theme.verticalDrift() * (0.5f + random.nextFloat()),
                    1 + random.nextInt(3),
                    0.25f + random.nextFloat() * 0.55f,
                    random.nextFloat() * Mth.TWO_PI
            ));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return getElapsedSeconds() >= getAwakenStartSeconds();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (getElapsedSeconds() >= getAwakenStartSeconds() && !closingStarted) {
            beginClose(getElapsedSeconds());
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (getElapsedSeconds() >= getAwakenStartSeconds() && !closingStarted) {
            beginClose(getElapsedSeconds());
            return true;
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Drawn manually in extractRenderState for smooth cinematic fades.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        float elapsed = getElapsedSeconds();
        float awakenStart = getAwakenStartSeconds();
        float autoCloseStart = awakenStart + AWAKEN_FADE_DURATION + HOLD_AFTER_AWAKEN;
        if (!closingStarted && elapsed >= autoCloseStart) {
            beginClose(elapsed);
        }

        float screenAlpha = computeScreenAlpha(elapsed);
        if (closingStarted && elapsed - closingStartSeconds >= FADE_OUT_DURATION) {
            onClose();
            return;
        }

        renderBackdrop(graphics, screenAlpha);
        renderAmbientMotes(graphics, elapsed, screenAlpha);
        renderCenterAura(graphics, elapsed, screenAlpha);
        renderHeading(graphics, elapsed, screenAlpha);
        renderNatureName(graphics, elapsed, screenAlpha);
        renderAwakenLine(graphics, elapsed, awakenStart, screenAlpha);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private float getElapsedSeconds() {
        return (System.nanoTime() - startNanos) / 1_000_000_000.0f;
    }

    private float getNameRevealEndSeconds() {
        return NAME_START + Math.max(0, natureName.length() - 1) * LETTER_INTERVAL + LETTER_ANIM_DURATION;
    }

    private float getAwakenStartSeconds() {
        return getNameRevealEndSeconds() + AWAKEN_DELAY_AFTER_NAME;
    }

    private void beginClose(float currentElapsed) {
        closingStarted = true;
        closingStartSeconds = currentElapsed;
    }

    private float computeScreenAlpha(float elapsed) {
        float fadeIn = Mth.clamp(elapsed / FADE_IN_DURATION, 0.0f, 1.0f);
        if (!closingStarted) {
            return easeOutCubic(fadeIn);
        }
        float fadeOut = Mth.clamp((elapsed - closingStartSeconds) / FADE_OUT_DURATION, 0.0f, 1.0f);
        return easeOutCubic(fadeIn) * (1.0f - easeInOutSine(fadeOut));
    }

    private void renderBackdrop(GuiGraphicsExtractor graphics, float alpha) {
        int topColor = withAlpha(theme.bgTop(), alpha * 0.96f);
        int bottomColor = withAlpha(theme.bgBottom(), alpha * 0.98f);
        graphics.fillGradient(0, 0, width, height, topColor, bottomColor);

        // Subtle Nature-tinted vignette band across the middle
        int bandHalfHeight = Math.max(48, height / 5);
        int centerY = height / 2;
        int centerGlow = withAlpha(theme.primaryColor(), alpha * 0.08f);
        int edgeClear = withAlpha(theme.primaryColor(), 0.0f);
        graphics.fillGradient(0, centerY - bandHalfHeight, width, centerY, edgeClear, centerGlow);
        graphics.fillGradient(0, centerY, width, centerY + bandHalfHeight, centerGlow, edgeClear);
    }

    private void renderAmbientMotes(GuiGraphicsExtractor graphics, float elapsed, float screenAlpha) {
        for (AmbientMote mote : motes) {
            float xNorm = positiveMod(mote.x() + mote.vx() * elapsed);
            float yNorm = positiveMod(mote.y() + mote.vy() * elapsed);
            int x = (int) (xNorm * width);
            int y = (int) (yNorm * height);

            float pulse = 0.55f + 0.45f * Mth.sin(elapsed * 2.2f + mote.phase());
            float moteAlpha = screenAlpha * mote.baseAlpha() * pulse;
            int color = withAlpha(theme.accentColor(), moteAlpha);
            graphics.fill(x, y, x + mote.size(), y + mote.size(), color);
        }
    }

    private void renderCenterAura(GuiGraphicsExtractor graphics, float elapsed, float screenAlpha) {
        float awakenStart = getAwakenStartSeconds();
        float pulse = 0.0f;
        if (elapsed >= awakenStart) {
            float t = Mth.clamp((elapsed - awakenStart) / 0.9f, 0.0f, 1.0f);
            pulse = Mth.sin(t * Mth.PI);
        }

        int centerX = width / 2;
        int centerY = height / 2;
        int lineHalfWidth = (int) (Math.min(width * 0.36f, 220.0f) * easeOutCubic(Mth.clamp((elapsed - 0.3f) / 0.9f, 0.0f, 1.0f)));
        int lineColor = withAlpha(theme.primaryColor(), screenAlpha * (0.35f + 0.45f * pulse));
        int accentDot = withAlpha(theme.accentColor(), screenAlpha * (0.6f + 0.4f * pulse));

        // Decorative horizontal lines framing the Nature name
        graphics.fill(centerX - lineHalfWidth, centerY - 34, centerX + lineHalfWidth, centerY - 33, lineColor);
        graphics.fill(centerX - lineHalfWidth, centerY + 33, centerX + lineHalfWidth, centerY + 34, lineColor);

        if (pulse > 0.01f) {
            int flashHalf = (int) (width * 0.42f * pulse);
            int flashColor = withAlpha(theme.accentColor(), screenAlpha * pulse * 0.22f);
            graphics.fill(centerX - flashHalf, centerY - 1, centerX + flashHalf, centerY + 1, flashColor);
        }
        if (lineHalfWidth > 6) {
            graphics.fill(centerX - lineHalfWidth - 2, centerY - 35, centerX - lineHalfWidth + 1, centerY - 32, accentDot);
            graphics.fill(centerX + lineHalfWidth - 1, centerY - 35, centerX + lineHalfWidth + 2, centerY - 32, accentDot);
            graphics.fill(centerX - lineHalfWidth - 2, centerY + 32, centerX - lineHalfWidth + 1, centerY + 35, accentDot);
            graphics.fill(centerX + lineHalfWidth - 1, centerY + 32, centerX + lineHalfWidth + 2, centerY + 35, accentDot);
        }
    }

    private void renderHeading(GuiGraphicsExtractor graphics, float elapsed, float screenAlpha) {
        if (elapsed < HEADING_START) {
            return;
        }
        float progress = easeOutCubic(Mth.clamp((elapsed - HEADING_START) / HEADING_FADE_DURATION, 0.0f, 1.0f));
        float alpha = screenAlpha * progress;
        if (alpha <= 0.01f) {
            return;
        }

        Component heading = Component.translatable("screen.anankor.nature_reveal.heading");
        int headingY = Math.max(24, (int) (height * 0.20f) - (int) ((1.0f - progress) * 8.0f));
        int color = withAlpha(theme.headingColor(), alpha);

        graphics.centeredText(font, heading, width / 2, headingY, color);

        int underlineHalf = (int) (46 * progress);
        int underlineColor = withAlpha(theme.primaryColor(), alpha * 0.65f);
        graphics.fill(width / 2 - underlineHalf, headingY + 12, width / 2 + underlineHalf, headingY + 13, underlineColor);
    }

    private void renderNatureName(GuiGraphicsExtractor graphics, float elapsed, float screenAlpha) {
        if (elapsed < NAME_START || natureName.isEmpty()) {
            return;
        }

        float scale = 3.0f;
        int letterSpacing = 3;

        int totalScaledWidth = 0;
        for (int i = 0; i < natureName.length(); i++) {
            String ch = String.valueOf(natureName.charAt(i));
            totalScaledWidth += (int) (font.width(ch) * scale);
            if (i < natureName.length() - 1) {
                totalScaledWidth += (int) (letterSpacing * scale);
            }
        }

        float cursorX = (width - totalScaledWidth) / 2.0f;
        float baseY = height / 2.0f - (font.lineHeight * scale) / 2.0f;

        for (int i = 0; i < natureName.length(); i++) {
            String ch = String.valueOf(natureName.charAt(i));
            float charWidth = font.width(ch) * scale;
            float letterStart = NAME_START + i * LETTER_INTERVAL;

            if (elapsed >= letterStart) {
                float t = Mth.clamp((elapsed - letterStart) / LETTER_ANIM_DURATION, 0.0f, 1.0f);
                float eased = easeOutCubic(t);
                float letterAlpha = screenAlpha * eased;
                float yOffset = (1.0f - eased) * 14.0f;
                float popScale = scale * (1.0f + (1.0f - eased) * 0.35f);

                int mainColor = blendColors(theme.accentColor(), theme.primaryColor(), eased);
                int drawColor = withAlpha(mainColor, letterAlpha);
                int glowColor = withAlpha(theme.accentColor(), letterAlpha * 0.35f);

                float centerX = cursorX + charWidth / 2.0f;
                float centerY = baseY + (font.lineHeight * scale) / 2.0f + yOffset;

                graphics.pose().pushMatrix();
                graphics.pose().translate(centerX, centerY);
                graphics.pose().scale(popScale, popScale);
                float drawX = -font.width(ch) / 2.0f;
                float drawY = -font.lineHeight / 2.0f;
                graphics.text(font, ch, (int) drawX, (int) drawY - 1, glowColor, false);
                graphics.text(font, ch, (int) drawX, (int) drawY, drawColor, true);
                graphics.pose().popMatrix();
            }

            cursorX += charWidth + letterSpacing * scale;
        }
    }

    private void renderAwakenLine(GuiGraphicsExtractor graphics, float elapsed, float awakenStart, float screenAlpha) {
        if (elapsed < awakenStart) {
            return;
        }
        float progress = easeOutCubic(Mth.clamp((elapsed - awakenStart) / AWAKEN_FADE_DURATION, 0.0f, 1.0f));
        float alpha = screenAlpha * progress;
        if (alpha <= 0.01f) {
            return;
        }

        Component awakened = Component.translatable("screen.anankor.nature_reveal.awakened");
        int y = (int) (height * 0.72f) + (int) ((1.0f - progress) * 8.0f);
        int color = withAlpha(theme.accentColor(), alpha);
        graphics.centeredText(font, awakened, width / 2, y, color);
    }

    private static float positiveMod(float value) {
        float m = value % 1.0f;
        return m < 0.0f ? m + 1.0f : m;
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0f - t;
        return 1.0f - inv * inv * inv;
    }

    private static float easeInOutSine(float t) {
        return -(Mth.cos(Mth.PI * t) - 1.0f) / 2.0f;
    }

    private static int withAlpha(int rgb, float alpha) {
        int a = Mth.clamp((int) (alpha * 255.0f), 0, 255);
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    private static int blendColors(int fromRgb, int toRgb, float t) {
        int r1 = (fromRgb >> 16) & 0xFF;
        int g1 = (fromRgb >> 8) & 0xFF;
        int b1 = fromRgb & 0xFF;
        int r2 = (toRgb >> 16) & 0xFF;
        int g2 = (toRgb >> 8) & 0xFF;
        int b2 = toRgb & 0xFF;
        int r = (int) Mth.lerp(t, r1, r2);
        int g = (int) Mth.lerp(t, g1, g2);
        int b = (int) Mth.lerp(t, b1, b2);
        return (r << 16) | (g << 8) | b;
    }

    private record AmbientMote(
            float x,
            float y,
            float vx,
            float vy,
            int size,
            float baseAlpha,
            float phase
    ) {
    }

    private record NatureTheme(
            int bgTop,
            int bgBottom,
            int primaryColor,
            int accentColor,
            int headingColor,
            float verticalDrift
    ) {
        private static NatureTheme forNature(Nature nature) {
            return switch (nature) {
                case FIRE -> new NatureTheme(0x1B0703, 0x0C0201, 0xFF6B1A, 0xFFC857, 0xFFE3C2, -0.055f);
                case WATER -> new NatureTheme(0x031120, 0x02070F, 0x38BDF8, 0xA5F3FC, 0xE0F7FF, -0.032f);
                case EARTH -> new NatureTheme(0x0F140A, 0x060804, 0x74B816, 0xD99B26, 0xE6F2D5, 0.022f);
                case SPACE -> new NatureTheme(0x0A041C, 0x03010A, 0xA855F7, 0xE0E7FF, 0xDDD6FE, -0.018f);
                case ELECTRICITY -> new NatureTheme(0x050E1C, 0x02050B, 0x22D3EE, 0xFDE047, 0xCFFAFE, -0.045f);
                case LIGHT -> new NatureTheme(0x1C1707, 0x0D0A03, 0xFACC15, 0xFFFBEB, 0xFEF9C3, -0.038f);
                case DARK -> new NatureTheme(0x09030D, 0x020104, 0x9333EA, 0xC084FC, 0xE9D5FF, 0.025f);
            };
        }
    }
}
