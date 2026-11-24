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

    @Test void frozenPlayerIgnoresPoisonTicksWhileOtherDamageIsSuppressed() {
        var player=new PlayerVitals();
        player.applyPoison();
        player.update(1,false,true);
        assertEquals(6,player.shield);
        player.update(1,false,false);
        assertEquals(5,player.shield);
    }
}
