package com.chambyrinth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import static com.chambyrinth.EnemyKind.*;

/** Seeded enemy pools shared by all campaign encounters on a floor. */
final class GrassRoster {
    private record Pool(List<EnemyKind> frontline, List<EnemyKind> ranged) {}
    private static final List<Pool> STAGES = List.of(
            new Pool(List.of(SCOUT), List.of(RED_BUD)),
            new Pool(List.of(SCOUT, AXEMAN), List.of(RED_BUD)),
            new Pool(List.of(SCOUT, AXEMAN), List.of(RED_BUD, BLUE_BUD)),
            new Pool(List.of(SCOUT, AXEMAN, GUARD), List.of(RED_BUD, BLUE_BUD, THORN_CANNON)),
            new Pool(List.of(SCOUT, AXEMAN, GUARD), List.of(RED_BUD, BLUE_BUD, VIOLET_BUD, THORN_CANNON)));

    static final double SCAVENGER_WAVE_CHANCE = .45;
    static final double MOLE_EARLY_WAVE_CHANCE = .70;
    static final double MOLE_LATE_WAVE_CHANCE = .45;

    static List<EnemyKind> available(int stage) {
        Pool pool = STAGES.get(stage - 1);
        var kinds = new ArrayList<>(pool.frontline);
        kinds.add(MOLE_GOBLIN);
        if (stage >= 2) kinds.add(SCAVENGER);
        if (stage >= 2) kinds.add(SHIELD_ORC);
        if (stage >= 3) kinds.add(BOAR);
        kinds.addAll(pool.ranged);
        return List.copyOf(kinds);
    }

    static List<EnemyKind> introduced(int stage) {
        if (stage == 1) return available(1);
        var previous = available(stage - 1);
        return available(stage).stream().filter(kind -> !previous.contains(kind)).toList();
    }

    static List<EnemyKind> wave(int stage, int count, boolean eliteRoom, Random random) {
        return wave(stage, count, eliteRoom, 1, -1, -1, random);
    }

    static List<EnemyKind> wave(int stage, int count, boolean eliteRoom, int waveNumber, Random random) {
        return wave(stage, count, eliteRoom, waveNumber, -1, -1, random);
    }

    /** Negative counts use the seeded optional spawn roll for that species. */
    static List<EnemyKind> wave(int stage, int count, boolean eliteRoom, int waveNumber,
                                int guaranteedBoars, int guaranteedShields, Random random) {
        Pool pool = STAGES.get(stage - 1);
        // Scale the number of plants with the size of this wave.
        int minRanged = count <= 6 ? 1 : count <= 9 ? 2 : 3;
        int ranged = random.nextInt(minRanged, minRanged + 2);
        List<EnemyKind> rangedPool = eliteRoom
                ? pool.ranged.stream().filter(kind -> kind != THORN_CANNON).toList()
                : pool.ranged;
        List<EnemyKind> kinds = new ArrayList<>(count);
        int cannons = 0;
        for (int i = 0; i < ranged; i++) {
            EnemyKind picked = pick(rangedPool, random);
            if (picked == THORN_CANNON && cannons >= 2) {
                var others = rangedPool.stream().filter(kind -> kind != THORN_CANNON).toList();
                picked = pick(others, random);
            }
            if (picked == THORN_CANNON) cannons++;
            kinds.add(picked);
        }
        while (kinds.size() < count) kinds.add(pick(pool.frontline, random));
        if (!eliteRoom && stage >= 3) {
            diversify(kinds.subList(0, ranged), rangedPool, random);
            diversify(kinds.subList(ranged, count), pool.frontline, random);
        }
        // Scavenger slimes start in 1-2 from wave 2 onward so combat drops can already be in play.
        if (!eliteRoom && stage >= 2 && waveNumber >= 2 && count >= 6
                && random.nextDouble() < SCAVENGER_WAVE_CHANCE) {
            replaceDuplicateFrontliners(kinds, ranged, SCAVENGER, 1, random);
        }
        if (!eliteRoom && guaranteedBoars >= 0) {
            replaceDuplicateFrontliners(kinds, ranged, BOAR, guaranteedBoars, random);
        } else if (!eliteRoom && stage >= 3 && count >= 6 && random.nextDouble() < .45) {
            // A single boar teaches the charge without turning a large wave into a collision wall.
            replaceDuplicateFrontliners(kinds, ranged, BOAR, 1, random);
        }
        if (!eliteRoom && guaranteedShields >= 0) {
            replaceDuplicateFrontliners(kinds, ranged, SHIELD_ORC, guaranteedShields, random);
        } else if (!eliteRoom && stage >= 2 && count >= 6 && random.nextDouble() < .45) {
            // At most one shield orc per standard wave keeps flanking tactical without blocking every lane.
            replaceDuplicateFrontliners(kinds, ranged, SHIELD_ORC, 1, random);
        }
        // Mole Goblins appear only in normal combat waves (starting 1-1), never in elite rooms or study openings.
        if (!eliteRoom && count - ranged >= 2) {
            double moleChance = stage <= 2 ? MOLE_EARLY_WAVE_CHANCE : MOLE_LATE_WAVE_CHANCE;
            if (random.nextDouble() < moleChance) {
                int moleCount = (count >= 8 && random.nextDouble() < .35) ? 2 : 1;
                replaceDuplicateFrontliners(kinds, ranged, MOLE_GOBLIN, moleCount, random);
            }
        }
        Collections.shuffle(kinds, random);
        return kinds;
    }

    private static boolean isSpecialFrontliner(EnemyKind kind) {
        return kind == SCAVENGER || kind == BOAR || kind == SHIELD_ORC || kind == MOLE_GOBLIN;
    }

    private static void replaceDuplicateFrontliners(List<EnemyKind> kinds, int ranged, EnemyKind special,
                                                    int requested, Random random) {
        for (int placed = 0; placed < requested; placed++) {
            var duplicates = new ArrayList<Integer>();
            for (int i = ranged; i < kinds.size(); i++) {
                EnemyKind candidate = kinds.get(i);
                if (candidate != special && !isSpecialFrontliner(candidate)
                        && kinds.subList(ranged, kinds.size()).stream()
                                .filter(kind -> kind == candidate).count() > 1) {
                    duplicates.add(i);
                }
            }
            if (duplicates.isEmpty()) {
                for (int i = ranged; i < kinds.size(); i++) {
                    EnemyKind candidate = kinds.get(i);
                    if (candidate != special && !isSpecialFrontliner(candidate)) duplicates.add(i);
                }
            }
            if (duplicates.isEmpty()) break;
            kinds.set(duplicates.get(random.nextInt(duplicates.size())), special);
        }
    }

    // Keep a varied roll intact. Replace just one duplicate in an all-identical group.
    private static void diversify(List<EnemyKind> group, List<EnemyKind> pool, Random random) {
        if (group.size() < 2 || pool.size() < 2) return;
        var first = group.getFirst();
        if (group.stream().anyMatch(kind -> kind != first)) return;
        var alternatives = pool.stream().filter(kind -> kind != first).toList();
        group.set(0, pick(alternatives, random));
    }

    static List<EnemyKind> studyOpening(int count,Random random) {
        // The authored study routes use one marked flower, plus scouts on their approach markers.
        var kinds = new ArrayList<EnemyKind>();
        kinds.add(RED_BUD);
        while (kinds.size()<count) kinds.add(pick(STAGES.getFirst().frontline,random));
        Collections.shuffle(kinds,random);
        return kinds;
    }

    private static EnemyKind pick(List<EnemyKind> kinds, Random random) {
        return kinds.get(random.nextInt(kinds.size()));
    }

    private GrassRoster() {}
}
