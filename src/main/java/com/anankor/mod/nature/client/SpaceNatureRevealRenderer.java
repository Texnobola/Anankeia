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
 * Open cosmic void with ringed planet, diagonal asteroid belt, rotating End-portal vortex,
 * and fragmented, separated glyph structures that converge into readable letters for SPACE.
 */
final class SpaceNatureRevealRenderer implements NatureSceneRenderer {
    private static final float HEADING_START = 0.20f;
    private static final float HEADING_DURATION = 0.55f;
    private static final float VORTEX_START = 0.25f;
    private static final float VORTEX_DURATION = 0.90f;
    private static final float TITLE_START = 0.65f;
    private static final float TITLE_ASSEMBLE_DURATION = 1.70f;
    private static final float AWAKEN_START = 2.65f;
    private static final float AWAKEN_DURATION = 0.70f;
    private static final int ENV_W = 320;
    private static final int ENV_H = 180;
    private static final int GLYPH_H = 10;

    // Fragmented 7x10 glyph structures with intentional 1-cell structural breaks & orbital nodes
    private static final Map<Character, String[]> SPACE_GLYPHS = Map.of(
            'S', new String[]{
                    " ##### ",
                    "#      ",
                    "#      ",
                    " ####  ",
                    "     # ",
                    "     # ",
                    "     # ",
                    "#    # ",
                    " ##### ",
                    "   #   "
            },
            'P', new String[]{
                    "#####  ",
                    "#    # ",
                    "#    # ",
                    "#####  ",
                    "       ",
                    "#      ",
                    "#      ",
                    "#      ",
                    "#      ",
                    "#      "
            },
            'A', new String[]{
                    "   #   ",
                    "  # #  ",
                    " #   # ",
                    "#     #",
                    "       ",
                    "#######",
                    "#     #",
                    "#     #",
                    "#     #",
                    "#     #"
            },
            'C', new String[]{
                    "  #### ",
                    " #    #",
                    "#      ",
                    "#      ",
                    "       ",
                    "#      ",
                    "#      ",
                    " #    #",
                    "  #### ",
                    "       "
            },
            'E', new String[]{
                    "###### ",
                    "#      ",
                    "#      ",
                    "#####  ",
                    "       ",
                    "#      ",
                    "#      ",
                    "#      ",
                    "###### ",
                    "       "
            }
    );

    private static final Identifier ENV_COSMOS = tex("env_cosmos.png");
    private static final Identifier CREST_VORTEX = tex("crest_vortex.png");
    private static final Identifier ASTEROID_BLOCK = tex("asteroid_block.png");
    private static final Identifier[] SPACE_VOXELS = {
            tex("space_voxel_0.png"), tex("space_voxel_1.png"),
            tex("space_voxel_2.png"), tex("space_voxel_3.png")
    };

    private final List<SpaceCell> cells = new ArrayList<>();
    private final int gridWidth;
    private final List<Asteroid> backAsteroids = new ArrayList<>();
    private final List<Asteroid> frontAsteroids = new ArrayList<>();
    private final List<Star> stars = new ArrayList<>();

    SpaceNatureRevealRenderer(String natureName) {
        int gxCursor = 0;
        for (int i = 0; i < natureName.length(); i++) {
            char c = Character.toUpperCase(natureName.charAt(i));
            String[] rows = SPACE_GLYPHS.get(c);
            int gw = rows != null ? rows[0].length() : 7;
            if (rows != null) {
                for (int gy = 0; gy < rows.length; gy++) {
                    String row = rows[gy];
                    for (int gx = 0; gx < row.length(); gx++) {
                        if (row.charAt(gx) == '#') {
                            cells.add(new SpaceCell(i, gxCursor + gx, gy));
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

        Random rng = new Random(4049L);
        for (int i = 0; i < 16; i++) {
            float t = i / 15.0f;
            float bx = Mth.lerp(t, 0.05f, 0.95f) + (rng.nextFloat() - 0.5f) * 0.14f;
            float by = Mth.lerp(t, 0.85f, 0.15f) + (rng.nextFloat() - 0.5f) * 0.14f;
            Asteroid a = new Asteroid(bx, by, 10 + rng.nextInt(12), rng.nextFloat() * 6.28f, 0.55f + rng.nextFloat() * 0.45f);
            if (i % 3 == 0) frontAsteroids.add(a);
            else backAsteroids.add(a);
        }
        for (int i = 0; i < 65; i++) {
            stars.add(new Star(rng.nextFloat(), rng.nextFloat(), 2, rng.nextFloat() * 6.28f));
        }
    }

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/space/" + name);
    }

    @Override
    public void render(
            GuiGraphicsExtractor graphics, Font font, int width, int height,
            float elapsed, float masterAlpha, Component headingText, Component awakenedText
    ) {
        float px = Mth.sin(elapsed * 0.25f) * 6.0f;
        float py = Mth.cos(elapsed * 0.20f) * 3.0f;

        graphics.pose().pushMatrix();
        graphics.pose().translate(-8.0f + px * 0.3f, -6.0f + py * 0.3f);
        graphics.pose().scale((width + 16.0f) / ENV_W, (height + 12.0f) / ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, ENV_COSMOS, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();

        renderTwinklingStars(graphics, width, height, elapsed, masterAlpha);
        renderAsteroidList(graphics, backAsteroids, width, height, elapsed, masterAlpha, px * 0.7f, py * 0.7f);
        renderCentralVortexCrest(graphics, width, height, elapsed, masterAlpha);
        renderFragmentedTitle(graphics, width, height, elapsed, masterAlpha);
        renderAsteroidList(graphics, frontAsteroids, width, height, elapsed, masterAlpha, px * 1.4f, py * 1.2f);
        renderHeading(graphics, font, width, height, elapsed, masterAlpha, headingText);
        renderAwakened(graphics, font, width, height, elapsed, masterAlpha, awakenedText);
    }

    private void renderTwinklingStars(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        for (Star s : stars) {
            float tw = 0.25f + 0.75f * (0.5f + 0.5f * Mth.sin(elapsed * 2.5f + s.phase()));
            int ix = ((int) (s.x() * width)) & ~1;
            int iy = ((int) (s.y() * height)) & ~1;
            graphics.fill(ix, iy, ix + s.size(), iy + s.size(), withAlpha(0xE0E7FF, masterAlpha * tw));
        }
    }

    private void renderAsteroidList(
            GuiGraphicsExtractor graphics, List<Asteroid> list, int width, int height, float elapsed, float masterAlpha,
            float px, float py
    ) {
        for (Asteroid a : list) {
            int x = (int) (a.x() * width + px);
            int y = (int) (a.y() * height + py + Mth.sin(elapsed * 1.1f + a.phase()) * 5.0f);
            graphics.pose().pushMatrix();
            graphics.pose().translate(x, y);
            graphics.pose().scale(a.size() / 16.0f, a.size() / 16.0f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, ASTEROID_BLOCK, 0, 0, 0, 0, 16, 16, 16, 16, withAlpha(0xFFFFFF, masterAlpha * a.alpha()));
            graphics.pose().popMatrix();
        }
    }

    private void renderCentralVortexCrest(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        if (elapsed < VORTEX_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - VORTEX_START) / VORTEX_DURATION, 0.0f, 1.0f));
        float baseScale = Math.min(width, height) * 0.56f / 128.0f;
        float scale = baseScale * (0.55f + 0.45f * p);

        graphics.pose().pushMatrix();
        graphics.pose().translate(width * 0.5f, height * 0.50f);
        graphics.pose().rotate(elapsed * 0.14f);
        graphics.pose().scale(scale, scale);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_VORTEX, -64, -64, 0, 0, 128, 128, 128, 128,
                withAlpha(0xFFFFFF, masterAlpha * p * 0.85f));
        graphics.pose().popMatrix();
    }

    private void renderFragmentedTitle(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        if (elapsed < TITLE_START) return;
        float assemble = Mth.clamp((elapsed - TITLE_START) / TITLE_ASSEMBLE_DURATION, 0.0f, 1.0f);

        int stepX = Mth.clamp((int) (width * 0.68f) / gridWidth, 5, 11);
        int stepY = Math.round(stepX * 1.10f);
        int originX = (width - gridWidth * stepX) / 2;
        int originY = (int) (height * 0.50f) - (GLYPH_H * stepY) / 2;

        for (SpaceCell cell : cells) {
            int hash = (cell.gridX() * 17 + cell.gridY() * 31) % 13;
            float delay = hash / 28.0f;
            float localT = Mth.clamp((assemble - delay) / 0.46f, 0.0f, 1.0f);
            if (localT <= 0.0f) continue;

            float e = easeOutQuart(localT);
            float angle = (1.0f - e) * 4.2f + cell.gridX() * 0.4f;
            float radius = (1.0f - e) * 80.0f;
            float levitate = localT >= 1.0f ? Mth.sin(elapsed * 1.8f + cell.charIndex() * 0.9f + (cell.gridY() < 4 ? 0.5f : 0.0f)) * 2.2f : 0.0f;

            float drawX = originX + cell.gridX() * stepX + Mth.cos(angle) * radius;
            float drawY = originY + cell.gridY() * stepY + Mth.sin(angle) * radius + levitate;

            int frame = ((int) (elapsed * 3.0f + cell.gridX() * 0.4f + cell.gridY() * 0.3f)) & 3;
            int tint = localT < 0.9f ? blendColors(0xFFC4B5FD, 0xFFFFFFFF, e) : 0xFFFFFF;

            graphics.pose().pushMatrix();
            graphics.pose().translate(Math.round(drawX), Math.round(drawY));
            graphics.pose().scale((stepX * 20.0f / 16.0f) / 20.0f, (stepY * 20.0f / 16.0f) / 20.0f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, SPACE_VOXELS[frame], 0, 0, 0, 0, 20, 20, 20, 20,
                    withAlpha(tint, masterAlpha * e));
            graphics.pose().popMatrix();
        }
    }

    private void renderHeading(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < HEADING_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - HEADING_START) / HEADING_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, width / 2, Math.max(12, (int) (height * 0.09f)), withAlpha(0xC7D2FE, masterAlpha * p));
    }

    private void renderAwakened(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < AWAKEN_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - AWAKEN_START) / AWAKEN_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, width / 2, (int) (height * 0.89f), withAlpha(0xE0E7FF, masterAlpha * p));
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

    private record SpaceCell(int charIndex, int gridX, int gridY) {
    }

    private record Asteroid(float x, float y, int size, float phase, float alpha) {
    }

    private record Star(float x, float y, int size, float phase) {
    }
}
