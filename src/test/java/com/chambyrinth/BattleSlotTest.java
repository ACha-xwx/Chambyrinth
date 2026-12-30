package com.chambyrinth;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class BattleSlotTest {
    @Test void roomCapsPerfectParryChargeAndRetainsMeterBetweenRooms() {
        var slot = new BattleSlot(new Random(4));
        slot.enterRoom(2, 8);
        slot.perfectParry(); slot.perfectParry(); slot.perfectParry();
        assertEquals(20, slot.charge());
        slot.enterRoom(2, 9);
        slot.perfectParry();
        assertEquals(30, slot.charge());
    }

    @Test void lowHealthAndTrapDoubleKillsChargeAtTheirDefinedRates() {
        var slot = new BattleSlot(new Random(5));
        slot.enterRoom(1, 1);
        slot.kill(2, 0, false);
        slot.kill(3, 0, true);
        slot.advance(2);
        slot.kill(1, 1, true);
        assertEquals(20, slot.charge());
    }

    @Test void oneHealthWithoutShieldAwardsTwentyInsteadOfTheNormalLowHealthFive() {
        var noShield = new BattleSlot(new Random(51));
        noShield.kill(1,0,false);
        assertEquals(20,noShield.charge());

        var shielded = new BattleSlot(new Random(52));
        shielded.kill(1,1,false);
        assertEquals(5,shielded.charge());

        var twoHealth = new BattleSlot(new Random(53));
        twoHealth.kill(2,0,false);
        assertEquals(5,twoHealth.charge());
    }

    @Test void tripleProbabilityIsTwentyFivePercentAndEachPrizeHasEqualWeight() {
        var slot = new BattleSlot(new Random(2026));
        int[] triples = new int[BattleSlot.SYMBOLS.size()];
        int mixed = 0;
        for (int i=0;i<160_000;i++) {
            var result = slot.draw().prize();
            if (result == BattleSlot.Result.MIXED) mixed++;
            else triples[result.ordinal()]++;
        }
        assertEquals(120_000, mixed, 900);
        for (int count : triples) assertEquals(10_000, count, 500);
    }

    @Test void startConsumesFullMeterAndSpinAwardsResultAfterOneSecond() {
        var slot = new BattleSlot(new Random(6));
        slot.enterRoom(0, 2);
        for (int i=0;i<10;i++) slot.perfectParry();
        // The room cap limits parry-only charging, so use eligible trap kills for the remainder.
        for (int i=0;i<16;i++) { slot.kill(1,0,true); slot.advance(6); }
        while (slot.charge()<BattleSlot.CAPACITY) slot.kill(1,0,false);
        assertTrue(slot.start());
        assertEquals(0, slot.charge());
        assertNull(slot.spin(.99));
        assertNotNull(slot.spin(.01));
        assertTrue(slot.spinning(), "the stopped prize remains visible during the result hold");
        slot.spin(BattleSlot.RESULT_HOLD_SECONDS / 2);
        assertTrue(slot.spinning());
        slot.spin(BattleSlot.RESULT_HOLD_SECONDS / 2);
        assertFalse(slot.spinning());
    }

    @Test void nullArgumentsAndOutOfRangeReelIndexAreGuarded() {
        assertThrows(NullPointerException.class, () -> new BattleSlot(null));
        var slot = new BattleSlot(new Random(7));
        assertFalse(slot.active(null));
        assertEquals(0, slot.remaining(null));
        var roll = slot.draw();
        assertThrows(IndexOutOfBoundsException.class, () -> roll.reel(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> roll.reel(3));
    }
}
