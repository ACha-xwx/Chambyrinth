package com.chambyrinth;

import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IceFreezeStateTest {
    @Test void onlyBlueBudRangedSeedsCarryTheFreezeEffect() {
        assertTrue(EnemyKind.BLUE_BUD.freezesRangedAttack());
        assertFalse(EnemyKind.RED_BUD.freezesRangedAttack());
        assertFalse(EnemyKind.VIOLET_BUD.freezesRangedAttack());
        assertTrue(new SeedBolt(Point2D.ZERO,new Point2D(1,0),1,1,
                EnemyKind.BLUE_BUD.freezesRangedAttack()).freezes);
    }

    @Test void freezeLastsThreeSecondsWithoutRapidAlternatingInputs() {
        var freeze=new IceFreezeState();
        freeze.freeze();
        freeze.advance(2.99);
        assertTrue(freeze.active());
        freeze.advance(.01);
        assertFalse(freeze.active());
    }

    @Test void rapidlyAlternatingAAndDThawsAfterOneSecond() {
        var freeze=new IceFreezeState();
        freeze.freeze();
        for(int tick=0;tick<10;tick++) {
            freeze.pressHorizontal(tick%2==0?-1:1);
            freeze.advance(.1);
        }
        assertFalse(freeze.active());
    }

    @Test void repeatedSameDirectionDoesNotCountAsAlternatingMash() {
        var freeze=new IceFreezeState();
        freeze.freeze();
        for(int tick=0;tick<12;tick++) {
            freeze.pressHorizontal(-1);
            freeze.advance(.1);
        }
        assertTrue(freeze.active());
        freeze.advance(1.8);
        assertFalse(freeze.active());
    }

    @Test void thawGrantsABriefWindowAgainstRefreezingOnly() {
        var ice = new IceFreezeState();
        assertTrue(ice.freeze());
        ice.advance(2.9);
        assertFalse(ice.freeze());
        ice.advance(.1);
        assertFalse(ice.active());
        assertFalse(ice.freeze());
        ice.advance(IceFreezeState.THAW_GRACE);
        assertTrue(ice.freeze());
    }

    @Test void aVolleyCanRechargeOnlyOncePerShieldActivation() {
        var shield = new ReflectShield();
        assertFalse(shield.firstCatch());
        assertTrue(shield.start(new Point2D(1,0),false));
        assertTrue(shield.firstCatch());
        assertFalse(shield.firstCatch());
        shield.advance(ReflectShield.COOLDOWN);
        assertFalse(shield.firstCatch());
        assertTrue(shield.start(new Point2D(-1,0),false));
        assertTrue(shield.firstCatch());
    }

    @Test void poisonAndEnemyHitsRespectOrdinaryInvulnerabilityDuringFreeze() {
        var player=new PlayerVitals();
        var ice=new IceFreezeState();
        ice.freeze();
        assertTrue(player.hit(1));
        assertFalse(player.hit(2));
        player.applyPoison();
        ice.advance(1);
        player.update(1,false);
        assertEquals(4,player.shield);
        player.update(.51,false);
        assertTrue(ice.active());
        assertTrue(player.hit(2));
        assertEquals(2,player.shield);
    }
}
