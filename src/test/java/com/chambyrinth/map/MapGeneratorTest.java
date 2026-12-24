package com.chambyrinth.map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MapGeneratorTest {
    private final MapGenerator generator = new MapGenerator();

    @Test
    void fixedSeedIsReproducibleAndValid() {
        GameMap first = generator.generate(654184L);
        GameMap second = generator.generate(654184L);
        assertEquals(first.rooms(), second.rooms());
        assertEquals(first.adjacency(), second.adjacency());
        assertTrue(MapValidator.validate(first).isEmpty());
        assertTrue(first.rooms().size() >= 7 && first.rooms().size() <= 9);
        long combat = first.rooms().stream().filter(room -> room.kind() == RoomKind.COMBAT).count();
        assertTrue(combat >= 3 && combat <= 5);
    }

    @Test
    void batchOfSeedsHaveReachableExitAndPairedDoors() {
        for (long seed = 0; seed < 250; seed++) assertTrue(MapValidator.validate(generator.generate(seed)).isEmpty(), "seed=" + seed);
    }

    @Test
    void generatedLayoutsBranchAndIncludeBothTreesAndLoops() {
        boolean sawTree = false;
        boolean sawLoop = false;
        for (long seed = 0; seed < 250; seed++) {
            var map = generator.generate(seed);
            var rooms = map.rooms();
            long junctions = rooms.stream().filter(room -> room.doors().size() >= 3).count();
            assertTrue(junctions >= 2, "seed=" + seed);
            assertTrue(rooms.stream().map(RoomNode::gridX).distinct().count() >= 3);
            assertTrue(rooms.stream().map(RoomNode::gridY).distinct().count() >= 3);
            assertNotEquals(map.room(map.entranceId()).gridX(), map.room(map.exitId()).gridX());
            assertNotEquals(map.room(map.entranceId()).gridY(), map.room(map.exitId()).gridY());
            int edges = rooms.stream().mapToInt(room -> room.doors().size()).sum() / 2;
            sawTree |= edges == rooms.size() - 1;
            sawLoop |= edges >= rooms.size();
        }
        assertTrue(sawTree && sawLoop);
    }

    @Test
    void generatorUsesBothShapeFamiliesAndRoomSizes() {
        var rooms = generator.generate(117L).rooms();
        assertTrue(rooms.stream().anyMatch(room -> room.template().shape() == RoomShape.CIRCLE));
        assertTrue(rooms.stream().anyMatch(room -> room.template().shape() == RoomShape.RECTANGLE));
        assertTrue(rooms.stream().anyMatch(room -> room.template().widthTiles() == 32 && room.template().heightTiles() == 24));
        assertTrue(rooms.stream().anyMatch(room -> room.template().widthTiles() == 24));
    }

    @Test
    void finalBossGetsAnExpandedCircularRoom() {
        for(long seed=0;seed<50;seed++) {
            var map=new MapGenerator(5).generate(seed);
            var boss=map.room(map.exitId());
            assertEquals(RoomShape.CIRCLE,boss.template().shape());
            assertEquals(32,boss.template().widthTiles());
            assertEquals(32,boss.template().heightTiles());
        }
    }

    @Test
    void generatedFloorsKeepThreeToFiveOrdinaryFightRoomsAndEliteIsSeparate() {
        for (int stage = 1; stage <= 5; stage++) for (long seed = 0; seed < 250; seed++) {
            var map = new MapGenerator(stage).generate(seed);
            long combat = map.rooms().stream().filter(room -> room.kind() == RoomKind.COMBAT).count();
            assertTrue(combat >= 3 && combat <= 5, "stage=" + stage + " seed=" + seed + " combat=" + combat);
            int maxRooms = stage >= 2 && stage <= 4 ? 10 : 9;
            assertTrue(map.rooms().size() >= 7 && map.rooms().size() <= maxRooms);
            var events = map.rooms().stream().filter(room -> room.kind() == RoomKind.EVENT).toList();
            assertEquals(stage >= 2 && stage <= 4 ? 1 : 0, events.size());
            if (!events.isEmpty()) {
                var event = events.getFirst();
                assertEquals(1, event.doors().size());
                assertFalse(map.mustPass(event));
                assertEquals(switch (stage) {
                    case 2 -> "event-altar";
                    case 3 -> "event-trial";
                    case 4 -> "event-forge";
                    default -> throw new AssertionError("unexpected event floor " + stage);
                }, event.template().interactions().getFirst().id());
            }
            assertTrue(MapValidator.validate(map).isEmpty(), "stage=" + stage + " seed=" + seed);
        }
    }
}
