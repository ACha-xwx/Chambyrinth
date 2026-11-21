package cn.zheguang.demo.map;

import java.util.List;

public final class MovementCollision {
    private MovementCollision() { }

    public static Point resolve(double x, double y, double dx, double dy, double radius,
                                double roomWidth, double roomHeight, RoomShape shape,
                                List<RoomTemplate.Obstacle> obstacles, double tileSize) {
        double nextX = x + dx;
        double nextY = y + dy;
        if (!insideRoom(nextX, y, radius, roomWidth, roomHeight, shape)) nextX = x;
        if (!insideRoom(nextX, nextY, radius, roomWidth, roomHeight, shape)) nextY = y;
        for (RoomTemplate.Obstacle obstacle : obstacles) {
            double left = obstacle.x() * tileSize;
            double top = obstacle.y() * tileSize;
            double right = left + obstacle.width() * tileSize;
            double bottom = top + obstacle.height() * tileSize;
            if (nextX + radius > left && nextX - radius < right && nextY + radius > top && nextY - radius < bottom) {
                if (nextX != x && nextY != y) {
                    if (!overlaps(nextX, y, radius, left, top, right, bottom)) nextY = y;
                    else if (!overlaps(x, nextY, radius, left, top, right, bottom)) nextX = x;
                    else { nextX = x; nextY = y; }
                } else { nextX = x; nextY = y; }
            }
        }
        return new Point(nextX, nextY);
    }

    private static boolean insideRoom(double x, double y, double radius, double width, double height, RoomShape shape) {
        if (shape == RoomShape.RECTANGLE) return Math.abs(x) + radius <= width / 2 && Math.abs(y) + radius <= height / 2;
        return Math.hypot(x, y) + radius <= width / 2;
    }

    private static boolean overlaps(double x, double y, double radius, double left, double top, double right, double bottom) {
        double nearestX = Math.max(left, Math.min(right, x));
        double nearestY = Math.max(top, Math.min(bottom, y));
        double dx = x - nearestX;
        double dy = y - nearestY;
        return dx * dx + dy * dy < radius * radius;
    }

    public record Point(double x, double y) { }
}
