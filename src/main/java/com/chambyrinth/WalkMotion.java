package com.chambyrinth;

import javafx.geometry.Point2D;

/** Walking speeds and displacements in world pixels and seconds. */
final class WalkMotion {
    private static final double ACCELERATION = 1_400;
    private static final double BRAKING = 2_800;
    private Point2D direction = Point2D.ZERO;
    private double speed;

    Point2D advance(double inputX, double inputY, double maxSpeed, double dt) {
        boolean walking = inputX != 0 || inputY != 0;
        if (walking) {
            Point2D next = new Point2D(inputX, inputY).normalize();
            // Keep only the speed already aligned with the new direction.
            speed = Math.min(maxSpeed, speed * Math.clamp(direction.dotProduct(next), 0, 1));
            direction = next;
        } else {
            speed = Math.min(speed, maxSpeed);
        }

        double target = walking ? maxSpeed : 0;
        double rate = walking ? ACCELERATION : BRAKING;
        double rampTime = Math.min(dt, Math.abs(target - speed) / rate);
        double nextSpeed = Math.clamp(speed + (walking ? rate : -rate) * rampTime, 0, maxSpeed);
        double distance = (speed + nextSpeed) * .5 * rampTime + target * (dt - rampTime);
        speed = nextSpeed;
        return direction.multiply(distance);
    }

    Point2D velocity() { return direction.multiply(speed); }

    void blockAxes(boolean blockX, boolean blockY) {
        Point2D velocity = velocity();
        if (blockX) velocity = new Point2D(0, velocity.getY());
        if (blockY) velocity = new Point2D(velocity.getX(), 0);
        speed = velocity.magnitude();
        direction = speed < 1e-9 ? Point2D.ZERO : velocity.normalize();
    }

    void reset() {
        direction = Point2D.ZERO;
        speed = 0;
    }
}
