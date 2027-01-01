package com.chambyrinth.map;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

public final class MapGenerator {


    private final int stage;
    public MapGenerator() { this(1); }
    public MapGenerator(int stage) { this.stage=stage; }
    public GameMap generate(long seed) {
        return generate(seed, null);
    }

    /** A featured encounter needs a compatible combat room on every route to the exit. */
    public GameMap generate(long seed, Predicate<RoomNode> featuredRoom) {
        int attempts = featuredRoom==null ? 12 : 96;
        for (int attempt = 0; attempt < attempts; attempt++) {
            GameMap candidate = create(seed + attempt * 7919L);
            if (candidate != null && MapValidator.validate(candidate).isEmpty()
                    && (featuredRoom==null || candidate.rooms().stream().filter(featuredRoom).anyMatch(candidate::mustPass))) {
                return new GameMap(seed, candidate.rooms(), candidate.entranceId(), candidate.exitId(), candidate.adjacency());
            }
        }
        GameMap backup = fallback(seed,featuredRoom!=null);
        if (!MapValidator.validate(backup).isEmpty()) throw new IllegalStateException("Invalid fallback layout");
        if (featuredRoom!=null && backup.rooms().stream().filter(featuredRoom).noneMatch(backup::mustPass))
            throw new IllegalStateException("No mandatory room fits the featured encounter");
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
        var fixed = new ArrayList<>(List.of(RoomKind.EXIT, RoomKind.CHEST, special));
        if (hasEventRoom()) fixed.add(RoomKind.EVENT);
        for (RoomKind kind : fixed) {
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
            RoomTemplate template = template(i, spec.kind(), random, seed + 0x9E3779B97F4A7C15L * (i+1));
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

    private GameMap fallback(long seed,boolean featured) {
        if (featured) {
            // The approach has both an east-west and a north-south straight before the exit.
            var special = new Random(seed).nextDouble()<.65 ? RoomKind.SHOP : RoomKind.ELITE;
            var specs=new ArrayList<>(List.of(new RoomSpec(RoomKind.ENTRANCE,0,0),new RoomSpec(RoomKind.COMBAT,1,0),
                    new RoomSpec(RoomKind.COMBAT,2,0),new RoomSpec(RoomKind.COMBAT,2,1),new RoomSpec(RoomKind.COMBAT,2,2),
                    new RoomSpec(RoomKind.COMBAT,1,2),new RoomSpec(RoomKind.EXIT,3,2),new RoomSpec(RoomKind.CHEST,2,-1),
                    new RoomSpec(special,0,2)));
            if(hasEventRoom()) specs.add(new RoomSpec(RoomKind.EVENT,1,3));
            return buildMap(seed,specs,new Random(seed));
        }
        var specs = new ArrayList<>(List.of(
                new RoomSpec(RoomKind.ENTRANCE, 0, 0), new RoomSpec(RoomKind.COMBAT, 1, 0),
                new RoomSpec(RoomKind.COMBAT, 1, 1), new RoomSpec(RoomKind.COMBAT, 2, 1),
                new RoomSpec(RoomKind.COMBAT, 2, 2), new RoomSpec(RoomKind.COMBAT, 1, -1),
                new RoomSpec(RoomKind.EXIT, 3, 2), new RoomSpec(RoomKind.CHEST, 1, -2),
                new RoomSpec(RoomKind.SHOP, 2, 3)));
        if (hasEventRoom()) specs.add(new RoomSpec(RoomKind.EVENT,2,-1));
        return buildMap(seed, specs, new Random(seed));
    }

    private boolean hasEventRoom() { return stage>=2 && stage<=4; }

    private RoomTemplate template(int id, RoomKind kind, Random random, long meadowSeed) {
        boolean combat = kind == RoomKind.COMBAT || kind == RoomKind.ELITE;
        boolean boss = kind==RoomKind.EXIT && (stage==3 || stage==4 || stage==5);
        boolean circle = boss || combat && (id == 3 || id == 4 || id > 4 && random.nextBoolean());
        RoomShape shape = circle ? RoomShape.CIRCLE : RoomShape.RECTANGLE;
        int width;
        if (boss) width=stage==5 ? 32 : 26;
        else if (circle) width = id == 3 || id != 4 && random.nextBoolean() ? 24 : 30;
        else if (combat) width = id == 1 || id != 2 && random.nextBoolean() ? 32 : 24;
        else width = kind == RoomKind.EXIT ? 14 : 16;
        int height = circle ? width : combat ? (width == 32 ? 24 : 18) : 12;
        boolean rocky = kind == RoomKind.COMBAT && random.nextBoolean();
        List<RoomTemplate.InteractionPoint> interactions = switch (kind) {
            case CHEST -> List.of(new RoomTemplate.InteractionPoint("chest", "普通宝箱", new RoomTemplate.Point(0, 0)));
            case SHOP -> List.of(new RoomTemplate.InteractionPoint("shop", "草坪商店", new RoomTemplate.Point(0, 0)));
            case ELITE -> List.of(new RoomTemplate.InteractionPoint("elite", "精英房", new RoomTemplate.Point(68, -18)));
            case EVENT -> List.of(new RoomTemplate.InteractionPoint(eventFixtureId(), eventTitle(), new RoomTemplate.Point(0, 0)));
            case EXIT -> List.of(new RoomTemplate.InteractionPoint("portal", "草坪出口", new RoomTemplate.Point(0, 0)));
            default -> List.of();
        };
        var obstacles = boss || kind == RoomKind.SHOP || kind == RoomKind.EVENT ? List.<RoomTemplate.Obstacle>of()
                : MeadowLayout.solids(shape,width,height,interactions,rocky,meadowSeed);
        return new RoomTemplate("room-%02d-%s-%d".formatted(id, shape.name().toLowerCase(), width),
                shape, width, height, obstacles, new RoomTemplate.Point(0, 0), interactions);
    }

    private String eventFixtureId() {
        return switch(stage) {
            case 2 -> "event-altar";
            case 3 -> "event-trial";
            case 4 -> "event-forge";
            default -> throw new IllegalStateException("event room outside its stage range");
        };
    }
    private String eventTitle() {
        return switch(stage) {
            case 2 -> "旧炉祭坛";
            case 3 -> "试炼钟";
            case 4 -> "改件熔炉";
            default -> throw new IllegalStateException("event room outside its stage range");
        };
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
