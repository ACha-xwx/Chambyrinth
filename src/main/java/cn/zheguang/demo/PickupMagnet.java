package cn.zheguang.demo;

import javafx.geometry.Point2D;

final class PickupMagnet {
    static final double RADIUS = 104;
    static final double PICKUP_RADIUS = 16;
    static final double SPEED = 240;

    record Step(Point2D position, boolean attracted, boolean collected) {}

    private PickupMagnet() {}

    static Step advance(Point2D pickup, Point2D player, double dt, boolean alreadyAttracted) {
        double distance = pickup.distance(player);
        if (distance <= PICKUP_RADIUS) return new Step(pickup, true, true);

        boolean attracted = alreadyAttracted || distance <= RADIUS;
        if (!attracted || dt <= 0) return new Step(pickup, attracted, false);

        double travel = Math.min(distance, SPEED * dt);
        Point2D next = pickup.interpolate(player, travel / distance);
        return new Step(next, true, next.distance(player) <= PICKUP_RADIUS);
    }
}
