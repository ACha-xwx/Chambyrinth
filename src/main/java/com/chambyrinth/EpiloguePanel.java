package com.chambyrinth;

import com.chambyrinth.PauseButton.Decoration;
import com.chambyrinth.PauseButton.Tier;
import javafx.animation.AnimationTimer;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

/** V3 cellar epilogue with dancing wall torches, flatbread-wrapper letter folio & copper-key reveal ceremony. */
final class EpiloguePanel extends PauseSubmenu {
    private static final double ANIM_STEP_SECONDS = 0.06;
    private static final Color INK = Color.web("#050A14");
    private static final Color STRIP_INK = Color.web("#050A14", .92);
    private static final Color STRIP_FACE = Color.web("#141A22", .94);
    private static final Color KEY_HOLE = Color.web("#141A22");
    private static final Color BRASS = Color.web("#D6A03E");
    private static final Color GOLD_HI = Color.web("#FFE080");
    private static final Color TORCH_HALO = Color.web("#FFBC58");
    private static final Color FLAME_OUTER = Color.web("#E0542E", .90);
    private static final Color FLAME_MID = Color.web("#FFBE48");
    private static final Color FLAME_CORE = Color.web("#FFF8D4");
    private static final Color EMBER_GOLD = Color.web("#FFE896");
    private static final Color EMBER_ORANGE = Color.web("#FF9E44");
    private static final Color WHITE = Color.web("#FFFFFF");
    private static final int[][] TWINKLE_SPOTS = {
            {166, 152}, {190, 166}, {152, 178}, {200, 148}, {176, 186}, {144, 158}, {206, 176}
    };

    final PauseButton back;
    private final MillStory story;
    private final VisualOptions visuals;
    private final Font stripFont;
    private final Canvas sceneCanvas = new Canvas(352, 272);
    private final Image cellarArt;
    private final Image cellarKeyArt;
    private final Label sectionHeading;
    private PauseButton share;
    private final AnimationTimer animTimer;

    private long lastNanos = -1;
    private double clock;
    private double lastPaintedClock = -1;
    private double keyRevealAt = -10;

    EpiloguePanel(String font, MillStory story, Runnable close) {
        this(font, story, close, null);
    }

    EpiloguePanel(String font, MillStory story, Runnable close, VisualOptions visuals) {
        super(920, 492, 172, "第一章 · 初现转机", font);
        this.story = story;
        this.visuals = visuals;
        this.stripFont = Font.font(font, 14);
        setId("mill-epilogue");
        g.setImageSmoothing(false);

        cellarArt = new Image(getClass().getResource("/art/story/cellar.png").toExternalForm());
        cellarKeyArt = new Image(getClass().getResource("/art/story/cellar-key.png").toExternalForm());

        recess(42, 66, 360, 286);
        sceneCanvas.setMouseTransparent(true);
        place(sceneCanvas, 46, 73, 352, 272);

        WorkshopFramePainter.drawDiamond(g, 431, 75, GOLD_HI);
        rule(636, 74, 242);
        sectionHeading = label("", 14, "#FFE080");
        place(sectionHeading, 442, 66, 196, 20);

        PauseFramePainter.drawFolioPaper(g, 426, 94, 452, 258, BRASS, true);
        drawWaxSeal(844, 106);

        var letter = label("饼纸背面是阿禾的字：\n「爹，脏水从河底的铁门往外涌。我下去顶住插销，没想到门从里头锁死了。」\n\n走到石阶尽头，老麦掀开地窖的铁盖。一只白骨手伸出来，指了指他给阿禾留的饼。", 18, "#FFE6B2");
        letter.setAlignment(Pos.TOP_LEFT);
        letter.setWrapText(true);
        letter.setLineSpacing(6);
        place(letter, 446, 106, 390, 236);

        rule(42, 368, 836);
        PauseFramePainter.drawFolioPaper(g, 42, 384, 424, 76, Color.web("#58E6FF"), false);

        var detail = label("", 16, "#C4EEF8");
        detail.setWrapText(true);
        detail.setAlignment(Pos.CENTER_LEFT);
        detail.setLineSpacing(5);
        place(detail, 58, 389, 396, 66);

        back = new PauseButton("返回结算", font, Tier.STANDARD, 184, 46, Decoration.ESC, null, close);
        Runnable syncCopy = () -> {
            if (story.shared) {
                sectionHeading.setText("磨坊地窖  /  铜钥匙铭文");
                letter.setText("白骨手接过半张饼，缩回铁盖底下。再伸出来时，手心里多了把铜钥匙。\n\n钥匙柄上刻着两行字：\n「白骨地牢\n  送餐请走侧门」");
                detail.setText("老麦把剩下的半张饼包好，塞进你手里。\n「带上转机。见着阿禾，记得让她趁热吃。」");
            } else {
                sectionHeading.setText("磨坊地窖  /  饼纸背面");
                detail.setText("老麦瞅瞅那只手，又瞅瞅你。\n「你说，它认不认识去侧门的路？」");
            }
            renderAt(clock);
        };

        share = new PauseButton("分它半块", font, Tier.BRASS, 188, 46, Decoration.NONE, null, () -> {
            if (story.shared) return;
            story.shared = true;
            keyRevealAt = clock;
            GameSound.PICKUP.play();
            syncCopy.run();
            GameUi.reveal(letter);
            share.setDisable(true);
            share.setVisible(false);
            back.requestFocus();
        });
        share.setDisable(story.shared);
        share.setVisible(!story.shared);
        place(share, 484, 400, 188, 46);
        place(back, 694, 400, 184, 46);

        animTimer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (lastNanos < 0) {
                    lastNanos = now;
                    return;
                }
                double dt = Math.min((now - lastNanos) / 1e9, 0.05);
                lastNanos = now;
                clock += dt;
                if (clock - lastPaintedClock >= ANIM_STEP_SECONDS) {
                    renderAt(clock);
                }
            }
        };
        bindAnimation(this, animTimer, () -> true, () -> lastNanos = -1, null);

        syncCopy.run();
        focusArrows(true);
    }

    private void drawWaxSeal(int x, int y) {
        g.setFill(INK);
        g.fillRect(x, y + 2, 20, 16);
        g.fillRect(x + 2, y, 16, 20);
        g.setFill(Color.web("#9A2D28"));
        g.fillRect(x + 2, y + 2, 16, 16);
        g.setFill(Color.web("#D8523E"));
        g.fillRect(x + 4, y + 4, 12, 10);
        g.setFill(GOLD_HI);
        g.fillRect(x + 8, y + 6, 4, 6);
        g.fillRect(x + 6, y + 8, 8, 2);
    }

    /** Deterministic dancing 2px torch flames, rising warm embers & copper-key discovery burst ring. */
    void renderAt(double seconds) {
        double safe = sanitizeClock(seconds);
        clock = safe;
        lastPaintedClock = safe;
        var sg = sceneCanvas.getGraphicsContext2D();
        sg.setImageSmoothing(false);
        sg.clearRect(0, 0, 352, 272);
        sg.drawImage(story.shared ? cellarKeyArt : cellarArt, 0, 0, 352, 272);

        double light = visualFactor(visuals, VisualOptions.Channel.LIGHT);
        double particles = visualFactor(visuals, VisualOptions.Channel.PARTICLES);
        double flash = visualFactor(visuals, VisualOptions.Channel.FLASH);

        if (light > 0) {
            double flickerL = 0.72 + 0.28 * (0.65 * Math.sin(safe * 5.2) + 0.35 * Math.sin(safe * 11.4));
            double flickerR = 0.72 + 0.28 * (0.65 * Math.sin(safe * 5.8 + 1.4) + 0.35 * Math.sin(safe * 10.2));
            PauseFramePainter.drawPixelLanternHalo(sg, 34, 106, 54, flickerL * 1.25 * light, TORCH_HALO);
            PauseFramePainter.drawPixelLanternHalo(sg, 314, 106, 54, flickerR * 1.25 * light, TORCH_HALO);
        }
        drawTorchFlame(sg, 34, 106, safe, 0);
        drawTorchFlame(sg, 314, 106, safe, 2);

        if (particles > 0) {
            drawDustMote(sg, safe, 0.0, 28, 96, EMBER_GOLD, particles);
            drawDustMote(sg, safe, 0.42, 40, 100, EMBER_ORANGE, particles);
            drawDustMote(sg, safe, 0.67, 308, 96, EMBER_GOLD, particles);
            drawDustMote(sg, safe, 0.21, 320, 100, EMBER_ORANGE, particles);
        }

        if (story.shared) {
            double burst = (safe - keyRevealAt) / 0.90;
            if (flash > 0 && burst >= 0 && burst < 0.72) {
                drawKeyShockRing(sg, burst / 0.72, flash);
            }
            if (flash > 0) drawKeyTwinkles(sg, safe, burst);
            drawCopperKeyStrip(sg, safe, burst, flash);
        }

        PauseFramePainter.drawCornerBrackets(sg, 4, 4, 344, 264, BRASS);
    }

    private void drawTorchFlame(GraphicsContext sg, int cx, int baseY, double seconds, int phase) {
        int step = Math.floorMod((int) Math.floor(seconds * 8.0) + phase, 4);
        int lean = step == 1 ? -2 : step == 3 ? 2 : 0;
        int tall = step % 2 == 0 ? 12 : 10;
        sg.setFill(FLAME_OUTER);
        sg.fillRect(cx - 4, baseY - 6, 8, 6);
        sg.fillRect(cx - 2 + lean, baseY - tall, 4, tall - 4);
        sg.setFill(FLAME_MID);
        sg.fillRect(cx - 2, baseY - 6, 4, 6);
        sg.fillRect(cx - 2 + lean, baseY - tall + 2, 4, 4);
        sg.setFill(FLAME_CORE);
        sg.fillRect(cx - 1, baseY - 4, 2, 4);
    }

    private void drawKeyShockRing(GraphicsContext sg, double t, double flash) {
        int cx = 176, cy = 166;
        int r = 10 + 2 * (int) Math.round(t * 48 / 2.0);
        double alpha = Math.clamp((1.0 - t) * 0.92 * flash, 0.0, 1.0);
        Color outer = Color.web("#FFE080", alpha);
        Color inner = Color.web("#FFFFFF", alpha * 0.85);
        int cut = Math.max(4, (r / 3 / 2) * 2);
        for (int off = 0; off < cut; off += 2) {
            int in = cut - off;
            sg.setFill(outer);
            sg.fillRect(cx - r + in, cy - r + off, 4, 2);
            sg.fillRect(cx + r - in - 4, cy - r + off, 4, 2);
            sg.fillRect(cx - r + in, cy + r - off - 2, 4, 2);
            sg.fillRect(cx + r - in - 4, cy + r - off - 2, 4, 2);
        }
        sg.setFill(inner);
        sg.fillRect(cx - r + cut, cy - r, 2 * (r - cut), 2);
        sg.fillRect(cx - r + cut, cy + r - 2, 2 * (r - cut), 2);
        sg.fillRect(cx - r, cy - r + cut, 2, 2 * (r - cut));
        sg.fillRect(cx + r - 2, cy - r + cut, 2, 2 * (r - cut));
    }

    private void drawDustMote(GraphicsContext sg, double seconds, double phase, int baseX, int startY,
                              Color color, double particles) {
        double cycle = (seconds * 0.62 + phase) % 1.0;
        int mx = baseX + 2 * (int) Math.round(Math.sin(seconds * 2.8 + phase * 6.28) * 3.0);
        int my = startY - 2 * (int) Math.round(cycle * 46 / 2.0);
        double alpha = Math.sin(cycle * Math.PI) * particles;
        if (alpha < 0.16) return;
        sg.setFill(Color.color(color.getRed(), color.getGreen(), color.getBlue(), Math.min(1.0, alpha * 0.95)));
        sg.fillRect(mx, my, 2, 2);
    }

    private void drawKeyTwinkles(GraphicsContext sg, double seconds, double burst) {
        for (int i = 0; i < TWINKLE_SPOTS.length; i++) {
            double local;
            if (burst >= 0 && burst < 1.2) {
                local = (burst - i * 0.08) / 0.42;
            } else {
                local = ((seconds * 1.15 + i * 0.43) % 1.8) / 0.46;
            }
            if (local > 0 && local < 1) {
                PauseFramePainter.drawPixelTwinkle(sg, TWINKLE_SPOTS[i][0], TWINKLE_SPOTS[i][1], local,
                        WHITE, GOLD_HI);
            }
        }
    }

    private void drawCopperKeyStrip(GraphicsContext sg, double seconds, double burst, double flash) {
        int x = 12, y = 230, w = 328, h = 32;
        double wipe = burst >= 0 && burst < 0.35 ? Math.clamp(burst / 0.35, 0.0, 1.0) : 1.0;
        int clipW = Math.max(16, 2 * (int) Math.round(w * (1.0 - Math.pow(1.0 - wipe, 3)) / 2.0));
        sg.save();
        sg.beginPath();
        sg.rect(x, y, clipW, h);
        sg.clip();

        WorkshopFramePainter.fillOctagon(sg, x, y, x + w, y + h, 4, STRIP_INK);
        WorkshopFramePainter.fillOctagon(sg, x + 2, y + 2, x + w - 2, y + h - 2, 2, BRASS);
        sg.setFill(STRIP_FACE);
        sg.fillRect(x + 4, y + 4, w - 8, h - 8);

        double rimT = (burst >= 0 && burst < 1) ? burst : ((seconds % 1.9) / 0.55);
        if (flash > 0 && rimT > 0 && rimT < 1) {
            PauseFramePainter.drawRailGlint(sg, x + 6, y + 2, w - 12, rimT, WHITE, GOLD_HI);
            PauseFramePainter.drawRailGlint(sg, x + 6, y + h - 4, w - 12, 1.0 - rimT, GOLD_HI, BRASS);
        }

        int kx = x + 14, ky = y + 9;
        boolean keyGleam = flash > 0 && rimT > 0.12 && rimT < 0.52;
        sg.setFill(INK);
        sg.fillRect(kx - 2, ky - 2, 26, 16);
        sg.setFill(BRASS);
        sg.fillRect(kx, ky + 2, 8, 8);
        sg.fillRect(kx + 8, ky + 4, 14, 4);
        sg.fillRect(kx + 14, ky + 8, 2, 4);
        sg.fillRect(kx + 18, ky + 8, 2, 6);
        sg.setFill(keyGleam ? WHITE : GOLD_HI);
        sg.fillRect(kx + 2, ky + 2, 4, 2);
        sg.fillRect(kx + 8, ky + 4, 12, 2);
        sg.setFill(KEY_HOLE);
        sg.fillRect(kx + 2, ky + 4, 4, 4);

        sg.setFont(stripFont);
        sg.setTextAlign(TextAlignment.LEFT);
        sg.setTextBaseline(VPos.CENTER);
        sg.setFill(INK);
        sg.fillText("已获关键物 · 铜钥匙（侧门）", x + 49, y + 17);
        sg.setFill(GOLD_HI);
        sg.fillText("已获关键物 · 铜钥匙（侧门）", x + 48, y + 16);
        sg.restore();
    }

    /** Trigger a deterministic copper-key burst timestamp for preview GIFs / tests. */
    void triggerKeyBurstAt(double seconds) {
        keyRevealAt = sanitizeClock(seconds);
    }
}
