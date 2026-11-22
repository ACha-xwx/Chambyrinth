package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import javafx.geometry.Point2D;

final class RoomEntryTrigger {
    private static final double PLAYER_RADIUS = 12;
    private static final double DOOR_HALF_WIDTH = 32;

    private RoomEntryTrigger() { }

    static boolean entered(RoomNode current, RoomNode next, Point2D playerCenter) {
        DoorSide side = current.doors().entrySet().stream()
                .filter(entry -> entry.getValue() == next.id())
                .map(java.util.Map.Entry::getKey)
                .findFirst().orElse(null);
        if (side == null) return false;
        DoorSide entrySide = side.opposite();

        double centerX = next.centerX() * 16.0;
        double centerY = next.centerY() * 16.0;
        double halfWidth = next.template().widthTiles() * 8.0;
        double halfHeight = next.template().heightTiles() * 8.0;
        boolean crossed = switch (entrySide) {
            case NORTH -> playerCenter.getY() >= centerY - halfHeight + PLAYER_RADIUS;
            case SOUTH -> playerCenter.getY() <= centerY + halfHeight - PLAYER_RADIUS;
            case WEST -> playerCenter.getX() >= centerX - halfWidth + PLAYER_RADIUS;
            case EAST -> playerCenter.getX() <= centerX + halfWidth - PLAYER_RADIUS;
        };
        if (!crossed) return false;

        double lateral = side.dx() == 0 ? Math.abs(playerCenter.getX() - centerX)
                : Math.abs(playerCenter.getY() - centerY);
        return lateral <= DOOR_HALF_WIDTH
                && (next.template().shape() == RoomShape.RECTANGLE
                || playerCenter.distance(centerX, centerY) <= halfWidth - PLAYER_RADIUS);
    }
}
