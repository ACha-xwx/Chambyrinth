package com.chambyrinth;

import com.chambyrinth.map.*;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.*;

import static com.chambyrinth.WeaponMod.*;
import static com.chambyrinth.WeaponState.Profile.*;
import static org.junit.jupiter.api.Assertions.*;

class AttachmentFieldTest {
    private static final Point2D ZERO=Point2D.ZERO, RIGHT=new Point2D(1,0), FEET=new Point2D(0,10);
    private static final double EPS=1e-7;

    @BeforeAll static void toolkit() {
        try { Platform.startup(()->{}); } catch (IllegalStateException alreadyRunning) { }
    }

    private static ShotField field(SolidBounds... walls) {
        return new ShotField(List.of(walls),new Random() { @Override public double nextDouble(){return .5;} });
    }

    private static double[] target(ShotField f,double x,double y) {
        double[] total={0};
        f.trackPrecise(total,()->new SolidBounds(x-2,y-2,4,4),damage->total[0]+=damage);
        return total;
    }

    private static void fire(ShotField f,WeaponMod trajectory,WeaponMod impact) {
        f.fire(new ShotSpec(PISTOL,trajectory,impact,1,440,false),false,ZERO,ZERO,0,null);
    }

    private static void step(ShotField f,int ticks) {
        for(int i=0;i<ticks;i++) f.update(.01,null);
    }

    @Test void prismReturnsAfterThreeThenTracksThePlayersNewPosition() {
        var f=field();
        var first=target(f,24,0);
        var second=target(f,48,0);
        var third=target(f,72,0);
        var last=target(f,96,0);
        fire(f,RETURN_PRISM,null);
        step(f,100);
        for(var hit : List.of(first,second,third)) assertEquals(1+4*(.8+.6),hit[0],EPS);
        assertEquals(0,last[0]);
        f=field(new SolidBounds(82,-10,5,20));
        var straight=target(f,27,0);
        var shifted=target(f,41,20);
        fire(f,RETURN_PRISM,null);
        step(f,14);
        f.playerPose(new Point2D(0,50),ZERO,PISTOL);
        step(f,60);
        assertEquals(4.2,straight[0],EPS);
        assertEquals(2.4,shifted[0],EPS);
    }

    @Test void mirrorChoosesNearestVisibleTargetAtTheWallOnlyOnce() {
        var f=field(new SolidBounds(60,-100,4,200));
        var close=target(f,47,23);
        var far=target(f,24,-33);
        var hidden=target(f,68,0);
        fire(f,MIRROR_BULLET,null);
        step(f,100);
        assertEquals(2.4,close[0],EPS);
        assertEquals(0,hidden[0]+far[0]);
    }

    @Test void reversalStaysWithOriginalGunUntilItFiresAndCapsAtSix() {
        var w=new WeaponState();
        w.install(REVERSAL);
        w.storeParry(false);
        w.storeParry(true);
        assertEquals(4,w.storedRounds());
        w.unlock(SMG);
        w.select(SMG);
        assertEquals(0,w.storedRounds());
        w.select(PISTOL);
        w.storeParry(true);
        assertEquals(6,w.storedRounds());
        assertNull(w.shoot(false,false,false,false,false));
        w.advance(1);
        var shot=w.shoot(false,false,false,false,false);
        assertEquals(6,shot.storedRounds());
        assertEquals(0,w.storedRounds());
        var f=field();
        var offAxis=target(f,35,45);
        f.fire(shot,false,FEET,ZERO,0,null);
        step(f,60);
        assertEquals(6*4*.4,offAxis[0],EPS);
    }

    @Test void ionSharesCooldownAcrossOverlappingTrailsAndExpires() {
        var f=field();
        fire(f,ION_TRAIL,null);
        fire(f,ION_TRAIL,null);
        step(f,15);
        var late=target(f,32,0);
        step(f,20);
        assertEquals(.6,late[0],EPS);
        step(f,65);
        assertEquals(1.8,late[0],EPS);
        step(f,100);
        assertEquals(1.8,late[0],EPS);
    }

    @Test void polesShockBothEndpointsAndCrossingTargetsFourTimes() {
        var f=field();
        var a=target(f,40,0);
        var b=target(f,0,40);
        var middle=target(f,20,20);
        fire(f,null,POLARITY);
        f.fire(new ShotSpec(PISTOL,null,POLARITY,1,440,false),false,ZERO,ZERO,Math.PI/2,null);
        step(f,240);
        assertEquals(7.4,a[0],EPS);
        assertEquals(7.4,b[0],EPS);
        assertEquals(2.4,middle[0],EPS);
    }

    @Test void repeatedBossHitsGroundPolarityAndHatchThreeEggs() {
        var f=field();
        var boss=target(f,36,0);
        f.trackBossHealth(boss,()->.8);
        for (int i=0;i<2;i++) fire(f,null,POLARITY);
        step(f,230);
        assertEquals(12.4,boss[0],EPS);
        for (int i=0;i<3;i++) fire(f,null,PARASITE);
        step(f,100);
        assertEquals(12.4+15+3*1.2,boss[0],EPS);
    }

    @Test void gravityPullsNormalEnemiesOncePerShotAndRespectsWalls() {
        for(boolean blocked : List.of(true,false)) {
            var room=new RoomNode(0,RoomKind.COMBAT,0,0,new RoomTemplate("open",RoomShape.RECTANGLE,
                    32,24,List.of(),new RoomTemplate.Point(0,0),List.of()),new EnumMap<>(DoorSide.class));
            var grid=new ArenaGrid(room,List.of());
            var mob=new GrassEnemy(EnemyKind.SCOUT,false,new Point2D(34,31));
            var f=blocked ? field(new SolidBounds(0,4,80,3)) : field();
            f.trackPrecise(mob,mob::hurtbox,damage->{});
            fire(f,GRAVITY_ROUND,null);
            step(f,40);
            mob.update(0,grid,ZERO,ZERO,List.of());
            assertEquals(blocked ? 31 : 23,mob.feet.getY(),EPS);
        }
    }

    @Test void coreCooldownDoesNotMoveBossOrLeakThroughWall() {
        var f=field(new SolidBounds(0,10,80,2));
        var boss=target(f,40,0);
        f.trackBossHealth(boss,()->1);
        var hidden=target(f,40,20);
        fire(f,null,COLLAPSE_CORE);
        fire(f,null,COLLAPSE_CORE);
        step(f,120);
        assertEquals(12,boss[0],EPS);
        assertEquals(0,hidden[0]);
        step(f,200);
        fire(f,null,COLLAPSE_CORE);
        step(f,120);
        assertEquals(19,boss[0],EPS);
    }

    @Test void spreadAndSplitShareOneStackButLaterShotsStrengthenBombUpToThreeTimes() {
        for(var impact : List.of(DELAYED_IGNITION,PARASITE)) {
            var f=field();
            Object host=new Object();
            f.trackPrecise(host,()->new SolidBounds(25,-20,5,40),amount->{});
            var nearby=target(f,29,22);
            f.fire(new ShotSpec(SHOTGUN,SPLITTER,impact,1,440,false),false,ZERO,ZERO,0,null);
            step(f,30);
            f.defeat(host,new Point2D(27,0));
            step(f,100);
            assertEquals(impact==PARASITE ? 1.5 : 2,nearby[0],EPS);
        }
        var f=field();
        var enemy=target(f,40,0);
        for(int n=0;n<6;n++) fire(f,null,DELAYED_IGNITION);
        step(f,140);
        assertEquals(30,enemy[0],EPS);
        step(f,40);
        assertEquals(34,enemy[0],EPS);
    }

    @Test void lethalFirstHitAlsoDetonatesOrHatches() {
        for(var impact : List.of(DELAYED_IGNITION,PARASITE)) {
            var f=field();
            Object host=new Object();
            f.trackPrecise(host,()->new SolidBounds(30,-2,5,4),amount->f.untrack(host));
            var nearby=target(f,45,10);
            fire(f,null,impact);
            step(f,70);
            assertEquals(impact==PARASITE ? 1.2 : 1.6,nearby[0],EPS);
        }
    }

    @Test void chamberChargesOnlyAnEligibleNewPressAndCannotKillOrTriggerLastStand() {
        var w=new WeaponState();
        var v=new PlayerVitals(w);
        w.install(LAST_CHAMBER);
        w.spendEnergy(240);
        assertEquals(EMERGENCY,w.fire(false));
        assertNull(w.shoot(false,false,false,false,false,false,v));
        assertEquals(6,v.shield());
        w.advance(1);
        var shot=w.shoot(false,false,false,false,false,false,v);
        assertEquals(5,v.shield());
        assertFalse(v.recentlyHit());
        assertEquals(1.5,shot.power());
        assertTrue(shot.burning());
        w.unlock(SMG);
        w.select(SMG);
        w.advance(.6);
        assertEquals(EMERGENCY,w.fire(false));
        w.select(PISTOL);
        w.advance(.6);
        assertEquals(PISTOL,w.fire(false));
        w.advance(2);
        assertEquals(EMERGENCY,w.fire(false));
        v.setShield(0);
        v.setHealth(2);
        v.enableLastStand();
        w.advance(1);
        assertTrue(w.shoot(false,false,false,false,false,false,v).burning());
        assertEquals(1,v.health());
        w.advance(3);
        assertEquals(EMERGENCY,w.shoot(false,false,false,false,false,false,v).profile());
        assertTrue(v.lastStandAvailable());
        w.advance(1);
        v.setShield(3);
        assertFalse(w.shoot(false,false,false,false,false,true,v).burning());
        assertEquals(3,v.shield());
    }

    @Test void chamberBurnIsOneFifthOfBaseAndDoesNotStack() {
        var w=new WeaponState();
        w.install(LAST_CHAMBER);
        w.spendEnergy(240);
        var shot=w.shoot(false,false,false,false,false,false,new PlayerVitals());
        var f=field();
        var enemy=target(f,30,0);
        for(int i=0;i<2;i++) f.fire(shot,false,ZERO,ZERO,0,null);
        step(f,30);
        assertEquals(14,enemy[0],EPS);
        assertTrue(f.burning(enemy));
        step(f,110);
        assertEquals(14.8,enemy[0],EPS);
        assertFalse(f.burning(enemy));
    }

    @Test void chargeHitsOnceEachWayPerBeeAndTurnsAtWalls() {
        var f=field(new SolidBounds(54,-40,4,80));
        double[] damage={0};
        f.trackPrecise(damage,()->new SolidBounds(20,-20,4,40),amount->damage[0]+=amount);
        var hidden=target(f,64,0);
        f.dashAction(SWARM_CHARGE,PISTOL,false,FEET,RIGHT,null);
        step(f,100);
        assertEquals(10,damage[0],EPS);
        assertEquals(0,hidden[0]);
    }

    @Test void echoKeepsItsOwnRangeBoundaryWhenDashingIntoOrOutOfPractice() {
        for (boolean inside : List.of(false,true)) for (boolean auto : List.of(false,true)) {
            var f=field();
            var origin=new Point2D(inside ? 142 : -54,-70);
            var player=origin.add(80,0);
            f.dashAction(AFTERIMAGE,PISTOL,inside,origin,RIGHT,null);
            f.playerPose(player,origin.add(150,-2),PISTOL);
            double[] damage={0};
            f.trackPrecise(damage,()->new SolidBounds(origin.getX()+(inside ? 63 : 26),-80,4,20),v -> damage[0]+=v);
            if (auto) {
                var move=new SwitchCombo.Move(SwitchCombo.Skill.BURST,true,null,false);
                var volley=f.automaticVolley(move,ShotSpec.plain(PISTOL),!inside,new VolleyBudget.AutomaticEffects());
                f.fireAutomatic(move,volley,player,player,0,null);
            } else {
                f.fire(ShotSpec.plain(PISTOL),!inside,player,player,0,null);
            }
            step(f,30);
            assertEquals(inside ? 0 : 1.6,damage[0],EPS,"range follows the echo, auto="+auto);
        }
    }

    @Test void closeCursorDoesNotTurnEchoRoundsBackIntoTheBarrel() {
        var f=field();
        f.dashAction(AFTERIMAGE,PISTOL,false,ZERO,RIGHT,null);
        var player = new Point2D(0,80);
        f.playerPose(player,new Point2D(6,-1.5),PISTOL);
        var forward=target(f,50,-4.5);
        f.fire(ShotSpec.plain(PISTOL),false,player,player,0,null);
        step(f,30);
        assertEquals(1.6,forward[0],EPS);
    }

    @Test void echoCopiesGunAndAreaMovesWithoutExtraCharacterDamageOrSniperRefund() {
        var f=field();
        var enemy=target(f,40,0);
        double[] refund={0};
        f.onSniperHit(amount->refund[0]+=amount);
        for(int i=0;i<2;i++) f.dashAction(AFTERIMAGE,PISTOL,false,FEET,RIGHT,null);
        f.playerPose(FEET,new Point2D(40,0),SNIPER);
        f.fire(ShotSpec.plain(SNIPER),false,FEET,ZERO,0,null,true);
        step(f,20);
        assertEquals(13+4.8,enemy[0],EPS);
        assertEquals(10,refund[0],EPS);
        var ring=new SwitchCombo.Move(SwitchCombo.Skill.RING,true,null,false);
        var auto=f.automaticVolley(ring,ShotSpec.plain(SHOTGUN),false,new VolleyBudget.AutomaticEffects());
        assertTrue(f.fireAutomatic(ring,auto,FEET,ZERO,0,null));
        assertEquals(17.8+8+3.2,enemy[0],EPS);
        step(f,190);
        fire(f,null,null);
        step(f,20);
        assertEquals(29+5,enemy[0],EPS);
    }

    @Test void echoBurstFiresItsSecondRoundBeforeThePlayersThirdRound() {
        var f = field();
        int[] hits = {0,0};
        f.trackVolleyHit(hits,()->new SolidBounds(34,-30,6,60),()->true,(amount,dir,crit,volley)->{
            hits[volley.isEcho()?1:0]++;
            return amount;
        });
        var guns = new WeaponState();
        assertTrue(guns.install(SHORT_BURST));
        f.dashAction(AFTERIMAGE,SMG,false,FEET,RIGHT,null);
        f.playerPose(FEET,new Point2D(60,0),PISTOL);
        f.fire(guns.shoot(false,false,false,false,false),false,FEET,ZERO,0,null);
        step(f,13);
        assertEquals(2,hits[1]);
        step(f,16);
        assertArrayEquals(new int[]{3,3},hits);
    }

    @Test void echoAndAutomaticBurstCannotMultiplyMarksOrHitStops() {
        var f=field();
        f.dashAction(AFTERIMAGE,PISTOL,false,FEET,RIGHT,null);
        f.playerPose(FEET,new Point2D(80,0),PISTOL);
        var effects=new VolleyBudget.AutomaticEffects();
        var move=new SwitchCombo.Move(SwitchCombo.Skill.BURST,true,null,false);
        var spec=new ShotSpec(PISTOL,null,DELAYED_IGNITION,1,440,false);
        double[] damage={0};
        int[] pauses={0};
        f.trackVolleyHit(damage,()->new SolidBounds(40,-25,4,50),()->true,(amount,direction,crit,volley)->{
            damage[0]+=amount;
            if (volley.claimHitStop()) pauses[0]++;
            return amount;
        });
        for (int n=0;n<3;n++)
            f.fireAutomatic(move,f.automaticVolley(move,spec,false,effects),FEET,ZERO,0,null);
        step(f,30);
        assertEquals(3*4*1.4,damage[0],EPS);
        step(f,160);
        assertTrue(Math.abs(damage[0]-16.8-1.6)<EPS || Math.abs(damage[0]-16.8-.64)<EPS);
        assertEquals(1,pauses[0]);
    }

    @Test void allSixteenSwitchMovesCanBeCopied() {
        for (var skill : SwitchCombo.Skill.values()) {
            var f=field();
            var profile=skill.to;
            double[] damage={0,0};
            f.trackVolleyHit(damage,()->new SolidBounds(44,-30,6,60),()->true,(amount,dir,crit,volley)->{
                damage[volley.isEcho()?1:0]+=amount;
                return amount;
            });
            f.healthFraction(damage,()->.2);
            f.dashAction(AFTERIMAGE,PISTOL,false,FEET,RIGHT,null);
            f.playerPose(FEET,new Point2D(60,0),profile);
            var move=new SwitchCombo.Move(skill,true,damage,false);
            if (move.automaticRounds()>0) {
                var effects=new VolleyBudget.AutomaticEffects();
                for (int i=0;i<move.automaticRounds();i++) {
                    var volley=f.automaticVolley(move,ShotSpec.plain(profile),false,effects);
                    assertTrue(f.fireAutomatic(move,volley,FEET,ZERO,0,null));
                }
            } else {
                var w=new WeaponState();
                w.unlock(profile);
                w.select(profile);
                w.advance(.3);
                w.combos.activate(move);
                var shot=w.shoot(false,true,false,false,false);
                assertSame(move,shot.move());
                f.fire(shot,false,FEET,ZERO,0,null);
            }
            step(f,50);
            assertTrue(damage[0]>0 && damage[1]>0,skill.name());
            if (move.automaticRounds()>0) assertEquals(damage[0]*.4,damage[1],EPS,skill.name());
            else assertEquals(profile.damage*profile.pellets*move.damageMultiplier()*.4
                    *(skill==SwitchCombo.Skill.STEADY ? 2 : 1),damage[1],EPS,skill.name());
        }
    }

    record Saved(int schemaVersion,WeaponState.State weapons) {}

    @Test void olderGunsDefaultToEmptyAndNewReservesSurviveReload() {
        var w=new WeaponState();
        w.install(REVERSAL);
        w.storeParry(true);
        w.unlock(SMG);
        w.select(SMG);
        w.advance(.2);
        w.install(LAST_CHAMBER);
        w.spendEnergy(240);
        w.shoot(false,false,false,false,false,false,new PlayerVitals());
        var json=SaveCodec.encode(new Saved(1,w.save()));
        var restored=WeaponState.restore(SaveCodec.decode(json,Saved.class).weapons());
        assertEquals(3,restored.chamberTime(),EPS);
        restored.select(PISTOL);
        assertEquals(3,restored.storedRounds());
        restored.uninstall(Slot.ACTION);
        assertEquals(0,restored.storedRounds());
        var legacy=json.replaceAll(",[\"]storedRounds[\"]:[0-9]+,[\"]chamberTime[\"]:[0-9.]+","");
        assertFalse(legacy.contains("storedRounds"));
        var previous=WeaponState.restore(SaveCodec.decode(legacy,Saved.class).weapons());
        assertEquals(0,previous.chamberTime());
        previous.select(PISTOL);
        assertEquals(0,previous.storedRounds());
    }

    @Test void automaticPistolBurstRefractsOnlyWhenMirrorResonanceIsActive() {
        for (boolean enabled : new boolean[]{false,true}) {
            var f = field();
            var damage = target(f, 24, 18);
            var move = new SwitchCombo.Move(SwitchCombo.Skill.BURST,false,null,false);
            f.setMirrorResonance(enabled);
            var volley = f.automaticVolley(move,ShotSpec.plain(PISTOL),false,new VolleyBudget.AutomaticEffects());
            assertTrue(f.fireAutomatic(move,volley,FEET,ZERO,0,null));
            step(f,20);
            assertEquals(enabled,damage[0] > 0);
        }
    }

    @Test void cancelledAutomaticRoundsDoNotConsumeAttachmentProgress() {
        for (boolean practice : new boolean[]{false,true}) {
            for (var action : new WeaponMod[]{ALTERNATOR,HIVE_SCHEDULER}) {
                var w = new WeaponState();
                assertTrue(w.install(action));
                assertTrue(w.install(HOMING_BEE));
                for (int i = 1; i <= 6; i++) {
                    var cancelled = w.automaticShot(practice,true,false,false);
                    var launched = w.automaticShot(practice,true,false,false);
                    assertEquals(cancelled, launched);
                    assertEquals(i % 3 == 0, launched.homingBee());
                    assertEquals(action == HIVE_SCHEDULER && i % 4 == 0, launched.scheduledBee());
                    assertEquals(action == ALTERNATOR && i % 2 == 0, launched.power() == .2);
                    w.automaticFired(launched,practice);
                }
            }
        }
    }

    @Test void executeWithoutVictimLeavesReservesIntact() {
        var w=new WeaponState();
        w.install(REVERSAL);
        w.storeParry(true);
        var f=field();
        var move=new SwitchCombo.Move(SwitchCombo.Skill.EXECUTE,false,null,false);
        var spec=w.automaticShot(false,true,false,false);
        var volley=f.automaticVolley(move,spec,false,new VolleyBudget.AutomaticEffects());
        assertFalse(f.fireAutomatic(move,volley,FEET,ZERO,0,null));
        var survivor=target(f,30,0);
        step(f,50);
        assertEquals(0,survivor[0]);
        assertEquals(3,w.storedRounds());
        f.healthFraction(survivor,()->.3);
        assertTrue(f.fireAutomatic(move,volley,FEET,ZERO,0,null));
        w.automaticFired(spec,false);
        assertEquals(0,w.storedRounds());
        step(f,50);
        assertEquals(6+3*1.6,survivor[0],EPS);
    }

    @Test void allTwelveAreReachableFromEachSourceAndHaveUniqueArt() {
        var parts=EnumSet.of(RETURN_PRISM,AFTERIMAGE,MIRROR_BULLET,REVERSAL,ION_TRAIL,POLARITY,
                GRAVITY_ROUND,COLLAPSE_CORE,DELAYED_IGNITION,LAST_CHAMBER,PARASITE,SWARM_CHARGE);
        var icons=new HashSet<>();
        for (var part:parts) {
            assertTrue(WeaponState.WEAPONS.stream().allMatch(part::supports));
            assertTrue(part.availableInDemo());
            assertNotNull(AttachmentIcons.icon(part));
            assertTrue(icons.add(ModArt.icon(part)));
        }
        var w=new WeaponState();
        w.unlock(SMG);
        w.replaceWeapon(SMG,SHOTGUN);
        w.replaceWeapon(SHOTGUN,SNIPER);
        w.acquire(POWER);
        w.acquire(POWER);
        var run=new RunEconomy(77,new PlayerVitals(w),w,n -> {});
        var shop=EnumSet.noneOf(WeaponMod.class);
        var forge=EnumSet.noneOf(WeaponMod.class);
        var chest=EnumSet.noneOf(WeaponMod.class);
        var machine=EnumSet.noneOf(WeaponMod.class);
        var seeds=new Random(42);
        for (int i=0;i<1500;i++) {
            var shelf=run.shop(3,i);
            shop.add(shelf.goods.get(4).mod());
            shop.add(shelf.goods.get(5).mod());
            chest.add(run.prepareChest(3,i,RunEconomy.ChestKind.BOSS).part);
            forge.add(new EventRoom(EventRoom.Type.FORGE,seeds.nextLong()).forgeOffer(w,POWER,POWER).result());
            var spin=new SlotMachine(Theme.values()[i%6],false,seeds.nextLong(),3);
            spin.spin(w,0,()->fail("free spin"));
            for (var prize:spin.prizes()) machine.add(prize.mod());
            if (shop.containsAll(parts) && forge.containsAll(parts)
                    && chest.containsAll(parts) && machine.containsAll(parts)) break;
        }
        assertTrue(shop.containsAll(parts),"shop");
        assertTrue(chest.containsAll(parts),"chest");
        assertTrue(forge.containsAll(parts),"forge");
        assertTrue(machine.containsAll(parts),"machine");
    }
}
