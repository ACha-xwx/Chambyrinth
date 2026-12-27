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
        assertTrue(weapons.reserveMods().contains(offers.getFirst()));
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
}
