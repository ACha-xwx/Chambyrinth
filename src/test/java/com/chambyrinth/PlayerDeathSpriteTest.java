package com.chambyrinth;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerDeathSpriteTest {
    private static final int CELL = 64;
    private static final int COLS = 7;
    private static final int OUTLINE = 0xFF0D1112;
    private static final int SHADOW = 0x5928293F;
    private static final Set<Integer> APPROVED_PALETTE = Set.of(
            0x00000000,
            OUTLINE,
            SHADOW,
            0xFF2D2F2D,
            0xFFF4F3DF,
            0xFF9EB7A7,
            0xFF213430,
            0xFF152320,
            0xFF60605F,
            0xFF424549,
            0xFFF2C572,
            0xFF76B5C5,
            0xFF5690A0,
            0xFFFED8BC,
            0xFFDEB092
    );

    private static final Set<Integer> LEG_COLORS = Set.of(
            0xFF213430,
            0xFF152320,
            0xFF60605F,
            0xFF424549
    );

    @Test
    void deathSheetMatchesApprovedPaletteOutlineMirrorMarginAndGroundline() throws IOException {
        URL resource = PlayerDeathSpriteTest.class.getResource("/sprites/player/Unarmed_Death_with_shadow.png");
        assertNotNull(resource, "Missing player death sprite");
        BufferedImage sheet = ImageIO.read(resource);
        assertNotNull(sheet, "Unreadable player death sprite");
        assertEquals(COLS * CELL, sheet.getWidth());
        assertEquals(4 * CELL, sheet.getHeight());

        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < COLS; col++) {
                int x0 = col * CELL;
                int y0 = row * CELL;
                int minX = CELL, maxX = -1, minY = CELL, maxY = -1;
                for (int y = 0; y < CELL; y++) {
                    for (int x = 0; x < CELL; x++) {
                        int argb = sheet.getRGB(x0 + x, y0 + y);
                        assertTrue(APPROVED_PALETTE.contains(argb),
                                "Unexpected ARGB 0x" + Integer.toHexString(argb)
                                        + " at R" + row + "C" + col + " (" + x + "," + y + ")");
                        if ((argb >>> 24) == 0xFF) {
                            minX = Math.min(minX, x);
                            maxX = Math.max(maxX, x);
                            minY = Math.min(minY, y);
                            maxY = Math.max(maxY, y);
                            if (argb != OUTLINE) {
                                boolean exposed = !isOpaque(sheet, x0, y0, x - 1, y)
                                        || !isOpaque(sheet, x0, y0, x + 1, y)
                                        || !isOpaque(sheet, x0, y0, x, y - 1)
                                        || !isOpaque(sheet, x0, y0, x, y + 1);
                                assertTrue(!exposed, "Unoutlined pixel at R" + row + "C" + col
                                        + " (" + x + "," + y + ")");
                            }
                        }
                    }
                }
                assertTrue(minX >= 10 && maxX <= CELL - 11,
                        "Horizontal margin violation at R" + row + "C" + col + ": " + minX + ".." + maxX);
                assertTrue(minY >= 10 && maxY <= CELL - 11,
                        "Vertical margin violation at R" + row + "C" + col + ": " + minY + ".." + maxY);
                if (col <= 2) {
                    assertEquals(43, maxY, "Collapse footline must stay grounded at y=43 at R" + row + "C" + col);
                }
            }
        }
        // Row 1 (Left) must be the exact horizontal mirror of Row 2 (Right).
        for (int col = 0; col < COLS; col++) {
            int x0 = col * CELL;
            for (int y = 0; y < CELL; y++) {
                for (int x = 0; x < CELL; x++) {
                    assertEquals(sheet.getRGB(x0 + (CELL - 1 - x), 2 * CELL + y),
                            sheet.getRGB(x0 + x, CELL + y),
                            "Left/Right mirror mismatch at C" + col + " (" + x + "," + y + ")");
                }
            }
        }
        for (int row : new int[]{0, 3}) {
            int y0 = row * CELL;
            for (int col = 0; col <= 1; col++) {
                int x0 = col * CELL;
                boolean sawLeg = false;
                boolean sawClearSeparation = false;
                for (int y = 37; y <= 43; y++) {
                    int minX = CELL, maxX = -1;
                    for (int x = 0; x < CELL; x++) {
                        if (LEG_COLORS.contains(sheet.getRGB(x0 + x, y0 + y))) {
                            minX = Math.min(minX, x);
                            maxX = Math.max(maxX, x);
                        }
                    }
                    if (maxX >= minX) {
                        sawLeg = true;
                        int span = maxX - minX + 1;
                        assertTrue(span <= 8,
                                "Death up/down leg span too wide at R" + row + "C" + col + " y=" + y + ": " + span);
                        int airGap = 0;
                        for (int x = minX; x <= maxX; x++) {
                            if (!isOpaque(sheet, x0, y0, x, y)) airGap++;
                        }
                        assertTrue(airGap <= 2,
                                "Death leg air gap too wide at R" + row + "C" + col + " y=" + y + ": " + airGap);
                        if (airGap >= 1) sawClearSeparation = true;
                    }
                }
                if (col == 0) {
                    assertTrue(sawLeg, "Expected death C0 leg pixels at R" + row);
                    assertTrue(sawClearSeparation,
                            "Expected 1..2px clear air separation between death C0 legs at R" + row);
                } else {
                    boolean sawHem = false;
                    for (int x = 0; x < CELL; x++) {
                        if (sheet.getRGB(x0 + x, y0 + 41) == 0xFF9EB7A7) {
                            sawHem = true;
                            assertEquals(OUTLINE, sheet.getRGB(x0 + x, y0 + 42),
                                    "Death C1 poncho bottom outline broken at R" + row + " x=" + x);
                        }
                    }
                    assertTrue(sawHem, "Expected poncho hem at R" + row + "C1 y=41");
                }
                int w44 = shadowCountOnRow(sheet, x0, y0, 44);
                int w45 = shadowCountOnRow(sheet, x0, y0, 45);
                int w46 = shadowCountOnRow(sheet, x0, y0, 46);
                assertTrue(w44 >= w45 && w45 > w46 && w46 >= 5,
                        "Death rounded ground shadow taper invalid on y=44..46 at R" + row + "C" + col
                                + ": " + w44 + "," + w45 + "," + w46);
            }
        }
    }

    private static int shadowCountOnRow(BufferedImage sheet, int x0, int y0, int y) {
        int count = 0;
        for (int x = 0; x < CELL; x++) {
            if (sheet.getRGB(x0 + x, y0 + y) == SHADOW) count++;
        }
        return count;
    }

    private static boolean isOpaque(BufferedImage sheet, int x0, int y0, int x, int y) {
        if (x < 0 || x >= CELL || y < 0 || y >= CELL) return false;
        return (sheet.getRGB(x0 + x, y0 + y) >>> 24) == 0xFF;
    }
}
