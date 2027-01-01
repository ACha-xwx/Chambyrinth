package com.chambyrinth;

import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;

/**
 * Pure-code 1px world-grid (renders crisp 192x184 at WORLD_ZOOM = 2) pixel art for the Stage 1-3
 * Woodland Trial Belfry (试炼钟):
 * - Sunlit ivory-sandstone stepped dais & 3-step front stairway with crimson-gold ceremonial runner
 * - Carved honey-cedar timber belfry posts, knee-braces, rear open balustrade & hammered-brass joinery
 * - Sweeping autumn-terracotta scalloped shingle temple roof with emerald forest moss & twin-scroll bronze finial
 * - Twin hanging eaves forest lanterns, heraldic crimson-gold battle pennants & climbing ivy wildflowers
 * - Massive hammered antique-bronze war-bell with verdigris patina flecks, bright amber trial runes & ivory-gold tassel
 * - Suspended brass-banded oak temple striker log (撞钟木) hung on twin taut braided hemp ropes from the eaves beam
 * Also renders a dynamic-free belfry frame (omitting bell, striker log & hanging lanterns) plus analytically rotated
 * sprites so TrialBellTollFx animates the rope-hung striker pendulum, swinging bell, and swaying lanterns seamlessly.
 */
final class EventTrialBellArt {
    static final int WIDTH = 96;
    static final int HEIGHT = 92;

    /** Sprite-local pivot where the bronze bell yoke hooks beneath the oak crossbeam. */
    static final int BELL_PIVOT_X = 48;
    static final int BELL_PIVOT_Y = 29;
    /** Sprite-local right flared rim point where the suspended oak striker log impacts the bronze bell. */
    static final int BELL_STRIKE_X = 61;
    static final int BELL_STRIKE_Y = 52;
    /** Sprite-local eaves beam hook anchors for the two braided ropes suspending the oak striker log. */
    static final int ROPE_HOOK_LEFT_X = 69;
    static final int ROPE_HOOK_RIGHT_X = 78;
    static final int ROPE_HOOK_Y = 28;
    static final double ROPE_LENGTH = 23.0;
    /** Sprite-local outer eaves suspension hooks for the twin hanging forest lanterns. */
    static final int LEFT_LANTERN_X = 11;
    static final int RIGHT_LANTERN_X = 85;
    static final int LANTERN_HOOK_Y = 24;

    // Warm sunlit ruin & timber outlines (zero cold steel/cyber tint).
    private static final int OUTLINE = 0xFF281D16;
    private static final int OUTLINE_STONE = 0xFF33261E;
    private static final int OUTLINE_MOSS = 0xFF22391C;
    private static final int SHADOW_OUTER = 0x30141C0E;
    private static final int SHADOW = 0x66141C0E;

    // Sunlit ancient ivory-sandstone masonry (cohesive with Stage 1-2 Sanctuary Altar).
    private static final int STONE_CRACK = 0xFF473A2F;
    private static final int STONE_DEEP = 0xFF5D4F40;
    private static final int STONE_DARK = 0xFF796956;
    private static final int STONE_MID = 0xFF998972;
    private static final int STONE_ALT = 0xFFA9987E;
    private static final int STONE_LIGHT = 0xFFC8B99D;
    private static final int STONE_HI = 0xFFE2D6BA;
    private static final int STONE_SUN = 0xFFF5ECD4;

    // Carved woodland cedar & honey-oak timber beams.
    private static final int WOOD_DEEP = 0xFF3D2216;
    private static final int WOOD_DARK = 0xFF59331F;
    private static final int WOOD_MID = 0xFF7A4A2C;
    private static final int WOOD_LIGHT = 0xFFA26B3E;
    private static final int WOOD_HI = 0xFFC68F5A;
    private static final int WOOD_SHADE = 0xFF2D1910;

    // Weathered autumn-terracotta temple roof shingles (rich complementary contrast on green meadow).
    private static final int ROOF_DEEP = 0xFF4A1B18;
    private static final int ROOF_DARK = 0xFF6E2821;
    private static final int ROOF_MID = 0xFF963B2C;
    private static final int ROOF_LIGHT = 0xFFBC543A;
    private static final int ROOF_HI = 0xFFD9764E;
    private static final int ROOF_SUN = 0xFFED9E6A;

    // Lush emerald moss, hanging ivy & wild meadow blossoms.
    private static final int MOSS_DEEP = 0xFF274A1E;
    private static final int MOSS_DARK = 0xFF3D6929;
    private static final int MOSS_MID = 0xFF5A8A35;
    private static final int MOSS_HI = 0xFF88B44A;
    private static final int MOSS_SUN = 0xFFB0D15D;
    private static final int FLOWER_WHITE = 0xFFFFF8E2;
    private static final int FLOWER_GOLD = 0xFFFFCC58;

    // Weathered crimson-and-gold heraldic pennants & stair runner.
    private static final int CLOTH_DEEP = 0xFF59161D;
    private static final int CLOTH_DARK = 0xFF87222B;
    private static final int CLOTH_MID = 0xFFB8323B;
    private static final int CLOTH_HI = 0xFFDE4D4E;
    private static final int CLOTH_SPENT_MID = 0xFF782830;
    private static final int CLOTH_SPENT_DARK = 0xFF541C23;

    // Hammered antique bronze & burnished gold with subtle verdigris patina.
    private static final int BRONZE_OUTLINE = 0xFF211710;
    private static final int BRONZE_CAVITY = 0xFF140D08;
    private static final int BRONZE_CAVITY_RIM = 0xFF332214;
    private static final int BRONZE_DEEP = 0xFF453018;
    private static final int BRONZE_DARK = 0xFF694A22;
    private static final int BRONZE_MID = 0xFF936A2D;
    private static final int BRONZE_LIGHT = 0xFFC2903D;
    private static final int BRONZE_HI = 0xFFE6BA58;
    private static final int BRONZE_SPEC = 0xFFFFF0B4;
    private static final int PATINA_DARK = 0xFF466953;
    private static final int PATINA_LIGHT = 0xFF658E72;

    private static final int GOLD_DARK = 0xFF966322;
    private static final int GOLD_MID = 0xFFD99F3E;
    private static final int GOLD_HI = 0xFFFFDE7E;
    private static final int GOLD_SPEC = 0xFFFFF8D8;

    // Ivory-gold clapper tassel (crisp contrast against crimson stair carpet!).
    private static final int IVORY_DARK = 0xFFB48C4A;
    private static final int IVORY_MID = 0xFFE6CA86;
    private static final int IVORY_HI = 0xFFFFF3CC;

    // Trial runes, warm amber bounce light & eaves lanterns.
    private static final int RUNE_RIM = 0xFFE67824;
    private static final int RUNE_GLOW = 0xFFFFBD44;
    private static final int RUNE_HOT = 0xFFFFF9C4;
    private static final int RUNE_SPENT = 0xFF543C1E;
    private static final int LANTERN_RIM = 0xFFE6842C;
    private static final int LANTERN_MID = 0xFFFFC958;
    private static final int LANTERN_CORE = 0xFFFFF8CE;
    private static final int LANTERN_HALO_IN = 0x74FFD266;
    private static final int LANTERN_HALO_OUT = 0x38FFB038;
    private static final int WARM_BOUNCE = 0x36FFC656;
    private static final int LANTERN_DIM_DARK = 0xFF494740;
    private static final int LANTERN_DIM_MID = 0xFF6D675B;
    private static final int ROPE_OUTLINE = 0xFF2E2014;
    private static final int ROPE_DARK = 0xFF8C6E46;
    private static final int ROPE_MID = 0xFFC7A46C;
    private static final int ROPE_HI = 0xFFE8CA92;
    private static final int WISP_A = 0x8CEEE7D4;
    private static final int WISP_B = 0x52DCD6C4;

    private static final class Cache {
        static final Image STRIKER_LOG = renderStrikerLogSprite();
        static final Image LANTERN_LIT = renderLanternSprite(false, false);
        static final Image LANTERN_SPENT_L = renderLanternSprite(true, false);
        static final Image LANTERN_SPENT_R = renderLanternSprite(true, true);
        static final Image READY = render(false, true);
        static final Image SPENT = render(true, true);
        static final Image FRAME_ONLY = render(false, false);
    }

    private EventTrialBellArt() {}

    static Image image(boolean spent) {
        return spent ? Cache.SPENT : Cache.READY;
    }

    /** Belfry frame without hanging bell, rope-hung striker log, or swaying lanterns (drawn live by TrialBellTollFx). */
    static Image imageFrameOnly() {
        return Cache.FRAME_ONLY;
    }

    /** Crisp 22x12 pixel sprite of the brass-banded oak temple striker log (center at 11, 6; battering cap on left). */
    static Image strikerLogSprite() {
        return Cache.STRIKER_LOG;
    }

    /** Crisp 15x19 pixel sprite of a glowing hanging forest lantern (chain hook at local 7, 1). */
    static Image lanternSprite(boolean spent, boolean rightSide) {
        if (!spent) return Cache.LANTERN_LIT;
        return rightSide ? Cache.LANTERN_SPENT_R : Cache.LANTERN_SPENT_L;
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

    /**
     * Renders an analytically reverse-mapped, 1px-outlined pixel sprite of the swinging bronze war-bell,
     * yoke, and lagging high-contrast brass clapper + ivory-gold tassel.
     * Sprite size is 48x50 with the crossbeam hook pivot at local (24, 6).
     */
    static WritableImage renderSwingingBell(boolean spent, double bellAngleRad, double clapperLagRad) {
        final int w = 48;
        final int h = 50;
        final int pivotX = 24;
        final int pivotY = 6;
        int[][] buf = new int[h][w];
        double cosB = Math.cos(-bellAngleRad);
        double sinB = Math.sin(-bellAngleRad);

        double clapperAngle = bellAngleRad + clapperLagRad;
        double cosC = Math.cos(-clapperAngle);
        double sinC = Math.sin(-clapperAngle);

        // 1. Dark interior mouth cavity behind the front flared lip.
        for (int py = 1; py < h - 1; py++) {
            for (int px = 1; px < w - 1; px++) {
                double dx = px - pivotX;
                double dy = py - pivotY;
                double ux = dx * cosB - dy * sinB;
                double uy = dx * sinB + dy * cosB;
                if (uy >= 25.5 && uy <= 32.0) {
                    double nx = ux / 13.0;
                    double ny = (uy - 28.6) / 3.2;
                    if (nx * nx + ny * ny <= 1.0) {
                        buf[py][px] = ny > 0.45 ? BRONZE_CAVITY_RIM : BRONZE_CAVITY;
                    }
                }
            }
        }

        // 2. High-contrast burnished brass clapper ball & ivory-gold tassel hanging out of the dark mouth.
        for (int py = 1; py < h - 1; py++) {
            for (int px = 1; px < w - 1; px++) {
                double dx = px - pivotX;
                double dy = py - pivotY;
                double ux = dx * cosC - dy * sinC;
                double uy = dx * sinC + dy * cosC;
                if (uy >= 26.8) {
                    int c = sampleClapper(ux, uy);
                    if (c != 0) buf[py][px] = c;
                }
            }
        }

        // 3. Main hammered antique bronze bell body & carved suspension yoke.
        for (int py = 1; py < h - 1; py++) {
            for (int px = 1; px < w - 1; px++) {
                double dx = px - pivotX;
                double dy = py - pivotY;
                double ux = dx * cosB - dy * sinB;
                double uy = dx * sinB + dy * cosB;
                int c = sampleBellBody(ux, uy, spent, bellAngleRad);
                if (c != 0) buf[py][px] = c;
            }
        }

        // 4. Crisp 1px dark bronze outline around all opaque pixels.
        var img = new WritableImage(w, h);
        var writer = img.getPixelWriter();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = buf[y][x];
                if (c != 0) {
                    writer.setArgb(x, y, c);
                } else if (hasOpaqueNeighbor(buf, x, y, w, h)) {
                    writer.setArgb(x, y, BRONZE_OUTLINE);
                }
            }
        }
        return img;
    }

    /** Crisp 22x12 horizontal brass-banded oak temple striker log (head at left, rope rings on top, tassel at right). */
    private static WritableImage renderStrikerLogSprite() {
        final int w = 22;
        final int h = 12;
        int[][] buf = new int[h][w];

        // Two forged brass rope-mounting eyelets on top of the striker log (x=5..6 and x=14..15, y=1..2).
        for (int rx : new int[]{5, 14}) {
            buf[1][rx] = GOLD_HI;
            buf[1][rx + 1] = GOLD_MID;
            buf[2][rx] = GOLD_MID;
            buf[2][rx + 1] = GOLD_DARK;
        }

        // Heavy cylindrical cedar striker beam (x=2..18, y=3..8).
        for (int y = 3; y <= 8; y++) {
            for (int x = 2; x <= 18; x++) {
                if ((y == 3 || y == 8) && (x == 2 || x == 18)) continue; // rounded end caps
                boolean frontCap = x <= 4;
                boolean brassBand = (x == 5 || x == 6) || (x == 14 || x == 15);
                boolean tailCap = x >= 17;
                int c;
                if (frontCap || brassBand || tailCap) {
                    if (y == 3) c = GOLD_SPEC;
                    else if (y <= 5) c = GOLD_HI;
                    else if (y <= 7) c = GOLD_MID;
                    else c = GOLD_DARK;
                    if (frontCap && x == 2 && y >= 4 && y <= 6) c = GOLD_SPEC; // gleaming striking face
                } else {
                    if (y == 3) c = WOOD_HI;
                    else if (y <= 5) c = WOOD_LIGHT;
                    else if (y <= 7) c = WOOD_MID;
                    else c = WOOD_DARK;
                }
                buf[y][x] = c;
            }
        }

        // Short knotted pull-cord & gold-ivory tassel dangling off the right butt of the striker beam (x=19..20, y=5..9).
        buf[5][19] = ROPE_HI;
        buf[6][19] = ROPE_MID;
        buf[7][19] = GOLD_HI;
        buf[8][19] = IVORY_HI;
        buf[8][20] = IVORY_MID;
        buf[9][19] = IVORY_MID;
        buf[9][20] = IVORY_DARK;

        var img = new WritableImage(w, h);
        var writer = img.getPixelWriter();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = buf[y][x];
                if (c != 0) writer.setArgb(x, y, c);
                else if (hasOpaqueNeighbor(buf, x, y, w, h)) writer.setArgb(x, y, OUTLINE);
            }
        }
        return img;
    }

    /** Crisp 15x19 hanging forest eaves lantern sprite (hook at local 7, 1). */
    private static WritableImage renderLanternSprite(boolean spent, boolean rightSide) {
        final int w = 15;
        final int h = 19;
        var img = new WritableImage(w, h);
        var px = img.getPixelWriter();
        final int cx = 7;
        final int topY = 2;

        // Warm dithered pixel halo behind lit lantern (zero oval blur).
        if (!spent) {
            for (int dy = -1; dy <= 13; dy++) {
                for (int dx = -6; dx <= 6; dx++) {
                    int dist = Math.abs(dx) + Math.abs(dy - 6);
                    if (dist <= 6) {
                        setIn(px, w, h, cx + dx, topY + dy, LANTERN_HALO_IN);
                    } else if (dist <= 9 && ((dx + dy) & 1) == 0) {
                        setIn(px, w, h, cx + dx, topY + dy, LANTERN_HALO_OUT);
                    }
                }
            }
        }

        // Brass suspension chain link
        setIn(px, w, h, cx, 0, OUTLINE);
        setIn(px, w, h, cx, 1, GOLD_HI);
        setIn(px, w, h, cx, 2, OUTLINE);

        // Pointed brass cap
        fillRectIn(px, w, h, cx - 3, topY + 2, 7, 2, OUTLINE);
        fillRectIn(px, w, h, cx - 2, topY + 2, 5, 1, spent ? GOLD_DARK : GOLD_HI);
        setIn(px, w, h, cx, topY + 1, spent ? GOLD_MID : GOLD_SPEC);

        // Lantern body (7x6)
        fillRectIn(px, w, h, cx - 3, topY + 4, 7, 6, OUTLINE);
        if (spent) {
            fillRectIn(px, w, h, cx - 2, topY + 4, 5, 5, LANTERN_DIM_MID);
            fillRectIn(px, w, h, cx + 1, topY + 4, 2, 5, LANTERN_DIM_DARK);
            // Quiet pale smoke wisp curling above extinguished cap
            int dir = rightSide ? 1 : -1;
            setIn(px, w, h, cx + dir, topY + 1, WISP_A);
            setIn(px, w, h, cx + dir * 2, topY, WISP_A);
            setIn(px, w, h, cx + dir * 2, topY - 1, WISP_B);
        } else {
            fillRectIn(px, w, h, cx - 2, topY + 4, 5, 5, LANTERN_RIM);
            fillRectIn(px, w, h, cx - 1, topY + 4, 3, 5, LANTERN_MID);
            fillRectIn(px, w, h, cx - 1, topY + 5, 2, 3, LANTERN_CORE);
            setIn(px, w, h, cx, topY + 6, LANTERN_CORE);
        }
        fillRectIn(px, w, h, cx - 2, topY + 4, 1, 5, GOLD_DARK);
        fillRectIn(px, w, h, cx + 2, topY + 4, 1, 5, GOLD_DARK);

        // Base cup & short tassel
        fillRectIn(px, w, h, cx - 2, topY + 9, 5, 2, OUTLINE);
        fillRectIn(px, w, h, cx - 1, topY + 9, 3, 1, spent ? GOLD_DARK : GOLD_MID);
        setIn(px, w, h, cx, topY + 11, spent ? CLOTH_SPENT_MID : CLOTH_MID);
        setIn(px, w, h, cx, topY + 12, spent ? CLOTH_SPENT_DARK : CLOTH_DARK);
        return img;
    }

    private static int sampleClapper(double ux, double uy) {
        // Larger, higher-contrast burnished brass clapper ball (cy=30.4, r=3.15) with bright specular shine.
        double dist = Math.hypot(ux, uy - 30.4);
        if (dist <= 3.15) {
            if (ux < -0.4 && uy < 30.1) return GOLD_SPEC;
            if (ux < 0.9 && uy < 31.3) return GOLD_HI;
            if (ux < 2.0) return GOLD_MID;
            return GOLD_DARK;
        }
        // Braided gold-ivory cord & tassel hanging beneath clapper — separates cleanly from the crimson stair carpet!
        if (uy > 33.2 && uy <= 35.0 && Math.abs(ux) <= 1.0) {
            return ux < 0 ? IVORY_HI : IVORY_DARK;
        }
        if (uy > 35.0 && uy <= 39.4) {
            double halfW = 1.0 + (uy - 35.0) * 0.34;
            if (Math.abs(ux) <= halfW) {
                if (uy < 36.3) return GOLD_HI;
                if (ux < -0.3) return IVORY_HI;
                if (ux < 0.8) return IVORY_MID;
                return IVORY_DARK;
            }
        }
        return 0;
    }

    private static int sampleBellBody(double ux, double uy, boolean spent, double bellAngleRad) {
        // 1. Carved bronze dragon-scroll crown yoke (uy = -1.2..4.4)
        if (uy >= -1.2 && uy <= 4.4) {
            if (uy <= 1.2 && Math.abs(ux) <= 2.2) return ux < 0 ? ROPE_HI : ROPE_DARK;
            if (uy >= 0.4 && Math.abs(ux) <= 4.6) {
                boolean archHole = uy >= 1.4 && uy <= 3.1 && Math.abs(ux) <= 1.4;
                if (!archHole) {
                    if (ux < -1.0 && uy < 2.6) return GOLD_HI;
                    if (ux < 1.5) return BRONZE_LIGHT;
                    return BRONZE_DARK;
                }
            }
        }

        // 2. Sculpted flared temple/war-bell profile (uy = 4.0..29.0)
        if (uy < 4.0 || uy > 29.0) return 0;
        double halfW = bellHalfWidth(uy);
        if (Math.abs(ux) > halfW) return 0;

        // Curved front lower lip arch leaving crisp dark hollow underside above the clapper.
        double nx = ux / Math.max(1.0, halfW);
        double frontRimY = 26.8 + 1.85 * Math.sqrt(Math.max(0.0, 1.0 - nx * nx));
        if (uy > frontRimY) return 0;

        // Smooth cylindrical sunlit bronze lighting (clamped gentle tilt so highlight band stays crisp & un-jagged).
        double litX = nx + Math.sin(bellAngleRad) * 0.28;
        int base;
        if (litX < -0.58) base = BRONZE_MID;
        else if (litX < -0.28) base = BRONZE_HI;
        else if (litX < -0.06) base = spent ? BRONZE_HI : BRONZE_SPEC;
        else if (litX < 0.24) base = BRONZE_LIGHT;
        else if (litX < 0.56) base = BRONZE_MID;
        else if (litX < 0.80) base = BRONZE_DARK;
        else base = BRONZE_DEEP;

        // Dome top highlight on upper shoulder
        if (uy < 7.0 && litX > -0.42 && litX < 0.18) {
            base = (uy < 5.6 && !spent) ? BRONZE_SPEC : BRONZE_HI;
        }

        // Aged verdigris patina flecks on shaded upper-right shoulder & crown seam (more patina when spent).
        if (ux > 2.0 && ((uy >= 6.2 && uy <= 9.2 && ux <= 6.4)
                || (uy >= 19.6 && uy <= 21.4 && ux >= 4.8 && ux <= 8.8))) {
            int hash = ((int) Math.floor(ux * 1.7) * 13 + (int) Math.floor(uy * 1.3) * 7) & 7;
            if (hash == 0 || hash == 3 || (spent && hash == 2)) return PATINA_LIGHT;
            if (hash == 5 || (spent && hash == 6)) return PATINA_DARK;
        }

        // Raised horizontal embossed brass bands (crown collar, mid frieze rails, thick sound-bow lip).
        boolean upperBand = uy >= 10.4 && uy <= 11.9;
        boolean lowerBand = uy >= 19.2 && uy <= 20.7;
        boolean lipBand = uy >= frontRimY - 2.3;
        if (upperBand || lowerBand) {
            if (uy < (upperBand ? 11.2 : 20.0)) {
                return litX < 0.35 ? (spent ? GOLD_MID : GOLD_HI) : GOLD_MID;
            }
            return litX < 0.30 ? GOLD_DARK : BRONZE_DEEP;
        }
        if (lipBand) {
            if (uy >= frontRimY - 1.0) return litX < 0.15 ? GOLD_HI : BRONZE_DEEP;
            return litX < -0.05 ? (spent ? GOLD_HI : GOLD_SPEC) : litX < 0.45 ? GOLD_HI : GOLD_DARK;
        }

        // Prominent engraved golden-amber trial-rune frieze wrapping across the bell waist (uy = 12.6..18.5).
        if (uy >= 12.6 && uy <= 18.5 && Math.abs(nx) <= 0.84) {
            int col = (int) Math.round(ux);
            int row = (int) Math.round(uy - 15.5);
            int manhattan = Math.abs(col) + Math.abs(row);
            boolean centerGlyph = manhattan <= 2;
            boolean sideGlyph = (Math.abs(col) >= 4 && Math.abs(col) <= 7)
                    && (Math.abs(row) <= 1 && ((Math.abs(col) + Math.abs(row)) % 2 == 0 || Math.abs(col) == 5));
            if (centerGlyph || sideGlyph) {
                if (spent) return RUNE_SPENT;
                if (centerGlyph) {
                    if (manhattan <= 1) return RUNE_HOT;
                    return RUNE_GLOW;
                }
                return Math.abs(col) == 5 && row == 0 ? RUNE_HOT : RUNE_GLOW;
            }
            // Subtle warm amber rune rim glow immediately bordering the active center crest
            if (!spent && manhattan == 3) return RUNE_RIM;
        }

        // Subtle vertical cast-bronze flutes on lower bell flare
        if (uy >= 21.3 && uy <= frontRimY - 2.6) {
            double rib = Math.abs(ux % 3.6);
            if (rib < 0.65 && Math.abs(nx) < 0.85) {
                return litX < 0.2 ? BRONZE_HI : BRONZE_DARK;
            }
        }

        return base;
    }

    private static double bellHalfWidth(double uy) {
        if (uy < 7.5) {
            double t = (uy - 4.0) / 3.5;
            return 4.4 + 3.8 * Math.sqrt(Math.max(0.0, 1.0 - (1.0 - t) * (1.0 - t)));
        }
        if (uy < 20.0) {
            double t = (uy - 7.5) / 12.5;
            return 8.2 + 2.4 * t;
        }
        double t = (uy - 20.0) / 9.0;
        return 10.6 + 3.9 * t * t;
    }

    private static WritableImage render(boolean spent, boolean includeDynamicPieces) {
        var img = new WritableImage(WIDTH, HEIGHT);
        var px = img.getPixelWriter();

        // 1. Grounded soft meadow contact shadow beneath stone plinth.
        fillEllipse(px, 48, 84, 39, 6, SHADOW_OUTER);
        fillEllipse(px, 48, 84, 34, 5, SHADOW);

        // 2. Two-tier sunlit ivory-sandstone stepped dais, front 3-step stairs & crimson runner (plus warm bounce light).
        drawStoneDais(img, px, spent);

        // 3. Rear open carved oak balustrade.
        drawRearBalustrade(px);

        // 4. Twin carved cedar-oak belfry pillars, brass straps, knee-braces, crossbeam, rope hooks & pennants.
        drawTimberBelfryFrame(px, spent);

        // 5. Static bell + rope-hung oak striker log (omitted when animating in TrialBellTollFx).
        if (includeDynamicPieces) {
            blit(img, px, renderSwingingBell(spent, 0.0, 0.0), BELL_PIVOT_X - 24, BELL_PIVOT_Y - 6);
            drawStaticStrikerAndRopes(img, px);
        }

        // 6. Sweeping autumn-terracotta shingled roof, eaves rafters, moss patches & twin-scroll bronze finial.
        drawShingledRoof(px);

        // 7. Twin hanging eaves lanterns (omitted from FRAME_ONLY so TrialBellTollFx can sway them dynamically!).
        if (includeDynamicPieces) {
            blit(img, px, lanternSprite(spent, false), LEFT_LANTERN_X - 7, LANTERN_HOOK_Y - 1);
            blit(img, px, lanternSprite(spent, true), RIGHT_LANTERN_X - 7, LANTERN_HOOK_Y - 1);
        }

        // 8. Organic climbing forest ivy vines, sunlit moss tufts, blossoms & ready chime sparkles.
        drawFoliageAndMoss(px, spent);

        return img;
    }

    private static void drawStaticStrikerAndRopes(WritableImage img, PixelWriter px) {
        // Twin taut braided hemp ropes from roof beam hooks down to striker log brass rings.
        int logTopY = ROPE_HOOK_Y + (int) Math.round(ROPE_LENGTH); // y = 51
        for (int hx : new int[]{ROPE_HOOK_LEFT_X, ROPE_HOOK_RIGHT_X}) {
            for (int y = ROPE_HOOK_Y; y <= logTopY; y++) {
                set(px, hx - 1, y, ROPE_OUTLINE);
                set(px, hx, y, (y & 1) == 0 ? ROPE_HI : ROPE_MID);
                set(px, hx + 1, y, ROPE_DARK);
            }
        }
        // Striker log sprite rings sit at local x=5 and x=14 -> align local x=5 to ROPE_HOOK_LEFT_X (69) => dx = 64!
        blit(img, px, Cache.STRIKER_LOG, ROPE_HOOK_LEFT_X - 5, logTopY - 2);
    }

    private static void drawStoneDais(WritableImage img, PixelWriter px, boolean spent) {
        // Lower flagstone plinth (x=16..80, y=75..86)
        fillRect(px, 16, 75, 64, 11, OUTLINE_STONE);
        fillRect(px, 17, 76, 62, 5, STONE_LIGHT);
        fillRect(px, 17, 76, 62, 1, STONE_SUN);
        fillRect(px, 17, 77, 28, 1, STONE_HI);
        for (int sx : new int[]{26, 36, 60, 70}) {
            fillRect(px, sx, 76, 1, 5, STONE_DARK);
            set(px, sx + 1, 76, STONE_SUN);
        }
        fillRect(px, 17, 81, 62, 4, STONE_MID);
        fillRect(px, 17, 81, 62, 1, STONE_DARK);
        fillRect(px, 17, 84, 62, 1, STONE_DEEP);
        for (int sx : new int[]{22, 32, 64, 73}) {
            fillRect(px, sx, 81, 1, 4, STONE_CRACK);
            set(px, sx + 1, 82, STONE_LIGHT);
        }

        // Upper raised sandstone terrace (x=21..75, y=67..77)
        fillRect(px, 21, 67, 54, 10, OUTLINE_STONE);
        fillRect(px, 22, 68, 52, 5, STONE_LIGHT);
        fillRect(px, 22, 68, 52, 1, STONE_SUN);
        fillRect(px, 22, 69, 30, 1, STONE_HI);
        for (int sx : new int[]{33, 44, 53, 63}) {
            fillRect(px, sx, 68, 1, 5, STONE_DARK);
        }
        fillRect(px, 22, 73, 52, 3, STONE_MID);
        fillRect(px, 22, 73, 52, 1, STONE_ALT);
        fillRect(px, 22, 75, 52, 1, STONE_DEEP);
        for (int sx : new int[]{29, 37, 59, 67}) {
            fillRect(px, sx, 73, 1, 3, STONE_CRACK);
        }

        // Subtle warm amber bounce-light pool on the sandstone terrace beneath the lit bell & lanterns when Ready.
        if (!spent) {
            for (int y = 68; y <= 72; y++) {
                for (int x = 35; x <= 61; x++) {
                    if (((x + y) & 1) == 0) blendOver(img, px, x, y, WARM_BOUNCE);
                }
            }
        }

        // Centered 3-step sandstone ceremonial stairway (x=35..61, y=73..88)
        drawStep(px, 39, 73, 18, 5);
        drawStep(px, 37, 78, 22, 5);
        drawStep(px, 35, 83, 26, 5);

        // Weathered crimson-and-gold ceremonial runner mat draping down the front steps (x=44..52)
        for (int sy = 71; sy <= 87; sy++) {
            boolean riser = sy == 76 || sy == 77 || sy == 81 || sy == 82 || sy == 86 || sy == 87;
            set(px, 43, sy, OUTLINE_STONE);
            set(px, 53, sy, OUTLINE_STONE);
            set(px, 44, sy, spent ? GOLD_DARK : (riser ? GOLD_DARK : GOLD_HI));
            set(px, 52, sy, spent ? GOLD_DARK : (riser ? GOLD_DARK : GOLD_MID));
            for (int rx = 45; rx <= 51; rx++) {
                int col;
                if (spent) {
                    col = riser ? CLOTH_SPENT_DARK : CLOTH_SPENT_MID;
                } else {
                    col = riser ? CLOTH_DARK : (rx <= 47 ? CLOTH_HI : CLOTH_MID);
                }
                if (sy == 87 && (rx == 46 || rx == 48 || rx == 50)) col = spent ? GOLD_DARK : GOLD_MID;
                set(px, rx, sy, col);
            }
        }
        fillRect(px, 44, 70, 9, 1, spent ? GOLD_DARK : GOLD_HI);
        set(px, 43, 70, OUTLINE_STONE);
        set(px, 53, 70, OUTLINE_STONE);

        // Ready: gleaming golden bell-crest emblem; Spent: unmistakable sculpted emerald-and-gold Victory Laurel Wreath!
        if (spent) {
            // Bold 13x8 dark-outlined emerald laurel wreath with gleaming golden bow resting prominently on steps
            int wx = 42, wy = 73;
            fillRect(px, wx + 2, wy, 9, 7, OUTLINE_MOSS);
            fillRect(px, wx, wy + 1, 13, 5, OUTLINE_MOSS);
            // Inner dark crimson center opening so the wreath reads clearly as an open circular crown!
            fillRect(px, wx + 4, wy + 2, 5, 3, CLOTH_SPENT_DARK);
            // Left emerald leaf arch
            set(px, wx + 1, wy + 2, MOSS_HI); set(px, wx + 1, wy + 3, MOSS_SUN); set(px, wx + 1, wy + 4, MOSS_MID);
            set(px, wx + 2, wy + 1, MOSS_SUN); set(px, wx + 2, wy + 2, MOSS_MID); set(px, wx + 2, wy + 4, MOSS_HI); set(px, wx + 2, wy + 5, MOSS_MID);
            set(px, wx + 3, wy + 1, MOSS_HI); set(px, wx + 3, wy + 5, MOSS_SUN);
            // Right emerald leaf arch
            set(px, wx + 11, wy + 2, MOSS_HI); set(px, wx + 11, wy + 3, MOSS_SUN); set(px, wx + 11, wy + 4, MOSS_MID);
            set(px, wx + 10, wy + 1, MOSS_SUN); set(px, wx + 10, wy + 2, MOSS_MID); set(px, wx + 10, wy + 4, MOSS_HI); set(px, wx + 10, wy + 5, MOSS_MID);
            set(px, wx + 9, wy + 1, MOSS_HI); set(px, wx + 9, wy + 5, MOSS_SUN);
            // Top gold star jewel & bottom gold ribbon knot + trailing tails
            set(px, wx + 6, wy + 1, GOLD_SPEC);
            fillRect(px, wx + 4, wy + 5, 5, 2, GOLD_MID);
            fillRect(px, wx + 5, wy + 5, 3, 1, GOLD_SPEC);
            set(px, wx + 4, wy + 7, GOLD_HI);
            set(px, wx + 8, wy + 7, GOLD_HI);
        } else {
            // Gleaming hammered-gold trial bell emblem woven into the sunlit crimson runner
            set(px, 48, 72, GOLD_SPEC);
            fillRect(px, 47, 73, 3, 2, GOLD_HI);
            set(px, 46, 74, GOLD_MID); set(px, 50, 74, GOLD_MID);
            set(px, 48, 75, GOLD_DARK);
        }
    }

    private static void drawStep(PixelWriter px, int x, int y, int w, int h) {
        fillRect(px, x, y, w, h, OUTLINE_STONE);
        fillRect(px, x + 1, y + 1, w - 2, 2, STONE_HI);
        fillRect(px, x + 1, y + 1, w - 2, 1, STONE_SUN);
        fillRect(px, x + 1, y + 3, w - 2, h - 4, STONE_MID);
        if (h >= 5) fillRect(px, x + 1, y + h - 2, w - 2, 1, STONE_DEEP);
    }

    private static void drawRearBalustrade(PixelWriter px) {
        fillRect(px, 31, 61, 34, 3, OUTLINE);
        fillRect(px, 31, 62, 34, 1, WOOD_LIGHT);
        for (int bx : new int[]{36, 43, 52, 59}) {
            fillRect(px, bx, 63, 3, 5, OUTLINE);
            fillRect(px, bx + 1, 63, 1, 4, WOOD_MID);
            set(px, bx + 1, 63, WOOD_LIGHT);
        }
    }

    private static void drawTimberBelfryFrame(PixelWriter px, boolean spent) {
        // Twin carved sandstone pillar pedestals
        drawStonePedestal(px, 21, 63, 12, 8);
        drawStonePedestal(px, 63, 63, 12, 8);

        // Twin thick carved cedar-oak posts (left x=23..30, right x=65..72, y=24..64)
        drawTimberPost(px, 23, 24, 8, 40, spent);
        drawTimberPost(px, 65, 24, 8, 40, spent);

        // Extended heavy horizontal timber crossbeam supporting both bell & right striker ropes (x=18..81, y=24..31)
        fillRect(px, 18, 24, 64, 7, OUTLINE);
        fillRect(px, 19, 25, 62, 5, WOOD_MID);
        fillRect(px, 19, 25, 62, 1, WOOD_HI);
        fillRect(px, 19, 26, 62, 1, WOOD_LIGHT);
        fillRect(px, 19, 29, 62, 1, WOOD_DEEP);
        fillRect(px, 18, 25, 2, 5, GOLD_MID);
        set(px, 18, 25, GOLD_HI);
        fillRect(px, 80, 25, 2, 5, GOLD_DARK);
        set(px, 80, 25, GOLD_MID);

        // Central brass suspension saddle above bell pivot
        fillRect(px, 44, 24, 8, 7, OUTLINE);
        fillRect(px, 45, 25, 6, 5, GOLD_MID);
        fillRect(px, 45, 25, 4, 2, GOLD_HI);
        set(px, 46, 26, GOLD_SPEC);
        fillRect(px, 45, 29, 6, 1, GOLD_DARK);

        // Forged brass rope-hook brackets under the eastern beam for the hanging striker log
        for (int hx : new int[]{ROPE_HOOK_LEFT_X, ROPE_HOOK_RIGHT_X}) {
            fillRect(px, hx - 1, ROPE_HOOK_Y - 2, 3, 3, OUTLINE);
            set(px, hx, ROPE_HOOK_Y - 1, GOLD_HI);
            set(px, hx, ROPE_HOOK_Y, GOLD_MID);
        }

        // Twin 45-degree diagonal mortise-and-tenon wooden knee-braces
        for (int i = 0; i < 8; i++) {
            fillRect(px, 31 + i, 37 - i, 3, 4, OUTLINE);
            fillRect(px, 31 + i, 38 - i, 2, 2, i < 4 ? WOOD_LIGHT : WOOD_MID);
            set(px, 31 + i, 38 - i, WOOD_HI);
            fillRect(px, 62 - i, 37 - i, 3, 4, OUTLINE);
            fillRect(px, 63 - i, 38 - i, 2, 2, WOOD_DARK);
            set(px, 63 - i, 38 - i, WOOD_MID);
        }

        // Twin crimson-and-gold weathered heraldic battle pennants draping inside the posts
        drawPennant(px, 31, 31, false, spent);
        drawPennant(px, 61, 31, true, spent);
    }

    private static void drawStonePedestal(PixelWriter px, int x, int y, int w, int h) {
        fillRect(px, x, y, w, h, OUTLINE_STONE);
        fillRect(px, x + 1, y + 1, w - 2, 2, STONE_HI);
        fillRect(px, x + 1, y + 1, w - 3, 1, STONE_SUN);
        fillRect(px, x + 1, y + 3, w - 2, h - 4, STONE_MID);
        fillRect(px, x + w - 3, y + 3, 2, h - 4, STONE_DARK);
        fillRect(px, x + 1, y + h - 2, w - 2, 1, STONE_DEEP);
    }

    private static void drawTimberPost(PixelWriter px, int x, int y, int w, int h, boolean spent) {
        fillRect(px, x, y, w, h, OUTLINE);
        fillRect(px, x + 1, y + 1, 2, h - 2, WOOD_LIGHT);
        fillRect(px, x + 1, y + 1, 1, h - 2, WOOD_HI);
        fillRect(px, x + 3, y + 1, 2, h - 2, WOOD_MID);
        fillRect(px, x + 5, y + 1, 2, h - 2, WOOD_DARK);
        for (int gy = y + 5; gy < y + h - 4; gy += 7) {
            set(px, x + 2, gy, WOOD_MID);
            set(px, x + 4, gy + 3, WOOD_DEEP);
        }
        for (int by : new int[]{y + 8, y + h - 8}) {
            fillRect(px, x - 1, by, w + 2, 4, OUTLINE);
            fillRect(px, x, by + 1, w, 2, spent ? GOLD_DARK : GOLD_MID);
            fillRect(px, x, by + 1, w - 2, 1, spent ? GOLD_MID : GOLD_HI);
            if (!spent) set(px, x + 1, by + 1, GOLD_SPEC);
            set(px, x + w - 2, by + 2, GOLD_DARK);
        }
    }

    private static void drawPennant(PixelWriter px, int x, int y, boolean rightSide, boolean spent) {
        for (int row = 0; row < 18; row++) {
            int sway = row > 10 ? (rightSide ? 1 : -1) : 0;
            for (int col = 0; col < 4; col++) {
                if (row >= 16 && (col == 1 || col == 2)) continue;
                int drawX = x + col + sway;
                int drawY = y + row;
                int c;
                if (row == 0) c = spent ? GOLD_DARK : GOLD_HI;
                else if (row == 14 && (col == 1 || col == 2)) c = spent ? GOLD_DARK : GOLD_HI;
                else if (row == 17) c = spent ? GOLD_DARK : GOLD_MID;
                else if (spent) c = col <= 1 ? CLOTH_SPENT_MID : CLOTH_SPENT_DARK;
                else if (col == 0) c = rightSide ? CLOTH_MID : CLOTH_HI;
                else if (col == 1) c = CLOTH_MID;
                else if (col == 2) c = CLOTH_DARK;
                else c = CLOTH_DEEP;
                set(px, drawX, drawY, c);
            }
            set(px, x - 1 + sway, y + row, OUTLINE);
            set(px, x + 4 + sway, y + row, OUTLINE);
        }
    }

    private static void drawShingledRoof(PixelWriter px) {
        // Shaded timber rafter soffit beneath eaves
        fillRect(px, 11, 22, 74, 3, WOOD_SHADE);
        for (int rx = 13; rx <= 82; rx += 5) {
            fillRect(px, rx, 22, 2, 3, WOOD_DARK);
            set(px, rx, 23, WOOD_MID);
        }

        // Curved sweeping pagoda/temple gable roof silhouette (y=8..23)
        for (int y = 8; y <= 23; y++) {
            double t = (y - 8) / 15.0;
            int halfW = (int) Math.round(23 + 16.5 * t + 4.5 * t * t);
            int x0 = 48 - halfW;
            int x1 = 48 + halfW;
            for (int x = x0; x <= x1; x++) {
                int distEdge = Math.min(x - x0, x1 - x);
                int lift = (y >= 19 && distEdge < 5) ? (5 - distEdge) / 2 : 0;
                int dy = y - lift;
                if (x == x0 || x == x1 || y == 8 || y == 23) {
                    set(px, x, dy, OUTLINE);
                    continue;
                }
                int course = (y - 9) / 3;
                int courseRow = (y - 9) % 3;
                int tileX = (x + (course & 1) * 3) % 6;
                boolean sunlitLeft = x < 49;
                int c;
                if (courseRow == 2) c = sunlitLeft ? ROOF_DARK : ROOF_DEEP;
                else if (tileX == 0) c = ROOF_DEEP;
                else if (courseRow == 0) {
                    if (x < 34) c = ROOF_SUN;
                    else if (x < 52) c = ROOF_HI;
                    else if (x < 68) c = ROOF_LIGHT;
                    else c = ROOF_MID;
                } else {
                    if (x < 34) c = ROOF_HI;
                    else if (x < 52) c = ROOF_LIGHT;
                    else if (x < 68) c = ROOF_MID;
                    else c = ROOF_DARK;
                }
                if (distEdge <= 3 && y >= 19) {
                    c = (x < 48) ? (courseRow == 0 ? GOLD_SPEC : GOLD_HI) : (courseRow == 0 ? GOLD_HI : GOLD_MID);
                }
                set(px, x, dy, c);
            }
        }

        // Bottom carved eaves drip-edge outline
        for (int x = 4; x <= 92; x++) {
            int distEdge = Math.min(x - 4, 92 - x);
            int lift = distEdge < 5 ? (5 - distEdge) / 2 : 0;
            set(px, x, 23 - lift, OUTLINE);
            if (distEdge > 2 && distEdge < 42 && (x % 4 == 0)) {
                set(px, x, 22 - lift, GOLD_DARK);
            }
        }

        // Carved sandstone & antique-gold ridge beam (x=21..75, y=6..10)
        fillRect(px, 21, 7, 54, 4, OUTLINE);
        fillRect(px, 22, 8, 52, 2, STONE_LIGHT);
        fillRect(px, 22, 8, 34, 1, STONE_SUN);
        fillRect(px, 56, 8, 18, 1, STONE_HI);
        fillRect(px, 22, 9, 52, 1, STONE_MID);
        for (int dir : new int[]{-1, 1}) {
            int ex = dir < 0 ? 20 : 73;
            fillRect(px, ex, 5, 4, 5, OUTLINE);
            fillRect(px, ex + 1, 6, 2, 3, dir < 0 ? GOLD_HI : GOLD_MID);
            set(px, ex + 1, 6, dir < 0 ? GOLD_SPEC : GOLD_HI);
        }

        // Crowning twin-scroll bronze Sun-Crest Finial at roof peak
        fillRect(px, 44, 2, 8, 6, OUTLINE);
        fillRect(px, 42, 4, 12, 4, OUTLINE);
        fillRect(px, 45, 3, 6, 4, GOLD_MID);
        fillRect(px, 46, 3, 4, 2, GOLD_HI);
        set(px, 47, 2, GOLD_SPEC);
        set(px, 48, 2, GOLD_HI);
        set(px, 47, 3, GOLD_SPEC);
        fillRect(px, 43, 5, 2, 2, GOLD_HI);
        set(px, 42, 5, GOLD_SPEC);
        fillRect(px, 51, 5, 2, 2, GOLD_MID);
        set(px, 53, 5, GOLD_DARK);
        set(px, 47, 5, CLOTH_HI);
        set(px, 48, 5, CLOTH_MID);
    }

    private static void drawFoliageAndMoss(PixelWriter px, boolean spent) {
        drawMossCluster(px, 24, 14, 7, 4);
        drawMossCluster(px, 31, 18, 5, 3);
        drawMossCluster(px, 66, 12, 6, 3);

        int[][] leftVine = {
                {23, 44}, {25, 45}, {27, 47}, {29, 49}, {28, 52},
                {25, 54}, {23, 56}, {22, 59}, {24, 62}, {26, 65},
                {22, 67}, {20, 70}, {21, 74}, {19, 77}
        };
        for (int i = 0; i < leftVine.length; i++) {
            drawLeafTuft(px, leftVine[i][0], leftVine[i][1], (i & 1) == 0);
        }
        set(px, 25, 45, FLOWER_WHITE);
        set(px, 23, 56, FLOWER_GOLD);
        set(px, 20, 71, FLOWER_WHITE);

        drawMossCluster(px, 71, 76, 6, 4);
        drawLeafTuft(px, 70, 62, false);
        drawLeafTuft(px, 72, 65, true);
        set(px, 74, 77, FLOWER_GOLD);
        drawMossCluster(px, 18, 80, 6, 4);
        set(px, 20, 81, FLOWER_WHITE);

        // Ready state: subtle crisp golden firefly/chime glints hovering around the lanterns & bell arch.
        if (!spent) {
            drawTinyGlint(px, 17, 42);
            drawTinyGlint(px, 79, 43);
            drawTinyGlint(px, 37, 41);
            drawTinyGlint(px, 58, 37);
        }
    }

    private static void drawTinyGlint(PixelWriter px, int x, int y) {
        set(px, x, y, GOLD_SPEC);
        set(px, x - 1, y, RUNE_GLOW);
        set(px, x + 1, y, RUNE_GLOW);
        set(px, x, y - 1, RUNE_GLOW);
        set(px, x, y + 1, RUNE_GLOW);
    }

    private static void drawMossCluster(PixelWriter px, int x, int y, int w, int h) {
        for (int dy = 0; dy < h; dy++) {
            for (int dx = 0; dx < w; dx++) {
                boolean corner = (dx == 0 || dx == w - 1) && (dy == 0 || dy == h - 1);
                if (corner) continue;
                int c;
                if (dy == 0 && dx < w - 1) c = dx < w / 2 ? MOSS_SUN : MOSS_HI;
                else if (dy == h - 1) c = MOSS_DEEP;
                else c = dx < w / 2 ? MOSS_MID : MOSS_DARK;
                set(px, x + dx, y + dy, c);
            }
        }
    }

    private static void drawLeafTuft(PixelWriter px, int cx, int cy, boolean bright) {
        set(px, cx - 1, cy, OUTLINE_MOSS);
        set(px, cx + 2, cy, OUTLINE_MOSS);
        set(px, cx, cy - 1, bright ? MOSS_SUN : MOSS_HI);
        set(px, cx + 1, cy - 1, MOSS_MID);
        set(px, cx, cy, bright ? MOSS_HI : MOSS_MID);
        set(px, cx + 1, cy, MOSS_DARK);
        set(px, cx, cy + 1, MOSS_DEEP);
    }

    private static boolean hasOpaqueNeighbor(int[][] buf, int x, int y, int w, int h) {
        return (x > 0 && buf[y][x - 1] != 0)
                || (x + 1 < w && buf[y][x + 1] != 0)
                || (y > 0 && buf[y - 1][x] != 0)
                || (y + 1 < h && buf[y + 1][x] != 0);
    }

    private static void blit(WritableImage dstImg, PixelWriter dst, Image src, int dx, int dy) {
        var reader = src.getPixelReader();
        int sw = (int) src.getWidth();
        int sh = (int) src.getHeight();
        for (int y = 0; y < sh; y++) {
            for (int x = 0; x < sw; x++) {
                int argb = reader.getArgb(x, y);
                int alpha = (argb >>> 24) & 0xFF;
                if (alpha == 0) continue;
                if (alpha == 255) set(dst, dx + x, dy + y, argb);
                else blendOver(dstImg, dst, dx + x, dy + y, argb);
            }
        }
    }

    private static void fillEllipse(PixelWriter px, int cx, int cy, int rx, int ry, int argb) {
        for (int dy = -ry; dy <= ry; dy++) {
            for (int dx = -rx; dx <= rx; dx++) {
                double nx = dx / (double) rx;
                double ny = dy / (double) ry;
                if (nx * nx + ny * ny <= 1.0) set(px, cx + dx, cy + dy, argb);
            }
        }
    }

    private static void fillRect(PixelWriter px, int x, int y, int w, int h, int argb) {
        for (int dy = 0; dy < h; dy++) {
            for (int dx = 0; dx < w; dx++) set(px, x + dx, y + dy, argb);
        }
    }

    private static void fillRectIn(PixelWriter px, int w, int h, int x, int y, int rw, int rh, int argb) {
        for (int dy = 0; dy < rh; dy++) {
            for (int dx = 0; dx < rw; dx++) setIn(px, w, h, x + dx, y + dy, argb);
        }
    }

    private static void set(PixelWriter px, int x, int y, int argb) {
        if (x >= 0 && y >= 0 && x < WIDTH && y < HEIGHT) px.setArgb(x, y, argb);
    }

    private static void setIn(PixelWriter px, int w, int h, int x, int y, int argb) {
        if (x >= 0 && y >= 0 && x < w && y < h) px.setArgb(x, y, argb);
    }

    private static void blendOver(WritableImage img, PixelWriter px, int x, int y, int src) {
        int imgW = (int) img.getWidth();
        int imgH = (int) img.getHeight();
        if (x < 0 || y < 0 || x >= imgW || y >= imgH) return;
        int sa = (src >>> 24) & 0xFF;
        if (sa == 0) return;
        int dst = img.getPixelReader().getArgb(x, y);
        int da = (dst >>> 24) & 0xFF;
        if (da == 0 || sa == 255) {
            px.setArgb(x, y, src);
            return;
        }
        int invSa = 255 - sa;
        int dstW = da * invSa;
        int denom = sa * 255 + dstW;
        int outA = (denom + 127) / 255;
        if (denom == 0 || outA == 0) return;
        int sr = (src >>> 16) & 0xFF, sg = (src >>> 8) & 0xFF, sb = src & 0xFF;
        int dr = (dst >>> 16) & 0xFF, dg = (dst >>> 8) & 0xFF, db = dst & 0xFF;
        int half = denom / 2;
        int outR = (sr * sa * 255 + dr * dstW + half) / denom;
        int outG = (sg * sa * 255 + dg * dstW + half) / denom;
        int outB = (sb * sa * 255 + db * dstW + half) / denom;
        px.setArgb(x, y, (Math.min(255, outA) << 24)
                | (Math.min(255, outR) << 16)
                | (Math.min(255, outG) << 8)
                | Math.min(255, outB));
    }
}
