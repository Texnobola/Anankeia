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
 * Subterranean stone sanctuary & crystal cavern voxel-cinematic presentation for the EARTH Nature.
 */
final class EarthNatureRevealRenderer implements NatureSceneRenderer {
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

    private static final Identifier SKY_CAVERN = tex("sky_cavern.png");
    private static final Identifier RUINS_MID = tex("ruins_mid.png");
    private static final Identifier LEDGE_FORE = tex("ledge_fore.png");
    private static final Identifier CRYSTAL_PILLAR = tex("crystal_pillar.png");
    private static final Identifier CREST_SHRINE = tex("crest_shrine.png");
    private static final Identifier[][] VOXEL_CUBES = buildGrid("voxel_v", "_f", 4, 4);
    private static final Identifier[] CREST_CORES = buildSeq("crest_core_", 4);

    private final Layout layout;
    private final List<FallingPebble> pebbles = new ArrayList<>();
    private final List<VineStrand> vines = new ArrayList<>();

    EarthNatureRevealRenderer(String natureName) {
        this.layout = ChunkyVoxelAlphabet.build(natureName);
        Random rng = new Random(3301L);
        for (int i = 0; i < 34; i++) {
            pebbles.add(new FallingPebble(
                    rng.nextFloat(),
                    rng.nextFloat(),
                    0.06f + rng.nextFloat() * 0.12f,
                    2 + rng.nextInt(2) * 2,
                    rng.nextInt(3)
            ));
        }
        for (int i = 0; i < 10; i++) {
            vines.add(new VineStrand(0.06f + i * 0.095f, 18 + rng.nextInt(34), rng.nextFloat() * 6.28f));
        }
    }

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/earth/" + name);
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
        float py = Mth.cos(elapsed * 0.18f) * 1.5f;

        renderCavernBackdrop(graphics, width, height, elapsed, masterAlpha, px * 0.35f, py * 0.35f);
        renderCentralMonolithSpire(graphics, width, height, elapsed, masterAlpha, px * 0.6f);
        renderMidgroundRuins(graphics, width, height, masterAlpha, px * 0.85f, py * 0.65f);
        renderHangingVines(graphics, width, height, elapsed, masterAlpha, px * 0.85f);
        renderStoneVoxelTitle(graphics, width, height, elapsed, masterAlpha);
        renderForegroundLedge(graphics, width, height, masterAlpha, px * 1.5f, py * 1.1f);
        renderPebblesAndSpores(graphics, width, height, elapsed, masterAlpha);
        renderHeading(graphics, font, width, height, elapsed, masterAlpha, headingText);
        renderAwakened(graphics, font, width, height, elapsed, masterAlpha, awakenedText);
    }

    private void renderCavernBackdrop(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float px, float py
    ) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(-9.0f + px, -6.0f + py);
        graphics.pose().scale((width + 18.0f) / ENV_W, (height + 12.0f) / ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SKY_CAVERN, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();

        float glow = 0.08f + 0.03f * Mth.sin(elapsed * 1.3f);
        graphics.fillGradient(0, height / 3, width, height, withAlpha(0x22C55E, 0.0f), withAlpha(0x22C55E, masterAlpha * glow));
    }

    private void renderCentralMonolithSpire(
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
            int tint = withAlpha(row == 0 ? 0xE6E4DE : 0x8F8C84, masterAlpha * 0.90f);
            for (int dx = -halfCols; dx < halfCols; dx++) {
                drawPillarBlock(graphics, centerColX + dx * blockPx, y, blockPx, tint);
            }
        }

        if (elapsed < SHRINE_START) return;
        float p = easeOutQuart(Mth.clamp((elapsed - SHRINE_START) / SHRINE_DURATION, 0.0f, 1.0f));
        int scale = Math.max(1, Math.min(2, Math.min(width, height) / 200));
        int shrineSize = 64 * scale;
        int sx = centerColX - shrineSize / 2;
        int sy = altarTopY - shrineSize + 4 * scale - (int) ((1.0f - p) * 18.0f);

        int shrineTint = withAlpha(0xFFFFFF, masterAlpha * p);
        graphics.pose().pushMatrix();
        graphics.pose().translate(sx, sy);
        graphics.pose().scale(scale, scale);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_SHRINE, 0, 0, 0, 0, 64, 64, 64, 64, shrineTint);
        int coreFrame = ((int) (elapsed * 3.0f)) & 3;
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_CORES[coreFrame], 16, 14, 0, 0, 32, 32, 32, 32, shrineTint);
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

    private void renderHangingVines(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float px
    ) {
        for (VineStrand v : vines) {
            if (v.x() > 0.25f && v.x() < 0.75f) continue;
            int vx = (int) (v.x() * width + px);
            int sway = (int) (Mth.sin(elapsed * 1.1f + v.phase()) * 3.0f);
            for (int seg = 0; seg < v.length(); seg += 4) {
                int sx = vx + (sway * seg) / Math.max(1, v.length());
                graphics.fill(sx, seg, sx + 3, seg + 4, withAlpha(seg % 8 == 0 ? 0x4F7A28 : 0x5E8F31, masterAlpha * 0.85f));
            }
        }
    }

    private void renderStoneVoxelTitle(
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
            float normY = cell.gridY() / (float) Math.max(1, layout.gridHeight() - 1);
            float delay = normY * 0.26f + normX * 0.30f;
            float localT = Mth.clamp((assemble - delay) / 0.40f, 0.0f, 1.0f);
            if (localT <= 0.0f) continue;

            float e = easeOutQuart(localT);
            float drawX = originX + cell.gridX() * voxelStep;
            float drawY = originY + cell.gridY() * voxelStep - (1.0f - e) * 76.0f;

            int frame = ((int) (elapsed * 2.0f + cell.gridX() * 0.25f)) & 3;
            graphics.pose().pushMatrix();
            graphics.pose().translate(Math.round(drawX), Math.round(drawY));
            graphics.pose().scale(cubeDrawSize / 20.0f, cubeDrawSize / 20.0f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, VOXEL_CUBES[cell.variant()][frame], 0, 0, 0, 0, 20, 20, 20, 20,
                    withAlpha(0xFFFFFF, masterAlpha * Math.min(1.0f, e * 1.2f)));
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

    private void renderPebblesAndSpores(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        for (FallingPebble p : pebbles) {
            float x = p.x() * width;
            float y = positiveMod(p.y() + p.speedY() * elapsed) * height;
            int col = switch (p.kind()) {
                case 0 -> 0x78756C;
                case 1 -> 0x4ADE80;
                default -> 0x84CC16;
            };
            int ix = ((int) x) & ~1;
            int iy = ((int) y) & ~1;
            graphics.fill(ix, iy, ix + p.size(), iy + p.size(), withAlpha(col, masterAlpha * 0.65f));
        }
    }

    private void renderHeading(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < HEADING_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - HEADING_START) / HEADING_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, width / 2, Math.max(10, (int) (height * 0.045f)), withAlpha(0xE6E4DE, masterAlpha * p));
    }

    private void renderAwakened(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < AWAKEN_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - AWAKEN_START) / AWAKEN_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, width / 2, (int) (height * 0.93f), withAlpha(0xD9F99D, masterAlpha * p));
    }

    private void drawPillarBlock(GuiGraphicsExtractor graphics, int x, int y, int size, int color) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(size / 16.0f, size / 16.0f);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CRYSTAL_PILLAR, 0, 0, 0, 0, 16, 16, 16, 16, color);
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

    private static float easeOutQuart(float t) {
        float inv = 1.0f - t;
        return 1.0f - inv * inv * inv * inv;
    }

    private static int withAlpha(int rgb, float alpha) {
        return (Mth.clamp((int) (alpha * 255.0f), 0, 255) << 24) | (rgb & 0x00FFFFFF);
    }

    private record FallingPebble(float x, float y, float speedY, int size, int kind) {
    }

    private record VineStrand(float x, int length, float phase) {
    }
}
