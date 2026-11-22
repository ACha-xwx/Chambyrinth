package com.chambyrinth;

import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;

class SlamImpactTest {
    private static final double DT=1./120;
    private static final Point2D PLAYER=new Point2D(40,90);

    private static class Landings implements SlimeEncounter.Events {
        final ArrayList<Double> times=new ArrayList<>();
        final ArrayList<Point2D> places=new ArrayList<>();
        final ReflectShield shield=new ReflectShield();
        double clock;
        public void slamLanded(Point2D at) { times.add(clock);places.add(at); }
        public void hurt(int damage) {}
        public void energy() {}
        public ReflectShield reflector() { return shield; }
        void tick(SlimeEncounter boss,Point2D position) {
            clock+=DT;
            boss.update(DT,position,this);
        }
    }

    @Test void normalSlamKicksUpEarthOnlyOnLanding() {
        var boss=new SlimeEncounter(5);
        var observed=new Landings();
        for(int i=0;i<2400 && boss.move!=SlimeEncounter.Move.SLAM;i++) observed.tick(boss,PLAYER);
        assertEquals(SlimeEncounter.Move.SLAM,boss.move);
        Point2D mark=boss.mark;
        var dodge=PLAYER.add(90,0);
        double warned=observed.clock+boss.warning;
        while(observed.clock<warned+.45) observed.tick(boss,dodge);
        assertTrue(boss.attacker.lift>0);
        assertTrue(observed.times.isEmpty());
        for(int i=0;i<120;i++) observed.tick(boss,dodge);
        assertEquals(java.util.List.of(mark),observed.places);
        assertEquals(warned+SlimeEncounter.SLAM_FLIGHT,observed.times.getFirst(),DT*1.01);
    }

    @Test void giantRetargetsEachJumpAndTriggersExactlyThreeImpactsAtTwelveTenths() {
        var boss=new SlimeEncounter(8);
        var observed=new Landings();
        for(int i=0;i<3000 && boss.alive>1;i++) {
            var victim=boss.bodies.stream().filter(SlimeEncounter.Body::alive).findFirst().orElseThrow();
            boss.damage(victim,12);
            observed.tick(boss,PLAYER);
        }
        assertEquals(1,boss.alive);
        for(int i=0;i<15000 && boss.move!=SlimeEncounter.Move.SLAM;i++) observed.tick(boss,PLAYER);
        assertEquals(SlimeEncounter.Move.SLAM,boss.move);
        observed.times.clear();observed.places.clear();
        for(int i=0;i<1000 && boss.move==SlimeEncounter.Move.SLAM;i++) {
            observed.tick(boss,PLAYER.add(20*observed.places.size(),0));
        }
        assertEquals(java.util.List.of(PLAYER,PLAYER.add(20,0),PLAYER.add(40,0)),observed.places);
        for(int i=1;i<3;i++) assertEquals(1.2,observed.times.get(i)-observed.times.get(i-1),DT*1.01);
    }
}
