package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import java.util.function.Consumer;

/**
 * Pure hard-edge pixel-art bell-tolling ceremony played in world space when ringing the Stage 1-3 Trial Bell:
 * 1) Pendulum Windup & Strike (0.00-0.20s): The rope-suspended oak striker log pulls back along its twin taut
 *    hemp ropes anchored to the eaves crossbeam, then swings forward and slams squarely into the bronze bell rim.
 * 2) Impact & Triple Heavy Bronze Acoustic Waves (0.20-1.35s): Crisp 8-ray bronze flash, rim-ringing shimmer,
 *    ballistic spark shower, physically damped swinging bronze war-bell + lagging clapper, twin swaying eaves
 *    lanterns, directional bell-mouth blast crescents, 3 bold dark-backed golden-bronze stepped pixel shockwaves
 *    + step dust ring, and 20 dark-outlined woodland leaves shaken wide from the shingled roof eaves.
 * 3) Resonance Settle (1.35-1.70s): Bell, striker log & lanterns damp cleanly to rest as leaves settle on grass.
 *
 * Layered 2.5D depth sorting:
 * - Ground shockwaves & step dust draw on cueLayer (below player & elites)
 * - Physical moving belfry pieces (bell, ropes, striker log, lanterns) draw inside the belfry fixture's own Group
 *   so they obey exact depth(bell.y) occlusion against players and elites walking in front of or behind the belfry
 * - Foreground impact starbursts, rim shimmer, sparks & falling leaves draw on bodyCueLayer (above entities)
 * Zero fillOval / strokeOval anti-aliased blobs; pre-rendered sprite cache guarantees razor-sharp pixels at 60 FPS.
 */
final class TrialBellTollFx {
    static final double DURATION = 1.70;
    static final double IMPACT_TIME = 0.20;
    private static final double REBOUND_CLAP_TIME = 0.58;
    private static final double HALF_W = 148.0;
    private static final double HALF_H = 118.0;
    private static final double CANVAS_W = HALF_W * 2;
    private static final double CANVAS_H = HALF_H * 2;

    // Local bounds inside the belfry fixture Group covering swaying lanterns (-10..+106) and striker windup.
    private static final double FIXTURE_PAD_LEFT = 22.0;
    private static final double FIXTURE_PAD_TOP = 8.0;
    private static final double FIXTURE_CANVAS_W = EventTrialBellArt.WIDTH + 44.0;
    private static final double FIXTURE_CANVAS_H = EventTrialBellArt.HEIGHT + 16.0;

    private static final Color WAVE_SHADOW = Color.web("#3D2110");
    private static final Color CREAM = Color.web("#FFF8D4");
    private static final Color GOLD_HI = Color.web("#FFE07A");
    private static final Color GOLD_MID = Color.web("#ECA634");
    private static final Color COPPER = Color.web("#C46622");
    private static final Color EMBER = Color.web("#E65226");
    private static final Color DUST_LIGHT = Color.web("#E6D6B0");
    private static final Color DUST_MID = Color.web("#A89672");
    private static final Color ROPE_OUTLINE = Color.web("#2E2014");
    private static final Color ROPE_HI = Color.web("#E8CA92");
    private static final Color ROPE_MID = Color.web("#C49F66");
    private static final Color ROPE_DARK = Color.web("#8C6E46");
    private static final Color LEAF_SHADOW = Color.web("#1D3018");

    private static final double[] WAVE_STARTS = {0.20, 0.42, 0.66};
    private static final double[] WAVE_DURATIONS = {0.86, 0.88, 0.90};
    private static final double[] WAVE_MAX_R = {116.0, 100.0, 84.0};

    /** Lazily pre-rendered crisp pixel sprites for swinging bell frames and dark-outlined woodland leaves. */
    private static final class Sprites {
        static final int BELL_STEPS = 17; // -18..+18 deg
        static final double MAX_BELL_DEG = 18.0;
        static final Image[] BELL_FRAMES = buildBellFrames();

        // 4 high-contrast dark-outlined leaf palettes x 2 flutter poses (7x5 pixel leaves)
        static final Image[][] LEAVES = buildLeaves();

        private static Image[] buildBellFrames() {
            var arr = new Image[BELL_STEPS];
            for (int i = 0; i < BELL_STEPS; i++) {
                double norm = (i / (double) (BELL_STEPS - 1)) * 2.0 - 1.0;
                double bellRad = Math.toRadians(norm * MAX_BELL_DEG);
                double lagRad = Math.toRadians(-norm * 6.8);
                arr[i] = EventTrialBellArt.renderSwingingBell(false, bellRad, lagRad);
            }
            return arr;
        }

        private static Image[][] buildLeaves() {
            int[][] palettes = {
                    {0xFF281910, 0xFFD68C28, 0xFFFFDA5C, 0xFFFFF4B8}, // sunlit golden birch
                    {0xFF2B1312, 0xFFB83228, 0xFFEA6642, 0xFFFFAA78}, // autumn crimson maple
                    {0xFF2B1A10, 0xFFBC6824, 0xFFF2AA46, 0xFFFFDD88}, // warm amber oak
                    {0xFF1A2E14, 0xFF4F8830, 0xFF9AD04E, 0xFFDDF482}  // bright sunlit sprout leaf
            };
            var out = new Image[palettes.length][2];
            for (int p = 0; p < palettes.length; p++) {
                out[p][0] = makeOutlinedLeaf(palettes[p], false);
                out[p][1] = makeOutlinedLeaf(palettes[p], true);
            }
            return out;
        }

        private static WritableImage makeOutlinedLeaf(int[] pal, boolean flipped) {
            var img = new WritableImage(7, 5);
            PixelWriter px = img.getPixelWriter();
            int[][] shapeA = {
                    {0, 0, 1, 1, 1, 0, 0},
                    {0, 1, 3, 4, 3, 1, 0},
                    {1, 2, 3, 3, 2, 1, 0},
                    {0, 1, 2, 2, 1, 0, 0},
                    {0, 0, 1, 1, 0, 0, 0}
            };
            int[][] shapeB = {
                    {0, 0, 1, 1, 0, 0, 0},
                    {0, 1, 3, 4, 1, 0, 0},
                    {0, 1, 2, 3, 3, 1, 0},
                    {0, 0, 1, 2, 2, 3, 1},
                    {0, 0, 0, 1, 1, 1, 0}
            };
            int[][] grid = flipped ? shapeB : shapeA;
            for (int y = 0; y < 5; y++) {
                for (int x = 0; x < 7; x++) {
                    int idx = grid[y][x];
                    if (idx > 0) px.setArgb(x, y, pal[idx - 1]);
                }
            }
            return img;
        }

        static Image bellForDegrees(double deg) {
            double clamped = Math.clamp(deg, -MAX_BELL_DEG, MAX_BELL_DEG);
            double u = (clamped + MAX_BELL_DEG) / (2.0 * MAX_BELL_DEG);
            int idx = (int) Math.round(u * (BELL_STEPS - 1));
            return BELL_FRAMES[Math.clamp(idx, 0, BELL_STEPS - 1)];
        }
    }

    private final Group groundParent;
    private final Group fixtureParent;
    private final Group fgParent;
    private final Canvas groundCanvas;
    private final Canvas fixtureCanvas;
    private final Canvas fgCanvas;
    private final GraphicsContext gGround;
    private final GraphicsContext gFixture;
    private final GraphicsContext gFg;

    private final double fgSpriteLeft;
    private final double fgSpriteTop;
    private final VisualOptions visuals;
    private final Runnable onImpact;
    private final Runnable onComplete;
    private final Consumer<Boolean> onOverlayProps;

    private double age;
    private boolean impacted;
    private boolean completed;
    private boolean disposed;
    private boolean overlayPropsActive;

    /** Single-layer convenience constructor for tests & standalone preview harnesses. */
    TrialBellTollFx(Group parent, Point2D bellBase, VisualOptions visuals,
                    Runnable onImpact, Runnable onComplete) {
        this(null, null, parent, bellBase, visuals, onImpact, onComplete, null);
    }

    /** Full 2.5D layered constructor separating ground waves, fixture-depth moving belfry pieces, and foreground VFX. */
    TrialBellTollFx(Group groundParent, Group fixtureParent, Group fgParent,
                    Point2D bellBase, VisualOptions visuals,
                    Runnable onImpact, Runnable onComplete, Consumer<Boolean> onOverlayProps) {
        this.groundParent = groundParent;
        this.fixtureParent = fixtureParent;
        this.fgParent = fgParent;

        Point2D anchor = finitePoint(bellBase, Point2D.ZERO);
        this.visuals = visuals;
        this.onImpact = onImpact;
        this.onComplete = onComplete;
        this.onOverlayProps = onOverlayProps;

        double worldSpriteLeft = anchor.getX() - EventTrialBellArt.WIDTH / 2.0;
        double worldSpriteTop = anchor.getY() - EventTrialBellArt.HEIGHT + 6.0;
        double focusWorldX = worldSpriteLeft + EventTrialBellArt.BELL_PIVOT_X;
        double focusWorldY = worldSpriteTop + EventTrialBellArt.BELL_STRIKE_Y;

        double originX = Math.floor(focusWorldX - HALF_W);
        double originY = Math.floor(focusWorldY - HALF_H);
        this.fgSpriteLeft = worldSpriteLeft - originX;
        this.fgSpriteTop = worldSpriteTop - originY;

        this.fgCanvas = makeCanvas(CANVAS_W, CANVAS_H, originX, originY);
        this.gFg = fgCanvas.getGraphicsContext2D();
        if (fgParent != null) fgParent.getChildren().add(fgCanvas);

        if (groundParent != null) {
            this.groundCanvas = makeCanvas(CANVAS_W, CANVAS_H, originX, originY);
            this.gGround = groundCanvas.getGraphicsContext2D();
            groundParent.getChildren().add(groundCanvas);
        } else {
            this.groundCanvas = null;
            this.gGround = gFg;
        }

        if (fixtureParent != null) {
            this.fixtureCanvas = makeCanvas(FIXTURE_CANVAS_W, FIXTURE_CANVAS_H, -FIXTURE_PAD_LEFT, -FIXTURE_PAD_TOP);
            this.gFixture = fixtureCanvas.getGraphicsContext2D();
            fixtureParent.getChildren().add(fixtureCanvas);
        } else {
            this.fixtureCanvas = null;
            this.gFixture = gFg;
        }

        renderAt(0.0);
    }

    private static Canvas makeCanvas(double w, double h, double tx, double ty) {
        var c = new Canvas(w, h);
        c.setMouseTransparent(true);
        c.setManaged(false);
        c.setTranslateX(tx);
        c.setTranslateY(ty);
        c.getGraphicsContext2D().setImageSmoothing(false);
        return c;
    }

    Canvas view() { return fgCanvas; }
    Canvas groundView() { return groundCanvas; }
    Canvas fixtureView() { return fixtureCanvas; }

    static boolean hasVisibleChannels(VisualOptions visuals) {
        if (visuals == null) return true;
        return Math.max(visuals.get(VisualOptions.Channel.PARTICLES),
                Math.max(visuals.get(VisualOptions.Channel.LIGHT),
                        visuals.get(VisualOptions.Channel.FLASH))) > 1e-4;
    }

    boolean advance(double dt) {
        if (disposed) return false;
        if (!Double.isFinite(dt)) return true;
        age = Math.max(0.0, age + Math.max(0.0, dt));
        boolean finished = age >= DURATION;
        try {
            if (!impacted && age >= IMPACT_TIME) {
                impacted = true;
                if (onImpact != null) onImpact.run();
                if (disposed) return false;
            }
            if (finished) {
                dispose();
                return false;
            }
            renderAt(age);
            return true;
        } finally {
            if (finished && !disposed) {
                dispose();
            }
        }
    }

    void dispose() {
        if (disposed) return;
        disposed = true;
        if (fgParent != null) fgParent.getChildren().remove(fgCanvas);
        if (groundParent != null && groundCanvas != null) groundParent.getChildren().remove(groundCanvas);
        if (fixtureParent != null && fixtureCanvas != null) fixtureParent.getChildren().remove(fixtureCanvas);
        syncOverlayProps(false);
        if (!completed) {
            completed = true;
            if (onComplete != null) onComplete.run();
        }
    }

    private void syncOverlayProps(boolean active) {
        if (overlayPropsActive == active) return;
        overlayPropsActive = active;
        if (onOverlayProps != null) onOverlayProps.accept(active);
    }

    /** Direct render entry point for deterministic unit tests and preview captures. */
    void renderAt(double t) {
        double time = Double.isFinite(t) ? Math.clamp(t, 0.0, DURATION) : 0.0;
        gFg.clearRect(0, 0, CANVAS_W, CANVAS_H);
        if (groundCanvas != null) gGround.clearRect(0, 0, CANVAS_W, CANVAS_H);
        if (fixtureCanvas != null) gFixture.clearRect(0, 0, FIXTURE_CANVAS_W, FIXTURE_CANVAS_H);

        boolean visible = hasVisibleChannels(visuals);
        syncOverlayProps(!disposed && visible);
        if (!visible) return;

        double flash = channel(VisualOptions.Channel.FLASH);
        double light = channel(VisualOptions.Channel.LIGHT);
        double particles = channel(VisualOptions.Channel.PARTICLES);

        double pivotX = fgSpriteLeft + EventTrialBellArt.BELL_PIVOT_X;
        double pivotY = fgSpriteTop + EventTrialBellArt.BELL_PIVOT_Y;
        double strikeX = fgSpriteLeft + EventTrialBellArt.BELL_STRIKE_X;
        double strikeY = fgSpriteTop + EventTrialBellArt.BELL_STRIKE_Y;
        double mouthX = pivotX;
        double mouthY = fgSpriteTop + 55.0;

        // 1. Ground plane: heavy dark-backed stepped pixel acoustic shockwaves + terrace dust ripple (below entities).
        drawAcousticWaves(gGround, mouthX, mouthY + 9.0, time, light, particles);
        if (particles > 1e-4 && time >= IMPACT_TIME && time <= IMPACT_TIME + 0.50) {
            drawStepDustRing(gGround, mouthX, fgSpriteTop + 82.0, (time - IMPACT_TIME) / 0.50, particles);
        }

        // 2. Fixture-depth plane: swinging bronze bell, swaying eaves lanterns & twin-rope oak striker log.
        double fixLeft = fixtureCanvas != null ? FIXTURE_PAD_LEFT : fgSpriteLeft;
        double fixTop = fixtureCanvas != null ? FIXTURE_PAD_TOP : fgSpriteTop;
        double bellDeg = bellSwingDegrees(time);
        Image bellImg = Sprites.bellForDegrees(bellDeg);
        gFixture.setGlobalAlpha(1.0);
        gFixture.drawImage(bellImg,
                Math.round(fixLeft + EventTrialBellArt.BELL_PIVOT_X - 24.0),
                Math.round(fixTop + EventTrialBellArt.BELL_PIVOT_Y - 6.0));
        drawSwayingLanterns(gFixture, fixLeft, fixTop, time);
        drawSuspendedStrikerLog(gFixture, fixLeft, fixTop, time);

        // 3. Foreground plane: directional bell-mouth blasts, impact starbursts, rim shimmer, sparks & falling leaves.
        if (time >= IMPACT_TIME && time <= IMPACT_TIME + 0.42 && (light > 1e-4 || flash > 1e-4)) {
            drawMouthBoomBlasts(gFg, mouthX, mouthY + 2.0, (time - IMPACT_TIME) / 0.42, Math.max(light, flash));
        }
        if (flash > 1e-4) {
            drawBellRimFlash(gFg, mouthX, strikeX, strikeY, time, flash);
            if (time >= REBOUND_CLAP_TIME && time <= REBOUND_CLAP_TIME + 0.16) {
                double u = (time - REBOUND_CLAP_TIME) / 0.16;
                drawImpactStar(gFg, mouthX - 12.0, strikeY + 1.0, 1.0 - u, 8.5, flash * 0.78);
            }
        }
        if (particles > 1e-4) {
            drawStrikeSparks(gFg, strikeX, strikeY, time, particles);
            drawShakenRoofLeaves(gFg, time, particles);
            drawChimeMotes(gFg, pivotX, fgSpriteTop + 26.0, time, particles, light);
        }

        gGround.setGlobalAlpha(1.0);
        gFixture.setGlobalAlpha(1.0);
        gFg.setGlobalAlpha(1.0);
    }

    /** Physically damped pendulum swing of the bronze bell (struck from the right -> swings left first). */
    static double bellSwingDegrees(double t) {
        if (t < IMPACT_TIME || t >= DURATION) return 0.0;
        double dt = t - IMPACT_TIME;
        double span = DURATION - IMPACT_TIME;
        double tailFade = dt > span - 0.20 ? Math.max(0.0, (span - dt) / 0.20) : 1.0;
        double env = Math.exp(-2.35 * dt) * tailFade;
        double attack = Math.min(1.0, dt / 0.055);
        double deg = -17.5 * attack * env * Math.sin(dt * 11.2);
        return Math.abs(deg) < 0.25 && dt > 1.1 ? 0.0 : deg;
    }

    /**
     * Physically grounded twin-rope pendulum angle (radians) of the oak striker log:
     * +rad = pulled back to the right; -rad = swung forward left into the bronze bell rim!
     */
    private static double strikerPendulumAngle(double t) {
        if (t < 0.115) {
            return 0.52 * easeOut(t / 0.115);
        }
        if (t < IMPACT_TIME) {
            double u = easeIn((t - 0.115) / (IMPACT_TIME - 0.115));
            return 0.52 + (-0.22 - 0.52) * u;
        }
        double dt = t - IMPACT_TIME;
        double recoil = Math.exp(-4.2 * dt) * (-0.22 * Math.cos(dt * 9.6) + 0.34 * Math.sin(dt * 9.6));
        return Math.abs(recoil) < 0.01 && dt > 0.9 ? 0.0 : recoil;
    }

    private static void drawSuspendedStrikerLog(GraphicsContext g, double sLeft, double sTop, double t) {
        double theta = strikerPendulumAngle(t);
        double L = EventTrialBellArt.ROPE_LENGTH;
        double dx = Math.sin(theta) * L;
        double dy = Math.cos(theta) * L;

        double hookLeftX = sLeft + EventTrialBellArt.ROPE_HOOK_LEFT_X;
        double hookRightX = sLeft + EventTrialBellArt.ROPE_HOOK_RIGHT_X;
        double hookY = sTop + EventTrialBellArt.ROPE_HOOK_Y;

        double ringLeftX = hookLeftX + dx;
        double ringRightX = hookRightX + dx;
        double ringY = hookY + dy;

        drawPixelRope(g, hookLeftX, hookY, ringLeftX, ringY);
        drawPixelRope(g, hookRightX, hookY, ringRightX, ringY);

        g.setGlobalAlpha(1.0);
        g.drawImage(EventTrialBellArt.strikerLogSprite(), Math.round(ringLeftX - 5.0), Math.round(ringY - 2.0));
    }

    /** Crisp 3px braided hemp rope matching static EventTrialBellArt width (outline left, bright core, dark right). */
    private static void drawPixelRope(GraphicsContext g, double x0, double y0, double x1, double y1) {
        int steps = Math.max(8, (int) Math.ceil(Math.hypot(x1 - x0, y1 - y0)));
        g.setGlobalAlpha(1.0);
        for (int i = 0; i <= steps; i++) {
            double u = i / (double) steps;
            int px = (int) Math.round(x0 + (x1 - x0) * u);
            int py = (int) Math.round(y0 + (y1 - y0) * u);
            g.setFill(ROPE_OUTLINE);
            g.fillRect(px - 1, py, 1, 1);
            g.setFill((i & 1) == 0 ? ROPE_HI : ROPE_MID);
            g.fillRect(px, py, 1, 1);
            g.setFill(ROPE_DARK);
            g.fillRect(px + 1, py, 1, 1);
        }
    }

    private static void drawSwayingLanterns(GraphicsContext g, double sLeft, double sTop, double t) {
        double sway = 0.0;
        if (t >= IMPACT_TIME) {
            double dt = t - IMPACT_TIME;
            sway = Math.exp(-3.1 * dt) * Math.sin(dt * 12.5) * 2.6;
        }
        Image lantern = EventTrialBellArt.lanternSprite(false, false);
        double hookY = sTop + EventTrialBellArt.LANTERN_HOOK_Y;
        double lx = sLeft + EventTrialBellArt.LEFT_LANTERN_X - sway;
        double rx = sLeft + EventTrialBellArt.RIGHT_LANTERN_X + sway;
        double lift = Math.abs(sway) * 0.25;
        g.setGlobalAlpha(1.0);
        g.drawImage(lantern, Math.round(lx - 7.0), Math.round(hookY - 1.0 - lift));
        g.drawImage(lantern, Math.round(rx - 7.0), Math.round(hookY - 1.0 - lift));
    }

    /**
     * Three-pass dark-backed bronze-and-gold stepped pixel acoustic shockwaves (zero thin radar ovals, zero
     * shadow-over-crest muddying along the bottom arc, minimal Canvas setFill churn).
     */
    private static void drawAcousticWaves(GraphicsContext g, double cx, double cy, double t, double light, double particles) {
        double waveGain = Math.max(light, particles * 0.85);
        if (waveGain <= 1e-4) return;
        for (int w = 0; w < WAVE_STARTS.length; w++) {
            double local = t - WAVE_STARTS[w];
            if (local < 0.0 || local > WAVE_DURATIONS[w]) continue;
            double u = local / WAVE_DURATIONS[w];
            double ease = 1.0 - Math.pow(1.0 - u, 2.05);
            double baseRx = 16.0 + (WAVE_MAX_R[w] - 16.0) * ease;
            double fade = Math.pow(1.0 - u, 1.15) * (1.0 - 0.12 * w) * waveGain;
            if (fade <= 0.03) continue;

            int steps = Math.max(40, (int) Math.round(baseRx * 2.0));
            double phase = w * 2.1 + u * 4.0;

            // Pass 1: Full dark-bronze contrast backing behind the whole shockwave ring.
            g.setFill(WAVE_SHADOW);
            for (int i = 0; i < steps; i++) {
                double theta = (i / (double) steps) * Math.PI * 2.0;
                double cos = Math.cos(theta), sin = Math.sin(theta);
                double sideWeight = 0.38 + 0.62 * Math.abs(cos);
                if (sideWeight < 0.56 && ((i + w * 2) % 4 == 0)) continue;
                double rx = baseRx * (1.0 + 0.032 * Math.sin(theta * 6.0 + phase));
                double sRx = Math.max(5.0, rx - 3.0);
                double sRy = sRx * 0.60;
                g.setGlobalAlpha(Math.min(0.72, fade * 0.72 * sideWeight));
                g.fillRect(Math.floor(cx + cos * sRx), Math.floor(cy + sin * sRy) + 1.0, sideWeight > 0.72 ? 3 : 2, 2);
            }

            // Pass 2: Heavy burnished amber-gold shockwave body + trailing copper resonance wisps.
            g.setFill(w == 0 ? GOLD_HI : w == 1 ? GOLD_MID : COPPER);
            for (int i = 0; i < steps; i++) {
                double theta = (i / (double) steps) * Math.PI * 2.0;
                double cos = Math.cos(theta), sin = Math.sin(theta);
                double sideWeight = 0.38 + 0.62 * Math.abs(cos);
                if (sideWeight < 0.56 && ((i + w * 2) % 4 == 0)) continue;
                double rx = baseRx * (1.0 + 0.032 * Math.sin(theta * 6.0 + phase));
                double mRx = Math.max(5.0, rx - 1.5);
                double mRy = mRx * 0.60;
                int bodyW = (sideWeight > 0.72 && u < 0.72) ? 3 : 2;
                int bodyH = (sideWeight > 0.78 && u < 0.62) ? 3 : 2;
                g.setGlobalAlpha(Math.min(1.0, fade * 0.92 * sideWeight));
                g.fillRect(Math.floor(cx + cos * mRx), Math.floor(cy + sin * mRy), bodyW, bodyH);
            }

            if (particles > 1e-4 && baseRx > 24.0) {
                g.setFill(COPPER);
                g.setGlobalAlpha(Math.min(1.0, fade * 0.65 * particles));
                for (int i = 0; i < steps; i += 5) {
                    double theta = (i / (double) steps) * Math.PI * 2.0;
                    double cos = Math.cos(theta), sin = Math.sin(theta);
                    double rx = baseRx * (1.0 + 0.032 * Math.sin(theta * 6.0 + phase));
                    double tRx = rx - 6.5 - (i % 3);
                    double tRy = tRx * 0.60;
                    g.fillRect(Math.floor(cx + cos * tRx), Math.floor(cy + sin * tRy), 2, 1);
                }
            }

            // Pass 3: Luminous sunlit cream-gold leading pressure crest on top (never overwritten by shadow!).
            g.setFill(w == 0 ? CREAM : GOLD_HI);
            for (int i = 0; i < steps; i++) {
                double theta = (i / (double) steps) * Math.PI * 2.0;
                double cos = Math.cos(theta), sin = Math.sin(theta);
                double sideWeight = 0.38 + 0.62 * Math.abs(cos);
                if (sideWeight < 0.56 && ((i + w * 2) % 4 == 0)) continue;
                double rx = baseRx * (1.0 + 0.032 * Math.sin(theta * 6.0 + phase));
                double ry = rx * 0.60;
                int leadSz = (w <= 1 && sideWeight > 0.70 && u < 0.68) ? 2 : 1;
                g.setGlobalAlpha(Math.min(1.0, fade * sideWeight));
                g.fillRect(Math.floor(cx + cos * rx), Math.floor(cy + sin * ry), leadSz, leadSz);
            }
        }
    }

    /** Heavy twin acoustic pressure arcs erupting horizontally from BOTH sides of the flared bronze bell mouth. */
    private static void drawMouthBoomBlasts(GraphicsContext g, double cx, double cy, double u, double strength) {
        double dist = 12.0 + 34.0 * easeOut(u);
        double fade = Math.pow(1.0 - u, 1.35) * strength;
        if (fade <= 0.03) return;
        for (int dir = -1; dir <= 1; dir += 2) {
            for (int k = -5; k <= 5; k++) {
                double ang = k * 0.16;
                double arcX = cx + dir * (dist + Math.cos(ang) * 5.0);
                double arcY = cy + Math.sin(ang) * (9.0 + 11.0 * u);
                double edgeFalloff = 1.0 - Math.abs(k) * 0.14;
                int sz = Math.abs(k) <= 2 ? 3 : Math.abs(k) <= 4 ? 2 : 1;

                g.setFill(WAVE_SHADOW);
                g.setGlobalAlpha(Math.min(0.65, fade * 0.65 * edgeFalloff));
                g.fillRect(Math.floor(arcX - dir * 3.0), Math.floor(arcY + 1.0), sz, sz);

                g.setFill(GOLD_MID);
                g.setGlobalAlpha(Math.min(1.0, fade * 0.88 * edgeFalloff));
                g.fillRect(Math.floor(arcX - dir * 1.5), Math.floor(arcY), sz, sz);

                g.setFill(Math.abs(k) <= 2 ? CREAM : GOLD_HI);
                g.setGlobalAlpha(Math.min(1.0, fade * edgeFalloff));
                g.fillRect(Math.floor(arcX), Math.floor(arcY), Math.max(1, sz - 1), sz);
            }
        }
    }

    /** Crisp ground dust puffs kicked outward around the stone dais steps when the bass chime slams the terrace. */
    private static void drawStepDustRing(GraphicsContext g, double cx, double cy, double u, double particles) {
        double fade = (1.0 - u) * particles;
        if (fade <= 0.03) return;
        g.setGlobalAlpha(Math.min(0.75, fade * 0.72));
        for (int i = 0; i < 12; i++) {
            double ang = (i / 12.0) * Math.PI * 2.0 + 0.25;
            double rx = 28.0 + 24.0 * easeOut(u);
            double ry = 8.0 + 7.0 * easeOut(u);
            double x = cx + Math.cos(ang) * rx;
            double y = cy + Math.sin(ang) * ry - u * 4.5;
            int sz = u < 0.45 ? 3 : 2;
            g.setFill((i & 1) == 0 ? DUST_LIGHT : DUST_MID);
            g.fillRect(Math.floor(x), Math.floor(y), sz, 2);
        }
    }

    private static void drawBellRimFlash(GraphicsContext g, double mouthX, double sx, double sy, double t, double flash) {
        double local = t - IMPACT_TIME;
        if (local < 0.0 || local > 0.24) return;
        double u = local / 0.24;
        drawImpactStar(g, sx, sy, 1.0 - u, 14.0, flash);
        if (u < 0.75) {
            double vAlpha = (1.0 - u / 0.75) * flash;
            g.setFill(CREAM);
            g.setGlobalAlpha(Math.min(1.0, vAlpha * 0.92));
            g.fillRect(Math.floor(mouthX - 13.0), Math.floor(sy + 1.0), 26, 2);
            g.setFill(GOLD_HI);
            g.setGlobalAlpha(Math.min(1.0, vAlpha * 0.70));
            g.fillRect(Math.floor(mouthX - 15.0), Math.floor(sy + 3.0), 30, 1);
        }
    }

    private static void drawImpactStar(GraphicsContext g, double x, double y, double power, double maxLen, double flash) {
        if (power <= 0.02) return;
        double alpha = Math.min(1.0, power * flash);
        int len = Math.max(2, (int) Math.round(maxLen * power));
        int diag = Math.max(1, (int) Math.round(maxLen * 0.55 * power));
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);

        g.setFill(GOLD_HI);
        g.setGlobalAlpha(alpha * 0.88);
        g.fillRect(ix - len, iy, len * 2 + 1, 2);
        g.fillRect(ix, iy - len, 2, len * 2 + 1);
        for (int d = 1; d <= diag; d++) {
            g.fillRect(ix - d, iy - d, 2, 1);
            g.fillRect(ix + d, iy - d, 2, 1);
            g.fillRect(ix - d, iy + d, 2, 1);
            g.fillRect(ix + d, iy + d, 2, 1);
        }
        g.setFill(CREAM);
        g.setGlobalAlpha(alpha);
        int core = Math.max(1, len / 2);
        g.fillRect(ix - core, iy, core * 2 + 1, 1);
        g.fillRect(ix, iy - core, 1, core * 2 + 1);
        g.fillRect(ix - 1, iy - 1, 4, 4);
    }

    private void drawStrikeSparks(GraphicsContext g, double sx, double sy, double t, double particles) {
        if (t < IMPACT_TIME) return;
        double local = t - IMPACT_TIME;
        for (int i = 0; i < 20; i++) {
            double life = 0.36 + (i % 5) * 0.085;
            if (local > life) continue;
            double u = local / life;
            double angle = -2.65 + (i / 19.0) * 5.3 + Math.sin(i * 4.1) * 0.16;
            double speed = 30.0 + ((i * 23) % 46);
            double x = sx + Math.cos(angle) * speed * local;
            double y = sy + Math.sin(angle) * speed * local + 58.0 * local * local;
            double fade = (1.0 - u) * particles;
            int sz = (u < 0.45 && (i % 2 == 0)) ? 2 : 1;
            g.setFill(u < 0.32 ? CREAM : u < 0.68 ? GOLD_HI : EMBER);
            g.setGlobalAlpha(Math.min(1.0, fade));
            g.fillRect(Math.floor(x), Math.floor(y), sz, sz);
            if (u < 0.65 && local > 0.03) {
                double prev = local - 0.028;
                double tx = sx + Math.cos(angle) * speed * prev;
                double ty = sy + Math.sin(angle) * speed * prev + 58.0 * prev * prev;
                g.setFill(COPPER);
                g.setGlobalAlpha(Math.min(1.0, fade * 0.62));
                g.fillRect(Math.floor(tx), Math.floor(ty), 1, 1);
            }
        }

        if (t >= REBOUND_CLAP_TIME && t <= REBOUND_CLAP_TIME + 0.42) {
            double rLocal = t - REBOUND_CLAP_TIME;
            double rx = fgSpriteLeft + EventTrialBellArt.BELL_PIVOT_X - 12.0;
            for (int i = 0; i < 10; i++) {
                double life = 0.30 + (i % 3) * 0.06;
                if (rLocal > life) continue;
                double u = rLocal / life;
                double angle = Math.PI - 0.95 + (i / 9.0) * 1.9;
                double speed = 24.0 + ((i * 19) % 28);
                double x = rx + Math.cos(angle) * speed * rLocal;
                double y = sy + 2.0 + Math.sin(angle) * speed * rLocal + 48.0 * rLocal * rLocal;
                g.setFill(u < 0.4 ? CREAM : GOLD_MID);
                g.setGlobalAlpha(Math.min(1.0, (1.0 - u) * particles * 0.90));
                g.fillRect(Math.floor(x), Math.floor(y), u < 0.35 ? 2 : 1, 1);
            }
        }
    }

    /** Shakes 20 crisp dark-outlined woodland leaves wide off the shingled roof eaves into clear grass space. */
    private void drawShakenRoofLeaves(GraphicsContext g, double t, double particles) {
        if (t < IMPACT_TIME + 0.02) return;
        for (int i = 0; i < 20; i++) {
            double delay = IMPACT_TIME + 0.02 + (i % 5) * 0.035;
            double local = t - delay;
            double life = 1.08 + (i % 4) * 0.13;
            if (local < 0.0 || local > life) continue;

            double u = local / life;
            boolean right = (i & 1) == 1;
            double lane = (i / 2) / 9.0;
            double startX = fgSpriteLeft + (right ? 54.0 + lane * 36.0 : 42.0 - lane * 36.0);
            double startY = fgSpriteTop + 14.0 + lane * 10.0;
            double outward = (right ? 1.0 : -1.0) * (24.0 + lane * 38.0);
            double sway = Math.sin(local * (4.4 + (i % 3) * 1.1) + i * 1.7) * (6.5 + (i % 3) * 2.0);
            double x = startX + outward * easeOut(Math.min(1.0, u * 1.25)) + sway;
            double y = startY + (46.0 + (i % 5) * 8.0) * easeOut(u) + 9.0 * u * u;

            double alpha = (u < 0.10 ? u / 0.10 : (u > 0.78 ? (1.0 - u) / 0.22 : 1.0)) * particles;
            if (alpha <= 0.03) continue;
            int pose = ((int) Math.floor(local * 4.8 + i)) & 1;
            Image leaf = Sprites.LEAVES[i % Sprites.LEAVES.length][pose];

            g.setFill(LEAF_SHADOW);
            g.setGlobalAlpha(alpha * (u > 0.60 ? 0.55 : 0.30));
            g.fillRect(Math.floor(x) + 1, Math.floor(y) + 5, 5, 1);

            g.setGlobalAlpha(Math.min(1.0, alpha));
            g.drawImage(leaf, Math.floor(x), Math.floor(y));
        }
    }

    /** Rising golden acoustic chime motes drifting up around the roof ridge and swaying lanterns. */
    private static void drawChimeMotes(GraphicsContext g, double centerX, double roofY, double t, double particles, double light) {
        if (t < IMPACT_TIME) return;
        double local = t - IMPACT_TIME;
        double gain = Math.min(1.0, particles * 0.75 + light * 0.45);
        for (int i = 0; i < 14; i++) {
            double delay = (i % 4) * 0.07;
            double mLocal = local - delay;
            double life = 0.85 + (i % 3) * 0.20;
            if (mLocal < 0.0 || mLocal > life) continue;
            double u = mLocal / life;
            double spread = ((i - 6.5) / 6.5) * 44.0;
            double x = centerX + spread + Math.sin(mLocal * 4.5 + i * 2.1) * 3.5;
            double y = roofY + 26.0 - u * (28.0 + (i % 4) * 6.0);
            double twinkle = 0.65 + 0.35 * Math.sin(mLocal * 16.0 + i);
            double alpha = Math.sin(u * Math.PI) * twinkle * gain;
            if (alpha <= 0.03) continue;
            g.setFill((i & 1) == 0 ? CREAM : GOLD_HI);
            g.setGlobalAlpha(Math.min(1.0, alpha));
            g.fillRect(Math.floor(x), Math.floor(y), (i % 3 == 0) ? 2 : 1, (i % 4 == 0) ? 2 : 1);
        }
    }

    private double channel(VisualOptions.Channel ch) {
        return visuals == null ? 1.0 : visuals.get(ch);
    }

    private static double easeOut(double u) {
        double c = Math.clamp(u, 0.0, 1.0);
        return 1.0 - (1.0 - c) * (1.0 - c);
    }

    private static double easeIn(double u) {
        double c = Math.clamp(u, 0.0, 1.0);
        return c * c;
    }

    private static Point2D finitePoint(Point2D p, Point2D fallback) {
        if (p == null || !Double.isFinite(p.getX()) || !Double.isFinite(p.getY())) return fallback;
        return p;
    }
}
