package cover;

import java.util.concurrent.ThreadLocalRandom;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.BlendMode;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

/** A small, stepped sprite animation sampled from the original title illustration. */
final class TitleHeroAnimator {
    private static final int W = 264, H = 272, LEFT = 18, TOP = 311;
    static final int FOOT_Y = TOP + H;
    private static final int LEFT_MARGIN = 12, SPRITE_WIDTH = W + LEFT_MARGIN;
    private static final double GLINT_DURATION = .48;
    private static final double BLINK_DURATION = .15;
    private enum EyePose { OPEN, HALF, CLOSED }
    private static final Color GLINT = Color.web("#F0FFFF");
    private final int[] original = new int[W * H], pixels = new int[SPRITE_WIDTH * H];
    private final double[] scarfWeight = new double[W * H], capeWeight = new double[W * H];
    private final double[] tuftWeight = new double[W * H];
    private final double[] scarfWave = new double[W], capeWave = new double[W];
    private final boolean[] lens = new boolean[W * H];
    private final WritableImage sprite = new WritableImage(SPRITE_WIDTH, H), rim = new WritableImage(W, H);
    private final ImageView view = new ImageView(sprite);
    private double phase, frameClock, glintStart = 4.7, glintTime = -1, rimAlpha;
    private double blinkStart = ThreadLocalRandom.current().nextDouble(1.8, 2.8);
    private boolean secondBlink;
    private EyePose eyePose = EyePose.OPEN;

    TitleHeroAnimator(Image source) {
        // Sample each destination texel at its centre. JavaFX image scaling can interpolate.
        int sw = (int) source.getWidth(), sh = (int) source.getHeight();
        int[] art = new int[sw * sh];
        source.getPixelReader().getPixels(0, 0, sw, sh, PixelFormat.getIntArgbPreInstance(), art, 0, sw);
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int sx = (2 * x + 1) * sw / (2 * W), sy = (2 * y + 1) * sh / (2 * H);
                int i = y * W + x;
                // Shorten the loose end towards its collar so its complete silhouette survives the widest pan.
                double freeEnd = (1 - ramp(18, 90, x)) * ramp(140, 152, y) * (1 - ramp(218, 230, y));
                int scarfX = x - (int) Math.round(18 * freeEnd);
                original[i] = scarfX < 0 ? 0 : art[sy * sw + (2 * scarfX + 1) * sw / (2 * W)];
                prepareWeights(i, sx, sy);
                boolean inGlass = (x >= 159 && x <= 188 && y >= 47 && y <= 67)
                        || (x >= 208 && x <= 240 && y >= 43 && y <= 68);
                int argb = original[i], red = argb >> 16 & 255, blue = argb & 255;
                lens[i] = inGlass && (argb >>> 24) > 192 && blue > 120 && blue > red + 8;
            }
            System.arraycopy(original, y * W, pixels, y * SPRITE_WIDTH + LEFT_MARGIN, W);
        }
        makeRim();
        renderPose(0, 0);
        view.setX(LEFT - LEFT_MARGIN);
        view.setY(TOP);
        view.setFitWidth(SPRITE_WIDTH);
        view.setFitHeight(H);
        view.setSmooth(false);
        view.setMouseTransparent(true);
    }

    ImageView view() { return view; }

    private void prepareWeights(int i, int sx, int sy) {
        if (sx <= 345 && sy >= 360 && sy <= 629) {
            double freeTail = Math.pow((345 - sx) / 345.0, 1.35);
            // Fade to zero at the rifle stock and at the seam where the scarf lies on the cape.
            double belowStock = 1 - ramp(152, 190, sx) * (1 - ramp(452, 470, sy));
            double hem = 563 - .44 * Math.max(0, sx - 220);
            double aboveCape = 1 - ramp(204, 234, sx) * ramp(hem - 5, hem + 8, sy);
            scarfWeight[i] = freeTail * belowStock * aboveCape;
        }
        if (sx >= 225 && sx <= 480 && sy >= 505 && sy <= 658) {
            double hemWeight = Math.max(0, 1 - Math.hypot((sx - 238) / 235.0, (sy - 620) / 127.0));
            double edges = ramp(225, 237, sx) * ramp(505, 538, sy) * (1 - ramp(638, 658, sy));
            // The blue tail crosses the upper left of this rectangular source region.
            double belowScarf = ramp(563 - .44 * (sx - 220), 581 - .44 * (sx - 220), sy);
            capeWeight[i] = hemWeight * edges * belowScarf;
        }
        if (sx >= 370 && sx <= 540 && sy <= 84) {
            tuftWeight[i] = (1 - ramp(0, 84, sy)) * ramp(370, 386, sx) * (1 - ramp(524, 540, sx));
        }
    }

    void update(double dt, double elapsed, double gust, double riseSpeed, double breath) {
        double wind = Math.clamp((gust - 1) / .75, 0, 1);
        phase = (phase + dt * 3.8 * (1 + .6 * wind) * riseSpeed) % (Math.PI * 2);
        frameClock += dt;
        double frameTime = 1 / (14 + 5 * wind);
        if (frameClock >= frameTime) {
            frameClock %= frameTime;
            renderPose(wind, .5 + .5 * Math.sin(elapsed * 2.1));
            if (eyePose != EyePose.OPEN) paintEyes(eyePose);
        }
        updateBlink(elapsed);
        if (elapsed >= glintStart + GLINT_DURATION) {
            glintStart += ThreadLocalRandom.current().nextDouble(4.5, 6.5);
        }
        glintTime = (elapsed - glintStart) / GLINT_DURATION;
        rimAlpha = .12 * breath * breath * breath;
    }

    private void updateBlink(double elapsed) {
        if (elapsed >= blinkStart + BLINK_DURATION) {
            var random = ThreadLocalRandom.current();
            secondBlink = !secondBlink && random.nextDouble() < .20;
            blinkStart += secondBlink ? BLINK_DURATION + .18 : random.nextDouble(2.6, 5.2);
        }
        double age = elapsed - blinkStart;
        EyePose pose = EyePose.OPEN;
        if (age >= 0 && age < BLINK_DURATION) {
            pose = age >= .035 && age < .115 ? EyePose.CLOSED : EyePose.HALF;
        }
        if (pose == eyePose) return;
        eyePose = pose;
        paintEyes(pose);
    }

    private void paintEyes(EyePose pose) {
        paintEye(188, 196, 95, 114, 106, pose);
        paintEye(217, 224, 91, 109, 102, pose);
    }

    private void paintEye(int left, int right, int top, int bottom, int lidY, EyePose pose) {
        // The lid extends one texel onto the adjacent cheek. Erase pupil pixels only inside the eye box.
        int startX = left - 1;
        for (int y = top; y <= bottom; y++) {
            for (int x = startX; x <= right; x++) {
                int texel = original[y * W + x];
                boolean pupil = (texel >>> 24) > 192 && ((texel >> 16) & 255) < 90
                        && ((texel >> 8) & 255) < 90 && (texel & 255) < 100;
                if (pose == EyePose.CLOSED && y >= lidY && y < lidY + 3) {
                    texel = 0xff121212;
                } else if (pose != EyePose.OPEN && x >= left && pupil
                        && (pose == EyePose.CLOSED || y < top + 10)) {
                    texel = 0xfffdd6ba;
                }
                pixels[y * SPRITE_WIDTH + LEFT_MARGIN + x] = texel;
            }
        }
        int destX = LEFT_MARGIN + startX;
        sprite.getPixelWriter().setPixels(destX, top, right - startX + 1, bottom - top + 1,
                PixelFormat.getIntArgbPreInstance(), pixels, top * SPRITE_WIDTH + destX, SPRITE_WIDTH);
    }

    private void renderPose(double wind, double breathing) {
        // All motion is an inverse lookup in the same unwarped image so neighbouring pixels stay filled.
        for (int x = 0; x < W; x++) {
            double toTip = Math.clamp(1 - x / (345.0 * W / 732), 0, 1);
            scarfWave[x] = Math.sin(phase - 3.8 * toTip);
            capeWave[x] = Math.sin(phase - .65 - 3.8 * Math.clamp((173 - x) / 88.0, 0, 1));
        }
        double tuftX = 3.3 * Math.sin(phase + .45), tuftY = 1.65 * (1 + Math.sin(phase + 1.4));
        for (int y = 0; y < 239; y++) {
            for (int x = -LEFT_MARGIN; x < 197; x++) {
                // Continue the free end's movement into the clear margin, sampling the art in its own coordinates.
                int fieldX = Math.max(0, x);
                int i = y * W + fieldX;
                double scarf = scarfWeight[i], cape = capeWeight[i], tuft = tuftWeight[i];
                if (scarf == 0 && cape == 0 && tuft == 0) continue;
                double dx = scarf * 2.3 * scarfWave[fieldX] + cape * (-1.2 + 2 * capeWave[fieldX]) + tuft * tuftX;
                double dy = scarf * ((7.5 + .6 * wind) * scarfWave[fieldX] - 2.7 * wind)
                        + cape * (4 * capeWave[fieldX] - 1.5 * wind) + tuft * tuftY;
                // Keep the stance, face and weapons rigid. The foot-anchored 1.2% breath lifts the cloth.
                dy -= .012 * (H - y) * breathing * Math.min(1, scarf + cape);
                int sampleX = x - 2 * (int) Math.round(dx / 2);
                int sampleY = y - 2 * (int) Math.round(dy / 2);
                int texel = sampleX < 0 || sampleX >= W || sampleY < 0 || sampleY >= H
                        ? 0 : original[sampleY * W + sampleX];
                // Only the cream cape can show beneath the scarf after its dark outline lifts.
                if (x >= 80 && x < 125 && y >= 180 && y < 218) {
                    int base = original[i];
                    int red = base >> 16 & 255, green = base >> 8 & 255, blue = base & 255;
                    if ((texel >>> 24) < (base >>> 24) && red > 130 && green > 130 && blue > 105 && red >= blue) {
                        texel = base;
                    }
                }
                pixels[y * SPRITE_WIDTH + x + LEFT_MARGIN] = texel;
            }
        }
        sprite.getPixelWriter().setPixels(0, 0, SPRITE_WIDTH, H, PixelFormat.getIntArgbPreInstance(), pixels, 0, SPRITE_WIDTH);
    }

    private void makeRim() {
        // Keep the portal reflection inside opaque, right-facing silhouette edges.
        int[] rgba = new int[W * H];
        for (int y = 35; y < H; y++) {
            for (int x = 158; x < W; x++) {
                int i = y * W + x, alpha = original[i] >>> 24;
                if (alpha == 0) continue;
                int depth = 1;
                while (depth <= 8 && x + depth < W && (original[i + depth] >>> 24) > 70) depth++;
                int intensity = (int) (alpha * ramp(158, 218, x) * Math.max(0, (9 - depth) / 8.0));
                rgba[i] = intensity << 24 | 0x83F3FF;
            }
        }
        rim.getPixelWriter().setPixels(0, 0, W, H, PixelFormat.getIntArgbInstance(), rgba, 0, W);
    }

    void drawLight(GraphicsContext gc) {
        gc.save();
        gc.setGlobalBlendMode(BlendMode.ADD);
        gc.setImageSmoothing(false);
        gc.setGlobalAlpha(rimAlpha);
        gc.drawImage(rim, 158, 35, W - 158, H - 35, LEFT + 158, TOP + 35, W - 158, H - 35);
        if (glintTime >= 0 && glintTime < 1) {
            gc.setFill(GLINT);
            gc.setGlobalAlpha(.9 * Math.sin(Math.PI * glintTime));
            int sweep = (int) Math.round(155 + 114 * glintTime);
            for (int y = 43; y <= 68; y++) {
                int x0 = sweep - (y - 43);
                for (int x = x0; x < x0 + 4; x++) {
                    if (x >= 159 && x <= 240 && lens[y * W + x]) gc.fillRect(LEFT + x, TOP + y, 1, 1);
                }
            }
        }
        gc.restore();
    }

    private static double ramp(double low, double high, double value) {
        double t = Math.clamp((value - low) / (high - low), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
