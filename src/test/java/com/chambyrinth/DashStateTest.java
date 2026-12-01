package com.chambyrinth;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DashStateTest {
    @Test void cooldownFillsAgainstTheDurationOfThisDash() {
        var dash = new DashState();
        assertEquals(1, dash.cooldownProgress());
        assertTrue(dash.start(1, 0, 1, .55 * .75));
        assertEquals(0, dash.cooldownProgress());
        double quarter = DashState.COOLDOWN * .55 * .75 / 4;
        dash.advance(quarter);
        assertEquals(.25, dash.cooldownProgress(), 1e-9);
        assertFalse(dash.start(1, 0));
        dash.freeze(quarter * 4);
        dash.advance(quarter);
        assertEquals(.5, dash.cooldownProgress(), 1e-9);
        dash.advance(quarter * 2);
        assertEquals(1, dash.cooldownProgress());
        assertTrue(dash.frozen());
        assertFalse(dash.start(1, 0));
        dash.thaw();
        assertTrue(dash.start(1, 0));
        assertEquals(0, dash.cooldownProgress());
    }

    @Test void frozenInputNeitherStartsNorQueuesADash() {
        var dash = new DashState();
        dash.freeze(.70);
        assertFalse(dash.start(-1, 1));
        assertEquals(0, dash.advance(.69));
        assertFalse(dash.start(1, 0));
        assertEquals(0, dash.advance(.02));
        assertFalse(dash.active());
        assertTrue(dash.start(1, 0));
    }

    @Test void freezeAfterInvulnerabilityEndsCancelsRemainingTravelAndPreservesCooldown() {
        var dash = new DashState();
        dash.start(1, 0);
        dash.advance(.18);
        assertFalse(dash.immuneToDirectHit());
        dash.freeze(.55);
        assertFalse(dash.active());
        assertEquals(0, dash.advance(.55));
        assertFalse(dash.start(1, 0));
        dash.advance(.47);
        assertTrue(dash.start(1, 0));
    }
    @Test void travelsFiveTilesIncludingOnADiagonal() {
        var dash = new DashState();
        assertTrue(dash.start(1, -1));
        assertEquals(1, Math.hypot(dash.directionX(), dash.directionY()), 1e-9);
        double pixels = dash.advance(.15);
        assertTrue(dash.immuneToDirectHit());
        pixels += dash.advance(.02);
        assertFalse(dash.immuneToDirectHit());
        pixels += dash.advance(.22);
        assertTrue(dash.active());
        pixels += dash.advance(.01);
        assertEquals(80, pixels, 1e-9);
        assertFalse(dash.active());
    }

    @Test void hittingWallConsumesTheDashAndKeepsItsCooldown() {
        var dash = new DashState();
        assertTrue(dash.start(1, 0));
        dash.advance(.02);
        dash.stopAtWall();
        assertFalse(dash.immuneToDirectHit());
        assertEquals(0, dash.advance(1.17));
        assertFalse(dash.start(0, 1));
        dash.advance(.01);
        assertTrue(dash.start(0, 1));
    }
}
