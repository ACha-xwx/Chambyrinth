package cn.zheguang.demo.map;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class MapGenerator {


    private final int stage;
    public MapGenerator() { this(1); }
    public MapGenerator(int stage) { this.stage=stage; }
    public GameMap generate(long seed) {
        for (int attempt = 0; attempt < 12; attempt++) {
            GameMap candidate = create(seed + attempt * 7919L);
            if (candidate != null && MapValidator.validate(candidate).isEmpty()) {
                return new GameMap(seed, candidate.rooms(), candidate.entranceId(), candidate.exitId(), candidate.adjacency());
            }
        }
        GameMap backup = fallback(seed);
        if (!MapValidator.validate(backup).isEmpty()) throw new IllegalStateException("Invalid fallback layout");
        return backup;
    }

    private GameMap create(long seed) {
        Random random = new Random(seed);
        List<RoomSpec> specs = new ArrayList<>();
        Set<Cell> occupied = new LinkedHashSet<>();
        Cell start = new Cell(0, 0);
        occupied.add(start);
        specs.add(new RoomSpec(RoomKind.ENTRANCE, 0, 0));
        RoomKind special = stage < 3 || random.nextDouble() < .65 ? RoomKind.SHOP : RoomKind.ELITE;
        int combatCount = 3 + random.nextInt(3);
        for (int i = 0; i < combatCount; i++) {
            List<Cell> frontier = frontier(occupied);
            // Grow from the first combat room onward so the entrance stays a leaf.
            if (i > 0) frontier.removeIf(cell -> cell.distance(start) == 1);
            Collections.shuffle(frontier, random);
            Cell chosen = frontier.getFirst();
            occupied.add(chosen);
            specs.add(new RoomSpec(RoomKind.COMBAT, chosen.x(), chosen.y()));
        }
        for (RoomKind kind : List.of(RoomKind.EXIT, RoomKind.CHEST, special)) {
            List<Cell> leaves = frontier(occupied);
            leaves.removeIf(cell -> cell.distance(start) <= 1 || cell.neighborsIn(occupied) != 1
                    || specs.stream().anyMatch(room -> room.kind() != RoomKind.COMBAT
                        && cell.distance(new Cell(room.x(), room.y())) == 1));
            Collections.shuffle(leaves, random);
            if (kind == RoomKind.EXIT) {
                leaves.removeIf(cell -> cell.x() == 0 || cell.y() == 0);
                leaves.sort(java.util.Comparator.comparingInt((Cell cell) -> cell.distance(start)).reversed());
            }
            if (leaves.isEmpty()) return null;
            Cell chosen = leaves.getFirst();
            occupied.add(chosen);
            specs.add(new RoomSpec(kind, chosen.x(), chosen.y()));
        }
        return buildMap(seed, specs, random);
    }

    private List<Cell> frontier(Set<Cell> occupied) {
        Set<Cell> options = new LinkedHashSet<>();
        for (Cell cell : occupied) for (DoorSide side : DoorSide.values()) options.add(cell.step(side));
        options.removeAll(occupied);
        return new ArrayList<>(options);
    }

    private record Cell(int x, int y) {
        Cell step(DoorSide side) { return new Cell(x + side.dx(), y + side.dy()); }
        int distance(Cell other) { return Math.abs(x - other.x) + Math.abs(y - other.y); }
        int neighborsIn(Set<Cell> occupied) {
            int count = 0;
            for (DoorSide side : DoorSide.values()) if (occupied.contains(step(side))) count++;
            return count;
        }
    }

    private GameMap buildMap(long seed, List<RoomSpec> specs, Random random) {
        List<RoomNode> rooms = new ArrayList<>();
        Map<Integer, List<Integer>> adjacency = new HashMap<>();
        Map<Long, Integer> positionToId = new HashMap<>();
        for (int i = 0; i < specs.size(); i++) {
            RoomSpec spec = specs.get(i);
            if (positionToId.put(key(spec.x(), spec.y()), i) != null) throw new IllegalStateException("room overlap");
            RoomTemplate template = template(i, spec.kind(), random);
            rooms.add(new RoomNode(i, spec.kind(), spec.x(), spec.y(), template, new EnumMap<>(DoorSide.class)));
            adjacency.put(i, new ArrayList<>());
        }
        for (RoomNode room : rooms) {
            for (DoorSide side : DoorSide.values()) {
                Integer neighborId = positionToId.get(key(room.gridX() + side.dx(), room.gridY() + side.dy()));
                if (neighborId != null && room.id() < neighborId) {
                    adjacency.get(room.id()).add(neighborId);
                    adjacency.get(neighborId).add(room.id());
                    connect(rooms, room.id(), neighborId, side);
                }
            }
        }
        int exitId = rooms.stream().filter(room -> room.kind() == RoomKind.EXIT).findFirst().orElseThrow().id();
        return new GameMap(seed, rooms, 0, exitId, adjacency);
    }

    private GameMap fallback(long seed) {
        List<RoomSpec> specs = List.of(
                new RoomSpec(RoomKind.ENTRANCE, 0, 0), new RoomSpec(RoomKind.COMBAT, 1, 0),
                new RoomSpec(RoomKind.COMBAT, 1, 1), new RoomSpec(RoomKind.COMBAT, 2, 1),
                new RoomSpec(RoomKind.COMBAT, 2, 2), new RoomSpec(RoomKind.COMBAT, 1, -1),
                new RoomSpec(RoomKind.EXIT, 3, 2), new RoomSpec(RoomKind.CHEST, 1, -2),
                new RoomSpec(RoomKind.SHOP, 2, 3));
        return buildMap(seed, specs, new Random(seed));
    }

    private RoomTemplate template(int id, RoomKind kind, Random random) {
        boolean combat = kind == RoomKind.COMBAT || kind == RoomKind.ELITE;
        boolean boss = kind==RoomKind.EXIT && stage==5;
        boolean circle = boss || combat && (id == 3 || id == 4 || id > 4 && random.nextBoolean());
        RoomShape shape = circle ? RoomShape.CIRCLE : RoomShape.RECTANGLE;
        int width;
        if (boss) width=32;
        else if (circle) width = id == 3 || id != 4 && random.nextBoolean() ? 24 : 30;
        else if (combat) width = id == 1 || id != 2 && random.nextBoolean() ? 32 : 24;
        else width = kind == RoomKind.EXIT ? 14 : 16;
        int height = circle ? width : combat ? (width == 32 ? 24 : 18) : 12;
        List<RoomTemplate.Obstacle> obstacles = new ArrayList<>();
        if (kind == RoomKind.COMBAT && random.nextBoolean()) {
            int maxX = width / 2 - 4;
            int maxY = height / 2 - 4;
            obstacles.add(new RoomTemplate.Obstacle(-Math.max(4, maxX / 2), -Math.max(4, maxY / 2), 2, 2));
            obstacles.add(new RoomTemplate.Obstacle(maxX / 2, maxY / 2, 2, 2));
        }
        if (!boss && (!combat || !obstacles.isEmpty() || id % 3 == 0)) {
            // Trunk in a side pocket. The 3-tile-wide routes between doors stay clear.
            obstacles.add(new RoomTemplate.Obstacle(-width / 4, Math.max(2, height / 5), 1, 1,
                    RoomTemplate.ObstacleKind.TREE));
        }
        List<RoomTemplate.InteractionPoint> interactions = switch (kind) {
            case CHEST -> List.of(new RoomTemplate.InteractionPoint("chest", "普通宝箱", new RoomTemplate.Point(48, -32)));
            case SHOP -> List.of(new RoomTemplate.InteractionPoint("shop", "草坪商店", new RoomTemplate.Point(60, -30)));
            case ELITE -> List.of(new RoomTemplate.InteractionPoint("elite", "精英房", new RoomTemplate.Point(68, -18)));
            case EXIT -> List.of(new RoomTemplate.InteractionPoint("portal", "通往下一演示地图", new RoomTemplate.Point(0, 0)));
            default -> List.of();
        };
        return new RoomTemplate("room-%02d-%s-%d".formatted(id, shape.name().toLowerCase(), width),
                shape, width, height, obstacles, new RoomTemplate.Point(0, 0), interactions);
    }

    private void connect(List<RoomNode> rooms, int firstId, int secondId, DoorSide side) {
        RoomNode first = rooms.get(firstId);
        RoomNode second = rooms.get(secondId);
        EnumMap<DoorSide, Integer> firstDoors = new EnumMap<>(DoorSide.class);
        firstDoors.putAll(first.doors());
        firstDoors.put(side, secondId);
        EnumMap<DoorSide, Integer> secondDoors = new EnumMap<>(DoorSide.class);
        secondDoors.putAll(second.doors());
        secondDoors.put(side.opposite(), firstId);
        rooms.set(firstId, new RoomNode(first.id(), first.kind(), first.gridX(), first.gridY(), first.template(), firstDoors));
        rooms.set(secondId, new RoomNode(second.id(), second.kind(), second.gridX(), second.gridY(), second.template(), secondDoors));
    }

    private long key(int x, int y) { return (((long) x) << 32) ^ (y & 0xffffffffL); }
    private record RoomSpec(RoomKind kind, int x, int y) { }
}
