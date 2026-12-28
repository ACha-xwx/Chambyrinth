package com.chambyrinth.map;

import java.util.HashSet;
import java.util.Set;

public final class ExplorationState {
    private final GameMap map;
    private final Set<Integer> visited = new HashSet<>();
    private final Set<Integer> revealed = new HashSet<>();

    public ExplorationState(GameMap map) { this.map = map; }

    public void enter(int roomId) {
        if (!map.adjacency().containsKey(roomId)) throw new IllegalArgumentException("unknown room " + roomId);
        visited.add(roomId);
        revealed.add(roomId);
        revealed.addAll(map.adjacency().get(roomId));
    }

    public boolean isVisited(int roomId) { return visited.contains(roomId); }
    public boolean isRevealed(int roomId) { return revealed.contains(roomId); }
    public Set<Integer> visitedRooms() { return Set.copyOf(visited); }
    public Set<Integer> revealedRooms() { return Set.copyOf(revealed); }

    public void restore(Set<Integer> visitedRooms, Set<Integer> revealedRooms) {
        visited.clear();
        visited.addAll(visitedRooms);
        revealed.clear();
        revealed.addAll(revealedRooms);
    }
}
