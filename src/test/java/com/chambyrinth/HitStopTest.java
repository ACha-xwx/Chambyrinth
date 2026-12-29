package com.chambyrinth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HitStopTest {
    @Test void firstEligibleHitStopsOnceAndSimultaneousKillCanUpgradeIt() {
        var stop = new HitStop();
        var volley = new VolleyBudget(ShotSpec.plain(WeaponState.Profile.SHOTGUN),5);
        stop.enemyHit(volley,false,false);
        assertFalse(stop.active());
        stop.enemyHit(volley,true,false);
        assertEquals(.035,stop.remaining(),1e-9);
        stop.enemyHit(volley,false,true);
        assertEquals(.065,stop.remaining(),1e-9);
        stop.advance(.065);
        stop.enemyHit(volley,true,false);
        stop.enemyHit(volley,true,true);
        assertFalse(stop.active());
        stop.enemyHit(null,false,true);
        assertEquals(.065,stop.remaining(),1e-9);
    }

    @Test void piercingSniperAndAutomaticBurstsDoNotRestartThePause() {
        var stop = new HitStop();
        var sniper = new VolleyBudget(ShotSpec.plain(WeaponState.Profile.SNIPER),12);
        stop.enemyHit(sniper,false,false);
        assertEquals(.035,stop.remaining(),1e-9);
        stop.advance(.04);
        stop.enemyHit(sniper,true,false);
        assertFalse(stop.active());

        var burst = new VolleyBudget.AutomaticEffects();
        for (int i=0;i<3;i++) {
            var round = new VolleyBudget(ShotSpec.plain(WeaponState.Profile.PISTOL),4);
            round.automatic = burst;
            stop.enemyHit(round,true,false);
            assertEquals(i == 0,stop.active());
            stop.advance(.065);
        }
    }

    @Test void overlappingImpactsKeepTheLongestPauseAndReturnElapsedRemainder() {
        var hitStop=new HitStop();
        hitStop.request(HitStop.Impact.SNIPER_OR_CRITICAL);
        hitStop.request(HitStop.Impact.SNIPER_OR_CRITICAL);
        assertEquals(.035,hitStop.remaining(),1e-9);
        assertEquals(0,hitStop.advance(.02),1e-9);
        assertEquals(.015,hitStop.remaining(),1e-9);

        hitStop.request(HitStop.Impact.PERFECT_PARRY);
        assertEquals(.055,hitStop.remaining(),1e-9);
        hitStop.request(HitStop.Impact.ELITE_DEFEAT_OR_ROOM_CLEAR);
        assertEquals(.065,hitStop.remaining(),1e-9);
        assertEquals(0,hitStop.advance(.05),1e-9);
        assertEquals(.035,hitStop.advance(.05),1e-9);
        assertFalse(hitStop.active());
        assertEquals(.01,hitStop.advance(.01),1e-9);
    }
}
