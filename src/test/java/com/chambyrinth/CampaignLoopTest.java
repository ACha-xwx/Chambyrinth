package com.chambyrinth;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class CampaignLoopTest {
    @Test void onlyTheFirstBossUnlocksAnotherLoop() {
        assertTrue(CampaignLoop.FIRST.canRepeat(5, true));
        assertFalse(CampaignLoop.FIRST.canRepeat(5, false));
        for (int stage = 1; stage <= 5; stage++) {
            if (stage < 5) assertFalse(CampaignLoop.FIRST.canRepeat(stage, true));
            assertFalse(CampaignLoop.SECOND.canRepeat(stage, true));
        }
        assertTrue(CampaignLoop.FIRST.isOpening(1));
        assertFalse(CampaignLoop.SECOND.isOpening(1));
    }

    @Test void bothRoutesKeepTheirOwnFloorNumbersAndWorkshopStops() {
        for (var loop : CampaignLoop.values()) {
            String prefix = loop == CampaignLoop.FIRST ? "1-" : "2-";
            assertEquals(prefix + "1", loop.label(1));
            assertEquals(List.of("草坪 " + prefix + "2", "独立改枪层", "草坪 " + prefix + "4", "独立改枪层", "草坪结算"),
                    IntStream.rangeClosed(1, 5).mapToObj(loop::destinationAfter).toList());
        }
    }

    @Test void settlementNamesDistinguishASecondLoopVictory() {
        assertEquals("草坪通关", CampaignLoop.FIRST.settlementTitle(true));
        assertEquals("二周目通关", CampaignLoop.SECOND.settlementTitle(true));
        assertEquals("本局结束", CampaignLoop.SECOND.settlementTitle(false));
    }

    @Test void onlySecondLoopIncreasesEnemyAttackDamageByFiftyPercent() {
        assertEquals(1.0, CampaignLoop.FIRST.enemyDamageMultiplier());
        assertEquals(1.5, CampaignLoop.SECOND.enemyDamageMultiplier());
        assertEquals(1, CampaignLoop.FIRST.scaleEnemyDamage(1));
        assertEquals(2, CampaignLoop.SECOND.scaleEnemyDamage(1));
        assertEquals(2, CampaignLoop.FIRST.scaleEnemyDamage(2));
        assertEquals(3, CampaignLoop.SECOND.scaleEnemyDamage(2));
        assertEquals(0, CampaignLoop.SECOND.scaleEnemyDamage(0));
    }

    @Test void secondLoopScalesEnemyPoisonDamageWithoutChangingFirstLoop() {
        var firstVitals = new PlayerVitals();
        var secondVitals = new PlayerVitals();
        assertTrue(firstVitals.applyPoison(2, CampaignLoop.FIRST.enemyDamageMultiplier()));
        assertTrue(secondVitals.applyPoison(2, CampaignLoop.SECOND.enemyDamageMultiplier()));

        firstVitals.update(2, false);
        secondVitals.update(2, false);

        assertEquals(4, firstVitals.shield());
        assertEquals(3, secondVitals.shield());
    }

    @Test void newFloorsUseDistinctRoomKeysAndReproducibleMapSeeds() {
        long seed = 654184L;
        assertEquals(seed, CampaignLoop.FIRST.seed(seed));
        var ids = new HashSet<Integer>();
        var seeds = new HashSet<Long>();
        for (var loop : CampaignLoop.values()) {
            for (int stage = 1; stage <= 5; stage++) {
                assertTrue(ids.add(loop.floorId(stage)));
                long floorSeed = loop.seed(seed) + stage - 1;
                assertTrue(seeds.add(floorSeed));
                var map = MeadowStudyLayout.campaign(floorSeed, stage);
                assertEquals(map, MeadowStudyLayout.campaign(floorSeed, stage));
            }
        }
    }

    @Test void secondLoopRecoveryRefillsVitalsWithoutChangingUpgrades() {
        var weapons = new WeaponState();
        weapons.unlock(WeaponState.Profile.SHOTGUN);
        weapons.install(WeaponMod.HIVE_CELL);
        weapons.increaseCapacity();
        assertEquals(340, weapons.capacity());
        assertTrue(weapons.spendEnergy(180));
        weapons.drainShield(.16);
        assertTrue(weapons.shieldEnergy() < weapons.remainingEnergy());

        var vitals = new PlayerVitals(weapons);
        vitals.setMaxHealth(9);
        vitals.setHealth(3);
        vitals.setMaxShield(8);
        vitals.setShield(1);
        vitals.setCoins(37);
        assertTrue(vitals.applyPoison());

        vitals.recoverForSecondLoop();
        weapons.refill();

        assertEquals(9, vitals.health());
        assertEquals(9, vitals.maxHealth());
        assertEquals(vitals.shieldCapacity(), vitals.shield());
        assertEquals(9, vitals.shield());
        assertEquals(37, vitals.coins());
        assertTrue(vitals.poison() < 0);
        assertFalse(vitals.recentlyHit());
        assertEquals(weapons.capacity(), weapons.energy());
        assertEquals(weapons.capacity(), weapons.shieldEnergy(), 1e-9);
        assertTrue(weapons.unlocked(WeaponState.Profile.SHOTGUN));
        assertEquals(WeaponMod.HIVE_CELL, weapons.installed(WeaponMod.Slot.ACTION));
    }
}
