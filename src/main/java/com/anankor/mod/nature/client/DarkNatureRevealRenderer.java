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
 * Bleak Souls-like abyssal chasm with broken blackstone bridge spans, stark negative space,
 * unanchored eclipse crown, and imposing incomplete blackstone monolith lettering revealed
 * through a moving void effect for DARK.
 */
final class DarkNatureRevealRenderer implements NatureSceneRenderer {
    private static final float HEADING_START = 0.20f;
    private static final float HEADING_DURATION = 0.65f;
    private static final float ECLIPSE_START = 0.35f;
    private static final float ECLIPSE_DURATION = 0.90f;
    private static final float TITLE_START = 0.70f;
    private static final float TITLE_ASSEMBLE_DURATION = 1.85f;
    private static final float AWAKEN_START = 2.75f;
    private static final float AWAKEN_DURATION = 0.80f;
    private static final int ENV_W = 320;
    private static final int ENV_H = 180;
    private static final int GLYPH_H = 12;

    // Imposing 7x12 incomplete blackstone monolith glyphs with intentional weathered stone notches
    private static final Map<Character, String[]> DARK_GLYPHS = Map.of(
            'D', new String[]{
                    "#####  ",
                    "###### ",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "     ##",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "###### ",
                    "####   "
            },
            'A', new String[]{
                    "  ###  ",
                    " ##### ",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "#######",
                    "##     ",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##"
            },
            'R', new String[]{
                    "###### ",
                    "#######",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "###### ",
                    "####   ",
                    "## ##  ",
                    "##  ## ",
                    "##   ##",
                    "##    #",
                    "##   ##"
            },
            'K', new String[]{
                    "##   ##",
                    "##   ##",
                    "##  ## ",
                    "## ##  ",
                    "####   ",
                    "###    ",
                    "####   ",
                    "## ##  ",
                    "##  ## ",
                    "##   ##",
                    "     ##",
                    "##   ##"
            }
    );

    private static final Identifier ENV_ABYSS = tex("env_abyss.png");
    private static final Identifier BROKEN_BRIDGE = tex("broken_bridge.png");
    private static final Identifier CREST_ECLIPSE = tex("crest_eclipse.png");
    private static final Identifier[] DARK_VOXELS = {
            tex("dark_voxel_0.png"), tex("dark_voxel_1.png"),
            tex("dark_voxel_2.png"), tex("dark_voxel_3.png")
    };

    private final List<DarkCell> cells = new ArrayList<>();
    private final int gridWidth;
    private final List<SoulWisp> wisps = new ArrayList<>();

    DarkNatureRevealRenderer(String natureName) {
        int gxCursor = 0;
        for (int i = 0; i < natureName.length(); i++) {
            char c = Character.toUpperCase(natureName.charAt(i));
            String[] rows = DARK_GLYPHS.get(c);
            int gw = rows != null ? rows[0].length() : 7;
            if (rows != null) {
                for (int gy = 0; gy < rows.length; gy++) {
                    String row = rows[gy];
                    for (int gx = 0; gx < row.length(); gx++) {
                        if (row.charAt(gx) == '#') {
                            cells.add(new DarkCell(i, gxCursor + gx, gy));
                        }
                    }
                }
            }
            gxCursor += gw + 3;
        }
        this.gridWidth = Math.max(1, gxCursor - 3);
        this.cells.sort((a, b) -> a.gridY() != b.gridY()
                ? Integer.compare(a.gridY(), b.gridY())
                : Integer.compare(a.gridX(), b.gridX()));

        Random rng = new Random(7049L);
        for (int i = 0; i < 24; i++) {
            wisps.add(new SoulWisp(rng.nextFloat(), rng.nextFloat(),
                    0.012f + rng.nextFloat() * 0.02f, -(0.012f + rng.nextFloat() * 0.025f),
                    2 + rng.nextInt(2) * 2, rng.nextFloat() * 6.28f));
        }
    }

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/dark/" + name);
    }

    @Override
    public void render(
            GuiGraphicsExtractor graphics, Font font, int width, int height,
            float elapsed, float masterAlpha, Component headingText, Component awakenedText
    ) {
        float px = Mth.sin(elapsed * 0.18f) * 3.0f;
        float py = Mth.cos(elapsed * 0.14f) * 1.5f;

        graphics.pose().pushMatrix();
        graphics.pose().translate(-6.0f + px * 0.4f, -4.0f + py * 0.4f);
        graphics.pose().scale((width + 12.0f) / ENV_W, (height + 8.0f) / ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, ENV_ABYSS, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();

        graphics.pose().pushMatrix();
        graphics.pose().translate(-8.0f + px, -4.0f + py);
        graphics.pose().scale((width + 16.0f) / ENV_W, (height + 10.0f) / ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BROKEN_BRIDGE, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();

        renderEclipseCrest(graphics, width, height, elapsed, masterAlpha);
        renderAbyssalTitle(graphics, width, height, elapsed, masterAlpha);
        renderForegroundChasmFog(graphics, width, height, elapsed, masterAlpha);
        renderSoulWisps(graphics, width, height, elapsed, masterAlpha);
        renderHeading(graphics, font, width, height, elapsed, masterAlpha, headingText);
        renderAwakened(graphics, font, width, height, elapsed, masterAlpha, awakenedText);
    }

    private void renderEclipseCrest(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        if (elapsed < ECLIPSE_START) return;
        float p = easeInOutSine(Mth.clamp((elapsed - ECLIPSE_START) / ECLIPSE_DURATION, 0.0f, 1.0f));
        int scale = Math.max(1, Math.min(2, Math.min(width, height) / 210));
        int size = 88 * scale;

        graphics.pose().pushMatrix();
        graphics.pose().translate(width * 0.5f - size / 2.0f, height * 0.28f - size / 2.0f);
        graphics.pose().scale(scale, scale);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_ECLIPSE, 0, 0, 0, 0, 88, 88, 88, 88, withAlpha(0xFFFFFF, masterAlpha * p));
        graphics.pose().popMatrix();
    }

    private void renderAbyssalTitle(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        if (elapsed < TITLE_START) return;
        float assemble = Mth.clamp((elapsed - TITLE_START) / TITLE_ASSEMBLE_DURATION, 0.0f, 1.0f);

        int stepX = Mth.clamp((int) (width * 0.68f) / gridWidth, 4, 9);
        int stepY = Math.round(stepX * 1.10f);
        int totalW = gridWidth * stepX;
        int totalH = GLYPH_H * stepY;
        int originX = (width - totalW) / 2;
        int originY = (int) (height * 0.59f) - totalH / 2;

        // Moving void-shadow sweep unveiling the imposing monoliths from right to left
        float voidWave = easeInOutSine(assemble);
        int sweepLeft = (int) Mth.lerp(voidWave, originX + totalW + 24, originX - 24);
        if (sweepLeft >= originX + totalW + 16) {
            return;
        }

        graphics.enableScissor(Math.max(0, sweepLeft), originY - 12, Math.min(width, originX + totalW + 20), originY + totalH + 16);
        for (DarkCell cell : cells) {
            float normX = cell.gridX() / (float) Math.max(1, gridWidth);
            float distFromFront = Mth.clamp((normX * totalW + originX - sweepLeft) / (totalW * 0.35f), 0.0f, 1.0f);
            float e = easeInOutSine(distFromFront);
            if (e <= 0.01f) continue;

            float drawX = originX + cell.gridX() * stepX;
            float drawY = originY + cell.gridY() * stepY;
            int frame = ((int) (elapsed * 2.2f + cell.gridX() * 0.3f + cell.gridY() * 0.3f)) & 3;
            int tint = blendColors(0xFF0A0810, 0xFFFFFFFF, e);

            graphics.pose().pushMatrix();
            graphics.pose().translate(Math.round(drawX), Math.round(drawY));
            graphics.pose().scale((stepX * 20.0f / 16.0f) / 20.0f, (stepY * 20.0f / 16.0f) / 20.0f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, DARK_VOXELS[frame], 0, 0, 0, 0, 20, 20, 20, 20,
                    withAlpha(tint, masterAlpha * e));
            graphics.pose().popMatrix();
        }
        graphics.disableScissor();
    }

    private void renderForegroundChasmFog(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        for (int i = 0; i < 6; i++) {
            float drift = (elapsed * 0.022f + i * 0.18f) % 1.25f - 0.12f;
            int fx = (int) (drift * width);
            int fy = (int) (height * (0.58f + (i % 3) * 0.08f));
            graphics.fill(fx, fy, fx + 78, fy + 10, withAlpha(0x040307, masterAlpha * 0.56f));
        }
    }

    private void renderSoulWisps(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        for (SoulWisp w : wisps) {
            int ix = ((int) (positiveMod(w.x() + w.vx() * elapsed + Mth.sin(elapsed * 1.4f + w.phase()) * 0.01f) * width)) & ~1;
            int iy = ((int) (positiveMod(w.y() + w.vy() * elapsed) * height)) & ~1;
            float pulse = 0.30f + 0.40f * Mth.sin(elapsed * 2.0f + w.phase());
            graphics.fill(ix, iy, ix + w.size(), iy + w.size(), withAlpha(0x9333EA, masterAlpha * pulse));
        }
    }

    private void renderHeading(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < HEADING_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - HEADING_START) / HEADING_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, width / 2, Math.max(10, (int) (height * 0.055f)), withAlpha(0xCBD5E1, masterAlpha * p));
    }

    private void renderAwakened(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < AWAKEN_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - AWAKEN_START) / AWAKEN_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, width / 2, (int) (height * 0.89f), withAlpha(0xE2E8F0, masterAlpha * p));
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

    private record DarkCell(int charIndex, int gridX, int gridY) {
    }

    private record SoulWisp(float x, float y, float vx, float vy, int size, float phase) {
    }
}
