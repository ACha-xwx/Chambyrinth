package com.chambyrinth;

import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import javafx.geometry.Point2D;

final class RoomEntryTrigger {
    private RoomEntryTrigger() { }

    static boolean entered(RoomNode current, RoomNode next, Point2D footAnchor) {
        if (!current.doors().containsValue(next.id())) return false;

        int tile = RoomLandscape.TILE;
        int width = next.template().widthTiles() * tile;
        int height = next.template().heightTiles() * tile;
        int left = next.centerX() * tile - width / 2;
        int top = next.centerY() * tile - height / 2;
        SolidBounds feet = ChambyrinthApp.playerFootprint(footAnchor.getX(), footAnchor.getY());
        double x = feet.x() - left, y = feet.y() - top;
        if (x < 0 || y < 0 || x + feet.width() > width || y + feet.height() > height) return false;
        if (next.template().shape() == RoomShape.RECTANGLE) return true;

        // The room perimeter is stepped. Check the pixels occupied by the half-open foot box.
        int firstX = (int) x, lastX = (int) Math.ceil(x + feet.width()) - 1;
        int firstY = (int) y, lastY = (int) Math.ceil(y + feet.height()) - 1;
        return RoomLandscape.floorCell(firstX, firstY, width, height, true)
                && RoomLandscape.floorCell(firstX, lastY, width, height, true)
                && RoomLandscape.floorCell(lastX, firstY, width, height, true)
                && RoomLandscape.floorCell(lastX, lastY, width, height, true);
    }
}
