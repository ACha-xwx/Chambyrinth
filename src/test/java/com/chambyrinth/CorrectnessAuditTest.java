package com.chambyrinth;

import com.chambyrinth.map.RoomKind;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Deep regression checks for cross-system invariants that are easy to miss in happy paths. */
class CorrectnessAuditTest {
    @Test
    void healthLossDoesNotFailAParryBounty() {
        for (var kind : RoomBounty.Kind.values()) {
            var bounty = new RoomBounty(kind, 1, 5, 1);
            bounty.start();
            bounty.healthLost();
            bounty.perfectParry();
            bounty.trapKill();
            assertEquals(kind == RoomBounty.Kind.NO_HEALTH_LOSS, bounty.failed(), kind.name());
            assertEquals(kind != RoomBounty.Kind.NO_HEALTH_LOSS, bounty.completeOnClear(), kind.name());
        }
    }

    @Test
    void nonCombatRoomKindsNeverReceiveRoomBounties() {
        for (var kind : RoomKind.values()) {
            if (kind != RoomKind.COMBAT && kind != RoomKind.ELITE) {
                assertNull(RoomBounty.forRoom(0x51eedL, 3, 17, kind), kind.name());
            }
        }
    }

    @Test
    void forgeMaterialsExcludeTheSelectedPartAndOnlyOfferEligibleReserveParts() {
        var weapons = new WeaponState();
        assertTrue(weapons.acquire(WeaponMod.POWER));
        assertTrue(weapons.acquire(WeaponMod.HEAVY));
        var room = new EventRoom(EventRoom.Type.FORGE, 0xfaceL);

        var choices = room.forgeMaterials(weapons, WeaponMod.POWER);
        assertFalse(choices.contains(WeaponMod.POWER));
        assertTrue(choices.contains(WeaponMod.HEAVY));
        var offer = room.forgeOffer(weapons, WeaponMod.POWER, WeaponMod.HEAVY);
        assertNotNull(offer);
        assertTrue(offer.result().quality.rank > WeaponMod.Quality.COMMON.rank);
    }

    @Test
    void trialSettlementIsIdempotentForEitherOutcome() {
        var success = new EventRoom(EventRoom.Type.TRIAL, 10);
        assertEquals(EventRoom.TRIAL_TICKETS, success.finishTrial(true));
        assertEquals(0, success.finishTrial(false));

        var failure = new EventRoom(EventRoom.Type.TRIAL, 11);
        assertEquals(0, failure.finishTrial(false));
        assertEquals(0, failure.finishTrial(true));
    }

    @Test
    void splitAndBurstVolleyBudgetIsSpentOncePerRequestedWeaponDamage() {
        var spec = new ShotSpec(WeaponState.Profile.PISTOL, WeaponMod.SPLITTER, null,
                1, 440, false, false, false, 1, WeaponMod.SHORT_BURST);
        var budget = new VolleyBudget(spec, 10);
        var target = new Object();
        assertEquals(38, budget.allocate(target, 100), 1e-9);
        assertEquals(0, budget.remaining(), 1e-9);
        assertEquals(25, budget.allocate(target, 100), 1e-9);
    }

    @Test
    void dailySeedIsStableForDateAndChangesAcrossDates() {
        var date = LocalDate.of(2026, 12, 27);
        assertEquals(DailyChallenge.seed(date), DailyChallenge.seed(date));
        assertNotEquals(DailyChallenge.seed(date), DailyChallenge.seed(date.plusDays(1)));
        assertEquals("每日挑战 · 2026-12-27", DailyChallenge.label(date));
    }

    @Test
    void grassWavesRespectRequestedSizeAndStagePools() {
        for (int stage = 1; stage <= 5; stage++) {
            for (int size : new int[]{3, 6, 9, 12}) {
                var wave = GrassRoster.wave(stage, size, false, new Random(stage * 100L + size));
                assertEquals(size, wave.size());
                assertTrue(wave.stream().allMatch(kind -> kind != null));
            }
        }
    }

    @Test
    void mimicTellClockWrapsAndPreemptiveRewardRemainsDoubledAfterStun() {
        var mimic = new MimicRevealState();
        mimic.advance(3.99);
        assertEquals(0, mimic.trembleOffset());
        mimic.advance(.02);
        assertNotEquals(0, mimic.trembleOffset());
        mimic.revealByShot();
        assertEquals(1.5, mimic.damageMultiplier(), 1e-9);
        assertEquals(12, mimic.rewardCoins(6));
        mimic.advance(1.5);
        assertEquals(1, mimic.damageMultiplier(), 1e-9);
        assertEquals(12, mimic.rewardCoins(6));
    }
    @Test
    void trapBountyOnlyAppearsInRoomsWithDamagingTraps() {
        int impossible = 0, valid = 0, trapFree = 0;
        var sources = Set.of(MeadowStudyLayout.Kind.BLADE, MeadowStudyLayout.Kind.FIRE,
                MeadowStudyLayout.Kind.SPIKE, MeadowStudyLayout.Kind.POISON,
                MeadowStudyLayout.Kind.MUSHROOM);
        for (long seed = 0; seed < 100; seed++) for (int floor = 1; floor <= 5; floor++) {
            var map = MeadowStudyLayout.campaign(seed, floor);
            for (var room : map.rooms()) {
                var bounty = RoomBounty.forRoom(seed, floor, room);
                if (room.kind() != RoomKind.COMBAT && room.kind() != RoomKind.ELITE) {
                    assertNull(bounty);
                    continue;
                }
                assertNotNull(bounty);
                assertEquals(bounty.kind(), RoomBounty.forRoom(seed, floor, room).kind());
                var layout = MeadowStudyLayout.forRoom(room);
                boolean hasTrap = layout != null
                        && layout.props.stream().anyMatch(prop -> sources.contains(prop.kind()));
                if (!hasTrap) trapFree++;
                if (bounty.kind() == RoomBounty.Kind.TRAP_KILL) {
                    if (hasTrap) valid++;
                    else impossible++;
                }
            }
        }
        assertTrue(trapFree > 0);
        assertTrue(valid > 0);
        assertEquals(0, impossible, "TRAP_KILL must not be assigned to rooms without an environmental mechanic");
    }

    @Test
    void altarOffersDistinctTopPartsEvenWhenAllModelsAreOwned() {
        var weapons = new WeaponState(); weapons.unlock(WeaponState.Profile.SHOTGUN);
        var top = java.util.Arrays.stream(WeaponMod.values()).filter(WeaponMod::availableInDemo)
                .filter(mod -> mod.quality == WeaponMod.Quality.TOP).filter(mod -> weapons.compatibleProfile(mod) != null).toList();
        assertFalse(top.isEmpty());
        for (var mod : top) assertTrue(weapons.acquire(mod));
        var altar = new EventRoom(EventRoom.Type.ALTAR, 822);
        var offers = altar.altarOffers(weapons);
        assertEquals(Math.min(3, top.size()), offers.size());
        assertEquals(offers.size(), offers.stream().distinct().count());
        assertTrue(top.containsAll(offers));
        var vitals = new PlayerVitals(weapons);
        var part = offers.getFirst();
        assertTrue(altar.claimAltar(weapons, vitals, part));
        assertTrue(altar.used());
        assertFalse(altar.claimAltar(weapons, vitals, part));
        assertSame(part, weapons.installed(altar.altarTarget(), part.slot));
        assertEquals(1, weapons.reserveCount(part));
    }

    @Test
    void forgeOfferEnumerationNeverThrowsOnSparseCompatibleInventories() {
        var available = java.util.Arrays.stream(WeaponMod.values()).filter(WeaponMod::availableInDemo).toList();
        int offers = 0;
        for (int i = 0; i < available.size(); i++) for (int j = i + 1; j < available.size(); j++) {
            var weapons = new WeaponState(); weapons.unlock(WeaponState.Profile.SHOTGUN);
            var first = available.get(i); var second = available.get(j);
            if (!weapons.acquire(first) || !weapons.acquire(second)) continue;
            var forge = new EventRoom(EventRoom.Type.FORGE, 0x5eedL + i * 101L + j);
            if (!forge.forgeMaterials(weapons, first).contains(second)) continue;
            var offer = assertDoesNotThrow(() -> forge.forgeOffer(weapons, first, second));
            if (offer != null) {
                offers++;
                assertTrue(offer.result().quality.rank > Math.max(first.quality.rank, second.quality.rank));
                assertTrue(forge.claimForge(weapons, offer));
                assertFalse(forge.claimForge(weapons, offer));
            }
        }
        assertTrue(offers > 0);
    }

    @Test
    void themedMachineKeepsOwnedModelsAvailableButNeverDuplicatesWithinOneSpin() {
        for (var theme : WeaponMod.Theme.values()) {
            var pool = java.util.Arrays.stream(WeaponMod.values()).filter(WeaponMod::availableInDemo)
                    .filter(mod -> mod.theme == theme).toList();
            for (long seed = 0; seed < 40; seed++) {
                var weapons = new WeaponState(); weapons.unlock(WeaponState.Profile.SHOTGUN);
                for (var mod : pool) assertTrue(weapons.acquire(mod));
                var machine = new SlotMachine(theme, false, seed);
                for (int spin = 1; spin <= 10; spin++) {
                    int before = machine.prizes().size();
                    assertTrue(machine.spin(weapons, 1, () -> {}));
                    var prizes = machine.prizes().subList(before, machine.prizes().size());
                    assertEquals(machine.winningLines().size(), prizes.size());
                    assertEquals(prizes.size(), prizes.stream().map(SlotMachine.Prize::mod).distinct().count());
                    for (var prize : prizes) {
                        assertEquals(spin, prize.spin());
                        assertTrue(pool.contains(prize.mod()));
                    }
                    assertEquals(pool.size(), machine.poolSize(weapons));
                }
            }
        }
    }

    @Test
    void themeResonanceUsesOnlyInstalledPartsCompatibleWithSelectedWeapon() {
        var weapons = new WeaponState(); weapons.unlock(WeaponState.Profile.SHOTGUN);
        for (var theme : WeaponMod.Theme.values()) {
            var bySlot = new java.util.EnumMap<WeaponMod.Slot, WeaponMod>(WeaponMod.Slot.class);
            for (var mod : WeaponMod.values()) if (mod.availableInDemo() && mod.theme == theme
                    && mod.supports(WeaponState.Profile.PISTOL)) bySlot.putIfAbsent(mod.slot, mod);
            var parts = bySlot.values().stream().limit(3).toList();
            if (parts.size() < 3) continue;
            for (var part : parts) assertTrue(weapons.install(part));
            assertEquals(3, weapons.resonanceCount(theme));
            var alternate = java.util.Arrays.stream(WeaponState.Profile.values())
                    .filter(weapons::unlocked).filter(profile -> parts.stream().filter(part -> part.supports(profile)).count() < 3).findFirst();
            if (alternate.isPresent()) {
                weapons.select(alternate.get());
                assertTrue(weapons.resonanceCount(theme) < 3);
                weapons.select(WeaponState.Profile.PISTOL);
            }
            for (var part : parts) assertTrue(weapons.uninstall(part.slot));
        }
    }

    @Test
    void sniperRefundTokenCanOnlyBeClaimedOncePerVolley() {
        var budget = new VolleyBudget(ShotSpec.plain(WeaponState.Profile.SNIPER), 12);
        assertTrue(budget.claimSniperRefund());
        assertFalse(budget.claimSniperRefund());
    }

    @Test
    void superPierceKeepsItsUncappedTotalDamageException() {
        var spec = new ShotSpec(WeaponState.Profile.PISTOL, WeaponMod.SUPER_PIERCE, null, 1, 440, false);
        var budget = new VolleyBudget(spec, 10);
        for (int i = 0; i < 8; i++) assertEquals(57.5, budget.allocate(new Object(), 100), 1e-9);
        assertTrue(Double.isInfinite(budget.remaining()));
    }

    @Test
    void slowDrawPassiveHasDocumentedRateAndDetectsItsTitleTypo() {
        var passive = RunEconomy.Passive.SLOW_DRAW;
        assertEquals("慢拔", passive.title);
        assertTrue(passive.effect.contains("射速 −25%"));
        assertFalse(passive.effect.contains("等于，"));
        assertTrue(passive.effect.contains("等于主弹基础伤害的 50%"));
        var talents = new ShootingTalents(Set.of(RunEconomy.Passive.SLOW_DRAW));
        assertEquals(.75, talents.baseRate(), 1e-9);
        assertEquals(2, talents.fire(WeaponState.Profile.PISTOL, 1).bonus(), 1e-9);
    }

    @Test
    void emergencyShotUsesEmergencyProfileWithoutSpendingSharedEnergy() {
        var weapons = new WeaponState(); weapons.spendEnergy(WeaponState.CAPACITY);
        int energy = weapons.energy();
        var emergency = weapons.shoot(false, false, false, false, false);
        assertNotNull(emergency);
        assertEquals(WeaponState.Profile.EMERGENCY, emergency.profile());
        assertEquals(energy, weapons.energy());
    }

    @Test
    void volleyDamageHonorsPerTargetAndTotalCapsTogether() {
        var budget = new VolleyBudget(ShotSpec.plain(WeaponState.Profile.SHOTGUN), 20);
        var targets = java.util.stream.IntStream.range(0, 10).mapToObj(i -> new Object()).toList();
        double total = 0;
        for (var target : targets) total += budget.allocate(target, 100);
        assertEquals(343.5, total, 1e-9);
        assertEquals(0, budget.remaining(), 1e-9);
        assertEquals(25, budget.allocate(targets.getFirst(), 100), 1e-9);
    }
}
