package com.chambyrinth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HitStopTest {
    @Test void overlappingImpactsKeepTheLongestPauseAndReturnElapsedRemainder() {
        var hitStop=new HitStop();
        hitStop.request(HitStop.Impact.SNIPER_OR_CRITICAL);
        hitStop.request(HitStop.Impact.SNIPER_OR_CRITICAL);
        assertEquals(.035,hitStop.remaining(),1e-9);
        assertEquals(0,hitStop.advance(.02),1e-9);
        assertEquals(.015,hitStop.remaining(),1e-9);

        hitStop.request(HitStop.Impact.PERFECT_PARRY);
        assertEquals(.055,hitStop.remaining(),1e-9);
        hitStop.request(HitStop.Impact.ELITE_DEFEAT_OR_ROOM_CLEAR);
        assertEquals(.065,hitStop.remaining(),1e-9);
        assertEquals(0,hitStop.advance(.05),1e-9);
        assertEquals(.035,hitStop.advance(.05),1e-9);
        assertFalse(hitStop.active());
        assertEquals(.01,hitStop.advance(.01),1e-9);
    }
}
