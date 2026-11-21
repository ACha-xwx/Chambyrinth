package cn.zheguang.demo.map;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

public record RoomNode(int id, RoomKind kind, int gridX, int gridY, RoomTemplate template,
                       Map<DoorSide, Integer> doors) {
    public RoomNode {
        doors = Map.copyOf(new EnumMap<>(doors));
    }

    public int centerX() { return gridX * 40; }
    public int centerY() { return gridY * 40; }
    public Set<DoorSide> doorSides() { return doors.keySet(); }
}
