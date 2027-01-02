package com.chambyrinth;

import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;
import java.util.EnumSet;
import static org.junit.jupiter.api.Assertions.*;

class SlimeEncounterTest {
    private static final Point2D PLAYER = new Point2D(0,105);
    private static final class Recorder implements SlimeEncounter.Events {
        int energy, hurt, slamLandings;
        final java.util.List<SlimeEncounter.ZoneElement> zoneHits=new java.util.ArrayList<>();
        final java.util.List<Point2D> deflections=new java.util.ArrayList<>();
        public void hurt(int amount) { hurt+=amount; }
        public void energy() { energy++; }
        public void slamLanded(Point2D at) { slamLandings++; }
        public void zoneDamage(SlimeEncounter.ZoneElement element) { zoneHits.add(element); }
        final java.util.List<Point2D> blocks = new java.util.ArrayList<>();
        public void absorbed(Point2D at) { blocks.add(at); }
        public void reflected(Point2D at, ReflectShield.ContactResult result) { deflections.add(at); }
        final WeaponState weapons=new WeaponState();
        final ReflectShield shield=new ReflectShield(weapons);
        public ReflectShield reflector() {return shield;}
    }
    private static void advance(SlimeEncounter e, Recorder r, int ticks, Point2D player) {
        for(int i=0;i<ticks;i++)e.update(1./60,player,r);
    }

    @Test void formationTitlesExplainHowStackCrossAndSplitAttacksDiffer() {
        var encounter=new SlimeEncounter(17);
        assertEquals("叠阵 双环弹幕",encounter.title());
        encounter.formation=SlimeEncounter.Formation.CROSS;
        assertEquals("夹击 交叉弹幕",encounter.title());
        encounter.formation=SlimeEncounter.Formation.SPLIT;
        assertEquals("散阵 各自出招",encounter.title());
    }

    static SlimeEncounter.Body live(SlimeEncounter boss) {
        return boss.bodies.stream().filter(SlimeEncounter.Body::alive).findFirst().orElseThrow();
    }

    private static void nextPhase(SlimeEncounter boss, Recorder r) {
        assertEquals(SlimeEncounter.PHASE_HEALTH,boss.damage(live(boss),999));
        boss.update(1./60,PLAYER,r);
        while(boss.settling>0) boss.update(1./60,PLAYER,r);
    }

    private static SlimeEncounter giantWithColour(int index,long startSeed,Recorder r) {
        for(long seed=startSeed;seed<startSeed+64;seed++) {
            var boss=new SlimeEncounter(seed);
            nextPhase(boss,r);
            nextPhase(boss,r);
            if(live(boss).index==index) return boss;
        }
        throw new AssertionError("no giant of colour "+index);
    }

    @Test void everyThreeHundredHpRetiresOneBodyAndOverkillCannotSkipTheNextPhase() {
        var e=new SlimeEncounter(17);var r=new Recorder();
        assertEquals(900,e.total());
        assertEquals(300,e.damage(live(e),850));
        assertEquals(600,e.total());
        assertEquals(2,e.bodies.stream().filter(SlimeEncounter.Body::alive).count());
        assertEquals(0,e.damage(live(e),850));
        e.update(.016,PLAYER,r);
        assertEquals(SlimeEncounter.Formation.CROSS,e.formation);
        assertEquals(0,e.damage(live(e),1));
        advance(e,r,31,PLAYER);
        assertNull(e.orb);
        assertEquals(300,e.damage(live(e),300));
        e.update(.016,PLAYER,r);
        assertEquals(300,e.total());
        assertEquals(SlimeEncounter.Formation.GIANT,e.formation);
        assertNotNull(e.orb);
        assertTrue(e.orb.distance(PLAYER)<=32 && e.orb.distance(PLAYER)>16);
        advance(e,r,2,e.orb);assertEquals(1,r.energy);
        advance(e,r,75,PLAYER);
        assertEquals(3.375,e.scale(live(e)),1e-9);
        assertTrue(live(e).feet.distance(PLAYER)>36);
        assertEquals(300,e.damage(live(e),1200));
        e.update(.016,PLAYER,r);
        assertEquals(0,e.total());
        assertEquals(SlimeEncounter.Formation.CLEARED,e.formation);
        assertTrue(e.bolts.isEmpty());
    }

    @Test void eachRetirementRaisesTheAwakeningLevelOfEverySurvivor() {
        var boss=new SlimeEncounter(17);var r=new Recorder();
        assertEquals(0,boss.awakeningLevel());
        nextPhase(boss,r);
        assertEquals(1,boss.awakeningLevel());
        assertEquals(2,boss.bodies.stream().filter(SlimeEncounter.Body::alive).count());
        nextPhase(boss,r);
        assertEquals(2,boss.awakeningLevel());
        assertEquals(1,boss.bodies.stream().filter(SlimeEncounter.Body::alive).count());
    }

    @Test void finalArenaThemeMatchesItsLastSurvivorAfterTheGiantSettles() {
        for(int index=0;index<3;index++) {
            var events=new Recorder();
            var boss=giantWithColour(index,90+index*80,events);
            var expected=switch(index) {
                case 0 -> SlimeEncounter.FinalArena.ICE;
                case 1 -> SlimeEncounter.FinalArena.POISON;
                default -> SlimeEncounter.FinalArena.FIRE;
            };
            assertEquals(expected,boss.finalArena());
        }
    }

    @Test void poisonCrystalsCanBreakThroughTheGiantsAttackArmor() {
        var events=new Recorder();
        var boss=giantWithColour(1,270,events);
        advance(boss,events,40,PLAYER);
        var survivor=live(boss);
        boss.move=SlimeEncounter.Move.SWEEP;
        boss.attacker=survivor;
        assertTrue(boss.hasSuperArmor(survivor));
        double before=boss.total();
        assertEquals(90,boss.damageFromFinalArena(90));
        assertEquals(before-90,boss.total());
    }

    @Test void amberFinalArenaReleasesDistinctReflectableFireballs() {
        var events=new Recorder();
        var boss=giantWithColour(2,420,events);
        advance(boss,events,40,PLAYER);
        assertTrue(boss.bolts.stream().anyMatch(bolt->bolt.finalFireball));
        var fireball=boss.bolts.stream().filter(bolt->bolt.finalFireball).findFirst().orElseThrow();
        assertEquals(2,fireball.damage);
        assertFalse(fireball.freezes);
        assertFalse(fireball.poisons);

        boss.bolts.clear();
        var feet=new Point2D(0,100);
        boss.bolts.add(new SlimeEncounter.Bolt(new Point2D(0,45),new Point2D(0,300),false,2,false,false,true));
        assertTrue(events.shield.start(new Point2D(0,-1),false));
        boss.update(.1,feet,events);
        assertEquals(1,events.deflections.size());
        assertTrue(boss.bolts.stream().anyMatch(bolt->bolt.finalFireball&&bolt.friendly));
    }

    @Test void awakeningUnlocksElementSpecificAttacksAtTheFirstRetirement() {
        var icePoison=new SlimeEncounter(41);var firstEvents=new Recorder();
        icePoison.bodies.get(2).retired=true;icePoison.alive=2;icePoison.formation=SlimeEncounter.Formation.SPLIT;
        for(int i=0;i<65;i++)icePoison.update(1./60,new Point2D(205,205),firstEvents);
        assertEquals(10,icePoison.bolts.stream().filter(b->b.poisons&&!b.marked).count());
        assertTrue(icePoison.bolts.stream().anyMatch(b->b.poisons&&b.marked));
        for(int i=0;i<35;i++)icePoison.update(1./60,new Point2D(-205,-205),firstEvents);
        assertEquals(1,firstEvents.slamLandings);

        var finalPurple=new SlimeEncounter(44);finalPurple.bodies.get(0).retired=true;
        finalPurple.bodies.get(2).retired=true;finalPurple.alive=1;finalPurple.formation=SlimeEncounter.Formation.SPLIT;
        for(int i=0;i<65;i++)finalPurple.update(1./60,new Point2D(205,205),new Recorder());
        assertEquals(15,finalPurple.bolts.stream().filter(b->b.poisons).count());

        var orange=new SlimeEncounter(45);orange.bodies.get(0).retired=true;
        orange.bodies.get(1).retired=true;orange.alive=1;orange.formation=SlimeEncounter.Formation.SPLIT;
        for(int i=0;i<180 && orange.independentAttacks.stream().noneMatch(a->a.body.index==2&&a.released);i++)
            orange.update(1./60,new Point2D(205,205),new Recorder());
        assertTrue(orange.bolts.size()>0);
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
        nextPhase(e,r);e.damage(live(e),300);
        e.update(1./60,player,r);
        var survivor=live(e);
        assertEquals(2.5,e.scale(survivor));
        advance(e,r,75,player);
        var box=e.box(survivor);
        assertEquals(74.25,box.width(),1e-9);
        assertEquals(67.5,box.height(),1e-9);
        assertFalse(box.overlaps(new SolidBounds(player.getX()-10,player.getY()-18,20,18)));
    }

    @Test void bothSweepHalvesBlockAllDamageButLeaveAnOpeningBetweenAttacks() {
        var e=new SlimeEncounter(654184);
        var r=new Recorder();
        nextPhase(e,r);
        nextPhase(e,r);
        var survivor=live(e);
        // Put the next hit one point away from the normal mid-attack stagger threshold.
        survivor.lifetimeDamage=SlimeEncounter.PHASE_HEALTH*.5-1;
        survivor.enraged=false;
        for(int i=0;i<120 && e.move!=SlimeEncounter.Move.SWEEP;i++) e.update(1./60,PLAYER,r);
        assertEquals(SlimeEncounter.Move.SWEEP,e.move);
        assertTrue(e.hasSuperArmor(survivor),"first windup is protected");
        e.shield=2;
        assertEquals(0,e.damage(survivor,5));
        assertEquals(2,e.shield);
        assertEquals(300,e.total());
        assertFalse(survivor.enraged);
        assertEquals(0,survivor.shift);
        while(e.time<e.warning) e.update(1./60,PLAYER,r);
        assertEquals(0,e.damage(survivor,900),"lethal hit during the first beam");
        while(e.move==SlimeEncounter.Move.SWEEP) e.update(1./60,PLAYER,r);
        assertFalse(e.hasSuperArmor(survivor),"gap between the attacks is unprotected");
        assertEquals(5,e.damage(survivor,5));
        assertEquals(0,e.shield);
        assertEquals(297,e.total());
        assertTrue(survivor.enraged);
        for(int i=0;i<60 && e.move!=SlimeEncounter.Move.SWEEP;i++) e.update(1./60,PLAYER,r);
        assertEquals(SlimeEncounter.Move.SWEEP,e.move);
        assertTrue(e.second);
        assertTrue(e.hasSuperArmor(survivor));
        assertEquals(0,e.damage(survivor,900),"lethal hit during the second warning");
        while(e.time<e.warning) e.update(1./60,PLAYER,r);
        assertTrue(e.hasSuperArmor(survivor),"moving beam is protected too");
        assertEquals(0,e.damage(survivor,900),"lethal hit during the second beam");
        assertEquals(297,e.total());
        while(e.move==SlimeEncounter.Move.SWEEP) e.update(1./60,PLAYER,r);
        assertFalse(e.hasSuperArmor(survivor));
        assertEquals(297,e.damage(survivor,300));
        e.update(1./60,PLAYER,r);
        assertEquals(SlimeEncounter.Formation.CLEARED,e.formation);
        assertFalse(e.hasSuperArmor(survivor));
    }

    @Test void allThreeSlimesRestackAfterTheirIndependentAttacks() {
        var e=new SlimeEncounter();var r=new Recorder();
        Point2D base=e.bodies.getFirst().feet;
        var layerOffsets=e.bodies.stream().map(body->body.feet.subtract(base)).toList();
        var seen=EnumSet.noneOf(SlimeEncounter.Move.class);
        boolean split=false;
        for(int i=0;i<2000;i++) {
            e.update(1./60,new Point2D(205,205),r);
            split|=e.formation==SlimeEncounter.Formation.SPLIT;
            if(split) e.independentAttacks.forEach(action->seen.add(action.move));
            if(e.cycle==1)break;
        }
        assertEquals(1,e.cycle);
        assertTrue(seen.containsAll(EnumSet.of(SlimeEncounter.Move.SLAM,SlimeEncounter.Move.FAN,SlimeEncounter.Move.CHARGE)));
        assertEquals(SlimeEncounter.Formation.STACK,e.formation);
        for(int tick=0;tick<1200 && e.move!=SlimeEncounter.Move.RINGS;tick++) e.update(1./60,PLAYER,r);
        assertEquals(SlimeEncounter.Move.RINGS,e.move);
        for(var body:e.bodies) {
            assertTrue(body.stacked);
            assertEquals(layerOffsets.get(body.index),body.feet.subtract(e.bodies.getFirst().feet));
        }
    }

    @Test void splitAttacksHaveIndependentTelegraphsAndOverlapInTime() {
        var e=new SlimeEncounter(81);var r=new Recorder();
        nextPhase(e,r);
        e.formation=SlimeEncounter.Formation.SPLIT;
        advance(e,r,2,PLAYER);
        assertEquals(2,e.independentAttacks.size());
        var first=e.independentAttacks.get(0);var second=e.independentAttacks.get(1);
        assertNotEquals(first.move,second.move);
        advance(e,r,55,PLAYER);
        assertTrue(e.independentAttacks.stream().filter(a->a.age>=a.delay+.52).count()>=1);
        assertTrue(e.independentAttacks.stream().filter(a->a.age>=a.delay+.52&&!a.released).count()>=1,
                "one attacker should still be winding up while another attack has started");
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
        assertEquals(45,e.bolts.size());
        assertTrue(e.bolts.stream().allMatch(b->Math.abs(b.velocity.magnitude()-136)<1e-9));
        assertEquals(0,r.hurt);
    }

    @Test void diagonalLanesCanBeWalkedOutAfterTheyLock() {
        var e=new SlimeEncounter();var r=new Recorder();
        nextPhase(e,r);
        Point2D p=new Point2D(0,23);
        while(e.move!=SlimeEncounter.Move.CROSS)e.update(1./60,p,r);
        Point2D waypoint=new Point2D(-80,89);
        for(int i=0;i<165 && e.formation==SlimeEncounter.Formation.CROSS;i++){
            Point2D d=waypoint.subtract(p);p=p.add(d.normalize().multiply(Math.min(144./60,d.magnitude())));
            e.update(1./60,p,r);
        }
        assertEquals(0,r.hurt);
    }

    @Test void giantSweepsRotateBetweenRandomAnglesAndLeaveTheMiddleOpen() {
        var e=new SlimeEncounter(654184);var r=new Recorder();
        nextPhase(e,r);e.damage(live(e),300);
        e.update(1./60,Point2D.ZERO,r);
        int sweeps=0;
        Point2D firstAxis=null;
        boolean wasSweeping=false;
        for(int i=0;i<1000 && sweeps<2;i++) {
            e.update(1./60,Point2D.ZERO,r);
            boolean sweeping=e.move==SlimeEncounter.Move.SWEEP;
            if(sweeping && !wasSweeping) {
                if(firstAxis==null) firstAxis=e.sweepAxis;
                else assertEquals(-1,firstAxis.dotProduct(e.sweepAxis),1e-9,"second sweep must cover the opposite semicircle");
                sweeps++;
            }
            wasSweeping=sweeping;
        }
        assertEquals(2,sweeps);assertEquals(0,r.hurt);
        assertTrue(SlimeEncounter.SWEEP_DURATION<.95);
    }

    @Test void allSixRetirementOrdersOccurIndependentlyOfTheTarget() {
        var orders=new java.util.HashSet<java.util.List<Integer>>();
        var r=new Recorder();
        for(long seed=0;seed<64;seed++) {
            int first=-1;
            var mixed=new SlimeEncounter(seed);
            var focused=new SlimeEncounter(seed);
            for(int phase=3;phase>1;phase--) {
                var bodies=mixed.bodies.stream().filter(SlimeEncounter.Body::alive).toList();
                mixed.damage(bodies.getLast(),140);
                mixed.damage(bodies.getFirst(),159.5);
                assertEquals((phase-1)*300+.5,mixed.total());
                assertEquals(.5,mixed.damage(bodies.getLast(),4));
                advance(mixed,r,75,PLAYER);
                nextPhase(focused,r);
                assertEquals(focused.bodies.stream().map(SlimeEncounter.Body::alive).toList(),
                        mixed.bodies.stream().map(SlimeEncounter.Body::alive).toList());
                assertEquals((phase-1)*300,focused.total());
                if(phase==3) first=focused.bodies.stream().filter(b->!b.alive()).findFirst().orElseThrow().index;
                else orders.add(java.util.List.of(first,live(focused).index));
            }
            assertEquals(300,focused.defeat());
            focused.update(.016,PLAYER,r);
            assertEquals(SlimeEncounter.Formation.CLEARED,focused.formation);
        }
        assertEquals(6,orders.size());
    }

    @Test void everyPossibleLastSlimeCanEnrageAndLaunchThreeUnevenSlowRings() {
        for(int survivor=0;survivor<3;survivor++) {
            boolean attacked=false;
            for(long seed=0;seed<32 && !attacked;seed++) {
                var r=new Recorder();var e=giantWithColour(survivor,seed,r);
                e.update(1./60,PLAYER,r);
                for(int tick=0;tick<3000 && !attacked;tick++) {
                    e.update(1./60,PLAYER,r);
                    if(e.formation!=SlimeEncounter.Formation.GIANT || e.move!=SlimeEncounter.Move.SLAM) continue;
                    int pulses=e.pulseCount;
                    while(e.pulseCount<pulses+2)e.update(1./60,PLAYER,r);
                    var slow=e.bolts.stream().filter(b->b.velocity.magnitude()<120).toList();
                    assertTrue(slow.size()>=24);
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

    @Test void allIncomingBossBoltsReflectFromFirstShieldContactForFullDamage() {
        var e=new SlimeEncounter();var r=new Recorder();
        Point2D feet=new Point2D(110,10);
        r.shield.start(new Point2D(-1,0),false);
        for(int i=0;i<6;i++) e.bolts.add(new SlimeEncounter.Bolt(
                new Point2D(75,0),new Point2D(600,0),i%2==0,i==5?2:1));
        e.update(.05,feet,r);
        assertEquals(6,e.bolts.stream().filter(b->b.friendly).count());
        assertEquals(84,e.bolts.getFirst().at.getX(),1e-8);
        advance(e,r,16,feet);
        assertEquals(893,e.total(),1e-8);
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

    @Test void elementalSlamZonesShareAreaAndLifetimeAndTickDamageOncePerSecond() {
        var boss=new SlimeEncounter(91);var events=new Recorder();
        Point2D center=new Point2D(20,30);
        boss.addSlamZone(0,center);boss.addSlamZone(1,center);boss.addSlamZone(2,center);
        assertTrue(boss.frosted(center));
        assertTrue(boss.dashDisabled(center));
        assertEquals(SlimeEncounter.FROST_WALK_MULTIPLIER,boss.movementMultiplier(center));
        Point2D outside=center.add(SlimeEncounter.SLAM_ZONE_RADIUS+1,0);
        assertFalse(boss.frosted(outside));
        assertFalse(boss.dashDisabled(outside));
        assertEquals(1,boss.movementMultiplier(outside));

        for(int i=0;i<26;i++)boss.updateSlamZones(.1,center,events);
        assertEquals(2,events.zoneHits.stream().filter(element->element==SlimeEncounter.ZoneElement.POISON).count());
        assertEquals(2,events.zoneHits.stream().filter(element->element==SlimeEncounter.ZoneElement.FIRE).count());
        assertTrue(events.zoneHits.stream().noneMatch(element->element==SlimeEncounter.ZoneElement.ICE));
        assertTrue(boss.slamZones.isEmpty());
    }

    @Test void cyanAloneOwnsThePuddleEvenDuringGiantPhase() {
        var r=new Recorder();
        for(int survivor=0;survivor<3;survivor++) {
            var giant=giantWithColour(survivor,0,r);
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

    @Test void independentPurpleFanAddsPoisonCrystalsAfterTheFan() {
        var e=new SlimeEncounter(32);var r=new Recorder();
        e.bodies.get(0).retired=true;e.alive=2;e.formation=SlimeEncounter.Formation.SPLIT;
        for(int i=0;i<120;i++) {
            e.update(1./60,PLAYER,r);
            var purple=e.independentAttacks.stream().filter(a->a.body.index==1).findFirst().orElse(null);
            if(purple!=null && purple.followupReleased) break;
        }
        var purple=e.independentAttacks.stream().filter(a->a.body.index==1).findFirst().orElseThrow();
        assertTrue(purple.released);
        assertTrue(purple.followupReleased);
        assertEquals(13,e.bolts.size());
        assertTrue(e.bolts.stream().allMatch(b->b.poisons));
        assertEquals(10,e.bolts.stream().filter(b->!b.marked).count());
        assertTrue(e.bolts.stream().anyMatch(b->b.marked));
    }

    @Test void shieldHasNoWindupAndLastsUntilIndependentChargeRunsOut() {
        var shield=new ReflectShield();
        assertFalse(shield.start(new Point2D(1,0),true));
        assertTrue(shield.start(new Point2D(1,0),false));
        assertTrue(shield.raised());
        assertEquals(.24,shield.contact(new Point2D(50,0),new Point2D(-100,0)),1e-8);
        assertTrue(shield.contact(new Point2D(40*Math.cos(Math.toRadians(50)),40*Math.sin(Math.toRadians(50))),
                new Point2D(-20*Math.cos(Math.toRadians(50)),-20*Math.sin(Math.toRadians(50))))<1);
        assertEquals(Double.POSITIVE_INFINITY,shield.contact(
                new Point2D(40*Math.cos(Math.toRadians(61)),40*Math.sin(Math.toRadians(61))),
                new Point2D(-20*Math.cos(Math.toRadians(61)),-20*Math.sin(Math.toRadians(61)))));
        assertEquals(Double.POSITIVE_INFINITY,shield.contact(new Point2D(-32,0),new Point2D(22,0)));
        shield.advance(82./45-.001);
        assertEquals(.4,shield.contact(new Point2D(30,0),new Point2D(-10,0)),1e-8);
        shield.advance(.002);
        assertEquals(Double.POSITIVE_INFINITY,shield.contact(new Point2D(30,0),new Point2D(-10,0)));
        assertFalse(shield.start(Point2D.ZERO,false));
        shield.release();
        assertFalse(shield.start(Point2D.ZERO,false));
        assertFalse(shield.raised());
    }

    @Test void shieldContactsIncomingProjectilesEnteringTheBandFromTheFrontOrSide() {
        var shield=new ReflectShield();
        assertTrue(shield.start(new Point2D(1,0),false));
        double sideContact=(24-12*Math.sqrt(3))/8;
        assertEquals(sideContact,shield.contact(new Point2D(12,24),new Point2D(0,-8)),1e-8);
        assertEquals(Double.POSITIVE_INFINITY,shield.contact(new Point2D(20,0),new Point2D(-20,0)));
        assertEquals(Double.POSITIVE_INFINITY,shield.contact(new Point2D(24,0),new Point2D(-5,0)));
        assertEquals(Double.POSITIVE_INFINITY,shield.contact(new Point2D(10,24),new Point2D(0,-8)));
        assertEquals(Double.POSITIVE_INFINITY,shield.contact(new Point2D(26,0),new Point2D(5,0)));
        assertEquals(Double.POSITIVE_INFINITY,shield.contact(new Point2D(26,-5),new Point2D(0,10)));
        assertEquals(0,shield.contact(new Point2D(26,0),new Point2D(-5,0)));
    }

    @Test void shieldUsesProjectileContactTimeForBothParryWindows() {
        var weapons=new WeaponState();
        assertTrue(weapons.spendEnergy(40));
        var shield=new ReflectShield(weapons);
        assertTrue(shield.start(new Point2D(1,0),false));
        shield.advance(.06);
        assertEquals(ReflectShield.Interception.PERFECT,shield.intercept(.009,true).type());
        assertEquals(220,weapons.remainingEnergy());
        assertEquals(ReflectShield.Interception.PARRIED,shield.intercept(.01,true).type());
        assertEquals(225,weapons.remainingEnergy());
        shield.advance(.08);
        assertEquals(ReflectShield.Interception.PARRIED,shield.intercept(.009,true).type());
        assertEquals(230,weapons.remainingEnergy());
        assertEquals(ReflectShield.Interception.ABSORBED,shield.intercept(.011,true).type());
        assertEquals(230,weapons.remainingEnergy());
        assertEquals(ReflectShield.Interception.MISS,shield.intercept(.011,false).type());
    }

    @Test void roomLimitCapsOrdinaryParryEnergyWithoutStoppingReflectionsOrPerfectParries() {
        var boss = new SlimeEncounter(654184);
        var recorder = new Recorder();
        var shield = recorder.shield;
        assertTrue(recorder.weapons.spendEnergy(200));
        shield.enterRoom(1, 4);
        assertTrue(shield.start(new Point2D(1,0), false));
        shield.advance(.10);
        Point2D chest = PLAYER.add(0,-10);
        for (int shot=0;shot<13;shot++)
            boss.bolts.add(new SlimeEncounter.Bolt(chest.add(30,0), new Point2D(-200,0), false, 1));
        boss.update(.04, PLAYER, recorder);
        assertEquals(13, recorder.deflections.size());
        assertTrue(boss.bolts.stream().allMatch(bolt -> bolt.friendly));
        assertEquals(0, recorder.hurt);
        assertEquals(100, recorder.weapons.remainingEnergy());
        assertEquals(0, shield.normalParryEnergyRemaining());

        shield.release();
        assertTrue(shield.start(new Point2D(1,0), false));
        for (int parry=0;parry<4;parry++)
            assertEquals(20, shield.intercept(0, true).energyRestored());
        assertEquals(180, recorder.weapons.remainingEnergy());
        assertEquals(0, shield.normalParryEnergyRemaining());
        shield.advance(.10);
        shield.enterRoom(1, 5);
        assertEquals(5, shield.intercept(0, true).energyRestored());
        shield.enterRoom(1, 4);
        assertEquals(0, shield.intercept(0, true).energyRestored());
        shield.enterRoom(2, 4);
        assertEquals(5, shield.intercept(0, true).energyRestored());
    }

    @Test void ordinaryParryBudgetCountsOnlyEnergyActuallyRestored() {
        var weapons = new WeaponState();
        var shield = new ReflectShield(weapons);
        assertTrue(shield.start(new Point2D(1,0), false));
        shield.advance(.10);
        weapons.restore(1);
        assertEquals(0, shield.intercept(0, true).energyRestored());
        assertEquals(60, shield.normalParryEnergyRemaining());

        assertNotNull(weapons.shoot(false, false, false, false, true));
        assertEquals(.5, shield.intercept(0, true).energyRestored());
        assertEquals(59.5, shield.normalParryEnergyRemaining());
        assertTrue(weapons.spendEnergy(80));
        for (int parry=0;parry<11;parry++)
            assertEquals(5, shield.intercept(0, true).energyRestored());
        assertEquals(4.5, shield.intercept(0, true).energyRestored());
        assertEquals(0, shield.intercept(0, true).energyRestored());
        assertEquals(0, shield.normalParryEnergyRemaining());
    }

    @Test void perfectRunsAndAllParriesCountAcrossSeparateShieldRaises() {
        var shield = new ReflectShield();
        assertTrue(shield.start(new Point2D(1, 0), false));
        assertEquals(1, shield.intercept(.10, true).combo());
        shield.release();
        assertTrue(shield.start(new Point2D(1, 0), false));
        assertEquals(1, shield.intercept(.01, true).combo());
        assertEquals(2, shield.intercept(.02, true).combo());
        assertEquals(4, shield.intercept(.10, true).combo());
        shield.release();
        assertTrue(shield.start(new Point2D(1, 0), false));
        assertEquals(1, shield.intercept(.01, true).combo());
        assertEquals(0, shield.intercept(.20, true).combo());
        assertEquals(1, shield.intercept(.10, true).combo());
        assertEquals(0, shield.intercept(.20, false).combo());
        assertEquals(1, shield.intercept(.10, true).combo());
        shield.enterRoom(1, 2);
        assertEquals(1, shield.intercept(.10, true).combo());
    }

    @Test void heldShieldReportsMultipleBossBlocksAndSpendsOnlyCharge() {
        var boss=new SlimeEncounter(654184);
        var recorder=new Recorder();
        assertTrue(recorder.weapons.spendEnergy(recorder.weapons.capacity() - 5));
        assertTrue(recorder.shield.start(new Point2D(1,0),false));
        recorder.shield.advance(.3);
        Point2D chest=PLAYER.add(0,-10);
        boss.bolts.add(new SlimeEncounter.Bolt(chest.add(30,0),new Point2D(-600,0),false,2,true));
        boss.bolts.add(new SlimeEncounter.Bolt(chest.add(32,0),new Point2D(-600,0),false,2));
        boss.update(.05,PLAYER,recorder);
        assertEquals(5,recorder.weapons.remainingEnergy());
        assertEquals(.445, recorder.shield.chargeFraction(), 1e-9);
        assertEquals(2, recorder.blocks.size());
        for (var at : recorder.blocks) assertEquals(26, at.distance(chest), 1e-8);
        assertEquals(0,recorder.hurt);
        recorder.shield.advance(1);
        assertFalse(recorder.shield.raised());
        boss.bolts.add(new SlimeEncounter.Bolt(chest.add(32,0),new Point2D(-600,0),false,2));
        boss.update(.05,PLAYER,recorder);
        assertEquals(5,recorder.weapons.energy());
        assertEquals(2,recorder.hurt);
        assertTrue(recorder.deflections.isEmpty());
        assertTrue(boss.bolts.isEmpty());
    }

    @Test void raisingShieldAfterABossBoltPassesTheArcDoesNotParryOrGrantEnergy() {
        for (int distance : new int[]{24,20}) {
            var boss=new SlimeEncounter(654184);
            var recorder=new Recorder();
            assertTrue(recorder.weapons.spendEnergy(40));
            Point2D chest=PLAYER.add(0,-10);
            var bolt=new SlimeEncounter.Bolt(chest.add(30,0),new Point2D(-400,0),false,2);
            boss.bolts.add(bolt);
            boss.update((30-distance)/400.,PLAYER,recorder);
            assertEquals(distance,bolt.at.distance(chest),1e-8);

            assertTrue(recorder.shield.start(new Point2D(1,0),false));
            boss.update(.05,PLAYER,recorder);
            assertEquals(2,recorder.hurt);
            assertEquals(200,recorder.weapons.energy());
            assertTrue(recorder.deflections.isEmpty());
            assertTrue(boss.bolts.isEmpty());
        }
    }

    @Test void anIncomingPairOfBossProjectilesReportsActualShieldIntersections() {
        var boss=new SlimeEncounter(654184);
        var recorder=new Recorder();
        recorder.shield.start(new Point2D(1,0),false);
        Point2D chest=PLAYER.add(0,-10);
        for(int y:java.util.List.of(-5,5)) {
            boss.bolts.add(new SlimeEncounter.Bolt(chest.add(30,y),new Point2D(-200,0),false,2));
        }
        boss.update(.05,PLAYER,recorder);
        assertEquals(0,recorder.hurt);
        assertEquals(2,recorder.deflections.size());
        assertTrue(boss.bolts.stream().allMatch(b->b.friendly && b.velocity.getX()>0));
        for(Point2D at:recorder.deflections) assertEquals(ReflectShield.RADIUS,at.distance(chest),1e-8);
    }
}
