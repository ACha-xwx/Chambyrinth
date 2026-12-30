package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.transform.Rotate;
import org.junit.jupiter.api.*;
import java.util.*;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import static com.chambyrinth.WeaponMod.*;
import static org.junit.jupiter.api.Assertions.*;

class ModifiedShotTest {
    private static final Point2D ORIGIN=Point2D.ZERO;
    @BeforeAll static void prepareToolkit() {
        try { Platform.startup(()->{}); } catch (IllegalStateException alreadyRunning) { }
    }
    private static ShotField field(SolidBounds... walls) {
        return new ShotField(List.of(walls),new Random() {@Override public double nextDouble(){return .99;}});
    }
    private static double[] target(ShotField f,Object key,double x,double y,double width,double height) {
        double[] result={0};
        f.trackPrecise(key,()->new SolidBounds(x,y,width,height),damage->result[0]+=damage);
        return result;
    }
    private static void fire(ShotField f,WeaponMod trajectory,WeaponMod impact,WeaponState.Profile profile,boolean third) {
        var s=new ShotSpec(profile,trajectory,impact,1,440,third);
        f.fire(s,false,ORIGIN,ORIGIN,0,null);
        for(int i=0;i<60;i++) f.update(1./60,null);
    }
    @Test void staggeredShotgunCriticalsDealFullDamageButPauseOnlyOncePerShot() {
        var field = new ShotField(List.of(),new Random() {
            @Override public double nextDouble() { return 0; }
        });
        var stop = new HitStop();
        int[] hits = {0};
        double[] damage = {0};
        for (var box : List.of(new SolidBounds(26,-1,4,2),new SolidBounds(70,-24,8,48))) {
            field.trackVolleyHit(box,()->box,()->true,(amount,direction,critical,volley)->{
                assertTrue(critical);
                hits[0]++;
                damage[0]+=amount;
                stop.enemyHit(volley,critical,false);
                return amount;
            });
        }
        for (int shot=0;shot<2;shot++) {
            field.fire(WeaponState.Profile.SHOTGUN,false,ORIGIN,ORIGIN,0,null);
            field.update(.08,null);
            assertEquals(5*shot+1,hits[0]);
            assertEquals(.035,stop.remaining(),1e-9);
            stop.advance(.035);
            field.update(.14,null);
            assertEquals(5*(shot+1),hits[0]);
            assertEquals(20*(shot+1),damage[0],1e-9);
            assertFalse(stop.active());
        }
    }

    @Test void unscopedSniperSpreadIsWiderWhileScopedShotRemainsAccurate() {
        var unscoped=field();
        unscoped.fire(ShotSpec.plain(WeaponState.Profile.SNIPER),false,ORIGIN,ORIGIN,0,null,false);
        var unscopedSprite=(ImageView)unscoped.layer.getChildren().getFirst();
        assertEquals(22.05,((Rotate)unscopedSprite.getTransforms().getFirst()).getAngle(),1e-8);

        var scoped=field();
        scoped.fire(ShotSpec.plain(WeaponState.Profile.SNIPER),false,ORIGIN,ORIGIN,0,null,true);
        var scopedSprite=(ImageView)scoped.layer.getChildren().getFirst();
        assertEquals(0,((Rotate)scopedSprite.getTransforms().getFirst()).getAngle(),1e-8);
    }

    @Test void hiveKillDuringProjectileUpdateLaunchesBeeOnNextTick() {
        var shots = field();
        shots.setResonances(Set.of(Theme.HIVE));
        var victim = new Object();
        shots.trackPrecise(victim, () -> new SolidBounds(20, -2, 4, 4), damage -> {
            shots.untrack(victim);
            shots.enemyDefeated(new Point2D(22, 0), false);
        });
        var next = target(shots, new Object(), 36, -2, 4, 4);
        shots.fire(ShotSpec.plain(WeaponState.Profile.PISTOL), false, ORIGIN, ORIGIN, 0, null);
        shots.update(.06, null);
        assertEquals(0, next[0]);
        shots.update(.06, null);
        assertTrue(next[0] > 0);
    }

    @Test void scopedSniperWithDelayedSplitKeepsOneFullDamageShotBeyondFourTiles() {
        var shots = field();
        var center = target(shots, new Object(), 160, -2, 4, 4);
        var shot = new ShotSpec(WeaponState.Profile.SNIPER, DELAYED_SPLIT, null, 1, 550, false);
        shots.fire(shot, false, ORIGIN, ORIGIN, 0, null, true);
        for (int i = 0; i < 30; i++) shots.update(1.0 / 60, null);
        assertEquals(12 * 1.30 + 1, center[0], 1e-8);
    }

    @Test void projectileInheritsLaunchVelocityForSlingShots() {
        var field = field();
        Point2D[] hitDirection = { null };
        field.trackHit(new Object(), () -> new SolidBounds(50, 50, 14, 14),
                (amount, direction, critical) -> { hitDirection[0] = direction; return amount; });
        field.setLaunchVelocity(new Point2D(0, 440));
        field.fire(ShotSpec.plain(WeaponState.Profile.PISTOL), false, ORIGIN, ORIGIN, 0, null);
        field.update(.12, null);
        assertNotNull(hitDirection[0]);
        assertEquals(Math.sqrt(.5), hitDirection[0].getX(), 1e-8);
        assertEquals(Math.sqrt(.5), hitDirection[0].getY(), 1e-8);
    }
    @Test void sniperUsesFasterProjectileAndTwentyFivePercentCritChance() {
        assertEquals(.25, WeaponState.Profile.SNIPER.critChance, 1e-8);
        assertEquals(550, ShotSpec.plain(WeaponState.Profile.SNIPER).speed(), 1e-8);
        assertEquals(440, ShotSpec.plain(WeaponState.Profile.PISTOL).speed(), 1e-8);

        var weapon = new WeaponState();
        weapon.unlock(WeaponState.Profile.SNIPER);
        weapon.select(WeaponState.Profile.SNIPER);
        weapon.advance(.2);
        var shot = weapon.shoot(true, false, false, false, false);
        assertNotNull(shot);
        assertEquals(550, shot.speed(), 1e-8);
        assertEquals(24, WeaponState.Profile.SNIPER.pelletDamage(.20));
        assertEquals(12, WeaponState.Profile.SNIPER.pelletDamage(.30));
    }
    @Test void unscopedSniperCanHitEitherSideOfTheAimWhileScopedShotStaysPrecise() {
        var rolls = List.of(.01, .99, .99, .99, .99).iterator();
        var field = new ShotField(List.of(), new Random() {
            @Override public double nextDouble() { return rolls.next(); }
        });
        var above = target(field, new Object(), 160, -68, 4, 4);
        var center = target(field, new Object(), 160, -2, 4, 4);
        var below = target(field, new Object(), 160, 64, 4, 4);
        var spec = ShotSpec.plain(WeaponState.Profile.SNIPER);

        field.fire(spec, false, ORIGIN, ORIGIN, 0, null, false);
        field.fire(spec, false, ORIGIN, ORIGIN, 0, null, false);
        field.update(.32, null);
        assertEquals(13, above[0], 1e-8);
        assertEquals(13, below[0], 1e-8);
        assertEquals(0, center[0]);

        field.fire(spec, false, ORIGIN, ORIGIN, 0, null, true);
        field.update(.32, null);
        assertEquals(13, center[0], 1e-8);
        assertEquals(13, above[0], 1e-8);
        assertEquals(13, below[0], 1e-8);
    }
    @Test void sniperBossHitsUseBaseDamageCriticalHitsAndAttachmentBonuses() {
        var sniper = WeaponState.Profile.SNIPER;
        var normalShot = ShotSpec.plain(sniper);
        var splitModShot = new ShotSpec(sniper, SPLITTER, null, 1, normalShot.speed(), false);
        var rolls = List.of(.99, .10, .99).iterator();
        var field = new ShotField(List.of(), new Random() {
            @Override public double nextDouble() { return rolls.next(); }
        });
        var boss = new SlimeEncounter(17);
        var body = boss.bodies.getFirst();
        var refunds = new ArrayList<Double>();
        field.onSniperHit(refunds::add);
        field.trackVolleyHit(body, () -> new SolidBounds(25, -20, 8, 40), () -> true,
                (amount, direction, critical, volley) -> boss.damage(body, amount, volley));

        double remaining = SlimeEncounter.MAX_TOTAL_HEALTH;
        var expectedDamage = List.of(13.0, 26.0, 16.6).iterator();
        for (var shot : List.of(normalShot, normalShot, splitModShot)) {
            field.fire(shot, false, ORIGIN, ORIGIN, 0, null, true);
            field.update(.10, null);
            remaining -= expectedDamage.next();
            assertEquals(remaining, boss.total(), 1e-8);
        }
        assertEquals(List.of(10.0, 10.0, 10.0), refunds);
    }

    @Test void rapidFireSpreadsToEitherSideOfTheAimAndDealsThreeDamagePerHit() {
        var rolls = List.of(.1, .99, .9, .99).iterator();
        var f = new ShotField(List.of(), new Random() {
            @Override public double nextDouble() { return rolls.next(); }
        });
        var aboveAim = target(f, new Object(), 96, -6, 8, 3);
        var belowAim = target(f, new Object(), 96, 3, 8, 3);
        f.fire(WeaponState.Profile.SMG, false, ORIGIN, ORIGIN, 0, null);
        f.fire(WeaponState.Profile.SMG, false, ORIGIN, ORIGIN, 0, null);
        for (int i = 0; i < 20; i++) f.update(1.0 / 60, null);
        assertEquals(3, aboveAim[0]);
        assertEquals(3, belowAim[0]);
    }
    @Test void splitVolleyCapsAtFifteenAndCloseHitCanOnlyProcOnce() {
        var f=field();var hit=target(f,new Object(),25,-100,8,200);
        var s=new ShotSpec(WeaponState.Profile.SHOTGUN,SPLITTER,FUSE,1,440,false);
        f.fire(s,false,ORIGIN,ORIGIN,0,null);
        assertEquals(15,f.layer.getChildren().size());
        for(int i=0;i<30;i++) f.update(1./60,null);
        assertEquals(5.5 + 5,hit[0],1e-8);
    }

    @Test void sniperKeepsSplitterStyleModsAsOneProjectileWithDamageBonus() {
        var sniper = WeaponState.Profile.SNIPER;
        for (var mod : List.of(SPLITTER, SWARM_VOLLEY, HOMING_BEE)) {
            var field = field();
            var hit = target(field, new Object(), 26, -2, 5, 4);
            var spec = new ShotSpec(sniper, mod, SHRAPNEL, 1, 440, false, mod == HOMING_BEE, true, 1);
            field.fire(spec, false, ORIGIN, ORIGIN, 0, null, true);
            assertEquals(1, spec.projectiles());
            assertEquals(1, field.layer.getChildren().size(), mod.name());
            var tracer = ((ImageView) field.layer.getChildren().getFirst()).getImage();

            field.update(.10, null);
            double shotBonus = mod == SPLITTER ? .30 : mod == SWARM_VOLLEY ? .35 : .25;
            assertEquals(12 * (1.20 + shotBonus) * 1.20 + 1, hit[0], 1e-8, mod.name());
            assertFalse(field.layer.getChildren().stream().anyMatch(node ->
                    node instanceof ImageView image && image.getImage() == tracer), mod.name());
        }

        var field = field(new SolidBounds(45, -20, 4, 40));
        var hit = target(field, new Object(), -25, -4, 4, 8);
        var spec = new ShotSpec(sniper, RICOCHET, WALL_CATALYST, 1, 440, false);
        field.fire(spec, false, ORIGIN, ORIGIN, 0, null, true);
        var tracer = ((ImageView) field.layer.getChildren().getFirst()).getImage();
        field.update(.35, null);
        assertEquals(12 * .70 * 1.25 + 1, hit[0], 1e-8);
        assertFalse(field.layer.getChildren().stream().anyMatch(node ->
                node instanceof ImageView image && image.getImage() == tracer));
    }

    @Test void sniperTracerIsAnchoredAtTheBarrelTipInBothDirections() {
        var sniper = WeaponState.Profile.SNIPER;
        var gun = new HeldWeapon();
        gun.equip(new PixelArt().weapon(sniper), sniper, 1);
        var grip = new Point2D(HeldWeapon.palmX(0, 0) + 0.5, HeldWeapon.palmY(0, 0) + 0.5);
        var atlas = PixelFxLayer.strip("projectiles/bullet-tracer");
        for (int facing : List.of(-1, 1)) {
            gun.pose(0, 0, 1, grip.add(facing * 100, 0));
            var muzzle = gun.muzzleInFrame();
            assertEquals(grip.getX() + facing * 32 * .72, muzzle.getX(), 1e-4);
            assertEquals(grip.getY(), muzzle.getY(), 1e-4);

            var field = field();
            field.fire(ShotSpec.plain(sniper), false, grip, muzzle, gun.angleRadians(), null, true);
            var head = (ImageView) field.layer.getChildren().getFirst();
            assertEquals(Math.rint(muzzle.getX()), head.getTranslateX());
            assertEquals(Math.rint(muzzle.getY()), head.getTranslateY());
            var crop = head.getViewport();
            double xInCrop = atlas.originX() + atlas.frames()[0].getMinX() - crop.getMinX();
            assertEquals(0, head.getX() + xInCrop * head.getFitWidth() / crop.getWidth(), 1e-8);
            assertEquals(0, head.getY() + atlas.originY() * head.getFitHeight() / crop.getHeight(), 1e-8);
        }
    }

    @Test void sniperTrailFadesAlongItsPathAndPersistsBrieflyAfterImpact() throws Exception {
        var test = new FutureTask<Void>(() -> {
            var field = field(new SolidBounds(90, -10, 8, 20));
            field.fire(ShotSpec.plain(WeaponState.Profile.SNIPER), false, ORIGIN, ORIGIN, 0, null, true);
            var head = field.layer.getChildren().getFirst();
            for (int i = 0; i < 10; i++) field.update(1.0 / 60, null);
            assertFalse(field.layer.getChildren().contains(head));

            var trail = field.layer.getChildren().stream()
                    .filter(SniperTrail.class::isInstance).map(SniperTrail.class::cast).findFirst().orElseThrow();
            var snapshot = new SnapshotParameters();
            snapshot.setFill(Color.TRANSPARENT);
            var pixels = trail.snapshot(snapshot, null).getPixelReader();
            int x = (int) (84 - trail.getTranslateX()), y = (int) -trail.getTranslateY();
            Color center = pixels.getColor(x, y);
            double opacity = center.getOpacity();
            assertTrue(opacity > .30);
            assertTrue(center.getBlue() > center.getRed());
            double tail = pixels.getColor(x - 20, y).getOpacity();
            assertTrue(tail > 0 && tail < opacity * .5);
            assertEquals(0, pixels.getColor(x - 38, y).getOpacity());
            assertEquals(0, pixels.getColor(x + 8, y).getOpacity());
            assertEquals(0, pixels.getColor(x, y + 3).getOpacity());

            field.update(.025, null);
            double fading = trail.snapshot(snapshot, null).getPixelReader().getColor(x, y).getOpacity();
            assertTrue(fading > 0 && fading < opacity);
            field.update(.05, null);
            assertFalse(field.layer.getChildren().contains(trail));
            return null;
        });
        Platform.runLater(test);
        test.get(10, TimeUnit.SECONDS);
    }

    @Test void sniperFlashStaysSmallAndDisappearsQuicklyAtMuzzleAndImpact() {
        var field = field(new SolidBounds(25, -4, 8, 8));
        var spec = ShotSpec.plain(WeaponState.Profile.SNIPER);
        field.fire(spec, false, ORIGIN, ORIGIN, 0, null, true);
        field.emitSniperMuzzleFlash(ORIGIN, 0);
        var muzzle = field.layer.lookup("#sniper-flash");
        assertNotNull(muzzle);
        assertTrue(muzzle.getBoundsInLocal().getWidth() < 12);
        assertTrue(muzzle.getBoundsInLocal().getHeight() < 6);

        field.update(.05, null);
        var impact = field.layer.lookupAll("#sniper-flash").stream()
                .filter(node -> node != muzzle).findFirst().orElseThrow();
        assertEquals(24, impact.getTranslateX());
        assertTrue(impact.getBoundsInParent().getWidth() < 12);
        assertTrue(impact.getBoundsInParent().getHeight() < 6);

        field.update(.11, null);
        assertNull(field.layer.lookup("#sniper-flash"));
    }

    @Test void realSplitProjectilesMergeByTriggerPullEvenWhenTwoShotsLandOnTheSameUpdate() {
        var field = field();
        var bar = new SlimeMeterMotion();
        var boss = new SlimeEncounter(17);
        var body = boss.bodies.getFirst();
        boss.onVitalsChanged(bar);
        field.trackVolleyHit(body, () -> new SolidBounds(25, -20, 8, 40), () -> true,
                (amount, direction, critical, volley) -> boss.damage(body, amount, volley));
        var spec = new ShotSpec(WeaponState.Profile.PISTOL, SPLITTER, null, 1, 440, false);
        field.fire(spec, false, ORIGIN, ORIGIN, 0, null);
        field.fire(spec, false, ORIGIN, ORIGIN, 0, null);
        field.update(.08, null);

        assertEquals(890, boss.total());
        assertEquals(2, Arrays.stream(bar.chips).filter(SlimeMeterMotion.Chip::visible).count());
        assertEquals(895, bar.chips[0].left);
        assertEquals(900, bar.chips[0].right);
        assertSame(bar.chips[1], bar.activeBurst());
        assertEquals(890, bar.chips[1].left);
        assertEquals(895, bar.chips[1].right);
    }
    @Test void oneHitKillAppliesImmediatelyAndCanBeTurnedOff() {
        var f=field();Object enemy=new Object();double[] damage=target(f,enemy,0,0,8,8);
        f.setOneHitKill(true);
        f.damageOwner(enemy,2);
        assertEquals(1_000_000,damage[0]);
        f.setOneHitKill(false);
        f.damageOwner(enemy,2);
        assertEquals(1_000_002,damage[0]);
    }
    @Test void bouncingOffWallTriggersCatalystAndConservesRange() {
        var f=field(new SolidBounds(45,-20,4,40));var hit=target(f,new Object(),-25,-4,4,8);
        var upper=target(f,new Object(),0,-10,5,4);
        var lower=target(f,new Object(),0,5,5,4);
        fire(f,RICOCHET,WALL_CATALYST,WeaponState.Profile.PISTOL,false);
        assertEquals(2.8 + 1,hit[0],1e-8);
        assertEquals(1.4,upper[0],1e-8);
        assertEquals(1.4,lower[0],1e-8);
        var far=field(new SolidBounds(100,-20,4,40));var missed=target(far,new Object(),-15,-4,4,8);
        fire(far,RICOCHET,null,WeaponState.Profile.PISTOL,false);assertEquals(0,missed[0]);
    }
    @Test void piercingHitsTwoDifferentTargetsAndCannotHitTwoBodiesInSameStack() {
        var f=field();
        Object stack=new Object();
        var a=target(f,(ShotField.PenetrationGroup)()->stack,18,-4,12,8);
        var b=target(f,(ShotField.PenetrationGroup)()->stack,38,-4,12,8);
        var c=target(f,new Object(),58,-4,12,8);
        var d=target(f,new Object(),78,-4,12,8);
        fire(f,PIERCE,null,WeaponState.Profile.PISTOL,false);
        assertEquals(5,a[0]);assertEquals(0,b[0]);assertEquals(3,c[0],1e-8);assertEquals(0,d[0]);
    }
    @Test void superconductingPierceCarriesFullDamageThroughEveryTarget() {
        var f=field();
        var a=target(f,new Object(),18,-4,12,8);
        var b=target(f,new Object(),38,-4,12,8);
        var c=target(f,new Object(),58,-4,12,8);
        var d=target(f,new Object(),78,-4,12,8);
        fire(f,SUPER_PIERCE,null,WeaponState.Profile.PISTOL,false);
        for (var hit : List.of(a, b, c, d)) assertEquals(5, hit[0], 1e-8);
        fire(f,LONG_BARREL,null,WeaponState.Profile.PISTOL,false);
        assertEquals(10,a[0]);assertEquals(8,b[0],1e-8);assertEquals(7,c[0]);assertEquals(6.45,d[0],1e-8);
        assertEquals(Integer.MAX_VALUE,new ShotSpec(WeaponState.Profile.PISTOL,SUPER_PIERCE,null,1,440,false)
                .penetrations());
    }
    @Test void doubleBounceRetainsRangeAndReducesDamageAtEachWall() {
        var f=field(new SolidBounds(45,0,4,50),new SolidBounds(-45,60,90,4));
        var hit=target(f,new Object(),18,46,4,8);
        f.fire(new ShotSpec(WeaponState.Profile.PISTOL,DOUBLE_BOUNCE,null,1,440,false),
                false,ORIGIN,ORIGIN,Math.PI/4,null);
        for(int i=0;i<60;i++) f.update(1./60,null);
        assertEquals(2,hit[0],1e-8);
        var shortRange=field(new SolidBounds(45,-20,4,40),new SolidBounds(-45,-20,4,40));
        var tooFar=target(shortRange,new Object(),120,-4,4,8);
        fire(shortRange,DOUBLE_BOUNCE,null,WeaponState.Profile.PISTOL,false);
        assertEquals(0,tooFar[0]);
        var enemyBounce=field();
        var first=target(enemyBounce,new Object(),24,-4,6,8);
        var behind=target(enemyBounce,new Object(),-20,-4,6,8);
        fire(enemyBounce,RICOCHET,null,WeaponState.Profile.PISTOL,false);
        assertEquals(5,first[0],1e-8);
        assertEquals(2.8 + 1,behind[0],1e-8);
    }
    @Test void scatterComboAddsOnceForEachAdditionalShotgunPelletOnTheSameTarget() {
        var f=field();
        var hit=target(f,new Object(),20,-40,20,80);
        fire(f,null,SCATTER_COMBO,WeaponState.Profile.SHOTGUN,false);
        assertEquals(7 + 5,hit[0],1e-8);
        var pistol=field();var single=target(pistol,new Object(),20,-4,12,8);
        fire(pistol,null,SCATTER_COMBO,WeaponState.Profile.PISTOL,false);
        assertEquals(5,single[0],1e-8);
    }
    @Test void overloadDischargeSharesOneSoftCapAcrossAllHops() {
        var f=field();
        var primary=target(f,new Object(),18,-4,12,8);
        var a=target(f,new Object(),32,-12,6,6);
        var b=target(f,new Object(),32,8,6,6);
        var c=target(f,new Object(),42,-2,6,6);
        var d=target(f,new Object(),52,-2,6,6);
        fire(f,null,ARC_BURST,WeaponState.Profile.PISTOL,false);
        assertEquals(5,primary[0]);
        assertEquals(4.5*.5/1.4,a[0],1e-8);assertEquals(a[0],b[0],1e-8);
        assertEquals(4.5*.2/1.4,c[0],1e-8);assertEquals(c[0],d[0],1e-8);
    }
    @Test void fireBurstDamagesPrimaryAndVisibleNeighborsOnlyOncePerMainPellet() {
        var f=field(new SolidBounds(26,7,10,8));
        var primary=target(f,new Object(),18,-4,12,8);
        var close=target(f,new Object(),36,-8,8,8);
        var blocked=target(f,new Object(),34,14,8,8);
        fire(f,FIRE_BURST,null,WeaponState.Profile.PISTOL,false);
        assertEquals(4.8 + 1,primary[0],1e-8);assertEquals(.8,close[0],1e-8);
        assertEquals(0,blocked[0]);
    }
    @Test void shotgunSwarmVolleyAddsExactlyThreeSmallProjectilesPerTrigger() {
        var spec=new ShotSpec(WeaponState.Profile.SHOTGUN,SWARM_VOLLEY,null,1,440,false);
        assertEquals(8,spec.projectiles());
        var f=field();
        f.fire(spec,false,ORIGIN,ORIGIN,0,null);
        assertEquals(8,f.layer.getChildren().size());
        var bees=f.layer.getChildren().stream().filter(ImageView.class::isInstance).map(ImageView.class::cast)
                .filter(v->v.getImage()==AttachmentIcons.BEE).count();
        assertEquals(3,bees);
    }
    @Test void expandedRangeAndBoreRemainExplicitInTheShotSnapshot() {
        assertEquals(192,new ShotSpec(WeaponState.Profile.PISTOL,LONG_BARREL,null,1,440,false).range(),1e-8);
        assertEquals(249.6,new ShotSpec(WeaponState.Profile.PISTOL,RAIL,null,1,440,false).range(),1e-8);
        assertEquals(1,new ShotSpec(WeaponState.Profile.PISTOL,MAGNET_NOZZLE,null,1,440,false).radius(),1e-8);
        assertEquals(1.5,new ShotSpec(WeaponState.Profile.PISTOL,null,PRECISION,1,440,false).radius(),1e-8);
    }
    @Test void seekIsLimitedAndHonorsCoverAndFocusAltersRange() {
        var f=field();
        var angled=target(f,new Object(),26,6,4,4);
        fire(f,SEEK,null,WeaponState.Profile.PISTOL,false);assertEquals(5,angled[0]);
        var distant=field();var beyond=target(distant,new Object(),32,6,4,4);
        fire(distant,SEEK,null,WeaponState.Profile.PISTOL,false);assertEquals(0,beyond[0]);
        var covered=field(new SolidBounds(13,3,5,4));
        var hidden=target(covered,new Object(),26,6,4,4);
        fire(covered,SEEK,null,WeaponState.Profile.PISTOL,false);assertEquals(0,hidden[0]);
        var far=field();var focus=target(far,new Object(),150,-4,6,8);
        fire(far,null,PRECISION,WeaponState.Profile.PISTOL,false);assertEquals(5.2 + 1,focus[0],1e-8);
        var close=field();var near=target(close,new Object(),24,1.3,5,5);
        fire(close,null,PRECISION,WeaponState.Profile.PISTOL,false);assertEquals(2.4 + 1,near[0],1e-8);
        var spread=new ShotSpec(WeaponState.Profile.SHOTGUN,FOCUS,null,1,440,false);
        assertEquals(144,spread.range(),1e-8);
        assertEquals(11.25,spread.direction(4,0));
    }
    @Test void heavyBulletExpandsSweptHitAndThirdHitTriggers() {
        var normal=field();var clip=target(normal,new Object(),20,1.2,8,5);
        fire(normal,null,null,WeaponState.Profile.PISTOL,false);assertEquals(0,clip[0]);
        var heavy=field();var heavyClip=target(heavy,new Object(),20,1.2,8,5);
        fire(heavy,HEAVY,THIRD,WeaponState.Profile.PISTOL,true);assertEquals(5+4*(.15+.35),heavyClip[0],1e-8);
    }
    @Test void coilAndProximityBlastRespectCover() {
        var f=field(new SolidBounds(28,4,20,2));
        var primary=target(f,new Object(),30,-2,4,4);
        var hidden=target(f,new Object(),35,9,4,4);
        var close=target(f,new Object(),36,-10,4,4);
        var further=target(f,new Object(),41,-14,4,4);
        fire(f,null,COIL,WeaponState.Profile.PISTOL,false);
        assertEquals(5,primary[0]);assertEquals(0,hidden[0]);
        assertEquals(1,close[0],1e-8);assertEquals(0,further[0]);
        fire(f,null,FUSE,WeaponState.Profile.PISTOL,false);
        assertEquals(10.4,primary[0],1e-8);assertEquals(0,hidden[0]);
        assertEquals(1.4,close[0],1e-8);assertEquals(.4,further[0],1e-8);
    }

    @Test void shrapnelLaunchesFourPhysicalFragmentsAtHalfRange() {
        var f=field();
        var primary=target(f,new Object(),20,-2,4,4);
        var receiver=target(f,new Object(),87,-8,4,5);
        var beyond=target(f,new Object(),122,-10,4,5);
        f.fire(new ShotSpec(WeaponState.Profile.PISTOL,null,SHRAPNEL,1,440,false),
                false,ORIGIN,ORIGIN,0,null);
        f.update(.05,null);
        assertEquals(4,f.layer.getChildren().stream().filter(ImageView.class::isInstance)
                .map(ImageView.class::cast).filter(v->v.getClip()!=null).count());
        f.update(.60,null);
        assertEquals(5,primary[0]);
        assertEquals(2.4,receiver[0],1e-8);
        assertEquals(0,beyond[0]);
    }

    @Test void shrapnelTracksNearbyTargetsWithoutTrackingItsSource() {
        var f=field();
        var primary=target(f,new Object(),40,-2,4,4);
        var nearby=target(f,new Object(),43,18,4,4);
        var outside=target(f,new Object(),45,35,4,4);
        fire(f,MAGNET_STORM,SHRAPNEL,WeaponState.Profile.PISTOL,false);
        assertEquals(3.6 + 1,primary[0],1e-8);
        assertEquals(2.16,nearby[0],1e-8);
        assertEquals(0,outside[0]);
    }

    @Test void shrapnelInheritsLaunchDeflectionAndCanBounceOffWalls() {
        var seek=field();
        target(seek,new Object(),20,-2,4,4);
        var angled=target(seek,new Object(),43,5,4,4);
        fire(seek,SEEK,SHRAPNEL,WeaponState.Profile.PISTOL,false);
        assertEquals(2.4,angled[0],1e-8);

        var mirror=field(new SolidBounds(60,-20,4,40));
        target(mirror,new Object(),20,-2,4,4);
        var reflected=target(mirror,new Object(),30,-7,4,3);
        fire(mirror,RICOCHET,SHRAPNEL,WeaponState.Profile.PISTOL,false);
        assertEquals(1.68,reflected[0],1e-8);
    }

    @Test void shrapnelCanExplodeAndIgniteWithinTheSharedDamageBudget() {
        var fire=field();
        var primary=target(fire,new Object(),20,-2,4,4);
        var fragmentHit=target(fire,new Object(),68,-6,6,6);
        var splash=target(fire,new Object(),85,10,6,6);
        fire(fire,FIRE_BURST,SHRAPNEL,WeaponState.Profile.PISTOL,false);
        assertEquals(4.8 + 1,primary[0],1e-8);
        assertEquals(3.7,fragmentHit[0],1e-8);
        assertEquals(2,splash[0],1e-8);

        var tracer=field();
        var ignited=target(tracer,new Object(),68,-6,6,6);
        target(tracer,new Object(),20,-2,4,4);
        fire(tracer,TRACER,SHRAPNEL,WeaponState.Profile.PISTOL,false);
        assertEquals(2.4,ignited[0],1e-8);
        tracer.update(1,null);
        assertEquals(2.8,ignited[0],1e-8);
    }

    @Test void gunDpsAndPowerBonusStayIndependentOfCharacterDamage() {
        var baseDps = Map.of(WeaponState.Profile.PISTOL, 8.0, WeaponState.Profile.SHOTGUN, 10.0,
                WeaponState.Profile.SMG, 2 / .14, WeaponState.Profile.SNIPER, 15.0);
        for (var profile : WeaponState.WEAPONS) {
            var guns = new WeaponState();
            guns.unlock(profile);
            guns.select(profile);
            guns.advance(.2);
            var plain = guns.shoot(false, false, false, false, false);
            assertEquals(baseDps.get(profile), plain.baseDamage() / profile.interval, 1e-8);
            assertEquals(1, plain.characterDamage(false));

            guns.advance(profile.interval);
            assertTrue(guns.install(POWER));
            assertTrue(guns.install(RESONANCE));
            guns.setPassives(Set.of(RunEconomy.Passive.SLOW_DRAW));
            var shot = guns.shoot(false, false, false, false, false);
            var field = field();
            var hit = target(field, new Object(), 24, -40, 6, 80);
            field.fire(shot, false, ORIGIN, ORIGIN, 0, null, true);
            field.update(.2, null);
            double base = profile.damage * profile.pellets;
            assertEquals(base * 1.10 + base * .50 + profile.pellets, hit[0], 1e-8, profile.name());
            guns.advance(profile.interval / .75 - .001);
            assertNull(guns.fire(false));
            guns.advance(.002);
            assertEquals(profile, guns.fire(false));
        }
    }

    @Test void splittingAndExplodingCannotDuplicateCharacterDamage() {
        var guns = new WeaponState();
        guns.install(SPLITTER);
        guns.install(FUSE);
        guns.setPassives(Set.of(RunEconomy.Passive.SLOW_DRAW));
        var shot = guns.shoot(false, false, false, false, false);
        var field = field();
        var primary = target(field, new Object(), 20, -8, 6, 16);
        var splash = target(field, new Object(), 24, 14, 6, 6);
        field.fire(shot, false, ORIGIN, ORIGIN, 0, null);
        field.update(.2, null);
        assertEquals(4 + 3 + .4, primary[0], 1e-8);
        assertEquals(.4, splash[0], 1e-8);
    }

    @Test void piercingAndCriticalHitsScaleTheTwoDamageSourcesSeparately() {
        var guns = new WeaponState();
        guns.install(PIERCE);
        guns.install(HEAT_LOCK);
        guns.setPassives(Set.of(RunEconomy.Passive.SLOW_DRAW));
        var shot = guns.shoot(false, false, false, false, false);
        var field = new ShotField(List.of(), new Random() {
            @Override public double nextDouble() { return .01; }
        });
        var first = target(field, new Object(), 20, -4, 6, 8);
        var second = target(field, new Object(), 45, -4, 6, 8);
        field.fire(shot, false, ORIGIN, ORIGIN, 0, null);
        field.update(.2, null);
        assertEquals(8 * 1.25 + 6, first[0], 1e-8);
        assertEquals(8 * 1.25 * .50 + 6, second[0], 1e-8);
    }

    @Test void characterDamageUnaffectedByWeakAlternatingRound() {
        var guns = new WeaponState();
        guns.install(ALTERNATOR);
        guns.fire(false);
        guns.advance(1);
        guns.setPassives(Set.of(RunEconomy.Passive.SLOW_DRAW));
        var shot = guns.shoot(false, false, false, false, false);
        assertEquals(.8, shot.baseDamage(),1e-8);
        var field = field();
        var hit = target(field, new Object(), 20, -4, 6, 8);
        field.fire(shot, false, ORIGIN, ORIGIN, 0, null);
        field.update(.2, null);
        assertEquals(3.8, hit[0], 1e-8);
    }

    @Test void burstAndDelayedSplitShareCharacterDamageAcrossTheirBranches() {
        for (var mod : List.of(SHORT_BURST, DELAYED_SPLIT)) {
            var guns = new WeaponState();
            assertTrue(guns.install(mod));
            guns.setPassives(Set.of(RunEconomy.Passive.SLOW_DRAW));
            var shot = guns.shoot(false, false, false, false, false);
            var field = field();
            var hit = target(field, new Object(), 96, -30, 6, 60);
            field.fire(shot, false, ORIGIN, ORIGIN, 0, null);
            for (int i = 0; i < 30; i++) field.update(1.0 / 60, null);
            double weaponDamage = mod == SHORT_BURST ? 4 * 3 * .45 : 4;
            assertEquals(weaponDamage + 3, hit[0], 1e-8, mod.name());
        }
    }

    @Test void sniperConversionsAndSuperPierceApplyOnlyWeaponBonuses() {
        var guns = new WeaponState();
        guns.unlock(WeaponState.Profile.SNIPER);
        guns.select(WeaponState.Profile.SNIPER);
        guns.advance(.2);
        guns.install(SPLITTER);
        guns.install(SHRAPNEL);
        guns.setPassives(Set.of(RunEconomy.Passive.SLOW_DRAW));
        var converted = guns.shoot(false, false, false, false, false);
        var field = field();
        var first = target(field, new Object(), 20, -4, 6, 8);
        field.fire(converted, false, ORIGIN, ORIGIN, 0, null, true);
        field.update(.2, null);
        assertEquals(12 * 1.30 * 1.20 + 7, first[0], 1e-8);

        guns.advance(2);
        guns.install(SUPER_PIERCE);
        guns.install(FOCUS_HEAT);
        var piercing = guns.shoot(false, false, false, false, false);
        var second = target(field, new Object(), 64, -4, 6, 8);
        var third = target(field, new Object(), 108, -4, 6, 8);
        first[0] = 0;
        field.fire(piercing, false, ORIGIN, ORIGIN, 0, null, true);
        field.update(.3, null);
        for (var hit : List.of(first, second, third)) assertEquals(12 + 7, hit[0], 1e-8);
    }

    @Test void highDamageActionAddsCharacterDamageWithCappedVolleyBasis() {
        var w=new WeaponState();w.install(HEAT_LOCK);
        var shot=w.shoot(false,false,false,true,false);
        assertEquals(6.2,shot.baseDamage(),1e-8);
        var f=field();var hit=target(f,new Object(),40,-4,8,8);
        f.fire(shot,false,ORIGIN,ORIGIN,0,null);
        f.update(.2,null);
        assertEquals(6.2 + 1,hit[0],1e-8);
    }

    @Test void magneticHomingSteersWithinRangeAndResonanceStacksWithIt() {
        var f=field();
        var side=target(f,new Object(),75,20,6,8);
        fire(f,MAGNET_STORM,RESONANCE,WeaponState.Profile.PISTOL,false);
        assertEquals(3.6 + 1,side[0],1e-8);
        var far=field();var unreachable=target(far,new Object(),75,34,6,8);
        fire(far,MAGNET_STORM,null,WeaponState.Profile.PISTOL,false);
        assertEquals(0,unreachable[0]);
    }

    @Test void homingBeeAcquiresNearbyTargetsAndContinuesStraightAfterLosingOne() {
        var f=field();
        var close=new Object();
        target(f,close,-3,18,6,4);
        var onCourse=target(f,new Object(),-3,70,6,4);
        var offCourse=target(f,new Object(),39,-4,6,8);
        var shot=new ShotSpec(WeaponState.Profile.PISTOL,HOMING_BEE,null,1,440,false,true,false,1);
        f.fire(shot,false,ORIGIN,ORIGIN,0,null);
        f.update(.01,null);
        f.untrack(close);
        for(int i=0;i<60;i++) f.update(1./60,null);
        assertEquals(2,onCourse[0],1e-8);
        assertEquals(5,offCourse[0],1e-8);
    }

    @Test void magneticFieldPushesNearbyRegularEnemiesOncePerSecond() {
        var f=field();
        var room=new RoomNode(0,RoomKind.COMBAT,0,0,new RoomTemplate("field",RoomShape.RECTANGLE,
                32,24,List.of(),new RoomTemplate.Point(0,0),List.of()),new EnumMap<>(DoorSide.class));
        var arena=new ArenaGrid(room,List.of());
        var regular=new GrassEnemy(EnemyKind.SCOUT,false,new Point2D(24,0));
        var elite=new GrassEnemy(EnemyKind.SCOUT,true,new Point2D(-24,0));
        var outside=new GrassEnemy(EnemyKind.SCOUT,false,new Point2D(0,33));
        for(var enemy:List.of(regular,elite,outside)) {
            enemy.arrival=5;
            f.trackPrecise(enemy,enemy::hurtbox,damage->{});
        }
        f.updateMagneticField(.99,ORIGIN,null,true);
        regular.update(.01,arena,ORIGIN,ORIGIN,List.of());
        assertEquals(24,regular.feet.getX());
        f.updateMagneticField(.01,ORIGIN,null,true);
        for(var enemy:List.of(regular,elite,outside)) enemy.update(.01,arena,ORIGIN,ORIGIN,List.of());
        assertEquals(56,regular.feet.getX());
        assertEquals(-24,elite.feet.getX());
        assertEquals(65,outside.feet.getY());
    }

    @Test void queenMarkGuidesBeesForOneSecondAndPredatoryChecksHealthOnImpact() {
        var f=field();var marked=target(f,new Object(),26,-4,6,8);
        var mark=new ShotSpec(WeaponState.Profile.PISTOL,null,QUEEN_MARK,1,440,false);
        var bees=new ShotSpec(WeaponState.Profile.PISTOL,SWARM_VOLLEY,QUEEN_MARK,1,440,false);
        f.fire(mark,false,ORIGIN,ORIGIN,0,null);
        f.update(.1,null);
        f.fire(bees,false,ORIGIN,ORIGIN,Math.PI/2,null);
        f.update(.2,null);
        assertEquals(8.6,marked[0],1e-8);
        f.update(1,null);
        f.fire(bees,false,ORIGIN,ORIGIN,Math.PI/2,null);
        f.update(.2,null);
        assertEquals(8.6,marked[0],1e-8);

        var far=field();var distantMark=target(far,new Object(),38,-4,6,8);
        far.fire(mark,false,ORIGIN,ORIGIN,0,null);
        far.update(.1,null);
        far.fire(bees,false,ORIGIN,ORIGIN,Math.PI/2,null);
        for(int i=0;i<30;i++) far.update(1./60,null);
        assertEquals(5,distantMark[0],1e-8);

        var hunt=field();
        double[] total={0};
        hunt.trackHit(new Object(),()->new SolidBounds(65,12,5,4),()->total[0]==0,
                (damage,direction,critical)->{total[0]+=damage;return damage;});
        fire(hunt,SWARM_VOLLEY,PREDATORY,WeaponState.Profile.PISTOL,false);
        assertEquals(1.2,total[0],1e-8);
        fire(hunt,SWARM_VOLLEY,PREDATORY,WeaponState.Profile.PISTOL,false);
        assertEquals(2.4,total[0],1e-8);
    }

    @Test void onlyTheTrajectoryChoosesTracerColor() {
        var f=field();
        var pistol=WeaponState.Profile.PISTOL;
        f.fire(new ShotSpec(pistol,null,RESONANCE,1,440,false),false,ORIGIN,ORIGIN,0,null);
        assertSame(PixelFxLayer.strip("projectiles/bullet-tracer").image(),
                ((ImageView)f.layer.getChildren().getFirst()).getImage());
        for(var trajectory:List.of(HEAVY,SEEK,RAIL,TRACER,SWARM_VOLLEY)) {
            f.clearPellets();
            f.fire(new ShotSpec(pistol,trajectory,null,1,440,false),false,ORIGIN,ORIGIN,0,null);
            var expected=((ImageView)f.layer.getChildren().getFirst()).getImage();
            assertNotSame(PixelFxLayer.strip("projectiles/bullet-tracer").image(),expected);
            f.clearPellets();
            f.fire(new ShotSpec(pistol,trajectory,PREDATORY,1,440,false),false,ORIGIN,ORIGIN,0,null);
            assertTrue(f.layer.getChildren().stream().allMatch(v->((ImageView)v).getImage()==expected
                    || trajectory==SWARM_VOLLEY && ((ImageView)v).getImage()==AttachmentIcons.BEE));
        }
    }

    @Test void tracerDamageDoesNotStackAndOverheatStartsAfterTheSeventhHit() {
        var f=field();var hit=target(f,new Object(),30,-4,6,8);
        var tracer=new ShotSpec(WeaponState.Profile.PISTOL,TRACER,null,1,440,false);
        f.fire(tracer,false,ORIGIN,ORIGIN,0,null);
        f.update(.1,null);
        f.fire(tracer,false,ORIGIN,ORIGIN,0,null);
        f.update(.1,null);
        assertEquals(10,hit[0]);
        f.update(.9,null);
        assertEquals(10.4,hit[0],1e-8);
        f.update(1,null);
        assertEquals(10.4,hit[0],1e-8);

        var heat=field();
        var enemy=new Object();
        var streak=target(heat,enemy,30,-4,6,8);
        for(int i=0;i<7;i++) fire(heat,null,OVERHEAT_STRIKE,WeaponState.Profile.PISTOL,false);
        assertEquals(35,streak[0]);
        fire(heat,null,OVERHEAT_STRIKE,WeaponState.Profile.PISTOL,false);
        assertEquals(40.8,streak[0],1e-8);
        var guns = new WeaponState();
        guns.setPassives(Set.of(RunEconomy.Passive.SLOW_DRAW));
        var shot = guns.shoot(false, false, false, false, false);
        heat.fire(shot, false, ORIGIN, ORIGIN, 0, null);
        heat.update(.2, null);
        assertEquals(40.8 + 4.8 + 3, streak[0], 1e-8);
        heat.damageOwner(enemy, 3);
        assertEquals(40.8 + 4.8 + 3 + 3, streak[0], 1e-8);
    }
}
