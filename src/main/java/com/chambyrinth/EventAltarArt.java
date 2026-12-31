package com.chambyrinth;

import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;

/**
 * Pure-code 1px world-grid (renders crisp 208x192 at WORLD_ZOOM = 2) pixel art for the monumental
 * forest-sanctuary sacrificial Altar (旧炉祭坛):
 * - Sunlit ancient ivory-sandstone weathered masonry (warm cream-limestone, zero cold iron tint)
 * - Monumental half-ruined carved stone sanctuary archway framing the altar with draping ivy & gold keystone
 * - Three-tier hand-chiseled block dais with a weathered crimson-and-gold ritual carpet draping down the front steps
 * - Flanking carved sandstone fire braziers, beeswax candles, meadow wildflowers & creeping moss
 * - Blooming crimson-gold lotus spirit flame hovering beneath the arch (lit) or tranquil incense wisps & fireflies (spent)
 */
final class EventAltarArt {
    static final int WIDTH = 104;
    static final int HEIGHT = 96;

    // Warm sunlit ruin outlines & shadow (zero steel-blue tones).
    private static final int OUTLINE = 0xFF33261E;
    private static final int OUTLINE_MOSS = 0xFF233A1D;
    private static final int SHADOW_OUTER = 0x30141C0E;
    private static final int SHADOW = 0x66141C0E;

    // Sunlit ancient ivory-sandstone / weathered temple limestone palette (luminous against green meadow!).
    private static final int STONE_CRACK = 0xFF473A2F;
    private static final int STONE_DEEP = 0xFF5D4F40;
    private static final int STONE_DARK = 0xFF796956;
    private static final int STONE_MID = 0xFF998972;
    private static final int STONE_ALT = 0xFFA9987E;
    private static final int STONE_LIGHT = 0xFFC8B99D;
    private static final int STONE_HI = 0xFFE2D6BA;
    private static final int STONE_SUN = 0xFFF5ECD4;

    // Lush emerald moss, hanging ivy vines & wild meadow blossoms.
    private static final int MOSS_DEEP = 0xFF274A1E;
    private static final int MOSS_DARK = 0xFF3D6929;
    private static final int MOSS_MID = 0xFF5A8A35;
    private static final int MOSS_HI = 0xFF88B44A;
    private static final int MOSS_SUN = 0xFFB0D15D;
    private static final int FLOWER_WHITE = 0xFFFFF8E2;
    private static final int FLOWER_GOLD = 0xFFFFCC58;
    private static final int FLOWER_ROSE = 0xFFF48C86;

    // Royal weathered crimson-and-gold sanctuary runner carpet & altar drape.
    private static final int CARPET_DEEP = 0xFF59161D;
    private static final int CARPET_DARK = 0xFF87222B;
    private static final int CARPET_MID = 0xFFB8323B;
    private static final int CARPET_HI = 0xFFDE4D4E;
    private static final int GOLD_DARK = 0xFF9B6824;
    private static final int GOLD_MID = 0xFFDCA242;
    private static final int GOLD_HI = 0xFFFFDE7E;
    private static final int GOLD_FADED = 0xFF9E8A68;

    // Ancient sun-gold carved sanctuary runes (warm sandstone glow, never sci-fi neon).
    private static final int RUNE_CARVE = 0xFF6B432C;
    private static final int RUNE_GLOW = 0xFFE67838;
    private static final int RUNE_BRIGHT = 0xFFFFD878;
    private static final int RUNE_SPENT = 0xFF7D6F5B;

    // Warm beeswax candles.
    private static final int WAX_SHADE = 0xFFC5B18C;
    private static final int WAX_MID = 0xFFE8DAC0;
    private static final int WAX_HI = 0xFFFFF7E6;

    // Blooming crimson-amber sacred lotus flame & campfire braziers.
    private static final int CHARCOAL = 0xFF3E2D24;
    private static final int EMBER = 0xFF9E2B1E;
    private static final int FLAME_DEEP = 0xFFC22D28;
    private static final int FLAME_RED = 0xFFEF5234;
    private static final int FLAME_ORANGE = 0xFFFF963C;
    private static final int FLAME_GOLD = 0xFFFFDA6E;
    private static final int FLAME_CORE = 0xFFFFFBE2;

    // Gentle ivory incense smoke & tranquil spent fireflies.
    private static final int SMOKE_A = 0x84DDD5C4;
    private static final int SMOKE_B = 0x48CCC4B4;
    private static final int FIREFLY = 0xCCFFE99E;

    private static final class Cache {
        static final Image LIT = render(false);
        static final Image SPENT = render(true);
    }

    private EventAltarArt() {}

    static Image image(boolean spent) {
        return spent ? Cache.SPENT : Cache.LIT;
    }

    static ImageView sprite(boolean spent) {
        var view = new ImageView(image(spent));
        view.setFitWidth(WIDTH);
        view.setFitHeight(HEIGHT);
        view.setSmooth(false);
        return view;
    }

    static void setSpent(ImageView view) {
        if (view != null) view.setImage(image(true));
    }

    private static WritableImage render(boolean spent) {
        var img = new WritableImage(WIDTH, HEIGHT);
        var px = img.getPixelWriter();

        // 1. Grounded soft shadow & scattered sun-bleached pebbles around the ancient sanctuary base.
        fillEllipse(px, 52, 81, 49, 12, SHADOW_OUTER);
        fillEllipse(px, 52, 81, 43, 9, SHADOW);
        drawPebble(px, 4, 86, 5, 3);
        drawPebble(px, 94, 85, 5, 3);
        drawPebble(px, 24, 91, 4, 2);
        drawPebble(px, 76, 90, 4, 2);

        // 2. Monumental three-tier sunlit ivory-sandstone block dais (y=50..89).
        drawSandstoneTier(px, 5, 64, 94, 25, 10, 17);
        drawSandstoneTier(px, 15, 56, 74, 21, 8, 29);
        drawSandstoneTier(px, 25, 49, 54, 16, 6, 43);

        // 3. Hand-hewn front sanctuary stone steps draped with a royal crimson-and-gold ceremonial runner carpet!
        drawStepsAndRunnerCarpet(px, spent);

        // 4. Warm golden-ochre inlaid stone ritual carvings on the upper sandstone tiers.
        drawSanctuaryCarvings(px, spent);

        // 5. Iconic half-ruined ancient carved sandstone Sanctuary Archway framing the altar (x=17..86, y=5..58).
        drawRuinedSanctuaryArch(px, spent);

        // 6. Flanking hand-carved sandstone fire-brazier pedestals with warm crackling flames & ivy.
        drawBrazierPedestal(px, 8, 43, true, spent);
        drawBrazierPedestal(px, 84, 43, false, spent);

        // 7. Central carved sandstone offering altar table, crimson cloth, ancient fire bowl & beeswax candles.
        drawCentralAltarTable(px, spent);

        // 8. Lush emerald moss clusters, draping ivy & bright meadow blossoms framing the sunlit white stone.
        drawMossCluster(px, 6, 74, 8, 4);
        drawMossCluster(px, 90, 75, 8, 4);
        drawMossCluster(px, 17, 83, 7, 4);
        drawMossCluster(px, 80, 82, 7, 4);
        drawMossCluster(px, 15, 62, 6, 3);
        drawMossCluster(px, 82, 63, 6, 3);
        drawIvyDrape(px, 26, 60, 10);
        drawIvyDrape(px, 77, 59, 10);
        drawIvyDrape(px, 12, 76, 7);
        drawFlower(px, 9, 75, FLOWER_WHITE);
        drawFlower(px, 93, 76, FLOWER_GOLD);
        drawFlower(px, 20, 84, FLOWER_GOLD);
        drawFlower(px, 83, 84, FLOWER_ROSE);
        drawFlower(px, 34, 85, FLOWER_WHITE);
        drawFlower(px, 69, 86, FLOWER_WHITE);

        // 9. Blooming Crimson-Gold Sacred Lotus Flame hovering under the arch (lit) or peaceful incense & fireflies (spent).
        if (spent) {
            drawSpentIncenseAndFireflies(px);
        } else {
            drawBloomingLotusFlame(px);
        }
        return img;
    }

    /** Monumental sunlit ivory-sandstone half-ruined archway framing the sacred flame. */
    private static void drawRuinedSanctuaryArch(PixelWriter px, boolean spent) {
        int cx = 52;
        // Subtle warm dark shadow depth under the arch lintel/inner columns so the flame pops heroically.
        // Left & right massive carved sandstone arch piers (x=19..28 and x=75..84, y=26..56).
        drawArchPier(px, 19, 25, true, spent);
        drawArchPier(px, 75, 25, false, spent);

        // Sweeping semicircular carved stone arch ring spanning from left pier to right pier (y=5..29),
        // featuring a dramatic weathered stepped break across the upper-right shoulder (~1:30-3:00)!
        int archCy = 29;
        for (int y = 4; y <= 29; y++) {
            for (int x = 18; x <= 86; x++) {
                double dx = (x - cx) / 31.5;
                double dy = (y - archCy) / 24.5;
                double dist = Math.hypot(dx, dy);
                if (dist > 1.02 || dist < 0.71) continue;

                // Dramatic stepped stone ruin break on the right upper arch (x >= 62, y <= 21) so the arch silhouette
                // reads unmistakably as an ancient half-ruined sanctuary portal!
                boolean brokenRight = (x >= 63 && y <= 15)
                        || (x >= 68 && y <= 19)
                        || (x >= 72 && y <= 22 && dist > 0.84);
                if (brokenRight) continue;

                boolean outerEdge = dist >= 0.95 || dist <= 0.76 || y == 29;
                boolean nearBreak = (x == 62 && y <= 15)
                        || (x >= 63 && x <= 67 && y == 16)
                        || (x == 67 && y >= 16 && y <= 19)
                        || (x >= 68 && x <= 71 && y == 20)
                        || (x == 71 && y >= 20 && y <= 22);
                if (outerEdge || nearBreak) {
                    set(px, x, y, OUTLINE);
                    continue;
                }

                // Radial voussoir stone block seams every ~22 degrees!
                double ang = Math.atan2(archCy - y, x - cx);
                int blockIdx = (int) Math.floor((ang + 0.1) / 0.34);
                boolean seam = Math.abs(((ang + 0.1) % 0.34)) < 0.045;
                if (seam) {
                    set(px, x, y, STONE_CRACK);
                    continue;
                }

                // Sunlit top-left limestone bevel -> warm sandstone mid -> soft underside shadow.
                int tone;
                if (dist > 0.89 && y < 18) tone = STONE_SUN;
                else if (dist > 0.85) tone = (blockIdx % 2 == 0) ? STONE_HI : STONE_LIGHT;
                else if (dist < 0.80) tone = STONE_DARK;
                else tone = (blockIdx % 2 == 0) ? STONE_LIGHT : STONE_MID;
                if (hash(x, y, 71) == 0 && tone != STONE_SUN) tone = STONE_ALT;
                set(px, x, y, tone);
            }
        }
        // Fallen weathered sandstone rubble chunks resting near the right broken arch & grass border for ruin storytelling!
        drawRubbleBlock(px, 86, 56, 6, 4, true);
        drawRubbleBlock(px, 92, 62, 5, 3, false);
        drawRubbleBlock(px, 95, 70, 5, 3, true);
        drawRubbleBlock(px, 89, 86, 6, 4, true);
        drawRubbleBlock(px, 96, 82, 5, 3, false);

        // Crisp high-contrast carved Golden Sun-Crest Keystone at the arch crown (x=46..57, y=2..13)!
        fillRect(px, 46, 2, 12, 12, OUTLINE);
        fillRect(px, 47, 3, 10, 10, STONE_DEEP);
        fillRect(px, 47, 3, 10, 1, STONE_SUN);
        fillRect(px, 48, 4, 8, 8, STONE_CRACK);
        int crestOuter = spent ? GOLD_FADED : GOLD_DARK;
        int crestMid = spent ? STONE_LIGHT : GOLD_MID;
        int crestCore = spent ? STONE_HI : GOLD_HI;
        // Sharp 8-ray golden sun relief carved into the dark recessed keystone niche.
        fillRect(px, 51, 4, 2, 8, crestMid);
        fillRect(px, 48, 7, 8, 2, crestMid);
        set(px, 49, 5, crestOuter); set(px, 54, 5, crestOuter);
        set(px, 49, 10, crestOuter); set(px, 54, 10, crestOuter);
        fillRect(px, 50, 6, 4, 4, crestMid);
        fillRect(px, 51, 7, 2, 2, crestCore);

        // Lush overhanging forest ivy draping across the sunlit arch crown & spilling over the stepped right fracture!
        drawArchFoliage(px, 23, 13, 11, 5);
        drawArchFoliage(px, 34, 7, 10, 4);
        drawArchFoliage(px, 57, 7, 7, 4);
        drawArchFoliage(px, 68, 20, 8, 4);
        drawIvyDrape(px, 25, 17, 15);
        drawIvyDrape(px, 32, 13, 11);
        drawIvyDrape(px, 39, 10, 7);
        drawIvyDrape(px, 61, 11, 13);
        drawIvyDrape(px, 72, 23, 14);
        drawFlower(px, 27, 14, FLOWER_WHITE);
        drawFlower(px, 37, 8, FLOWER_GOLD);
        drawFlower(px, 60, 8, FLOWER_ROSE);
        drawFlower(px, 70, 21, FLOWER_GOLD);
    }

    private static void drawArchPier(PixelWriter px, int x, int y, boolean left, boolean spent) {
        // Carved stone pier plinth & shaft supporting the sanctuary arch (width 10, height 31).
        fillRect(px, x - 1, y + 25, 12, 6, OUTLINE);
        fillRect(px, x, y + 26, 10, 1, STONE_SUN);
        fillRect(px, x, y + 27, 10, 2, STONE_LIGHT);
        fillRect(px, x, y + 29, 10, 1, STONE_DARK);

        fillRect(px, x, y, 10, 26, OUTLINE);
        for (int row = 1; row <= 24; row++) {
            boolean seam = (row == 7 || row == 13 || row == 19);
            for (int col = 1; col <= 8; col++) {
                int tone = seam ? STONE_CRACK
                        : (col <= 2 ? STONE_SUN : col <= 4 ? STONE_HI : col <= 6 ? STONE_LIGHT : STONE_DARK);
                set(px, x + col, y + row, tone);
            }
        }
        // Carved cornice capital under the arch spring-line.
        fillRect(px, x - 1, y + 1, 12, 4, OUTLINE);
        fillRect(px, x, y + 2, 10, 1, STONE_SUN);
        fillRect(px, x, y + 3, 10, 1, STONE_LIGHT);

        // Warm ancient carved rune motif etched vertically into the pier face.
        int groove = spent ? RUNE_SPENT : RUNE_CARVE;
        int spark = spent ? STONE_MID : RUNE_GLOW;
        fillRect(px, x + 4, y + 8, 2, 11, groove);
        if (!spent) {
            fillRect(px, x + 4, y + 10, 2, 2, spark);
            set(px, x + 4, y + 10, RUNE_BRIGHT);
            fillRect(px, x + 4, y + 15, 2, 2, spark);
        }
    }

    private static void drawSandstoneTier(PixelWriter px, int x, int y, int w, int h, int cut, int seed) {
        int topRows = Math.max(5, h / 2);

        // Organic weathered stone silhouette with natural corner chips.
        for (int row = 0; row < h; row++) {
            int inset = octInset(row, h, cut);
            int chipL = ((row + seed) % 8 == 0 && row > 2 && row < h - 2) ? 1 : 0;
            int chipR = ((row * 3 + seed) % 10 == 0 && row > 2 && row < h - 2) ? 1 : 0;
            fillRect(px, x + inset + chipL, y + row, w - 2 * inset - chipL - chipR, 1, OUTLINE);
        }

        // Sunlit warm ivory-sandstone top pavement with hand-laid flagstone variation.
        for (int row = 1; row < topRows; row++) {
            int inset = octInset(row, h, cut) + 1;
            int left = x + inset;
            int right = x + w - inset;
            for (int xx = left; xx < right; xx++) {
                int blockIdx = (xx - x + ((row / 3) * 5) + seed) / 11;
                int tone = (row == 1) ? STONE_SUN
                        : (row == 2 && (xx + seed) % 6 != 0) ? STONE_HI
                        : (blockIdx % 3 == 0) ? STONE_HI
                        : (blockIdx % 3 == 1) ? STONE_LIGHT : STONE_ALT;
                int hv = hash(xx, y + row, seed);
                if (hv == 0) tone = STONE_SUN;
                else if (hv == 1 && row > 2) tone = STONE_MID;
                set(px, xx, y + row, tone);
            }
        }

        // Crisp sunlit sandstone lip bevel.
        int lipIn = octInset(topRows, h, cut) + 1;
        for (int xx = x + lipIn; xx < x + w - lipIn; xx++) {
            int hv = hash(xx, y + topRows, seed + 5);
            set(px, xx, y + topRows, hv == 0 ? STONE_MID : (hv % 3 == 0 ? STONE_SUN : STONE_HI));
        }

        // Vertical carved sandstone masonry riser with mortar seams & grounded under-shadow.
        for (int row = topRows + 1; row < h - 1; row++) {
            int inset = octInset(row, h, cut) + 1;
            int left = x + inset;
            int right = x + w - inset;
            boolean lower = row >= h - 4;
            for (int xx = left; xx < right; xx++) {
                int blockIdx = (xx - x + ((row / 4) * 7) + seed) / 10;
                int tone = lower ? STONE_DEEP
                        : (blockIdx % 3 == 0) ? STONE_DARK : STONE_MID;
                int hv = hash(xx, y + row, seed + 13);
                if (!lower && hv == 0) tone = STONE_LIGHT;
                else if (hv == 1) tone = STONE_DEEP;
                set(px, xx, y + row, tone);
            }
        }

        // Hand-cut stone joints & weathering cracks.
        for (int bx = x + 13; bx < x + w - 11; bx += 12 + (seed % 3)) {
            fillRect(px, bx, y + topRows + 1, 1, Math.max(2, h - topRows - 2), STONE_CRACK);
            if (bx + 1 < x + w - 3) set(px, bx + 1, y + topRows + 2, STONE_HI);
        }
        if (h >= 20) {
            int midY = y + topRows + (h - topRows) / 2;
            int midIn = octInset(midY - y, h, cut) + 2;
            for (int xx = x + midIn; xx < x + w - midIn; xx++) {
                if ((xx + seed) % 7 != 0) set(px, xx, midY, STONE_CRACK);
            }
        }
        set(px, x + 16, y + 3, STONE_CRACK);
        set(px, x + 17, y + 4, STONE_CRACK);
        set(px, x + w - 18, y + 4, STONE_CRACK);
    }

    /** Ancient sandstone front stairs draped with a royal weathered crimson-and-gold ceremonial carpet! */
    private static void drawStepsAndRunnerCarpet(PixelWriter px, boolean spent) {
        int[][] treads = {
                {42, 72, 20, 5},
                {39, 78, 26, 5},
                {36, 84, 32, 5}
        };
        for (int i = 0; i < treads.length; i++) {
            int sx = treads[i][0], sy = treads[i][1], sw = treads[i][2], sh = treads[i][3];
            fillRect(px, sx, sy, sw, sh + 1, OUTLINE);
            for (int xx = sx + 1; xx < sx + sw - 1; xx++) {
                set(px, xx, sy + 1, ((xx + i) % 5 == 0) ? STONE_LIGHT : STONE_SUN);
                set(px, xx, sy + 2, STONE_HI);
                set(px, xx, sy + 3, STONE_MID);
                set(px, xx, sy + 4, STONE_DARK);
            }
            fillRect(px, sx + sw / 4, sy + 1, 1, sh - 1, STONE_CRACK);
            fillRect(px, sx + (3 * sw) / 4, sy + 1, 1, sh - 1, STONE_CRACK);
        }
        // Flanking carved stair cheek blocks.
        for (int side : new int[]{33, 67}) {
            fillRect(px, side, 73, 4, 16, OUTLINE);
            fillRect(px, side + 1, 74, 2, 2, STONE_SUN);
            fillRect(px, side + 1, 76, 2, 6, STONE_LIGHT);
            fillRect(px, side + 1, 82, 2, 6, STONE_DARK);
        }

        // Royal weathered crimson-and-gold runner carpet flowing gracefully down the stone steps!
        int cl = 46, cr = 57;
        int trim = spent ? GOLD_FADED : GOLD_MID;
        int trimHi = spent ? STONE_HI : GOLD_HI;
        for (int yy = 63; yy <= 89; yy++) {
            // Subtle step shading across risers so the carpet hugs every stair tread in 2.5D!
            boolean riser = (yy == 70 || yy == 71 || yy == 76 || yy == 77 || yy == 82 || yy == 83 || yy == 88);
            boolean fringe = (yy == 89);
            set(px, cl - 1, yy, OUTLINE);
            set(px, cr + 1, yy, OUTLINE);
            for (int xx = cl; xx <= cr; xx++) {
                if (fringe) {
                    set(px, xx, yy, (xx % 2 == 0) ? trim : OUTLINE);
                    continue;
                }
                boolean border = (xx == cl || xx == cr);
                int tone;
                if (border) tone = riser ? GOLD_DARK : (xx == cl ? trimHi : trim);
                else if (riser) tone = CARPET_DEEP;
                else tone = (xx <= 50) ? CARPET_HI : (xx <= 54 ? CARPET_MID : CARPET_DARK);
                set(px, xx, yy, tone);
            }
        }
        // Woven golden diamond motif centered on the runner treads.
        for (int cy : new int[]{67, 74, 80, 86}) {
            set(px, 51, cy, trimHi);
            set(px, 52, cy, trimHi);
            set(px, 51, cy - 1, trim);
            set(px, 52, cy + 1, trim);
        }
    }

    private static void drawSanctuaryCarvings(PixelWriter px, boolean spent) {
        int base = spent ? RUNE_SPENT : RUNE_CARVE;
        int warm = spent ? STONE_MID : RUNE_GLOW;
        int bright = spent ? STONE_LIGHT : RUNE_BRIGHT;

        int cx = 52, cy = 65;
        for (int a = 0; a < 32; a++) {
            if (a % 8 == 3) continue;
            double rad = a * Math.PI * 2.0 / 32.0;
            int rx = cx + (int) Math.round(Math.cos(rad) * 30.0);
            int ry = cy + (int) Math.round(Math.sin(rad) * 8.2);
            // Keep carpet runner clean where it crosses the front steps.
            if (ry > 62 && rx >= 44 && rx <= 59) continue;
            set(px, rx, ry, a % 4 == 0 ? warm : base);
            if (!spent && a % 8 == 0) set(px, rx, ry - 1, bright);
        }
    }

    private static void drawBrazierPedestal(PixelWriter px, int x, int y, boolean leftSide, boolean spent) {
        // Warm sunlit sandstone brazier pillar (width 12, height 27).
        fillRect(px, x, y + 21, 12, 7, OUTLINE);
        fillRect(px, x + 1, y + 22, 10, 1, STONE_SUN);
        fillRect(px, x + 1, y + 23, 7, 3, STONE_LIGHT);
        fillRect(px, x + 8, y + 23, 3, 3, STONE_DARK);
        fillRect(px, x + 1, y + 26, 10, 1, STONE_DEEP);

        fillRect(px, x + 1, y + 8, 10, 14, OUTLINE);
        for (int row = 9; row <= 20; row++) {
            boolean seam = (row == 13 || row == 17);
            for (int col = 2; col <= 9; col++) {
                int tone = seam ? STONE_CRACK
                        : (col <= 3 ? STONE_SUN : col <= 5 ? STONE_HI : col <= 7 ? STONE_LIGHT : STONE_DARK);
                set(px, x + col, y + row, tone);
            }
        }
        // Carved stone fire bowl with warm golden rim ornament.
        fillRect(px, x, y + 2, 12, 7, OUTLINE);
        fillRect(px, x + 1, y + 3, 10, 1, STONE_SUN);
        fillRect(px, x + 1, y + 4, 7, 2, STONE_HI);
        fillRect(px, x + 8, y + 4, 3, 2, STONE_MID);
        fillRect(px, x + 2, y + 6, 8, 2, STONE_DARK);
        fillRect(px, x + 2, y + 2, 8, 2, CHARCOAL);
        // Subtle antique gold corner medallions on the stone bowl.
        int med = spent ? GOLD_FADED : GOLD_MID;
        fillRect(px, x + 5, y + 4, 2, 2, med);
        if (!spent) set(px, x + 5, y + 4, GOLD_HI);

        // Creeping emerald ivy climbing the stone brazier.
        if (leftSide) {
            fillRect(px, x + 1, y + 11, 3, 4, MOSS_DARK);
            fillRect(px, x + 2, y + 11, 2, 2, MOSS_HI);
            fillRect(px, x + 2, y + 15, 2, 4, MOSS_MID);
        } else {
            fillRect(px, x + 8, y + 10, 3, 4, MOSS_DARK);
            fillRect(px, x + 8, y + 10, 2, 2, MOSS_HI);
            fillRect(px, x + 7, y + 14, 3, 3, MOSS_MID);
        }

        if (spent) {
            fillRect(px, x + 4, y + 1, 4, 1, STONE_DARK);
            set(px, x + 5, y, SMOKE_A);
            set(px, x + 6, y - 2, SMOKE_A);
            set(px, x + 5, y - 4, SMOKE_B);
            set(px, x + 6, y - 6, SMOKE_B);
        } else {
            fillRect(px, x + 3, y + 1, 6, 2, EMBER);
            fillRect(px, x + 3, y - 2, 6, 4, FLAME_RED);
            fillRect(px, x + 4, y - 5, 4, 4, FLAME_ORANGE);
            set(px, leftSide ? x + 5 : x + 6, y - 7, FLAME_RED);
            set(px, leftSide ? x + 6 : x + 5, y - 6, FLAME_GOLD);
            fillRect(px, x + 4, y - 1, 4, 3, FLAME_GOLD);
            fillRect(px, x + 5, y, 2, 2, FLAME_CORE);
        }
    }

    private static void drawCentralAltarTable(PixelWriter px, boolean spent) {
        // Carved sandstone pedestal base (x=37..66, y=58..65).
        fillRect(px, 37, 58, 30, 7, OUTLINE);
        fillRect(px, 38, 59, 28, 1, STONE_SUN);
        fillRect(px, 38, 60, 20, 3, STONE_LIGHT);
        fillRect(px, 58, 60, 8, 3, STONE_DARK);
        fillRect(px, 38, 63, 28, 1, STONE_DEEP);

        // Sculpted hourglass ivory-sandstone pedestal (y=49..58).
        for (int y = 49; y <= 58; y++) {
            int half = (y <= 50 || y >= 57) ? 11 : 9;
            int l = 52 - half, r = 52 + half - 1;
            set(px, l, y, OUTLINE);
            set(px, r, y, OUTLINE);
            for (int x = l + 1; x < r; x++) {
                int tone = x <= l + 3 ? STONE_SUN : x <= l + 6 ? STONE_HI : x >= r - 3 ? STONE_DARK : STONE_LIGHT;
                set(px, x, y, tone);
            }
        }

        // Broad sunlit sandstone altar tabletop slab (x=33..70, y=45..51).
        fillRect(px, 33, 45, 38, 6, OUTLINE);
        fillRect(px, 34, 46, 36, 2, STONE_SUN);
        fillRect(px, 34, 48, 25, 2, STONE_HI);
        fillRect(px, 59, 48, 11, 2, STONE_MID);
        // Subtle moss corner kiss.
        fillRect(px, 34, 49, 3, 2, MOSS_DARK);
        set(px, 35, 48, MOSS_HI);

        // Crimson-and-gold altar drape hanging gracefully off the front of the tabletop, meeting the stair runner!
        int cl = 46, cr = 57;
        int trim = spent ? GOLD_FADED : GOLD_MID;
        int trimHi = spent ? STONE_HI : GOLD_HI;
        fillRect(px, cl - 1, 47, 14, 17, OUTLINE);
        for (int yy = 48; yy <= 62; yy++) {
            for (int xx = cl; xx <= cr; xx++) {
                boolean border = (xx == cl || xx == cr || yy == 62);
                boolean fold = (xx == 49 || xx == 54);
                int tone = border ? (xx == cl ? trimHi : trim)
                        : fold ? CARPET_DARK
                        : (xx < 51 ? CARPET_HI : CARPET_MID);
                if (yy >= 60 && !border) tone = CARPET_DEEP;
                set(px, xx, yy, tone);
            }
        }
        // Embroidered golden sun-chalice crest on the front altar cloth.
        fillRect(px, 51, 52, 2, 5, trimHi);
        fillRect(px, 49, 54, 6, 1, trimHi);
        set(px, 51, 51, trim);
        set(px, 52, 51, trim);

        // Carved stone sacred flame chalice bowl centered on the altar table (x=42..61, y=42..47).
        fillRect(px, 42, 42, 20, 6, OUTLINE);
        fillRect(px, 43, 43, 18, 1, STONE_SUN);
        fillRect(px, 43, 44, 12, 2, STONE_LIGHT);
        fillRect(px, 55, 44, 6, 2, STONE_DARK);
        fillRect(px, 44, 46, 16, 1, STONE_DEEP);
        if (!spent) {
            fillRect(px, 45, 42, 14, 1, EMBER);
            fillRect(px, 47, 42, 10, 1, FLAME_ORANGE);
            fillRect(px, 49, 42, 6, 1, FLAME_GOLD);
            fillRect(px, 51, 42, 2, 1, FLAME_CORE);
        } else {
            fillRect(px, 45, 42, 14, 1, CHARCOAL);
            fillRect(px, 49, 42, 6, 1, STONE_MID);
        }

        // Warm glowing beeswax candles flanking the stone chalice & resting by the steps.
        drawWaxCandle(px, 36, 41, 5, spent);
        drawWaxCandle(px, 39, 43, 3, spent);
        drawWaxCandle(px, 64, 42, 4, spent);
        drawWaxCandle(px, 67, 43, 3, spent);
        // Step-side candle with clean dark backing (stops at x=32 so x=33 left stair cheek outline stays crisp).
        fillRect(px, 28, 76, 5, 6, STONE_DEEP);
        drawWaxCandle(px, 30, 76, 4, spent);
    }

    private static void drawWaxCandle(PixelWriter px, int x, int topY, int bodyH, boolean spent) {
        fillRect(px, x - 1, topY, 4, bodyH + 1, OUTLINE);
        fillRect(px, x, topY, 1, bodyH, WAX_HI);
        fillRect(px, x + 1, topY, 1, bodyH, WAX_MID);
        set(px, x + 1, topY + bodyH - 1, WAX_SHADE);
        set(px, x, topY + 2, WAX_HI);
        if (spent) {
            set(px, x, topY - 1, CHARCOAL);
            set(px, x + 1, topY - 2, SMOKE_B);
        } else {
            set(px, x, topY - 1, FLAME_CORE);
            set(px, x + 1, topY - 1, FLAME_GOLD);
            set(px, x, topY - 2, FLAME_ORANGE);
            set(px, x + 1, topY - 2, FLAME_RED);
            set(px, x, topY - 3, FLAME_GOLD);
        }
    }

    /**
     * Blooming crimson-gold Sacred Lotus Flame hovering majestically inside the sandstone archway!
     * Centered on x = 51.5..52, y = 21..38. Zero sci-fi edges — pure organic sculpted fantasy flame petals.
     */
    private static void drawBloomingLotusFlame(PixelWriter px) {
        String[] lotus = {
                ".........G..........",
                "........ORO.........",
                ".......ROGOR........",
                "......ROGGOR........",
                "....R.ROGGOR.R......",
                "...ROR.OGCOR.OR.....",
                "...ROGROGCCOGOR.....",
                "..KROGGOGCCGOGOK....",
                "..KRRGGCGCCGGRRK....",
                ".KDRRGGCCCCGGRRDK...",
                ".KDRRGGCCCCGGRRDK...",
                ".KDDDRGGCCGGDRDDK...",
                "..KDDDRGGGGDRDDK....",
                "..KDDDORGGRODDDK....",
                "...KDDORRRRODDK.....",
                "....KDDDRRRDDK......",
                ".....KKDDDDKK.......",
                ".......KKKK........."
        };
        int ox = 43, oy = 21;
        for (int row = 0; row < lotus.length; row++) {
            for (int col = 0; col < lotus[row].length(); col++) {
                int color = switch (lotus[row].charAt(col)) {
                    case 'K' -> OUTLINE;
                    case 'D' -> FLAME_DEEP;
                    case 'R' -> FLAME_RED;
                    case 'O' -> FLAME_ORANGE;
                    case 'G' -> FLAME_GOLD;
                    case 'C' -> FLAME_CORE;
                    default -> 0;
                };
                if (color != 0) set(px, ox + col, oy + row, color);
            }
        }
        // Dancing warm golden embers & forest fireflies glowing inside the stone arch hollow!
        set(px, 52, 17, FLAME_CORE);
        set(px, 50, 19, FLAME_GOLD);
        set(px, 41, 25, FLAME_GOLD);
        set(px, 63, 24, FLAME_ORANGE);
        set(px, 37, 32, FLAME_GOLD);
        set(px, 67, 31, FLAME_GOLD);
        set(px, 44, 39, FLAME_ORANGE);
        set(px, 60, 39, FLAME_GOLD);
        set(px, 52, 14, FIREFLY);
    }

    private static void drawSpentIncenseAndFireflies(PixelWriter px) {
        // Serene curling ivory smoke rising peacefully into the sunlit arch hollow.
        int[][] wisp = {
                {51, 40, SMOKE_A}, {52, 40, SMOKE_A}, {52, 39, SMOKE_A}, {53, 37, SMOKE_A},
                {53, 35, SMOKE_A}, {52, 33, SMOKE_A}, {51, 31, SMOKE_A}, {51, 29, SMOKE_B},
                {52, 27, SMOKE_B}, {53, 25, SMOKE_B}, {52, 23, SMOKE_B}, {51, 21, SMOKE_B}
        };
        for (int[] p : wisp) set(px, p[0], p[1], p[2]);
        // Two gentle golden forest fireflies lingering beneath the ancient arch.
        set(px, 41, 26, FIREFLY);
        set(px, 63, 29, FIREFLY);
    }

    private static void drawArchFoliage(PixelWriter px, int x, int y, int w, int h) {
        fillRect(px, x, y + 1, w, h, OUTLINE_MOSS);
        fillRect(px, x + 1, y, Math.max(1, w - 2), h, MOSS_DARK);
        fillRect(px, x + 1, y, Math.max(1, w - 3), Math.max(1, h - 1), MOSS_MID);
        fillRect(px, x + 2, y, Math.max(1, w - 5), 1, MOSS_SUN);
        if (w >= 6) set(px, x + w - 3, y + 1, MOSS_HI);
    }

    private static void drawMossCluster(PixelWriter px, int x, int y, int w, int h) {
        fillRect(px, x, y + 1, w, Math.max(1, h - 1), OUTLINE_MOSS);
        fillRect(px, x + 1, y, Math.max(1, w - 2), h, MOSS_DARK);
        fillRect(px, x + 1, y, Math.max(1, w - 3), Math.max(1, h - 1), MOSS_MID);
        if (w >= 4) set(px, x + 2, y, MOSS_HI);
        if (w >= 6) set(px, x + w - 3, y + 1, MOSS_SUN);
    }

    private static void drawIvyDrape(PixelWriter px, int x, int y, int len) {
        for (int i = 0; i < len; i++) {
            int dx = (i % 4 == 1) ? 1 : (i % 4 == 3 ? -1 : 0);
            int tone = i < 2 ? MOSS_SUN : i < 4 ? MOSS_HI : i % 2 == 0 ? MOSS_MID : MOSS_DARK;
            set(px, x + dx, y + i, tone);
            if (i % 3 == 0) set(px, x + dx + 1, y + i, MOSS_DEEP);
        }
    }

    private static void drawFlower(PixelWriter px, int x, int y, int petal) {
        set(px, x, y, petal);
        set(px, x + 1, y, petal);
        set(px, x, y - 1, petal);
        set(px, x + 1, y - 1, FLOWER_GOLD);
        set(px, x, y + 1, MOSS_DARK);
    }

    private static void drawPebble(PixelWriter px, int x, int y, int w, int h) {
        fillRect(px, x, y, w, h, OUTLINE);
        fillRect(px, x + 1, y, Math.max(1, w - 2), Math.max(1, h - 1), STONE_HI);
    }

    private static void drawRubbleBlock(PixelWriter px, int x, int y, int w, int h, boolean mossy) {
        fillRect(px, x, y + h, w, 1, SHADOW);
        fillRect(px, x, y, w, h, OUTLINE);
        fillRect(px, x + 1, y + 1, Math.max(1, w - 2), 1, STONE_SUN);
        if (h > 3) fillRect(px, x + 1, y + 2, Math.max(1, w - 2), h - 3, STONE_LIGHT);
        if (mossy && w >= 5) {
            set(px, x + 1, y + 1, MOSS_HI);
            set(px, x + 2, y + 1, MOSS_MID);
        }
    }

    private static int octInset(int row, int h, int cut) {
        if (row < cut) return cut - row;
        if (row >= h - cut) return cut - (h - 1 - row);
        return 0;
    }

    private static int hash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return Math.floorMod(h ^ (h >>> 16), 9);
    }

    private static void fillEllipse(PixelWriter px, int cx, int cy, int rx, int ry, int argb) {
        for (int y = cy - ry; y <= cy + ry; y++) {
            for (int x = cx - rx; x <= cx + rx; x++) {
                double dx = (x - cx) / (double) rx;
                double dy = (y - cy) / (double) ry;
                if (dx * dx + dy * dy <= 1.0) set(px, x, y, argb);
            }
        }
    }

    private static void fillRect(PixelWriter px, int x, int y, int w, int h, int argb) {
        for (int yy = y; yy < y + h; yy++) {
            for (int xx = x; xx < x + w; xx++) set(px, xx, yy, argb);
        }
    }

    private static void set(PixelWriter px, int x, int y, int argb) {
        if (x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT) px.setArgb(x, y, argb);
    }
}
