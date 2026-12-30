package com.chambyrinth;

import java.time.LocalDate;
import java.util.*;

final class PlayerProfile {
    enum Keepsake { FLATBREAD, MINI_WINDMILL, SLEEPING_CHEST, MILL_RIBBON, TRI_CRYSTAL_KEY, DAWN_CREST }
    enum Outcome { NONE, WIN_LOOP1, WIN_LOOP2, DEFEAT, ABANDONED }
    enum Cause { NONE, ENEMY, BOSS, MIMIC, TRAP, FIRE, POISON, UNKNOWN }
    record Daily(LocalDate date, boolean won, String stageLabel, double seconds, int clearedRooms) {
        Daily {
            Objects.requireNonNull(date);
            Objects.requireNonNull(stageLabel);
        }
        boolean beats(Daily best) {
            if (best == null || won != best.won) return best == null || won;
            if (!won && !stageLabel.equals(best.stageLabel)) return stageLabel.compareTo(best.stageLabel) > 0;
            if (!won && clearedRooms != best.clearedRooms) return clearedRooms > best.clearedRooms;
            return seconds < best.seconds;
        }
    }
    record LastRun(Outcome outcome, boolean daily, int loop, int stage, Cause causeOfDeath,
                   String lastKiller, boolean jackpotHit, boolean resonance, double elapsedSeconds) {
        LastRun {
            Objects.requireNonNull(outcome);
            Objects.requireNonNull(causeOfDeath);
            Objects.requireNonNull(lastKiller);
        }
    }

    record State(int schemaVersion, Set<WeaponMod> mods, Set<RunEconomy.Passive> passives,
                 Set<WeaponState.Profile> weapons, Set<String> enemies, Set<RiverProp> props, Set<String> rooms,
                 Set<MillStory.Paper> papers, Set<SwitchCombo.Skill> switchCombos, Set<ModLink> modLinks,
                 Set<WeaponMod.Theme> resonances, Set<Keepsake> keepsakes,
                 int totalRuns, int totalWins, int loop2Wins, int dailyRuns, int dailyWins,
                 Double fastestWinSeconds, Double fastestLoop2WinSeconds, Daily bestDaily,
                 int totalClearedRooms, int totalChestsOpened, int totalParries, int totalPerfectParries,
                 int totalTrapKills, int totalMimicsDefeated, int jackpotCount, int highestLoop,
                 int highestStage, LastRun lastRun, WeaponState.Profile preferredStarterWeapon) {
        State {
            Objects.requireNonNull(lastRun);
            props = props == null ? Set.of() : Set.copyOf(props);
            if (preferredStarterWeapon == null || !weapons.contains(preferredStarterWeapon)
                    || !WeaponState.WEAPONS.contains(preferredStarterWeapon))
                preferredStarterWeapon = WeaponState.Profile.PISTOL;
        }
    }

    final Set<WeaponMod> mods = EnumSet.noneOf(WeaponMod.class);
    final Set<RunEconomy.Passive> passives = EnumSet.noneOf(RunEconomy.Passive.class);
    final Set<WeaponState.Profile> weapons = EnumSet.of(WeaponState.Profile.PISTOL);
    final Set<String> enemies = new TreeSet<>(), rooms = new TreeSet<>();
    final Set<RiverProp> props = EnumSet.noneOf(RiverProp.class);
    final Set<MillStory.Paper> papers = EnumSet.noneOf(MillStory.Paper.class);
    final Set<ModLink> modLinks=EnumSet.noneOf(ModLink.class);
    final Set<SwitchCombo.Skill> switchCombos = EnumSet.noneOf(SwitchCombo.Skill.class);
    final Set<WeaponMod.Theme> resonances = EnumSet.noneOf(WeaponMod.Theme.class);
    final Set<Keepsake> keepsakes = EnumSet.noneOf(Keepsake.class);
    int totalRuns, totalWins, loop2Wins, dailyRuns, dailyWins;
    Double fastestWinSeconds, fastestLoop2WinSeconds;
    Daily bestDaily;
    int totalClearedRooms, totalChestsOpened, totalParries, totalPerfectParries, totalTrapKills;
    int totalMimicsDefeated, jackpotCount, highestLoop, highestStage;
    LastRun lastRun = new LastRun(Outcome.NONE, false, 0, 0, Cause.NONE, "", false, false, 0);
    WeaponState.Profile preferredStarterWeapon = WeaponState.Profile.PISTOL;

    PlayerProfile() {}

    PlayerProfile(State s) {
        mods.addAll(s.mods);
        passives.addAll(s.passives);
        weapons.addAll(s.weapons);
        enemies.addAll(s.enemies);
        props.addAll(s.props);
        rooms.addAll(s.rooms);
        papers.addAll(s.papers);
        switchCombos.addAll(s.switchCombos);
        modLinks.addAll(s.modLinks);
        resonances.addAll(s.resonances);
        keepsakes.addAll(s.keepsakes);
        totalRuns = s.totalRuns;
        totalWins = s.totalWins;
        loop2Wins = s.loop2Wins;
        dailyRuns = s.dailyRuns;
        dailyWins = s.dailyWins;
        fastestWinSeconds = s.fastestWinSeconds;
        fastestLoop2WinSeconds = s.fastestLoop2WinSeconds;
        bestDaily = s.bestDaily;
        totalClearedRooms = s.totalClearedRooms;
        totalChestsOpened = s.totalChestsOpened;
        totalParries = s.totalParries;
        totalPerfectParries = s.totalPerfectParries;
        totalTrapKills = s.totalTrapKills;
        totalMimicsDefeated = s.totalMimicsDefeated;
        jackpotCount = s.jackpotCount;
        highestLoop = s.highestLoop;
        highestStage = s.highestStage;
        lastRun = s.lastRun;
        preferredStarterWeapon = s.preferredStarterWeapon;
    }

    State save() {
        return new State(1, Set.copyOf(mods), Set.copyOf(passives), Set.copyOf(weapons), Set.copyOf(enemies),
                Set.copyOf(props), Set.copyOf(rooms), Set.copyOf(papers), Set.copyOf(switchCombos), Set.copyOf(modLinks), Set.copyOf(resonances),
                Set.copyOf(keepsakes), totalRuns, totalWins, loop2Wins, dailyRuns, dailyWins,
                fastestWinSeconds, fastestLoop2WinSeconds, bestDaily, totalClearedRooms, totalChestsOpened,
                totalParries, totalPerfectParries, totalTrapKills, totalMimicsDefeated, jackpotCount,
                highestLoop, highestStage, lastRun, preferredStarterWeapon);
    }

    void seed(RunEconomy economy) {
        mods.forEach(economy::discover);
        weapons.forEach(economy::discover);
        passives.forEach(economy::discover);
    }

    void discover(ChambyrinthApp app) {
        for (var mod : WeaponMod.values()) if (app.economy.codexUnlocked(mod)) mods.add(mod);
        for (var gun : WeaponState.WEAPONS) if (app.economy.codexUnlocked(gun)) weapons.add(gun);
        for (var passive : RunEconomy.Passive.values()) if (app.economy.codexUnlocked(passive)) passives.add(passive);
        papers.addAll(app.story.papers());
        highestLoop = Math.max(highestLoop, app.loop.number());
        highestStage = Math.max(highestStage, app.stageNumber);
        if (totalChestsOpened >= 10) keepsakes.add(Keepsake.SLEEPING_CHEST);
    }

    void recordJackpot() { jackpotCount++; }

    void bossCleared(CampaignLoop loop, int stage) {
        if (stage == 3) {
            keepsakes.add(Keepsake.MINI_WINDMILL);
            keepsakes.add(Keepsake.MILL_RIBBON);
        } else if (stage == 5) {
            keepsakes.add(loop == CampaignLoop.FIRST ? Keepsake.TRI_CRYSTAL_KEY : Keepsake.DAWN_CREST);
        }
    }

    void finish(LastRun result, LocalDate date, int cleared) {
        lastRun = result;
        if (result.outcome == Outcome.ABANDONED) return;
        keepsakes.add(Keepsake.FLATBREAD);
        boolean won = result.outcome == Outcome.WIN_LOOP1 || result.outcome == Outcome.WIN_LOOP2;
        if (won) {
            totalWins++;
            double time = result.elapsedSeconds;
            if (fastestWinSeconds == null || time < fastestWinSeconds) fastestWinSeconds = time;
            if (result.outcome == Outcome.WIN_LOOP2) {
                loop2Wins++;
                if (fastestLoop2WinSeconds == null || time < fastestLoop2WinSeconds) fastestLoop2WinSeconds = time;
            }
        }
        if (result.daily) {
            if (won) dailyWins++;
            var daily = new Daily(date, won, result.loop + "-" + result.stage, result.elapsedSeconds, cleared);
            if (daily.beats(bestDaily)) bestDaily = daily;
        }
    }
}
