package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;

/** A presentation-only camera target. The player and collision geometry never move with the kick. */
final class CameraRecoil {
    private static final double DURATION = .18;
    private static final double SLAM_DURATION = .35;
    private final DoubleProperty dx = new SimpleDoubleProperty();
    private final DoubleProperty dy = new SimpleDoubleProperty();
    private final Entity anchor = new Entity();
    private double age = DURATION, directionX, directionY, amplitude;
    private double slamAge = SLAM_DURATION, slamStrength;
    private double aimOffsetX, aimOffsetY;

    Entity follow(Entity player) {
        reset();
        anchor.xProperty().bind(player.xProperty().add(dx));
        anchor.yProperty().bind(player.yProperty().add(dy));
        return anchor;
    }

    void kick(double angle, double strength) {
        directionX = Math.cos(angle);
        directionY = Math.sin(angle);
        amplitude = strength;
        age = 0;
        advance(0);
    }

    void advance(double dt) {
        if (age >= DURATION && slamAge >= SLAM_DURATION) {
            dx.set(aimOffsetX);
            dy.set(aimOffsetY);
            return;
        }
        age = Math.min(DURATION, age + dt);
        slamAge = Math.min(SLAM_DURATION, slamAge + dt);
        double t = age / DURATION;
        double envelope = amplitude * (1 - t) * (1 - t);
        double along = envelope * Math.cos(2 * Math.PI * t);
        double across = envelope * .25 * Math.sin(3 * Math.PI * t);
        // A positive viewport displacement moves the rendered world in the opposite direction.
        double s = slamAge / SLAM_DURATION;
        double impact = slamStrength * (1-s) * (1-s);
        dx.set(aimOffsetX + directionX * along - directionY * across
                + impact * .32 * Math.sin(s * 5 * Math.PI));
        dy.set(aimOffsetY + directionY * along + directionX * across
                + impact * Math.cos(s * 6 * Math.PI));
    }

    void setAimOffset(double x, double y) {
        aimOffsetX = Math.clamp(x, -28, 28);
        aimOffsetY = Math.clamp(y, -22, 22);
        if (age >= DURATION && slamAge >= SLAM_DURATION) {
            dx.set(aimOffsetX);
            dy.set(aimOffsetY);
        }
    }

    void slam(double shakeSetting) {
        slamStrength = 14 * shakeSetting;
        slamAge = 0;
        advance(0);
    }

    void reset() {
        age = DURATION;
        slamAge = SLAM_DURATION;
        dx.set(0);
        dy.set(0);
        aimOffsetX = aimOffsetY = 0;
    }
}
