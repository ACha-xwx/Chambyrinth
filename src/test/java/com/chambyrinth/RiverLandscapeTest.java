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
                    if (next.kind()==RoomKind.EXIT && (stage==1 || stage==2 || stage==4)) assertEquals(CROSSING,surface);
                    seen.add(surface);
                }
            }
            assertEquals(switch(stage) {
                case 3 -> EnumSet.of(TIMBER);
                case 5 -> EnumSet.of(ROAD);
                default -> EnumSet.of(ROAD,CROSSING);
            },seen);
        }
    }

    @Test void waterPollutionDarkensTowardBossesAndAllWheelAnglesExist() {
        var stage4 = MeadowStudyLayout.campaign(16, 4);
        var entry = stage4.room(stage4.entranceId());
        var entryNext = stage4.room(entry.doors().values().iterator().next());
        var exit = stage4.room(stage4.exitId());
        var exitPrev = stage4.room(exit.doors().values().iterator().next());
        double pStart = RiverLandscape.bridgePollution(stage4, 4, entry, entryNext);
        double pBoss = RiverLandscape.bridgePollution(stage4, 4, exitPrev, exit);
        assertTrue(pStart < 0.55, "Stage 1-4 entrance canal should start relatively clear, got " + pStart);
        assertTrue(pBoss > 0.90, "Stage 1-4 Boss approach should be heavily polluted, got " + pBoss);
        assertTrue(pBoss > pStart + 0.35, "Water should darken noticeably toward the 1-4 Boss");
        assertTrue(RiverLandscape.stagePollution(1, 0.5) < RiverLandscape.stagePollution(2, 0.5));
        assertTrue(RiverLandscape.stagePollution(2, 0.5) < RiverLandscape.stagePollution(3, 0.5));
        assertTrue(RiverLandscape.stagePollution(3, 0.5) < RiverLandscape.stagePollution(4, 0.5));
        assertTrue(RiverLandscape.stagePollution(4, 0.5) < RiverLandscape.stagePollution(5, 0.5));
        for (String path : new String[]{
                "/art/story/mill-wheel.png", "/art/story/mill-wheel-left.png",
                "/art/story/mill-wheel-front.png", "/art/story/mill-wheel-side.png"}) {
            assertNotNull(RiverLandscape.class.getResource(path), "Missing waterwheel angle " + path);
        }
    }
}
