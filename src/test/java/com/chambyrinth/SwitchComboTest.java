package com.chambyrinth;

import javafx.application.Platform;
import javafx.geometry.Point2D;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import java.util.*;
import static com.chambyrinth.WeaponState.Profile.*;
import static com.chambyrinth.SwitchCombo.Skill.*;
import static org.junit.jupiter.api.Assertions.*;

class SwitchComboTest {
    private static final Point2D ORIGIN=Point2D.ZERO;
    @BeforeAll static void start() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) {}
    }
    private WeaponState pair(WeaponState.Profile first, WeaponState.Profile second) {
        var guns = new WeaponState();
        if (first!=PISTOL) guns.unlock(first);
        if (second!=PISTOL && !guns.unlock(second)) assertTrue(guns.replaceWeapon(PISTOL,second));
        guns.select(first);
        guns.advance(.2);
        assertEquals(first,guns.equipped());
        assertEquals(second,guns.nextUnlockedWeapon());
        return guns;
    }
    private ShotSpec shoot(WeaponState guns) {
        var shot=guns.shoot(false,false,false,false,false);
        assertNotNull(shot);
        return shot;
    }
    private void charge(WeaponState guns, Object target) {
        var from = guns.equipped();
        for (int i=0; i<SwitchCombo.requiredHits(from); i++) {
            if (i>0) guns.advance(from.interval);
            shoot(guns).round().hit(from,target);
        }
    }
    private ShotField field(SolidBounds... walls) {
        return new ShotField(List.of(walls),new Random() {
            @Override public double nextDouble() {return .99;}
        });
    }
    private double[] target(ShotField field, Object key, double x, double y) {
        double[] damage={0};
        field.trackPrecise(key,()->new SolidBounds(x-4,y-6,8,12), amount->damage[0]+=amount);
        return damage;
    }
    private void launch(ShotField field, ShotSpec spec) {
        field.fire(spec,false,ORIGIN,ORIGIN,0,null,true);
        field.update(1,null);
    }
    @Test void eachGunNeedsItsOwnNumberOfSuccessfulShotsAcrossTargets() {
        var thresholds=Map.of(PISTOL,3,SHOTGUN,3,SMG,8,SNIPER,2);
        for (var from:WeaponState.WEAPONS) {
            var to=from==PISTOL?SMG:PISTOL;
            var guns=pair(from,to);
            int needed=thresholds.get(from);
            for(int i=1;i<=needed;i++) {
                if(i>1) guns.advance(from.interval);
                assertNull(guns.combos.preview(from,to));
                var victim=new Object();
                shoot(guns).round().hit(from,victim);
                assertEquals(i,guns.combos.hits());
                if(i==needed) assertSame(victim,guns.combos.preview(from,to).target());
            }
            guns.advance(.351);
            assertEquals(0,guns.combos.hits());
            guns.advance(from.interval);
            shoot(guns).round().hit(from,this);
            assertEquals(1,guns.combos.hits());
            assertNull(guns.switchTo(to));
            assertEquals(to,guns.equipped());
            assertEquals(0,guns.combos.hits());
        }
    }

    @Test void extraSmgHitsCannotRefreshTheWindowOrRetargetIt() {
        var guns=pair(SMG,SHOTGUN);
        charge(guns,this);
        for(int i=0;i<2;i++) {
            guns.advance(.14);
            shoot(guns).round().hit(SMG,new Object());
        }
        var move=guns.combos.preview(SMG,SHOTGUN);
        assertFalse(move.perfect());
        assertSame(this,move.target());
        guns.advance(.071);
        assertNull(guns.combos.preview(SMG,SHOTGUN));
        assertEquals(0,guns.combos.hits());
    }

    @Test void missCancelsEvenAFullStreakButCannotCancelAParry() {
        var guns=pair(SMG,SNIPER);
        charge(guns,this);
        guns.advance(.14);
        launch(field(),shoot(guns));
        assertEquals(0,guns.combos.hits());
        assertNull(guns.combos.preview(SMG,SNIPER));
        guns.advance(.14);
        var late=shoot(guns);
        guns.combos.parry(this);
        launch(field(),late);
        assertEquals(RIPOSTE,guns.switchTo(SNIPER).skill());
    }

    @Test void twoSecondsWithoutFiringBreaksTheStreakEvenWhenTheHitWasDelayed() {
        var guns=pair(PISTOL,SMG);
        var first=shoot(guns);
        guns.advance(.3);
        first.round().hit(PISTOL,this);
        guns.advance(1.699);
        assertEquals(1,guns.combos.hits());
        guns.advance(.001);
        assertEquals(0,guns.combos.hits());
        shoot(guns).round().hit(PISTOL,this);
        guns.advance(1.9);
        var second=shoot(guns);
        guns.advance(.2);
        second.round().hit(PISTOL,this);
        assertEquals(2,guns.combos.hits());
        guns.select(SMG);
        assertEquals(0,guns.combos.hits());
    }

    @Test void oneVolleyCountsOnceEvenWithMultiplePelletsBranchesOrPiercedTargets() {
        for(var mod:List.of(WeaponMod.SPLITTER,WeaponMod.SUPER_PIERCE,WeaponMod.SHORT_BURST)) {
            var from=mod==WeaponMod.SHORT_BURST?PISTOL:SHOTGUN;
            var guns=pair(from,SNIPER);
            assertTrue(guns.install(mod));
            var field=field();
            target(field,this,16,0);
            target(field,new Object(),32,0);
            launch(field,shoot(guns));
            assertEquals(1,guns.combos.hits());
            assertNull(guns.combos.preview(from,SNIPER));
            guns.advance(.5);
            launch(field(),shoot(guns));
            assertEquals(0,guns.combos.hits());
        }
    }

    @Test void everyDirectionHasTwoGradesAndRejectsLateOrInvalidSwitches() {
        assertEquals(16,SwitchCombo.Skill.values().length);
        for(var skill:SwitchCombo.Skill.values()) for(double delay:new double[]{0,.15,.151,.35,.351}) {
            var from=skill.from!=null?skill.from:skill.to==PISTOL?SHOTGUN:PISTOL;
            var guns=pair(from,skill.to);
            var target=new Object();
            if(skill.from==null) {
                var shot=shoot(guns);
                guns.combos.parry(target);
                shot.round().hit(from,new Object());
            } else charge(guns, target);
            guns.advance(delay);
            assertNull(guns.switchTo(from));
            assertNull(guns.switchTo(EMERGENCY));
            var move=guns.switchTo(skill.to);
            if(delay>.35) {assertNull(move);continue;}
            assertEquals(skill,move.skill());
            assertSame(target,move.target());
            assertEquals(delay<=.15,move.perfect());
            assertNull(guns.combos.preview(skill.to,from));
            if(move.automaticRounds()>0) {
                double before=guns.remainingEnergy();
                int rounds=0;
                while(guns.combos.takeAutomatic()!=null) {rounds++; guns.advance(.065);}
                assertEquals(move.automaticRounds(),rounds);
                assertEquals(before,guns.remainingEnergy());
            } else {
                if(!move.perfect()) { assertNull(guns.fire(false)); guns.advance(.09); }
                assertSame(move,shoot(guns).move());
                assertEquals(move.sustained(),guns.combos.active()!=null);
            }
        }
    }

    @Test void oppositeDirectionsHaveIndependentTwoSecondCooldownsAndLateImpactsDoNotReopen() {
        var guns=pair(PISTOL,SNIPER);
        var field=field();
        target(field,this,32,0);
        var old=shoot(guns);
        launch(field,old);
        guns.advance(.5);
        launch(field,shoot(guns));
        guns.advance(.5);
        launch(field,shoot(guns));
        assertEquals(MARK,guns.switchTo(SNIPER).skill());
        launch(field,shoot(guns));
        guns.advance(.8);
        launch(field,shoot(guns));
        assertEquals(EXECUTE,guns.switchTo(PISTOL).skill());
        guns.combos.cancelAutomatic();
        launch(field,old);
        assertEquals(0,guns.combos.hits());
        guns.advance(.199);
        charge(guns,this);
        assertNull(guns.combos.preview(PISTOL,SNIPER));
        guns.advance(.001);
        assertEquals(MARK,guns.switchTo(SNIPER).skill());
    }

    @Test void onlyParrySniperCanHitTheAttackerThroughWallsAndInterveningTargets() {
        for (boolean parry : List.of(false,true)) for(boolean perfect : List.of(false,true)) {
            var guns=pair(PISTOL,SNIPER);
            var field=field(new SolidBounds(12,-90,10,180));
            var attacker=new Object();
            var victim=target(field,attacker,100,45);
            var other=target(field,this,55,24);
            if(parry) guns.combos.parry(attacker);
            else charge(guns,attacker);
            if(!perfect) guns.advance(.2);
            guns.switchTo(SNIPER);
            guns.advance(.1);
            var shot=shoot(guns);
            assertEquals(240-(parry?0:3)-10,guns.energy());
            field.fire(shot,false,ORIGIN,ORIGIN,0,null);
            if (parry) assertEquals(perfect?19:13,victim[0]);
            field.update(1,null);
            assertEquals(0,other[0]);
            assertEquals(parry?(perfect?19:13):0,victim[0]);
            guns.advance(1);
            assertNull(shoot(guns).move());
        }
    }

    @Test void deadAttackerFallsBackToAimAndStoredShotExpiresAfterTwoSeconds() {
        var guns=pair(PISTOL,SNIPER);
        var field=field();
        var victim=target(field,this,180,0);
        var owner=new Object();
        target(field,owner,60,50);
        guns.combos.parry(owner);
        guns.switchTo(SNIPER);
        field.untrack(owner);
        field.fire(shoot(guns),false,ORIGIN,ORIGIN,0,null);
        field.update(1,null);
        assertEquals(19,victim[0]);
        guns.select(PISTOL);
        guns.advance(2);
        guns.combos.parry(owner);
        guns.switchTo(SNIPER);
        guns.advance(2);
        assertNull(shoot(guns).move());
    }

    @Test void shotgunShockwavesRespectWallsAndOnlyRingHitsBehind() {
        for(var skill:List.of(RING,WAVE,SHOCK)) for(boolean perfect:List.of(false,true)) {
            var field=field(new SolidBounds(32,-40,2,80));
            var front=target(field,new Object(),20,-10);
            var behind=target(field,new Object(),-20,-10);
            var blocked=target(field,new Object(),40,-10);
            field.fireAutomatic(new SwitchCombo.Move(skill,perfect,null,0),false,ORIGIN,ORIGIN,0,null);
            assertEquals(perfect?8:5,front[0]);
            assertEquals(skill==RING?front[0]:0,behind[0]);
            assertEquals(0,blocked[0]);
        }
    }

    @Test void smgStreakCountsMainHitsOnceResetsOnMissAndConvertsToDamageOrCrit() {
        for(var next:List.of(PISTOL,SNIPER)) {
            var guns=pair(SMG,next);
            guns.install(WeaponMod.SPLITTER);
            var field=field();
            target(field,this,20,0);
            for(int i=0;i<10;i++) {
                launch(i==1?field():field,shoot(guns));
                assertEquals(i==0?1:i-1,guns.combos.hits());
                if(i<9) guns.advance(.14);
            }
            var move=guns.switchTo(next);
            assertEquals(5,move.hits());
            var shot=shoot(guns);
            if(next==PISTOL) assertEquals(2.25,shot.mainDamageMultiplier());
            else assertEquals(.60,shot.move().critBonus());
        }
    }

    @Test void freeSmgWorksEvenAtZeroEnergyThenRevertsToEmergency() {
        var guns=pair(SNIPER,SMG);
        charge(guns,this);
        assertTrue(guns.spendEnergy(guns.energy()));
        assertEquals(FREE,guns.switchTo(SMG).skill());
        assertEquals(SMG,shoot(guns).profile());
        assertEquals(0,guns.remainingEnergy());
        guns.advance(1.2);
        assertEquals(EMERGENCY,shoot(guns).profile());
    }

    @Test void automaticBulletsTrackTheOriginalVictimAndExecutionRequiresLowHealth() {
        for(var skill:List.of(PURSUIT,COUNTER,EXECUTE)) {
            var field=field();
            var hit=target(field,this,60,35);
            var move=new SwitchCombo.Move(skill,true,this,0);
            if (skill==EXECUTE) assertFalse(field.fireAutomatic(move,false,ORIGIN,ORIGIN,0,null));
            field.healthFraction(this,()->.2);
            assertTrue(field.fireAutomatic(move,false,ORIGIN,ORIGIN,0,null));
            field.update(.25,null);
            assertEquals(skill==EXECUTE?6:skill.to.damage,hit[0]);
        }
    }

    @Test void rapidAndFuryUseDifferentRatesAndOnlyFuryAddsDamage() {
        for (boolean parry : List.of(false,true)) for (boolean perfect : List.of(false,true)) {
            var guns=pair(PISTOL,SMG);
            if (parry) guns.combos.parry(this);
            else charge(guns,this);
            if (!perfect) guns.advance(.25);
            guns.switchTo(SMG);
            guns.advance(.09);
            var shot=shoot(guns);
            double rate=parry?(perfect?1.4:1.2):(perfect?1.8:1.4);
            assertEquals(parry?(perfect?1.35:1.15):1,shot.mainDamageMultiplier());
            guns.advance(.14/rate-.001);
            assertNull(guns.fire(false));
            guns.advance(.001);
            assertEquals(SMG,shoot(guns).profile());
            guns.advance(1.2);
            assertNull(shoot(guns).move());
        }
    }

    @Test void shotgunConversionsTightenSpreadOrPenetrateWithoutWeaponMods() {
        var guns=pair(PISTOL,SHOTGUN);
        charge(guns,this);
        guns.switchTo(SHOTGUN);
        var focused=shoot(guns);
        assertEquals(3.75,focused.direction(4,0));
        assertEquals(1.5,focused.mainDamageMultiplier());
        guns=pair(SHOTGUN,SNIPER);
        charge(guns,this);
        guns.switchTo(SNIPER);
        var field=field();
        var a=target(field,this,40,0);
        var b=target(field,new Object(),80,0);
        var c=target(field,new Object(),120,0);
        launch(field,shoot(guns));
        for(var hit:List.of(a,b,c)) assertEquals(19,hit[0]);
    }

    @Test void smgToShotgunRequiresNoLowEnergyAndDoesNotGenerateAnotherWindow() {
        var guns=pair(SMG,SHOTGUN);
        var field=field();
        var hit=target(field,this,35,0);
        for (int i=0;i<8;i++) {
            if (i>0) guns.advance(.14);
            launch(field,shoot(guns));
        }
        assertTrue(hit[0]>0);
        assertEquals(SHOCK,guns.switchTo(SHOTGUN).skill());
        var automatic=guns.combos.takeAutomatic();
        field.fireAutomatic(automatic,false,ORIGIN,ORIGIN,0,null);
        assertEquals(236,guns.remainingEnergy());
        assertEquals(0,guns.combos.hits());
        assertNull(guns.combos.preview(SHOTGUN,SMG));
        assertEquals(32,hit[0]);
    }
}
