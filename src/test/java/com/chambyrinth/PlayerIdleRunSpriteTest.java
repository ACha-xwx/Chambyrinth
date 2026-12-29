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

class PlayerIdleRunSpriteTest {
    private static final int CELL = 64;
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
    void idleSheetMatchesApprovedPaletteOutlineMirrorAndGroundline() throws IOException {
        BufferedImage sheet = load("/sprites/player/Unarmed_Idle_with_shadow.png");
        assertEquals(12 * CELL, sheet.getWidth());
        assertEquals(4 * CELL, sheet.getHeight());
        verifySheet(sheet, 12, Set.of());
        verifyTightUpDownLegsAndShadow(sheet, 12, 2);
    }

    @Test
    void runSheetMatchesApprovedPaletteOutlineMirrorAndGroundline() throws IOException {
        BufferedImage sheet = load("/sprites/player/Unarmed_Run_with_shadow.png");
        assertEquals(8 * CELL, sheet.getWidth());
        assertEquals(4 * CELL, sheet.getHeight());
        verifySheet(sheet, 8, Set.of(3, 7));
        verifyTightUpDownLegsAndShadow(sheet, 8, 1);
    }

    private static BufferedImage load(String path) throws IOException {
        URL resource = PlayerIdleRunSpriteTest.class.getResource(path);
        assertNotNull(resource, "Missing player sprite " + path);
        BufferedImage image = ImageIO.read(resource);
        assertNotNull(image, "Unreadable player sprite " + path);
        return image;
    }

    private static void verifySheet(BufferedImage sheet, int cols, Set<Integer> airborneCols) {
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < cols; col++) {
                int x0 = col * CELL;
                int y0 = row * CELL;
                int bottomOpaqueY = -1;
                for (int y = 0; y < CELL; y++) {
                    for (int x = 0; x < CELL; x++) {
                        int argb = sheet.getRGB(x0 + x, y0 + y);
                        assertTrue(APPROVED_PALETTE.contains(argb),
                                "Unexpected ARGB 0x" + Integer.toHexString(argb)
                                        + " at R" + row + "C" + col + " (" + x + "," + y + ")");
                        if ((argb >>> 24) == 0xFF) {
                            bottomOpaqueY = y;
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
                int expectedBottom = airborneCols.contains(col) ? 41 : 43;
                assertEquals(expectedBottom, bottomOpaqueY,
                        "Footline mismatch at R" + row + "C" + col);
            }
        }
        // Row 1 (Left) must be the exact horizontal mirror of Row 2 (Right).
        for (int col = 0; col < cols; col++) {
            int x0 = col * CELL;
            for (int y = 0; y < CELL; y++) {
                for (int x = 0; x < CELL; x++) {
                    assertEquals(sheet.getRGB(x0 + (CELL - 1 - x), 2 * CELL + y),
                            sheet.getRGB(x0 + x, CELL + y),
                            "Left/Right mirror mismatch at C" + col + " (" + x + "," + y + ")");
                }
            }
        }
    }

    private static void verifyTightUpDownLegsAndShadow(BufferedImage sheet, int cols, int maxAirGap) {
        for (int row : new int[]{0, 3}) {
            for (int col = 0; col < cols; col++) {
                int x0 = col * CELL;
                int y0 = row * CELL;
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
                                "Up/Down leg span too wide at R" + row + "C" + col + " y=" + y + ": " + span);
                        int airGap = 0;
                        for (int x = minX; x <= maxX; x++) {
                            if (!isOpaque(sheet, x0, y0, x, y)) airGap++;
                        }
                        assertTrue(airGap <= maxAirGap,
                                "Up/Down crotch air gap too wide at R" + row + "C" + col + " y=" + y + ": " + airGap);
                        if (airGap >= 1) sawClearSeparation = true;
                    }
                }
                assertTrue(sawLeg, "Expected leg pixels at R" + row + "C" + col);
                assertTrue(sawClearSeparation,
                        "Expected 1.." + maxAirGap + "px clear air separation between legs at R" + row + "C" + col);
                int w44 = shadowCountOnRow(sheet, x0, y0, 44);
                int w45 = shadowCountOnRow(sheet, x0, y0, 45);
                int w46 = shadowCountOnRow(sheet, x0, y0, 46);
                assertTrue(w44 >= w45 && w45 > w46 && w46 >= 5,
                        "Expected rounded elliptical ground shadow taper on y=44..46 at R" + row + "C" + col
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
