package com.chambyrinth;

import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Adversarial boundary and state-transition tests. Time-sensitive cases always have a hard timeout. */
class RobustnessAuditTest {
    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void zeroDamageInputIsHarmlessAndDoesNotChangeVitals() {
        var vitals = new PlayerVitals();
        assertFalse(vitals.hit(0));
        assertFalse(vitals.recentlyHit());
        assertEquals(6, vitals.health());
        assertEquals(6, vitals.shield());
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void negativeDamageInputDoesNotIncreaseHealthBeyondItsMaximum() {
        var vitals = new PlayerVitals();
        assertFalse(vitals.hit(-5));
        assertFalse(vitals.recentlyHit());
        assertTrue(vitals.health() <= vitals.maxHealth());
        assertTrue(vitals.shield() <= vitals.shieldCapacity());
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void maximumDamageNeverProducesNegativeHealthOrShield() {
        var vitals = new PlayerVitals();
        vitals.hit(Integer.MAX_VALUE);
        assertEquals(0, vitals.health());
        assertEquals(0, vitals.shield());
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void poisonRejectsNanMultiplierAndNonPositiveDuration() {
        var vitals = new PlayerVitals();
        for (double value : new double[]{Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, -1}) {
            assertFalse(vitals.applyPoison(3, value));
            vitals.shortenRechargeDelay(value);
            assertEquals(5, vitals.regenDelay());
        }
        assertFalse(vitals.applyPoison(0));
        assertFalse(vitals.applyPoison(-3));
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void poisonedVitalsRemainFiniteAfterNanDeltaAndCanRecover() {
        var vitals = new PlayerVitals();
        assertTrue(vitals.applyPoison(3));
        vitals.update(Double.NaN, false);
        vitals.update(.016, false);
        assertTrue(Double.isFinite(vitals.poison()));
        assertTrue(Double.isFinite(vitals.shieldRechargeFraction()));
        assertTrue(vitals.health() >= 0 && vitals.health() <= vitals.maxHealth());
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void hugeFinitePoisonDeltaCompletesWithoutUnboundedWork() {
        var vitals = new PlayerVitals();
        assertTrue(vitals.applyPoison(3));
        vitals.update(100, false);
        assertTrue(vitals.health() >= 0);
        assertTrue(Double.isFinite(vitals.shieldRechargeFraction()));
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void walkingHandlesOrdinaryDeltaAndRemainsResponsive() {
        var motion = new WalkMotion();
        motion.advance(1, 0, 100, .1);
        var displacement = motion.advance(1, 0, 100, .016);
        assertTrue(Double.isFinite(displacement.getX()));
        assertTrue(Double.isFinite(motion.velocity().getX()));
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void walkingHandlesTinyAndLargeFiniteSteps() {
        var motion = new WalkMotion();
        for (double dt : new double[]{0, 1e-12, .016, 10, 100}) {
            var displacement = motion.advance(1, 0, 100, dt);
            assertTrue(Double.isFinite(displacement.getX()));
            assertTrue(Double.isFinite(motion.velocity().getX()));
        }
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void zeroDirectionCannotStartDash() {
        var dash = new DashState();
        assertFalse(dash.start(0, 0));
        assertFalse(dash.active());
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void dashCompletesUnderHugeFiniteDelta() {
        var dash = new DashState();
        assertTrue(dash.start(1, 0));
        dash.advance(100);
        assertFalse(dash.active());
        assertEquals(0, dash.cooldownRemaining(), 1e-9);
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void reflectShieldKeepsFiniteHoldStateAfterOrdinaryDelta() {
        var shield = new ReflectShield();
        assertTrue(shield.start(Point2D.ZERO, false));
        shield.advance(.016);
        assertTrue(Double.isFinite(shield.holdRemaining()));
        assertTrue(shield.raised());
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void hitStopConsumesItsFinitePauseForOrdinaryElapsed() {
        var stop = new HitStop();
        stop.request(HitStop.Impact.PERFECT_PARRY);
        assertEquals(.045, stop.advance(.1), 1e-9);
        assertFalse(stop.active());
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void shootingTalentsProduceFiniteStatusAfterOrdinaryAdvance() {
        var talents = new ShootingTalents(Set.of(RunEconomy.Passive.READY_SHOT, RunEconomy.Passive.MOMENTUM));
        talents.advance(.016, false, 0);
        assertTrue(Double.isFinite(talents.status().readyDamage()));
        assertTrue(Double.isFinite(talents.status().criticalTime()));
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void weaponStateRejectsNanDeltaAndKeepsShooting() {
        var weapons = new WeaponState();
        weapons.advance(Double.NaN);
        weapons.advance(.6);
        assertNotNull(weapons.shoot(false, false, false, false, false));
        assertTrue(Double.isFinite(weapons.shootingStatus().readyDamage()));
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void bountyAndMimicClocksIgnoreInvalidDeltas() {
        var bounty = new RoomBounty(RoomBounty.Kind.SPEED_CLEAR, 1, 30, 1);
        bounty.start();
        var mimic = new MimicRevealState();
        for (double dt : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            bounty.advance(dt);
            mimic.advance(dt);
        }
        assertEquals(0, bounty.elapsed());
        assertFalse(bounty.failed());
        assertEquals(1, mimic.trembleOffset());
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void iceFreezeExpiresAtItsConfiguredDuration() {
        var freeze = new IceFreezeState();
        assertTrue(freeze.freeze());
        freeze.advance(3);
        assertFalse(freeze.active());
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void bindingRejectsNonPositiveDuration() {
        var binding = new PlayerBindingState();
        assertFalse(binding.bind(0));
        assertFalse(binding.bind(-1));
        assertFalse(binding.active());
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void poisonLethalTickUsesLastStandAndClearsRemainingPoison() {
        var vitals = new PlayerVitals();
        vitals.setHealth(1);
        vitals.setShield(0);
        vitals.enableLastStand();
        assertTrue(vitals.applyPoison(3));
        vitals.update(10, false);
        assertEquals(1, vitals.health());
        assertFalse(vitals.lastStandAvailable());
        assertTrue(vitals.applyPoison(1));
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void invalidShopIndicesAreRejectedWithoutChangingShopState() {
        var weapons = new WeaponState();
        var economy = new RunEconomy(9, new PlayerVitals(weapons), weapons, n -> {});
        var shop = economy.shop(1, 2);
        assertFalse(economy.purchase(shop, -1, true));
        assertFalse(economy.purchase(shop, 99, true));
        assertTrue(shop.goods.size() > 0);
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void invalidFixtureAndNullForgeInputsFailSafely() {
        assertThrows(IllegalArgumentException.class, () -> EventRoom.Type.fromFixtureId("invalid"));
        var forge = new EventRoom(EventRoom.Type.FORGE, 1);
        assertNull(forge.forgeOffer(new WeaponState(), null, null));
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void fullyOwnedThemeRejectsUnfundedSpinsAndRepeatedPrizeResolution() {
        var weapons = new WeaponState(); weapons.unlock(WeaponState.Profile.SHOTGUN);
        var machine = new SlotMachine(WeaponMod.Theme.PRISM, false, 3);
        for (var mod : WeaponMod.values()) if (mod.availableInDemo() && mod.theme == WeaponMod.Theme.PRISM)
            weapons.acquire(mod);
        assertTrue(machine.hasAvailablePart(weapons));
        assertFalse(machine.spin(weapons, 0, () -> fail("no ticket must not charge")));
        assertEquals(0, machine.spins());
        for (int i = 0; i < 10 && machine.prizes().isEmpty(); i++)
            assertTrue(machine.spin(weapons, 1, () -> {}));
        var prize = machine.prizes().getFirst();
        assertTrue(machine.install(prize, weapons));
        assertFalse(machine.install(prize, weapons));
        assertFalse(machine.discard(prize));
        assertEquals(1, weapons.reserveCount(prize.mod()));
        assertFalse(machine.install(new SlotMachine.Prize(1, 0, WeaponMod.POWER), weapons));
        assertFalse(machine.discard(new SlotMachine.Prize(1, 0, WeaponMod.POWER)));
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void laterPelletsRetainHalfOfNewTargetDamageBeyondVolleyThreshold() {
        var budget = new VolleyBudget(ShotSpec.plain(WeaponState.Profile.PISTOL), 10);
        var first = new Object();
        var second = new Object();
        assertEquals(38, budget.allocate(first, 100), 1e-9);
        assertEquals(28.75, budget.allocate(second, 100), 1e-9);
        assertEquals(28.75, budget.allocate(new Object(), 100), 1e-9);
        assertEquals(0, budget.remaining(), 1e-9);
    }
    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void dashRejectsNanDirectionAndRemainsFinite() {
        var dash = new DashState();
        assertFalse(dash.start(Double.NaN, 1));
        assertFalse(dash.start(1, Double.POSITIVE_INFINITY));
        assertFalse(dash.start(1, 0, Double.MAX_VALUE, 1));
        assertFalse(dash.start(1, 0, 1, Double.NaN));
        assertFalse(dash.active());
        assertEquals(0, dash.cooldownRemaining());
        assertTrue(Double.isFinite(dash.directionX()));
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void dashIgnoresNanDeltaAndCanFinishNormally() {
        var dash = new DashState();
        assertTrue(dash.start(1, 0));
        for (double dt : new double[]{Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 0, -1}) {
            assertEquals(0, dash.advance(dt));
            assertEquals(0, dash.progress());
            assertEquals(DashState.COOLDOWN, dash.cooldownRemaining());
        }
        assertEquals(DashState.DISTANCE, dash.advance(DashState.DURATION));
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void hitStopIgnoresNanElapsedAndKeepsPauseFinite() {
        var stop = new HitStop();
        stop.request(HitStop.Impact.PERFECT_PARRY);
        assertEquals(0, stop.advance(Double.NaN));
        assertTrue(Double.isFinite(stop.remaining()));
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void walkingIgnoresNanDeltaAndRecoversOnNextFrame() {
        var motion = new WalkMotion();
        assertEquals(Point2D.ZERO, motion.advance(1, 0, 100, Double.NaN));
        assertEquals(Point2D.ZERO, motion.advance(Double.POSITIVE_INFINITY, 0, 100, .1));
        assertEquals(Point2D.ZERO, motion.advance(1, 0, -1, .1));
        motion.advance(1, 0, 100, .016);
        assertTrue(Double.isFinite(motion.velocity().getX()));
    }



    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void shootingTalentsIgnoreNanDeltaAndKeepFiniteStatus() {
        var talents = new ShootingTalents(Set.of(RunEconomy.Passive.READY_SHOT));
        assertEquals(0, talents.advance(Double.NaN, false, 0));
        assertEquals(0, talents.advance(1, false, Double.POSITIVE_INFINITY));
        assertEquals(0, talents.status().readyDamage());
        assertTrue(Double.isFinite(talents.status().readyDamage()));
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void iceFreezeIgnoresNanDeltaAndCanThaw() {
        var freeze = new IceFreezeState();
        assertTrue(freeze.freeze());
        freeze.advance(Double.NaN);
        freeze.advance(3);
        assertFalse(freeze.active());
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void bindingRejectsNanDuration() {
        var binding = new PlayerBindingState();
        assertFalse(binding.bind(Double.NaN));
        assertFalse(binding.bind(Double.POSITIVE_INFINITY));
        assertTrue(binding.bind(1));
        binding.advance(Double.NaN);
        assertEquals(1, binding.remaining());
        binding.advance(1);
        assertFalse(binding.active());
    }

    @Test @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void reflectShieldIgnoresNanDeltaAndRemainsRaised() {
        var shield = new ReflectShield();
        assertFalse(shield.start(null, false));
        assertTrue(shield.start(new Point2D(1, 0), false));
        shield.aimAt(null);
        assertEquals(new Point2D(1, 0), shield.direction);
        shield.release();
        shield.advance(.25);
        assertTrue(shield.start(Point2D.ZERO, false));
        shield.advance(Double.NaN);
        shield.advance(Double.POSITIVE_INFINITY);
        assertEquals(ReflectShield.Interception.MISS, shield.intercept(Double.NaN, true).type());
        assertEquals(64./45, shield.holdRemaining());
        assertTrue(shield.raised());
        assertTrue(Double.isFinite(shield.holdRemaining()));
    }

}
