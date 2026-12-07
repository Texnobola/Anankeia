package com.anankor.mod.nature.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 5x7 voxel-block bitmap font used to construct Nature titles out of textured
 * Minecraft blocks.
 */
public final class VoxelTitleFont {
    public static final int GLYPH_WIDTH = 5;
    public static final int GLYPH_HEIGHT = 7;

    private static final Map<Character, String[]> GLYPHS = Map.ofEntries(
            Map.entry('A', new String[] { " ### ", "#   #", "#   #", "#####", "#   #", "#   #", "#   #" }),
            Map.entry('B', new String[] { "#### ", "#   #", "#   #", "#### ", "#   #", "#   #", "#### " }),
            Map.entry('C', new String[] { " ####", "#    ", "#    ", "#    ", "#    ", "#    ", " ####" }),
            Map.entry('D', new String[] { "#### ", "#   #", "#   #", "#   #", "#   #", "#   #", "#### " }),
            Map.entry('E', new String[] { "#####", "#    ", "#    ", "#### ", "#    ", "#    ", "#####" }),
            Map.entry('F', new String[] { "#####", "#    ", "#    ", "#### ", "#    ", "#    ", "#    " }),
            Map.entry('G', new String[] { " ####", "#    ", "#    ", "# ###", "#   #", "#   #", " ####" }),
            Map.entry('H', new String[] { "#   #", "#   #", "#   #", "#####", "#   #", "#   #", "#   #" }),
            Map.entry('I', new String[] { "#####", "  #  ", "  #  ", "  #  ", "  #  ", "  #  ", "#####" }),
            Map.entry('K', new String[] { "#   #", "#  # ", "# #  ", "##   ", "# #  ", "#  # ", "#   #" }),
            Map.entry('L', new String[] { "#    ", "#    ", "#    ", "#    ", "#    ", "#    ", "#####" }),
            Map.entry('M', new String[] { "#   #", "## ##", "# # #", "#   #", "#   #", "#   #", "#   #" }),
            Map.entry('N', new String[] { "#   #", "##  #", "# # #", "#  ##", "#   #", "#   #", "#   #" }),
            Map.entry('O', new String[] { " ### ", "#   #", "#   #", "#   #", "#   #", "#   #", " ### " }),
            Map.entry('P', new String[] { "#### ", "#   #", "#   #", "#### ", "#    ", "#    ", "#    " }),
            Map.entry('R', new String[] { "#### ", "#   #", "#   #", "#### ", "# #  ", "#  # ", "#   #" }),
            Map.entry('S', new String[] { " ####", "#    ", "#    ", " ### ", "    #", "    #", "#### " }),
            Map.entry('T', new String[] { "#####", "  #  ", "  #  ", "  #  ", "  #  ", "  #  ", "  #  " }),
            Map.entry('U', new String[] { "#   #", "#   #", "#   #", "#   #", "#   #", "#   #", " ### " }),
            Map.entry('V', new String[] { "#   #", "#   #", "#   #", "#   #", "#   #", " # # ", "  #  " }),
            Map.entry('W', new String[] { "#   #", "#   #", "#   #", "#   #", "# # #", "## ##", "#   #" }),
            Map.entry('X', new String[] { "#   #", "#   #", " # # ", "  #  ", " # # ", "#   #", "#   #" }),
            Map.entry('Y', new String[] { "#   #", "#   #", " # # ", "  #  ", "  #  ", "  #  ", "  #  " }),
            Map.entry('Z', new String[] { "#####", "    #", "   # ", "  #  ", " #   ", "#    ", "#####" }));

    private VoxelTitleFont() {
    }

    public record VoxelCell(int charIndex, int gridX, int gridY, int totalGridX) {
    }

    public static int totalGridWidth(String text) {
        if (text.isEmpty()) {
            return 0;
        }
        return text.length() * GLYPH_WIDTH + (text.length() - 1);
    }

    public static List<VoxelCell> buildCells(String text) {
        List<VoxelCell> cells = new ArrayList<>();
        int cursorX = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = Character.toUpperCase(text.charAt(i));
            String[] rows = GLYPHS.get(c);
            if (rows != null) {
                for (int gy = 0; gy < GLYPH_HEIGHT; gy++) {
                    String row = rows[gy];
                    for (int gx = 0; gx < GLYPH_WIDTH; gx++) {
                        if (row.charAt(gx) == '#') {
                            cells.add(new VoxelCell(i, gx, gy, cursorX + gx));
                        }
                    }
                }
            }
            cursorX += GLYPH_WIDTH + 1;
        }
        return cells;
    }
}
