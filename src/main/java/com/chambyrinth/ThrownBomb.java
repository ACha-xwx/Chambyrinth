package com.chambyrinth;

import javafx.geometry.Point2D;

/** Parabolic lobbed bomb thrown by the Bomb Barrel Orc; bypasses shields and detonates on landing. */
final class ThrownBomb {
    static final double FLIGHT_SECONDS = .80;
    static final double BLAST_RADIUS = 34;
    static final int PLAYER_DAMAGE = 1;

    final Point2D start, target;
    final double duration;
    final double peakHeight;
    final double radius;
    final int damage;
    double elapsed;

    ThrownBomb(Point2D start, Point2D target) {
        this(start, target, FLIGHT_SECONDS, BLAST_RADIUS, PLAYER_DAMAGE);
    }

    ThrownBomb(Point2D start, Point2D target, double duration, double radius, int damage) {
        this.start = start;
        this.target = target;
        this.duration = duration;
        this.peakHeight = Math.clamp(24 + start.distance(target) * .18, 28, 52);
        this.radius = radius;
        this.damage = damage;
    }

    boolean advance(double dt) {
        elapsed = Math.min(duration, elapsed + Math.max(0, dt));
        return elapsed + 1e-9 >= duration;
    }

    double progress() {
        return Math.clamp(elapsed / duration, 0, 1);
    }

    Point2D groundPosition() {
        return start.interpolate(target, progress());
    }

    double liftHeight() {
        double t = progress();
        return 4 * peakHeight * t * (1 - t);
    }

    Point2D visualPosition() {
        return groundPosition().add(0, -liftHeight());
    }

    int sparkFrame() {
        return ((int) (elapsed * 12)) % 4;
    }

    boolean hits(Point2D point) {
        return point.distance(target) <= radius;
    }
}
