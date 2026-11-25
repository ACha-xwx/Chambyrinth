package com.chambyrinth.map;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MeadowLayoutTest {
    @Test
    void portalSilhouetteRemainsClearWithForegroundGrassElsewhere() {
        for (int stage = 1; stage <= 5; stage++) {
            for (long seed = 654180; seed < 654200; seed++) {
                var map = new MapGenerator(stage).generate(seed);
                var exit = map.room(map.exitId());
                var layout = MeadowLayout.grow(exit, seed + exit.id()*0x9E3779B97F4A7C15L, stage == 5);
                assertFalse(layout.clusters().isEmpty());
                for (var cluster : layout.clusters())
                    for (var plant : cluster.plants()) assertClearsPortal(plant, 9, 16);
                for (var shrub : layout.shrubs()) assertClearsPortal(shrub, 15, 26);
            }
        }
    }

    private static void assertClearsPortal(MeadowLayout.Plant plant, int halfWidth, int height) {
        assertTrue(Math.abs(plant.x()) >= 17 + halfWidth || plant.y() <= -64 || plant.y()-height >= 0,
                () -> "Foliage overlaps the upright portal: " + plant);
    }

    @Test
    void clusteredGrassReproducesAndLeavesTreesAndDoorwaysClear() {
        int inner = 0, outer = 0;
        for (long seed : List.of(0L, 117L, 654184L, -19L)) {
            var map = new MapGenerator().generate(seed);
            for (var room : map.rooms()) {
                var layout = MeadowLayout.grow(room, seed + room.id(), false);
                var template = room.template();
                assertEquals(layout, MeadowLayout.grow(room, seed + room.id(), false));
                if (room.kind() == RoomKind.SHOP) {
                    assertTrue(template.obstacles().isEmpty());
                    assertTrue(layout.shrubs().isEmpty());
                    assertTrue(layout.clusters().isEmpty());
                    continue;
                }
                assertFalse(layout.clusters().isEmpty());
                for (var cluster : layout.clusters()) {
                    assertTrue(cluster.plants().size() >= 8 && cluster.plants().size() <= 16);
                    for (var plant : cluster.plants()) {
                        assertTrue(Math.abs(plant.x()) + 8 < template.widthTiles()*8);
                        assertTrue(Math.abs(plant.y()) < template.heightTiles()*8);
                        double radius = Math.hypot(plant.x()-cluster.x(), (plant.y()-cluster.y())/.78);
                        if (radius < 18.5) inner++; else outer++;
                        for (var obstacle : template.obstacles()) {
                            if (obstacle.kind() == RoomTemplate.ObstacleKind.TREE)
                                assertTrue(Math.hypot(plant.x()-MeadowLayout.footX(obstacle),
                                        plant.y()-MeadowLayout.footY(obstacle)) > 32);
                        }
                        for (var door : room.doorSides()) {
                            double forward = plant.x()*door.dx() + plant.y()*door.dy();
                            if (forward >= 0)
                                assertTrue(Math.abs(plant.x()*door.dy()-plant.y()*door.dx()) >= 14);
                        }
                    }
                }
            }
        }
        // The outer half-radius annulus has three times the area of the inner disk.
        assertTrue(3*inner > outer);
    }

    @Test
    void lowLandmarksVaryAndBossKeepsItsFightingSpace() {
        var map = new MapGenerator(5).generate(654184L);
        for (var room : map.rooms()) {
            var obstacles = room.template().obstacles();
            if (room.id() == map.exitId()) {
                assertTrue(obstacles.isEmpty());
                var rim = MeadowLayout.grow(room, 52, true);
                assertEquals(4, rim.clusters().size());
                assertTrue(rim.shrubs().isEmpty());
                for (var c : rim.clusters())
                    assertTrue(Math.hypot(c.x(), c.y()) >= room.template().widthTiles()*6);
            } else {
                var order = List.of(RoomTemplate.ObstacleKind.ROCK, RoomTemplate.ObstacleKind.STUMP,
                        RoomTemplate.ObstacleKind.TREE);
                int last = -1;
                for (var obstacle : obstacles) {
                    int rank = order.indexOf(obstacle.kind());
                    assertTrue(rank >= last);
                    last = rank;
                }
                if (room.kind() == RoomKind.COMBAT) {
                    assertEquals(1,obstacles.stream().filter(o -> o.kind() != RoomTemplate.ObstacleKind.TREE).count());
                    assertTrue(obstacles.stream().filter(o -> o.kind() == RoomTemplate.ObstacleKind.TREE).count() >= 2);
                    assertTrue(obstacles.size() <= 4);
                } else if (room.kind() != RoomKind.ELITE) {
                    assertTrue(obstacles.size() <= 1);
                }
            }
        }
    }

    @Test void foregroundGrassLeavesTheFootprintOfLowObstaclesVisible() {
        var kinds = java.util.EnumSet.noneOf(RoomTemplate.ObstacleKind.class);
        for (long seed = 654180; seed < 654200; seed++) {
            for (var room : new MapGenerator().generate(seed).rooms()) {
                var layout = MeadowLayout.grow(room, seed + room.id(), false);
                for (var o : room.template().obstacles()) {
                    if (o.kind() == RoomTemplate.ObstacleKind.TREE) continue;
                    kinds.add(o.kind());
                    for (var cluster : layout.clusters()) for (var p : cluster.plants())
                        assertTrue(p.x()+9 < o.x()*16-4 || p.x()-9 > (o.x()+o.width())*16+4
                                || p.y() < o.y()*16-4 || p.y()-16 > MeadowLayout.footY(o)+4);
                }
            }
        }
        assertEquals(java.util.EnumSet.of(RoomTemplate.ObstacleKind.ROCK,RoomTemplate.ObstacleKind.STUMP), kinds);
    }

    @Test
    void rockCollisionBoundsExcludeTransparentSideAndTopMargins() {
        var rock = new RoomTemplate.Obstacle(-2, 3, 2, 2, RoomTemplate.ObstacleKind.ROCK);
        var bounds = MeadowLayout.collisionBounds(rock, 16);
        assertEquals(-25.6, bounds.x(), .001);
        assertEquals(56, bounds.y(), .001);
        assertEquals(19.2, bounds.width(), .001);
        assertEquals(24, bounds.height(), .001);
    }
}
