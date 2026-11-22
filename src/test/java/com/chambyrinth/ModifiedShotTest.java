package com.chambyrinth;

import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.image.ImageView;
import org.junit.jupiter.api.*;
import java.util.*;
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
    @Test void splitVolleyCapsAtFifteenAndCloseHitCanOnlyProcOnce() {
        var f=field();var hit=target(f,new Object(),25,-100,8,200);
        var s=new ShotSpec(WeaponState.Profile.SHOTGUN,SPLITTER,FUSE,1,440,false);
        f.fire(s,false,ORIGIN,ORIGIN,0,null);
        assertEquals(15,f.layer.getChildren().size());
        for(int i=0;i<30;i++) f.update(1./60,null);
        assertEquals(6,hit[0],1e-8);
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
        fire(f,RICOCHET,WALL_CATALYST,WeaponState.Profile.PISTOL,false);
        assertEquals(3.8,hit[0],1e-8);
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
        assertEquals(4,a[0]);assertEquals(0,b[0]);assertEquals(1.4,c[0],1e-8);assertEquals(0,d[0]);
    }
    @Test void superPierceHitsAtMostThreeDistinctTargetsWithinOneVolleyBudget() {
        var f=field();
        var a=target(f,new Object(),18,-4,12,8);
        var b=target(f,new Object(),38,-4,12,8);
        var c=target(f,new Object(),58,-4,12,8);
        var d=target(f,new Object(),78,-4,12,8);
        fire(f,SUPER_PIERCE,null,WeaponState.Profile.PISTOL,false);
        assertEquals(4,a[0]);assertEquals(2,b[0]);assertEquals(1.4,c[0],1e-8);assertEquals(0,d[0]);
    }
    @Test void doubleBounceRetainsRangeAndReducesDamageAtEachWall() {
        var f=field(new SolidBounds(45,0,4,50),new SolidBounds(-45,60,90,4));
        var hit=target(f,new Object(),18,46,4,8);
        f.fire(new ShotSpec(WeaponState.Profile.PISTOL,DOUBLE_BOUNCE,null,1,440,false),
                false,ORIGIN,ORIGIN,Math.PI/4,null);
        for(int i=0;i<60;i++) f.update(1./60,null);
        assertEquals(1.44,hit[0],1e-8);
        var shortRange=field(new SolidBounds(45,-20,4,40),new SolidBounds(-45,-20,4,40));
        var tooFar=target(shortRange,new Object(),120,-4,4,8);
        fire(shortRange,DOUBLE_BOUNCE,null,WeaponState.Profile.PISTOL,false);
        assertEquals(0,tooFar[0]);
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
        assertEquals(4,primary[0]);assertEquals(.8,a[0],1e-8);assertEquals(.8,b[0],1e-8);
        assertEquals(.8,c[0],1e-8);assertEquals(0,d[0]);
    }
    @Test void fireBurstDamagesPrimaryAndVisibleNeighborsOnlyOncePerMainPellet() {
        var f=field(new SolidBounds(26,7,10,8));
        var primary=target(f,new Object(),18,-4,12,8);
        var close=target(f,new Object(),36,-8,8,8);
        var blocked=target(f,new Object(),34,14,8,8);
        fire(f,FIRE_BURST,null,WeaponState.Profile.PISTOL,false);
        assertEquals(5.2,primary[0],1e-8);assertEquals(1.2,close[0],1e-8);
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
        assertEquals(249.6,new ShotSpec(WeaponState.Profile.PISTOL,LONG_BARREL,null,1,440,false).range(),1e-8);
        assertEquals(211.2,new ShotSpec(WeaponState.Profile.PISTOL,RAIL,null,1,440,false).range(),1e-8);
        assertEquals(1.15,new ShotSpec(WeaponState.Profile.PISTOL,MAGNET_NOZZLE,null,1,440,false).radius(),1e-8);
    }
    @Test void seekIsLimitedAndHonorsCoverAndFocusAltersRange() {
        var f=field();
        var angled=target(f,new Object(),75,12,8,4);
        fire(f,SEEK,null,WeaponState.Profile.PISTOL,false);assertEquals(4,angled[0]);
        var far=field();var focus=target(far,new Object(),150,-4,6,8);
        fire(far,null,PRECISION,WeaponState.Profile.PISTOL,false);assertEquals(4.6,focus[0],1e-8);
        var spread=new ShotSpec(WeaponState.Profile.SHOTGUN,FOCUS,null,1,440,false);
        assertEquals(120,spread.range(),1e-8);
        assertEquals(11.25,spread.direction(4,0));
    }
    @Test void heavyBulletExpandsSweptHitAndThirdHitTriggers() {
        var normal=field();var clip=target(normal,new Object(),20,1.2,8,5);
        fire(normal,null,null,WeaponState.Profile.PISTOL,false);assertEquals(0,clip[0]);
        var heavy=field();var heavyClip=target(heavy,new Object(),20,1.2,8,5);
        fire(heavy,HEAVY,THIRD,WeaponState.Profile.PISTOL,true);assertEquals(5,heavyClip[0]);
    }
    @Test void splashAndArcOnlyHitVisibleOtherTargetsInTheirRadii() {
        for(var effect:List.of(COIL,SHRAPNEL)) {
            var f=field(new SolidBounds(28,4,20,2));
            var primary=target(f,new Object(),30,-2,4,4);
            var hidden=target(f,new Object(),35,9,4,4);
            var close=target(f,new Object(),36,-10,4,4);
            var further=target(f,new Object(),41,-14,4,4);
            fire(f,null,effect,WeaponState.Profile.PISTOL,false);
            assertEquals(4,primary[0]);assertEquals(0,hidden[0]);
            assertEquals(effect==COIL?1:.6,close[0],1e-8);
            assertEquals(effect==COIL?0:.6,further[0],1e-8);
        }
    }
}
