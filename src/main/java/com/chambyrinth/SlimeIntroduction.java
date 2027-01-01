package com.chambyrinth;

import javafx.animation.AnimationTimer;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

/** Forged V3 cinematic title-card sequence with bespoke 2px pixel-craft boss choreography. */
final class SlimeIntroduction {
    static final String NAME = "失形之心";
    static final String EPITHET = "孤灯下的三道影";

    static final int CARD_WIDTH = 740, CARD_HEIGHT = 212;
    private static final double ANIM_STEP_SECONDS = 1.0 / 30.0;
    private static final int MEDALLION_X = 40, MEDALLION_Y = 58, MEDALLION_SIZE = 112;
    private static final int DOSSIER_X = 172, DOSSIER_RIGHT = 702;

    private static final Color INK = Color.web("#050A14");
    private static final Color LINING = Color.web("#0B1622", .96);
    private static final Color INNER_RULE = Color.web("#263E52");
    private static final Color DARK_GOLD = Color.web("#845A20");
    private static final Color BRASS = Color.web("#D6A03E");
    private static final Color GOLD_HI = Color.web("#FFE080");
    private static final Color CRIMSON = Color.web("#E04E6C");
    private static final Color CRIMSON_HI = Color.web("#FF90A4");
    private static final Color CRIMSON_DARK = Color.web("#2B131D");
    private static final Color MILL_WELL = Color.web("#1D1220");
    private static final Color MILL_GEAR_OUT = Color.web("#5C2B3A");
    private static final Color MILL_GEAR_IN = Color.web("#9A4652");
    private static final Color MILL_STEAM_1 = Color.web("#FF889C");
    private static final Color MILL_STEAM_3 = Color.web("#9EE8FF");
    private static final Color MILL_CHIP_1 = Color.web("#23121C");
    private static final Color MILL_CHIP_2 = Color.web("#211D12");
    private static final Color SLIME_WELL = Color.web("#0E203A");
    private static final Color SLIME_CHIP_0 = Color.web("#0F2434");
    private static final Color SLIME_CHIP_1 = Color.web("#1D1430");
    private static final Color SLIME_CHIP_2 = Color.web("#281B11");
    private static final Color CYAN = Color.web("#58E6FF");
    private static final Color CYAN_HI = Color.web("#DAFDFF");
    private static final Color VIOLET = Color.web("#B06EF0");
    private static final Color VIOLET_HI = Color.web("#E3BEFF");
    private static final Color AMBER = Color.web("#F2A046");
    private static final Color AMBER_HI = Color.web("#FFD59B");
    private static final Color WHITE = Color.web("#FFFFFF");
    private static final Color WHITE_85 = Color.web("#FFFFFF", .85);

    private static final Color[] CONDUIT_PALETTE = {CYAN, VIOLET, AMBER};
    private static final Color[] CONDUIT_DARK = {CYAN.darker().darker(), VIOLET.darker().darker(), AMBER.darker().darker()};
    private static final int[] SLIME_ORDER = {0, 2, 1};
    private static final double[] SLIME_PHASE = {0.0, 0.35, 0.68};
    private static final int[][] MEDALLION_RIVETS = {
            {MEDALLION_X + MEDALLION_SIZE / 2 - 4, MEDALLION_Y - 4},
            {MEDALLION_X + MEDALLION_SIZE - 4, MEDALLION_Y + MEDALLION_SIZE / 2 - 4},
            {MEDALLION_X + MEDALLION_SIZE / 2 - 4, MEDALLION_Y + MEDALLION_SIZE - 4},
            {MEDALLION_X - 4, MEDALLION_Y + MEDALLION_SIZE / 2 - 4}
    };

    private final StackPane overlay = new StackPane();
    private final Canvas fxCanvas = new Canvas(CARD_WIDTH, CARD_HEIGHT);
    private final GraphicsContext g = fxCanvas.getGraphicsContext2D();
    private final String fontFamily;
    private final Font chipFont;
    private final int stage;
    private final boolean dealer;
    private final boolean mill;
    private final String dashKey;
    private final VisualOptions visuals;
    private final Image[] slimeIdle;
    private final SequentialTransition sequence;
    private final AnimationTimer clockTimer;
    private final Runnable finished;

    private boolean started;
    private boolean complete;
    private boolean paused;
    private long lastNanos = -1;
    private double elapsed;
    private double lastPaintedElapsed = -1;

    SlimeIntroduction(String fontFamily, boolean mill, Runnable finished) {
        this(fontFamily, mill ? 4 : 5, "空格", finished, null);
    }

    SlimeIntroduction(String fontFamily, boolean mill, String dashKey, Runnable finished) {
        this(fontFamily, mill ? 4 : 5, dashKey, finished, null);
    }

    SlimeIntroduction(String fontFamily, boolean mill, String dashKey, Runnable finished, VisualOptions visuals) {
        this(fontFamily, mill ? 4 : 5, dashKey, finished, visuals);
    }

    SlimeIntroduction(String fontFamily, int stage, String dashKey, Runnable finished, VisualOptions visuals) {
        this.fontFamily = fontFamily;
        this.chipFont = Font.font(fontFamily, 15);
        this.stage = stage;
        this.dealer = stage == 3;
        this.mill = stage == 4;
        this.dashKey = dashKey;
        this.visuals = visuals;
        this.finished = finished;
        this.slimeIdle = (dealer || mill) ? null : new Image[]{
                SlimeBattle.sheet(0, "Idle"),
                SlimeBattle.sheet(1, "Idle"),
                SlimeBattle.sheet(2, "Idle")
        };

        var card = new Pane();
        card.setPrefSize(CARD_WIDTH, CARD_HEIGHT);
        card.setMinSize(Pane.USE_PREF_SIZE, Pane.USE_PREF_SIZE);
        card.setMaxSize(Pane.USE_PREF_SIZE, Pane.USE_PREF_SIZE);

        var frameCanvas = new Canvas(CARD_WIDTH, CARD_HEIGHT);
        frameCanvas.setMouseTransparent(true);
        paintStaticFrame(frameCanvas.getGraphicsContext2D());

        fxCanvas.setMouseTransparent(true);
        g.setImageSmoothing(false);
        card.getChildren().addAll(frameCanvas, fxCanvas);

        overlay.setAlignment(Pos.BOTTOM_CENTER);
        overlay.setPadding(new Insets(0, 24, 34, 24));
        overlay.setStyle("-fx-background-color: rgba(5,10,20,.26);");
        overlay.setFocusTraversable(true);
        String introName = dealer ? DealerBattle.NAME : mill ? MillBattle.NAME : NAME;
        String introEpithet = dealer ? "九宫转机 · 机关佛炉" : mill ? "逆流的守闸人" : EPITHET;
        overlay.setAccessibleText(introName + " · " + introEpithet + " · 按 " + dashKey + " 跳过");
        overlay.getChildren().add(card);
        overlay.setOpacity(0);
        overlay.setMouseTransparent(false);

        var overlayFade = new FadeTransition(Duration.millis(360), overlay);
        overlayFade.setFromValue(0);
        overlayFade.setToValue(1);
        overlayFade.setInterpolator(Interpolator.EASE_OUT);

        var rise = new TranslateTransition(Duration.millis(420), card);
        rise.setFromY(14);
        rise.setToY(0);
        rise.setInterpolator(Interpolator.EASE_OUT);

        var appear = new ParallelTransition(overlayFade, rise);
        var hold = new FadeTransition(Duration.millis(2560), overlay);
        hold.setFromValue(1);
        hold.setToValue(1);
        var fade = new FadeTransition(Duration.millis(440), overlay);
        fade.setFromValue(1);
        fade.setToValue(0);
        fade.setInterpolator(Interpolator.EASE_IN);

        sequence = new SequentialTransition(appear, hold, fade);
        sequence.setOnFinished(event -> finish());

        clockTimer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (complete || paused || !started) return;
                if (lastNanos < 0) {
                    lastNanos = now;
                } else {
                    double dt = Math.min((now - lastNanos) / 1e9, 0.05);
                    lastNanos = now;
                    elapsed += dt;
                }
                if (elapsed - lastPaintedElapsed >= ANIM_STEP_SECONDS) {
                    renderAt(elapsed);
                }
            }
        };
        PauseSubmenu.bindAnimation(overlay, clockTimer, () -> started && !complete && !paused,
                () -> lastNanos = -1, null);
        overlay.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                clockTimer.stop();
                sequence.stop();
            }
        });

        renderAt(0);
    }

    private void paintStaticFrame(GraphicsContext bg) {
        bg.setImageSmoothing(false);
        bg.clearRect(0, 0, CARD_WIDTH, CARD_HEIGHT);
        int right = CARD_WIDTH - 2;
        int bottom = CARD_HEIGHT - 8;
        WorkshopFramePainter.fillOctagon(bg, 4, 22, right + 2, bottom + 4, 16, Color.web("#02050C", .62));
        WorkshopFramePainter.drawFrame(bg, right, bottom, false, INNER_RULE, LINING);

        Color aura = dealer ? Color.web("#D6A03E", .24) : mill ? Color.web("#C84458", .22) : Color.web("#2B8BB2", .24);
        var glow = new RadialGradient(0, 0, MEDALLION_X + MEDALLION_SIZE / 2.0, MEDALLION_Y + MEDALLION_SIZE / 2.0,
                160, false, CycleMethod.NO_CYCLE,
                new Stop(0, aura), new Stop(.65, Color.color(aura.getRed(), aura.getGreen(), aura.getBlue(), .07)),
                new Stop(1, Color.TRANSPARENT));
        WorkshopFramePainter.fillOctagon(bg, 14, 30, right - 12, bottom - 12, 6, glow);

        WorkshopFramePainter.drawOrnaments(bg, right, bottom);
        WorkshopFramePainter.drawTitlePlate(bg, CARD_WIDTH / 2, 148, false);

        String epithet = dealer ? "九宫转机 · 机关佛炉" : mill ? "逆流的守闸人" : EPITHET;
        bg.setFont(Font.font(fontFamily, 20));
        bg.setTextAlign(TextAlignment.CENTER);
        bg.setTextBaseline(VPos.CENTER);
        bg.setFill(INK);
        bg.fillText(epithet, CARD_WIDTH / 2.0 + 2, 28, 236);
        bg.setFill(GOLD_HI);
        bg.fillText(epithet, CARD_WIDTH / 2.0, 26, 236);

        drawMedallionFrame(bg, MEDALLION_X, MEDALLION_Y, MEDALLION_SIZE, dealer ? GOLD_HI : mill ? CRIMSON : CYAN);

        String bossName = dealer ? DealerBattle.NAME : mill ? MillBattle.NAME : NAME;
        bg.setFont(Font.font(fontFamily, 36));
        bg.setTextAlign(TextAlignment.LEFT);
        bg.setTextBaseline(VPos.TOP);
        bg.setFill(INK);
        bg.fillText(bossName, DOSSIER_X + 2, 54);
        bg.setFill(GOLD_HI);
        bg.fillText(bossName, DOSSIER_X, 52);

        String crest = dealer ? "首领 · 暴走改枪炉" : mill ? "首领 · 机关巨像" : "终幕首领 · 三位一体";
        PauseFramePainter.drawTagPill(bg, crest, fontFamily, DOSSIER_RIGHT, 62,
                dealer ? Color.web("#2B1F10") : mill ? Color.web("#2A121C") : Color.web("#102436"),
                dealer ? BRASS : mill ? CRIMSON : CYAN,
                dealer ? GOLD_HI : mill ? CRIMSON_HI : CYAN_HI);

        int cueW = PauseFramePainter.measureKeyCue(dashKey, "跳过", fontFamily);
        int cueX = Math.max(DOSSIER_X + 120, DOSSIER_RIGHT - cueW);
        int loreMaxW = Math.max(80, cueX - DOSSIER_X - 12);

        bg.setFont(Font.font(fontFamily, 13));
        bg.setTextAlign(TextAlignment.LEFT);
        bg.setTextBaseline(VPos.CENTER);
        String lore = dealer ? "抢拍靶盘 · 炸膛破防" : mill ? "水闸失控 · 断轴破防" : "三体共生 · 同源异相";
        bg.setFill(INK);
        bg.fillText(lore, DOSSIER_X + 1, 173, loreMaxW);
        bg.setFill(Color.web("#8CA8C2"));
        bg.fillText(lore, DOSSIER_X, 172, loreMaxW);

        PauseFramePainter.drawKeyCue(bg, dashKey, "跳过", fontFamily, cueX, 160);
    }

    /** Deterministic pixel animation frame at elapsed seconds (used live and by tests/previews). */
    void renderAt(double seconds) {
        double safe = PauseSubmenu.sanitizeClock(seconds);
        lastPaintedElapsed = safe;
        g.clearRect(0, 0, CARD_WIDTH, CARD_HEIGHT);
        drawBottomConduitChannel(safe);
        drawLivingMedallion(safe);
        drawBladeDivider(safe);
        drawTacticalChips(safe);
        drawTrimRimGlint(safe);
    }

    private void drawBottomConduitChannel(double seconds) {
        int left = 38, right = CARD_WIDTH - 40;
        int y = CARD_HEIGHT - 24;
        int w = right - left;
        g.save();
        g.setImageSmoothing(false);
        g.beginPath();
        g.rect(left, y, w, 6);
        g.clip();
        g.setFill(INK);
        g.fillRect(left, y, w, 6);

        if (dealer) {
            int shift = 2 * Math.floorMod((int) Math.floor(seconds * 28), 16);
            for (int sx = left - 32 + shift, k = 0; sx < right + 32; sx += 16, k++) {
                boolean gold = (k & 1) == 0;
                g.setFill(gold ? DARK_GOLD : Color.web("#17465A"));
                g.fillRect(sx, y + 2, 12, 2);
                g.setFill(gold ? GOLD_HI : CYAN);
                g.fillRect(sx + 2, y + 2, 8, 2);
                g.setFill(WHITE_85);
                g.fillRect(sx + 4, y + 2, 4, 2);
            }
        } else if (mill) {
            int shift = 2 * Math.floorMod((int) Math.floor(seconds * 26), 12);
            for (int sx = left - 24 + shift; sx < right + 24; sx += 24) {
                for (int row = 0; row < 6; row += 2) {
                    g.setFill(row == 0 ? CRIMSON_HI : CRIMSON);
                    g.fillRect(sx + row, y + row, 10, 2);
                    g.setFill(CRIMSON_DARK);
                    g.fillRect(sx + row + 10, y + row, 14, 2);
                }
            }
        } else {
            int seg = 22;
            int shift = 2 * Math.floorMod((int) Math.floor(seconds * 30), seg * 3 / 2);
            for (int sx = left - seg * 3 + shift, k = 0; sx < right + seg * 3; sx += seg, k++) {
                int idx = Math.floorMod(k, 3);
                g.setFill(CONDUIT_DARK[idx]);
                g.fillRect(sx, y + 2, seg - 2, 2);
                g.setFill(CONDUIT_PALETTE[idx]);
                g.fillRect(sx + 4, y + 2, seg - 10, 2);
                g.setFill(WHITE_85);
                g.fillRect(sx + 8, y + 2, 4, 2);
            }
        }
        g.restore();
    }

    private void drawTrimRimGlint(double seconds) {
        double flash = PauseSubmenu.visualFactor(visuals, VisualOptions.Channel.FLASH);
        if (flash <= 0) return;
        int right = CARD_WIDTH - 2;
        Color accent = mill ? CRIMSON_HI : CYAN_HI;

        double cycleT = (seconds % 1.45) / 0.85;
        if (cycleT > 0 && cycleT < 1) {
            drawBevelSpark(34, 20, 162, cycleT, WHITE, accent);
            drawBevelSpark(544, 20, right - 576, 1.0 - cycleT, WHITE, accent);
            drawBevelSpark(MEDALLION_X + 14, MEDALLION_Y, MEDALLION_SIZE - 28, cycleT, WHITE, GOLD_HI);
        }
        int active = Math.floorMod((int) Math.floor(seconds * 5.0), 4);
        int[] rivet = MEDALLION_RIVETS[active];
        g.setFill(WHITE);
        g.fillRect(rivet[0] + 2, rivet[1] + 2, 4, 4);
        WorkshopFramePainter.drawDiamond(g, rivet[0] + 4, rivet[1] + 4, accent);
    }

    private void drawBevelSpark(int x, int y, int width, double progress, Color core, Color accent) {
        PauseFramePainter.drawRailGlint(g, x, y, width, progress, core, accent);
        PauseFramePainter.drawRailGlint(g, x, y + 2, width, progress, accent, BRASS);
        int cx = x + 2 * (int) Math.round(progress * width / 2.0);
        if (cx >= x + 4 && cx <= x + width - 4) {
            WorkshopFramePainter.drawDiamond(g, cx, y + 1, core);
        }
    }

    private void drawMedallionFrame(GraphicsContext bg, int x, int y, int size, Color gemColor) {
        int r = x + size, b = y + size;
        WorkshopFramePainter.fillOctagon(bg, x - 2, y - 2, r + 2, b + 2, 16, INK);
        WorkshopFramePainter.fillOctagon(bg, x, y, r, b, 14, BRASS);
        WorkshopFramePainter.fillOctagon(bg, x + 2, y + 2, r - 2, b - 2, 12, Color.web("#365280"));
        WorkshopFramePainter.fillOctagon(bg, x + 4, y + 4, r - 4, b - 4, 10, INK);
        WorkshopFramePainter.fillOctagon(bg, x + 6, y + 6, r - 6, b - 6, 8, Color.web("#0A1526"));
        bg.setFill(GOLD_HI);
        bg.fillRect(x + 14, y, size - 28, 2);

        for (int[] rivet : MEDALLION_RIVETS) {
            drawRivet(bg, rivet[0], rivet[1], gemColor);
        }
    }

    private void drawRivet(GraphicsContext bg, int x, int y, Color core) {
        bg.setFill(INK);
        bg.fillRect(x, y, 8, 8);
        bg.setFill(core);
        bg.fillRect(x + 2, y + 2, 4, 4);
        bg.setFill(Color.web("#F4FCFF"));
        bg.fillRect(x + 2, y + 2, 2, 2);
    }

    private void drawLivingMedallion(double seconds) {
        int x = MEDALLION_X + 6, y = MEDALLION_Y + 6, size = MEDALLION_SIZE - 12;
        int cx = x + size / 2, cy = y + size / 2;
        double particles = PauseSubmenu.visualFactor(visuals, VisualOptions.Channel.PARTICLES);
        g.save();
        g.beginPath();
        for (int offset = 0; offset < 8; offset += 2) {
            int inset = 8 - offset;
            g.rect(x + inset, y + offset, size - 2 * inset, 2);
            g.rect(x + inset, y + size - offset - 2, size - 2 * inset, 2);
        }
        g.rect(x, y + 8, size, size - 16);
        g.clip();

        g.setFill(dealer ? Color.web("#221712") : mill ? MILL_WELL : SLIME_WELL);
        g.fillRect(x, y, size, size);

        if (dealer) {
            double bgAngle = seconds * 2.1;
            for (int i = 0; i < 8; i++) {
                double a = bgAngle + i * (Math.PI / 4.0);
                int gx = cx + 2 * (int) Math.round(Math.cos(a) * 40 / 2.0);
                int gy = cy + 2 * (int) Math.round(Math.sin(a) * 40 / 2.0);
                boolean lit = (i % 2 == 0);
                g.setFill(lit ? BRASS : Color.web("#3D2B18"));
                g.fillRect(gx - 4, gy - 4, 8, 8);
                g.setFill(lit ? GOLD_HI : CYAN);
                g.fillRect(gx - 2, gy - 2, 4, 4);
            }
            if (particles > 0) {
                drawSteamPuff(x + 16, y + size - 12, seconds, 0.1, GOLD_HI, particles);
                drawSteamPuff(x + size - 22, y + size - 16, seconds, 0.6, CYAN_HI, particles);
            }
            g.save();
            g.translate(x, y + 2);
            double scale = size / 120.0;
            g.scale(scale, scale);
            DealerBattle.drawPortrait(g, seconds, false);
            g.restore();
        } else if (mill) {
            double bgAngle = seconds * 2.3;
            for (int i = 0; i < 8; i++) {
                double a = bgAngle + i * (Math.PI / 4.0);
                int gx = cx + 2 * (int) Math.round(Math.cos(a) * 39 / 2.0);
                int gy = cy + 2 * (int) Math.round(Math.sin(a) * 39 / 2.0);
                boolean beacon = (i % 4 == 0);
                g.setFill(beacon ? CRIMSON : MILL_GEAR_OUT);
                g.fillRect(gx - 4, gy - 4, 8, 8);
                g.setFill(beacon ? GOLD_HI : MILL_GEAR_IN);
                g.fillRect(gx - 2, gy - 2, 4, 4);
            }
            if (particles > 0) {
                drawSteamPuff(x + 14, y + size - 14, seconds, 0.0, MILL_STEAM_1, particles);
                drawSteamPuff(x + size - 24, y + size - 18, seconds, 0.5, GOLD_HI, particles);
                drawSteamPuff(x + 28, y + size - 10, seconds, 0.25, MILL_STEAM_3, particles);
            }

            g.save();
            g.translate(x + 2, y + 4);
            double scale = (size - 4) / 120.0;
            g.scale(scale, scale);
            MillBattle.drawModel(g, -seconds * 2.35, false, false);
            g.restore();
        } else {
            if (particles > 0) {
                for (int i = 0; i < 6; i++) {
                    double a = seconds * 2.2 + i * (Math.PI / 3.0);
                    int ox = cx + 2 * (int) Math.round(Math.cos(a) * 40 / 2.0);
                    int oy = cy + 2 * (int) Math.round(Math.sin(a) * 36 / 2.0);
                    WorkshopFramePainter.drawDiamond(g, ox, oy, CONDUIT_PALETTE[i % 3]);
                    g.setFill(WHITE);
                    g.fillRect(ox - 1, oy - 1, 2, 2);
                }
            }
            for (int i : SLIME_ORDER) {
                Image sheet = slimeIdle[i];
                int cols = Math.max(1, (int) (sheet.getWidth() / 64));
                int col = Math.floorMod((int) (seconds * 7.5 + SLIME_PHASE[i] * cols), cols);
                int bob = 2 * (int) Math.round(Math.sin(seconds * 5.4 + SLIME_PHASE[i] * 6.28));
                int dx = x + (i == 0 ? -4 : i == 2 ? 48 : 22);
                int dy = y + (i == 1 ? 36 : 6) + bob;
                g.drawImage(sheet, col * 64 + 14, 8, 36, 40, dx, dy, 56, 62);
            }
        }
        g.restore();
    }

    private void drawSteamPuff(int baseX, int baseY, double seconds, double phase, Color tint, double particles) {
        double cycle = (seconds * 0.85 + phase) % 1.0;
        int px = baseX + 2 * (int) Math.round(Math.sin(cycle * 5.0 + phase * 6.28) * 3.0);
        int py = baseY - 2 * (int) Math.round(cycle * 68 / 2.0);
        double alpha = Math.sin(cycle * Math.PI) * 0.78 * particles;
        if (alpha <= 0.08) return;
        g.setFill(Color.color(tint.getRed(), tint.getGreen(), tint.getBlue(), alpha));
        int w = cycle < 0.5 ? 8 : 6;
        g.fillRect(px, py, w, 4);
        g.fillRect(px + 2, py - 2, w - 4, 8);
    }

    private void drawBladeDivider(double seconds) {
        double flash = PauseSubmenu.visualFactor(visuals, VisualOptions.Channel.FLASH);
        double unfold = Math.min(1.0, Math.max(0.0, seconds / 0.52));
        double eased = 1.0 - Math.pow(1.0 - unfold, 3);
        int maxLen = DOSSIER_RIGHT - DOSSIER_X;
        int len = Math.max(20, 2 * (int) Math.round(maxLen * eased / 2.0));
        int y = 98;

        g.setFill(INK);
        g.fillRect(DOSSIER_X - 2, y - 2, len + 6, 8);
        g.setFill(mill ? CRIMSON : CYAN);
        g.fillRect(DOSSIER_X, y + 2, Math.min(len, 80), 2);
        if (len > 80) {
            g.setFill(DARK_GOLD);
            g.fillRect(DOSSIER_X + 80, y + 2, len - 80, 2);
        }
        g.setFill(BRASS);
        g.fillRect(DOSSIER_X, y, len, 2);
        g.setFill(GOLD_HI);
        g.fillRect(DOSSIER_X + Math.max(0, len - 36), y, Math.min(36, len), 2);

        int tipX = DOSSIER_X + len - 2;
        if (unfold < 1.0) {
            if (flash > 0) {
                g.setFill(WHITE);
                g.fillRect(Math.max(DOSSIER_X, tipX - 16), y, 16, 4);
                WorkshopFramePainter.drawDiamond(g, tipX, y + 1, WHITE);
            }
        } else {
            WorkshopFramePainter.drawDiamond(g, tipX, y + 1, mill ? CRIMSON_HI : CYAN_HI);
            if (flash > 0) {
                double wave = ((seconds - 0.52) % 1.35) / 0.55;
                if (wave > 0 && wave < 1) {
                    PauseFramePainter.drawRailGlint(g, DOSSIER_X, y, maxLen, wave,
                            WHITE, mill ? CRIMSON_HI : CYAN_HI);
                }
            }
        }

        if (flash > 0) {
            double lockSpark = (seconds - 0.48) / 0.34;
            if (lockSpark > 0 && lockSpark < 1) {
                PauseFramePainter.drawPixelTwinkle(g, DOSSIER_X + maxLen - 2, y + 1, lockSpark,
                        WHITE, mill ? CRIMSON_HI : CYAN_HI);
            }
        }
    }

    private void drawTacticalChips(double seconds) {
        int y = 113, h = 36;
        double flash = PauseSubmenu.visualFactor(visuals, VisualOptions.Channel.FLASH);
        double pulse = (0.5 + 0.5 * Math.sin(seconds * 7.5)) * flash;
        if (dealer) {
            drawMillChip(chipReveal(seconds, 0.16), DOSSIER_X, y, 250, h, "射击亮盘 · 锁图标拆连",
                    Color.web("#122430"), CYAN, CYAN_HI, false, pulse, seconds, flash);
            drawMillChip(chipReveal(seconds, 0.34), DOSSIER_X + 262, y, 268, h, "双故障炸膛 · 2× 易伤",
                    MILL_CHIP_2, BRASS, GOLD_HI, true, pulse, seconds, flash);
        } else if (mill) {
            drawMillChip(chipReveal(seconds, 0.16), DOSSIER_X, y, 222, h, "避开脚下红圈",
                    MILL_CHIP_1, CRIMSON, CRIMSON_HI, true, pulse, seconds, flash);
            drawMillChip(chipReveal(seconds, 0.34), DOSSIER_X + 234, y, 296, h, "射击亮轴 · 打断重碾",
                    MILL_CHIP_2, BRASS, GOLD_HI, false, pulse, seconds, flash);
        } else {
            int chipW = 168, gap = 13;
            drawSlimeGemChip(chipReveal(seconds, 0.16), DOSSIER_X, y, chipW, h, "青翡翠 · 冰系",
                    SLIME_CHIP_0, CYAN, CYAN_HI, 0, seconds, flash);
            drawSlimeGemChip(chipReveal(seconds, 0.32), DOSSIER_X + chipW + gap, y, chipW, h, "紫晶 · 毒系",
                    SLIME_CHIP_1, VIOLET, VIOLET_HI, 1, seconds, flash);
            drawSlimeGemChip(chipReveal(seconds, 0.48), DOSSIER_X + 2 * (chipW + gap), y, chipW, h, "琥珀 · 火系",
                    SLIME_CHIP_2, AMBER, AMBER_HI, 2, seconds, flash);
        }
    }

    private static double chipReveal(double seconds, double start) {
        return Math.clamp((seconds - start) / 0.18, 0.0, 1.0);
    }

    private void drawMillChip(double alpha, int x, int y, int w, int h, String label,
                              Color face, Color rim, Color textColor, boolean hazardRing,
                              double pulse, double seconds, double flash) {
        if (alpha <= 0.01) return;
        g.save();
        g.setGlobalAlpha(alpha);
        Color activeRim = rim.interpolate(textColor, 0.25 + 0.45 * pulse);
        WorkshopFramePainter.fillOctagon(g, x, y, x + w, y + h, 6, INK);
        WorkshopFramePainter.fillOctagon(g, x + 2, y + 2, x + w - 2, y + h - 2, 4, activeRim);
        WorkshopFramePainter.fillOctagon(g, x + 4, y + 4, x + w - 4, y + h - 4, 2, face);

        int ix = x + 12, iy = y + 10;
        if (hazardRing) {
            boolean expanded = flash > 0 && Math.floorMod((int) Math.floor(seconds * 5.0), 2) == 0;
            g.setFill(expanded ? CRIMSON_HI : CRIMSON);
            g.fillRect(ix + 4, iy, 8, 2);
            g.fillRect(ix + 4, iy + 14, 8, 2);
            g.fillRect(ix, iy + 4, 2, 8);
            g.fillRect(ix + 14, iy + 4, 2, 8);
            g.fillRect(ix + 2, iy + 2, 2, 2);
            g.fillRect(ix + 12, iy + 2, 2, 2);
            g.fillRect(ix + 2, iy + 12, 2, 2);
            g.fillRect(ix + 12, iy + 12, 2, 2);
            g.setFill(expanded ? WHITE : CRIMSON_HI);
            g.fillRect(ix + 6, iy + 6, 4, 4);
        } else {
            boolean diag = Math.floorMod((int) Math.floor(seconds * 6.0), 2) == 1;
            Color glow = BRASS.interpolate(WHITE, 0.30 + 0.65 * pulse);
            g.setFill(INK);
            g.fillRect(ix + 2, iy + 2, 12, 12);
            g.setFill(GOLD_HI);
            if (!diag) {
                g.fillRect(ix + 6, iy, 4, 16);
                g.fillRect(ix, iy + 6, 16, 4);
            } else {
                g.fillRect(ix + 2, iy + 2, 4, 4);
                g.fillRect(ix + 10, iy + 2, 4, 4);
                g.fillRect(ix + 2, iy + 10, 4, 4);
                g.fillRect(ix + 10, iy + 10, 4, 4);
            }
            g.setFill(glow);
            g.fillRect(ix + 4, iy + 4, 8, 8);
            g.setFill(WHITE);
            g.fillRect(ix + 6, iy + 6, 4, 4);
        }

        g.setFont(chipFont);
        g.setTextAlign(TextAlignment.LEFT);
        g.setTextBaseline(VPos.CENTER);
        g.setFill(INK);
        g.fillText(label, x + 39, y + h / 2.0 + 1);
        g.setFill(textColor);
        g.fillText(label, x + 38, y + h / 2.0);
        g.restore();
    }

    private void drawSlimeGemChip(double alpha, int x, int y, int w, int h, String label,
                                  Color face, Color rim, Color textColor, int gemIndex, double seconds, double flash) {
        if (alpha <= 0.01) return;
        g.save();
        g.setGlobalAlpha(alpha);
        double local = ((seconds % 1.5) - (gemIndex * 0.38)) / 0.44;
        boolean lit = flash > 0 && local > 0 && local < 1;
        Color activeRim = lit ? rim.interpolate(WHITE, Math.sin(local * Math.PI) * 0.65 * flash) : rim;
        WorkshopFramePainter.fillOctagon(g, x, y, x + w, y + h, 6, INK);
        WorkshopFramePainter.fillOctagon(g, x + 2, y + 2, x + w - 2, y + h - 2, 4, activeRim);
        WorkshopFramePainter.fillOctagon(g, x + 4, y + 4, x + w - 4, y + h - 4, 2, face);

        int cx = x + 18, cy = y + h / 2;
        g.setFill(INK);
        g.fillRect(cx - 6, cy - 4, 12, 8);
        g.fillRect(cx - 4, cy - 6, 8, 12);
        g.setFill(CONDUIT_DARK[gemIndex]);
        g.fillRect(cx - 4, cy - 2, 8, 6);
        g.fillRect(cx - 2, cy + 2, 4, 2);
        g.setFill(lit ? WHITE : textColor);
        g.fillRect(cx - 4, cy - 2, 8, 2);
        g.fillRect(cx - 2, cy - 4, 4, 4);
        g.setFill(WHITE);
        g.fillRect(cx - 2, cy - 4, 2, 2);

        g.setFont(chipFont);
        g.setTextAlign(TextAlignment.LEFT);
        g.setTextBaseline(VPos.CENTER);
        g.setFill(INK);
        g.fillText(label, x + 35, y + h / 2.0 + 1);
        g.setFill(textColor);
        g.fillText(label, x + 34, y + h / 2.0);

        if (lit) {
            PauseFramePainter.drawRailGlint(g, x + 6, y + 2, w - 12, local, WHITE, textColor);
            PauseFramePainter.drawPixelTwinkle(g, cx - 1, cy - 5, local, WHITE, textColor);
        }
        g.restore();
    }

    StackPane view() { return overlay; }

    void play() {
        if (complete) return;
        started = true;
        elapsed = 0;
        lastPaintedElapsed = -1;
        lastNanos = -1;
        paused = false;
        overlay.setOpacity(0);
        overlay.requestFocus();
        renderAt(0);
        var scene = overlay.getScene();
        var window = scene == null ? null : scene.getWindow();
        if (window != null && window.isShowing()) clockTimer.start();
        sequence.playFromStart();
    }

    void setPaused(boolean paused) {
        if (complete || !started || this.paused == paused) return;
        this.paused = paused;
        lastNanos = -1;
        if (paused) {
            sequence.pause();
            clockTimer.stop();
        } else {
            overlay.requestFocus();
            var scene = overlay.getScene();
            var window = scene == null ? null : scene.getWindow();
            if (window != null && window.isShowing()) clockTimer.start();
            sequence.play();
        }
    }

    void finish() {
        if (complete) return;
        cancel();
        finished.run();
    }

    void cancel() {
        complete = true;
        clockTimer.stop();
        sequence.stop();
        overlay.setVisible(false);
        overlay.setMouseTransparent(true);
    }
}
