package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import java.util.Arrays;
import java.util.regex.Pattern;

import static com.chambyrinth.WorkshopFramePainter.CORNER_FILIGREE;
import static com.chambyrinth.WorkshopFramePainter.WING_SCROLL;
import static com.chambyrinth.WorkshopFramePainter.drawDiamond;
import static com.chambyrinth.WorkshopFramePainter.drawMatrix;

/** The old floor stays live through closing. Only a completely sealed iris can swap floors. */
final class FloorTransfer {
    private static final double CLOSE = .32, HOLD = .24, OPEN = .36;
    private static final int APERTURE = 156;
    private static final int BLADES = 6;
    private static final double SECTOR = Math.TAU / BLADES;
    private static final Color INK = Color.web("#050A14");
    private static final Color STEEL = Color.web("#18274C");
    private static final Color GOLD = Color.web("#D6A03E");
    private static final Color SUN = Color.web("#FFE080");
    private static final Color EMERALD = Color.web("#69ED98");
    private static final Color MINT = Color.web("#D2FFE4");
    private static final Color CYAN = Color.web("#58E6FF");
    private static final Color ICE = Color.web("#DAFDFF");
    private static final Color SILVER = Color.web("#F4FCFF");
    private static final Color DEEP = Color.web("#081D2B");
    private static final Color SEAM = Color.web("#1C3454");
    private static final Color ENAMEL = Color.web("#07101C", .91);

    record Region(String eyebrow, Color accent, Color glint, Color title, int chambers) {
        private static final Pattern MEADOW = Pattern.compile("草坪 ([12])-([1-9][0-9]*)");
        private static final Pattern RIVER = Pattern.compile("运粮河 ([12])-([1-9][0-9]*)");

        static Region of(String destination) {
            var meadow = MEADOW.matcher(destination);
            if (meadow.matches()) {
                String stage = meadow.group(2);
                int count = stage.length() > 1 ? BLADES : Math.min(BLADES, Integer.parseInt(stage));
                return new Region("MEADOW  ·  STAGE " + meadow.group(1) + "-" + stage, EMERALD, MINT, SUN, (1 << count) - 1);
            }
            var river = RIVER.matcher(destination);
            if (river.matches()) {
                String loop = river.group(1), stage = river.group(2);
                int count = stage.length() > 1 ? BLADES : Math.min(BLADES, Integer.parseInt(stage));
                boolean loop2 = "2".equals(loop);
                return new Region("CANAL  ·  STAGE " + loop + "-" + stage,
                        loop2 ? GOLD : EMERALD, loop2 ? SUN : MINT, loop2 ? SILVER : SUN, (1 << count) - 1);
            }
            return switch (destination) {
                case "独立改枪层", "安全工坊" -> new Region("WORKSHOP  ·  工坊", CYAN, ICE, SILVER, 1);
                case "角色之家" -> new Region("SAFEHOUSE  ·  起点", CYAN, ICE, SILVER, 1);
                case "配枪坪", "移动射击场" -> new Region("TRAINING  ·  试炼", CYAN, ICE, SUN, 0b001001);
                case "进阶战术演武场", "双枪快切派生靶", "节奏弹反与空盾救援", "狙击开镜远靶", "满充绝境转机演练" ->
                        new Region("SANDBOX  ·  演武", GOLD, SUN, SILVER, 0b010101);
                case "草坪结算" -> new Region("EXPEDITION  ·  结算", SUN, SILVER, SUN, 0b111111);
                default -> new Region("CHAMBYRINTH", CYAN, ICE, SUN, 1);
            };
        }
    }

    final Canvas view;
    private final Region region;
    private final String title;
    private final Font titleFont;
    private final Art art;
    private final Point2D center, from;
    private Point2D to;
    private final double flash, light, particles;
    private Runnable arrive;
    private double time;

    FloorTransfer(Art art, String destination, Point2D departure, VisualOptions options, Runnable arrive) {
        this.art = art;
        view = new Canvas(art.width * 2, art.height * 2);
        view.setFocusTraversable(true);
        view.getGraphicsContext2D().setImageSmoothing(false);
        center = new Point2D(art.width, art.height);
        from = safeAnchor(departure);
        to = center;
        this.arrive = arrive;
        region = Region.of(destination);
        int units = 0;
        for (int i = 0; i < destination.length(); i++) {
            units += destination.charAt(i) > 0x7F ? 2 : 1;
        }
        if (units >= 16) {
            title = destination;
            titleFont = art.longHeading;
        } else if (units >= 12) {
            title = destination;
            titleFont = art.compactHeading;
        } else {
            // Fusion Pixel has half-width spaces. Keep a full cell between short names and stage numbers.
            var spaced = new StringBuilder();
            for (int i = 0; i < destination.length(); i++) {
                if (i > 0 && destination.charAt(i) != ' ') spaced.append(' ');
                spaced.append(destination.charAt(i));
            }
            title = spaced.toString();
            titleFont = art.heading;
        }
        flash = options.get(VisualOptions.Channel.FLASH);
        light = options.get(VisualOptions.Channel.LIGHT);
        particles = options.get(VisualOptions.Channel.PARTICLES);
        art.dial.light(region);
    }

    private Point2D safeAnchor(Point2D anchor) {
        if (!Double.isFinite(anchor.getX()) || !Double.isFinite(anchor.getY())) return center;
        return new Point2D(Math.clamp(anchor.getX(), 32, view.getWidth() - 32),
                           Math.clamp(anchor.getY(), 32, view.getHeight() - 32));
    }

    void arriveAt(Point2D spawn) {
        to = safeAnchor(spawn);
    }

    boolean advance(double dt) {
        time += dt;
        if (time >= CLOSE && arrive != null) {
            draw(Math.min(time, CLOSE + HOLD));
            Runnable load = arrive;
            arrive = null;
            load.run();
            if (time <= CLOSE + HOLD) return false;
        }
        // Fractional ticks can sum to one ulp below the final boundary.
        if (time >= Math.nextDown(CLOSE + HOLD + OPEN)) return true;
        draw(time);
        return false;
    }

    private static double smooth(double value) {
        double t = Math.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static int grid(double value) {
        return 2 * (int) Math.round(value / 2);
    }

    private double clearance(Point2D anchor) {
        return Math.hypot(Math.max(anchor.getX(), view.getWidth() - anchor.getX()),
                          Math.max(anchor.getY(), view.getHeight() - anchor.getY())) + 8;
    }

    private void draw(double elapsed) {
        double close = Math.min(1, elapsed / CLOSE);
        double hold = Math.clamp((elapsed - CLOSE) / HOLD, 0, 1);
        double open = Math.max(0, (elapsed - (CLOSE + HOLD)) / OPEN);
        boolean locked = close == 1 && open == 0;
        Point2D origin = close < 1 ? from.interpolate(center, close * close * close)
                                  : center.interpolate(to, smooth(open));
        double radius = APERTURE + (clearance(from) - APERTURE) * (1 - close) * (1 - close)
                + (clearance(to) - APERTURE) * open * open * (2 - open);
        // The blades and dial share their travel, with opposite gearing and a short latch kick.
        double turn = 1 - smooth(close) + smooth(open);
        double kick = .12 * Math.sin(Math.PI * Math.min(1, hold * 2));
        double frame = smooth((close - .28) / .38) * (1 - smooth((open - .58) / .4));

        GraphicsContext g = view.getGraphicsContext2D();
        if (locked) {
            g.setFill(DEEP);
            g.fillRect(0, 0, view.getWidth(), view.getHeight());
        } else {
            g.clearRect(0, 0, view.getWidth(), view.getHeight());
        }
        int cx = grid(origin.getX()) / 2, cy = grid(origin.getY()) / 2;
        art.blades(cx, cy, radius, -.69 - 1.48 * turn + kick, frame * light, elapsed);
        double opacity = smooth((close - .52) / .20) * (1 - smooth(open / .34));
        double size = (radius + 6) * (.10 + .90 * smooth((close - .52) / .45));
        art.spin(art.portalCore, cx, cy, size, elapsed * 14 - 1.10, opacity);
        art.spin(art.portalCore, cx, cy, size, -elapsed * 10 + 1.38, .30 * opacity);
        double gear = smooth((close - .26) / .42) * (1 - smooth((open - .24) / .48));
        art.spin(art.dial.clockworkRing, cx, cy, Dial.SIZE * radius / APERTURE, -.58 + 1.58 * turn - .14 * hold, gear);
        if (locked && hold < .40 && flash > 0) art.flashRing(hold / .40, flash);
        art.paint(g);
        if (frame > 0) perimeter(g, frame, elapsed);
        if (locked || open > 0 && open < .24) plaque(g, 1 - smooth(open / .24));
    }

    /**
     * One reusable half-resolution drawing surface per game. Sampling the two sprites here
     * keeps rotated edges on the same 2 px grid as the blades, even at fractional angles.
     */
    static final class Art {
        private static final int[] ARMOR = {0xff0a1526, 0xff070f1d};
        private static final int[] GROOVE = {0xff0f1f36, 0xff0c1a2e};
        private static final int[] BLADE_LIGHT = {0xff58e6ff, 0xff30a1f1};
        private static final int[] BLADE_GOLD = {0xffd6a03e, 0xffffe080};
        private final int width, height;
        private final Font heading, compactHeading, longHeading, caption;
        private final WritableImage portalCore = bakeCore();
        private final Dial dial = new Dial();
        private final int[] pixels;
        private final WritableImage surface;
        private final float[] distance, angle, spiral;

        Art(int screenWidth, int screenHeight, String fontFamily) {
            width = screenWidth / 2;
            height = screenHeight / 2;
            heading = Font.font(fontFamily, 48);
            compactHeading = Font.font(fontFamily, 38);
            longHeading = Font.font(fontFamily, 32);
            caption = Font.font(fontFamily, 24);
            pixels = new int[width * height];
            surface = new WritableImage(width, height);

            // Store just one quadrant, indexed by distance from the moving portal centre.
            distance = new float[pixels.length];
            angle = new float[pixels.length];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int dx = 2 * x + 1, dy = 2 * y + 1;
                    distance[y * width + x] = (float) Math.sqrt(dx * dx + dy * dy);
                    angle[y * width + x] = (float) Math.atan2(dy, dx);
                }
            }
            spiral = new float[(int) Math.hypot(screenWidth, screenHeight) + 1];
            for (int i = 0; i < spiral.length; i++)
                spiral[i] = (float) (.68 * Math.pow(i / 960.0, .85));
        }

        private void blades(int cx, int cy, double radius, double rotation, double illumination, double elapsed) {
            double shaftAngle = Math.toRadians(4 - 10 * elapsed);
            int blue = (int) (illumination * 31);
            int cyan = (int) (illumination * 26);
            for (int y = 0; y < height; y++) {
                int row = (y < cy ? cy - 1 - y : y - cy) * width;
                for (int x = 0; x < width; x++) {
                    int index = row + (x < cx ? cx - 1 - x : x - cx);
                    double d = distance[index];
                    if (d < radius && (illumination == 0 || d >= 660)) {
                        pixels[y * width + x] = 0;
                        continue;
                    }
                    double a = x < cx ? Math.PI - angle[index] : angle[index];
                    if (y < cy) a = -a;
                    int color = 0;
                    if (d >= radius) {
                        int depth = (int) (d - radius);
                        double position = a + Math.TAU - rotation - spiral[depth];
                        int blade = (int) (position / SECTOR);
                        color = armor(blade % 2, position - blade * SECTOR, d, depth);
                    }
                    if (illumination > 0 && d < 660) {
                        if (d < 500) color = tint(color, 0xff2375af, d < 400 ? blue * 2 : blue);
                        double ray = (a - shaftAngle) * 12 / Math.TAU;
                        if (Math.abs(ray - Math.rint(ray)) < .135) color = tint(color, 0xff58e6ff, cyan);
                    }
                    pixels[y * width + x] = color;
                }
            }
        }

        private static int armor(int side, double offset, double radius, int depth) {
            double edge = offset * radius;
            if (edge < 3) return BLADE_LIGHT[side];
            if (edge < 8) return BLADE_GOLD[side];
            if (edge < 14) return 0xff16496e;
            double seam = (offset - .14) * radius;
            if (Math.abs(seam) < 3 && Math.abs(depth % 154 - 132) <= 2) return 0xff845a20;
            if (Math.abs(seam) < 1) return 0xff1c3454;
            return seam > 0 && offset < .35 ? GROOVE[side] : ARMOR[side];
        }

        // Walk each scanline backwards through the transform to sample the nearest source texel.
        private void spin(WritableImage sprite, int cx, int cy, double size, double rotation, double opacity) {
            if (opacity <= 0) return;
            var source = sprite.getPixelReader();
            int side = (int) sprite.getWidth();
            double scale = side / size;
            double cos = Math.cos(rotation) * scale, sin = Math.sin(rotation) * scale;
            int extent = (int) Math.ceil(size / 2);
            int left = Math.max(0, cx - extent), right = Math.min(width, cx + extent);
            int strength = (int) Math.round(opacity * 256);
            for (int y = Math.max(0, cy - extent); y < Math.min(height, cy + extent); y++) {
                double u = side * .5 + (left + .5 - cx) * cos + (y + .5 - cy) * sin;
                double v = side * .5 + (y + .5 - cy) * cos - (left + .5 - cx) * sin;
                for (int x = left; x < right; x++, u += cos, v -= sin) {
                    if (u < 0 || v < 0 || u >= side || v >= side) continue;
                    int sample = source.getArgb((int) u, (int) v);
                    if (sample == 0) continue;
                    int index = y * width + x;
                    pixels[index] = strength == 256 ? sample : tint(pixels[index], sample, strength);
                }
            }
        }

        private void flashRing(double wave, double strength) {
            int alpha = (int) (256 * strength * (1 - wave) * (1 - wave));
            int radius = grid(162 + 146 * wave);
            for (int y = 0; y < radius / 2; y++) {
                int top = (height / 2 - y - 1) * width + width / 2;
                int bottom = (height / 2 + y) * width + width / 2;
                for (int x = 0; x < radius / 2; x++) {
                    if (Math.abs(distance[y * width + x] - radius) > 1) continue;
                    glint(top - 1 - x, alpha);
                    glint(top + x, alpha);
                    glint(bottom - 1 - x, alpha);
                    glint(bottom + x, alpha);
                }
            }
        }

        private void glint(int index, int alpha) {
            pixels[index] = tint(pixels[index], 0xffdafdff, alpha);
        }

        // Interpolate opaque ink over premultiplied ARGB, two independent channels per multiply.
        private static int tint(int base, int ink, int strength) {
            int keep = 256 - strength;
            int rb = (base & 0xff00ff) * keep + (ink & 0xff00ff) * strength;
            int ag = (base >>> 8 & 0xff00ff) * keep + (ink >>> 8 & 0xff00ff) * strength;
            return (rb >>> 8 & 0xff00ff) | (ag & 0xff00ff00);
        }

        private void paint(GraphicsContext g) {
            surface.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbPreInstance(),
                    pixels, 0, width);
            g.drawImage(surface, 0, 0, width * 2, height * 2);
        }
    }

    private void perimeter(GraphicsContext g, double frame, double elapsed) {
        int w = (int) view.getWidth(), h = (int) view.getHeight();
        g.save();
        for (int i = 0; i < 18; i++) {
            int inset = grid(48 + 137 * i % 250 + 8 * Math.sin(elapsed * 2 + i));
            int x = i % 2 == 0 ? inset : w - inset;
            int y = grid(76 + (179 * i + 250) % (h - 136) - elapsed * (14 + i));
            g.setGlobalAlpha(frame * particles * (.84 + .16 * Math.sin(i + 5 * elapsed)));
            g.setFill(i % 3 == 0 ? SUN : CYAN);
            int size = i % 4 == 0 ? 6 : 4;
            g.fillRect(x, y, size, size);
        }
        g.setGlobalAlpha(frame);
        g.setLineWidth(2);
        g.setStroke(SEAM);
        g.strokeRect(21, 21, w - 42, h - 42);
        g.setStroke(STEEL);
        g.strokeRect(29, 29, w - 58, h - 58);
        g.scale(2, 2);
        drawMatrix(g, CORNER_FILIGREE, 6, 6, false, false);
        drawMatrix(g, CORNER_FILIGREE, w / 2 - 38, 6, true, false);
        drawMatrix(g, CORNER_FILIGREE, 6, h / 2 - 38, false, true);
        drawMatrix(g, CORNER_FILIGREE, w / 2 - 38, h / 2 - 38, true, true);
        g.restore();
    }

    private void plaque(GraphicsContext g, double alpha) {
        g.save();
        g.translate(center.getX(), center.getY());
        g.setGlobalAlpha(alpha);
        for (int y = -46; y < 46; y += 2) {
            int half = 272 + grid((45 - Math.abs(y + 1)) * 1.36);
            g.setFill(INK);
            g.fillRect(-half - 4, y, 6, 2);
            g.fillRect(half - 2, y, 6, 2);
            g.setFill(GOLD);
            g.fillRect(-half, y, 4, 2);
            g.fillRect(half - 4, y, 4, 2);
            g.setFill(ENAMEL);
            g.fillRect(-half + 4, y, 2 * half - 8, 2);
        }
        for (int side = -1; side <= 1; side += 2) {
            int y = side < 0 ? -46 : 44;
            g.setFill(GOLD);
            g.fillRect(-272, y, 544, 2);
            g.setFill(side < 0 ? SUN : CYAN);
            g.fillRect(-268, side < 0 ? -42 : 40, 536, 2);
            g.save();
            g.scale(-side, 1);
            drawMatrix(g, WING_SCROLL, -350, -14, false, false);
            drawMatrix(g, WING_SCROLL, -350, 2, false, true);
            g.setFill(INK);
            for (int row = -10; row < 10; row += 2) {
                int span = 11 - Math.abs(row + 1);
                g.fillRect(-332 - span, row, 2 * span, 2);
                g.setFill(region.accent());
                g.fillRect(-332 - span + 4, row, Math.max(0, 2 * span - 8), 2);
                g.setFill(INK);
            }
            drawDiamond(g, -333, -1, region.glint());
            g.restore();
        }
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        text(g, region.eyebrow(), art.caption, -26, region.glint());
        text(g, title, titleFont, 10, region.title());
        g.restore();
    }

    private static void text(GraphicsContext g, String value, Font font, int y, Color color) {
        g.setFont(font);
        g.setFill(INK);
        g.fillText(value, 2, y + 2, 520);
        g.setFill(color);
        g.fillText(value, 0, y, 520);
    }

    private static WritableImage bakeCore() {
        int[] palette = {0xff081d2b, 0xff0d2c42, 0xff16496e, 0xff1a5883, 0xff2375af,
                0xff2c93dc, 0xff30a1f1, 0xff58e6ff, 0xffdafdff};
        int[] pixels = new int[180 * 180];
        for (int y = 0; y < 180; y += 2) {
            for (int x = 0; x < 180; x += 2) {
                int dx = x - 89, dy = y - 89;
                double r = Math.sqrt(dx * dx + dy * dy) / 90;
                if (r > 1) continue;
                double arm = .5 + .5 * Math.cos(3 * Math.atan2(dy, dx) + 5.4 * r);
                int shade = (int) ((.9 + 7.4 * Math.sqrt(r)) * (.48 + .52 * arm));
                int color = palette[Math.min(shade, palette.length - 1)];
                int index = y * 180 + x;
                pixels[index] = pixels[index + 1] = pixels[index + 180] = pixels[index + 181] = color;
            }
        }
        var core = new WritableImage(180, 180);
        core.getPixelWriter().setPixels(0, 0, 180, 180, PixelFormat.getIntArgbPreInstance(), pixels, 0, 180);
        return core;
    }

    /** Art coordinates are half-size. Only the six sockets differ between destinations. */
    private static final class Dial {
        private static final int SIZE = 340, MID = SIZE / 2;
        private static final int BLACK = 0xff050a14, NAVY = 0xff18274c, BLUE = 0xff365280;
        private static final int MID_BLUE = 0xff6e94c6, PALE = 0xffbadaf8, WHITE = 0xfff4fcff;
        private static final int BRASS = 0xffd6a03e, SHADE = 0xff845a20, GOLDEN = 0xffffe080;
        private static final int PRISM = 0xff58e6ff, WELL = 0xff08111f;
        private final WritableImage clockworkRing = new WritableImage(SIZE, SIZE);
        private final int[] pixels = new int[SIZE * SIZE];

        private Dial() {
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    double dx = x + .5 - MID, dy = y + .5 - MID;
                    double radius = Math.sqrt(dx * dx + dy * dy);
                    if (radius < 79 || radius >= 158) continue;
                    int color = rim((int) radius);
                    if (radius >= 147) {
                        double position = Math.atan2(dy, dx) * 24 / Math.TAU;
                        int tooth = (int) Math.round(position);
                        double across = Math.abs(position - tooth) * radius * Math.TAU / 24;
                        double width = 8 - .22 * (radius - 147);
                        if (across > width) continue;
                        if (across > width - 1 || radius >= 157) color = BLACK;
                        else if (radius >= 155 && tooth % 2 == 0) color = BRASS;
                        else color = NAVY;
                    } else if (radius >= 132 && radius <= 141) {
                        double position = Math.atan2(dy, dx) * 96 / Math.TAU;
                        int tick = (int) Math.round(position);
                        boolean major = tick % 4 == 0;
                        if (radius >= (major ? 132 : 136) && Math.abs(position - tick) < (major ? .10 : .06))
                            color = major ? BRASS : BLUE;
                    }
                    pixels[y * SIZE + x] = color;
                }
            }
        }

        private static int rim(int radius) {
            return switch (radius) {
                case 79, 80 -> PRISM;
                case 81, 84, 98, 99, 103, 126, 130, 131, 146 -> BLACK;
                case 82 -> GOLDEN;
                case 83, 128 -> BRASS;
                case 127, 129 -> SHADE;
                case 100, 102, 142, 145 -> NAVY;
                case 101, 143, 144 -> BLUE;
                default -> radius < 126 ? WELL : 0xff0c182a;
            };
        }

        // One transfer owns the layer at a time. Repaint all six sockets, including extinguished ones.
        private void light(Region region) {
            for (int i = 0; i < BLADES; i++) {
                double cos = Math.cos(i * SECTOR), sin = Math.sin(i * SECTOR);
                boolean lit = (region.chambers() & (1 << i)) != 0;
                int conduit = lit ? argb(region.accent()) : 0xff16496e;
                for (int r = 84; r <= 102; r++) {
                    int x = MID + (int) Math.round(r * cos), y = MID + (int) Math.round(r * sin);
                    disc(x, y, 1, BLACK);
                }
                for (int r = 84; r <= 102; r++) {
                    int x = MID + (int) Math.round(r * cos), y = MID + (int) Math.round(r * sin);
                    pixels[y * SIZE + x] = conduit;
                }
                int catchX = MID + (int) Math.round(85 * cos), catchY = MID + (int) Math.round(85 * sin);
                for (int row = -4; row <= 4; row++) {
                    int span = 4 - Math.abs(row);
                    int offset = (catchY + row) * SIZE + catchX;
                    Arrays.fill(pixels, offset - span, offset + span + 1, BRASS);
                    if (span >= 2) Arrays.fill(pixels, offset - span + 2, offset + span - 1, PRISM);
                }
                pixels[catchY * SIZE + catchX] = WHITE;
                chamber(MID + (int) Math.round(115 * cos), MID + (int) Math.round(115 * sin), lit, region);
            }
            clockworkRing.getPixelWriter().setPixels(0, 0, SIZE, SIZE, PixelFormat.getIntArgbPreInstance(),
                    pixels, 0, SIZE);
        }

        private void chamber(int x, int y, boolean lit, Region region) {
            disc(x, y + 1, 16, BLACK);
            disc(x, y, 15, lit ? SHADE : NAVY);
            disc(x, y - 1, 14, lit ? GOLDEN : MID_BLUE);
            disc(x, y, 13, lit ? BRASS : BLUE);
            disc(x, y, 12, NAVY);
            disc(x, y, 10, BLACK);
            for (int i = 0; i < 4; i++) {
                int rx = x + (i % 2 == 0 ? 9 : -9), ry = y + (i < 2 ? -9 : 9);
                disc(rx, ry, 1, lit ? GOLDEN : MID_BLUE);
                pixels[ry * SIZE + rx] = lit ? WHITE : PALE;
            }
            disc(x, y - 1, 8, lit ? BLUE : 0xff081d2b);
            disc(x, y, 7, lit ? 0xff1678a8 : WELL);
            if (lit) {
                disc(x, y, 6, argb(region.accent()));
                disc(x, y - 1, 3, argb(region.glint()));
                disc(x - 2, y - 3, 1, WHITE);
            }
        }

        private void disc(int x, int y, int radius, int color) {
            for (int row = -radius; row <= radius; row++) {
                int span = (int) Math.sqrt(radius * radius - row * row);
                int center = (y + row) * SIZE + x;
                Arrays.fill(pixels, center - span, center + span + 1, color);
            }
        }

        private static int argb(Color color) {
            return 0xff000000 | (int) Math.round(color.getRed() * 255) << 16
                    | (int) Math.round(color.getGreen() * 255) << 8 | (int) Math.round(color.getBlue() * 255);
        }
    }
}
