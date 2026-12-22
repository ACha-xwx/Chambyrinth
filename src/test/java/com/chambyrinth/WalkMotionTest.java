package com.chambyrinth;

import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

class WalkMotionTest {
    @Test void startsBelowTopSpeedAndRampsUp() {
        var motion = new WalkMotion();
        motion.advance(1, 0, 176, 1.0 / 60);
        assertTrue(motion.velocity().getX() > 0);
        assertTrue(motion.velocity().getX() < 176);
        for (int i = 0; i < 20; i++) motion.advance(1, 0, 176, 1.0 / 60);
        assertEquals(176, motion.velocity().getX(), 1e-8);
    }

    @Test void turningDropsSpeedBeforeAcceleratingAgain() {
        var motion = new WalkMotion();
        for (int i = 0; i < 20; i++) motion.advance(1, 0, 176, 1.0 / 60);
        motion.advance(0, 1, 176, 1.0 / 60);
        Point2D velocity = motion.velocity();
        assertEquals(0, velocity.getX(), 1e-8);
        assertTrue(velocity.getY() > 0 && velocity.getY() < 176);
    }

    @Test void blockedAxisKeepsTheOtherAxisForWallSliding() {
        var motion = new WalkMotion();
        for (int i = 0; i < 20; i++) motion.advance(1, 1, 176, 1.0 / 60);
        motion.blockAxes(true, false);
        assertEquals(0, motion.velocity().getX(), 1e-8);
        assertTrue(motion.velocity().getY() > 0);
    }
}
