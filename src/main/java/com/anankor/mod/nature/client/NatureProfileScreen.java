package com.anankor.mod.nature.client;

import com.anankor.mod.anankor;
import com.anankor.mod.nature.Nature;
import com.anankor.mod.nature.PlayerNatureData;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Minecraft-inspired Nature Profile screen displaying the player's synced Nature identity.
 */
public class NatureProfileScreen extends Screen {
    private static final int PANEL_WIDTH = 276;
    private static final int PANEL_HEIGHT = 188;

    private final PlayerNatureData natureData;
    private final Optional<Nature> primaryNature;
    private final ProfileTheme theme;

    private long startNanos;

    public NatureProfileScreen(PlayerNatureData natureData) {
        super(Component.translatable("screen.anankor.nature_profile.title"));
        this.natureData = natureData;
        this.primaryNature = natureData.primaryNature();
        this.theme = primaryNature.map(ProfileTheme::forNature).orElseGet(ProfileTheme::unassigned);
    }

    @Override
    protected void init() {
        super.init();
        if (startNanos == 0L) {
            startNanos = System.nanoTime();
        }
        int panelTop = (height - PANEL_HEIGHT) / 2;
        addRenderableWidget(
                Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                        .bounds(width / 2 - 54, panelTop + PANEL_HEIGHT - 28, 108, 20)
                        .build()
        );
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (NatureKeyMappings.OPEN_NATURE_PROFILE.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Rendered manually in extractRenderState.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        float elapsed = (System.nanoTime() - startNanos) / 1_000_000_000.0f;

        // Dimmed Nature environment backdrop
        if (theme.envTexture() != null) {
            graphics.pose().pushMatrix();
            graphics.pose().scale(width / 320.0f, height / 180.0f);
            graphics.blit(RenderPipelines.GUI_TEXTURED, theme.envTexture(), 0, 0, 0, 0, 320, 180, 320, 180, 0xFF707078);
            graphics.pose().popMatrix();
        }
        graphics.fill(0, 0, width, height, 0x98060608);

        int panelLeft = (width - PANEL_WIDTH) / 2;
        int panelTop = (height - PANEL_HEIGHT) / 2;

        renderMinecraftPanel(graphics, panelLeft, panelTop);
        renderHeader(graphics, panelLeft, panelTop);

        if (primaryNature.isPresent()) {
            renderAssignedContent(graphics, primaryNature.get(), panelLeft, panelTop, elapsed);
        } else {
            renderUnassignedContent(graphics, panelLeft, panelTop);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void renderMinecraftPanel(GuiGraphicsExtractor graphics, int left, int top) {
        // Outer dark stone outline & 3D beveled frame
        graphics.fill(left - 2, top - 2, left + PANEL_WIDTH + 2, top + PANEL_HEIGHT + 2, 0xFF09090B);
        graphics.fill(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, theme.panelBg());
        graphics.fill(left, top, left + PANEL_WIDTH, top + 2, theme.borderLight());
        graphics.fill(left, top, left + 2, top + PANEL_HEIGHT, theme.borderLight());
        graphics.fill(left, top + PANEL_HEIGHT - 2, left + PANEL_WIDTH, top + PANEL_HEIGHT, theme.borderDark());
        graphics.fill(left + PANEL_WIDTH - 2, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, theme.borderDark());

        // Inner recessed sanctuary plaque
        graphics.fill(left + 10, top + 26, left + PANEL_WIDTH - 10, top + PANEL_HEIGHT - 36, theme.innerBg());
        graphics.outline(left + 10, top + 26, PANEL_WIDTH - 20, PANEL_HEIGHT - 62, theme.accentTrim());
    }

    private void renderHeader(GuiGraphicsExtractor graphics, int left, int top) {
        Component title = Component.translatable("screen.anankor.nature_profile.title");
        graphics.centeredText(font, title, left + PANEL_WIDTH / 2, top + 10, theme.titleColor());
    }

    private void renderAssignedContent(GuiGraphicsExtractor graphics, Nature nature, int left, int top, float elapsed) {
        int centerX = left + PANEL_WIDTH / 2;
        int crestCenterY = top + 72;

        renderCrest(graphics, nature, centerX, crestCenterY, elapsed);

        Component label = Component.translatable("screen.anankor.nature_profile.assigned_label");
        graphics.centeredText(font, label, centerX, top + 114, theme.subTextColor());

        String natureUpper = Component.translatable(nature.getTranslationKey()).getString().toUpperCase(Locale.ROOT);
        graphics.pose().pushMatrix();
        graphics.pose().translate(centerX, top + 132);
        graphics.pose().scale(1.65f, 1.65f);
        graphics.text(font, natureUpper, -font.width(natureUpper) / 2, -font.lineHeight / 2, theme.natureColor(), true);
        graphics.pose().popMatrix();

        // Decorative material voxel strip below the Nature name
        if (theme.voxelSample() != null) {
            int count = 5;
            int cubeSize = 12;
            int gap = 4;
            int totalW = count * cubeSize + (count - 1) * gap;
            int startX = centerX - totalW / 2;
            int y = top + 144;
            for (int i = 0; i < count; i++) {
                graphics.pose().pushMatrix();
                graphics.pose().translate(startX + i * (cubeSize + gap), y);
                graphics.pose().scale(cubeSize / 20.0f, cubeSize / 20.0f);
                graphics.blit(RenderPipelines.GUI_TEXTURED, theme.voxelSample(), 0, 0, 0, 0, 20, 20, 20, 20, 0xFFFFFFFF);
                graphics.pose().popMatrix();
            }
        }
    }

    private void renderCrest(GuiGraphicsExtractor graphics, Nature nature, int cx, int cy, float elapsed) {
        int frame4 = ((int) (elapsed * 4.5f)) & 3;
        switch (nature) {
            case FIRE -> {
                blitCentered(graphics, tex("fire/crest_shrine.png"), cx, cy, 64, 64, 1.0f, 0.0f);
                int flameFrame = ((int) (elapsed * 9.0f)) & 3;
                blitCentered(graphics, tex("fire/crest_flame_" + flameFrame + ".png"), cx, cy - 2, 32, 32, 1.0f, 0.0f);
            }
            case WATER -> {
                int bob = (int) (Mth.sin(elapsed * 1.6f) * 2.0f);
                blitCentered(graphics, tex("water/crest_conduit.png"), cx, cy + bob, 80, 80, 0.85f, 0.0f);
                blitCentered(graphics, tex("water/crest_heart_" + frame4 + ".png"), cx, cy + bob, 32, 32, 0.85f, 0.0f);
            }
            case EARTH -> {
                blitCentered(graphics, tex("earth/crest_cairn.png"), cx, cy + 2, 96, 64, 0.90f, 0.0f);
                blitCentered(graphics, tex("earth/crest_emerald_" + frame4 + ".png"), cx, cy - 2, 32, 32, 0.90f, 0.0f);
            }
            case SPACE -> {
                blitCentered(graphics, tex("space/crest_vortex.png"), cx, cy, 128, 128, 0.56f, elapsed * 0.14f);
            }
            case ELECTRICITY -> {
                blitCentered(graphics, tex("electricity/crest_pylon.png"), cx, cy + 2, 112, 56, 0.86f, 0.0f);
                int sparkFrame = ((int) (elapsed * 12.0f)) & 3;
                blitCentered(graphics, tex("electricity/crest_spark_" + sparkFrame + ".png"), cx, cy + 2, 32, 32, 0.86f, 0.0f);
            }
            case LIGHT -> {
                blitCentered(graphics, tex("light/crest_rose.png"), cx, cy, 140, 140, 0.50f, elapsed * 0.04f);
            }
            case DARK -> {
                blitCentered(graphics, tex("dark/crest_eclipse.png"), cx, cy, 88, 88, 0.78f, 0.0f);
            }
        }
    }

    private void blitCentered(
            GuiGraphicsExtractor graphics, Identifier texture, int cx, int cy, int w, int h, float scale, float rot
    ) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(cx, cy);
        if (rot != 0.0f) {
            graphics.pose().rotate(rot);
        }
        graphics.pose().scale(scale, scale);
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, -w / 2, -h / 2, 0, 0, w, h, w, h, 0xFFFFFFFF);
        graphics.pose().popMatrix();
    }

    private void renderUnassignedContent(GuiGraphicsExtractor graphics, int left, int top) {
        Component unassigned = Component.translatable("screen.anankor.nature_profile.unassigned");
        graphics.centeredText(font, unassigned, left + PANEL_WIDTH / 2, top + PANEL_HEIGHT / 2 - 12, theme.subTextColor());
    }

    private static Identifier tex(String path) {
        return Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/" + path);
    }

    private record ProfileTheme(
            Identifier envTexture,
            Identifier voxelSample,
            int panelBg,
            int innerBg,
            int borderLight,
            int borderDark,
            int accentTrim,
            int titleColor,
            int subTextColor,
            int natureColor
    ) {
        private static ProfileTheme unassigned() {
            return new ProfileTheme(
                    null, null,
                    0xFF1A191D, 0xFF100F13, 0xFF3E3B47, 0xFF0C0B0E, 0xFF2E2C36,
                    0xFFE2E8F0, 0xFF94A3B8, 0xFFFFFFFF
            );
        }

        private static ProfileTheme forNature(Nature nature) {
            return switch (nature) {
                case FIRE -> new ProfileTheme(
                        tex("fire/sky_volcano.png"), tex("fire/voxel_v0_f2.png"),
                        0xFF211412, 0xFF130A09, 0xFF5A2A1E, 0xFF0E0706, 0xFFD97706,
                        0xFFFCD39C, 0xFFCBA68E, 0xFFFFB703
                );
                case WATER -> new ProfileTheme(
                        tex("water/env_trench.png"), tex("water/water_voxel_1.png"),
                        0xFF102A30, 0xFF081B21, 0xFF2E7874, 0xFF051317, 0xFF38BDF8,
                        0xFFE0F2FE, 0xFF94C9D9, 0xFF67E8F9
                );
                case EARTH -> new ProfileTheme(
                        tex("earth/env_cavern.png"), tex("earth/earth_voxel_0.png"),
                        0xFF22211D, 0xFF141510, 0xFF5E8F31, 0xFF11100E, 0xFF4F7A28,
                        0xFFE6E4DE, 0xFFA8A59C, 0xFF86EFAC
                );
                case SPACE -> new ProfileTheme(
                        tex("space/env_cosmos.png"), tex("space/space_voxel_1.png"),
                        0xFF161026, 0xFF0B0717, 0xFF5B21B6, 0xFF06030D, 0xFFA855F7,
                        0xFFE0E7FF, 0xFFA5B4FC, 0xFFC4B5FD
                );
                case ELECTRICITY -> new ProfileTheme(
                        tex("electricity/env_storm_ridge.png"), tex("electricity/elec_voxel_1.png"),
                        0xFF12232E, 0xFF09141C, 0xFF2E6F85, 0xFF050B10, 0xFF38BDF8,
                        0xFFE0F2FE, 0xFF93C5FD, 0xFF7DD3FC
                );
                case LIGHT -> new ProfileTheme(
                        tex("light/env_cathedral.png"), tex("light/light_voxel_1.png"),
                        0xFF3B3221, 0xFF241E13, 0xFFEAB308, 0xFF1A150D, 0xFFFACC15,
                        0xFFFFFBEB, 0xFFE6D7B3, 0xFFFEF08A
                );
                case DARK -> new ProfileTheme(
                        tex("dark/env_abyss.png"), tex("dark/dark_voxel_1.png"),
                        0xFF14121B, 0xFF09080E, 0xFF4C1D95, 0xFF040307, 0xFF7E22CE,
                        0xFFE2E8F0, 0xFF94A3B8, 0xFFC084FC
                );
            };
        }
    }
}
