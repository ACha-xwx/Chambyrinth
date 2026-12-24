package com.chambyrinth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MimicRevealStateTest {
    @Test void chestTellIsBriefAndRepeatsEveryFourSeconds() {
        var reveal = new MimicRevealState();
        assertEquals(1, reveal.trembleOffset());
        reveal.advance(.06);
        assertEquals(-1, reveal.trembleOffset());
        reveal.advance(.06);
        assertEquals(0, reveal.trembleOffset());
        reveal.advance(3.88);
        assertEquals(1, reveal.trembleOffset());
    }

    @Test void preemptiveShotStunsExposesAndDoublesTheReward() {
        var reveal = new MimicRevealState();
        reveal.revealByShot();
        assertTrue(reveal.preemptive());
        assertTrue(reveal.stunned());
        assertEquals(1.5, reveal.damageMultiplier());
        assertEquals(16, reveal.rewardCoins(8));

        reveal.advance(1.49);
        assertTrue(reveal.stunned());
        reveal.advance(.02);
        assertFalse(reveal.stunned());
        assertEquals(1, reveal.damageMultiplier());
    }

    @Test void ordinaryInteractionKeepsTheUsualRewardAndNoStun() {
        var reveal = new MimicRevealState();
        assertFalse(reveal.preemptive());
        assertFalse(reveal.stunned());
        assertEquals(1, reveal.damageMultiplier());
        assertEquals(8, reveal.rewardCoins(8));
    }
}
