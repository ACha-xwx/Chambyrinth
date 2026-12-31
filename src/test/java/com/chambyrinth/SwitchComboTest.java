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
    private void trigger(WeaponState guns, Object target) {
        var from = guns.equipped();
        var skill = SwitchCombo.route(from,guns.nextUnlockedWeapon());
        if (skill == FOCUS) guns.combos.dashEnded();
        int shots = switch (skill) {
            case FINISHER -> 7;
            case STEADY -> 6;
            case SHOCK -> 8;
            default -> 1;
        };
        for (int i=0;i<shots;i++) {
            if (i>0) guns.advance(from.interval,true);
            var round = shoot(guns).round();
            if (skill==RING) round.nearbyOnLaunch(target);
            else round.hit(new SwitchCombo.Hit(target,skill==BURST?2:8,skill==RAPID?0:.4,
                    false,false,true,2,4));
        }
        if (skill==SHOCK) guns.advance(.02,true);
    }
    private boolean automatic(ShotField field, SwitchCombo.Move move) {
        var volley = field.automaticVolley(move,ShotSpec.plain(move.skill().to),false,new VolleyBudget.AutomaticEffects());
        return field.fireAutomatic(move,volley,ORIGIN,ORIGIN,0,null);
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
    @Test void pistolNeedsDashKillOrRangeAndBossCritSubstitutesForKill() {
        for (var to : List.of(SHOTGUN,SMG,SNIPER)) {
            var guns=pair(PISTOL,to);
            for (int i=0;i<4;i++) {
                shoot(guns).round().hit(new SwitchCombo.Hit(this,5.99,.3,false,true,false,1,1));
                guns.advance(.5);
                assertNull(guns.combos.preview(PISTOL,to));
            }
            if (to==SHOTGUN) {
                guns.combos.dashEnded();
                guns.advance(.501);
                shoot(guns).round().hit(new SwitchCombo.Hit(this,1,.3,false,false,false,1,1));
                assertNull(guns.combos.preview(PISTOL,to));
                guns.combos.dashEnded();
                guns.advance(.5);
            }
            shoot(guns).round().hit(new SwitchCombo.Hit(this,6,.3,true,true,false,1,1));
            assertNotNull(guns.combos.preview(PISTOL,to));
        }
        var guns=pair(PISTOL,SMG);
        var field=field();
        double[] hp={1};
        field.trackPrecise(this,()->new SolidBounds(20,-4,8,8),amount->{hp[0]=0;field.untrack(this);});
        field.healthFraction(this,()->hp[0]);
        launch(field,shoot(guns));
        assertEquals(RAPID,guns.switchTo(SMG).skill());
    }

    @Test void shotgunUsesDistanceDistinctEnemiesAndOriginalPelletsPerVolley() {
        for (int x : new int[]{22,50}) {
            var guns=pair(SHOTGUN,PISTOL);
            var field=field();
            target(field,this,x,0);
            launch(field,shoot(guns));
            assertEquals(x==22,guns.switchTo(PISTOL)!=null);
        }
        var guns=pair(SHOTGUN,SMG);
        var field=field();
        target(field,this,60,8);
        target(field,new Object(),60,-8);
        launch(field,shoot(guns));
        assertEquals(PURSUIT,guns.switchTo(SMG).skill());

        for (boolean boss : List.of(false,true)) {
            guns=pair(SHOTGUN,SMG);
            field=field();
            field.trackPrecise(this,()->new SolidBounds(25,-20,10,40),damage->{});
            if (boss) field.trackBossHealth(this,()->.9);
            launch(field,shoot(guns));
            assertEquals(boss,guns.switchTo(SMG)!=null);
        }
        guns=pair(SHOTGUN,SNIPER);
        assertTrue(guns.install(WeaponMod.SPLITTER));
        field=field();
        target(field,this,84,0);
        for(int i=0;i<3;i++) {
            launch(field,shoot(guns));
            assertNull(guns.combos.preview(SHOTGUN,SNIPER));
            guns.advance(.5);
        }
        field=field();
        field.trackPrecise(this,()->new SolidBounds(24,-20,10,40),damage->{});
        launch(field,shoot(guns));
        assertEquals(PIERCE,guns.switchTo(SNIPER).skill());
    }

    @Test void sniperEscapeChecksAtLaunchEvenWhenMissingWhileExecutionUsesSurvivingHealth() {
        for (int x : new int[]{64,65}) {
            var guns=pair(SNIPER,SHOTGUN);
            var field=field();
            var enemy=target(field,this,-x,-10);
            launch(field,shoot(guns));
            assertEquals(0,enemy[0]);
            assertEquals(x==64,guns.switchTo(SHOTGUN)!=null);
        }
        for (double hp : new double[]{0,.4,.401}) {
            var guns=pair(SNIPER,PISTOL);
            var field=field();
            target(field,this,90,0);
            field.healthFraction(this,()->hp);
            launch(field,shoot(guns));
            assertEquals(hp==.4,guns.switchTo(PISTOL)!=null);
        }
        for (boolean scoped : List.of(true,false)) for (int x : new int[]{126,128}) {
            var guns=pair(SNIPER,SMG);
            var field=field();
            var hit = target(field,this,x,-10);
            var origin = new Point2D(0,-10);
            field.fire(shoot(guns),false,ORIGIN,origin,scoped?0:-Math.toRadians(22.05),null,scoped);
            field.update(.4,null);
            assertTrue(hit[0]>0);
            assertEquals(scoped && x==128,guns.switchTo(SMG)!=null);
        }
    }

    @Test void perfectParryUsesTheSameSwitchTimingAsNormalParry() {
        for (var to:WeaponState.WEAPONS) {
            var from=to==PISTOL?SHOTGUN:PISTOL;
            var guns=pair(from,to);
            trigger(guns,this);
            guns.combos.parry(to,this,true);
            guns.advance(.8);
            var move=guns.switchTo(to);
            assertNull(move.skill().from);
            assertFalse(move.perfect());
        }
    }

    @Test void latestQualifyingHitRefreshesBothGradeAndTarget() {
        var guns=pair(SHOTGUN,PISTOL);
        trigger(guns,this);
        guns.advance(.7);
        assertFalse(guns.combos.preview(SHOTGUN,PISTOL).perfect());
        var latest=new Object();
        trigger(guns,latest);
        guns.advance(.5);
        var move=guns.switchTo(PISTOL);
        assertSame(latest,move.target());
        assertTrue(move.perfect());
        assertEquals(3,move.automaticRounds());
    }

    @Test void lastEligibleEventWinsEvenWhenAShotLandsAfterParry() {
        var guns=pair(PISTOL,SNIPER);
        var shot=shoot(guns);
        guns.combos.parry(SNIPER,new Object(),true);
        guns.advance(.7);
        guns.combos.parry(SNIPER,this,false);
        guns.advance(.4);
        var counter=guns.combos.preview(PISTOL,SNIPER);
        assertEquals(RIPOSTE,counter.skill());
        assertTrue(counter.perfect());
        assertSame(this,counter.target());
        guns.advance(.2);
        var victim=new Object();
        shot.round().hit(new SwitchCombo.Hit(victim,7,1,false,false,false,1,1));
        var move=guns.switchTo(SNIPER);
        assertEquals(MARK,move.skill());
        assertTrue(move.perfect());
        assertSame(victim,move.target());
    }

    @Test void ineligibleHitsDoNotRefreshOrRetargetAndMissDoesNotCancelParry() {
        var guns=pair(SMG,SHOTGUN);
        trigger(guns,this);
        guns.advance(.68,true);
        shoot(guns).round().hit(new SwitchCombo.Hit(new Object(),3,1,false,false,false,1,1));
        assertNull(guns.combos.preview(SMG,SHOTGUN).target());
        assertFalse(guns.combos.preview(SMG,SHOTGUN).perfect());
        guns.advance(.321);
        assertNull(guns.combos.preview(SMG,SHOTGUN));
        guns.combos.parry(SHOTGUN,this,false);
        launch(field(),shoot(guns));
        assertEquals(WAVE,guns.switchTo(SHOTGUN).skill());
    }

    @Test void everyDirectionHasTwoGradesAndRejectsLateOrInvalidSwitches() {
        assertEquals(16,SwitchCombo.Skill.values().length);
        for(var skill:SwitchCombo.Skill.values()) for(double delay:new double[]{0,.5,.501,.8,1,1.001}) {
            var from=skill.from!=null?skill.from:skill.to==PISTOL?SHOTGUN:PISTOL;
            var guns=pair(from,skill.to);
            var target=new Object();
            if(skill.from==null) {
                var shot=shoot(guns);
                guns.combos.parry(skill.to,target,false);
                // A nonlethal mid-range hit cannot replace the parry with a gun skill.
                shot.round().hit(new SwitchCombo.Hit(new Object(),4,1,false,false,false,1,1));
            } else trigger(guns, target);
            guns.advance(delay);
            assertNull(guns.switchTo(from));
            assertNull(guns.switchTo(EMERGENCY));
            var move=guns.switchTo(skill.to);
            if(delay>1) {assertNull(move);continue;}
            assertEquals(skill,move.skill());
            assertSame(skill==SHOCK ? null : target,move.target());
            assertEquals(delay<=.5,move.perfect());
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

    @Test void coolingSkillCannotDisplaceAnAvailableParryAndMissedWindowsAreFree() {
        var guns=pair(PISTOL,SNIPER);
        trigger(guns,this);
        guns.advance(1.001);
        trigger(guns,this);
        assertEquals(MARK,guns.switchTo(SNIPER).skill());
        guns.select(PISTOL);
        guns.advance(1.999);
        guns.combos.parry(SNIPER,this,false);
        trigger(guns,new Object());
        assertEquals(RIPOSTE,guns.combos.preview(PISTOL,SNIPER).skill());
        guns.advance(.001);
        assertEquals(RIPOSTE,guns.combos.preview(PISTOL,SNIPER).skill());
        guns.advance(PISTOL.interval);
        trigger(guns,this);
        assertEquals(MARK,guns.switchTo(SNIPER).skill());
    }

    @Test void reverseManualShotCanChainButCooldownAndLateImpactsCannotReopen() {
        var guns=pair(PISTOL,SNIPER);
        var field=field();
        target(field,this,110,0);
        field.healthFraction(this,()->.35);
        var old=shoot(guns);
        launch(field,old);
        assertEquals(MARK,guns.switchTo(SNIPER).skill());
        launch(field,shoot(guns));
        assertEquals(EXECUTE,guns.switchTo(PISTOL).skill());
        guns.combos.cancelAutomatic();
        guns.advance(.2);
        launch(field,shoot(guns));
        assertNull(guns.combos.preview(PISTOL,SNIPER));
        guns.advance(1.8);
        launch(field,old);
        assertNull(guns.combos.preview(PISTOL,SNIPER));
        launch(field,shoot(guns));
        assertEquals(MARK,guns.switchTo(SNIPER).skill());
    }

    @Test void onlyParrySniperCanHitTheAttackerThroughWallsAndInterveningTargets() {
        for (boolean parry : List.of(false,true)) for(boolean perfect : List.of(false,true)) {
            var guns=pair(PISTOL,SNIPER);
            var field=field(new SolidBounds(12,-90,10,180));
            var attacker=new Object();
            var victim=target(field,attacker,100,45);
            var other=target(field,this,55,24);
            if(parry) guns.combos.parry(SNIPER,attacker,false);
            else trigger(guns,attacker);
            if(!perfect) guns.advance(.8);
            guns.switchTo(SNIPER);
            guns.advance(.1);
            var shot=shoot(guns);
            assertEquals(240-(parry?0:1)-10,guns.energy());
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
        guns.combos.parry(SNIPER,owner,false);
        guns.switchTo(SNIPER);
        field.untrack(owner);
        field.fire(shoot(guns),false,ORIGIN,ORIGIN,0,null);
        field.update(1,null);
        assertEquals(19,victim[0]);
        guns.select(PISTOL);
        guns.advance(2);
        guns.combos.parry(SNIPER,owner,false);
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
            automatic(field,new SwitchCombo.Move(skill,perfect,null,false));
            assertEquals(perfect?8:5,front[0]);
            assertEquals(skill==RING?front[0]:0,behind[0]);
            assertEquals(0,blocked[0]);
        }
    }

    @Test void sustainedSmgRequiresHeldTriggerAndSteadyNeedsOneTarget() {
        for(var next:List.of(PISTOL,SNIPER)) {
            var guns=pair(SMG,next);
            guns.install(WeaponMod.SPLITTER);
            var field=field();
            target(field,this,20,0);
            for(int i=0;i<8;i++) {
                launch(field,shoot(guns));
                guns.advance(.14,false);
                assertNull(guns.combos.preview(SMG,next));
            }
            int count=next==PISTOL?7:6;
            for(int i=0;i<count;i++) {
                if(i>0) guns.advance(.14,true);
                assertNull(guns.combos.preview(SMG,next));
                launch(field,shoot(guns));
            }
            guns.switchTo(next);
            var shot=shoot(guns);
            if(next==PISTOL) assertEquals(2.25,shot.mainDamageMultiplier());
            else assertEquals(.60,shot.move().critBonus());
        }
        var guns=pair(SMG,SNIPER);
        for(int i=0;i<10;i++) {
            shoot(guns).round().hit(new SwitchCombo.Hit(new Object(),1,1,false,false,false,1,1));
            guns.advance(.14,true);
        }
        assertNull(guns.switchTo(SNIPER));
    }

    @Test void freeSmgWorksEvenAtZeroEnergyThenRevertsToEmergency() {
        var guns=pair(SNIPER,SMG);
        trigger(guns,this);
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
            var move=new SwitchCombo.Move(skill,true,this,false);
            if (skill==EXECUTE) assertFalse(automatic(field,move));
            field.healthFraction(this,()->.2);
            assertTrue(automatic(field,move));
            field.update(.25,null);
            assertEquals(skill==EXECUTE?6:skill.to.damage,hit[0]);
        }
    }

    @Test void rapidAndFuryUseDifferentRatesAndOnlyFuryAddsDamage() {
        for (boolean parry : List.of(false,true)) for (boolean perfect : List.of(false,true)) {
            var guns=pair(PISTOL,SMG);
            if (parry) guns.combos.parry(SMG,this,false);
            else trigger(guns,this);
            if (!perfect) guns.advance(.8);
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
        trigger(guns,this);
        guns.switchTo(SHOTGUN);
        var focused=shoot(guns);
        assertEquals(3.75,focused.direction(4,0));
        assertEquals(1.5,focused.mainDamageMultiplier());
        guns=pair(SHOTGUN,SNIPER);
        trigger(guns,this);
        guns.switchTo(SNIPER);
        var field=field();
        var a=target(field,this,40,0);
        var b=target(field,new Object(),80,0);
        var c=target(field,new Object(),120,0);
        launch(field,shoot(guns));
        for(var hit:List.of(a,b,c)) assertEquals(19,hit[0]);
    }

    @Test void oneSecondOfUninterruptedSprayOpensShockEvenOnMisses() {
        var guns=pair(SMG,SHOTGUN);
        for (int attempt=0;attempt<2;attempt++) {
            for (int i=0;i<8;i++) {
                if (i>0) guns.advance(.14,true);
                launch(field(),shoot(guns));
            }
            assertNull(guns.combos.preview(SMG,SHOTGUN));
            guns.advance(.02,attempt==1);
            if (attempt==0) {
                assertNull(guns.combos.preview(SMG,SHOTGUN));
                guns.advance(.12);
            }
        }
        assertEquals(SHOCK,guns.switchTo(SHOTGUN).skill());
    }

    @Test void lowEnergyDependsOnPostShotBalanceAndAddsRangeAndAngle() {
        for (boolean low:List.of(true,false)) for (boolean perfect:List.of(true,false)) {
            var guns=pair(SMG,SHOTGUN);
            assertTrue(guns.spendEnergy(low?180:179));
            var field=field();
            target(field,this,35,0);
            launch(field,shoot(guns));
            if (!low) {
                assertNull(guns.combos.preview(SMG,SHOTGUN));
                guns.refill();
                guns.advance(.2);
                trigger(guns,this);
            }
            if(!perfect) guns.advance(.8);
            var move=guns.switchTo(SHOTGUN);
            assertEquals(low,move.lowEnergy());
            assertEquals(low?(perfect?160:112):(perfect?120:84),move.angle());
            var distant=target(field,new Object(),perfect?104:80,-10);
            double before=guns.remainingEnergy();
            automatic(field,guns.combos.takeAutomatic());
            assertEquals(low?(perfect?8:5):0,distant[0]);
            assertEquals(before,guns.remainingEnergy());
            assertNull(guns.combos.preview(SHOTGUN,SMG));
        }
    }

    @Test void uninterruptedSprayRefreshesAtEachWholeSecondAndStopsOnRelease() {
        var guns=pair(SMG,SHOTGUN);
        shoot(guns);
        guns.advance(1.8,true);
        assertFalse(guns.combos.preview(SMG,SHOTGUN).perfect());
        guns.advance(.2,true);
        assertTrue(guns.combos.preview(SMG,SHOTGUN).perfect());
        guns.advance(2.6,true);
        assertFalse(guns.combos.preview(SMG,SHOTGUN).perfect());
        guns.advance(.4,true);
        assertTrue(guns.combos.preview(SMG,SHOTGUN).perfect());
        guns.advance(1.001,false);
        assertNull(guns.combos.preview(SMG,SHOTGUN));
    }

    @Test void sprayTickDoesNotCutShortOrExtendLowEnergyBonus() {
        var guns=pair(SMG,SHOTGUN);
        guns.spendEnergy(180);
        var shot=shoot(guns);
        guns.advance(.7,true);
        shot.round().hit(new SwitchCombo.Hit(this,2,1,false,false,false,1,1));
        guns.advance(.3,true);
        assertTrue(guns.combos.preview(SMG,SHOTGUN).lowEnergy());
        guns.advance(.701,true);
        var move=guns.switchTo(SHOTGUN);
        assertFalse(move.lowEnergy());
        assertFalse(move.perfect());
    }

    @Test void lowEnergyHitWidensAnOpenShockAndRefreshesItsGrade() {
        var guns=pair(SMG,SHOTGUN);
        trigger(guns,this);
        guns.advance(.70,true);
        assertFalse(guns.combos.preview(SMG,SHOTGUN).perfect());
        assertTrue(guns.spendEnergy(guns.energy()-60));
        var field=field();
        target(field,this,35,0);
        launch(field,shoot(guns));
        var move=guns.switchTo(SHOTGUN);
        assertTrue(move.lowEnergy());
        assertTrue(move.perfect());
        assertEquals(160,move.angle());
        assertEquals(7,move.radiusTiles());
    }

    @Test void automaticRoundsUseIncomingGunAndOnlyOneCoilDischarge() {
        var guns=pair(SHOTGUN,PISTOL);
        trigger(guns,this);
        var move=guns.switchTo(PISTOL);
        assertTrue(guns.install(WeaponMod.POWER));
        assertTrue(guns.install(WeaponMod.SUPER_PIERCE));
        assertTrue(guns.install(WeaponMod.COIL));
        var field=field();
        var front=target(field,this,28,0);
        var behind=target(field,new Object(),100,0);
        var side=target(field,new Object(),28,28);
        double before=guns.remainingEnergy();
        var effects = new VolleyBudget.AutomaticEffects();
        for(int i=0;i<3;i++) {
            var volley=field.automaticVolley(move,guns.automaticShot(false,true,false,false),false,effects);
            assertTrue(field.fireAutomatic(guns.combos.takeAutomatic(),volley,ORIGIN,ORIGIN,0,null));
            guns.advance(.065);
        }
        field.update(.5,null);
        assertEquals(3*4*1.1,front[0],1e-8);
        assertEquals(front[0],behind[0],1e-8);
        assertEquals(4*1.1*.25,side[0],1e-8);
        assertEquals(before,guns.remainingEnergy());
        assertNull(guns.combos.preview(PISTOL,SHOTGUN));
    }

    @Test void freeBurstCountsEachShotForBeesAndAlternatorButNeverPaidShotBonuses() {
        var guns=pair(SHOTGUN,PISTOL);
        trigger(guns,this);
        guns.switchTo(PISTOL);
        assertTrue(guns.install(WeaponMod.HOMING_BEE));
        assertTrue(guns.install(WeaponMod.ALTERNATOR));
        assertTrue(guns.install(WeaponMod.THIRD));
        for(int i=1;i<=3;i++) {
            assertNotNull(guns.combos.takeAutomatic());
            var shot=guns.automaticShot(false,false,false,false);
            guns.automaticFired(shot,false);
            assertEquals(i==3,shot.launchesHomingBee());
            assertEquals(i==2,shot.power()==.2);
            assertFalse(shot.thirdCharge());
            guns.advance(.065);
        }
        assertFalse(shoot(guns).thirdCharge());
    }

    @Test void delayedHitsShareOneExplosionEvenAfterTheAutomaticBurstEnds() {
        var guns=pair(SHOTGUN,PISTOL);
        trigger(guns,this);
        var move=guns.switchTo(PISTOL);
        assertTrue(guns.install(WeaponMod.FIRE_BURST));
        var field=field();
        var first=target(field,this,90,0);
        var side=target(field,new Object(),90,22);
        var effects=new VolleyBudget.AutomaticEffects();
        for (int i=0;i<3;i++) {
            var volley=field.automaticVolley(move,guns.automaticShot(false,false,false,false),false,effects);
            field.fireAutomatic(guns.combos.takeAutomatic(),volley,ORIGIN,ORIGIN,0,null);
            guns.advance(.065);
        }
        assertNull(guns.combos.active());
        field.update(.5,null);
        assertEquals(12.8,first[0],1e-8);
        assertEquals(.8,side[0],1e-8);
    }

    @Test void shockwaveUsesDamageRangeAndOneImpactWithoutDividingAreaDamage() {
        var guns=pair(SMG,SHOTGUN);
        trigger(guns,this);
        var move=guns.switchTo(SHOTGUN);
        assertTrue(guns.install(WeaponMod.POWER));
        assertTrue(guns.install(WeaponMod.FOCUS));
        assertTrue(guns.install(WeaponMod.COIL));
        var field=field();
        var first=target(field,this,119,-10);
        var second=target(field,new Object(),130,-10);
        var third=target(field,new Object(),125,5);
        var volley=field.automaticVolley(move,guns.automaticShot(false,true,false,false),false,new VolleyBudget.AutomaticEffects());
        field.fireAutomatic(move,volley,ORIGIN,ORIGIN,0,null);
        assertEquals(8*1.1,first[0],1e-8);
        assertEquals(8*1.1+5*1.1*(.25+.25),second[0],1e-8);
        assertEquals(8*1.1,third[0],1e-8);
    }

    @Test void invalidTimeStepsAndNullInputsAreIgnoredSafely() {
        var combo = new SwitchCombo();
        combo.activate(null);
        combo.parry(SHOTGUN,this,true);
        combo.advance(Double.NaN);
        combo.advance(-1.0);
        combo.advance(Double.POSITIVE_INFINITY);
        var preview = combo.preview(PISTOL, SHOTGUN);
        assertNotNull(preview);
        assertTrue(preview.perfect());
        combo.advance(SwitchCombo.WINDOW + 0.05);
        assertNull(combo.preview(PISTOL, SHOTGUN));
    }
}
