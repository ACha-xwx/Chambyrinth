package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RoomEntryTriggerTest {
    @ParameterizedTest @EnumSource(DoorSide.class)
    void enteringFromEitherEdgeTriggersAsSoonAsTheFeetClearTheGate(DoorSide entry) {
        RoomNode target = room(1, -1, -1, RoomShape.RECTANGLE, 24, 18, Map.of(entry, 0));
        RoomNode source = room(0, -1 + entry.dx(), -1 + entry.dy(), RoomShape.RECTANGLE, 32, 24,
                Map.of(entry.opposite(), 1));
        var center = new Point2D(target.centerX()*16, target.centerY()*16);
        var outside = new Point2D(entry.dx(), entry.dy());
        var across = new Point2D(entry.dy(), -entry.dx());
        var sill = center.add(entry.dx()*192, entry.dy()*144);
        double clearance = switch (entry) {
            case WEST, EAST -> 7;
            case NORTH -> 2;
            case SOUTH -> 6;
        };
        for (int sign : new int[]{-1, 1}) {
            var edge = sill.add(across.multiply(sign * 12));
            assertFalse(RoomEntryTrigger.entered(source, target, edge.add(outside.multiply(24))));
            assertFalse(RoomEntryTrigger.entered(source, target, edge.subtract(outside.multiply(clearance - .1))));
            var inside = edge.subtract(outside.multiply(clearance));
            assertTrue(RoomEntryTrigger.entered(source, target, inside));
            // Hug the inside wall immediately after stepping off the bridge.
            assertTrue(RoomEntryTrigger.entered(source, target, inside.add(across.multiply(sign * 48))));
            assertFalse(RoomEntryTrigger.entered(source, target, inside.add(across.multiply(sign * 256))));
        }
    }

    @Test void circularRoomFollowsWalkableTileEdgesAndRejectsOutsideCorners() {
        RoomNode source = room(0, 0, 0, RoomShape.RECTANGLE, 32, 24, Map.of(DoorSide.SOUTH, 1));
        RoomNode target = room(1, 0, 1, RoomShape.CIRCLE, 24, 24, Map.of(DoorSide.NORTH, 0));
        double top = target.centerY()*16 - 192;
        assertTrue(RoomEntryTrigger.entered(source, target, new Point2D(36, top + 2)));
        assertFalse(RoomEntryTrigger.entered(source, target, new Point2D(48, top + 2)));
        assertFalse(RoomEntryTrigger.entered(source, target, new Point2D(170, top + 20)));
        assertFalse(RoomEntryTrigger.entered(target, target, new Point2D(0, top + 48)));
    }

    private static RoomNode room(int id, int gridX, int gridY, RoomShape shape, int width, int height,
                                 Map<DoorSide, Integer> doors) {
        return new RoomNode(id, RoomKind.COMBAT, gridX, gridY,
                new RoomTemplate("test", shape, width, height, java.util.List.of(),
                        new RoomTemplate.Point(0, 0), java.util.List.of()), doors);
    }
}
