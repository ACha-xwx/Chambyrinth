package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.MeadowLayout;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;

/** Low-resolution moving dappled light sampled over the complete room-and-bridge floor plan. */
final class MeadowLighting {
    private static final int SAMPLE = 4;
    private static final double BRIDGE_LIGHT_FEATHER = 20;
    record Palette(String name,int lightRgb,int shadeRgb,int baseAlpha,int dynamicAlpha) { }
    private record Bridge(double x, double y, double width, double height) { }
    private record Canopy(double x, double y) { }

    final Canvas view;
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
    private final GraphicsContext graphics;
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
        view = new Canvas(worldWidth, worldHeight);
        view.setMouseTransparent(true);
        view.setTranslateX(left);
        view.setTranslateY(top);
        pixels = new WritableImage(pixelWidth, pixelHeight);
        writer = pixels.getPixelWriter();
        argb = new int[pixelWidth * pixelHeight];
        graphics = view.getGraphicsContext2D();
        graphics.setImageSmoothing(false);
        floor = new boolean[pixelWidth * pixelHeight];
        coverage = new float[floor.length];
        shade = new float[floor.length];
        bakeFloor();
        render();
    }

    void update(double dt) {
        elapsed += Math.max(0, dt);
        refresh += Math.max(0, dt);
        if (refresh < .10) return;
        refresh %= .10;
        render();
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

    private void bakeFloor() {
        for (int y = 0; y < pixelHeight; y++) for (int x = 0; x < pixelWidth; x++) {
            double wx = left + (x + .5) * SAMPLE, wy = top + (y + .5) * SAMPLE;
            int index = y * pixelWidth + x;
            floor[index] = insideRoom(wx, wy) || insideBridge(wx, wy);
            coverage[index] = (float) (floor[index] ? 1 : bridgeFeather(wx, wy));
            if (!floor[index]) continue;
            double shadow = 0;
            for (Canopy tree : canopies) {
                double dx = wx - tree.x(), dy = wy - tree.y();
                double along = (-dx + dy) * .707;
                double across = (dx + dy) * .707;
                double dist = Math.hypot((along - 22) / 42, across / 30);
                if (dist < 1.15) shadow = Math.max(shadow, Math.clamp((1.15 - dist) * .82, 0, .82));
            }
            shade[index] = (float) shadow;
        }
    }

    private boolean insideRoom(double x, double y) {
        for (RoomNode room : rooms) {
            double cx = room.centerX() * 16.0, cy = room.centerY() * 16.0;
            double dx = x - cx, dy = y - cy;
            if (room.template().shape() == RoomShape.CIRCLE) {
                if (Math.hypot(dx, dy) <= room.template().widthTiles() * 8.0) return true;
            } else if (Math.abs(dx) <= room.template().widthTiles() * 8.0
                    && Math.abs(dy) <= room.template().heightTiles() * 8.0) return true;
        }
        return false;
    }

    private boolean insideBridge(double x, double y) {
        return bridges.stream().anyMatch(b -> x >= b.x() && x < b.x() + b.width()
                && y >= b.y() && y < b.y() + b.height());
    }

    private void render() {
        for (int y = 0; y < pixelHeight; y++) for (int x = 0; x < pixelWidth; x++) {
            int i = y * pixelWidth + x;
            double lightCoverage = coverage[i];
            if (lightCoverage <= 0) {
                argb[i] = 0;
                continue;
            }
            double wx = left + (x + .5) * SAMPLE;
            double wy = top + (y + .5) * SAMPLE;
            double driftX = 14 * Math.sin(elapsed * .21 + wy * .002);
            double driftY = 10 * Math.cos(elapsed * .17 + wx * .0017);
            double broad = Math.sin((wx + driftX) * .014 + (wy + driftY) * .009 + (seed & 1023) * .01);
            double leaf = Math.sin((wx + wy * .4 + driftX) * .041 + elapsed * .32);
            double value = broad * .55 + leaf * .22 - shade[i] * (.74 + .10 * Math.sin(elapsed));
            int alpha = (int) Math.clamp((palette.baseAlpha()+Math.abs(value)*palette.dynamicAlpha())*lightCoverage,
                    0,palette.baseAlpha()+palette.dynamicAlpha());
            int rgb = value < -.12 ? palette.shadeRgb() : palette.lightRgb();
            argb[i] = alpha << 24 | rgb;
        }
        writer.setPixels(0, 0, pixelWidth, pixelHeight, PixelFormat.getIntArgbInstance(),
                argb, 0, pixelWidth);
        graphics.clearRect(0, 0, worldWidth, worldHeight);
        graphics.drawImage(pixels, 0, 0, worldWidth, worldHeight);
    }

    private double bridgeFeather(double x, double y) {
        double nearest = Double.POSITIVE_INFINITY;
        for (Bridge bridge : bridges) {
            double dx = Math.max(Math.max(bridge.x() - x, 0), x - (bridge.x() + bridge.width()));
            double dy = Math.max(Math.max(bridge.y() - y, 0), y - (bridge.y() + bridge.height()));
            nearest = Math.min(nearest, Math.hypot(dx, dy));
        }
        return bridgeFeatherWeight(nearest);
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
