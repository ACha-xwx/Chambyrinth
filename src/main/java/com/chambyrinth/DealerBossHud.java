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

import static com.chambyrinth.DealerEncounter.Step;
import static com.chambyrinth.DealerEncounter.Symbol;

/**
 * Pure 2px-grid sculpted pixel-art Boss HUD for Stage 1-3 Dealer Boss (暴走改枪炉 · 千手庄家),
 * matching the exact open-silhouette dimensions, typography, 72x72 octagonal live medallion,
 * tapered 3-socket collar silhouette, and SlimeMeterMotion falling damage-chip choreography
 * of SlimeBossHud and MillBossHud.
 */
final class DealerBossHud extends Canvas {
    static final int TRACK_WIDTH = SlimeBossHud.TRACK_WIDTH;   // 540
    static final int TRACK_HEIGHT = SlimeBossHud.TRACK_HEIGHT; // 18
    static final int HUD_WIDTH = SlimeBossHud.HUD_WIDTH;       // 666
    static final int HUD_HEIGHT = SlimeBossHud.HUD_HEIGHT;     // 96
    private static final int TRACK_X = 74, TRACK_Y = 36;
    private static final int TITLE_X = 84, VALUE_RIGHT = 608, TEXT_Y = 4, TEXT_GAP = 6;
    private static final int FRAME_MID_X = TRACK_X + TRACK_WIDTH / 2; // 344
    private static final int COLLAR_X = FRAME_MID_X - 43;             // 301 (43*2 = 86px wide, centered on 344)

    // Text & telemetry palette (aligned with SlimeBossHud & MillBossHud)
    private static final Color WHITE_TEXT = Color.web("#F5F9FF");
    private static final Color TEXT_SHADOW = Color.web("#050A18");
    private static final Color GOLD_TEXT = Color.web("#FFE080");
    private static final Color PHASE2_TEXT = Color.web("#FF8898");
    private static final Color OVERHEAT_TEXT = Color.web("#7CF2FF");
    private static final Color OVERHEAT_VALUE = Color.web("#D8FDFF");
    private static final Color CHEAT_TEXT = Color.web("#DF96FF");
    private static final Color SHIELD_TEXT = Color.web("#BCEEFF");
    private static final Color CLEARED_TEXT = Color.web("#90A4C4");
    private static final Color NORMAL_TEXT = Color.web("#FFE094");

    // Recessed trough & 4-band sculpted HP fills
    private static final Color TROUGH = Color.web("#0A0F20");
    private static final Color TROUGH_SHADOW = Color.web("#050812");
    private static final Color TICK = Color.web("#141E3A");
    private static final Color[] HEALTH_NORMAL = {
            Color.web("#FF94A8"), Color.web("#E8304C"), Color.web("#B41636"), Color.web("#740C22")
    };
    private static final Color[] HEALTH_PHASE2 = {
            Color.web("#FFD090"), Color.web("#EE443C"), Color.web("#B61826"), Color.web("#6C0C1A")
    };
    private static final Color[] HEALTH_OVERHEAT = {
            Color.web("#ECFFFF"), Color.web("#6CF0FF"), Color.web("#2EB0EB"), Color.web("#18649C")
    };
    private static final Color HEALTH_EDGE = Color.web("#FF94A8");
    private static final Color OVERHEAT_EDGE = Color.web("#ECFFFF");
    private static final Color OVERHEAT_STRIPE = Color.web("#C8FBFF");
    private static final Color HIT_EDGE = Color.web("#FFFFFF");
    private static final Color HIT_SPILL = Color.web("#FF6687");
    private static final Color SHEEN_TOP = Color.web("#FFC8D6");
    private static final Color SHEEN_BASE = Color.web("#F85E78");
    private static final Color SHIELD_GLINT = Color.web("#B8F6FF");
    private static final Color LIFE_CHIP_HI = Color.web("#FFFFFF");
    private static final Color LIFE_CHIP = Color.web("#FFF2DE");
    private static final Color LIFE_CHIP_BASE = Color.web("#FF9CB0");

    // 1. Top-center 50% Gilded Lotus-Diadem & Amethyst-Ruby Furnace Crown (31 x 11 -> 62 x 22 px)
    private static final String[] CROWN_ACTIVE = {
        "..............KKK..............",
        ".............KYIYK.............",
        ".......KK...KGYGYGK...KK.......",
        "......KYGK.KGRpIpRGK.KGYK......",
        "....KKGYgGKKGRRYRRGKKGgYGKK....",
        "..KGYGggGGKKGRrVrRGKKGGggGYGK..",
        ".KGGgKKggGKKGYYGYYGKKGggKKgGGK.",
        "KKggK..KgGGKKGGYGGKKGGgK..KggKK",
        "K.KK...KKgGGKKKGKKKGGgKK...KK.K",
        ".........KKKKKK.KKKKKK.........",
        "...............................",
    };
    // Shattered Phase 2 crown with crisp cool-steel & chipped-gold fracture highlights for dark-backdrop pop
    private static final String[] CROWN_SPENT = {
        "...............................",
        "...............................",
        ".......KK....K...K....KK.......",
        "......KMGK..KMK.KMK..KGMK......",
        "....KKSMdSKKMGK.KGMKKSdMSKK....",
        "..KMSedgSSKKMLK.KLMKKSSgdeSMK..",
        ".KSSgKKddSKKSGMKMGSKKSddKKgSSK.",
        "KKddK..KgSSKKdNeNdKKSSgK..KddKK",
        "K.KK...KKdSSKKKeKKKSSdKK...KK.K",
        ".........KKKKKK.KKKKKK.........",
        "...............................",
    };

    // 2. Forged gilded-brass & steel lotus scroll shoulders (22 x 6 -> 44 x 12 px; mirrored across all 4 corners)
    private static final String[] SHOULDER_TOP_L = {
        "..KKK.................",
        ".KYGYK....KK..........",
        "KYK.KGYK.KYGK.........",
        ".KKGGKMLSLMSMLKKYGK...",
        "..KGGYLLMLMLLMLGYGKK..",
        "..KKKKKKKKKKKKKKKKKK..",
    };

    // 3. Right-end gilded lotus-crimson wings & amethyst-hilt halberd finial (28 x 23 -> 56 x 46 px)
    private static final String[] RIGHT_FINIAL = {
        "........KKK.................",
        ".......KYGYK................",
        "......KYGRrGK...............",
        ".....KYGRGKKSK..............",
        "....KYGRrKKYGK..............",
        "...KYGRGKKYGRGK.............",
        "..KGGrrKKYGRrGKK............",
        ".KGGYGK.KGGYGYGGK...........",
        "KKGYGGGKGGGRGGYGGKK.........",
        "KGGYGGKKGYYGGYGGgGKLLK......",
        "KGGYVYGYYWYYGGYGGMLWWLKK....",
        "KYYVpVYWWWWWIGGMLWWWWWIIK...",
        "KGGYVYGYYWYYGGYGGMLWWLKK....",
        "KGGYGGKKGYYGGYGGgGKLLK......",
        "KKGYGGGKGGGRGGYGGKK.........",
        ".KGGYGK.KGGYGYGGK...........",
        "..KGGrrKKYGRrGKK............",
        "...KYGRGKKYGRGK.............",
        "....KYGRrKKYGK..............",
        ".....KYGRGKKSK..............",
        "......KYGRrGK...............",
        ".......KYGYK................",
        "........KKK.................",
    };

    // 4. Tapered octagonal 3-Reel Slot Collar (43 x 12 -> 86 x 24 px, y=56..79; 45° stepped gilded shoulders matching Slime/Mill!)
    private static final String[] REEL_COLLAR = {
        "..KKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKKK..",
        ".KLLSSSSSSSSKKGYGGGYYYYYGGGYGKKSSSSSSSSLLK.",
        "KWKGKDDDDDDDDDKGYDDDDDDDDDYGKDDDDDDDDDKGKWK",
        "KLSGKDDDDDDDDDKGGDDDDDDDDDGGKDDDDDDDDDKGSLK",
        ".KKGKDDDDDDDDDKGYDDDDDDDDDYGKDDDDDDDDDKGKK.",
        "..KGKDDDDDDDDDKGGDDDDDDDDDGGKDDDDDDDDDKGK..",
        "..KGGDDDDDDDDDKGYDDDDDDDDDYGKDDDDDDDDDGGK..",
        "...KKDDDDDDDDDKGGDDDDDDDDDGGKDDDDDDDDDKK...",
        "...KKDDDDDDDDDKGYDDDDDDDDDYGKDDDDDDDDDKK...",
        "....KGGGGGGGGGKKGGYYYYYYYGGKKGGGGGGGGGK....",
        "......KKGGGGGGKKKGGYGYGYGGKKKGGGGGGKK......",
        "........KKKKKK...KKGYGYGKK...KKKKKK........",
    };

    // 5. Crisp 2px-grid 7x5 (-> 14x10 px) luminous furnace-reel runes matching every DealerEncounter.Symbol!
    private static final String[][] REEL_RUNES = {
        // ARC (电弧 — bright electric cyan-white lightning bolt)
        {
            "...WW..",
            "..WCC..",
            ".WCCWW.",
            "..CCW..",
            "..WW...",
        },
        // FIRE (燃点 — roaring orange-gold flame tongue)
        {
            "...O...",
            "..OYO..",
            ".OYYYO.",
            ".OYWYO.",
            "..OOO..",
        },
        // MIRROR (镜面 — faceted ice-white crystal diamond)
        {
            "...W...",
            "..WCW..",
            ".WCIWW.",
            "..WCW..",
            "...W...",
        },
        // HIVE (蜂巢 — emerald-gold hex honeycomb cluster)
        {
            ".EE.EE.",
            "EYEYEYE",
            ".EEYEE.",
            ".EYEYE.",
            "..EEE..",
        },
        // JAM (故障 — bold crimson-gold hazard exclamation mark)
        {
            "..RWR..",
            "..RWR..",
            "..RRR..",
            ".......",
            "..RYR..",
        },
    };

    private static final Map<Character, Color> FRAME_PALETTE = Map.ofEntries(
            Map.entry('K', Color.web("#050A18")), Map.entry('D', Color.web("#0C142C")),
            Map.entry('N', Color.web("#18274C")), Map.entry('S', Color.web("#365280")),
            Map.entry('M', Color.web("#6E94C6")), Map.entry('L', Color.web("#BADAF8")),
            Map.entry('W', Color.web("#F4FCFF")), Map.entry('g', Color.web("#845A20")),
            Map.entry('G', Color.web("#D6A03E")), Map.entry('Y', Color.web("#FFE080")),
            Map.entry('R', Color.web("#E23946")), Map.entry('r', Color.web("#941828")),
            Map.entry('p', Color.web("#FF98A8")), Map.entry('V', Color.web("#C864FF")),
            Map.entry('v', Color.web("#742CA8")), Map.entry('I', Color.web("#DAFDFF")),
            Map.entry('d', Color.web("#243454")), Map.entry('e', Color.web("#4A628A")),
            Map.entry('C', Color.web("#58E6FF")), Map.entry('O', Color.web("#FF7830")),
            Map.entry('E', Color.web("#5CE070")));

    // Dynamic frame & 3-reel socket colors (hoisted, zero per-frame Color.web parsing)
    private static final Color FRAME_OVERHEAT = Color.web("#74F2FF");
    private static final Color FRAME_PHASE2 = Color.web("#FF7864");
    private static final Color FRAME_CHEAT = Color.web("#D274FF");
    private static final Color SLOT_WELL_NORM = Color.web("#0D172B");
    private static final Color SLOT_WELL_OH = Color.web("#113452");
    private static final Color SLOT_WELL_CHEAT = Color.web("#2A1344");
    private static final Color SLOT_WELL_CLR = Color.web("#182034");
    private static final Color SLOT_IDLE_RIM = Color.web("#46648C");
    private static final Color SLOT_LOCKED_RIM = Color.web("#E2AA42");
    private static final Color SLOT_JAM_RIM = Color.web("#6EF2FF");
    private static final Color SLOT_LIT_HI = Color.web("#B8F8FF");
    private static final Color SLOT_LIT_BASE = Color.web("#28A6D8");
    private static final Color SLOT_OH_OUTER = Color.web("#38C8FF");
    private static final Color SLOT_OH_INNER = Color.web("#B8F4FF");
    private static final Color SLOT_CHEAT_HI = Color.web("#F0C4FF");
    private static final Color SLOT_CHEAT_BASE = Color.web("#A63EE8");
    private static final Color SLOT_CLR_CROSS = Color.web("#607090");

    // Portrait colors hoisted to static finals
    private static final Color PORTRAIT_ARM_DARK = Color.web("#6E4418");
    private static final Color PORTRAIT_ARM_DARK_CLR = Color.web("#48586E");
    private static final Color PORTRAIT_ARM_MID = Color.web("#C6862C");
    private static final Color PORTRAIT_ARM_MID_CLR = Color.web("#7488A2");
    private static final Color PORTRAIT_ARM_HI = Color.web("#FFE080");
    private static final Color PORTRAIT_ARM_HI_CLR = Color.web("#B4C6DC");
    private static final Color PORTRAIT_ARM_P2 = Color.web("#E84A56");
    private static final Color PORTRAIT_MASK_DARK = Color.web("#8A541A");
    private static final Color PORTRAIT_MASK_MID = Color.web("#E2A83C");
    private static final Color PORTRAIT_MASK_HI = Color.web("#FFF2A8");
    private static final Color PORTRAIT_MASK_P2_DARK = Color.web("#7E1624");
    private static final Color PORTRAIT_MASK_P2_MID = Color.web("#D63248");
    private static final Color PORTRAIT_MASK_P2_HI = Color.web("#FF9AA8");
    private static final Color PORTRAIT_MASK_OH_DARK = Color.web("#244E68");
    private static final Color PORTRAIT_MASK_OH_MID = Color.web("#4C88A8");
    private static final Color PORTRAIT_MASK_OH_HI = Color.web("#B6F8FF");
    private static final Color PORTRAIT_MASK_CLR_DARK = Color.web("#46566C");
    private static final Color PORTRAIT_MASK_CLR_MID = Color.web("#7689A4");
    private static final Color PORTRAIT_MASK_CLR_HI = Color.web("#C2D2E6");
    private static final Color PORTRAIT_EYE_P1 = Color.web("#2C160C");
    private static final Color PORTRAIT_EYE_HI = Color.web("#FFF8DC");
    private static final Color PORTRAIT_EYE_CLR = Color.web("#A8BAD0");
    private static final Color PORTRAIT_AURA_P2 = Color.web("#FF5A48");
    private static final Color PORTRAIT_AURA_CHEAT = Color.web("#C864FF");
    private static final Color PORTRAIT_STEAM = Color.web("#C6F8FF");
    private static final Color PORTRAIT_GEM_P1 = Color.web("#E23946");

    private static final int[] FRAME_GOLD_INLAYS = {126, 136, 546, 556};

    private static final int BADGE_X = 4, BADGE_Y = 9, BADGE_CELLS = 36, BADGE_SIZE = 72;
    private static final int BADGE_CENTER_X = BADGE_X + BADGE_SIZE / 2; // 40
    private static final int BADGE_CENTER_Y = BADGE_Y + BADGE_SIZE / 2; // 45
    private static final int BADGE_NORMAL = 0, BADGE_PHASE2 = 1, BADGE_OVERHEAT = 2, BADGE_CHEAT = 3, BADGE_CLEARED = 4;
    private static final int BADGE_INK = 0xff050a18, BADGE_GOLD = 0xffd6a03e, BADGE_GOLD_HI = 0xffffe080;

    private static final Symbol[] ATTACK_ORDER = {Symbol.ARC, Symbol.FIRE, Symbol.MIRROR, Symbol.HIVE};

    private record FrameTile(Image normal, Image coldGray) {}

    private static final class Tiles {
        static final FrameTile CROWN_ON = bakeFrameTile(CROWN_ACTIVE, false, false);
        static final FrameTile CROWN_OFF = bakeFrameTile(CROWN_SPENT, false, false);
        static final FrameTile SHOULDER_UL = bakeFrameTile(SHOULDER_TOP_L, false, false);
        static final FrameTile SHOULDER_UR = bakeFrameTile(SHOULDER_TOP_L, true, false);
        static final FrameTile SHOULDER_LL = bakeFrameTile(SHOULDER_TOP_L, false, true);
        static final FrameTile SHOULDER_LR = bakeFrameTile(SHOULDER_TOP_L, true, true);
        static final FrameTile FINIAL = bakeFrameTile(RIGHT_FINIAL, false, false);
        static final FrameTile COLLAR = bakeFrameTile(REEL_COLLAR, false, false);
        static final FrameTile[] RUNES = {
                bakeFrameTile(REEL_RUNES[0], false, false),
                bakeFrameTile(REEL_RUNES[1], false, false),
                bakeFrameTile(REEL_RUNES[2], false, false),
                bakeFrameTile(REEL_RUNES[3], false, false),
                bakeFrameTile(REEL_RUNES[4], false, false),
        };
        static final WritableImage BADGE_WELL = bakeBadgeWell();
        static final WritableImage[] BADGE_FRAMES = {
                bakeBadgeFrame(BADGE_NORMAL),
                bakeBadgeFrame(BADGE_PHASE2),
                bakeBadgeFrame(BADGE_OVERHEAT),
                bakeBadgeFrame(BADGE_CHEAT),
                bakeBadgeFrame(BADGE_CLEARED)
        };
    }

    private final GraphicsContext g;
    private final Text measure = new Text();
    private Font mainFont = Font.font(16), tagFont = Font.font(12);
    private int diamondX, statusX;
    private int overheatChipW, cheatChipW, shieldChipW, loop2ChipW, phase2ChipW;
    private int shownHp = -1;
    private double shownMaxHp = -1;
    private String hpText = "";
    private int hpWidth;

    DealerBossHud() {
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
        diamondX = TITLE_X + textWidth(DealerBattle.NAME, mainFont) + 7;
        statusX = diamondX + 11;
        overheatChipW = textWidth("[2×易伤]", tagFont);
        cheatChipW = textWidth("[出千!]", tagFont);
        shieldChipW = textWidth("[镜盾]", tagFont);
        loop2ChipW = textWidth("[二周目]", tagFont);
        phase2ChipW = textWidth("[斜线]", tagFont);
        shownHp = -1;
    }

    static String healthText(DealerEncounter model) {
        return (int) Math.ceil(model.hp()) + " / " + (int) Math.round(model.maxHp());
    }

    static String statusText(DealerEncounter model) {
        if (model.step() == Step.CLEARED) return "停转";
        return switch (model.step()) {
            case TRANSITION -> model.phase2() ? "二阶·斜线炸膛" : "中排·双故障";
            case SPIN_REELS -> model.isColumnShielded(model.activeColumn())
                    ? "破盾·狙可穿透"
                    : "击亮盘·停第" + (model.activeColumn() + 1) + "列";
            case RESULT_HOLD -> "九宫定格·结算";
            case CHEAT_WINDOW -> "出千·快击紫盘";
            case OVERHEAT -> "炸膛·2倍易伤";
            case PHASE_SHIFT -> "半血·斜线激活";
            case ATTACK -> {
                if (model.mirrorShieldActive()) yield "镜盾·弹反重球";
                StringBuilder sb = new StringBuilder();
                int count = 0;
                for (int want = 3; want >= 1 && count < 2; want--) {
                    for (Symbol s : ATTACK_ORDER) {
                        if (model.activeTier(s) == want) {
                            if (count > 0) sb.append('·');
                            sb.append(s.label).append('×').append(want);
                            if (++count == 2) break;
                        }
                    }
                }
                yield sb.isEmpty() ? "哑火空转" : sb.toString();
            }
            case COOLDOWN -> "机械臂回收";
            case CLEARED -> "停转";
        };
    }

    int statusEndX(DealerEncounter model) {
        return statusX + textWidth(statusText(model), mainFont);
    }

    void render(DealerEncounter model, SlimeMeterMotion bar, double clock) {
        boolean cleared = model.step() == Step.CLEARED;
        boolean overheat = model.step() == Step.OVERHEAT;
        boolean cheat = model.step() == Step.CHEAT_WINDOW;
        boolean phase2 = model.phase2() && !cleared;
        boolean shielded = !cleared && model.mirrorShieldActive();

        g.clearRect(0, 0, HUD_WIDTH, HUD_HEIGHT);
        drawTrough();
        drawVitals(bar, clock, overheat, phase2, shielded);
        drawFrame(model, clock, overheat, cheat, phase2, shielded, cleared);
        drawBadge(clock, overheat, cheat, phase2, cleared);
        drawDamage(bar);
        drawText(model, overheat, cheat, phase2, shielded, cleared);
    }

    private void drawTrough() {
        fill(TROUGH, TRACK_X, TRACK_Y, TRACK_WIDTH, TRACK_HEIGHT);
        fill(TROUGH_SHADOW, TRACK_X, TRACK_Y, TRACK_WIDTH, 2);
        g.setFill(TICK);
        for (int x = 30; x < TRACK_WIDTH; x += 30) {
            g.fillRect(TRACK_X + x, TRACK_Y + 4, 2, 10);
        }
    }

    private void drawVitals(SlimeMeterMotion bar, double clock, boolean overheat, boolean phase2, boolean shielded) {
        int red = SlimeBossHud.hpPixels(bar.red, bar.maxHealth);
        if (red <= 0) return;
        Color[] colors = overheat ? HEALTH_OVERHEAT : phase2 ? HEALTH_PHASE2 : HEALTH_NORMAL;
        fill(colors[0], TRACK_X, TRACK_Y, red, 2);
        fill(colors[1], TRACK_X, TRACK_Y + 2, red, 6);
        fill(colors[2], TRACK_X, TRACK_Y + 8, red, 6);
        fill(colors[3], TRACK_X, TRACK_Y + 14, red, 4);
        if (overheat) {
            for (int x = 0; x < red + TRACK_HEIGHT; x += 10) {
                diagonal(x, red, OVERHEAT_STRIPE);
            }
        } else {
            drawHealthSheen(red, clock);
            if (shielded) {
                fill(SHIELD_GLINT, TRACK_X, TRACK_Y, red, 2);
                for (int x = 4; x < red + TRACK_HEIGHT; x += 16) {
                    diagonal(x, red, SHIELD_GLINT);
                }
            }
        }
        fill(overheat ? OVERHEAT_EDGE : shielded ? SHIELD_GLINT : HEALTH_EDGE,
                TRACK_X + Math.max(0, red - 2), TRACK_Y, 2, TRACK_HEIGHT);
    }

    private void drawHealthSheen(int red, double clock) {
        int topX = 2 * (int) Math.round((clock % 3.2) / 3.2 * (TRACK_WIDTH + TRACK_HEIGHT) / 2);
        for (int y = 0; y < TRACK_HEIGHT; y += 2) {
            int left = Math.max(0, topX - y);
            int right = Math.min(red, topX - y + 6);
            if (right > left) fill(y < 6 ? SHEEN_TOP : SHEEN_BASE, TRACK_X + left, TRACK_Y + y, right - left, 2);
        }
    }

    private void diagonal(int topX, int right, Color color) {
        g.setFill(color);
        for (int y = 0; y < TRACK_HEIGHT; y += 2) {
            int x = topX - y;
            if (x >= 0 && x < right) g.fillRect(TRACK_X + x, TRACK_Y + y, Math.min(2, right - x), 2);
        }
    }

    /**
     * Crisp 2px-grid pixel-art falling damage shards & tapered white impact flare:
     * stays 100% opaque with full 4-sided 2px ink outline while falling cleanly below the bottom rail,
     * fading only during the final 20% tail so the arena never bleeds muddily through the shard.
     */
    private void drawDamage(SlimeMeterMotion bar) {
        for (var chip : bar.chips) {
            if (!chip.visible()) continue;
            int left = SlimeBossHud.hpPixels(chip.left, bar.maxHealth);
            int right = SlimeBossHud.hpPixels(chip.right, bar.maxHealth);
            int w = Math.max(2, right - left);
            left = Math.min(left, TRACK_WIDTH - w);
            double t = chip.fall();
            int x = TRACK_X + left;
            if (t <= 0) {
                // During HOLD: crisp 100% opaque impact flash seated strictly inside the HP trough
                g.setGlobalAlpha(1);
                fill(LIFE_CHIP_HI, x, TRACK_Y, w, 4);
                fill(LIFE_CHIP, x, TRACK_Y + 4, w, 8);
                fill(LIFE_CHIP_BASE, x, TRACK_Y + 12, w, 6);
            } else {
                // Detached shard: drops cleanly below bottom rail (y=62+ with 2px clear air gap) with full 2px dark outline & bevel!
                int dy = 2 * (int) Math.round(24 * t * t);
                int y = TRACK_Y + dy;
                int h = 14;
                double alpha = t < 0.78 ? 1.0 : Math.clamp(1.0 - (t - 0.78) / 0.22, 0, 1);
                g.setGlobalAlpha(alpha);
                fill(TEXT_SHADOW, x - 2, y - 2, w + 4, h + 4);
                fill(LIFE_CHIP_HI, x, y, w, 2);
                fill(LIFE_CHIP, x, y + 2, w, 6);
                fill(LIFE_CHIP_BASE, x, y + 8, w, 6);
                if (w >= 4) fill(LIFE_CHIP_HI, x, y, 2, h - 2);
            }
        }
        g.setGlobalAlpha(1);
        var burst = bar.activeBurst();
        if (burst == null) return;
        int edge = SlimeBossHud.hpPixels(burst.left, bar.maxHealth);
        int x = TRACK_X + edge;
        int spillWidth = Math.min(8, edge);
        // Punchy 2px-grid tapered vertical impact flare punching ±6px outside top/bottom rails!
        fill(HIT_SPILL, x - spillWidth, TRACK_Y, spillWidth, TRACK_HEIGHT);
        fill(TEXT_SHADOW, x - 4, TRACK_Y - 8, 8, TRACK_HEIGHT + 16);
        fill(HIT_EDGE, x - 2, TRACK_Y - 8, 4, TRACK_HEIGHT + 16);
        fill(HIT_EDGE, x - 6, TRACK_Y - 6, 12, 2);
        fill(HIT_EDGE, x - 6, TRACK_Y + TRACK_HEIGHT + 4, 12, 2);
        fill(LIFE_CHIP_HI, x - 2, TRACK_Y - 10, 4, 2);
        fill(LIFE_CHIP_HI, x - 2, TRACK_Y + TRACK_HEIGHT + 8, 4, 2);
    }

    private void drawFrame(DealerEncounter model, double clock, boolean overheat, boolean cheat,
                           boolean phase2, boolean shielded, boolean cleared) {
        double pulse = .5 + .5 * Math.sin(clock * 12);
        drawFrameRails(cleared, overheat, cheat, phase2, shielded, pulse);
        // 50% Phase-shift divider inside trough (paired with intact vs shattered lotus crown above).
        fill(FRAME_PALETTE.get('K'), FRAME_MID_X - 1, TRACK_Y, 2, TRACK_HEIGHT);

        drawFrameTile(Tiles.SHOULDER_UL, 78, 22, cleared);
        drawFrameTile(Tiles.SHOULDER_UR, 568, 22, cleared);
        drawFrameTile(Tiles.SHOULDER_LL, 78, 58, cleared);
        drawFrameTile(Tiles.SHOULDER_LR, 568, 58, cleared);
        drawFrameTile(model.phase2() || cleared ? Tiles.CROWN_OFF : Tiles.CROWN_ON, FRAME_MID_X - 31, 18, cleared);
        drawFrameTile(Tiles.COLLAR, COLLAR_X, 56, cleared);
        drawReelRunes(model, overheat, cheat, cleared, pulse);
        drawFrameTile(Tiles.FINIAL, TRACK_X + TRACK_WIDTH - 4, TRACK_Y - 14, cleared);
    }

    private void drawFrameRails(boolean cleared, boolean overheat, boolean cheat,
                                boolean phase2, boolean shielded, double pulse) {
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
        } else if (overheat) {
            top = silver.interpolate(FRAME_OVERHEAT, .52 + .48 * pulse);
        } else if (cheat) {
            top = silver.interpolate(FRAME_CHEAT, .48 + .52 * pulse);
            middle = FRAME_PALETTE.get('v');
        } else if (shielded) {
            top = silver.interpolate(SHIELD_GLINT, .55 + .45 * pulse);
        } else if (phase2) {
            top = silver.interpolate(FRAME_PHASE2, .38 + .42 * pulse);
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

    /**
     * Populates the 3 recessed 18x14px windows inside the tapered octagonal REEL_COLLAR (x=311, 335, 359; y=60..73)
     * with crisp 2px-grid luminous symbol runes and dynamic cyan / violet / frost-cyan / shield bezels, plus a clean
     * dark-outlined upward targeting chevron directly below the active reel (y=78..85, zero rail collision!).
     */
    private void drawReelRunes(DealerEncounter model, boolean overheat, boolean cheat,
                               boolean cleared, double pulse) {
        int wy = 60;
        for (int c = 0; c < 3; c++) {
            int wx = COLLAR_X + 10 + 24 * c; // 311, 335, 359 -> exact symmetry around FRAME_MID_X=344!
            boolean lit = !cleared && model.isPlateLit(c);
            boolean isCheatCol = cheat && model.cheatColumn() == c;
            boolean colShielded = !cleared && model.isColumnShielded(c);
            boolean colLocked = !cleared && model.columnLocked(c);
            Symbol sym = model.symbolAt(1, c);

            if (cleared) {
                fill(SLOT_WELL_CLR, wx, wy, 18, 14);
                for (int i = 0; i < 4; i++) {
                    fill(SLOT_CLR_CROSS, wx + 5 + 2 * i, wy + 3 + 2 * i, 2, 2);
                    fill(SLOT_CLR_CROSS, wx + 11 - 2 * i, wy + 3 + 2 * i, 2, 2);
                }
                continue;
            }

            // 1. Dynamic 2px socket bezel & cool/violet/dark interior well
            Color outerBezel;
            Color well;
            if (overheat) {
                outerBezel = SLOT_OH_OUTER.interpolate(SLOT_OH_INNER, .45 + .45 * pulse);
                well = SLOT_WELL_OH;
            } else if (isCheatCol) {
                outerBezel = SLOT_CHEAT_BASE.interpolate(SLOT_CHEAT_HI, .50 + .50 * pulse);
                well = SLOT_WELL_CHEAT;
            } else if (lit) {
                outerBezel = SLOT_LIT_BASE.interpolate(SLOT_LIT_HI, .50 + .50 * pulse);
                well = SLOT_WELL_NORM;
            } else if (colLocked) {
                outerBezel = sym == Symbol.JAM ? SLOT_JAM_RIM : SLOT_LOCKED_RIM;
                well = SLOT_WELL_NORM;
            } else {
                outerBezel = SLOT_IDLE_RIM;
                well = SLOT_WELL_NORM;
            }

            fill(outerBezel, wx, wy, 18, 14);
            if (overheat) {
                // Dual-tone bright frost-cyan top inner highlight for unmistakable frost-rimmed overheat lock
                fill(SLOT_OH_INNER, wx + 2, wy, 14, 2);
            }
            fill(well, wx + 2, wy + 2, 14, 10);

            // 2. Crisp 2px-grid 14x10 luminous symbol rune centered cleanly inside the well
            drawFrameTile(Tiles.RUNES[sym.ordinal()], wx + 2, wy + 2, false);

            // 3. Twin golden-white lotus-shield studs on left/right edges when column is shielded
            if (colShielded) {
                fill(GOLD_TEXT, wx, wy + 4, 2, 6);
                fill(GOLD_TEXT, wx + 16, wy + 4, 2, 6);
                fill(WHITE_TEXT, wx, wy + 6, 2, 2);
                fill(WHITE_TEXT, wx + 16, wy + 6, 2, 2);
            }

            // 4. Crisp dark-outlined 2px-grid upward chevron ▲ directly under the actively shootable reel (zero rail collision!)
            if (lit || isCheatCol) {
                Color chev = isCheatCol ? SLOT_CHEAT_HI : SLOT_LIT_HI;
                Color chevBase = isCheatCol ? SLOT_CHEAT_BASE : SLOT_LIT_BASE;
                int px = wx + 9; // exact center of reel
                int py = 82; // flush beneath REEL_COLLAR (y=56..79) with zero overlap on golden keystone tip!
                fill(TEXT_SHADOW, px - 2, py - 2, 4, 2);
                fill(TEXT_SHADOW, px - 4, py, 8, 2);
                fill(TEXT_SHADOW, px - 6, py + 2, 12, 4);
                fill(chev, px - 2, py, 4, 2);
                fill(chevBase, px - 4, py + 2, 8, 2);
                fill(chev, px - 2, py + 2, 4, 2);
            }
        }
    }

    private void drawText(DealerEncounter model, boolean overheat, boolean cheat,
                          boolean phase2, boolean shielded, boolean cleared) {
        String status = statusText(model);
        Color statusColor = cleared ? CLEARED_TEXT
                : overheat ? OVERHEAT_TEXT
                : cheat ? CHEAT_TEXT
                : shielded ? SHIELD_TEXT
                : phase2 ? PHASE2_TEXT : NORMAL_TEXT;

        text(DealerBattle.NAME, TITLE_X, TEXT_Y, mainFont, WHITE_TEXT);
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
        if (!cleared) {
            if (overheat) {
                text("[2×易伤]", valueEnd - overheatChipW, TEXT_Y + 2, tagFont, OVERHEAT_TEXT);
                valueEnd -= overheatChipW + TEXT_GAP;
            } else if (cheat) {
                text("[出千!]", valueEnd - cheatChipW, TEXT_Y + 2, tagFont, CHEAT_TEXT);
                valueEnd -= cheatChipW + TEXT_GAP;
            } else if (shielded) {
                text("[镜盾]", valueEnd - shieldChipW, TEXT_Y + 2, tagFont, SHIELD_TEXT);
                valueEnd -= shieldChipW + TEXT_GAP;
            } else if (model.maxHp() > DealerEncounter.MAX_HP) {
                text("[二周目]", valueEnd - loop2ChipW, TEXT_Y + 2, tagFont, GOLD_TEXT);
                valueEnd -= loop2ChipW + TEXT_GAP;
            } else if (phase2) {
                text("[斜线]", valueEnd - phase2ChipW, TEXT_Y + 2, tagFont, PHASE2_TEXT);
                valueEnd -= phase2ChipW + TEXT_GAP;
            }
        }
        text(hpText, valueEnd - hpWidth, TEXT_Y, mainFont, overheat ? OVERHEAT_VALUE : WHITE_TEXT);
    }

    private void drawBadge(double clock, boolean overheat, boolean cheat, boolean phase2, boolean cleared) {
        g.drawImage(Tiles.BADGE_WELL, BADGE_X, BADGE_Y);
        g.save();
        g.beginPath();
        for (int y = 4; y < BADGE_CELLS - 4; y++) {
            int left = 4;
            while (!inOct(left, y, 4)) left++;
            g.rect(BADGE_X + left * 2, BADGE_Y + y * 2, BADGE_SIZE - left * 4, 2);
        }
        g.clip();
        drawDealerPortrait(clock, overheat, cheat, phase2, cleared);
        g.restore();

        int mode = cleared ? BADGE_CLEARED
                : overheat ? BADGE_OVERHEAT
                : cheat ? BADGE_CHEAT
                : phase2 ? BADGE_PHASE2 : BADGE_NORMAL;
        g.drawImage(Tiles.BADGE_FRAMES[mode], BADGE_X - 4, BADGE_Y - 4);
    }

    /** Crisp 2px-quantized live Thousand-Armed Dealer Halo & Forge-Buddha Mask inside the 72x72 octagonal medallion. */
    private void drawDealerPortrait(double clock, boolean overheat, boolean cheat, boolean phase2, boolean cleared) {
        int cx = BADGE_CENTER_X;
        int cy = BADGE_CENTER_Y + 1;
        Color ink = TEXT_SHADOW;
        double speed = cleared ? 0.0 : overheat ? 0.35 : cheat ? 3.2 : phase2 ? 2.4 : 1.35;
        double haloAngle = clock * speed;

        Color armDark = cleared ? PORTRAIT_ARM_DARK_CLR : PORTRAIT_ARM_DARK;
        Color armMid = cleared ? PORTRAIT_ARM_MID_CLR : phase2 ? PORTRAIT_ARM_P2 : PORTRAIT_ARM_MID;
        Color armHi = cleared ? PORTRAIT_ARM_HI_CLR
                : overheat ? FRAME_OVERHEAT
                : cheat ? PORTRAIT_AURA_CHEAT : PORTRAIT_ARM_HI;

        // 1. Live-spinning 8-spoke gilded thousand-arm lotus halo extending boldly to r=24 around the central mask!
        for (int i = 0; i < 16; i++) {
            double a = haloAngle + i * (Math.PI / 8.0);
            int rx = cx + 2 * (int) Math.round((18 * Math.cos(a)) / 2.0);
            int ry = cy + 2 * (int) Math.round((18 * Math.sin(a)) / 2.0);
            fill(ink, rx - 2, ry - 2, 6, 6);
            fill(armDark, rx - 2, ry - 2, 4, 4);
            if ((i & 1) == 0) fill(armHi, rx, ry, 2, 2);
        }
        for (int i = 0; i < 8; i++) {
            double a = haloAngle + i * (Math.PI / 4.0);
            double cos = Math.cos(a), sin = Math.sin(a);
            for (int r = 12; r <= 24; r += 4) {
                int px = cx + 2 * (int) Math.round((r * cos) / 2.0);
                int py = cy + 2 * (int) Math.round((r * sin) / 2.0);
                boolean tip = r >= 22;
                fill(ink, px - 4, py - 4, 8, 8);
                fill(tip ? armHi : armMid, px - 2, py - 2, 4, 4);
                if (tip) fill(cleared ? PORTRAIT_ARM_HI_CLR : WHITE_TEXT, px - 2, py - 2, 2, 2);
            }
        }

        // 2. Sculpted Forge-Buddha Dealer Mask (compact 24x20 core so all 8 halo arms read crisply around it!).
        int bob = (overheat || cleared) ? 2 : 2 * (int) Math.round(Math.sin(clock * 4.2));
        int by = cy + bob;

        // Contoured 2px-stepped aura rim for Phase 2 Wrath or Arcane Cheat Window (zero blunt rectangle!)
        if (!cleared && !overheat && (phase2 || cheat)) {
            Color aura = cheat ? PORTRAIT_AURA_CHEAT : PORTRAIT_AURA_P2;
            Color auraHi = cheat ? SLOT_CHEAT_HI : GOLD_TEXT;
            fill(aura, cx - 8, by - 18, 16, 4);
            fill(auraHi, cx - 4, by - 20, 8, 2);
            fill(aura, cx - 14, by - 14, 28, 10);
            fill(aura, cx - 14, by - 6, 28, 14);
            fill(aura, cx - 10, by + 8, 20, 4);
        }

        Color maskDark = cleared ? PORTRAIT_MASK_CLR_DARK
                : overheat ? PORTRAIT_MASK_OH_DARK
                : phase2 ? PORTRAIT_MASK_P2_DARK : PORTRAIT_MASK_DARK;
        Color maskMid = cleared ? PORTRAIT_MASK_CLR_MID
                : overheat ? PORTRAIT_MASK_OH_MID
                : phase2 ? PORTRAIT_MASK_P2_MID : PORTRAIT_MASK_MID;
        Color maskHi = cleared ? PORTRAIT_MASK_CLR_HI
                : overheat ? PORTRAIT_MASK_OH_HI
                : phase2 ? PORTRAIT_MASK_P2_HI : PORTRAIT_MASK_HI;

        // Chamfered octagonal gilded Buddha-forge face (24x20 outer ink)
        fill(ink, cx - 10, by - 12, 20, 22);
        fill(ink, cx - 12, by - 10, 24, 18);
        fill(maskDark, cx - 8, by - 10, 16, 18);
        fill(maskMid, cx - 10, by - 8, 20, 14);
        fill(maskHi, cx - 8, by - 10, 16, 4);
        // Sculpted lotus-crown crest atop the brow
        fill(ink, cx - 8, by - 16, 16, 4);
        fill(maskHi, cx - 6, by - 14, 12, 2);
        fill(ink, cx - 4, by - 18, 8, 2);
        fill(cleared ? PORTRAIT_ARM_HI_CLR : GOLD_TEXT, cx - 2, by - 16, 4, 2);

        // Forehead tilaka jewel (crimson P1 / gold P2 / violet Cheat / frost Overheat)
        Color gem = cleared ? PORTRAIT_EYE_CLR
                : overheat ? FRAME_OVERHEAT
                : cheat ? SLOT_CHEAT_HI
                : phase2 ? GOLD_TEXT : PORTRAIT_GEM_P1;
        fill(ink, cx - 2, by - 10, 4, 4);
        fill(gem, cx - 2, by - 10, 2, 2);

        // Expressive twin eyes (serene bronze P1 / blazing gold P2 / trickster violet Cheat / stunned frost Overheat)
        Color eye = cleared ? PORTRAIT_EYE_CLR
                : overheat ? FRAME_OVERHEAT
                : cheat ? SLOT_CHEAT_HI
                : phase2 ? GOLD_TEXT : PORTRAIT_EYE_P1;
        int eyeH = (overheat || cleared) ? 2 : 4;
        fill(eye, cx - 8, by - 4, 6, eyeH);
        fill(eye, cx + 2, by - 4, 6, eyeH);
        if (!overheat && !cleared && (phase2 || cheat)) {
            fill(PORTRAIT_EYE_HI, cx - 6, by - 4, 2, 2);
            fill(PORTRAIT_EYE_HI, cx + 4, by - 4, 2, 2);
        }

        // Furnace mouth / grin (serene golden smile P1 / jagged furnace vent P2 / open steam vent Overheat)
        fill(ink, cx - 6, by + 2, 12, 4);
        if (overheat) {
            fill(FRAME_OVERHEAT, cx - 4, by + 2, 8, 2);
            int drift = 2 * (int) Math.floor((clock * 6.0) % 3);
            fill(PORTRAIT_STEAM, cx - 10, by - 16 - drift, 4, 4);
            fill(PORTRAIT_STEAM, cx + 6, by - 14 - ((drift + 2) % 6), 4, 4);
        } else if (phase2 && !cleared) {
            fill(GOLD_TEXT, cx - 4, by + 2, 2, 2);
            fill(GOLD_TEXT, cx + 2, by + 2, 2, 2);
        } else {
            fill(cleared ? PORTRAIT_ARM_HI_CLR : maskHi, cx - 4, by + 4, 8, 2);
        }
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
                badgeCell(px, x * 2, y * 2, radius < 8 ? 0xff222e56 : radius < 13 ? 0xff16203e : 0xff0c1428);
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
            if (mode == BADGE_OVERHEAT) return (x + y) % 2 == 0 ? 0xff58e6ff : 0xff1678a8;
            if (mode == BADGE_CHEAT) return (x + y) % 2 == 0 ? 0xffd274ff : 0xff6e28a4;
            return (x + y) % 2 == 0 ? BADGE_GOLD : 0xff845a20;
        }
        boolean top = y < BADGE_CELLS / 2;
        boolean corner = Math.min(x, BADGE_CELLS - 1 - x) < 9
                && Math.min(y, BADGE_CELLS - 1 - y) < 9;
        if (mode == BADGE_CLEARED) return top ? 0xff90a4c4 : 0xff365280;
        if (mode == BADGE_OVERHEAT) return top ? 0xffdafdff : 0xff2294c8;
        if (mode == BADGE_CHEAT) return top ? 0xfff0c4ff : 0xff7c2ec0;
        if (mode == BADGE_PHASE2) return top ? 0xffff98a8 : 0xffb82438;
        if (corner) return top ? BADGE_GOLD_HI : BADGE_GOLD;
        return top ? 0xffbadaf8 : 0xff365280;
    }

    private static void bakeBadgeRivet(PixelWriter px, int left, int top, int mode) {
        int base = mode == BADGE_PHASE2 ? 0xffe8485c
                : mode == BADGE_CHEAT ? 0xffc864ff
                : mode == BADGE_CLEARED ? 0xff4a628a : 0xff58e6ff;
        int shine = mode == BADGE_CLEARED ? 0xff90a4c4
                : mode == BADGE_PHASE2 ? BADGE_GOLD_HI : 0xffdafdff;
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
