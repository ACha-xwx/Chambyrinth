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

    static List<EnemyKind> wave(int stage, int count, Random random) {
        Pool pool = STAGES.get(stage - 1);
        // Keep the smaller elite squads mixed with roughly the same share of plants.
        int minRanged = count <= 6 ? 1 : count <= 9 ? 2 : 3;
        int ranged = random.nextInt(minRanged, minRanged + 2);
        List<EnemyKind> kinds = new ArrayList<>(count);
        for (int i = 0; i < ranged; i++) kinds.add(pick(pool.ranged,random));
        while (kinds.size() < count) kinds.add(pick(pool.frontline, random));
        Collections.shuffle(kinds, random);
        return kinds;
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
