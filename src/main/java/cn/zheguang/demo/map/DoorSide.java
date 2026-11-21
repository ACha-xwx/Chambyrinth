package cn.zheguang.demo.map;

public enum DoorSide {
    NORTH(0, -1),
    EAST(1, 0),
    SOUTH(0, 1),
    WEST(-1, 0);

    private final int dx;
    private final int dy;

    DoorSide(int dx, int dy) {
        this.dx = dx;
        this.dy = dy;
    }

    public int dx() { return dx; }
    public int dy() { return dy; }

    public DoorSide opposite() {
        return values()[(ordinal() + 2) % 4];
    }
}
