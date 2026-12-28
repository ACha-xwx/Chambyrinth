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
            new Pool(List.of(SCOUT, AXEMAN, GUARD), List.of(RED_BUD, BLUE_BUD)),
            new Pool(List.of(SCOUT, AXEMAN, GUARD), List.of(RED_BUD, BLUE_BUD, VIOLET_BUD)));

    static List<EnemyKind> available(int stage) {
        Pool pool = STAGES.get(stage - 1);
        var kinds = new ArrayList<>(pool.frontline);
        kinds.addAll(pool.ranged);
        return List.copyOf(kinds);
    }

    static List<EnemyKind> introduced(int stage) {
        if (stage == 1) return available(1);
        var previous = available(stage - 1);
        return available(stage).stream().filter(kind -> !previous.contains(kind)).toList();
    }

    static List<EnemyKind> wave(int stage, int count, boolean eliteRoom, Random random) {
        Pool pool = STAGES.get(stage - 1);
        // Scale the number of plants with the size of this wave.
        int minRanged = count <= 6 ? 1 : count <= 9 ? 2 : 3;
        int ranged = random.nextInt(minRanged, minRanged + 2);
        List<EnemyKind> kinds = new ArrayList<>(count);
        for (int i = 0; i < ranged; i++) kinds.add(pick(pool.ranged,random));
        while (kinds.size() < count) kinds.add(pick(pool.frontline, random));
        if (!eliteRoom && stage >= 3) {
            diversify(kinds.subList(0, ranged), pool.ranged, random);
            diversify(kinds.subList(ranged, count), pool.frontline, random);
        }
        Collections.shuffle(kinds, random);
        return kinds;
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
