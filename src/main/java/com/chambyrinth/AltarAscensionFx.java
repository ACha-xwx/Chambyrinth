package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

import java.util.function.Supplier;

/**
 * 4-act pure-pixel sacrificial ascension ceremony played in world coordinates when claiming an Old Furnace Altar:
 * 1) Blood-pact orb arcs from player into the floating altar crystal with a rich crimson ember comet (0.00-0.55s)
 * 2) Dais octagram rune ring blazes crimson->gold, motes spiral in, and the diamond crystal overcharges in place (0.55-1.05s)
 * 3) Sacred tapered pixel ascension spire erupts from the brass offering tray, raising the WeaponMod in a starlight halo (1.05-1.68s)
 * 4) Ascended relic arcs to the player with a luminous golden-theme comet stream and bursts into absorption stars (1.68-2.25s)
 */
final class AltarAscensionFx {
    static final double DURATION = 2.25;
    private static final double ACT1_END = 0.55;
    private static final double ACT2_END = 1.05;
    private static final double ACT3_END = 1.68;
    private static final double MAX_CANVAS = 1024.0;
    private static final double PLAYER_PAD = 36.0;
    private static final double STARBURST_MARGIN = 28.0;

    private static final Color INK = Color.web("#050A14");
    private static final Color BLOOD_DEEP = Color.web("#5C0B20");
    private static final Color BLOOD_DARK = Color.web("#9A1636");
    private static final Color BLOOD_RED = Color.web("#F43860");
    private static final Color BLOOD_HI = Color.web("#FFA8BC");
    private static final Color GOLD_DARK = Color.web("#B07020");
    private static final Color GOLD = Color.web("#E8AE42");
    private static final Color GOLD_HI = Color.web("#FFE88C");
    private static final Color WHITE = Color.web("#FFFFFF");

    private final Group parent;
    private final Canvas canvas;
    private final GraphicsContext g;
    private double originX;
    private double originY;
    private double width;
    private double height;
    private final Point2D startPlayer;
    private final Supplier<Point2D> livePlayer;
    private final Point2D altarBase;
    private final Point2D altarFocus;
    private final Image modIcon;
    private final Color themeColor;
    private final Color themeLight;
    private final VisualOptions visuals;
    private final Runnable onAscend;

    private double age;
    private boolean ascended;
    private boolean disposed;

    AltarAscensionFx(Group parent, Point2D startPlayer, Supplier<Point2D> livePlayer,
                     Point2D altarCenter, WeaponMod mod, VisualOptions visuals, Runnable onAscend) {
        this.parent = parent;
        this.altarBase = finitePoint(altarCenter, Point2D.ZERO);
        this.startPlayer = finitePoint(startPlayer, this.altarBase.add(-48, 32));
        this.livePlayer = livePlayer;
        // altarCenter = (altar.x, altar.y - 12) => sprite y_local = 40 (center of octagonal dais).
        // altarFocus  = altarCenter + (0, -28) => sprite y_local = 12 (dead center of floating Blood-Pact Crystal).
        // Brass offering tray sits at fy + 11  => sprite y_local = 23.
        this.altarFocus = this.altarBase.add(0, -28);
        this.modIcon = mod == null ? null : ModArt.icon(mod);
        this.themeColor = mod == null ? GOLD_HI : Color.web(mod.theme.color);
        this.themeLight = themeColor.interpolate(WHITE, 0.50);
        this.visuals = visuals;
        this.onAscend = onAscend;

        double minX = Math.min(this.startPlayer.getX(), this.altarBase.getX()) - 112;
        double maxX = Math.max(this.startPlayer.getX(), this.altarBase.getX()) + 112;
        double minY = Math.min(this.startPlayer.getY(), this.altarBase.getY()) - 156;
        double maxY = Math.max(this.startPlayer.getY(), this.altarBase.getY()) + 96;
        this.originX = Math.floor(minX);
        this.originY = Math.floor(minY);
        this.width = Math.clamp(Math.ceil(maxX - originX), 64.0, MAX_CANVAS);
        this.height = Math.clamp(Math.ceil(maxY - originY), 64.0, MAX_CANVAS);

        this.canvas = new Canvas(width, height);
        this.canvas.setMouseTransparent(true);
        this.canvas.setManaged(false);
        this.canvas.setTranslateX(originX);
        this.canvas.setTranslateY(originY);
        this.g = canvas.getGraphicsContext2D();
        this.g.setImageSmoothing(false);
        if (parent != null) parent.getChildren().add(canvas);
        renderAt(0);
    }

    Canvas view() { return canvas; }

    boolean advance(double dt) {
        if (disposed) return false;
        if (!Double.isFinite(dt)) return true;
        if (dt > 0.0) age += dt;
        if (age >= ACT2_END && !ascended) {
            ascended = true;
            if (onAscend != null) onAscend.run();
        }
        if (age >= DURATION) {
            dispose();
            return false;
        }
        renderAt(age);
        return true;
    }

    void dispose() {
        if (disposed) return;
        disposed = true;
        if (parent != null) parent.getChildren().remove(canvas);
        if (!ascended) {
            ascended = true;
            if (onAscend != null) onAscend.run();
        }
    }

    private void ensureCoverage(Point2D p) {
        double targetMinX = Math.min(originX, Math.floor(p.getX() - PLAYER_PAD));
        double targetMaxX = Math.max(originX + width, Math.ceil(p.getX() + PLAYER_PAD));
        double targetMinY = Math.min(originY, Math.floor(p.getY() - PLAYER_PAD));
        double targetMaxY = Math.max(originY + height, Math.ceil(p.getY() + PLAYER_PAD));
        double newW = Math.min(MAX_CANVAS, Math.max(64.0, targetMaxX - targetMinX));
        double newH = Math.min(MAX_CANVAS, Math.max(64.0, targetMaxY - targetMinY));
        double newOx = targetMaxX - targetMinX <= MAX_CANVAS ? targetMinX : originX;
        double newOy = targetMaxY - targetMinY <= MAX_CANVAS ? targetMinY : originY;
        if (newOx != originX || newOy != originY || newW != width || newH != height) {
            originX = newOx;
            originY = newOy;
            width = newW;
            height = newH;
            canvas.setWidth(width);
            canvas.setHeight(height);
            canvas.setTranslateX(originX);
            canvas.setTranslateY(originY);
        }
    }

    private static Point2D finitePoint(Point2D p, Point2D fallback) {
        return p != null && Double.isFinite(p.getX()) && Double.isFinite(p.getY()) ? p : fallback;
    }

    /** Deterministic pixel frame at elapsed seconds (used both live and in tests / preview GIFs). */
    void renderAt(double seconds) {
        double t = Double.isFinite(seconds) ? Math.clamp(seconds, 0.0, DURATION) : 0.0;
        Point2D curPlayer = finitePoint(livePlayer == null ? null : livePlayer.get(), startPlayer);
        ensureCoverage(curPlayer);
        g.clearRect(0, 0, width, height);

        double flash = visuals == null ? 1.0 : visuals.get(VisualOptions.Channel.FLASH);
        double particles = visuals == null ? 1.0 : visuals.get(VisualOptions.Channel.PARTICLES);
        double light = visuals == null ? 1.0 : visuals.get(VisualOptions.Channel.LIGHT);

        double ax = altarBase.getX() - originX;
        double ay = altarBase.getY() - originY;
        double fx = altarFocus.getX() - originX;
        double fy = altarFocus.getY() - originY;
        double bowlY = fy + 11.0;

        double px0 = startPlayer.getX() - originX;
        double py0 = startPlayer.getY() - originY;
        double padX = Math.min(STARBURST_MARGIN, width / 2.0 - 1.0);
        double padY = Math.min(STARBURST_MARGIN, height / 2.0 - 1.0);
        double pxNow = Math.clamp(curPlayer.getX() - originX, padX, width - padX);
        double pyNow = Math.clamp(curPlayer.getY() - originY, padY, height - padY);

        // Act 1 (0.00 -> 0.55s): Blood essence orb released from player arcs directly into the floating crystal.
        if (t < ACT1_END) {
            double u = t / ACT1_END;
            if (flash > 0 && u < 0.48) {
                double pu = u / 0.48;
                drawPixelRing(px0, py0, 5 + pu * 15, 3 + pu * 7, BLOOD_RED, (1.0 - pu) * 0.90 * flash);
                if (pu < 0.6) {
                    drawPixelRing(px0, py0, 3 + pu * 10, 2 + pu * 5, GOLD_HI, (1.0 - pu / 0.6) * 0.72 * flash);
                }
            }
            double wake = Math.max(0.0, (u - 0.25) / 0.75);
            if (wake > 0 && light > 0) drawRunicDaisCircle(ax, ay - 1, 19.5, wake * 0.88 * light, t, BLOOD_DARK, BLOOD_RED, BLOOD_HI);
            drawBloodArc(px0, py0, fx, fy, u, particles);
        }

        // Act 2 (0.55 -> 1.05s): Crystal overcharges crimson->gold in place, dais runes blaze & motes converge.
        if (t >= ACT1_END && t < ACT2_END) {
            double u = (t - ACT1_END) / (ACT2_END - ACT1_END);
            Color ringDeep = BLOOD_DARK.interpolate(GOLD_DARK, u * 0.85);
            Color ringMid = BLOOD_RED.interpolate(GOLD, u * 0.90);
            Color ringHi = BLOOD_HI.interpolate(GOLD_HI, u);
            if (light > 0) drawRunicDaisCircle(ax, ay - 1, 20.0, 0.94 * light, t, ringDeep, ringMid, ringHi);

            // Faceted diamond impact pulse centered directly on the floating crystal.
            if (flash > 0 && u < 0.36) {
                double iu = u / 0.36;
                drawDiamondRing(fx, fy, 6 + iu * 12, BLOOD_HI.interpolate(GOLD_HI, iu), (1.0 - iu) * 0.92 * flash);
            }

            // Inward-spiralling crimson/gold pixel motes converging into the crystal.
            int count = particles > 0 ? Math.max(1, (int) Math.round(14 * particles)) : 0;
            for (int i = 0; i < count; i++) {
                double ang = (i * Math.PI * 2.0 / count) + u * 4.2;
                double dist = (1.0 - u * u) * 28.0 + 4.0;
                double distTail = dist + 4.5 * (1.0 - u * 0.4);
                int mx = snap(fx + Math.cos(ang) * dist);
                int my = snap(fy + Math.sin(ang) * dist * 0.56);
                int tx = snap(fx + Math.cos(ang - 0.16) * distTail);
                int ty = snap(fy + Math.sin(ang - 0.16) * distTail * 0.56);
                Color mc = i % 3 == 0 ? GOLD_HI : i % 3 == 1 ? BLOOD_RED : BLOOD_HI;
                double alpha = Math.min(1.0, (0.48 + u * 0.52) * particles);
                g.setFill(Color.color(mc.getRed(), mc.getGreen(), mc.getBlue(), alpha * 0.58));
                g.fillRect(tx, ty, 2, 2);
                g.setFill(Color.color(mc.getRed(), mc.getGreen(), mc.getBlue(), alpha));
                g.fillRect(mx, my, 2, 2);
            }

            // In-place faceted crimson->gold resonance hugging the floating crystal at (fx, fy).
            drawCrystalOvercharge(fx, fy, u, flash, light);
        }

        // Act 3 (1.05 -> 1.68s): Tapered sacred pixel ascension spire erupts from the brass offering tray!
        if (t >= ACT2_END && t < ACT3_END) {
            double u = (t - ACT2_END) / (ACT3_END - ACT2_END);
            double ease = 1.0 - Math.pow(1.0 - Math.min(1.0, u * 2.3), 3);

            // Illuminated dais rune circle shifts to sanctified gold & theme accent.
            if (light > 0) drawRunicDaisCircle(ax, ay - 1, 20.5, (1.0 - u * 0.30) * light, t, GOLD_DARK, themeColor, GOLD_HI);

            // Twin expanding elliptical pixel shockwaves across the stone dais on eruption.
            if (flash > 0 && u < 0.55) {
                double su = u / 0.55;
                drawPixelRing(ax, ay - 1, 10 + su * 24, 3 + su * 7.5, GOLD_HI, (1.0 - su) * 0.92 * flash);
                if (u > 0.08) {
                    double su2 = (u - 0.08) / 0.47;
                    drawPixelRing(ax, ay - 1, 8 + su2 * 20, 2.5 + su2 * 6.5, themeLight, (1.0 - su2) * 0.85 * flash);
                }
            }

            // Organic tapered ascension spire rising cleanly out of the brass offering bowl and dissolving well inside frame.
            if (light > 0) {
                double pillarFade = u < 0.72 ? 1.0 : 1.0 - (u - 0.72) / 0.28;
                int halfW = Math.max(5, (int) Math.round((10 + 2 * Math.sin(u * 16)) * pillarFade));
                int spireH = (int) Math.round(90 * ease);
                drawAscensionSpire(ax, bowlY, halfW, spireH, u, pillarFade * light);
            }

            // Rising golden/theme pixel embers & star motes floating above the spire tips.
            if (particles > 0) {
                for (int i = 0; i < 16; i++) {
                    double cycle = (u * 1.55 + i * 0.095) % 1.0;
                    double spread = (1.0 - cycle * 0.45) * (5 + (i % 3) * 4);
                    int sx = snap(ax + Math.sin(i * 2.3 + u * 5.2) * spread);
                    int sy = snap(bowlY - 2 - cycle * 96);
                    double a = Math.sin(cycle * Math.PI) * particles;
                    if (a > 0.14) {
                        Color c = i % 3 == 0 ? WHITE : i % 3 == 1 ? GOLD_HI : themeLight;
                        g.setFill(Color.color(c.getRed(), c.getGreen(), c.getBlue(), a));
                        g.fillRect(sx, sy, i % 4 == 0 ? 2 : 1, i % 2 == 0 ? 3 : 2);
                    }
                }
            }

            // Newly ascended WeaponMod rises directly above the offering tray in its celestial starlight halo.
            double relicY = bowlY - 12 - ease * 26;
            drawAscendedRelic(fx, relicY, t, 1.0, flash, light);
        }

        // Act 4 (1.68 -> 2.25s): Ascended relic arcs to player with vivid golden-theme comet ribbon & absorption starburst.
        if (t >= ACT3_END) {
            double u = (t - ACT3_END) / (DURATION - ACT3_END);
            double startX = fx, startY = bowlY - 38;

            // Delicate fading star dust at launch crest (zero wireframe box!).
            if (particles > 0 && u < 0.34) {
                double lu = u / 0.34;
                for (int i = 0; i < 6; i++) {
                    double ang = i * Math.PI / 3.0 + 0.4;
                    int sx = snap(startX + Math.cos(ang) * (4 + lu * 12));
                    int sy = snap(startY + Math.sin(ang) * (3 + lu * 9));
                    g.setFill(Color.color(GOLD_HI.getRed(), GOLD_HI.getGreen(), GOLD_HI.getBlue(), (1.0 - lu) * 0.85 * particles));
                    g.fillRect(sx, sy, 2, 2);
                }
            }

            if (u < 0.66) {
                double f = u / 0.66;
                double ease = f * f * (3 - 2 * f);
                double rx = startX + (pxNow - startX) * ease;
                double ry = startY + (pyNow - startY) * ease - Math.sin(f * Math.PI) * 20;

                // Continuous high-contrast golden + theme pixel comet ribbon tracing from altar crest to flying relic.
                if (particles > 0) {
                    int steps = 28;
                    for (int k = steps; k >= 1; k--) {
                        double kf = Math.max(0.0, f - k * 0.018);
                        if (kf <= 0.001) continue;
                        double ke = kf * kf * (3 - 2 * kf);
                        double tx = startX + (pxNow - startX) * ke;
                        double ty = startY + (pyNow - startY) * ke - Math.sin(kf * Math.PI) * 20;
                        double frac = 1.0 - (k / (double) (steps + 1));
                        double a = Math.pow(frac, 0.72) * 0.96 * particles;
                        // Warm golden outer glow + luminous core so comet pops brightly against green grass.
                        int outerSz = frac > 0.65 ? 5 : frac > 0.32 ? 4 : 3;
                        Color outerC = frac > 0.55 ? GOLD : themeColor;
                        g.setFill(Color.color(outerC.getRed(), outerC.getGreen(), outerC.getBlue(), a * 0.58));
                        g.fillRect(snap(tx) - outerSz / 2, snap(ty) - outerSz / 2, outerSz, outerSz);
                        int coreSz = frac > 0.6 ? 3 : 2;
                        Color coreC = frac > 0.72 ? WHITE : GOLD_HI;
                        g.setFill(Color.color(coreC.getRed(), coreC.getGreen(), coreC.getBlue(), a));
                        g.fillRect(snap(tx) - coreSz / 2, snap(ty) - coreSz / 2, coreSz, coreSz);
                        if (k % 5 == 0) {
                            int ox = snap(tx + Math.sin(k * 2.1 + t * 9) * 5.5);
                            int oy = snap(ty + Math.cos(k * 1.7 + t * 7) * 4.5);
                            g.setFill(Color.color(GOLD_HI.getRed(), GOLD_HI.getGreen(), GOLD_HI.getBlue(), a * 0.9));
                            g.fillRect(ox - 1, oy, 3, 1);
                            g.fillRect(ox, oy - 1, 1, 3);
                        }
                    }
                }
                drawAscendedRelic(rx, ry, t, 1.0 - 0.12 * f, flash, light);
            } else {
                // Hero absorption starburst on arrival.
                double bu = (u - 0.66) / 0.34;
                if (flash > 0) {
                    drawPixelRing(pxNow, pyNow, 6 + bu * 22, 4 + bu * 11, GOLD_HI, (1.0 - bu) * 0.92 * flash);
                }
                if (particles > 0) {
                    for (int i = 0; i < 10; i++) {
                        double ang = i * Math.PI / 5.0 + 0.25;
                        int sx = snap(pxNow + Math.cos(ang) * (5 + bu * 24));
                        int sy = snap(pyNow + Math.sin(ang) * (4 + bu * 19));
                        double a = (1.0 - bu) * particles;
                        Color c = i % 3 == 0 ? WHITE : i % 3 == 1 ? GOLD_HI : themeLight;
                        g.setFill(Color.color(c.getRed(), c.getGreen(), c.getBlue(), a));
                        g.fillRect(sx - 2, sy, 5, 1);
                        g.fillRect(sx, sy - 2, 1, 5);
                    }
                }
            }
            // Quiet fading sanctified gold afterglow on the dais.
            if (light > 0) drawRunicDaisCircle(ax, ay - 1, 20.0, Math.max(0.0, (1.0 - u) * 0.42 * light), t, GOLD_DARK, GOLD, GOLD_HI);
        }
    }

    private void drawBloodArc(double x0, double y0, double x1, double y1, double u, double particles) {
        double ease = u * u * (3 - 2 * u);
        double bx = x0 + (x1 - x0) * ease;
        double by = y0 + (y1 - y0) * ease - Math.sin(u * Math.PI) * 26;

        // Dense luminous crimson-gold pixel comet stream popping cleanly over meadow turf.
        if (particles > 0) {
            int steps = 28;
            for (int k = steps; k >= 1; k--) {
                double ku = Math.max(0.0, u - k * 0.016);
                if (ku <= 0.001) continue;
                double ke = ku * ku * (3 - 2 * ku);
                double tx = x0 + (x1 - x0) * ke;
                double ty = y0 + (y1 - y0) * ke - Math.sin(ku * Math.PI) * 26;
                double frac = 1.0 - k / (double) (steps + 1);
                double a = Math.pow(frac, 0.72) * 0.96 * particles;
                // Dark crimson silhouette backdrop gives strong contrast against mid-tone grass.
                int bgSz = frac > 0.55 ? 5 : frac > 0.28 ? 4 : 3;
                g.setFill(Color.color(BLOOD_DEEP.getRed(), BLOOD_DEEP.getGreen(), BLOOD_DEEP.getBlue(), a * 0.65));
                g.fillRect(snap(tx) - bgSz / 2, snap(ty) - bgSz / 2, bgSz, bgSz);
                int coreSz = frac > 0.65 ? 3 : 2;
                Color coreC = frac > 0.78 ? GOLD_HI : frac > 0.48 ? BLOOD_HI : BLOOD_RED;
                g.setFill(Color.color(coreC.getRed(), coreC.getGreen(), coreC.getBlue(), a));
                g.fillRect(snap(tx) - coreSz / 2, snap(ty) - coreSz / 2, coreSz, coreSz);
                if (k % 5 == 0) {
                    int ex = snap(tx + Math.sin(k * 2.5 + u * 9) * 5);
                    int ey = snap(ty + Math.cos(k * 2.0 + u * 7) * 4);
                    Color ec = k % 10 == 0 ? GOLD_HI : BLOOD_HI;
                    g.setFill(Color.color(ec.getRed(), ec.getGreen(), ec.getBlue(), a * 0.92));
                    g.fillRect(ex, ey, 2, 2);
                }
            }
        }
        // Faceted glowing crimson blood-pact orb with golden star glints.
        int cx = snap(bx), cy = snap(by);
        drawFilledDiamond(cx, cy, 5, INK, 0.92);
        drawFilledDiamond(cx, cy, 4, BLOOD_DARK, 1.0);
        drawFilledDiamond(cx, cy, 3, BLOOD_RED, 1.0);
        drawFilledDiamond(cx, cy - 1, 2, BLOOD_HI, 1.0);
        g.setFill(WHITE);
        g.fillRect(cx - 1, cy - 2, 2, 2);
        g.setFill(GOLD_HI);
        g.fillRect(cx - 6, cy, 2, 1);
        g.fillRect(cx + 5, cy, 2, 1);
        g.fillRect(cx, cy - 6, 1, 2);
        g.fillRect(cx, cy + 5, 1, 2);
    }

    /**
     * Fits strictly onto the upper octagonal stone dais surface (rx <= 20.5, ry <= 5.6),
     * centered on sprite (32, 39) and depth-masked behind the central stone pedestal.
     */
    private void drawRunicDaisCircle(double cx, double cy, double rx, double alpha, double t,
                                     Color deep, Color main, Color accent) {
        if (alpha <= 0.02) return;
        double ry = rx * 0.27;
        int steps = 48;
        for (int i = 0; i < steps; i++) {
            double ang = t * 1.8 + i * (Math.PI * 2.0 / steps);
            double sin = Math.sin(ang);
            double dx = Math.cos(ang) * rx;
            double dy = sin * ry;
            // Depth-mask rear arc behind the central pedestal waist & offering slab.
            if (sin < -0.10 && Math.abs(dx) < 8.5) continue;
            int x = snap(cx + dx);
            int y = snap(cy + dy);
            Color c = (i % 6 == 0) ? accent : (i % 2 == 0) ? main : deep;
            g.setFill(Color.color(c.getRed(), c.getGreen(), c.getBlue(), Math.clamp(alpha * (sin > 0 ? 1.0 : 0.78), 0, 1)));
            g.fillRect(x, y, i % 6 == 0 ? 2 : 1, i % 6 == 0 ? 2 : 1);
        }
        // Inner counter-rotating cardinal rune glyphs strictly inside the dais top.
        for (int i = 0; i < 8; i++) {
            double ang = -t * 1.5 + i * (Math.PI / 4.0);
            double dx = Math.cos(ang) * (rx * 0.70);
            double dy = Math.sin(ang) * (ry * 0.70);
            if (Math.sin(ang) < 0 && Math.abs(dx) < 7.0) continue;
            int x = snap(cx + dx);
            int y = snap(cy + dy);
            g.setFill(Color.color(accent.getRed(), accent.getGreen(), accent.getBlue(), Math.clamp(alpha * 0.92, 0, 1)));
            g.fillRect(x, y, 2, 2);
        }
    }

    /** Preserves the sharp diamond crystal silhouette right at (fx, fy) while pulsing crimson -> blazing gold -> white cross-flare. */
    private void drawCrystalOvercharge(double cx, double cy, double u, double flash, double light) {
        double glowStrength = Math.max(flash, light);
        if (glowStrength <= 0.02) return;
        int x = snap(cx), y = snap(cy);
        Color outer = BLOOD_RED.interpolate(GOLD, u);
        Color inner = BLOOD_HI.interpolate(GOLD_HI, u);
        // Faceted diamond halo hugging the exact 12x12 floating crystal silhouette.
        drawFilledDiamond(x, y, 6, outer, (0.35 + 0.48 * u) * glowStrength);
        drawFilledDiamond(x, y, 4, inner, (0.58 + 0.38 * u) * glowStrength);
        drawFilledDiamond(x, y, 2, WHITE, (0.55 + 0.45 * u) * glowStrength);

        if (flash > 0 && u > 0.38) {
            double fu = (u - 0.38) / 0.62;
            int armH = 4 + (int) Math.round(fu * 14);
            int armV = 4 + (int) Math.round(fu * 12);
            g.setFill(Color.color(GOLD_HI.getRed(), GOLD_HI.getGreen(), GOLD_HI.getBlue(), fu * 0.88 * flash));
            g.fillRect(x - armH, y, armH * 2 + 1, 1);
            g.fillRect(x, y - armV, 1, armV * 2 + 1);
            g.setFill(Color.color(1, 1, 1, fu * 0.96 * flash));
            g.fillRect(x - armH / 2, y, armH + 1, 1);
            g.fillRect(x, y - armV / 2, 1, armV + 1);
        }
    }

    /**
     * Organic tapered pixel ascension spire rising directly from the brass offering tray (zero flat top/bottom cuts!):
     * - Curved luminous cradle nested inside the brass offering bowl;
     * - Tapered 3-layer energy shaft dissolving vertically into feathery staggered light needles well inside frame;
     * - Rising vertical gold streaming filaments + 3 gliding elliptical ascension rings.
     */
    private void drawAscensionSpire(double cx, double bowlY, int baseHalfW, int spireH, double u, double alpha) {
        if (spireH < 10 || alpha <= 0.02) return;
        int x = snap(cx), by = snap(bowlY);

        // 1. Curved luminous cradle nested cleanly inside the 16px brass offering bowl (no harsh wide bottom bar).
        for (int row = 0; row < 5; row++) {
            int ry = by + 1 - row;
            int rw = Math.max(4, (baseHalfW - 1) - (row == 0 ? 3 : row == 4 ? 1 : 0));
            double ra = (row <= 2 ? 0.78 : 0.56) * alpha;
            g.setFill(Color.color(GOLD_HI.getRed(), GOLD_HI.getGreen(), GOLD_HI.getBlue(), Math.clamp(ra, 0, 1)));
            g.fillRect(x - rw, ry, rw * 2, 1);
            int coreW = Math.max(2, rw - 3);
            g.setFill(Color.color(1, 1, 1, Math.clamp(ra * 1.1, 0, 1)));
            g.fillRect(x - coreW, ry, coreW * 2, 1);
        }

        // 2. Row-by-row tapered 3-layer pixel energy spire fading smoothly to 0 alpha at the upper spire needles.
        for (int h = 2; h < spireH; h += 2) {
            double frac = h / (double) spireH; // 0 at bowl -> 1 at sky tip
            double fade = frac < 0.55 ? 1.0 : Math.pow(Math.max(0.0, 1.0 - (frac - 0.55) / 0.45), 1.35);
            if (fade <= 0.03) continue;
            int ry = by - h;
            int jitter = (int) Math.round(Math.sin(h * 0.24 - u * 18.0));

            // Outer theme energy veil with soft organic taper & pixel-stepped breathing edge.
            int outerW = Math.max(2, (int) Math.round(baseHalfW * (1.0 - 0.62 * frac)) + (frac < 0.7 ? jitter / 2 : 0));
            g.setFill(Color.color(themeColor.getRed(), themeColor.getGreen(), themeColor.getBlue(),
                    Math.clamp(0.42 * fade * alpha, 0, 1)));
            g.fillRect(x - outerW, ry, outerW * 2, 2);
            // Feathery dithered 1px outer pixel shimmer on alternating rows (eliminates straight hard edges).
            if ((h / 2) % 2 == 0 && frac < 0.80) {
                g.setFill(Color.color(themeLight.getRed(), themeLight.getGreen(), themeLight.getBlue(),
                        Math.clamp(0.28 * fade * alpha, 0, 1)));
                g.fillRect(x - outerW - 1, ry, 1, 2);
                g.fillRect(x + outerW, ry, 1, 2);
            }

            // Mid warm golden luminous inner stream.
            int goldW = Math.max(1, (int) Math.round(baseHalfW * 0.62 * (1.0 - 0.72 * frac)));
            g.setFill(Color.color(GOLD_HI.getRed(), GOLD_HI.getGreen(), GOLD_HI.getBlue(),
                    Math.clamp(0.68 * fade * alpha, 0, 1)));
            g.fillRect(x - goldW, ry, goldW * 2, 2);

            // Blazing white axial core filament.
            if (frac < 0.82) {
                int coreW = frac < 0.45 ? 2 : 1;
                g.setFill(Color.color(1, 1, 1, Math.clamp(0.95 * fade * alpha, 0, 1)));
                g.fillRect(x - coreW, ry, coreW * 2, 2);
            }
        }

        // 3. Staggered pixel light needles streaming upward from the dissolving upper spire crown.
        for (int i = -3; i <= 3; i++) {
            double distNorm = Math.abs(i) / 3.5;
            int nx = x + i * 2;
            int tipStart = by - (int) Math.round(spireH * (0.64 - distNorm * 0.16));
            int len = 10 + (int) Math.round((1.0 - distNorm) * 16 + 4 * Math.sin(i * 2.1 + u * 14));
            Color nc = i == 0 ? WHITE : (Math.abs(i) == 1 ? GOLD_HI : themeLight);
            for (int seg = 0; seg < 3; seg++) {
                int segLen = Math.max(2, len / 3);
                double sa = (1.0 - seg * 0.30) * 0.72 * alpha;
                g.setFill(Color.color(nc.getRed(), nc.getGreen(), nc.getBlue(), Math.clamp(sa, 0, 1)));
                g.fillRect(nx, tipStart - (seg + 1) * segLen, 1, segLen);
            }
        }

        // 4. Rapidly rising vertical pixel streaming filaments inside the column.
        for (int i = 0; i < 10; i++) {
            double cycle = (u * 2.2 + i * 0.11) % 1.0;
            int fxOff = (int) Math.round(((i - 4.5) / 4.5) * (baseHalfW - 2) * (1.0 - cycle * 0.55));
            int fyPos = by - 4 - (int) Math.round(cycle * (spireH - 10));
            int len = 5 + (i % 3) * 3;
            double fa = Math.sin(cycle * Math.PI) * 0.92 * alpha;
            Color fc = i % 3 == 0 ? WHITE : i % 3 == 1 ? GOLD_HI : themeLight;
            g.setFill(Color.color(fc.getRed(), fc.getGreen(), fc.getBlue(), Math.clamp(fa, 0, 1)));
            g.fillRect(x + fxOff, fyPos - len, 1, len);
        }

        // 5. Three gliding elliptical pixel ascension halos climbing gracefully around the spire.
        for (int r = 0; r < 3; r++) {
            double rc = (u * 1.45 + r * 0.33) % 1.0;
            int ry = by - 6 - (int) Math.round(rc * (spireH * 0.76));
            double ra = Math.sin(rc * Math.PI) * 0.90 * alpha;
            double rw = (baseHalfW + 3) * (1.0 - rc * 0.35);
            drawPixelRing(x, ry, rw, 2.6, r % 2 == 0 ? GOLD_HI : themeLight, ra);
        }
    }

    /** Sacred celestial 8-point starlight halo framing the newly ascended WeaponMod icon (zero UI box!). */
    private void drawAscendedRelic(double cx, double cy, double t, double scale, double flash, double light) {
        int x = snap(cx), y = snap(cy);
        int r = Math.max(9, (int) Math.round(12 * scale));

        if (light > 0) {
            drawFilledDiamond(x, y, r + 4, themeColor, 0.28 * light);
            drawFilledDiamond(x, y, r + 1, GOLD_HI, 0.36 * light);
        }

        if (flash > 0) {
            int pulse = (int) Math.round(2 * Math.sin(t * 10));
            int cardLen = r + 7 + pulse;
            int diagLen = r + 3 - pulse / 2;
            g.setFill(Color.color(GOLD_HI.getRed(), GOLD_HI.getGreen(), GOLD_HI.getBlue(), 0.90 * flash));
            g.fillRect(x - cardLen, y, cardLen * 2 + 1, 1);
            g.fillRect(x, y - cardLen, 1, cardLen * 2 + 1);
            g.setFill(Color.color(1, 1, 1, 0.94 * flash));
            g.fillRect(x - (cardLen - 3), y, (cardLen - 3) * 2 + 1, 1);
            g.fillRect(x, y - (cardLen - 3), 1, (cardLen - 3) * 2 + 1);
            g.setFill(Color.color(themeLight.getRed(), themeLight.getGreen(), themeLight.getBlue(), 0.85 * flash));
            for (int d = r - 1; d <= diagLen; d++) {
                int dd = (int) Math.round(d * 0.72);
                g.fillRect(x - dd, y - dd, 1, 1);
                g.fillRect(x + dd, y - dd, 1, 1);
                g.fillRect(x - dd, y + dd, 1, 1);
                g.fillRect(x + dd, y + dd, 1, 1);
            }
        }

        drawPixelRing(x, y, r, r, GOLD_DARK, 0.92);
        drawPixelRing(x, y, r - 1, r - 1, GOLD_HI, 0.96);
        drawFilledDiamond(x, y, r - 2, Color.web("#0D1828"), 0.84);

        if (modIcon != null) {
            int iconSize = Math.max(12, (int) Math.round(16 * scale));
            g.drawImage(modIcon, x - iconSize / 2.0, y - iconSize / 2.0, iconSize, iconSize);
        }

        if (flash > 0) {
            for (int i = 0; i < 2; i++) {
                double ang = t * 5.0 + i * Math.PI;
                int sx = snap(x + Math.cos(ang) * (r + 5));
                int sy = snap(y + Math.sin(ang) * (r + 5));
                Color c = i == 0 ? WHITE : GOLD_HI;
                g.setFill(Color.color(c.getRed(), c.getGreen(), c.getBlue(), Math.clamp(flash, 0, 1)));
                g.fillRect(sx - 1, sy, 3, 1);
                g.fillRect(sx, sy - 1, 1, 3);
            }
        }
    }

    private void drawFilledDiamond(int cx, int cy, int r, Color color, double alpha) {
        if (r <= 0 || alpha <= 0.01) return;
        g.setFill(Color.color(color.getRed(), color.getGreen(), color.getBlue(), Math.clamp(alpha, 0, 1)));
        for (int dy = -r; dy <= r; dy++) {
            int span = r - Math.abs(dy);
            g.fillRect(cx - span, cy + dy, span * 2 + 1, 1);
        }
    }

    private void drawDiamondRing(double cx, double cy, double r, Color color, double alpha) {
        if (r < 2 || alpha <= 0.02) return;
        int x = snap(cx), y = snap(cy), ir = (int) Math.round(r);
        g.setFill(Color.color(color.getRed(), color.getGreen(), color.getBlue(), Math.clamp(alpha, 0, 1)));
        for (int dy = -ir; dy <= ir; dy++) {
            int dx = ir - Math.abs(dy);
            g.fillRect(x - dx, y + dy, 2, 1);
            g.fillRect(x + dx - 1, y + dy, 2, 1);
        }
    }

    private void drawPixelRing(double cx, double cy, double rx, double ry, Color color, double alpha) {
        if (alpha <= 0.02) return;
        g.setFill(Color.color(color.getRed(), color.getGreen(), color.getBlue(), Math.clamp(alpha, 0.0, 1.0)));
        int steps = 32;
        for (int i = 0; i < steps; i++) {
            double ang = i * (Math.PI * 2.0 / steps);
            int x = snap(cx + Math.cos(ang) * rx);
            int y = snap(cy + Math.sin(ang) * ry);
            g.fillRect(x, y, 2, 2);
        }
    }

    private static int snap(double v) {
        return (int) Math.round(v);
    }
}
