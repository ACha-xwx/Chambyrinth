package com.chambyrinth.map;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class MapValidator {
    private MapValidator() { }

    public static List<String> validate(GameMap map) {
        return validate(map, 5);
    }

    public static List<String> validateRoomStudy(GameMap map) {
        return validate(map, 16);
    }

    private static List<String> validate(GameMap map, int maxCombatRooms) {
        java.util.ArrayList<String> errors = new java.util.ArrayList<>();
        boolean eventFloor=map.rooms().stream().anyMatch(room->room.kind()==RoomKind.EVENT);
        int minimumRooms=eventFloor?8:7, maximumRooms=maxCombatRooms+(eventFloor?5:4);
        if (map.rooms().size() < minimumRooms || map.rooms().size() > maximumRooms)
            errors.add("room count outside "+minimumRooms+".."+maximumRooms);
        if (map.rooms().stream().filter(room -> room.kind() == RoomKind.CHEST).count() != 1) errors.add("expected one chest room");
        if (map.rooms().stream().filter(room -> room.kind() == RoomKind.SHOP || room.kind() == RoomKind.ELITE).count() != 1)
            errors.add("expected one special room");
        if (map.rooms().stream().filter(room -> room.kind() == RoomKind.EVENT).count() > 1)
            errors.add("expected at most one event room");
        if (map.rooms().stream().filter(room -> room.kind() == RoomKind.EXIT).count() != 1) errors.add("expected one exit");
        RoomNode entrance = map.room(map.entranceId());
        RoomNode exit = map.room(map.exitId());
        if (entrance.gridX() == exit.gridX() || entrance.gridY() == exit.gridY()) errors.add("exit route must turn");
        if (map.rooms().stream().filter(room -> room.doors().size() >= 3).count() < 2) errors.add("too few junctions");
        if (map.rooms().stream().map(RoomNode::gridX).distinct().count() < 3
                || map.rooms().stream().map(RoomNode::gridY).distinct().count() < 3) errors.add("layout too narrow");
        Set<String> occupied = new HashSet<>();
        for (RoomNode room : map.rooms()) {
            var template = room.template();
            var spawn = template.spawn();
            int halfWidth = template.widthTiles() * 8;
            int halfHeight = template.heightTiles() * 8;
            if (Math.abs(spawn.x()) + 12 > halfWidth || Math.abs(spawn.y()) + 12 > halfHeight
                    || template.shape() == RoomShape.CIRCLE && Math.hypot(Math.abs(spawn.x()) + 12, Math.abs(spawn.y()) + 12) > halfWidth)
                errors.add("spawn outside room");
            for (var obstacle : template.obstacles()) {
                int x = obstacle.x() * 16, y = obstacle.y() * 16;
                int right = x + obstacle.width() * 16, bottom = y + obstacle.height() * 16;
                if (right > -12 && x < 12 || bottom > -12 && y < 12)
                    errors.add("obstacle obstructs central door route");
                if (spawn.x() + 12 > x && spawn.x() - 12 < right && spawn.y() + 12 > y && spawn.y() - 12 < bottom)
                    errors.add("blocked spawn");
            }
            if (!occupied.add(room.gridX() + ":" + room.gridY())) errors.add("overlapping room coordinates");
        }
        Set<Integer> visited = new HashSet<>();
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        java.util.Map<Integer, Integer> distance = new java.util.HashMap<>();
        distance.put(entrance.id(), 0);
        visited.add(map.entranceId());
        queue.add(map.entranceId());
        while (!queue.isEmpty()) {
            int here = queue.removeFirst();
            for (int next : map.adjacency().get(here)) if (visited.add(next)) {
                distance.put(next, distance.get(here) + 1);
                queue.add(next);
            }
        }
        int mainRooms = distance.getOrDefault(exit.id(), 0) - 1;
        long combat = map.rooms().stream().filter(r -> r.kind() == RoomKind.COMBAT).count();
        if (combat < 3 || combat > maxCombatRooms || mainRooms < 3 || mainRooms > 5 || mainRooms > combat)
            errors.add("ordinary combat rooms outside 3.."+maxCombatRooms+" or main route invalid");
        if (visited.size() != map.rooms().size()) errors.add("map is disconnected");
        if (!visited.contains(map.exitId())) errors.add("exit is unreachable");
        for (RoomNode room : map.rooms()) {
            for (var door : room.doors().entrySet()) {
                RoomNode neighbor = map.room(door.getValue());
                if (!Integer.valueOf(room.id()).equals(neighbor.doors().get(door.getKey().opposite()))) errors.add("unpaired door");
                if (neighbor.gridX() - room.gridX() != door.getKey().dx() || neighbor.gridY() - room.gridY() != door.getKey().dy()) errors.add("door has no corridor");
            }
        }
        return List.copyOf(errors);
    }
}
