package com.chambyrinth;

import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static com.chambyrinth.ReflectShield.Interception.*;
import static org.junit.jupiter.api.Assertions.*;

class ReflectShieldTest {
    private final WeaponState weapons = new WeaponState();
    private int breaks, ready;
    private final ReflectShield shield = new ReflectShield(weapons, () -> breaks++, () -> ready++);

    private void raise() { assertTrue(shield.start(Point2D.ZERO, false)); }
    private void charge(double expected) { assertEquals(expected, shield.chargeFraction() * 100, 1e-8); }

    @Test void emptyWeaponStillParriesAndOnlyFirstContactRefundsTheRaise() {
        assertTrue(weapons.spendEnergy(weapons.capacity()));
        raise();
        charge(82);
        shield.advance(1);
        charge(37);
        shield.release();
        shield.advance(.249);
        assertFalse(shield.start(Point2D.ZERO, false));
        shield.advance(.001);
        raise();
        charge(19);
        assertEquals(PERFECT, shield.intercept(.069, true).type());
        charge(57);
        assertEquals(PARRIED, shield.intercept(.07, true).type());
        charge(67);
        assertEquals(PARRIED, shield.intercept(.15, true).type());
        charge(77);
        assertEquals(30, weapons.remainingEnergy());
        shield.release();
        raise();
        charge(59);
        assertEquals(PARRIED, shield.intercept(.1, false).type());
        charge(87);
        shield.intercept(.11, true);
        shield.intercept(.12, true);
        charge(100);
    }

    @Test void lastBlockSucceedsAndReadyFiresExactlyOnceAfterSevenSeconds() {
        raise();
        shield.advance(1.6);
        charge(10);
        assertEquals(MISS, shield.intercept(0, false).type());
        charge(10);
        assertEquals(ABSORBED, shield.intercept(0, true).type());
        assertEquals(MISS, shield.intercept(0, true).type());
        assertFalse(shield.raised());
        assertEquals(1, breaks);
        assertEquals(7, shield.breakRemaining());
        shield.release();
        shield.enterRoom(1, 3);
        shield.advance(6.999);
        charge(0);
        assertFalse(shield.start(Point2D.ZERO, false));
        assertEquals(0, ready);
        shield.advance(.001);
        charge(100);
        shield.advance(1);
        assertEquals(1, ready);
        assertEquals(1, breaks);
        raise();
    }

    private void raiseOnReserve(double reserve) {
        raise();
        shield.advance((82 - reserve) / 45);
        shield.release();
        shield.advance(.25);
        raise();
        charge(Math.max(0, reserve - 18));
    }

    @Test void lowReserveKeepsBothParryWindowsAcrossFramesAndPredictedContacts() {
        for (double reserve : new double[]{18.01, 19, 22, 24.75}) {
            for (double contact : new double[]{.05, .14, .15}) {
                for (double elapsed : new double[]{0, contact}) {
                    shield.reset();
                    raiseOnReserve(reserve);
                    shield.advance(elapsed);
                    assertTrue(shield.raised());
                    boolean perfect = contact < .07;
                    assertEquals(perfect ? PERFECT : PARRIED, shield.intercept(contact - elapsed, true).type());
                    charge(Math.max(0, reserve - 18 - 45 * elapsed) + 18 + (perfect ? 20 : 10));
                    assertFalse(shield.broken());
                }
            }
        }
        assertEquals(0, breaks);
    }

    @Test void lowReserveBreaksWhenEmptyOnReleaseOrJustPastTheWindow() {
        for (double reserve : new double[]{19, 22, 24.75}) {
            shield.reset();
            raiseOnReserve(reserve);
            shield.advance(.15);
            charge(0);
            assertTrue(shield.raised());
            assertEquals(MISS, shield.intercept(.001, true).type());
            shield.advance(.001);
            assertEquals(7, shield.breakRemaining());

            shield.reset();
            raiseOnReserve(reserve);
            shield.advance((reserve - 18) / 45);
            charge(0);
            assertTrue(shield.raised());
            shield.release();
            assertEquals(7, shield.breakRemaining());
        }
        assertEquals(6, breaks);
    }

    @Test void lastChanceRefundsOnlyTheActualCostEvenAtTheWindowBoundary() {
        raiseOnReserve(7);
        shield.advance(.15);
        assertTrue(shield.raised());
        assertEquals(PARRIED, shield.intercept(0, true).type());
        charge(17);
        shield.release();
        raise();
        assertEquals(PERFECT, shield.intercept(0, false).type());
        charge(37);
        assertEquals(0, breaks);
    }

    @Test void lastChanceFailsOnReleaseOrExpiryAndResetDoesNotAnnounceReady() {
        raiseOnReserve(18);
        shield.release();
        assertEquals(1, breaks);
        shield.reset();
        raiseOnReserve(9);
        shield.advance(.151);
        assertEquals(2, breaks);
        assertTrue(shield.broken());
        shield.reset();
        shield.advance(8);
        assertEquals(0, ready);
        charge(100);
        raise();
    }

    @Test void recoveryUsesOnlyTimeAfterDelayAndRestartInterruptsIt() {
        raise();
        shield.advance(1);
        shield.release();
        shield.advance(2);
        shield.release();
        shield.enterRoom(1, 2);
        charge(37);
        shield.advance(.6);
        charge(47);
        raise();
        charge(29);
        shield.release();
        shield.advance(2.2);
        charge(29);
        shield.advance(5);
        charge(100);
    }

    @Test void frameSizedStepsReleaseOnTimeAndHoldingBreaksOnce() {
        raise();
        shield.release();
        for (int i=0; i<15; i++) shield.advance(1./60);
        raise();
        shield.advance(64./45);
        assertEquals(1, breaks);
        for (int i=0; i<420; i++) shield.advance(1./60);
        assertEquals(1, ready);
        charge(100);
    }

    @Test void mirrorAutomaticallyParriesBehindBrokenShieldWithoutRefillingIt() {
        var slot = new BattleSlot(new Random() {
            @Override public int nextInt(int bound) { return 1; }
        });
        var guns = new WeaponState(slot);
        guns.spendEnergy(guns.capacity());
        var guard = new ReflectShield(guns);
        assertTrue(guard.start(Point2D.ZERO, false));
        guard.advance(2);
        guard.advance(4);
        for (int i=0; i<5; i++) slot.kill(1, 0, false);
        assertTrue(slot.start());
        assertEquals(BattleSlot.Result.MIRROR, slot.spin(1));
        slot.spin(BattleSlot.RESULT_HOLD_SECONDS);
        assertEquals(.4, guard.contact(new Point2D(-30,0), new Point2D(10,0)), 1e-8);
        assertEquals(PERFECT, guard.intercept(.3, false).type());
        assertEquals(20, guns.remainingEnergy());
        assertEquals(0, guard.chargeFraction());
        slot.perfectParry();
        assertEquals(0, slot.charge());
        guard.advance(3);
        assertEquals(1, guard.chargeFraction());
        assertFalse(guard.broken());
        assertFalse(guard.start(Point2D.ZERO, false));
    }
}
