package com.chambyrinth;

import javafx.application.Platform;
import javafx.geometry.Point2D;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import java.util.*;
import static com.chambyrinth.WeaponMod.*;
import static com.chambyrinth.WeaponState.Profile.*;
import static org.junit.jupiter.api.Assertions.*;

class CombatModsTest {
    static final Point2D FEET=new Point2D(0,10), RIGHT=new Point2D(1,0), ZERO=Point2D.ZERO;
    static final double EPS=1e-7;
    @BeforeAll static void init() {
        try { Platform.startup(()->{}); } catch (IllegalStateException alreadyStarted) {}
    }

    static class Room {
        final ShotField f;
        final WeaponState w=new WeaponState();
        final EnumSet<ModLink> seen=EnumSet.noneOf(ModLink.class);
        Room(SolidBounds... walls) {
            f=new ShotField(List.of(walls),new Random() { public double nextDouble() { return .99; } });
            f.mods.weapons=w;
            f.mods.discovered=seen::add;
            f.playerPose(FEET,new Point2D(70,0),PISTOL);
        }
        void equip(WeaponMod... mods) {
            for (var part:mods) assertTrue(w.install(part),part.name());
            assertTrue(seen.isEmpty());
        }
        double[] target(double x,double y) {
            double[] d={0};
            f.trackPrecise(d,()->new SolidBounds(x-4,y-5,8,10),n -> d[0]+=n);
            return d;
        }
        void step(int frames) {
            for (int i=0;i<frames;i++) {
                f.update(.01,null);
                w.advance(.01,true);
            }
        }
        ShotSpec fire() {
            var spec=w.shoot(false,true,true,false,false);
            assertNotNull(spec);
            f.fire(spec,false,FEET,ZERO,0,null,true);
            return spec;
        }
        void prime(int rounds) {
            for (int i=0;i<rounds;i++) {
                assertNotNull(w.shoot(false,true,true,false,false));
                w.advance(.5,true);
            }
        }
    }
    @Test void exactlyTenPairsMayCrossGunsAndTriplesReplaceTheirPair() {
        int pairs=0;
        for (var link:ModLink.values()) {
            var w=new WeaponState();
            w.unlock(SMG);
            for (var part:link.parts) assertTrue(w.install(part));
            var links=ModLink.active(w,PISTOL);
            assertTrue(links.contains(link));
            if (link==ModLink.QUEEN) assertFalse(links.contains(ModLink.FLAME));
            if (link==ModLink.MATRIX) assertFalse(links.contains(ModLink.KALEIDOSCOPE));
            var part=link.parts.getLast();
            w.uninstall(part.slot);
            assertFalse(link.matches(w,PISTOL));
            assertTrue(w.install(SMG,part));
            boolean pair=link.parts.size()==2;
            if (pair) pairs++;
            assertEquals(pair,link.matches(w,PISTOL));
            assertEquals(pair,link.matches(w,SMG));
        }
        assertEquals(10,pairs);
        assertEquals(16,ModLink.values().length);
    }
    @Test void discoveriesRoundTripAndOldSavesStartEmpty() {
        var profile=new PlayerProfile();
        var old=SaveCodec.encode(profile.save()).replace("\"modLinks\":[],","");
        assertFalse(old.contains("modLinks"));
        assertTrue(SaveCodec.decode(old,PlayerProfile.State.class).modLinks().isEmpty());
        profile.modLinks.add(ModLink.GHOST);
        var restored=new PlayerProfile(SaveCodec.decode(SaveCodec.encode(profile.save()),PlayerProfile.State.class));
        assertEquals(profile.modLinks,restored.modLinks);
    }
    @Test void mirrorOnlyReflectsOnceAndCannotChargeParryRewards() {
        var r=new Room();
        r.equip(SHIELD_RESONANCE,PARASITE);
        r.w.shieldFull(true);
        var target=r.target(60,0);
        var b=new SeedBolt(new Point2D(28,0),RIGHT.multiply(-1),0,1);
        r.f.mods.intercept(b,ZERO,new Point2D(-10,0),2,2,null);
        assertTrue(b.reflected);
        assertEquals(1,r.w.mirrors());
        assertTrue(r.seen.isEmpty());
        r.f.mods.reflectedHit(b.nest,target,null);
        assertTrue(r.seen.contains(ModLink.NEST));
        r.w.shieldFull(true);
        r.w.advance(4.99);
        assertEquals(1,r.w.mirrors());
        r.w.advance(.02);
        assertEquals(2,r.w.mirrors());
        r.w.breakMirror();
        r.w.storeParry(true);
        assertEquals(2,r.w.mirrors());
    }
    @Test void wingChargeAndHiveShieldAreOneUse() {
        var r=new Room();
        r.equip(LIGHT);
        r.prime(1);
        r.w.dashMods();
        assertTrue(r.fire().extras().wings());
        r.step(50);
        assertFalse(r.fire().extras().wings());
        r.w.install(HIVE_CELL);
        r.w.shieldFull(true);
        assertTrue(r.w.shieldBroken());
        assertFalse(r.w.shieldBroken());
        r.w.shieldFull(true);
        assertTrue(r.w.shieldBroken());
    }
    @Test void grazeRefreshesButDoesNotCountTheSameEnemyShotTwice() {
        var r=new Room();
        r.equip(MOBILE);
        r.fire();
        var b=new SeedBolt(new Point2D(-4,15),RIGHT,0,1);
        r.f.mods.intercept(b,ZERO,RIGHT.multiply(8),2,2,null);
        assertTrue(b.grazed);
        r.step(46);
        r.fire();
        r.step(38);
        assertNotNull(r.w.fire(false));
        r.step(70);
        r.f.mods.intercept(b,ZERO,RIGHT.multiply(8),2,2,null);
        r.fire();
        r.step(38);
        assertNull(r.w.fire(false));
    }
    @Test void heatAndNeedlesUsePaidTriggerCadenceNotPellets() {
        var r=new Room();
        r.equip(AIR_FUEL,SWARM_VOLLEY);
        r.target(36,0);
        r.prime(2);
        assertTrue(r.fire().extras().hot());
        r.step(12);
        assertTrue(r.seen.contains(ModLink.FLAME));
        r.step(250);
        assertFalse(r.fire().extras().hot());
        var core=new Room();
        core.equip(FULL_CHARGE,COLLAPSE_CORE);
        core.target(40,0);
        var side=core.target(35,24);
        core.prime(2);
        assertTrue(core.fire().extras().needles());
        core.step(40);
        assertTrue(core.seen.contains(ModLink.FLOWER));
        assertEquals(0,side[0]);
        core.step(90);
        assertEquals(4*(.50+.15),side[0],EPS);
        core.w.spendEnergy(60);
        core.prime(2);
        assertFalse(core.fire().extras().needles());
    }
    @Test void pulseDeflectsAndCoreAbsorbsSixThenReleases() {
        var r=new Room();
        r.equip(ELECTROMAGNETIC);
        r.prime(2);
        r.fire();
        var b=new SeedBolt(new Point2D(38,1),RIGHT.multiply(-1),0,1);
        assertFalse(r.f.mods.intercept(b,ZERO,RIGHT.multiply(-3),2,2,null));
        assertNotEquals(Math.PI,b.angle);
        assertFalse(b.reflected);
        var core=new Room();
        core.equip(MAGNET_STORM,COLLAPSE_CORE,ELECTROMAGNETIC);
        var d=core.target(48,0);
        core.fire();
        core.step(20);
        for (int i=0;i<7;i++) {
            var bolt=new SeedBolt(new Point2D(60,1),RIGHT.multiply(-1),0,1);
            assertEquals(i<6,core.f.mods.intercept(bolt,ZERO,RIGHT.multiply(-3),2,2,null));
        }
        assertTrue(core.seen.contains(ModLink.HOLE));
        core.step(110);
        assertEquals(1+4*(.9+.5+6*.25),d[0],EPS);
    }
    @Test void crossGunChargedBounceAndSuperPierceTrigger() {
        var r=new Room(new SolidBounds(44,-16,6,32));
        r.w.unlock(SMG);
        r.equip(THIRD);
        r.w.install(SMG,RICOCHET);
        r.prime(2);
        r.fire();
        r.step(12);
        assertTrue(r.seen.contains(ModLink.MIRROR));
        var hall=new Room();
        hall.w.unlock(SMG);
        hall.equip(SUPER_PIERCE);
        hall.w.install(SMG,HEAT_LOCK);
        hall.target(36,0);
        hall.target(80,0);
        hall.fire();
        hall.step(30);
        assertTrue(hall.seen.contains(ModLink.HALL));
    }
    @Test void thirdShotHasDelayedSplashAndHeavyIsOncePerTrigger() {
        var r=new Room();
        r.equip(THIRD,HEAVY);
        var d=r.target(25,0);
        var side=r.target(25,15);
        r.prime(2);
        r.fire();
        r.step(10);
        assertEquals(5.6,d[0],EPS);
        assertEquals(.6,side[0],EPS);
        r.step(15);
        assertEquals(7,d[0],EPS);
        assertEquals(2,side[0],EPS);
    }
    @Test void prismBeamChecksShieldOnceWithTheOriginalVolley() {
        for (boolean blocked : new boolean[]{true, false}) {
            var room = new Room();
            var volley = new VolleyBudget(ShotSpec.plain(PISTOL), 4);
            var checked = new ArrayList<VolleyBudget>();
            var hits = new ArrayList<VolleyBudget>();
            room.f.trackVolleyHit(new Object(), () -> new SolidBounds(40, -5, 8, 10), () -> true,
                    (dir, shot) -> { checked.add(shot); return blocked; }, () -> {},
                    (amount, dir, critical, shot) -> { hits.add(shot); return amount; });
            room.f.modBeam(volley, ZERO, RIGHT, 0, .5, ModLink.KALEIDOSCOPE, null);
            assertEquals(List.of(volley), checked);
            assertEquals(blocked ? List.of() : List.of(volley), hits);
        }
    }

    @Test void timedPrismsReleaseOnFirstSuccessfulSwitchAttack() {
        for (var expected:List.of(ModLink.MATRIX,ModLink.KALEIDOSCOPE)) {
            var r=new Room();
            r.w.unlock(SNIPER);
            r.equip(expected.parts.toArray(WeaponMod[]::new));
            r.prime(5);
            var target=r.target(118,0);
            var spec=r.w.shoot(false,true,true,false,false);
            assertEquals(3,r.w.prisms());
            spec.round().hit(new SwitchCombo.Hit(target,8,.5,false,false,false,1,1));
            assertNotNull(r.w.switchTo(SNIPER));
            assertTrue(r.seen.isEmpty());
            assertEquals(3,r.fire().extras().prisms());
            r.step(90);
            assertEquals(Set.of(expected),r.seen);
            assertEquals(0,r.fire().extras().prisms());
        }
    }
    @Test void secondaryEffectsNeedRealContacts() {
        var r=new Room();
        r.equip(POWER,PARASITE);
        r.target(40,0);
        var rear=r.target(60,0);
        r.fire();
        r.step(25);
        assertEquals(1.1,rear[0],EPS);
        assertTrue(r.seen.contains(ModLink.EGGS));
        var twin=new Room();
        twin.equip(MAGNET_NOZZLE,INTERLOCK);
        twin.fire();
        assertTrue(twin.seen.isEmpty());
        twin.step(22);
        assertTrue(twin.seen.contains(ModLink.TWIN));
        var judge=new Room(new SolidBounds(91,-50,4,100));
        judge.equip(DOUBLE_BOUNCE,ARC_BURST,INTERLOCK);
        judge.target(46,12);
        judge.target(46,28);
        judge.fire();
        assertTrue(judge.seen.contains(ModLink.JUDGE));
    }
    @Test void hiveLinksNeedARealHatchBombOrEcho() {
        var r=new Room();
        r.equip(AIR_FUEL,PARASITE,SWARM_VOLLEY);
        Object boss=r.target(48,0);
        r.f.trackBossHealth(boss,()->.8);
        for (int i=0;i<3;i++) { r.fire(); r.step(50); }
        assertEquals(Set.of(ModLink.QUEEN),r.seen);
        var bomb=new Room();
        bomb.equip(HIGH_FREQUENCY,DELAYED_IGNITION);
        bomb.target(42,0);
        bomb.target(66,0);
        bomb.prime(2);
        bomb.fire();
        bomb.step(40);
        assertTrue(bomb.seen.contains(ModLink.CARRIER));
        var ghost=new Room();
        ghost.equip(HOMING_BEE,DELAYED_IGNITION,AFTERIMAGE);
        ghost.target(40,0);
        ghost.prime(2);
        ghost.f.dashAction(AFTERIMAGE,PISTOL,false,FEET,RIGHT,null);
        ghost.fire();
        ghost.step(35);
        assertTrue(ghost.seen.contains(ModLink.GHOST));
    }
    @Test void returnFlameCanElectrifyTheOriginalTrail() {
        var r=new Room();
        r.equip(ION_TRAIL,FOCUS_HEAT,HEAT_LOCK);
        var d=r.target(52,0);
        r.fire();
        r.step(30);
        double before=d[0];
        assertTrue(r.seen.isEmpty());
        r.step(45);
        assertTrue(r.seen.contains(ModLink.CIRCUIT));
        assertTrue(d[0]>=before+5*.55);
    }
    @Test void pulseDischargesOnlyExistingLinksInReach() {
        var r=new Room();
        r.equip(ELECTROMAGNETIC,POLARITY);
        var boss=r.target(30,0);
        r.f.trackBossHealth(boss,()->.8);
        r.fire();
        r.step(50);
        r.fire();
        r.step(50);
        assertTrue(r.seen.isEmpty());
        r.fire();
        assertTrue(r.seen.contains(ModLink.STORM));
    }
    @Test void huntersWaitForCooldownAndAnchorSteersSubsequentShots() {
        var r=new Room();
        r.equip(PREDATORY);
        var d=r.target(40,0);
        r.f.healthFraction(d,()->.3);
        r.fire();
        r.step(50);
        assertEquals(7,d[0],EPS);
        r.fire();
        r.step(50);
        assertEquals(12,d[0],EPS);
        var anchor=new Room();
        anchor.equip(RESONANCE);
        var point=anchor.target(42,0);
        anchor.fire();
        anchor.step(50);
        anchor.f.fire(ShotSpec.plain(PISTOL),false,new Point2D(0,20),new Point2D(0,12),0,null);
        anchor.step(25);
        assertEquals(10,point[0],EPS);
    }
    @Test void magneticCompanionContinuesPastTheMainTargetAndWallsBlockItsPath() {
        for (boolean blocked:List.of(false,true)) {
            var r=blocked ? new Room(new SolidBounds(55,-12,5,24)):new Room();
            r.equip(MAGNET_NOZZLE);
            var front=r.target(35,0);
            var rear=r.target(84,0);
            r.fire();
            r.step(35);
            assertEquals(5,front[0],EPS);
            assertEquals(blocked?0:1,rear[0],EPS);
        }
    }
    @Test void isolatedTargetCanReigniteFromOneOtherGunsFlame() {
        var r=new Room();
        r.w.unlock(SMG);
        r.equip(FOCUS_HEAT);
        r.w.install(SMG,TRACER);
        var target=r.target(28,0);
        r.w.select(SMG);
        r.step(20);
        r.fire();
        r.step(20);
        r.w.select(PISTOL);
        r.step(20);
        r.fire();
        r.step(20);
        assertEquals(3+5+4*.3,target[0],EPS);
        r.step(120);
        assertEquals(3+5+4*.3+2*.1,target[0],EPS);
    }
    @Test void previousShotProgressPersistsButMissedAutomaticDoesNotSpendIt() {
        var r=new Room();
        r.equip(HIGH_FREQUENCY);
        r.prime(2);
        var restored=WeaponState.restore(r.w.save());
        assertTrue(restored.automaticShot(false,false,false,false).extras().bees());
        var actual=restored.automaticShot(false,false,false,false);
        assertTrue(actual.extras().bees());
        restored.automaticFired(actual,false);
        assertFalse(restored.automaticShot(false,false,false,false).extras().bees());
    }
    @Test void approachesThatWillHitAreNotGrazes() {
        var r=new Room();
        r.equip(MOBILE);
        var b=new SeedBolt(new Point2D(20,0),RIGHT.multiply(-1),0,1);
        r.f.mods.intercept(b,ZERO,new Point2D(-6,0),2,2,null);
        assertFalse(b.grazed);
    }

    @Test void allAvailableModsCanFireAndExpireOnEverySupportedGun() {
        int count=0;
        for (var mod:WeaponMod.values()) if (mod.availableInDemo()) {
            count++;
            for (var profile:WeaponState.WEAPONS) if (mod.supports(profile)) {
                var r=new Room();
                r.w.unlock(profile);
                r.w.select(profile);
                r.step(20);
                r.equip(mod);
                r.target(35,0);
                r.target(55,12);
                for (int i=0;i<4;i++) {
                    r.fire();
                    r.step((int)Math.ceil(profile.interval*100));
                }
                r.f.clearPellets();
                r.step(350);
                assertTrue(r.seen.isEmpty(),mod.name());
            }
        }
        assertEquals(61,count);
    }
}
