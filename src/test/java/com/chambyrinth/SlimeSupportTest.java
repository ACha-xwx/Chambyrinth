package com.chambyrinth;

import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SlimeSupportTest {
    private final SlimeEncounter.Events events=new SlimeEncounter.Events() {
        final ReflectShield shield=new ReflectShield();
        public void hurt(int damage) {}
        public void energy() {}
        public ReflectShield reflector() { return shield; }
    };
    private void step(SlimeEncounter boss) { boss.update(1./60,new Point2D(0,120),events); }

    @Test void everyPelletCreatesItsOwnSpanAndArmorBreakCarriesIntoHealth() {
        var boss=new SlimeEncounter(5);
        var bar=new SlimeMeterMotion();
        var slime=boss.bodies.getFirst();
        boss.onVitalsChanged(bar);
        boss.damage(slime,20);
        boss.shield=5;
        boss.damage(slime,2);
        assertEquals(880,boss.total());
        assertEquals(3,boss.shield);
        boss.damage(slime,7);
        assertEquals(876,boss.total());
        assertEquals(0,boss.shield);
        assertEquals(876,bar.red);
        assertEquals(883,bar.chips[1].left);
        assertEquals(885,bar.chips[1].right);
        assertEquals(880,bar.chips[2].left);
        assertTrue(bar.chips[2].shield);
        assertEquals(876,bar.chips[3].left);
        assertEquals(880,bar.chips[3].right);
        assertFalse(bar.chips[3].shield);
        bar.advance(.1);
        assertEquals(0,bar.chips[3].fall());
        bar.advance(.2);
        assertTrue(bar.chips[3].fall()>0 && bar.chips[3].visible());
        bar.advance(.5);
        assertFalse(bar.chips[3].visible());
    }

    @Test void aHealLeadsWithGreenThenRedCatchesUpAndBurstDamageCancelsTheTween() {
        var bar=new SlimeMeterMotion();
        bar.changed(400,378,0,0);
        bar.changed(378,390,0,0);
        assertEquals(390,bar.health);
        bar.advance(.1);assertEquals(378,bar.red);
        bar.advance(.1);assertTrue(bar.red>378 && bar.red<390);
        bar.changed(390,381,0,0);
        assertEquals(381,bar.red);
        bar.advance(2);assertEquals(381,bar.red);
    }

    @Test void shotgunPelletsShareOneContinuousBossMeterFlashUntilTheBurstEnds() {
        var bar=new SlimeMeterMotion();
        double hp=SlimeEncounter.MAX_TOTAL_HEALTH;
        for(int pellet=0;pellet<5;pellet++) {
            double next=hp-2;
            bar.changed(hp,next,0,0);
            hp=next;
            if(pellet<4) bar.advance(.025);
            assertTrue(bar.flash>0,"burst edge turned off before pellet "+(pellet+1));
        }
        bar.advance(SlimeMeterMotion.HIT_BURST_FLASH+.01);
        assertEquals(0,bar.flash);
        bar.changed(hp,hp-2,0,0);
        assertEquals(SlimeMeterMotion.HIT_BURST_FLASH,bar.flash,
                "a separate volley should start a new edge flash");
    }

    @Test void noSupportAtFullHealthAndBothSkillsResolveThroughTheCombatLoop() {
        var boss=new SlimeEncounter(315);
        for(int tick=0;tick<6000;tick++) {
            step(boss);
            assertEquals(SlimeEncounter.Support.NONE,boss.support);
            assertEquals(0,boss.shield);
        }
        boss.damage(boss.bodies.get(0),50);
        boolean healed=false,warded=false;
        for(int tick=0;tick<18000 && !(healed && warded);tick++) {
            double before=boss.total(), armor=boss.shield;
            var casting=boss.support;
            step(boss);
            if(boss.total()>before) {
                assertEquals(SlimeEncounter.Support.MEND,casting);
                assertTrue(boss.total()-before<=SlimeEncounter.MEND_POINTS);
                healed=true;
            }
            if(boss.shield>armor) {
                assertEquals(SlimeEncounter.Support.WARD,casting);
                warded=true;
            }
            assertTrue(boss.total()+boss.shield<=SlimeEncounter.MAX_TOTAL_HEALTH);
        }
        assertTrue(healed && warded);
        assertTrue(SlimeEncounter.supportChance(1)>SlimeEncounter.supportChance(2));
    }

    @Test void supportCannotRestoreAPreviousPhaseAndReflectedDamageCountsAgainstShieldFirst() {
        for(int phase=2;phase>=1;phase--) {
            var boss=new SlimeEncounter(315);
            for(int count=3;count>phase;count--) {
                boss.damage(SlimeEncounterTest.live(boss),999);
                do {step(boss);} while(boss.settling>0);
            }
            int ceiling=phase*SlimeEncounter.PHASE_HEALTH;
            for(int tick=0;tick<1200;tick++) {
                step(boss);
                assertEquals(ceiling,boss.total());
                assertEquals(0,boss.shield);
            }
            var survivor=SlimeEncounterTest.live(boss);
            var retired=boss.bodies.stream().filter(b->!b.alive()).findFirst().orElseThrow();
            boss.damage(survivor,1);
            for(int tick=0;tick<12000 && boss.total()+boss.shield<ceiling;tick++) step(boss);
            assertEquals(ceiling,boss.total()+boss.shield);
            assertFalse(retired.alive());
            assertEquals(0,boss.damage(retired,10));
            assertEquals(.5,boss.damage(survivor,ReflectShield.returnedDamage(1)));
            assertEquals(ceiling-.5,boss.total()+boss.shield);
        }
    }
}
