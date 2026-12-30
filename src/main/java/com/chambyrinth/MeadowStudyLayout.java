package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.MapGenerator;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import javafx.geometry.Point2D;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.HashSet;

import static com.chambyrinth.MeadowStudyLayout.Kind.*;
import static com.chambyrinth.map.RoomTemplate.ObstacleKind.TREE;

/** Room-local prop centres and opening formations, in native pixels. */
enum MeadowStudyLayout {
    DEPOT(2, "meadow-crate-depot", "运粮场", "depot-floor", 22, 16, DoorSide.EAST,
            List.of(tree(-9,-6), tree(8,5)),
            List.of(new Prop(STONE,48,-35), new Prop(STONE,48,35),
                    new Prop(CRATE,48,-8), new Prop(CRATE,48,8),
                    new Prop(FIRE,-64,-50)),
            new Point2D(-35,-71), List.of(new Point2D(-18,-36), new Point2D(-60,-20),
                    new Point2D(-118,-21), new Point2D(-102,39), new Point2D(-47,51))),
    FLOUR_YARD(3, "meadow-flour-yard", "晒粉场", "flour-floor", 20, 16, DoorSide.SOUTH,
            List.of(tree(-8,-6), tree(7,-6)),
            List.of(new Prop(STONE,-62,4), new Prop(STONE,62,4), new Prop(FLOUR,25,43), new Prop(FLOUR,-29,-38)),
            new Point2D(0,-58), List.of(new Point2D(-44,-73), new Point2D(47,-64),
                    new Point2D(-103,-43), new Point2D(-100,36), new Point2D(100,28))),
    RUINS(4, "meadow-broken-walls", "断垣庭", "ruins-floor", 22, 18, DoorSide.NORTH,
            List.of(tree(-9,-6), tree(8,5)),
            List.of(new Prop(WEATHERED_WALL,-34,-58), new Prop(WEATHERED_WALL,34,0),
                    new Prop(WEATHERED_WALL,-34,58)),
            new Point2D(18,97), List.of(new Point2D(-103,-2), new Point2D(116,-37),
                    new Point2D(-105,42), new Point2D(90,54), new Point2D(-23,99))),
    THRESHING_YARD(8, "meadow-threshing-yard", "晒谷坪", "harvest-floor", 24, 18, DoorSide.EAST,
            List.of(tree(9,-6), tree(-10,6)),
            List.of(new Prop(CRATE,122,111), new Prop(CRATE,151,111), new Prop(FLOUR,66,48)),
            new Point2D(-24,-77), List.of(new Point2D(-124,-36), new Point2D(-68,-60),
                    new Point2D(-102,18), new Point2D(33,97), new Point2D(-42,86))),
    CHANNEL_MEADOW(9, "meadow-channel-bank", "渠口草场", "channel-floor", 24, 18, DoorSide.NORTH,
            List.of(tree(-10,-5), tree(8,6)),
            List.of(new Prop(FLOUR,-11,64)),
            new Point2D(74,110), List.of(new Point2D(-122,-91), new Point2D(-92,-57),
                    new Point2D(-55,61), new Point2D(107,70), new Point2D(7,72))),
    SHUTTLE_YARD(10, "meadow-shuttle-yard", "浅渠货场", "shuttle-floor", 24, 18, DoorSide.NORTH,
            List.of(tree(8,-4), tree(-10,6)),
            List.of(new Prop(CRATE,-137,73), new Prop(CRATE,-112,80), new Prop(CRATE,-87,85)),
            new Point2D(49,88), List.of(new Point2D(62,-90), new Point2D(105,-55),
                    new Point2D(-78,66), new Point2D(-23,99), new Point2D(116,53))),
    CHARCOAL_YARD(11, "meadow-charcoal-yard", "窑前堆场", "charcoal-floor", 22, 16, DoorSide.SOUTH,
            List.of(tree(-9,-6), tree(8,5)),
            List.of(new Prop(FIRE,-68,12), new Prop(FIRE,64,32), new Prop(FIRE,-116,72)),
            new Point2D(101,-12), List.of(new Point2D(52,-77), new Point2D(96,-83),
                    new Point2D(9,-100), new Point2D(-100,-45), new Point2D(-121,-79))),
    MUSHROOM_GARDEN(12, "meadow-mushroom-garden", "林下菌圃", "mushroom-floor", 22, 16, DoorSide.NORTH,
            List.of(tree(-9,-4), tree(8,5)),
            List.of(new Prop(STONE,56,-35), new Prop(MUSHROOM,-78,-26),
                    new Prop(MUSHROOM,-25,2), new Prop(MUSHROOM,28,30)),
            new Point2D(90,76), List.of(new Point2D(-50,47), new Point2D(-93,53),
                    new Point2D(-116,15), new Point2D(43,87), new Point2D(113,2))),
    SPIKE_GATE(13, "meadow-spike-gate", "旧哨口", "spike-gate-floor", 22, 16, DoorSide.SOUTH,
            List.of(tree(-9,-6), tree(8,5)),
            List.of(new Prop(WALL,-134,0),
                    new Prop(SPIKE,-80,0), new Prop(SPIKE,-57,0), new Prop(SPIKE,-34,0),
                    new Prop(SPIKE,-11,0), new Prop(SPIKE,12,0), new Prop(SPIKE,35,0), new Prop(SPIKE,58,0)),
            new Point2D(51,-87), List.of(new Point2D(-50,61), new Point2D(48,67),
                    new Point2D(108,85), new Point2D(-63,-74), new Point2D(117,-48))),
    SPIKE_COURT(14, "meadow-spike-court", "环刺庭", "spike-court-floor", 22, 16, DoorSide.SOUTH,
            List.of(tree(-9,-6), tree(9,4)),
            spikeCourtProps(), new Point2D(13,-35), List.of(new Point2D(-126,10), new Point2D(118,-2),
                    new Point2D(-61,96), new Point2D(-58,21), new Point2D(57,-17))),
    SPIKE_PASSAGE(15, "meadow-spike-passage", "折径廊", "spike-passage-floor", 22, 16, DoorSide.NORTH,
            List.of(tree(-9,-6), tree(8,5)),
            List.of(new Prop(BLUE_WALL,-116,-38), new Prop(BLUE_WALL,116,38),
                    new Prop(SPIKE,-56,-38), new Prop(SPIKE,-33,-38), new Prop(SPIKE,-10,-38), new Prop(SPIKE,13,-38),
                    new Prop(SPIKE,-13,38), new Prop(SPIKE,10,38), new Prop(SPIKE,33,38), new Prop(SPIKE,56,38)),
            new Point2D(99,83), List.of(new Point2D(-63,-83), new Point2D(68,-76), new Point2D(-50,1),
                    new Point2D(60,2), new Point2D(-96,82))),
    TWIN_GATES(16, "meadow-twin-gates", "双闸径", "twin-gates-floor", 22, 16, DoorSide.SOUTH,
            List.of(tree(-9,-6), tree(8,5)),
            List.of(new Prop(TEMPLE_WALL,-124,0), new Prop(WEATHERED_WALL,0,0), new Prop(TEMPLE_WALL,124,0),
                    new Prop(SPIKE,-73,0), new Prop(SPIKE,-52,0), new Prop(SPIKE,52,0,1), new Prop(SPIKE,73,0,1)),
            new Point2D(55,-76), List.of(new Point2D(0,66), new Point2D(-120,65), new Point2D(120,65),
                    new Point2D(-102,-62), new Point2D(122,-55))),
    BLAST_GAP(17, "meadow-blast-gap", "窑墙豁口", "blast-gap-floor", 22, 16, DoorSide.NORTH,
            List.of(tree(-9,-6), tree(8,5)),
            List.of(new Prop(WEATHERED_WALL,-124,0), new Prop(BLUE_WALL,0,0), new Prop(TEMPLE_WALL,124,0),
                    new Prop(FIRE,-66,0), new Prop(SPIKE,66,0)),
            new Point2D(50,87), List.of(new Point2D(-120,-53), new Point2D(13,-49), new Point2D(111,-76),
                    new Point2D(-65,53), new Point2D(105,66))),
    ROTOR_YARD(18, "meadow-rotor-yard", "五轴场", "rotor-yard-floor", 22, 18, DoorSide.SOUTH,
            List.of(tree(-9,-6), tree(9,6)),
            List.of(new Prop(BLADE,-55,75), new Prop(BLADE,55,75), new Prop(BLADE,89,-29),
                    new Prop(BLADE,0,-93), new Prop(BLADE,-89,-29)),
            new Point2D(31,-49), List.of(new Point2D(0,39), new Point2D(-110,22), new Point2D(110,22),
                    new Point2D(-51,-60), new Point2D(69,-72))),
    CROSS_WALL_COURT(19, "meadow-cross-wall-court", "十字垣庭", "cross-wall-floor", 22, 18, DoorSide.SOUTH,
            List.of(tree(-9,-6), tree(8,6)),
            List.of(new Prop(WEATHERED_WALL_LONG,0,0),
                    new Prop(WEATHERED_WALL_SIDE,0,-38), new Prop(WEATHERED_WALL_SIDE,0,36),
                    new Prop(FIRE,-36,-36), new Prop(FIRE,36,32),
                    new Prop(FLOUR,36,-36), new Prop(FLOUR,-36,32)),
            new Point2D(102,-72), List.of(new Point2D(-79,51), new Point2D(75,58), new Point2D(-57,-72),
                    new Point2D(62,-105), new Point2D(-114,-24))),
    CRATE_LANES(20, "meadow-crate-lanes", "箱阵货场", "crate-lanes-floor", 22, 18, DoorSide.NORTH,
            List.of(), crateLanesProps(),
            new Point2D(11,103), List.of(new Point2D(-41,-86), new Point2D(41,-80), new Point2D(-49,5),
                    new Point2D(57,8), new Point2D(-46,91)));

    enum Kind { ICE, STONE, FLOUR, CRATE, FIRE, POISON, BLADE, WALL, SPIKE, TEMPLE_WALL, BLUE_WALL, BLUE_WALL_SIDE, WEATHERED_WALL, WEATHERED_WALL_LONG, WEATHERED_WALL_SIDE, MUSHROOM }
    record Prop(Kind kind, int x, int y, int spikeGroup) {
        Prop(Kind kind,int x,int y) { this(kind,x,y,0); }
    }

    final int roomId;
    final String id, title, floor;
    final int width, height;
    final DoorSide previewEntry;
    final List<RoomTemplate.Obstacle> scenery;
    final List<Prop> props;
    private final Point2D ranged;
    private final List<Point2D> scouts;

    MeadowStudyLayout(int roomId, String id, String title, String floor, int width, int height,
                      DoorSide previewEntry, List<RoomTemplate.Obstacle> scenery, List<Prop> props,
                      Point2D ranged, List<Point2D> scouts) {
        this.roomId = roomId;
        this.id = id;
        this.title = title;
        this.floor = floor;
        this.width = width;
        this.height = height;
        this.previewEntry = previewEntry;
        this.scenery = scenery;
        this.props = props;
        this.ranged = ranged;
        this.scouts = scouts;
    }

    boolean hasEnvironmentalTraps() {
        return props.stream().anyMatch(prop -> switch (prop.kind()) {
            case BLADE, FIRE, SPIKE, POISON, MUSHROOM -> true;
            default -> false;
        });
    }

    static MeadowStudyLayout forRoom(RoomNode room) {
        for (var layout : values()) if (layout.id.equals(room.template().id())) return layout;
        return null;
    }

    boolean hasBoat() {
        return this==CHANNEL_MEADOW || this==SHUTTLE_YARD;
    }

    Point2D propPosition(RoomTemplate.MeadowPlacement placement,Prop prop) {
        int y = prop.y();
        if (this==DEPOT && prop.kind()==FIRE && placement!=null && placement.alternateProps()) y-=12;
        int x = prop.x();
        if (this==CHANNEL_MEADOW && placement!=null) x += placement.dockX()-24;
        if (this==SHUTTLE_YARD && placement!=null && placement.alternateProps()) x += 32;
        return transform(placement,x,y);
    }

    private static RoomTemplate.Obstacle tree(int x, int y) {
        return new RoomTemplate.Obstacle(x,y,1,1,TREE);
    }

    private static List<Prop> spikeCourtProps() {
        var props = new ArrayList<>(List.of(new Prop(TEMPLE_WALL,-16,-12), new Prop(WEATHERED_WALL,-122,84)));
        for (int x=-92; x<=92; x+=23) {
            props.add(new Prop(SPIKE,x,-54));
            props.add(new Prop(SPIKE,x,54));
        }
        // Opposite breaks give the outer track a way into the court during an eruption.
        for (int y : List.of(-32,-10,32)) {
            props.add(new Prop(SPIKE,-92,y));
            props.add(new Prop(SPIKE,92,-y));
        }
        return List.copyOf(props);
    }

    private static List<Prop> crateLanesProps() {
        var props = new ArrayList<Prop>();
        for (int x=-104; x<=104; x+=26) {
            props.add(new Prop(x==52 ? FIRE : CRATE,x,-36));
            props.add(new Prop(x==-52 ? FIRE : CRATE,x,36));
        }
        for (int x : List.of(-104,-78,78,104)) {
            for (int y : List.of(-90,-64,64,90)) {
                boolean poison = (x==-104 && y==-64) || (x==104 && y==64);
                props.add(new Prop(poison ? POISON : CRATE,x,y));
            }
        }
        return List.copyOf(props);
    }

    List<Point2D> opening(ArenaGrid grid,List<EnemyKind> kinds,List<Point2D> sites,Random random,boolean preview) {
        var placement = grid.room.template().meadow();
        var center = new Point2D(grid.room.centerX()*16,grid.room.centerY()*16);
        if (!preview && hasBoat()) {
            var banks = grid.ferryOpening(random,kinds);
            if (!banks.isEmpty()) return banks;
        }
        var remaining = new ArrayList<>(sites);
        var result = new ArrayList<Point2D>();
        int scout = 0;
        for (var kind : kinds) {
            var marker = kind.ranged() ? ranged : scouts.get(scout++ % scouts.size());
            var preferred = center.add(transform(placement,marker.getX(),marker.getY()));
            if (preview) {
                result.add(preferred);
            } else {
                remaining.sort(Comparator.comparingDouble(preferred::distance));
                result.add(remaining.remove(random.nextInt(Math.min(2,remaining.size()))));
            }
        }
        return result;
    }

    private int firstFloor() {
        return switch (this) {
            case THRESHING_YARD, DEPOT, FLOUR_YARD -> 1;
            case RUINS, CHARCOAL_YARD, MUSHROOM_GARDEN, CROSS_WALL_COURT, CRATE_LANES -> 2;
            default -> 3;
        };
    }

    static boolean isLargeGrassland(RoomNode room) {
        return room.kind()==RoomKind.COMBAT && room.template().widthTiles()>=30 && forRoom(room)==null;
    }

    private record Candidate(MeadowStudyLayout layout, RoomTemplate.MeadowPlacement placement) { }

    private static MeadowStudyLayout feature(long seed,int floor) {
        return switch (floor) {
            case 3 -> new Random(seed * 0x9E3779B97F4A7C15L).nextBoolean() ? CHANNEL_MEADOW : SHUTTLE_YARD;
            case 4 -> ROTOR_YARD;
            default -> null;
        };
    }

    private boolean fitsFeature(RoomNode room) {
        return room.kind()==RoomKind.COMBAT && (fitsDoors(room.doorSides(),false,false)
                || hasBoat() && fitsDoors(room.doorSides(),true,false));
    }

    static GameMap baseMap(long seed,int floor) {
        var generator = new MapGenerator(floor);
        var featured = feature(seed,floor);
        return featured==null ? generator.generate(seed) : generator.generate(seed,featured::fitsFeature);
    }

    static GameMap campaign(long seed, int floor) {
        var appearances = new EnumMap<MeadowStudyLayout,Integer>(MeadowStudyLayout.class);
        // Recreate earlier draws from the run seed so a floor jump and a normal playthrough agree.
        for (int earlier=1; earlier<floor; earlier++) {
            var previous = baseMap(seed-floor+earlier,earlier);
            selectFloor(previous,earlier,appearances);
        }
        return selectFloor(baseMap(seed,floor),floor,appearances);
    }

    private static GameMap selectFloor(GameMap map,int floor,Map<MeadowStudyLayout,Integer> appearances) {
        var selected = new HashMap<Integer,RoomNode>();
        var featured = feature(map.seed(),floor);
        var onFloor = EnumSet.noneOf(MeadowStudyLayout.class);
        int featureId = -1;
        if (featured!=null) {
            var slots = map.rooms().stream().filter(featured::fitsFeature).filter(map::mustPass).toList();
            featureId = slots.get(new Random(~map.seed()*0x9E3779B97F4A7C15L).nextInt(slots.size())).id();
            onFloor.add(featured);
        }
        var visited = new HashSet<Integer>();
        var order = new ArrayDeque<Integer>();
        order.add(map.entranceId());
        visited.add(map.entranceId());
        while (!order.isEmpty()) {
            var parent = map.room(order.remove());
            for (var side : DoorSide.values()) {
                var id = parent.doors().get(side);
                if (id==null || !visited.add(id)) continue;
                order.add(id);
                var room = map.room(id);
                if (room.kind()!=RoomKind.COMBAT) continue;
                long roomSeed = map.seed() ^ (id+1L)*0x9E3779B97F4A7C15L;
                var random = new Random(roomSeed);
                var entry = side.opposite();
                Candidate candidate;
                if (floor==1 && room.doors().containsValue(map.exitId())) {
                    // The exit has one neighbour. Every route out of 1-1 visits this yard.
                    candidate = new Candidate(THRESHING_YARD,new RoomTemplate.MeadowPlacement(entry,false,false,24,false));
                } else if (id==featureId) {
                    candidate = new Candidate(featured,featured.placements(room,entry,random).getFirst());
                } else {
                    var previous = selected.get(parent.id());
                    boolean followsTerrain = previous!=null && forRoom(previous)!=THRESHING_YARD;
                    // Give a large, open arena more weight after terrain, with room for consecutive distinct layouts.
                    int grassChance = followsTerrain && isLargeGrassland(room) ? 30 : followsTerrain ? 16 : 6;
                    if (random.nextInt(100)<grassChance) continue;
                    var neighbours = EnumSet.noneOf(MeadowStudyLayout.class);
                    for (int next : room.doors().values()) {
                        if (selected.containsKey(next)) neighbours.add(forRoom(selected.get(next)));
                        if (next==featureId) neighbours.add(featured);
                    }
                    candidate = choose(room,entry,floor,appearances,neighbours,onFloor,random);
                }
                if (candidate==null) continue;
                selected.put(id,candidate.layout().build(room,candidate.placement(),
                        new Random(Long.rotateLeft(roomSeed,23)).nextBoolean()));
                appearances.merge(candidate.layout(),1,Integer::sum);
                onFloor.add(candidate.layout());
            }
        }
        var rooms = map.rooms().stream().map(room -> selected.getOrDefault(room.id(),room)).toList();
        return new GameMap(map.seed(),rooms,map.entranceId(),map.exitId(),map.adjacency());
    }

    private List<RoomTemplate.MeadowPlacement> placements(RoomNode room,DoorSide entry,Random random) {
        boolean turn = hasBoat() && entry.dy()==0;
        var variants = new ArrayList<RoomTemplate.MeadowPlacement>();
        for (boolean mirrored : this==DEPOT ? List.of(false,true) : List.of(false)) {
            if (!fitsDoors(room.doorSides(),turn,mirrored)) continue;
            int dockX = this==CHANNEL_MEADOW && random.nextBoolean() ? 0 : 24;
            variants.add(new RoomTemplate.MeadowPlacement(entry,turn,mirrored,dockX,false));
        }
        return variants;
    }

    private static Candidate choose(RoomNode room, DoorSide entry, int floor,
                                    Map<MeadowStudyLayout,Integer> appearances, Set<MeadowStudyLayout> neighbours,
                                    Set<MeadowStudyLayout> onFloor, Random random) {
        Candidate chosen = null;
        int total = 0;
        int fewest = Integer.MAX_VALUE;
        for (var layout : values()) {
            if (layout==THRESHING_YARD || floor<layout.firstFloor() || neighbours.contains(layout)) continue;
            var variants = layout.placements(room,entry,random);
            if (variants.isEmpty()) continue;
            int times = appearances.getOrDefault(layout,0);
            if (onFloor.contains(layout)) times += 2;
            if (layout.hasBoat() && (onFloor.contains(CHANNEL_MEADOW) || onFloor.contains(SHUTTLE_YARD))) times++;
            if (times>fewest) continue;
            if (times<fewest) { fewest=times; total=0; }
            // Ferries only fit straight two-door rooms. Favour them when such a room is available.
            int weight = layout.hasBoat() ? 2 : 1;
            total += weight;
            if (random.nextInt(total)<weight) chosen = new Candidate(layout,variants.get(random.nextInt(variants.size())));
        }
        return chosen;
    }

    private RoomNode build(RoomNode room, RoomTemplate.MeadowPlacement placement,boolean alternate) {
        boolean turn = placement.quarterTurn();
        var fixtures = this==THRESHING_YARD ? harvestFixtures() : List.<RoomTemplate.InteractionPoint>of();
        var obstacles = scenery.stream().map(o -> turn
                ? new RoomTemplate.Obstacle(-o.y()-o.height(),o.x(),o.height(),o.width(),o.kind())
                : placement.mirrored() ? new RoomTemplate.Obstacle(-o.x()-o.width(),o.y(),o.width(),o.height(),o.kind()) : o)
                .toList();
        var spawn = transform(placement,0,hasBoat() ? -64 : 0);
        var roomPlacement = new RoomTemplate.MeadowPlacement(placement.entry(),turn,placement.mirrored(),
                placement.dockX(),alternate && (this==DEPOT || this==SHUTTLE_YARD));
        var template = new RoomTemplate(id,RoomShape.RECTANGLE,turn ? height : width,turn ? width : height,
                obstacles,new RoomTemplate.Point(spawn.getX(),spawn.getY()),fixtures,roomPlacement);
        return new RoomNode(room.id(),room.kind(),room.gridX(),room.gridY(),template,room.doors());
    }

    static Point2D transform(RoomTemplate.MeadowPlacement placement,double x,double y) {
        if (placement==null) return new Point2D(x,y);
        if (placement.quarterTurn()) return new Point2D(-y,x);
        return new Point2D(placement.mirrored() ? -x : x,y);
    }

    private boolean fitsDoors(Set<DoorSide> doors,boolean quarterTurn,boolean mirrored) {
        if (hasBoat() && !doors.equals(quarterTurn ? Set.of(DoorSide.WEST,DoorSide.EAST)
                : Set.of(DoorSide.NORTH,DoorSide.SOUTH))) return false;
        for (var door : doors) {
            var local = quarterTurn ? (door==DoorSide.EAST ? DoorSide.NORTH : DoorSide.SOUTH)
                    : mirrored && door.dx()!=0 ? door.opposite() : door;
            if (!clearEntries.contains(local)) return false;
        }
        return true;
    }

    private final Set<DoorSide> clearEntries = EnumSet.noneOf(DoorSide.class);
    static {
        for (var layout : values()) {
            for (var door : DoorSide.values()) {
                // Reserve the width of the walkable bridge through the first three floor tiles.
                int x = door.dx()*layout.width*8, y = door.dy()*layout.height*8;
                var lane = door.dx()==0 ? new SolidBounds(-24, Math.min(y,y-door.dy()*48),48,48)
                        : new SolidBounds(Math.min(x,x-door.dx()*48),-24,48,48);
                boolean obstructed = false;
                for (var prop : layout.props) {
                    var at = new Point2D(prop.x(),prop.y());
                    var bounds = switch (prop.kind()) {
                        case SPIKE, BLADE, MUSHROOM -> List.of(new SolidBounds(at.getX()-12,at.getY()-12,24,24));
                        default -> MeadowStudyRoom.propFootprint(prop.kind(),at,24);
                    };
                    if (bounds.stream().anyMatch(lane::overlaps)) { obstructed=true; break; }
                }
                if (!obstructed) layout.clearEntries.add(door);
            }
        }
    }

    private static List<RoomTemplate.InteractionPoint> harvestFixtures() {
        return List.of(new RoomTemplate.InteractionPoint("harvest-mark","装箱台",new RoomTemplate.Point(-96,-83)));
    }

    static GameMap apply(GameMap map) {
        var rooms = new ArrayList<>(map.rooms());
        var adjacency = new HashMap<>(map.adjacency());
        for (var layout : values()) {
            if (layout.roomId >= map.rooms().size()) continue;
            RoomNode original = map.room(layout.roomId);
            var template = new RoomTemplate(layout.id, RoomShape.RECTANGLE, layout.width, layout.height,
                    layout.scenery, original.template().spawn(), original.template().interactions());
            rooms.set(layout.roomId, new RoomNode(layout.roomId, original.kind(), original.gridX(),
                    original.gridY(), template, original.doors()));
        }
        // Put the open yard in the entrance's first combat slot without renumbering the other rooms.
        var entry = rooms.get(map.entranceId());
        var firstCombat = rooms.get(entry.doors().get(DoorSide.WEST));
        var yard = THRESHING_YARD;
        var channel = CHANNEL_MEADOW;
        var yardTemplate = new RoomTemplate(yard.id, RoomShape.RECTANGLE, yard.width, yard.height, yard.scenery,
                new RoomTemplate.Point(0,0), harvestFixtures());
        rooms.add(new RoomNode(yard.roomId, RoomKind.COMBAT, firstCombat.gridX(), firstCombat.gridY(), yardTemplate,
                Map.of(DoorSide.EAST,entry.id(), DoorSide.WEST,DEPOT.roomId, DoorSide.SOUTH,channel.roomId)));
        rooms.set(entry.id(), new RoomNode(entry.id(), entry.kind(), entry.gridX(), entry.gridY(),
                entry.template(), Map.of(DoorSide.WEST,yard.roomId)));
        adjacency.put(entry.id(),List.of(yard.roomId));

        // Connect the two ferry rooms to the yard and the shop through the ruins.
        var ruins = rooms.get(RUINS.roomId);
        int shopId = ruins.doors().get(DoorSide.SOUTH);
        var shop = rooms.get(shopId);
        var shuttle = SHUTTLE_YARD;
        rooms.add(boatRoom(channel,ruins.gridX(),ruins.gridY(),yard.roomId,ruins.id()));
        rooms.set(ruins.id(), new RoomNode(ruins.id(), ruins.kind(), ruins.gridX(), ruins.gridY()+1,
                ruins.template(), Map.of(DoorSide.NORTH,channel.roomId, DoorSide.SOUTH,shuttle.roomId)));
        rooms.add(boatRoom(shuttle,ruins.gridX(),ruins.gridY()+2,ruins.id(),shop.id()));
        rooms.set(shopId, new RoomNode(shopId, shop.kind(), shop.gridX(), shop.gridY()+2,
                shop.template(), Map.of(DoorSide.NORTH,shuttle.roomId)));
        adjacency.put(channel.roomId, List.of(yard.roomId,ruins.id()));
        adjacency.put(ruins.id(), List.of(channel.roomId,shuttle.roomId));
        adjacency.put(shuttle.roomId, List.of(ruins.id(),shopId));
        adjacency.put(shopId, List.of(shuttle.roomId));

        var flour = rooms.get(FLOUR_YARD.roomId);
        var exit = rooms.get(map.exitId());
        var charcoal = CHARCOAL_YARD;
        var template = new RoomTemplate(charcoal.id, RoomShape.RECTANGLE, charcoal.width, charcoal.height,
                charcoal.scenery, new RoomTemplate.Point(0,0), List.of());
        rooms.add(new RoomNode(charcoal.roomId, RoomKind.COMBAT, exit.gridX(), exit.gridY(), template,
                Map.of(DoorSide.SOUTH,flour.id(),DoorSide.NORTH,exit.id())));
        var flourDoors = new EnumMap<DoorSide,Integer>(flour.doors());
        flourDoors.put(DoorSide.NORTH,charcoal.roomId);
        rooms.set(flour.id(), new RoomNode(flour.id(), flour.kind(), flour.gridX(), flour.gridY(),
                flour.template(), flourDoors));
        rooms.set(exit.id(), new RoomNode(exit.id(), exit.kind(), exit.gridX(), exit.gridY()-1,
                exit.template(), Map.of(DoorSide.SOUTH,charcoal.roomId)));
        adjacency.put(flour.id(), List.copyOf(flourDoors.values()));
        adjacency.put(charcoal.roomId, List.of(flour.id(),exit.id()));
        adjacency.put(exit.id(), List.of(charcoal.roomId));

        var depot = rooms.get(DEPOT.roomId);
        var garden = MUSHROOM_GARDEN;
        var gardenTemplate = new RoomTemplate(garden.id, RoomShape.RECTANGLE, garden.width, garden.height,
                garden.scenery, new RoomTemplate.Point(0,-64), List.of());
        rooms.add(new RoomNode(garden.roomId, RoomKind.COMBAT, depot.gridX(), depot.gridY()+1, gardenTemplate,
                Map.of(DoorSide.NORTH,depot.id())));
        var depotDoors = new EnumMap<DoorSide,Integer>(depot.doors());
        depotDoors.put(DoorSide.EAST,yard.roomId);
        depotDoors.put(DoorSide.SOUTH,garden.roomId);
        rooms.set(depot.id(), new RoomNode(depot.id(), depot.kind(), depot.gridX(), depot.gridY(),
                depot.template(), depotDoors));
        adjacency.put(depot.id(), List.copyOf(depotDoors.values()));
        adjacency.put(garden.roomId, List.of(depot.id()));

        var gate = SPIKE_GATE;
        var gateTemplate = new RoomTemplate(gate.id, RoomShape.RECTANGLE, gate.width, gate.height,
                gate.scenery, new RoomTemplate.Point(0,64), List.of());
        var field = rooms.get(yard.roomId);
        rooms.add(new RoomNode(gate.roomId, RoomKind.COMBAT, field.gridX(), field.gridY()-1, gateTemplate,
                Map.of(DoorSide.SOUTH,field.id())));
        var fieldDoors = new EnumMap<DoorSide,Integer>(field.doors());
        fieldDoors.put(DoorSide.NORTH,gate.roomId);
        rooms.set(field.id(), new RoomNode(field.id(), field.kind(), field.gridX(), field.gridY(), field.template(), fieldDoors));
        adjacency.put(field.id(), List.copyOf(fieldDoors.values()));
        adjacency.put(gate.roomId, List.of(field.id()));
        addTrapBranch(rooms,adjacency,SPIKE_COURT,gate.roomId);
        addTrapBranch(rooms,adjacency,SPIKE_PASSAGE,garden.roomId);
        addTrapBranch(rooms,adjacency,TWIN_GATES,SPIKE_COURT.roomId);
        addTrapBranch(rooms,adjacency,BLAST_GAP,SPIKE_PASSAGE.roomId);
        addTrapBranch(rooms,adjacency,ROTOR_YARD,TWIN_GATES.roomId);
        addTrapBranch(rooms,adjacency,CROSS_WALL_COURT,ROTOR_YARD.roomId);
        addTrapBranch(rooms,adjacency,CRATE_LANES,BLAST_GAP.roomId);
        // The builders above address the list by ID. Drop the replaced slot once links are complete.
        rooms.remove(firstCombat);
        adjacency.remove(firstCombat.id());
        return new GameMap(map.seed(), rooms, entry.id(), map.exitId(), adjacency);
    }

    private static void addTrapBranch(List<RoomNode> rooms, Map<Integer,List<Integer>> adjacency,
                                      MeadowStudyLayout layout, int parentId) {
        var parent = rooms.get(parentId);
        DoorSide outward = layout.previewEntry.opposite();
        var template = new RoomTemplate(layout.id, RoomShape.RECTANGLE, layout.width, layout.height,
                layout.scenery, new RoomTemplate.Point(0,layout.previewEntry.dy()*64), List.of());
        rooms.add(new RoomNode(layout.roomId, RoomKind.COMBAT, parent.gridX()+outward.dx(),
                parent.gridY()+outward.dy(), template, Map.of(layout.previewEntry,parentId)));
        var doors = new EnumMap<DoorSide,Integer>(parent.doors());
        doors.put(outward, layout.roomId);
        rooms.set(parent.id(), new RoomNode(parent.id(), parent.kind(), parent.gridX(), parent.gridY(),
                parent.template(), doors));
        adjacency.put(parent.id(), List.copyOf(doors.values()));
        adjacency.put(layout.roomId, List.of(parentId));
    }

    private static RoomNode boatRoom(MeadowStudyLayout layout, int x, int y, int north, int south) {
        var template = new RoomTemplate(layout.id, RoomShape.RECTANGLE, layout.width, layout.height,
                layout.scenery, new RoomTemplate.Point(0,-60), List.of());
        return new RoomNode(layout.roomId, RoomKind.COMBAT, x, y, template,
                Map.of(DoorSide.NORTH,north, DoorSide.SOUTH,south));
    }
}
