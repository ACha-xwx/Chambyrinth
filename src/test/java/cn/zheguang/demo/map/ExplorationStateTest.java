package cn.zheguang.demo.map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ExplorationStateTest {
    @Test
    void enteringRevealsOnlyRoomAndImmediateNeighborsAndPreservesVisits() {
        GameMap map = new MapGenerator().generate(654184L);
        ExplorationState state = new ExplorationState(map);
        int entrance = map.entranceId();
        int next = map.adjacency().get(entrance).getFirst();
        state.enter(entrance);
        assertTrue(state.isVisited(entrance));
        assertTrue(state.isRevealed(next));
        int far = map.adjacency().get(next).stream().filter(id -> id != entrance).findFirst().orElseThrow();
        assertFalse(state.isRevealed(far));
        state.enter(next);
        state.enter(entrance);
        assertTrue(state.isVisited(next));
        assertTrue(state.isRevealed(far));
    }
}
