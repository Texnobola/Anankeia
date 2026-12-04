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
 * Storm landscape, copper lightning spires, and electrical discharge presentation for ELECTRICITY.
 */
final class ElectricityNatureRevealRenderer implements NatureSceneRenderer {
    private static final float HEADING_START = 0.20f;
    private static final float HEADING_DURATION = 0.55f;
    private static final float SHRINE_START = 0.30f;
    private static final float SHRINE_DURATION = 0.70f;
    private static final float TITLE_START = 0.65f;
    private static final float TITLE_ASSEMBLE_DURATION = 1.60f;
    private static final float AWAKEN_START = 2.55f;
    private static final float AWAKEN_DURATION = 0.70f;
    private static final int ENV_W = 320;
    private static final int ENV_H = 180;

    private static final Identifier SKY_STORM = tex("sky_storm.png");
    private static final Identifier SPIRES_MID = tex("spires_mid.png");
    private static final Identifier LEDGE_FORE = tex("ledge_fore.png");
    private static final Identifier COPPER_PILLAR = tex("copper_pillar.png");
    private static final Identifier CREST_SHRINE = tex("crest_shrine.png");
    private static final Identifier[][] VOXEL_CUBES = buildGrid("voxel_v", "_f", 4, 4);
    private static final Identifier[] CREST_SPARKS = buildSeq("crest_spark_", 4);

    private final Layout layout;
    private final List<SparkMote> sparks = new ArrayList<>();

    ElectricityNatureRevealRenderer(String natureName) {
        this.layout = ChunkyVoxelAlphabet.build(natureName);
        Random rng = new Random(5501L);
        for (int i = 0; i < 36; i++) {
            sparks.add(new SparkMote(
                    rng.nextFloat(),
                    rng.nextFloat(),
                    (rng.nextFloat() - 0.5f) * 0.09f,
                    -(0.04f + rng.nextFloat() * 0.10f),
                    2 + rng.nextInt(2) * 2,
                    rng.nextFloat() * 6.28f
            ));
        }
    }

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/electricity/" + name);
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
        float px = Mth.sin(elapsed * 0.45f) * 4.0f;
        float py = Mth.cos(elapsed * 0.35f) * 2.0f;

        renderStormSky(graphics, width, height, elapsed, masterAlpha, px * 0.4f, py * 0.4f);
        renderCentralConductorSpire(graphics, width, height, elapsed, masterAlpha, px * 0.65f);
        renderCopperSpires(graphics, width, height, elapsed, masterAlpha, px * 0.9f, py * 0.7f);
        renderLightningStrikes(graphics, width, height, elapsed, masterAlpha, px * 0.9f);
        renderChargedVoxelTitle(graphics, width, height, elapsed, masterAlpha);
        renderForegroundLedge(graphics, width, height, masterAlpha, px * 1.5f, py * 1.1f);
        renderSparks(graphics, width, height, elapsed, masterAlpha);
        renderHeading(graphics, font, width, height, elapsed, masterAlpha, headingText);
        renderAwakened(graphics, font, width, height, elapsed, masterAlpha, awakenedText);
    }

    private void renderStormSky(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float px, float py
    ) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(-9.0f + px, -6.0f + py);
        graphics.pose().scale((width + 18.0f) / ENV_W, (height + 12.0f) / ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SKY_STORM, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();

        // Ambient cloud storm-flash when lightning strikes
        float cycle = (elapsed * 1.15f) % 2.2f;
        if (cycle < 0.14f) {
            float flash = (1.0f - cycle / 0.14f) * 0.18f;
            graphics.fill(0, 0, width, height, withAlpha(0xBAE6FD, masterAlpha * flash));
        }
    }

    private void renderCentralConductorSpire(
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
            int tint = withAlpha(row == 0 ? 0xD8F3FF : 0x7CA8BA, masterAlpha * 0.88f);
            for (int dx = -halfCols; dx < halfCols; dx++) {
                drawCopperBlock(graphics, centerColX + dx * blockPx, y, blockPx, tint);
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
        int sparkFrame = ((int) (elapsed * 12.0f)) & 3;
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_SPARKS[sparkFrame], 16, 14, 0, 0, 32, 32, 32, 32, shrineTint);
        graphics.pose().popMatrix();
    }

    private void renderCopperSpires(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float px, float py
    ) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(-12.0f + px, -6.0f + py);
        graphics.pose().scale((width + 24.0f) / ENV_W, (height + 16.0f) / ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SPIRES_MID, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();

        // Twin flanking copper lightning-rod towers
        int blockPx = Math.max(12, Math.min(width, height) / 19);
        int leftX = (int) (width * 0.09f + px);
        int rightX = (int) (width * 0.91f - blockPx + px);
        for (int row = 0; row < 5; row++) {
            int y = (int) (height * 0.88f) - (row + 1) * blockPx;
            drawCopperBlock(graphics, leftX, y, blockPx, withAlpha(0xFFFFFF, masterAlpha));
            drawCopperBlock(graphics, rightX, y, blockPx, withAlpha(0xFFFFFF, masterAlpha));
        }
    }

    private void renderLightningStrikes(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float px
    ) {
        float cycle = (elapsed * 1.15f) % 2.2f;
        if (cycle < 0.24f) {
            boolean leftSide = ((int) (elapsed * 1.15f / 2.2f) % 2) == 0;
            int bx = (int) (width * (leftSide ? 0.11f : 0.89f) + px);
            int targetY = (int) (height * 0.54f);
            int segH = Math.max(12, targetY / 7);
            int coreCol = withAlpha(0xFFFFFF, masterAlpha * 0.95f);
            int arcCol = withAlpha(0x38BDF8, masterAlpha * 0.70f);
            for (int seg = 0; seg < 7; seg++) {
                int y0 = seg * segH;
                int xOff = ((seg % 2 == 0) ? 1 : -1) * 10;
                graphics.fill(bx - 1, y0, bx + 5, y0 + segH, arcCol);
                graphics.fill(bx, y0, bx + 3, y0 + segH, coreCol);
                graphics.fill(bx, y0 + segH - 3, bx + xOff, y0 + segH, coreCol);
                bx += xOff;
            }
        }
    }

    private void renderChargedVoxelTitle(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha
    ) {
        if (elapsed < TITLE_START) return;
        float assemble = Mth.clamp((elapsed - TITLE_START) / TITLE_ASSEMBLE_DURATION, 0.0f, 1.0f);

        int voxelStep = Mth.clamp((int) (width * 0.76f) / layout.gridWidth(), 4, 12);
        int cubeDrawSize = Math.round(voxelStep * 20.0f / 16.0f);
        int originX = (width - layout.gridWidth() * voxelStep) / 2;
        int originY = (int) (height * 0.56f) - (layout.gridHeight() * voxelStep) / 2;

        for (VoxelBlock cell : layout.blocks()) {
            float normX = cell.gridX() / (float) Math.max(1, layout.gridWidth());
            float delay = normX * 0.52f;
            float localT = Mth.clamp((assemble - delay) / 0.34f, 0.0f, 1.0f);
            if (localT <= 0.0f) continue;

            float e = easeOutQuint(localT);
            float jitterX = localT < 0.85f ? ((cell.gridY() % 2 == 0 ? 1 : -1) * (1.0f - e) * 18.0f) : 0.0f;
            float drawX = originX + cell.gridX() * voxelStep + jitterX;
            float drawY = originY + cell.gridY() * voxelStep;

            int frame = ((int) (elapsed * 8.0f + cell.gridX() * 0.6f)) & 3;
            boolean arcFlash = localT >= 0.95f && Mth.sin(elapsed * 22.0f + cell.gridX() * 0.9f + cell.gridY()) > 0.95f;
            int tint = (localT < 0.85f || arcFlash) ? 0xFFE0F2FE : 0xFFFFFF;

            graphics.pose().pushMatrix();
            graphics.pose().translate(Math.round(drawX), Math.round(drawY));
            graphics.pose().scale(cubeDrawSize / 20.0f, cubeDrawSize / 20.0f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, VOXEL_CUBES[cell.variant()][frame], 0, 0, 0, 0, 20, 20, 20, 20,
                    withAlpha(tint, masterAlpha * Math.min(1.0f, e * 1.25f)));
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

    private void renderSparks(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        for (SparkMote s : sparks) {
            float x = positiveMod(s.x() + s.vx() * elapsed) * width;
            float y = positiveMod(s.y() + s.vy() * elapsed) * height;
            float pulse = Mth.sin(elapsed * 16.0f + s.phase()) > 0.2f ? 0.9f : 0.25f;
            int ix = ((int) x) & ~1;
            int iy = ((int) y) & ~1;
            graphics.fill(ix, iy, ix + s.size(), iy + s.size(), withAlpha(0x7DD3FC, masterAlpha * pulse));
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
        graphics.centeredText(font, text, width / 2, (int) (height * 0.93f), withAlpha(0xE0F2FE, masterAlpha * p));
    }

    private void drawCopperBlock(GuiGraphicsExtractor graphics, int x, int y, int size, int color) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(size / 16.0f, size / 16.0f);
        graphics.blit(RenderPipelines.GUI_TEXTURED, COPPER_PILLAR, 0, 0, 0, 0, 16, 16, 16, 16, color);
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

    private static float easeOutQuint(float t) {
        float inv = 1.0f - t;
        return 1.0f - inv * inv * inv * inv * inv;
    }

    private static int withAlpha(int rgb, float alpha) {
        return (Mth.clamp((int) (alpha * 255.0f), 0, 255) << 24) | (rgb & 0x00FFFFFF);
    }

    private record SparkMote(float x, float y, float vx, float vy, int size, float phase) {
    }
}
