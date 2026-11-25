package com.chambyrinth;

import javafx.geometry.Point2D;

/** Outbound axe flight followed by a homing return to its owner. */
final class AxeFlight {
    static final double SPEED = 300;
    static final double PLAYER_HOMING_SECONDS = 2.0;
    static final double TURN_RATE = Math.toRadians(85);
    final int damage;
    Point2D position;
    private double angle;
    double travelled, life = 3;
    double homingRemaining=PLAYER_HOMING_SECONDS;
    boolean returning, reflected, hitPlayer;

    AxeFlight(Point2D start, Point2D direction, double range, int damage) {
        position = start;
        Point2D initialDirection=direction.magnitude() > 1e-9 ? direction.normalize() : new Point2D(1,0);
        angle=Math.atan2(initialDirection.getY(),initialDirection.getX());
        this.range = range + SPEED * PLAYER_HOMING_SECONDS;
        life=2*range/SPEED+2*PLAYER_HOMING_SECONDS+.5;
        this.damage = damage;
    }

    private final double range;

    Point2D step(double dt, Point2D owner, Point2D target) {
        life -= dt;
        if (returning) {
            Point2D toOwner = owner.subtract(position);
            double distance = Math.min(toOwner.magnitude(), SPEED * dt);
            return toOwner.magnitude() > 1e-9 ? toOwner.normalize().multiply(distance) : Point2D.ZERO;
        }
        double distance = Math.min(SPEED * dt, Math.max(0, range - travelled));
        travelled += distance;
        if (travelled + 1e-9 >= range) returning = true;
        if(!reflected && homingRemaining>0 && target.distance(position)>1e-9) {
            double desired=Math.atan2(target.getY()-position.getY(),target.getX()-position.getX());
            double difference=Math.atan2(Math.sin(desired-angle),Math.cos(desired-angle));
            double turnTime=Math.min(dt,homingRemaining);
            angle+=Math.clamp(difference,-TURN_RATE*turnTime,TURN_RATE*turnTime);
            homingRemaining-=turnTime;
        }
        return new Point2D(Math.cos(angle),Math.sin(angle)).multiply(distance);
    }

    void reflect(Point2D reflectedDirection) {
        reflected = true;
        if (reflectedDirection.magnitude() > 1e-9)
            angle=Math.atan2(reflectedDirection.getY(),reflectedDirection.getX());
    }

    void returnToOwner() { returning = true; }
    boolean caughtBy(Point2D owner) { return returning && position.distance(owner) <= 8; }
}
