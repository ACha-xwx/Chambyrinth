package com.chambyrinth;

import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;

/**
 * Pure-code 1px world-grid (renders crisp 200x188 at WORLD_ZOOM = 2) pixel art for the Stage 1-4
 * Adventurer's Mod Forge (改件熔炉):
 * - Weathered fieldstone & warm cobble courtyard plinth with moss crevices, autumn leaves & front hearth-light spill
 * - Hand-laid ochre fieldstone & terracotta-brick arched hearth furnace with tapering stone chimney & brass guild crest
 * - Sloped cedar-timber lean-to awning with weathered terracotta shingles shielding the firebox
 * - Roaring multi-tongue molten coal hearth (lit) settling to quiet smoldering ash coals & wisps (spent)
 * - Flanking oak-and-leather blacksmith bellows (left), horned antique-bronze anvil on ringed oak stump (front-right),
 *   and iron-hooped cedar quenching water barrel with cool shimmering water (far-right, cleanly separated from anvil)
 * Also renders a dynamic-free frame (omitting resting anvil hammer & bellows) plus crisp pre-rendered bellows and
 * analytically rotated blacksmith hammer sprites for ForgeAnvilFx.
 */
final class EventForgeArt {
    static final int WIDTH = 100;
    static final int HEIGHT = 94;

    /** Sprite-local center of the arched brick hearth firebox (where sacrificed material mods plunge in). */
    static final int HEARTH_X = 45;
    static final int HEARTH_Y = 56;
    /** Sprite-local center of the flat TOP striking face of the blacksmith anvil (y=62). */
    static final int ANVIL_X = 66;
    static final int ANVIL_Y = 62;
    /** Sprite-local top-left of the bellows animation patch. */
    static final int BELLOWS_X = 6;
    static final int BELLOWS_Y = 48;
    /** Sprite-local center of the cedar quenching water barrel mouth (cleanly clear of anvil & hammer). */
    static final int BARREL_X = 88;
    static final int BARREL_Y = 59;
    /** Sprite-local chimney flue exit for rising cinders & smoke. */
    static final int CHIMNEY_X = 45;
    static final int CHIMNEY_Y = 6;

    // Warm rustic outlines & ground shadows (zero cold sci-fi blue-steel).
    private static final int OUTLINE = 0xFF281B15;
    private static final int OUTLINE_STONE = 0xFF33261E;
    private static final int SHADOW_OUTER = 0x3214190E;
    private static final int SHADOW = 0x6A14190E;

    // Sunlit weathered ochre-sandstone & hearth masonry.
    private static final int STONE_CRACK = 0xFF45362C;
    private static final int STONE_DEEP = 0xFF5C4B3D;
    private static final int STONE_DARK = 0xFF7B6754;
    private static final int STONE_MID = 0xFF9C866E;
    private static final int STONE_ALT = 0xFFAE967B;
    private static final int STONE_LIGHT = 0xFFCBB496;
    private static final int STONE_HI = 0xFFE3D0B2;
    private static final int STONE_SUN = 0xFFF5E8CE;

    // Baked terracotta hearth bricks & chimney trim.
    private static final int BRICK_DEEP = 0xFF4D1E19;
    private static final int BRICK_DARK = 0xFF732E24;
    private static final int BRICK_MID = 0xFF9E4230;
    private static final int BRICK_LIGHT = 0xFFC45C3E;
    private static final int BRICK_HI = 0xFFDF8258;

    // Aged oak & cedar timber posts, awning, anvil stump & water barrel.
    private static final int WOOD_DEEP = 0xFF3A2115;
    private static final int WOOD_DARK = 0xFF57331F;
    private static final int WOOD_MID = 0xFF7B4B2D;
    private static final int WOOD_LIGHT = 0xFFA46D40;
    private static final int WOOD_HI = 0xFFC9935D;
    private static final int WOOD_SOOT = 0xFF2A1810;

    // Leather bellows & warm forged-iron/bronze anvil.
    private static final int LEATHER_DARK = 0xFF54281E;
    private static final int LEATHER_MID = 0xFF7C3E2B;
    private static final int LEATHER_LIGHT = 0xFFA85B3C;
    private static final int ANVIL_DARK = 0xFF342E2D;
    private static final int ANVIL_MID = 0xFF544B48;
    private static final int ANVIL_LIGHT = 0xFF7C706A;
    private static final int ANVIL_HI = 0xFFB0A092;
    private static final int ANVIL_WARM = 0xFFE4A45E;

    // Hammered antique brass guild accents & bellows nozzle.
    private static final int GOLD_DARK = 0xFF8C5B1E;
    private static final int GOLD_MID = 0xFFD2973A;
    private static final int GOLD_HI = 0xFFFFDA78;
    private static final int GOLD_SPEC = 0xFFFFF6CE;

    // Roaring hearth fire & coals (lit) vs quiet smoldering ash embers (spent).
    private static final int HEARTH_VOID = 0xFF1A0E0C;
    private static final int COAL_ASH = 0xFF4C433E;
    private static final int COAL_DARK = 0xFF302421;
    private static final int COAL_GLOW = 0xFF9E2618;
    private static final int FIRE_RED = 0xFFDF3E22;
    private static final int FIRE_ORANGE = 0xFFFF8628;
    private static final int FIRE_GOLD = 0xFFFFD85A;
    private static final int FIRE_CORE = 0xFFFFFCE0;
    private static final int WARM_BOUNCE = 0x4EFF9632;
    private static final int WARM_GRASS_SPILL = 0x3CFFA03C;

    // Cool turquoise-azure quenching barrel water.
    private static final int WATER_DEEP = 0xFF215266;
    private static final int WATER_MID = 0xFF3D869E;
    private static final int WATER_LIGHT = 0xFF6EC0D0;
    private static final int WATER_SPEC = 0xFFD8FAF8;

    // Forest moss, autumn leaves & chimney smoke wisps.
    private static final int MOSS_DEEP = 0xFF284A1E;
    private static final int MOSS_DARK = 0xFF3F6B2A;
    private static final int MOSS_MID = 0xFF5D8C36;
    private static final int MOSS_HI = 0xFF8CB64B;
    private static final int LEAF_GOLD = 0xFFE8A438;
    private static final int LEAF_RED = 0xFFC94430;
    private static final int SMOKE_LIT_A = 0x80EADAC4;
    private static final int SMOKE_LIT_B = 0x4AD4BE9E;
    private static final int SMOKE_COOL_A = 0x74B8B4AC;
    private static final int SMOKE_COOL_B = 0x3EA6A29B;

    private static final class Cache {
        static final Image BELLOWS_UP = renderBellowsSprite(false);
        static final Image BELLOWS_DOWN = renderBellowsSprite(true);
        static final Image READY = render(false, BELLOWS_UP);
        static final Image SPENT = render(true, BELLOWS_UP);
        static final Image FRAME_ONLY = render(false, null);
    }

    private EventForgeArt() {}

    static Image image(boolean spent) {
        return spent ? Cache.SPENT : Cache.READY;
    }

    /** Forge frame without the resting anvil hammer or bellows (drawn live by ForgeAnvilFx). */
    static Image imageFrameOnly() {
        return Cache.FRAME_ONLY;
    }

    /** Crisp 22x26 leather-and-oak accordion bellows sprite (compressed=true when pumping air into the hearth). */
    static Image bellowsSprite(boolean compressed) {
        return compressed ? Cache.BELLOWS_DOWN : Cache.BELLOWS_UP;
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
     * Renders an analytically reverse-mapped, 1px-outlined chunky blacksmith cross-peen hammer rotated around its
     * handle grip pivot at local (22, 22) inside a 36x36 sprite.
     * At angle 0 rad: heavy iron-and-brass head is at left (-12, 0), striking face points down (+y);
     * positive angle rotates the head UP and CLOCKWISE into a dramatic overhead backswing!
     */
    static WritableImage renderHammerSprite(double angleRad) {
        final int w = 36;
        final int h = 36;
        final int pivotX = 22;
        final int pivotY = 22;
        int[][] buf = new int[h][w];
        double cos = Math.cos(-angleRad);
        double sin = Math.sin(-angleRad);

        for (int py = 1; py < h - 1; py++) {
            for (int px = 1; px < w - 1; px++) {
                double dx = px - pivotX;
                double dy = py - pivotY;
                double ux = dx * cos - dy * sin;
                double uy = dx * sin + dy * cos;
                int c = sampleHammer(ux, uy);
                if (c != 0) buf[py][px] = c;
            }
        }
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

    private static int sampleHammer(double ux, double uy) {
        // Bold heavy blacksmith forging head centered at (-11.5, -1.0), vertical span (-6.2..4.4)
        if (ux >= -15.8 && ux <= -7.2 && uy >= -6.2 && uy <= 4.4) {
            // Tapered cross-peen crown on top
            if (uy < -3.2 && (ux < -14.2 || ux > -8.8)) return 0;
            // Bright brass reinforcement strap across handle eye
            if (ux >= -12.9 && ux <= -10.1 && Math.abs(uy + 0.5) <= 1.5) {
                return uy < -0.5 ? GOLD_SPEC : GOLD_MID;
            }
            // Gleaming polished striking face on bottom (uy >= 2.6)
            if (uy >= 2.6) return ux < -11.5 ? GOLD_SPEC : ANVIL_WARM;
            if (ux < -13.6) return ANVIL_HI;
            if (ux < -11.0) return ANVIL_LIGHT;
            if (ux < -9.0) return ANVIL_MID;
            return ANVIL_DARK;
        }
        // Compact sturdy oak handle (-8.0..+2.8, -1.7..+1.7) so it NEVER extends into the cedar water barrel!
        if (ux >= -8.0 && ux <= 2.8 && Math.abs(uy) <= 1.7) {
            if (ux >= 1.4) return uy < 0 ? GOLD_HI : GOLD_DARK;
            if (ux >= -1.8 && ux <= 0.6) return uy < 0 ? LEATHER_LIGHT : LEATHER_DARK;
            return uy < -0.2 ? WOOD_HI : uy < 0.9 ? WOOD_LIGHT : WOOD_DARK;
        }
        return 0;
    }

    private static WritableImage renderBellowsSprite(boolean compressed) {
        final int w = 22;
        final int h = 26;
        var img = new WritableImage(w, h);
        var px = img.getPixelWriter();

        fillRectIn(px, w, h, 5, 16, 4, 8, OUTLINE);
        fillRectIn(px, w, h, 6, 17, 2, 6, WOOD_MID);
        setIn(px, w, h, 6, 17, WOOD_HI);
        fillRectIn(px, w, h, 13, 16, 4, 8, OUTLINE);
        fillRectIn(px, w, h, 14, 17, 2, 6, WOOD_DARK);

        fillRectIn(px, w, h, 16, 13, 6, 4, OUTLINE);
        fillRectIn(px, w, h, 17, 14, 4, 2, GOLD_MID);
        fillRectIn(px, w, h, 17, 14, 4, 1, GOLD_HI);

        fillRectIn(px, w, h, 3, 14, 15, 4, OUTLINE);
        fillRectIn(px, w, h, 4, 15, 13, 2, WOOD_MID);
        fillRectIn(px, w, h, 4, 15, 10, 1, WOOD_LIGHT);

        int topLift = compressed ? 3 : 8;
        int topY = 14 - topLift;
        for (int row = 0; row < topLift; row++) {
            int y = topY + row;
            int taper = (row * 2) / Math.max(1, topLift);
            int x0 = 4 + (compressed ? 0 : 1);
            int x1 = 16 - taper;
            setIn(px, w, h, x0 - 1, y, OUTLINE);
            setIn(px, w, h, x1 + 1, y, OUTLINE);
            int c = (row & 1) == 0 ? LEATHER_LIGHT : LEATHER_DARK;
            for (int x = x0; x <= x1; x++) setIn(px, w, h, x, y, x < 10 ? c : LEATHER_MID);
        }

        for (int i = 0; i < 14; i++) {
            int bx = 3 + i;
            int slope = compressed ? (i / 6) : ((i * 5) / 13);
            int by = topY - 2 + slope;
            fillRectIn(px, w, h, bx, by, 1, 4, OUTLINE);
            setIn(px, w, h, bx, by + 1, WOOD_HI);
            setIn(px, w, h, bx, by + 2, WOOD_LIGHT);
        }
        int handleY = topY - 2;
        fillRectIn(px, w, h, 0, handleY, 4, 3, OUTLINE);
        fillRectIn(px, w, h, 1, handleY + 1, 2, 1, GOLD_HI);
        return img;
    }

    private static WritableImage render(boolean spent, Image staticBellows) {
        boolean includeDynamicProps = staticBellows != null;
        var img = new WritableImage(WIDTH, HEIGHT);
        var px = img.getPixelWriter();

        // 1. Grounded soft meadow contact shadow + subtle Ready hearth-light spill onto grass apron.
        fillEllipse(px, 49, 84, 44, 7, SHADOW_OUTER);
        fillEllipse(px, 49, 84, 38, 5, SHADOW);
        if (!spent) {
            for (int y = 85; y <= 89; y++) {
                for (int x = 31; x <= 60; x++) {
                    double d = Math.hypot((x - HEARTH_X) * 0.72, (y - 84) * 1.6);
                    if (d <= 12.0 && ((x + y) & 1) == 0) blendOver(img, px, x, y, WARM_GRASS_SPILL);
                }
            }
        }

        // 2. Weathered sunlit sandstone & cobblestone blacksmith courtyard slab.
        drawForgeCourtyard(img, px, spent);

        // 3. Tapering fieldstone & terracotta-brick chimney stack + smoke wisps.
        drawChimneyAndSmoke(img, px, spent);

        // 4. Main arched fieldstone & brick hearth furnace body + roaring fire / spent smoldering coals.
        drawHearthFurnace(img, px, spent);

        // 5. Timber lean-to shingled awning roof & carved cedar shelter posts.
        drawTimberAwning(px, spent);

        // 6. Left-side oak & leather accordion bellows (omitted in FRAME_ONLY so ForgeAnvilFx pumps it).
        if (includeDynamicProps) {
            blit(img, px, staticBellows, BELLOWS_X, BELLOWS_Y);
        }

        // 7. Far-right hooped cedar quenching water-barrel cleanly separated from the anvil & hammer.
        drawQuenchBarrel(px, spent);

        // 8. Front-right heavy horned blacksmith anvil on ringed oak stump (+ neatly tucked resting hammer).
        drawAnvilOnStump(img, px, spent, includeDynamicProps);

        // 9. Moss crevices, autumn leaves & ready-state hearth spark glints.
        drawYardDetails(px, spent);

        return img;
    }

    private static void drawForgeCourtyard(WritableImage img, PixelWriter px, boolean spent) {
        fillRect(px, 12, 68, 76, 18, OUTLINE_STONE);
        fillRect(px, 10, 72, 80, 13, OUTLINE_STONE);
        fillRect(px, 13, 69, 74, 11, STONE_LIGHT);
        fillRect(px, 11, 73, 78, 7, STONE_MID);
        fillRect(px, 13, 69, 74, 1, STONE_SUN);
        fillRect(px, 13, 70, 42, 1, STONE_HI);

        int[] rowYs = {69, 74, 79};
        for (int r = 0; r < rowYs.length; r++) {
            int ry = rowYs[r];
            fillRect(px, 13, ry + 4, 74, 1, STONE_DARK);
            for (int sx = 17 + (r & 1) * 5; sx < 84; sx += 11) {
                fillRect(px, sx, ry, 1, 5, STONE_DARK);
                if (sx + 2 < 86) set(px, sx + 1, ry + 1, STONE_HI);
            }
        }
        fillRect(px, 11, 81, 78, 4, STONE_MID);
        fillRect(px, 11, 81, 78, 1, STONE_ALT);
        fillRect(px, 11, 84, 78, 1, STONE_DEEP);
        for (int sx : new int[]{19, 30, 43, 56, 69, 81}) {
            fillRect(px, sx, 81, 1, 4, STONE_CRACK);
        }

        for (int y = 69; y <= 76; y++) {
            for (int x = 34; x <= 56; x++) {
                int dist = Math.abs(x - HEARTH_X) + (y - 69) * 2;
                if (dist <= 13) set(px, x, y, dist <= 7 ? STONE_DEEP : STONE_DARK);
            }
        }

        if (!spent) {
            for (int y = 69; y <= 84; y++) {
                for (int x = 29; x <= 68; x++) {
                    double d = Math.hypot((x - HEARTH_X) * 0.70, (y - 68) * 1.05);
                    if (d <= 19.0 && (d <= 10.5 || ((x + y) & 1) == 0)) {
                        blendOver(img, px, x, y, WARM_BOUNCE);
                    }
                }
            }
        }
    }

    private static void drawChimneyAndSmoke(WritableImage img, PixelWriter px, boolean spent) {
        int sA = spent ? SMOKE_COOL_A : SMOKE_LIT_A;
        int sB = spent ? SMOKE_COOL_B : SMOKE_LIT_B;
        int[][] puff1 = {{43, 5}, {44, 5}, {45, 5}, {46, 5}, {44, 4}, {45, 4}, {46, 4}, {47, 4}};
        int[][] puff2 = {{46, 3}, {47, 3}, {48, 3}, {47, 2}, {48, 2}, {49, 2}, {49, 1}, {50, 1}};
        for (int[] p : puff1) blendOver(img, px, p[0], p[1], sA);
        for (int[] p : puff2) blendOver(img, px, p[0], p[1], sB);
        if (!spent) {
            set(px, 45, 3, FIRE_GOLD);
            set(px, 49, 2, FIRE_ORANGE);
            set(px, 42, 4, FIRE_GOLD);
        }

        for (int y = 7; y <= 28; y++) {
            double t = (y - 7) / 21.0;
            int halfW = (int) Math.round(9.0 + 4.5 * t);
            int x0 = CHIMNEY_X - halfW;
            int x1 = CHIMNEY_X + halfW;
            for (int x = x0; x <= x1; x++) {
                if (x == x0 || x == x1 || y == 7) {
                    set(px, x, y, OUTLINE_STONE);
                    continue;
                }
                int course = (y - 8) / 4;
                int row = (y - 8) % 4;
                boolean mortarH = row == 3;
                boolean mortarV = ((x + (course & 1) * 4) % 7) == 0;
                int c;
                if (mortarH || mortarV) c = STONE_CRACK;
                else if (x < CHIMNEY_X - 4) c = row == 0 ? STONE_SUN : STONE_HI;
                else if (x < CHIMNEY_X + 2) c = row == 0 ? STONE_HI : STONE_LIGHT;
                else if (x < CHIMNEY_X + 7) c = STONE_MID;
                else c = STONE_DARK;
                set(px, x, y, c);
            }
        }

        fillRect(px, 33, 7, 25, 5, OUTLINE_STONE);
        fillRect(px, 34, 8, 23, 3, BRICK_MID);
        fillRect(px, 34, 8, 15, 1, BRICK_HI);
        fillRect(px, 49, 8, 8, 1, BRICK_LIGHT);
        fillRect(px, 34, 10, 23, 1, BRICK_DEEP);
        fillRect(px, 37, 6, 17, 2, OUTLINE);
        fillRect(px, 38, 7, 15, 1, spent ? COAL_ASH : COAL_GLOW);
        if (!spent) fillRect(px, 42, 7, 7, 1, FIRE_ORANGE);
    }

    private static void drawHearthFurnace(WritableImage img, PixelWriter px, boolean spent) {
        fillRect(px, 21, 32, 48, 39, OUTLINE_STONE);
        for (int y = 33; y <= 69; y++) {
            int course = (y - 33) / 5;
            int row = (y - 33) % 5;
            for (int x = 22; x <= 67; x++) {
                boolean mortarH = row == 4;
                boolean mortarV = ((x + (course & 1) * 5) % 9) == 0;
                int c;
                if (mortarH || mortarV) c = STONE_CRACK;
                else if (x < 33) c = row == 0 ? STONE_HI : STONE_LIGHT;
                else if (x < 55) c = row == 0 ? STONE_LIGHT : STONE_MID;
                else c = STONE_DARK;
                if ((x <= 25 || x >= 64) && (course & 1) == 0 && !mortarH) {
                    c = x <= 25 ? (row == 0 ? BRICK_HI : BRICK_LIGHT) : BRICK_DARK;
                }
                set(px, x, y, c);
            }
        }
        fillRect(px, 24, 66, 42, 5, OUTLINE_STONE);
        fillRect(px, 25, 67, 40, 2, STONE_HI);
        fillRect(px, 25, 67, 26, 1, STONE_SUN);
        fillRect(px, 25, 69, 40, 1, STONE_DARK);

        for (int y = 38; y <= 66; y++) {
            for (int x = 28; x <= 62; x++) {
                double dx = x - HEARTH_X;
                double dy = y < 53 ? (y - 53) * 1.05 : 0.0;
                double dist = Math.hypot(dx, dy);
                boolean insideOuter = (y >= 53 ? Math.abs(dx) <= 16.5 : dist <= 16.5);
                boolean insideInner = (y >= 53 ? Math.abs(dx) <= 12.2 : dist <= 12.2);
                if (!insideOuter) continue;
                if (insideInner) {
                    set(px, x, y, HEARTH_VOID);
                } else {
                    boolean edge = (y >= 53 ? Math.abs(dx) >= 15.6 || Math.abs(dx) <= 13.1
                            : dist >= 15.6 || dist <= 13.1);
                    if (edge) {
                        set(px, x, y, OUTLINE);
                    } else {
                        int seg = (int) Math.floor((Math.atan2(y - 53, dx) + Math.PI) * 3.8);
                        boolean seam = ((y >= 53) && ((y - 53) % 4 == 0)) || (y < 53 && (seg & 1) == 0 && Math.abs(dist - 14.3) > 0.9);
                        int c = seam ? BRICK_DEEP : (dx < -4 ? BRICK_HI : dx < 6 ? BRICK_LIGHT : BRICK_MID);
                        set(px, x, y, c);
                    }
                }
            }
        }

        fillRect(px, 41, 36, 9, 6, OUTLINE);
        fillRect(px, 42, 37, 7, 4, spent ? GOLD_DARK : GOLD_MID);
        fillRect(px, 42, 37, 5, 2, spent ? GOLD_MID : GOLD_HI);
        set(px, 45, 38, spent ? GOLD_HI : GOLD_SPEC);
        fillRect(px, 43, 38, 5, 1, OUTLINE);
        fillRect(px, 45, 39, 1, 2, OUTLINE);

        if (spent) drawSpentCoals(img, px);
        else drawRoaringHearthFire(px);
    }

    private static void drawRoaringHearthFire(PixelWriter px) {
        for (int y = 59; y <= 65; y++) {
            for (int x = 34; x <= 56; x++) {
                double nx = (x - HEARTH_X) / 11.5;
                if (y < 60 + (int) (nx * nx * 3.0)) continue;
                int hash = (x * 17 + y * 31) & 7;
                int c;
                if (y >= 64) c = hash < 3 ? COAL_DARK : COAL_GLOW;
                else if (Math.abs(x - HEARTH_X) <= 6) c = hash < 2 ? FIRE_GOLD : FIRE_ORANGE;
                else c = hash < 3 ? FIRE_RED : COAL_GLOW;
                set(px, x, y, c);
            }
        }
        int[][] tongues = {
                {45, 44, 6}, {39, 48, 4}, {51, 47, 4}, {35, 53, 3}, {55, 53, 3}
        };
        for (int[] t : tongues) {
            int cx = t[0], tipY = t[1], baseR = t[2];
            int h = 61 - tipY;
            for (int y = tipY; y <= 61; y++) {
                double u = (y - tipY) / (double) Math.max(1, h);
                int halfW = (int) Math.round(baseR * Math.pow(u, 0.72));
                int sway = (int) Math.round(Math.sin(u * Math.PI * 1.4 + cx) * (1.0 - u) * 1.5);
                for (int dx = -halfW; dx <= halfW; dx++) {
                    double rNorm = halfW == 0 ? 0.0 : Math.abs(dx) / (double) halfW;
                    int c;
                    if (u > 0.52 && rNorm < 0.42 && cx == 45) c = FIRE_CORE;
                    else if (u > 0.32 && rNorm < 0.62) c = FIRE_GOLD;
                    else if (rNorm < 0.85) c = FIRE_ORANGE;
                    else c = FIRE_RED;
                    set(px, cx + dx + sway, y, c);
                }
            }
        }
        set(px, 42, 44, FIRE_GOLD);
        set(px, 49, 43, FIRE_CORE);
        set(px, 45, 42, FIRE_ORANGE);
        set(px, 37, 46, FIRE_ORANGE);
    }

    private static void drawSpentCoals(WritableImage img, PixelWriter px) {
        for (int y = 60; y <= 65; y++) {
            for (int x = 34; x <= 56; x++) {
                double nx = (x - HEARTH_X) / 11.5;
                if (y < 61 + (int) (nx * nx * 2.5)) continue;
                int hash = (x * 13 + y * 29) & 7;
                set(px, x, y, hash < 3 ? COAL_DARK : COAL_ASH);
            }
        }
        set(px, 43, 62, COAL_GLOW);
        set(px, 47, 63, COAL_GLOW);
        set(px, 44, 63, FIRE_RED);
        set(px, 50, 62, COAL_GLOW);
        int[][] wisp = {{44, 56}, {45, 55}, {45, 53}, {46, 51}, {46, 49}, {47, 47}};
        for (int i = 0; i < wisp.length; i++) {
            blendOver(img, px, wisp[i][0], wisp[i][1], i < 3 ? SMOKE_COOL_A : SMOKE_COOL_B);
        }
    }

    private static void drawTimberAwning(PixelWriter px, boolean spent) {
        for (int px0 : new int[]{19, 66}) {
            fillRect(px, px0, 33, 6, 36, OUTLINE);
            fillRect(px, px0 + 1, 34, 1, 34, WOOD_HI);
            fillRect(px, px0 + 2, 34, 2, 34, WOOD_MID);
            fillRect(px, px0 + 4, 34, 1, 34, WOOD_DARK);
            fillRect(px, px0, 39, 6, 2, spent ? GOLD_DARK : GOLD_MID);
            set(px, px0 + 1, 39, spent ? GOLD_MID : GOLD_HI);
        }

        fillRect(px, 15, 33, 60, 3, WOOD_SOOT);
        for (int rx = 17; rx <= 72; rx += 6) {
            fillRect(px, rx, 33, 2, 3, WOOD_DARK);
            set(px, rx, 34, WOOD_MID);
        }

        for (int y = 24; y <= 34; y++) {
            double t = (y - 24) / 10.0;
            int x0 = (int) Math.round(20 - 6.0 * t);
            int x1 = (int) Math.round(70 + 6.0 * t);
            for (int x = x0; x <= x1; x++) {
                if (y <= 27 && x >= 34 && x <= 56) continue;
                if (x == x0 || x == x1 || y == 24 || y == 34) {
                    set(px, x, y, OUTLINE);
                    continue;
                }
                int course = (y - 25) / 3;
                int row = (y - 25) % 3;
                int tileX = (x + (course & 1) * 3) % 6;
                int c;
                if (row == 2) c = x < 45 ? BRICK_DARK : BRICK_DEEP;
                else if (tileX == 0) c = BRICK_DEEP;
                else if (row == 0) c = x < 37 ? BRICK_HI : x < 57 ? BRICK_LIGHT : BRICK_MID;
                else c = x < 37 ? BRICK_LIGHT : x < 57 ? BRICK_MID : BRICK_DARK;
                set(px, x, y, c);
            }
        }
        fillRect(px, 15, 32, 3, 2, GOLD_HI);
        fillRect(px, 72, 32, 3, 2, GOLD_MID);
    }

    private static void drawQuenchBarrel(PixelWriter px, boolean spent) {
        // Cedar quenching barrel positioned cleanly at x=81..95 (clear gap from anvil & hammer!).
        fillRect(px, 81, 58, 15, 21, OUTLINE);
        for (int y = 59; y <= 77; y++) {
            boolean hoop = (y == 62 || y == 63 || y == 73 || y == 74);
            for (int x = 82; x <= 94; x++) {
                if (hoop) {
                    set(px, x, y, x < 87 ? GOLD_HI : x < 91 ? GOLD_MID : GOLD_DARK);
                } else {
                    boolean stave = (x == 85 || x == 89 || x == 92);
                    int c = stave ? WOOD_DEEP : (x < 85 ? WOOD_HI : x < 89 ? WOOD_LIGHT : x < 92 ? WOOD_MID : WOOD_DARK);
                    set(px, x, y, c);
                }
            }
        }
        fillRect(px, 82, 55, 13, 6, OUTLINE);
        fillRect(px, 83, 56, 11, 4, WOOD_LIGHT);
        fillRect(px, 84, 56, 9, 4, WATER_MID);
        fillRect(px, 85, 57, 7, 2, WATER_LIGHT);
        fillRect(px, 84, 59, 9, 1, WATER_DEEP);
        set(px, 86, 57, WATER_SPEC);
        set(px, 87, 57, WATER_SPEC);
        if (!spent) set(px, 90, 58, WATER_SPEC);
    }

    private static void drawAnvilOnStump(WritableImage img, PixelWriter px, boolean spent, boolean includeHammer) {
        // Chunky ringed aged oak tree-stump block (x=58..74, y=69..82)
        fillRect(px, 58, 69, 17, 13, OUTLINE);
        fillRect(px, 59, 70, 15, 3, WOOD_HI);
        fillRect(px, 61, 71, 11, 1, WOOD_LIGHT);
        for (int y = 73; y <= 80; y++) {
            for (int x = 59; x <= 73; x++) {
                boolean barkSeam = (x == 63 || x == 68 || x == 71);
                int c = barkSeam ? WOOD_DEEP : (x < 63 ? WOOD_LIGHT : x < 68 ? WOOD_MID : WOOD_DARK);
                set(px, x, y, c);
            }
        }
        fillRect(px, 58, 76, 17, 2, OUTLINE);
        fillRect(px, 59, 76, 15, 1, GOLD_MID);
        fillRect(px, 59, 76, 7, 1, GOLD_HI);

        // Classic horned blacksmith anvil (top striking face sits cleanly at y=61..62, centered at ANVIL_X=66).
        fillRect(px, 59, 68, 15, 4, OUTLINE);
        fillRect(px, 60, 69, 13, 2, ANVIL_MID);
        fillRect(px, 60, 69, 6, 1, ANVIL_LIGHT);
        fillRect(px, 61, 65, 11, 4, OUTLINE);
        fillRect(px, 62, 65, 9, 4, ANVIL_DARK);
        fillRect(px, 62, 65, 4, 4, ANVIL_MID);
        fillRect(px, 58, 61, 18, 5, OUTLINE);
        fillRect(px, 55, 62, 4, 3, OUTLINE);
        set(px, 54, 63, OUTLINE);
        fillRect(px, 59, 62, 16, 3, ANVIL_MID);
        fillRect(px, 59, 62, 15, 1, spent ? ANVIL_HI : ANVIL_WARM);
        fillRect(px, 59, 63, 8, 1, ANVIL_LIGHT);
        fillRect(px, 56, 63, 3, 1, ANVIL_HI);
        set(px, 55, 63, ANVIL_LIGHT);

        // Resting forging hammer seated neatly atop the anvil left-center (handle ends at x=75, 6px clear of barrel!).
        if (includeHammer) {
            blit(img, px, renderHammerSprite(-0.32), ANVIL_X - 15, ANVIL_Y - 25);
        }
    }

    private static void drawYardDetails(PixelWriter px, boolean spent) {
        drawMossCluster(px, 23, 27, 6, 3);
        drawMossCluster(px, 61, 26, 5, 3);
        drawMossCluster(px, 13, 78, 6, 4);
        drawMossCluster(px, 84, 77, 5, 3);

        set(px, 22, 76, LEAF_GOLD); set(px, 23, 76, LEAF_RED);
        set(px, 30, 82, LEAF_GOLD); set(px, 31, 81, LEAF_GOLD);
        set(px, 75, 82, LEAF_RED); set(px, 76, 82, LEAF_GOLD);

        if (!spent) {
            set(px, 30, 51, FIRE_GOLD);
            set(px, 59, 49, FIRE_CORE);
            set(px, 52, 39, FIRE_ORANGE);
            set(px, 40, 35, FIRE_GOLD);
        }
    }

    private static void drawMossCluster(PixelWriter px, int x, int y, int w, int h) {
        for (int dy = 0; dy < h; dy++) {
            for (int dx = 0; dx < w; dx++) {
                if ((dx == 0 || dx == w - 1) && (dy == 0 || dy == h - 1)) continue;
                int c = dy == 0 ? MOSS_HI : dy == h - 1 ? MOSS_DEEP : (dx < w / 2 ? MOSS_MID : MOSS_DARK);
                set(px, x + dx, y + dy, c);
            }
        }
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
