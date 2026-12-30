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
        var allowed = EnumSet.of(SCOUT, MOLE_GOBLIN);
        for (int stage = 1; stage <= 5; stage++) {
            allowed.add(NEWCOMERS.get(stage - 1));
            if (stage >= 2) allowed.add(SHIELD_ORC);
            if (stage >= 3) allowed.add(BOAR);
            if (stage >= 4) allowed.add(THORN_CANNON);
            var seen = EnumSet.noneOf(EnemyKind.class);
            var orders = new java.util.HashSet<List<EnemyKind>>();
            for (int count = 6; count <= 12; count++) {
                for (int seed = 0; seed < 150; seed++) {
                    var wave = GrassRoster.wave(stage, count, false, new Random(seed));
                    assertEquals(wave, GrassRoster.wave(stage, count, false, new Random(seed)));
                    assertEquals(count, wave.size());
                    assertTrue(wave.stream().filter(k -> k == THORN_CANNON).count() <= 2);
                    assertTrue(wave.stream().filter(kind -> kind == BOAR).count() <= 1,
                            "a wave contains at most one charging boar");
                    assertTrue(wave.stream().filter(kind -> kind == SHIELD_ORC).count() <= 1,
                            "a wave contains at most one shield orc");
                    long plants = wave.stream().filter(EnemyKind::ranged).count();
                    int minimum = count <= 6 ? 1 : count <= 9 ? 2 : 3;
                    assertTrue(plants == minimum || plants == minimum + 1);
                    assertTrue(wave.stream().filter(EnemyKind::ranged)
                            .allMatch(k -> k == THORN_CANNON ? k.volley() == 1 : k.volley() >= 2));
                    if (stage >= 3) {
                        assertTrue(wave.stream().filter(k -> !k.ranged()).distinct().count() >= 2,
                                "stage=" + stage + " count=" + count + " seed=" + seed + " wave=" + wave);
                        if (plants >= 2) assertTrue(wave.stream().filter(EnemyKind::ranged).distinct().count() >= 2);
                    }
                    seen.addAll(wave);
                    orders.add(wave);
                }
            }
            assertEquals(allowed, seen);
            assertTrue(orders.size() > 10);
        }
    }

    @Test void earlyStagesKeepTheirOriginalPerWaveDraws() {
        for (int seed = 0; seed < 120; seed++) {
            var random = new Random(seed);
            var expected = new Random(seed);
            var first = GrassBattle.STAGES.get(0).plan(4,random);
            var second = GrassBattle.STAGES.get(1).plan(4,random);
            for (int wave = 1; wave <= 4; wave++) {
                assertEquals(6,first.size(wave));
                assertEquals(7 + expected.nextInt(2),second.size(wave));
                assertEquals(expected.nextLong(),random.nextLong());
            }
        }
    }

    @Test void lateStagesSplitOneSeededRoomTotalAcrossTwoOrThreeWaves() {
        int[][] totals = {{18,21},{20,24},{22,26}};
        for (int stage = 3; stage <= 5; stage++) {
            var tuning = GrassBattle.STAGES.get(stage - 1);
            for (int waves : List.of(2,3)) {
                int min = totals[stage-3][0], max = Math.min(totals[stage-3][1], waves * 12);
                var seen = new java.util.HashSet<Integer>();
                for (int seed = 0; seed < 512; seed++) {
                    var random = new Random(seed);
                    var plan = tuning.plan(waves,random);
                    var replay = tuning.plan(waves,new Random(seed));
                    int total = 0;
                    for (int wave = 1; wave <= waves; wave++) {
                        int count = plan.size(wave);
                        assertEquals(replay.size(wave),count);
                        assertTrue(count >= 6 && count <= 12);
                        assertTrue(count >= plan.size(1) && count <= plan.size(1) + 1);
                        if (wave > 1) assertTrue(count >= plan.size(wave-1));
                        total += GrassRoster.wave(stage,count,false,random).size();
                    }
                    assertTrue(total >= min && total <= max);
                    seen.add(total);
                }
                assertEquals(max - min + 1,seen.size());
            }
        }
    }

    @Test void reducedEliteWavesRetainBothRangedAndMeleeEnemies() {
        for (int stage = 3; stage <= 5; stage++) {
            int count = GrassBattle.eliteGroupSize(stage);
            assertEquals(stage+1,count);
            for (int seed = 0; seed < 100; seed++) {
                var wave = GrassRoster.wave(stage, count, true, new Random(seed));
                assertEquals(count, wave.size());
                long plants = wave.stream().filter(EnemyKind::ranged).count();
                assertTrue(plants == 1 || plants == 2);
                assertEquals(0, wave.stream().filter(kind -> kind == SHIELD_ORC).count(),
                        "elite rooms never spawn shield orcs as elites");
            }
        }
    }

    @Test void stageThreeEveryWaveCanGuaranteeOneBoarAndRotorWavesTwo() {
        for (int seed = 0; seed < 100; seed++) {
            for (int count = 6; count <= 12; count++) {
                var normal = GrassRoster.wave(3, count, false, 1, 1, -1, new Random(seed));
                assertEquals(1, normal.stream().filter(kind -> kind == BOAR).count());
                var rotor = GrassRoster.wave(3, count, false, 1, 2, -1, new Random(seed));
                assertEquals(2, rotor.stream().filter(kind -> kind == BOAR).count());
            }
            var elite = GrassRoster.wave(3, GrassBattle.eliteGroupSize(3), true, 1, 1, -1, new Random(seed));
            assertEquals(0, elite.stream().filter(kind -> kind == BOAR).count(),
                    "elite rooms never spawn boars as elites");
        }
    }

    @Test void stageTwoCanGuaranteeOneShieldOrcAndEliteRoomsNeverSpawnIt() {
        for (int seed = 0; seed < 100; seed++) {
            for (int count = 6; count <= 12; count++) {
                var normal = GrassRoster.wave(2, count, false, 1, -1, 1, new Random(seed));
                assertEquals(1, normal.stream().filter(kind -> kind == SHIELD_ORC).count());
            }
            var elite = GrassRoster.wave(2, GrassBattle.eliteGroupSize(2), true, 1, -1, 1, new Random(seed));
            assertEquals(0, elite.stream().filter(kind -> kind == SHIELD_ORC).count());
        }
    }

    @Test void rotorChargesAndShieldEscortsDoNotStealTwinOrSpecialSlots() {
        int escorts = 0, pairs = 0;
        for (int seed = 0; seed < 1200; seed++) {
            var wave = GrassBattle.rollWave(3, 8, false, 2, true, new Random(31L * seed));
            var kinds = wave.kinds();
            assertEquals(8, kinds.size());
            assertEquals(2, kinds.stream().filter(k -> k == BOAR).count());
            int twins = 0, lilies = 0;
            for (int i = 0; i < kinds.size(); i++) {
                var elite = wave.elites()[i];
                if (kinds.get(i) == BOAR || kinds.get(i) == SHIELD_ORC || kinds.get(i) == SCAVENGER || kinds.get(i) == MOLE_GOBLIN)
                    assertEquals(GrassEnemy.EliteType.NONE, elite);
                if (elite == GrassEnemy.EliteType.TWIN_HEART) twins++;
                if (elite == GrassEnemy.EliteType.LILY_ACOLYTE) lilies++;
            }
            assertTrue(twins == 0 || twins == 2);
            assertTrue(lilies <= 1);
            if (twins == 2) pairs++;
            if (lilies == 1 && kinds.contains(SHIELD_ORC)) escorts++;
        }
        assertTrue(pairs > 0 && escorts > 0);
    }
}
