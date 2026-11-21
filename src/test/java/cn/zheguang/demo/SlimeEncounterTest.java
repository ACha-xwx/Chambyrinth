package cn.zheguang.demo;

import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;
import java.util.EnumSet;
import static org.junit.jupiter.api.Assertions.*;

class SlimeEncounterTest {
    private static final Point2D PLAYER = new Point2D(0,105);
    private static final class Recorder implements SlimeEncounter.Events {
        int energy, hurt;
        public void hurt(int amount) { hurt+=amount; }
        public void energy() { energy++; }
        final ReflectShield shield=new ReflectShield();
        public ReflectShield reflector() {return shield;}
    }
    private static void advance(SlimeEncounter e, Recorder r, int ticks, Point2D player) {
        for(int i=0;i<ticks;i++)e.update(1./60,player,r);
    }

    @Test void halfHealthIsAOneTimeIndividualGateAndSameTickDeathsSkipCross() {
        var e=new SlimeEncounter();
        var r=new Recorder();
        var blue=e.bodies.get(0);var violet=e.bodies.get(1);var orange=e.bodies.get(2);
        blue.damage(300);blue.damage(12);violet.damage(300);
        assertEquals(60,blue.hp);assertEquals(65,violet.hp);assertEquals(150,orange.hp);
        advance(e,r,31,PLAYER); blue.damage(900); violet.damage(900);
        e.update(1./60,PLAYER,r);
        assertEquals(SlimeEncounter.Formation.GIANT,e.formation);
        assertEquals(150,e.total());
        assertFalse(orange.enraged);
        assertNotNull(e.orb);
        assertTrue(e.settling>1);
        assertTrue(e.orb.distance(PLAYER)<=32 && e.orb.distance(PLAYER)>16);
        advance(e,r,2,e.orb);assertEquals(1,r.energy);
        advance(e,r,75,PLAYER);
        assertEquals(3.375,e.scale(orange),1e-9);
        assertTrue(orange.feet.distance(PLAYER)>36);
        orange.damage(999);advance(e,r,31,PLAYER);orange.damage(999);e.update(.016,PLAYER,r);
        assertTrue(e.formation==SlimeEncounter.Formation.CLEARED);
        assertTrue(e.bolts.isEmpty());
    }

    @Test void enlargedStackExposesEachLayerAndGiantLandsClearOfPlayer() {
        var e=new SlimeEncounter();var r=new Recorder();
        for(var layer:e.bodies) {
            SolidBounds box=e.box(layer);
            assertEquals(55,box.width(),1e-9);
            double y=box.y()+box.height()/2;
            var struck=e.bodies.stream().filter(b->e.box(b).hit(-100,y,200,0)<=1).toList();
            assertEquals(java.util.List.of(layer),struck);
        }
        Point2D player=new Point2D(0,-94); // within the giant's silhouette at the nominal landing
        e.bodies.get(0).kill();e.bodies.get(1).kill();
        e.update(1./60,player,r);
        var survivor=e.bodies.get(2);
        assertEquals(2.5,e.scale(survivor));
        advance(e,r,75,player);
        var box=e.box(survivor);
        assertEquals(74.25,box.width(),1e-9);
        assertEquals(67.5,box.height(),1e-9);
        assertFalse(box.overlaps(new SolidBounds(player.getX()-10,player.getY()-18,20,18)));
    }

    @Test void stackAndSplitOfferACompleteIndependentRound() {
        var e=new SlimeEncounter();var r=new Recorder();
        var seen=EnumSet.noneOf(SlimeEncounter.Move.class);
        boolean split=false;
        for(int i=0;i<2000;i++) {
            e.update(1./60,PLAYER,r);
            split|=e.formation==SlimeEncounter.Formation.SPLIT;
            if(split)seen.add(e.move);
            if(e.cycle==1)break;
        }
        assertEquals(1,e.cycle);
        assertTrue(seen.containsAll(EnumSet.of(SlimeEncounter.Move.SLAM,SlimeEncounter.Move.FAN,SlimeEncounter.Move.CHARGE)));
    }

    @Test void standingInTheOverlappingRingGapsNeedsNoDashOrShield() {
        var e=new SlimeEncounter();var r=new Recorder();
        Point2D p=new Point2D(0,121);
        while(e.move!=SlimeEncounter.Move.RINGS)e.update(1./60,p,r);
        // Walk right-to-left within the first gap toward the shared sector.
        Point2D target=SlimeEncounter.rotate(e.aim,22.5).multiply(119);
        for(int i=0;i<160;i++){
            Point2D d=target.subtract(p);
            p=p.add(d.normalize().multiply(Math.min(d.magnitude(),144./60)));
            e.update(1./60,p,r);
        }
        assertEquals(0,r.hurt);
    }

    @Test void ringVolleyHasMoreProjectilesWhileKeepingTheSharedEscapeGap() {
        var e=new SlimeEncounter();var r=new Recorder();
        while(e.move!=SlimeEncounter.Move.RINGS)e.update(1./60,PLAYER,r);
        while(e.pulseCount==0)e.update(1./60,PLAYER,r);
        assertEquals(37,e.bolts.size());
        assertTrue(e.bolts.stream().allMatch(b->Math.abs(b.velocity.magnitude()-136)<1e-9));
        assertEquals(0,r.hurt);
    }

    @Test void diagonalLanesCanBeWalkedOutAfterTheyLock() {
        var e=new SlimeEncounter();var r=new Recorder();
        var red=e.bodies.get(0);red.damage(900);advance(e,r,31,PLAYER);red.damage(900);
        Point2D p=new Point2D(0,23);
        while(e.move!=SlimeEncounter.Move.CROSS)e.update(1./60,p,r);
        Point2D waypoint=new Point2D(-80,89);
        for(int i=0;i<165;i++){
            Point2D d=waypoint.subtract(p);p=p.add(d.normalize().multiply(Math.min(144./60,d.magnitude())));
            e.update(1./60,p,r);
        }
        assertEquals(0,r.hurt);
    }

    @Test void giantSweepsRotateBetweenRandomAnglesAndLeaveTheMiddleOpen() {
        var e=new SlimeEncounter(654184);var r=new Recorder();
        e.bodies.get(0).kill();e.bodies.get(1).kill();
        e.update(1./60,Point2D.ZERO,r);
        int sweeps=0;
        Point2D firstAxis=null;
        boolean wasSweeping=false;
        for(int i=0;i<1000 && sweeps<2;i++) {
            e.update(1./60,Point2D.ZERO,r);
            boolean sweeping=e.move==SlimeEncounter.Move.SWEEP;
            if(sweeping && !wasSweeping) {
                if(firstAxis==null) firstAxis=e.sweepAxis;
                else assertTrue(Math.abs(firstAxis.dotProduct(e.sweepAxis))<.95);
                sweeps++;
            }
            wasSweeping=sweeping;
        }
        assertEquals(2,sweeps);assertEquals(0,r.hurt);
        assertTrue(SlimeEncounter.SWEEP_DURATION<.95);
    }

    @Test void allSlimesShareOneHealthMeterAndPhaseChangesNeverRestoreHealth() {
        var e=new SlimeEncounter(654184);var r=new Recorder();
        var first=e.bodies.get(0);var second=e.bodies.get(1);var third=e.bodies.get(2);

        e.damage(second,14);
        e.damage(third,18);
        assertEquals(368,e.total(),1e-9,
                "damage to any slime contributes to the same displayed total");
        assertEquals(116,second.hp,1e-9);
        assertEquals(132,third.hp,1e-9);

        e.damage(first,60);
        assertTrue(first.enraged);
        advance(e,r,31,PLAYER);
        e.damage(first,60);
        assertFalse(first.alive());
        double afterFirstDeath=e.total();
        e.update(1./60,PLAYER,r);
        assertEquals(SlimeEncounter.Formation.CROSS,e.formation);
        assertEquals(afterFirstDeath,e.total(),1e-9,
                "entering the two-slime formation must not heal survivors");
        assertEquals(116,second.hp,1e-9);
        assertEquals(132,third.hp,1e-9);

        second.kill();
        double afterSecondDeath=e.total();
        e.update(1./60,PLAYER,r);
        assertEquals(SlimeEncounter.Formation.GIANT,e.formation);
        assertEquals(afterSecondDeath,e.total(),1e-9,
                "entering the last-slime formation must not heal the survivor");
        assertEquals(132,third.hp,1e-9);
    }

    @Test void everyPossibleLastSlimeCanEnrageAndLaunchThreeUnevenSlowRings() {
        for(int survivor=0;survivor<3;survivor++) {
            boolean attacked=false;
            for(long seed=0;seed<32 && !attacked;seed++) {
                var e=new SlimeEncounter(seed);var r=new Recorder();
                for(var body:e.bodies) if(body.index!=survivor)body.kill();
                e.update(1./60,PLAYER,r);
                for(int tick=0;tick<3000 && !attacked;tick++) {
                    e.update(1./60,PLAYER,r);
                    if(e.formation!=SlimeEncounter.Formation.GIANT || e.move!=SlimeEncounter.Move.SLAM) continue;
                    int pulses=e.pulseCount;
                    while(e.pulseCount<pulses+2)e.update(1./60,PLAYER,r);
                    var slow=e.bolts.stream().filter(b->b.velocity.magnitude()<120).toList();
                    assertTrue(slow.size()>=20);
                    assertTrue(slow.stream().allMatch(b->b.velocity.magnitude()>=82));
                    while(e.pulseCount<pulses+1+SlimeEncounter.ENRAGED_SLAM_HITS)
                        e.update(1./60,PLAYER,r);
                    attacked=true;
                }
            }
            assertTrue(attacked,"survivor "+survivor+" should be able to use the generic enrage slam");
        }
    }

    @Test void eachSlimeBodyCanDealContactDamage() {
        var e=new SlimeEncounter(654184);
        for(var body:e.bodies) {
            var bounds=e.box(body);
            Point2D feet=new Point2D(bounds.x()+bounds.width()/2,bounds.y()+bounds.height());
            assertTrue(e.touchesPlayer(feet),"body "+body.index+" should collide with the player");
        }
    }

    @Test void allIncomingBossBoltsReflectFromFirstShieldContactForHalfDamage() {
        var e=new SlimeEncounter();var r=new Recorder();
        Point2D feet=new Point2D(110,10);
        r.shield.start(new Point2D(-1,0),false);
        for(int i=0;i<6;i++) e.bolts.add(new SlimeEncounter.Bolt(
                new Point2D(75,0),new Point2D(600,0),i%2==0,i==5?2:1));
        e.update(.05,feet,r);
        assertEquals(6,e.bolts.stream().filter(b->b.friendly).count());
        assertEquals(84,e.bolts.getFirst().at.getX(),1e-8);
        advance(e,r,16,feet);
        assertEquals(396.5,e.total(),1e-8);
        assertEquals(0,r.hurt);
    }

    @Test void gooLocksFeetWarnsThenSlowsOnlyInsideUntilExpired() {
        var e=new SlimeEncounter();var r=new Recorder();
        while(e.goo==null)e.update(1./60,PLAYER,r);
        assertEquals(PLAYER,e.goo);
        assertFalse(e.sticky(PLAYER));
        Point2D outside=PLAYER.add(SlimeEncounter.GOO_RADIUS+1,0);
        advance(e,r,40,outside);
        assertTrue(e.sticky(PLAYER));
        assertFalse(e.sticky(outside));
        advance(e,r,200,outside);
        assertNull(e.goo);
        assertFalse(e.sticky(PLAYER));
    }

    @Test void cyanAloneOwnsThePuddleEvenDuringGiantPhase() {
        var r=new Recorder();
        var e=new SlimeEncounter();
        for(int i=0;i<240 && e.goo==null;i++)e.update(1./60,PLAYER,r);
        assertNotNull(e.goo);
        e.bodies.getFirst().kill();
        for(int i=0;i<1200;i++) {
            e.update(1./60,PLAYER,r);
            assertNull(e.goo,"cyan death must cancel the warning and future throws");
        }
        for(int survivor=0;survivor<3;survivor++) {
            var giant=new SlimeEncounter();
            for(var b:giant.bodies) if(b.index!=survivor)b.kill();
            boolean cast=false;
            var solo=EnumSet.noneOf(SlimeEncounter.Move.class);
            for(int i=0;i<1500;i++) {
                giant.update(1./60,PLAYER,r);
                cast|=giant.goo!=null;
                solo.add(giant.move);
            }
            assertEquals(survivor==0,cast);
            solo.remove(SlimeEncounter.Move.NONE);solo.remove(SlimeEncounter.Move.SWEEP);
            assertTrue(solo.contains(SlimeEncounter.Move.SLAM)
                    || solo.contains(switch(survivor){case 0->SlimeEncounter.Move.SLAM;
                        case 1->SlimeEncounter.Move.FAN;default->SlimeEncounter.Move.CHARGE;}));
        }
    }

    private SlimeEncounter soloCast(int index, SlimeEncounter.Move desired, Recorder r) {
        var e=new SlimeEncounter();
        for(var b:e.bodies) if(b.index!=index)b.kill();
        e.alive=1;
        e.formation=SlimeEncounter.Formation.SPLIT;
        e.oldTotal=e.total();
        e.dropTriggered=true;
        for(int i=0;i<1200 && e.move!=desired;i++) e.update(1./60,PLAYER,r);
        assertEquals(desired,e.move);
        return e;
    }

    @Test void blueCrystalsConvergeOnTheTelegraphedPointAfterTheFan() {
        var r=new Recorder();
        var e=soloCast(1,SlimeEncounter.Move.FAN,r);
        Point2D target=e.mark;
        var origins=java.util.List.of(e.crystalSource(-1),e.crystalSource(1));
        int pulses=e.pulseCount;
        while(e.time<e.warning+SlimeEncounter.CRYSTAL_DELAY-.03) e.update(1./60,PLAYER,r);
        assertEquals(pulses+1,e.pulseCount);
        advance(e,r,4,PLAYER.add(40,0));
        assertEquals(pulses+2,e.pulseCount);
        for(var from:origins) {
            var direction=target.subtract(from).normalize();
            assertTrue(e.bolts.stream().anyMatch(b->b.marked && b.at.distance(from)<14
                    && b.velocity.normalize().dotProduct(direction)>.9999));
        }
    }

    @Test void fanVolleyUsesSevenShotsAndEnragesToNine() {
        var r=new Recorder();
        var normal=soloCast(1,SlimeEncounter.Move.FAN,r);
        while(normal.time<=normal.warning)normal.update(1./60,PLAYER,r);
        assertEquals(7,normal.bolts.size());
        assertTrue(normal.bolts.stream().allMatch(b->Math.abs(b.velocity.magnitude()-233)<1e-9));

        var enraged=soloCast(1,SlimeEncounter.Move.FAN,r);
        enraged.attacker.enraged=true;
        while(enraged.time<=enraged.warning)enraged.update(1./60,PLAYER,r);
        assertEquals(9,enraged.bolts.size());
    }

    @Test void orangeRuptureHitsAnnulusOnceAndLeavesTheCentreOpen() {
        for(boolean onRim:java.util.List.of(false,true)) {
            var r=new Recorder();
            var e=soloCast(2,SlimeEncounter.Move.CHARGE,r);
            Point2D p=onRim?e.mark.add(SlimeEncounter.rotate(e.aim,90)
                    .multiply((e.ruptureInner()+e.ruptureOuter())/2)):e.mark;
            while(e.time<e.warning+e.chargeDuration()+.05)e.update(1./60,PLAYER,r);
            int before=r.hurt;
            while(e.move==SlimeEncounter.Move.CHARGE)e.update(1./60,p,r);
            assertEquals(before+(onRim?1:0),r.hurt);
        }
    }

    @Test void shieldHasNoWindupAndKeepsDirectionThroughTheActiveWindow() {
        var shield=new ReflectShield();
        assertTrue(shield.start(new Point2D(1,0),false));
        assertEquals(.8,shield.active,1e-8);
        assertEquals(5,shield.cooldown,1e-8);
        assertEquals(.24,shield.contact(new Point2D(50,0),new Point2D(-100,0)),1e-8);
        assertTrue(shield.contact(new Point2D(40*Math.cos(Math.toRadians(50)),40*Math.sin(Math.toRadians(50))),
                new Point2D(-20*Math.cos(Math.toRadians(50)),-20*Math.sin(Math.toRadians(50))))<1);
        assertEquals(Double.POSITIVE_INFINITY,shield.contact(
                new Point2D(40*Math.cos(Math.toRadians(61)),40*Math.sin(Math.toRadians(61))),
                new Point2D(-20*Math.cos(Math.toRadians(61)),-20*Math.sin(Math.toRadians(61)))));
        assertEquals(Double.POSITIVE_INFINITY,shield.contact(new Point2D(-32,0),new Point2D(22,0)));
        shield.advance(ReflectShield.DURATION-.001);
        assertEquals(0,shield.contact(new Point2D(8,0),Point2D.ZERO));
        shield.advance(.002);
        assertEquals(Double.POSITIVE_INFINITY,shield.contact(new Point2D(8,0),Point2D.ZERO));
        assertFalse(shield.start(Point2D.ZERO,false));
    }
}
