package com.chambyrinth;

import org.junit.jupiter.api.Test;

import static com.chambyrinth.WeaponMod.*;
import static com.chambyrinth.WeaponState.Profile.*;
import static org.junit.jupiter.api.Assertions.*;

class WeaponStateTest {
    @Test void spareCopiesCanBeMovedWithoutSharingSlotsOrResonance() {
        var w=new WeaponState();
        assertTrue(w.unlock(SMG));
        assertFalse(w.unlock(SHOTGUN));
        for (var mod:java.util.List.of(POWER,SPLITTER,FUSE)) assertTrue(w.receive(mod));
        assertTrue(w.hasResonance(Theme.PRISM));
        w.select(SMG);
        for (var slot:Slot.values()) assertNull(w.installed(slot));
        assertFalse(w.hasResonance(Theme.PRISM));
        assertFalse(w.installFromReserve(POWER));
        assertFalse(w.install(POWER));
        w.select(PISTOL);
        assertTrue(w.uninstall(Slot.ACTION));
        assertFalse(w.uninstall(Slot.ACTION));
        assertEquals(1,w.reserveCount(POWER));
        w.select(SMG);
        assertTrue(w.installFromReserve(POWER));
        assertEquals(0,w.reserveSize());
        assertFalse(w.hasResonance(Theme.PRISM));
        assertEquals(0,w.reserveSize());
        assertTrue(w.replaceWeapon(PISTOL,SNIPER));
        w.select(SNIPER);
        assertEquals(SNIPER,w.equipped());
        assertTrue(w.collected(PISTOL));
        assertFalse(w.unlocked(PISTOL));
        assertFalse(w.replaceWeapon(SMG,PISTOL));
        assertSame(POWER,w.installed(SMG,Slot.ACTION));
        assertEquals(2,w.reserveSize());
        assertEquals(0,w.reserveCount(POWER));
        assertEquals(1,w.reserveCount(SPLITTER));
        assertEquals(1,w.reserveCount(FUSE));
        for (var slot:Slot.values()) assertNull(w.installed(slot));
        assertTrue(w.replaceForTesting(SNIPER,PISTOL));
        assertFalse(w.replaceForTesting(SMG,PISTOL));
        assertEquals(java.util.Set.of(PISTOL,SMG),w.unlockedWeapons());
        assertSame(POWER,w.installed(SMG,Slot.ACTION));
        assertNull(w.installed(PISTOL,Slot.ACTION));
        assertEquals(2,w.reserveSize());
    }

    @Test void duplicateCopyTargetsTheOtherGunWhenTheCurrentGunAlreadyHasTheModel() {
        var w=new WeaponState();
        assertTrue(w.unlock(SMG));
        assertTrue(w.receive(POWER));
        assertSame(POWER,w.installed(PISTOL,Slot.ACTION));
        assertTrue(w.receive(POWER));
        assertSame(POWER,w.installed(SMG,Slot.ACTION));
        assertEquals(0,w.reserveSize());
    }

    @Test void profilesMatchTheDesignAndShareEnergy() {
        var w = new WeaponState();
        var first = w.fire(false);
        assertEquals(PISTOL, first);
        assertEquals(239, w.energy());
        w.unlock(SHOTGUN);
        w.select(SHOTGUN);
        w.advance(.18);
        assertNull(w.fire(false));
        w.advance(.32);
        var volley = w.fire(false);
        assertEquals(237, w.energy());
        assertEquals(192, first.range);
        assertEquals(4, first.damage);
        assertEquals(1, first.pellets);
        assertEquals(96, volley.range);
        assertEquals(5, volley.pellets);
        assertEquals(1, volley.damage);
        assertEquals(-15, volley.offsetDegrees(0));
        assertEquals(0, volley.offsetDegrees(2));
        assertEquals(15, volley.offsetDegrees(4));
        w.select(PISTOL);
        w.advance(.49);
        assertNull(w.fire(false));
        w.advance(.01);
        assertEquals(PISTOL, w.fire(false));
    }

    @Test void pistolDealsTwiceTheBaseDamageAtTwoShotsPerSecond() {
        var w = new WeaponState();
        var shot = w.shoot(false, false, false, false, false);
        assertEquals(4, shot.profile().damage);
        assertEquals(.50, PISTOL.interval, 1e-9);
        assertNull(w.shoot(false, false, false, false, false));
        w.advance(.49);
        assertNull(w.shoot(false, false, false, false, false));
        w.advance(.01);
        assertNotNull(w.shoot(false, false, false, false, false));
    }

    @Test void rapidFireMaintainsItsCadenceAcrossUnevenFrames() {
        var w = new WeaponState();
        w.unlock(SMG);
        w.select(w.nextUnlockedWeapon());
        assertEquals(SMG, w.equipped());
        assertEquals(PISTOL, w.nextUnlockedWeapon());
        w.advance(.18);
        assertEquals(SMG, w.fire(false));
        w.advance(.139);
        assertNull(w.fire(false));
        w.advance(.001);
        assertEquals(SMG, w.fire(false));

        int shots = 0;
        for (int frame = 0; frame < 34; frame++) {
            w.advance(frame % 2 == 0 ? .027 : .033, true);
            if (w.fire(false) != null) shots++;
        }
        assertEquals(7, shots);
        assertEquals(235.5, w.remainingEnergy());
        assertEquals("0.5", w.shotCostText(false));
        assertEquals("0.25", w.shotCostText(true));

        assertTrue(w.install(POWER));
        assertTrue(w.install(PIERCE));
        assertTrue(w.install(THIRD));
        assertFalse(w.install(FOCUS));
        assertFalse(w.install(PRECISION));
        w.advance(.20);
        var modified = w.shoot(true, false, false, false, false);
        assertEquals(2.40, modified.baseDamage(), 1e-9);
        assertEquals(PIERCE, modified.trajectory());
        assertEquals(THIRD, modified.impact());
        assertEquals(2, SMG.damage);
        assertEquals(.14, SMG.interval, 1e-9);
        assertEquals(.10, SMG.critChance, 1e-9);
        assertEquals(4, SMG.pelletDamage(.09999));
        assertEquals(2, SMG.pelletDamage(.10));
        assertEquals(SMG, w.compatibleProfile(DENSE_FORMATION));
    }

    @Test void smgSpendsTheLastQuarterEnergyWithTheSavingPotion() {
        var w = new WeaponState();
        w.unlock(SMG);
        assertTrue(w.spendEnergy(w.capacity()));
        assertEquals(.75, w.restore(.75));
        w.select(SMG);
        w.advance(.18);
        assertEquals(SMG, w.fire(false));
        assertEquals(.25, w.remainingEnergy());
        assertFalse(w.canAfford(false));
        assertTrue(w.canAfford(true));

        w.advance(.20);
        assertEquals(SMG, w.shoot(false, false, false, false, true).profile());
        assertEquals(0, w.remainingEnergy());
        w.advance(.20);
        assertEquals(EMERGENCY, w.shoot(false, false, false, false, true).profile());
    }

    @Test void eachPelletCanCritAtItsOwnWeaponThreshold() {
        assertEquals(8, PISTOL.pelletDamage(.14999));
        assertEquals(4, PISTOL.pelletDamage(.15));
        assertEquals(2, SHOTGUN.pelletDamage(.24999));
        assertEquals(1, SHOTGUN.pelletDamage(.25));
        assertEquals(4, EMERGENCY.pelletDamage(0));
        double[] rolls = {.12, .40, .64, .09, .92};
        assertEquals(7, java.util.Arrays.stream(rolls).mapToInt(SHOTGUN::pelletDamage).sum());
    }

    @Test void drawingFromIdleTakesPointEighteenSeconds() {
        var w = new WeaponState();
        w.unlock(SHOTGUN);
        w.select(SHOTGUN);
        w.advance(.17);
        assertNull(w.fire(true));
        w.select(SHOTGUN);
        w.advance(.01);
        assertEquals(SHOTGUN, w.fire(true));
        assertEquals(240, w.energy());
    }

    @Test void emergencyUsesNoEnergyAndPracticeStillGetsTheFullVolley() {
        var w = new WeaponState();
        for (int i = 0; i < 239; i++) {
            assertEquals(PISTOL, w.fire(false));
            w.advance(PISTOL.interval);
        }
        w.unlock(SHOTGUN);
        w.select(SHOTGUN);
        w.advance(.18);
        assertEquals(EMERGENCY, w.fire(false));
        assertEquals(1, w.energy());
        assertEquals(4, EMERGENCY.damage);
        assertEquals(1, EMERGENCY.pellets);
        w.advance(.49);
        assertNull(w.fire(false));
        w.advance(.01);
        assertEquals(SHOTGUN, w.fire(true));
        assertEquals(1, w.energy());
        w.enterFirstLevel();
        assertEquals(32, w.energy());
    }

    @Test void economyRestoresOneEnergyEveryThirdPaidShot() {
        for (var profile : WeaponState.WEAPONS) {
            var w = new WeaponState();
            if (profile != PISTOL) w.unlock(profile);
            w.select(profile);
            w.advance(.18);
            assertTrue(w.install(ECONOMY));
            for (int count=1; count<=6; count++) {
                assertEquals(profile,w.fire(true));
                w.advance(profile.interval);
                assertEquals(profile,w.fire(false));
                double spent = count * profile.costQuarters / 4.0;
                int refunded = count / 3;
                assertEquals(WeaponState.CAPACITY-spent+refunded,w.remainingEnergy(),profile+" shot "+count);
                w.advance(profile.interval);
            }
        }
    }

    @Test void weaponRestrictedPartsStayOnTheirOwnGun() {
        var w = new WeaponState();
        assertFalse(w.install(FOCUS));
        assertNull(w.installed(WeaponMod.Slot.TRAJECTORY));
        assertFalse(w.installCompatible(FOCUS));
        assertEquals(PISTOL,w.equipped());
        w.unlock(SHOTGUN);
        assertEquals(SHOTGUN,w.compatibleProfile(FOCUS));
        assertTrue(w.installCompatible(FOCUS));
        assertEquals(SHOTGUN,w.equipped());
        assertSame(FOCUS,w.installed(WeaponMod.Slot.TRAJECTORY));
        assertTrue(w.loadoutText().contains("收束管"));
        assertFalse(w.loadoutText().contains("休眠"));

        w.select(PISTOL);
        assertTrue(w.loadoutText().isEmpty());
        assertSame(FOCUS,w.installed(SHOTGUN,Slot.TRAJECTORY));
        w.advance(.18);
        assertEquals(440,w.shoot(true,false,false,false,false).speed());
    }

    @Test void selectionSkipsWeaponsUntilTheyAreUnlocked() {
        var w = new WeaponState();
        w.select(SHOTGUN);
        w.select(SMG);
        assertEquals(PISTOL,w.equipped());
        assertEquals(PISTOL,w.nextUnlockedWeapon());
        w.unlock(SMG);
        assertEquals(SMG,w.nextUnlockedWeapon());
        assertEquals(SMG,w.compatibleProfile(DENSE_FORMATION));
        assertFalse(w.unlock(SHOTGUN));
        assertTrue(w.replaceWeapon(SMG,SHOTGUN));
        assertEquals(SHOTGUN,w.nextUnlockedWeapon());
        assertFalse(w.unlocked(EMERGENCY));
    }

    @Test void developerTestingCanRemoveAnInstalledPartAndKeepItInReserve() {
        var w = new WeaponState();
        assertTrue(w.install(POWER));
        assertTrue(w.uninstall(WeaponMod.Slot.ACTION));
        assertNull(w.installed(WeaponMod.Slot.ACTION));
        assertTrue(w.reserveMods().contains(POWER));
    }

    @Test void newReceiverAndActionStatsHaveExplicitBehavior() {
        var w = new WeaponState();
        w.install(LONG_BARREL);
        assertEquals(440,w.shoot(true,false,false,false,false).speed(),1e-8);
        w.advance(.50);
        w.install(RAIL);
        assertEquals(572,w.shoot(true,false,false,false,false).speed(),1e-8);
        w.advance(.50);
        w.install(MAGNET_NOZZLE);
        assertEquals(528,w.shoot(true,false,false,false,false).speed(),1e-8);

        w.advance(.50);
        w.install(CONSTANT);
        var constant=w.shoot(true,false,false,false,false);
        assertEquals(1.2,constant.power(),1e-8);
        w.advance(.5);
        assertTrue(w.shoot(true,false,false,false,false)!=null);

        w.advance(.5);
        w.install(SHIELD_RESONANCE);
        assertEquals(1.2,w.shoot(true,true,false,false,false).power(),1e-8);
        w.advance(.5);
        w.install(FULL_CHARGE);
        assertEquals(1.2,w.shoot(true,false,false,false,false).power(),1e-8);
        w.advance(.5);
        w.install(ALTERNATOR);
        var high=w.shoot(true,false,false,false,false);
        assertEquals(1.675,high.power(),1e-8);
        assertEquals(1.675,high.power()*high.directPower(),1e-8);
        w.advance(.50);
        assertEquals(0,w.shoot(true,false,false,true,false).power(),1e-8);
        w.advance(.50);
        w.install(HEAT_LOCK);
        w.shoot(true,false,false,false,false);
        assertNull(w.shoot(true,false,false,false,false));
        w.advance(.79);
        assertNull(w.shoot(true,false,false,false,false));
        w.advance(.01);
        assertNotNull(w.shoot(true,false,false,false,false));
    }

    @Test void hiveCellAddsOneRechargeableShieldAndReplacementClampsIt() {
        var w = new WeaponState();
        var vitals = new PlayerVitals(w);
        assertTrue(w.install(HIVE_CELL));
        assertEquals(7,vitals.shieldCapacity());
        assertEquals(6,vitals.shield());
        vitals.update(6,false);
        assertEquals(7,vitals.shield());
        assertTrue(w.install(POWER));
        vitals.update(0,false);
        assertEquals(6,vitals.shield());
        assertTrue(w.install(HIVE_CELL));
        assertEquals(7,vitals.shieldCapacity());
        assertEquals(6,vitals.shield());
        assertEquals(240,w.capacity());
    }

    @Test void homingAndScheduledBeesUseSeparatePracticeAndPaidCycles() {
        var w=new WeaponState();
        w.install(HOMING_BEE);
        w.install(HIVE_SCHEDULER);
        for(int shot=1;shot<=12;shot++) {
            var paid=w.shoot(false,false,false,false,false);
            assertEquals(shot%3==0,paid.homingBee());
            assertEquals(shot%4==0,paid.scheduledBee());
            w.advance(PISTOL.interval);
            if(shot==2 || shot==8) {
                assertEquals(1,w.shoot(true,false,false,false,false).projectiles());
                w.advance(PISTOL.interval);
            }
        }
    }

    @Test void replacedPartsRemainOwnedAndCanBeReinstalledWithoutDuplicatingThem() {
        var w=new WeaponState();
        assertTrue(w.install(POWER));
        assertTrue(w.install(CONSTANT));
        assertSame(CONSTANT,w.installed(WeaponMod.Slot.ACTION));
        assertTrue(w.reserveMods().contains(POWER));
        assertFalse(w.owns(LIGHT));
        assertTrue(w.installCompatible(POWER));
        assertSame(POWER,w.installed(WeaponMod.Slot.ACTION));
        assertFalse(w.reserveMods().contains(POWER));
        assertTrue(w.reserveMods().contains(CONSTANT));
        assertFalse(w.installCompatible(POWER));
    }

    @Test void aSingleFrameCannotSkipAThinWallOrThePracticeBoundary() {
        var wall = new SolidBounds(10, -5, 2, 10);
        assertEquals(.1, wall.hit(0, 0, 100, 0), 1e-9);
        assertEquals(.44, wall.hit(100, 0, -200, 0), 1e-9);
        assertEquals(0, wall.hit(11, 0, 0, 0));
        assertEquals(Double.POSITIVE_INFINITY, wall.hit(0, 8, 100, 0));
        assertEquals(.5, ShotField.RANGE.exit(72, -40, 0, 20), 1e-9);
        assertEquals(0, ShotField.RANGE.exit(72, -29, 0, 5));
    }
}
