package com.chambyrinth;

import org.junit.jupiter.api.Test;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import static com.chambyrinth.EnemyKind.*;
import static org.junit.jupiter.api.Assertions.*;

class GrassRosterTest {
    private static final List<EnemyKind> NEWCOMERS = List.of(RED_BUD, AXEMAN, BLUE_BUD, GUARD, VIOLET_BUD);

    @Test void studyOpeningKeepsTheSingleFlowerUsedByTheRoomPlaythroughs() {
        var wave = GrassRoster.studyOpening(6,new Random(10));
        assertEquals(1, wave.stream().filter(kind -> kind==RED_BUD).count());
        assertEquals(5, wave.stream().filter(kind -> kind==SCOUT).count());
    }

    @Test void regularWavesAreReproducibleAndRespectRangeCapacityForEverySize() {
        var allowed = EnumSet.of(SCOUT);
        for (int stage = 1; stage <= 5; stage++) {
            allowed.add(NEWCOMERS.get(stage - 1));
            var seen = EnumSet.noneOf(EnemyKind.class);
            var orders = new java.util.HashSet<List<EnemyKind>>();
            for (int count = 10; count <= 12; count++) {
                for (int seed = 0; seed < 150; seed++) {
                    var wave = GrassRoster.wave(stage, count, new Random(seed));
                    assertEquals(wave, GrassRoster.wave(stage, count, new Random(seed)));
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

    @Test void everySubstageRaisesTheWholeWaveBudget() {
        int[][] expected={{6,6},{7,8},{9,9},{10,11},{12,12}};
        int previousMax=0;
        for(int stage=1;stage<=5;stage++) {
            var tuning=GrassBattle.STAGES.get(stage-1);
            assertEquals(expected[stage-1][0],tuning.minGroup());
            assertEquals(expected[stage-1][1],tuning.maxGroup());
            assertEquals(stage+1,GrassBattle.eliteGroupSize(stage));
            assertTrue(tuning.minGroup()>previousMax);
            previousMax=tuning.maxGroup();
            for(int seed=0;seed<120;seed++) {
                var random=new Random(seed);
                int size=tuning.groupSize(random);
                var wave=GrassRoster.wave(stage,size,random);
                assertEquals(size,wave.size());
                assertTrue(wave.stream().anyMatch(EnemyKind::ranged));
                assertTrue(wave.stream().anyMatch(kind->!kind.ranged()));
            }
        }
    }

    @Test void reducedEliteWavesRetainBothRangedAndMeleeEnemies() {
        for (int stage = 3; stage <= 5; stage++) {
            for (int count : List.of(5, 6)) {
                for (int seed = 0; seed < 100; seed++) {
                    var wave = GrassRoster.wave(stage, count, new Random(seed));
                    assertEquals(count, wave.size());
                    long plants = wave.stream().filter(EnemyKind::ranged).count();
                    assertTrue(plants == 1 || plants == 2);
                }
            }
        }
    }
}
