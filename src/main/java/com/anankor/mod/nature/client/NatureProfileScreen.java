package com.anankor.mod.nature.client;

import com.anankor.mod.ability.ChainLightningAbility;
import com.anankor.mod.ability.CursebrandAbility;
import com.anankor.mod.ability.FireballAbility;
import com.anankor.mod.ability.FireballEntity;
import com.anankor.mod.ability.RadiantLanceAbility;
import com.anankor.mod.ability.RiftStepAbility;
import com.anankor.mod.ability.StoneGuardAbility;
import com.anankor.mod.ability.WaterWhipAbility;
import com.anankor.mod.ability.client.AbilityKeyMappings;
import com.anankor.mod.ability.client.ChainLightningKeyMappings;
import com.anankor.mod.ability.client.CursebrandKeyMappings;
import com.anankor.mod.ability.client.RadiantLanceKeyMappings;
import com.anankor.mod.ability.client.RiftStepKeyMappings;
import com.anankor.mod.ability.client.StoneGuardKeyMappings;
import com.anankor.mod.ability.client.WaterWhipKeyMappings;
import com.anankor.mod.flux.FluxApi;
import com.anankor.mod.flux.PlayerFluxData;
import com.anankor.mod.nature.Nature;
import com.anankor.mod.nature.PlayerNatureData;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * In-game Anankor Nature Archive menu built around the archive_ui texture pack.
 * Features Overview, Natures, and Abilities tabs with fixed-aspect panels, live Flux/Nature
 * synchronization, live KeyMapping labels, localized entries, per-Nature environmental
 * preview animations, and untinted framed Nature emblems.
 */
public class NatureProfileScreen extends Screen {
    private static final int CANVAS_WIDTH = 390;
    private static final int CANVAS_HEIGHT = 248;

    private static final float TAB_TRANSITION_SECONDS = 0.16F;
    private static final float SELECT_TRANSITION_SECONDS = 0.12F;

    private static final int COLOR_OBSIDIAN_BACKDROP = 0xB809070F;
    private static final int COLOR_TITLE = 0xFFF3EBFF;
    private static final int COLOR_SUBTITLE = 0xFFBFAED8;
    private static final int COLOR_TEXT_PRIMARY = 0xFFEDE7F7;
    private static final int COLOR_TEXT_MUTED = 0xFFA497BE;
    private static final int COLOR_GOLD_TRIM = 0xFFE8C468;
    private static final int COLOR_AMETHYST = 0xFFC5A3EC;
    private static final int COLOR_CONTROL_HOVER = 0xFFFDF4E0;

    private static final List<AbilityEntry> ABILITIES = List.of(
            new AbilityEntry(
                    Nature.FIRE,
                    () -> AbilityKeyMappings.CAST_FIREBALL,
                    "screen.anankor.archive.ability.fireball.name",
                    Component.translatable(
                            "screen.anankor.archive.ability.fireball.stats",
                            fmtNum(FireballAbility.FLUX_COST),
                            fmtSec(FireballAbility.COOLDOWN_TICKS),
                            fmtNum(FireballEntity.IMPACT_DAMAGE),
                            fmtSec(FireballEntity.BURN_TICKS)
                    ),
                    Component.translatable(
                            "screen.anankor.archive.ability.fireball.desc",
                            fmtNum(FireballEntity.IMPACT_DAMAGE),
                            fmtSec(FireballEntity.BURN_TICKS)
                    )
            ),
            new AbilityEntry(
                    Nature.WATER,
                    () -> WaterWhipKeyMappings.CAST_WATER_WHIP,
                    "screen.anankor.archive.ability.water_whip.name",
                    Component.translatable(
                            "screen.anankor.archive.ability.water_whip.stats",
                            fmtNum(WaterWhipAbility.FLUX_COST),
                            fmtSec(WaterWhipAbility.COOLDOWN_TICKS),
                            fmtNum(WaterWhipAbility.RANGE),
                            fmtNum(WaterWhipAbility.DAMAGE)
                    ),
                    Component.translatable(
                            "screen.anankor.archive.ability.water_whip.desc",
                            fmtNum(WaterWhipAbility.DAMAGE),
                            fmtSec(WaterWhipAbility.SLOW_DURATION_TICKS)
                    )
            ),
            new AbilityEntry(
                    Nature.EARTH,
                    () -> StoneGuardKeyMappings.CAST_STONE_GUARD,
                    "screen.anankor.archive.ability.stone_guard.name",
                    Component.translatable(
                            "screen.anankor.archive.ability.stone_guard.stats",
                            fmtNum(StoneGuardAbility.FLUX_COST),
                            fmtSec(StoneGuardAbility.COOLDOWN_TICKS),
                            fmtSec(StoneGuardAbility.DURATION_TICKS),
                            fmtNum(StoneGuardAbility.DAMAGE_REDUCTION * 100.0F)
                    ),
                    Component.translatable(
                            "screen.anankor.archive.ability.stone_guard.desc",
                            fmtNum(StoneGuardAbility.DAMAGE_REDUCTION * 100.0F),
                            fmtSec(StoneGuardAbility.DURATION_TICKS)
                    )
            ),
            new AbilityEntry(
                    Nature.SPACE,
                    () -> RiftStepKeyMappings.CAST_RIFT_STEP,
                    "screen.anankor.archive.ability.rift_step.name",
                    Component.translatable(
                            "screen.anankor.archive.ability.rift_step.stats",
                            fmtNum(RiftStepAbility.FLUX_COST),
                            fmtSec(RiftStepAbility.COOLDOWN_TICKS),
                            fmtNum(RiftStepAbility.MAX_TELEPORT_DISTANCE)
                    ),
                    Component.translatable(
                            "screen.anankor.archive.ability.rift_step.desc",
                            fmtNum(RiftStepAbility.MAX_TELEPORT_DISTANCE)
                    )
            ),
            new AbilityEntry(
                    Nature.ELECTRICITY,
                    () -> ChainLightningKeyMappings.CAST_CHAIN_LIGHTNING,
                    "screen.anankor.archive.ability.chain_lightning.name",
                    Component.translatable(
                            "screen.anankor.archive.ability.chain_lightning.stats",
                            fmtNum(ChainLightningAbility.FLUX_COST),
                            fmtSec(ChainLightningAbility.COOLDOWN_TICKS),
                            fmtNum(ChainLightningAbility.MAX_INITIAL_RANGE),
                            fmtNum(ChainLightningAbility.MAX_CHAIN_RANGE),
                            fmtNum(ChainLightningAbility.INITIAL_DAMAGE),
                            fmtNum(ChainLightningAbility.CHAIN_DAMAGE)
                    ),
                    Component.translatable(
                            "screen.anankor.archive.ability.chain_lightning.desc",
                            fmtNum(ChainLightningAbility.INITIAL_DAMAGE),
                            Integer.toString(ChainLightningAbility.MAX_TARGETS - 1),
                            fmtNum(ChainLightningAbility.CHAIN_DAMAGE),
                            fmtSec(ChainLightningAbility.SLOW_DURATION_TICKS)
                    )
            ),
            new AbilityEntry(
                    Nature.LIGHT,
                    () -> RadiantLanceKeyMappings.CAST_RADIANT_LANCE,
                    "screen.anankor.archive.ability.radiant_lance.name",
                    Component.translatable(
                            "screen.anankor.archive.ability.radiant_lance.stats",
                            fmtNum(RadiantLanceAbility.MIN_CHARGE_TICKS * RadiantLanceAbility.FLUX_PER_CHARGE_TICK),
                            fmtNum(RadiantLanceAbility.MAX_CHARGE_TICKS * RadiantLanceAbility.FLUX_PER_CHARGE_TICK),
                            fmtSec(RadiantLanceAbility.COOLDOWN_TICKS),
                            fmtNum(RadiantLanceAbility.MAX_RANGE),
                            fmtNum(RadiantLanceAbility.MIN_DAMAGE),
                            fmtNum(RadiantLanceAbility.MAX_DAMAGE)
                    ),
                    Component.translatable(
                            "screen.anankor.archive.ability.radiant_lance.desc",
                            fmtSec(RadiantLanceAbility.MIN_CHARGE_TICKS),
                            fmtSec(RadiantLanceAbility.MAX_CHARGE_TICKS),
                            fmtNum(RadiantLanceAbility.MAX_RANGE),
                            fmtNum(RadiantLanceAbility.MIN_DAMAGE),
                            fmtNum(RadiantLanceAbility.MAX_DAMAGE),
                            fmtSec(RadiantLanceAbility.GLOWING_DURATION_TICKS)
                    )
            ),
            new AbilityEntry(
                    Nature.DARK,
                    () -> CursebrandKeyMappings.CAST_CURSEBRAND,
                    "screen.anankor.archive.ability.cursebrand.name",
                    Component.translatable(
                            "screen.anankor.archive.ability.cursebrand.stats",
                            fmtNum(CursebrandAbility.FLUX_COST),
                            fmtSec(CursebrandAbility.COOLDOWN_TICKS),
                            fmtNum(CursebrandAbility.RANGE),
                            fmtSec(CursebrandAbility.DURATION_TICKS)
                    ),
                    Component.translatable(
                            "screen.anankor.archive.ability.cursebrand.desc",
                            fmtNum(CursebrandAbility.PULSE_DAMAGE),
                            fmtNum(CursebrandAbility.FINAL_PULSE_DAMAGE)
                    )
            )
    );

    private final Optional<Nature> primaryNature;
    private ArchiveTab activeTab = ArchiveTab.OVERVIEW;
    private int selectedNatureIndex;
    private int selectedAbilityIndex;
    private long startNanos;
    private long tabTransitionStartNanos;
    private long selectTransitionStartNanos;
    private int selectSlideDirection;

    // Virtual layout coordinates for current frame
    private float uiScale = 1.0F;
    private int originX;
    private int originY;

    // Interactive click rects in virtual canvas space
    private final Rect closeRect = new Rect(362, 13, 22, 22);
    private final Rect tabOverviewRect = new Rect(43, 52, 96, 24);
    private final Rect tabNaturesRect = new Rect(147, 52, 96, 24);
    private final Rect tabAbilitiesRect = new Rect(251, 52, 96, 24);
    private final Rect arrowLeftRect = new Rect(22, 198, 21, 22);
    private final Rect arrowRightRect = new Rect(135, 198, 21, 22);
    private final Rect confirmActionRect = new Rect(345, 211, 21, 21);

    public NatureProfileScreen(PlayerNatureData natureData) {
        super(Component.translatable("screen.anankor.nature_profile.title"));
        this.primaryNature = natureData.primaryNature();
        if (this.primaryNature.isPresent()) {
            Nature n = this.primaryNature.get();
            this.selectedNatureIndex = n.ordinal();
            this.selectedAbilityIndex = abilityIndexForNature(n);
        } else {
            this.selectedNatureIndex = 0;
            this.selectedAbilityIndex = 0;
        }
    }

    @Override
    protected void init() {
        super.init();
        long now = System.nanoTime();
        if (this.startNanos == 0L) {
            this.startNanos = now;
            this.tabTransitionStartNanos = now;
            this.selectTransitionStartNanos = now;
        }
        updateTransform();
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
        int key = event.key();
        if (key == InputConstants.KEY_1) {
            selectTab(ArchiveTab.OVERVIEW);
            return true;
        }
        if (key == InputConstants.KEY_2) {
            selectTab(ArchiveTab.NATURES);
            return true;
        }
        if (key == InputConstants.KEY_3) {
            selectTab(ArchiveTab.ABILITIES);
            return true;
        }
        if (key == InputConstants.KEY_LEFT) {
            cycleSelection(-1);
            return true;
        }
        if (key == InputConstants.KEY_RIGHT) {
            cycleSelection(1);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.activeTab != ArchiveTab.OVERVIEW && Math.abs(scrollY) > 0.05) {
            cycleSelection(scrollY > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            updateTransform();
            double vx = (event.x() - this.originX) / this.uiScale;
            double vy = (event.y() - this.originY) / this.uiScale;

            if (this.closeRect.contains(vx, vy)) {
                playClickSound();
                onClose();
                return true;
            }
            if (this.tabOverviewRect.contains(vx, vy)) {
                selectTab(ArchiveTab.OVERVIEW);
                return true;
            }
            if (this.tabNaturesRect.contains(vx, vy)) {
                selectTab(ArchiveTab.NATURES);
                return true;
            }
            if (this.tabAbilitiesRect.contains(vx, vy)) {
                selectTab(ArchiveTab.ABILITIES);
                return true;
            }
            if (this.activeTab != ArchiveTab.OVERVIEW) {
                if (this.arrowLeftRect.contains(vx, vy)) {
                    cycleSelection(-1);
                    return true;
                }
                if (this.arrowRightRect.contains(vx, vy)) {
                    cycleSelection(1);
                    return true;
                }
            }
            if (this.confirmActionRect.contains(vx, vy)) {
                handleConfirmAction();
                return true;
            }
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Rendered manually in extractRenderState.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        updateTransform();
        long now = System.nanoTime();
        float elapsed = (now - this.startNanos) / 1_000_000_000.0F;
        float tabAlpha = easeOutCubic(Mth.clamp((now - this.tabTransitionStartNanos) / (TAB_TRANSITION_SECONDS * 1_000_000_000.0F), 0.0F, 1.0F));
        float selectProgress = easeOutCubic(Mth.clamp((now - this.selectTransitionStartNanos) / (SELECT_TRANSITION_SECONDS * 1_000_000_000.0F), 0.0F, 1.0F));

        graphics.fill(0, 0, this.width, this.height, COLOR_OBSIDIAN_BACKDROP);

        double vx = (mouseX - this.originX) / this.uiScale;
        double vy = (mouseY - this.originY) / this.uiScale;

        graphics.pose().pushMatrix();
        graphics.pose().translate(this.originX, this.originY);
        graphics.pose().scale(this.uiScale, this.uiScale);

        renderHeader(graphics, vx, vy);
        renderNavigationTabs(graphics, vx, vy);
        renderContentPanels(graphics, vx, vy, elapsed, tabAlpha, selectProgress);

        graphics.pose().popMatrix();

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void renderHeader(GuiGraphicsExtractor graphics, double vx, double vy) {
        ArchiveTextures.blit(graphics, ArchiveTextures.CORNER_BRACKET_LEFT, 4, 4, 22, 22);
        ArchiveTextures.blit(graphics, ArchiveTextures.HANGING_STAR_BANNER, 36, 2, 28, 39);
        ArchiveTextures.blit(graphics, ArchiveTextures.MOONLIT_ARCHIVE_BANNER, 71, 0, 248, 48);
        ArchiveTextures.blit(graphics, ArchiveTextures.HANGING_STAR_BANNER, 326, 2, 28, 39);

        // Subtle sky scrim behind title text to guarantee contrast over ruins
        graphics.fill(92, 10, 238, 38, 0x4408060E);
        graphics.centeredText(this.font, Component.translatable("screen.anankor.nature_profile.title"), 165, 13, COLOR_TITLE);
        graphics.centeredText(this.font, Component.translatable("screen.anankor.archive.subtitle"), 165, 26, COLOR_SUBTITLE);

        boolean closeHovered = this.closeRect.contains(vx, vy);
        ArchiveTextures.blit(
                graphics,
                ArchiveTextures.CONTROL_CLOSE,
                this.closeRect.x(),
                this.closeRect.y(),
                this.closeRect.w(),
                this.closeRect.h(),
                closeHovered ? COLOR_CONTROL_HOVER : 0xFFE5DFEE
        );
        if (closeHovered) {
            graphics.outline(this.closeRect.x() - 1, this.closeRect.y() - 1, this.closeRect.w() + 2, this.closeRect.h() + 2, COLOR_GOLD_TRIM);
        }
    }

    private void renderNavigationTabs(GuiGraphicsExtractor graphics, double vx, double vy) {
        renderNavTab(graphics, this.tabOverviewRect, ArchiveTab.OVERVIEW, ArchiveTextures.ICON_OVERVIEW, "screen.anankor.archive.tab.overview", vx, vy);
        renderNavTab(graphics, this.tabNaturesRect, ArchiveTab.NATURES, ArchiveTextures.ICON_NATURES, "screen.anankor.archive.tab.natures", vx, vy);
        renderNavTab(graphics, this.tabAbilitiesRect, ArchiveTab.ABILITIES, ArchiveTextures.ICON_ABILITIES, "screen.anankor.archive.tab.abilities", vx, vy);
    }

    private void renderNavTab(
            GuiGraphicsExtractor graphics,
            Rect rect,
            ArchiveTab tab,
            ArchiveTextures.TextureSpec icon,
            String key,
            double vx,
            double vy
    ) {
        boolean selected = (this.activeTab == tab);
        boolean hovered = rect.contains(vx, vy);
        ArchiveTextures.TextureSpec bg = selected
                ? ArchiveTextures.NAV_SELECTED
                : (hovered ? ArchiveTextures.NAV_HOVER : ArchiveTextures.NAV_NORMAL);

        ArchiveTextures.blit(graphics, bg, rect.x(), rect.y(), rect.w(), rect.h());
        ArchiveTextures.blit(graphics, icon, rect.x() + 10, rect.y() + 4, 15, 15);

        Component label = Component.translatable(key);
        int textColor = selected ? COLOR_TITLE : (hovered ? COLOR_GOLD_TRIM : COLOR_TEXT_PRIMARY);
        graphics.text(this.font, label, rect.x() + 29, rect.y() + 8, textColor, true);
    }

    private void renderContentPanels(
            GuiGraphicsExtractor graphics,
            double vx,
            double vy,
            float elapsed,
            float tabAlpha,
            float selectProgress
    ) {
        // Left fixed-aspect 1:1 Archive Showcase Frame (256x256 -> 162x162)
        ArchiveTextures.blit(graphics, ArchiveTextures.ARCHIVE_FRAME_256, 8, 82, 162, 162);
        // Right stacked info panels preserving aspect ratios (548x197 -> 200x72, 536x229 -> 200x85)
        ArchiveTextures.blit(graphics, ArchiveTextures.INFO_PANEL_WIDE, 180, 82, 200, 72);
        ArchiveTextures.blit(graphics, ArchiveTextures.INFO_PANEL_DETAIL, 180, 159, 200, 85);
        ArchiveTextures.blit(graphics, ArchiveTextures.CORNER_BRACKET_SMALL, 4, 229, 16, 15);
        ArchiveTextures.blit(graphics, ArchiveTextures.CORNER_BRACKET_RIGHT, 364, 224, 22, 22);

        switch (this.activeTab) {
            case OVERVIEW -> renderOverviewContent(graphics, vx, vy, elapsed, tabAlpha);
            case NATURES -> renderNaturesContent(graphics, vx, vy, elapsed, tabAlpha, selectProgress);
            case ABILITIES -> renderAbilitiesContent(graphics, vx, vy, elapsed, tabAlpha, selectProgress);
        }
    }

    private void renderOverviewContent(GuiGraphicsExtractor graphics, double vx, double vy, float elapsed, float tabAlpha) {
        int showcaseCx = 89;
        float contentAlpha = tabAlpha;

        if (this.primaryNature.isPresent()) {
            Nature attuned = this.primaryNature.get();
            renderNatureShowcase(graphics, attuned, showcaseCx, 137, 48, 50, true, elapsed, contentAlpha, 0.0F);
            ArchiveTextures.blit(graphics, ArchiveTextures.DIVIDER_GEM, showcaseCx - 58, 173, 116, 23);

            String natureUpper = Component.translatable(attuned.getTranslationKey()).getString().toUpperCase(Locale.ROOT);
            graphics.centeredText(this.font, natureUpper, showcaseCx, 200, withAlpha(natureAccentColor(attuned), contentAlpha));
            graphics.centeredText(this.font, Component.translatable("screen.anankor.archive.attuned_badge"), showcaseCx, 212, withAlpha(COLOR_AMETHYST, contentAlpha));
        } else {
            ArchiveTextures.blit(graphics, ArchiveTextures.DIVIDER_GEM, showcaseCx - 58, 173, 116, 23);
            graphics.centeredText(this.font, Component.translatable("screen.anankor.nature_profile.unassigned"), showcaseCx, 134, withAlpha(COLOR_TEXT_MUTED, contentAlpha));
            graphics.centeredText(this.font, Component.translatable("screen.anankor.archive.seek_awakening"), showcaseCx, 204, withAlpha(COLOR_TEXT_MUTED, contentAlpha));
        }

        // Right Top Panel: Attuned Nature & Live Flux Bar
        graphics.text(this.font, Component.translatable("screen.anankor.nature_profile.assigned_label"), 195, 94, withAlpha(COLOR_GOLD_TRIM, contentAlpha), true);
        if (this.primaryNature.isPresent()) {
            Nature attuned = this.primaryNature.get();
            graphics.text(this.font, Component.translatable(attuned.getTranslationKey()), 195, 106, withAlpha(natureAccentColor(attuned), contentAlpha), true);
        } else {
            graphics.text(this.font, Component.translatable("screen.anankor.nature_profile.unassigned"), 195, 106, withAlpha(COLOR_TEXT_MUTED, contentAlpha), true);
        }

        float currentFlux = 0.0F;
        float maxFlux = 100.0F;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            PlayerFluxData flux = FluxApi.getData(mc.player);
            currentFlux = flux.currentFlux();
            maxFlux = Math.max(1.0F, flux.maxFlux());
        }

        Component fluxLabel = Component.translatable(
                "screen.anankor.archive.flux_format",
                String.format(Locale.ROOT, "%.0f", currentFlux),
                String.format(Locale.ROOT, "%.0f", maxFlux)
        );
        graphics.text(this.font, fluxLabel, 195, 121, withAlpha(COLOR_TEXT_PRIMARY, contentAlpha), true);

        int barX = 195;
        int barY = 133;
        int barW = 166;
        int barH = 6;
        graphics.fill(barX - 1, barY - 1, barX + barW + 1, barY + barH + 1, withAlpha(0xFF0A0810, contentAlpha));
        graphics.fill(barX, barY, barX + barW, barY + barH, withAlpha(0xFF1C1726, contentAlpha));
        int fillW = Mth.clamp(Math.round((currentFlux / maxFlux) * barW), 0, barW);
        int barColor = this.primaryNature.map(NatureProfileScreen::natureAccentColor).orElse(0xFF9F92B8);
        if (fillW > 0) {
            graphics.fill(barX, barY, barX + fillW, barY + barH, withAlpha(barColor, contentAlpha));
        }

        // Right Bottom Panel: Compendium Summary & Quick Navigation
        graphics.text(this.font, Component.translatable("screen.anankor.archive.compendium_summary"), 195, 171, withAlpha(COLOR_GOLD_TRIM, contentAlpha), true);
        ArchiveTextures.blit(graphics, ArchiveTextures.DIVIDER_PLAIN_GEM, 195, 180, 112, 20);

        String archiveKey = NatureKeyMappings.OPEN_NATURE_PROFILE.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
        if (this.primaryNature.isPresent()) {
            AbilityEntry ownAbility = ABILITIES.get(abilityIndexForNature(this.primaryNature.get()));
            String castKey = ownAbility.keyMapping().get().getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
            Component sigLine = Component.translatable(
                    "screen.anankor.archive.signature_line",
                    Component.translatable(ownAbility.nameKey()),
                    castKey
            );
            graphics.text(this.font, sigLine, 195, 201, withAlpha(COLOR_TEXT_PRIMARY, contentAlpha), true);
            graphics.text(this.font, ownAbility.stats(), 195, 213, withAlpha(COLOR_SUBTITLE, contentAlpha), true);
        } else {
            graphics.text(this.font, Component.translatable("screen.anankor.archive.open_hint", archiveKey), 195, 202, withAlpha(COLOR_TEXT_PRIMARY, contentAlpha), true);
            graphics.text(this.font, Component.translatable("screen.anankor.archive.compendium_count"), 195, 214, withAlpha(COLOR_TEXT_MUTED, contentAlpha), true);
        }

        Component actionLabel = Component.translatable(this.primaryNature.isPresent()
                ? "screen.anankor.archive.action.abilities"
                : "screen.anankor.archive.action.natures");
        renderConfirmControl(graphics, vx, vy, actionLabel);
    }

    private void renderNaturesContent(
            GuiGraphicsExtractor graphics,
            double vx,
            double vy,
            float elapsed,
            float tabAlpha,
            float selectProgress
    ) {
        Nature[] allNatures = Nature.values();
        int idx = Math.floorMod(this.selectedNatureIndex, allNatures.length);
        Nature selected = allNatures[idx];
        boolean isAttuned = this.primaryNature.isPresent() && this.primaryNature.get() == selected;

        float contentAlpha = Math.min(tabAlpha, selectProgress);
        float slideOffset = this.selectSlideDirection * 4.5F * (1.0F - selectProgress);

        int showcaseCx = 89;
        renderNatureShowcase(graphics, selected, showcaseCx, 137, 48, 50, isAttuned, elapsed, contentAlpha, slideOffset);
        ArchiveTextures.blit(graphics, ArchiveTextures.DIVIDER_GEM, showcaseCx - 58, 171, 116, 23);

        renderCycleControls(graphics, vx, vy);
        String nameUpper = Component.translatable(selected.getTranslationKey()).getString().toUpperCase(Locale.ROOT);
        graphics.centeredText(this.font, nameUpper, showcaseCx, 198, withAlpha(natureAccentColor(selected), contentAlpha));
        graphics.centeredText(
                this.font,
                Component.translatable("screen.anankor.archive.index_format", idx + 1, allNatures.length),
                showcaseCx,
                210,
                withAlpha(COLOR_TEXT_MUTED, contentAlpha)
        );

        // Right Top Panel
        graphics.text(this.font, Component.translatable(selected.getTranslationKey()), 195, 94, withAlpha(natureAccentColor(selected), contentAlpha), true);
        if (isAttuned) {
            ArchiveTextures.blit(graphics, ArchiveTextures.BADGE_ATTUNED, 351, 91, 15, 15);
            graphics.text(this.font, Component.translatable("screen.anankor.archive.your_attuned_nature"), 195, 107, withAlpha(COLOR_AMETHYST, contentAlpha), true);
        } else {
            graphics.text(this.font, Component.translatable("screen.anankor.archive.nature." + selected.getId() + ".affinity"), 195, 107, withAlpha(COLOR_SUBTITLE, contentAlpha), true);
        }
        ArchiveTextures.blit(graphics, ArchiveTextures.DIVIDER_PLAIN_GEM, 195, 122, 112, 20);

        // Right Bottom Panel
        Component desc = Component.translatable("screen.anankor.archive.nature." + selected.getId() + ".desc");
        drawWrappedText(graphics, desc, 195, 171, 168, 3, withAlpha(COLOR_TEXT_PRIMARY, contentAlpha));
        graphics.fill(195, 205, 365, 206, 0x44584878);

        AbilityEntry paired = ABILITIES.get(abilityIndexForNature(selected));
        Component linkLine = Component.translatable("screen.anankor.archive.ability_link", Component.translatable(paired.nameKey()));
        graphics.text(this.font, linkLine, 195, 217, withAlpha(COLOR_GOLD_TRIM, contentAlpha), true);
        renderConfirmControl(graphics, vx, vy, Component.translatable("screen.anankor.archive.action.inspect_ability"));
    }

    private void renderAbilitiesContent(
            GuiGraphicsExtractor graphics,
            double vx,
            double vy,
            float elapsed,
            float tabAlpha,
            float selectProgress
    ) {
        int idx = Math.floorMod(this.selectedAbilityIndex, ABILITIES.size());
        AbilityEntry ability = ABILITIES.get(idx);
        Nature reqNature = ability.nature();
        boolean usable = this.primaryNature.isPresent() && this.primaryNature.get() == reqNature;

        float contentAlpha = Math.min(tabAlpha, selectProgress);
        float slideOffset = this.selectSlideDirection * 4.5F * (1.0F - selectProgress);

        int showcaseCx = 89;
        renderNatureShowcase(graphics, reqNature, showcaseCx, 137, 44, 46, usable, elapsed, contentAlpha, slideOffset);
        ArchiveTextures.blit(graphics, ArchiveTextures.DIVIDER_GEM, showcaseCx - 58, 171, 116, 23);

        renderCycleControls(graphics, vx, vy);
        Component abilityName = Component.translatable(ability.nameKey());
        graphics.centeredText(this.font, abilityName, showcaseCx, 198, withAlpha(natureAccentColor(reqNature), contentAlpha));
        graphics.centeredText(
                this.font,
                Component.translatable("screen.anankor.archive.index_format", idx + 1, ABILITIES.size()),
                showcaseCx,
                210,
                withAlpha(COLOR_TEXT_MUTED, contentAlpha)
        );

        // Right Top Panel
        String boundKey = ability.keyMapping().get().getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
        graphics.text(this.font, abilityName, 195, 93, withAlpha(natureAccentColor(reqNature), contentAlpha), true);
        graphics.text(
                this.font,
                Component.translatable("screen.anankor.archive.ability.key_line", boundKey, Component.translatable(reqNature.getTranslationKey())),
                195,
                106,
                withAlpha(COLOR_TEXT_PRIMARY, contentAlpha),
                true
        );
        graphics.text(this.font, ability.stats(), 195, 119, withAlpha(COLOR_GOLD_TRIM, contentAlpha), true);
        if (usable) {
            ArchiveTextures.blit(graphics, ArchiveTextures.BADGE_ATTUNED, 351, 91, 15, 15);
            graphics.text(this.font, Component.translatable("screen.anankor.archive.ability.attuned_available"), 195, 132, withAlpha(COLOR_AMETHYST, contentAlpha), true);
        } else {
            graphics.text(
                    this.font,
                    Component.translatable("screen.anankor.archive.ability.requires_nature", Component.translatable(reqNature.getTranslationKey())),
                    195,
                    132,
                    withAlpha(COLOR_TEXT_MUTED, contentAlpha),
                    true
            );
        }

        // Right Bottom Panel
        drawWrappedText(graphics, ability.description(), 195, 171, 168, 3, withAlpha(COLOR_TEXT_PRIMARY, contentAlpha));
        graphics.fill(195, 205, 365, 206, 0x44584878);

        Component natureAction = Component.translatable("screen.anankor.archive.action.view_nature");
        graphics.text(this.font, natureAction, 195, 217, withAlpha(COLOR_SUBTITLE, contentAlpha), true);
        renderConfirmControl(graphics, vx, vy, natureAction);
    }

    /**
     * Renders the 4-layer showcase inside the clipped archive frame:
     * 1) existing Nature environmental artwork, 2) subtle Nature-specific animated elements,
     * 3) untinted Nature crest tile in foreground, and 4) attuned badge when applicable.
     */
    private void renderNatureShowcase(
            GuiGraphicsExtractor graphics,
            Nature nature,
            int cx,
            int cy,
            int drawW,
            int drawH,
            boolean showAttunedBadge,
            float elapsed,
            float contentAlpha,
            float slideOffset
    ) {
        final int envX = 27;
        final int envY = 102;
        final int envW = 126;
        final int envH = 71;

        graphics.enableScissor(envX, envY, envX + envW, envY + envH);

        int bgTint = withAlpha(0xFFFFFFFF, contentAlpha);
        float offsetX = slideOffset;
        float offsetY = 0.0F;

        // 1. Environmental background + 2. Subtle Nature-specific environmental motion
        switch (nature) {
            case FIRE -> {
                ArchiveTextures.blit(graphics, ArchiveTextures.ENV_FIRE_SKY, envX, envY, envW, envH, bgTint);
                ArchiveTextures.blit(graphics, ArchiveTextures.ENV_FIRE_CLIFFS, envX, envY, envW, envH, bgTint);

                float lavaV = (elapsed * 14.0F) % 64.0F;
                int lavaColor = withAlpha(0xB8FFFFFF, contentAlpha);
                ArchiveTextures.blitRegion(graphics, ArchiveTextures.ENV_FIRE_LAVA, envX + 18, envY + 21, 0.0F, lavaV, 4, 24, 16, 32, lavaColor);
                ArchiveTextures.blitRegion(graphics, ArchiveTextures.ENV_FIRE_LAVA, envX + 104, envY + 19, 0.0F, lavaV, 4, 25, 16, 32, lavaColor);

                float heatPulse = 0.65F + 0.35F * Mth.sin(elapsed * 3.4F);
                graphics.fill(envX, envY + 26, envX + envW, envY + envH, withAlpha(0x18FF6E12, heatPulse * contentAlpha));
                for (int i = 0; i < 6; i++) {
                    float cycle = ((elapsed * (0.28F + (i % 3) * 0.08F)) + i * 0.17F) % 1.0F;
                    float ex = envX + 12.0F + ((i * 21) % 102) + Mth.sin(elapsed * 2.4F + i) * 2.5F;
                    float ey = (envY + envH - 3.0F) - cycle * (envH - 8.0F);
                    float fade = Mth.sin(cycle * (float) Math.PI) * 0.85F * contentAlpha;
                    int emberColor = (i % 3 == 0) ? 0xFFFFD166 : (i % 3 == 1 ? 0xFFFF8811 : 0xFFE85D04);
                    int size = (i % 2 == 0) ? 2 : 1;
                    graphics.fill(Math.round(ex), Math.round(ey), Math.round(ex) + size, Math.round(ey) + size, withAlpha(emberColor, fade));
                }
            }
            case WATER -> {
                ArchiveTextures.blit(graphics, ArchiveTextures.ENV_WATER_TRENCH, envX, envY, envW, envH, bgTint);
                ArchiveTextures.blit(graphics, ArchiveTextures.ENV_WATER_MONUMENT, envX, envY, envW, envH, bgTint);

                float flowV = (elapsed * 10.0F) % 64.0F;
                int flowColor = withAlpha(0x40FFFFFF, contentAlpha);
                ArchiveTextures.blitRegion(graphics, ArchiveTextures.ENV_WATER_FLOW, envX + 8, envY + 2, 0.0F, flowV, 8, 34, 16, 40, flowColor);
                ArchiveTextures.blitRegion(graphics, ArchiveTextures.ENV_WATER_FLOW, envX + envW - 18, envY + 4, 0.0F, flowV, 8, 30, 16, 40, flowColor);

                offsetX += Mth.sin(elapsed * 1.25F) * 0.9F;
                offsetY += Mth.cos(elapsed * 0.85F) * 0.5F;

                for (int i = 0; i < 3; i++) {
                    float streamX = envX + (((elapsed * (14.0F + i * 5.0F)) + i * 42.0F) % (envW + 24.0F)) - 24.0F;
                    int bandY = envY + 10 + i * 19;
                    graphics.fill(Math.round(streamX), bandY, Math.round(streamX) + 26, bandY + 1, withAlpha(0x2867E8F9, contentAlpha));
                }
                for (int i = 0; i < 5; i++) {
                    float cycle = ((elapsed * 0.24F) + i * 0.21F) % 1.0F;
                    float bx = envX + 16.0F + i * 23.0F + Mth.sin(elapsed * 1.8F + i) * 1.8F;
                    float by = (envY + envH - 4.0F) - cycle * (envH - 12.0F);
                    graphics.fill(Math.round(bx), Math.round(by), Math.round(bx) + 1, Math.round(by) + 1, withAlpha(0xFF9BE7FF, Mth.sin(cycle * (float) Math.PI) * 0.72F * contentAlpha));
                }
            }
            case EARTH -> {
                ArchiveTextures.blit(graphics, ArchiveTextures.ENV_EARTH_CAVERN, envX, envY, envW, envH, bgTint);
                ArchiveTextures.blit(graphics, ArchiveTextures.ENV_EARTH_STRATA, envX, envY, envW, envH, bgTint);

                for (int i = 0; i < 5; i++) {
                    float glint = 0.25F + 0.75F * Math.max(0.0F, Mth.sin(elapsed * 1.3F + i * 1.4F));
                    int gx = envX + 14 + ((i * 25) % 98);
                    int gy = envY + ((i % 2 == 0) ? 10 : envH - 14);
                    int color = (i % 2 == 0) ? 0xFF86EFAC : 0xFFD9B779;
                    graphics.fill(gx, gy, gx + 2, gy + 2, withAlpha(color, glint * 0.65F * contentAlpha));
                }
                for (int i = 0; i < 4; i++) {
                    float dx = envX + 18.0F + ((i * 29) % 90) + Mth.sin(elapsed * 0.65F + i) * 3.0F;
                    float dy = envY + 22.0F + ((elapsed * 5.0F + i * 11.0F) % 36.0F);
                    graphics.fill(Math.round(dx), Math.round(dy), Math.round(dx) + 1, Math.round(dy) + 1, withAlpha(0xFFA8A59C, 0.50F * contentAlpha));
                }
            }
            case SPACE -> {
                ArchiveTextures.blit(graphics, ArchiveTextures.ENV_SPACE_COSMOS, envX, envY, envW, envH, bgTint);
                blitRotatedCentered(graphics, ArchiveTextures.ENV_SPACE_VORTEX, cx, cy, 74, 74, elapsed * 0.12F, withAlpha(0x3CFFFFFF, contentAlpha));

                offsetX += Mth.cos(elapsed * 0.80F) * 0.8F;
                offsetY += Mth.sin(elapsed * 0.80F) * 0.8F;

                for (int i = 0; i < 6; i++) {
                    float twinkle = 0.30F + 0.70F * Math.max(0.0F, Mth.sin(elapsed * (1.4F + (i % 3) * 0.4F) + i * 1.3F));
                    int sx = envX + 10 + ((i * 23) % 106);
                    int sy = envY + 8 + ((i * 17) % 52);
                    graphics.fill(sx, sy, sx + 1, sy + 1, withAlpha(0xFFE8F2FA, twinkle * 0.75F * contentAlpha));
                }
                for (int i = 0; i < 3; i++) {
                    double angle = elapsed * (0.55 + i * 0.15) + i * (Math.PI * 2.0 / 3.0);
                    float ox = cx + (float) Math.cos(angle) * 44.0F;
                    float oy = cy + (float) Math.sin(angle) * 24.0F;
                    int orbitColor = (i == 0) ? 0xFFA9CDEB : (i == 1 ? 0xFF72D7EE : 0xFFE8F2FA);
                    float orbitFade = (0.45F + 0.45F * (float) Math.sin(angle)) * contentAlpha;
                    graphics.fill(Math.round(ox), Math.round(oy), Math.round(ox) + 2, Math.round(oy) + 2, withAlpha(orbitColor, orbitFade));
                }
            }
            case ELECTRICITY -> {
                ArchiveTextures.blit(graphics, ArchiveTextures.ENV_ELEC_RIDGE, envX, envY, envW, envH, bgTint);

                float cloudScroll = (elapsed * 7.0F) % envW;
                int cx0 = envX - Math.round(cloudScroll);
                ArchiveTextures.blit(graphics, ArchiveTextures.ENV_ELEC_CLOUDS, cx0, envY, envW, 25, withAlpha(0xE8FFFFFF, contentAlpha));
                ArchiveTextures.blit(graphics, ArchiveTextures.ENV_ELEC_CLOUDS, cx0 + envW, envY, envW, 25, withAlpha(0xE8FFFFFF, contentAlpha));

                long step = (long) Math.floor(elapsed * 7.0F);
                long hash = mixHash(step);
                if ((hash & 7L) == 1L || (hash & 7L) == 5L) {
                    graphics.fill(envX, envY, envX + envW, envY + envH, withAlpha(0x18A9DDF7, contentAlpha));
                    int sx = envX + 14 + (int) ((hash >>> 3) % 76);
                    int sy = envY + 12 + (int) ((hash >>> 9) % 18);
                    int len = 10 + (int) ((hash >>> 13) % 8);
                    int color = ((hash & 8L) == 0L) ? 0xFFC084FC : 0xFFE879F9;
                    graphics.fill(sx, sy, sx + len, sy + 1, withAlpha(color, 0.85F * contentAlpha));
                    graphics.fill(sx + len / 2, sy, sx + len / 2 + 1, sy + 8, withAlpha(0xFFF7FBFF, 0.82F * contentAlpha));
                }
            }
            case LIGHT -> {
                ArchiveTextures.blit(graphics, ArchiveTextures.ENV_LIGHT_CATHEDRAL, envX, envY, envW, envH, bgTint);
                blitRotatedCentered(graphics, ArchiveTextures.ENV_LIGHT_ROSE, cx, cy, 72, 72, elapsed * 0.05F, withAlpha(0x36FFFFFF, contentAlpha));

                float solarPulse = 0.55F + 0.45F * Mth.sin(elapsed * 1.4F);
                graphics.fill(envX + 10, envY + 10, envX + 24, envY + 56, withAlpha(0x1EFFFDF4, solarPulse * contentAlpha));
                graphics.fill(envX + envW - 24, envY + 10, envX + envW - 10, envY + 56, withAlpha(0x1EFFF0B5, solarPulse * contentAlpha));
                graphics.fill(cx - 32, cy - 28, cx + 32, cy + 28, withAlpha(0x18FFD76A, solarPulse * contentAlpha));
                for (int i = 0; i < 4; i++) {
                    float twinkle = 0.30F + 0.70F * Math.max(0.0F, Mth.sin(elapsed * 2.1F + i * 1.57F));
                    int rx = envX + 14 + ((i * 31) % 98);
                    int ry = envY + envH - 12 + (i % 2) * 4;
                    graphics.fill(rx, ry, rx + 2, ry + 1, withAlpha(0xFFC5E8F7, twinkle * 0.80F * contentAlpha));
                }
            }
            case DARK -> {
                ArchiveTextures.blit(graphics, ArchiveTextures.ENV_DARK_ABYSS, envX, envY, envW, envH, bgTint);
                ArchiveTextures.blit(graphics, ArchiveTextures.ENV_DARK_BRIDGE, envX, envY, envW, envH, bgTint);
                blitRotatedCentered(graphics, ArchiveTextures.ENV_DARK_ECLIPSE, cx, cy, 60, 60, -elapsed * 0.04F, withAlpha(0x46FFFFFF, contentAlpha));

                float shadowDrift = Mth.sin(elapsed * 0.65F) * 8.0F;
                graphics.fill(envX + 4 + Math.round(shadowDrift), envY, envX + 30 + Math.round(shadowDrift), envY + envH, withAlpha(0x48100D18, contentAlpha));
                graphics.fill(envX + envW - 30 - Math.round(shadowDrift), envY, envX + envW - 4 - Math.round(shadowDrift), envY + envH, withAlpha(0x3C38204F, contentAlpha));
                graphics.fill(envX, envY + envH - 14, envX + envW, envY + envH, withAlpha(0x1AA982C9, contentAlpha));

                for (int i = 0; i < 4; i++) {
                    float cycle = ((elapsed * 0.19F) + i * 0.25F) % 1.0F;
                    float wx = envX + 12.0F + ((i * 31) % 102);
                    float wy = envY + 8.0F + cycle * (envH - 16.0F);
                    int wispColor = (i % 2 == 0) ? 0xFFA982C9 : 0xFFD7CBE3;
                    graphics.fill(Math.round(wx), Math.round(wy), Math.round(wx) + 1, Math.round(wy) + 1, withAlpha(wispColor, Mth.sin(cycle * (float) Math.PI) * 0.58F * contentAlpha));
                }
            }
        }

        // Subtle recessed inner shadow along showcase perimeter for crisp depth & foreground readability
        graphics.fill(envX, envY, envX + envW, envY + 3, withAlpha(0x5508060D, contentAlpha));
        graphics.fill(envX, envY + envH - 4, envX + envW, envY + envH, withAlpha(0x6608060D, contentAlpha));
        graphics.fill(envX, envY, envX + 2, envY + envH, withAlpha(0x4408060D, contentAlpha));
        graphics.fill(envX + envW - 2, envY, envX + envW, envY + envH, withAlpha(0x4408060D, contentAlpha));

        // 3. Foreground untinted Nature emblem tile + crisp separation shadow
        int drawX = Math.round(cx - drawW * 0.5F + offsetX);
        int drawY = Math.round(cy - drawH * 0.5F + offsetY);
        graphics.fill(drawX - 1, drawY - 1, drawX + drawW + 1, drawY + drawH + 1, withAlpha(0x7008060D, contentAlpha));
        ArchiveTextures.blit(graphics, ArchiveTextures.emblemFor(nature), drawX, drawY, drawW, drawH, 0xFFFFFFFF);

        // 4. Attuned badge when appropriate
        if (showAttunedBadge) {
            ArchiveTextures.blit(graphics, ArchiveTextures.BADGE_ATTUNED, Math.round(cx + drawW * 0.34F + offsetX), Math.round(cy - drawH * 0.54F + offsetY), 15, 15);
        }

        graphics.disableScissor();
    }

    private static void blitRotatedCentered(
            GuiGraphicsExtractor graphics,
            ArchiveTextures.TextureSpec spec,
            int cx,
            int cy,
            int drawW,
            int drawH,
            float rotRad,
            int color
    ) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(cx, cy);
        if (rotRad != 0.0F) {
            graphics.pose().rotate(rotRad);
        }
        ArchiveTextures.blit(graphics, spec, -drawW / 2, -drawH / 2, drawW, drawH, color);
        graphics.pose().popMatrix();
    }

    private void renderCycleControls(GuiGraphicsExtractor graphics, double vx, double vy) {
        boolean leftHover = this.arrowLeftRect.contains(vx, vy);
        boolean rightHover = this.arrowRightRect.contains(vx, vy);

        ArchiveTextures.blit(
                graphics,
                ArchiveTextures.CONTROL_ARROW_LEFT,
                this.arrowLeftRect.x(), this.arrowLeftRect.y(),
                this.arrowLeftRect.w(), this.arrowLeftRect.h(),
                leftHover ? COLOR_CONTROL_HOVER : 0xFFE5DFEE
        );
        ArchiveTextures.blit(
                graphics,
                ArchiveTextures.CONTROL_ARROW_RIGHT,
                this.arrowRightRect.x(), this.arrowRightRect.y(),
                this.arrowRightRect.w(), this.arrowRightRect.h(),
                rightHover ? COLOR_CONTROL_HOVER : 0xFFE5DFEE
        );
        if (leftHover) {
            graphics.outline(this.arrowLeftRect.x() - 1, this.arrowLeftRect.y() - 1, this.arrowLeftRect.w() + 2, this.arrowLeftRect.h() + 2, COLOR_GOLD_TRIM);
        }
        if (rightHover) {
            graphics.outline(this.arrowRightRect.x() - 1, this.arrowRightRect.y() - 1, this.arrowRightRect.w() + 2, this.arrowRightRect.h() + 2, COLOR_GOLD_TRIM);
        }
    }

    private void renderConfirmControl(GuiGraphicsExtractor graphics, double vx, double vy, Component actionLabel) {
        boolean hovered = this.confirmActionRect.contains(vx, vy);
        ArchiveTextures.blit(
                graphics,
                ArchiveTextures.CONTROL_CONFIRM,
                this.confirmActionRect.x(), this.confirmActionRect.y(),
                this.confirmActionRect.w(), this.confirmActionRect.h(),
                hovered ? COLOR_CONTROL_HOVER : 0xFFE5DFEE
        );
        if (hovered) {
            graphics.outline(this.confirmActionRect.x() - 1, this.confirmActionRect.y() - 1, this.confirmActionRect.w() + 2, this.confirmActionRect.h() + 2, COLOR_GOLD_TRIM);
            int labelW = this.font.width(actionLabel);
            graphics.text(this.font, actionLabel, this.confirmActionRect.x() - labelW - 5, this.confirmActionRect.y() + 6, COLOR_GOLD_TRIM, true);
        }
    }

    private void drawWrappedText(GuiGraphicsExtractor graphics, Component text, int x, int y, int maxWidth, int maxLines, int color) {
        List<FormattedCharSequence> lines = this.font.split(text, maxWidth);
        int count = Math.min(maxLines, lines.size());
        for (int i = 0; i < count; i++) {
            graphics.text(this.font, lines.get(i), x, y + i * 10, color, true);
        }
    }

    private void selectTab(ArchiveTab tab) {
        if (this.activeTab != tab) {
            playClickSound();
            this.activeTab = tab;
            long now = System.nanoTime();
            this.tabTransitionStartNanos = now;
            this.selectTransitionStartNanos = now;
            this.selectSlideDirection = 0;
        }
    }

    private void cycleSelection(int delta) {
        playClickSound();
        this.selectSlideDirection = Integer.compare(delta, 0);
        this.selectTransitionStartNanos = System.nanoTime();
        if (this.activeTab == ArchiveTab.NATURES) {
            this.selectedNatureIndex = Math.floorMod(this.selectedNatureIndex + delta, Nature.values().length);
        } else if (this.activeTab == ArchiveTab.ABILITIES) {
            this.selectedAbilityIndex = Math.floorMod(this.selectedAbilityIndex + delta, ABILITIES.size());
        }
    }

    private void handleConfirmAction() {
        playClickSound();
        long now = System.nanoTime();
        this.tabTransitionStartNanos = now;
        this.selectTransitionStartNanos = now;
        this.selectSlideDirection = 0;
        switch (this.activeTab) {
            case OVERVIEW -> {
                if (this.primaryNature.isPresent()) {
                    this.selectedAbilityIndex = abilityIndexForNature(this.primaryNature.get());
                    this.activeTab = ArchiveTab.ABILITIES;
                } else {
                    this.activeTab = ArchiveTab.NATURES;
                }
            }
            case NATURES -> {
                Nature selected = Nature.values()[Math.floorMod(this.selectedNatureIndex, Nature.values().length)];
                this.selectedAbilityIndex = abilityIndexForNature(selected);
                this.activeTab = ArchiveTab.ABILITIES;
            }
            case ABILITIES -> {
                AbilityEntry ability = ABILITIES.get(Math.floorMod(this.selectedAbilityIndex, ABILITIES.size()));
                this.selectedNatureIndex = ability.nature().ordinal();
                this.activeTab = ArchiveTab.NATURES;
            }
        }
    }

    private void updateTransform() {
        float scaleX = (this.width - 12.0F) / CANVAS_WIDTH;
        float scaleY = (this.height - 10.0F) / CANVAS_HEIGHT;
        this.uiScale = Mth.clamp(Math.min(1.0F, Math.min(scaleX, scaleY)), 0.55F, 1.0F);
        this.originX = Math.round((this.width - CANVAS_WIDTH * this.uiScale) * 0.5F);
        this.originY = Math.round((this.height - CANVAS_HEIGHT * this.uiScale) * 0.5F);
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0F - t;
        return 1.0F - inv * inv * inv;
    }

    private static int withAlpha(int argb, float alphaMultiplier) {
        int baseA = (argb >>> 24) & 0xFF;
        int scaledA = Mth.clamp(Math.round(baseA * Mth.clamp(alphaMultiplier, 0.0F, 1.0F)), 0, 255);
        return ARGB.color(scaledA, (argb >>> 16) & 0xFF, (argb >>> 8) & 0xFF, argb & 0xFF);
    }

    private static long mixHash(long x) {
        long z = x * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    private static String fmtNum(double val) {
        if (Math.abs(val - Math.rint(val)) < 1.0E-4) {
            return Long.toString(Math.round(val));
        }
        return String.format(Locale.ROOT, "%.1f", val);
    }

    private static String fmtSec(int ticks) {
        return fmtNum(ticks / 20.0);
    }

    private static void playClickSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private static int abilityIndexForNature(Nature nature) {
        for (int i = 0; i < ABILITIES.size(); i++) {
            if (ABILITIES.get(i).nature() == nature) {
                return i;
            }
        }
        return 0;
    }

    private static int natureAccentColor(Nature nature) {
        return switch (nature) {
            case FIRE -> 0xFFFFB703;
            case WATER -> 0xFF67E8F9;
            case EARTH -> 0xFFC8A96E;
            case SPACE -> 0xFFA9CDEB;
            case ELECTRICITY -> 0xFFC084FC;
            case LIGHT -> 0xFFFFE58F;
            case DARK -> 0xFFC4A5E5;
        };
    }

    private enum ArchiveTab {
        OVERVIEW,
        NATURES,
        ABILITIES
    }

    private record Rect(int x, int y, int w, int h) {
        boolean contains(double px, double py) {
            return px >= this.x && px < this.x + this.w && py >= this.y && py < this.y + this.h;
        }
    }

    @FunctionalInterface
    private interface KeySupplier {
        KeyMapping get();
    }

    private record AbilityEntry(
            Nature nature,
            KeySupplier keyMapping,
            String nameKey,
            Component stats,
            Component description
    ) {
    }
}
