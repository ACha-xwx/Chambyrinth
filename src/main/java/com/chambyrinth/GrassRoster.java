package com.chambyrinth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import static com.chambyrinth.EnemyKind.*;

/** The entry room has only one combat neighbour. Its first wave introduces each stage's addition. */
final class GrassRoster {
    private record Pool(List<EnemyKind> frontline, List<EnemyKind> ranged, EnemyKind newcomer) {}
    private static final List<Pool> STAGES = List.of(
            new Pool(List.of(SCOUT), List.of(RED_BUD), RED_BUD),
            new Pool(List.of(SCOUT, AXEMAN), List.of(RED_BUD), AXEMAN),
            new Pool(List.of(SCOUT, AXEMAN), List.of(RED_BUD, BLUE_BUD), BLUE_BUD),
            new Pool(List.of(SCOUT, AXEMAN, GUARD), List.of(RED_BUD, BLUE_BUD), GUARD),
            new Pool(List.of(SCOUT, AXEMAN, GUARD), List.of(RED_BUD, BLUE_BUD, VIOLET_BUD), VIOLET_BUD));

    static List<EnemyKind> wave(int stage, int count, boolean tutorial, Random random) {
        Pool pool = STAGES.get(stage - 1);
        // Keep the smaller elite squads mixed with roughly the same share of plants.
        int minRanged = count <= 6 ? 1 : count <= 9 ? 2 : 3;
        int ranged = tutorial && pool.newcomer.ranged() ? minRanged : random.nextInt(minRanged, minRanged + 2);
        List<EnemyKind> kinds = new ArrayList<>(count);
        for (int i = 0; i < ranged; i++) {
            kinds.add(tutorial && pool.newcomer.ranged() ? pool.newcomer : pick(pool.ranged, random));
        }
        if (tutorial && !pool.newcomer.ranged()) {
            int newcomers = Math.min(count / 2, count - ranged - 1);
            for (int i = 0; i < newcomers; i++) kinds.add(pool.newcomer);
            // A familiar scout makes the new silhouette and wind-up easy to compare.
            kinds.add(SCOUT);
        }
        while (kinds.size() < count) kinds.add(pick(pool.frontline, random));
        Collections.shuffle(kinds, random);
        return kinds;
    }

    private static EnemyKind pick(List<EnemyKind> kinds, Random random) {
        return kinds.get(random.nextInt(kinds.size()));
    }

    private GrassRoster() {}
}
