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
 * Soaring sunlit quartz cathedral with 140x140 Rose Window, rising grand staircase,
 * sweeping golden sunbeams, and tall regal gilded-quartz lettering for LIGHT.
 */
final class LightNatureRevealRenderer implements NatureSceneRenderer {
    private static final float HEADING_START = 0.20f;
    private static final float HEADING_DURATION = 0.55f;
    private static final float ROSE_START = 0.25f;
    private static final float ROSE_DURATION = 0.85f;
    private static final float TITLE_START = 0.65f;
    private static final float TITLE_ASSEMBLE_DURATION = 1.65f;
    private static final float AWAKEN_START = 2.60f;
    private static final float AWAKEN_DURATION = 0.70f;
    private static final int ENV_W = 320;
    private static final int ENV_H = 180;

    private static final Identifier ENV_CATHEDRAL = tex("env_cathedral.png");
    private static final Identifier CREST_ROSE = tex("crest_rose.png");
    private static final Identifier[] LIGHT_VOXELS = {
            tex("light_voxel_0.png"), tex("light_voxel_1.png"),
            tex("light_voxel_2.png"), tex("light_voxel_3.png")
    };

    private final Layout layout;
    private final List<SunMote> sunMotes = new ArrayList<>();

    LightNatureRevealRenderer(String natureName) {
        this.layout = ChunkyVoxelAlphabet.build(natureName);
        Random rng = new Random(6049L);
        for (int i = 0; i < 36; i++) {
            sunMotes.add(new SunMote(rng.nextFloat(), rng.nextFloat(),
                    (rng.nextFloat() - 0.5f) * 0.02f, -(0.02f + rng.nextFloat() * 0.04f),
                    2 + rng.nextInt(2) * 2, rng.nextFloat() * 6.28f));
        }
    }

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/light/" + name);
    }

    @Override
    public void render(
            GuiGraphicsExtractor graphics, Font font, int width, int height,
            float elapsed, float masterAlpha, Component headingText, Component awakenedText
    ) {
        // 1. High-key indoor quartz cathedral with lancet windows and grand staircase
        graphics.pose().pushMatrix();
        graphics.pose().scale(width / (float) ENV_W, height / (float) ENV_H);
        graphics.blit(RenderPipelines.GUI_TEXTURED, ENV_CATHEDRAL, 0, 0, 0, 0, ENV_W, ENV_H, ENV_W, ENV_H, withAlpha(0xFFFFFF, masterAlpha));
        graphics.pose().popMatrix();

        // 2. Massive Golden Stained-Glass Rose Window built into the upper cathedral wall
        renderCathedralRoseWindow(graphics, width, height, elapsed, masterAlpha);

        // 3. Tall regal LIGHT voxel letters crystallizing above the grand staircase (y = 0.65)
        renderRegalQuartzTitle(graphics, width, height, elapsed, masterAlpha);

        // 4. Sweeping diagonal golden sunbeams passing IN FRONT OF the cathedral & title
        renderSweepingSunbeams(graphics, width, height, elapsed, masterAlpha);
        renderSunMotes(graphics, width, height, elapsed, masterAlpha);
        renderHeading(graphics, font, width, height, elapsed, masterAlpha, headingText);
        renderAwakened(graphics, font, width, height, elapsed, masterAlpha, awakenedText);
    }

    private void renderCathedralRoseWindow(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        if (elapsed < ROSE_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - ROSE_START) / ROSE_DURATION, 0.0f, 1.0f));
        float scale = Math.min(width, height) * 0.39f / 140.0f;

        graphics.pose().pushMatrix();
        graphics.pose().translate(width * 0.5f, height * 0.28f);
        graphics.pose().rotate(elapsed * 0.04f);
        graphics.pose().scale(scale, scale);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CREST_ROSE, -70, -70, 0, 0, 140, 140, 140, 140, withAlpha(0xFFFFFF, masterAlpha * p));
        graphics.pose().popMatrix();
    }

    private void renderRegalQuartzTitle(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        if (elapsed < TITLE_START) return;
        float assemble = Mth.clamp((elapsed - TITLE_START) / TITLE_ASSEMBLE_DURATION, 0.0f, 1.0f);

        // Tall cathedral proportions resting cleanly above the grand staircase
        int stepX = Mth.clamp((int) (width * 0.64f) / layout.gridWidth(), 5, 11);
        int stepY = Math.round(stepX * 1.24f);
        int originX = (width - layout.gridWidth() * stepX) / 2;
        int originY = (int) (height * 0.66f) - (layout.gridHeight() * stepY) / 2;

        for (VoxelBlock cell : layout.blocks()) {
            float normX = cell.gridX() / (float) Math.max(1, layout.gridWidth());
            float normY = cell.gridY() / (float) Math.max(1, layout.gridHeight() - 1);
            // Sweeping left-to-right + top-down solar crystallization
            float delay = normX * 0.34f + normY * 0.22f;
            float localT = Mth.clamp((assemble - delay) / 0.42f, 0.0f, 1.0f);
            if (localT <= 0.0f) continue;

            float e = easeOutCubic(localT);
            float drawX = originX + cell.gridX() * stepX;
            float drawY = originY + cell.gridY() * stepY - (1.0f - e) * 18.0f;

            int frame = ((int) (elapsed * 3.0f + cell.gridX() * 0.35f - cell.gridY() * 0.25f)) & 3;
            int tint = localT < 0.88f ? blendColors(0xFFFFFFFF, 0xFFFFFBEB, e) : 0xFFFFFF;

            graphics.pose().pushMatrix();
            graphics.pose().translate(Math.round(drawX), Math.round(drawY));
            graphics.pose().scale((stepX * 20.0f / 16.0f) / 20.0f, (stepY * 20.0f / 16.0f) / 20.0f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, LIGHT_VOXELS[frame], 0, 0, 0, 0, 20, 20, 20, 20,
                    withAlpha(tint, masterAlpha * e));
            graphics.pose().popMatrix();
        }
    }

    private void renderSweepingSunbeams(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        for (int i = 0; i < 4; i++) {
            int baseX = (int) (width * (0.14f + i * 0.24f) + Mth.sin(elapsed * 0.45f + i) * 14.0f);
            int rayColor = withAlpha(0xFFFBEB, masterAlpha * (0.08f + 0.03f * Mth.sin(elapsed * 1.1f + i)));
            for (int step = 0; step < 12; step++) {
                int y0 = step * (height / 12);
                int y1 = (step + 1) * (height / 12);
                graphics.fill(baseX + step * 9, y0, baseX + step * 9 + 34, y1, rayColor);
            }
        }
    }

    private void renderSunMotes(GuiGraphicsExtractor graphics, int width, int height, float elapsed, float masterAlpha) {
        for (SunMote m : sunMotes) {
            int ix = ((int) (positiveMod(m.x() + m.vx() * elapsed) * width)) & ~1;
            int iy = ((int) (positiveMod(m.y() + m.vy() * elapsed) * height)) & ~1;
            float pulse = 0.45f + 0.55f * Mth.sin(elapsed * 2.8f + m.phase());
            graphics.fill(ix, iy, ix + m.size(), iy + m.size(), withAlpha(0xFFFFFF, masterAlpha * pulse * 0.70f));
        }
    }

    private void renderHeading(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < HEADING_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - HEADING_START) / HEADING_DURATION, 0.0f, 1.0f));
        graphics.centeredText(font, text, width / 2, Math.max(8, (int) (height * 0.035f)), withAlpha(0xFFFBEB, masterAlpha * p));
    }

    private void renderAwakened(
            GuiGraphicsExtractor graphics, Font font, int width, int height, float elapsed, float masterAlpha, Component text
    ) {
        if (elapsed < AWAKEN_START) return;
        float p = easeOutCubic(Mth.clamp((elapsed - AWAKEN_START) / AWAKEN_DURATION, 0.0f, 1.0f));
        int y = (int) (height * 0.93f);
        int w = font.width(text);
        graphics.fill(width / 2 - w / 2 - 10, y - 4, width / 2 + w / 2 + 10, y + 12, withAlpha(0x42351B, masterAlpha * p * 0.75f));
        graphics.centeredText(font, text, width / 2, y, withAlpha(0xFFFBEB, masterAlpha * p));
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
