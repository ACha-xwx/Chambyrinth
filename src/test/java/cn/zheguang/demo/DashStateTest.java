package cn.zheguang.demo;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DashStateTest {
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
