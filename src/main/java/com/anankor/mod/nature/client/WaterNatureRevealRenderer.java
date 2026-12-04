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
 * Underwater prismarine temple voxel-cinematic presentation for the WATER Nature.
 */
final class WaterNatureRevealRenderer implements NatureSceneRenderer {
    private static final float HEADING_START = 0.20f;
    private static final float HEADING_DURATION = 0.55f;
    private static final float SHRINE_START = 0.30f;
    private static final float SHRINE_DURATION = 0.75f;
    private static final float TITLE_START = 0.65f;
    private static final float TITLE_ASSEMBLE_DURATION = 1.65f;
    private static final float AWAKEN_START = 2.60f;
    private static final float AWAKEN_DURATION = 0.70f;
    private static final int ENV_W = 320;
    private static final int ENV_H = 180;

    private static final Identifier SKY_OCEAN = tex("sky_ocean.png");
    private static final Identifier RUINS_MID = tex("ruins_mid.png");
    private static final Identifier LEDGE_FORE = tex("ledge_fore.png");
    private static final Identifier WATER_FLOW = tex("water_flow.png");
    private static final Identifier PRISMARINE_PILLAR = tex("prismarine_pillar.png");
    private static final Identifier CREST_SHRINE = tex("crest_shrine.png");
    private static final Identifier[][] VOXEL_CUBES = buildGrid("voxel_v", "_f", 4, 4);
    private static final Identifier[] CREST_HEARTS = buildSeq("crest_heart_", 4);

    private final Layout layout;
    private final List<Bubble> bubbles = new ArrayList<>();

    WaterNatureRevealRenderer(String natureName) {
        this.layout = ChunkyVoxelAlphabet.build(natureName);
        Random rng = new Random(2201L);
        for (int i = 0; i < 42; i++) {
            bubbles.add(new Bubble(
                    rng.nextFloat(),
                    rng.nextFloat(),
                    0.05f + rng.nextFloat() * 0.10f,
                    2 + rng.nextInt(3) * 2,
                    rng.nextFloat() * 6.28f
            ));
        }
    }

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/water/" + name);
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
        float px = Mth.sin(elapsed * 0.42f) * 5.0f;
        float py = Mth.cos(elapsed * 0.30f) * 2.5f;

        renderOceanBackdrop(graphics, width, height, elapsed, masterAlpha, px * 0.4f, py * 0.4f);
        renderCausticRays(graphics, width, height, elapsed, masterAlpha);
        renderCentralTempleSpire(graphics, width, height, elapsed, masterAlpha, px * 0.65f);
        renderFlowingCurrents(graphics, width, height, elapsed, masterAlpha, px * 0.9f);
        renderMidgroundRuins(graphics, width, height, masterAlpha, px * 0.9f, py * 0.7f);
        renderLiquidVoxelTitle(graphics, width, height, elapsed, masterAlpha);
        renderForegroundLedge(graphics, width, height, masterAlpha, px * 1.6f, py * 1.2f);
        renderBubbles(graphics, width, height, elapsed, masterAlpha);
        renderHeading(graphics, font, width, height, elapsed, masterAlpha, headingText);
        renderAwakened(graphics, font, width, height, elapsed, masterAlpha, awakenedText);
    }

    private void renderOceanBackdrop(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float px, float py
    ) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(-9.0f + px, -6.0f + py);
        graphics.pose().scale((width + 18.0f) / ENV_W, (height + 12.0f) / ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SKY_OCEAN, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();

        float tideGlow = 0.08f + 0.04f * Mth.sin(elapsed * 1.7f);
        graphics.fillGradient(0, 0, width, height / 2, withAlpha(0x22D3EE, masterAlpha * tideGlow), withAlpha(0x22D3EE, 0.0f));
    }

    private void renderCausticRays(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        for (int i = 0; i < 4; i++) {
            int baseX = (int) (width * (0.16f + i * 0.22f) + Mth.sin(elapsed * 0.8f + i * 1.3f) * 14.0f);
            int col = withAlpha(0x67E8F9, masterAlpha * (0.04f + 0.02f * Mth.sin(elapsed * 1.5f + i)));
            for (int step = 0; step < 10; step++) {
                int y0 = step * (height / 10);
                int y1 = (step + 1) * (height / 10);
                graphics.fill(baseX + step * 5, y0, baseX + step * 5 + 26, y1, col);
            }
        }
    }

    private void renderCentralTempleSpire(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float px
    ) {
        int blockPx = Math.max(14, (Math.min(width, height) / 17) & ~1);
        int centerColX = (int) (width * 0.5f + px);
        int altarTopY = (int) (height * 0.31f);
        int basinY = (int) (height * 0.84f);

        int rows = (basinY - altarTopY) / blockPx + 1;
        for (int row = 0; row < rows; row++) {
            int y = altarTopY + row * blockPx;
            int halfCols = row == 0 ? 2 : 1;
            int tint = withAlpha(row == 0 ? 0xC8F0F4 : 0x4E727A, masterAlpha * 0.85f);
            for (int dx = -halfCols; dx < halfCols; dx++) {
                drawPillarBlock(graphics, centerColX + dx * blockPx, y, blockPx, tint);
            }
        }

        if (elapsed < SHRINE_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - SHRINE_START) / SHRINE_DURATION, 0.0f, 1.0f));
        int scale = Math.max(1, Math.min(2, Math.min(width, height) / 200));
        int shrineSize = 64 * scale;
        int sx = centerColX - shrineSize / 2;
        int sy = altarTopY - shrineSize + 4 * scale;

        int shrineTint = withAlpha(0xFFFFFF, masterAlpha * p);
        graphics.pose().pushMatrix();
        graphics.pose().translate(sx, sy);
        graphics.pose().scale(scale, scale);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_SHRINE, 0, 0, 0, 0, 64, 64, 64, 64, shrineTint);
        int heartFrame = ((int) (elapsed * 4.5f)) & 3;
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_HEARTS[heartFrame], 16, 14, 0, 0, 32, 32, 32, 32, shrineTint);
        graphics.pose().popMatrix();
    }

    private void renderFlowingCurrents(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float px
    ) {
        int waterTint = withAlpha(0xFFFFFF, masterAlpha * 0.90f);
        float scrollV = -(elapsed * 18.0f) % 64.0f;
        if (scrollV < 0) scrollV += 64.0f;

        int fallW = Math.max(12, width / 28);
        int leftFallX = (int) (width * 0.085f + px);
        int rightFallX = (int) (width * 0.915f - fallW + px);
        int fallTop = (int) (height * 0.44f);
        int fallBottom = (int) (height * 0.86f);

        drawVerticalFlow(graphics, leftFallX, fallTop, fallW, fallBottom - fallTop, scrollV, waterTint);
        drawVerticalFlow(graphics, rightFallX, fallTop - 8, fallW, fallBottom - fallTop + 8, scrollV + 16.0f, waterTint);

        int spoutSize = Math.max(14, fallW + 4);
        int stoneTint = withAlpha(0xFFFFFF, masterAlpha);
        drawPillarBlock(graphics, leftFallX - 2, fallTop - spoutSize / 2, spoutSize, stoneTint);
        drawPillarBlock(graphics, rightFallX - 2, fallTop - 8 - spoutSize / 2, spoutSize, stoneTint);

        int basinY = (int) (height * 0.77f);
        int basinH = (int) (height * 0.16f);
        float horizScroll = (elapsed * 16.0f) % 48.0f;
        for (int x = -48; x < width + 48; x += 48) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(x + horizScroll, basinY);
            graphics.pose().scale(3.0f, Math.max(1.0f, basinH / 16.0f));
            graphics.blit(RenderPipelines.GUI_TEXTURED, WATER_FLOW, 0, 0, 0.0f, scrollV, 16, 16, 16, 64, waterTint);
            graphics.pose().popMatrix();
        }
    }

    private void drawVerticalFlow(GuiGraphicsExtractor graphics, int x, int y, int w, int h, float vOffset, int color) {
        graphics.enableScissor(x, y, x + w, y + h);
        int step = Math.max(16, w * 2);
        for (int yy = y; yy < y + h; yy += step) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(x, yy);
            graphics.pose().scale(w / 16.0f, step / 32.0f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, WATER_FLOW, 0, 0, 0.0f, vOffset % 64.0f, 16, 32, 16, 64, color);
            graphics.pose().popMatrix();
        }
        graphics.disableScissor();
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

    private void renderLiquidVoxelTitle(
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
            float delay = normX * 0.42f;
            float localT = Mth.clamp((assemble - delay) / 0.48f, 0.0f, 1.0f);
            if (localT <= 0.0f) continue;

            float e = easeInOutSine(localT);
            float wave = Mth.sin(elapsed * 3.8f - cell.gridX() * 0.55f);
            float drawX = originX + cell.gridX() * voxelStep;
            float drawY = originY + cell.gridY() * voxelStep + wave * (1.0f - e) * 26.0f + (localT >= 1.0f ? wave * 1.4f : 0.0f);

            int frame = ((int) (elapsed * 3.2f + cell.gridX() * 0.4f - cell.gridY() * 0.3f)) & 3;
            int tint = localT < 0.95f ? blendColors(0xFF99F6E4, 0xFFFFFFFF, e) : 0xFFFFFF;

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

    private void renderBubbles(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        for (Bubble b : bubbles) {
            float x = positiveMod(b.x() + Mth.sin(elapsed * 2.2f + b.phase()) * 0.012f) * width;
            float y = positiveMod(b.y() - b.speedY() * elapsed) * height;
            int ix = ((int) x) & ~1;
            int iy = ((int) y) & ~1;
            graphics.fill(ix, iy, ix + b.size(), iy + b.size(), withAlpha(0xA5F3FC, masterAlpha * 0.55f));
            if (b.size() >= 4) {
                graphics.fill(ix, iy, ix + 2, iy + 2, withAlpha(0xECFEFF, masterAlpha * 0.75f));
            }
        }
    }

    private void renderHeading(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < HEADING_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - HEADING_START) / HEADING_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, width / 2, Math.max(10, (int) (height * 0.045f)), withAlpha(0xBAE6FD, masterAlpha * p));
    }

    private void renderAwakened(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < AWAKEN_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - AWAKEN_START) / AWAKEN_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, width / 2, (int) (height * 0.93f), withAlpha(0xECFEFF, masterAlpha * p));
    }

    private void drawPillarBlock(GuiGraphicsExtractor graphics, int x, int y, int size, int color) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(size / 16.0f, size / 16.0f);
        graphics.blit(RenderPipelines.GUI_TEXTURED, PRISMARINE_PILLAR, 0, 0, 0, 0, 16, 16, 16, 16, color);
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

    private record Bubble(float x, float y, float speedY, int size, float phase) {
    }
}
