package cover;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Objects;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

/**
 * Kinetic Unity-style startup splash + mechanical brass slot-machine ensemble credits synchronized
 * to CH4M.bered.mp3, culminating in a pixel-locked match-cut reveal into {@link TitleCover} at 19.20s.
 */
public final class OpeningIntro extends Pane {
    public static final int WIDTH = 1280;
    public static final int HEIGHT = 720;
    /** Exact main-verse drop timestamp in CH4M.bered.mp3 (19:20 S:CS). */
    public static final double VERSE_DROP_SECONDS = 19.20;

    static final double SPLASH_START = 0.00;
    static final double SPLASH_END = 5.20;
    static final double CREDITS_START = 5.20;
    static final double CREDITS_END = 15.60;
    static final double BUILDUP_START = 15.60;

    // Act 2 mechanical choreography timestamps (within 5.20s .. 15.60s)
    private static final double LEVER_PULL_START = 5.80;
    private static final double LEVER_PULL_BOTTOM = 6.22;
    private static final double LEVER_RETURN_END = 6.68;
    private static final double SPIN_START = 6.18;
    private static final double FIRST_ROW_LOCK = 7.35;
    private static final double ROW_LOCK_STEP = 0.48;
    private static final double ALL_LOCKED_TIME = FIRST_ROW_LOCK + ROW_LOCK_STEP * 4; // 9.27s

    private static final int BAR_HEIGHT = 44;
    private static final double DROP_VEIL_SECONDS = 0.55;
    private static final double SKIP_VEIL_SECONDS = 0.24;
    private static final double SKIP_HINT_DELAY = 1.40;

    public enum Emblem { LEAD_MUSIC, LEVEL, UI, WEAPON, BOSS }

    public record CreditEntry(String role, String member, Emblem emblem) {}

    public static final List<CreditEntry> CREDITS = List.of(
            new CreditEntry("组长 / 音乐", "郑又祥", Emblem.LEAD_MUSIC),
            new CreditEntry("关卡设计", "李佳乐", Emblem.LEVEL),
            new CreditEntry("UI 设计", "杨鹏辉", Emblem.UI),
            new CreditEntry("枪械与配件", "张云锦", Emblem.WEAPON),
            new CreditEntry("怪物设计", "王睿轩", Emblem.BOSS)
    );

    private static final String[] REEL_ROLE_POOL = {
            "组长 / 音乐", "关卡设计", "UI 设计", "枪械与配件", "怪物设计",
            "音效编排", "地图生成", "像素动效", "转机工坊", "首领演出"
    };
    private static final String[] REEL_NAME_POOL = {
            "郑又祥", "李佳乐", "杨鹏辉", "张云锦", "王睿轩",
            "转 机", "弹 巢", "工 坊", "磨 偶", "史莱姆"
    };

    private static final Color INK = Color.web("#040814");
    private static final Color DRUM_DARK = Color.web("#071124");
    private static final Color DRUM_MID = Color.web("#0d1e3b");
    private static final Color GOLD_BRIGHT = Color.web("#fff6d6");
    private static final Color GOLD = Color.web("#ffdc80");
    private static final Color GOLD_MID = Color.web("#d99b38");
    private static final Color GOLD_SHADOW = Color.web("#7a531e");
    private static final Color GOLD_DARK = Color.web("#3f270b");
    private static final Color CRIMSON_HI = Color.web("#ff8470");
    private static final Color CRIMSON = Color.web("#d94436");
    private static final Color CRIMSON_DARK = Color.web("#6e1a18");
    private static final Color ICE_BRIGHT = Color.web("#e4fcff");
    private static final Color ICE = Color.web("#90e5ff");
    private static final Color ICE_DEEP = Color.web("#357da8");

    private static final Font BASE_FONT = loadPixelFont();
    private static final Font FONT_SECTION = Font.font(BASE_FONT.getFamily(), 24);
    private static final Font FONT_MEMBER = Font.font(BASE_FONT.getFamily(), 24);
    private static final Font FONT_ROLE = Font.font(BASE_FONT.getFamily(), 20);
    private static final Font FONT_HINT = Font.font(BASE_FONT.getFamily(), 12);

    private static final Image LOGO = loadArt("title_logo_fine_3x.png");
    private static final Image TEAM_LOGO = loadArt("team_logo_3x.png");
    private static final Image TEXTURED_BACKDROP = bakePixelBackdrop();

    private static final int MOTE_COUNT = 46;
    private static final double[] MOTE_X = new double[MOTE_COUNT];
    private static final double[] MOTE_Y = new double[MOTE_COUNT];
    private static final double[] MOTE_SPEED = new double[MOTE_COUNT];
    private static final double[] MOTE_PHASE = new double[MOTE_COUNT];
    private static final boolean[] MOTE_GOLD = new boolean[MOTE_COUNT];
    private static final boolean[] MOTE_STAR = new boolean[MOTE_COUNT];

    static {
        long seed = 0x51C3_2027L;
        for (int i = 0; i < MOTE_COUNT; i++) {
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            MOTE_X[i] = ((seed >>> 33) % 1220) + 30;
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            MOTE_Y[i] = ((seed >>> 33) % (HEIGHT - BAR_HEIGHT * 2 - 20)) + BAR_HEIGHT + 10;
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            MOTE_SPEED[i] = 8 + ((seed >>> 33) % 16);
            MOTE_PHASE[i] = ((seed >>> 16) % 628) / 100.0;
            MOTE_GOLD[i] = (i % 3 != 0);
            MOTE_STAR[i] = (i % 5 == 0);
        }
    }

    /**
     * Pure timeline synchronizer that locks animation time to live MediaPlayer playback
     * while staying 60 FPS smooth and falling back gracefully when audio is unavailable.
     */
    public static final class Clock {
        static final double MAX_AUDIO_BUFFER_WAIT = 1.00;
        static final double MAX_AUDIO_STALL = 0.75;
        static final double MAX_INTERPOLATION_LEAD = 0.06;

        private final double targetSeconds;
        private double visualSeconds;
        private double waitSeconds;
        private double lastAudioSample = -1;
        private double stallSeconds;
        private boolean audioObserved;
        private boolean reachedDrop;

        public Clock(double targetSeconds) {
            this.targetSeconds = Math.max(0.1, targetSeconds);
        }

        public boolean advance(double frameDt, double audioSeconds, boolean audioAvailable) {
            if (reachedDrop) return true;
            double dt = (Double.isFinite(frameDt) && frameDt > 0) ? Math.min(frameDt, 0.05) : 0;

            if (Double.isFinite(audioSeconds) && audioSeconds >= 0) {
                if (audioSeconds >= targetSeconds) {
                    visualSeconds = targetSeconds;
                    reachedDrop = true;
                    return true;
                }
                if (!audioObserved || audioSeconds > lastAudioSample + 1e-4) {
                    boolean firstSample = !audioObserved;
                    audioObserved = true;
                    lastAudioSample = audioSeconds;
                    stallSeconds = 0;
                    if (firstSample) {
                        visualSeconds = Math.max(visualSeconds, audioSeconds);
                    } else {
                        double upper = Math.min(audioSeconds + MAX_INTERPOLATION_LEAD, targetSeconds - 0.001);
                        visualSeconds = Math.clamp(Math.max(visualSeconds + dt, audioSeconds), audioSeconds, Math.max(audioSeconds, upper));
                    }
                    return false;
                }
                stallSeconds += dt;
                if (stallSeconds < MAX_AUDIO_STALL) {
                    double upper = Math.min(audioSeconds + MAX_INTERPOLATION_LEAD, targetSeconds - 0.001);
                    visualSeconds = Math.min(visualSeconds + dt, Math.max(visualSeconds, upper));
                    return false;
                }
                visualSeconds += dt;
            } else if (audioSeconds == Double.POSITIVE_INFINITY) {
                visualSeconds = targetSeconds;
                reachedDrop = true;
                return true;
            } else {
                if (audioAvailable && !audioObserved && waitSeconds < MAX_AUDIO_BUFFER_WAIT) {
                    waitSeconds += dt;
                    return false;
                }
                visualSeconds += dt;
            }

            if (visualSeconds >= targetSeconds) {
                visualSeconds = targetSeconds;
                reachedDrop = true;
                return true;
            }
            return false;
        }

        public double seconds() {
            return visualSeconds;
        }

        public boolean reachedDrop() {
            return reachedDrop;
        }
    }

    private final Clock clock;
    private final Canvas canvas = new Canvas(WIDTH, HEIGHT);
    private final ImageView teamLogoView = new ImageView(TEAM_LOGO);
    private final ImageView logoView = new ImageView(LOGO);
    private final ImageView subtitleView = TitleSubtitleBadge.create(BASE_FONT);

    private boolean revealing;
    private boolean skippedReveal;
    private double revealElapsed;
    private boolean veilFinished;
    private double ambientTime;

    public OpeningIntro() {
        this(VERSE_DROP_SECONDS);
    }

    public OpeningIntro(double targetDropSeconds) {
        this.clock = new Clock(targetDropSeconds);
        setId("opening-intro");
        setPrefSize(WIDTH, HEIGHT);
        setMinSize(WIDTH, HEIGHT);
        setMaxSize(WIDTH, HEIGHT);
        setClip(new Rectangle(WIDTH, HEIGHT));

        canvas.setManaged(false);
        canvas.setMouseTransparent(true);
        canvas.getGraphicsContext2D().setImageSmoothing(false);

        // Team studio logo ("老虎机给我一键 JACKPOT!"), pixel-exact 1:1 at 756x378
        teamLogoView.setManaged(false);
        teamLogoView.setMouseTransparent(true);
        teamLogoView.setSmooth(false);
        teamLogoView.setFitWidth(756);
        teamLogoView.setFitHeight(378);
        teamLogoView.setX((WIDTH - 756) / 2.0);
        teamLogoView.setY(162);
        teamLogoView.setOpacity(0);
        teamLogoView.setVisible(false);

        // Pixel-locked to TitleCover's exact logo bounds ((WIDTH - 465)/2, 34, 465, 322).
        logoView.setManaged(false);
        logoView.setMouseTransparent(true);
        logoView.setSmooth(false);
        logoView.setFitWidth(465);
        logoView.setFitHeight(322);
        logoView.setX((WIDTH - 465) / 2.0);
        logoView.setY(34);
        logoView.setOpacity(0);
        logoView.setVisible(false);

        subtitleView.setOpacity(0);
        subtitleView.setVisible(false);

        getChildren().addAll(canvas, teamLogoView, logoView, subtitleView);
        renderAt(0, 0);
    }

    /**
     * Advances the intro timeline. Returns {@code true} on the exact frame the main-verse drop
     * is reached (while not yet revealing).
     */
    public boolean advance(double frameDt, double audioSeconds, boolean audioAvailable, double prewarmProgress) {
        double dt = (Double.isFinite(frameDt) && frameDt > 0) ? Math.min(frameDt, 0.05) : 0;
        ambientTime += dt;
        if (revealing) {
            revealElapsed += dt;
            double duration = skippedReveal ? SKIP_VEIL_SECONDS : DROP_VEIL_SECONDS;
            double p = Math.clamp(revealElapsed / duration, 0, 1);
            renderRevealVeil(p, skippedReveal);
            if (p >= 1) veilFinished = true;
            return false;
        }
        boolean dropped = clock.advance(dt, audioSeconds, audioAvailable);
        renderAt(clock.seconds(), prewarmProgress);
        return dropped;
    }

    /** Transitions the intro overlay into a non-blocking reveal veil over the now-visible TitleCover. */
    public void beginReveal(boolean skipped) {
        if (revealing) return;
        revealing = true;
        skippedReveal = skipped;
        revealElapsed = 0;
        veilFinished = false;
        setMouseTransparent(true);
        teamLogoView.setVisible(false);
        teamLogoView.setOpacity(0);
        logoView.setVisible(false);
        logoView.setOpacity(0);
        logoView.setTranslateY(0);
        logoView.setScaleX(1);
        logoView.setScaleY(1);
        subtitleView.setVisible(false);
        subtitleView.setOpacity(0);
        subtitleView.setTranslateY(0);
        renderRevealVeil(0, skipped);
    }

    public boolean isRevealing() {
        return revealing;
    }

    public boolean isVeilFinished() {
        return veilFinished;
    }

    public double timelineSeconds() {
        return clock.seconds();
    }

    /** Renders a specific timestamp directly (used for deterministic testing and visual verification). */
    public void renderAt(double t, double prewarmProgress) {
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.clearRect(0, 0, WIDTH, HEIGHT);

        // Pre-baked pixel-dithered midnight backdrop with woven grain & deep vignette
        g.drawImage(TEXTURED_BACKDROP, 0, 0, WIDTH, HEIGHT);

        // Atmospheric stage light
        double auraStrength = t >= BUILDUP_START
                ? 0.17 + 0.24 * smoothstep(BUILDUP_START, VERSE_DROP_SECONDS, t)
                : 0.13;
        double auraY = t >= BUILDUP_START ? 0.34 : 0.48;
        g.setFill(new RadialGradient(0, 0, 0.5, auraY, 0.55, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.rgb(42, 86, 146, auraStrength)),
                new Stop(0.55, Color.rgb(15, 34, 68, auraStrength * 0.45)),
                new Stop(1, Color.TRANSPARENT)));
        g.fillRect(0, 0, WIDTH, HEIGHT);

        // Rising pixel dust & 4-point twinkling star glints
        double moteTime = Math.max(t, ambientTime);
        double boost = t >= BUILDUP_START ? 1.0 + 2.0 * smoothstep(BUILDUP_START, VERSE_DROP_SECONDS, t) : 1.0;
        drawMotes(g, moteTime, boost);

        // Act 1: Team Logo ("老虎机给我一键 JACKPOT!") Kinetic Splash (0.00s .. 5.20s)
        double splashAlpha = envelope(t, 0.22, 0.78, 4.35, SPLASH_END);
        if (splashAlpha > 0.005) {
            drawSplashAct(g, t, splashAlpha);
        } else {
            teamLogoView.setVisible(false);
            teamLogoView.setOpacity(0);
        }

        // Act 2: Brass Slot-Machine Cabinet with Lever Pull & 5-Row Spinning Reels (5.20s .. 15.60s)
        double creditsAlpha = envelope(t, CREDITS_START + 0.08, CREDITS_START + 0.65, CREDITS_END - 0.85, CREDITS_END);
        if (creditsAlpha > 0.005) {
            drawSlotCreditsAct(g, t, creditsAlpha);
        }

        // Act 3: Center-to-Top Cinematic Ascent + Match-Cut Title Logo & Subtitle Badge (15.60s .. 19.20s)
        if (t >= BUILDUP_START) {
            double p = smoothstep(BUILDUP_START, VERSE_DROP_SECONDS, t);
            double logoAlpha = smoothstep(BUILDUP_START, BUILDUP_START + 1.05, t);
            double subAlpha = smoothstep(BUILDUP_START + 0.32, BUILDUP_START + 1.30, t);
            // Hold centered (+126px) during 15.60s..17.35s, then glide smoothly up to TitleCover (0px) by 18.95s.
            double riseP = smoothstep(BUILDUP_START + 1.75, VERSE_DROP_SECONDS - 0.25, t);
            double offsetY = Math.round(126.0 * (1.0 - riseP));
            double popScale = 0.94 + 0.06 * smoothstep(BUILDUP_START, BUILDUP_START + 0.95, t);

            logoView.setVisible(logoAlpha > 0.005);
            logoView.setOpacity(logoAlpha);
            logoView.setTranslateY(offsetY);
            logoView.setScaleX(popScale);
            logoView.setScaleY(popScale);

            subtitleView.setVisible(subAlpha > 0.005);
            subtitleView.setOpacity(subAlpha);
            subtitleView.setTranslateY(offsetY);

            drawBuildupAct(g, t, p, logoAlpha, offsetY);
        } else {
            logoView.setVisible(false);
            logoView.setOpacity(0);
            logoView.setTranslateY(0);
            logoView.setScaleX(1);
            logoView.setScaleY(1);
            subtitleView.setVisible(false);
            subtitleView.setOpacity(0);
            subtitleView.setTranslateY(0);
        }

        // Cinema letterbox bars retract smoothly as Act 3 opens into full 16:9 for the title match-cut
        double barRetract = t >= BUILDUP_START
                ? smoothstep(BUILDUP_START, BUILDUP_START + 0.75, t) : 0;
        drawCinemaBars(g, barRetract, t);
    }

    private void renderRevealVeil(double progress, boolean skipped) {
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, WIDTH, HEIGHT);
        double easeOut = 1.0 - (1.0 - progress) * (1.0 - progress);
        if (skipped) {
            double dark = (1.0 - easeOut) * 0.86;
            if (dark > 0.005) {
                g.setFill(Color.rgb(4, 8, 20, dark));
                g.fillRect(0, 0, WIDTH, HEIGHT);
            }
            return;
        }
        double darkTail = Math.max(0, 1.0 - progress * 2.5) * 0.48;
        if (darkTail > 0.005) {
            g.setFill(Color.rgb(4, 8, 20, darkTail));
            g.fillRect(0, 0, WIDTH, HEIGHT);
        }
        double flash = Math.pow(1.0 - progress, 1.8) * 0.52;
        if (flash > 0.005) {
            g.setFill(new RadialGradient(0, 0, 0.5, 0.34, 0.72, true, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.rgb(255, 246, 214, flash)),
                    new Stop(0.42, Color.rgb(144, 229, 255, flash * 0.54)),
                    new Stop(1, Color.rgb(16, 36, 72, flash * 0.22))));
            g.fillRect(0, 0, WIDTH, HEIGHT);
        }
    }

    private void drawMotes(GraphicsContext g, double t, double boost) {
        double innerH = HEIGHT - BAR_HEIGHT * 2;
        for (int i = 0; i < MOTE_COUNT; i++) {
            double y = ((MOTE_Y[i] - BAR_HEIGHT) - t * MOTE_SPEED[i] * boost) % innerH;
            if (y < 0) y += innerH;
            y += BAR_HEIGHT;
            double x = MOTE_X[i] + Math.sin(t * 0.65 + MOTE_PHASE[i]) * 10;
            double twinkle = 0.20 + 0.44 * (0.5 + 0.5 * Math.sin(t * 2.1 + MOTE_PHASE[i]));
            Color base = MOTE_GOLD[i] ? GOLD_BRIGHT : ICE;
            double sx = snap2(x), sy = snap2(y);
            if (MOTE_STAR[i]) {
                g.setFill(Color.color(base.getRed(), base.getGreen(), base.getBlue(), twinkle * 0.45));
                g.fillRect(sx - 2, sy, 6, 2);
                g.fillRect(sx, sy - 2, 2, 6);
                g.setFill(Color.color(1, 1, 1, twinkle * 0.85));
                g.fillRect(sx, sy, 2, 2);
            } else {
                g.setFill(Color.color(base.getRed(), base.getGreen(), base.getBlue(), twinkle));
                g.fillRect(sx, sy, 2, 2);
            }
        }
    }

    private void drawCinemaBars(GraphicsContext g, double retract, double t) {
        int barH = (int) Math.round(BAR_HEIGHT * (1.0 - retract));
        if (barH > 0) {
            g.setFill(INK);
            g.fillRect(0, 0, WIDTH, barH);
            g.fillRect(0, HEIGHT - barH, WIDTH, barH);

            double trimAlpha = 0.65 * (1.0 - retract);
            g.setFill(new LinearGradient(0, 0, WIDTH, 0, false, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.TRANSPARENT),
                    new Stop(0.18, Color.color(GOLD_SHADOW.getRed(), GOLD_SHADOW.getGreen(), GOLD_SHADOW.getBlue(), trimAlpha)),
                    new Stop(0.50, Color.color(GOLD.getRed(), GOLD.getGreen(), GOLD.getBlue(), trimAlpha)),
                    new Stop(0.82, Color.color(GOLD_SHADOW.getRed(), GOLD_SHADOW.getGreen(), GOLD_SHADOW.getBlue(), trimAlpha)),
                    new Stop(1, Color.TRANSPARENT)));
            g.fillRect(0, barH - 2, WIDTH, 2);
            g.fillRect(0, HEIGHT - barH, WIDTH, 2);
        }

        if (retract < 0.1) {
            double hintAlpha = smoothstep(SKIP_HINT_DELAY, SKIP_HINT_DELAY + 0.90, Math.max(t, ambientTime));
            if (hintAlpha > 0.01) {
                g.setTextAlign(TextAlignment.RIGHT);
                g.setTextBaseline(VPos.CENTER);
                g.setFont(FONT_HINT);
                g.setFill(Color.rgb(158, 186, 214, 0.42 * hintAlpha));
                g.fillText("ESC 跳过", WIDTH - 28, HEIGHT - BAR_HEIGHT / 2.0);
            }
        }
    }

    // ==================== ACT 1: TEAM LOGO KINETIC STUDIO SPLASH ====================

    private void drawSplashAct(GraphicsContext g, double t, double alpha) {
        g.save();
        g.setGlobalAlpha(alpha);
        double cx = WIDTH / 2.0;
        double cy = 351;

        // Weighty spring entrance settle + gentle buoyant float for the official 756x378 team logo
        double popP = Math.clamp((t - 0.22) / 0.62, 0, 1);
        double exitP = Math.clamp((t - 4.35) / (SPLASH_END - 4.35), 0, 1);
        double scale = (0.86 + 0.14 * easeOutBack(popP)) * (1.0 + 0.03 * exitP);
        double floatY = popP >= 1 ? Math.sin((t - 0.84) * 2.1) * 3.0 : (1.0 - easeOutBack(popP)) * 14.0;

        teamLogoView.setVisible(true);
        teamLogoView.setOpacity(alpha);
        teamLogoView.setScaleX(scale);
        teamLogoView.setScaleY(scale);
        teamLogoView.setTranslateY(floatY);

        // Warm sculpted brass-ice spotlight behind the team logo (full circle avoids radial clip seam)
        double flashOnImpact = (t >= 0.66 && t <= 1.20) ? Math.max(0, 1.0 - (t - 0.66) / 0.54) : 0;
        g.setFill(new RadialGradient(0, 0, cx, cy - 10, 320, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.rgb(255, 232, 160, 0.18 + 0.22 * flashOnImpact)),
                new Stop(0.45, Color.rgb(144, 229, 255, 0.12 + 0.12 * flashOnImpact)),
                new Stop(1, Color.TRANSPARENT)));
        g.fillOval(cx - 320, cy - 330, 640, 640);

        // Counter-rotating 2px pixel clockwork rings framing the studio logo
        drawClockworkRing(g, cx, cy, 248, 28, t * 0.24, Color.rgb(255, 220, 128, 0.20));
        drawClockworkRing(g, cx, cy, 198, 18, -t * 0.34, Color.rgb(144, 229, 255, 0.18));

        // Expanding prism diamond pulse radiating from the logo's top crystal
        double crystalY = 162 + 64 + floatY;
        double pulse = Math.max(0, t - 0.65) * 0.72;
        for (int ring = 0; ring < 2; ring++) {
            double phase = (pulse + ring * 0.5) % 1.0;
            double r = 26 + phase * 108;
            double a = (1.0 - phase) * 0.38 * smoothstep(0.65, 1.0, t);
            if (a > 0.01) {
                drawPixelDiamondOutline(g, cx, crystalY, (int) Math.round(r),
                        Color.color(ICE_BRIGHT.getRed(), ICE_BRIGHT.getGreen(), ICE_BRIGHT.getBlue(), a));
            }
        }

        // Crisp spark pops on impact settle (at the top diamond crystal & right-side red lever ball)
        if (t >= 0.64 && t <= 1.28) {
            double sp = (t - 0.64) / 0.64;
            drawPixelSparkBurst(g, cx, crystalY, sp, 52, 10, ICE_BRIGHT, GOLD_BRIGHT, 19);
            drawPixelSparkBurst(g, cx + 354, 162 + 94 + floatY, sp, 42, 8, GOLD_BRIGHT, CRIMSON_HI, 73);
        }

        // Subtle sculpted brass filigree rule underneath (zero extra AI copy)
        double ruleAlpha = smoothstep(0.65, 1.25, t);
        g.save();
        g.setGlobalAlpha(alpha * ruleAlpha);
        drawFiligreeRule(g, cx, 578, 420 * smoothstep(0.60, 1.35, t));
        g.restore();

        g.restore();
    }

    // ==================== ACT 2: SLOT-MACHINE LEVER & SPINNING-REEL CREDITS ====================

    private void drawSlotCreditsAct(GraphicsContext g, double t, double alpha) {
        g.save();
        g.setGlobalAlpha(alpha);

        // Cabinet enters from below with weighty spring ease, settles cleanly before lever pull
        double riseP = Math.clamp((t - CREDITS_START) / 0.60, 0, 1);
        double exitP = Math.clamp((t - (CREDITS_END - 0.72)) / 0.72, 0, 1);
        double dy = (1.0 - easeOutBack(riseP)) * 34.0 + exitP * exitP * 28.0;

        // Subtle physical cabinet jolt when lever hits bottom or final row locks
        double joltY = 0;
        if (t >= LEVER_PULL_BOTTOM && t < LEVER_PULL_BOTTOM + 0.22) {
            double jp = (t - LEVER_PULL_BOTTOM) / 0.22;
            joltY += Math.sin(jp * Math.PI * 2) * (1 - jp) * 3.5;
        }
        if (t >= ALL_LOCKED_TIME && t < ALL_LOCKED_TIME + 0.26) {
            double jp = (t - ALL_LOCKED_TIME) / 0.26;
            joltY += Math.sin(jp * Math.PI * 2.5) * (1 - jp) * 3.0;
        }

        double cabX = 310;
        double cabY = 122 + dy + joltY;
        double cabW = 620;
        double cabH = 496;
        double cabCx = cabX + cabW / 2.0;

        // Ambient golden cabinet halo (full circle avoids radial clip seam)
        double jackpotBoost = smoothstep(ALL_LOCKED_TIME, ALL_LOCKED_TIME + 0.45, t);
        g.setFill(new RadialGradient(0, 0, cabCx, cabY + cabH / 2.0, 380, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.rgb(255, 220, 128, 0.10 + 0.14 * jackpotBoost)),
                new Stop(0.6, Color.rgb(42, 86, 146, 0.10)),
                new Stop(1, Color.TRANSPARENT)));
        g.fillOval(cabCx - 380, cabY + cabH / 2.0 - 380, 760, 760);

        // 1. Draw the right-side animated mechanical pull-lever BEHIND the cabinet bezel edge
        double leverPull = computeLeverPull(t);
        drawSlotLever(g, cabX + cabW, cabY + 258, leverPull, t);

        // 2. Sculpted brass slot-machine cabinet body
        drawSculptedPlaque(g, cabX, cabY, cabW, cabH, t - CREDITS_START);

        // 3. Top arched header plate ("制 作 名 单") + 16 chasing brass marquee bulbs
        drawMarqueeHeader(g, cabX, cabY, cabW, t, jackpotBoost);

        // 4. Recessed drum window hosting the 5 mechanical reel strips
        double winX = cabX + 26;
        double winY = cabY + 78;
        double winW = cabW - 52;
        double winH = 392;
        drawDrumWindow(g, winX, winY, winW, winH, t);

        // 5. Render the 5 mechanical credit reels (spinning -> cascading lock-in with spring overshoot & sparks!)
        double rowH = 74;
        double startY = winY + 11;
        double spineX = cabCx;
        int lockedCount = 0;

        for (int i = 0; i < CREDITS.size(); i++) {
            CreditEntry entry = CREDITS.get(i);
            double rowTop = startY + i * rowH;
            double rowMidY = rowTop + rowH / 2.0;
            double lockTime = FIRST_ROW_LOCK + i * ROW_LOCK_STEP;
            boolean locked = t >= lockTime;
            if (locked) lockedCount++;

            // Row divider line
            if (i > 0) {
                g.setFill(Color.rgb(4, 8, 20, 0.85));
                g.fillRect(winX + 8, snap2(rowTop), winW - 16, 2);
                g.setFill(Color.rgb(217, 155, 56, 0.22));
                g.fillRect(winX + 8, snap2(rowTop) + 2, winW - 16, 2);
            }

            // Clip each reel row individually so spinning drums roll smoothly inside their slit
            g.save();
            g.beginPath();
            g.rect(winX + 4, rowTop + 2, winW - 8, rowH - 4);
            g.clip();

            if (t < SPIN_START) {
                // Pre-pull idle state: metallic brass drum bars waiting for lever pull
                drawIdleDrumRow(g, winX, rowTop, winW, rowH, i, t);
            } else if (!locked) {
                // Active high-speed reel spin with deceleration near lockTime
                drawSpinningDrumRow(g, winX, rowTop, winW, rowH, spineX, i, t, lockTime);
            } else {
                // Locked! Crisp mechanical spring overshoot + lock-flash + clear ensemble display
                double sinceLock = t - lockTime;
                double bounceP = Math.clamp(sinceLock / 0.28, 0, 1);
                double bounceY = (1.0 - bounceP) * Math.sin(bounceP * Math.PI * 1.5) * 7.0;
                double flash = Math.max(0, 1.0 - sinceLock / 0.34);

                if (flash > 0.01) {
                    g.setFill(Color.rgb(255, 240, 180, flash * 0.22));
                    g.fillRect(winX + 4, rowTop + 2, winW - 8, rowH - 4);
                }

                // Subtle jackpot highlight shimmer sweeping row-by-row once all 5 lock
                if (t >= ALL_LOCKED_TIME && t < ALL_LOCKED_TIME + 1.1) {
                    double wave = (t - ALL_LOCKED_TIME) * 6.0 - i * 0.55;
                    if (wave > 0 && wave < 1.0) {
                        double glow = Math.sin(wave * Math.PI) * 0.16;
                        g.setFill(Color.rgb(144, 229, 255, glow));
                        g.fillRect(winX + 4, rowTop + 2, winW - 8, rowH - 4);
                    }
                }

                // Left: Role title
                g.setTextAlign(TextAlignment.RIGHT);
                g.setTextBaseline(VPos.CENTER);
                drawPixelText(g, entry.role(), spineX - 44, rowMidY + bounceY, FONT_ROLE, GOLD);

                // Center: Shaded pixel discipline emblem
                drawCreditEmblem(g, spineX, rowMidY + bounceY, entry.emblem());

                // Right: Team member name
                g.setTextAlign(TextAlignment.LEFT);
                drawPixelText(g, entry.member(), spineX + 44, rowMidY + bounceY, FONT_MEMBER, GOLD_BRIGHT);
            }

            // Cylindrical drum top/bottom curved shadow so every row looks recessed inside a steel roller
            g.setFill(new LinearGradient(0, rowTop + 2, 0, rowTop + rowH - 2, false, CycleMethod.NO_CYCLE,
                    new Stop(0.0, Color.rgb(3, 6, 14, 0.58)),
                    new Stop(0.18, Color.TRANSPARENT),
                    new Stop(0.82, Color.TRANSPARENT),
                    new Stop(1.0, Color.rgb(3, 6, 14, 0.58))));
            g.fillRect(winX + 4, rowTop + 2, winW - 8, rowH - 4);
            g.restore();

            // Left & right brass lock indicator lamps on the cabinet frame next to each row
            drawRowLockLamp(g, cabX + 12, rowMidY, locked, t >= SPIN_START && !locked, t, i);
            drawRowLockLamp(g, cabX + cabW - 14, rowMidY, locked, t >= SPIN_START && !locked, t, i);

            // Crisp spark burst on the exact moment this row locks!
            if (locked && t - lockTime <= 0.34) {
                double sp = (t - lockTime) / 0.34;
                drawPixelSparkBurst(g, spineX, rowMidY, sp, 26, 6, GOLD_BRIGHT, ICE_BRIGHT, i * 47 + 7);
            }
        }

        // Bottom status bulbs inside cabinet lower trim (5 progress pips lighting up 1 -> 5)
        for (int i = 0; i < 5; i++) {
            double px = cabCx - 48 + i * 24;
            double py = cabY + cabH - 13;
            boolean lit = i < lockedCount;
            g.setFill(INK);
            g.fillRect(snap2(px - 4), snap2(py - 4), 10, 10);
            g.setFill(lit ? (jackpotBoost > 0.3 ? ICE_BRIGHT : GOLD) : GOLD_DARK);
            g.fillRect(snap2(px - 2), snap2(py - 2), 6, 6);
            if (lit) {
                g.setFill(GOLD_BRIGHT);
                g.fillRect(snap2(px - 2), snap2(py - 2), 2, 2);
            }
        }

        // Subtle celebratory gold-ice spark pop at the top cabinet corners when all 5 lock in
        if (t >= ALL_LOCKED_TIME && t <= ALL_LOCKED_TIME + 0.55) {
            double sp = (t - ALL_LOCKED_TIME) / 0.55;
            drawPixelSparkBurst(g, cabX + 34, cabY + 24, sp, 38, 8, GOLD_BRIGHT, ICE_BRIGHT, 101);
            drawPixelSparkBurst(g, cabX + cabW - 34, cabY + 24, sp, 38, 8, GOLD_BRIGHT, ICE_BRIGHT, 211);
        }

        g.restore();
    }

    private static double computeLeverPull(double t) {
        if (t <= LEVER_PULL_START) return 0;
        if (t < LEVER_PULL_BOTTOM) {
            double p = (t - LEVER_PULL_START) / (LEVER_PULL_BOTTOM - LEVER_PULL_START);
            // Heavy mechanical pull-down curve
            return p * p * (3 - 2 * p);
        }
        if (t < LEVER_RETURN_END) {
            double p = (t - LEVER_PULL_BOTTOM) / (LEVER_RETURN_END - LEVER_PULL_BOTTOM);
            // Elastic spring-back recoil
            return Math.max(-0.08, 1.0 - easeOutBack(p));
        }
        return 0;
    }

    private static void drawSlotLever(GraphicsContext g, double mountX, double mountY, double pull, double t) {
        double mx = snap2(mountX), my = snap2(mountY);
        // Sculpted brass side-mount housing bolted onto the cabinet's right flank
        g.setFill(INK);
        g.fillRect(mx - 2, my - 30, 26, 60);
        g.setFill(GOLD_SHADOW);
        g.fillRect(mx, my - 28, 22, 56);
        g.setFill(GOLD_MID);
        g.fillRect(mx, my - 26, 16, 48);
        g.setFill(GOLD);
        g.fillRect(mx + 2, my - 24, 6, 40);
        // Vertical slot track where the lever shaft travels
        g.setFill(INK);
        g.fillRect(mx + 12, my - 20, 8, 40);

        // Lever pivot & arm geometry: upright (+68px above pivot) -> pulled down (-78px below pivot)
        double pivotX = mx + 16;
        double pivotY = my;
        double knobX = pivotX + 42 - Math.abs(pull - 0.5) * 6;
        double knobY = pivotY - 78 + pull * 158;

        // Draw crisp 2px pixel-stepped chrome/brass shaft from pivot to knob
        int steps = 22;
        for (int s = 0; s <= steps; s++) {
            double f = s / (double) steps;
            double sx = snap2(pivotX + (knobX - pivotX) * f);
            double sy = snap2(pivotY + (knobY - pivotY) * f);
            g.setFill(INK);
            g.fillRect(sx - 4, sy - 4, 10, 10);
            g.setFill(GOLD_SHADOW);
            g.fillRect(sx - 2, sy - 2, 6, 6);
            g.setFill(GOLD_BRIGHT);
            g.fillRect(sx - 2, sy - 2, 2, 2);
        }

        // Brass pivot bolt cap
        fillPixelDisk(g, pivotX, pivotY, 10, INK);
        fillPixelDisk(g, pivotX, pivotY, 8, GOLD_MID);
        fillPixelDisk(g, pivotX - 2, pivotY - 2, 4, GOLD_BRIGHT);

        // Iconic glossy crimson-gold lever ball knob (with subtle glint pulse right before pull!)
        double prePulse = (t > CREDITS_START + 0.3 && t < LEVER_PULL_START + 0.1)
                ? 0.5 + 0.5 * Math.sin(t * 10.0) : 0;
        if (prePulse > 0.05) {
            g.setFill(new RadialGradient(0, 0, knobX, knobY, 28, false, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.rgb(255, 220, 128, 0.35 * prePulse)),
                    new Stop(1, Color.TRANSPARENT)));
            g.fillOval(knobX - 28, knobY - 28, 56, 56);
        }
        fillPixelDisk(g, knobX, knobY, 16, INK);
        fillPixelDisk(g, knobX, knobY, 14, CRIMSON_DARK);
        fillPixelDisk(g, knobX - 2, knobY - 2, 12, CRIMSON);
        fillPixelDisk(g, knobX - 4, knobY - 4, 6, CRIMSON_HI);
        g.setFill(GOLD_BRIGHT);
        g.fillRect(snap2(knobX - 6), snap2(knobY - 6), 4, 4);
    }

    private static void drawMarqueeHeader(GraphicsContext g, double cabX, double cabY, double cabW,
                                          double t, double jackpotBoost) {
        double cx = cabX + cabW / 2.0;
        // Recessed brass header bar
        g.setFill(INK);
        g.fillRect(cabX + 24, cabY + 18, cabW - 48, 46);
        g.setFill(new LinearGradient(cabX, cabY + 20, cabX, cabY + 62, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#162c54")),
                new Stop(1, Color.web("#0a162e"))));
        g.fillRect(cabX + 26, cabY + 20, cabW - 52, 42);
        g.setFill(GOLD_SHADOW);
        g.fillRect(cabX + 26, cabY + 60, cabW - 52, 2);

        // Chasing marquee bulbs along top bezel (left & right of title)
        double chaseSpeed = jackpotBoost > 0.1 ? 14.0 : (t >= SPIN_START ? 10.0 : 3.5);
        int chaseStep = (int) Math.floor(t * chaseSpeed);
        int bulbsPerSide = 6;
        for (int b = 0; b < bulbsPerSide; b++) {
            boolean litL = ((b + chaseStep) % 3 == 0) || (jackpotBoost > 0.1 && (b + chaseStep) % 2 == 0);
            boolean litR = (((bulbsPerSide - 1 - b) + chaseStep) % 3 == 0)
                    || (jackpotBoost > 0.1 && (b + chaseStep) % 2 == 0);
            drawBulb(g, cabX + 46 + b * 24, cabY + 41, litL, jackpotBoost > 0.3 && b % 2 == 0);
            drawBulb(g, cabX + cabW - 46 - b * 24, cabY + 41, litR, jackpotBoost > 0.3 && b % 2 == 0);
        }

        // Crisp centered title
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        drawPixelText(g, "制 作 名 单", cx, cabY + 41, FONT_SECTION, GOLD_BRIGHT);
    }

    private static void drawBulb(GraphicsContext g, double x, double y, boolean lit, boolean iceTint) {
        double sx = snap2(x), sy = snap2(y);
        if (lit) {
            Color glow = iceTint ? ICE : GOLD;
            g.setFill(Color.color(glow.getRed(), glow.getGreen(), glow.getBlue(), 0.28));
            g.fillRect(sx - 6, sy - 6, 14, 14);
        }
        g.setFill(INK);
        g.fillRect(sx - 4, sy - 4, 10, 10);
        g.setFill(lit ? (iceTint ? ICE_BRIGHT : GOLD) : GOLD_DARK);
        g.fillRect(sx - 2, sy - 2, 6, 6);
        if (lit) {
            g.setFill(Color.WHITE);
            g.fillRect(sx - 2, sy - 2, 2, 2);
        }
    }

    private static void drawDrumWindow(GraphicsContext g, double x, double y, double w, double h, double t) {
        double sx = snap2(x), sy = snap2(y), sw = snap2(w), sh = snap2(h);
        g.setFill(INK);
        g.fillRect(sx - 2, sy - 2, sw + 4, sh + 4);
        g.setFill(new LinearGradient(sx, sy, sx, sy + sh, false, CycleMethod.NO_CYCLE,
                new Stop(0, DRUM_DARK), new Stop(0.5, DRUM_MID), new Stop(1, DRUM_DARK)));
        g.fillRect(sx, sy, sw, sh);
        // Inner brass lip
        g.setFill(GOLD_SHADOW);
        g.fillRect(sx, sy, sw, 2);
        g.fillRect(sx, sy + sh - 2, sw, 2);
        // Subtle vertical separator groove aligned with cabinet center axis
        double spineX = sx + sw / 2.0;
        g.setFill(Color.rgb(4, 8, 20, 0.55));
        g.fillRect(spineX - 2, sy + 6, 4, sh - 12);
    }

    private static void drawIdleDrumRow(GraphicsContext g, double winX, double rowTop, double winW,
                                        double rowH, int rowIdx, double t) {
        // Closed metallic shutter slats with subtle pulsing brass indicator before lever pull
        double midY = rowTop + rowH / 2.0;
        g.setFill(Color.rgb(16, 32, 60, 0.55));
        g.fillRect(winX + 12, rowTop + 10, winW - 24, rowH - 20);
        double pulse = 0.25 + 0.25 * Math.sin(t * 5.0 + rowIdx * 0.7);
        g.setFill(Color.rgb(217, 155, 56, pulse));
        for (int s = 0; s < 5; s++) {
            g.fillRect(snap2(winX + winW / 2.0 - 44 + s * 22), snap2(midY - 2), 10, 4);
        }
    }

    private static void drawSpinningDrumRow(GraphicsContext g, double winX, double rowTop, double winW,
                                            double rowH, double spineX, int rowIdx, double t, double lockTime) {
        double spinDuration = Math.max(0.2, lockTime - SPIN_START);
        double u = Math.clamp((t - SPIN_START) / spinDuration, 0, 1);
        // Distance traveled decelerates smoothly (quadratic ease-out) onto the final symbol
        double totalCells = 14.0 + rowIdx * 4.0;
        double progress = 1.0 - (1.0 - u) * (1.0 - u);
        double cellPos = progress * totalCells;
        double speedFactor = 1.0 - u; // 1.0 fast -> 0.0 slowing to lock

        int baseIndex = (int) Math.floor(cellPos);
        double frac = cellPos - baseIndex;
        double pitch = 56.0;

        // Vertical motion blur streaks while moving rapidly
        if (speedFactor > 0.22) {
            g.setFill(Color.rgb(144, 229, 255, speedFactor * 0.11));
            for (int k = 0; k < 5; k++) {
                double lx = winX + 60 + k * 108 + ((rowIdx * 19 + baseIndex * 11) % 24);
                g.fillRect(snap2(lx), rowTop + 4, 2, rowH - 8);
            }
        }

        // Draw two adjacent reel cells rolling vertically through the window
        for (int offset = -1; offset <= 1; offset++) {
            int idx = baseIndex + offset;
            double cy = rowTop + rowH / 2.0 + (offset - frac) * pitch;
            if (cy < rowTop - 28 || cy > rowTop + rowH + 28) continue;

            // Final cell right before lock displays the real entry sliding into place!
            boolean isFinal = (idx >= (int) totalCells - 1);
            String roleText = isFinal
                    ? CREDITS.get(rowIdx).role()
                    : REEL_ROLE_POOL[Math.floorMod(idx + rowIdx * 3, REEL_ROLE_POOL.length)];
            String nameText = isFinal
                    ? CREDITS.get(rowIdx).member()
                    : REEL_NAME_POOL[Math.floorMod(idx * 2 + rowIdx, REEL_NAME_POOL.length)];
            Emblem emb = isFinal
                    ? CREDITS.get(rowIdx).emblem()
                    : Emblem.values()[Math.floorMod(idx + rowIdx, Emblem.values().length)];

            double motionAlpha = 0.55 + 0.45 * (1.0 - speedFactor);
            g.save();
            g.setGlobalAlpha(g.getGlobalAlpha() * motionAlpha);
            g.setTextAlign(TextAlignment.RIGHT);
            g.setTextBaseline(VPos.CENTER);
            drawPixelText(g, roleText, spineX - 44, cy, FONT_ROLE, GOLD);
            drawCreditEmblem(g, spineX, cy, emb);
            g.setTextAlign(TextAlignment.LEFT);
            drawPixelText(g, nameText, spineX + 44, cy, FONT_MEMBER, GOLD_BRIGHT);
            g.restore();
        }
    }

    private static void drawRowLockLamp(GraphicsContext g, double x, double y, boolean locked,
                                        boolean spinning, double t, int rowIdx) {
        double sx = snap2(x), sy = snap2(y);
        g.setFill(INK);
        g.fillRect(sx - 4, sy - 4, 10, 10);
        if (locked) {
            g.setFill(GOLD);
            g.fillRect(sx - 2, sy - 2, 6, 6);
            g.setFill(GOLD_BRIGHT);
            g.fillRect(sx - 2, sy - 2, 2, 2);
        } else if (spinning) {
            boolean blink = ((int) (t * 14) + rowIdx) % 2 == 0;
            g.setFill(blink ? ICE : ICE_DEEP);
            g.fillRect(sx - 2, sy - 2, 6, 6);
        } else {
            g.setFill(GOLD_DARK);
            g.fillRect(sx - 2, sy - 2, 6, 6);
        }
    }

    // ==================== ACT 3: CLOCKWORK BUILDUP & MATCH-CUT TO TITLECOVER ====================

    private void drawBuildupAct(GraphicsContext g, double t, double progress, double logoAlpha, double offsetY) {
        double cx = WIDTH / 2.0;
        double crystalY = 92 + offsetY;
        double glowY = 196 + offsetY;

        // Expanding luminous celestial halo behind the match-cut logo
        double radius = 200 + progress * 185;
        double peak = 0.16 + progress * 0.34;
        g.setFill(new RadialGradient(0, 0, cx, glowY, radius, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.rgb(255, 246, 214, peak)),
                new Stop(0.42, Color.rgb(144, 229, 255, peak * 0.58)),
                new Stop(1, Color.TRANSPARENT)));
        g.fillOval(cx - radius, glowY - radius, radius * 2, radius * 2);

        // Counter-rotating 2px pixel mechanical clockwork rings spinning up toward 19.20s lock
        double spinAngle = (t - BUILDUP_START) * (0.45 + progress * 1.15);
        g.save();
        g.setGlobalAlpha(logoAlpha * 0.90);
        drawClockworkRing(g, cx, glowY, 228 - progress * 16, 24, spinAngle, Color.rgb(255, 220, 128, 0.24 + 0.16 * progress));
        drawClockworkRing(g, cx, glowY, 174 + progress * 12, 16, -spinAngle * 1.35, Color.rgb(144, 229, 255, 0.22 + 0.18 * progress));

        // Pixel prism diamond waves radiating from the logo's top ice crystal
        double pulse = (t - BUILDUP_START) * 1.25;
        for (int ring = 0; ring < 2; ring++) {
            double phase = (pulse + ring * 0.5) % 1.0;
            double r = 24 + phase * 116;
            double a = (1.0 - phase) * 0.44 * logoAlpha;
            if (a > 0.01) {
                drawPixelDiamondOutline(g, cx + 22, crystalY, (int) Math.round(r),
                        Color.color(ICE_BRIGHT.getRed(), ICE_BRIGHT.getGreen(), ICE_BRIGHT.getBlue(), a));
            }
        }

        // Expanding sculpted brass rule beneath the CHAMBYRINTH subtitle badge
        drawFiligreeRule(g, cx, 434 + offsetY, 200 + 320 * progress);
        g.restore();

        // Final 0.30s anticipation shimmer right before 19.20s main-verse beat drop
        if (progress > 0.91) {
            double surge = (progress - 0.91) / 0.09;
            g.setFill(Color.rgb(255, 246, 214, surge * 0.18));
            g.fillRect(0, 0, WIDTH, HEIGHT);
        }
    }

    // ==================== SHARED 2PX PIXEL-ART PRIMITIVES ====================

    private static void drawClockworkRing(GraphicsContext g, double cx, double cy, double radius,
                                          int teeth, double angle, Color color) {
        g.setFill(color);
        int dots = Math.max(48, teeth * 4);
        for (int i = 0; i < dots; i++) {
            double a = angle + i * (Math.PI * 2.0 / dots);
            g.fillRect(snap2(cx + Math.cos(a) * radius), snap2(cy + Math.sin(a) * radius), 2, 2);
            if (i % 2 == 0) {
                g.fillRect(snap2(cx + Math.cos(a) * (radius - 6)), snap2(cy + Math.sin(a) * (radius - 6)), 2, 2);
            }
        }
        for (int i = 0; i < teeth; i++) {
            double a = angle + i * (Math.PI * 2.0 / teeth);
            for (int d = 2; d <= 8; d += 2) {
                g.fillRect(snap2(cx + Math.cos(a) * (radius + d)), snap2(cy + Math.sin(a) * (radius + d)), 2, 2);
            }
        }
    }

    private static void drawPixelSparkBurst(GraphicsContext g, double cx, double cy, double progress,
                                            double maxDist, int count, Color primary, Color secondary, int seed) {
        double alpha = Math.pow(1.0 - progress, 1.4);
        if (alpha <= 0.01) return;
        double ease = 1.0 - (1.0 - progress) * (1.0 - progress);
        for (int i = 0; i < count; i++) {
            double a = ((seed + i * 137) % 360) * (Math.PI / 180.0);
            double dist = (0.45 + 0.55 * (((seed + i * 53) % 10) / 10.0)) * maxDist * ease;
            double px = snap2(cx + Math.cos(a) * dist);
            double py = snap2(cy + Math.sin(a) * dist + progress * progress * 8.0);
            Color c = (i % 2 == 0) ? primary : secondary;
            g.setFill(Color.color(c.getRed(), c.getGreen(), c.getBlue(), alpha));
            int sz = (progress < 0.45 && i % 2 == 0) ? 4 : 2;
            g.fillRect(px, py, sz, sz);
        }
    }

    private static void drawSculptedPlaque(GraphicsContext g, double x, double y, double w, double h, double localT) {
        double sx = snap2(x), sy = snap2(y), sw = snap2(w), sh = snap2(h);
        g.setFill(Color.rgb(2, 5, 12, 0.78));
        g.fillRect(sx + 8, sy + 8, sw, sh);

        g.setFill(new LinearGradient(sx, sy, sx, sy + sh, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.rgb(16, 30, 56, 0.94)),
                new Stop(0.5, Color.rgb(10, 20, 42, 0.95)),
                new Stop(1, Color.rgb(6, 14, 30, 0.96))));
        g.fillRect(sx + 4, sy + 4, sw - 8, sh - 8);

        // Diagonal satin gleam sweeping across the brass cabinet face
        double band = ((localT * 0.20) % 1.8) - 0.4;
        double sweepX = sx + band * sw;
        g.save();
        g.beginPath();
        g.rect(sx + 4, sy + 4, sw - 8, sh - 8);
        g.clip();
        g.setFill(new LinearGradient(sweepX - 90, sy, sweepX + 90, sy + sh, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.TRANSPARENT),
                new Stop(0.5, Color.rgb(255, 246, 214, 0.055)),
                new Stop(1, Color.TRANSPARENT)));
        g.fillRect(sx + 4, sy + 4, sw - 8, sh - 8);
        g.restore();

        // Chamfered 2px outer ink + beveled brass border
        g.setFill(INK);
        g.fillRect(sx + 6, sy, sw - 12, 2);
        g.fillRect(sx + 6, sy + sh - 2, sw - 12, 2);
        g.fillRect(sx, sy + 6, 2, sh - 12);
        g.fillRect(sx + sw - 2, sy + 6, 2, sh - 12);

        g.setFill(GOLD_MID);
        g.fillRect(sx + 6, sy + 2, sw - 12, 4);
        g.fillRect(sx + 2, sy + 6, 4, sh - 12);
        g.setFill(GOLD_BRIGHT);
        g.fillRect(sx + 18, sy + 2, sw - 36, 2);

        g.setFill(GOLD_SHADOW);
        g.fillRect(sx + 6, sy + sh - 6, sw - 12, 4);
        g.fillRect(sx + sw - 6, sy + 6, 4, sh - 12);

        drawRivet(g, sx + 10, sy + 10);
        drawRivet(g, sx + sw - 14, sy + 10);
        drawRivet(g, sx + 10, sy + sh - 14);
        drawRivet(g, sx + sw - 14, sy + sh - 14);
    }

    private static void drawRivet(GraphicsContext g, double x, double y) {
        g.setFill(INK);
        g.fillRect(x - 2, y - 2, 8, 8);
        g.setFill(GOLD_SHADOW);
        g.fillRect(x, y, 4, 4);
        g.setFill(GOLD_BRIGHT);
        g.fillRect(x, y, 2, 2);
    }

    private static void drawCreditEmblem(GraphicsContext g, double cx, double cy, Emblem emblem) {
        fillPixelDiamond(g, cx, cy, 20, INK);
        fillPixelDiamond(g, cx, cy, 18, GOLD_SHADOW);
        fillPixelDiamond(g, cx - 1, cy - 1, 16, GOLD_MID);
        fillPixelDiamond(g, cx, cy, 14, Color.web("#0d1e3e"));

        String[] glyph = switch (emblem) {
            case LEAD_MUSIC -> new String[] {
                    "...####",
                    "...#oo#",
                    "...o..o",
                    "...o...",
                    ".###...",
                    "##oo...",
                    ".oo...."
            };
            case LEVEL -> new String[] {
                    "...#...",
                    "..#o#..",
                    ".#o#o#.",
                    "##o#o##",
                    ".oo#oo.",
                    "..ooo..",
                    "...o..."
            };
            case UI -> new String[] {
                    "#######",
                    "#ooooo#",
                    "#o###o#",
                    "#o#o#o#",
                    "#o###o#",
                    "#ooooo#",
                    "ooooooo"
            };
            case WEAPON -> new String[] {
                    "..###..",
                    ".#o.o#.",
                    "#o#.#o#",
                    "o..#..o",
                    "#o#.#o#",
                    ".oo.oo.",
                    "..ooo.."
            };
            case BOSS -> new String[] {
                    "#..#..#",
                    "##o#o##",
                    "##ooo##",
                    ".#o#o#.",
                    ".ooooo.",
                    "..ooo..",
                    "......."
            };
        };
        boolean goldTone = (emblem == Emblem.LEAD_MUSIC || emblem == Emblem.WEAPON);
        Color hi = goldTone ? GOLD_BRIGHT : ICE_BRIGHT;
        Color mid = goldTone ? GOLD_MID : ICE;
        double startX = snap2(cx - 7);
        double startY = snap2(cy - 7);
        for (int row = 0; row < glyph.length; row++) {
            String line = glyph[row];
            for (int col = 0; col < line.length(); col++) {
                char c = line.charAt(col);
                if (c == '#') {
                    g.setFill(hi);
                    g.fillRect(startX + col * 2, startY + row * 2, 2, 2);
                } else if (c == 'o') {
                    g.setFill(mid);
                    g.fillRect(startX + col * 2, startY + row * 2, 2, 2);
                }
            }
        }
    }

    private static void drawFiligreeRule(GraphicsContext g, double cx, double y, double width) {
        if (width < 4) return;
        double half = width / 2.0;
        double sy = snap2(y);
        g.setFill(new LinearGradient(cx - half, sy, cx + half, sy, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.TRANSPARENT),
                new Stop(0.18, GOLD_SHADOW),
                new Stop(0.45, GOLD),
                new Stop(0.55, GOLD),
                new Stop(0.82, GOLD_SHADOW),
                new Stop(1, Color.TRANSPARENT)));
        g.fillRect(cx - half, sy, width, 2);
        if (width >= 60) {
            g.setFill(GOLD_MID);
            g.fillRect(snap2(cx - 22), sy - 2, 2, 6);
            g.fillRect(snap2(cx + 20), sy - 2, 2, 6);
        }
        fillPixelDiamond(g, cx, sy + 1, 7, INK);
        fillPixelDiamond(g, cx, sy + 1, 5, GOLD);
        g.setFill(ICE_BRIGHT);
        g.fillRect(snap2(cx - 1), sy, 2, 2);
    }

    private static void drawPixelText(GraphicsContext g, String text, double x, double y, Font font, Color color) {
        g.setFont(font);
        g.setFill(INK);
        g.fillText(text, Math.round(x) + 2, Math.round(y) + 2);
        g.setFill(color);
        g.fillText(text, Math.round(x), Math.round(y));
    }

    private static void fillPixelDisk(GraphicsContext g, double cx, double cy, int radius, Color color) {
        g.setFill(color);
        int r2 = radius * radius;
        for (int dy = -radius; dy <= radius; dy += 2) {
            for (int dx = -radius; dx <= radius; dx += 2) {
                if (dx * dx + dy * dy <= r2) {
                    g.fillRect(snap2(cx + dx), snap2(cy + dy), 2, 2);
                }
            }
        }
    }

    private static void fillPixelDiamond(GraphicsContext g, double cx, double cy, int radius, Color color) {
        g.setFill(color);
        for (int dy = -radius; dy <= radius; dy += 2) {
            int span = radius - Math.abs(dy);
            if (span >= 0) {
                g.fillRect(snap2(cx - span), snap2(cy + dy), span * 2 + 2, 2);
            }
        }
    }

    private static void drawPixelDiamondOutline(GraphicsContext g, double cx, double cy, int radius, Color color) {
        g.setFill(color);
        for (int dy = -radius; dy <= radius; dy += 2) {
            int span = radius - Math.abs(dy);
            g.fillRect(snap2(cx - span), snap2(cy + dy), 2, 2);
            g.fillRect(snap2(cx + span), snap2(cy + dy), 2, 2);
        }
    }

    private static Image bakePixelBackdrop() {
        int bw = WIDTH / 2, bh = HEIGHT / 2;
        WritableImage img = new WritableImage(bw, bh);
        PixelWriter pw = img.getPixelWriter();
        int[][] stops = {
                {4, 8, 20},
                {7, 15, 34},
                {11, 24, 52},
                {15, 33, 66}
        };
        int[][] bayer = {{0, 2}, {3, 1}};
        for (int y = 0; y < bh; y++) {
            double ny = y / (double) (bh - 1);
            double bandPos = ny * (stops.length - 1);
            int idx = Math.min(stops.length - 2, (int) bandPos);
            double frac = bandPos - idx;
            for (int x = 0; x < bw; x++) {
                double nx = (x - bw * 0.5) / (bw * 0.5);
                double vy = (y - bh * 0.48) / (bh * 0.58);
                double vig = Math.clamp(1.0 - 0.46 * (nx * nx + vy * vy), 0.35, 1.0);
                double threshold = (bayer[y & 1][x & 1] + 0.5) / 4.0;
                int[] pick = (frac > threshold) ? stops[idx + 1] : stops[idx];
                int grain = ((y & 1) == 0 ? 1 : -1) + ((((x * 17 + y * 31) & 15) == 0) ? 2 : 0);
                int r = Math.clamp((int) Math.round(pick[0] * vig) + grain, 0, 255);
                int gr = Math.clamp((int) Math.round(pick[1] * vig) + grain, 0, 255);
                int b = Math.clamp((int) Math.round(pick[2] * vig) + grain, 0, 255);
                pw.setArgb(x, y, (0xFF << 24) | (r << 16) | (gr << 8) | b);
            }
        }
        return img;
    }

    private static double easeOutBack(double x) {
        double t = Math.clamp(x, 0, 1) - 1.0;
        double c1 = 1.70158;
        double c3 = c1 + 1.0;
        return 1.0 + c3 * t * t * t + c1 * t * t;
    }

    private static double snap2(double v) {
        return Math.round(v / 2.0) * 2.0;
    }

    private static double smoothstep(double edge0, double edge1, double x) {
        double t = Math.clamp((x - edge0) / Math.max(1e-6, edge1 - edge0), 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static double envelope(double t, double inStart, double inEnd, double outStart, double outEnd) {
        if (t <= inStart || t >= outEnd) return 0;
        if (t < inEnd) return smoothstep(inStart, inEnd, t);
        if (t > outStart) return 1.0 - smoothstep(outStart, outEnd, t);
        return 1.0;
    }

    private static Font loadPixelFont() {
        String path = "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf";
        try (InputStream stream = Objects.requireNonNull(OpeningIntro.class.getResourceAsStream(path), path)) {
            return Objects.requireNonNull(Font.loadFont(stream, 24), "Invalid intro font: " + path);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static Image loadArt(String name) {
        return new Image(Objects.requireNonNull(
                OpeningIntro.class.getResource("/art/title/" + name)).toExternalForm());
    }
}
