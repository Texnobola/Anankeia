package com.anankor.mod.nature.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Chunky 9-row voxel-block alphabet used by Nature reveal renderers for dimensional 3D titles.
 */
final class ChunkyVoxelAlphabet {
    static final int GLYPH_HEIGHT = 9;
    private static final int LETTER_SPACING = 2;

    private static final Map<Character, String[]> GLYPHS = Map.ofEntries(
            Map.entry('A', new String[]{
                    "  ###  ",
                    " ##### ",
                    "##   ##",
                    "##   ##",
                    "#######",
                    "#######",
                    "##   ##",
                    "##   ##",
                    "##   ##"
            }),
            Map.entry('B', new String[]{
                    "###### ",
                    "#######",
                    "##   ##",
                    "###### ",
                    "###### ",
                    "##   ##",
                    "##   ##",
                    "#######",
                    "###### "
            }),
            Map.entry('C', new String[]{
                    " ##### ",
                    "#######",
                    "##   ##",
                    "##     ",
                    "##     ",
                    "##     ",
                    "##   ##",
                    "#######",
                    " ##### "
            }),
            Map.entry('D', new String[]{
                    "#####  ",
                    "###### ",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "###### ",
                    "#####  "
            }),
            Map.entry('E', new String[]{
                    "######",
                    "######",
                    "##    ",
                    "##### ",
                    "##### ",
                    "##    ",
                    "##    ",
                    "######",
                    "######"
            }),
            Map.entry('F', new String[]{
                    "######",
                    "######",
                    "##    ",
                    "##### ",
                    "##### ",
                    "##    ",
                    "##    ",
                    "##    ",
                    "##    "
            }),
            Map.entry('G', new String[]{
                    " ##### ",
                    "#######",
                    "##   ##",
                    "##     ",
                    "##  ###",
                    "##   ##",
                    "##   ##",
                    "#######",
                    " ##### "
            }),
            Map.entry('H', new String[]{
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "#######",
                    "#######",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##"
            }),
            Map.entry('I', new String[]{
                    "######",
                    "######",
                    "  ##  ",
                    "  ##  ",
                    "  ##  ",
                    "  ##  ",
                    "  ##  ",
                    "######",
                    "######"
            }),
            Map.entry('K', new String[]{
                    "##   ##",
                    "##  ## ",
                    "## ##  ",
                    "####   ",
                    "####   ",
                    "## ##  ",
                    "##  ## ",
                    "##   ##",
                    "##   ##"
            }),
            Map.entry('L', new String[]{
                    "##    ",
                    "##    ",
                    "##    ",
                    "##    ",
                    "##    ",
                    "##    ",
                    "##    ",
                    "######",
                    "######"
            }),
            Map.entry('M', new String[]{
                    "##   ##",
                    "### ###",
                    "#######",
                    "## # ##",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##"
            }),
            Map.entry('N', new String[]{
                    "##   ##",
                    "###  ##",
                    "#### ##",
                    "## ####",
                    "##  ###",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##"
            }),
            Map.entry('O', new String[]{
                    " ##### ",
                    "#######",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "#######",
                    " ##### "
            }),
            Map.entry('P', new String[]{
                    "###### ",
                    "#######",
                    "##   ##",
                    "#######",
                    "###### ",
                    "##     ",
                    "##     ",
                    "##     ",
                    "##     "
            }),
            Map.entry('R', new String[]{
                    "###### ",
                    "#######",
                    "##   ##",
                    "##   ##",
                    "###### ",
                    "#####  ",
                    "##  ## ",
                    "##   ##",
                    "##   ##"
            }),
            Map.entry('S', new String[]{
                    " ##### ",
                    "#######",
                    "##   ##",
                    "####   ",
                    " ##### ",
                    "   ####",
                    "##   ##",
                    "#######",
                    " ##### "
            }),
            Map.entry('T', new String[]{
                    "######",
                    "######",
                    "  ##  ",
                    "  ##  ",
                    "  ##  ",
                    "  ##  ",
                    "  ##  ",
                    "  ##  ",
                    "  ##  "
            }),
            Map.entry('U', new String[]{
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "#######",
                    " ##### "
            }),
            Map.entry('V', new String[]{
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    " ##### ",
                    "  ###  ",
                    "   #   "
            }),
            Map.entry('W', new String[]{
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "##   ##",
                    "## # ##",
                    "## # ##",
                    "#######",
                    "### ###",
                    "##   ##"
            }),
            Map.entry('X', new String[]{
                    "##   ##",
                    "##   ##",
                    " ## ## ",
                    "  ###  ",
                    "  ###  ",
                    " ## ## ",
                    "##   ##",
                    "##   ##",
                    "##   ##"
            }),
            Map.entry('Y', new String[]{
                    "##   ##",
                    "##   ##",
                    " ## ## ",
                    "  ###  ",
                    "  ##   ",
                    "  ##   ",
                    "  ##   ",
                    "  ##   ",
                    "  ##   "
            }),
            Map.entry('Z', new String[]{
                    "#######",
                    "#######",
                    "    ## ",
                    "   ##  ",
                    "  ##   ",
                    " ##    ",
                    "##     ",
                    "#######",
                    "#######"
            })
    );

    private ChunkyVoxelAlphabet() {
    }

    record VoxelBlock(int charIndex, int gridX, int gridY, int variant) {
    }

    record Layout(List<VoxelBlock> blocks, int gridWidth, int gridHeight) {
    }

    static Layout build(String text) {
        List<VoxelBlock> blocks = new ArrayList<>();
        int gxCursor = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = Character.toUpperCase(text.charAt(i));
            String[] rows = GLYPHS.get(c);
            int glyphW = rows != null ? rows[0].length() : 5;
            if (rows != null) {
                for (int gy = 0; gy < rows.length; gy++) {
                    String row = rows[gy];
                    for (int gx = 0; gx < row.length(); gx++) {
                        if (row.charAt(gx) == '#') {
                            int variant = (gx * 3 + gy * 5 + i * 7) & 3;
                            blocks.add(new VoxelBlock(i, gxCursor + gx, gy, variant));
                        }
                    }
                }
            }
            gxCursor += glyphW + LETTER_SPACING;
        }
        int totalW = Math.max(1, gxCursor - LETTER_SPACING);
        // Top-to-bottom, left-to-right sorting ensures down-right 3D cube extrusion merges cleanly.
        blocks.sort((a, b) -> a.gridY() != b.gridY()
                ? Integer.compare(a.gridY(), b.gridY())
                : Integer.compare(a.gridX(), b.gridX()));
        return new Layout(blocks, totalW, GLYPH_HEIGHT);
    }
}
