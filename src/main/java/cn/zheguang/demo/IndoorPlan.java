package cn.zheguang.demo;

import java.util.List;

/** Floor coordinates and wall centre lines in world pixels. A face is drawn toward the camera. */
final class IndoorPlan {
    record Area(int x, int y, int width, int height) {
        boolean contains(int px, int py) {
            return px >= x && px < x + width && py >= y && py < y + height;
        }
    }

    enum Kind { FACE, RIM, SIDE, DOOR }
    record Wall(Kind kind, int x, int y, int length) { }

    static final IndoorPlan HOME = new IndoorPlan(32, 20,
            List.of(new Area(-112,-160,368,320), new Area(-256,-96,144,256)),
            List.of(face(-112,-160,368), face(-256,-96,144), rim(-256,160,512),
                    side(-256,-96,160), side(-112,-160,-96), side(256,-160,160),
                    side(72,-160,-56), face(72,-56,56), door(128,-56), face(160,-56,96),
                    face(-256,40,120), side(-136,40,66), side(-136,124,160)));

    static final IndoorPlan WORKSHOP = new IndoorPlan(22, 16,
            List.of(new Area(-96,-128,272,256), new Area(-176,-96,80,176), new Area(-128,80,32,48)),
            List.of(face(-96,-128,272), face(-176,-96,80), rim(-176,80,48), rim(-128,128,304),
                    side(-176,-96,80), side(-96,-128,-96), side(-128,80,128), side(176,-128,128),
                    side(-24,-128,-30), side(-24,48,128),
                    face(-24,-30,80), door(56,-30), face(88,-30,88)));

    final int width, height;
    final List<Wall> walls;
    private final List<Area> floors;

    private IndoorPlan(int width, int height, List<Area> floors, List<Wall> walls) {
        this.width = width;
        this.height = height;
        this.floors = floors;
        this.walls = walls;
    }

    boolean hasFloor(int x, int y) {
        return floors.stream().anyMatch(area -> area.contains(x, y));
    }

    private static Wall face(int x, int y, int length) { return new Wall(Kind.FACE, x, y, length); }
    private static Wall rim(int x, int y, int length) { return new Wall(Kind.RIM, x, y, length); }
    private static Wall side(int x, int top, int bottom) { return new Wall(Kind.SIDE, x, top, bottom - top); }
    private static Wall door(int x, int y) { return new Wall(Kind.DOOR, x, y, IndoorDoor.SIZE); }

    static final int RISE = 44;
    static final int THICKNESS = 4;

    boolean hasFacadeAt(int x, int y) {
        return walls.stream().anyMatch(w -> w.kind == Kind.FACE && w.y == y
                && w.x <= x && x <= w.x + w.length);
    }
}
