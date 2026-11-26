package com.chambyrinth;

import javafx.geometry.Point2D;

/** A fixed-position lightning warning with a short dodge window. */
final class ThunderStrike {
    static final double DELAY=.2;
    static final double HIT_RADIUS=12;

    final Point2D target;
    private double elapsed;

    ThunderStrike(Point2D target) {
        this.target=target;
    }

    boolean advance(double dt) {
        elapsed+=dt;
        return elapsed>=DELAY;
    }

    boolean hits(Point2D player) {
        return target.distance(player)<=HIT_RADIUS;
    }
}
