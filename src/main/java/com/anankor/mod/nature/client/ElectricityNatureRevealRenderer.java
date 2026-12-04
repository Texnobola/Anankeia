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
 * High-altitude jagged storm ridge, rolling thunderheads, left-ridge twin copper pylon crest,
 * and angular stepped lettering with branching electrical paths for ELECTRICITY.
 */
final class ElectricityNatureRevealRenderer implements NatureSceneRenderer {
    private static final float HEADING_START = 0.20f;
    private static final float HEADING_DURATION = 0.50f;
    private static final float PYLON_START = 0.30f;
    private static final float PYLON_DURATION = 0.65f;
    private static final float TITLE_START = 0.65f;
    private static final float TITLE_ASSEMBLE_DURATION = 1.55f;
    private static final float AWAKEN_START = 2.55f;
    private static final float AWAKEN_DURATION = 0.65f;
    private static final int ENV_W = 320;
    private static final int ENV_H = 180;
    private static final int GLYPH_H = 10;

    // Angular 6x10 stepped lightning-cut glyphs with sharp diagonal breaks
    private static final Map<Character, String[]> ELEC_GLYPHS = Map.of(
            'E', new String[]{
                    " #####",
                    "##    ",
                    "#     ",
                    "#     ",
                    "####  ",
                    " #    ",
                    "#     ",
                    "#     ",
                    "##    ",
                    " #####"
            },
            'L', new String[]{
                    "#     ",
                    "#     ",
                    "#     ",
                    "#     ",
                    "#     ",
                    "#     ",
                    "#     ",
                    "##    ",
                    " ###  ",
                    "  ####"
            },
            'C', new String[]{
                    "  ####",
                    " #    ",
                    "#     ",
                    "#     ",
                    "#     ",
                    "#     ",
                    "#     ",
                    "#     ",
                    " #    ",
                    "  ####"
            },
            'T', new String[]{
                    "######",
                    "   #  ",
                    "  #   ",
                    "  ##  ",
                    "   #  ",
                    "  #   ",
                    "  ##  ",
                    "  #   ",
                    "  #   ",
                    "  #   "
            },
            'R', new String[]{
                    "####  ",
                    "#   # ",
                    "#    #",
                    "#   # ",
                    "####  ",
                    "# #   ",
                    "#  #  ",
                    "#   # ",
                    "#    #",
                    "#    #"
            },
            'I', new String[]{
                    " #### ",
                    "  #   ",
                    "   #  ",
                    "  #   ",
                    "  ##  ",
                    "   #  ",
                    "  #   ",
                    "  #   ",
                    "  #   ",
                    " #### "
            },
            'Y', new String[]{
                    "#    #",
                    "#    #",
                    " #  # ",
                    "  ##  ",
                    "   #  ",
                    "  #   ",
                    "  ##  ",
                    "  #   ",
                    "  #   ",
                    "  #   "
            }
    );

    private static final Identifier ENV_STORM_RIDGE = tex("env_storm_ridge.png");
    private static final Identifier STORM_CLOUDS = tex("storm_clouds.png");
    private static final Identifier CREST_PYLON = tex("crest_pylon.png");
    private static final Identifier[] CREST_SPARKS = {
            tex("crest_spark_0.png"), tex("crest_spark_1.png"),
            tex("crest_spark_2.png"), tex("crest_spark_3.png")
    };
    private static final Identifier[] ELEC_VOXELS = {
            tex("elec_voxel_0.png"), tex("elec_voxel_1.png"),
            tex("elec_voxel_2.png"), tex("elec_voxel_3.png")
    };

    private final List<ElecCell> cells = new ArrayList<>();
    private final int gridWidth;
    private final List<Spark> sparks = new ArrayList<>();

    ElectricityNatureRevealRenderer(String natureName) {
        int gxCursor = 0;
        for (int i = 0; i < natureName.length(); i++) {
            char c = Character.toUpperCase(natureName.charAt(i));
            String[] rows = ELEC_GLYPHS.get(c);
            int gw = rows != null ? rows[0].length() : 6;
            if (rows != null) {
                for (int gy = 0; gy < rows.length; gy++) {
                    String row = rows[gy];
                    for (int gx = 0; gx < row.length(); gx++) {
                        if (row.charAt(gx) == '#') {
                            cells.add(new ElecCell(i, gxCursor + gx, gy));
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

        Random rng = new Random(5049L);
        for (int i = 0; i < 32; i++) {
            sparks.add(new Spark(rng.nextFloat(), rng.nextFloat(), (rng.nextFloat() - 0.5f) * 0.12f,
                    -(0.05f + rng.nextFloat() * 0.10f), 2 + rng.nextInt(2) * 2, rng.nextFloat() * 6.28f));
        }
    }

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/electricity/" + name);
    }

    @Override
    public void render(
            GuiGraphicsExtractor graphics, Font font, int width, int height,
            float elapsed, float masterAlpha, Component headingText, Component awakenedText
    ) {
        graphics.pose().pushMatrix();
        graphics.pose().scale(width / (float) ENV_W, height / (float) ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, ENV_STORM_RIDGE, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();

        renderRollingClouds(graphics, width, height, elapsed, masterAlpha);

        float strikeCycle = (elapsed * 1.1f) % 2.1f;
        if (strikeCycle < 0.15f) {
            float flash = (1.0f - strikeCycle / 0.15f) * 0.22f;
            graphics.fill(0, 0, width, height, withAlpha(0xBAE6FD, masterAlpha * flash));
        }

        renderChainLightningTitle(graphics, width, height, elapsed, masterAlpha);
        renderRidgePylonCrest(graphics, width, height, elapsed, masterAlpha);
        renderMountainLightningFork(graphics, width, height, elapsed, masterAlpha);
        renderSparks(graphics, width, height, elapsed, masterAlpha);
        renderHeading(graphics, font, width, height, elapsed, masterAlpha, headingText);
        renderAwakened(graphics, font, width, height, elapsed, masterAlpha, awakenedText);
    }

    private void renderRollingClouds(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        float scrollX = (elapsed * 14.0f) % width;
        int cloudH = Math.max(48, (int) (height * 0.34f));
        for (int ox = -width; ox <= width; ox += width) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(ox + scrollX, 0);
            graphics.pose().scale(width / (float) ENV_W, cloudH / 64.0f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, STORM_CLOUDS, 0, 0, 0, 0, ENV_W, 64, ENV_W, 64, withAlpha(0xFFFFFF, masterAlpha * 0.92f));
            graphics.pose().popMatrix();
        }
    }

    private void renderChainLightningTitle(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha
    ) {
        if (elapsed < TITLE_START) return;
        float assemble = Mth.clamp((elapsed - TITLE_START) / TITLE_ASSEMBLE_DURATION, 0.0f, 1.0f);

        int stepX = Mth.clamp((int) (width * 0.80f) / gridWidth, 4, 10);
        int stepY = stepX;
        int originX = (width - gridWidth * stepX) / 2;
        int originY = (int) (height * 0.38f) - (GLYPH_H * stepY) / 2;

        if (assemble > 0.02f && assemble < 0.96f) {
            int arcEndX = originX + (int) (gridWidth * stepX * assemble);
            int arcY = originY + (GLYPH_H * stepY) / 2;
            graphics.fill(originX, arcY - 2, arcEndX, arcY + 2, withAlpha(0x38BDF8, masterAlpha * 0.65f));
            graphics.fill(originX, arcY - 1, arcEndX, arcY + 1, withAlpha(0xFFFFFF, masterAlpha * 0.95f));
        }

        // Branching electrical path arcs jumping across letter terminals after assembly
        if (assemble >= 0.95f && ((int) (elapsed * 7.0f)) % 4 == 0) {
            int bx = originX + (((int) (elapsed * 13.0f)) % Math.max(1, gridWidth - 8)) * stepX;
            int by = originY + 2 * stepY;
            graphics.fill(bx, by, bx + stepX * 5, by + 2, withAlpha(0xBAE6FD, masterAlpha * 0.85f));
            graphics.fill(bx + stepX * 2, by - stepY * 2, bx + stepX * 2 + 2, by + stepY * 2, withAlpha(0x7DD3FC, masterAlpha * 0.75f));
        }

        for (ElecCell cell : cells) {
            float normX = cell.gridX() / (float) Math.max(1, gridWidth);
            float delay = normX * 0.56f;
            float localT = Mth.clamp((assemble - delay) / 0.28f, 0.0f, 1.0f);
            if (localT <= 0.0f) continue;

            float e = easeOutQuint(localT);
            float snapOffset = localT < 0.85f ? ((cell.gridY() % 2 == 0 ? 1 : -1) * (1.0f - e) * 14.0f) : 0.0f;
            float drawX = originX + cell.gridX() * stepX + snapOffset;
            float drawY = originY + cell.gridY() * stepY;

            int frame = ((int) (elapsed * 9.0f + cell.gridX() * 0.6f)) & 3;
            boolean boltStrike = localT >= 0.95f && Mth.sin(elapsed * 20.0f + cell.charIndex() * 1.3f) > 0.96f;
            int tint = (localT < 0.85f || boltStrike) ? 0xFFE0F2FE : 0xFFFFFF;

            graphics.pose().pushMatrix();
            graphics.pose().translate(Math.round(drawX), Math.round(drawY));
            graphics.pose().scale((stepX * 20.0f / 16.0f) / 20.0f, (stepY * 20.0f / 16.0f) / 20.0f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, ELEC_VOXELS[frame], 0, 0, 0, 0, 20, 20, 20, 20,
                    withAlpha(tint, masterAlpha * Math.min(1.0f, e * 1.25f)));
            graphics.pose().popMatrix();
        }
    }

    private void renderRidgePylonCrest(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha
    ) {
        if (elapsed < PYLON_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - PYLON_START) / PYLON_DURATION, 0.0f, 1.0f));
        int scale = Math.max(1, Math.min(2, Math.min(width, height) / 210));
        int pw = 112 * scale;
        int ph = 56 * scale;
        int px = (int) (width * 0.24f) - pw / 2;
        int py = (int) (height * 0.74f) - ph / 2;

        int tint = withAlpha(0xFFFFFF, masterAlpha * p);
        graphics.pose().pushMatrix();
        graphics.pose().translate(px, py);
        graphics.pose().scale(scale, scale);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_PYLON, 0, 0, 0, 0, 112, 56, 112, 56, tint);
        int sparkFrame = ((int) (elapsed * 12.0f)) & 3;
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_SPARKS[sparkFrame], 40, 12, 0, 0, 32, 32, 32, 32, tint);
        graphics.pose().popMatrix();

        if (((int) (elapsed * 10.0f)) % 3 == 0) {
            int yArc = py + 8 * scale;
            graphics.fill(px + 18 * scale, yArc, px + 94 * scale, yArc + 2, withAlpha(0xBAE6FD, masterAlpha * p));
        }
    }

    private void renderMountainLightningFork(
            GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha
    ) {
        float cycle = (elapsed * 1.1f) % 2.1f;
        if (cycle < 0.24f) {
            int bx = (int) (width * 0.78f);
            int targetY = (int) (height * 0.72f);
            int segH = Math.max(10, targetY / 7);
            for (int seg = 0; seg < 7; seg++) {
                int y0 = seg * segH;
                int xOff = ((seg % 2 == 0) ? 1 : -1) * 12;
                graphics.fill(bx - 1, y0, bx + 5, y0 + segH, withAlpha(0x38BDF8, masterAlpha * 0.65f));
                graphics.fill(bx, y0, bx + 3, y0 + segH, withAlpha(0xFFFFFF, masterAlpha * 0.95f));
                graphics.fill(bx, y0 + segH - 3, bx + xOff, y0 + segH, withAlpha(0xFFFFFF, masterAlpha * 0.95f));
                bx += xOff;
            }
        }
    }

    private void renderSparks(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        for (Spark s : sparks) {
            int ix = ((int) (positiveMod(s.x() + s.vx() * elapsed) * width)) & ~1;
            int iy = ((int) (positiveMod(s.y() + s.vy() * elapsed) * height)) & ~1;
            float pulse = Mth.sin(elapsed * 16.0f + s.phase()) > 0.2f ? 0.9f : 0.25f;
            graphics.fill(ix, iy, ix + s.size(), iy + s.size(), withAlpha(0x7DD3FC, masterAlpha * pulse));
        }
    }

    private void renderHeading(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < HEADING_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - HEADING_START) / HEADING_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, width / 2, Math.max(10, (int) (height * 0.08f)), withAlpha(0xBAE6FD, masterAlpha * p));
    }

    private void renderAwakened(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < AWAKEN_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - AWAKEN_START) / AWAKEN_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, (int) (width * 0.66f), (int) (height * 0.82f), withAlpha(0xE0F2FE, masterAlpha * p));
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

    private record ElecCell(int charIndex, int gridX, int gridY) {
    }

    private record Spark(float x, float y, float vx, float vy, int size, float phase) {
    }
}
