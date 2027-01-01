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
import java.util.function.DoubleConsumer;
import java.util.function.Supplier;

/**
 * 4-act pure hard-edge pixel blacksmith reforging ceremony played in world space when claiming the Stage 1-4 Mod Forge:
 * 1) Dual Material Feeding (0.00-0.56s): Both sacrificed WeaponMod 16x16 icons soar from the player along thick
 *    braided hard-edge pixel ember ribbons directly into the roaring stone firebox (zero square UI boxes).
 * 2) Bellows Pump & White-Hot Smelting (0.56-1.02s): Left leather bellows pumps twice, a blazing multi-tongue pixel
 *    furnace inferno surges past the brick arch, golden cinders pour from the chimney, and a glowing white-hot ingot
 *    leaps along a fiery molten arc right onto the flat anvil striking face.
 * 3) Triple Anvil Hammer Strikes & Crisp Pixel Quenching Steam (0.96-1.92s): Pre-rendered blacksmith hammer lifts high
 *    (+74 deg) and slams down 3 times onto the white-hot ingot (1.12s, 1.36s, 1.60s) with rich bouncing molten sparks
 *    and compact three-pass dark-backed bronze shockwaves; then 100% opaque hard-edge dark-outlined pixel quenching
 *    steam clouds billow off the anvil & cedar water barrel as the forged WeaponMod rises inside an openwork crest.
 * 4) Relic Delivery (1.92-2.45s): The forged high-tier WeaponMod glides seamlessly from its Act 3 peak along a thick
 *    braided golden-theme comet ribbon back to the live player and bursts into crisp pixel sparkles.
 */
final class ForgeAnvilFx {
    static final double DURATION = 2.45;
    private static final double ACT1_END = 0.56;
    private static final double ACT3_START = 0.96;
    private static final double ACT3_END = 1.92;
    static final double[] STRIKE_TIMES = {1.12, 1.36, 1.60};
    private static final double[] STRIKE_SHAKE = {0.28, 0.34, 0.52};
    static final double QUENCH_TIME = 1.66;
    private static final double MAX_CANVAS = 1024.0;
    private static final double PLAYER_PAD = 44.0;

    private static final double[] PUMP_STARTS = {0.60, 0.80};
    // {offsetX, baseHeight, pulseBoost, baseHalfWidth}
    private static final int[][] INFERNO_TONGUES = {
            {0, 24, 10, 9},
            {-7, 17, 7, 6},
            {7, 18, 8, 6},
            {-11, 12, 4, 4},
            {11, 12, 4, 4}
    };
    // {anchorMode (0=anvil, 1=barrel, 2=mid), dx0, dy0, travelX, travelY, delay}
    private static final double[][] QUENCH_PUFFS = {
            {0, -13, 1, -12, -16, 0.00},
            {0, 10, -1, 9, -20, 0.04},
            {1, -5, -1, -5, -24, 0.02},
            {1, 5, 1, 8, -18, 0.08},
            {2, 0, -3, 2, -26, 0.06},
            {1, 0, -5, 1, -30, 0.14}
    };

    private static final Color INK = Color.web("#2B160E");
    private static final Color FIRE_DEEP = Color.web("#9A2014");
    private static final Color FIRE_RED = Color.web("#E23D1E");
    private static final Color FIRE_ORANGE = Color.web("#FF8828");
    private static final Color GOLD_MID = Color.web("#E8A838");
    private static final Color GOLD_HI = Color.web("#FFE07A");
    private static final Color CREAM = Color.web("#FFFBE0");
    private static final Color WAVE_SHADOW = Color.web("#3D2110");
    private static final Color STEAM_OUTLINE = Color.web("#2A4856");
    private static final Color STEAM_MID = Color.web("#D2F1F6");
    private static final Color STEAM_HI = Color.web("#FFFFFF");

    /** Lazily pre-rendered crisp pixel sprites: forging hammer angles, openwork golden relic crest & hard-edge steam clouds. */
    private static final class Sprites {
        static final int HAMMER_STEPS = 20; // -20..+76 deg
        static final double MIN_HAMMER_DEG = -20.0;
        static final double MAX_HAMMER_DEG = 76.0;
        static final Image[] HAMMER_FRAMES = buildHammerFrames();

        static final Image RELIC_CREST = buildOpenworkRelicCrest();
        static final Image[] STEAM_PUFFS = {
                buildCrispPixelSteam(9, 7),
                buildCrispPixelSteam(13, 10),
                buildCrispPixelSteam(17, 12)
        };

        private static Image[] buildHammerFrames() {
            var arr = new Image[HAMMER_STEPS];
            for (int i = 0; i < HAMMER_STEPS; i++) {
                double t = i / (double) (HAMMER_STEPS - 1);
                double deg = MIN_HAMMER_DEG + (MAX_HAMMER_DEG - MIN_HAMMER_DEG) * t;
                arr[i] = EventForgeArt.renderHammerSprite(Math.toRadians(deg));
            }
            return arr;
        }

        static Image hammerForDegrees(double deg) {
            double clamped = Math.clamp(deg, MIN_HAMMER_DEG, MAX_HAMMER_DEG);
            double u = (clamped - MIN_HAMMER_DEG) / (MAX_HAMMER_DEG - MIN_HAMMER_DEG);
            int idx = (int) Math.round(u * (HAMMER_STEPS - 1));
            return HAMMER_FRAMES[Math.clamp(idx, 0, HAMMER_STEPS - 1)];
        }

        private static WritableImage buildOpenworkRelicCrest() {
            final int w = 34, h = 30;
            final double cx = 16.5, cy = 14.5;
            int[][] buf = new int[h][w];
            for (int y = 1; y < h - 1; y++) {
                for (int x = 1; x < w - 1; x++) {
                    double dx = x - cx, dy = y - cy;
                    double r = Math.hypot(dx / 1.08, dy);
                    double ang = Math.atan2(dy, dx);
                    if (r < 10.4) continue;
                    double ray = Math.abs(Math.cos(ang * 6.0));
                    double outerR = 11.8 + 2.3 * ray * ray;
                    if (r <= outerR) {
                        if (r > outerR - 1.1 && ray > 0.72) buf[y][x] = 0xFFFFFCE0;
                        else if (dy < 0) buf[y][x] = 0xFFFFDC74;
                        else buf[y][x] = 0xFFD99534;
                    }
                }
            }
            var img = new WritableImage(w, h);
            PixelWriter px = img.getPixelWriter();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int c = buf[y][x];
                    if (c != 0) px.setArgb(x, y, c);
                    else if (hasNeighbor(buf, x, y, w, h)) px.setArgb(x, y, 0xFF3A2112);
                }
            }
            return img;
        }

        private static WritableImage buildCrispPixelSteam(int w, int h) {
            int[][] buf = new int[h][w];
            double cx = (w - 1) / 2.0, cy = (h - 1) / 2.0;
            double[][] lobes = {
                    {cx, cy - 0.6, w * 0.30, h * 0.38},
                    {cx - w * 0.23, cy + 0.8, w * 0.24, h * 0.30},
                    {cx + w * 0.23, cy + 0.5, w * 0.25, h * 0.30}
            };
            for (int y = 1; y < h - 1; y++) {
                for (int x = 1; x < w - 1; x++) {
                    boolean inside = false;
                    for (double[] l : lobes) {
                        double nx = (x - l[0]) / l[2];
                        double ny = (y - l[1]) / l[3];
                        if (nx * nx + ny * ny <= 1.0) { inside = true; break; }
                    }
                    if (!inside) continue;
                    if (y <= cy - 0.4) buf[y][x] = 0xFFFFFFFF;
                    else if (y <= cy + h * 0.16) buf[y][x] = 0xFFD8F4F8;
                    else buf[y][x] = 0xFF8EC2D2;
                }
            }
            var img = new WritableImage(w, h);
            PixelWriter px = img.getPixelWriter();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int c = buf[y][x];
                    if (c != 0) px.setArgb(x, y, c);
                    else if (hasNeighbor(buf, x, y, w, h)) px.setArgb(x, y, 0xFF2A4856);
                }
            }
            return img;
        }

        private static boolean hasNeighbor(int[][] buf, int x, int y, int w, int h) {
            return (x > 0 && buf[y][x - 1] != 0)
                    || (x + 1 < w && buf[y][x + 1] != 0)
                    || (y > 0 && buf[y - 1][x] != 0)
                    || (y + 1 < h && buf[y + 1][x] != 0);
        }
    }

    private final Group parent;
    private final Canvas canvas;
    private final GraphicsContext g;
    private double originX;
    private double originY;
    private double width;
    private double height;

    private final Point2D startPlayer;
    private final Supplier<Point2D> livePlayer;
    private final Point2D forgeBase;
    private final double worldSpriteLeft;
    private final double worldSpriteTop;
    private final Image firstIcon;
    private final Image secondIcon;
    private final Image resultIcon;
    private final Color firstColor;
    private final Color secondColor;
    private final Color resultColor;
    private final VisualOptions visuals;
    private final DoubleConsumer onStrike;
    private final Runnable onQuench;
    private final Consumer<Boolean> onOverlayProps;

    private double age;
    private int strikesFired;
    private boolean quenched;
    private boolean disposed;
    private boolean overlayPropsActive;

    ForgeAnvilFx(Group parent, Point2D startPlayer, Supplier<Point2D> livePlayer, Point2D forgeBase,
                 WeaponMod first, WeaponMod second, WeaponMod result, VisualOptions visuals,
                 DoubleConsumer onStrike, Runnable onQuench) {
        this(parent, startPlayer, livePlayer, forgeBase, first, second, result, visuals, onStrike, onQuench, null);
    }

    ForgeAnvilFx(Group parent, Point2D startPlayer, Supplier<Point2D> livePlayer, Point2D forgeBase,
                 WeaponMod first, WeaponMod second, WeaponMod result, VisualOptions visuals,
                 DoubleConsumer onStrike, Runnable onQuench, Consumer<Boolean> onOverlayProps) {
        this.parent = parent;
        this.forgeBase = finitePoint(forgeBase, Point2D.ZERO);
        this.startPlayer = finitePoint(startPlayer, this.forgeBase.add(-48, 34));
        this.livePlayer = livePlayer;
        this.worldSpriteLeft = this.forgeBase.getX() - EventForgeArt.WIDTH / 2.0;
        this.worldSpriteTop = this.forgeBase.getY() - EventForgeArt.HEIGHT + 6.0;
        this.firstIcon = first == null ? null : ModArt.icon(first);
        this.secondIcon = second == null ? null : ModArt.icon(second);
        this.resultIcon = result == null ? null : ModArt.icon(result);
        this.firstColor = first == null ? GOLD_HI : Color.web(first.theme.color);
        this.secondColor = second == null ? FIRE_ORANGE : Color.web(second.theme.color);
        this.resultColor = result == null ? GOLD_HI : Color.web(result.theme.color);
        this.visuals = visuals;
        this.onStrike = onStrike;
        this.onQuench = onQuench;
        this.onOverlayProps = onOverlayProps;

        double forgeMinX = Math.floor(this.forgeBase.getX() - 118);
        double forgeMaxX = Math.ceil(this.forgeBase.getX() + 118);
        double forgeMinY = Math.floor(this.forgeBase.getY() - 128);
        double forgeMaxY = Math.ceil(this.forgeBase.getY() + 76);

        double wantMinX = Math.min(forgeMinX, Math.floor(this.startPlayer.getX() - PLAYER_PAD));
        double wantMaxX = Math.max(forgeMaxX, Math.ceil(this.startPlayer.getX() + PLAYER_PAD));
        double wantMinY = Math.min(forgeMinY, Math.floor(this.startPlayer.getY() - PLAYER_PAD));
        double wantMaxY = Math.max(forgeMaxY, Math.ceil(this.startPlayer.getY() + PLAYER_PAD));

        if (wantMaxX - wantMinX <= MAX_CANVAS) {
            this.originX = wantMinX;
            this.width = Math.max(64.0, wantMaxX - wantMinX);
        } else {
            // Keep the forge monument strictly centered in bounds if startPlayer is >1024px away.
            this.width = MAX_CANVAS;
            this.originX = Math.clamp(wantMinX, forgeMaxX - MAX_CANVAS, forgeMinX);
        }
        if (wantMaxY - wantMinY <= MAX_CANVAS) {
            this.originY = wantMinY;
            this.height = Math.max(64.0, wantMaxY - wantMinY);
        } else {
            this.height = MAX_CANVAS;
            this.originY = Math.clamp(wantMinY, forgeMaxY - MAX_CANVAS, forgeMinY);
        }

        this.canvas = new Canvas(width, height);
        this.canvas.setMouseTransparent(true);
        this.canvas.setManaged(false);
        this.canvas.setTranslateX(originX);
        this.canvas.setTranslateY(originY);
        this.g = canvas.getGraphicsContext2D();
        this.g.setImageSmoothing(false);
        if (parent != null) parent.getChildren().add(canvas);
        renderAt(0.0);
    }

    Canvas view() { return canvas; }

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
            while (strikesFired < STRIKE_TIMES.length && age >= STRIKE_TIMES[strikesFired]) {
                double power = STRIKE_SHAKE[strikesFired++];
                if (onStrike != null) onStrike.accept(power);
                if (disposed) return false;
            }
            if (!quenched && age >= QUENCH_TIME) {
                quenched = true;
                overlayPropsActive = false;
                if (onQuench != null) onQuench.run();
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
        if (parent != null) parent.getChildren().remove(canvas);
        overlayPropsActive = false;
        if (!quenched) {
            quenched = true;
            if (onQuench != null) onQuench.run();
        }
    }

    private void syncOverlayProps(boolean active) {
        if (quenched || disposed) return;
        if (overlayPropsActive == active) return;
        overlayPropsActive = active;
        if (onOverlayProps != null) onOverlayProps.accept(active);
    }

    /** Direct render entry point for deterministic unit tests and preview captures. */
    void renderAt(double t) {
        double time = Double.isFinite(t) ? Math.clamp(t, 0.0, DURATION) : 0.0;
        if (time >= ACT3_END) {
            ensureCovers(currentPlayer());
        }
        g.clearRect(0, 0, width, height);

        boolean visible = hasVisibleChannels(visuals);
        if (time < QUENCH_TIME) {
            syncOverlayProps(visible);
        }
        if (!visible) return;

        double flash = channel(VisualOptions.Channel.FLASH);
        double light = channel(VisualOptions.Channel.LIGHT);
        double particles = channel(VisualOptions.Channel.PARTICLES);

        double sLeft = worldSpriteLeft - originX;
        double sTop = worldSpriteTop - originY;
        double hearthX = sLeft + EventForgeArt.HEARTH_X;
        double hearthY = sTop + EventForgeArt.HEARTH_Y;
        double anvilX = sLeft + EventForgeArt.ANVIL_X;
        double anvilY = sTop + EventForgeArt.ANVIL_Y;
        double barrelX = sLeft + EventForgeArt.BARREL_X;
        double barrelY = sTop + EventForgeArt.BARREL_Y;
        double chimneyX = sLeft + EventForgeArt.CHIMNEY_X;
        double chimneyY = sTop + EventForgeArt.CHIMNEY_Y;

        // 1. Dynamic left leather bellows (drawn while fixture uses FRAME_ONLY before QUENCH_TIME; pumps twice in Act 2).
        if (time < QUENCH_TIME) {
            boolean bellowsCompressed = (time >= 0.60 && time <= 0.72) || (time >= 0.80 && time <= 0.92);
            g.setGlobalAlpha(1.0);
            g.drawImage(EventForgeArt.bellowsSprite(bellowsCompressed),
                    Math.round(sLeft + EventForgeArt.BELLOWS_X), Math.round(sTop + EventForgeArt.BELLOWS_Y));
        }

        // 2. Act 1 (0.00-0.56s): Two sacrificed material WeaponMod icons soar into the hearth along braided fire ribbons.
        if (time < ACT1_END) {
            drawAct1MaterialFeeding(time / ACT1_END, hearthX, hearthY, light, particles);
        }

        // 3. Act 2 (0.48-1.02s): Bellows blast sparks, blazing inferno surging out of firebox, chimney cinders & ingot leap.
        if (time >= 0.48 && time < 1.02) {
            drawAct2SmeltingAndIngot(time, sLeft, sTop, hearthX, hearthY, anvilX, anvilY, chimneyX, chimneyY, flash, light, particles);
        }

        // 4. Act 3 (0.96-2.06s): White-hot ingot on anvil top, dramatic 3-hit blacksmith hammer swings, sparks & crisp steam!
        if (time >= ACT3_START && time < ACT3_END + 0.14) {
            drawAct3AnvilForging(time, anvilX, anvilY, barrelX, barrelY, flash, light, particles);
        } else if (time < QUENCH_TIME) {
            g.setGlobalAlpha(1.0);
            g.drawImage(Sprites.hammerForDegrees(-18.5), Math.round(anvilX - 15.0), Math.round(anvilY - 25.0));
        }

        // 5. Act 4 (1.92-2.45s): Seamless handoff from Act 3 relic peak (anvilX - 2, anvilY - 30) to live player!
        if (time >= ACT3_END) {
            drawAct4RelicDelivery((time - ACT3_END) / (DURATION - ACT3_END), anvilX - 2.0, anvilY - 30.0, flash, light, particles);
        }

        g.setGlobalAlpha(1.0);
    }

    private void drawAct1MaterialFeeding(double u, double hearthX, double hearthY, double light, double particles) {
        double sx = startPlayer.getX() - originX;
        double sy = startPlayer.getY() - originY;
        drawMaterialArc(u, sx - 6.0, sy - 4.0, (sx + hearthX) * 0.5 - 32.0, Math.min(sy, hearthY) - 44.0,
                hearthX - 3.0, hearthY - 2.0, firstIcon, firstColor, light, particles, 0);
        double u2 = Math.clamp((u - 0.05) / 0.95, 0.0, 1.0);
        drawMaterialArc(u2, sx + 6.0, sy - 2.0, (sx + hearthX) * 0.5 + 26.0, Math.min(sy, hearthY) - 34.0,
                hearthX + 3.0, hearthY - 2.0, secondIcon, secondColor, light, particles, 1);
    }

    private void drawMaterialArc(double u, double x0, double y0, double cx, double cy, double x1, double y1,
                                 Image icon, Color tint, double light, double particles, int seed) {
        double ease = smoothStep(u);
        double x = quad(x0, cx, x1, ease);
        double y = quad(y0, cy, y1, ease);

        if (particles > 1e-4) {
            drawBraidedFireRibbon(x0, y0, cx, cy, x1, y1, ease, 0.48, tint, particles, seed);
        }

        double scale = u > 0.80 ? Math.max(0.38, 1.0 - (u - 0.80) / 0.20 * 0.62) : 1.0;
        double drawSize = Math.max(6.0, Math.round(16.0 * scale));
        int ix = (int) Math.round(x - drawSize / 2.0);
        int iy = (int) Math.round(y - drawSize / 2.0);
        if (light > 1e-4) {
            int cxI = (int) Math.round(x);
            int cyI = (int) Math.round(y);
            int r = (int) Math.round(drawSize * 0.58);
            g.setFill(tint);
            g.setGlobalAlpha(Math.min(0.85, light * 0.85));
            g.fillRect(cxI - r - 2, cyI, (r + 2) * 2 + 1, 1);
            g.fillRect(cxI, cyI - r - 2, 1, (r + 2) * 2 + 1);
            g.setFill(CREAM);
            g.setGlobalAlpha(Math.min(0.90, light * 0.90));
            g.fillRect(cxI - r, cyI - 1, 2, 2);
            g.fillRect(cxI + r - 1, cyI - 1, 2, 2);
            g.fillRect(cxI - 1, cyI - r, 2, 2);
            g.fillRect(cxI - 1, cyI + r - 1, 2, 2);
        }
        if (icon != null) {
            g.setGlobalAlpha(1.0);
            g.drawImage(icon, ix, iy, drawSize, drawSize);
        }
    }

    /** Three-pass continuous hard-edge pixel comet ribbon so outlines never overwrite the luminous golden spine. */
    private void drawBraidedFireRibbon(double x0, double y0, double cx, double cy, double x1, double y1,
                                       double headU, double tailSpan, Color accent, double particles, int seed) {
        final int segs = 42;
        for (int i = segs; i >= 1; i--) {
            double frac = i / (double) segs;
            double tu = headU - frac * tailSpan;
            if (tu < 0.0) continue;
            double tx = quad(x0, cx, x1, tu);
            double ty = quad(y0, cy, y1, tu);
            int sz = frac < 0.35 ? 5 : frac < 0.68 ? 4 : 3;
            g.setFill(frac < 0.65 ? FIRE_DEEP : INK);
            g.setGlobalAlpha(Math.min(0.92, (1.0 - frac * 0.65) * particles));
            g.fillRect(Math.floor(tx - sz / 2.0 - 1.0), Math.floor(ty - sz / 2.0 - 1.0), sz + 2, sz + 2);
        }
        for (int i = segs; i >= 1; i--) {
            double frac = i / (double) segs;
            double tu = headU - frac * tailSpan;
            if (tu < 0.0) continue;
            double tx = quad(x0, cx, x1, tu);
            double ty = quad(y0, cy, y1, tu);
            int sz = frac < 0.35 ? 5 : frac < 0.68 ? 4 : 2;
            g.setFill(frac < 0.38 ? GOLD_HI : frac < 0.72 ? FIRE_ORANGE : FIRE_RED);
            g.setGlobalAlpha(Math.min(1.0, (1.0 - frac * 0.55) * particles));
            g.fillRect(Math.floor(tx - sz / 2.0), Math.floor(ty - sz / 2.0), sz, sz);
        }
        for (int i = segs; i >= 1; i--) {
            double frac = i / (double) segs;
            double tu = headU - frac * tailSpan;
            if (tu < 0.0) continue;
            double tx = quad(x0, cx, x1, tu);
            double ty = quad(y0, cy, y1, tu);
            double fade = Math.min(1.0, (1.0 - frac * 0.60) * particles);
            if (frac < 0.72) {
                int cSz = frac < 0.38 ? 3 : 2;
                g.setFill(frac < 0.32 ? CREAM : GOLD_HI);
                g.setGlobalAlpha(fade);
                g.fillRect(Math.floor(tx - cSz / 2.0), Math.floor(ty - cSz / 2.0), cSz, cSz);
            }
            double wave = Math.sin(tu * 28.0 + seed * 2.3) * (2.5 + 2.2 * frac);
            double bx = tx + wave;
            double by = ty - wave * 0.65;
            g.setFill(frac < 0.50 ? accent : GOLD_MID);
            g.setGlobalAlpha(fade * 0.95);
            g.fillRect(Math.floor(bx), Math.floor(by), frac < 0.55 ? 2 : 1, 2);
            if (i % 4 == 0) {
                double sx = tx + ((i * 11 + seed * 7) % 11) - 5.0;
                double sy = ty + ((i * 5) % 9) - 4.0;
                g.setFill(CREAM);
                g.setGlobalAlpha(fade);
                g.fillRect(Math.floor(sx), Math.floor(sy), 2, 1);
            }
        }
    }

    private void drawAct2SmeltingAndIngot(double t, double sLeft, double sTop,
                                          double hearthX, double hearthY, double anvilX, double anvilY,
                                          double chimneyX, double chimneyY,
                                          double flash, double light, double particles) {
        if (particles > 1e-4) {
            for (double pumpStart : PUMP_STARTS) {
                double pLocal = t - pumpStart;
                if (pLocal < 0.0 || pLocal > 0.20) continue;
                double pu = pLocal / 0.20;
                double nozzleX = sLeft + EventForgeArt.BELLOWS_X + 21.0;
                double nozzleY = sTop + EventForgeArt.BELLOWS_Y + 14.0;
                for (int i = 0; i < 8; i++) {
                    double px = nozzleX + pu * (12.0 + i * 2.6);
                    double py = nozzleY + (i - 3.5) * (1.1 + pu * 1.4);
                    g.setFill(i % 2 == 0 ? CREAM : GOLD_HI);
                    g.setGlobalAlpha((1.0 - pu) * particles);
                    g.fillRect(Math.floor(px), Math.floor(py), 3, 2);
                }
            }
        }

        if (t <= 1.00 && (light > 1e-4 || flash > 1e-4)) {
            double u = Math.clamp((t - 0.50) / 0.48, 0.0, 1.0);
            double pulse = Math.sin(u * Math.PI) * (0.85 + 0.15 * Math.sin(t * 28.0));
            double gain = Math.min(1.0, pulse * 1.15) * Math.max(light, flash);
            if (gain > 0.05) {
                for (int[] tg : INFERNO_TONGUES) {
                    int tall = (int) Math.round(tg[1] + tg[2] * pulse);
                    int baseR = tg[3];
                    for (int row = 0; row < tall; row++) {
                        double frac = row / (double) Math.max(1, tall);
                        int halfW = (int) Math.round(baseR * Math.pow(1.0 - frac, 0.65));
                        int sway = (int) Math.round(Math.sin(t * 24.0 + row * 0.45 + tg[0]) * 2.2 * frac);
                        int py = (int) Math.floor(hearthY + 6.0 - row);
                        double cx = hearthX + tg[0] + sway;
                        g.setFill(frac > 0.80 ? FIRE_DEEP : frac > 0.56 ? FIRE_RED : frac > 0.30 ? FIRE_ORANGE : GOLD_HI);
                        g.setGlobalAlpha(Math.min(1.0, gain));
                        g.fillRect(Math.floor(cx - halfW - 1), py, (halfW + 1) * 2 + 1, 1);
                        if (frac < 0.55 && halfW >= 2) {
                            int inner = Math.max(1, halfW - 2);
                            g.setFill(frac < 0.28 ? CREAM : GOLD_HI);
                            g.fillRect(Math.floor(cx - inner), py, inner * 2 + 1, 1);
                        }
                    }
                }
                if (particles > 1e-4) {
                    for (int i = 0; i < 14; i++) {
                        double ang = -Math.PI * 0.92 + (i / 13.0) * Math.PI * 0.84;
                        double dist = 10.0 + ((t * 48.0 + i * 7.0) % 24.0);
                        double ex = hearthX + Math.cos(ang) * dist;
                        double ey = hearthY + 2.0 + Math.sin(ang) * dist * 0.9;
                        g.setFill((i & 1) == 0 ? CREAM : GOLD_HI);
                        g.setGlobalAlpha(gain * particles);
                        g.fillRect(Math.floor(ex), Math.floor(ey), 2, 2);
                    }
                }
            }
        }

        if (particles > 1e-4 && t >= 0.54) {
            double cLocal = t - 0.54;
            for (int i = 0; i < 18; i++) {
                double delay = (i % 5) * 0.045;
                double ageC = cLocal - delay;
                double life = 0.44;
                if (ageC < 0.0 || ageC > life) continue;
                double cu = ageC / life;
                double cx = chimneyX + ((i - 8.5) * 1.45) + Math.sin(ageC * 10.0 + i) * 3.5;
                double cy = chimneyY - cu * (28.0 + (i % 3) * 7.0);
                g.setFill(INK);
                g.setGlobalAlpha((1.0 - cu) * 0.5 * particles);
                g.fillRect(Math.floor(cx) - 1, Math.floor(cy), 4, 3);
                g.setFill(cu < 0.35 ? CREAM : cu < 0.72 ? GOLD_HI : FIRE_ORANGE);
                g.setGlobalAlpha((1.0 - cu) * particles);
                g.fillRect(Math.floor(cx), Math.floor(cy), 2, 2);
            }
        }

        // Flying white-hot ingot cleanly hands off to Act 3 seated anvil ingot at exactly t = 1.02s (zero double-ingot!).
        if (t >= 0.84 && t < 1.02) {
            double iu = Math.clamp((t - 0.84) / 0.18, 0.0, 1.0);
            double ctrlX = (hearthX + anvilX) * 0.5 + 3.0;
            double ctrlY = Math.min(hearthY, anvilY) - 34.0;
            if (particles > 1e-4) {
                drawBraidedFireRibbon(hearthX, hearthY - 4.0, ctrlX, ctrlY, anvilX, anvilY - 2.0,
                        iu, 0.65, FIRE_ORANGE, particles, 3);
            }
            double ix = quad(hearthX, ctrlX, anvilX, iu);
            double iy = quad(hearthY - 4.0, ctrlY, anvilY - 2.0, iu);
            drawGlowingIngot(ix, iy, 1.0, light);
        }
    }

    private void drawAct3AnvilForging(double t, double anvilX, double anvilY, double barrelX, double barrelY,
                                      double flash, double light, double particles) {
        for (int s = 0; s < STRIKE_TIMES.length; s++) {
            double local = t - STRIKE_TIMES[s];
            if (local < 0.0 || local > 0.22 || t >= QUENCH_TIME + 0.08) continue;
            drawAnvilShockwave(anvilX, anvilY + 4.0, local / 0.22, 34.0 + s * 10.0, Math.max(light, particles * 0.85));
        }

        if (t >= 1.02 && t < QUENCH_TIME) {
            double heat = t < STRIKE_TIMES[2] ? 1.0 : Math.max(0.45, 1.0 - (t - STRIKE_TIMES[2]) / 0.12);
            drawGlowingIngot(anvilX, anvilY - 2.0, heat, light);
        }

        for (int s = 0; s < STRIKE_TIMES.length; s++) {
            double local = t - STRIKE_TIMES[s];
            if (local < 0.0) continue;
            if (flash > 1e-4 && local <= 0.14) {
                drawImpactStar(anvilX - 2.0, anvilY - 2.0, 1.0 - local / 0.14, 11.0 + s * 3.0, flash);
            }
        }

        // Smoothly interpolate hammer anchor from resting offset (-15) to strike offset (-11) over windup 1 (0.96..1.07s).
        if (t < QUENCH_TIME) {
            double hammerDeg = hammerSwingDegrees(t);
            double liftY = Math.max(0.0, hammerDeg) * 0.07;
            double blendX = t < 1.07 ? easeOut((t - ACT3_START) / (1.07 - ACT3_START)) : 1.0;
            double hammerOffX = -15.0 + 4.0 * blendX;
            if (particles > 1e-4 && isHammerDownswing(t)) {
                g.setFill(GOLD_HI);
                g.setGlobalAlpha(0.78 * particles);
                g.fillRect(Math.floor(anvilX - 5), Math.floor(anvilY - 19), 2, 7);
                g.setFill(CREAM);
                g.fillRect(Math.floor(anvilX - 2), Math.floor(anvilY - 17), 2, 8);
            }
            g.setGlobalAlpha(1.0);
            g.drawImage(Sprites.hammerForDegrees(hammerDeg),
                    Math.round(anvilX + hammerOffX), Math.round(anvilY - 25.0 - liftY));
        }

        for (int s = 0; s < STRIKE_TIMES.length; s++) {
            double local = t - STRIKE_TIMES[s];
            if (local < 0.0) continue;
            if (particles > 1e-4 && local <= 0.36 && t < QUENCH_TIME + 0.10) {
                drawAnvilSparks(anvilX - 1.0, anvilY - 3.0, local, 24 + s * 6, s, particles);
            }
        }

        if (t >= 1.62 && t <= 2.04 && (particles > 1e-4 || light > 1e-4)) {
            drawCrispQuenchSteam(anvilX, anvilY - 2.0, barrelX, barrelY - 2.0, (t - 1.62) / 0.42, Math.max(particles, light * 0.8));
        }

        if (t >= QUENCH_TIME && t < ACT3_END) {
            double ru = (t - QUENCH_TIME) / (ACT3_END - QUENCH_TIME);
            double rise = easeOut(Math.min(1.0, ru * 1.45));
            double rx = anvilX - 2.0;
            double ry = anvilY - 13.0 - 17.0 * rise + Math.sin(ru * Math.PI * 3.0) * 1.2 * (1.0 - ru);
            drawOpenworkForgedRelic(rx, ry, Math.min(1.0, ru * 3.5), flash, light);
        }
    }

    /** Dramatic rhythmic windup (+74 deg high overhead) -> fast slam (+4 deg on ingot) -> crisp upward rebound (+38 deg). */
    static double hammerSwingDegrees(double t) {
        for (int s = 0; s < STRIKE_TIMES.length; s++) {
            double hit = STRIKE_TIMES[s];
            double winStart = hit - 0.16;
            double winPeak = hit - 0.05;
            double recEnd = hit + 0.08;
            if (t >= winStart && t < winPeak) {
                double u = easeOut((t - winStart) / (winPeak - winStart));
                double startDeg = s == 0 ? -18.5 : 38.0;
                return startDeg + (74.0 - startDeg) * u;
            }
            if (t >= winPeak && t < hit) {
                double u = easeIn((t - winPeak) / (hit - winPeak));
                return 74.0 + (4.0 - 74.0) * u;
            }
            if (t >= hit && t < recEnd) {
                double u = easeOut((t - hit) / (recEnd - hit));
                return 4.0 + 34.0 * u;
            }
        }
        return t < STRIKE_TIMES[0] ? -18.5 : 34.0;
    }

    private static boolean isHammerDownswing(double t) {
        for (double hit : STRIKE_TIMES) {
            if (t >= hit - 0.055 && t <= hit + 0.015) return true;
        }
        return false;
    }

    private void drawGlowingIngot(double x, double y, double heat, double light) {
        int ix = (int) Math.round(x - 5.0);
        int iy = (int) Math.round(y - 2.0);
        g.setGlobalAlpha(1.0);
        if (light > 1e-4) {
            g.setFill(FIRE_ORANGE);
            g.setGlobalAlpha(Math.min(0.65, heat * light * 0.65));
            g.fillRect(ix - 2, iy - 2, 14, 9);
            g.setGlobalAlpha(1.0);
        }
        g.setFill(INK);
        g.fillRect(ix - 1, iy - 1, 12, 7);
        g.setFill(heat > 0.55 ? FIRE_ORANGE : FIRE_RED);
        g.fillRect(ix, iy, 10, 5);
        g.setFill(heat > 0.45 ? GOLD_HI : FIRE_ORANGE);
        g.fillRect(ix + 1, iy, 8, 4);
        if (heat > 0.55) {
            g.setFill(CREAM);
            g.fillRect(ix + 2, iy + 1, 6, 2);
        }
    }

    /** Three-pass dark-backed bronze-gold shockwave (6 GC state calls total; bright rim never muddied by shadow). */
    private void drawAnvilShockwave(double cx, double cy, double u, double maxRx, double gain) {
        if (gain <= 1e-4) return;
        double rx = 9.0 + (maxRx - 9.0) * easeOut(u);
        double ry = rx * 0.54;
        double fade = Math.pow(1.0 - u, 1.15) * gain;
        if (fade <= 0.04) return;
        int steps = Math.max(36, (int) Math.round(rx * 2.2));
        double stepAng = (Math.PI * 2.0) / steps;

        // Pass 1: Dark bronze contrast shadow backing.
        g.setFill(WAVE_SHADOW);
        g.setGlobalAlpha(Math.min(0.82, fade * 0.82));
        for (int i = 0; i < steps; i++) {
            double ang = i * stepAng;
            g.fillRect(Math.floor(cx + Math.cos(ang) * (rx - 2.5)),
                    Math.floor(cy + Math.sin(ang) * (ry - 1.5)) + 1.0, 3, 2);
        }
        // Pass 2: Warm golden-amber shock body.
        g.setFill(GOLD_MID);
        g.setGlobalAlpha(Math.min(1.0, fade * 0.95));
        for (int i = 0; i < steps; i++) {
            double ang = i * stepAng;
            g.fillRect(Math.floor(cx + Math.cos(ang) * (rx - 1.2)),
                    Math.floor(cy + Math.sin(ang) * (ry - 0.7)), 3, 2);
        }
        // Pass 3: Sunlit cream-gold leading rim on top.
        g.setFill(u < 0.50 ? CREAM : GOLD_HI);
        g.setGlobalAlpha(Math.min(1.0, fade));
        for (int i = 0; i < steps; i++) {
            double ang = i * stepAng;
            g.fillRect(Math.floor(cx + Math.cos(ang) * rx),
                    Math.floor(cy + Math.sin(ang) * ry), 2, 2);
        }
    }

    private void drawAnvilSparks(double sx, double sy, double local, int count, int strikeIdx, double particles) {
        double floorY = sy + 20.0;
        for (int i = 0; i < count; i++) {
            double life = 0.24 + (i % 5) * 0.032;
            if (local > life) continue;
            double u = local / life;
            double spread = -3.02 + (i / (double) Math.max(1, count - 1)) * 2.95 + Math.sin(i * 3.1 + strikeIdx) * 0.12;
            double speed = 34.0 + ((i * 31 + strikeIdx * 19) % 58);
            double x = sx + Math.cos(spread) * speed * local;
            double rawY = sy + Math.sin(spread) * speed * local + 115.0 * local * local;
            double y = rawY > floorY ? floorY - (rawY - floorY) * 0.42 : rawY;
            double alpha = Math.min(1.0, (1.0 - u * 0.85) * particles);

            if (local > 0.025) {
                double prev = local - 0.025;
                double tx = sx + Math.cos(spread) * speed * prev;
                double rawTy = sy + Math.sin(spread) * speed * prev + 115.0 * prev * prev;
                double ty = rawTy > floorY ? floorY - (rawTy - floorY) * 0.42 : rawTy;
                g.setFill(FIRE_RED);
                g.setGlobalAlpha(alpha * 0.78);
                g.fillRect(Math.floor(tx), Math.floor(ty), 2, 1);
            }
            int sz = (u < 0.55 && (i % 2 == 0)) ? 2 : 1;
            g.setFill(u < 0.30 ? CREAM : u < 0.65 ? GOLD_HI : FIRE_ORANGE);
            g.setGlobalAlpha(alpha);
            g.fillRect(Math.floor(x), Math.floor(y), sz, sz);
        }
    }

    private void drawCrispQuenchSteam(double anvilX, double anvilY, double barrelX, double barrelY, double u, double strength) {
        if (strength <= 0.05) return;
        g.setGlobalAlpha(1.0);
        for (double[] spec : QUENCH_PUFFS) {
            double delay = spec[5];
            double lu = (u - delay) / (1.0 - delay);
            if (lu < 0.0 || lu > 0.92) continue;
            double ease = easeOut(lu);
            int mode = (int) spec[0];
            double baseX = mode == 0 ? anvilX : mode == 1 ? barrelX : (anvilX + barrelX) * 0.5;
            double baseY = mode == 1 ? barrelY : anvilY;
            double x = baseX + spec[1] + spec[3] * ease;
            double y = baseY + spec[2] + spec[4] * ease;
            int sizeIdx = lu < 0.14 ? 0 : lu < 0.52 ? 2 : lu < 0.74 ? 1 : 0;
            Image puff = Sprites.STEAM_PUFFS[sizeIdx];
            g.drawImage(puff, Math.round(x - puff.getWidth() / 2.0), Math.round(y - puff.getHeight() / 2.0));
        }
        for (int i = 0; i < 6; i++) {
            double lu = Math.clamp((u - i * 0.05) / 0.65, 0.0, 1.0);
            if (lu <= 0.0 || lu >= 0.95) continue;
            double bx = barrelX - 6.0 + i * 2.8 + Math.sin(lu * 8.0 + i) * 2.0;
            double by = barrelY - 8.0 - lu * 24.0;
            g.setFill(STEAM_OUTLINE);
            g.fillRect(Math.floor(bx) - 1, Math.floor(by) - 1, 4, 4);
            g.setFill((i & 1) == 0 ? STEAM_HI : STEAM_MID);
            g.fillRect(Math.floor(bx), Math.floor(by), 2, 2);
        }
    }

    private void drawOpenworkForgedRelic(double cx, double cy, double alpha, double flash, double light) {
        double a = Math.clamp(alpha, 0.0, 1.0);
        if (a <= 0.02) return;
        if (light > 1e-4 || flash > 1e-4) {
            g.setGlobalAlpha(Math.min(1.0, a * Math.max(light, flash)));
            g.drawImage(Sprites.RELIC_CREST, Math.round(cx - 17.0), Math.round(cy - 15.0));
        }
        if (resultIcon != null) {
            g.setGlobalAlpha(a);
            g.drawImage(resultIcon, Math.round(cx - 8.0), Math.round(cy - 8.0), 16, 16);
        }
    }

    private void drawAct4RelicDelivery(double u, double startX, double startY,
                                       double flash, double light, double particles) {
        Point2D p = currentPlayer();
        double endX = p.getX() - originX;
        double endY = p.getY() - originY;
        double ctrlX = (startX + endX) * 0.5;
        double ctrlY = Math.min(startY, endY) - 36.0;

        if (u < 0.78) {
            double travel = smoothStep(u / 0.78);
            double x = quad(startX, ctrlX, endX, travel);
            double y = quad(startY, ctrlY, endY, travel);
            if (particles > 1e-4) {
                drawBraidedFireRibbon(startX, startY, ctrlX, ctrlY, endX, endY, travel, 0.55, resultColor, particles, 5);
            }
            drawOpenworkForgedRelic(x, y, 1.0, flash, light);
        } else {
            double bu = (u - 0.78) / 0.22;
            if (flash > 1e-4) {
                drawImpactStar(endX, endY, 1.0 - bu, 14.0, flash);
            }
            if (particles > 1e-4) {
                for (int i = 0; i < 14; i++) {
                    double ang = (i / 14.0) * Math.PI * 2.0;
                    double r = 5.0 + 24.0 * easeOut(bu);
                    g.setFill(INK);
                    g.setGlobalAlpha((1.0 - bu) * 0.65 * particles);
                    g.fillRect(Math.floor(endX + Math.cos(ang) * r) - 1, Math.floor(endY + Math.sin(ang) * r) - 1, 4, 4);
                    g.setFill((i & 1) == 0 ? GOLD_HI : resultColor);
                    g.setGlobalAlpha((1.0 - bu) * particles);
                    g.fillRect(Math.floor(endX + Math.cos(ang) * r), Math.floor(endY + Math.sin(ang) * r), 2, 2);
                }
            }
        }
    }

    private void drawImpactStar(double x, double y, double power, double maxLen, double flash) {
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
        g.fillRect(ix - 1, iy - 1, 3, 3);
    }

    private Point2D currentPlayer() {
        Point2D p = livePlayer == null ? null : livePlayer.get();
        return finitePoint(p, startPlayer);
    }

    /** Expands or slides the canvas window (capped at MAX_CANVAS) so the Act 4 target & burst always stay in-bounds. */
    private void ensureCovers(Point2D p) {
        double needMinX = Math.floor(p.getX() - PLAYER_PAD);
        double needMaxX = Math.ceil(p.getX() + PLAYER_PAD);
        double needMinY = Math.floor(p.getY() - PLAYER_PAD);
        double needMaxY = Math.ceil(p.getY() + PLAYER_PAD);
        if (needMinX >= originX && needMaxX <= originX + width
                && needMinY >= originY && needMaxY <= originY + height) return;

        double targetMinX = Math.min(originX, needMinX);
        double targetMaxX = Math.max(originX + width, needMaxX);
        double spanX = targetMaxX - targetMinX;
        double newW = Math.min(MAX_CANVAS, Math.ceil(spanX));
        double newOriginX = spanX <= MAX_CANVAS
                ? targetMinX
                : Math.clamp(originX, needMaxX - MAX_CANVAS, needMinX);

        double targetMinY = Math.min(originY, needMinY);
        double targetMaxY = Math.max(originY + height, needMaxY);
        double spanY = targetMaxY - targetMinY;
        double newH = Math.min(MAX_CANVAS, Math.ceil(spanY));
        double newOriginY = spanY <= MAX_CANVAS
                ? targetMinY
                : Math.clamp(originY, needMaxY - MAX_CANVAS, needMinY);

        if (newOriginX != originX || newOriginY != originY || newW != width || newH != height) {
            originX = newOriginX;
            originY = newOriginY;
            width = newW;
            height = newH;
            canvas.setWidth(width);
            canvas.setHeight(height);
            canvas.setTranslateX(originX);
            canvas.setTranslateY(originY);
            g.setImageSmoothing(false);
        }
    }

    private double channel(VisualOptions.Channel ch) {
        return visuals == null ? 1.0 : visuals.get(ch);
    }

    private static double quad(double a, double b, double c, double u) {
        double inv = 1.0 - u;
        return inv * inv * a + 2.0 * inv * u * b + u * u * c;
    }

    private static double easeOut(double u) {
        double c = Math.clamp(u, 0.0, 1.0);
        return 1.0 - (1.0 - c) * (1.0 - c);
    }

    private static double easeIn(double u) {
        double c = Math.clamp(u, 0.0, 1.0);
        return c * c;
    }

    private static double smoothStep(double u) {
        double c = Math.clamp(u, 0.0, 1.0);
        return c * c * (3.0 - 2.0 * c);
    }

    private static Point2D finitePoint(Point2D p, Point2D fallback) {
        if (p == null || !Double.isFinite(p.getX()) || !Double.isFinite(p.getY())) return fallback;
        return p;
    }
}
