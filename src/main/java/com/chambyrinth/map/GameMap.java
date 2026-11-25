package com.chambyrinth.map;

import java.util.List;
import java.util.Map;
import java.util.ArrayDeque;
import java.util.HashSet;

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

    /** A fight is mandatory if closing its doors separates the entrance from the exit. */
    public boolean mustPass(RoomNode combat) {
        if (combat.kind()!=RoomKind.COMBAT) return false;
        var visited = new HashSet<Integer>();
        var queue = new ArrayDeque<Integer>();
        visited.add(combat.id());
        visited.add(entranceId);
        queue.add(entranceId);
        while (!queue.isEmpty()) {
            for (int next : adjacency.get(queue.remove())) {
                if (next==exitId) return false;
                if (visited.add(next)) queue.add(next);
            }
        }
        return true;
    }
}
