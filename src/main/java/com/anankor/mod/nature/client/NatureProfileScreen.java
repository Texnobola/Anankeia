package com.anankor.mod.nature.client;

import com.anankor.mod.ability.ChainLightningAbility;
import com.anankor.mod.ability.CursebrandAbility;
import com.anankor.mod.ability.FireballAbility;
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
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * In-game Anankor Nature Archive menu built around the archive_ui texture pack.
 * Features Overview, Natures, and Abilities tabs with fixed-aspect panels, live Flux/Nature
 * synchronization, live KeyMapping labels, and untinted framed Nature emblems.
 */
public class NatureProfileScreen extends Screen {
    private static final int CANVAS_WIDTH = 390;
    private static final int CANVAS_HEIGHT = 248;

    private static final int COLOR_OBSIDIAN_BACKDROP = 0xB809070F;
    private static final int COLOR_TITLE = 0xFFF3EBFF;
    private static final int COLOR_SUBTITLE = 0xFFB8A6CF;
    private static final int COLOR_TEXT_PRIMARY = 0xFFEAE3F5;
    private static final int COLOR_TEXT_MUTED = 0xFF9F92B8;
    private static final int COLOR_GOLD_TRIM = 0xFFE8C468;
    private static final int COLOR_AMETHYST = 0xFFC09BE8;
    private static final int COLOR_CONTROL_HOVER = 0xFFFDF4E0;

    private static final List<AbilityEntry> ABILITIES = List.of(
            new AbilityEntry(
                    "Fireball", Nature.FIRE, () -> AbilityKeyMappings.CAST_FIREBALL,
                    String.format(Locale.ROOT, "%.0f Flux | %.1fs CD | 18m Projectile", FireballAbility.FLUX_COST, FireballAbility.COOLDOWN_TICKS / 20.0F),
                    "screen.anankor.archive.ability.fireball.desc",
                    "Hurls a blazing bolt that deals direct fire impact damage and triggers a searing AoE ignition on hit."
            ),
            new AbilityEntry(
                    "Water Whip", Nature.WATER, () -> WaterWhipKeyMappings.CAST_WATER_WHIP,
                    String.format(Locale.ROOT, "%.0f Flux | %.1fs CD | %.1fm Sweep", WaterWhipAbility.FLUX_COST, WaterWhipAbility.COOLDOWN_TICKS / 20.0F, WaterWhipAbility.RANGE),
                    "screen.anankor.archive.ability.water_whip.desc",
                    String.format(Locale.ROOT, "Sweeps a wide pressurized water lash dealing %.0f HP damage with knockback and %.1fs Slowness I.", WaterWhipAbility.DAMAGE, WaterWhipAbility.SLOW_DURATION_TICKS / 20.0F)
            ),
            new AbilityEntry(
                    "Stone Guard", Nature.EARTH, () -> StoneGuardKeyMappings.CAST_STONE_GUARD,
                    String.format(Locale.ROOT, "%.0f Flux | %.1fs CD | %.1fs Buff", StoneGuardAbility.FLUX_COST, StoneGuardAbility.COOLDOWN_TICKS / 20.0F, StoneGuardAbility.DURATION_TICKS / 20.0F),
                    "screen.anankor.archive.ability.stone_guard.desc",
                    String.format(Locale.ROOT, "Raises orbiting slate plates around the caster, reducing incoming damage by %.0f%% for %.1fs.", StoneGuardAbility.DAMAGE_REDUCTION * 100.0F, StoneGuardAbility.DURATION_TICKS / 20.0F)
            ),
            new AbilityEntry(
                    "Rift Step", Nature.SPACE, () -> RiftStepKeyMappings.CAST_RIFT_STEP,
                    String.format(Locale.ROOT, "%.0f Flux | %.1fs CD | %.0fm Warp", RiftStepAbility.FLUX_COST, RiftStepAbility.COOLDOWN_TICKS / 20.0F, RiftStepAbility.MAX_TELEPORT_DISTANCE),
                    "screen.anankor.archive.ability.rift_step.desc",
                    String.format(Locale.ROOT, "Opens paired astral portals to safely blink up to %.0f blocks along your line of sight.", RiftStepAbility.MAX_TELEPORT_DISTANCE)
            ),
            new AbilityEntry(
                    "Chain Lightning", Nature.ELECTRICITY, () -> ChainLightningKeyMappings.CAST_CHAIN_LIGHTNING,
                    String.format(Locale.ROOT, "%.0f Flux | %.1fs CD | %d Targets", ChainLightningAbility.FLUX_COST, ChainLightningAbility.COOLDOWN_TICKS / 20.0F, ChainLightningAbility.MAX_TARGETS),
                    "screen.anankor.archive.ability.chain_lightning.desc",
                    String.format(Locale.ROOT, "Strikes an aimed target for %.0f HP then arcs to nearby foes (%.0f HP) with brief Slowness disruption.", ChainLightningAbility.INITIAL_DAMAGE, ChainLightningAbility.CHAIN_DAMAGE)
            ),
            new AbilityEntry(
                    "Radiant Lance", Nature.LIGHT, () -> RadiantLanceKeyMappings.CAST_RADIANT_LANCE,
                    String.format(Locale.ROOT, "%.1f/t Flux | %.1fs CD | %.0fm Beam", RadiantLanceAbility.FLUX_PER_CHARGE_TICK, RadiantLanceAbility.COOLDOWN_TICKS / 20.0F, RadiantLanceAbility.MAX_RANGE),
                    "screen.anankor.archive.ability.radiant_lance.desc",
                    String.format(Locale.ROOT, "Hold to charge condensed sunlight (0.5-3.0s). Releases a precision ray dealing %.0f-%.0f HP and %.1fs Glowing.", RadiantLanceAbility.MIN_DAMAGE, RadiantLanceAbility.MAX_DAMAGE, RadiantLanceAbility.GLOWING_DURATION_TICKS / 20.0F)
            ),
            new AbilityEntry(
                    "Cursebrand", Nature.DARK, () -> CursebrandKeyMappings.CAST_CURSEBRAND,
                    String.format(Locale.ROOT, "%.0f Flux | %.1fs CD | %.1fs Curse", CursebrandAbility.FLUX_COST, CursebrandAbility.COOLDOWN_TICKS / 20.0F, CursebrandAbility.DURATION_TICKS / 20.0F),
                    "screen.anankor.archive.ability.cursebrand.desc",
                    String.format(Locale.ROOT, "Brands a target with Weakness I, pulsing %.0f HP every second and %.0f HP on natural expiration.", CursebrandAbility.PULSE_DAMAGE, CursebrandAbility.FINAL_PULSE_DAMAGE)
            )
    );

    private final Optional<Nature> primaryNature;
    private ArchiveTab activeTab = ArchiveTab.OVERVIEW;
    private int selectedNatureIndex;
    private int selectedAbilityIndex;
    private long startNanos;

    // Virtual layout coordinates for current frame
    private float uiScale = 1.0F;
    private int originX;
    private int originY;

    // Interactive click rects in virtual canvas space
    private final Rect closeRect = new Rect(362, 13, 22, 22);
    private final Rect tabOverviewRect = new Rect(43, 52, 96, 24);
    private final Rect tabNaturesRect = new Rect(147, 52, 96, 24);
    private final Rect tabAbilitiesRect = new Rect(251, 52, 96, 24);
    private final Rect arrowLeftRect = new Rect(28, 198, 21, 22);
    private final Rect arrowRightRect = new Rect(129, 198, 21, 22);
    private final Rect confirmActionRect = new Rect(344, 212, 22, 22);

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
        if (this.startNanos == 0L) {
            this.startNanos = System.nanoTime();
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
        // Drawn manually in extractRenderState.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        updateTransform();
        float elapsed = (System.nanoTime() - this.startNanos) / 1_000_000_000.0F;

        // Subtle dark obsidian screen backdrop
        graphics.fill(0, 0, this.width, this.height, COLOR_OBSIDIAN_BACKDROP);

        double vx = (mouseX - this.originX) / this.uiScale;
        double vy = (mouseY - this.originY) / this.uiScale;

        graphics.pose().pushMatrix();
        graphics.pose().translate(this.originX, this.originY);
        graphics.pose().scale(this.uiScale, this.uiScale);

        renderHeader(graphics, vx, vy);
        renderNavigationTabs(graphics, vx, vy);
        renderContentPanels(graphics, vx, vy, elapsed);

        graphics.pose().popMatrix();

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void renderHeader(GuiGraphicsExtractor graphics, double vx, double vy) {
        ArchiveTextures.blit(graphics, ArchiveTextures.CORNER_BRACKET_LEFT, 4, 4, 22, 22);
        ArchiveTextures.blit(graphics, ArchiveTextures.HANGING_STAR_BANNER, 36, 2, 28, 39);
        ArchiveTextures.blit(graphics, ArchiveTextures.MOONLIT_ARCHIVE_BANNER, 71, 0, 248, 48);
        ArchiveTextures.blit(graphics, ArchiveTextures.HANGING_STAR_BANNER, 326, 2, 28, 39);

        // Title & subtitle positioned cleanly over the banner left-center sky while leaving the moon unobstructed
        graphics.centeredText(this.font, Component.translatable("screen.anankor.nature_profile.title"), 165, 14, COLOR_TITLE);
        graphics.centeredText(this.font, Component.translatable("screen.anankor.archive.subtitle"), 165, 27, COLOR_SUBTITLE);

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
        renderNavTab(graphics, this.tabOverviewRect, ArchiveTab.OVERVIEW, ArchiveTextures.ICON_OVERVIEW, "screen.anankor.archive.tab.overview", "Overview", vx, vy);
        renderNavTab(graphics, this.tabNaturesRect, ArchiveTab.NATURES, ArchiveTextures.ICON_NATURES, "screen.anankor.archive.tab.natures", "Natures", vx, vy);
        renderNavTab(graphics, this.tabAbilitiesRect, ArchiveTab.ABILITIES, ArchiveTextures.ICON_ABILITIES, "screen.anankor.archive.tab.abilities", "Abilities", vx, vy);
    }

    private void renderNavTab(
            GuiGraphicsExtractor graphics,
            Rect rect,
            ArchiveTab tab,
            ArchiveTextures.TextureSpec icon,
            String key,
            String fallback,
            double vx,
            double vy
    ) {
        boolean selected = (this.activeTab == tab);
        boolean hovered = rect.contains(vx, vy);
        ArchiveTextures.TextureSpec bg = selected
                ? ArchiveTextures.NAV_SELECTED
                : (hovered ? ArchiveTextures.NAV_HOVER : ArchiveTextures.NAV_NORMAL);

        ArchiveTextures.blit(graphics, bg, rect.x(), rect.y(), rect.w(), rect.h());
        // Integer 1:4 scaling (60 -> 15) preserves crisp pixel icons
        ArchiveTextures.blit(graphics, icon, rect.x() + 10, rect.y() + 4, 15, 15);

        Component label = Component.translatableWithFallback(key, fallback);
        int textColor = selected ? COLOR_TITLE : (hovered ? COLOR_GOLD_TRIM : COLOR_TEXT_PRIMARY);
        graphics.text(this.font, label, rect.x() + 29, rect.y() + 8, textColor, true);
    }

    private void renderContentPanels(GuiGraphicsExtractor graphics, double vx, double vy, float elapsed) {
        // Left fixed-aspect 1:1 Archive Showcase Frame (256x256 -> 162x162)
        ArchiveTextures.blit(graphics, ArchiveTextures.ARCHIVE_FRAME_256, 8, 82, 162, 162);
        // Right stacked info panels preserving aspect ratios (548x197 -> 200x72, 536x229 -> 200x85)
        ArchiveTextures.blit(graphics, ArchiveTextures.INFO_PANEL_WIDE, 180, 82, 200, 72);
        ArchiveTextures.blit(graphics, ArchiveTextures.INFO_PANEL_DETAIL, 180, 159, 200, 85);
        ArchiveTextures.blit(graphics, ArchiveTextures.CORNER_BRACKET_SMALL, 4, 229, 16, 15);
        ArchiveTextures.blit(graphics, ArchiveTextures.CORNER_BRACKET_RIGHT, 364, 224, 22, 22);

        switch (this.activeTab) {
            case OVERVIEW -> renderOverviewContent(graphics, vx, vy, elapsed);
            case NATURES -> renderNaturesContent(graphics, vx, vy, elapsed);
            case ABILITIES -> renderAbilitiesContent(graphics, vx, vy, elapsed);
        }
    }

    private void renderOverviewContent(GuiGraphicsExtractor graphics, double vx, double vy, float elapsed) {
        int showcaseCx = 89;
        float bob = Mth.sin(elapsed * 2.1F) * 1.5F;

        if (this.primaryNature.isPresent()) {
            Nature attuned = this.primaryNature.get();
            ArchiveTextures.TextureSpec emblem = ArchiveTextures.emblemFor(attuned);
            // Untinted emblem inside 32-64 GUI px range
            ArchiveTextures.blit(graphics, emblem, showcaseCx - 32, Math.round(103 + bob), 64, 66);
            ArchiveTextures.blit(graphics, ArchiveTextures.BADGE_ATTUNED, showcaseCx + 24, Math.round(100 + bob), 15, 15);
            ArchiveTextures.blit(graphics, ArchiveTextures.DIVIDER_GEM, showcaseCx - 58, 173, 116, 23);

            String natureUpper = Component.translatable(attuned.getTranslationKey()).getString().toUpperCase(Locale.ROOT);
            graphics.centeredText(this.font, natureUpper, showcaseCx, 200, natureAccentColor(attuned));
            graphics.centeredText(this.font, Component.translatable("screen.anankor.archive.attuned_badge"), showcaseCx, 212, COLOR_AMETHYST);
        } else {
            ArchiveTextures.blit(graphics, ArchiveTextures.DIVIDER_GEM, showcaseCx - 58, 173, 116, 23);
            graphics.centeredText(this.font, Component.translatable("screen.anankor.nature_profile.unassigned"), showcaseCx, 134, COLOR_TEXT_MUTED);
            graphics.centeredText(this.font, "Seek Awakening", showcaseCx, 204, COLOR_TEXT_MUTED);
        }

        // Right Top Panel: Attuned Nature & Live Flux Bar
        graphics.text(this.font, Component.translatable("screen.anankor.nature_profile.assigned_label"), 195, 94, COLOR_GOLD_TRIM, true);
        if (this.primaryNature.isPresent()) {
            Nature attuned = this.primaryNature.get();
            graphics.text(this.font, Component.translatable(attuned.getTranslationKey()), 195, 106, natureAccentColor(attuned), true);
        } else {
            graphics.text(this.font, Component.translatable("screen.anankor.nature_profile.unassigned"), 195, 106, COLOR_TEXT_MUTED, true);
        }

        float currentFlux = 0.0F;
        float maxFlux = 100.0F;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            PlayerFluxData flux = FluxApi.getData(mc.player);
            currentFlux = flux.currentFlux();
            maxFlux = Math.max(1.0F, flux.maxFlux());
        }

        String fluxLabel = String.format(Locale.ROOT, "Flux: %.0f / %.0f", currentFlux, maxFlux);
        graphics.text(this.font, fluxLabel, 195, 121, COLOR_TEXT_PRIMARY, true);

        int barX = 195;
        int barY = 133;
        int barW = 166;
        int barH = 6;
        graphics.fill(barX - 1, barY - 1, barX + barW + 1, barY + barH + 1, 0xFF0A0810);
        graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF1C1726);
        int fillW = Mth.clamp(Math.round((currentFlux / maxFlux) * barW), 0, barW);
        int barColor = this.primaryNature.map(NatureProfileScreen::natureAccentColor).orElse(0xFF9F92B8);
        if (fillW > 0) {
            graphics.fill(barX, barY, barX + fillW, barY + barH, barColor);
        }

        // Right Bottom Panel: Signature Ability & Controls Summary
        graphics.text(this.font, "COMPENDIUM SUMMARY", 195, 171, COLOR_GOLD_TRIM, true);
        ArchiveTextures.blit(graphics, ArchiveTextures.DIVIDER_PLAIN_GEM, 195, 180, 112, 20);

        String archiveKey = NatureKeyMappings.OPEN_NATURE_PROFILE.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
        if (this.primaryNature.isPresent()) {
            AbilityEntry ownAbility = ABILITIES.get(abilityIndexForNature(this.primaryNature.get()));
            String castKey = ownAbility.keyMapping().get().getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
            graphics.text(this.font, "Signature: " + ownAbility.name() + " [" + castKey + "]", 195, 201, COLOR_TEXT_PRIMARY, true);
            graphics.text(this.font, ownAbility.statsSummary(), 195, 213, COLOR_SUBTITLE, true);
        } else {
            graphics.text(this.font, "Press [" + archiveKey + "] anytime to inspect.", 195, 204, COLOR_TEXT_PRIMARY, true);
            graphics.text(this.font, "7 Natures & 7 Abilities documented.", 195, 216, COLOR_TEXT_MUTED, true);
        }

        renderConfirmControl(graphics, vx, vy, this.primaryNature.isPresent() ? "Abilities" : "Natures");
    }

    private void renderNaturesContent(GuiGraphicsExtractor graphics, double vx, double vy, float elapsed) {
        Nature[] allNatures = Nature.values();
        Nature selected = allNatures[Math.floorMod(this.selectedNatureIndex, allNatures.length)];
        boolean isAttuned = this.primaryNature.isPresent() && this.primaryNature.get() == selected;

        int showcaseCx = 89;
        float bob = Mth.sin(elapsed * 2.0F) * 1.2F;
        // 64x66 exact 1:2 scaling of 128x133 tiles, strictly untinted
        ArchiveTextures.blit(graphics, ArchiveTextures.emblemFor(selected), showcaseCx - 32, Math.round(101 + bob), 64, 66);
        if (isAttuned) {
            ArchiveTextures.blit(graphics, ArchiveTextures.BADGE_ATTUNED, showcaseCx + 24, Math.round(98 + bob), 15, 15);
        }
        ArchiveTextures.blit(graphics, ArchiveTextures.DIVIDER_GEM, showcaseCx - 58, 171, 116, 23);

        renderCycleControls(graphics, vx, vy);
        String nameUpper = Component.translatable(selected.getTranslationKey()).getString().toUpperCase(Locale.ROOT);
        graphics.centeredText(this.font, nameUpper, showcaseCx, 198, natureAccentColor(selected));
        graphics.centeredText(this.font, (this.selectedNatureIndex + 1) + " / " + allNatures.length, showcaseCx, 210, COLOR_TEXT_MUTED);

        // Right Top Panel
        graphics.text(this.font, Component.translatable(selected.getTranslationKey()), 195, 94, natureAccentColor(selected), true);
        if (isAttuned) {
            ArchiveTextures.blit(graphics, ArchiveTextures.BADGE_ATTUNED, 351, 91, 15, 15);
            graphics.text(this.font, "Your Attuned Nature", 195, 107, COLOR_AMETHYST, true);
        } else {
            graphics.text(this.font, natureAffinityTag(selected), 195, 107, COLOR_SUBTITLE, true);
        }
        ArchiveTextures.blit(graphics, ArchiveTextures.DIVIDER_PLAIN_GEM, 195, 121, 112, 20);

        // Right Bottom Panel
        drawWrappedText(graphics, natureDescription(selected), 195, 172, 168, 3, COLOR_TEXT_PRIMARY);
        AbilityEntry paired = ABILITIES.get(abilityIndexForNature(selected));
        graphics.text(this.font, "Ability: " + paired.name(), 195, 218, COLOR_GOLD_TRIM, true);
        renderConfirmControl(graphics, vx, vy, "Inspect");
    }

    private void renderAbilitiesContent(GuiGraphicsExtractor graphics, double vx, double vy, float elapsed) {
        AbilityEntry ability = ABILITIES.get(Math.floorMod(this.selectedAbilityIndex, ABILITIES.size()));
        Nature reqNature = ability.nature();
        boolean usable = this.primaryNature.isPresent() && this.primaryNature.get() == reqNature;

        int showcaseCx = 89;
        float bob = Mth.sin(elapsed * 2.2F) * 1.2F;
        // 56x58 within 32-64 GUI px guideline, strictly untinted
        ArchiveTextures.blit(graphics, ArchiveTextures.emblemFor(reqNature), showcaseCx - 28, Math.round(105 + bob), 56, 58);
        if (usable) {
            ArchiveTextures.blit(graphics, ArchiveTextures.BADGE_ATTUNED, showcaseCx + 22, Math.round(101 + bob), 15, 15);
        }
        ArchiveTextures.blit(graphics, ArchiveTextures.DIVIDER_GEM, showcaseCx - 58, 171, 116, 23);

        renderCycleControls(graphics, vx, vy);
        graphics.centeredText(this.font, ability.name(), showcaseCx, 198, natureAccentColor(reqNature));
        graphics.centeredText(this.font, (this.selectedAbilityIndex + 1) + " / " + ABILITIES.size(), showcaseCx, 210, COLOR_TEXT_MUTED);

        // Right Top Panel
        String boundKey = ability.keyMapping().get().getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
        graphics.text(this.font, ability.name(), 195, 94, natureAccentColor(reqNature), true);
        graphics.text(this.font, "Key: [" + boundKey + "]  |  " + Component.translatable(reqNature.getTranslationKey()).getString(), 195, 107, COLOR_TEXT_PRIMARY, true);
        graphics.text(this.font, ability.statsSummary(), 195, 120, COLOR_GOLD_TRIM, true);
        if (usable) {
            ArchiveTextures.blit(graphics, ArchiveTextures.BADGE_ATTUNED, 351, 91, 15, 15);
            graphics.text(this.font, "Attuned & Available", 195, 134, COLOR_AMETHYST, true);
        } else {
            graphics.text(this.font, "Requires " + Component.translatable(reqNature.getTranslationKey()).getString() + " Nature", 195, 134, COLOR_TEXT_MUTED, true);
        }

        // Right Bottom Panel
        drawWrappedText(graphics, ability.description(), 195, 173, 168, 4, COLOR_TEXT_PRIMARY);
        graphics.text(this.font, "View Nature", 290, 219, COLOR_SUBTITLE, true);
        renderConfirmControl(graphics, vx, vy, "Nature");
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

    private void renderConfirmControl(GuiGraphicsExtractor graphics, double vx, double vy, String actionTooltip) {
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
            int labelW = this.font.width(actionTooltip);
            graphics.text(this.font, actionTooltip, this.confirmActionRect.x() - labelW - 5, this.confirmActionRect.y() + 7, COLOR_GOLD_TRIM, true);
        }
    }

    private void drawWrappedText(GuiGraphicsExtractor graphics, String text, int x, int y, int maxWidth, int maxLines, int color) {
        List<FormattedCharSequence> lines = this.font.split(Component.literal(text), maxWidth);
        int count = Math.min(maxLines, lines.size());
        for (int i = 0; i < count; i++) {
            graphics.text(this.font, lines.get(i), x, y + i * 10, color, true);
        }
    }

    private void selectTab(ArchiveTab tab) {
        if (this.activeTab != tab) {
            playClickSound();
            this.activeTab = tab;
        }
    }

    private void cycleSelection(int delta) {
        playClickSound();
        if (this.activeTab == ArchiveTab.NATURES) {
            this.selectedNatureIndex = Math.floorMod(this.selectedNatureIndex + delta, Nature.values().length);
        } else if (this.activeTab == ArchiveTab.ABILITIES) {
            this.selectedAbilityIndex = Math.floorMod(this.selectedAbilityIndex + delta, ABILITIES.size());
        }
    }

    private void handleConfirmAction() {
        playClickSound();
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

    private static String natureAffinityTag(Nature nature) {
        return switch (nature) {
            case FIRE -> "Pyromancy | Ranged Burst";
            case WATER -> "Hydrokinesis | Sweep Control";
            case EARTH -> "Geomancy | Bastion Defense";
            case SPACE -> "Astral Rift | Spatial Blink";
            case ELECTRICITY -> "Volt Surge | Arcing Chain";
            case LIGHT -> "Solar Lance | Precision Beam";
            case DARK -> "Occult Brand | Affliction";
        };
    }

    private static String natureDescription(Nature nature) {
        return switch (nature) {
            case FIRE -> "Channels volatile volcanic heat into searing projectiles and explosive area ignition.";
            case WATER -> "Commands fluid momentum to lash enemies backward and hinder their footing.";
            case EARTH -> "Draws dense obsidian-slate plates from beneath to fortify the caster against harm.";
            case SPACE -> "Tears open brief astral rifts to step instantly across obstructed battlefields.";
            case ELECTRICITY -> "Discharges unstable violet arcs that leap rapidly between nearby adversaries.";
            case LIGHT -> "Gathers golden sunlight into the casting hand before firing an exact piercing lance.";
            case DARK -> "Inscribes an abyssal runic seal that weakens foes and erupts when the curse expires.";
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
            String name,
            Nature nature,
            KeySupplier keyMapping,
            String statsSummary,
            String descKey,
            String description
    ) {
    }
}
