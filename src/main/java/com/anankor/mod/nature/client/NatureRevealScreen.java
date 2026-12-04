package com.anankor.mod.nature.client;

import com.anankor.mod.anankor;
import com.anankor.mod.nature.Nature;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Handcrafted fullscreen title sequence for a player's newly assigned Nature.
 */
public class NatureRevealScreen extends Screen {
    private static final float FADE_IN_DURATION = 0.80f;
    private static final float HEADING_START = 0.45f;
    private static final float HEADING_DURATION = 0.85f;
    private static final float EMBLEM_START = 0.35f;
    private static final float EMBLEM_DURATION = 1.65f;
    private static final float NAME_START = 1.35f;
    private static final float NAME_DURATION = 1.55f;
    private static final float AWAKEN_START = 3.25f;
    private static final float AWAKEN_DURATION = 0.90f;
    private static final float HOLD_AFTER_AWAKEN = 2.80f;
    private static final float FADE_OUT_DURATION = 0.95f;

    private static final int TEXTURE_SIZE = 256;

    private final Nature nature;
    private final NatureIdentity identity;
    private final String headingText;
    private final String natureName;
    private final String awakenedText;
    private final Identifier coreTexture;
    private final Identifier ringTexture;

    private long startNanos;
    private boolean closingStarted;
    private float closingStartSeconds;

    public NatureRevealScreen(Nature nature) {
        super(Component.translatable("screen.anankor.nature_reveal.heading"));
        this.nature = nature;
        this.identity = NatureIdentity.forNature(nature);
        this.headingText = trackUppercase(Component.translatable("screen.anankor.nature_reveal.heading").getString());
        this.natureName = Component.translatable(nature.getTranslationKey()).getString().toUpperCase(Locale.ROOT);
        this.awakenedText = trackUppercase(Component.translatable("screen.anankor.nature_reveal.awakened").getString());
        String id = nature.getId();
        this.coreTexture = Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/" + id + "_core.png");
        this.ringTexture = Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/" + id + "_ring.png");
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
        // Rendered manually in extractRenderState for controlled cinematic composition.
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

        renderField(graphics, masterAlpha);
        renderEmblem(graphics, elapsed, masterAlpha);
        renderHeading(graphics, elapsed, masterAlpha);
        renderNatureTitle(graphics, elapsed, masterAlpha);
        renderAwakenedLine(graphics, elapsed, masterAlpha);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void renderField(GuiGraphicsExtractor graphics, float masterAlpha) {
        int top = withAlpha(identity.fieldTop(), masterAlpha * 0.96f);
        int bottom = withAlpha(identity.fieldBottom(), masterAlpha * 0.98f);
        graphics.fillGradient(0, 0, width, height, top, bottom);
    }

    private void renderEmblem(GuiGraphicsExtractor graphics, float elapsed, float masterAlpha) {
        if (elapsed < EMBLEM_START) {
            return;
        }

        float intro = easeOutCubic(Mth.clamp((elapsed - EMBLEM_START) / EMBLEM_DURATION, 0.0f, 1.0f));
        float emblemSize = Math.min(width, height) * 0.56f;
        emblemSize = Mth.clamp(emblemSize, 150.0f, 240.0f);
        float baseScale = emblemSize / TEXTURE_SIZE;

        float cx = width * 0.5f;
        float cy = height * 0.49f;

        float coreScale = baseScale;
        float ringScale = baseScale;
        float coreRot = 0.0f;
        float ringRot = 0.0f;
        float coreYOffset = 0.0f;
        float ringAlpha = 0.44f;
        float coreAlpha = 0.62f;

        switch (nature) {
            case FIRE -> {
                coreScale *= 0.88f + 0.12f * intro + 0.015f * Mth.sin(elapsed * 2.4f);
                ringScale *= 0.92f + 0.08f * intro;
                coreYOffset = (1.0f - intro) * 14.0f;
                ringRot = elapsed * 0.09f + 0.012f * Mth.sin(elapsed * 6.5f);
            }
            case WATER -> {
                float tide = Mth.sin(elapsed * 1.35f);
                coreYOffset = tide * 4.5f;
                coreRot = 0.04f * Mth.sin(elapsed * 0.9f);
                ringRot = -elapsed * 0.14f;
                coreScale *= 0.90f + 0.10f * intro;
                ringScale *= 0.94f + 0.06f * intro;
            }
            case EARTH -> {
                float lock = easeOutQuart(Mth.clamp((elapsed - EMBLEM_START) / 1.15f, 0.0f, 1.0f));
                ringRot = (1.0f - lock) * (Mth.PI * 0.25f);
                coreScale *= 0.96f + 0.04f * lock;
                ringScale *= 1.06f - 0.06f * lock;
                coreYOffset = (1.0f - lock) * -6.0f;
            }
            case SPACE -> {
                coreRot = elapsed * 0.08f;
                ringRot = -elapsed * 0.11f;
                float aperture = easeOutCubic(Mth.clamp((elapsed - EMBLEM_START) / 1.4f, 0.0f, 1.0f));
                coreScale *= 0.45f + 0.55f * aperture;
                ringScale *= 1.14f - 0.14f * aperture;
            }
            case ELECTRICITY -> {
                float snap = easeOutQuint(Mth.clamp((elapsed - EMBLEM_START) / 0.75f, 0.0f, 1.0f));
                float stepAngle = (float) Math.floor(elapsed * 2.0f) * 0.06f;
                ringRot = stepAngle;
                coreScale *= 0.84f + 0.16f * snap;
                float arcPulse = Mth.clamp(Mth.sin(elapsed * 19.0f), 0.0f, 1.0f);
                ringAlpha = 0.34f + 0.18f * (arcPulse > 0.92f ? 1.0f : 0.0f);
            }
            case LIGHT -> {
                float bloom = easeOutQuart(Mth.clamp((elapsed - EMBLEM_START) / 1.55f, 0.0f, 1.0f));
                coreScale *= 0.25f + 0.75f * bloom;
                ringScale *= 0.72f + 0.28f * bloom;
                ringRot = elapsed * 0.07f;
                coreRot = -elapsed * 0.035f;
            }
            case DARK -> {
                coreRot = -0.18f + elapsed * 0.04f;
                ringRot = elapsed * 0.075f;
                coreScale *= 0.92f + 0.08f * intro;
                ringAlpha = 0.36f;
                coreAlpha = 0.54f;
            }
        }

        drawRotatedLayer(graphics, ringTexture, cx, cy, ringScale, ringRot,
                withAlpha(identity.emblemRingColor(), masterAlpha * intro * ringAlpha));
        drawRotatedLayer(graphics, coreTexture, cx, cy + coreYOffset, coreScale, coreRot,
                withAlpha(identity.emblemCoreColor(), masterAlpha * intro * coreAlpha));
    }

    private void drawRotatedLayer(
            GuiGraphicsExtractor graphics,
            Identifier texture,
            float centerX,
            float centerY,
            float scale,
            float angleRadians,
            int color
    ) {
        if (((color >>> 24) & 0xFF) == 0) {
            return;
        }
        graphics.pose().pushMatrix();
        graphics.pose().translate(centerX, centerY);
        if (angleRadians != 0.0f) {
            graphics.pose().rotate(angleRadians);
        }
        graphics.pose().scale(scale, scale);
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                texture,
                -TEXTURE_SIZE / 2,
                -TEXTURE_SIZE / 2,
                0.0f,
                0.0f,
                TEXTURE_SIZE,
                TEXTURE_SIZE,
                TEXTURE_SIZE,
                TEXTURE_SIZE,
                color
        );
        graphics.pose().popMatrix();
    }

    private void renderHeading(GuiGraphicsExtractor graphics, float elapsed, float masterAlpha) {
        if (elapsed < HEADING_START) {
            return;
        }
        float progress = easeOutCubic(Mth.clamp((elapsed - HEADING_START) / HEADING_DURATION, 0.0f, 1.0f));
        float alpha = masterAlpha * progress * 0.85f;
        if (alpha <= 0.01f) {
            return;
        }

        int y = Math.max(24, (int) (height * 0.15f));
        graphics.pose().pushMatrix();
        graphics.pose().translate(width * 0.5f, y);
        graphics.pose().scale(0.92f, 0.92f);
        graphics.text(
                font,
                headingText,
                -font.width(headingText) / 2,
                -font.lineHeight / 2,
                withAlpha(identity.headingColor(), alpha),
                false
        );
        graphics.pose().popMatrix();
    }

    private void renderNatureTitle(GuiGraphicsExtractor graphics, float elapsed, float masterAlpha) {
        if (elapsed < NAME_START || natureName.isEmpty()) {
            return;
        }

        float reveal = Mth.clamp((elapsed - NAME_START) / NAME_DURATION, 0.0f, 1.0f);
        float maxTextWidth = width * 0.74f;
        float baseTracking = 5.0f;
        float unscaledWidth = measureTrackedWidth(natureName, baseTracking);
        float scale = Math.min(3.75f, maxTextWidth / Math.max(1.0f, unscaledWidth));
        scale = Math.max(1.8f, scale);

        float centerX = width * 0.5f;
        float centerY = height * 0.49f;

        switch (nature) {
            case FIRE -> renderThermalRiseTitle(graphics, reveal, masterAlpha, centerX, centerY, scale, baseTracking);
            case WATER -> renderTidalWaveTitle(graphics, elapsed, reveal, masterAlpha, centerX, centerY, scale, baseTracking);
            case EARTH -> renderTectonicGateTitle(graphics, reveal, masterAlpha, centerX, centerY, scale, baseTracking);
            case SPACE -> renderHorizonCollapseTitle(graphics, reveal, masterAlpha, centerX, centerY, scale, baseTracking);
            case ELECTRICITY -> renderArcScanTitle(graphics, reveal, masterAlpha, centerX, centerY, scale, baseTracking);
            case LIGHT -> renderSolarExposureTitle(graphics, reveal, masterAlpha, centerX, centerY, scale, baseTracking);
            case DARK -> renderEclipseUnveilTitle(graphics, reveal, masterAlpha, centerX, centerY, scale, baseTracking);
        }
    }

    private void renderThermalRiseTitle(
            GuiGraphicsExtractor graphics, float reveal, float masterAlpha,
            float centerX, float centerY, float scale, float tracking
    ) {
        float eased = easeOutCubic(reveal);
        float totalW = measureTrackedWidth(natureName, tracking) * scale;
        float totalH = font.lineHeight * scale;
        int left = (int) (centerX - totalW / 2.0f) - 8;
        int right = (int) (centerX + totalW / 2.0f) + 8;
        int bottom = (int) (centerY + totalH / 2.0f) + 4;
        int top = (int) (centerY - totalH / 2.0f) - 4;
        int curtainTop = (int) Mth.lerp(eased, bottom, top);

        graphics.enableScissor(left, curtainTop, right, bottom);
        drawTrackedTitle(graphics, centerX, centerY + (1.0f - eased) * 5.0f, scale, tracking,
                withAlpha(identity.titleColor(), masterAlpha),
                withAlpha(identity.titleShadowColor(), masterAlpha * 0.65f));
        graphics.disableScissor();

        if (reveal > 0.04f && reveal < 0.98f) {
            int bandTop = Math.max(top, curtainTop - 2);
            int bandBottom = Math.min(bottom, curtainTop + 6);
            graphics.enableScissor(left, bandTop, right, bandBottom);
            drawTrackedTitle(graphics, centerX, centerY + (1.0f - eased) * 5.0f, scale, tracking,
                    withAlpha(identity.highlightColor(), masterAlpha * 0.95f), 0);
            graphics.disableScissor();
        }
    }

    private void renderTidalWaveTitle(
            GuiGraphicsExtractor graphics, float elapsed, float reveal, float masterAlpha,
            float centerX, float centerY, float scale, float tracking
    ) {
        float settled = easeOutCubic(reveal);
        float totalUnscaled = measureTrackedWidth(natureName, tracking);
        float cursor = centerX - (totalUnscaled * scale) / 2.0f;

        for (int i = 0; i < natureName.length(); i++) {
            String ch = String.valueOf(natureName.charAt(i));
            float w = font.width(ch) * scale;
            float charPhase = Mth.clamp((reveal * 1.35f) - i * 0.045f, 0.0f, 1.0f);
            float e = easeInOutSine(charPhase);
            float waveY = Mth.sin(i * 0.65f - elapsed * 4.5f) * (1.0f - settled) * 11.0f;
            float alpha = masterAlpha * e;

            if (alpha > 0.01f) {
                float gx = cursor + w / 2.0f;
                if (settled < 0.95f) {
                    drawSingleGlyph(graphics, ch, gx, centerY + waveY * 1.4f + 2.0f, scale,
                            withAlpha(identity.highlightColor(), alpha * (1.0f - settled) * 0.35f), false);
                }
                drawSingleGlyph(graphics, ch, gx, centerY + waveY, scale,
                        withAlpha(identity.titleColor(), alpha), true);
            }
            cursor += w + tracking * scale;
        }
    }

    private void renderTectonicGateTitle(
            GuiGraphicsExtractor graphics, float reveal, float masterAlpha,
            float centerX, float centerY, float scale, float tracking
    ) {
        float gate = easeOutQuart(reveal);
        float totalW = measureTrackedWidth(natureName, tracking) * scale;
        float totalH = font.lineHeight * scale;
        int halfOpen = (int) ((totalW * 0.5f + 12.0f) * gate);
        int top = (int) (centerY - totalH / 2.0f) - 6;
        int bottom = (int) (centerY + totalH / 2.0f) + 6;
        float settleY = (1.0f - gate) * -2.5f;

        if (halfOpen > 1) {
            graphics.enableScissor((int) centerX - halfOpen, top, (int) centerX + halfOpen, bottom);
            drawTrackedTitle(graphics, centerX, centerY + settleY, scale, tracking,
                    withAlpha(identity.titleColor(), masterAlpha),
                    withAlpha(identity.titleShadowColor(), masterAlpha * 0.8f));
            graphics.disableScissor();
        }
    }

    private void renderHorizonCollapseTitle(
            GuiGraphicsExtractor graphics, float reveal, float masterAlpha,
            float centerX, float centerY, float scale, float tracking
    ) {
        float focus = easeOutQuart(reveal);
        float dynamicTracking = Mth.lerp(focus, tracking + 22.0f, tracking);
        float alpha = masterAlpha * easeOutCubic(Mth.clamp(reveal * 1.25f, 0.0f, 1.0f));

        if (focus < 0.96f) {
            drawTrackedTitle(graphics, centerX, centerY, scale * Mth.lerp(focus, 1.04f, 1.0f), dynamicTracking + 4.0f,
                    withAlpha(identity.highlightColor(), alpha * (1.0f - focus) * 0.32f), 0);
        }
        drawTrackedTitle(graphics, centerX, centerY, scale, dynamicTracking,
                withAlpha(identity.titleColor(), alpha),
                withAlpha(identity.titleShadowColor(), alpha * 0.55f));
    }

    private void renderArcScanTitle(
            GuiGraphicsExtractor graphics, float reveal, float masterAlpha,
            float centerX, float centerY, float scale, float tracking
    ) {
        float scan = easeOutCubic(reveal);
        float totalW = measureTrackedWidth(natureName, tracking) * scale;
        float totalH = font.lineHeight * scale;
        int left = (int) (centerX - totalW / 2.0f) - 8;
        int right = (int) (centerX + totalW / 2.0f) + 8;
        int top = (int) (centerY - totalH / 2.0f) - 6;
        int bottom = (int) (centerY + totalH / 2.0f) + 6;
        int scanX = (int) Mth.lerp(scan, left, right);

        if (scanX > left) {
            graphics.enableScissor(left, top, scanX, bottom);
            drawTrackedTitle(graphics, centerX, centerY, scale, tracking,
                    withAlpha(identity.titleColor(), masterAlpha),
                    withAlpha(identity.titleShadowColor(), masterAlpha * 0.7f));
            graphics.disableScissor();
        }

        if (reveal > 0.02f && reveal < 0.98f) {
            int beamLeft = Math.max(left, scanX - 10);
            int beamRight = Math.min(right, scanX + 4);
            graphics.enableScissor(beamLeft, top, beamRight, bottom);
            drawTrackedTitle(graphics, centerX + 1.5f, centerY, scale, tracking,
                    withAlpha(identity.highlightColor(), masterAlpha), 0);
            graphics.disableScissor();
        }
    }

    private void renderSolarExposureTitle(
            GuiGraphicsExtractor graphics, float reveal, float masterAlpha,
            float centerX, float centerY, float scale, float tracking
    ) {
        float exposure = easeOutQuart(reveal);
        float totalW = measureTrackedWidth(natureName, tracking) * scale;
        float totalH = font.lineHeight * scale;
        int halfW = (int) ((totalW * 0.5f + 16.0f) * exposure);
        int top = (int) (centerY - totalH / 2.0f) - 6;
        int bottom = (int) (centerY + totalH / 2.0f) + 6;
        int color = blendColors(identity.highlightColor(), identity.titleColor(), exposure);

        if (halfW > 1) {
            graphics.enableScissor((int) centerX - halfW, top, (int) centerX + halfW, bottom);
            drawTrackedTitle(graphics, centerX, centerY, scale, tracking,
                    withAlpha(color, masterAlpha * exposure),
                    withAlpha(identity.titleShadowColor(), masterAlpha * exposure * 0.45f));
            graphics.disableScissor();
        }
    }

    private void renderEclipseUnveilTitle(
            GuiGraphicsExtractor graphics, float reveal, float masterAlpha,
            float centerX, float centerY, float scale, float tracking
    ) {
        float unveil = easeInOutSine(reveal);
        float totalW = measureTrackedWidth(natureName, tracking) * scale;
        float totalH = font.lineHeight * scale;
        int left = (int) (centerX - totalW / 2.0f) - 10;
        int right = (int) (centerX + totalW / 2.0f) + 10;
        int top = (int) (centerY - totalH / 2.0f) - 6;
        int bottom = (int) (centerY + totalH / 2.0f) + 6;
        int sweepLeft = (int) Mth.lerp(unveil, right, left);

        if (sweepLeft < right) {
            graphics.enableScissor(sweepLeft, top, right, bottom);
            drawTrackedTitle(graphics, centerX, centerY, scale, tracking,
                    withAlpha(identity.titleColor(), masterAlpha * unveil),
                    withAlpha(identity.titleShadowColor(), masterAlpha * unveil * 0.75f));
            graphics.disableScissor();
        }
    }

    private void drawTrackedTitle(
            GuiGraphicsExtractor graphics,
            float centerX,
            float centerY,
            float scale,
            float tracking,
            int color,
            int shadowColor
    ) {
        float totalUnscaled = measureTrackedWidth(natureName, tracking);
        float cursor = centerX - (totalUnscaled * scale) / 2.0f;

        for (int i = 0; i < natureName.length(); i++) {
            String ch = String.valueOf(natureName.charAt(i));
            float w = font.width(ch) * scale;
            float gx = cursor + w / 2.0f;

            if (((shadowColor >>> 24) & 0xFF) > 0) {
                drawSingleGlyph(graphics, ch, gx + 1.5f, centerY + 2.0f, scale, shadowColor, false);
            }
            drawSingleGlyph(graphics, ch, gx, centerY, scale, color, false);
            cursor += w + tracking * scale;
        }
    }

    private void drawSingleGlyph(
            GuiGraphicsExtractor graphics,
            String ch,
            float centerX,
            float centerY,
            float scale,
            int color,
            boolean dropShadow
    ) {
        if (((color >>> 24) & 0xFF) == 0) {
            return;
        }
        graphics.pose().pushMatrix();
        graphics.pose().translate(centerX, centerY);
        graphics.pose().scale(scale, scale);
        graphics.text(font, ch, -font.width(ch) / 2, -font.lineHeight / 2, color, dropShadow);
        graphics.pose().popMatrix();
    }

    private float measureTrackedWidth(String text, float tracking) {
        if (text.isEmpty()) {
            return 0.0f;
        }
        float total = 0.0f;
        for (int i = 0; i < text.length(); i++) {
            total += font.width(String.valueOf(text.charAt(i)));
            if (i < text.length() - 1) {
                total += tracking;
            }
        }
        return total;
    }

    private void renderAwakenedLine(GuiGraphicsExtractor graphics, float elapsed, float masterAlpha) {
        if (elapsed < AWAKEN_START) {
            return;
        }
        float progress = easeOutCubic(Mth.clamp((elapsed - AWAKEN_START) / AWAKEN_DURATION, 0.0f, 1.0f));
        float alpha = masterAlpha * progress * 0.90f;
        if (alpha <= 0.01f) {
            return;
        }

        int y = (int) (height * 0.83f);
        graphics.pose().pushMatrix();
        graphics.pose().translate(width * 0.5f, y);
        graphics.pose().scale(0.95f, 0.95f);
        graphics.text(
                font,
                awakenedText,
                -font.width(awakenedText) / 2,
                -font.lineHeight / 2,
                withAlpha(identity.awakenedColor(), alpha),
                false
        );
        graphics.pose().popMatrix();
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

    private static String trackUppercase(String text) {
        String upper = text.trim().toUpperCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder(upper.length() * 2);
        for (int i = 0; i < upper.length(); i++) {
            char c = upper.charAt(i);
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(c);
        }
        return sb.toString();
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0f - t;
        return 1.0f - inv * inv * inv;
    }

    private static float easeOutQuart(float t) {
        float inv = 1.0f - t;
        return 1.0f - inv * inv * inv * inv;
    }

    private static float easeOutQuint(float t) {
        float inv = 1.0f - t;
        return 1.0f - inv * inv * inv * inv * inv;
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

    private record NatureIdentity(
            int fieldTop,
            int fieldBottom,
            int emblemCoreColor,
            int emblemRingColor,
            int headingColor,
            int titleColor,
            int titleShadowColor,
            int highlightColor,
            int awakenedColor
    ) {
        private static NatureIdentity forNature(Nature nature) {
            return switch (nature) {
                case FIRE -> new NatureIdentity(
                        0x0D0605, 0x050202,
                        0xD9531E, 0x8C2D12,
                        0xC9A99A, 0xFFB84D, 0x4A1508, 0xFFF2D6, 0xE6C3A1
                );
                case WATER -> new NatureIdentity(
                        0x040B10, 0x020609,
                        0x2EA8C8, 0x155E75,
                        0x9FC5D1, 0xE2F8FF, 0x083344, 0x7DD3FC, 0xBAE6FD
                );
                case EARTH -> new NatureIdentity(
                        0x090A08, 0x040504,
                        0x8E7346, 0x4C5C3D,
                        0xA8A29E, 0xEAE4D7, 0x26241F, 0xD6B57C, 0xC2BCAD
                );
                case SPACE -> new NatureIdentity(
                        0x04030A, 0x020105,
                        0x8B5CF6, 0x4C1D95,
                        0xA5B4FC, 0xEEF2FF, 0x1E1B4B, 0xC4B5FD, 0xC7D2FE
                );
                case ELECTRICITY -> new NatureIdentity(
                        0x04080F, 0x020408,
                        0x38BDF8, 0x0369A1,
                        0x94A3B8, 0xF0F9FF, 0x0C4A6E, 0x7DD3FC, 0xBAE6FD
                );
                case LIGHT -> new NatureIdentity(
                        0x0E0C07, 0x060503,
                        0xEAB308, 0xA16207,
                        0xD6CEB8, 0xFFFBEB, 0x422006, 0xFFFFFF, 0xFDE68A
                );
                case DARK -> new NatureIdentity(
                        0x020203, 0x010102,
                        0x6B21A8, 0x3B0764,
                        0x94A3B8, 0xE2E8F0, 0x1E102E, 0xA855F7, 0xCBD5E1
                );
            };
        }
    }
}
