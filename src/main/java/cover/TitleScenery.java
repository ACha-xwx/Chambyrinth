package cover;

import java.util.Arrays;
import java.util.Random;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.BlendMode;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.scene.paint.Stop;

/** Lighting and weather anchored to the title background's original pixels. */
final class TitleScenery {
    private static final int[][] STARS = {
        {102, 109}, {152, 231}, {192, 146}, {231, 51}, {282, 264}, {318, 126},
        {363, 67}, {399, 202}, {504, 34}, {715, 29}, {873, 129}, {908, 69}
    };
    private static final int[][] WINDOWS = {
        {1162, 146, 23}, {1167, 213, 30}, {1208, 218, 25},
        {1094, 245, 33}, {1206, 292, 38}, {1240, 286, 28}
    };
    private static final Color ICE = Color.web("#d4fcff");
    private static final Color RIPPLE = Color.web("#7cf2ff");
    private static final Image MOON = halo(0xafdbff);
    private static final Image LAMPLIGHT = halo(0xffb84d);
    private static final Image PORTAL = halo(0x4ce8ff);
    private static final Image CORE = halo(0xe4fdff);
    private static final Paint BEAM_EDGE = beamGradient(Color.web("#4ce8ff"));
    private static final Paint BEAM_CORE = beamGradient(Color.web("#e8ffff"));
    private static final Image WIND = streak(120, 2, 0x8edff6);
    private static final double WIND_SLOPE = .404; // tan(22 degrees)
    private static final int TAIL_WIDTH = 120, TAIL_HEIGHT = 28;

    private final Random random = new Random();
    private final Beam[] beams = new Beam[11];
    private final Wisp[] wind = new Wisp[3];
    private final Wisp[] gustTrails = {new Wisp(), new Wisp()};
    private final WritableImage meteorTail = new WritableImage(TAIL_WIDTH, TAIL_HEIGHT);
    private final int[] tailPixels = new int[TAIL_WIDTH * TAIL_HEIGHT];
    private double nextMeteor = range(.8, 1.5), meteorStart = -2, meteorDuration = 1;
    private double meteorX, meteorY, flightX, flightY;
    private int tailWidth, tailTipY;
    private boolean nextMeteorOnLeft = true;

    TitleScenery() {
        for (int i = 0; i < beams.length; i++) {
            Beam b = new Beam();
            b.x = Math.round(1002 + (i + random.nextDouble()) * 100 / beams.length);
            b.height = 24 + random.nextInt(29);
            b.speed = range(70, 130);
            // The outermost beams reach the sloped stone arch slightly sooner.
            double offset = (b.x - 1052) / 50;
            b.travel = 174 - 16 * offset * offset;
            b.distance = (i + random.nextDouble()) * b.travel / beams.length;
            beams[i] = b;
        }
        for (int i = 0; i < wind.length; i++) {
            wind[i] = new Wisp();
            resetWind(wind[i], false);
            wind[i].travel = (i + random.nextDouble()) * wind[i].span / wind.length;
        }
    }

    void draw(GraphicsContext gc, double dt, double elapsed, double riseSpeed,
              double pulse, double breath, double gust, boolean gustStarted) {
        gc.save();
        gc.setGlobalBlendMode(BlendMode.ADD);
        drawSky(gc, elapsed);
        drawPortal(gc, dt, elapsed, riseSpeed, pulse, breath);
        if (gustStarted) {
            resetWind(gustTrails[0], true);
            if (random.nextBoolean()) resetWind(gustTrails[1], true);
        }
        for (Wisp w : wind) drawWind(gc, w, dt, gust, false);
        for (Wisp w : gustTrails) drawWind(gc, w, dt, gust, true);
        gc.restore();
    }

    private void drawSky(GraphicsContext gc, double time) {
        glow(gc, MOON, 1104, 168, 185, .06 + .06 * Math.sin(time * 1.1));
        for (int i = 0; i < WINDOWS.length; i++) {
            int[] window = WINDOWS[i];
            double flicker = .08 + .10 * Math.sin(time * (1.28 + i * .13) + i * 2.4);
            glow(gc, LAMPLIGHT, window[0], window[1], window[2], Math.max(0, flicker));
        }
        gc.setFill(ICE);
        for (int i = 0; i < STARS.length; i++) {
            double wave = .5 + .5 * Math.sin(time * (1.1 + i % 4 * .28) + i * 2.4);
            int arm = 1 + (int) Math.round(2 * wave * wave);
            int x = STARS[i][0], y = STARS[i][1];
            gc.setGlobalAlpha(.15 + .65 * wave * wave);
            gc.fillRect(x - arm, y, 2 * arm + 1, 1);
            gc.fillRect(x, y - arm, 1, 2 * arm + 1);
        }
        drawMeteor(gc, time);
    }

    private void drawMeteor(GraphicsContext gc, double time) {
        if (time >= nextMeteor) startMeteor(nextMeteor);
        double progress = (time - meteorStart) / meteorDuration;
        if (progress >= 1) return;

        long x = Math.round(meteorX + flightX * progress);
        long y = Math.round(meteorY + flightY * progress);
        double fade = Math.min(1, Math.min(progress / .13, (1 - progress) / .26));
        int visible = Math.min(tailWidth, 1 + (int) (flightX * progress));
        gc.setGlobalAlpha(.92 * fade);
        gc.drawImage(meteorTail, tailWidth - visible, 0, visible, TAIL_HEIGHT,
                x - visible + 1, y - tailTipY, visible, TAIL_HEIGHT);
        glow(gc, CORE, x, y, 9, .35 * fade);
        gc.setGlobalAlpha(fade);
        gc.setFill(Color.WHITE);
        gc.fillRect(x - 2, y - 2, 4, 4);
    }

    private void startMeteor(double time) {
        boolean left = nextMeteorOnLeft;
        nextMeteorOnLeft = !left;
        meteorStart = time;
        nextMeteor = time + range(2.8, 4.8);
        meteorDuration = range(.85, 1.15);
        meteorX = left ? range(110, 380) : range(620, 880);
        double distance = range(320, Math.min(440, 1254 - meteorX));

        // Routes crossing the crystal use the open sky above it. Keep the
        // wider, lower routes above the upper edge of the title lettering.
        boolean overCrystal = meteorX < 744 && meteorX + distance > 595;
        double skyLimit = overCrystal ? 40 : 121;
        double titleSpan = Math.clamp((overCrystal ? 728 : 855) - meteorX, 1, distance);
        double maxStartY = Math.min(left ? 125 : 110, skyLimit - 4);
        meteorY = range(left ? 28 : 22, maxStartY);
        double slope = Math.min(range(.10, .18), (skyLimit - meteorY) / titleSpan);
        double directionLength = Math.hypot(1, slope);
        flightX = distance / directionLength;
        flightY = flightX * slope;

        // Bake a native-resolution three-pixel trail once per flight.
        tailWidth = (int) Math.round(range(90, 120) / directionLength);
        tailTipY = 1 + (int) Math.round((tailWidth - 1) * slope);
        Arrays.fill(tailPixels, 0);
        for (int col = 0; col < tailWidth; col++) {
            int row = (int) Math.round(col * slope);
            double strength = (col + 1.0) / tailWidth;
            int alpha = (int) Math.round(255 * strength);
            int red = (int) Math.round(100 + 140 * strength);
            int green = (int) Math.round(215 + 40 * strength);
            int argb = alpha << 24 | red << 16 | green << 8 | 255;
            for (int line = 0; line < 3; line++) {
                tailPixels[(row + line) * TAIL_WIDTH + col] = argb;
            }
        }
        meteorTail.getPixelWriter().setPixels(0, 0, TAIL_WIDTH, TAIL_HEIGHT,
                PixelFormat.getIntArgbInstance(), tailPixels, 0, TAIL_WIDTH);
    }

    private void drawPortal(GraphicsContext gc, double dt, double elapsed, double riseSpeed,
                            double pulse, double breath) {
        glow(gc, PORTAL, 1054, 442, 145 + 48 * breath, (.18 + .34 * breath) * pulse);
        glow(gc, CORE, 1054, 446, 48 + 18 * breath, (.14 + .24 * breath) * pulse);
        for (Beam b : beams) {
            b.distance = (b.distance + dt * riseSpeed * b.speed) % b.travel;
            double progress = b.distance / b.travel;
            double envelope = Math.min(1, Math.min(progress / .13, (1 - progress) / .22));
            double alpha = envelope * (.65 + .35 * breath) * pulse;
            int height = (int) Math.round(Math.min(b.distance, b.height));
            long top = Math.round(502 - b.distance);
            gc.setFill(BEAM_EDGE);
            gc.setGlobalAlpha(Math.min(1, alpha * .45));
            gc.fillRect(b.x - 2, top, 4, height);
            gc.setFill(BEAM_CORE);
            gc.setGlobalAlpha(Math.min(1, alpha * .90));
            gc.fillRect(b.x - 1, top, 2, height);
        }
        gc.setFill(RIPPLE);
        for (int i = 0; i < 3; i++) {
            double progress = (elapsed / 4.2 + i / 3.0) % 1;
            drawRipple(gc, progress, pulse);
        }
    }

    private static void drawRipple(GraphicsContext gc, double progress, double pulse) {
        double rx = 13 + 45 * progress, ry = 3 + 7 * progress;
        double centerY = 502 - 147 * progress;
        double peak = Math.min(1, .38 * pulse * Math.sin(Math.PI * progress));
        // Mirror the lower arc around 270 degrees. Subdivide large radii to keep the 2px cells connected.
        double halfArc = Math.toRadians(75);
        int steps = Math.max(20, (int) Math.ceil(rx * halfArc / 2));
        int lastX = -1, lastY = -1;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double angle = t * halfArc;
            int x = 2 * (int) Math.round(rx * Math.sin(angle) / 2);
            int y = 2 * (int) Math.round((centerY + ry * Math.cos(angle)) / 2);
            if (x == lastX && y == lastY) continue;
            lastX = x;
            lastY = y;
            gc.setGlobalAlpha(peak * Math.cos(t * Math.PI / 2));
            gc.fillRect(1052 + x, y, 2, 2);
            if (x != 0) gc.fillRect(1052 - x, y, 2, 2);
        }
    }

    private void resetWind(Wisp w, boolean nearHero) {
        w.travel = 0;
        w.length = range(90, 146); // horizontal projection; tilted strokes reach 157px
        w.speed = range(110, 158);
        w.startX = nearHero ? range(-45, 60) : -w.length;
        w.startY = nearHero ? range(480, 610) : range(435, 730);
        w.span = nearHero ? range(370, 465) : 1280 + 2 * w.length;
    }

    private void drawWind(GraphicsContext gc, Wisp w, double dt, double gust, boolean nearHero) {
        if (w.span <= 0) return;
        w.travel += dt * w.speed * (1 + .28 * (gust - 1));
        if (w.travel >= w.span) {
            if (nearHero) w.span = 0;
            else resetWind(w, false);
            return;
        }
        double fade = Math.min(1, Math.min(w.travel, w.span - w.travel) / w.length);
        gc.setGlobalAlpha(Math.min(.12, .073 + .057 * (gust - 1)) * fade);
        double x = Math.round(w.startX + w.travel), y = Math.round(w.startY - WIND_SLOPE * w.travel);
        gc.drawImage(WIND, x - Math.round(w.length), y, Math.round(w.length),
                Math.round(w.length * WIND_SLOPE + 2));
    }

    private static void glow(GraphicsContext gc, Image image, double x, double y,
                             double radius, double opacity) {
        gc.setGlobalAlpha(Math.min(1, opacity));
        gc.drawImage(image, x - radius, y - radius, 2 * radius, 2 * radius);
    }

    // Bake alpha falloff once; animated halos subsequently change only size and opacity.
    private static Image halo(int rgb) {
        int side = 192;
        int[] pixels = new int[side * side];
        for (int y = 0; y < side; y++) {
            double dy = (y + .5) * 2 / side - 1;
            for (int x = 0; x < side; x++) {
                double dx = (x + .5) * 2 / side - 1;
                double falloff = Math.max(0, 1 - Math.sqrt(dx * dx + dy * dy));
                pixels[y * side + x] = ((int) Math.round(255 * falloff) << 24) | rgb;
            }
        }
        return image(side, side, pixels);
    }

    private static Image streak(int width, int thickness, int rgb) {
        int height = (int) Math.ceil((width - 1) * WIND_SLOPE) + thickness;
        int[] pixels = new int[width * height];
        for (int x = 0; x < width; x++) {
            int y = (int) Math.round((width - 1 - x) * WIND_SLOPE);
            int alpha = (int) Math.round(255.0 * (x + 1) / width);
            for (int line = 0; line < thickness; line++) {
                pixels[(y + line) * width + x] = (alpha << 24) | rgb;
            }
        }
        return image(width, height, pixels);
    }

    private static Image image(int width, int height, int[] argb) {
        WritableImage image = new WritableImage(width, height);
        image.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(),
                argb, 0, width);
        return image;
    }

    private static LinearGradient beamGradient(Color color) {
        return new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.TRANSPARENT), new Stop(.12, color),
                new Stop(.55, color.deriveColor(0, 1, 1, .8)), new Stop(1, Color.TRANSPARENT));
    }

    private double range(double min, double max) { return min + random.nextDouble() * (max - min); }

    private static final class Beam {
        double x, speed, height, distance, travel;
    }

    private static final class Wisp {
        double startX, startY, travel, span, speed, length;
    }
}
