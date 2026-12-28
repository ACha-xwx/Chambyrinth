package com.chambyrinth;

import javafx.geometry.Point2D;

/** A short, decelerating displacement, independent of movement and attack timers. */
final class BladePush {
    private static final double DURATION = .16;
    private Point2D displacement = Point2D.ZERO;
    private double remaining;

    boolean active() { return remaining > 0; }
    void clear() { remaining = 0; }
    void start(Point2D push) {
        displacement = push;
        remaining = DURATION;
    }
    Point2D advance(double dt) {
        double before = remaining;
        remaining = Math.max(0, remaining - dt);
        return displacement.multiply((before*before - remaining*remaining) / (DURATION*DURATION));
    }
}
