package cn.zheguang.demo;

import cn.zheguang.demo.map.MapGenerator;
import cn.zheguang.demo.map.RoomKind;
import org.junit.jupiter.api.Test;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import static cn.zheguang.demo.EnemyKind.*;
import static org.junit.jupiter.api.Assertions.*;

class GrassRosterTest {
    private static final List<EnemyKind> NEWCOMERS = List.of(RED_BUD, AXEMAN, BLUE_BUD, GUARD, VIOLET_BUD);

    @Test void mandatoryFirstCombatIntroducesANewEnemyBeforeRandomMixing() {
        var introduced = EnumSet.of(SCOUT);
        for (int stage = 1; stage <= 5; stage++) {
            EnemyKind newcomer = NEWCOMERS.get(stage - 1);
            assertTrue(introduced.add(newcomer));
            for (int seed = 0; seed < 50; seed++) {
                var map = new MapGenerator(stage).generate(seed);
                var openingDoors = map.room(map.entranceId()).doors();
                assertEquals(1, openingDoors.size());
                var room = map.room(openingDoors.values().iterator().next());
                assertEquals(RoomKind.COMBAT, room.kind());
                assertTrue(room.doors().containsValue(map.entranceId()));
                var wave = GrassRoster.wave(stage, 10, true, new Random(seed));
                assertTrue(wave.contains(newcomer));
                assertTrue(wave.stream().anyMatch(k -> k != newcomer));
                assertTrue(introduced.containsAll(wave));
            }
        }
        assertEquals(EnumSet.allOf(EnemyKind.class), introduced);
    }

    @Test void regularWavesAreReproducibleAndRespectRangeCapacityForEverySize() {
        var allowed = EnumSet.of(SCOUT);
        for (int stage = 1; stage <= 5; stage++) {
            allowed.add(NEWCOMERS.get(stage - 1));
            var seen = EnumSet.noneOf(EnemyKind.class);
            var orders = new java.util.HashSet<List<EnemyKind>>();
            for (int count = 10; count <= 12; count++) {
                for (int seed = 0; seed < 150; seed++) {
                    var wave = GrassRoster.wave(stage, count, false, new Random(seed));
                    assertEquals(wave, GrassRoster.wave(stage, count, false, new Random(seed)));
                    assertEquals(count, wave.size());
                    long plants = wave.stream().filter(EnemyKind::ranged).count();
                    assertTrue(plants >= 3 && plants <= 4);
                    assertTrue(wave.stream().filter(EnemyKind::ranged).allMatch(k -> k.volley() >= 2));
                    seen.addAll(wave);
                    orders.add(wave);
                }
            }
            assertEquals(allowed, seen);
            assertTrue(orders.size() > 10);
        }
    }

    @Test void reducedEliteWavesRetainBothRangedAndMeleeEnemies() {
        for (int stage = 3; stage <= 5; stage++) {
            for (int count : List.of(5, 6)) {
                for (int seed = 0; seed < 100; seed++) {
                    var wave = GrassRoster.wave(stage, count, false, new Random(seed));
                    assertEquals(count, wave.size());
                    long plants = wave.stream().filter(EnemyKind::ranged).count();
                    assertTrue(plants == 1 || plants == 2);
                }
            }
        }
    }
}
