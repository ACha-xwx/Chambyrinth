package com.chambyrinth;

import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

class IceFreezeStateTest {
    @Test void blueBudFreezeRollUsesAThirtyPercentChance() {
        assertTrue(EnemyKind.BLUE_BUD.freezesRangedAttack());
        assertFalse(EnemyKind.RED_BUD.freezesRangedAttack());
        assertFalse(EnemyKind.VIOLET_BUD.freezesRangedAttack());
        assertTrue(GrassEnemy.freezesOnRoll(0));
        assertTrue(GrassEnemy.freezesOnRoll(.299999));
        assertFalse(GrassEnemy.freezesOnRoll(.30));
        assertFalse(GrassEnemy.freezesOnRoll(.999999));

        var rolls=new Random(30_468);
        int freezes=0;
        for(int i=0;i<10_000;i++) if(GrassEnemy.freezesOnRoll(rolls.nextDouble())) freezes++;
        assertEquals(3_000,freezes,120);
    }

    @Test void blueBudCanFireBothFreezingAndOrdinaryRangedSeeds() {
        var freezing=new SeedBolt(Point2D.ZERO,new Point2D(1,0),1,1,true);
        var ordinary=new SeedBolt(Point2D.ZERO,new Point2D(1,0),1,1,false);
        assertTrue(freezing.freezes);
        assertFalse(ordinary.freezes);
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

    @Test void energyShieldSpendsTimeInsteadOfChargingPerBlock() {
        var weapons = new WeaponState();
        assertTrue(weapons.spendEnergy(weapons.capacity() - 10));
        var shield = new ReflectShield(weapons);
        assertTrue(shield.start(new Point2D(1,0),false));
        shield.advance(.25);
        assertEquals(ReflectShield.Interception.ABSORBED,shield.intercept(0,true).type());
        assertEquals(8,weapons.energy());
        assertEquals(ReflectShield.Interception.ABSORBED,shield.intercept(0,true).type());
        assertEquals(8,weapons.energy());
        shield.advance(1);
        assertEquals(0,weapons.energy());
        assertFalse(shield.raised());
        assertFalse(shield.start(new Point2D(-1,0),false));
        weapons.restore(1);
        assertFalse(shield.raised());
        assertTrue(shield.start(new Point2D(-1,0),false));
        shield.advance(.25);
        assertEquals(ReflectShield.Interception.MISS,shield.intercept(0,true).type());
        assertEquals(0,weapons.energy());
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
        assertEquals(4,player.shield());
        player.update(.51,false);
        assertTrue(ice.active());
        assertTrue(player.hit(2));
        assertEquals(2,player.shield());
    }
}
