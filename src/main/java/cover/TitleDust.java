package cover;

import java.util.Random;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.BlendMode;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;

/** Two prewarmed pools share a nearest-neighbour atlas of glowing square motes. */
final class TitleDust {
    private static final int TILE = 22, ORIGIN_X = 5, ORIGIN_Y = 3;
    private static final int[] COLORS = {0x58E6FF, 0xB8FBFF, 0x36B9FF, 0xFFE082, 0xFFB74D};
    private static final WritableImage ATLAS = buildAtlas();
    private final Random random = new Random();
    private final Mote[] back = pool(100, false), front = pool(18, true);

    private Mote[] pool(int count, boolean foreground) {
        Mote[] result = new Mote[count];
        for (int i = 0; i < count; i++) {
            Mote p = new Mote(i % 2 == 0);
            reset(p, foreground, .32);
            // Interleave ages so a lower density still covers the full height on the first frame.
            p.age = p.life * ((i * 37 % count + random.nextDouble()) / count);
            p.travel = p.age;
            result[i] = p;
        }
        return result;
    }

    void draw(GraphicsContext gc, boolean foreground, double dt, double elapsed,
              double density, double riseSpeed, double goldRatio, double gust, double offsetX) {
        Mote[] particles = foreground ? front : back;
        double count = Math.min(particles.length, (foreground ? front.length : 85) * density);
        // Both title FX canvases are additive scene nodes. Batch the prelit sprites on each
        // canvas before compositing it, avoiding a separate offscreen blend for every fleck.
        gc.setGlobalBlendMode(BlendMode.SRC_OVER);
        for (int i = 0; i < particles.length; i++) {
            Mote p = particles[i];
            double step = dt;
            if (p.age + dt >= p.life) {
                step = p.age + dt - p.life;
                reset(p, foreground, goldRatio);
            }
            p.age += step;
            double wind = foreground && p.left ? gust : 1;
            p.travel += step * riseSpeed * wind;
            if (i >= count) continue;

            double sway = p.sway * (Math.sin(p.phase + p.travel * p.frequency) - p.initialSine);
            long x = Math.round(p.sourceX + p.drift * p.travel + sway);
            long y = Math.round(p.sourceY - p.speed * p.travel);
            if (y + TILE < 0 || x - ORIGIN_X > 1280) continue;
            double progress = p.age / p.life;
            double fade = Math.min(1, Math.min(progress / .13, (1 - progress) / .25));
            if (foreground) {
                // Include the halo and tail, even at the parallax extremes. Ease out before
                // the menu corridor instead of popping off against an invisible edge.
                double screenLeft = x - ORIGIN_X + offsetX;
                double clearance = p.left ? 450 - (screenLeft + TILE) : screenLeft - 830;
                if (clearance <= 0) continue;
                fade *= Math.min(1, clearance / 24);
            }
            double twinkle = .72 + .28 * Math.sin(elapsed * p.twinkle + p.phase);
            gc.setGlobalAlpha(p.peak * fade * twinkle * Math.min(1, count - i));
            gc.drawImage(ATLAS, p.atlasX, p.atlasY, TILE, TILE,
                    x - ORIGIN_X, y - ORIGIN_Y, TILE, TILE);
        }
        gc.setGlobalAlpha(1);
    }

    private void reset(Mote p, boolean foreground, double goldRatio) {
        p.age = 0;
        p.travel = 0;
        p.life = random.nextDouble(4.8, 8.4);
        p.phase = random.nextDouble(Math.TAU);
        p.initialSine = Math.sin(p.phase);
        p.frequency = random.nextDouble(1.2, 2.1);
        p.sway = random.nextDouble(2, 6);
        p.twinkle = random.nextDouble(1.5, 3.8);
        p.drift = p.left ? random.nextDouble(10, 24) : random.nextDouble(6, 18);
        int size;
        if (foreground) {
            size = random.nextInt(4, 6);
            p.peak = random.nextDouble(.42, .72);
            p.speed = random.nextDouble(45, 88);
            p.sourceX = p.left ? random.nextDouble(20, 390) : random.nextDouble(860, 1250);
            p.sourceY = random.nextDouble(644, 720);
        } else {
            size = random.nextInt(2, 5);
            p.peak = random.nextDouble(.58, .96);
            if (p.left) {
                p.speed = random.nextDouble(34, 72);
                p.sourceX = random.nextDouble(40, 740);
                p.sourceY = random.nextDouble(580, 720);
            } else {
                p.speed = random.nextDouble(55, 115);
                if (random.nextDouble() < .32) {
                    p.sourceX = random.nextDouble(985, 1115);
                    p.sourceY = random.nextDouble(470, 505);
                } else {
                    p.sourceX = random.nextDouble(750, 1230);
                    double stair = 720 - (p.sourceX - 750) * 205 / 480;
                    p.sourceY = Math.clamp(stair + random.nextDouble(-12, 12), 515, 720);
                }
            }
        }
        int tail = p.speed <= 60 ? 0 : p.speed < 83 ? 1 : 2;
        int glint = size >= 4 && random.nextInt(3) == 0 ? 1 : 0;
        int color = random.nextDouble() < goldRatio ? random.nextInt(3, 5) : random.nextInt(3);
        p.atlasX = TILE * ((size - 2) * 6 + tail * 2 + glint);
        p.atlasY = TILE * color;
    }

    private static WritableImage buildAtlas() {
        WritableImage image = new WritableImage(TILE * 24, TILE * COLORS.length);
        PixelWriter pixels = image.getPixelWriter();
        for (int row = 0; row < COLORS.length; row++) {
            int rgb = COLORS[row], y = row * TILE + ORIGIN_Y;
            for (int col = 0; col < 24; col++) {
                int x = col * TILE + ORIGIN_X, size = 2 + col / 6, tail = col / 2 % 3;
                rect(pixels, x - 2, y - 2, size + 4, size + 4, 0x40000000 | rgb);
                if (col % 2 == 1) {
                    rect(pixels, x - 2, y + size / 2, size + 4, 1, 0xb8000000 | rgb);
                    rect(pixels, x + size / 2, y - 2, 1, size + 4, 0xb8000000 | rgb);
                }
                rect(pixels, x, y, size, size, 0xff000000 | rgb);
                if (col % 2 == 1) pixels.setArgb(x + size / 2, y + size / 2, 0xfff4ffff);
                if (tail > 0) {
                    int first = Math.max(1, size - 1), second = Math.max(1, size - 2);
                    rect(pixels, x - 1, y + size + 2, first, first, 0x73000000 | rgb);
                    rect(pixels, x - 2, y + size + first + 4, second, second, 0x38000000 | rgb);
                    if (tail == 2) rect(pixels, x - 3, y + size + first + second + 5, 1, 1, 0x1a000000 | rgb);
                }
            }
        }
        return image;
    }

    private static void rect(PixelWriter pixels, int x, int y, int width, int height, int argb) {
        for (int j = 0; j < height; j++) {
            for (int i = 0; i < width; i++) pixels.setArgb(x + i, y + j, argb);
        }
    }

    private static final class Mote {
        final boolean left;
        double age, life, travel, sourceX, sourceY, speed, drift;
        double phase, initialSine, frequency, sway, twinkle, peak;
        int atlasX, atlasY;
        Mote(boolean left) { this.left = left; }
    }
}
