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
 * Quartz sanctuary, golden sunlight shafts, and radiant crystal voxel presentation for LIGHT.
 */
final class LightNatureRevealRenderer implements NatureSceneRenderer {
    private static final float HEADING_START = 0.20f;
    private static final float HEADING_DURATION = 0.55f;
    private static final float SHRINE_START = 0.30f;
    private static final float SHRINE_DURATION = 0.80f;
    private static final float TITLE_START = 0.65f;
    private static final float TITLE_ASSEMBLE_DURATION = 1.65f;
    private static final float AWAKEN_START = 2.60f;
    private static final float AWAKEN_DURATION = 0.70f;
    private static final int ENV_W = 320;
    private static final int ENV_H = 180;

    private static final Identifier SKY_SANCTUARY = tex("sky_sanctuary.png");
    private static final Identifier TEMPLE_MID = tex("temple_mid.png");
    private static final Identifier LEDGE_FORE = tex("ledge_fore.png");
    private static final Identifier QUARTZ_PILLAR = tex("quartz_pillar.png");
    private static final Identifier CREST_SHRINE = tex("crest_shrine.png");
    private static final Identifier[][] VOXEL_CUBES = buildGrid("voxel_v", "_f", 4, 4);
    private static final Identifier[] CREST_SUNS = buildSeq("crest_sun_", 4);

    private final Layout layout;
    private final List<SunMote> sunMotes = new ArrayList<>();

    LightNatureRevealRenderer(String natureName) {
        this.layout = ChunkyVoxelAlphabet.build(natureName);
        Random rng = new Random(6601L);
        for (int i = 0; i < 36; i++) {
            sunMotes.add(new SunMote(
                    rng.nextFloat(),
                    rng.nextFloat(),
                    (rng.nextFloat() - 0.5f) * 0.02f,
                    -(0.025f + rng.nextFloat() * 0.045f),
                    2 + rng.nextInt(2) * 2,
                    rng.nextFloat() * 6.28f
            ));
        }
    }

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/light/" + name);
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
        float px = Mth.sin(elapsed * 0.25f) * 3.5f;
        float py = Mth.cos(elapsed * 0.20f) * 1.5f;

        renderSanctuarySky(graphics, width, height, elapsed, masterAlpha, px * 0.35f, py * 0.35f);
        renderSunlightShafts(graphics, width, height, elapsed, masterAlpha);
        renderCentralQuartzSpire(graphics, width, height, elapsed, masterAlpha, px * 0.6f);
        renderMidgroundColonnade(graphics, width, height, masterAlpha, px * 0.85f, py * 0.65f);
        renderQuartzVoxelTitle(graphics, width, height, elapsed, masterAlpha);
        renderForegroundLedge(graphics, width, height, masterAlpha, px * 1.4f, py * 1.1f);
        renderSunMotes(graphics, width, height, elapsed, masterAlpha);
        renderHeading(graphics, font, width, height, elapsed, masterAlpha, headingText);
        renderAwakened(graphics, font, width, height, elapsed, masterAlpha, awakenedText);
    }

    private void renderSanctuarySky(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float px, float py
    ) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(-9.0f + px, -6.0f + py);
        graphics.pose().scale((width + 18.0f) / ENV_W, (height + 12.0f) / ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SKY_SANCTUARY, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();

        float bloom = 0.14f + 0.04f * Mth.sin(elapsed * 1.4f);
        graphics.fillGradient(0, 0, width, height / 2, withAlpha(0xFEF08A, masterAlpha * bloom), withAlpha(0xFEF08A, 0.0f));
    }

    private void renderSunlightShafts(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        for (int i = 0; i < 4; i++) {
            int baseX = (int) (width * (0.14f + i * 0.24f) + Mth.sin(elapsed * 0.45f + i) * 10.0f);
            int rayColor = withAlpha(0xFFFBEB, masterAlpha * (0.07f + 0.025f * Mth.sin(elapsed * 1.2f + i)));
            for (int step = 0; step < 12; step++) {
                int y0 = step * (height / 12);
                int y1 = (step + 1) * (height / 12);
                graphics.fill(baseX + step * 9, y0, baseX + step * 9 + 34, y1, rayColor);
            }
        }
    }

    private void renderCentralQuartzSpire(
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
            int tint = withAlpha(row == 0 ? 0xFFFFFF : 0xDCD0B8, masterAlpha * 0.92f);
            for (int dx = -halfCols; dx < halfCols; dx++) {
                drawQuartzBlock(graphics, centerColX + dx * blockPx, y, blockPx, tint);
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
        int sunFrame = ((int) (elapsed * 4.0f)) & 3;
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_SUNS[sunFrame], 16, 14, 0, 0, 32, 32, 32, 32, shrineTint);
        graphics.pose().popMatrix();
    }

    private void renderMidgroundColonnade(
            GuiGraphicsExtractor graphics, int width, int height, float masterAlpha, float px, float py
    ) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(-12.0f + px, -6.0f + py);
        graphics.pose().scale((width + 24.0f) / ENV_W, (height + 16.0f) / ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEMPLE_MID, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();

        // Flanking quartz colonnade pillars
        int blockPx = Math.max(12, Math.min(width, height) / 19);
        int leftX = (int) (width * 0.09f + px);
        int rightX = (int) (width * 0.91f - blockPx + px);
        for (int row = 0; row < 6; row++) {
            int y = (int) (height * 0.88f) - (row + 1) * blockPx;
            drawQuartzBlock(graphics, leftX, y, blockPx, withAlpha(0xFFFFFF, masterAlpha));
            drawQuartzBlock(graphics, rightX, y, blockPx, withAlpha(0xFFFFFF, masterAlpha));
        }
    }

    private void renderQuartzVoxelTitle(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha
    ) {
        if (elapsed < TITLE_START) return;
        float assemble = Mth.clamp((elapsed - TITLE_START) / TITLE_ASSEMBLE_DURATION, 0.0f, 1.0f);

        int voxelStep = Mth.clamp((int) (width * 0.68f) / layout.gridWidth(), 5, 13);
        int cubeDrawSize = Math.round(voxelStep * 20.0f / 16.0f);
        int originX = (width - layout.gridWidth() * voxelStep) / 2;
        int originY = (int) (height * 0.56f) - (layout.gridHeight() * voxelStep) / 2;

        for (VoxelBlock cell : layout.blocks()) {
            float normY = cell.gridY() / (float) Math.max(1, layout.gridHeight() - 1);
            float normX = cell.gridX() / (float) Math.max(1, layout.gridWidth());
            float delay = normY * 0.34f + Math.abs(normX - 0.5f) * 0.22f;
            float localT = Mth.clamp((assemble - delay) / 0.44f, 0.0f, 1.0f);
            if (localT <= 0.0f) continue;

            float e = easeOutCubic(localT);
            float drawX = originX + cell.gridX() * voxelStep;
            float drawY = originY + cell.gridY() * voxelStep - (1.0f - e) * 24.0f;

            int frame = ((int) (elapsed * 3.0f + cell.gridX() * 0.3f - cell.gridY() * 0.3f)) & 3;
            int tint = localT < 0.9f ? blendColors(0xFFFFFBEB, 0xFFFFFFFF, e) : 0xFFFFFF;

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

    private void renderSunMotes(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        for (SunMote m : sunMotes) {
            float x = positiveMod(m.x() + m.vx() * elapsed) * width;
            float y = positiveMod(m.y() + m.vy() * elapsed) * height;
            float pulse = 0.45f + 0.55f * Mth.sin(elapsed * 3.0f + m.phase());
            int ix = ((int) x) & ~1;
            int iy = ((int) y) & ~1;
            graphics.fill(ix, iy, ix + m.size(), iy + m.size(), withAlpha(0xFEF08A, masterAlpha * pulse * 0.75f));
        }
    }

    private void renderHeading(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < HEADING_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - HEADING_START) / HEADING_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, width / 2, Math.max(10, (int) (height * 0.045f)), withAlpha(0xFFFBEB, masterAlpha * p));
    }

    private void renderAwakened(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < AWAKEN_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - AWAKEN_START) / AWAKEN_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, width / 2, (int) (height * 0.93f), withAlpha(0xFEF08A, masterAlpha * p));
    }

    private void drawQuartzBlock(GuiGraphicsExtractor graphics, int x, int y, int size, int color) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(size / 16.0f, size / 16.0f);
        graphics.blit(RenderPipelines.GUI_TEXTURED, QUARTZ_PILLAR, 0, 0, 0, 0, 16, 16, 16, 16, color);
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

    private static int withAlpha(int rgb, float alpha) {
        return (Mth.clamp((int) (alpha * 255.0f), 0, 255) << 24) | (rgb & 0x00FFFFFF);
    }

    private static int blendColors(int fromRgb, int toRgb, float t) {
        int r = (int) Mth.lerp(t, (fromRgb >> 16) & 0xFF, (toRgb >> 16) & 0xFF);
        int g = (int) Mth.lerp(t, (fromRgb >> 8) & 0xFF, (toRgb >> 8) & 0xFF);
        int b = (int) Mth.lerp(t, fromRgb & 0xFF, toRgb & 0xFF);
        return (r << 16) | (g << 8) | b;
    }

    private record SunMote(float x, float y, float vx, float vy, int size, float phase) {
    }
}
