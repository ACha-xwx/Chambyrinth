package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.MapGenerator;
import com.chambyrinth.map.MapValidator;
import com.chambyrinth.map.RoomKind;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MeadowRoomSelectionTest {
    @ParameterizedTest
    @ValueSource(ints={1,2,3,4,5})
    void selectingHandcraftedRoomsKeepsTheGeneratedFloorConnected(int floor) {
        var generator = new MapGenerator(floor);
        var seen = EnumSet.noneOf(MeadowStudyLayout.class);
        for (int seed=0; seed<1024; seed++) {
            var original = generator.generate(seed);
            var selected = MeadowStudyLayout.populate(original);
            assertEquals(selected,MeadowStudyLayout.populate(original),"same seed and map must give the same rooms");
            assertEquals(original.adjacency(),selected.adjacency());
            assertEquals(original.entranceId(),selected.entranceId());
            assertEquals(original.exitId(),selected.exitId());
            assertEquals(original.rooms().size(),selected.rooms().size());
            assertTrue(MapValidator.validate(selected).isEmpty(),() -> "seed "+selected.seed()+": "+MapValidator.validate(selected));

            var used = new HashSet<MeadowStudyLayout>();
            for (var room : selected.rooms()) {
                var before = original.room(room.id());
                assertEquals(before.gridX(),room.gridX());
                assertEquals(before.gridY(),room.gridY());
                assertEquals(before.doors(),room.doors());
                var layout = MeadowStudyLayout.forRoom(room);
                if (layout==null) {
                    assertEquals(before,room);
                    continue;
                }
                assertEquals(RoomKind.COMBAT,room.kind());
                assertTrue(used.add(layout));
                assertTrue(room.doorSides().contains(layout.previewEntry));
                if (layout.hasBoat()) assertEquals(Set.of(DoorSide.NORTH,DoorSide.SOUTH),room.doorSides());
                seen.add(layout);
            }
            assertTrue(!used.isEmpty() && used.size()<=2,"handcrafted room count for seed "+seed);
            assertTrue(selected.rooms().stream().anyMatch(room -> room.kind()==RoomKind.COMBAT
                    && MeadowStudyLayout.forRoom(room)==null));
        }
        assertEquals(EnumSet.allOf(MeadowStudyLayout.class),seen);
    }
}
