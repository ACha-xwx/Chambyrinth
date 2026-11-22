package com.chambyrinth.map;

import java.util.List;

public record RoomTemplate(String id, RoomShape shape, int widthTiles, int heightTiles,
                           List<Obstacle> obstacles, Point spawn, List<InteractionPoint> interactions) {
    public RoomTemplate {
        obstacles = List.copyOf(obstacles);
        interactions = List.copyOf(interactions);
    }

    public record Point(double x, double y) { }
    public enum ObstacleKind { ROCK, STUMP, TREE }
    public record Obstacle(int x, int y, int width, int height, ObstacleKind kind) {
        public Obstacle(int x, int y, int width, int height) {
            this(x, y, width, height, ObstacleKind.ROCK);
        }
    }
    public record InteractionPoint(String id, String label, Point position) { }
}
