package com.anankor.mod.nature.client;

import com.anankor.mod.anankor;
import com.anankor.mod.nature.client.ChunkyVoxelAlphabet.Layout;
import com.anankor.mod.nature.client.ChunkyVoxelAlphabet.VoxelBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Low-angle underwater trench with rippling surface overhead, left-side prismarine monument,
 * circular conduit crest, and buoyant fluid-wave lettering for WATER.
 */
final class WaterNatureRevealRenderer implements NatureSceneRenderer {
    private static final float HEADING_START = 0.20f;
    private static final float HEADING_DURATION = 0.55f;
    private static final float CREST_START = 0.30f;
    private static final float CREST_DURATION = 0.80f;
    private static final float TITLE_START = 0.65f;
    private static final float TITLE_ASSEMBLE_DURATION = 1.65f;
    private static final float AWAKEN_START = 2.60f;
    private static final float AWAKEN_DURATION = 0.70f;
    private static final int ENV_W = 320;
    private static final int ENV_H = 180;

    private static final Identifier ENV_TRENCH = tex("env_trench.png");
    private static final Identifier MONUMENT_LEFT = tex("monument_left.png");
    private static final Identifier WATER_FLOW = tex("water_flow.png");
    private static final Identifier CREST_CONDUIT = tex("crest_conduit.png");
    private static final Identifier[] CREST_HEARTS = {
            tex("crest_heart_0.png"), tex("crest_heart_1.png"),
            tex("crest_heart_2.png"), tex("crest_heart_3.png")
    };
    private static final Identifier[] WATER_VOXELS = {
            tex("water_voxel_0.png"), tex("water_voxel_1.png"),
            tex("water_voxel_2.png"), tex("water_voxel_3.png")
    };

    private final Layout layout;
    private final List<Bubble> bubbles = new ArrayList<>();

    WaterNatureRevealRenderer(String natureName) {
        this.layout = ChunkyVoxelAlphabet.build(natureName);
        Random rng = new Random(2049L);
        for (int i = 0; i < 40; i++) {
            bubbles.add(new Bubble(
                    rng.nextFloat(), rng.nextFloat(),
                    0.05f + rng.nextFloat() * 0.11f,
                    2 + rng.nextInt(3) * 2,
                    rng.nextFloat() * 6.28f
            ));
        }
    }

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/water/" + name);
    }

    @Override
    public void render(
            GuiGraphicsExtractor graphics, Font font, int width, int height,
            float elapsed, float masterAlpha, Component headingText, Component awakenedText
    ) {
        float px = Mth.sin(elapsed * 0.40f) * 5.0f;
        float py = Mth.cos(elapsed * 0.30f) * 2.5f;

        // 1. Deep ocean trench backdrop + rippling overhead water surface
        graphics.pose().pushMatrix();
        graphics.pose().translate(-9.0f + px * 0.4f, -6.0f + py * 0.4f);
        graphics.pose().scale((width + 18.0f) / ENV_W, (height + 12.0f) / ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, ENV_TRENCH, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();

        renderOverheadSurfaceWaves(graphics, width, height, elapsed, masterAlpha);
        renderBackCaustics(graphics, width, height, elapsed, masterAlpha);

        // 2. Asymmetric left-side sunken prismarine monument & sloping trench seabed
        graphics.pose().pushMatrix();
        graphics.pose().translate(-12.0f + px * 0.9f, -4.0f + py * 0.7f);
        graphics.pose().scale((width + 24.0f) / ENV_W, (height + 14.0f) / ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, MONUMENT_LEFT, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();

        // 3. Circular Conduit Ring Crest anchored above the left-side monument
        renderConduitCrest(graphics, width, height, elapsed, masterAlpha, px * 0.9f);

        // 4. Fluid tall-proportioned WATER title emerging from the ocean current on right-center
        renderFluidTitle(graphics, width, height, elapsed, masterAlpha);

        // 5. Foreground sunbeams & rising bubbles passing IN FRONT OF the title for underwater depth
        renderFrontCurrentAndBubbles(graphics, width, height, elapsed, masterAlpha);
        renderHeading(graphics, font, width, height, elapsed, masterAlpha, headingText);
        renderAwakened(graphics, font, width, height, elapsed, masterAlpha, awakenedText);
    }

    private void renderOverheadSurfaceWaves(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        int surfH = Math.max(12, (int) (height * 0.14f));
        float scrollU = (elapsed * 18.0f) % 48.0f;
        for (int x = -48; x < width + 48; x += 48) {
            int waveY = (int) (Mth.sin(elapsed * 2.0f + x * 0.04f) * 3.0f);
            graphics.pose().pushMatrix();
            graphics.pose().translate(x + scrollU, waveY - 2);
            graphics.pose().scale(3.0f, surfH / 16.0f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, WATER_FLOW, 0, 0, 0, 0, 16, 16, 16, 64, withAlpha(0xBAE6FD, masterAlpha * 0.42f));
            graphics.pose().popMatrix();
        }
    }

    private void renderBackCaustics(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        for (int i = 0; i < 4; i++) {
            int bx = (int) (width * (0.28f + i * 0.19f) + Mth.sin(elapsed * 0.7f + i * 1.4f) * 16.0f);
            int col = withAlpha(0x67E8F9, masterAlpha * (0.06f + 0.03f * Mth.sin(elapsed * 1.5f + i)));
            for (int step = 0; step < 10; step++) {
                int y0 = step * (height / 10);
                int y1 = (step + 1) * (height / 10);
                graphics.fill(bx + step * 7, y0, bx + step * 7 + 22, y1, col);
            }
        }
    }

    private void renderConduitCrest(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float px
    ) {
        if (elapsed < CREST_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - CREST_START) / CREST_DURATION, 0.0f, 1.0f));
        int scale = Math.max(1, Math.min(2, Math.min(width, height) / 210));
        int size = 80 * scale;
        int cx = (int) (width * 0.18f + px);
        int cy = (int) (height * 0.40f) + (int) (Mth.sin(elapsed * 1.6f) * 4.0f);

        int tint = withAlpha(0xFFFFFF, masterAlpha * p);
        graphics.pose().pushMatrix();
        graphics.pose().translate(cx - size / 2.0f, cy - size / 2.0f);
        graphics.pose().scale(scale, scale);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_CONDUIT, 0, 0, 0, 0, 80, 80, 80, 80, tint);
        int heartFrame = ((int) (elapsed * 4.5f)) & 3;
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_HEARTS[heartFrame], 24, 24, 0, 0, 32, 32, 32, 32, tint);
        graphics.pose().popMatrix();
    }

    private void renderFluidTitle(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha
    ) {
        if (elapsed < TITLE_START) return;
        float assemble = Mth.clamp((elapsed - TITLE_START) / TITLE_ASSEMBLE_DURATION, 0.0f, 1.0f);

        // Tall, fluid ocean-pillar proportions placed right-of-center over the deep trench
        int stepX = Mth.clamp((int) (width * 0.56f) / layout.gridWidth(), 5, 11);
        int stepY = Math.round(stepX * 1.18f);
        int originX = (int) (width * 0.61f) - (layout.gridWidth() * stepX) / 2;
        int originY = (int) (height * 0.50f) - (layout.gridHeight() * stepY) / 2;

        for (VoxelBlock cell : layout.blocks()) {
            float normX = cell.gridX() / (float) Math.max(1, layout.gridWidth());
            float delay = normX * 0.42f;
            float localT = Mth.clamp((assemble - delay) / 0.46f, 0.0f, 1.0f);
            if (localT <= 0.0f) continue;

            float e = easeInOutSine(localT);
            float currentPushX = -(1.0f - e) * 42.0f;
            float waveY = Mth.sin(elapsed * 3.4f - cell.gridX() * 0.45f);
            float drawX = originX + cell.gridX() * stepX + currentPushX;
            float drawY = originY + cell.gridY() * stepY + waveY * (1.0f - e) * 18.0f + (localT >= 1.0f ? waveY * 1.8f : 0.0f);

            int frame = ((int) (elapsed * 3.5f + cell.gridX() * 0.3f - cell.gridY() * 0.25f)) & 3;
            int tint = localT < 0.9f ? blendColors(0xFF99F6E4, 0xFFFFFFFF, e) : 0xFFFFFF;

            graphics.pose().pushMatrix();
            graphics.pose().translate(Math.round(drawX), Math.round(drawY));
            graphics.pose().scale((stepX * 20.0f / 16.0f) / 20.0f, (stepY * 20.0f / 16.0f) / 20.0f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, WATER_VOXELS[frame], 0, 0, 0, 0, 20, 20, 20, 20,
                    withAlpha(tint, masterAlpha * e));
            graphics.pose().popMatrix();
        }
    }

    private void renderFrontCurrentAndBubbles(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        // Subtle foreground caustic shimmer ribbons sweeping across the title
        for (int i = 0; i < 3; i++) {
            int rx = (int) (((i * 0.34f + elapsed * 0.09f) % 1.2f - 0.1f) * width);
            int ry = (int) (height * (0.42f + i * 0.11f));
            graphics.fill(rx, ry, rx + 46, ry + 2, withAlpha(0xA5F3FC, masterAlpha * 0.22f));
        }
        for (Bubble b : bubbles) {
            float x = positiveMod(b.x() + Mth.sin(elapsed * 2.2f + b.phase()) * 0.015f) * width;
            float y = positiveMod(b.y() - b.speedY() * elapsed) * height;
            int ix = ((int) x) & ~1;
            int iy = ((int) y) & ~1;
            graphics.fill(ix, iy, ix + b.size(), iy + b.size(), withAlpha(0xBAE6FD, masterAlpha * 0.58f));
        }
    }

    private void renderHeading(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < HEADING_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - HEADING_START) / HEADING_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, (int) (width * 0.61f), Math.max(12, (int) (height * 0.16f)), withAlpha(0xE0F2FE, masterAlpha * p));
    }

    private void renderAwakened(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < AWAKEN_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - AWAKEN_START) / AWAKEN_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, (int) (width * 0.61f), (int) (height * 0.80f), withAlpha(0xECFEFF, masterAlpha * p));
    }

    private static float positiveMod(float v) {
        float m = v % 1.0f;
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
        return (Mth.clamp((int) (alpha * 255.0f), 0, 255) << 24) | (rgb & 0x00FFFFFF);
    }

    private static int blendColors(int fromRgb, int toRgb, float t) {
        int r = (int) Mth.lerp(t, (fromRgb >> 16) & 0xFF, (toRgb >> 16) & 0xFF);
        int g = (int) Mth.lerp(t, (fromRgb >> 8) & 0xFF, (toRgb >> 8) & 0xFF);
        int b = (int) Mth.lerp(t, fromRgb & 0xFF, toRgb & 0xFF);
        return (r << 16) | (g << 8) | b;
    }

    private record Bubble(float x, float y, float speedY, int size, float phase) {
    }
}
