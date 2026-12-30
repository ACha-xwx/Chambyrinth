package com.chambyrinth;

import java.util.*;
import static com.chambyrinth.PlayerProfile.*;

/** Owns the checkpoint lifecycle on the FX application thread. */
final class RunPersistence {
    private final ChambyrinthApp app;
    final SaveStore store;
    final PlayerProfile profile;
    final Set<Integer> clearedRoomIds = new HashSet<>(), defeatedMimicRoomIds = new HashSet<>();
    final Map<Integer,RunSaveData.Site> rewardChestPositions = new HashMap<>();
    boolean workshopReturning, guaranteedChestLayout, jackpotHit, resonance;
    long floorSeed;
    Cause lastDamageCause = Cause.UNKNOWN;
    String lastDamageSource = "";
    private boolean active;
    private RunSaveData preCombatSnapshot;
    RunSaveData restoring;
    private int countedRooms, countedChests, countedParries, countedPerfect, countedTraps;

    RunPersistence(ChambyrinthApp app, SaveStore store) {
        this.app = app;
        this.store = store;
        profile = store.loadProfile();
    }

    void start() {
        store.loadRun().ifPresent(old -> profile.lastRun = old.abandoned());
        store.deleteRun();
        profile.totalRuns++;
        if (app.dailyRun) profile.dailyRuns++;
        app.machine = null;
        jackpotHit = resonance = false;
        lastDamageCause = Cause.UNKNOWN;
        lastDamageSource = "";
        bindRun();
    }

    private void bindRun() {
        active = true;
        preCombatSnapshot = null;
        rememberCounts();
        profile.seed(app.economy);
        app.weapons.combos.onActivated = profile.switchCombos::add;
        app.weapons.onResonance = theme -> {
            resonance = true;
            profile.resonances.add(theme);
        };
    }

    void resume(RunSaveData data) {
        restoring = data;
        try {
            data.restoreModels(app);
            app.session.resetRunCodexForResume(app.weapons);
            jackpotHit = data.jackpotHit();
            resonance = data.resonance();
            lastDamageCause = data.lastDamageCause();
            lastDamageSource = data.lastDamageSource();
            bindRun();
            switch (data.location()) {
                case HOME -> app.stages.showHome();
                case WORKSHOP -> app.stages.showWorkshop(data.workshopReturning());
                case STAGE -> app.stages.startLevel(data.floorSeed());
            }
        } finally {
            restoring = null;
        }
    }

    void beginFloor(boolean returning, long seed) {
        workshopReturning = returning;
        floorSeed = seed;
        preCombatSnapshot = null;
        clearedRoomIds.clear();
        defeatedMimicRoomIds.clear();
        rewardChestPositions.clear();
        app.session.themeMachines.clear();
        app.session.openedChests.clear();
        guaranteedChestLayout = app.economy.guaranteedWeaponChestPending(app.stageNumber);
        if (restoring != null) {
            guaranteedChestLayout = restoring.guaranteedChestLayout();
            clearedRoomIds.addAll(restoring.clearedRoomIds());
            defeatedMimicRoomIds.addAll(restoring.defeatedMimicRoomIds());
            rewardChestPositions.putAll(restoring.rewardChestPositions());
        }
    }

    void attachPlayer() {
        if (restoring != null) restoring.restoreFloor(app);
        app.attachPlayer();
        if (restoring != null) {
            app.reflect.restore(restoring.reflect());
            app.weapons.slot.restore(restoring.weapons().battleSlot());
        }
        if (app.machine != null) watch(app.machine);
        app.session.themeMachines.values().forEach(this::watch);
    }

    private void watch(SlotMachine machine) {
        if (machine.strategy != null) machine.strategy.bind(app.vitals, amount -> app.tickets += amount);
        machine.onSpin = () -> {
            if (app.inPracticeMode()) return;
            if (machine.isJackpot()) {
                jackpotHit = true;
                profile.recordJackpot();
            }
            checkpoint();
        };
    }

    void beforeCombat() { beforeCombat(app.playerX, app.playerY); }

    void beforeCombat(double x, double y) {
        if (!active || app.inPracticeMode() || app.vitals.health() <= 0 || preCombatSnapshot != null) return;
        // Capture before doors, potion consumption, bounty timers and per-room parry counters change.
        preCombatSnapshot = RunSaveData.capture(app, x, y);
    }

    void cleared(int id) {
        if (app.inPracticeMode()) return;
        clearedRoomIds.add(id);
        preCombatSnapshot = null;
        checkpoint();
    }

    void checkpoint() {
        if (!active || app.inPracticeMode() || restoring != null || app.vitals.health() <= 0) return;
        boolean fighting = app.inBattle() || app.economy.inBattle();
        if (!fighting) preCombatSnapshot = null;
        saveProfile(!fighting);
        RunSaveData data = fighting ? preCombatSnapshot : RunSaveData.capture(app);
        if (data != null && !store.saveRun(data)) warn();
    }

    private void rememberCounts() {
        countedRooms = app.clearedRooms;
        countedChests = app.chestsTaken;
        countedParries = app.session.parryCount;
        countedPerfect = app.session.perfectParryCount;
        countedTraps = app.session.trapKills;
    }

    // Only bank combat counters once the encounter is committed, never on a retry.
    private void saveProfile(boolean bank) {
        if (bank) {
            profile.totalClearedRooms += app.clearedRooms - countedRooms;
            profile.totalChestsOpened += app.chestsTaken - countedChests;
            profile.totalParries += app.session.parryCount - countedParries;
            profile.totalPerfectParries += app.session.perfectParryCount - countedPerfect;
            profile.totalTrapKills += app.session.trapKills - countedTraps;
            rememberCounts();
        }
        profile.discover(app);
        if (!store.saveProfile(profile)) warn();
    }

    void suspend() {
        if (!active || app.inPracticeMode()) return;
        if (app.vitals.health() <= 0) settle(false);
        else checkpoint();
        active = false;
    }

    void settle(boolean won) {
        if (!active || app.inPracticeMode()) return;
        active = false;
        preCombatSnapshot = null;
        var outcome = !won ? Outcome.DEFEAT : app.loop == CampaignLoop.FIRST ? Outcome.WIN_LOOP1 : Outcome.WIN_LOOP2;
        profile.finish(new LastRun(outcome, app.dailyRun, app.loop.number(), app.stageNumber,
                won ? Cause.NONE : lastDamageCause, won ? "" : lastDamageSource, jackpotHit, resonance,
                app.session.runElapsed), app.dailyDate, app.clearedRooms);
        saveProfile(true);
        if (!store.deleteRun()) warn();
    }

    void visit(MeadowStudyLayout layout) {
        if (layout == null || !active || app.inPracticeMode()) return;
        profile.rooms.add(layout.name());
        if (layout == MeadowStudyLayout.THRESHING_YARD) profile.keepsakes.add(Keepsake.FLATBREAD);
    }

    boolean encountered(GrassEnemy enemy) {
        if (enemy == null || app.inPracticeMode()) return false;
        if (enemy.elite && enemy.eliteType != GrassEnemy.EliteType.NONE) {
            return recordEnemy(enemy.eliteType.name());
        }
        return recordEnemy(enemy.kind.name());
    }

    boolean recordEnemy(String key) {
        if (key == null || key.isBlank() || app.inPracticeMode()) return false;
        if (!profile.enemies.add(key)) return false;
        persistDiscovery();
        return true;
    }

    boolean recordWeapon(WeaponState.Profile weapon) {
        if (weapon == null || app.inPracticeMode()) return false;
        if (!profile.weapons.add(weapon)) return false;
        persistDiscovery();
        return true;
    }

    boolean recordProp(RiverProp prop) {
        if (prop == null || app.inPracticeMode()) return false;
        if (!profile.props.add(prop)) return false;
        persistDiscovery();
        return true;
    }

    private void persistDiscovery() {
        if (!active || app.inPracticeMode()) return;
        if (!store.saveProfile(profile)) warn();
    }

    private void warn() {
        if (app.noticeText == null) return;
        app.noticeText.setText("存档失败，请检查存储空间与目录权限");
        app.noticeTime = 5;
    }
}
