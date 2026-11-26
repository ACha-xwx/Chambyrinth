package com.chambyrinth;

import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SlimeSpecialsTest {
    private static final double DT=1./120;
    private static final Point2D PLAYER=new Point2D(38,95);
    private static class Observed implements SlimeEncounter.Events {
        final ReflectShield shield=new ReflectShield();
        final List<Point2D> impacts=new ArrayList<>();
        int damage;
        double freeze;
        double poison;
        public void hurt(int amount) {damage+=amount;}
        public void energy() {}
        public ReflectShield reflector() {return shield;}
        public void freezePlayer(double duration) {freeze+=duration;}
        public void poisonPlayer(double duration) {poison+=duration;}
        public void specialFx(SlimeSpecials.Skill skill,Point2D at) {impacts.add(at);}
    }

    @Test void onlySurvivingColoursCastAndEachUsesBothSignaturesInEveryPhase() {
        var finalColours=new java.util.HashSet<Integer>();
        var pairs=new java.util.HashSet<List<Integer>>();
        for(long seed=0;seed<64 && (finalColours.size()<3 || pairs.size()<3);seed++) {
            var boss=new SlimeEncounter(seed);var events=new Observed();
            for(int count=3;count>0;count--) {
                var living=boss.bodies.stream().filter(SlimeEncounter.Body::alive).map(b->b.index).toList();
                var wanted=EnumSet.noneOf(SlimeSpecials.Skill.class);
                for(var skill:SlimeSpecials.Skill.values()) if(living.contains(skill.ordinal()/2)) wanted.add(skill);
                var seen=EnumSet.noneOf(SlimeSpecials.Skill.class);
                for(int tick=0;tick<18000 && !seen.equals(wanted);tick++) {
                    boss.update(DT,PLAYER,events);
                    var skill=boss.specials.skill;
                    if(skill!=null) {
                        assertTrue(wanted.contains(skill));
                        if(boss.specials.age>=SlimeSpecials.WARNING) seen.add(skill);
                    }
                }
                assertEquals(wanted,seen);
                if(count==2)pairs.add(living);
                if(count==1)finalColours.add(living.getFirst());
                else {
                    boss.damage(SlimeEncounterTest.live(boss),999);
                    do {boss.update(DT,PLAYER,events);} while(boss.settling>0);
                    assertNull(boss.specials.skill);
                }
            }
        }
        assertEquals(3,pairs.size());assertEquals(3,finalColours.size());
    }

    @Test void warningsPrecedeLockedImpactsAndEachSkillResolvesItsAdvertisedShape() {
        var boss=new SlimeEncounter(315);var cast=boss.specials;
        var seen=EnumSet.noneOf(SlimeSpecials.Skill.class);
        for(int i=0;i<6;i++) {
            boss.bolts.clear();
            var events=new Observed();
            cast.tickCooldown(30);
            assertTrue(cast.begin(boss,PLAYER));
            var skill=cast.skill;
            var marks=List.copyOf(cast.marks);
            for(int tick=0;tick<110;tick++) cast.advance(DT,boss,PLAYER,events);
            assertEquals(0,events.damage);assertEquals(0,events.freeze);assertEquals(0,events.poison);
            assertTrue(events.impacts.isEmpty());assertTrue(boss.bolts.isEmpty());
            while(cast.skill!=null) cast.advance(DT,boss,PLAYER,events);
            switch(skill) {
                case GEL,ICE,PILLARS -> {
                    assertEquals(marks,events.impacts);
                    assertEquals(switch(skill){case GEL->2;case ICE,PILLARS->3;default->1;},marks.size());
                    if(skill==SlimeSpecials.Skill.GEL) assertEquals(.35,events.freeze);
                    else {
                        assertEquals(skill==SlimeSpecials.Skill.GEL?1:2,events.damage);
                        if(skill==SlimeSpecials.Skill.ICE) assertEquals(2,events.poison);
                    }
                }
                case FIRE_RING -> assertEquals(2,events.damage);
                case SPORES -> {
                    assertEquals(19,boss.bolts.size());
                    for(var b:boss.bolts) assertTrue(b.velocity.normalize().dotProduct(cast.aim)<Math.cos(Math.toRadians(35)));
                }
                case SHARDS -> {
                    assertEquals(7,boss.bolts.size());
                    assertTrue(boss.bolts.stream().allMatch(b->b.poisons));
                    for(int t=0;t<160 && events.poison==0;t++) boss.update(DT,PLAYER,events);
                    assertEquals(2,events.poison);
                }
            }
            seen.add(skill);
        }
        assertEquals(EnumSet.allOf(SlimeSpecials.Skill.class),seen);
    }
}
