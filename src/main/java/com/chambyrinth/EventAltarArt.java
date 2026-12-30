package com.chambyrinth;

import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;

/**
 * Pure-code 1px world-grid (renders crisp 2px at WORLD_ZOOM) pixel art for the sacrificial stone Altar (旧炉祭坛):
 * stepped runic dais, twin stone candle pillars, slender pedestal tray, and a floating crimson blood-pact crystal.
 */
final class EventAltarArt {
    static final int WIDTH = 64;
    static final int HEIGHT = 58;

    private static final int INK = 0xFF131822;
    private static final int SHADOW_OUTER = 0x340B1412;
    private static final int SHADOW = 0x6C0B1412;

    private static final int STONE_DARK = 0xFF2B3746;
    private static final int STONE_MID = 0xFF445468;
    private static final int STONE_TOP = 0xFF697E94;
    private static final int STONE_HI = 0xFF93AAC0;
    private static final int STONE_CRACK = 0xFF1E2733;
    private static final int MOSS_DARK = 0xFF336041;
    private static final int MOSS_HI = 0xFF5A9458;

    private static final int BRASS_DARK = 0xFF7B4C22;
    private static final int BRASS_MID = 0xFFC98A3C;
    private static final int BRASS_HI = 0xFFF4D078;

    private static final int RUNE_DARK = 0xFF6E162B;
    private static final int RUNE_RED = 0xFFDC3458;
    private static final int RUNE_HI = 0xFFFF90A6;
    private static final int RUNE_DIM = 0xFF354558;
    private static final int RUNE_SPENT = 0xFF4C6878;

    private static final int GEM_EDGE = 0xFF5A0E24;
    private static final int GEM_DARK = 0xFFA21C3C;
    private static final int GEM_MID = 0xFFE6385C;
    private static final int GEM_HI = 0xFFFF8CA2;
    private static final int GEM_SPEC = 0xFFFFF4D6;

    private static final int FLAME_RED = 0xFFE23E58;
    private static final int FLAME_GOLD = 0xFFFFCC62;
    private static final int FLAME_CORE = 0xFFFFF8D8;

    private static final int SMOKE_A = 0x769EB8CA;
    private static final int SMOKE_B = 0x4288A8BC;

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

        // 1. Soft two-step pixel ground shadow matching top-down meadow lighting.
        fillEllipse(px, 32, 48, 29, 8, SHADOW_OUTER);
        fillEllipse(px, 32, 48, 26, 6, SHADOW);

        // 2. Wide stepped octagonal ancient stone altar dais (y=35..53).
        drawStoneOctagon(px, 4, 37, 56, 16, 6);
        drawStoneOctagon(px, 10, 33, 44, 13, 5);

        // 3. Carved sacrificial octagon rune circuit inlaid on the stone dais.
        drawDaisRunes(px, spent);

        // 4. Moss tufts growing along the weathered outer stone steps.
        drawMoss(px, 7, 45);
        drawMoss(px, 51, 46);
        drawMoss(px, 16, 51);
        drawMoss(px, 43, 50);

        // 5. Twin symmetrical carved stone candle pillars flanking the altar.
        drawPillar(px, 7, 22, spent);
        drawPillar(px, 49, 22, spent);

        // 6. Central slender hour-glass stone sacrificial pedestal & engraved brass offering basin.
        drawCentralPedestal(px, spent);

        // 7. Floating crimson Blood-Pact Crystal (lit) or peaceful ascended wisp (spent).
        if (spent) {
            drawAscendedWisp(px);
        } else {
            drawFloatingCrystal(px);
        }
        return img;
    }

    private static void drawStoneOctagon(PixelWriter px, int x, int y, int w, int h, int cut) {
        int b = y + h - 1;
        fillOctagon(px, x, y, w, h, cut, INK);
        fillOctagon(px, x + 1, y + 1, w - 2, h - 2, Math.max(1, cut - 1), STONE_MID);

        int topRows = Math.max(4, h / 2);
        for (int row = y + 1; row < y + topRows; row++) {
            int inset = Math.max(0, (cut - 1) - (row - (y + 1)));
            int tone = row == y + 1 ? STONE_HI : STONE_TOP;
            fillRect(px, x + 1 + inset, row, w - 2 - 2 * inset, 1, tone);
        }
        // Crisp horizontal bevel highlight at front step edge.
        fillRect(px, x + 2, y + topRows, w - 4, 1, STONE_HI);
        // Bottom shadowed stone chamfer.
        for (int row = b - cut + 1; row < b; row++) {
            int inset = Math.max(0, (cut - 1) - (b - 1 - row));
            fillRect(px, x + 1 + inset, row, w - 2 - 2 * inset, 1, STONE_DARK);
        }
        // Subtle masonry joints.
        fillRect(px, x + w / 3, y + topRows + 1, 1, b - (y + topRows) - 2, STONE_CRACK);
        fillRect(px, x + (2 * w) / 3, y + topRows + 1, 1, b - (y + topRows) - 2, STONE_CRACK);
        set(px, x + 12, y + 3, STONE_CRACK);
        set(px, x + w - 13, y + 4, STONE_CRACK);
    }

    private static void drawDaisRunes(PixelWriter px, boolean spent) {
        int outer = spent ? RUNE_DIM : RUNE_DARK;
        int bright = spent ? RUNE_SPENT : RUNE_RED;
        int glint = spent ? STONE_TOP : RUNE_HI;

        // Carved ritual ring trace around the upper dais surface (centered at 32, 39).
        int cx = 32, cy = 39;
        for (int a = 0; a < 24; a++) {
            double rad = a * Math.PI * 2.0 / 24.0;
            int rx = cx + (int) Math.round(Math.cos(rad) * 16);
            int ry = cy + (int) Math.round(Math.sin(rad) * 4.5);
            set(px, rx, ry, a % 3 == 0 ? bright : outer);
        }
        // 4 cardinal glowing sacrifice rune stones inlaid in the outer corners.
        int[][] corners = {{13, 41}, {49, 41}, {18, 48}, {44, 48}};
        for (int[] c : corners) {
            fillRect(px, c[0], c[1], 2, 2, bright);
            set(px, c[0], c[1], glint);
        }
    }

    private static void drawPillar(PixelWriter px, int x, int y, boolean spent) {
        // Base plinth (x..x+7, y+15..y+19)
        fillRect(px, x, y + 15, 8, 5, INK);
        fillRect(px, x + 1, y + 16, 6, 1, STONE_HI);
        fillRect(px, x + 1, y + 17, 6, 2, STONE_MID);
        fillRect(px, x + 5, y + 17, 2, 2, STONE_DARK);

        // Slender carved stone shaft (x+1..x+6, y+5..y+15)
        fillRect(px, x + 1, y + 5, 6, 11, INK);
        fillRect(px, x + 2, y + 6, 2, 9, STONE_TOP);
        fillRect(px, x + 4, y + 6, 1, 9, STONE_MID);
        fillRect(px, x + 5, y + 6, 1, 9, STONE_DARK);
        // Vertical carved rune slit on each pillar
        fillRect(px, x + 3, y + 8, 1, 5, spent ? STONE_CRACK : RUNE_RED);
        if (!spent) set(px, x + 3, y + 9, RUNE_HI);

        // Brass candle cup capital (x..x+7, y+2..y+5)
        fillRect(px, x, y + 2, 8, 4, INK);
        fillRect(px, x + 1, y + 3, 4, 1, BRASS_HI);
        fillRect(px, x + 5, y + 3, 2, 1, BRASS_MID);
        fillRect(px, x + 1, y + 4, 6, 1, BRASS_DARK);

        // Tiny altar spirit flame (lit) or thin smoke curl (spent)
        if (spent) {
            set(px, x + 3, y + 1, STONE_DARK);
            set(px, x + 4, y, SMOKE_A);
            set(px, x + 3, y - 2, SMOKE_B);
        } else {
            fillRect(px, x + 2, y - 1, 4, 3, FLAME_RED);
            fillRect(px, x + 3, y - 2, 2, 2, FLAME_RED);
            fillRect(px, x + 3, y - 1, 2, 2, FLAME_GOLD);
            set(px, x + 3, y, FLAME_CORE);
        }
    }

    private static void drawCentralPedestal(PixelWriter px, boolean spent) {
        // Wide carved pedestal foot (x=23..40, y=38..42)
        fillRect(px, 23, 38, 18, 5, INK);
        fillRect(px, 24, 39, 16, 1, STONE_HI);
        fillRect(px, 24, 40, 12, 2, STONE_MID);
        fillRect(px, 36, 40, 4, 2, STONE_DARK);

        // Slender tapered temple pedestal waist (x=26..37, y=28..38) — clearly an altar, NOT a fat furnace!
        for (int y = 28; y <= 38; y++) {
            int half = (y <= 30 || y >= 36) ? 6 : 5;
            int l = 32 - half, r = 32 + half - 1;
            set(px, l, y, INK);
            set(px, r, y, INK);
            for (int x = l + 1; x < r; x++) {
                int tone = x <= l + 2 ? STONE_HI : x <= l + 4 ? STONE_TOP : x >= r - 2 ? STONE_DARK : STONE_MID;
                set(px, x, y, tone);
            }
        }
        // Central vertical altar sigil carved into the pedestal front
        int sigilOuter = spent ? STONE_CRACK : RUNE_DARK;
        int sigilCore = spent ? RUNE_SPENT : RUNE_RED;
        fillRect(px, 31, 31, 2, 5, sigilOuter);
        fillRect(px, 30, 32, 4, 2, sigilCore);
        if (!spent) set(px, 31, 32, RUNE_HI);

        // Top flared stone altar table slab & inlaid brass offering tray (x=21..42, y=23..28)
        fillRect(px, 21, 23, 22, 6, INK);
        fillRect(px, 22, 24, 20, 2, STONE_HI);
        fillRect(px, 22, 26, 14, 2, STONE_MID);
        fillRect(px, 36, 26, 6, 2, STONE_DARK);

        // Recessed forged brass offering bowl on top of the stone slab (x=24..39, y=22..25)
        fillRect(px, 24, 22, 16, 4, INK);
        fillRect(px, 25, 23, 10, 1, BRASS_HI);
        fillRect(px, 35, 23, 4, 1, BRASS_MID);
        fillRect(px, 25, 24, 14, 1, BRASS_DARK);
        // Subtle glow reflected on offering tray
        if (!spent) {
            fillRect(px, 28, 22, 8, 1, RUNE_RED);
            fillRect(px, 30, 22, 4, 1, FLAME_GOLD);
        } else {
            fillRect(px, 29, 22, 6, 1, RUNE_SPENT);
        }
    }

    private static void drawFloatingCrystal(PixelWriter px) {
        // Levitating faceted crimson Blood-Pact Crystal suspended above the offering tray (y=6..19).
        String[] crystal = {
                ".....KK.....",
                "....KGGK....",
                "...KGSSGK...",
                "..KGHSSMGK..",
                ".KGHSMMMDGK.",
                "KGHSMMMMMDGK",
                "KGSMMMMMDDGK",
                ".KGMMMMDDGK.",
                "..KGMMDDGK..",
                "...KGDDGK...",
                "....KGGK....",
                ".....KK....."
        };
        int ox = 26, oy = 6;
        for (int row = 0; row < crystal.length; row++) {
            for (int col = 0; col < crystal[row].length(); col++) {
                int color = switch (crystal[row].charAt(col)) {
                    case 'K' -> INK;
                    case 'G' -> GEM_EDGE;
                    case 'D' -> GEM_DARK;
                    case 'M' -> GEM_MID;
                    case 'H' -> GEM_HI;
                    case 'S' -> GEM_SPEC;
                    default -> 0;
                };
                if (color != 0) set(px, ox + col, oy + row, color);
            }
        }
        // Subtle brass orbital halo brackets & floating crimson sparks around the crystal.
        fillRect(px, 23, 12, 2, 1, BRASS_HI);
        fillRect(px, 39, 12, 2, 1, BRASS_MID);
        set(px, 25, 19, FLAME_GOLD);
        set(px, 38, 18, RUNE_HI);
        set(px, 32, 4, GEM_SPEC);
    }

    private static void drawAscendedWisp(PixelWriter px) {
        // Quiet rising silver-cyan incense wisp above the emptied offering basin.
        int[][] wisp = {
                {31, 20, SMOKE_A}, {32, 20, SMOKE_A}, {32, 19, SMOKE_A},
                {33, 17, SMOKE_A}, {32, 15, SMOKE_B}, {31, 13, SMOKE_B}, {32, 11, SMOKE_B}
        };
        for (int[] p : wisp) set(px, p[0], p[1], p[2]);
    }

    private static void drawMoss(PixelWriter px, int x, int y) {
        fillRect(px, x, y + 1, 4, 2, MOSS_DARK);
        fillRect(px, x + 1, y, 2, 2, MOSS_HI);
        set(px, x + 3, y + 1, MOSS_HI);
    }

    private static void fillOctagon(PixelWriter px, int x, int y, int w, int h, int cut, int argb) {
        for (int row = 0; row < h; row++) {
            int inset = 0;
            if (row < cut) inset = cut - row;
            else if (row >= h - cut) inset = cut - (h - 1 - row);
            fillRect(px, x + inset, y + row, w - 2 * inset, 1, argb);
        }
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
