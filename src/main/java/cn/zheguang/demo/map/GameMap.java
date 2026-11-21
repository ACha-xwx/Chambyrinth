package cn.zheguang.demo.map;

import java.util.List;
import java.util.Map;

public record GameMap(long seed, List<RoomNode> rooms, int entranceId, int exitId,
                      Map<Integer, List<Integer>> adjacency) {
    public GameMap {
        rooms = List.copyOf(rooms);
        adjacency = adjacency.entrySet().stream()
                .collect(java.util.stream.Collectors.toUnmodifiableMap(Map.Entry::getKey, e -> List.copyOf(e.getValue())));
    }

    public RoomNode room(int id) {
        return rooms.stream().filter(room -> room.id() == id).findFirst().orElseThrow();
    }
}
