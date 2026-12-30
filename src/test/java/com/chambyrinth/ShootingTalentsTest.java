package com.chambyrinth;

import javafx.application.Platform;
import javafx.geometry.Point2D;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.Set;

import static com.chambyrinth.RunEconomy.Passive.*;
import static com.chambyrinth.WeaponMod.*;
import static org.junit.jupiter.api.Assertions.*;

class ShootingTalentsTest {
    private static final double EPS = 1e-8;

    @BeforeAll static void start() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
    }

    private WeaponState guns(RunEconomy.Passive... passives) {
        var guns = new WeaponState();
        guns.setPassives(Set.of(passives));
        return guns;
    }

    private ShotSpec fire(WeaponState guns) {
        var shot = guns.shoot(false, false, false, false, false);
        assertNotNull(shot);
        return shot;
    }

    private ShotField field(double roll) {
        return new ShotField(List.of(), new Random() {
            @Override public double nextDouble() { return roll; }
        });
    }

    private void launch(ShotField field, ShotSpec shot) {
        field.fire(shot, false, Point2D.ZERO, Point2D.ZERO, 0, null);
        for (int i=0; i<60; i++) field.update(1./60, null);
    }

    private void checkCooldown(WeaponState guns, double seconds) {
        guns.advance(seconds - .0001);
        assertNull(guns.fire(false));
        guns.advance(.0001);
    }

    @Test void quickShooterOnlyCountsSuccessfulTriggerPullsAndResetsAfterTwoSeconds() {
        var guns = guns(QUICK_SHOOTER);
        guns.install(SHORT_BURST);
        for (int i=1; i<=17; i++) {
            var shot = fire(guns);
            assertEquals(i % 6 == 0 ? 3 : 1, shot.characterDamage(false));
            assertEquals(3, shot.projectiles());
            checkCooldown(guns, .5 / 1.15);
        }
        guns.advance(2 - .5 / 1.15);
        assertEquals(1, fire(guns).characterDamage(false));
    }

    @Test void slowDrawHasCorrectTitleAndCombinesWithQuickShooterAndWeaponRate() {
        assertEquals("慢拔", SLOW_DRAW.title);
        var guns = guns(SLOW_DRAW, QUICK_SHOOTER);
        guns.install(LIGHT);
        var shot = fire(guns);
        assertEquals(3, shot.characterDamage(false));
        assertEquals(4, shot.baseDamage(), EPS);
        checkCooldown(guns, .5 / (.75 * 1.15 * 1.1));
        fire(guns);
    }

    @Test void kineticConversionUsesOnlyCompleteTensOfActiveAttachmentRate() {
        var guns = guns(KINETIC_CONVERSION, QUICK_SHOOTER);
        guns.install(MOBILE);
        assertEquals(1.2, fire(guns).characterDamage(false),EPS);
        guns.advance(1);
        assertEquals(1.2, guns.shoot(false,true,true,false,false).characterDamage(false),EPS);
        assertTrue(guns.graze());
        guns.advance(1);
        assertEquals(1.6, guns.shoot(false,true,false,false,false).characterDamage(false), EPS);
        guns.advance(1);
        guns.install(LIGHT);
        var light = fire(guns);
        assertEquals(1.2, light.characterDamage(false), EPS);
        assertEquals(2.4, light.characterDamage(true), EPS);
        assertEquals(4, light.baseDamage(), EPS);
        guns.advance(1);
        guns.install(POWER);
        assertEquals(1, fire(guns).characterDamage(false));
        guns.advance(1);
        guns.install(LIGHT);
        assertTrue(guns.spendEnergy(guns.energy()));
        var emergency = fire(guns);
        assertEquals(WeaponState.Profile.EMERGENCY, emergency.profile());
        assertEquals(3, emergency.characterDamage(false)); // Sixth shot still triggers Quick Shooter.
        guns.advance(1);
        assertEquals(1, fire(guns).characterDamage(false));
    }

    @Test void readyShotUsesReleasedTimeOnlyAndResetsOnSuccess() {
        var guns = guns(READY_SHOT);
        guns.advance(.199);
        assertEquals(1, fire(guns).characterDamage(false));
        guns.advance(.2);
        assertNull(guns.fire(false));
        guns.advance(.3, true);
        assertEquals(1.5, fire(guns).characterDamage(false));
        guns.advance(.5, true);
        assertEquals(1, fire(guns).characterDamage(false));
        guns.advance(5);
        assertEquals(8, fire(guns).characterDamage(true));
    }

    @Test void momentumAndSuppressionStackOncePerVolleyAndCapAtTen() {
        var guns = guns(MOMENTUM, SUPPRESSIVE_FIRE);
        guns.install(SPLITTER);
        guns.install(SHORT_BURST);
        var field = field(.99);
        Object target = new Object();
        double[] damage = {0};
        field.trackPrecise(target, () -> new SolidBounds(24,-24,10,48), d -> damage[0]+=d);
        for (int i=0; i<12; i++) {
            damage[0] = 0;
            launch(field, fire(guns));
            assertEquals(5.4 + 1 + .2 * Math.min(i, 10), damage[0], EPS);
            checkCooldown(guns, .5 / (1 + .03 * Math.min(i+1,10)));
        }
        guns.advance(2);
        field.untrack(target);
        Object other = new Object();
        field.trackPrecise(other, () -> new SolidBounds(24,-24,10,48), d -> {});
        var switched = fire(guns);
        assertEquals(1, switched.characterDamage(other,false));
        launch(field, switched);
        checkCooldown(guns, .5 / 1.03);
        field.untrack(other);
        launch(field, fire(guns));
        checkCooldown(guns, .5);
        assertEquals(1, fire(guns).characterDamage(other,false));
    }

    @Test void delayedSplitCountsAsOneHitEvenWhenTheOriginalPelletExpiresFirst() {
        var guns = guns(SUPPRESSIVE_FIRE);
        guns.install(DELAYED_SPLIT);
        var field = field(.99);
        Object target = new Object();
        field.trackPrecise(target, () -> new SolidBounds(96,-30,6,60), d -> {});
        for (int i=0; i<3; i++) {
            var shot = fire(guns);
            launch(field, shot);
            assertEquals(1 + i*.2, shot.characterDamage(target,false), EPS);
            guns.advance(.5);
        }
    }

    @Test void criticalRefreshesWithoutStackingAndBackfireDoesNotLockGun() {
        var guns = guns(PRECISE_STRIKE);
        guns.install(HEAT_LOCK);
        var critical = field(.01);
        critical.trackPrecise(this, () -> new SolidBounds(20,-5,6,10), d -> {});
        launch(critical, fire(guns));
        checkCooldown(guns, .5 / 1.20);
        guns.advance(1);
        launch(critical, fire(guns));
        checkCooldown(guns, .5 / 1.20);
        fire(guns);
        checkCooldown(guns, .5 / 1.20);
        guns.advance(1.2);
        fire(guns);
        checkCooldown(guns, .50);
        fire(guns);
    }

    @Test void lateImpactsAfterSwitchingWeaponsAndPracticeCannotBuffCombat() {
        var guns = guns(MOMENTUM, SUPPRESSIVE_FIRE);
        var old = fire(guns);
        guns.unlock(WeaponState.Profile.SHOTGUN);
        guns.select(WeaponState.Profile.SHOTGUN);
        var field = field(.99);
        field.trackPrecise(this, () -> new SolidBounds(20,-15,6,30), d -> {});
        launch(field, old);
        checkCooldown(guns, .5);
        var practice = guns.shoot(true,false,false,false,false);
        launch(field, practice);
        guns.advance(.5);
        var combat = fire(guns);
        assertEquals(1, combat.characterDamage(this,false));
        launch(field, combat);
        checkCooldown(guns, .5 / 1.03);
        fire(guns);
    }
}
