package com.chambyrinth;

import javafx.geometry.Point2D;

/** Walking speeds and displacements in world pixels and seconds. */
final class WalkMotion {
    private static final double ACCELERATION = 1_400;
    private static final double BRAKING = 2_800;
    // A wall clips actual velocity, but holding the same input is not a turn.
    private Point2D direction = Point2D.ZERO;
    private double speed;
    private Point2D velocity = Point2D.ZERO;
    private double topSpeedTime;

    Point2D advance(double inputX, double inputY, double maxSpeed, double dt) {
        if (!Double.isFinite(inputX) || !Double.isFinite(inputY)
                || !Double.isFinite(maxSpeed) || maxSpeed < 0
                || !Double.isFinite(dt) || dt <= 0) return Point2D.ZERO;
        boolean walking = inputX != 0 || inputY != 0;
        if (walking) {
            Point2D next = new Point2D(inputX, inputY).normalize();
            if (!next.equals(direction)) {
                speed = Math.max(0, velocity.dotProduct(next));
                topSpeedTime = 0;
            }
            direction = next;
        } else {
            // Brake only along the component that survived collision.
            speed = velocity.magnitude();
            direction = velocity.normalize();
            topSpeedTime = 0;
        }
        speed = Math.min(speed, maxSpeed);

        double target = walking ? maxSpeed : 0;
        double rate = walking ? ACCELERATION : BRAKING;
        double rampTime = Math.min(dt, Math.abs(target - speed) / rate);
        double nextSpeed = Math.clamp(speed + (walking ? rate : -rate) * rampTime, 0, maxSpeed);
        double distance = (speed + nextSpeed) * .5 * rampTime + target * (dt - rampTime);
        speed = nextSpeed;
        velocity = direction.multiply(speed);
        if (walking && speed >= maxSpeed - 1e-6) topSpeedTime += dt;
        else topSpeedTime = 0;
        return direction.multiply(distance);
    }

    Point2D velocity() { return velocity; }
    boolean slingReady() { return topSpeedTime >= 1.0; }

    void blockAxes(boolean blockX, boolean blockY) {
        velocity = new Point2D(blockX ? 0 : velocity.getX(), blockY ? 0 : velocity.getY());
        if (blockX || blockY) topSpeedTime = 0;
        if (velocity.equals(Point2D.ZERO)) reset();
    }

    void reset() {
        direction = Point2D.ZERO;
        speed = 0;
        velocity = Point2D.ZERO;
        topSpeedTime = 0;
    }
}
