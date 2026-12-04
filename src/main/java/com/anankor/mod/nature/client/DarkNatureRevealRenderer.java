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
 * Deepslate cavern, blackstone ruins, drifting void mist, and shadow-emerging presentation for DARK.
 */
final class DarkNatureRevealRenderer implements NatureSceneRenderer {
    private static final float HEADING_START = 0.20f;
    private static final float HEADING_DURATION = 0.60f;
    private static final float SHRINE_START = 0.35f;
    private static final float SHRINE_DURATION = 0.85f;
    private static final float TITLE_START = 0.70f;
    private static final float TITLE_ASSEMBLE_DURATION = 1.75f;
    private static final float AWAKEN_START = 2.75f;
    private static final float AWAKEN_DURATION = 0.75f;
    private static final int ENV_W = 320;
    private static final int ENV_H = 180;

    private static final Identifier SKY_ABYSS = tex("sky_abyss.png");
    private static final Identifier RUINS_MID = tex("ruins_mid.png");
    private static final Identifier LEDGE_FORE = tex("ledge_fore.png");
    private static final Identifier DEEPSLATE_PILLAR = tex("deepslate_pillar.png");
    private static final Identifier CREST_SHRINE = tex("crest_shrine.png");
    private static final Identifier[][] VOXEL_CUBES = buildGrid("voxel_v", "_f", 4, 4);
    private static final Identifier[] CREST_VOIDS = buildSeq("crest_void_", 4);

    private final Layout layout;
    private final List<ShadowWisp> wisps = new ArrayList<>();

    DarkNatureRevealRenderer(String natureName) {
        this.layout = ChunkyVoxelAlphabet.build(natureName);
        Random rng = new Random(7701L);
        for (int i = 0; i < 32; i++) {
            wisps.add(new ShadowWisp(
                    rng.nextFloat(),
                    rng.nextFloat(),
                    0.015f + rng.nextFloat() * 0.03f,
                    -(0.015f + rng.nextFloat() * 0.03f),
                    2 + rng.nextInt(2) * 2,
                    rng.nextFloat() * 6.28f
            ));
        }
    }

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/dark/" + name);
    }

    private static Identifier[][] buildGrid(String prefix, String mid, int a, int b) {
        Identifier[][] arr = new Identifier[a][b];
        for (int i = 0; i < a; i++)
            for (int j = 0; j < b; j++) arr[i][j] = tex(prefix + i + mid + j + ".png");
        return arr;
    }

    private static Identifier[] buildSeq(String prefix, int count) {
        Identifier[] arr = new Identifier[count];
        for (int i = 0; i < count; i++) arr[i] = tex(prefix + i + ".png");
        return arr;
    }

    @Override
    public void render(
            GuiGraphicsExtractor graphics, Font font, int width, int height,
            float elapsed, float masterAlpha, Component headingText, Component awakenedText
    ) {
        float px = Mth.sin(elapsed * 0.22f) * 3.0f;
        float py = Mth.cos(elapsed * 0.16f) * 1.5f;

        renderAbyssBackdrop(graphics, width, height, elapsed, masterAlpha, px * 0.35f, py * 0.35f);
        renderCentralBlackstoneSpire(graphics, width, height, elapsed, masterAlpha, px * 0.6f);
        renderMidgroundRuins(graphics, width, height, masterAlpha, px * 0.85f, py * 0.65f);
        renderVoidMist(graphics, width, height, elapsed, masterAlpha);
        renderShadowVoxelTitle(graphics, width, height, elapsed, masterAlpha);
        renderForegroundLedge(graphics, width, height, masterAlpha, px * 1.4f, py * 1.1f);
        renderSoulWisps(graphics, width, height, elapsed, masterAlpha);
        renderHeading(graphics, font, width, height, elapsed, masterAlpha, headingText);
        renderAwakened(graphics, font, width, height, elapsed, masterAlpha, awakenedText);
    }

    private void renderAbyssBackdrop(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float px, float py
    ) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(-9.0f + px, -6.0f + py);
        graphics.pose().scale((width + 18.0f) / ENV_W, (height + 12.0f) / ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SKY_ABYSS, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();

        float pulse = 0.08f + 0.04f * Mth.sin(elapsed * 1.2f);
        graphics.fillGradient(0, height / 2, width, height, withAlpha(0x4C1D95, 0.0f), withAlpha(0x4C1D95, masterAlpha * pulse));
    }

    private void renderCentralBlackstoneSpire(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float px
    ) {
        int blockPx = Math.max(14, (Math.min(width, height) / 17) & ~1);
        int centerColX = (int) (width * 0.5f + px);
        int altarTopY = (int) (height * 0.31f);
        int basinY = (int) (height * 0.89f);

        int rows = (basinY - altarTopY) / blockPx + 1;
        for (int row = 0; row < rows; row++) {
            int y = altarTopY + row * blockPx;
            int halfCols = row == 0 ? 2 : 1;
            int tint = withAlpha(row == 0 ? 0xD0CCE0 : 0x7A748E, masterAlpha * 0.90f);
            for (int dx = -halfCols; dx < halfCols; dx++) {
                drawDeepslateBlock(graphics, centerColX + dx * blockPx, y, blockPx, tint);
            }
        }

        if (elapsed < SHRINE_START) return;
        float p = easeInOutSine(Mth.clamp((elapsed - SHRINE_START) / SHRINE_DURATION, 0.0f, 1.0f));
        int scale = Math.max(1, Math.min(2, Math.min(width, height) / 200));
        int shrineSize = 64 * scale;
        int sx = centerColX - shrineSize / 2;
        int sy = altarTopY - shrineSize + 4 * scale;

        int shrineTint = withAlpha(0xFFFFFF, masterAlpha * p);
        graphics.pose().pushMatrix();
        graphics.pose().translate(sx, sy);
        graphics.pose().scale(scale, scale);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_SHRINE, 0, 0, 0, 0, 64, 64, 64, 64, shrineTint);
        int voidFrame = ((int) (elapsed * 3.0f)) & 3;
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_VOIDS[voidFrame], 16, 14, 0, 0, 32, 32, 32, 32, shrineTint);
        graphics.pose().popMatrix();
    }

    private void renderMidgroundRuins(
            GuiGraphicsExtractor graphics, int width, int height, float masterAlpha, float px, float py
    ) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(-12.0f + px, -6.0f + py);
        graphics.pose().scale((width + 24.0f) / ENV_W, (height + 16.0f) / ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, RUINS_MID, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();
    }

    private void renderVoidMist(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        for (int i = 0; i < 8; i++) {
            float drift = (elapsed * 0.025f + i * 0.14f) % 1.2f - 0.1f;
            int mx = (int) (drift * width);
            int my = (int) (height * (0.64f + (i % 3) * 0.08f));
            graphics.fill(mx, my, mx + 64, my + 10, withAlpha(0x050408, masterAlpha * 0.58f));
        }
    }

    private void renderShadowVoxelTitle(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha
    ) {
        if (elapsed < TITLE_START) return;
        float assemble = Mth.clamp((elapsed - TITLE_START) / TITLE_ASSEMBLE_DURATION, 0.0f, 1.0f);

        int voxelStep = Mth.clamp((int) (width * 0.68f) / layout.gridWidth(), 5, 13);
        int cubeDrawSize = Math.round(voxelStep * 20.0f / 16.0f);
        int originX = (width - layout.gridWidth() * voxelStep) / 2;
        int originY = (int) (height * 0.56f) - (layout.gridHeight() * voxelStep) / 2;

        for (VoxelBlock cell : layout.blocks()) {
            float normX = cell.gridX() / (float) Math.max(1, layout.gridWidth());
            float delay = Math.abs(normX - 0.5f) * 0.78f;
            float localT = Mth.clamp((assemble - delay) / 0.48f, 0.0f, 1.0f);
            if (localT <= 0.0f) continue;

            float e = easeInOutSine(localT);
            float emergeX = (normX < 0.5f ? -1 : 1) * (1.0f - e) * 14.0f;
            float drawX = originX + cell.gridX() * voxelStep + emergeX;
            float drawY = originY + cell.gridY() * voxelStep;

            int frame = ((int) (elapsed * 2.5f + cell.gridX() * 0.35f + cell.gridY() * 0.35f)) & 3;
            int tint = blendColors(0xFF1F1633, 0xFFFFFFFF, e);

            graphics.pose().pushMatrix();
            graphics.pose().translate(Math.round(drawX), Math.round(drawY));
            graphics.pose().scale(cubeDrawSize / 20.0f, cubeDrawSize / 20.0f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, VOXEL_CUBES[cell.variant()][frame], 0, 0, 0, 0, 20, 20, 20, 20,
                    withAlpha(tint, masterAlpha * e));
            graphics.pose().popMatrix();
        }
    }

    private void renderForegroundLedge(
            GuiGraphicsExtractor graphics, int width, int height, float masterAlpha, float px, float py
    ) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(-16.0f + px, -6.0f + py);
        graphics.pose().scale((width + 32.0f) / ENV_W, (height + 18.0f) / ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, LEDGE_FORE, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();
    }

    private void renderSoulWisps(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        for (ShadowWisp w : wisps) {
            float x = positiveMod(w.x() + w.vx() * elapsed + Mth.sin(elapsed * 1.4f + w.phase()) * 0.01f) * width;
            float y = positiveMod(w.y() + w.vy() * elapsed) * height;
            float pulse = 0.35f + 0.45f * Mth.sin(elapsed * 2.0f + w.phase());
            int ix = ((int) x) & ~1;
            int iy = ((int) y) & ~1;
            graphics.fill(ix, iy, ix + w.size(), iy + w.size(), withAlpha(0x9333EA, masterAlpha * pulse));
        }
    }

    private void renderHeading(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < HEADING_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - HEADING_START) / HEADING_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, width / 2, Math.max(10, (int) (height * 0.045f)), withAlpha(0xCBD5E1, masterAlpha * p));
    }

    private void renderAwakened(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < AWAKEN_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - AWAKEN_START) / AWAKEN_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, width / 2, (int) (height * 0.93f), withAlpha(0xE2E8F0, masterAlpha * p));
    }

    private void drawDeepslateBlock(GuiGraphicsExtractor graphics, int x, int y, int size, int color) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(size / 16.0f, size / 16.0f);
        graphics.blit(RenderPipelines.GUI_TEXTURED, DEEPSLATE_PILLAR, 0, 0, 0, 0, 16, 16, 16, 16, color);
        graphics.pose().popMatrix();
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

    private record ShadowWisp(float x, float y, float vx, float vy, int size, float phase) {
    }
}
