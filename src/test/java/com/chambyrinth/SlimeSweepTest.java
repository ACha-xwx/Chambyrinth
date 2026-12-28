package com.chambyrinth;

import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class SlimeSweepTest {
    @Test void fromEveryOrientationTheCueCoversTheDangerAndLeavesTheRefugeClear() throws Exception {
        try { Platform.startup(()->{}); } catch(IllegalStateException alreadyRunning) {}
        var check=new FutureTask<Void>(()->{
            var canvas=new Canvas(480,480);
            var g=canvas.getGraphicsContext2D();
            var view=new SlimeSweepView();
            var params=new SnapshotParameters();
            params.setFill(Color.TRANSPARENT);
            g.translate(240,240);
            for(int angle:new int[]{0,43,93,175,226,277,322}) {
                var axis=SlimeEncounter.rotate(new Point2D(1,0),angle);
                g.clearRect(-240,-240,480,480);
                view.draw(g,axis,-SlimeEncounter.SWEEP_WARNING,SlimeEncounter.SWEEP_WARNING);
                var pixels=canvas.snapshot(params,null).getPixelReader();
                int bright=0;
                for(int x=-200;x<=200;x+=3) for(int y=-200;y<=200;y+=3) {
                    double r=Math.hypot(x,y), alpha=pixels.getColor(240+x,240+y).getOpacity();
                    if(r<24 || r>222) assertEquals(0,alpha);
                    if(r>=32 && r<=213 && axis.dotProduct(x,y)<-3) assertEquals(0,alpha);
                    if(r>=32 && r<=213 && axis.dotProduct(x,y)>3) {
                        assertTrue(alpha>.22,"no marker at "+x+","+y+" angle "+angle);
                        if(alpha>.55) bright++;
                    }
                }
                assertTrue(bright>50,"directional markings missing");
            }
            return null;
        });
        Platform.runLater(check);
        check.get(10,TimeUnit.SECONDS);
    }

    private static final class Hits implements SlimeEncounter.Events {
        final ReflectShield shield=new ReflectShield();
        int damage;
        Point2D parriedAt;
        public void hurt(int hp) { damage+=hp; }
        public void energy() {}
        public void reflected(Point2D at, ReflectShield.ContactResult result) { parriedAt=at; }
        public ReflectShield reflector() { return shield; }
    }

    @Test void sweepCanBeParriedAtTheShieldArcBeforeReachingThePlayer() {
        for (double offset : new double[]{-.25, -.02, .02}) {
            var boss=new SlimeEncounter(1831);
            var hits=new Hits();
            for (int defeated=0;defeated<2;defeated++) {
                boss.damage(SlimeEncounterTest.live(boss),999);
                for (int frame=0;frame<90;frame++) boss.update(1./60,Point2D.ZERO,hits);
            }
            for (int frame=0;frame<400 && boss.move!=SlimeEncounter.Move.SWEEP;frame++)
                boss.update(1./60,Point2D.ZERO,hits);
            assertEquals(SlimeEncounter.Move.SWEEP,boss.move);
            Point2D feet=boss.sweepAxis.multiply(158);
            Point2D chest=feet.add(0,-10);
            double arcPosition=chest.dotProduct(boss.sweepAxis)-ReflectShield.RADIUS;
            double arcTime=boss.warning+arcPosition / SlimeEncounter.sweepPosition(SlimeEncounter.SWEEP_DURATION)
                    * SlimeEncounter.SWEEP_DURATION;
            double raiseTime=arcTime+offset;
            double dt=1./120;
            while (boss.time<raiseTime) boss.update(dt,feet,hits);
            assertTrue(hits.shield.start(boss.sweepAxis.multiply(-1),false));
            while (boss.move==SlimeEncounter.Move.SWEEP) {
                boss.update(dt,feet,hits);
                hits.shield.advance(dt);
            }
            boolean parried = offset == -.02;
            assertEquals(parried ? 0 : 2,hits.damage);
            if (!parried) assertNull(hits.parriedAt);
            else {
                assertNotNull(hits.parriedAt);
                assertEquals(ReflectShield.RADIUS,chest.distance(hits.parriedAt),1e-8);
            }
        }
    }

    @Test void onlyTheAdvancingBeamCanHurtAfterTheEntireWindup() {
        for(double distance:new double[]{-158,0,158}) {
            var boss=new SlimeEncounter(1831);
            var hits=new Hits();
            for(int i=0;i<2;i++) {
                boss.damage(SlimeEncounterTest.live(boss),999);
                for(int j=0;j<90;j++) boss.update(1./60,Point2D.ZERO,hits);
            }
            for(int j=0;j<400 && boss.move!=SlimeEncounter.Move.SWEEP;j++) boss.update(1./60,Point2D.ZERO,hits);
            assertEquals(SlimeEncounter.Move.SWEEP,boss.move);
            assertTrue(boss.warning>=1);
            Point2D position=boss.sweepAxis.multiply(distance);
            while(boss.time<boss.warning+.3) boss.update(1./120,position,hits);
            assertEquals(0,hits.damage,"late sector hit before front arrived");
            while(boss.move==SlimeEncounter.Move.SWEEP) boss.update(1./120,position,hits);
            assertEquals(distance>0?2:0,hits.damage);
            for(int j=0;j<300 && boss.move!=SlimeEncounter.Move.SWEEP;j++) boss.update(1./120,position,hits);
            assertEquals(SlimeEncounter.Move.SWEEP,boss.move);
            assertTrue(boss.time<.02 && boss.warning>=1,"opposite half gets its own windup");
            while(boss.move==SlimeEncounter.Move.SWEEP) boss.update(1./120,position,hits);
            assertEquals(distance==0?0:2,hits.damage,"each off-centre position belongs to precisely one half");
        }
    }
}
