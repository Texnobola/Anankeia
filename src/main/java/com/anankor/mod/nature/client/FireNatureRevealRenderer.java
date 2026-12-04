package com.anankor.mod.nature.client;

import com.anankor.mod.anankor;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Handcrafted volcanic voxel-cinematic presentation exclusive to the FIRE Nature.
 */
final class FireNatureRevealRenderer {
    private static final float HEADING_START = 0.20f;
    private static final float HEADING_DURATION = 0.55f;
    private static final float SHRINE_START = 0.30f;
    private static final float SHRINE_DURATION = 0.75f;
    private static final float TITLE_START = 0.65f;
    private static final float TITLE_ASSEMBLE_DURATION = 1.60f;
    private static final float AWAKEN_START = 2.55f;
    private static final float AWAKEN_DURATION = 0.70f;

    private static final int ENV_W = 320;
    private static final int ENV_H = 180;

    private static final Map<Character, String[]> CHUNKY_GLYPHS = Map.of(
            'F', new String[]{
                    "######",
                    "######",
                    "##    ",
                    "##### ",
                    "##### ",
                    "##    ",
                    "##    ",
                    "##    ",
                    "##    "
            },
            'I', new String[]{
                    "######",
                    "######",
                    "  ##  ",
                    "  ##  ",
                    "  ##  ",
                    "  ##  ",
                    "  ##  ",
                    "######",
                    "######"
            },
            'R', new String[]{
                    "###### ",
                    "#######",
                    "##   ##",
                    "##   ##",
                    "###### ",
                    "#####  ",
                    "##  ## ",
                    "##   ##",
                    "##   ##"
            },
            'E', new String[]{
                    "######",
                    "######",
                    "##    ",
                    "##### ",
                    "##### ",
                    "##    ",
                    "##    ",
                    "######",
                    "######"
            }
    );

    private static final Identifier SKY_VOLCANO = tex("sky_volcano.png");
    private static final Identifier CLIFFS_MID = tex("cliffs_mid.png");
    private static final Identifier LEDGE_FORE = tex("ledge_fore.png");
    private static final Identifier LAVA_FLOW = tex("lava_flow.png");
    private static final Identifier BASALT_PILLAR = tex("basalt_pillar.png");
    private static final Identifier CREST_SHRINE = tex("crest_shrine.png");
    private static final Identifier[][] VOXEL_CUBES = buildVoxelCubeIds();
    private static final Identifier[] CREST_FLAMES = {
            tex("crest_flame_0.png"),
            tex("crest_flame_1.png"),
            tex("crest_flame_2.png"),
            tex("crest_flame_3.png")
    };

    private final List<TitleVoxel> titleVoxels = new ArrayList<>();
    private final int titleGridW;
    private final int titleGridH;
    private final List<EmberParticle> embers = new ArrayList<>();
    private final List<AshMote> ashMotes = new ArrayList<>();

    FireNatureRevealRenderer(String natureName) {
        int gxCursor = 0;
        for (int i = 0; i < natureName.length(); i++) {
            char c = Character.toUpperCase(natureName.charAt(i));
            String[] rows = CHUNKY_GLYPHS.get(c);
            int glyphW = rows != null ? rows[0].length() : VoxelTitleFont.GLYPH_WIDTH;
            if (rows != null) {
                for (int gy = 0; gy < rows.length; gy++) {
                    String row = rows[gy];
                    for (int gx = 0; gx < row.length(); gx++) {
                        if (row.charAt(gx) == '#') {
                            int variant = (gx * 3 + gy * 5 + i * 7) & 3;
                            titleVoxels.add(new TitleVoxel(i, gxCursor + gx, gy, variant));
                        }
                    }
                }
            }
            gxCursor += glyphW + 2;
        }
        this.titleGridW = Math.max(1, gxCursor - 2);
        this.titleGridH = 9;

        // Top-to-bottom, left-to-right sorting ensures down-right 3D cube extrusion merges cleanly.
        this.titleVoxels.sort((a, b) -> a.gridY() != b.gridY()
                ? Integer.compare(a.gridY(), b.gridY())
                : Integer.compare(a.gridX(), b.gridX()));

        Random rng = new Random(7741L);
        for (int i = 0; i < 44; i++) {
            embers.add(new EmberParticle(
                    rng.nextFloat(),
                    rng.nextFloat(),
                    (rng.nextFloat() - 0.5f) * 0.045f,
                    -(0.08f + rng.nextFloat() * 0.14f),
                    2 + rng.nextInt(2) * 2,
                    rng.nextFloat() * 6.28f,
                    rng.nextBoolean()
            ));
        }
        for (int i = 0; i < 20; i++) {
            ashMotes.add(new AshMote(
                    rng.nextFloat(),
                    rng.nextFloat(),
                    0.015f + rng.nextFloat() * 0.025f,
                    -(0.015f + rng.nextFloat() * 0.025f),
                    2 + rng.nextInt(3)
            ));
        }
    }

    private static Identifier[][] buildVoxelCubeIds() {
        Identifier[][] ids = new Identifier[4][4];
        for (int v = 0; v < 4; v++) {
            for (int f = 0; f < 4; f++) {
                ids[v][f] = tex("voxel_v" + v + "_f" + f + ".png");
            }
        }
        return ids;
    }

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/fire/" + name);
    }

    void render(
            GuiGraphicsExtractor graphics,
            Font font,
            int width,
            int height,
            float elapsed,
            float masterAlpha,
            Component headingText,
            Component awakenedText
    ) {
        float parallaxX = Mth.sin(elapsed * 0.35f) * 4.5f;
        float parallaxY = Mth.cos(elapsed * 0.25f) * 2.0f;

        renderDistantVolcanoes(graphics, width, height, elapsed, masterAlpha, parallaxX * 0.4f, parallaxY * 0.4f);
        renderCentralShrineSpire(graphics, width, height, masterAlpha, parallaxX * 0.65f);
        renderIntegratedCrestShrine(graphics, width, height, elapsed, masterAlpha, parallaxX * 0.65f);
        renderFlowingLavaChannels(graphics, width, height, elapsed, masterAlpha, parallaxX * 0.9f);
        renderMidgroundBasaltCliffs(graphics, width, height, masterAlpha, parallaxX * 0.9f, parallaxY * 0.7f);
        renderCalderaHeatHaze(graphics, width, height, elapsed, masterAlpha);
        renderChunkyVoxelTitle(graphics, width, height, elapsed, masterAlpha);
        renderForegroundLedges(graphics, width, height, masterAlpha, parallaxX * 1.6f, parallaxY * 1.2f);
        renderEmbersAndAsh(graphics, width, height, elapsed, masterAlpha);
        renderHeading(graphics, font, width, height, elapsed, masterAlpha, headingText);
        renderAwakened(graphics, font, width, height, elapsed, masterAlpha, awakenedText);
    }

    private void renderDistantVolcanoes(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha,
            float px, float py
    ) {
        int tint = withAlpha(0xFFFFFF, masterAlpha);
        float scaleX = (width + 18.0f) / ENV_W;
        float scaleY = (height + 12.0f) / ENV_H;
        graphics.pose().pushMatrix();
        graphics.pose().translate(-9.0f + px, -6.0f + py);
        graphics.pose().scale(scaleX, scaleY);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SKY_VOLCANO, 0, 0, 0.0f, 0.0f, ENV_W, ENV_H, ENV_W, ENV_H, tint);
        graphics.pose().popMatrix();

        float pulse = 0.08f + 0.04f * Mth.sin(elapsed * 2.1f);
        int horizonGlow = withAlpha(0xFF6B1A, masterAlpha * pulse);
        int clear = withAlpha(0xFF6B1A, 0.0f);
        int midY = (int) (height * 0.72f);
        graphics.fillGradient(0, midY - height / 5, width, midY, clear, horizonGlow);
        graphics.fillGradient(0, midY, width, height, horizonGlow, withAlpha(0xB83B0E, masterAlpha * 0.22f));
    }

    private void renderCentralShrineSpire(
            GuiGraphicsExtractor graphics, int width, int height, float masterAlpha, float px
    ) {
        // Grounded central basalt spire descending from the Crest Shrine down into the caldera
        int blockPx = Math.max(14, (Math.min(width, height) / 17) & ~1);
        int centerColX = (int) (width * 0.5f + px);
        int altarTopY = (int) (height * 0.31f);
        int basinY = (int) (height * 0.84f);

        int rows = (basinY - altarTopY) / blockPx + 1;
        for (int row = 0; row < rows; row++) {
            int y = altarTopY + row * blockPx;
            int halfCols = row == 0 ? 2 : 1;
            int spireCol = row == 0 ? 0xC8B0A8 : 0x7A5E58;
            for (int dx = -halfCols; dx < halfCols; dx++) {
                drawBasaltBlock(graphics, centerColX + dx * blockPx, y, blockPx, withAlpha(spireCol, masterAlpha * 0.85f));
            }
        }
    }

    private void renderIntegratedCrestShrine(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float px
    ) {
        if (elapsed < SHRINE_START) {
            return;
        }
        float p = easeOutCubic(Mth.clamp((elapsed - SHRINE_START) / SHRINE_DURATION, 0.0f, 1.0f));
        int scale = Math.max(1, Math.min(2, Math.min(width, height) / 200));
        int shrineSize = 64 * scale;
        int x = (int) (width * 0.5f + px) - shrineSize / 2;
        int y = (int) (height * 0.31f) - shrineSize + 4 * scale;

        int tint = withAlpha(0xFFFFFF, masterAlpha * p);
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_SHRINE, 0, 0, 0.0f, 0.0f, 64, 64, 64, 64, tint);

        int flameFrame = ((int) (elapsed * 9.0f)) & 3;
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_FLAMES[flameFrame], 16, 14, 0.0f, 0.0f, 32, 32, 32, 32, tint);
        graphics.pose().popMatrix();
    }

    private void renderFlowingLavaChannels(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float px
    ) {
        int lavaAlpha = withAlpha(0xFFFFFF, masterAlpha * 0.96f);
        float scrollV = -(elapsed * 22.0f) % 64.0f;
        if (scrollV < 0) scrollV += 64.0f;

        // Flanking lava falls pouring out of carved basalt cliff spouts into the caldera pool
        int fallW = Math.max(12, width / 28);
        int leftFallX = (int) (width * 0.085f + px);
        int rightFallX = (int) (width * 0.915f - fallW + px);
        int fallTop = (int) (height * 0.44f);
        int fallBottom = (int) (height * 0.86f);

        drawTiledVerticalLava(graphics, leftFallX, fallTop, fallW, fallBottom - fallTop, scrollV, lavaAlpha);
        drawTiledVerticalLava(graphics, rightFallX, fallTop - 8, fallW, fallBottom - fallTop + 8, scrollV + 16.0f, lavaAlpha);

        // Carved basalt spout blocks capping the top of each lava fall
        int spoutSize = Math.max(14, fallW + 4);
        int stoneTint = withAlpha(0xFFFFFF, masterAlpha);
        drawBasaltBlock(graphics, leftFallX - 2, fallTop - spoutSize / 2, spoutSize, stoneTint);
        drawBasaltBlock(graphics, rightFallX - 2, fallTop - 8 - spoutSize / 2, spoutSize, stoneTint);

        // Flowing molten lava river across the caldera basin (above foreground basalt ledge)
        int basinY = (int) (height * 0.77f);
        int basinH = (int) (height * 0.16f);
        float horizScroll = (elapsed * 14.0f) % 48.0f;
        for (int x = -48; x < width + 48; x += 48) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(x + horizScroll, basinY);
            graphics.pose().scale(3.0f, Math.max(1.0f, basinH / 16.0f));
            graphics.blit(RenderPipelines.GUI_TEXTURED, LAVA_FLOW, 0, 0, 0.0f, scrollV, 16, 16, 16, 64, lavaAlpha);
            graphics.pose().popMatrix();
        }
    }

    private void drawTiledVerticalLava(
            GuiGraphicsExtractor graphics, int x, int y, int w, int h, float vOffset, int color
    ) {
        graphics.enableScissor(x, y, x + w, y + h);
        int step = Math.max(16, w * 2);
        for (int yy = y; yy < y + h; yy += step) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(x, yy);
            graphics.pose().scale(w / 16.0f, step / 32.0f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, LAVA_FLOW, 0, 0, 0.0f, vOffset % 64.0f, 16, 32, 16, 64, color);
            graphics.pose().popMatrix();
        }
        graphics.disableScissor();
    }

    private void renderMidgroundBasaltCliffs(
            GuiGraphicsExtractor graphics, int width, int height, float masterAlpha, float px, float py
    ) {
        int tint = withAlpha(0xFFFFFF, masterAlpha);
        float scaleX = (width + 24.0f) / ENV_W;
        float scaleY = (height + 16.0f) / ENV_H;
        graphics.pose().pushMatrix();
        graphics.pose().translate(-12.0f + px, -6.0f + py);
        graphics.pose().scale(scaleX, scaleY);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CLIFFS_MID, 0, 0, 0.0f, 0.0f, ENV_W, ENV_H, ENV_W, ENV_H, tint);
        graphics.pose().popMatrix();
    }

    private void renderCalderaHeatHaze(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha
    ) {
        for (int i = 0; i < 6; i++) {
            float wave = (elapsed * 0.18f + i * 0.17f) % 1.0f;
            int y = (int) Mth.lerp(wave, height * 0.80f, height * 0.42f);
            int xOff = (int) (Mth.sin(elapsed * 3.0f + i * 1.4f) * 16.0f);
            int w = Math.max(60, width / 5);
            int x = (int) (width * (0.15f + (i % 4) * 0.22f)) + xOff;
            int hazeCol = withAlpha(0xFF8811, masterAlpha * (1.0f - wave) * 0.09f);
            graphics.fill(x, y, x + w, y + 3, hazeCol);
        }
    }

    private void renderChunkyVoxelTitle(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha
    ) {
        if (elapsed < TITLE_START) {
            return;
        }
        float assemble = Mth.clamp((elapsed - TITLE_START) / TITLE_ASSEMBLE_DURATION, 0.0f, 1.0f);

        int maxTitleW = (int) (width * 0.68f);
        int voxelStep = Mth.clamp(maxTitleW / titleGridW, 6, 13);
        int cubeDrawSize = Math.round(voxelStep * 20.0f / 16.0f);
        int totalPxW = titleGridW * voxelStep;
        int totalPxH = titleGridH * voxelStep;

        int originX = (width - totalPxW) / 2;
        int originY = (int) (height * 0.56f) - totalPxH / 2;

        for (TitleVoxel cell : titleVoxels) {
            float normX = cell.gridX() / (float) Math.max(1, titleGridW);
            float normY = cell.gridY() / (float) Math.max(1, titleGridH - 1);
            float delay = (1.0f - normY) * 0.28f + normX * 0.26f;
            float localT = Mth.clamp((assemble - delay) / 0.44f, 0.0f, 1.0f);
            if (localT <= 0.0f) {
                continue;
            }

            float eased = easeOutQuart(localT);
            float eruptOffset = (1.0f - eased) * 82.0f;
            float lateralScatter = ((cell.gridX() * 13 + cell.gridY() * 7) % 5 - 2) * 8.0f * (1.0f - eased);
            float shimmerX = localT >= 1.0f ? Mth.sin(elapsed * 5.2f + cell.gridY() * 0.9f + cell.gridX() * 0.4f) * 0.5f : 0.0f;

            float drawX = originX + cell.gridX() * voxelStep + lateralScatter + shimmerX;
            float drawY = originY + cell.gridY() * voxelStep + eruptOffset;

            int crackFrame = ((int) (elapsed * 3.5f + cell.gridX() * 0.35f + cell.gridY() * 0.45f)) & 3;
            int tint = localT < 0.95f
                    ? blendColors(0xFFFFD8A8, 0xFFFFFFFF, eased)
                    : blendColors(0xFFFFFF, 0xFFE5B8, 0.14f * Math.max(0.0f, Mth.sin(elapsed * 2.8f + cell.gridX())));

            graphics.pose().pushMatrix();
            graphics.pose().translate(Math.round(drawX), Math.round(drawY));
            graphics.pose().scale(cubeDrawSize / 20.0f, cubeDrawSize / 20.0f);
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    VOXEL_CUBES[cell.variant()][crackFrame],
                    0, 0,
                    0.0f, 0.0f,
                    20, 20,
                    20, 20,
                    withAlpha(tint, masterAlpha * Math.min(1.0f, eased * 1.15f))
            );
            graphics.pose().popMatrix();
        }
    }

    private void renderForegroundLedges(
            GuiGraphicsExtractor graphics, int width, int height, float masterAlpha, float px, float py
    ) {
        int tint = withAlpha(0xFFFFFF, masterAlpha);
        float scaleX = (width + 32.0f) / ENV_W;
        float scaleY = (height + 18.0f) / ENV_H;
        graphics.pose().pushMatrix();
        graphics.pose().translate(-16.0f + px, -6.0f + py);
        graphics.pose().scale(scaleX, scaleY);
        graphics.blit(RenderPipelines.GUI_TEXTURED, LEDGE_FORE, 0, 0, 0.0f, 0.0f, ENV_W, ENV_H, ENV_W, ENV_H, tint);
        graphics.pose().popMatrix();
    }

    private void renderEmbersAndAsh(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha
    ) {
        for (EmberParticle e : embers) {
            float x = positiveMod(e.x() + e.vx() * elapsed + Mth.sin(elapsed * 2.4f + e.phase()) * 0.015f) * width;
            float y = positiveMod(e.y() + e.vy() * elapsed) * height;
            float flicker = 0.55f + 0.45f * Mth.sin(elapsed * 9.0f + e.phase());
            int col = withAlpha(e.hot() ? 0xFFF3B0 : 0xFF7B00, masterAlpha * flicker * 0.85f);
            int ix = ((int) x) & ~1;
            int iy = ((int) y) & ~1;
            graphics.fill(ix, iy, ix + e.size(), iy + e.size(), col);
        }
        for (AshMote a : ashMotes) {
            float x = positiveMod(a.x() + a.vx() * elapsed) * width;
            float y = positiveMod(a.y() + a.vy() * elapsed) * height;
            int ix = ((int) x) & ~1;
            int iy = ((int) y) & ~1;
            graphics.fill(ix, iy, ix + a.size(), iy + a.size(), withAlpha(0x47332F, masterAlpha * 0.55f));
        }
    }

    private void renderHeading(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha,
            Component headingText
    ) {
        if (elapsed < HEADING_START) {
            return;
        }
        float p = easeOutCubic(Mth.clamp((elapsed - HEADING_START) / HEADING_DURATION, 0.0f, 1.0f));
        int y = Math.max(10, (int) (height * 0.045f));
        graphics.centeredText(font, headingText, width / 2, y, withAlpha(0xFCD39C, masterAlpha * p));
    }

    private void renderAwakened(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha,
            Component awakenedText
    ) {
        if (elapsed < AWAKEN_START) {
            return;
        }
        float p = easeOutCubic(Mth.clamp((elapsed - AWAKEN_START) / AWAKEN_DURATION, 0.0f, 1.0f));
        int y = (int) (height * 0.93f);
        graphics.centeredText(font, awakenedText, width / 2, y, withAlpha(0xFFF3B0, masterAlpha * p));
    }

    private void drawBasaltBlock(GuiGraphicsExtractor graphics, int x, int y, int size, int color) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(size / 16.0f, size / 16.0f);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BASALT_PILLAR, 0, 0, 0.0f, 0.0f, 16, 16, 16, 16, color);
        graphics.pose().popMatrix();
    }

    private static float positiveMod(float value) {
        float m = value % 1.0f;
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
        int a = Mth.clamp((int) (alpha * 255.0f), 0, 255);
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    private static int blendColors(int fromRgb, int toRgb, float t) {
        int r1 = (fromRgb >> 16) & 0xFF, g1 = (fromRgb >> 8) & 0xFF, b1 = fromRgb & 0xFF;
        int r2 = (toRgb >> 16) & 0xFF, g2 = (toRgb >> 8) & 0xFF, b2 = toRgb & 0xFF;
        int r = (int) Mth.lerp(t, r1, r2);
        int g = (int) Mth.lerp(t, g1, g2);
        int b = (int) Mth.lerp(t, b1, b2);
        return (r << 16) | (g << 8) | b;
    }

    private record TitleVoxel(int charIndex, int gridX, int gridY, int variant) {
    }

    private record EmberParticle(float x, float y, float vx, float vy, int size, float phase, boolean hot) {
    }

    private record AshMote(float x, float y, float vx, float vy, int size) {
    }
}
