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

    @Test void waterPollutionDarkensTowardBossesAndAllWheelAnglesExist() {
        var stage3 = MeadowStudyLayout.campaign(16, 3);
        var entry = stage3.room(stage3.entranceId());
        var entryNext = stage3.room(entry.doors().values().iterator().next());
        var exit = stage3.room(stage3.exitId());
        var exitPrev = stage3.room(exit.doors().values().iterator().next());
        double pStart = RiverLandscape.bridgePollution(stage3, 3, entry, entryNext);
        double pBoss = RiverLandscape.bridgePollution(stage3, 3, exitPrev, exit);
        assertTrue(pStart < 0.55, "Stage 1-3 entrance canal should start relatively clear, got " + pStart);
        assertTrue(pBoss > 0.90, "Stage 1-3 Boss approach should be heavily polluted, got " + pBoss);
        assertTrue(pBoss > pStart + 0.35, "Water should darken noticeably toward the 1-3 Boss");
        assertTrue(RiverLandscape.stagePollution(1, 0.5) < RiverLandscape.stagePollution(2, 0.5));
        assertTrue(RiverLandscape.stagePollution(2, 0.5) < RiverLandscape.stagePollution(4, 0.5));
        assertTrue(RiverLandscape.stagePollution(4, 0.5) < RiverLandscape.stagePollution(5, 0.5));
        for (String path : new String[]{
                "/art/story/mill-wheel.png", "/art/story/mill-wheel-left.png",
                "/art/story/mill-wheel-front.png", "/art/story/mill-wheel-side.png"}) {
            assertNotNull(RiverLandscape.class.getResource(path), "Missing waterwheel angle " + path);
        }
    }
}
