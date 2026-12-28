package com.chambyrinth;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** One optional event on each of floors two through four. */
final class EventRoom {
    static final int TRIAL_SECONDS = 25;
    static final int TRIAL_ELITES = 3;
    static final int TRIAL_TICKETS = 3;

    record ForgeOffer(WeaponMod first, WeaponMod second, WeaponMod result) { }

    enum Type {
        ALTAR("event-altar", "旧炉祭坛"),
        TRIAL("event-trial", "试炼钟"),
        FORGE("event-forge", "改件熔炉");

        final String fixtureId;
        final String title;

        Type(String fixtureId, String title) {
            this.fixtureId = fixtureId;
            this.title = title;
        }

        static Type fromFixtureId(String id) {
            for (Type type : values()) if (type.fixtureId.equals(id)) return type;
            throw new IllegalArgumentException("Unknown event fixture " + id);
        }
    }

    final Type type;
    private final long seed;
    private boolean used;

    EventRoom(Type type, long seed) {
        this.type = type;
        this.seed = seed;
    }

    boolean used() { return used; }

    int finishTrial(boolean success) {
        if (type != Type.TRIAL || used) return 0;
        used = true;
        return success ? TRIAL_TICKETS : 0;
    }

    List<WeaponMod> altarOffers(WeaponState weapons) {
        if (used || type != Type.ALTAR) return List.of();
        var pool = new ArrayList<>(rewardsAbove(weapons, WeaponMod.Quality.RARE.rank));
        Collections.shuffle(pool, new Random(seed ^ 0x414c544152L));
        return pool.stream().limit(3).toList();
    }

    private WeaponState.Profile altarTarget;

    WeaponState.Profile altarTarget() { return altarTarget; }

    boolean claimAltar(WeaponState weapons, PlayerVitals vitals, WeaponMod mod) {
        if (vitals.maxHealth() <= 1 || vitals.health() <= 0 || mod == null
                || !altarOffers(weapons).contains(mod)) return false;
        altarTarget = weapons.acquireAndEquipEmptySlot(mod);
        vitals.setMaxHealth(vitals.maxHealth() - 1);
        used = true;
        return true;
    }

    List<WeaponMod> forgeMaterials(WeaponState weapons, WeaponMod first) {
        if (used || type != Type.FORGE) return List.of();
        var reserve = weapons.reserveMods().stream().sorted().toList();
        if (weapons.reserveSize() < 2 || first != null && !reserve.contains(first)) return List.of();
        var rewards = rewardsAbove(weapons, WeaponMod.Quality.FLAWED.rank);
        int best = rewards.stream().mapToInt(mod -> mod.quality.rank).max().orElse(-1);
        if (first != null && first.quality.rank >= best) return List.of();
        var eligible = reserve.stream().filter(mod -> mod.quality.rank < best).toList();
        if (eligible.stream().mapToInt(weapons::reserveCount).sum() < 2) return List.of();
        return eligible.stream().filter(mod -> mod != first || weapons.reserveCount(mod)>=2).toList();
    }

    ForgeOffer forgeOffer(WeaponState weapons, WeaponMod first, WeaponMod second) {
        if (first == null || second == null || !forgeMaterials(weapons, first).contains(second)) return null;
        var results = rewardsAbove(weapons, Math.max(first.quality.rank, second.quality.rank));
        int lower = Math.min(first.ordinal(), second.ordinal());
        int higher = Math.max(first.ordinal(), second.ordinal());
        var random = new Random(seed ^ 0x464f524745L ^ ((long) lower << 32) ^ higher);
        return new ForgeOffer(first, second, results.get(random.nextInt(results.size())));
    }

    boolean claimForge(WeaponState weapons, ForgeOffer offer) {
        if (offer == null || !offer.equals(forgeOffer(weapons, offer.first(), offer.second()))
                || !weapons.forge(offer.first(), offer.second(), offer.result())) return false;
        used = true;
        return true;
    }

    private static List<WeaponMod> rewardsAbove(WeaponState weapons, int rank) {
        return Arrays.stream(WeaponMod.values())
                .filter(mod -> mod.quality.rank > rank && mod.availableInDemo()
                        && weapons.compatibleProfile(mod) != null)
                .toList();
    }

    record State(Type type, long seed, boolean used, WeaponState.Profile altarTarget) {}

    State save() {
        return new State(type, seed, used, altarTarget);
    }

    static EventRoom restore(State s) {
        var result = new EventRoom(s.type, s.seed);
        result.used = s.used;
        result.altarTarget = s.altarTarget;
        return result;
    }
}
