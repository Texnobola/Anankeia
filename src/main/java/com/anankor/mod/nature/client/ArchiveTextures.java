package com.anankor.mod.nature.client;

import com.anankor.mod.anankor;
import com.anankor.mod.nature.Nature;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.EnumMap;
import java.util.Map;

/**
 * Texture specs and aspect-preserving blit helpers for the Anankor Nature Archive UI pack.
 * Source dimensions strictly match archive_ui/MANIFEST.json and README.md.
 */
public final class ArchiveTextures {
    public record TextureSpec(Identifier id, int width, int height) {
    }

    // Panels
    public static final TextureSpec ARCHIVE_FRAME_256 = spec("panels/archive_frame_256.png", 256, 256);
    public static final TextureSpec ARCHIVE_FRAME_128 = spec("panels/archive_frame_128.png", 128, 128);
    public static final TextureSpec INFO_PANEL_WIDE = spec("panels/info_panel_wide.png", 548, 197);
    public static final TextureSpec INFO_PANEL_DETAIL = spec("panels/info_panel_detail.png", 536, 229);
    public static final TextureSpec MOONLIT_ARCHIVE_BANNER = spec("panels/moonlit_archive_banner.png", 933, 181);

    // Navigation buttons (blank, live text rendered in code)
    public static final TextureSpec NAV_NORMAL = spec("buttons/nav_normal_192x48.png", 192, 48);
    public static final TextureSpec NAV_SELECTED = spec("buttons/nav_selected_192x48.png", 192, 48);
    public static final TextureSpec NAV_HOVER = spec("buttons/nav_hover_192x48.png", 192, 48);

    // Controls
    public static final TextureSpec CONTROL_ARROW_LEFT = spec("controls/control_arrow_left.png", 68, 72);
    public static final TextureSpec CONTROL_ARROW_RIGHT = spec("controls/control_arrow_right.png", 69, 72);
    public static final TextureSpec CONTROL_CLOSE = spec("controls/control_close.png", 71, 72);
    public static final TextureSpec CONTROL_CONFIRM = spec("controls/control_confirm.png", 72, 71);

    // Decorations
    public static final TextureSpec DIVIDER_GEM = spec("decorations/divider_gem.png", 293, 58);
    public static final TextureSpec DIVIDER_PLAIN_GEM = spec("decorations/divider_plain_gem.png", 306, 55);
    public static final TextureSpec HANGING_STAR_BANNER = spec("decorations/hanging_star_banner.png", 95, 132);
    public static final TextureSpec CORNER_BRACKET_LEFT = spec("decorations/corner_bracket_left.png", 88, 87);
    public static final TextureSpec CORNER_BRACKET_RIGHT = spec("decorations/corner_bracket_right.png", 91, 88);
    public static final TextureSpec CORNER_BRACKET_SMALL = spec("decorations/corner_bracket_small.png", 92, 87);

    // Navigation & status icons
    public static final TextureSpec ICON_OVERVIEW = spec("navigation/nav_overview_book.png", 60, 60);
    public static final TextureSpec ICON_NATURES = spec("navigation/nav_natures_compass.png", 60, 60);
    public static final TextureSpec ICON_ABILITIES = spec("navigation/nav_abilities_sigil.png", 60, 60);
    public static final TextureSpec BADGE_ATTUNED = spec("navigation/badge_attuned.png", 60, 60);

    // Existing Nature environmental artwork under textures/gui/nature/
    public static final TextureSpec ENV_FIRE_SKY = natureSpec("fire/sky_volcano.png", 320, 180);
    public static final TextureSpec ENV_FIRE_CLIFFS = natureSpec("fire/cliffs_mid.png", 320, 180);
    public static final TextureSpec ENV_FIRE_LAVA = natureSpec("fire/lava_flow.png", 16, 64);

    public static final TextureSpec ENV_WATER_TRENCH = natureSpec("water/env_trench.png", 320, 180);
    public static final TextureSpec ENV_WATER_MONUMENT = natureSpec("water/monument_left.png", 320, 180);
    public static final TextureSpec ENV_WATER_FLOW = natureSpec("water/water_flow.png", 16, 64);

    public static final TextureSpec ENV_EARTH_CAVERN = natureSpec("earth/env_cavern.png", 320, 180);
    public static final TextureSpec ENV_EARTH_STRATA = natureSpec("earth/cavern_strata.png", 320, 180);

    public static final TextureSpec ENV_SPACE_COSMOS = natureSpec("space/env_cosmos.png", 320, 180);
    public static final TextureSpec ENV_SPACE_VORTEX = natureSpec("space/crest_vortex.png", 128, 128);

    public static final TextureSpec ENV_ELEC_RIDGE = natureSpec("electricity/env_storm_ridge.png", 320, 180);
    public static final TextureSpec ENV_ELEC_CLOUDS = natureSpec("electricity/storm_clouds.png", 320, 64);

    public static final TextureSpec ENV_LIGHT_CATHEDRAL = natureSpec("light/env_cathedral.png", 320, 180);
    public static final TextureSpec ENV_LIGHT_ROSE = natureSpec("light/crest_rose.png", 140, 140);

    public static final TextureSpec ENV_DARK_ABYSS = natureSpec("dark/env_abyss.png", 320, 180);
    public static final TextureSpec ENV_DARK_BRIDGE = natureSpec("dark/broken_bridge.png", 320, 180);
    public static final TextureSpec ENV_DARK_ECLIPSE = natureSpec("dark/crest_eclipse.png", 88, 88);

    // Seven Nature emblems (un-tinted pixel art tiles)
    private static final Map<Nature, TextureSpec> NATURE_EMBLEMS = new EnumMap<>(Nature.class);

    static {
        NATURE_EMBLEMS.put(Nature.FIRE, spec("natures/nature_fire.png", 128, 132));
        NATURE_EMBLEMS.put(Nature.WATER, spec("natures/nature_water.png", 128, 133));
        NATURE_EMBLEMS.put(Nature.EARTH, spec("natures/nature_earth.png", 128, 133));
        NATURE_EMBLEMS.put(Nature.SPACE, spec("natures/nature_space.png", 129, 133));
        NATURE_EMBLEMS.put(Nature.ELECTRICITY, spec("natures/nature_electricity.png", 129, 133));
        NATURE_EMBLEMS.put(Nature.LIGHT, spec("natures/nature_light.png", 129, 133));
        NATURE_EMBLEMS.put(Nature.DARK, spec("natures/nature_dark.png", 130, 133));
    }

    private ArchiveTextures() {
    }

    public static TextureSpec emblemFor(Nature nature) {
        return NATURE_EMBLEMS.get(nature);
    }

    public static void blit(GuiGraphicsExtractor graphics, TextureSpec spec, int x, int y, int drawWidth, int drawHeight) {
        blit(graphics, spec, x, y, drawWidth, drawHeight, 0xFFFFFFFF);
    }

    public static void blit(
            GuiGraphicsExtractor graphics,
            TextureSpec spec,
            int x,
            int y,
            int drawWidth,
            int drawHeight,
            int color
    ) {
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                spec.id(),
                x,
                y,
                0.0F,
                0.0F,
                drawWidth,
                drawHeight,
                spec.width(),
                spec.height(),
                spec.width(),
                spec.height(),
                color
        );
    }

    public static void blitRegion(
            GuiGraphicsExtractor graphics,
            TextureSpec spec,
            int x,
            int y,
            float u,
            float v,
            int drawWidth,
            int drawHeight,
            int srcWidth,
            int srcHeight,
            int color
    ) {
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                spec.id(),
                x,
                y,
                u,
                v,
                drawWidth,
                drawHeight,
                srcWidth,
                srcHeight,
                spec.width(),
                spec.height(),
                color
        );
    }

    private static TextureSpec spec(String relativePath, int width, int height) {
        return new TextureSpec(
                Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/archive/" + relativePath),
                width,
                height
        );
    }

    private static TextureSpec natureSpec(String relativePath, int width, int height) {
        return new TextureSpec(
                Identifier.fromNamespaceAndPath(anankor.MODID, "textures/gui/nature/" + relativePath),
                width,
                height
        );
    }
}
