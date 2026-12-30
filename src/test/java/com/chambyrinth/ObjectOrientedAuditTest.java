package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.RoomKind;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.Group;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Modifier;
import org.junit.jupiter.api.Timeout;

import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.lang.ref.Reference;
import javafx.scene.control.*;
import java.util.concurrent.FutureTask;
import static com.chambyrinth.WeaponState.Profile.*;
import static com.chambyrinth.WorkshopTraining.Step.*;

import static org.junit.jupiter.api.Assertions.*;

/** Contract, state-transition, representation and lifecycle audit for the run-scoped model. */
class ObjectOrientedAuditTest {
    @BeforeAll static void toolkit() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) { }
    }

    private static void weaponInvariant(WeaponState w) {
        assertTrue(w.unlockedWeapons().contains(w.equipped()));
        assertTrue(w.remainingEnergy()>=0 && w.remainingEnergy()<=w.capacity());
        assertTrue(w.energy() >= 0 && w.energy() <= w.capacity());
        for (var gun : w.unlockedWeapons()) {
            var mods = new HashSet<WeaponMod>();
            for (var slot : WeaponMod.Slot.values()) {
                var mod = w.installed(gun, slot);
                if (mod == null) continue;
                assertTrue(mods.add(mod), "one model cannot occupy multiple slots on a gun");
                assertEquals(slot, mod.slot);
                assertTrue(mod.supports(gun));
                assertTrue(w.owns(mod));
            }
        }
        int copies = 0;
        for (var mod : w.reserveMods()) {
            assertTrue(w.reserveCount(mod) > 0);
            assertTrue(w.owns(mod));
            copies += w.reserveCount(mod);
        }
        assertEquals(copies, w.reserveSize());
    }

    @Test void weaponInvariantSurvivesDeterministicLegalOperationSequence() {
        var w = new WeaponState(); var r = new Random(91);
        for (int i=0;i<500;i++) {
            var candidates = Arrays.stream(WeaponMod.values()).filter(WeaponMod::availableInDemo).toList();
            var mod = candidates.get(r.nextInt(candidates.size()));
            switch (r.nextInt(7)) {
                case 5 -> { w.advance(1); w.fire(false); }
                case 6 -> { w.spendEnergy(r.nextInt(30)); w.restore(r.nextInt(21)); }
                case 0 -> w.acquire(mod);
                case 1 -> w.installCompatible(mod);
                case 2 -> w.uninstall(WeaponMod.Slot.values()[r.nextInt(3)]);
                case 3 -> { var next=WeaponState.WEAPONS.get(r.nextInt(4)); if(!w.unlock(next)) w.replaceForTesting(w.nextUnlockedWeapon(),next); w.select(next); }
                default -> { var reserve=w.reserveMods().stream().sorted().toList(); if(reserve.size()>1) {
                    var a=reserve.get(0); var b=reserve.get(1);
                    var result=Arrays.stream(WeaponMod.values()).filter(m->m.availableInDemo() && m.quality.rank>Math.max(a.quality.rank,b.quality.rank)).findFirst().orElse(null);
                    if(result!=null) w.forge(a,b,result);
                }}
            }
            weaponInvariant(w);
        }
    }

    @Test void weaponSnapshotsCannotMutateInternalSets() {
        var w=new WeaponState(); var mods=w.reserveMods(); var unlocked=w.unlockedWeapons();
        assertThrows(UnsupportedOperationException.class,()->mods.add(WeaponMod.POWER));
        assertThrows(UnsupportedOperationException.class,()->unlocked.clear());
    }

    @Test void weaponSelectionCannotEquipLockedProfiles() {
        var w=new WeaponState(); w.select(WeaponState.Profile.SNIPER);
        assertEquals(WeaponState.Profile.PISTOL,w.equipped()); assertFalse(w.unlocked(WeaponState.Profile.SNIPER));
    }

    @Test void installedModsAreUniqueAndCompatibleAtInstallBoundary() {
        var w=new WeaponState(); assertTrue(w.acquire(WeaponMod.POWER)); assertTrue(w.installCompatible(WeaponMod.POWER));
        assertFalse(w.install(WeaponMod.POWER)); assertTrue(w.owns(WeaponMod.POWER)); weaponInvariant(w);
    }

    @Test void energyBoundsHoldAcrossRestoreSpendAndCapacityIncrease() {
        var w=new WeaponState(); w.spendEnergy(240); assertEquals(0,w.energy());
        assertEquals(5,w.restore(5)); w.increaseCapacity(); assertEquals(105,w.energy());
        w.restore(10_000); assertEquals(w.capacity(),w.energy()); weaponInvariant(w);
    }

    @Test void healthShieldAndPoisonRemainBoundedThroughNormalOperations() {
        var v=new PlayerVitals(new WeaponState()); v.setHealth(3); v.setShield(2);
        v.applyPoison(3,.75); for(int i=0;i<12;i++) v.update(.5,false);
        assertTrue(v.health()>=0 && v.health()<=v.maxHealth()); assertTrue(v.shield()>=0 && v.shield()<=v.shieldCapacity());
    }

    @Test void lastStandClearsPoisonAndLeavesOneHealth() {
        var v=new PlayerVitals(); v.setHealth(1); v.setShield(0); v.enableLastStand(); v.applyPoison(4);
        v.hit(2); assertEquals(1,v.health()); assertFalse(v.lastStandAvailable()); assertEquals(-1,v.poison()); assertTrue(v.recentlyHit());
    }

    @Test void vitalsSetterMethodsDoNotExceedShieldCapacity() {
        var v=new PlayerVitals(); v.setShield(100); v.shortenRechargeDelay(1); v.clampShield();
        assertEquals(v.shieldCapacity(),v.shield()); assertTrue(v.regenDelay()>=0);
    }

    @Test void economyChestIsIdempotentAndNeverMakesCoinsNegative() {
        var w=new WeaponState(); var v=new PlayerVitals(w); var e=new RunEconomy(33,v,w,n->{});
        var chest=e.chest(1,4,RunEconomy.ChestKind.NORMAL); int coins=v.coins();
        assertSame(chest,e.chest(1,4,RunEconomy.ChestKind.NORMAL)); assertEquals(coins,v.coins()); assertTrue(v.coins()>=0);
    }

    @Test void economyPassiveOffersAreStableUniqueAndSingleAward() {
        var w=new WeaponState(); var v=new PlayerVitals(w); var e=new RunEconomy(44,v,w,n->{});
        var offers=e.passives(4); assertEquals(3,offers.size()); assertEquals(3,new HashSet<>(offers).size());
        assertTrue(e.choose(4,offers.get(0))); assertFalse(e.choose(4,offers.get(1)));
        assertEquals(1,e.passiveNames().size());
    }

    @Test void shopPurchaseCannotChargeSoldGoodTwice() {
        var w=new WeaponState(); var v=new PlayerVitals(w); var e=new RunEconomy(3,v,w,n->{});
        v.setCoins(50); var shop=e.shop(1,4); int index=0;
        assertTrue(e.purchase(shop,index,true));
        int before=v.coins();
        assertFalse(e.purchase(shop,index,true));
        assertEquals(before,v.coins());
        assertTrue(v.coins()>=0);
    }

    @Test void eventRoomUsedStateIsTerminalAcrossTypes() {
        var w=new WeaponState(); var v=new PlayerVitals(w);
        var trial=new EventRoom(EventRoom.Type.TRIAL,2); assertEquals(3,trial.finishTrial(true)); assertTrue(trial.used());
        assertEquals(0,trial.finishTrial(true)); assertTrue(trial.altarOffers(w).isEmpty()); assertTrue(trial.forgeMaterials(w,null).isEmpty());
        assertNull(trial.forgeOffer(w,WeaponMod.POWER,WeaponMod.LIGHT));
        var altar=new EventRoom(EventRoom.Type.ALTAR,2); assertEquals(0,altar.finishTrial(true)); assertFalse(altar.used());
        assertFalse(altar.claimAltar(w,v,WeaponMod.POWER)); assertFalse(altar.used());
    }

    @Test void bountyCallbacksBeforeStartAndAfterResolveAreNoOps() {
        var b=new RoomBounty(RoomBounty.Kind.TRAP_KILL,2,0,1);
        b.advance(10); b.perfectParry(); b.trapKill(); b.healthLost(); assertFalse(b.failed()); assertEquals(0,b.progress());
        b.start(); b.trapKill(); b.trapKill(); assertTrue(b.completeOnClear());
        b.healthLost(); b.trapKill(); assertFalse(b.failed()); assertEquals(2,b.progress()); assertTrue(b.resolved());
    }

    @Test void bountyResolutionIsIdempotent() {
        var b=new RoomBounty(RoomBounty.Kind.SPEED_CLEAR,1,30,1); b.start(); b.advance(29);
        assertTrue(b.completeOnClear()); assertFalse(b.completeOnClear());
    }

    @Test void shieldRejectsIllegalStartAndReleaseIsIdempotent() {
        var s=new ReflectShield(); assertTrue(s.start(Point2D.ZERO,false)); assertFalse(s.start(new Point2D(1,0),false));
        s.release(); s.release(); assertFalse(s.raised()); s.advance(.25); assertTrue(s.start(Point2D.ZERO,false));
    }

    @Test void shieldChargesEachTapAndSlowsWalking() {
        var s=new ReflectShield();
        for (int i=1; i<=5; i++) {
            assertTrue(s.start(Point2D.ZERO,false));
            s.release();
            assertFalse(s.start(Point2D.ZERO,false));
            s.advance(.25);
            assertEquals(1-.18*i,s.chargeFraction(),1e-8);
        }
        assertEquals(.68,ReflectShield.WALK_MULTIPLIER);
    }

    @Test void shieldRoomTransitionBreaksParryStreak() {
        var s=new ReflectShield(); s.start(new Point2D(1,0),false); assertEquals(1,s.intercept(0,true).combo());
        s.enterRoom(1,2); assertEquals(1,s.intercept(.1,true).combo());
    }

    @Test void shotSpecFactoriesHonorPolymorphicWeaponRules() {
        var pistol=ShotSpec.plain(WeaponState.Profile.PISTOL); var sniper=ShotSpec.plain(WeaponState.Profile.SNIPER);
        assertEquals(1,pistol.projectiles()); assertEquals(1,sniper.projectiles()); assertEquals(1,sniper.mainDamageMultiplier());
        var split=new ShotSpec(WeaponState.Profile.PISTOL,WeaponMod.SPLITTER,null,1,440,false);
        assertEquals(3,split.branches()); assertEquals(3,split.projectiles());
    }

    @Test void allDemoModsHaveACompatibleProfileAndStableSniperDescription() {
        long count=Arrays.stream(WeaponMod.values()).filter(WeaponMod::availableInDemo).count();
        assertEquals(61,count);
        for(var m:WeaponMod.values()) if(m.availableInDemo()) {
            assertTrue(WeaponState.WEAPONS.stream().anyMatch(m::supports),m.name());
            assertNotNull(m.descriptionFor(WeaponState.Profile.SNIPER));
            assertTrue(m.sniperDamageBonus()>=0);
        }
    }

    @Test void allPassiveChoicesAreUniqueWithinOfferAndSetPassives() {
        var w=new WeaponState(); var e=new RunEconomy(8,new PlayerVitals(w),w,n->{});
        for(int stage:List.of(4,5)) { var offers=e.passives(stage); assertEquals(3,offers.size());
            assertTrue(e.choose(stage,offers.get(0))); assertFalse(e.choose(stage,offers.get(0))); }
        assertEquals(2,e.passiveNames().size());
    }

    @Test void placementQuarterTurnTakesPrecedenceOverMirror() {
        assertEquals(16,MeadowStudyLayout.values().length);
        for(var door:DoorSide.values()) for(boolean turn:List.of(false,true)) for(boolean mirror:List.of(false,true)) {
            var placement=new com.chambyrinth.map.RoomTemplate.MeadowPlacement(door,turn,mirror,0,false);
            var transformed=MeadowStudyLayout.transform(placement,3,7);
            assertEquals(turn?new Point2D(-7,3):new Point2D(mirror?-3:3,7),transformed);
        }
    }

    @Test void stackedBossBodiesSharePenetrationGroupAndSeparatedBodiesDoNot() {
        var boss=new SlimeEncounter(17); var bodies=boss.bodies;
        assertEquals(3,bodies.size()); assertSame(boss,bodies.get(0).penetrationGroup());
        bodies.get(0).stacked=false; assertNull(bodies.get(0).penetrationGroup());
        bodies.get(0).stacked=true; assertSame(boss,bodies.get(0).penetrationGroup());
    }

    @Test void bossRetiredBodyRejectsFurtherDamageAndKeepsSharedPoolAtGate() {
        var boss=new SlimeEncounter(91); var first=boss.bodies.getFirst();
        double applied=boss.damage(first,300);
        assertEquals(300,applied); assertEquals(600,boss.total()); var retired=boss.bodies.stream().filter(b->!b.alive()).findFirst().orElseThrow();
        assertEquals(0,boss.damage(retired,100)); assertEquals(600,boss.total());
    }

    @Test void workshopTrainingDeclaresFiveAreasAndFourteenStepStates() {
        assertEquals(5,WorkshopTraining.Area.values().length);
        assertEquals(14,WorkshopTraining.Step.values().length);
        for(var area:WorkshopTraining.Area.values()) {
            var training=new WorkshopTraining(area,null,null);
            assertEquals(area,training.area); assertEquals(area.firstStep,training.step);
            assertNotNull(area.room); assertEquals(RoomKind.COMBAT,area.room.kind());
        }
    }

    @Test void interfaceDefaultsRemainCallableForMinimalWorldAndBossAdapters() {
        var world=new GrassBattle.World() {
            public com.almasb.fxgl.entity.Entity place(javafx.scene.Node node,Point2D at,int depth){return null;}
            public void remove(com.almasb.fxgl.entity.Entity e){} public void hurt(int damage){}
            public ReflectShield reflector(){return new ReflectShield();} public void hazard(FloorHazard.Type type){}
            public void reward(int coins,int energy){} public void cleared(int roomId, Point2D chest){}
        };
        assertEquals(1,world.flashStrength()); world.enemyDefeated(new Point2D(0,0),false,true); world.trialExpired();
        var events=new SlimeEncounter.Events(){public void hurt(int damage){} public void energy(){} public ReflectShield reflector(){return new ReflectShield();}};
        events.zoneDamage(SlimeEncounter.ZoneElement.ICE); events.poisonPlayer(1); events.specialFx(SlimeSpecials.Skill.FIRE_RING,new Point2D(0,0));
    }

    @Test void visualBindingDoesNotKeepDiscardedBoundNodesReachable() throws Exception {
        var options=new VisualOptions(new PlaythroughPreferences().userRoot()); var weak=makeBoundGroup(options);
        for(int i=0;i<30 && weak.get()!=null;i++){System.gc();Thread.sleep(10);}
        assertNull(weak.get()); Reference.reachabilityFence(options);
    }
    private static WeakReference<Group> makeBoundGroup(VisualOptions options) {
        var floor=new Canvas(64,64); var group=options.litFloor(floor,false,(x,y)->true);
        return new WeakReference<>(group);
    }

    @Test void untrackedShotTargetCanBeCollected() throws Exception {
        var field=new ShotField(List.of()); WeakReference<Object> weak=trackThenForget(field);
        for(int i=0;i<30 && weak.get()!=null;i++){System.gc();Thread.sleep(10);}
        assertNull(weak.get()); Reference.reachabilityFence(field);
    }
    private static WeakReference<Object> trackThenForget(ShotField field) {
        Object owner=new Object();
        var weak=new WeakReference<>(owner); field.track(owner,()->new SolidBounds(0,0,10,10),d->{}); field.untrack(owner); return weak;
    }

    @Test void shopGoodsAndPassiveListsAreDefensiveSnapshots() {
        var w=new WeaponState(); var e=new RunEconomy(5,new PlayerVitals(w),w,n->{}); var shop=e.shop(1,1);
        assertThrows(UnsupportedOperationException.class,()->shop.goods.clear());
        assertThrows(UnsupportedOperationException.class,()->e.passives(3).clear());
    }

    @Test void slotMachinePayoutCountMatchesEachSpinAndPendingModsStayUnique() {
        var w=new WeaponState(); var machine=new SlotMachine(null,true,721);
        for(int i=0;i<30 && machine.hasAvailablePart(w);i++) {
            int before=machine.prizes().size();
            if(!machine.spin(w,99,()->{})) break;
            assertEquals(machine.winningLines().size(),machine.prizes().size()-before);
            var pending=machine.prizes(); assertEquals(pending.size(),new HashSet<>(pending.stream().map(SlotMachine.Prize::mod).toList()).size());
            for(var prize:pending) assertFalse(w.owns(prize.mod()));
            if(!pending.isEmpty()) assertTrue(machine.discard(pending.getFirst()));
        }
    }

    @Test void immutableMapRecordsCopyInputCollections() {
        var source=new ArrayList<com.chambyrinth.map.RoomTemplate.Obstacle>();
        var template=new com.chambyrinth.map.RoomTemplate("test",com.chambyrinth.map.RoomShape.RECTANGLE,10,10,
                source,new com.chambyrinth.map.RoomTemplate.Point(0,0),new ArrayList<>());
        source.add(new com.chambyrinth.map.RoomTemplate.Obstacle(1,1,1,1,com.chambyrinth.map.RoomTemplate.ObstacleKind.ROCK));
        assertTrue(template.obstacles().isEmpty());
        assertThrows(UnsupportedOperationException.class,()->template.interactions().clear());
    }

    @Test void untrackingWallAndPlateRemovesCallbackRoutes() throws Exception {
        var field=new ShotField(List.of()); var wall=new SolidBounds(0,0,10,10); var plate=new SolidBounds(20,0,10,10);
        field.onCrateHit(wall,()->{}); field.onPlateHit(plate,()->{});
        field.forgetWall(wall); field.forgetPlate(plate);
        assertFalse(field.breakEnemyHitCrate(wall));
        assertEquals(0,privateCollectionSize(field,"shootablePlates"));
        assertEquals(0,privateCollectionSize(field,"reactiveWalls"));
    }

    private static int privateCollectionSize(Object target,String name) throws Exception {
        var member=target.getClass().getDeclaredField(name); member.setAccessible(true);
        return ((Map<?,?>)member.get(target)).size();
    }

    @Test @Timeout(value=2,unit=TimeUnit.SECONDS)
    void availableModAcquisitionNeverPlacesSameInstanceTwice() {
        var w=new WeaponState(); for(var m:WeaponMod.values()) if(m.availableInDemo()) {
            w.acquire(m); w.installCompatible(m); weaponInvariant(w);
        }
    }

    @Test void bountyRoomFactoryRejectsNonCombatKinds() {
        for(var kind:RoomKind.values()) if(kind!=RoomKind.COMBAT && kind!=RoomKind.ELITE)
            assertNull(RoomBounty.forRoom(1,1,1,kind));
    }

    @Test
    void exposedVitalsFieldsCanViolateHealthInvariant() {
        for (var field : PlayerVitals.class.getDeclaredFields()) {
            int flags = field.getModifiers();
            assertTrue(Modifier.isStatic(flags) || Modifier.isFinal(flags) || Modifier.isPrivate(flags),
                    field.getName());
        }
        var v = new PlayerVitals();
        v.setHealth(-1);
        v.setShield(-1);
        v.setCoins(-1);
        assertEquals(0, v.health());
        assertEquals(0, v.shield());
        assertEquals(0, v.coins());
        v.setHealth(Integer.MAX_VALUE);
        v.setShield(Integer.MAX_VALUE);
        assertEquals(v.maxHealth(), v.health());
        assertEquals(v.shieldCapacity(), v.shield());
        v.setMaxHealth(-1);
        v.setMaxShield(-1);
        assertEquals(1, v.maxHealth());
        assertEquals(1, v.health());
        assertEquals(0, v.maxShield());
        assertEquals(0, v.shield());
        v.setCoins(Integer.MAX_VALUE);
        v.addCoins(1);
        assertEquals(Integer.MAX_VALUE, v.coins());
        v.setRegenDelay(Double.NaN);
        v.shortenRechargeDelay(-1);
        assertEquals(5, v.regenDelay());
    }

    @Test
    void largePositiveSpendCannotMintEnergy() {
        var w=new WeaponState();
        assertFalse(w.spendEnergy(0));
        assertFalse(w.spendEnergy(-1));
        boolean paid=w.spendEnergy(Integer.MAX_VALUE);
        assertEquals(w.capacity(), w.energy());
        assertFalse(paid,"balance after spend="+w.remainingEnergy());
        weaponInvariant(w);
    }

    @Test
    void cachedLaterDealCannotAwardAnAlreadyChosenPassive() {
        for(int seed=0;seed<100;seed++) {
            var w=new WeaponState();
            var e=new RunEconomy(seed,new PlayerVitals(w),w,n->{});
            var early=e.passives(4);
            var later=e.passives(5);
            for(var p:early) if(later.contains(p)) {
                assertTrue(e.choose(4,p));
                assertFalse(e.passives(5).contains(p));
                assertEquals(3, e.passives(5).size());
                assertFalse(e.choose(5,p),"seed="+seed+" duplicate="+p);
                return;
            }
        }
        fail("fixture needs overlapping deals");
    }

    @Test void pendingPrizeAndExternalAcquisitionEachGrantExactlyOneCopy() {
        var w=new WeaponState();
        var machine=SlotMachine.training(16);
        assertTrue(machine.spin(w,1,()->{}));
        var prize=machine.prizes().getFirst();
        assertTrue(w.acquire(prize.mod()));
        // A later acquisition can overlap with a pending award until settlement.
        assertTrue(machine.prizes().contains(prize));
        assertTrue(machine.install(prize,w));
        assertSame(prize.mod(), w.installed(prize.mod().slot));
        assertFalse(machine.install(prize,w));
        assertEquals(1, w.reserveCount(prize.mod()));
        assertFalse(machine.prizes().contains(prize)); weaponInvariant(w);
    }

    @Test void counterExchangesConserveBottlesAndCash() {
        var w=new WeaponState();
        var v=new PlayerVitals(w);
        var e=new RunEconomy(1,v,w,n->{});
        v.setCoins(30);
        var shop=e.shop(1,1);
        e.putInBelt(RunEconomy.Potion.ARMOR);
        assertFalse(e.purchase(shop,0,false));
        assertEquals(30,v.coins());
        assertTrue(e.purchase(shop,0,true));
        int paid=30-shop.goods.getFirst().price();
        assertEquals(paid,v.coins());
        assertEquals(RunEconomy.Potion.ARMOR,shop.leftAt(0));
        assertTrue(e.retrieveBottle(shop,0));
        assertEquals(RunEconomy.Potion.ARMOR,e.carried());
        e.drink();
        assertTrue(e.retrieveBottle(shop,0));
        assertFalse(e.retrieveBottle(shop,0));
        assertEquals(RunEconomy.Potion.LIFE_SMALL,e.carried());
        assertEquals(paid,v.coins());
    }

    @Test void everyEventRejectsForeignAndRepeatedClaims() {
        for(var type:EventRoom.Type.values()) {
            var event=new EventRoom(type,77);
            var w=new WeaponState();
            var v=new PlayerVitals(w);
            assertTrue(w.acquire(WeaponMod.POWER));
            assertTrue(w.acquire(WeaponMod.LIGHT));
            var offer=new EventRoom(EventRoom.Type.FORGE,77).forgeOffer(w,WeaponMod.POWER,WeaponMod.LIGHT);
            assertNotNull(offer);
            var part=new EventRoom(EventRoom.Type.ALTAR,77).altarOffers(w).getFirst();
            if(type!=EventRoom.Type.ALTAR) assertFalse(event.claimAltar(w,v,part));
            if(type!=EventRoom.Type.FORGE) assertFalse(event.claimForge(w,offer));
            if(type!=EventRoom.Type.TRIAL) assertEquals(0,event.finishTrial(true));
            assertFalse(event.used());
            switch(type) {
                case ALTAR -> { assertTrue(event.claimAltar(w,v,part)); assertEquals(5,v.health()); }
                case FORGE -> { assertTrue(event.claimForge(w,offer)); assertEquals(Set.of(offer.result()),w.reserveMods()); }
                case TRIAL -> assertEquals(0,event.finishTrial(false));
            }
            var inventory=w.reserveMods();
            assertTrue(event.used());
            assertTrue(event.altarOffers(w).isEmpty());
            assertTrue(event.forgeMaterials(w,null).isEmpty());
            assertFalse(event.claimForge(w,offer));
            assertFalse(event.claimAltar(w,v,part));
            assertEquals(0,event.finishTrial(true));
            assertTrue(event.used());
            assertEquals(inventory,w.reserveMods());
        }
    }

    @Test void everyBountyFreezesAfterSettlement() {
        for(var kind:RoomBounty.Kind.values()) {
            var b=new RoomBounty(kind,1,5,1);
            assertFalse(b.completeOnClear());
            b.advance(10); b.trapKill(); b.perfectParry(); b.healthLost();
            assertFalse(b.failed()||b.resolved());
            assertEquals(0,b.elapsed()); assertEquals(0,b.progress());
            b.start(); b.advance(2); b.trapKill(); b.perfectParry();
            int progress=b.progress();
            assertTrue(b.completeOnClear());
            b.start(); b.advance(10); b.healthLost(); b.perfectParry(); b.trapKill();
            assertFalse(b.completeOnClear()); assertFalse(b.failed());
            assertEquals(progress,b.progress()); assertEquals(2,b.elapsed());
        }
    }

    @Test void depletedShieldCannotResurrectAndRoomsRememberOnlyEnergyQuota() {
        var w=new WeaponState();
        var s=new ReflectShield(w);
        s.release();
        w.spendEnergy(235);
        assertTrue(s.start(Point2D.ZERO,false));
        assertEquals(ReflectShield.Interception.ABSORBED,s.intercept(.3,true).type());
        s.advance(2); w.restore(1); assertFalse(s.raised());
        s.enterRoom(1,3); assertFalse(s.start(Point2D.ZERO,false)); s.advance(7); assertTrue(s.start(Point2D.ZERO,false));
        assertEquals(1,s.intercept(.1,true).combo());
        assertEquals(2,s.intercept(.1,true).combo());
        s.enterRoom(1,4); assertEquals(60,s.normalParryEnergyRemaining());
        assertEquals(1,s.intercept(.1,true).combo());
        s.enterRoom(1,3); assertEquals(50,s.normalParryEnergyRemaining());
    }

    @Test void allProfilesDispatchOnlySupportedSlotsAndSniperConvertsExtras() {
        assertEquals(107,WeaponMod.values().length);
        for(var mod:WeaponMod.values()) {
            assertFalse(mod.supports(EMERGENCY));
            for(var profile:WeaponState.WEAPONS) {
                var w=new WeaponState(); w.unlock(profile); w.select(profile);
                boolean supported=switch(mod.weaponLabel()) {
                    case "" -> true;
                    default -> mod.weaponLabel().contains(profile.displayName);
                };
                assertEquals(supported,mod.supports(profile),mod.name());
                assertEquals(mod.availableInDemo(),w.acquire(mod));
                if(!mod.availableInDemo()) continue;
                assertEquals(supported,w.install(mod));
                for(int n=1;n<=4;n++) {
                    w.advance(2);
                    var shot=w.shoot(false,true,false,false,false);
                    assertSame(profile,shot.profile());
                    var actual=switch(mod.slot) {
                        case IMPACT -> shot.impact();
                        case ACTION -> shot.action();
                        case TRAJECTORY -> shot.trajectory();
                    };
                    assertSame(supported?mod:null,actual,mod.name());
                    if(profile!=SNIPER) continue;
                    assertEquals(1,shot.projectiles());
                    assertFalse(shot.splitsInFlight());
                    int bonus=switch(mod) {
                        case SPLITTER,DELAYED_SPLIT -> 30;
                        case SWARM_VOLLEY -> 35;
                        case HOMING_BEE,WALL_CATALYST -> 25;
                        case SHRAPNEL,HIVE_SCHEDULER -> 20;
                        default -> 0;
                    };
                    assertEquals(bonus,mod.sniperDamageBonus());
                    if(bonus>0) assertTrue(mod.descriptionFor(profile).contains("+"+bonus+"%"));
                    else assertEquals(mod.description,mod.descriptionFor(profile));
                    boolean active=switch(mod) {
                        case HOMING_BEE -> n==3;
                        case HIVE_SCHEDULER -> n==4;
                        default -> true;
                    };
                    assertEquals(active?bonus:0,(shot.mainDamageMultiplier()-1)*100+shot.sniperImpactBonus(true),1e-8,mod.name());
                    if(mod==WeaponMod.WALL_CATALYST) assertEquals(0,shot.sniperImpactBonus(false));
                }
            }
        }
    }

    private static final class World implements GrassBattle.World, SlimeEncounter.Events {
        int damage, kills;
        final ReflectShield shield=new ReflectShield();
        public void hurt(int n) { damage+=n; }
        public void energy() {}
        public void enemyDefeated() { kills++; }
        public ReflectShield reflector() { return shield; }
        public void absorbed(Point2D at) {}
        public void reflected(Point2D at,ReflectShield.ContactResult result) {}
        public void poisonPlayer(double seconds) {}
        public void hazard(FloorHazard.Type type) {}
        public void reward(int coins,int energy) {}
        public void cleared(int roomId, Point2D at) {}
        public void remove(com.almasb.fxgl.entity.Entity entity) {}
        public com.almasb.fxgl.entity.Entity place(javafx.scene.Node node,Point2D at,int depth) {
            var entity=new com.almasb.fxgl.entity.Entity();
            entity.setPosition(at);
            entity.getViewComponent().addChild(node);
            return entity;
        }
    }

    @Test void adaptersForwardLegacyCallbacksAndActualHits() {
        World world=new World();
        world.enemyDefeated(Point2D.ZERO,true,true);
        assertEquals(1,world.kills);
        world.zoneDamage(SlimeEncounter.ZoneElement.ICE);
        assertEquals(0,world.damage);
        world.zoneDamage(SlimeEncounter.ZoneElement.FIRE);
        assertEquals(1,world.damage);
        var field=new ShotField(List.of(),new Random(4));
        ShotField.HitReceiver receiver=(amount,dir,crit)->{
            assertTrue(dir.getX()>0);
            world.hurt(1);
            return amount;
        };
        field.trackHit(world,()->new SolidBounds(30,-15,20,30),receiver);
        field.fire(PISTOL,false,Point2D.ZERO,Point2D.ZERO,0,null);
        for(int i=0;i<30;i++) field.update(.016,null);
        assertEquals(2,world.damage);
        field.clearPellets();
        field.untrack(world);
    }

    @Test void trainingTransitionsAndDuplicateCallbacks() {
        for(var area:WorkshopTraining.Area.values()) {
            var battle=new GrassBattle(area.room,List.of(),new ShotField(List.of()),new World(),null);
            var t=new WorkshopTraining(area,new javafx.scene.image.ImageView(),battle);
            t.potionDrunk(); assertFalse(t.targetHit(PISTOL));
            assertEquals(area.firstStep,t.step);
            switch(area) {
                case RANGE -> {
                    t.update(.016,new Point2D(-58,2),false,new ReflectShield());
                    assertEquals(CRATE,t.step);
                    t.boxBroken(); t.boxBroken(); assertEquals(SWITCH_WEAPON,t.step);
                    assertFalse(t.targetHit(PISTOL));
                    t.weaponEquipped(SHOTGUN);
                    assertTrue(t.targetHit(SHOTGUN)); assertFalse(t.targetHit(SHOTGUN));
                }
                case MACHINE -> { t.passage("installed"); t.passage("installed"); }
                case MELEE, SHIELD -> {
                    if(area==WorkshopTraining.Area.MELEE) {
                        Point2D from=WorkshopTraining.MELEE_START;
                        for(var to:List.of(new Point2D(-36,-42),new Point2D(40,-42),new Point2D(40,32))) {
                            t.dashStarted(from); t.update(.016,to,true,new ReflectShield()); from=to;
                        }
                        assertEquals(MELEE_READY,t.step);
                    } else {
                        t.absorbed(); assertEquals(BLOCK,t.step);
                        t.skipToBriefing(); assertEquals(PARRY,t.step);
                        var shield=new ReflectShield(); shield.start(Point2D.ZERO,false);
                        t.reflected(shield.intercept(0,true));
                    }
                    assertTrue(t.readyForFight());
                    t.startFight(Point2D.ZERO);
                    assertEquals(area==WorkshopTraining.Area.MELEE?MELEE:RANGED,t.step);
                    assertFalse(t.readyForFight());
                    assertFalse(battle.enemyFeet().isEmpty());
                    t.fightCleared(); t.fightCleared();
                }
                case SUPPLIES -> {
                    assertEquals(CHEST,t.step);
                    t.step=SUPPLY; // The chest handler in ChambyrinthApp owns this transition.
                    t.potionDrunk(); t.potionDrunk(); assertEquals(EXIT,t.step);
                    continue;
                }
            }
            assertEquals(PASSAGE,t.step);
            assertTrue(t.passedEastDoor(area.room.template().widthTiles()*8+6));
        }
    }

    @Test void everyLayoutTransformsPropsAndChecksOppositeBoatDoors() throws Exception {
        for(var layout:MeadowStudyLayout.values()) {
            for(boolean turn:List.of(false,true)) {
                var placement=new com.chambyrinth.map.RoomTemplate.MeadowPlacement(layout.previewEntry,turn,!turn,24,false);
                for(var prop:layout.props) {
                    var actual=layout.propPosition(placement,prop);
                    assertEquals(turn?-prop.y():-prop.x(),actual.getX(),1e-9);
                    assertEquals(turn?prop.x():prop.y(),actual.getY(),1e-9);
                }
                var fits=MeadowStudyLayout.class.getDeclaredMethod("fitsDoors",Set.class,boolean.class,boolean.class);
                fits.setAccessible(true);
                if(layout.hasBoat()) {
                    var doors=turn?Set.of(DoorSide.EAST,DoorSide.WEST):Set.of(DoorSide.NORTH,DoorSide.SOUTH);
                    assertEquals(true,fits.invoke(layout,doors,turn,false));
                    assertEquals(false,fits.invoke(layout,doors,!turn,false));
                } else for(var door:DoorSide.values()) {
                    var mirrored=door.dx()==0?door:door.opposite();
                    assertEquals(fits.invoke(layout,Set.of(door),false,false),
                            fits.invoke(layout,Set.of(mirrored),false,true));
                }
            }
        }
    }

    private static void collected(List<WeakReference<?>> refs,Object owner) throws Exception {
        for(int i=0;i<12 && refs.stream().anyMatch(r->!r.refersTo(null));i++) {
            System.gc(); Thread.sleep(12);
        }
        long live=refs.stream().filter(r->!r.refersTo(null)).count();
        System.out.println("OO_GC watched="+refs.size()+" retained="+live);
        Reference.reachabilityFence(owner);
        assertEquals(0,live);
    }

    private static List<WeakReference<?>> discardedViews(VisualOptions options) {
        var light=new MeadowLighting(MeadowStudyLayout.campaign(16,5),16,5);
        light.view.opacityProperty().bind(options.lightProperty());
        List<WeakReference<?>> refs=new ArrayList<>();
        refs.add(new WeakReference<>(light.view));
        for(int i=0;i<6;i++) {
            var a=new MeadowAtmosphere(light,5,i,options);
            assertEquals(1440*900,a.view.getWidth()*a.view.getHeight());
            var fixture=new Group();
            options.lightFixture(fixture,"homeExit",32,32);
            var floor=options.litFloor(new Canvas(64,64),true,(x,y)->true);
            for(Object view:List.of(a,a.view,fixture,fixture.getChildren().getFirst(),floor,floor.getChildren().getLast()))
                refs.add(new WeakReference<>(view));
        }
        return refs;
    }

    @Test void retainedVisualOptionsReleaseAtmosphereTintsAndGlows() throws Exception {
        var options=new VisualOptions(new PlaythroughPreferences().userRoot());
        collected(discardedViews(options),options);
    }

    @Test void discardedSettingsPanelsDoNotAccumulateUnderSharedOptions() throws Exception {
        var options=new VisualOptions(new PlaythroughPreferences().userRoot());
        var task=new FutureTask<>(()->{
            List<WeakReference<?>> refs=new ArrayList<>();
            for(int i=0;i<3;i++) {
                var slider=new Slider(0,1,.4);
                slider.setAccessibleText("particles");
                slider.valueProperty().addListener((o,a,b)->options.set(VisualOptions.Channel.PARTICLES,b.doubleValue()));
                var back=new PauseButton("Back","System",PauseButton.Tier.STANDARD,158,42,
                        PauseButton.Decoration.NONE,new WeaponState(),()->{});
                var panel=new SettingsPanel("System",List.of(),List.of(slider),new CheckBox(),back);
                slider.setValue(.5);
                refs.add(new WeakReference<>(panel));
                refs.add(new WeakReference<>(slider));
            }
            return refs;
        });
        Platform.runLater(task);
        var refs=task.get(3,TimeUnit.SECONDS);
        assertEquals(.5,options.get(VisualOptions.Channel.PARTICLES));
        collected(refs,options);
    }

    private static SlimeEncounter clearEncounter() {
        var boss=new SlimeEncounter(17);
        var events=new World();
        var p=new Point2D(0,105);
        var hp=new ArrayList<Double>();
        boss.onVitalsChanged((before,after,s,t,v)->hp.add(after));
        assertEquals(SlimeEncounter.Formation.STACK,boss.formation);
        for(var phase:List.of(SlimeEncounter.Formation.CROSS,SlimeEncounter.Formation.GIANT,
                SlimeEncounter.Formation.CLEARED)) {
            var target=boss.bodies.stream().filter(SlimeEncounter.Body::alive).findFirst().orElseThrow();
            assertEquals(300,boss.damage(target,999));
            boss.update(.016,p,events);
            for(int i=0;i<100 && boss.settling>0;i++) boss.update(.016,p,events);
            assertEquals(0,boss.settling);
            assertEquals(phase,boss.formation);
            for(var b:boss.bodies) {
                if(!b.alive()) assertEquals(0,boss.damage(b,1));
                else assertNull(b.penetrationGroup());
            }
        }
        assertEquals(List.of(600.,300.,0.),hp);
        assertTrue(boss.bolts.isEmpty() && boss.slamZones.isEmpty());
        assertTrue(boss.bodies.stream().noneMatch(SlimeEncounter.Body::alive));
        var skills=new SlimeSpecials();
        skills.tickCooldown(10);
        assertFalse(skills.begin(boss,p));
        return boss;
    }

    @Test void phaseGatesNotifyOnceAndDeadBodiesCannotCast() { clearEncounter(); }

    @Test
    void clearedBossCountMatchesItsBodies() {
        assertEquals(0,clearEncounter().alive);
    }

    @Test void allPassiveChoicesDispatchToTheirConsumers() {
        for(var passive:RunEconomy.Passive.values()) {
            var w=new WeaponState();
            var v=new PlayerVitals(w);
            v.hit(7);
            RunEconomy e=null;
            for(int seed=0;seed<500;seed++) {
                e=new RunEconomy(seed,v,w,n->{});
                if(e.passives(4).contains(passive)) break;
            }
            assertTrue(e.choose(4,passive),passive.name());
            assertEquals(List.of(passive.title),e.passiveNames());
            var source=w.shoot(false,false,false,false,false).talents().source();
            switch(passive) {
                case STRIDE -> assertEquals(1.3,e.dashDistanceMultiplier());
                case SHADOW_STEP -> assertEquals(.75,e.dashCooldownMultiplier());
                case ARC -> assertEquals(180,e.shieldHalfAngle());
                case ANTIDOTE -> assertTrue(e.poisonImmune());
                case TRAP -> assertTrue(e.trapImmune());
                case FIRE -> assertTrue(e.fireImmune());
                case HEART -> assertEquals(7,v.maxHealth());
                case SHIELD -> assertEquals(7,v.shieldCapacity());
                case LAST_STAND -> assertTrue(v.lastStandAvailable());
                case CELL -> assertEquals(340,w.capacity());
                case TRICKLE -> assertEquals(4,v.regenDelay());
                case PICKER -> { e.chest(1,1,RunEconomy.ChestKind.NORMAL); assertEquals(5,v.coins()); }
                case RENEWAL -> { e.enterFreshFloor(4); assertEquals(6,v.health()); }
                case HARVEST -> { for(int i=0;i<15;i++) e.enemyDefeated(); assertEquals(6,v.health()); }
                case AFTERTASTE -> {
                    e.putInBelt(RunEconomy.Potion.ARMOR); e.drink();
                    assertEquals(3,e.hudDoses().getFirst().battlesRemaining());
                }
                case QUICK_SHOOTER -> assertEquals(1.15,source.baseRate());
                case SLOW_DRAW -> assertEquals(.75,source.baseRate());
                case READY_SHOT -> { w.advance(2); assertEquals(3,w.shootingStatus().readyDamage()); }
                case KINETIC_CONVERSION -> assertEquals(.4,source.fire(PISTOL,1.2).bonus());
                case PRECISE_STRIKE -> { source.critical(); assertEquals(2,w.shootingStatus().criticalTime()); }
                case MOMENTUM -> { source.hit(this); assertEquals(3,w.shootingStatus().momentumPercent()); }
                case SUPPRESSIVE_FIRE -> { source.hit(this); assertEquals(.2,w.shootingStatus().focusDamage()); }
            }
        }
    }

    @Test void pelletResetReleasesFlightStateButPreservesRegisteredTargets() throws Exception {
        var field=new ShotField(List.of(),new Random(25));
        var owner=new Object();
        field.track(owner,()->new SolidBounds(70,0,10,10),damage->{});
        for(var profile:List.of(SNIPER,PISTOL)) {
            field.fire(profile,false,Point2D.ZERO,Point2D.ZERO,0,null);
        }
        field.clearPellets();
        field.clearPellets();
        for(String name:List.of("pellets","spawned","sniperTrails","burstRounds","defeats","targets")) {
            var f=ShotField.class.getDeclaredField(name);
            f.setAccessible(true);
            var items=(Collection<?>)f.get(field);
            assertEquals(name.equals("targets")?1:0,items.size(),name);
            if(name.equals("targets")) {
                field.untrack(owner);
                assertTrue(items.isEmpty());
            }
        }
    }
}
