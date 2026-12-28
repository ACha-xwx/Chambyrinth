package com.chambyrinth;

import com.chambyrinth.map.RoomKind;
import org.junit.jupiter.api.Test;
import java.util.EnumSet;
import static com.chambyrinth.RiverLandscape.Surface.*;
import static org.junit.jupiter.api.Assertions.*;

class RiverLandscapeTest {
    @Test void routesAreConsistentFromEitherBank() {
        for (int stage=1;stage<=5;stage++) {
            var seen=EnumSet.noneOf(RiverLandscape.Surface.class);
            for (int seed=0;seed<24;seed++) {
                var map=MeadowStudyLayout.campaign(seed,stage);
                for (var room:map.rooms()) for (int id:room.doors().values()) {
                    var next=map.room(id);
                    var surface=RiverLandscape.surface(stage,room,next);
                    assertEquals(surface,RiverLandscape.surface(stage,next,room));
                    if (next.kind()==RoomKind.EXIT && stage<=3) assertEquals(CROSSING,surface);
                    seen.add(surface);
                }
            }
            assertEquals(switch(stage) {
                case 4 -> EnumSet.of(TIMBER);
                case 5 -> EnumSet.of(ROAD);
                default -> EnumSet.of(ROAD,CROSSING);
            },seen);
        }
    }
}
