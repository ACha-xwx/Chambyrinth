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
        var above = target(field, new Object(), 160, -27, 4, 4);
        var center = target(field, new Object(), 160, -2, 4, 4);
        var below = target(field, new Object(), 160, 23, 4, 4);
        var spec = ShotSpec.plain(WeaponState.Profile.SNIPER);

        field.fire(spec, false, ORIGIN, ORIGIN, 0, null, false);
        field.fire(spec, false, ORIGIN, ORIGIN, 0, null, false);
        field.update(.32, null);
        assertEquals(12, above[0], 1e-8);
        assertEquals(12, below[0], 1e-8);
        assertEquals(0, center[0]);

        field.fire(spec, false, ORIGIN, ORIGIN, 0, null, true);
        field.update(.32, null);
        assertEquals(12, center[0], 1e-8);
        assertEquals(12, above[0], 1e-8);
        assertEquals(12, below[0], 1e-8);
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
        var expectedDamage = List.of(12.0, 24.0, 15.6).iterator();
        for (var shot : List.of(normalShot, normalShot, splitModShot)) {
            field.fire(shot, false, ORIGIN, ORIGIN, 0, null, true);
            field.update(.10, null);
            remaining -= expectedDamage.next();
            assertEquals(remaining, boss.total(), 1e-8);
        }
        assertEquals(List.of(10.0, 10.0, 10.0), refunds);
    }

    @Test void rapidFireSpreadsToEitherSideOfTheAimAndDealsTwoDamagePerHit() {
        var rolls = List.of(.1, .99, .9, .99).iterator();
        var f = new ShotField(List.of(), new Random() {
            @Override public double nextDouble() { return rolls.next(); }
        });
        var aboveAim = target(f, new Object(), 96, -6, 8, 3);
        var belowAim = target(f, new Object(), 96, 3, 8, 3);
        f.fire(WeaponState.Profile.SMG, false, ORIGIN, ORIGIN, 0, null);
        f.fire(WeaponState.Profile.SMG, false, ORIGIN, ORIGIN, 0, null);
        for (int i = 0; i < 20; i++) f.update(1.0 / 60, null);
        assertEquals(2, aboveAim[0]);
        assertEquals(2, belowAim[0]);
    }
    @Test void splitVolleyCapsAtFifteenAndCloseHitCanOnlyProcOnce() {
        var f=field();var hit=target(f,new Object(),25,-100,8,200);
        var s=new ShotSpec(WeaponState.Profile.SHOTGUN,SPLITTER,FUSE,1,440,false);
        f.fire(s,false,ORIGIN,ORIGIN,0,null);
        assertEquals(15,f.layer.getChildren().size());
        for(int i=0;i<30;i++) f.update(1./60,null);
        assertEquals(5.5,hit[0],1e-8);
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
            assertEquals(12 * (1.20 + shotBonus) * 1.20, hit[0], 1e-8, mod.name());
            assertFalse(field.layer.getChildren().stream().anyMatch(node ->
                    node instanceof ImageView image && image.getImage() == tracer), mod.name());
        }

        var field = field(new SolidBounds(45, -20, 4, 40));
        var hit = target(field, new Object(), -25, -4, 4, 8);
        var spec = new ShotSpec(sniper, RICOCHET, WALL_CATALYST, 1, 440, false);
        field.fire(spec, false, ORIGIN, ORIGIN, 0, null, true);
        var tracer = ((ImageView) field.layer.getChildren().getFirst()).getImage();
        field.update(.35, null);
        assertEquals(12 * .70 * 1.25, hit[0], 1e-8);
        assertFalse(field.layer.getChildren().stream().anyMatch(node ->
                node instanceof ImageView image && image.getImage() == tracer));
    }

    @Test void sniperTracerIsAnchoredAtTheBarrelTipInBothDirections() {
        var sniper = WeaponState.Profile.SNIPER;
        var gun = new HeldWeapon();
        gun.equip(new PixelArt().weapon(sniper), sniper, 1);
        var grip = new Point2D(36.5, 37.5);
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

        assertEquals(892, boss.total());
        assertEquals(2, Arrays.stream(bar.chips).filter(SlimeMeterMotion.Chip::visible).count());
        assertEquals(896, bar.chips[0].left);
        assertEquals(900, bar.chips[0].right);
        assertSame(bar.chips[1], bar.activeBurst());
        assertEquals(892, bar.chips[1].left);
        assertEquals(896, bar.chips[1].right);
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
        assertEquals(2.8,hit[0],1e-8);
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
        assertEquals(4,a[0]);assertEquals(0,b[0]);assertEquals(2,c[0],1e-8);assertEquals(0,d[0]);
    }
    @Test void superconductingPierceCarriesFullDamageThroughEveryTarget() {
        var f=field();
        var a=target(f,new Object(),18,-4,12,8);
        var b=target(f,new Object(),38,-4,12,8);
        var c=target(f,new Object(),58,-4,12,8);
        var d=target(f,new Object(),78,-4,12,8);
        fire(f,SUPER_PIERCE,null,WeaponState.Profile.PISTOL,false);
        assertEquals(4,a[0]);assertEquals(4,b[0],1e-8);assertEquals(4,c[0],1e-8);assertEquals(4,d[0],1e-8);
        fire(f,LONG_BARREL,null,WeaponState.Profile.PISTOL,false);
        assertEquals(8,a[0]);assertEquals(6,b[0],1e-8);assertEquals(5,c[0]);assertEquals(4.4,d[0],1e-8);
        assertEquals(Integer.MAX_VALUE,new ShotSpec(WeaponState.Profile.PISTOL,SUPER_PIERCE,null,1,440,false)
                .penetrations());
    }
    @Test void doubleBounceRetainsRangeAndReducesDamageAtEachWall() {
        var f=field(new SolidBounds(45,0,4,50),new SolidBounds(-45,60,90,4));
        var hit=target(f,new Object(),18,46,4,8);
        f.fire(new ShotSpec(WeaponState.Profile.PISTOL,DOUBLE_BOUNCE,null,1,440,false),
                false,ORIGIN,ORIGIN,Math.PI/4,null);
        for(int i=0;i<60;i++) f.update(1./60,null);
        assertEquals(1,hit[0],1e-8);
        var shortRange=field(new SolidBounds(45,-20,4,40),new SolidBounds(-45,-20,4,40));
        var tooFar=target(shortRange,new Object(),120,-4,4,8);
        fire(shortRange,DOUBLE_BOUNCE,null,WeaponState.Profile.PISTOL,false);
        assertEquals(0,tooFar[0]);
        var enemyBounce=field();
        var first=target(enemyBounce,new Object(),24,-4,6,8);
        var behind=target(enemyBounce,new Object(),-20,-4,6,8);
        fire(enemyBounce,RICOCHET,null,WeaponState.Profile.PISTOL,false);
        assertEquals(4,first[0],1e-8);
        assertEquals(2.8,behind[0],1e-8);
    }
    @Test void scatterComboAddsOnceForEachAdditionalShotgunPelletOnTheSameTarget() {
        var f=field();
        var hit=target(f,new Object(),20,-40,20,80);
        fire(f,null,SCATTER_COMBO,WeaponState.Profile.SHOTGUN,false);
        assertEquals(7,hit[0],1e-8);
        var pistol=field();var single=target(pistol,new Object(),20,-4,12,8);
        fire(pistol,null,SCATTER_COMBO,WeaponState.Profile.PISTOL,false);
        assertEquals(4,single[0],1e-8);
    }
    @Test void overloadDischargeIsOneImpactProcAndStaysInsideVolleyDamageLimit() {
        var f=field();
        var primary=target(f,new Object(),18,-4,12,8);
        var a=target(f,new Object(),32,-12,6,6);
        var b=target(f,new Object(),32,8,6,6);
        var c=target(f,new Object(),42,-2,6,6);
        var d=target(f,new Object(),52,-2,6,6);
        fire(f,null,ARC_BURST,WeaponState.Profile.PISTOL,false);
        assertEquals(4,primary[0]);
        assertEquals(3.4*.5/1.4,a[0],1e-8);assertEquals(a[0],b[0],1e-8);
        assertEquals(3.4*.2/1.4,c[0],1e-8);assertEquals(c[0],d[0],1e-8);
    }
    @Test void fireBurstDamagesPrimaryAndVisibleNeighborsOnlyOncePerMainPellet() {
        var f=field(new SolidBounds(26,7,10,8));
        var primary=target(f,new Object(),18,-4,12,8);
        var close=target(f,new Object(),36,-8,8,8);
        var blocked=target(f,new Object(),34,14,8,8);
        fire(f,FIRE_BURST,null,WeaponState.Profile.PISTOL,false);
        assertEquals(4.8,primary[0],1e-8);assertEquals(.8,close[0],1e-8);
        assertEquals(0,blocked[0]);
    }
    @Test void shotgunSwarmVolleyAddsExactlyThreeSmallProjectilesPerTrigger() {
        var spec=new ShotSpec(WeaponState.Profile.SHOTGUN,SWARM_VOLLEY,null,1,440,false);
        assertEquals(8,spec.projectiles());
        var f=field();
        f.fire(spec,false,ORIGIN,ORIGIN,0,null);
        assertEquals(8,f.layer.getChildren().size());
        var tracer=PixelFxLayer.strip("projectiles/bullet-tracer");
        var bees=f.layer.getChildren().stream().filter(ImageView.class::isInstance).map(ImageView.class::cast)
                .filter(v->v.getFitWidth()==tracer.frames()[0].getWidth()*.5*.75).count();
        assertEquals(3,bees);
    }
    @Test void expandedRangeAndBoreRemainExplicitInTheShotSnapshot() {
        assertEquals(192,new ShotSpec(WeaponState.Profile.PISTOL,LONG_BARREL,null,1,440,false).range(),1e-8);
        assertEquals(249.6,new ShotSpec(WeaponState.Profile.PISTOL,RAIL,null,1,440,false).range(),1e-8);
        assertEquals(1.15,new ShotSpec(WeaponState.Profile.PISTOL,MAGNET_NOZZLE,null,1,440,false).radius(),1e-8);
        assertEquals(1.5,new ShotSpec(WeaponState.Profile.PISTOL,null,PRECISION,1,440,false).radius(),1e-8);
    }
    @Test void seekIsLimitedAndHonorsCoverAndFocusAltersRange() {
        var f=field();
        var angled=target(f,new Object(),26,6,4,4);
        fire(f,SEEK,null,WeaponState.Profile.PISTOL,false);assertEquals(4,angled[0]);
        var distant=field();var beyond=target(distant,new Object(),32,6,4,4);
        fire(distant,SEEK,null,WeaponState.Profile.PISTOL,false);assertEquals(0,beyond[0]);
        var covered=field(new SolidBounds(13,3,5,4));
        var hidden=target(covered,new Object(),26,6,4,4);
        fire(covered,SEEK,null,WeaponState.Profile.PISTOL,false);assertEquals(0,hidden[0]);
        var far=field();var focus=target(far,new Object(),150,-4,6,8);
        fire(far,null,PRECISION,WeaponState.Profile.PISTOL,false);assertEquals(5.2,focus[0],1e-8);
        var close=field();var near=target(close,new Object(),24,1.3,5,5);
        fire(close,null,PRECISION,WeaponState.Profile.PISTOL,false);assertEquals(2.4,near[0],1e-8);
        var spread=new ShotSpec(WeaponState.Profile.SHOTGUN,FOCUS,null,1,440,false);
        assertEquals(144,spread.range(),1e-8);
        assertEquals(11.25,spread.direction(4,0));
    }
    @Test void heavyBulletExpandsSweptHitAndThirdHitTriggers() {
        var normal=field();var clip=target(normal,new Object(),20,1.2,8,5);
        fire(normal,null,null,WeaponState.Profile.PISTOL,false);assertEquals(0,clip[0]);
        var heavy=field();var heavyClip=target(heavy,new Object(),20,1.2,8,5);
        fire(heavy,HEAVY,THIRD,WeaponState.Profile.PISTOL,true);assertEquals(5,heavyClip[0]);
    }
    @Test void coilAndProximityBlastRespectCover() {
        var f=field(new SolidBounds(28,4,20,2));
        var primary=target(f,new Object(),30,-2,4,4);
        var hidden=target(f,new Object(),35,9,4,4);
        var close=target(f,new Object(),36,-10,4,4);
        var further=target(f,new Object(),41,-14,4,4);
        fire(f,null,COIL,WeaponState.Profile.PISTOL,false);
        assertEquals(4,primary[0]);assertEquals(0,hidden[0]);
        assertEquals(1,close[0],1e-8);assertEquals(0,further[0]);
        fire(f,null,FUSE,WeaponState.Profile.PISTOL,false);
        assertEquals(8.4,primary[0],1e-8);assertEquals(0,hidden[0]);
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
        assertEquals(4,primary[0]);
        assertEquals(2.4,receiver[0],1e-8);
        assertEquals(0,beyond[0]);
    }

    @Test void shrapnelTracksNearbyTargetsWithoutTrackingItsSource() {
        var f=field();
        var primary=target(f,new Object(),40,-2,4,4);
        var nearby=target(f,new Object(),43,18,4,4);
        var outside=target(f,new Object(),45,35,4,4);
        fire(f,MAGNET_STORM,SHRAPNEL,WeaponState.Profile.PISTOL,false);
        assertEquals(3.6,primary[0],1e-8);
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
        assertEquals(4.8,primary[0],1e-8);
        assertEquals(1.8,fragmentHit[0],1e-8);
        assertEquals(.8,splash[0],1e-8);

        var tracer=field();
        var ignited=target(tracer,new Object(),68,-6,6,6);
        target(tracer,new Object(),20,-2,4,4);
        fire(tracer,TRACER,SHRAPNEL,WeaponState.Profile.PISTOL,false);
        assertEquals(2.4,ignited[0],1e-8);
        tracer.update(1,null);
        assertEquals(2.8,ignited[0],1e-8);
    }

    @Test void highDamageActionDeliversSixPointFourWithCappedVolleyBasis() {
        var w=new WeaponState();w.install(HEAT_LOCK);
        var shot=w.shoot(false,false,false,true,false);
        assertEquals(5.4,shot.baseDamage(),1e-8);
        var f=field();var hit=target(f,new Object(),40,-4,8,8);
        f.fire(shot,false,ORIGIN,ORIGIN,0,null);
        f.update(.2,null);
        assertEquals(6.4,hit[0],1e-8);
    }

    @Test void magneticHomingSteersWithinRangeAndResonanceStacksWithIt() {
        var f=field();
        var side=target(f,new Object(),75,20,6,8);
        fire(f,MAGNET_STORM,RESONANCE,WeaponState.Profile.PISTOL,false);
        assertEquals(3.24,side[0],1e-8);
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
        assertEquals(4,offCourse[0],1e-8);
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
        assertEquals(7.6,marked[0],1e-8);
        f.update(1,null);
        f.fire(bees,false,ORIGIN,ORIGIN,Math.PI/2,null);
        f.update(.2,null);
        assertEquals(7.6,marked[0],1e-8);

        var far=field();var distantMark=target(far,new Object(),38,-4,6,8);
        far.fire(mark,false,ORIGIN,ORIGIN,0,null);
        far.update(.1,null);
        far.fire(bees,false,ORIGIN,ORIGIN,Math.PI/2,null);
        for(int i=0;i<30;i++) far.update(1./60,null);
        assertEquals(4,distantMark[0],1e-8);

        var hunt=field();
        double[] total={0};
        hunt.trackHit(new Object(),()->new SolidBounds(65,12,5,4),()->total[0]==0,
                (damage,direction,critical)->{total[0]+=damage;return damage;});
        fire(hunt,SWARM_VOLLEY,PREDATORY,WeaponState.Profile.PISTOL,false);
        assertEquals(1.44,total[0],1e-8);
        fire(hunt,SWARM_VOLLEY,PREDATORY,WeaponState.Profile.PISTOL,false);
        assertEquals(2.64,total[0],1e-8);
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
            assertTrue(f.layer.getChildren().stream().allMatch(v->((ImageView)v).getImage()==expected));
        }
    }

    @Test void tracerDamageDoesNotStackAndOverheatStartsAfterTheSeventhHit() {
        var f=field();var hit=target(f,new Object(),30,-4,6,8);
        var tracer=new ShotSpec(WeaponState.Profile.PISTOL,TRACER,null,1,440,false);
        f.fire(tracer,false,ORIGIN,ORIGIN,0,null);
        f.update(.1,null);
        f.fire(tracer,false,ORIGIN,ORIGIN,0,null);
        f.update(.1,null);
        assertEquals(8,hit[0]);
        f.update(.9,null);
        assertEquals(8.4,hit[0],1e-8);
        f.update(1,null);
        assertEquals(8.4,hit[0],1e-8);

        var heat=field();var streak=target(heat,new Object(),30,-4,6,8);
        for(int i=0;i<7;i++) fire(heat,null,OVERHEAT_STRIKE,WeaponState.Profile.PISTOL,false);
        assertEquals(28,streak[0]);
        fire(heat,null,OVERHEAT_STRIKE,WeaponState.Profile.PISTOL,false);
        assertEquals(32.8,streak[0],1e-8);
    }
}
