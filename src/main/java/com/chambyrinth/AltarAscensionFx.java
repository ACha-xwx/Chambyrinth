package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import java.util.function.Supplier;

/**
 * 100% crisp pixel-art 4-act fantasy sanctuary ascension ceremony (ZERO anti-aliased fillOval, ZERO UI bubbles,
 * ZERO sci-fi laser columns or glowing projector discs — pure pixel flame tongues, hand-shaped 6x5 petals & sunbeams):
 * 1) Living 13x15 teardrop soul-flame & billowing ember plume weave from hero into the archway lotus flame (0.00-0.55s)
 * 2) Sculpted 8-petal pixel fire lotus blooms fiercely as swirling 6x5 petals & fireflies converge (0.55-1.05s)
 * 3) Crisp pixel braided twin fire ribbons, smooth 1px canopy sunbeams, swirling 6x5 petals & openwork 34x28 laurel wreath manifest the WeaponMod (1.05-1.68s)
 * 4) Bold intertwined crimson & gold pixel fire ribbons + 6x5 petal shower deliver the relic in a pixel lotus blossom (1.68-2.25s)
 */
final class AltarAscensionFx {
    static final double DURATION = 2.25;
    private static final double ACT1_END = 0.55;
    private static final double ACT2_END = 1.05;
    private static final double ACT3_END = 1.68;
    private static final double MAX_CANVAS = 1024.0;
    private static final double PLAYER_PAD = 40.0;
    private static final double STARBURST_MARGIN = 30.0;

    private static final Color INK = Color.web("#2E1D15");
    private static final Color FLAME_DEEP = Color.web("#9E1F1E");
    private static final Color FLAME_RED = Color.web("#E8422C");
    private static final Color FLAME_ORANGE = Color.web("#FF8E34");
    private static final Color GOLD_DARK = Color.web("#B8761E");
    private static final Color GOLD = Color.web("#F4B83E");
    private static final Color GOLD_HI = Color.web("#FFE680");
    private static final Color CREAM = Color.web("#FFFBE4");
    private static final Color PETAL_ROSE = Color.web("#F7766A");
    private static final Color PETAL_DEEP = Color.web("#B62E34");

    // Pre-rendered pixel-art sprite cache so Act 1-4 stay silky 60 FPS without per-pixel fillRect / Color churn.
    private static final int PETAL_GOLD = 0;
    private static final int PETAL_CRIMSON = 1;
    private static final int PETAL_ORANGE = 2;

    private static final class Sprites {
        static final Image TEARDROP = renderTeardrop();
        static final Image WREATH = renderWreath();
        static final Image SUNBEAMS = renderSunbeams();
        static final int SUNBEAMS_ANCHOR_X = 148;
        static final int SUNBEAMS_ANCHOR_Y = 186;
        static final Image[][] PETALS = {
                renderPetalSet(GOLD_HI, GOLD_DARK),
                renderPetalSet(PETAL_ROSE, PETAL_DEEP),
                renderPetalSet(FLAME_ORANGE, FLAME_DEEP)
        };

        private static Image renderTeardrop() {
            String[] drop = {
                    "......G......",
                    ".....ORO.....",
                    "....ROGOR....",
                    "...ROGGOR.R..",
                    "..KROGGOGOR..",
                    ".KDRGGCCGGOK.",
                    ".KDRGCCCCGDK.",
                    "KDRGGCCCCGGDK",
                    "KDRGGCCCCGGDK",
                    ".KDRGGCCGGDK.",
                    ".KDRRGGGGRDK.",
                    "..KDRRRRRDK..",
                    "...KDDDDDK...",
                    "....KDDDK....",
                    ".....KKK....."
            };
            var img = new WritableImage(13, 15);
            PixelWriter px = img.getPixelWriter();
            for (int r = 0; r < drop.length; r++) {
                for (int c = 0; c < drop[r].length(); c++) {
                    Color col = switch (drop[r].charAt(c)) {
                        case 'K' -> INK;
                        case 'D' -> FLAME_DEEP;
                        case 'R' -> FLAME_RED;
                        case 'O' -> FLAME_ORANGE;
                        case 'G' -> GOLD_HI;
                        case 'C' -> CREAM;
                        default -> null;
                    };
                    if (col != null) px.setColor(c, r, col);
                }
            }
            return img;
        }

        private static Image renderWreath() {
            String[] wreath = {
                    ".........CO............OC.........",
                    "........RHG............GHR........",
                    ".......DRH....O....O....HRD.......",
                    ".....ODGH....RH....HR....HGDO.....",
                    "....DRGH.....DG....GD.....HGRD....",
                    "....DGH....................HGD....",
                    "..O.DRH....................HRD.O..",
                    ".RH.DGH....................HGD.HR.",
                    ".DG.DRH....................HRD.GD.",
                    "..DGH........................HGD..",
                    "O.DRH........................HRD.O",
                    "RH.DGH......................HGD.HR",
                    "DG.DRH......................HRD.GD",
                    "..DGH........................HGD..",
                    ".ORGH........................HGRO.",
                    ".DRGH........................HGRD.",
                    "..DGH........................HGD..",
                    "..ORGH......................HGRO..",
                    "...DRGH....................HGRD...",
                    "....DGH....................HGD....",
                    "....ORGH..................HGRO....",
                    ".....DRGH................HGRD.....",
                    "......DORGH............HGROD......",
                    ".......DDORGH........HGRODD.......",
                    ".........DDORGH....HGRODD.........",
                    "...........DDGGRRRGGDD............",
                    ".............DRRCRRD..............",
                    "..............DRRRD..............."
            };
            var img = new WritableImage(34, 28);
            PixelWriter px = img.getPixelWriter();
            for (int r = 0; r < wreath.length; r++) {
                for (int c = 0; c < wreath[r].length(); c++) {
                    Color col = switch (wreath[r].charAt(c)) {
                        case 'D' -> GOLD_DARK;
                        case 'G' -> GOLD;
                        case 'H' -> GOLD_HI;
                        case 'C' -> CREAM;
                        case 'R' -> FLAME_RED;
                        case 'O' -> FLAME_ORANGE;
                        default -> null;
                    };
                    if (col != null) px.setColor(c, r, col);
                }
            }
            return img;
        }

        private static Image[] renderPetalSet(Color fill, Color edge) {
            String[][] shapes = {
                    {"..EEE.", ".EFFCE", "EFFFCE", "EFFFE.", ".EEE.."},
                    {".EEE..", "ECFFE.", "ECFFFE", ".EFFFE", "..EEE."},
                    {"..EE..", ".EFCE.", "EFFFCE", "EFFFFE", ".EEEE."},
                    {".EE...", "EFCE..", "EFFFE.", ".EFFCE", "..EEE."}
            };
            Image[] out = new Image[shapes.length];
            for (int v = 0; v < shapes.length; v++) {
                var img = new WritableImage(6, 5);
                PixelWriter px = img.getPixelWriter();
                for (int r = 0; r < shapes[v].length; r++) {
                    for (int c = 0; c < shapes[v][r].length(); c++) {
                        Color col = switch (shapes[v][r].charAt(c)) {
                            case 'E' -> edge;
                            case 'F' -> fill;
                            case 'C' -> CREAM;
                            default -> null;
                        };
                        if (col != null) px.setColor(c, r, col);
                    }
                }
                out[v] = img;
            }
            return out;
        }

        /** Pre-rendered 1px-scanline smooth diagonal sunlit forest canopy shafts (eliminates ~1,250 fillRect/frame). */
        private static Image renderSunbeams() {
            int w = 192, h = 190;
            var img = new WritableImage(w, h);
            PixelWriter px = img.getPixelWriter();
            int[][] argb = new int[h][w];
            double[][] shafts = {{-30, 11, 0.20}, {-4, 17, 0.28}, {22, 10, 0.18}};
            int totalH = 184;
            for (int b = 0; b < shafts.length; b++) {
                double xOff = shafts[b][0];
                double bw = shafts[b][1];
                double baseA = shafts[b][2];
                for (int dy = 0; dy < totalH; dy++) {
                    double frac = dy / (double) totalH;
                    double fade = frac < 0.16 ? frac / 0.16 : 1.0 - 0.15 * frac;
                    int ry = SUNBEAMS_ANCHOR_Y - dy;
                    if (ry < 0 || ry >= h) continue;
                    int rx = (int) Math.round(SUNBEAMS_ANCHOR_X + xOff - dy * 0.52);
                    int rw = Math.max(4, (int) Math.round(bw * (0.82 + 0.36 * frac)));
                    blendSpan(argb[ry], w, rx - rw / 2 - 1, rw + 2, GOLD, baseA * fade * 0.45);
                    blendSpan(argb[ry], w, rx - rw / 2, rw, GOLD_HI, baseA * fade);
                    if (b == 1) {
                        int coreW = Math.max(2, rw / 3);
                        blendSpan(argb[ry], w, rx - coreW / 2, coreW, CREAM, baseA * fade * 0.65);
                    }
                }
            }
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    if (argb[y][x] != 0) px.setArgb(x, y, argb[y][x]);
                }
            }
            return img;
        }

        private static void blendSpan(int[] row, int w, int startX, int span, Color src, double alpha) {
            double sa = Math.clamp(alpha, 0, 1);
            if (sa <= 0.01) return;
            double sr = src.getRed(), sg = src.getGreen(), sb = src.getBlue();
            int end = Math.min(w, startX + span);
            for (int x = Math.max(0, startX); x < end; x++) {
                int dst = row[x];
                double da = ((dst >>> 24) & 0xFF) / 255.0;
                double dr = ((dst >>> 16) & 0xFF) / 255.0;
                double dg = ((dst >>> 8) & 0xFF) / 255.0;
                double db = (dst & 0xFF) / 255.0;
                double outA = sa + da * (1.0 - sa);
                if (outA <= 1e-4) continue;
                double outR = (sr * sa + dr * da * (1.0 - sa)) / outA;
                double outG = (sg * sa + dg * da * (1.0 - sa)) / outA;
                double outB = (sb * sa + db * da * (1.0 - sa)) / outA;
                row[x] = ((int) Math.round(outA * 255) << 24)
                        | ((int) Math.round(outR * 255) << 16)
                        | ((int) Math.round(outG * 255) << 8)
                        | (int) Math.round(outB * 255);
            }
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
    private final Point2D altarBase;
    private final Point2D altarFocus;
    private final Image modIcon;
    private final Color themeWarm;
    private final VisualOptions visuals;
    private final Runnable onAscend;

    private double age;
    private boolean ascended;
    private boolean disposed;

    AltarAscensionFx(Group parent, Point2D startPlayer, Supplier<Point2D> livePlayer,
                     Point2D altarCenter, WeaponMod mod, VisualOptions visuals, Runnable onAscend) {
        this.parent = parent;
        this.altarBase = finitePoint(altarCenter, Point2D.ZERO);
        this.startPlayer = finitePoint(startPlayer, this.altarBase.add(-52, 34));
        this.livePlayer = livePlayer;
        // For 104x96 sanctuary arch altar (top = altar.y - 90):
        // altarCenter = (altar.x, altar.y - 24) => sprite sy = 66 (dais & runner carpet heart)
        // altarFocus  = altarCenter + (0, -35)  => sprite sy = 31 (blooming lotus flame under the arch)
        // Stone bowl rim sits at fy + 12        => sprite sy = 43.
        this.altarFocus = this.altarBase.add(0, -35);
        this.modIcon = mod == null ? null : ModArt.icon(mod);
        this.themeWarm = mod == null ? GOLD_HI : Color.web(mod.theme.color).interpolate(GOLD_HI, 0.58);
        this.visuals = visuals;
        this.onAscend = onAscend;

        // Generous left pad (156px) keeps slanted canopy sunbeams unclipped even when player stands right of the altar.
        double minX = Math.min(this.startPlayer.getX(), this.altarBase.getX()) - 156;
        double maxX = Math.max(this.startPlayer.getX(), this.altarBase.getX()) + 128;
        double minY = Math.min(this.startPlayer.getY(), this.altarBase.getY()) - 196;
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
        // Finish first so dispose() detaches canvas before invoking any pending onAscend callback.
        if (age >= DURATION) {
            dispose();
            return false;
        }
        if (age >= ACT2_END && !ascended) {
            ascended = true;
            if (onAscend != null) onAscend.run();
            if (disposed) return false;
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

    /** Deterministic 100% crisp pixel frame at elapsed seconds. */
    void renderAt(double seconds) {
        double t = Double.isFinite(seconds) ? Math.clamp(seconds, 0.0, DURATION) : 0.0;
        Point2D curPlayer = finitePoint(livePlayer == null ? null : livePlayer.get(), startPlayer);
        ensureCoverage(curPlayer);
        g.setGlobalAlpha(1.0);
        g.clearRect(0, 0, width, height);

        double flash = visuals == null ? 1.0 : visuals.get(VisualOptions.Channel.FLASH);
        double particles = visuals == null ? 1.0 : visuals.get(VisualOptions.Channel.PARTICLES);
        double light = visuals == null ? 1.0 : visuals.get(VisualOptions.Channel.LIGHT);

        double ax = altarBase.getX() - originX;
        double ay = altarBase.getY() - originY;
        double fx = altarFocus.getX() - originX;
        double fy = altarFocus.getY() - originY;
        double bowlY = fy + 12.0;

        double px0 = startPlayer.getX() - originX;
        double py0 = startPlayer.getY() - originY;
        double padX = Math.min(STARBURST_MARGIN, width / 2.0 - 1.0);
        double padY = Math.min(STARBURST_MARGIN, height / 2.0 - 1.0);
        double pxNow = Math.clamp(curPlayer.getX() - originX, padX, width - padX);
        double pyNow = Math.clamp(curPlayer.getY() - originY, padY, height - padY);

        // Act 1 (0.00 -> 0.55s): Billowing 13x15 teardrop soul-flame & glowing 6x5 petals weave from hero into the arch.
        if (t < ACT1_END) {
            double u = t / ACT1_END;
            if (particles > 0 && u < 0.58) {
                double pu = u / 0.58;
                for (int i = 0; i < 6; i++) {
                    double ang = i * (Math.PI / 3.0) + pu * 2.8;
                    int wx = snap(px0 + Math.cos(ang) * (6 + pu * 14));
                    int wy = snap(py0 + Math.sin(ang) * (3 + pu * 7) - pu * 10);
                    drawCrispPetal(wx, wy, i & 3, i % 2 == 0 ? PETAL_ORANGE : PETAL_GOLD, (1.0 - pu) * particles);
                }
            }
            double wake = Math.max(0.0, (u - 0.25) / 0.75);
            if (wake > 0 && particles > 0) drawSanctuaryFireflies(ax, ay, wake * 0.85 * particles, t);
            drawLivingSoulFlameArc(px0, py0, fx, fy, u, particles, Math.max(particles, Math.max(light, flash)));
        }

        // Act 2 (0.55 -> 1.05s): Sculpted multi-petal pixel fire lotus blooms fiercely as 6x5 petals & fireflies spiral in!
        if (t >= ACT1_END && t < ACT2_END) {
            double u = (t - ACT1_END) / (ACT2_END - ACT1_END);
            if (particles > 0) {
                drawSanctuaryFireflies(ax, ay, particles, t);
            }

            int count = particles > 0 ? Math.max(2, (int) Math.round(14 * particles)) : 0;
            for (int i = 0; i < count; i++) {
                double ang = (i * Math.PI * 2.0 / count) + u * 4.2;
                double dist = (1.0 - Math.pow(u, 1.45)) * 46.0 + 7.0;
                int mx = snap(fx + Math.cos(ang) * dist);
                int my = snap(fy + Math.sin(ang) * dist * 0.70 - Math.sin(u * Math.PI) * 5);
                double a = Math.min(1.0, (0.60 + u * 0.40) * particles);
                if (i % 3 == 0) {
                    int tx = snap(fx + Math.cos(ang - 0.16) * (dist + 5));
                    int ty = snap(fy + Math.sin(ang - 0.16) * (dist + 5) * 0.70);
                    fillPix(tx, ty, 2, 2, GOLD, a * 0.65);
                    fillPix(mx - 1, my - 1, 3, 3, GOLD_HI, a);
                    fillPix(mx, my, 1, 1, CREAM, a);
                } else {
                    drawCrispPetal(mx, my, (i + (int) (t * 8)) & 3,
                            i % 2 == 0 ? PETAL_GOLD : PETAL_CRIMSON, a);
                }
            }

            drawPixelLotusBloom(fx, fy, u, flash, light);
        }

        // Act 3 (1.05 -> 1.68s): Smooth canopy sunbeams, braided hard-edge fire ribbons, 6x5 petals & 34x28 laurel wreath!
        if (t >= ACT2_END && t < ACT3_END) {
            double u = (t - ACT2_END) / (ACT3_END - ACT2_END);
            double ease = 1.0 - Math.pow(1.0 - Math.min(1.0, u * 2.1), 3);

            if (light > 0) {
                double rayFade = u < 0.74 ? Math.min(1.0, u * 3.0) : 1.0 - (u - 0.74) / 0.26;
                drawFullCanopySunbeams(fx, bowlY + 26, u, rayFade * light);
            }

            if (flash > 0 && u < 0.60) {
                double bu = u / 0.60;
                drawStepPetalRipple(ax, ay - 2, 12 + bu * 36, (1.0 - bu) * flash, t);
            }

            if (light > 0 || particles > 0) {
                double ribbonFade = u < 0.74 ? 1.0 : 1.0 - (u - 0.74) / 0.26;
                double strength = Math.max(light, particles);
                drawCrispTwinFireRibbons(fx, bowlY, 84 * ease, u, ribbonFade * strength);
            }

            if (particles > 0) {
                for (int i = 0; i < 18; i++) {
                    double cycle = (u * 1.15 + i * 0.091) % 1.0;
                    double ang = i * 1.65 + u * 3.2;
                    double spread = 14 + (i % 4) * 11 + Math.sin(cycle * Math.PI) * 10;
                    int pxPos = snap(fx + Math.cos(ang) * spread);
                    int pyPos = snap(bowlY - 4 - cycle * 94 + Math.sin(ang * 2) * 5);
                    double pa = Math.sin(cycle * Math.PI) * particles;
                    if (pa > 0.14) {
                        int kind = i % 3 == 0 ? PETAL_GOLD : i % 3 == 1 ? PETAL_CRIMSON : PETAL_ORANGE;
                        drawCrispPetal(pxPos, pyPos, (i + (int) (t * 7)) & 3, kind, pa);
                    }
                }
            }

            double relicY = bowlY - 14 - ease * 30;
            drawPixelWreathRelic(fx, relicY, t, flash, light, particles);
        }

        // Act 4 (1.68 -> 2.25s): Bold twin intertwined crimson & gold pixel fire ribbons + 6x5 petal shower to hero!
        if (t >= ACT3_END) {
            double u = (t - ACT3_END) / (DURATION - ACT3_END);
            double startX = fx, startY = bowlY - 44;

            if (particles > 0 && u < 0.50) {
                double lu = u / 0.50;
                for (int i = 0; i < 6; i++) {
                    double ang = i * (Math.PI / 3.0) + lu * 1.3;
                    int sx = snap(startX + Math.cos(ang) * (8 + lu * 18));
                    int sy = snap(startY + Math.sin(ang) * (5 + lu * 10) + lu * 6);
                    drawCrispPetal(sx, sy, (i + (int) (t * 6)) & 3,
                            i % 2 == 0 ? PETAL_GOLD : PETAL_CRIMSON, (1.0 - lu) * particles);
                }
            }

            if (u < 0.66) {
                double f = u / 0.66;
                double ease = f * f * (3 - 2 * f);
                double rx = startX + (pxNow - startX) * ease;
                double ry = startY + (pyNow - startY) * ease - Math.sin(f * Math.PI) * 26;

                if (particles > 0) {
                    int steps = 30;
                    for (int k = steps; k >= 1; k--) {
                        double kf = Math.max(0.0, f - k * 0.017);
                        if (kf <= 0.001) continue;
                        double ke = kf * kf * (3 - 2 * kf);
                        double bx = startX + (pxNow - startX) * ke;
                        double by = startY + (pyNow - startY) * ke - Math.sin(kf * Math.PI) * 26;
                        double frac = 1.0 - (k / (double) (steps + 1));
                        double a = Math.pow(frac, 0.55) * particles;
                        double wave = Math.sin(k * 0.42 - t * 14.0) * (5.0 * (1.0 - frac * 0.25));

                        int ax1 = snap(bx + wave), ay1 = snap(by - wave * 0.55);
                        int w1 = frac > 0.55 ? 4 : frac > 0.25 ? 3 : 2;
                        fillPix(ax1 - w1 / 2 - 1, ay1 - 1, w1 + 2, w1 + 1, GOLD_DARK, a * 0.85);
                        fillPix(ax1 - w1 / 2, ay1, w1, Math.max(2, w1 - 1), frac > 0.65 ? CREAM : GOLD_HI, a);

                        int ax2 = snap(bx - wave), ay2 = snap(by + wave * 0.55);
                        int w2 = frac > 0.50 ? 4 : frac > 0.22 ? 3 : 2;
                        fillPix(ax2 - w2 / 2 - 1, ay2 - 1, w2 + 2, w2 + 1, FLAME_DEEP, a * 0.85);
                        fillPix(ax2 - w2 / 2, ay2, w2, Math.max(2, w2 - 1), frac > 0.55 ? FLAME_ORANGE : FLAME_RED, a);

                        if (k % 4 == 0 && frac > 0.18) {
                            int pxOff = snap(bx + Math.sin(k * 1.9 + t * 5) * 9);
                            int pyOff = snap(by + 5 + Math.cos(k * 1.3) * 5);
                            drawCrispPetal(pxOff, pyOff, (k / 4) & 3,
                                    (k % 8 == 0) ? PETAL_GOLD : PETAL_CRIMSON, a);
                        }
                    }
                }
                drawPixelWreathRelic(rx, ry, t, flash, light, particles);
            } else {
                double bu = (u - 0.66) / 0.34;
                if (flash > 0) {
                    drawStepPetalRipple(pxNow, pyNow + 6, 8 + bu * 22, (1.0 - bu) * flash, t);
                }
                if (particles > 0) {
                    for (int i = 0; i < 10; i++) {
                        double ang = i * (Math.PI / 5.0) + bu * 1.4;
                        int sx = snap(pxNow + Math.cos(ang) * (6 + bu * 24));
                        int sy = snap(pyNow + Math.sin(ang) * (4 + bu * 16) - bu * 14);
                        drawCrispPetal(sx, sy, (i + (int) (t * 8)) & 3,
                                i % 2 == 0 ? PETAL_GOLD : PETAL_CRIMSON, (1.0 - bu) * particles);
                    }
                }
            }
            if (particles > 0) {
                drawSanctuaryFireflies(ax, ay, Math.max(0.0, (1.0 - u) * 0.50 * particles), t);
            }
        }
        g.setGlobalAlpha(1.0);
    }

    /** Bold, billowing 13x15 pixel teardrop soul-flame weaving along an organic S-curve from hero into the arch. */
    private void drawLivingSoulFlameArc(double x0, double y0, double x1, double y1, double u,
                                        double particles, double bodyAlpha) {
        double ease = u * u * (3 - 2 * u);
        double bx = x0 + (x1 - x0) * ease + Math.sin(u * Math.PI * 2.0) * 6.0;
        double by = y0 + (y1 - y0) * ease - Math.sin(u * Math.PI) * 28.0;

        if (particles > 0) {
            int steps = 26;
            for (int k = steps; k >= 1; k--) {
                double ku = Math.max(0.0, u - k * 0.017);
                if (ku <= 0.001) continue;
                double ke = ku * ku * (3 - 2 * ku);
                double tx = x0 + (x1 - x0) * ke + Math.sin(ku * Math.PI * 2.0) * 6.0;
                double ty = y0 + (y1 - y0) * ke - Math.sin(ku * Math.PI) * 28.0;
                double frac = 1.0 - k / (double) (steps + 1);
                double a = Math.pow(frac, 0.55) * particles;
                double sway = Math.sin(k * 0.52 - u * 16.0) * (3.0 * (1.0 - frac * 0.4));

                int sz = frac > 0.65 ? 6 : frac > 0.35 ? 4 : 3;
                int pxPos = snap(tx + sway);
                int pyPos = snap(ty);
                fillPix(pxPos - sz / 2 - 1, pyPos - sz / 2, sz + 2, sz, FLAME_DEEP, a * 0.85);
                fillPix(pxPos - sz / 2, pyPos - sz / 2, sz, sz, frac > 0.50 ? FLAME_ORANGE : FLAME_RED, a);
                if (frac > 0.40) {
                    fillPix(pxPos - 1, pyPos - 1, 2, 2, frac > 0.72 ? CREAM : GOLD_HI, a);
                }
                if (k % 5 == 0) {
                    drawCrispPetal(snap(tx - sway * 2.0), snap(ty - 4), k & 3, PETAL_GOLD, a * 0.9);
                }
            }
        }
        if (bodyAlpha > 0.02) {
            g.setGlobalAlpha(Math.clamp(bodyAlpha, 0, 1));
            g.drawImage(Sprites.TEARDROP, snap(bx) - 6, snap(by) - 7);
            g.setGlobalAlpha(1.0);
        }
    }

    /** Warm floating forest fireflies rising gently from the mossy sandstone steps. */
    private void drawSanctuaryFireflies(double cx, double cy, double strength, double t) {
        if (strength <= 0.02) return;
        for (int i = 0; i < 12; i++) {
            double ang = i * (Math.PI / 6.0) + Math.sin(t * 1.3 + i) * 0.14;
            double cycle = (t * 0.80 + i * 0.21) % 1.0;
            double rx = 26 + (i % 3) * 6;
            double ry = 7 + (i % 2) * 2.5;
            int ex = snap(cx + Math.cos(ang) * rx + Math.sin(cycle * Math.PI * 2 + i) * 2);
            int ey = snap(cy + Math.sin(ang) * ry - cycle * 18);
            double a = Math.sin(cycle * Math.PI) * strength;
            if (a <= 0.10) continue;
            fillPix(ex - 1, ey, 3, 1, GOLD, a * 0.65);
            fillPix(ex, ey - 1, 1, 3, GOLD, a * 0.65);
            fillPix(ex, ey, 1, 1, CREAM, a);
        }
    }

    /** Crisp sculpted 8-petal pixel Fire Lotus blooming fiercely in Act 2. */
    private void drawPixelLotusBloom(double cx, double cy, double u, double flash, double light) {
        double strength = Math.max(flash, light);
        if (strength <= 0.02) return;
        int x = snap(cx), y = snap(cy);

        double spread = 5.0 + u * 8.0;
        for (int i = 0; i < 8; i++) {
            double ang = -Math.PI / 2.0 + i * (Math.PI / 4.0) + Math.sin(u * 3.5) * 0.12;
            int pxPos = snap(x + Math.cos(ang) * spread);
            int pyPos = snap(y + Math.sin(ang) * spread * 0.90);
            drawCrispPetal(pxPos, pyPos, i & 3, i % 2 == 0 ? PETAL_ORANGE : PETAL_GOLD,
                    (0.65 + 0.35 * u) * strength);
        }
        int r = 4 + (int) Math.round(u * 3);
        drawPixelDiamond(x, y, r + 1, FLAME_RED, (0.65 + 0.30 * u) * strength);
        drawPixelDiamond(x, y, r - 1, GOLD_HI, (0.85 + 0.15 * u) * strength);
        drawPixelDiamond(x, y, Math.max(2, r - 3), CREAM, strength);
    }

    /** Pre-rendered 1px-scanline smooth warm sunlit forest canopy sunbeams + drifting golden dust motes. */
    private void drawFullCanopySunbeams(double cx, double groundY, double u, double alpha) {
        if (alpha <= 0.02) return;
        double pulse = alpha * (0.90 + 0.10 * Math.sin(u * 6.5));
        g.setGlobalAlpha(Math.clamp(pulse, 0, 1));
        g.drawImage(Sprites.SUNBEAMS,
                snap(cx) - Sprites.SUNBEAMS_ANCHOR_X,
                snap(groundY) - Sprites.SUNBEAMS_ANCHOR_Y);
        g.setGlobalAlpha(1.0);
        for (int i = 0; i < 8; i++) {
            double cycle = (u * 0.9 + i * 0.17) % 1.0;
            int dy = 24 + (int) Math.round(cycle * 130);
            int mx = snap(cx - 10 - dy * 0.52 + Math.sin(i * 2.5 + u * 4) * 20);
            int my = snap(groundY - dy);
            fillPix(mx, my, 2, 2, CREAM, Math.sin(cycle * Math.PI) * 0.72 * alpha);
        }
    }

    /** Hard-edge stepped-palette twin braided pixel fire ribbons dancing up from roaring bowl flames. */
    private void drawCrispTwinFireRibbons(double cx, double bowlY, double height, double u, double alpha) {
        if (height < 8 || alpha <= 0.02) return;
        int x = snap(cx), by = snap(bowlY);

        for (int i = -3; i <= 3; i++) {
            int fxPos = x + i * 3;
            int tongueH = (9 - Math.abs(i) * 2) + (int) Math.round(2.5 * Math.sin(u * 18.0 + i * 1.9));
            if (tongueH < 3) continue;
            fillPix(fxPos - 2, by - tongueH + 1, 4, tongueH, FLAME_DEEP, alpha * 0.90);
            fillPix(fxPos - 1, by - tongueH + 2, 3, Math.max(2, tongueH - 1),
                    Math.abs(i) <= 1 ? FLAME_ORANGE : FLAME_RED, alpha);
            if (Math.abs(i) <= 1) {
                fillPix(fxPos, by - tongueH + 4, 2, Math.max(2, tongueH - 3), GOLD_HI, alpha);
            }
        }

        int samples = 38;
        for (int s = 0; s < samples; s++) {
            double frac = s / (double) samples;
            double fade = frac < 0.72 ? 1.0 : Math.max(0.0, 1.0 - (frac - 0.72) / 0.28);
            if (fade <= 0.10) continue;
            double y = bowlY - 4 - frac * height;
            double amp = (15.0 - 5.0 * frac) * (0.88 + 0.12 * Math.sin(u * 10));
            double phase = frac * Math.PI * 3.0 - u * 10.5;

            for (int strand = 0; strand < 2; strand++) {
                double ang = phase + strand * Math.PI;
                double sx = cx + Math.sin(ang) * amp;
                boolean front = Math.cos(ang) >= 0;
                double sa = fade * alpha * (front ? 1.0 : 0.78);
                int w = frac < 0.50 ? (front ? 5 : 4) : (front ? 4 : 3);
                int h = 3;
                int rx = snap(sx), ry = snap(y);

                // Strand 0: Royal crimson -> tangerine -> sunlit gold pixel fire ribbon
                // Strand 1: Warm amber-gold -> theme-warm gold -> cream pixel fire ribbon
                Color edge = strand == 0 ? FLAME_DEEP : GOLD_DARK;
                Color mid = strand == 0 ? FLAME_RED : themeWarm;
                Color core = strand == 0 ? GOLD_HI : CREAM;

                fillPix(rx - w / 2 - 1, ry, w + 2, h, edge, sa * 0.88);
                fillPix(rx - w / 2, ry, w, h, mid, sa);
                if (front && frac < 0.80) {
                    fillPix(rx - 1, ry, 2, Math.max(1, h - 1), core, sa);
                }
                if (s % 6 == 0 && front && frac > 0.15 && frac < 0.85) {
                    int sparkX = rx + (Math.cos(ang) > 0 ? w : -w);
                    fillPix(sparkX, ry - 1, 2, 2, GOLD_HI, sa * 0.90);
                }
            }
        }
    }

    /** Unfurling ring of crisp 6x5 hand-shaped golden petals gliding across the stone dais / around the hero. */
    private void drawStepPetalRipple(double cx, double cy, double rx, double alpha, double t) {
        if (alpha <= 0.04) return;
        double ry = rx * 0.30;
        int petals = 10;
        for (int i = 0; i < petals; i++) {
            double ang = t * 1.4 + i * (Math.PI * 2.0 / petals);
            int pxPos = snap(cx + Math.cos(ang) * rx);
            int pyPos = snap(cy + Math.sin(ang) * ry);
            drawCrispPetal(pxPos, pyPos, (i + (int) (t * 6)) & 3,
                    i % 2 == 0 ? PETAL_GOLD : PETAL_CRIMSON, alpha);
        }
    }

    /**
     * Openwork 34x28 symmetrical pixel Golden-and-Crimson Flame-Petal Laurel Wreath cradling the native 16x16 WeaponMod
     * icon at integer coordinates (fully honors VisualOptions channels when muted to 0.0).
     */
    private void drawPixelWreathRelic(double cx, double cy, double t,
                                      double flash, double light, double particles) {
        int x = snap(cx), y = snap(cy);
        int bob = (int) Math.round(Math.sin(t * 7.0));

        if (light > 0) {
            drawPixelDiamond(x, y, 14, GOLD, 0.16 * light);
            drawPixelDiamond(x, y, 10, GOLD_HI, 0.24 * light);
            drawPixelDiamond(x, y, 7, CREAM, 0.26 * light);
        }

        // Crisp 1:1 native 16x16 pixel WeaponMod icon at exact integer top-left (zero half-pixel shimmer!).
        if (modIcon != null) {
            g.drawImage(modIcon, x - 8, y - 8, 16, 16);
        }

        double wreathA = Math.max(particles, Math.max(light, flash));
        int oy = y - 14;
        if (wreathA > 0.02) {
            g.setGlobalAlpha(Math.clamp(wreathA, 0, 1));
            g.drawImage(Sprites.WREATH, x - 17, oy);
            g.setGlobalAlpha(1.0);
        }

        if (flash > 0) {
            fillPix(x - 6, oy - 2 + bob, 2, 2, GOLD_HI, 0.90 * flash);
            fillPix(x + 4, oy - 2 - bob, 2, 2, GOLD_HI, 0.90 * flash);
            fillPix(x - 1, oy - 3, 2, 2, CREAM, 0.92 * flash);
        }
    }

    /** Draws a pre-rendered 6x5 hand-shaped pixel crescent/blossom petal in 4 tumbling orientations. */
    private void drawCrispPetal(int cx, int cy, int variant, int paletteKind, double alpha) {
        if (alpha <= 0.05) return;
        g.setGlobalAlpha(Math.clamp(alpha, 0, 1));
        g.drawImage(Sprites.PETALS[paletteKind][variant & 3], cx - 3, cy - 2);
        g.setGlobalAlpha(1.0);
    }

    private void drawPixelDiamond(int cx, int cy, int r, Color color, double alpha) {
        if (r <= 0 || alpha <= 0.02) return;
        g.setFill(Color.color(color.getRed(), color.getGreen(), color.getBlue(), Math.clamp(alpha, 0, 1)));
        for (int dy = -r; dy <= r; dy++) {
            int span = r - Math.abs(dy);
            g.fillRect(cx - span, cy + dy, span * 2 + 1, 1);
        }
    }

    private void fillPix(int x, int y, int w, int h, Color color, double alpha) {
        if (alpha <= 0.02) return;
        g.setFill(Color.color(color.getRed(), color.getGreen(), color.getBlue(), Math.clamp(alpha, 0, 1)));
        g.fillRect(x, y, w, h);
    }

    private static int snap(double v) {
        return (int) Math.round(v);
    }
}
