package com.chambyrinth;

import javafx.geometry.Point2D;

/** Outbound axe flight followed by a homing return to its owner. */
final class AxeFlight {
    static final double SPEED = SeedBolt.SPEED;
    final int damage;
    Point2D position, direction;
    double travelled, life = 3;
    boolean returning, reflected, hitPlayer;

    AxeFlight(Point2D start, Point2D direction, double range, int damage) {
        position = start;
        this.direction = direction.magnitude() > 1e-9 ? direction.normalize() : new Point2D(1,0);
        this.range = range;
        this.damage = damage;
    }

    private final double range;

    Point2D step(double dt, Point2D owner) {
        life -= dt;
        if (returning) {
            Point2D toOwner = owner.subtract(position);
            double distance = Math.min(toOwner.magnitude(), SPEED * dt);
            return toOwner.magnitude() > 1e-9 ? toOwner.normalize().multiply(distance) : Point2D.ZERO;
        }
        double distance = Math.min(SPEED * dt, Math.max(0, range - travelled));
        travelled += distance;
        if (travelled + 1e-9 >= range) returning = true;
        return direction.multiply(distance);
    }

    void reflect(Point2D reflectedDirection) {
        reflected = true;
        if (reflectedDirection.magnitude() > 1e-9) direction = reflectedDirection.normalize();
    }

    void returnToOwner() { returning = true; }
    boolean caughtBy(Point2D owner) { return returning && position.distance(owner) <= 8; }
}
