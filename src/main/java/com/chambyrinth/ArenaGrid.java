package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import javafx.geometry.Point2D;
import java.util.*;

/** Room-local, four-connected navigation cells with clearance for a full-size elite. */
final class ArenaGrid {
    final RoomNode room;
    final int width, height, left, top;
    final List<SolidBounds> walls;
    final List<Integer> cells = new ArrayList<>();
    final List<SpikeSite> spikeSites;
    record SpikeSite(Point2D at,int group) {}
    private final boolean[] open;
    private final boolean ferryRoom;
    final boolean crosswise;
    private final int centerX, centerY;
    private int goal = -1;
    private final int[] distance;

    ArenaGrid(RoomNode room, List<SolidBounds> solids) {
        this.room = room;
        var layout = MeadowStudyLayout.forRoom(room);
        ferryRoom = layout!=null && layout.hasBoat();
        var placement = room.template().meadow();
        crosswise = ferryRoom && placement!=null && placement.quarterTurn();
        centerX = room.centerX()*16;
        centerY = room.centerY()*16;
        spikeSites = layout==null ? List.of() : layout.props.stream()
                .filter(prop -> prop.kind()==MeadowStudyLayout.Kind.SPIKE)
                .map(prop -> new SpikeSite(new Point2D(centerX,centerY).add(layout.propPosition(placement, prop)),prop.spikeGroup()))
                .toList();
        width = room.template().widthTiles();
        height = room.template().heightTiles();
        left = room.centerX()*16 - width*8;
        top = room.centerY()*16 - height*8;
        walls = solids.stream().filter(b -> b.x()+b.width() >= left-16 && b.y()+b.height() >= top-16
                && b.x() <= left+width*16+16 && b.y() <= top+height*16+16).toList();
        open = new boolean[width*height];
        distance = new int[open.length];
        for (int i=0; i<open.length; i++) open[i] = walkable(point(i));
        // Both banks have valid spawns and rewards. The ferry itself is reserved for the player.
        if (!ferryRoom) seek(new Point2D(room.centerX()*16, centerY));
        for (int i=0; i<open.length; i++) {
            if (!ferryRoom) open[i] = distance[i] >= 0;
            if (open[i]) cells.add(i);
        }
    }
    Point2D point(int i) { return new Point2D(left+(i%width)*16+8, top+(i/width)*16+8); }
    boolean walkable(Point2D p) {
        double x=p.getX(), y=p.getY(), cx=room.centerX()*16, cy=room.centerY()*16;
        if (Math.abs(x-cx)>width*8-8 || Math.abs(y-cy)>height*8-8) return false;
        if (ferryRoom && Math.abs(bankPosition(p))<MeadowFerry.WATER_HALF+7) return false;
        if (room.template().shape()==RoomShape.CIRCLE && p.distance(cx,cy)>width*8-10) return false;
        for (var b:walls) if (x+7>b.x() && x-7<b.x()+b.width() && y+7>b.y() && y-7<b.y()+b.height()) return false;
        return true;
    }
    List<SolidBounds> wallsBlocking(Point2D p) {
        double x=p.getX(), y=p.getY();
        var hits=new ArrayList<SolidBounds>();
        for (var b:walls)
            if (x+7>b.x() && x-7<b.x()+b.width() && y+7>b.y() && y-7<b.y()+b.height()) hits.add(b);
        return hits;
    }
    double roomBoundaryDistance(Point2D from, Point2D dir, double maxDistance) {
        if (dir.magnitude() < 1e-6) return 0;
        Point2D unit = dir.normalize();
        double cx = room.centerX()*16, cy = room.centerY()*16;
        double best = maxDistance;
        double minX = cx - (width*8 - 8), maxX = cx + (width*8 - 8);
        double minY = cy - (height*8 - 8), maxY = cy + (height*8 - 8);
        if (unit.getX() > 1e-6) best = Math.min(best, (maxX - from.getX()) / unit.getX());
        else if (unit.getX() < -1e-6) best = Math.min(best, (minX - from.getX()) / unit.getX());
        if (unit.getY() > 1e-6) best = Math.min(best, (maxY - from.getY()) / unit.getY());
        else if (unit.getY() < -1e-6) best = Math.min(best, (minY - from.getY()) / unit.getY());
        if (room.template().shape() == RoomShape.CIRCLE) {
            double r = width*8 - 10;
            double ox = from.getX() - cx, oy = from.getY() - cy;
            double b = ox * unit.getX() + oy * unit.getY();
            double c = ox * ox + oy * oy - r * r;
            double disc = b * b - c;
            if (disc >= 0) best = Math.min(best, -b + Math.sqrt(disc));
        }
        return Math.max(0, best);
    }
    double bankPosition(Point2D p) {
        return crosswise ? centerX-p.getX() : p.getY()-centerY;
    }
    final List<Point2D> flourClouds = new ArrayList<>();
    boolean flourBlocksAim(Point2D from,Point2D to) {
        Point2D delta=to.subtract(from);
        double lengthSquared=delta.dotProduct(delta);
        for (var dust : flourClouds) {
            double along=lengthSquared==0 ? 0 : Math.clamp(dust.subtract(from).dotProduct(delta)/lengthSquared,0,1);
            if (from.add(delta.multiply(along)).distance(dust)<=MeadowStudyRoom.FLOUR_RADIUS) return true;
        }
        return false;
    }
    boolean sight(Point2D a, Point2D b) {
        for (var wall:walls) if (wall.hit(a.getX(),a.getY(),b.getX()-a.getX(),b.getY()-a.getY())<=1) return false;
        return true;
    }
    private int nearest(Point2D p) {
        int x=Math.clamp((int)Math.floor((p.getX()-left)/16),0,width-1);
        int y=Math.clamp((int)Math.floor((p.getY()-top)/16),0,height-1);
        if (open[y*width+x]) return y*width+x;
        double best=Double.POSITIVE_INFINITY;
        int id=-1;
        for (int i=0; i<open.length; i++) if (open[i]) {
            double d=point(i).distance(p);
            if (d<best) {best=d; id=i;}
        }
        return id;
    }
    private int[] neighbors(int i) {
        return new int[]{i%width==0 ? -1:i-1, i%width==width-1 ? -1:i+1, i-width, i+width};
    }
    void seek(Point2D p) {
        int next=nearest(p);
        if (next==goal && next>=0) return;
        goal=next;
        Arrays.fill(distance,-1);
        if (goal<0) return;
        ArrayDeque<Integer> queue=new ArrayDeque<>();
        queue.add(goal);
        distance[goal]=0;
        while (!queue.isEmpty()) {
            int i=queue.remove();
            for (int n:neighbors(i)) if (n>=0 && n<open.length && open[n] && distance[n]<0) {
                distance[n]=distance[i]+1;
                queue.add(n);
            }
        }
    }
    Point2D waypoint(Point2D from, Point2D lastSeen) {
        seek(lastSeen);
        int id=nearest(from);
        if (id<0 || distance[id]<0) return from;
        if (id==goal || sight(from,lastSeen)) return lastSeen;
        Point2D best=null;
        int bestDistance=Integer.MAX_VALUE;
        double bestReach=-1;
        for (int candidate=0; candidate<open.length; candidate++) {
            if (!open[candidate] || distance[candidate]<0 || distance[candidate]>=distance[id]) continue;
            Point2D p=point(candidate);
            if (!sight(from,p)) continue;
            int route=distance[candidate];
            double reach=from.distance(p);
            if (route<bestDistance || route==bestDistance && reach>bestReach) {
                best=p;
                bestDistance=route;
                bestReach=reach;
            }
        }
        return best==null?point(id):best;
    }
    List<Point2D> spawnPoints(Random random, Point2D player, int count) {
        return spawnPoints(random,player,count,null);
    }
    List<Point2D> spawnPoints(Random random, Point2D player, int count, Point2D hazard) {
        var result = spawnPoints(random,player,count,hazard,0);
        if (result.size()==count) return result;
        if (player!=null) {
            // Dense layouts may run out of distant cells near the player. Keep doors and traps excluded.
            result = spawnPoints(random,null,count,hazard,0);
            if (result.size()==count) return result;
        }
        throw new IllegalStateException("Insufficient safe spawn cells in "+room.template().id());
    }

    private List<Point2D> spawnPoints(Random random, Point2D player, int count, Point2D hazard,int bank) {
        if (count==0) return List.of();
        List<Integer> options=new ArrayList<>(cells);
        options.removeIf(id -> {
            Point2D p = point(id);
            return bank!=0 && bankPosition(p)*bank<=0 || nearDoor(p) || hazard != null && p.distance(hazard) < 32
                    || spikeSites.stream().anyMatch(site -> site.at().distance(p)<24);
        });
        Collections.shuffle(options,random);
        List<Point2D> selected=new ArrayList<>();
        for (int id:options) {
            Point2D p=point(id);
            if (player!=null && p.distance(player)<48) continue;
            if (selected.stream().allMatch(q->q.distance(p)>=32)) selected.add(p);
            if (selected.size()==count) return selected;
        }
        // A common row/column parity guarantees two tiles between any two points.
        // The shuffled order keeps even the reserve formation seed-dependent.
        for (int offset=0; offset<4; offset++) {
            selected.clear();
            for (int id:options) {
                int parity = (id % width & 1) + 2 * (id / width & 1);
                Point2D p = point(id);
                if (parity==offset && (player==null || p.distance(player)>=48)) selected.add(p);
                if (selected.size()==count) return selected;
            }
        }
        return List.of();
    }

    List<Point2D> ferryOpening(Random random,List<EnemyKind> kinds) {
        var entry = room.template().meadow().entry();
        int near = crosswise ? -entry.dx() : entry.dy();
        int farCount = Math.max(1,(int)kinds.stream().filter(EnemyKind::ranged).count());
        var farSites = spawnPoints(random,null,farCount,null,-near);
        var nearSites = spawnPoints(random,null,kinds.size()-farCount,null,near);
        if (farSites.size()+nearSites.size()!=kinds.size()) return List.of();
        var result = new ArrayList<Point2D>();
        var far = farSites.iterator();
        var close = nearSites.iterator();
        for (var kind : kinds) {
            result.add((far.hasNext() && (kind.ranged() || !close.hasNext()) ? far : close).next());
        }
        return result;
    }

    Point2D rewardSite(Point2D preferred, Point2D player) {
        // Leave standing room around the chest, including near doors and cover.
        Point2D center = new Point2D(room.centerX()*16,room.centerY()*16);
        double bank = Math.signum(bankPosition(player));
        boolean manualFerry=MeadowStudyLayout.forRoom(room)==MeadowStudyLayout.CHANNEL_MEADOW;
        double dockX=room.template().meadow()==null ? 24 : room.template().meadow().dockX();
        var garden = MeadowStudyLayout.MUSHROOM_GARDEN;
        var mushrooms = MeadowStudyLayout.forRoom(room)==garden ? garden.props.stream()
                .filter(prop -> prop.kind()==MeadowStudyLayout.Kind.MUSHROOM)
                .map(prop -> center.add(garden.propPosition(room.template().meadow(),prop))).toList()
                : List.<Point2D>of();
        Point2D target = preferred == null ? center : preferred;
        Point2D best = target;
        int bestTier = 5;
        double bestDistance = Double.POSITIVE_INFINITY;
        double bestSeparation = -1;
        for (int cell : cells) {
            Point2D p = point(cell);
            var footprint = chestFootprint(p.getX(), p.getY());
            if (walls.stream().anyMatch(footprint::overlaps)) continue;
            double separation = p.distance(player);
            int tier = 4;
            if (separation >= 20 && walkable(p)
                    && (!ferryRoom || bank == 0 || Math.signum(bankPosition(p)) == bank)
                    && mushrooms.stream().noneMatch(cap -> p.distance(cap) < MushroomChain.RADIUS + 24)
                    && spikeSites.stream().noneMatch(site -> site.at().distance(p) < 26)) {
                tier = 3;
                if (separation >= 32 && !nearDoor(p)
                        && (!manualFerry || Math.abs(bankPosition(p)) >= 100
                            || Math.abs((crosswise ? p.getY()-centerY : p.getX()-centerX)-dockX) >= 94)
                        && (room.kind() != com.chambyrinth.map.RoomKind.EXIT || p.distance(center) >= 40)) {
                    if (separation >= 46 && standingRoom(p, 24, 20)) tier = 1;
                    else if (standingRoom(p, 14, 12)) tier = 2;
                }
            }
            // Preserve nearest-to-preferred ordering except for the last-resort tier.
            double distance = p.distance(target);
            if (tier > bestTier) continue;
            if (tier == bestTier) {
                if (tier == 4 && separation != bestSeparation) {
                    if (separation < bestSeparation) continue;
                } else if (distance >= bestDistance) continue;
            }
            best = p;
            bestTier = tier;
            bestDistance = distance;
            bestSeparation = separation;
        }
        return best;
    }

    private boolean standingRoom(Point2D p, int dx, int dy) {
        return walkable(p.add(-dx,-dy)) && walkable(p.add(dx,dy))
                && walkable(p.add(dx,-dy)) && walkable(p.add(-dx,dy));
    }

    static SolidBounds chestFootprint(double x,double y) {
        // Ground contact under both chest frames, inside the edge of the cast shadow.
        return new SolidBounds(x-11,y-8,22,8);
    }

    private boolean nearDoor(Point2D p) {
        for (DoorSide side : room.doorSides()) {
            double dx = Math.abs(p.getX() - room.centerX()*16 - side.dx()*width*8);
            double dy = Math.abs(p.getY() - room.centerY()*16 - side.dy()*height*8);
            // Keep the full width of the gate and its three-tile approach clear.
            if (side.dx()==0 ? dx<=32 && dy<=48 : dy<=32 && dx<=48) return true;
        }
        return false;
    }
}
