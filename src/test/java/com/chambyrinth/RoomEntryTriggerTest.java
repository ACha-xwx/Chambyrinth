package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RoomEntryTriggerTest {
    @Test void rectangularRoomTriggersAtTheGateCollisionEdge() {
        RoomNode source = room(0, 0, 0, RoomShape.RECTANGLE, 32, 24, Map.of(DoorSide.EAST, 1));
        RoomNode target = room(1, 1, 0, RoomShape.RECTANGLE, 32, 24, Map.of(DoorSide.WEST, 0));
        double threshold = target.centerX() * 16.0 - target.template().widthTiles() * 8.0 + 12;

        assertFalse(RoomEntryTrigger.entered(source, target, new Point2D(threshold - .1, 0)));
        assertTrue(RoomEntryTrigger.entered(source, target, new Point2D(threshold, 0)));
        assertFalse(RoomEntryTrigger.entered(source, target, new Point2D(threshold, 33)));
    }

    @Test void circularRoomUsesTheSameDoorSillAndRejectsOffAxisApproach() {
        RoomNode source = room(0, 0, 0, RoomShape.RECTANGLE, 32, 24, Map.of(DoorSide.SOUTH, 1));
        RoomNode target = room(1, 0, 1, RoomShape.CIRCLE, 24, 24, Map.of(DoorSide.NORTH, 0));
        double threshold = target.centerY() * 16.0 - target.template().heightTiles() * 8.0 + 12;

        assertTrue(RoomEntryTrigger.entered(source, target, new Point2D(0, threshold)));
        assertFalse(RoomEntryTrigger.entered(source, target, new Point2D(36, threshold)));
    }

    private static RoomNode room(int id, int gridX, int gridY, RoomShape shape, int width, int height,
                                 Map<DoorSide, Integer> doors) {
        return new RoomNode(id, RoomKind.COMBAT, gridX, gridY,
                new RoomTemplate("test", shape, width, height, java.util.List.of(),
                        new RoomTemplate.Point(0, 0), java.util.List.of()), doors);
    }
}
