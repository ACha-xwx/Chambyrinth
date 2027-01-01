package com.chambyrinth;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

import java.util.Map;

/**
 * Pure 2px-grid sculpted pixel-art Boss HUD for Stage 1-4 Mill Golem (逆水磨偶), matching the exact
 * open-silhouette dimensions, typography, ornate frame tiles, 72x72 octagonal live medallion, and
 * SlimeMeterMotion falling damage-chip choreography of SlimeBossHud.
 */
final class MillBossHud extends Canvas {
    static final int TRACK_WIDTH = SlimeBossHud.TRACK_WIDTH;   // 540
    static final int TRACK_HEIGHT = SlimeBossHud.TRACK_HEIGHT; // 18
    static final int HUD_WIDTH = SlimeBossHud.HUD_WIDTH;       // 666
    static final int HUD_HEIGHT = SlimeBossHud.HUD_HEIGHT;     // 96
    private static final int TRACK_X = 74, TRACK_Y = 36;
    private static final int TITLE_X = 84, VALUE_RIGHT = 608, TEXT_Y = 4, TEXT_GAP = 6;
    private static final int FRAME_MID_X = TRACK_X + TRACK_WIDTH / 2; // 344
    private static final int COLLAR_X = FRAME_MID_X - 33;             // 311

    // Text & telemetry palette (aligned with SlimeBossHud)
    private static final Color WHITE_TEXT = Color.web("#F5F9FF");
    private static final Color TEXT_SHADOW = Color.web("#050A18");
    private static final Color GOLD_TEXT = Color.web("#FFE080");
    private static final Color WARN_TEXT = Color.web("#FFB85C");
    private static final Color BRAKE_TEXT = Color.web("#7CF2FF");
    private static final Color ENRAGED_TEXT = Color.web("#FF8898");
    private static final Color STALLED_VALUE = Color.web("#D8FDFF");
    private static final Color CLEARED_TEXT = Color.web("#90A4C4");
    private static final Color NORMAL_TEXT = Color.web("#FFE094");

    // Recessed trough & 4-band sculpted HP fills
    private static final Color TROUGH = Color.web("#0A0F20");
    private static final Color TROUGH_SHADOW = Color.web("#050812");
    private static final Color TICK = Color.web("#141E3A");
    private static final Color[] HEALTH_NORMAL = {
            Color.web("#FF94A8"), Color.web("#E8304C"), Color.web("#B41636"), Color.web("#740C22")
    };
    private static final Color[] HEALTH_ENRAGED = {
            Color.web("#FFBE88"), Color.web("#E8423C"), Color.web("#B41A24"), Color.web("#6C0E18")
    };
    // High-contrast frost-cyan bands for 2x damage stalled window (y=44 hits band[2] with blue > 0.90).
    private static final Color[] HEALTH_STALLED = {
            Color.web("#ECFFFF"), Color.web("#6CF0FF"), Color.web("#2EB0EB"), Color.web("#18649C")
    };
    private static final Color HEALTH_EDGE = Color.web("#FF94A8");
    private static final Color STALLED_EDGE = Color.web("#ECFFFF");
    private static final Color STALLED_STRIPE = Color.web("#C8FBFF");
    private static final Color HIT_EDGE = Color.web("#FFF6F8");
    private static final Color HIT_SPILL = Color.web("#FF6687");
    private static final Color SHEEN_TOP = Color.web("#FFC8D6");
    private static final Color SHEEN_BASE = Color.web("#F85E78");
    private static final Color LIFE_CHIP = Color.web("#FFF8E8");
    private static final Color LIFE_CHIP_BASE = Color.web("#FFD8DE");

    // 1. Top-center 50% Notched Bronze Waterwheel & Crimson Boat-Knot Crown (31 x 11 -> 62 x 22 px)
    private static final String[] CROWN_ACTIVE = {
        "...........KKK...KKK...........",
        "..........KrpRKKKRprK..........",
        ".....KK...KRRRYYYRRRK...KK.....",
        "....KGYK..KKKGYIYGKKK..KYGK....",
        "..KKGYbGK.KKRRYGYRRKK.KGbYGKK..",
        ".KGYbGggGKKGYYRRRYYGKKGggGbYGK.",
        "KKGgoKKbgGKKGYYIYYGKKGgbKKogGKK",
        "KggK..KbgGGKKgGYGgKKGGgbK..KggK",
        ".KK....KggGGKKKGKKKGGggK....KK.",
        "........KKKKKK.K.KKKKKK........",
        "...............................",
    };
    private static final String[] CROWN_SPENT = {
        "...............................",
        "...............................",
        ".....KK....KK.....KK....KK.....",
        "....KeSK..KddK...KddK..KSeK....",
        "..KKSedSK.KKdNK.KNdKK.KSdeSKK..",
        ".KSedSddSKKSNdK.KdNSKKSddSdeSK.",
        "KKSdNKKddSKKSSdKdSSKKSddKKNdSKK",
        "KddK..KddSSKKdNeNdKKSSddK..KddK",
        ".KK....KddSSKKKeKKKSSddK....KK.",
        "........KKKKKK.K.KKKKKK........",
        "...............................",
    };

    // 2. Forged cold-silver & bronze scroll shoulders (22 x 6 -> 44 x 12 px; mirrored across all 4 corners)
    private static final String[] SHOULDER_TOP_L = {
        "..KKK.................",
        ".KYGYK....KK..........",
        "KYK.KgbK.KWLK.........",
        ".KKGGKMLSLMSMLKKWLK...",
        "..KGGYLLMLMLLMLWLSKK..",
        "..KKKKKKKKKKKKKKKKKK..",
    };

    // 3. Right-end forged copper-wing & cold-steel spear finial (28 x 23 -> 56 x 46 px)
    private static final String[] RIGHT_FINIAL = {
        "........KKK.................",
        ".......KYGYK................",
        "......KYGbogK...............",
        ".....KYGbGKKSK..............",
        "....KYGboKKYGK..............",
        "...KYGbGKKYGbGK.............",
        "..KGGboKKYGbogKK............",
        ".KGGbGKKKGGbGYGGK...........",
        "KKGYbGGKGGGbGGYGbKK.........",
        "KbbGbGKKGYYGGbGGgGKLLK......",
        "KGGYRYGYYWYYGGbGGMLWWLKK....",
        "KYYRpRYWWWWWIGGMLWWWWWIIK...",
        "KGGYRYGYYWYYGGbGGMLWWLKK....",
        "KbbGbGKKGYYGGbGGgGKLLK......",
        "KKGYbGGKGGGbGGYGbKK.........",
        ".KGGbGKKKGGbGYGGK...........",
        "..KGGboKKYGbogKK............",
        "...KYGbGKKYGbGK.............",
        "....KYGboKKYGK..............",
        ".....KYGbGKKSK..............",
        "......KYGbogK...............",
        ".......KYGYK................",
        "........KKK.................",
    };

    // 4. Bottom-center triple axle-and-core collar (33 x 9 -> 66 x 18 px, y=56..73)
    private static final String[] AXLE_COLLAR = {
        "..KKKKKKKKKKKKKKKKKKKKKKKKKKKKK..",
        ".KLLSSSSSSKKGGGYYYGGGKKSSSSSSLLK.",
        "KWKMKDDDDDKKGYDDDDDYGKKDDDDDKMKWK",
        "KLSGKDDDDDKKGbDDDDDbGKKDDDDDKGSLK",
        ".KKMKDDDDDKKGYDDDDDYGKKDDDDDKMKK.",
        "..KSKDDDDDKKGbDDDDDbGKKDDDDDKSK..",
        "..KMKDDDDDKKGGDDDDDGGKKDDDDDKMK..",
        "...KKSSKKKKGGYYGYGYYGGKKKKSSKK...",
        ".....KKKK..KKKGGYGGKKK..KKKK.....",
    };

    private static final Map<Character, Color> FRAME_PALETTE = Map.ofEntries(
            Map.entry('K', Color.web("#050A18")), Map.entry('D', Color.web("#0C142C")),
            Map.entry('N', Color.web("#18274C")), Map.entry('S', Color.web("#365280")),
            Map.entry('M', Color.web("#6E94C6")), Map.entry('L', Color.web("#BADAF8")),
            Map.entry('W', Color.web("#F4FCFF")), Map.entry('g', Color.web("#845A20")),
            Map.entry('G', Color.web("#D6A03E")), Map.entry('Y', Color.web("#FFE080")),
            Map.entry('b', Color.web("#B85830")), Map.entry('o', Color.web("#68321A")),
            Map.entry('I', Color.web("#DAFDFF")), Map.entry('d', Color.web("#243454")),
            Map.entry('e', Color.web("#4A628A")), Map.entry('R', Color.web("#E23946")),
            Map.entry('r', Color.web("#9E1A2A")), Map.entry('p', Color.web("#FF9AA8")));

    private static final Color FRAME_STALLED = Color.web("#74F2FF");
    private static final Color FRAME_ENRAGED = Color.web("#FF9844");
    private static final Color FRAME_EMPTY_GEM = Color.web("#182034");
    private static final Color FRAME_EMPTY_CROSS = Color.web("#607090");
    private static final Color AXLE_LIT_HI = Color.web("#92FBFF");
    private static final Color AXLE_LIT_BASE = Color.web("#2294C8");
    private static final Color AXLE_STALLED_HI = Color.web("#7AF2FF");
    private static final Color AXLE_STALLED_BASE = Color.web("#1E88C4");
    private static final Color AXLE_IDLE_HI = Color.web("#86CCE6");
    private static final Color AXLE_IDLE_BASE = Color.web("#34769E");
    private static final Color CORE_NORMAL_HI = Color.web("#FFF0A0");
    private static final Color CORE_NORMAL_BASE = Color.web("#D47E1E");
    private static final Color CORE_ENRAGED_HI = Color.web("#FF968E");
    private static final Color CORE_ENRAGED_BASE = Color.web("#BE1E2C");
    private static final Color CORE_STALLED_HI = Color.web("#FFFFFF");
    private static final Color CORE_STALLED_MID = Color.web("#9CF4FF");
    private static final Color CORE_STALLED_BASE = Color.web("#38ACE8");

    // Portrait colors hoisted to static finals (zero per-frame Color.web parsing).
    private static final Color PORTRAIT_WOOD_DARK = Color.web("#5A3422");
    private static final Color PORTRAIT_WOOD_DARK_CLR = Color.web("#48586E");
    private static final Color PORTRAIT_WOOD_MID = Color.web("#B06A3A");
    private static final Color PORTRAIT_WOOD_MID_CLR = Color.web("#7488A2");
    private static final Color PORTRAIT_WOOD_HI = Color.web("#F0AC4E");
    private static final Color PORTRAIT_WOOD_HI_CLR = Color.web("#A8BAD0");
    private static final Color PORTRAIT_RIM_NORM = Color.web("#FFE484");
    private static final Color PORTRAIT_RIM_ENR = Color.web("#FF8852");
    private static final Color PORTRAIT_RIM_CLR = Color.web("#C2D2E6");
    private static final Color PORTRAIT_STONE_DARK = Color.web("#4B3444");
    private static final Color PORTRAIT_STONE_DARK_CLR = Color.web("#445266");
    private static final Color PORTRAIT_STONE_MID = Color.web("#8E4A32");
    private static final Color PORTRAIT_STONE_MID_CLR = Color.web("#6D7F98");
    private static final Color PORTRAIT_CAP = Color.web("#D68838");
    private static final Color PORTRAIT_CAP_CLR = Color.web("#92A6C0");
    private static final Color PORTRAIT_CAP_HI = Color.web("#FFE48C");
    private static final Color PORTRAIT_CAP_HI_CLR = Color.web("#C4D4E8");
    private static final Color PORTRAIT_KNOT_DARK = Color.web("#A82436");
    private static final Color PORTRAIT_KNOT_DARK_CLR = Color.web("#5E6E84");
    private static final Color PORTRAIT_KNOT_HI = Color.web("#F44852");
    private static final Color PORTRAIT_KNOT_HI_CLR = Color.web("#8EA0B8");
    private static final Color PORTRAIT_AURA = Color.web("#FF9838");
    private static final Color PORTRAIT_EYE_ENR = Color.web("#FF5258");
    private static final Color PORTRAIT_EYE_CLR = Color.web("#8CA0BC");
    private static final Color PORTRAIT_EYE_HI = Color.web("#FFF8DC");
    private static final Color PORTRAIT_EYE_HI_CLR = Color.web("#D4E2F4");
    private static final Color PORTRAIT_AXLE_GEM = Color.web("#D888F0");

    // Hanging chamfered flour-sack plaque colors (appears only when model.sacks() is non-empty, covering y=75..94)
    private static final Color SACK_RIM = Color.web("#D6A03E");
    private static final Color SACK_RIM_DARK = Color.web("#845A20");
    private static final Color SACK_BG = Color.web("#0D182A");
    private static final Color SACK_CLOTH = Color.web("#E8D8B8");
    private static final Color SACK_HI = Color.web("#FFF8E2");
    private static final Color SACK_TIE = Color.web("#D43B46");

    private static final int[] FRAME_GOLD_INLAYS = {126, 136, 546, 556};

    private static final int BADGE_X = 4, BADGE_Y = 9, BADGE_CELLS = 36, BADGE_SIZE = 72;
    private static final int BADGE_CENTER_X = BADGE_X + BADGE_SIZE / 2; // 40
    private static final int BADGE_CENTER_Y = BADGE_Y + BADGE_SIZE / 2; // 45
    private static final int BADGE_NORMAL = 0, BADGE_ENRAGED = 1, BADGE_STALLED = 2, BADGE_CLEARED = 3;
    private static final int BADGE_INK = 0xff050a18, BADGE_GOLD = 0xffd6a03e, BADGE_GOLD_HI = 0xffffe080;

    private record FrameTile(Image normal, Image coldGray) {}

    private static final class Tiles {
        static final FrameTile CROWN_ON = bakeFrameTile(CROWN_ACTIVE, false, false);
        static final FrameTile CROWN_OFF = bakeFrameTile(CROWN_SPENT, false, false);
        static final FrameTile SHOULDER_UL = bakeFrameTile(SHOULDER_TOP_L, false, false);
        static final FrameTile SHOULDER_UR = bakeFrameTile(SHOULDER_TOP_L, true, false);
        static final FrameTile SHOULDER_LL = bakeFrameTile(SHOULDER_TOP_L, false, true);
        static final FrameTile SHOULDER_LR = bakeFrameTile(SHOULDER_TOP_L, true, true);
        static final FrameTile FINIAL = bakeFrameTile(RIGHT_FINIAL, false, false);
        static final FrameTile COLLAR = bakeFrameTile(AXLE_COLLAR, false, false);
        static final WritableImage BADGE_WELL = bakeBadgeWell();
        static final WritableImage[] BADGE_FRAMES = {
                bakeBadgeFrame(BADGE_NORMAL),
                bakeBadgeFrame(BADGE_ENRAGED),
                bakeBadgeFrame(BADGE_STALLED),
                bakeBadgeFrame(BADGE_CLEARED)
        };
    }

    private final GraphicsContext g;
    private final Text measure = new Text();
    private Font mainFont = Font.font(16), tagFont = Font.font(12);
    private int diamondX, statusX;
    private int stalledChipWidth, loop2ChipWidth;
    private int shownHp = -1, shownSacks = -1;
    private double shownMaxHp = -1;
    private String hpText = "", sackLabel = "";
    private int hpWidth, sackWidth;

    MillBossHud() {
        super(HUD_WIDTH, HUD_HEIGHT);
        g = getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.setTextBaseline(VPos.TOP);
        setId("boss-hud");
        setMouseTransparent(true);
        setVisible(false);
        setFontFamily(mainFont.getFamily());
    }

    void setFontFamily(String family) {
        mainFont = Font.font(family, 16);
        tagFont = Font.font(family, 12);
        diamondX = TITLE_X + textWidth(MillBattle.NAME, mainFont) + 7;
        statusX = diamondX + 11;
        stalledChipWidth = textWidth("[2×易伤]", tagFont);
        loop2ChipWidth = textWidth("[二周目]", tagFont);
        shownHp = shownSacks = -1;
    }

    static String healthText(MillEncounter model) {
        return (int) Math.ceil(model.hp()) + " / " + (int) Math.round(model.maxHp());
    }

    void render(MillEncounter model, SlimeMeterMotion bar, double clock, double wheelAngle) {
        boolean cleared = model.step() == MillEncounter.Step.CLEARED;
        boolean stalled = model.step() == MillEncounter.Step.STALLED;
        boolean enraged = model.enraged() && !cleared;
        boolean brakeLit = model.lit(0) || model.lit(1);

        g.clearRect(0, 0, HUD_WIDTH, HUD_HEIGHT);
        drawTrough();
        drawVitals(bar, clock, stalled, enraged);
        drawFrame(model, clock, stalled, enraged, cleared);
        drawBadge(wheelAngle, stalled, enraged, cleared);
        drawDamage(bar);
        drawText(model, stalled, enraged, brakeLit, cleared);
        if (!model.sacks().isEmpty() && !cleared) {
            drawFlourSackPlaque(model.sacks().size());
        }
    }

    private void drawTrough() {
        fill(TROUGH, TRACK_X, TRACK_Y, TRACK_WIDTH, TRACK_HEIGHT);
        fill(TROUGH_SHADOW, TRACK_X, TRACK_Y, TRACK_WIDTH, 2);
        g.setFill(TICK);
        for (int x = 30; x < TRACK_WIDTH; x += 30) {
            g.fillRect(TRACK_X + x, TRACK_Y + 4, 2, 10);
        }
    }

    private void drawVitals(SlimeMeterMotion bar, double clock, boolean stalled, boolean enraged) {
        int red = SlimeBossHud.hpPixels(bar.red, bar.maxHealth);
        if (red <= 0) return;
        Color[] colors = stalled ? HEALTH_STALLED : enraged ? HEALTH_ENRAGED : HEALTH_NORMAL;
        fill(colors[0], TRACK_X, TRACK_Y, red, 2);
        fill(colors[1], TRACK_X, TRACK_Y + 2, red, 6);
        fill(colors[2], TRACK_X, TRACK_Y + 8, red, 6);
        fill(colors[3], TRACK_X, TRACK_Y + 14, red, 4);
        if (stalled) {
            for (int x = 0; x < red + TRACK_HEIGHT; x += 10) {
                diagonal(x, red);
            }
        } else {
            drawHealthSheen(red, clock);
        }
        fill(stalled ? STALLED_EDGE : HEALTH_EDGE, TRACK_X + Math.max(0, red - 2), TRACK_Y, 2, TRACK_HEIGHT);
    }

    private void drawHealthSheen(int red, double clock) {
        int topX = 2 * (int) Math.round((clock % 3.2) / 3.2 * (TRACK_WIDTH + TRACK_HEIGHT) / 2);
        for (int y = 0; y < TRACK_HEIGHT; y += 2) {
            int left = Math.max(0, topX - y);
            int right = Math.min(red, topX - y + 6);
            if (right > left) fill(y < 6 ? SHEEN_TOP : SHEEN_BASE, TRACK_X + left, TRACK_Y + y, right - left, 2);
        }
    }

    private void diagonal(int topX, int right) {
        g.setFill(STALLED_STRIPE);
        for (int y = 0; y < TRACK_HEIGHT; y += 2) {
            int x = topX - y;
            if (x >= 0 && x < right) g.fillRect(TRACK_X + x, TRACK_Y + y, Math.min(2, right - x), 2);
        }
    }

    private void drawDamage(SlimeMeterMotion bar) {
        for (var chip : bar.chips) {
            if (!chip.visible()) continue;
            int left = SlimeBossHud.hpPixels(chip.left, bar.maxHealth);
            int right = SlimeBossHud.hpPixels(chip.right, bar.maxHealth);
            if (left == right) {
                left = Math.min(left, TRACK_WIDTH - 1);
                right = left + 1;
            }
            double t = chip.fall();
            int x = TRACK_X + left, y = TRACK_Y + (int) Math.round(22 * t * t);
            g.setGlobalAlpha(1 - t * t);
            fill(TEXT_SHADOW, x, y - 1, right - left, TRACK_HEIGHT + 2);
            fill(LIFE_CHIP, x, y, right - left, TRACK_HEIGHT);
            fill(LIFE_CHIP_BASE, x, y + 9, right - left, 9);
        }
        g.setGlobalAlpha(1);
        var burst = bar.activeBurst();
        if (burst == null) return;
        int edge = SlimeBossHud.hpPixels(burst.left, bar.maxHealth);
        int x = TRACK_X + edge;
        int spillWidth = Math.min(7, edge);
        fill(HIT_SPILL, x - spillWidth, TRACK_Y, spillWidth, TRACK_HEIGHT);
        fill(HIT_EDGE, x - 2, TRACK_Y - 4, 3, TRACK_HEIGHT + 8);
        fill(HIT_EDGE, x - 4, TRACK_Y - 4, 7, 2);
        fill(HIT_EDGE, x - 4, TRACK_Y + TRACK_HEIGHT + 2, 7, 2);
    }

    private void drawFrame(MillEncounter model, double clock, boolean stalled, boolean enraged, boolean cleared) {
        double pulse = .5 + .5 * Math.sin(clock * 12);
        drawFrameRails(cleared, stalled, enraged, pulse);
        // 50% Half-phase lock threshold divider line (signaled above by intact vs shattered crown).
        fill(FRAME_PALETTE.get('K'), FRAME_MID_X - 1, TRACK_Y, 2, TRACK_HEIGHT);

        drawFrameTile(Tiles.SHOULDER_UL, 78, 22, cleared);
        drawFrameTile(Tiles.SHOULDER_UR, 568, 22, cleared);
        drawFrameTile(Tiles.SHOULDER_LL, 78, 58, cleared);
        drawFrameTile(Tiles.SHOULDER_LR, 568, 58, cleared);
        drawFrameTile(model.halfPhaseTriggered() || cleared ? Tiles.CROWN_OFF : Tiles.CROWN_ON, FRAME_MID_X - 31, 18, cleared);
        drawFrameTile(Tiles.COLLAR, COLLAR_X, 56, cleared);
        drawCollarGems(model, stalled, enraged, cleared, pulse);
        drawFrameTile(Tiles.FINIAL, TRACK_X + TRACK_WIDTH - 4, TRACK_Y - 14, cleared);
    }

    private void drawFrameRails(boolean cleared, boolean stalled, boolean enraged, double pulse) {
        Color ink = FRAME_PALETTE.get('K');
        Color silver = FRAME_PALETTE.get('L');
        Color warmGold = FRAME_PALETTE.get('G');
        Color goldHi = FRAME_PALETTE.get('Y');
        Color top = silver;
        Color middle = FRAME_PALETTE.get('S');
        Color lower = FRAME_PALETTE.get('M');
        Color inner = FRAME_PALETTE.get('N');
        if (cleared) {
            top = coldFrameColor(top);
            middle = coldFrameColor(middle);
            inner = coldFrameColor(inner);
            lower = coldFrameColor(lower);
            warmGold = coldFrameColor(warmGold);
            goldHi = coldFrameColor(goldHi);
        } else if (stalled) {
            top = silver.interpolate(FRAME_STALLED, .52 + .48 * pulse);
        } else if (enraged) {
            top = silver.interpolate(FRAME_ENRAGED, .38 + .42 * pulse);
            middle = warmGold;
        }

        int railX = TRACK_X - 2;
        int railWidth = 616 - railX + 1;
        int bottom = TRACK_Y + TRACK_HEIGHT;
        fill(ink, railX, TRACK_Y - 6, railWidth, 2);
        fill(top, railX, TRACK_Y - 4, railWidth, 2);
        fill(middle, railX, TRACK_Y - 2, railWidth, 2);
        fill(inner, railX, bottom, railWidth, 2);
        fill(lower, railX, bottom + 2, railWidth, 2);
        fill(ink, railX, bottom + 4, railWidth, 2);
        for (int x : FRAME_GOLD_INLAYS) {
            fill(goldHi, x, TRACK_Y - 4, 6, 2);
            fill(warmGold, x, bottom + 2, 6, 2);
        }
    }

    /** Bottom-center 3-gem status collar: Left Brake Axle | Central Mill Core | Right Brake Axle. */
    private void drawCollarGems(MillEncounter model, boolean stalled, boolean enraged, boolean cleared, double pulse) {
        int y = 60;
        // Left (i=0, x=COLLAR_X+10) & Right (i=1, x=COLLAR_X+46): live side-axle brake crystals on the 2px grid.
        for (int i = 0; i < 2; i++) {
            int x = COLLAR_X + 10 + 36 * i;
            boolean lit = !cleared && model.lit(i);
            if (cleared) {
                drawEmptyGem(x, y);
            } else if (lit) {
                fill(AXLE_LIT_BASE.interpolate(AXLE_LIT_HI, .55 + .45 * pulse), x - 2, y - 2, 14, 12);
                fill(AXLE_LIT_HI, x, y, 10, 4);
                fill(AXLE_LIT_BASE, x, y + 4, 10, 4);
                fill(FRAME_PALETTE.get('W'), x + 4, y + 2, 2, 4);
                fill(FRAME_PALETTE.get('W'), x + 2, y + 2, 6, 2);
            } else if (stalled) {
                fill(AXLE_STALLED_HI, x, y, 10, 4);
                fill(AXLE_STALLED_BASE, x, y + 4, 10, 4);
                fill(FRAME_PALETTE.get('I'), x + 4, y + 2, 2, 4);
            } else {
                fill(AXLE_IDLE_HI, x, y, 10, 4);
                fill(AXLE_IDLE_BASE, x, y + 4, 10, 4);
                fill(FRAME_PALETTE.get('I'), x + 4, y + 2, 2, 2);
            }
        }
        // Center (x=COLLAR_X+28): central millstone heart gem (distinct diamond hierarchy across all states).
        int cx = COLLAR_X + 28;
        if (cleared) {
            drawEmptyGem(cx, y);
        } else if (stalled) {
            fill(CORE_STALLED_BASE.interpolate(CORE_STALLED_MID, .5 + .5 * pulse), cx - 2, y - 2, 14, 12);
            fill(CORE_STALLED_HI, cx, y, 10, 2);
            fill(CORE_STALLED_MID, cx, y + 2, 10, 4);
            fill(CORE_STALLED_BASE, cx, y + 6, 10, 2);
            fill(CORE_STALLED_HI, cx + 4, y, 2, 6);
            fill(CORE_STALLED_HI, cx + 2, y + 2, 6, 2);
        } else {
            Color hi = enraged ? CORE_ENRAGED_HI : CORE_NORMAL_HI;
            Color base = enraged ? CORE_ENRAGED_BASE : CORE_NORMAL_BASE;
            if (enraged) {
                fill(base.interpolate(hi, .5 + .5 * pulse), cx - 2, y - 2, 14, 12);
            }
            fill(hi, cx, y, 10, 4);
            fill(base, cx, y + 4, 10, 4);
            fill(FRAME_PALETTE.get('W'), cx + 4, y + 2, 2, 4);
            fill(FRAME_PALETTE.get('W'), cx + 2, y + 2, 6, 2);
        }
    }

    private void drawEmptyGem(int x, int y) {
        fill(FRAME_EMPTY_GEM, x, y, 10, 8);
        for (int i = 0; i < 4; i++) {
            fill(FRAME_EMPTY_CROSS, x + 1 + 2 * i, y + 2 * i, 2, 2);
            fill(FRAME_EMPTY_CROSS, x + 7 - 2 * i, y + 2 * i, 2, 2);
        }
    }

    /** Chamfered sculpted hanging flour-sack tag below the collar (y=75..94; 12px dark interior y=79..90, open y=95). */
    private void drawFlourSackPlaque(int count) {
        int bx = 244, by = 75, bw = 200, bh = 20;
        // Subtle twin bronze link rivets bridging the gap between collar (y=73) and plaque (y=75)
        fill(TEXT_SHADOW, 320, 74, 6, 1);
        fill(SACK_RIM, 322, 74, 2, 1);
        fill(TEXT_SHADOW, 362, 74, 6, 1);
        fill(SACK_RIM, 364, 74, 2, 1);
        // 2px chamfered octagonal outer outline & beveled bronze rim (no boxy square corners!)
        fill(TEXT_SHADOW, bx + 2, by, bw - 4, bh);
        fill(TEXT_SHADOW, bx, by + 2, bw, bh - 4);
        fill(SACK_RIM, bx + 4, by + 2, bw - 8, bh - 4);
        fill(SACK_RIM, bx + 2, by + 4, bw - 4, bh - 8);
        fill(GOLD_TEXT, bx + 6, by + 2, bw - 12, 2);
        fill(SACK_RIM_DARK, bx + 6, by + bh - 4, bw - 12, 2);
        fill(SACK_BG, bx + 4, by + 4, bw - 8, bh - 8);
        // Crisp 2px-stepped pixel flour-sack icon strictly inside the 12px interior (y=79..90)
        fill(TEXT_SHADOW, bx + 10, by + 4, 10, 12);
        fill(SACK_TIE, bx + 12, by + 5, 6, 2);
        fill(SACK_CLOTH, bx + 12, by + 7, 6, 7);
        fill(SACK_HI, bx + 12, by + 7, 4, 2);
        if (shownSacks != count) {
            shownSacks = count;
            sackLabel = "面粉囊 ×" + count + " · 打爆挡弹";
            sackWidth = textWidth(sackLabel, tagFont);
        }
        int tx = bx + 24 + (bw - 30 - sackWidth) / 2;
        g.setFont(tagFont);
        g.setFill(TEXT_SHADOW);
        g.fillText(sackLabel, tx + 1, by + 5);
        g.setFill(WHITE_TEXT);
        g.fillText(sackLabel, tx, by + 4);
    }

    static String statusText(MillEncounter model) {
        if (model.step() == MillEncounter.Step.CLEARED) return "平息";
        return switch (model.step()) {
            case WIND_UP, VOLLEY -> "飞谷·弹反金粒";
            case SURGE_WARN, SURGE -> "逆水激流·冲避";
            case SHOCK_WARN, SHOCKWAVE -> "磨轮震环·穿环";
            case MARK -> model.dualBrake() ? "双轴急转·停机" : "重锤·击亮轴";
            case STALLED -> "停转·伤害翻倍";
            default -> model.enraged() ? "半血逆转" : "重锤落击";
        };
    }

    int statusEndX(MillEncounter model) {
        return statusX + textWidth(statusText(model), mainFont);
    }

    private void drawText(MillEncounter model, boolean stalled, boolean enraged, boolean brakeLit, boolean cleared) {
        String status = statusText(model);
        Color statusColor = cleared ? CLEARED_TEXT
                : stalled || brakeLit ? BRAKE_TEXT
                : (model.step() == MillEncounter.Step.SURGE_WARN || model.step() == MillEncounter.Step.SHOCK_WARN) ? WARN_TEXT
                : enraged ? ENRAGED_TEXT : NORMAL_TEXT;

        text(MillBattle.NAME, TITLE_X, TEXT_Y, mainFont, WHITE_TEXT);
        drawTitleDiamond(diamondX + 2, TEXT_Y + 5, TEXT_SHADOW);
        drawTitleDiamond(diamondX, TEXT_Y + 3, GOLD_TEXT);
        text(status, statusX, TEXT_Y, mainFont, statusColor);

        int hp = (int) Math.ceil(model.hp());
        if (shownHp != hp || shownMaxHp != model.maxHp()) {
            shownHp = hp;
            shownMaxHp = model.maxHp();
            hpText = healthText(model);
            hpWidth = textWidth(hpText, mainFont);
        }
        int valueEnd = VALUE_RIGHT;
        if (!cleared && stalled) {
            text("[2×易伤]", valueEnd - stalledChipWidth, TEXT_Y + 2, tagFont, BRAKE_TEXT);
            valueEnd -= stalledChipWidth + TEXT_GAP;
        } else if (!cleared && model.maxHp() > MillEncounter.MAX_HP) {
            text("[二周目]", valueEnd - loop2ChipWidth, TEXT_Y + 2, tagFont, GOLD_TEXT);
            valueEnd -= loop2ChipWidth + TEXT_GAP;
        }
        text(hpText, valueEnd - hpWidth, TEXT_Y, mainFont, stalled ? STALLED_VALUE : WHITE_TEXT);
    }

    private void drawBadge(double wheelAngle, boolean stalled, boolean enraged, boolean cleared) {
        g.drawImage(Tiles.BADGE_WELL, BADGE_X, BADGE_Y);
        g.save();
        g.beginPath();
        for (int y = 4; y < BADGE_CELLS - 4; y++) {
            int left = 4;
            while (!inOct(left, y, 4)) left++;
            g.rect(BADGE_X + left * 2, BADGE_Y + y * 2, BADGE_SIZE - left * 4, 2);
        }
        g.clip();
        drawMillPortrait(wheelAngle, stalled, enraged, cleared);
        g.restore();

        int mode = cleared ? BADGE_CLEARED : stalled ? BADGE_STALLED : enraged ? BADGE_ENRAGED : BADGE_NORMAL;
        g.drawImage(Tiles.BADGE_FRAMES[mode], BADGE_X - 4, BADGE_Y - 4);
    }

    /** Crisp 2px-quantized live Mill Golem portrait spinning inside the 72x72 octagonal boss medallion. */
    private void drawMillPortrait(double wheelAngle, boolean stalled, boolean enraged, boolean cleared) {
        int cx = BADGE_CENTER_X;
        int cy = BADGE_CENTER_Y + 1;
        Color ink = TEXT_SHADOW;
        Color woodDark = cleared ? PORTRAIT_WOOD_DARK_CLR : PORTRAIT_WOOD_DARK;
        Color woodMid = cleared ? PORTRAIT_WOOD_MID_CLR : PORTRAIT_WOOD_MID;
        Color woodHi = cleared ? PORTRAIT_WOOD_HI_CLR : PORTRAIT_WOOD_HI;
        Color wheelRim = cleared ? PORTRAIT_RIM_CLR : stalled ? FRAME_STALLED : enraged ? PORTRAIT_RIM_ENR : PORTRAIT_RIM_NORM;
        Color stoneDark = cleared ? PORTRAIT_STONE_DARK_CLR : PORTRAIT_STONE_DARK;
        Color stoneMid = cleared ? PORTRAIT_STONE_MID_CLR : PORTRAIT_STONE_MID;
        Color stoneCap = cleared ? PORTRAIT_CAP_CLR : PORTRAIT_CAP;
        Color capHi = cleared ? PORTRAIT_CAP_HI_CLR : PORTRAIT_CAP_HI;
        Color knotDark = cleared ? PORTRAIT_KNOT_DARK_CLR : PORTRAIT_KNOT_DARK;
        Color knotHi = cleared ? PORTRAIT_KNOT_HI_CLR : PORTRAIT_KNOT_HI;

        // 1. Wide live-spinning 8-blade wooden waterwheel extending boldly to r=24 around the compact golem torso!
        for (int i = 0; i < 16; i++) {
            double a = wheelAngle + i * (Math.PI / 8.0);
            int rx = cx + 2 * (int) Math.round((18 * Math.cos(a)) / 2.0);
            int ry = cy + 2 * (int) Math.round((18 * Math.sin(a)) / 2.0);
            fill(ink, rx - 2, ry - 2, 6, 6);
            fill(woodDark, rx - 2, ry - 2, 4, 4);
            if ((i & 1) == 0) fill(wheelRim, rx, ry, 2, 2);
        }
        for (int i = 0; i < 8; i++) {
            double a = wheelAngle + i * (Math.PI / 4.0);
            double cos = Math.cos(a), sin = Math.sin(a);
            for (int r = 12; r <= 24; r += 4) {
                int px = cx + 2 * (int) Math.round((r * cos) / 2.0);
                int py = cy + 2 * (int) Math.round((r * sin) / 2.0);
                boolean tip = r >= 22;
                fill(ink, px - 4, py - 4, 8, 8);
                fill(tip ? woodHi : woodMid, px - 2, py - 2, 4, 4);
                if (tip) fill(wheelRim, px - 2, py - 2, 2, 2);
            }
        }

        // 2. Compact twin-millstone torso, brass grain hopper crown & crimson boat-knot sash (leaves all 8 blades visible!).
        int bob = (stalled || cleared) ? 2 : 2 * (int) Math.round(Math.sin(wheelAngle * 3.0));
        int by = cy + bob;
        // Contoured 2px-stepped enraged ember silhouette rim (hugs crown, hopper, body & sash—no blunt rectangle!).
        if (enraged && !stalled) {
            fill(PORTRAIT_AURA, cx - 8, by - 20, 16, 4);
            fill(GOLD_TEXT, cx - 6, by - 20, 12, 2);
            fill(PORTRAIT_AURA, cx - 16, by - 16, 32, 8);
            fill(PORTRAIT_AURA, cx - 14, by - 10, 28, 20);
            fill(PORTRAIT_AURA, cx - 12, by + 8, 24, 2);
            fill(PORTRAIT_AURA, cx + 8, by + 2, 10, 8);
        }
        // Main millstone torso silhouette (24x18 outer ink, 20x14 sculpted core)
        fill(ink, cx - 12, by - 10, 24, 18);
        fill(stoneMid, cx - 10, by - 8, 20, 14);
        fill(stoneDark, cx - 10, by - 2, 20, 6);
        fill(stoneCap, cx - 10, by - 8, 20, 2);
        // Brass top grain hopper lid & crown funnel (28x6)
        fill(ink, cx - 14, by - 14, 28, 6);
        fill(stoneCap, cx - 12, by - 12, 24, 4);
        fill(capHi, cx - 10, by - 12, 20, 2);
        fill(ink, cx - 8, by - 18, 16, 4);
        fill(capHi, cx - 6, by - 16, 12, 2);
        // Crimson boat-knot sash & fluttering ribbon tail
        fill(ink, cx - 12, by + 2, 24, 6);
        fill(knotDark, cx - 10, by + 4, 20, 4);
        fill(knotHi, cx - 10, by + 4, 20, 2);
        fill(ink, cx + 8, by + 4, 8, 6);
        fill(knotHi, cx + 10, by + 4, 4, 4);
        // Expressive twin boss eyes (golden / crimson enraged / narrow cyan stalled / bright silver cleared)
        Color eye = cleared ? PORTRAIT_EYE_CLR : stalled ? FRAME_STALLED : enraged ? PORTRAIT_EYE_ENR : GOLD_TEXT;
        Color eyeHi = cleared ? PORTRAIT_EYE_HI_CLR : PORTRAIT_EYE_HI;
        int eyeH = (stalled || cleared) ? 2 : 6;
        fill(eye, cx - 8, by - 6, 4, eyeH);
        fill(eye, cx + 4, by - 6, 4, eyeH);
        if (!stalled && !cleared) {
            fill(eyeHi, cx - 8, by - 6, 2, 2);
            fill(eyeHi, cx + 4, by - 6, 2, 2);
        }
        // Central glowing axle gem
        fill(ink, cx - 4, by - 2, 8, 6);
        fill(cleared ? CLEARED_TEXT : stalled ? FRAME_STALLED : PORTRAIT_AXLE_GEM, cx - 2, by, 4, 2);
    }

    private void drawTitleDiamond(int x, int y, Color color) {
        g.setFill(color);
        for (int row = 0; row < 7; row++) {
            int inset = Math.abs(3 - row);
            g.fillRect(x + inset, y + row, 7 - 2 * inset, 1);
        }
    }

    private void drawFrameTile(FrameTile tile, int x, int y, boolean cleared) {
        g.drawImage(cleared ? tile.coldGray() : tile.normal(), x, y);
    }

    private int textWidth(String content, Font font) {
        measure.setText(content);
        measure.setFont(font);
        return (int) Math.ceil(measure.getLayoutBounds().getWidth());
    }

    private void text(String content, int x, int y, Font font, Color color) {
        g.setFont(font);
        g.setFill(TEXT_SHADOW);
        g.fillText(content, x + 2, y + 2);
        g.setFill(color);
        g.fillText(content, x, y);
    }

    private void fill(Color color, double x, double y, double width, double height) {
        g.setFill(color);
        g.fillRect(x, y, width, height);
    }

    private static FrameTile bakeFrameTile(String[] rows, boolean mirrorX, boolean mirrorY) {
        int columns = 0;
        for (String row : rows) columns = Math.max(columns, row.length());
        var normal = new WritableImage(columns * 2, rows.length * 2);
        var coldGray = new WritableImage(columns * 2, rows.length * 2);
        var colorWriter = normal.getPixelWriter();
        var grayWriter = coldGray.getPixelWriter();
        for (int row = 0; row < rows.length; row++) {
            for (int column = 0; column < rows[row].length(); column++) {
                char cell = rows[row].charAt(column);
                if (cell == '.') continue;
                Color color = FRAME_PALETTE.get(cell);
                Color gray = coldFrameColor(color);
                int x = 2 * (mirrorX ? columns - column - 1 : column);
                int y = 2 * (mirrorY ? rows.length - row - 1 : row);
                for (int dx = 0; dx < 2; dx++) {
                    for (int dy = 0; dy < 2; dy++) {
                        colorWriter.setColor(x + dx, y + dy, color);
                        grayWriter.setColor(x + dx, y + dy, gray);
                    }
                }
            }
        }
        return new FrameTile(normal, coldGray);
    }

    private static Color coldFrameColor(Color color) {
        double gray = color.grayscale().getRed();
        return Color.color(gray * .72, gray * .79, gray * .89);
    }

    private static boolean inOct(int x, int y, int margin) {
        int lo = margin, hi = BADGE_CELLS - 1 - margin;
        if (x < lo || x > hi || y < lo || y > hi) return false;
        int cut = Math.max(1, 7 - margin);
        return Math.min(x - lo, hi - x) + Math.min(y - lo, hi - y) >= cut;
    }

    private static WritableImage bakeBadgeWell() {
        var well = new WritableImage(BADGE_SIZE, BADGE_SIZE);
        var px = well.getPixelWriter();
        for (int y = 4; y < BADGE_CELLS - 4; y++) {
            for (int x = 4; x < BADGE_CELLS - 4; x++) {
                if (!inOct(x, y, 4)) continue;
                double radius = Math.hypot(x - BADGE_CELLS / 2.0, y - BADGE_CELLS / 2.0);
                badgeCell(px, x * 2, y * 2, radius < 8 ? 0xff1e345e : radius < 13 ? 0xff142444 : 0xff0c162e);
            }
        }
        return well;
    }

    private static WritableImage bakeBadgeFrame(int mode) {
        var frame = new WritableImage(BADGE_SIZE + 8, BADGE_SIZE + 8);
        var px = frame.getPixelWriter();
        for (int y = 0; y < BADGE_CELLS; y++) {
            for (int x = 0; x < BADGE_CELLS; x++) {
                if (!inOct(x, y, 0) || inOct(x, y, 4)) continue;
                badgeCell(px, 4 + x * 2, 4 + y * 2, badgeRingColor(x, y, mode));
            }
        }
        int middle = BADGE_SIZE / 2;
        bakeBadgeRivet(px, middle, 1, mode);
        bakeBadgeRivet(px, 1, middle, mode);
        bakeBadgeRivet(px, BADGE_SIZE - 2, middle, mode);
        bakeBadgeRivet(px, middle, BADGE_SIZE - 2, mode);
        return frame;
    }

    private static int badgeRingColor(int x, int y, int mode) {
        if (!inOct(x, y, 1) || inOct(x, y, 3)) return BADGE_INK;
        if (inOct(x, y, 2)) {
            if (mode == BADGE_CLEARED) return (x + y) % 2 == 0 ? 0xff4a628a : 0xff243454;
            if (mode == BADGE_STALLED) return (x + y) % 2 == 0 ? 0xff58e6ff : 0xff1678a8;
            return (x + y) % 2 == 0 ? BADGE_GOLD : 0xff845a20;
        }
        boolean top = y < BADGE_CELLS / 2;
        boolean corner = Math.min(x, BADGE_CELLS - 1 - x) < 9
                && Math.min(y, BADGE_CELLS - 1 - y) < 9;
        if (mode == BADGE_CLEARED) return top ? 0xff90a4c4 : 0xff365280;
        if (mode == BADGE_STALLED) return top ? 0xffdafdff : 0xff2294c8;
        if (mode == BADGE_ENRAGED || corner) return top ? BADGE_GOLD_HI : BADGE_GOLD;
        return top ? 0xffbadaf8 : 0xff365280;
    }

    private static void bakeBadgeRivet(PixelWriter px, int left, int top, int mode) {
        int base = mode == BADGE_ENRAGED ? BADGE_GOLD_HI
                : mode == BADGE_CLEARED ? 0xff4a628a : 0xff58e6ff;
        int shine = mode == BADGE_CLEARED ? 0xff90a4c4 : 0xffdafdff;
        for (int y = 0; y < 8; y += 2) {
            for (int x = 0; x < 8; x += 2) {
                boolean outline = x == 0 || x == 6 || y == 0 || y == 6;
                badgeCell(px, left + x, top + y, outline ? BADGE_INK : x == 2 && y == 2 ? shine : base);
            }
        }
    }

    private static void badgeCell(PixelWriter px, int x, int y, int argb) {
        px.setArgb(x, y, argb);
        px.setArgb(x + 1, y, argb);
        px.setArgb(x, y + 1, argb);
        px.setArgb(x + 1, y + 1, argb);
    }
}
