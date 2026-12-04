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
 * Geological cavern vault with overhead stone bridge arch, floor-mounted bedrock cairn crest,
 * seismic impact tremor, and massive irregular stone-carved lettering for EARTH.
 */
final class EarthNatureRevealRenderer implements NatureSceneRenderer {
    private static final float HEADING_START = 0.20f;
    private static final float HEADING_DURATION = 0.55f;
    private static final float CAIRN_START = 0.25f;
    private static final float CAIRN_DURATION = 0.70f;
    private static final float TITLE_START = 0.65f;
    private static final float TITLE_ASSEMBLE_DURATION = 1.55f;
    private static final float AWAKEN_START = 2.55f;
    private static final float AWAKEN_DURATION = 0.70f;
    private static final int ENV_W = 320;
    private static final int ENV_H = 180;
    private static final int GLYPH_H = 9;

    // Massive 8x9 irregular stone-carved blocks with heavy 3-wide piers and chiseled notches
    private static final Map<Character, String[]> EARTH_GLYPHS = Map.of(
            'E', new String[]{
                    "########",
                    "####### ",
                    "###     ",
                    "######  ",
                    "####### ",
                    "###     ",
                    "###     ",
                    "####### ",
                    "########"
            },
            'A', new String[]{
                    "  ####  ",
                    " ###### ",
                    "###  ###",
                    "###  ###",
                    "########",
                    "########",
                    "###  ###",
                    "###  ###",
                    "##    ##"
            },
            'R', new String[]{
                    "####### ",
                    "########",
                    "###  ###",
                    "###  ###",
                    "####### ",
                    "######  ",
                    "### ### ",
                    "###  ###",
                    "##   ###"
            },
            'T', new String[]{
                    "########",
                    "########",
                    "  ####  ",
                    "   ###  ",
                    "   ###  ",
                    "   ###  ",
                    "   ###  ",
                    "  ####  ",
                    "  ####  "
            },
            'H', new String[]{
                    "###  ###",
                    "###  ###",
                    "###  ###",
                    "########",
                    "########",
                    "###  ###",
                    "###  ###",
                    "###  ###",
                    "##    ##"
            }
    );

    private static final Identifier ENV_CAVERN = tex("env_cavern.png");
    private static final Identifier CAVERN_STRATA = tex("cavern_strata.png");
    private static final Identifier CREST_CAIRN = tex("crest_cairn.png");
    private static final Identifier[] CREST_EMERALDS = {
            tex("crest_emerald_0.png"), tex("crest_emerald_1.png"),
            tex("crest_emerald_2.png"), tex("crest_emerald_3.png")
    };
    private static final Identifier[] EARTH_VOXELS = {
            tex("earth_voxel_0.png"), tex("earth_voxel_1.png"), tex("earth_voxel_2.png")
    };

    private final List<EarthCell> cells = new ArrayList<>();
    private final int gridWidth;
    private final List<Pebble> pebbles = new ArrayList<>();

    EarthNatureRevealRenderer(String natureName) {
        int gxCursor = 0;
        for (int i = 0; i < natureName.length(); i++) {
            char c = Character.toUpperCase(natureName.charAt(i));
            String[] rows = EARTH_GLYPHS.get(c);
            int gw = rows != null ? rows[0].length() : 8;
            if (rows != null) {
                for (int gy = 0; gy < rows.length; gy++) {
                    String row = rows[gy];
                    for (int gx = 0; gx < row.length(); gx++) {
                        if (row.charAt(gx) == '#') {
                            int layer = (gy <= 1) ? 0 : (gy >= 7 ? 2 : (((gx + gy) % 3 == 0) ? 1 : 2));
                            cells.add(new EarthCell(i, gxCursor + gx, gy, layer));
                        }
                    }
                }
            }
            gxCursor += gw + 2;
        }
        this.gridWidth = Math.max(1, gxCursor - 2);
        this.cells.sort((a, b) -> a.gridY() != b.gridY()
                ? Integer.compare(a.gridY(), b.gridY())
                : Integer.compare(a.gridX(), b.gridX()));

        Random rng = new Random(3049L);
        for (int i = 0; i < 32; i++) {
            pebbles.add(new Pebble(rng.nextFloat(), rng.nextFloat(), 0.08f + rng.nextFloat() * 0.14f, 2 + rng.nextInt(2) * 2));
        }
    }

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/earth/" + name);
    }

    @Override
    public void render(
            GuiGraphicsExtractor graphics, Font font, int width, int height,
            float elapsed, float masterAlpha, Component headingText, Component awakenedText
    ) {
        float quake = 0.0f;
        if (elapsed > 0.85f && elapsed < 2.25f) {
            float decay = 1.0f - (elapsed - 0.85f) / 1.40f;
            quake = Mth.sin(elapsed * 48.0f) * 2.2f * decay;
        }

        graphics.pose().pushMatrix();
        graphics.pose().translate(-6.0f + quake * 0.4f, -4.0f + quake * 0.5f);
        graphics.pose().scale((width + 12.0f) / ENV_W, (height + 8.0f) / ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, ENV_CAVERN, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();

        graphics.pose().pushMatrix();
        graphics.pose().translate(-8.0f + quake * 0.8f, -4.0f + quake * 0.8f);
        graphics.pose().scale((width + 16.0f) / ENV_W, (height + 10.0f) / ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CAVERN_STRATA, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();

        renderHeavyMonolithTitle(graphics, width, height, elapsed, masterAlpha, quake);
        renderFloorCairnCrest(graphics, width, height, elapsed, masterAlpha, quake);
        renderFallingPebbles(graphics, width, height, elapsed, masterAlpha);
        renderHeading(graphics, font, width, height, elapsed, masterAlpha, headingText);
        renderAwakened(graphics, font, width, height, elapsed, masterAlpha, awakenedText);
    }

    private void renderHeavyMonolithTitle(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float quake
    ) {
        if (elapsed < TITLE_START) return;
        float assemble = Mth.clamp((elapsed - TITLE_START) / TITLE_ASSEMBLE_DURATION, 0.0f, 1.0f);

        int stepX = Mth.clamp((int) (width * 0.76f) / gridWidth, 5, 11);
        int stepY = Math.max(4, Math.round(stepX * 0.88f));
        int originX = (width - gridWidth * stepX) / 2;
        int originY = (int) (height * 0.36f) - (GLYPH_H * stepY) / 2;

        for (EarthCell cell : cells) {
            float normY = cell.gridY() / (float) Math.max(1, GLYPH_H - 1);
            float normX = cell.gridX() / (float) Math.max(1, gridWidth);
            float delay = (1.0f - normY) * 0.25f + Math.abs(normX - 0.5f) * 0.28f;
            float localT = Mth.clamp((assemble - delay) / 0.40f, 0.0f, 1.0f);
            if (localT <= 0.0f) continue;

            float e = easeOutQuart(localT);
            float riseY = (1.0f - e) * 64.0f;
            float drawX = originX + cell.gridX() * stepX + quake * 0.5f;
            float drawY = originY + cell.gridY() * stepY + riseY + quake * 0.5f;

            graphics.pose().pushMatrix();
            graphics.pose().translate(Math.round(drawX), Math.round(drawY));
            graphics.pose().scale((stepX * 20.0f / 16.0f) / 20.0f, (stepY * 20.0f / 16.0f) / 20.0f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, EARTH_VOXELS[cell.layer()], 0, 0, 0, 0, 20, 20, 20, 20,
                    withAlpha(0xFFFFFF, masterAlpha * Math.min(1.0f, e * 1.2f)));
            graphics.pose().popMatrix();
        }
    }

    private void renderFloorCairnCrest(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha, float quake
    ) {
        if (elapsed < CAIRN_START) return;
        float p = easeOutQuart(Mth.clamp((elapsed - CAIRN_START) / CAIRN_DURATION, 0.0f, 1.0f));
        int scale = Math.max(1, Math.min(2, Math.min(width, height) / 190));
        int cw = 96 * scale;
        int ch = 64 * scale;
        int cx = width / 2 - cw / 2 + Math.round(quake * 0.8f);
        int floorY = (int) (height * 0.82f) - ch + Math.round((1.0f - p) * 28.0f);

        int tint = withAlpha(0xFFFFFF, masterAlpha * p);
        graphics.pose().pushMatrix();
        graphics.pose().translate(cx, floorY);
        graphics.pose().scale(scale, scale);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_CAIRN, 0, 0, 0, 0, 96, 64, 96, 64, tint);
        int emFrame = ((int) (elapsed * 3.0f)) & 3;
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_EMERALDS[emFrame], 32, 18, 0, 0, 32, 32, 32, 32, tint);
        graphics.pose().popMatrix();
    }

    private void renderFallingPebbles(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        for (Pebble p : pebbles) {
            int ix = ((int) (p.x() * width)) & ~1;
            int iy = ((int) (positiveMod(p.y() + p.speedY() * elapsed) * height)) & ~1;
            graphics.fill(ix, iy, ix + p.size(), iy + p.size(), withAlpha(0x6B6860, masterAlpha * 0.65f));
        }
    }

    private void renderHeading(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < HEADING_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - HEADING_START) / HEADING_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, width / 2, Math.max(12, (int) (height * 0.10f)), withAlpha(0xE6E4DE, masterAlpha * p));
    }

    private void renderAwakened(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < AWAKEN_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - AWAKEN_START) / AWAKEN_DURATION, 0.0f, 1.0f));
        int y = (int) (height * 0.93f);
        int w = font.width(text);
        graphics.fill(width / 2 - w / 2 - 10, y - 3, width / 2 + w / 2 + 10, y + 11, withAlpha(0x161512, masterAlpha * p * 0.72f));
        graphics.centeredText(font, text, width / 2, y, withAlpha(0xD9F99D, masterAlpha * p));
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

    private record EarthCell(int charIndex, int gridX, int gridY, int layer) {
    }

    private record Pebble(float x, float y, float speedY, int size) {
    }
}
