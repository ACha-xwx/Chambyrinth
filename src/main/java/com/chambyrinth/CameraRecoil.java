package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;

/** A presentation-only camera target. The player and collision geometry never move with the kick. */
final class CameraRecoil {
    private static final double GUNFIRE_FREQUENCY = 20;
    private static final double GUNFIRE_IMPULSE = .85;
    private static final double GUNFIRE_SIDE_IMPULSE = .22;
    private static final double SLAM_DURATION = .35;
    private final DoubleProperty dx = new SimpleDoubleProperty();
    private final DoubleProperty dy = new SimpleDoubleProperty();
    private final Entity anchor = new Entity();
    private double kickX, kickY, kickVelocityX, kickVelocityY;
    private double slamAge = SLAM_DURATION, slamStrength;
    private double aimOffsetX, aimOffsetY;

    Entity follow(Entity player) {
        reset();
        anchor.xProperty().bind(player.xProperty().add(dx));
        anchor.yProperty().bind(player.yProperty().add(dy));
        return anchor;
    }

    void kick(double angle, double strength) {
        if (!Double.isFinite(angle) || !Double.isFinite(strength) || strength <= 0) return;
        double x = Math.cos(angle), y = Math.sin(angle);
        double impulse = strength * GUNFIRE_FREQUENCY * GUNFIRE_IMPULSE;
        double sideImpulse = impulse * GUNFIRE_SIDE_IMPULSE;
        // Accumulate shot impulses into a critically damped camera spring.
        // This begins at zero displacement, so the viewport never snaps to peak kick.
        kickVelocityX += x * impulse - y * sideImpulse;
        kickVelocityY += y * impulse + x * sideImpulse;
    }

    void advance(double dt) {
        if (!Double.isFinite(dt) || dt < 0) return;
        double decay = Math.exp(-GUNFIRE_FREQUENCY * dt);
        double springX = kickVelocityX + GUNFIRE_FREQUENCY * kickX;
        double springY = kickVelocityY + GUNFIRE_FREQUENCY * kickY;
        kickX = (kickX + springX * dt) * decay;
        kickY = (kickY + springY * dt) * decay;
        kickVelocityX = (kickVelocityX - GUNFIRE_FREQUENCY * springX * dt) * decay;
        kickVelocityY = (kickVelocityY - GUNFIRE_FREQUENCY * springY * dt) * decay;
        if (Math.hypot(kickX, kickY) < .02 && Math.hypot(kickVelocityX, kickVelocityY) < .25) {
            kickX = kickY = kickVelocityX = kickVelocityY = 0;
        }
        if (slamAge >= SLAM_DURATION) {
            dx.set(aimOffsetX + kickX);
            dy.set(aimOffsetY + kickY);
            return;
        }
        slamAge = Math.min(SLAM_DURATION, slamAge + dt);
        // A positive viewport displacement moves the rendered world in the opposite direction.
        double s = slamAge / SLAM_DURATION;
        double impact = slamStrength * (1-s) * (1-s);
        dx.set(aimOffsetX + kickX + impact * .32 * Math.sin(s * 5 * Math.PI));
        dy.set(aimOffsetY + kickY + impact * Math.cos(s * 6 * Math.PI));
    }

    void setAimOffset(double x, double y) {
        aimOffsetX = Math.clamp(x, -28, 28);
        aimOffsetY = Math.clamp(y, -22, 22);
        if (slamAge >= SLAM_DURATION) {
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
        kickX = kickY = kickVelocityX = kickVelocityY = 0;
        slamAge = SLAM_DURATION;
        dx.set(0);
        dy.set(0);
        aimOffsetX = aimOffsetY = 0;
    }
}
