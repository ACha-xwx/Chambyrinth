package com.chambyrinth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EventRoomTest {
    @Test void forgeUsesTwoSpareCopiesAndNeverTheEquippedOne() {
        var weapons=new WeaponState();
        var room=new EventRoom(EventRoom.Type.FORGE,99);
        var part=WeaponMod.POWER;
        assertTrue(weapons.receive(part));
        assertTrue(weapons.acquire(part));
        assertNull(room.forgeOffer(weapons,part,part));
        assertTrue(weapons.acquire(part));
        var offer=room.forgeOffer(weapons,part,part);
        assertNotNull(offer);
        assertTrue(weapons.acquire(offer.result()));
        assertTrue(room.claimForge(weapons,offer));
        assertSame(part,weapons.installed(part.slot));
        assertEquals(0,weapons.reserveCount(part));
        assertEquals(2,weapons.reserveCount(offer.result()));
    }

    @Test void altarConsumesOneMaxHealthAndCanOnlyBeUsedOnce() {
        var weapons = new WeaponState();
        var vitals = new PlayerVitals(weapons);
        var room = new EventRoom(EventRoom.Type.ALTAR, 42);

        var offers = room.altarOffers(weapons);
        assertEquals(3, offers.size());
        assertTrue(offers.stream().allMatch(mod -> mod.quality == WeaponMod.Quality.TOP));

        int beforeMax = vitals.maxHealth();
        assertFalse(room.claimAltar(weapons, vitals, WeaponMod.POWER));
        assertEquals(beforeMax, vitals.maxHealth());
        assertTrue(room.claimAltar(weapons, vitals, offers.getFirst()));
        assertEquals(beforeMax - 1, vitals.maxHealth());
        assertEquals(vitals.maxHealth(), vitals.health());
        var part = offers.getFirst();
        assertEquals(weapons.equipped(), room.altarTarget());
        assertSame(part, weapons.installed(part.slot));
        assertEquals(0, weapons.reserveCount(part));
        assertTrue(room.used());
        assertFalse(room.claimAltar(weapons, vitals, offers.get(1)));
    }

    @Test void altarCannotBeUsedAtOneMaxHealth() {
        var weapons = new WeaponState();
        var vitals = new PlayerVitals(weapons);
        vitals.setMaxHealth(1);
        vitals.setHealth(1);
        var room = new EventRoom(EventRoom.Type.ALTAR, 42);

        var offer = room.altarOffers(weapons).getFirst();
        assertFalse(room.claimAltar(weapons, vitals, offer));
        assertEquals(1, vitals.maxHealth());
        assertFalse(weapons.owns(offer));
        assertFalse(room.used());
    }

    @Test void forgeConsumesTwoReserveModsAndProducesHigherQuality() {
        var weapons = new WeaponState();
        assertTrue(weapons.acquire(WeaponMod.POWER));
        assertTrue(weapons.acquire(WeaponMod.HEAVY));
        var room = new EventRoom(EventRoom.Type.FORGE, 99);

        var offer = room.forgeOffer(weapons, WeaponMod.POWER, WeaponMod.HEAVY);
        assertNotNull(offer);
        assertTrue(offer.result().quality.rank > WeaponMod.Quality.COMMON.rank);

        assertTrue(room.claimForge(weapons, offer));
        assertTrue(room.used());
        assertTrue(weapons.reserveMods().contains(offer.result()));
        assertFalse(weapons.owns(WeaponMod.POWER));
        assertFalse(weapons.owns(WeaponMod.HEAVY));
        assertFalse(room.claimForge(weapons, offer));
    }

    @Test void forgeProtectsEquippedModsAndRejectsInvalidResults() {
        var weapons = new WeaponState();
        assertTrue(weapons.install(WeaponMod.LONG_BARREL));
        assertTrue(weapons.acquire(WeaponMod.POWER));
        assertTrue(weapons.acquire(WeaponMod.HEAVY));
        var room = new EventRoom(EventRoom.Type.FORGE, 99);
        assertFalse(room.forgeMaterials(weapons, null).contains(WeaponMod.LONG_BARREL));
        assertNull(room.forgeOffer(weapons, WeaponMod.LONG_BARREL, WeaponMod.POWER));
        var invalid = new EventRoom.ForgeOffer(WeaponMod.POWER, WeaponMod.HEAVY, WeaponMod.SEEK);
        assertFalse(room.claimForge(weapons, invalid));
        assertTrue(weapons.owns(WeaponMod.POWER));
        assertTrue(weapons.owns(WeaponMod.HEAVY));
        assertEquals(WeaponMod.LONG_BARREL, weapons.installed(WeaponMod.Slot.TRAJECTORY));
        assertFalse(room.used());
    }

    @Test void successfulTrialGrantsExactlyThreeTicketsOnce() {
        var room = new EventRoom(EventRoom.Type.TRIAL, 7);
        assertEquals(3, room.finishTrial(true));
        assertTrue(room.used());
        assertEquals(0, room.finishTrial(true));
    }

    @Test void timedOutTrialGrantsNoTicketsAndCannotBeRetried() {
        var room = new EventRoom(EventRoom.Type.TRIAL, 7);
        assertEquals(0, room.finishTrial(false));
        assertTrue(room.used());
        assertEquals(0, room.finishTrial(true));
    }

    @Test void altarProtectsOccupiedSlotsAndKeepsRewardInReserve() {
        var weapons = new WeaponState();
        var room = new EventRoom(EventRoom.Type.ALTAR, 42);
        var vitals = new PlayerVitals(weapons);
        var reward = room.altarOffers(weapons).getFirst();
        var original = switch (reward.slot) {
            case ACTION -> WeaponMod.POWER;
            case TRAJECTORY -> WeaponMod.RICOCHET;
            case IMPACT -> WeaponMod.FUSE;
        };
        assertTrue(weapons.install(original));
        assertTrue(room.claimAltar(weapons, vitals, reward));
        assertNull(room.altarTarget());
        assertSame(original, weapons.installed(reward.slot));
        assertEquals(1, weapons.reserveCount(reward));
        assertEquals(0, weapons.reserveCount(original));
    }

    @Test void emptySlotRewardsPreferEquippedThenOtherCarriedGunWithoutSwitching() {
        var weapons = new WeaponState();
        var shotgun = WeaponState.Profile.SHOTGUN;
        assertTrue(weapons.unlock(shotgun));
        assertSame(WeaponState.Profile.PISTOL, weapons.acquireAndEquipEmptySlot(WeaponMod.POWER));
        assertSame(shotgun, weapons.acquireAndEquipEmptySlot(WeaponMod.LIGHT));
        assertSame(WeaponMod.LIGHT, weapons.installed(shotgun, WeaponMod.Slot.ACTION));
        assertSame(WeaponMod.POWER, weapons.installed(WeaponMod.Slot.ACTION));
        assertNull(weapons.acquireAndEquipEmptySlot(WeaponMod.CONSTANT));
        assertEquals(1, weapons.reserveCount(WeaponMod.CONSTANT));
        assertFalse(weapons.install(WeaponState.Profile.SMG, WeaponMod.CONSTANT));
        assertSame(WeaponState.Profile.PISTOL, weapons.equipped());
        assertSame(WeaponState.Profile.PISTOL, weapons.fire(false), "no switch lock");
    }

    @Test void altarNoticeKeepsHealthCostInBothHeadlines() {
        assertEquals("旧炉祭坛  ·  恒压枪机 已自动装配至 手枪  ·  最大生命 -1",
                ChambyrinthApp.altarNotice(WeaponMod.CONSTANT, WeaponState.Profile.PISTOL));
        assertEquals("旧炉祭坛  ·  恒压枪机 已放入背包  ·  最大生命 -1\n非战斗时可在暂停页「已安装配件」替换",
                ChambyrinthApp.altarNotice(WeaponMod.CONSTANT, null));
    }
}
