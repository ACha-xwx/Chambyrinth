package com.chambyrinth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CombatVitalsHudTest {
    @Test void rechargeReadoutFollowsDelayMovementAndCellBoundaries() {
        var vitals = new PlayerVitals();
        assertFalse(vitals.shieldRecharging());
        assertTrue(vitals.hit(2));
        vitals.update(4.5, false);
        assertFalse(vitals.shieldRecharging());
        assertEquals(0, vitals.shieldRechargeFraction());

        vitals.update(.5, true);
        assertTrue(vitals.shieldRecharging());
        assertEquals(0, vitals.shieldRechargeFraction());
        vitals.update(.5, true);
        assertEquals(.25, vitals.shieldRechargeFraction(), 1e-9);
        vitals.update(.75, false);
        assertEquals(5, vitals.shield());
        assertTrue(vitals.shieldRecharging());
        assertEquals(0, vitals.shieldRechargeFraction(), 1e-9);
        vitals.update(1, false);
        assertEquals(6, vitals.shield());
        assertFalse(vitals.shieldRecharging());
    }

    @Test void aFreshHitResetsRechargeReadoutAndDeadPlayerCannotRecharge() {
        var vitals = new PlayerVitals();
        vitals.hit(2);
        vitals.update(5.5, false);
        assertEquals(.5, vitals.shieldRechargeFraction(), 1e-9);
        assertTrue(vitals.hit(1));
        assertFalse(vitals.shieldRecharging());
        assertEquals(0, vitals.shieldRechargeFraction());
        vitals.update(1, false);
        assertTrue(vitals.hit(20));
        vitals.update(7, false);
        assertFalse(vitals.shieldRecharging());
        assertEquals(0, vitals.shieldRechargeFraction());
    }

    @Test void doseReadoutTracksRealBattlesAndIsImmutable() {
        var economy = new RunEconomy(12, new PlayerVitals(), new WeaponState(), ignored -> {});
        assertTrue(economy.hudDoses().isEmpty());
        economy.putInBelt(RunEconomy.Potion.POWER);
        economy.drink();
        assertEquals(new RunEconomy.HudDose(RunEconomy.Potion.POWER, 2, false), economy.hudDoses().getFirst());
        assertThrows(UnsupportedOperationException.class, () -> economy.hudDoses().clear());
        economy.beginBattle();
        assertEquals(new RunEconomy.HudDose(RunEconomy.Potion.POWER, 2, true), economy.hudDoses().getFirst());
        economy.clearBattle();
        assertEquals(new RunEconomy.HudDose(RunEconomy.Potion.POWER, 1, false), economy.hudDoses().getFirst());
        economy.beginBattle();
        economy.clearBattle();
        assertTrue(economy.hudDoses().isEmpty());
    }
}
