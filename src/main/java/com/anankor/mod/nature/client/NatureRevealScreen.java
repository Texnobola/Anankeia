package com.anankor.mod.nature.client;

import com.anankor.mod.anankor;
import com.anankor.mod.nature.Nature;
import com.anankor.mod.nature.client.VoxelTitleFont.VoxelCell;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Handcrafted Minecraft voxel-cinematic introduction for a player's newly assigned Nature.
 */
public class NatureRevealScreen extends Screen {
    private static final float FADE_IN_DURATION = 0.70f;
    private static final float HEADING_START = 0.35f;
    private static final float HEADING_DURATION = 0.65f;
    private static final float CREST_START = 0.50f;
    private static final float CREST_DURATION = 0.85f;
    private static final float TITLE_START = 1.05f;
    private static final float TITLE_ASSEMBLE_DURATION = 1.85f;
    private static final float AWAKEN_START = 3.25f;
    private static final float AWAKEN_DURATION = 0.80f;
    private static final float HOLD_AFTER_AWAKEN = 3.00f;
    private static final float FADE_OUT_DURATION = 0.85f;

    private final Nature nature;
    private final EnvStyle style;
    private final Component headingText;
    private final String natureName;
    private final Component awakenedText;
    private final List<VoxelCell> titleCells;
    private final int totalGridWidth;
    private final FireNatureRevealRenderer fireRenderer;

    private final Identifier bgTexture;
    private final Identifier blockTexture;
    private final Identifier crestTexture;

    private final List<EnvBlock> bgBlocks = new ArrayList<>();
    private final List<PixelMote> envMotes = new ArrayList<>();

    private long startNanos;
    private boolean closingStarted;
    private float closingStartSeconds;

    public NatureRevealScreen(Nature nature) {
        super(Component.translatable("screen.anankor.nature_reveal.heading"));
        this.nature = nature;
        this.style = EnvStyle.forNature(nature);
        this.headingText = Component.translatable("screen.anankor.nature_reveal.heading");
        this.natureName = Component.translatable(nature.getTranslationKey()).getString().toUpperCase(Locale.ROOT);
        this.awakenedText = Component.translatable("screen.anankor.nature_reveal.awakened");
        this.titleCells = VoxelTitleFont.buildCells(natureName);
        this.totalGridWidth = VoxelTitleFont.totalGridWidth(natureName);
        this.fireRenderer = nature == Nature.FIRE ? new FireNatureRevealRenderer(natureName) : null;

        String id = nature.getId();
        this.bgTexture = Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/bg_" + id + ".png");
        this.blockTexture = Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/block_" + id + ".png");
        this.crestTexture = Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/crest_" + id + ".png");
    }

    @Override
    protected void init() {
        super.init();
        if (startNanos == 0L) {
            startNanos = System.nanoTime();
        }
        buildEnvironmentScene();
    }

    private void buildEnvironmentScene() {
        bgBlocks.clear();
        envMotes.clear();
        Random rng = new Random(nature.ordinal() * 4999L + 31L);

        // Midground & foreground Minecraft-style block formations unique per Nature
        switch (nature) {
            case FIRE -> {
                // Volcanic basalt pillars flanking left/right + molten floor
                for (int col : new int[]{1, 2, 14, 15}) {
                    int h = 4 + rng.nextInt(4);
                    for (int row = 0; row < h; row++) {
                        bgBlocks.add(new EnvBlock(col / 17.0f, 1.0f - (row + 1) * 0.085f, 1, 0.85f));
                    }
                }
            }
            case WATER -> {
                // Stepped prismarine/waterfalls flanking the ocean basin
                for (int col : new int[]{1, 2, 13, 14}) {
                    for (int row = 0; row < 8; row++) {
                        bgBlocks.add(new EnvBlock(col / 16.0f, (row * 0.125f), 1, 0.72f));
                    }
                }
            }
            case EARTH -> {
                // Mossy stone terraces stepping down toward the center
                for (int col = 0; col < 16; col++) {
                    int distFromEdge = Math.min(col, 15 - col);
                    int heightBlocks = Math.max(1, 4 - distFromEdge / 2);
                    for (int row = 0; row < heightBlocks; row++) {
                        bgBlocks.add(new EnvBlock(col / 16.0f, 1.0f - (row + 1) * 0.08f, 1, 0.92f));
                    }
                }
            }
            case SPACE -> {
                // Floating end-obsidian monoliths at varying parallax depths
                for (int i = 0; i < 14; i++) {
                    bgBlocks.add(new EnvBlock(
                            0.06f + rng.nextFloat() * 0.88f,
                            0.14f + rng.nextFloat() * 0.72f,
                            rng.nextInt(2),
                            0.65f + rng.nextFloat() * 0.35f
                    ));
                }
            }
            case ELECTRICITY -> {
                // Charged copper/storm spires on left & right
                for (int col : new int[]{1, 2, 13, 14}) {
                    int h = 5 + rng.nextInt(3);
                    for (int row = 0; row < h; row++) {
                        bgBlocks.add(new EnvBlock(col / 16.0f, 1.0f - (row + 1) * 0.09f, 1, 0.88f));
                    }
                }
            }
            case LIGHT -> {
                // Chiseled quartz colonnade pillars
                for (int col : new int[]{1, 3, 12, 14}) {
                    for (int row = 1; row < 9; row++) {
                        bgBlocks.add(new EnvBlock(col / 16.0f, row * 0.11f, 0, 0.82f));
                    }
                }
            }
            case DARK -> {
                // Deepslate/blackstone stalactites & cavern floor
                for (int col = 0; col < 16; col += 2) {
                    int topH = 1 + rng.nextInt(3);
                    for (int row = 0; row < topH; row++) {
                        bgBlocks.add(new EnvBlock(col / 16.0f, row * 0.08f, 0, 0.85f));
                    }
                    bgBlocks.add(new EnvBlock(col / 16.0f, 0.92f, 1, 0.90f));
                }
            }
        }

        // Crisp 2x2 / 3x3 pixel-art environmental particles (embers, bubbles, dust, stars, sparks, sun-motes, ash)
        for (int i = 0; i < 36; i++) {
            envMotes.add(new PixelMote(
                    rng.nextFloat(),
                    rng.nextFloat(),
                    (rng.nextFloat() - 0.5f) * 0.04f,
                    style.moteDriftY() * (0.6f + rng.nextFloat() * 0.8f),
                    2 + rng.nextInt(2) * 2,
                    rng.nextFloat() * Mth.TWO_PI
            ));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return getElapsedSeconds() >= AWAKEN_START;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (getElapsedSeconds() >= AWAKEN_START && !closingStarted) {
            beginClose(getElapsedSeconds());
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (getElapsedSeconds() >= AWAKEN_START && !closingStarted) {
            beginClose(getElapsedSeconds());
            return true;
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Rendered manually in extractRenderState.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        float elapsed = getElapsedSeconds();
        float autoCloseAt = AWAKEN_START + AWAKEN_DURATION + HOLD_AFTER_AWAKEN;
        if (!closingStarted && elapsed >= autoCloseAt) {
            beginClose(elapsed);
        }

        float masterAlpha = computeMasterAlpha(elapsed);
        if (closingStarted && elapsed - closingStartSeconds >= FADE_OUT_DURATION) {
            onClose();
            return;
        }

        if (fireRenderer != null) {
            fireRenderer.render(graphics, font, width, height, elapsed, masterAlpha, headingText, awakenedText);
        } else {
            renderPixelEnvironment(graphics, elapsed, masterAlpha);
            renderEnvironmentalEffects(graphics, elapsed, masterAlpha);
            renderHeading(graphics, elapsed, masterAlpha);
            renderNatureCrest(graphics, elapsed, masterAlpha);
            renderVoxelTitle(graphics, elapsed, masterAlpha);
            renderAwakenedLine(graphics, elapsed, masterAlpha);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void renderPixelEnvironment(GuiGraphicsExtractor graphics, float elapsed, float masterAlpha) {
        // 1. Crisp 192x108 pixel-art sky/horizon/terrain texture scaled to fill the viewport
        int bgTint = withAlpha(0xFFFFFF, masterAlpha);
        graphics.pose().pushMatrix();
        graphics.pose().scale(width / 192.0f, height / 108.0f);
        graphics.blit(RenderPipelines.GUI_TEXTURED, bgTexture, 0, 0, 0.0f, 0.0f, 192, 108, 192, 108, bgTint);
        graphics.pose().popMatrix();

        // 2. Parallax block formations built from 16x16 Minecraft block textures
        int blockPx = Math.max(16, (Math.min(width, height) / 14) & ~1);
        for (EnvBlock b : bgBlocks) {
            float x = b.xNorm() * width;
            float y = b.yNorm() * height;
            if (nature == Nature.SPACE) {
                y += Mth.sin(elapsed * 1.1f + b.xNorm() * 8.0f) * 6.0f;
            } else if (nature == Nature.WATER) {
                y = ((y + elapsed * 24.0f) % (height + blockPx)) - blockPx;
            }
            int shade = withAlpha(b.layer() == 0 ? 0xB8B8C8 : 0xFFFFFF, masterAlpha * b.alpha());
            drawBlockTile(graphics, (int) x, (int) y, blockPx, shade);
        }

        // 3. Atmospheric depth fog band behind the title for readability
        int fogColor = withAlpha(style.fogColor(), masterAlpha * 0.52f);
        int fogClear = withAlpha(style.fogColor(), 0.0f);
        int midY = height / 2;
        graphics.fillGradient(0, midY - height / 3, width, midY, fogClear, fogColor);
        graphics.fillGradient(0, midY, width, midY + height / 3, fogColor, fogClear);
    }

    private void renderEnvironmentalEffects(GuiGraphicsExtractor graphics, float elapsed, float masterAlpha) {
        // Nature-specific environmental animation layers
        switch (nature) {
            case FIRE -> {
                // Animated magma glow floor & rising pixel embers
                int lavaGlow = withAlpha(0xFF5500, masterAlpha * (0.22f + 0.06f * Mth.sin(elapsed * 3.5f)));
                graphics.fillGradient(0, height - height / 4, width, height, withAlpha(0xFF5500, 0.0f), lavaGlow);
            }
            case WATER -> {
                // Horizontal pixel water surface & gentle caustic bands
                int surfaceY = (int) (height * 0.80f);
                int waterBand = withAlpha(0x0E7490, masterAlpha * 0.35f);
                graphics.fill(0, surfaceY, width, height, waterBand);
                for (int i = 0; i < 6; i++) {
                    int rx = (int) (((i * 0.19f + elapsed * 0.04f) % 1.0f) * width);
                    int ry = surfaceY + 4 + (i % 3) * 8;
                    graphics.fill(rx, ry, rx + 24, ry + 2, withAlpha(0xA5F3FC, masterAlpha * 0.40f));
                }
            }
            case LIGHT -> {
                // Angled stepped sunlight shafts
                for (int i = 0; i < 3; i++) {
                    int baseX = (int) (width * (0.22f + i * 0.28f));
                    int rayColor = withAlpha(0xFEF08A, masterAlpha * (0.06f + 0.02f * Mth.sin(elapsed * 1.4f + i)));
                    for (int step = 0; step < 12; step++) {
                        int y0 = step * (height / 12);
                        int y1 = (step + 1) * (height / 12);
                        int x0 = baseX + step * 10;
                        graphics.fill(x0, y0, x0 + 36, y1, rayColor);
                    }
                }
            }
            case ELECTRICITY -> {
                // Brief jagged pixel-lightning branches in the background sky
                float cycle = (elapsed * 1.3f) % 2.4f;
                if (cycle < 0.22f) {
                    int boltColor = withAlpha(0xE0F2FE, masterAlpha * 0.65f);
                    int bx = (int) (width * (cycle < 0.11f ? 0.18f : 0.80f));
                    for (int seg = 0; seg < 7; seg++) {
                        int y0 = seg * 22;
                        int xOff = ((seg % 2 == 0) ? 1 : -1) * 10;
                        graphics.fill(bx, y0, bx + 4, y0 + 22, boltColor);
                        graphics.fill(bx, y0 + 20, bx + xOff, y0 + 24, boltColor);
                        bx += xOff;
                    }
                }
            }
            case DARK -> {
                // Moving pixel-art void mist tendrils near the lower cavern
                for (int i = 0; i < 8; i++) {
                    int vx = (int) (((i * 0.15f + elapsed * 0.025f) % 1.2f - 0.1f) * width);
                    int vy = (int) (height * 0.72f) + (i % 3) * 14;
                    graphics.fill(vx, vy, vx + 48, vy + 8, withAlpha(0x040307, masterAlpha * 0.55f));
                }
            }
            default -> {
            }
        }

        // Crisp square pixel-art motes (no smooth dots)
        for (PixelMote m : envMotes) {
            float x = positiveMod(m.x() + m.vx() * elapsed) * width;
            float y = positiveMod(m.y() + m.vy() * elapsed) * height;
            float pulse = 0.5f + 0.5f * Mth.sin(elapsed * 2.5f + m.phase());
            int c = withAlpha(style.moteColor(), masterAlpha * pulse * 0.65f);
            int ix = ((int) x) & ~1;
            int iy = ((int) y) & ~1;
            graphics.fill(ix, iy, ix + m.size(), iy + m.size(), c);
        }
    }

    private void renderHeading(GuiGraphicsExtractor graphics, float elapsed, float masterAlpha) {
        if (elapsed < HEADING_START) {
            return;
        }
        float p = easeOutCubic(Mth.clamp((elapsed - HEADING_START) / HEADING_DURATION, 0.0f, 1.0f));
        int y = Math.max(16, (int) (height * 0.11f));
        graphics.centeredText(font, headingText, width / 2, y, withAlpha(style.headingColor(), masterAlpha * p));
    }

    private void renderNatureCrest(GuiGraphicsExtractor graphics, float elapsed, float masterAlpha) {
        if (elapsed < CREST_START) {
            return;
        }
        float p = easeOutCubic(Mth.clamp((elapsed - CREST_START) / CREST_DURATION, 0.0f, 1.0f));
        int scale = Math.max(2, Math.min(3, Math.min(width, height) / 170));
        int size = 48 * scale;
        int x = width / 2 - size / 2;
        int y = (int) (height * 0.24f) - size / 2;

        if (nature == Nature.WATER || nature == Nature.SPACE) {
            y += (int) (Mth.sin(elapsed * 1.6f) * 3.0f);
        } else if (nature == Nature.EARTH) {
            y -= (int) ((1.0f - easeOutQuart(p)) * 10.0f);
        }

        int tint = withAlpha(0xFFFFFF, masterAlpha * p);
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);
        graphics.blit(RenderPipelines.GUI_TEXTURED, crestTexture, 0, 0, 0.0f, 0.0f, 48, 48, 48, 48, tint);
        graphics.pose().popMatrix();
    }

    private void renderVoxelTitle(GuiGraphicsExtractor graphics, float elapsed, float masterAlpha) {
        if (elapsed < TITLE_START || totalGridWidth == 0) {
            return;
        }

        float assemble = Mth.clamp((elapsed - TITLE_START) / TITLE_ASSEMBLE_DURATION, 0.0f, 1.0f);
        int maxTitleW = (int) (width * 0.80f);
        int voxelSize = Mth.clamp(maxTitleW / totalGridWidth, 3, 9);
        int depth = Math.max(2, voxelSize / 3);

        int totalPxW = totalGridWidth * voxelSize;
        int totalPxH = VoxelTitleFont.GLYPH_HEIGHT * voxelSize;
        int originX = (width - totalPxW) / 2;
        int originY = (int) (height * 0.56f) - totalPxH / 2;

        for (VoxelCell cell : titleCells) {
            float targetX = originX + cell.totalGridX() * voxelSize;
            float targetY = originY + cell.gridY() * voxelSize;
            float cellNormX = cell.totalGridX() / (float) Math.max(1, totalGridWidth);

            // Staggered per-Nature physical assembly
            float delay = switch (nature) {
                case FIRE -> (1.0f - cell.gridY() / 6.0f) * 0.35f + cellNormX * 0.25f;
                case WATER -> cellNormX * 0.45f;
                case EARTH -> (cell.gridY() / 6.0f) * 0.25f + cellNormX * 0.30f;
                case SPACE -> ((cell.totalGridX() * 7 + cell.gridY() * 13) % 11) / 22.0f;
                case ELECTRICITY -> cellNormX * 0.50f;
                case LIGHT -> (cell.gridY() / 6.0f) * 0.40f;
                case DARK -> Math.abs(cellNormX - 0.5f) * 0.90f;
            };

            float localT = Mth.clamp((assemble - delay) / 0.50f, 0.0f, 1.0f);
            if (localT <= 0.0f) {
                continue;
            }

            float e = easeOutCubic(localT);
            float drawX = targetX;
            float drawY = targetY;
            int tint = 0xFFFFFF;
            float cellAlpha = masterAlpha * e;

            switch (nature) {
                case FIRE -> {
                    drawY += (1.0f - e) * 38.0f;
                    float heat = (1.0f - e) + 0.15f * Math.max(0.0f, Mth.sin(elapsed * 4.0f + cell.totalGridX()));
                    tint = blendColors(0xFFFFFF, 0xFFCC80, Mth.clamp(heat, 0.0f, 1.0f));
                }
                case WATER -> {
                    drawY += Mth.sin(elapsed * 4.2f + cell.totalGridX() * 0.55f) * (1.0f - e) * 14.0f;
                    if (localT >= 1.0f) {
                        float shimmer = 0.5f + 0.5f * Mth.sin(elapsed * 3.0f - cell.totalGridX() * 0.6f + cell.gridY() * 0.4f);
                        tint = blendColors(0xE0F7FF, 0x7DD3FC, shimmer * 0.45f);
                    }
                }
                case EARTH -> {
                    drawY -= (1.0f - easeOutQuart(localT)) * 42.0f;
                }
                case SPACE -> {
                    float scatterX = ((cell.totalGridX() * 19 + cell.gridY() * 31) % 9 - 4) * 18.0f;
                    float scatterY = ((cell.totalGridX() * 23 + cell.gridY() * 17) % 9 - 4) * 14.0f;
                    drawX += scatterX * (1.0f - e);
                    drawY += scatterY * (1.0f - e);
                    if (localT >= 1.0f) {
                        drawY += Mth.sin(elapsed * 1.8f + cell.charIndex() * 0.8f) * 1.5f;
                    }
                }
                case ELECTRICITY -> {
                    if (localT < 0.9f) {
                        drawX += ((cell.gridY() % 2 == 0) ? 1 : -1) * (1.0f - e) * 16.0f;
                    } else if (Mth.sin(elapsed * 21.0f + cell.totalGridX()) > 0.96f) {
                        tint = 0xE0F2FE;
                    }
                }
                case LIGHT -> {
                    drawY -= (1.0f - e) * 18.0f;
                    tint = blendColors(0xFFFBEB, 0xFFFFFF, e);
                }
                case DARK -> {
                    drawX += (cellNormX < 0.5f ? -1 : 1) * (1.0f - e) * 26.0f;
                }
            }

            int ix = Math.round(drawX);
            int iy = Math.round(drawY);

            // 3D voxel extrusion depth shadow
            graphics.fill(ix + depth, iy + depth, ix + voxelSize + depth, iy + voxelSize + depth,
                    withAlpha(style.voxelShadowColor(), cellAlpha * 0.85f));
            // Textured Minecraft block voxel face
            drawBlockTile(graphics, ix, iy, voxelSize, withAlpha(tint, cellAlpha));
        }
    }

    private void drawBlockTile(GuiGraphicsExtractor graphics, int x, int y, int size, int color) {
        if (((color >>> 24) & 0xFF) == 0) {
            return;
        }
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(size / 16.0f, size / 16.0f);
        graphics.blit(RenderPipelines.GUI_TEXTURED, blockTexture, 0, 0, 0.0f, 0.0f, 16, 16, 16, 16, color);
        graphics.pose().popMatrix();
    }

    private void renderAwakenedLine(GuiGraphicsExtractor graphics, float elapsed, float masterAlpha) {
        if (elapsed < AWAKEN_START) {
            return;
        }
        float p = easeOutCubic(Mth.clamp((elapsed - AWAKEN_START) / AWAKEN_DURATION, 0.0f, 1.0f));
        int y = (int) (height * 0.82f);
        graphics.centeredText(font, awakenedText, width / 2, y, withAlpha(style.awakenedColor(), masterAlpha * p));
    }

    private float getElapsedSeconds() {
        return (System.nanoTime() - startNanos) / 1_000_000_000.0f;
    }

    private void beginClose(float elapsed) {
        closingStarted = true;
        closingStartSeconds = elapsed;
    }

    private float computeMasterAlpha(float elapsed) {
        float fadeIn = easeOutCubic(Mth.clamp(elapsed / FADE_IN_DURATION, 0.0f, 1.0f));
        if (!closingStarted) {
            return fadeIn;
        }
        float fadeOut = easeInOutSine(Mth.clamp((elapsed - closingStartSeconds) / FADE_OUT_DURATION, 0.0f, 1.0f));
        return fadeIn * (1.0f - fadeOut);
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

    private static float easeInOutSine(float t) {
        return -(Mth.cos(Mth.PI * t) - 1.0f) / 2.0f;
    }

    private static int blendColors(int fromRgb, int toRgb, float t) {
        int r1 = (fromRgb >> 16) & 0xFF, g1 = (fromRgb >> 8) & 0xFF, b1 = fromRgb & 0xFF;
        int r2 = (toRgb >> 16) & 0xFF, g2 = (toRgb >> 8) & 0xFF, b2 = toRgb & 0xFF;
        int r = (int) Mth.lerp(t, r1, r2);
        int g = (int) Mth.lerp(t, g1, g2);
        int b = (int) Mth.lerp(t, b1, b2);
        return (r << 16) | (g << 8) | b;
    }

    private record EnvBlock(float xNorm, float yNorm, int layer, float alpha) {
    }

    private record PixelMote(float x, float y, float vx, float vy, int size, float phase) {
    }

    private record EnvStyle(
            int fogColor,
            int headingColor,
            int voxelShadowColor,
            int moteColor,
            int awakenedColor,
            float moteDriftY
    ) {
        private static EnvStyle forNature(Nature nature) {
            return switch (nature) {
                case FIRE -> new EnvStyle(0x1F0904, 0xFCD39C, 0x2B0C05, 0xFF8811, 0xFDE68A, -0.075f);
                case WATER -> new EnvStyle(0x041926, 0xBAE6FD, 0x062938, 0x7DD3FC, 0xE0F2FE, -0.035f);
                case EARTH -> new EnvStyle(0x141710, 0xD6D3CD, 0x1F1E1A, 0x84CC16, 0xE7E5E4, 0.025f);
                case SPACE -> new EnvStyle(0x090517, 0xC7D2FE, 0x070412, 0xC4B5FD, 0xE0E7FF, -0.015f);
                case ELECTRICITY -> new EnvStyle(0x061322, 0xBAE6FD, 0x081B29, 0x38BDF8, 0xE0F2FE, -0.055f);
                case LIGHT -> new EnvStyle(0x3B2E12, 0xFEF9C3, 0x785D22, 0xFEF08A, 0xFFFFFF, -0.040f);
                case DARK -> new EnvStyle(0x050408, 0xCBD5E1, 0x06050A, 0x7E22CE, 0xE2E8F0, 0.028f);
            };
        }
    }
}
