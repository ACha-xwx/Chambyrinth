package com.chambyrinth;

import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

class WalkMotionTest {
    @ParameterizedTest
    @ValueSource(ints = {60, 144, 240})
    void holdingIntoAWallKeepsTheSameStrideAsUnobstructedDiagonalWalking(int fps) {
        var slide = new WalkMotion();
        var clear = new WalkMotion();
        double dt = 1.0 / fps;
        double distance = 0;
        double expected = 0;
        for (int i = 0; i < fps; i++) {
            Point2D step = slide.advance(1, -1, ChambyrinthApp.PLAYER_SPEED, dt);
            slide.blockAxes(true, false);
            assertEquals(0, slide.velocity().getX(), 1e-8);
            distance -= step.getY();
            expected -= clear.advance(1, -1, ChambyrinthApp.PLAYER_SPEED, dt).getY();
        }
        assertEquals(expected, distance, 1e-8, "distance driving run frames");
    }

    @Test void startsBelowTopSpeedAndRampsUp() {
        var motion = new WalkMotion();
        motion.advance(1, 0, 176, 1.0 / 60);
        assertTrue(motion.velocity().getX() > 0);
        assertTrue(motion.velocity().getX() < 176);
        for (int i = 0; i < 20; i++) motion.advance(1, 0, 176, 1.0 / 60);
        assertEquals(176, motion.velocity().getX(), 1e-8);
        assertTrue(!motion.slingReady());
        for (int i = 0; i < 60; i++) motion.advance(1, 0, 176, 1.0 / 60);
        assertTrue(motion.slingReady());
    }

    @Test void turningDropsSpeedBeforeAcceleratingAgain() {
        var motion = new WalkMotion();
        for (int i = 0; i < 20; i++) motion.advance(1, 0, 176, 1.0 / 60);
        motion.advance(0, 1, 176, 1.0 / 60);
        Point2D velocity = motion.velocity();
        assertEquals(0, velocity.getX(), 1e-8);
        assertTrue(velocity.getY() > 0 && velocity.getY() < 176);
        assertTrue(!motion.slingReady());
    }

    @Test void blockedAxisKeepsTheOtherAxisForWallSliding() {
        var motion = new WalkMotion();
        for (int i = 0; i < 20; i++) motion.advance(1, 1, 176, 1.0 / 60);
        motion.blockAxes(true, false);
        assertEquals(0, motion.velocity().getX(), 1e-8);
        assertTrue(motion.velocity().getY() > 0);
    }

    @Test void changingInputAfterSlidingUsesOnlyActualVelocity() {
        var motion = new WalkMotion();
        double dt = 1.0 / 60;
        for (int i = 0; i < 30; i++) {
            motion.advance(-1, 1, 176, dt);
            motion.blockAxes(false, true);
        }
        double slideSpeed = -motion.velocity().getX();
        assertEquals(176 / Math.sqrt(2), slideSpeed, 1e-8);
        var braking = motion.advance(0, 0, 176, dt);
        assertEquals(0, braking.getY(), 1e-8);
        assertTrue(braking.getX() < 0 && -braking.getX() < slideSpeed * dt);

        motion.advance(-1, 1, 176, dt);
        motion.blockAxes(false, true);
        var turn = motion.advance(1, 1, 176, dt);
        assertEquals(new WalkMotion().advance(1, 1, 176, dt), turn);
    }

    @Test void pushingIntoACornerCannotBankSpeed() {
        var motion = new WalkMotion();
        double dt = 1.0 / 60;
        for (int i = 0; i < 30; i++) {
            motion.advance(1, 1, 176, dt);
            motion.blockAxes(true, true);
        }
        assertEquals(Point2D.ZERO, motion.velocity());
        assertEquals(new WalkMotion().advance(1, 1, 176, dt), motion.advance(1, 1, 176, dt));
    }
}
