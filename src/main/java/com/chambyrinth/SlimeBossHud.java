package com.chambyrinth;

import java.util.Map;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

/** Pixel-art presentation of the existing boss state and HP-space meter animation. */
final class SlimeBossHud extends Pane {
    static final int TRACK_WIDTH = 540, TRACK_HEIGHT = 18, HUD_WIDTH = 666, HUD_HEIGHT = 96;
    private static final int TRACK_X = 74, TRACK_Y = 36;
    private static final int TITLE_X = 84, VALUE_RIGHT = 608, TEXT_Y = 4, TEXT_GAP = 6;
    private double shownMaxHp;

    private static final Color WHITE_TEXT = Color.web("#F5F9FF");
    private static final Color TEXT_SHADOW = Color.web("#050A18");
    private static final Color GOLD_TEXT = Color.web("#FFE080");
    private static final Color SWEEP_TEXT = Color.web("#FFD878");
    private static final Color SWEEP_VALUE = Color.web("#FFE8B6");
    private static final Color WARD_TEXT = Color.web("#7CF2FF");
    private static final Color CLEARED_TEXT = Color.web("#90A4C4");
    private static final Color NORMAL_TEXT = Color.web("#7CECFF");

    private static final Color TROUGH = Color.web("#0A0F20");
    private static final Color TROUGH_SHADOW = Color.web("#050812");
    private static final Color TICK = Color.web("#141E3A");
    private static final Color[] HEALTH = {
            Color.web("#FF94A8"), Color.web("#E8304C"), Color.web("#B41636"), Color.web("#740C22")
    };
    private static final Color[] SWEEP_HEALTH = {
            Color.web("#FFF2C6"), Color.web("#CE7C60"), Color.web("#9A4C44"), Color.web("#602C2E")
    };
    private static final Color REGEN_TOP = Color.web("#B6FFD4");
    private static final Color REGEN_MID = Color.web("#69ED98");
    private static final Color REGEN_BASE = Color.web("#2A9E62");
    private static final Color HEALTH_EDGE = Color.web("#FF94A8");
    private static final Color HIT_EDGE = Color.web("#FFF6F8");
    private static final Color HIT_SPILL = Color.web("#FF6687");
    private static final Color SHEEN_TOP = Color.web("#FFC8D6");
    private static final Color SHEEN_BASE = Color.web("#F85E78");
    private static final Color ARMOR_STRIPE = Color.web("#FFE8A8");
    private static final Color SHIELD_EDGE = Color.web("#F6FEFF");
    private static final Color SHIELD_MID = Color.web("#7AE2FF");
    private static final Color SHIELD_BASE = Color.web("#3C9CD2");
    private static final Color SHIELD_FACET = Color.web("#DCFCFF");
    private static final Color SHIELD_CHIP = Color.web("#D6F6FF");
    private static final Color LIFE_CHIP = Color.web("#FFF8E8");
    private static final Color LIFE_CHIP_BASE = Color.web("#FFD8DE");
    private static final Color ENERGY_GLINT = Color.web("#FFF2A7");

    private final GraphicsContext g;
    private final Text measure = new Text();
    private Font mainFont = Font.font(16), armorFont = Font.font(12);
    private int diamondX, statusX;
    private int shownHp = -1, shownWard = -1;
    private String hpText = "", wardText = "";
    private int hpWidth, wardWidth, armorWidth;

    SlimeBossHud(Image[] idleSheets) {
        Canvas canvas = new Canvas(HUD_WIDTH, HUD_HEIGHT);
        g = canvas.getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.setTextBaseline(VPos.TOP);
        getChildren().add(canvas);
        setId("boss-hud");
        setManaged(false);
        setMouseTransparent(true);
        setMinSize(HUD_WIDTH, HUD_HEIGHT);
        setPrefSize(HUD_WIDTH, HUD_HEIGHT);
        setMaxSize(HUD_WIDTH, HUD_HEIGHT);
        resize(HUD_WIDTH, HUD_HEIGHT);
        setVisible(false);
        bakePortraits(idleSheets);
        setFontFamily(mainFont.getFamily());
    }

    void setFontFamily(String family) {
        mainFont = new Font(family, 16);
        armorFont = new Font(family, 12);
        diamondX = TITLE_X + textWidth(SlimeIntroduction.NAME, mainFont) + 7;
        statusX = diamondX + 11;
        armorWidth = textWidth("[霸体]", armorFont);
        shownHp = shownWard = -1;
    }

    void render(SlimeEncounter model, SlimeMeterMotion bar, double clock, double energyRise) {
        boolean superArmor = model.move == SlimeEncounter.Move.SWEEP;
        var skill = model.specials.skill;
        int activeCaster = skill == null ? -1 : skill.ordinal() / 2;

        g.clearRect(0, 0, HUD_WIDTH, HUD_HEIGHT);
        drawTrough();
        drawVitals(bar, clock, superArmor);
        drawFrame(model, clock, superArmor, activeCaster);
        drawBadge(model, superArmor);
        // The rail is opaque, so draw the pickup glint on its front face.
        if (energyRise > 0) {
            fill(ENERGY_GLINT, TRACK_X, 58, snap2((1 - energyRise / .72) * TRACK_WIDTH), 2);
        }
        drawDamage(bar);
        drawText(model, superArmor, activeCaster);
    }

    private void drawTrough() {
        fill(TROUGH, TRACK_X, TRACK_Y, TRACK_WIDTH, TRACK_HEIGHT);
        fill(TROUGH_SHADOW, TRACK_X, TRACK_Y, TRACK_WIDTH, 2);
        g.setFill(TICK);
        for (int x = 30; x < TRACK_WIDTH; x += 30) {
            g.fillRect(TRACK_X + x, TRACK_Y + 4, 2, 10);
        }
    }

    private void drawVitals(SlimeMeterMotion bar, double clock, boolean superArmor) {
        int health = hpPixels(bar.health, bar.maxHealth), red = hpPixels(bar.red, bar.maxHealth);
        if (health > red) {
            fill(REGEN_TOP, TRACK_X, TRACK_Y, health, 2);
            fill(REGEN_MID, TRACK_X, TRACK_Y + 2, health, 8);
            fill(REGEN_BASE, TRACK_X, TRACK_Y + 10, health, 8);
        }
        if (red > 0) {
            Color[] colors = superArmor ? SWEEP_HEALTH : HEALTH;
            fill(colors[0], TRACK_X, TRACK_Y, red, 2);
            fill(colors[1], TRACK_X, TRACK_Y + 2, red, 6);
            fill(colors[2], TRACK_X, TRACK_Y + 8, red, 6);
            fill(colors[3], TRACK_X, TRACK_Y + 14, red, 4);
            if (superArmor) {
                for (int x = 0; x < red + TRACK_HEIGHT; x += 10) {
                    diagonal(x, 0, red, TRACK_Y, ARMOR_STRIPE);
                }
            } else {
                drawHealthSheen(red, clock);
            }
            fill(HEALTH_EDGE, TRACK_X + red - 2, TRACK_Y, 2, TRACK_HEIGHT);
        }
        int shieldEnd = hpPixels(bar.health + bar.shield, bar.maxHealth);
        if (shieldEnd > health) {
            int width = shieldEnd - health;
            fill(SHIELD_EDGE, TRACK_X + health, TRACK_Y, width, 3);
            fill(SHIELD_MID, TRACK_X + health, TRACK_Y + 3, width, 9);
            fill(SHIELD_BASE, TRACK_X + health, TRACK_Y + 12, width, 6);
            for (int x = health + 6; x < shieldEnd + TRACK_HEIGHT; x += 12) {
                diagonal(x, health, shieldEnd, TRACK_Y + 4, SHIELD_FACET);
            }
            fill(SHIELD_EDGE, TRACK_X + shieldEnd - 2, TRACK_Y, 2, TRACK_HEIGHT);
        }
    }

    private void drawDamage(SlimeMeterMotion bar) {
        for (var chip : bar.chips) {
            if (!chip.visible()) continue;
            int left = hpPixels(chip.left, bar.maxHealth), right = hpPixels(chip.right, bar.maxHealth);
            if (left == right) {
                // A fractional hit still needs one pixel of feedback.
                left = Math.min(left, TRACK_WIDTH - 1);
                right = left + 1;
            }
            int shieldFrom = hpPixels(chip.shieldFrom, bar.maxHealth);
            if (chip.shieldFrom == chip.left) shieldFrom = left;
            if (chip.shieldFrom == chip.right) shieldFrom = right;
            double t = chip.fall();
            int x = TRACK_X + left, y = TRACK_Y + (int) Math.round(22 * t * t);
            g.setGlobalAlpha(1 - t * t);
            fill(TEXT_SHADOW, x, y - 1, right - left, TRACK_HEIGHT + 2);
            if (shieldFrom > left) {
                fill(LIFE_CHIP, x, y, shieldFrom - left, TRACK_HEIGHT);
                fill(LIFE_CHIP_BASE, x, y + 9, shieldFrom - left, 9);
            }
            if (right > shieldFrom) {
                fill(SHIELD_CHIP, TRACK_X + shieldFrom, y, right - shieldFrom, TRACK_HEIGHT);
            }
        }
        g.setGlobalAlpha(1);
        var burst = bar.activeBurst();
        if (burst == null) return;
        int edge = hpPixels(burst.left, bar.maxHealth);
        int x = TRACK_X + edge;
        boolean shieldOnly = burst.shieldFrom == burst.left;
        Color core = shieldOnly ? SHIELD_EDGE : HIT_EDGE;
        Color spill = shieldOnly ? SHIELD_MID : HIT_SPILL;
        int spillWidth = Math.min(7, edge);
        fill(spill, x - spillWidth, TRACK_Y, spillWidth, TRACK_HEIGHT);
        fill(core, x - 2, TRACK_Y - 4, 3, TRACK_HEIGHT + 8);
        fill(core, x - 4, TRACK_Y - 4, 7, 2);
        fill(core, x - 4, TRACK_Y + TRACK_HEIGHT + 2, 7, 2);
    }

    private void drawHealthSheen(int red, double clock) {
        int topX = 2 * (int) Math.round((clock % 3.2) / 3.2 * (TRACK_WIDTH + TRACK_HEIGHT) / 2);
        for (int y = 0; y < TRACK_HEIGHT; y += 2) {
            int left = Math.max(0, topX - y);
            int right = Math.min(red, topX - y + 6);
            if (right > left) fill(y < 6 ? SHEEN_TOP : SHEEN_BASE, TRACK_X + left, TRACK_Y + y, right - left, 2);
        }
    }

    private void diagonal(int topX, int left, int right, int startY, Color color) {
        g.setFill(color);
        for (int y = startY - TRACK_Y; y < TRACK_HEIGHT; y += 2) {
            int x = topX - y;
            if (x >= left && x < right) g.fillRect(TRACK_X + x, TRACK_Y + y, 2, 2);
        }
    }

    static int hpPixels(double hp, double maxHp) {
        return (int) Math.clamp(Math.round(hp * TRACK_WIDTH / maxHp), 0, TRACK_WIDTH);
    }

    private static int snap2(double pixels) {
        return (int) Math.clamp(Math.round(pixels / 2) * 2, 0, TRACK_WIDTH);
    }

    private void fill(Color color, double x, double y, double width, double height) {
        g.setFill(color);
        g.fillRect(x, y, width, height);
    }

    static String healthText(SlimeEncounter model) {
        return (int)Math.ceil(model.total()) + " / " + (int)Math.round(model.maxTotalHealth());
    }

    private void drawText(SlimeEncounter model, boolean superArmor, int activeCaster) {
        String status;
        Color statusColor;
        if (model.formation == SlimeEncounter.Formation.CLEARED) {
            status = "平息";
            statusColor = CLEARED_TEXT;
        } else if (superArmor) {
            status = "巨型 · 半场扫线";
            statusColor = SWEEP_TEXT;
        } else if (model.support == SlimeEncounter.Support.MEND) {
            status = "凝胶再生";
            statusColor = FRAME_GEM_LIGHT[0];
        } else if (model.support == SlimeEncounter.Support.WARD) {
            status = "结晶护盾";
            statusColor = WARD_TEXT;
        } else if (activeCaster >= 0) {
            status = model.specials.skill.title;
            statusColor = FRAME_GEM_LIGHT[activeCaster];
        } else {
            status = model.title();
            statusColor = NORMAL_TEXT;
        }
        text(SlimeIntroduction.NAME, TITLE_X, TEXT_Y, mainFont, WHITE_TEXT);
        drawTitleDiamond(diamondX + 2, TEXT_Y + 5, TEXT_SHADOW);
        drawTitleDiamond(diamondX, TEXT_Y + 3, GOLD_TEXT);
        text(status, statusX, TEXT_Y, mainFont, statusColor);

        int hp = (int) Math.ceil(model.total()), shield = (int) Math.ceil(model.shield);
        if (shownHp != hp || shownMaxHp != model.maxTotalHealth()) {
            shownMaxHp = model.maxTotalHealth();
            shownHp = hp;
            hpText = healthText(model);
            hpWidth = textWidth(hpText, mainFont);
        }
        if (shownWard != shield) {
            shownWard = shield;
            wardText = "◇" + shield;
            wardWidth = textWidth(wardText, mainFont);
        }
        int valueEnd = VALUE_RIGHT;
        if (superArmor) {
            text("[霸体]", valueEnd - armorWidth, TEXT_Y + 2, armorFont, GOLD_TEXT);
            valueEnd -= armorWidth + TEXT_GAP;
        } else if (shield > 0) {
            text(wardText, valueEnd - wardWidth, TEXT_Y, mainFont, WARD_TEXT);
            valueEnd -= wardWidth + TEXT_GAP;
        }
        text(hpText, valueEnd - hpWidth, TEXT_Y, mainFont, superArmor ? SWEEP_VALUE : WHITE_TEXT);
    }

    private void drawTitleDiamond(int x, int y, Color color) {
        g.setFill(color);
        for (int row = 0; row < 7; row++) {
            int inset = Math.abs(3 - row);
            g.fillRect(x + inset, y + row, 7 - 2 * inset, 1);
        }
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

    // 1. 顶中半血 三瓣青蓝棱晶王冠（31 × 11 -> 62 × 22 px）
    private static final String[] CROWN_ACTIVE = {
        "...............K...............",
        "..............KIK..............",
        ".............KICCK.............",
        ".........K..KICCCcK..K.........",
        "........KIK.KIKCCccKKIK........",
        "....KK.KICCKMKICCccMKCCK.KK....",
        "...KWLKKCCcKGGKcccKGGcCCKKLWK..",
        "..KWLSMKccKKYGgcccgGYKKccKMSLWK",
        ".KKSLSNSMKKYGGgKKKgGGYKKMSNSLSKK",
        "KK..KKDNSKGGGGK...KGGGGKSNDKK..KK",
        "......KK..KKKK.....KKKK..KK......",
    };
    private static final String[] CROWN_SPENT = {
        "...............K...............",
        "..............KeK..............",
        ".............KedDK.............",
        ".........K..KedddNK..K.........",
        "........KeK.KKeddNNKKeK........",
        "....KK.KedDKMKdddNNMKddK.KK....",
        "...KLSLKddNKSSKdddKSSNdDKLSLK..",
        "..KLSNSKddKKSMNdddNMSKKddKSNSLK",
        ".KKSNDNSNKKSSSNKKKNSSSKKNSNDNSKK",
        "KK..KKDNSKSSSSK...KSSSSKSNDKK..KK",
        "......KK..KKKK.....KKKK..KK......",
    };

    // 2. 冷银卷草肩饰（22 × 6 -> 44 × 12 px；右上水平镜像，左下垂直镜像，右下双镜像）
    private static final String[] SHOULDER_TOP_L = {
        "..KKK.................",
        ".KWLWK....KK..........",
        "KWK.KLSK.KWLK.........",
        ".KKGGKMLSLMSMLKKWLK...",
        "..KGGYLLMLMLLMLWLSKK..",
        "..KKKKKKKKKKKKKKKKKK..",
    };

    // 3. 右端银翼青晶矛锋（28 × 23 -> 56 × 46 px）
    private static final String[] RIGHT_FINIAL = {
        "........KKK.................",
        ".......KWLWK................",
        "......KWLSNSK...............",
        ".....KWLSMKKK...............",
        "....KWLSNKKWLK..............",
        "...KGLSMKKWLSNK.............",
        "..KGYSMKKWLSNSKK............",
        ".KGGYSLKKMLSMWWLK...........",
        "KKGYGSLMLMMLSMWLSKK.........",
        "KSSGSLMMLWLLMSLMLLCKK.......",
        "KLLGYGLWWLWWLLCICCCIKK......",
        "KWWYCYGWWCWWICCCCIIIIKK.....",
        "KLLGYGLWWLWWLLCICCCIKK......",
        "KSSGSLMMLWLLMSLMLLCKK.......",
        "KKGYGSLMLMMLSMWLSKK.........",
        ".KGGYSLKKMLSMWWLK...........",
        "..KGYSMKKWLSNSKK............",
        "...KGLSMKKWLSNK.............",
        "....KWLSNKKWLK..............",
        ".....KWLSMKKK...............",
        "......KWLSNSK...............",
        ".......KWLWK................",
        "........KKK.................",
    };

    // 4. 阶段阈值变阵双獠牙（7 × 5 -> 14 × 10 px；下牙为上牙垂直镜像）
    private static final String[] FANG_TOP_INTACT = {
        "KKGGGKK",
        ".KGYGK.",
        "..KYK..",
        "..KCK..",
        "...K...",
    };
    private static final String[] FANG_TOP_BROKEN = {
        "KKSSSKK",
        ".KSNSK.",
        "..KNK..",
        "..KDK..",
        "...K...",
    };

    // 5. 底中三共生体宝石托座（33 × 10 -> 66 × 20 px）
    private static final String[] GEM_COLLAR = {
        "..KKKKKKKKKKKKKKKKKKKKKKKKKKKKK..",
        ".KLLSSSSSSSSSSSSSSSSSSSSSSSSSLLK.",
        "KWKGGKDDDDDKGGKDDDDDKGGKDDDDDKGWK",
        "KLSGKDDDDDDDKGKDDDDDDDKGKDDDDDKSLK",
        ".KKGKDDDDDDDKGKDDDDDDDKGKDDDDDKK.",
        "..KGKDDDDDDDKGKDDDDDDDKGKDDDDDK..",
        "..KGGKDDDDDKGGKDDDDDKGGKDDDDDKG..",
        "...KKGGKKKGGGGGGKKKGGGGGGKKKGGK..",
        ".....KKKGGK.....KKK.....KGGKKK...",
        "........KK...............KK......",
    };

    private static final Map<Character, Color> FRAME_PALETTE = Map.ofEntries(
            Map.entry('K', Color.web("#050A18")), Map.entry('D', Color.web("#0C142C")),
            Map.entry('N', Color.web("#18274C")), Map.entry('S', Color.web("#365280")),
            Map.entry('M', Color.web("#6E94C6")), Map.entry('L', Color.web("#BADAF8")),
            Map.entry('W', Color.web("#F4FCFF")), Map.entry('g', Color.web("#845A20")),
            Map.entry('G', Color.web("#D6A03E")), Map.entry('Y', Color.web("#FFE080")),
            Map.entry('c', Color.web("#1678A8")), Map.entry('C', Color.web("#58E6FF")),
            Map.entry('I', Color.web("#DAFDFF")), Map.entry('d', Color.web("#243454")),
            Map.entry('e', Color.web("#4A628A")));
    private static final Color FRAME_MEND = Color.web("#82F5B8");
    private static final Color FRAME_WARD = Color.web("#84EEFF");
    private static final Color FRAME_ENRAGED = Color.web("#FFB840");
    private static final Color FRAME_EMPTY_GEM = Color.web("#182034");
    private static final Color FRAME_EMPTY_CROSS = Color.web("#607090");
    private static final Color[] FRAME_GEM_LIGHT = {
            Color.web("#7BDBB2"), Color.web("#94B8F9"), Color.web("#F9AD62")
    };
    private static final Color[] FRAME_GEM_DARK = {
            Color.web("#2A8662"), Color.web("#385EA8"), Color.web("#A25420")
    };
    private static final int[] FRAME_GOLD_INLAYS = {126, 136, 546, 556};
    private static final int FRAME_MID_X = TRACK_X + TRACK_WIDTH / 2;
    private static final int COLLAR_X = FRAME_MID_X - 33;

    private final FrameTile crownActive = bakeFrameTile(CROWN_ACTIVE, false, false);
    private final FrameTile crownSpent = bakeFrameTile(CROWN_SPENT, false, false);
    private final FrameTile shoulderUpperLeft = bakeFrameTile(SHOULDER_TOP_L, false, false);
    private final FrameTile shoulderUpperRight = bakeFrameTile(SHOULDER_TOP_L, true, false);
    private final FrameTile shoulderLowerLeft = bakeFrameTile(SHOULDER_TOP_L, false, true);
    private final FrameTile shoulderLowerRight = bakeFrameTile(SHOULDER_TOP_L, true, true);
    private final FrameTile finial = bakeFrameTile(RIGHT_FINIAL, false, false);
    private final FrameTile fangIntactUpper = bakeFrameTile(FANG_TOP_INTACT, false, false);
    private final FrameTile fangIntactLower = bakeFrameTile(FANG_TOP_INTACT, false, true);
    private final FrameTile fangBrokenUpper = bakeFrameTile(FANG_TOP_BROKEN, false, false);
    private final FrameTile fangBrokenLower = bakeFrameTile(FANG_TOP_BROKEN, false, true);
    private final FrameTile collar = bakeFrameTile(GEM_COLLAR, false, false);

    private record FrameTile(Image normal, Image coldGray) {}

    private static FrameTile bakeFrameTile(String[] rows, boolean mirrorX, boolean mirrorY) {
        // Some hand-authored crown and collar rows extend beyond their nominal width.
        // Preserve each specified cell, including those outermost pixels in the reference.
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

    private void drawFrameTile(FrameTile tile, int x, int y, boolean cleared) {
        g.drawImage(cleared ? tile.coldGray() : tile.normal(), x, y);
    }

    private void drawFrame(SlimeEncounter model, double clock, boolean superArmor, int activeCaster) {
        boolean cleared = model.formation == SlimeEncounter.Formation.CLEARED;
        double pulse = .5 + .5 * Math.sin(clock * 12);
        drawFrameRails(model.support, cleared, superArmor, pulse);
        double hp = model.total();
        drawFrameFangs(TRACK_X + TRACK_WIDTH / 3, hp > model.phaseHealth(), cleared);
        drawFrameFangs(TRACK_X + 2 * TRACK_WIDTH / 3, hp > 2 * model.phaseHealth(), cleared);
        drawFrameTile(shoulderUpperLeft, 78, 22, cleared);
        drawFrameTile(shoulderUpperRight, 568, 22, cleared);
        drawFrameTile(shoulderLowerLeft, 78, 58, cleared);
        drawFrameTile(shoulderLowerRight, 568, 58, cleared);
        drawFrameTile(model.dropTriggered || cleared ? crownSpent : crownActive, FRAME_MID_X - 31, 18, cleared);
        drawFrameTile(collar, COLLAR_X, 56, cleared);
        for (SlimeEncounter.Body body : model.bodies) {
            drawFrameGem(body, body.index == activeCaster, pulse);
        }
        drawFrameTile(finial, TRACK_X + TRACK_WIDTH - 4, TRACK_Y - 14, cleared);
    }

    private void drawFrameRails(SlimeEncounter.Support support, boolean cleared, boolean superArmor, double pulse) {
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
        } else if (superArmor) {
            top = goldHi;
            middle = lower = warmGold;
        } else if (support == SlimeEncounter.Support.MEND) {
            top = silver.interpolate(FRAME_MEND, .48 + .52 * pulse);
        } else if (support == SlimeEncounter.Support.WARD) {
            top = silver.interpolate(FRAME_WARD, .48 + .52 * pulse);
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

    private void drawFrameFangs(int x, boolean intact, boolean cleared) {
        fill(FRAME_PALETTE.get('K'), x - 1, TRACK_Y, 2, TRACK_HEIGHT);
        drawFrameTile(intact ? fangIntactUpper : fangBrokenUpper, x - 7, 28, cleared);
        drawFrameTile(intact ? fangIntactLower : fangBrokenLower, x - 7, 52, cleared);
    }

    private void drawFrameGem(SlimeEncounter.Body body, boolean casting, double pulse) {
        int x = COLLAR_X + 10 + 18 * body.index;
        int y = 62;
        if (!body.alive()) {
            fill(FRAME_EMPTY_GEM, x, y, 10, 8);
            for (int i = 0; i < 4; i++) {
                fill(FRAME_EMPTY_CROSS, x + 1 + 2 * i, y + 2 * i, 2, 2);
                fill(FRAME_EMPTY_CROSS, x + 7 - 2 * i, y + 2 * i, 2, 2);
            }
            return;
        }
        Color light = FRAME_GEM_LIGHT[body.index];
        Color dark = FRAME_GEM_DARK[body.index];
        if (casting) {
            fill(dark.interpolate(light, .6 + .4 * pulse), x - 2, y - 2, 14, 12);
        } else if (body.enraged) {
            fill(FRAME_ENRAGED, x - 2, y - 2, 14, 12);
        }
        fill(light, x, y, 10, 4);
        fill(dark, x, y + 4, 10, 4);
        Color shine = FRAME_PALETTE.get('W');
        switch (body.index) {
            case 0 -> {
                fill(shine,x+4,y,2,8);
                fill(shine,x+2,y+3,6,2);
            }
            case 1 -> {
                fill(shine,x+2,y+2,2,2);
                fill(shine,x+6,y+2,2,2);
                fill(shine,x+4,y+4,2,2);
            }
            case 2 -> {
                fill(shine,x+4,y+1,2,2);
                fill(shine,x+2,y+3,2,2);
                fill(shine,x+6,y+3,2,2);
            }
        }
    }

    private static final int BADGE_X = 4, BADGE_Y = 9, BADGE_CELLS = 36, BADGE_SIZE = 72;
    private static final int BADGE_CENTER_X = BADGE_X + BADGE_SIZE / 2;
    private static final int BADGE_CENTER_Y = BADGE_Y + BADGE_SIZE / 2;
    private static final int PORTRAIT_SIZE = 64;
    private static final int PORTRAIT_ALIVE = 0, PORTRAIT_ENRAGED = 1, PORTRAIT_DEAD = 2;
    private static final int BADGE_NORMAL = 0, BADGE_ARMOR = 1, BADGE_CLEARED = 2;
    private static final int[] PORTRAIT_FRAMES = {4, 0, 5};
    private static final int[] PORTRAIT_ORDER = {2, 0, 1};
    private static final int[] PORTRAIT_DX = {-12, 12, 0}, PORTRAIT_DY = {11, 11, -11};
    private static final int BADGE_INK = 0xff050a18, BADGE_GOLD = 0xffd6a03e, BADGE_GOLD_HI = 0xffffe080;

    private final WritableImage[][] portraits = new WritableImage[3][3];
    private final WritableImage[][] giantPortraits = new WritableImage[3][2];
    private final WritableImage badgeWell = new WritableImage(BADGE_SIZE, BADGE_SIZE);
    private final WritableImage[] badgeFrames = new WritableImage[3];

    private void bakePortraits(Image[] idleSheets) {
        for (int i = 0; i < portraits.length; i++) {
            var reader = idleSheets[i].getPixelReader();
            int[] cleaned = new int[PORTRAIT_SIZE * PORTRAIT_SIZE];
            for (int y = 0; y < PORTRAIT_SIZE; y++) {
                for (int x = 0; x < PORTRAIT_SIZE; x++) {
                    int argb = reader.getArgb(PORTRAIT_FRAMES[i] * PORTRAIT_SIZE + x, y);
                    boolean footShadow = y >= 39 && (argb >>> 24) < 210;
                    boolean strayBubble = (i == 0 && y < 24)
                            || (i == 1 && (y < 25 || (x <= 25 && y <= 29)));
                    if (!footShadow && !strayBubble) cleaned[y * PORTRAIT_SIZE + x] = argb;
                }
            }
            for (int state = 0; state < portraits[i].length; state++) {
                portraits[i][state] = new WritableImage(PORTRAIT_SIZE, PORTRAIT_SIZE);
            }
            var alive = portraits[i][PORTRAIT_ALIVE].getPixelWriter();
            var enraged = portraits[i][PORTRAIT_ENRAGED].getPixelWriter();
            var dead = portraits[i][PORTRAIT_DEAD].getPixelWriter();
            for (int y = 0; y < PORTRAIT_SIZE; y++) {
                for (int x = 0; x < PORTRAIT_SIZE; x++) {
                    int argb = cleaned[y * PORTRAIT_SIZE + x];
                    alive.setArgb(x, y, argb);
                    if ((argb >>> 24) > 20) {
                        double lum = .299 * ((argb >>> 16) & 255) + .587 * ((argb >>> 8) & 255)
                                + .114 * (argb & 255);
                        int v = Math.clamp((int) (lum * .55 + 38), 54, 145);
                        dead.setArgb(x, y, (220 << 24) | ((v - 6) << 16) | (v << 8) | (v + 18));
                    } else if (hasPortraitPixel(cleaned, x - 1, y) || hasPortraitPixel(cleaned, x + 1, y)
                            || hasPortraitPixel(cleaned, x, y - 1) || hasPortraitPixel(cleaned, x, y + 1)) {
                        argb = 0xffffae40;
                    }
                    enraged.setArgb(x, y, argb);
                }
            }
            for (int state = 0; state < giantPortraits[i].length; state++) {
                giantPortraits[i][state] = bakeGiantPortrait(portraits[i][state]);
            }
        }

        var well = badgeWell.getPixelWriter();
        for (int y = 4; y < BADGE_CELLS - 4; y++) {
            for (int x = 4; x < BADGE_CELLS - 4; x++) {
                if (!inOct(x, y, 4)) continue;
                double radius = Math.hypot(x - BADGE_CELLS / 2.0, y - BADGE_CELLS / 2.0);
                badgeCell(well, x * 2, y * 2, radius < 8 ? 0xff1e345e : radius < 13 ? 0xff142444 : 0xff0c162e);
            }
        }
        for (int mode = 0; mode < badgeFrames.length; mode++) badgeFrames[mode] = bakeBadgeFrame(mode);
    }

    private static WritableImage bakeGiantPortrait(WritableImage portrait) {
        // Bake exact 3x pixels so the backend never blends adjacent texels.
        int size = PORTRAIT_SIZE * 3;
        WritableImage enlarged = new WritableImage(size, size);
        var reader = portrait.getPixelReader();
        var writer = enlarged.getPixelWriter();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) writer.setArgb(x, y, reader.getArgb(x / 3, y / 3));
        }
        return enlarged;
    }

    private static boolean hasPortraitPixel(int[] pixels, int x, int y) {
        return x >= 0 && x < PORTRAIT_SIZE && y >= 0 && y < PORTRAIT_SIZE
                && (pixels[y * PORTRAIT_SIZE + x] >>> 24) > 20;
    }

    private static boolean inOct(int x, int y, int margin) {
        int lo = margin, hi = BADGE_CELLS - 1 - margin;
        if (x < lo || x > hi || y < lo || y > hi) return false;
        int cut = Math.max(1, 7 - margin);
        return Math.min(x - lo, hi - x) + Math.min(y - lo, hi - y) >= cut;
    }

    private static WritableImage bakeBadgeFrame(int mode) {
        // Four pixels of room on each side include the square mounts for the four rivets.
        WritableImage frame = new WritableImage(BADGE_SIZE + 8, BADGE_SIZE + 8);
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
            return (x + y) % 2 == 0 ? BADGE_GOLD : 0xff845a20;
        }
        boolean top = y < BADGE_CELLS / 2;
        boolean corner = Math.min(x, BADGE_CELLS - 1 - x) < 9
                && Math.min(y, BADGE_CELLS - 1 - y) < 9;
        if (mode == BADGE_CLEARED) return top ? 0xff90a4c4 : 0xff365280;
        if (mode == BADGE_ARMOR || corner) return top ? BADGE_GOLD_HI : BADGE_GOLD;
        return top ? 0xffbadaf8 : 0xff365280;
    }

    private static void bakeBadgeRivet(PixelWriter px, int left, int top, int mode) {
        int base = mode == BADGE_ARMOR ? BADGE_GOLD_HI : mode == BADGE_CLEARED ? 0xff4a628a : 0xff58e6ff;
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

    private void drawBadge(SlimeEncounter model, boolean superArmor) {
        g.drawImage(badgeWell, BADGE_X, BADGE_Y);
        g.save();
        g.beginPath();
        // The row spans form one stair-stepped octagon identical to the inner mask.
        for (int y = 4; y < BADGE_CELLS - 4; y++) {
            int left = 4;
            while (!inOct(left, y, 4)) left++;
            g.rect(BADGE_X + left * 2, BADGE_Y + y * 2, BADGE_SIZE - left * 4, 2);
        }
        g.clip();
        int living = 0, survivor = 0;
        for (int i = 0; i < portraits.length; i++) {
            if (!model.bodies.get(i).alive()) continue;
            living++;
            survivor = i;
        }
        if (model.formation == SlimeEncounter.Formation.GIANT && living == 1) {
            drawPortrait(survivor, model.bodies.get(survivor), BADGE_CENTER_X, BADGE_CENTER_Y + 3, 3);
        } else {
            for (int pass = 0; pass < 2; pass++) {
                for (int i : PORTRAIT_ORDER) {
                    var body = model.bodies.get(i);
                    if (body.alive() == (pass == 1)) {
                        drawPortrait(i, body, BADGE_CENTER_X + PORTRAIT_DX[i], BADGE_CENTER_Y + PORTRAIT_DY[i], 2);
                    }
                }
            }
        }
        g.restore();

        int mode = model.formation == SlimeEncounter.Formation.CLEARED ? BADGE_CLEARED
                : superArmor ? BADGE_ARMOR : BADGE_NORMAL;
        g.drawImage(badgeFrames[mode], BADGE_X - 4, BADGE_Y - 4);
    }

    private void drawPortrait(int index, SlimeEncounter.Body body, int centerX, int centerY, int scale) {
        int state = !body.alive() ? PORTRAIT_DEAD : body.enraged ? PORTRAIT_ENRAGED : PORTRAIT_ALIVE;
        double portraitCenter = 32.5 * scale;
        int size = PORTRAIT_SIZE * scale;
        if (scale == 3) {
            // The reference resolves the half-pixel giant origin toward the left and bottom.
            g.drawImage(giantPortraits[index][state],
                    Math.floor(centerX - portraitCenter), Math.ceil(centerY - portraitCenter));
        } else {
            g.drawImage(portraits[index][state], centerX - portraitCenter, centerY - portraitCenter, size, size);
        }
    }
}
