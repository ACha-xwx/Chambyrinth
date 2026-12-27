package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.MeadowLayout;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;

import java.util.ArrayList;
import java.util.List;

/** Low-resolution moving dappled light sampled over the complete room-and-bridge floor plan. */
final class MeadowLighting {
    private static final int SAMPLE = 4;
    private static final double BRIDGE_LIGHT_FEATHER = 20;
    record Palette(String name,int lightRgb,int shadeRgb,int baseAlpha,int dynamicAlpha) { }
    private record Bridge(double x, double y, double width, double height) { }
    private record Canopy(double x, double y) { }

    final ImageView view;
    private final WritableImage pixels;
    private final PixelWriter writer;
    private final int[] argb;
    private final int pixelWidth, pixelHeight;
    private final int worldWidth, worldHeight;
    private final double left, top;
    private final long seed;
    private final Palette palette;
    private final boolean[] floor;
    private final float[] coverage;
    private final float[] shade;
    private final List<RoomNode> rooms;
    private final List<Bridge> bridges;
    private final List<Canopy> canopies;
    private static final int MARGIN = 96;
    private final double[] colDriftY;
    private int renderedX0, renderedY0, renderedX1, renderedY1;
    private double elapsed;
    private double refresh;

    MeadowLighting(GameMap map, long seed) {
        this(map,seed,1);
    }

    MeadowLighting(GameMap map, long seed, int stage) {
        this.seed = seed;
        palette=paletteFor(stage);
        rooms = map.rooms();
        bridges = bridges(map);
        canopies = canopies(map);
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
        for (RoomNode room : rooms) {
            double cx = room.centerX() * 16.0, cy = room.centerY() * 16.0;
            double halfW = room.template().widthTiles() * 8.0;
            double halfH = room.template().heightTiles() * 8.0;
            minX = Math.min(minX, cx - halfW);
            minY = Math.min(minY, cy - halfH);
            maxX = Math.max(maxX, cx + halfW);
            maxY = Math.max(maxY, cy + halfH);
        }
        for (Bridge bridge : bridges) {
            minX = Math.min(minX, bridge.x());
            minY = Math.min(minY, bridge.y());
            maxX = Math.max(maxX, bridge.x() + bridge.width());
            maxY = Math.max(maxY, bridge.y() + bridge.height());
        }
        left = Math.floor(minX / SAMPLE) * SAMPLE;
        top = Math.floor(minY / SAMPLE) * SAMPLE;
        worldWidth = (int) (Math.ceil(maxX / SAMPLE) * SAMPLE - left);
        worldHeight = (int) (Math.ceil(maxY / SAMPLE) * SAMPLE - top);
        pixelWidth = Math.max(1, worldWidth / SAMPLE);
        pixelHeight = Math.max(1, worldHeight / SAMPLE);
        pixels = new WritableImage(pixelWidth, pixelHeight);
        view = new ImageView(pixels);
        view.setFitWidth(worldWidth);
        view.setFitHeight(worldHeight);
        view.setSmooth(false);
        view.setMouseTransparent(true);
        view.setTranslateX(left);
        view.setTranslateY(top);
        writer = pixels.getPixelWriter();
        argb = new int[pixelWidth * pixelHeight];
        colDriftY = new double[pixelWidth];
        floor = new boolean[pixelWidth * pixelHeight];
        coverage = new float[floor.length];
        shade = new float[floor.length];
        bakeFloor();
        render(0, 0, pixelWidth, pixelHeight);
    }

    static boolean validViewport(double minX, double minY, double maxX, double maxY) {
        return Double.isFinite(minX) && Double.isFinite(minY)
                && Double.isFinite(maxX) && Double.isFinite(maxY)
                && minX < maxX && minY < maxY;
    }

    void update(double dt) {
        update(dt, left, top, left + worldWidth, top + worldHeight);
    }

    void update(double dt, double minX, double minY, double maxX, double maxY) {
        if (!Double.isFinite(dt) || dt <= 0 || !validViewport(minX, minY, maxX, maxY)) return;
        elapsed += dt;
        refresh += dt;
        // Refresh early if a camera cut or zoom exposes samples outside the last upload.
        if (refresh < .10 && Math.max(left, minX) >= left + renderedX0 * SAMPLE
                && Math.max(top, minY) >= top + renderedY0 * SAMPLE
                && Math.min(left + worldWidth, maxX) <= left + renderedX1 * SAMPLE
                && Math.min(top + worldHeight, maxY) <= top + renderedY1 * SAMPLE) return;
        refresh %= .10;
        int x0 = Math.max(0, (int) Math.floor((minX - MARGIN - left) / SAMPLE));
        int y0 = Math.max(0, (int) Math.floor((minY - MARGIN - top) / SAMPLE));
        int x1 = Math.min(pixelWidth, (int) Math.ceil((maxX + MARGIN - left) / SAMPLE));
        int y1 = Math.min(pixelHeight, (int) Math.ceil((maxY + MARGIN - top) / SAMPLE));
        if (x1 > x0 && y1 > y0) render(x0, y0, x1, y1);
    }

    double left() { return left; }
    double top() { return top; }
    int worldWidth() { return worldWidth; }
    int worldHeight() { return worldHeight; }
    boolean covers(double x, double y) {
        int ix = (int) Math.floor((x - left) / SAMPLE);
        int iy = (int) Math.floor((y - top) / SAMPLE);
        return ix >= 0 && iy >= 0 && ix < pixelWidth && iy < pixelHeight && floor[iy * pixelWidth + ix];
    }
    int pixelArgb(int x, int y) { return pixels.getPixelReader().getArgb(x, y); }
    Palette palette() { return palette; }

    static Palette paletteFor(int stage) {
        return switch(stage) {
            case 1 -> new Palette("清晨微光",0xf1d99a,0x779cac,5,25);
            case 2 -> new Palette("午后暖阳",0xffe5a0,0x668fa2,7,28);
            case 3 -> new Palette("林荫斜照",0xb9d39b,0x416558,10,30);
            case 4 -> new Palette("琥珀黄昏",0xf5a653,0x754752,15,32);
            case 5 -> new Palette("幽暗青暮",0x74cfdb,0x183354,20,34);
            default -> throw new IllegalArgumentException("stage must be between 1 and 5");
        };
    }

    // Sample centres are half a cell from the origin. Bounds use an exclusive end.
    private static int first(double offset) {
        return Math.max(0, (int) Math.ceil(offset / SAMPLE - .5));
    }

    private static int end(double offset, int limit) {
        return Math.min(limit, (int) Math.floor(offset / SAMPLE - .5) + 1);
    }

    private void markFloor(int i) {
        floor[i] = true;
        coverage[i] = 1;
    }

    private void bakeFloor() {
        for (RoomNode room : rooms) {
            double cx = room.centerX() * 16.0, cy = room.centerY() * 16.0;
            boolean circle = room.template().shape() == RoomShape.CIRCLE;
            double rx = room.template().widthTiles() * 8.0;
            double ry = circle ? rx : room.template().heightTiles() * 8.0;
            int x0 = first(cx - rx - left), x1 = end(cx + rx - left, pixelWidth);
            int y0 = first(cy - ry - top), y1 = end(cy + ry - top, pixelHeight);
            for (int y = y0; y < y1; y++) {
                double dy = top + (y + .5) * SAMPLE - cy;
                for (int x = x0; x < x1; x++) {
                    if (!circle || Math.hypot(left + (x + .5) * SAMPLE - cx, dy) <= rx)
                        markFloor(y * pixelWidth + x);
                }
            }
        }
        for (Bridge b : bridges) {
            int x0 = first(b.x - left), x1 = Math.min(pixelWidth, first(b.x + b.width - left));
            int y0 = first(b.y - top), y1 = Math.min(pixelHeight, first(b.y + b.height - top));
            for (int y = y0; y < y1; y++)
                for (int x = x0; x < x1; x++) markFloor(y * pixelWidth + x);
        }
        for (Bridge b : bridges) {
            double pad = BRIDGE_LIGHT_FEATHER;
            int x0 = first(b.x - pad - left), x1 = end(b.x + b.width + pad - left, pixelWidth);
            int y0 = first(b.y - pad - top), y1 = end(b.y + b.height + pad - top, pixelHeight);
            for (int y = y0; y < y1; y++) {
                double wy = top + (y + .5) * SAMPLE;
                double dy = Math.max(Math.max(b.y - wy, 0), wy - (b.y + b.height));
                for (int x = x0; x < x1; x++) {
                    int i = y * pixelWidth + x;
                    if (floor[i]) continue;
                    double wx = left + (x + .5) * SAMPLE;
                    double dx = Math.max(Math.max(b.x - wx, 0), wx - (b.x + b.width));
                    coverage[i] = Math.max(coverage[i], (float) bridgeFeatherWeight(Math.hypot(dx, dy)));
                }
            }
        }
        for (Canopy tree : canopies) {
            // The rotated ellipse reaches at most 22 + 42 * 1.15 pixels from the tree.
            int x0 = first(tree.x - 88 - left), x1 = end(tree.x + 88 - left, pixelWidth);
            int y0 = first(tree.y - 88 - top), y1 = end(tree.y + 88 - top, pixelHeight);
            for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) {
                int i = y * pixelWidth + x;
                if (!floor[i]) continue;
                double dx = left + (x + .5) * SAMPLE - tree.x;
                double dy = top + (y + .5) * SAMPLE - tree.y;
                double along = (-dx + dy) * .707;
                double across = (dx + dy) * .707;
                double dist = Math.hypot((along - 22) / 42, across / 30);
                if (dist < 1.15) shade[i] = Math.max(shade[i], (float) Math.clamp((1.15 - dist) * .82, 0, .82));
            }
        }
    }

    private void render(int x0, int y0, int x1, int y1) {
        double shadeWeight = .74 + .10 * Math.sin(elapsed);
        for (int x = x0; x < x1; x++) {
            double wx = left + (x + .5) * SAMPLE;
            colDriftY[x] = 10 * Math.cos(elapsed * .17 + wx * .0017);
        }
        for (int y = y0; y < y1; y++) {
            double wy = top + (y + .5) * SAMPLE;
            double driftX = 14 * Math.sin(elapsed * .21 + wy * .002);
            for (int x = x0; x < x1; x++) {
                int i = y * pixelWidth + x;
                double lightCoverage = coverage[i];
                if (lightCoverage <= 0) continue;
                double wx = left + (x + .5) * SAMPLE;
                double driftY = colDriftY[x];
                double broad = Math.sin((wx + driftX) * .014 + (wy + driftY) * .009 + (seed & 1023) * .01);
                double leaf = Math.sin((wx + wy * .4 + driftX) * .041 + elapsed * .32);
                double value = broad * .55 + leaf * .22 - shade[i] * shadeWeight;
                int alpha = (int) Math.clamp((palette.baseAlpha()+Math.abs(value)*palette.dynamicAlpha())*lightCoverage,
                        0,palette.baseAlpha()+palette.dynamicAlpha());
                int rgb = value < -.12 ? palette.shadeRgb() : palette.lightRgb();
                argb[i] = alpha << 24 | rgb;
            }
        }
        writer.setPixels(x0, y0, x1 - x0, y1 - y0, PixelFormat.getIntArgbInstance(),
                argb, y0 * pixelWidth + x0, pixelWidth);
        renderedX0 = x0;
        renderedY0 = y0;
        renderedX1 = x1;
        renderedY1 = y1;
    }

    static double bridgeFeatherWeight(double distance) {
        double progress = Math.clamp(1 - distance / BRIDGE_LIGHT_FEATHER, 0, 1);
        return progress * progress * (3 - 2 * progress);
    }

    private static List<Bridge> bridges(GameMap map) {
        List<Bridge> result = new ArrayList<>();
        for (RoomNode room : map.rooms()) for (var door : room.doors().entrySet()) {
            if (room.id() > door.getValue()) continue;
            RoomNode next = map.room(door.getValue());
            double cx = room.centerX() * 16.0, cy = room.centerY() * 16.0;
            double nx = next.centerX() * 16.0, ny = next.centerY() * 16.0;
            double width = room.template().widthTiles() * 16.0;
            double height = room.template().heightTiles() * 16.0;
            double nextWidth = next.template().widthTiles() * 16.0;
            double nextHeight = next.template().heightTiles() * 16.0;
            DoorSide side = door.getKey();
            if (side.dx() != 0) {
                double a = cx + side.dx() * width / 2, b = nx - side.dx() * nextWidth / 2;
                result.add(new Bridge(Math.min(a,b), cy - 32, Math.abs(a-b), 64));
            } else {
                double a = cy + side.dy() * height / 2, b = ny - side.dy() * nextHeight / 2;
                result.add(new Bridge(cx - 32, Math.min(a,b), 64, Math.abs(a-b)));
            }
        }
        return List.copyOf(result);
    }

    private static List<Canopy> canopies(GameMap map) {
        List<Canopy> result = new ArrayList<>();
        for (RoomNode room : map.rooms()) for (RoomTemplate.Obstacle obstacle : room.template().obstacles()) {
            if (obstacle.kind() != RoomTemplate.ObstacleKind.TREE) continue;
            double x = room.centerX() * 16.0 + MeadowLayout.footX(obstacle);
            double y = room.centerY() * 16.0 + MeadowLayout.footY(obstacle);
            result.add(new Canopy(x, y));
        }
        return List.copyOf(result);
    }
}
