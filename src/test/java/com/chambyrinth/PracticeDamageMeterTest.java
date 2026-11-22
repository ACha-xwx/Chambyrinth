package com.chambyrinth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PracticeDamageMeterTest {
    @Test void dpsUsesTheLastSecondAndTotalDamageNeverDecays() {
        PracticeDamageMeter meter = new PracticeDamageMeter();
        meter.hit(2);
        meter.advance(.5);
        meter.hit(3);
        assertEquals(5, meter.dps(), 1e-9);
        assertEquals(5, meter.total(), 1e-9);

        meter.advance(.51);
        assertEquals(3, meter.dps(), 1e-9);
        meter.advance(.5);
        assertEquals(0, meter.dps(), 1e-9);
        assertEquals(5, meter.total(), 1e-9);
    }
}
