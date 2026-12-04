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
 * End-like dimensional void, floating islands, and spatial-distortion presentation for the SPACE Nature.
 */
final class SpaceNatureRevealRenderer implements NatureSceneRenderer {
    private static final float HEADING_START = 0.20f;
    private static final float HEADING_DURATION = 0.55f;
    private static final float SHRINE_START = 0.30f;
    private static final float SHRINE_DURATION = 0.75f;
    private static final float TITLE_START = 0.65f;
    private static final float TITLE_ASSEMBLE_DURATION = 1.70f;
    private static final float AWAKEN_START = 2.65f;
    private static final float AWAKEN_DURATION = 0.70f;
    private static final int ENV_W = 320;
    private static final int ENV_H = 180;

    private static final Identifier SKY_END = tex("sky_end.png");
    private static final Identifier ISLANDS_MID = tex("islands_mid.png");
    private static final Identifier LEDGE_FORE = tex("ledge_fore.png");
    private static final Identifier PORTAL_FLOW = tex("portal_flow.png");
    private static final Identifier END_PILLAR = tex("end_pillar.png");
    private static final Identifier CREST_SHRINE = tex("crest_shrine.png");
    private static final Identifier[][] VOXEL_CUBES = buildGrid("voxel_v", "_f", 4, 4);
    private static final Identifier[] CREST_EYES = buildSeq("crest_eye_", 4);

    private final Layout layout;
    private final List<FloatingBlock> driftingBlocks = new ArrayList<>();
    private final List<StarSpeck> stars = new ArrayList<>();

    SpaceNatureRevealRenderer(String natureName) {
        this.layout = ChunkyVoxelAlphabet.build(natureName);
        Random rng = new Random(4401L);
        for (int i = 0; i < 12; i++) {
            driftingBlocks.add(new FloatingBlock(
                    (i < 6 ? 0.08f + rng.nextFloat() * 0.16f : 0.76f + rng.nextFloat() * 0.16f),
                    0.22f + rng.nextFloat() * 0.56f,
                    rng.nextFloat() * 6.28f,
                    0.55f + rng.nextFloat() * 0.45f
            ));
        }
        for (int i = 0; i < 45; i++) {
            stars.add(new StarSpeck(rng.nextFloat(), rng.nextFloat(), 2, rng.nextFloat() * 6.28f));
        }
    }

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/space/" + name);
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
        float px = Mth.sin(elapsed * 0.28f) * 5.0f;
        float py = Mth.cos(elapsed * 0.22f) * 3.0f;

        renderEndSky(graphics, width, height, elapsed, masterAlpha, px * 0.35f, py * 0.35f);
        renderCentralPortalIsland(graphics, width, height, elapsed, masterAlpha, px * 0.6f, py * 0.5f);
        renderPortalRifts(graphics, width, height, elapsed, masterAlpha, px * 0.85f);
        renderFloatingIslands(graphics, width, height, elapsed, masterAlpha, px * 0.9f, py * 0.7f);
        renderDistortedVoxelTitle(graphics, width, height, elapsed, masterAlpha);
        renderForegroundLedge(graphics, width, height, masterAlpha, px * 1.5f, py * 1.1f);
        renderHeading(graphics, font, width, height, elapsed, masterAlpha, headingText);
        renderAwakened(graphics, font, width, height, elapsed, masterAlpha, awakenedText);
    }

    private void renderEndSky(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float px, float py
    ) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(-9.0f + px, -6.0f + py);
        graphics.pose().scale((width + 18.0f) / ENV_W, (height + 12.0f) / ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SKY_END, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();

        for (StarSpeck s : stars) {
            float twinkle = 0.25f + 0.75f * (0.5f + 0.5f * Mth.sin(elapsed * 2.4f + s.phase()));
            int ix = ((int) (s.x() * width)) & ~1;
            int iy = ((int) (s.y() * height)) & ~1;
            graphics.fill(ix, iy, ix + s.size(), iy + s.size(), withAlpha(0xE0E7FF, masterAlpha * twinkle));
        }
    }

    private void renderCentralPortalIsland(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float px, float py
    ) {
        int blockPx = Math.max(14, (Math.min(width, height) / 17) & ~1);
        int bob = (int) (Mth.sin(elapsed * 1.15f) * 3.0f);
        int centerColX = (int) (width * 0.5f + px);
        int altarTopY = (int) (height * 0.31f + py) + bob;

        // Floating stepped End-stone island supporting the Dimensional Gate Shrine
        for (int dx = -2; dx < 2; dx++) {
            drawEndBlock(graphics, centerColX + dx * blockPx, altarTopY, blockPx, withAlpha(0xDDD6FE, masterAlpha * 0.92f));
        }
        for (int dx = -1; dx < 1; dx++) {
            drawEndBlock(graphics, centerColX + dx * blockPx, altarTopY + blockPx, blockPx, withAlpha(0x9E8CC8, masterAlpha * 0.85f));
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
        int eyeFrame = ((int) (elapsed * 3.5f)) & 3;
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_EYES[eyeFrame], 16, 14, 0, 0, 32, 32, 32, 32, shrineTint);
        graphics.pose().popMatrix();
    }

    private void renderPortalRifts(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float px
    ) {
        float scrollV = -(elapsed * 16.0f) % 64.0f;
        if (scrollV < 0) scrollV += 64.0f;
        int riftW = Math.max(12, width / 28);
        int riftColor = withAlpha(0xFFFFFF, masterAlpha * 0.85f);

        drawRiftStream(graphics, (int) (width * 0.09f + px), (int) (height * 0.25f), riftW, (int) (height * 0.45f), scrollV, riftColor);
        drawRiftStream(graphics, (int) (width * 0.91f - riftW + px), (int) (height * 0.22f), riftW, (int) (height * 0.45f), scrollV + 20.0f, riftColor);
    }

    private void drawRiftStream(GuiGraphicsExtractor graphics, int x, int y, int w, int h, float vOffset, int color) {
        graphics.enableScissor(x, y, x + w, y + h);
        int step = Math.max(16, w * 2);
        for (int yy = y; yy < y + h; yy += step) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(x, yy);
            graphics.pose().scale(w / 16.0f, step / 32.0f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, PORTAL_FLOW, 0, 0, 0.0f, vOffset % 64.0f, 16, 32, 16, 64, color);
            graphics.pose().popMatrix();
        }
        graphics.disableScissor();
    }

    private void renderFloatingIslands(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float px, float py
    ) {
        int islBob = (int) (Mth.sin(elapsed * 0.8f) * 3.0f);
        graphics.pose().pushMatrix();
        graphics.pose().translate(-12.0f + px, -6.0f + py + islBob);
        graphics.pose().scale((width + 24.0f) / ENV_W, (height + 16.0f) / ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, ISLANDS_MID, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();

        int blockPx = Math.max(12, Math.min(width, height) / 20);
        for (FloatingBlock b : driftingBlocks) {
            int bx = (int) (b.x() * width + px);
            int by = (int) (b.y() * height + Mth.sin(elapsed * 1.3f + b.phase()) * 5.0f);
            drawEndBlock(graphics, bx, by, blockPx, withAlpha(0xFFFFFF, masterAlpha * b.alpha()));
        }
    }

    private void renderDistortedVoxelTitle(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha
    ) {
        if (elapsed < TITLE_START) return;
        float assemble = Mth.clamp((elapsed - TITLE_START) / TITLE_ASSEMBLE_DURATION, 0.0f, 1.0f);

        int voxelStep = Mth.clamp((int) (width * 0.68f) / layout.gridWidth(), 5, 13);
        int cubeDrawSize = Math.round(voxelStep * 20.0f / 16.0f);
        int originX = (width - layout.gridWidth() * voxelStep) / 2;
        int originY = (int) (height * 0.57f) - (layout.gridHeight() * voxelStep) / 2;

        for (VoxelBlock cell : layout.blocks()) {
            int hash = (cell.gridX() * 17 + cell.gridY() * 31) % 13;
            float delay = hash / 28.0f;
            float localT = Mth.clamp((assemble - delay) / 0.48f, 0.0f, 1.0f);
            if (localT <= 0.0f) continue;

            float e = easeOutQuart(localT);
            float scatterX = ((cell.gridX() * 19 + cell.gridY() * 23) % 11 - 5) * 22.0f * (1.0f - e);
            float scatterY = ((cell.gridX() * 13 + cell.gridY() * 29) % 11 - 5) * 16.0f * (1.0f - e);
            float warpPhase = localT < 0.92f ? Mth.sin(elapsed * 18.0f + cell.gridY()) * (1.0f - e) * 6.0f : 0.0f;
            float levitate = localT >= 1.0f ? Mth.sin(elapsed * 1.8f + cell.charIndex() * 0.7f) * 1.5f : 0.0f;

            float drawX = originX + cell.gridX() * voxelStep + scatterX + warpPhase;
            float drawY = originY + cell.gridY() * voxelStep + scatterY + levitate;

            int frame = ((int) (elapsed * 3.0f + cell.gridX() * 0.4f + cell.gridY() * 0.3f)) & 3;
            int tint = localT < 0.9f ? blendColors(0xFFC4B5FD, 0xFFFFFFFF, e) : 0xFFFFFF;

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

    private void renderHeading(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < HEADING_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - HEADING_START) / HEADING_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, width / 2, Math.max(10, (int) (height * 0.045f)), withAlpha(0xC7D2FE, masterAlpha * p));
    }

    private void renderAwakened(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < AWAKEN_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - AWAKEN_START) / AWAKEN_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, width / 2, (int) (height * 0.93f), withAlpha(0xE0E7FF, masterAlpha * p));
    }

    private void drawEndBlock(GuiGraphicsExtractor graphics, int x, int y, int size, int color) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(size / 16.0f, size / 16.0f);
        graphics.blit(RenderPipelines.GUI_TEXTURED, END_PILLAR, 0, 0, 0, 0, 16, 16, 16, 16, color);
        graphics.pose().popMatrix();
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

    private static int blendColors(int fromRgb, int toRgb, float t) {
        int r = (int) Mth.lerp(t, (fromRgb >> 16) & 0xFF, (toRgb >> 16) & 0xFF);
        int g = (int) Mth.lerp(t, (fromRgb >> 8) & 0xFF, (toRgb >> 8) & 0xFF);
        int b = (int) Mth.lerp(t, fromRgb & 0xFF, toRgb & 0xFF);
        return (r << 16) | (g << 8) | b;
    }

    private record FloatingBlock(float x, float y, float phase, float alpha) {
    }

    private record StarSpeck(float x, float y, int size, float phase) {
    }
}
