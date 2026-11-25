package com.chambyrinth.map;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Foot positions are native pixels relative to the room centre. */
public record MeadowLayout(List<Plant> shrubs, List<Cluster> clusters) {
    // Native world pixels, measured from the centre of the portal's base.
    public static final int PORTAL_WIDTH = 34, PORTAL_HEIGHT = 64;
    public record Plant(int x, int y, int variant) {}
    public record Cluster(int x, int y, List<Plant> plants) {}
    public record Bounds(double x, double y, double width, double height) {}

    public static Bounds collisionBounds(RoomTemplate.Obstacle obstacle, double tileSize) {
        double x = obstacle.x() * tileSize;
        double y = obstacle.y() * tileSize;
        double width = obstacle.width() * tileSize;
        double height = obstacle.height() * tileSize;
        if (obstacle.kind() == RoomTemplate.ObstacleKind.ROCK) {
            double horizontalInset = width * .20;
            double topInset = height * .25;
            return new Bounds(x + horizontalInset, y + topInset, width - horizontalInset * 2,
                    height - topInset);
        }
        double scale = tileSize / 16;
        double footX = x + width / 2, footY = y + height;
        // Match the opaque root cluster at the bottom of each upright sprite.
        if (obstacle.kind() == RoomTemplate.ObstacleKind.STUMP) {
            return new Bounds(footX - 3 * scale, footY - 8 * scale, 8 * scale, 5 * scale);
        }
        return new Bounds(footX - 7 * scale, footY - 11 * scale, 14 * scale, 8 * scale);
    }

    static List<RoomTemplate.Obstacle> solids(RoomShape shape, int width, int height,
            List<RoomTemplate.InteractionPoint> fixtures, boolean rocky, long seed) {
        var random = new Random(seed);
        List<RoomTemplate.Obstacle> placed = new ArrayList<>();
        int area = width * height;
        // Safe rooms leave the fixtures in focus. Combat rooms have one low landmark
        // (either a boulder or a stump) among the trees rather than both in every quadrant.
        if (area < 300) {
            addSolids(placed, shape, width, height, fixtures, RoomTemplate.ObstacleKind.TREE, 1, random);
        } else {
            var landmark = rocky ? RoomTemplate.ObstacleKind.ROCK : RoomTemplate.ObstacleKind.STUMP;
            addSolids(placed, shape, width, height, fixtures, landmark, 1, random);
            addSolids(placed, shape, width, height, fixtures, RoomTemplate.ObstacleKind.TREE,
                    area >= 720 ? 3 : 2, random);
        }
        return List.copyOf(placed);
    }

    private static void addSolids(List<RoomTemplate.Obstacle> placed, RoomShape shape, int w, int h,
            List<RoomTemplate.InteractionPoint> fixtures, RoomTemplate.ObstacleKind kind, int count, Random rng) {
        boolean tree = kind == RoomTemplate.ObstacleKind.TREE;
        int span = kind == RoomTemplate.ObstacleKind.ROCK && w >= 24 ? 2 : 1;
        for (int attempt = 0; count > 0 && attempt < 320; attempt++) {
            int tileX = rng.nextInt(w - span) - w / 2, tileY = rng.nextInt(h - span) - h / 2;
            int footX = 16 * tileX + 8 * span, footY = 16 * (tileY + span);
            if (Math.abs(footX) < 24 + 8 * span || Math.abs(footY - 8 * span) < 24 + 8 * span) continue;
            int half = tree ? 32 : 18, rise = tree ? 73 : 30;
            if (!inside(shape,w,h,Math.abs(footX)+half,Math.max(Math.abs(footY-rise),Math.abs(footY))+2)) continue;
            boolean reserved = fixtures.stream().anyMatch(p -> Math.abs(p.position().x()-footX) < half+28
                    && p.position().y() > footY-rise-16 && p.position().y() < footY+34);
            if (reserved || overlapsPortal(fixtures,footX,footY,half,rise)) continue;
            boolean crowded = placed.stream().anyMatch(o -> {
                int gap = tree && o.kind() == kind ? 70 : 36;
                // Leave a readable outline around the crown and the shorter prop seen behind it.
                if (tree && o.kind()!=kind && Math.abs(footX-footX(o))<36
                        && footY-footY(o)>0 && footY-footY(o)<84) return true;
                return Math.hypot(footX-footX(o), footY-footY(o)) < gap;
            });
            if (crowded) continue;
            placed.add(new RoomTemplate.Obstacle(tileX,tileY,span,span,kind));
            count--;
        }
    }

    public static int footX(RoomTemplate.Obstacle o) { return o.x()*16 + o.width()*8; }
    public static int footY(RoomTemplate.Obstacle o) { return (o.y()+o.height())*16; }

    private static boolean overlapsPortal(List<RoomTemplate.InteractionPoint> fixtures,
            int footX, int footY, int halfWidth, int height) {
        for (var fixture : fixtures) {
            if (!fixture.id().equals("portal")) continue;
            var base = fixture.position();
            if (Math.abs(footX-base.x()) < halfWidth + PORTAL_WIDTH/2
                    && footY > base.y()-PORTAL_HEIGHT && footY-height < base.y()) return true;
        }
        return false;
    }

    private static boolean inside(RoomShape shape,int w,int h,int x,int y) {
        return Math.abs(x) < w*8 && Math.abs(y) < h*8
                && (shape == RoomShape.RECTANGLE || Math.hypot(x,y) < w*8);
    }

    public static MeadowLayout grow(RoomNode room, long seed, boolean bossArena) {
        if (room.kind() == RoomKind.SHOP) return new MeadowLayout(List.of(), List.of());
        var rng = new Random(seed);
        var t = room.template();
        int w = t.widthTiles(), h = t.heightTiles(), area = w*h;
        var shrubs = new ArrayList<Plant>();
        for (int tries=0; shrubs.size() < Math.clamp(area/150, 1, 5) && tries<96; tries++) {
            int x=rng.nextInt(w*16)-w*8, y=rng.nextInt(h*16)-h*8;
            if (bossArena || !open(t,x,y,20,28) || Math.abs(x)<24 || Math.abs(y)<24) continue;
            if (shrubs.stream().anyMatch(p -> Math.hypot(p.x-x,p.y-y)<50)
                    || t.interactions().stream().anyMatch(p -> Math.hypot(p.position().x()-x,p.position().y()-y)<44)) continue;
            shrubs.add(new Plant(x,y,rng.nextInt(3)));
        }
        var clusters = new ArrayList<Cluster>();
        int wanted = bossArena ? 4 : Math.clamp(area/65,3,15);
        for (int tries=0; clusters.size()<wanted && tries<180; tries++) {
            int cx=rng.nextInt(w*16)-w*8, cy=rng.nextInt(h*16)-h*8;
            if (!open(t,cx,cy,9,16) || doorLane(room,cx,cy)
                    || bossArena && Math.hypot(cx,cy)<w*6
                    || clusters.stream().anyMatch(c -> Math.hypot(c.x-cx,c.y-cy)<41)) continue;
            var plants = new ArrayList<Plant>();
            int count = rng.nextInt(8,17);
            for (int j=0; plants.size()<count && j<160; j++) {
                // Uniform radius gives higher areal density near the heart than near the fringe.
                double angle=rng.nextDouble(Math.PI*2), radius=rng.nextDouble(37);
                int x=cx+(int)Math.round(Math.cos(angle)*radius);
                int y=(int)Math.round((cy+Math.sin(angle)*radius*.78)/2)*2;
                if (!open(t,x,y,9,16) || doorLane(room,x,y)
                        || shrubs.stream().anyMatch(p -> Math.hypot(x-p.x,y-p.y)<12)
                        || plants.stream().anyMatch(p -> Math.hypot(x-p.x,y-p.y)<4)) continue;
                plants.add(new Plant(x,y,rng.nextInt(12)));
            }
            if (plants.size()==count) clusters.add(new Cluster(cx,cy,List.copyOf(plants)));
        }
        return new MeadowLayout(List.copyOf(shrubs),List.copyOf(clusters));
    }

    private static boolean doorLane(RoomNode room,int x,int y) {
        for (DoorSide d : room.doorSides()) {
            int along=x*d.dx()+y*d.dy(), across=x*d.dy()-y*d.dx();
            if (along>=0 && Math.abs(across)<14) return true;
        }
        return Math.hypot(x,y)<14;
    }

    private static boolean open(RoomTemplate t,int x,int y,int half,int height) {
        if (!inside(t.shape(),t.widthTiles(),t.heightTiles(),Math.abs(x)+half,
                Math.max(Math.abs(y),Math.abs(y-height)))) return false;
        for (var o:t.obstacles()) {
            if (o.kind()==RoomTemplate.ObstacleKind.TREE && Math.hypot(x-footX(o),y-footY(o))<=32) return false;
            // Account for the whole grass/shrub sprite so foreground blades cannot
            // cover a low obstacle's base, even when their roots are in the next tile.
            if (x + half >= o.x()*16-4 && x - half <= (o.x()+o.width())*16+4
                    && y >= o.y()*16-4 && y-height <= footY(o)+4) return false;
        }
        // Keep foreground foliage outside the entire upright sprite.
        return !overlapsPortal(t.interactions(), x, y, half, height);
    }
}
