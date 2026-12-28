package com.chambyrinth;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;

/** Value-only room boundary. No scene graph, callbacks, mutable game models or projectiles. */
record RunSaveData(int schemaVersion, long runSeed, CampaignLoop loop, boolean dailyRun, LocalDate dailyDate,
                   int stageNumber, Location location, boolean workshop, boolean workshopReturning,
                   long floorSeed, boolean guaranteedChestLayout, int currentRoomId, double playerX, double playerY,
                   int tickets, boolean bossDefeated, boolean potionHintShown, double runElapsed,
                   int parryCount, int perfectParryCount, int trapKills, int clearedRooms, int chestsTaken,
                   boolean jackpotHit, boolean resonance, PlayerProfile.Cause lastDamageCause, String lastDamageSource,
                   WeaponState.State weapons, PlayerVitals.State vitals, RunEconomy.State economy,
                   ReflectShield.State reflect, SlotMachine.State machine, Map<Integer,SlotMachine.State> themeMachines,
                   Map<Integer,EventRoom.State> eventRooms, Map<Integer,RoomBounty.State> roomBounties,
                   Map<Integer,MeadowFerry.State> ferries, Map<Integer,MeadowStudyRoom.State> studyRooms,
                   List<GrassBattle.Pickup> pickups, Set<Integer> visited, Set<Integer> revealed, Set<Integer> clearedRoomIds,
                   Map<Integer,Site> rewardChestPositions, Set<Integer> defeatedMimicRoomIds, MillStory.State story) {
    enum Location { HOME, WORKSHOP, STAGE }
    record Site(double x, double y) {}

    RunSaveData {
        Objects.requireNonNull(loop);
        Objects.requireNonNull(location);
        Objects.requireNonNull(weapons);
        Objects.requireNonNull(economy);
        Objects.requireNonNull(reflect);
        Objects.requireNonNull(story);
        Objects.requireNonNull(lastDamageCause);
        Objects.requireNonNull(lastDamageSource);
        Objects.requireNonNull(reflect.room());
        Objects.requireNonNull(weapons.battleSlot().room());
        for (var event : eventRooms.values()) Objects.requireNonNull(event.type());
        for (var bounty : roomBounties.values()) Objects.requireNonNull(bounty.kind());
        if (schemaVersion != 1 || stageNumber < 1 || stageNumber > CampaignLoop.LAST_STAGE
                || dailyRun != (dailyDate != null) || workshop != (location == Location.WORKSHOP)
                || workshop && machine == null || location == Location.STAGE && !visited.contains(currentRoomId)
                || vitals.health() <= 0 || vitals.health() > vitals.maxHealth() || runElapsed < 0)
            throw new IllegalArgumentException("Invalid run checkpoint");
    }

    // Check disk coordinates against the generated floor before offering Continue.
    boolean validLocation() {
        if (location != Location.STAGE) return currentRoomId == -1;
        var map = MeadowStudyLayout.campaign(floorSeed, stageNumber);
        return map.adjacency().containsKey(currentRoomId)
                && map.adjacency().keySet().containsAll(rewardChestPositions.keySet());
    }

    static RunSaveData capture(ChambyrinthApp app) {
        return capture(app, app.playerX, app.playerY);
    }

    static RunSaveData capture(ChambyrinthApp app, double x, double y) {
        var session = app.session;
        var saves = app.saves;
        boolean stage = app.gameMap != null;
        return new RunSaveData(1, app.runSeed, app.loop, app.dailyRun, app.dailyDate, app.stageNumber,
                stage ? Location.STAGE : app.workshop ? Location.WORKSHOP : Location.HOME,
                app.workshop, saves.workshopReturning, saves.floorSeed, saves.guaranteedChestLayout,
                app.currentRoomId, x, y, app.tickets, app.bossDefeated,
                session.potionHintShown, session.runElapsed, session.parryCount, session.perfectParryCount,
                session.trapKills, app.clearedRooms, app.chestsTaken, saves.jackpotHit, saves.resonance,
                saves.lastDamageCause, saves.lastDamageSource, app.weapons.save(), app.vitals.save(),
                app.economy.save(app.stageNumber), app.reflect.save(), app.machine == null ? null : app.machine.save(),
                states(session.themeMachines, SlotMachine::save), states(session.eventRooms, EventRoom::save),
                states(session.roomBounties, RoomBounty::save),
                states(app.studyFerries, MeadowFerry::save), app.studyRooms.stream().collect(
                        java.util.stream.Collectors.toUnmodifiableMap(MeadowStudyRoom::id, MeadowStudyRoom::save)),
                app.battle == null ? List.of() : app.battle.pickups(),
                stage ? app.exploration.visitedRooms() : Set.of(), stage ? app.exploration.revealedRooms() : Set.of(),
                Set.copyOf(saves.clearedRoomIds), Map.copyOf(saves.rewardChestPositions),
                Set.copyOf(saves.defeatedMimicRoomIds), app.story.save());
    }

    private static <T,S> Map<Integer,S> states(Map<Integer,T> models, Function<T,S> save) {
        var values = new TreeMap<Integer,S>();
        models.forEach((id, model) -> values.put(id, save.apply(model)));
        return Collections.unmodifiableMap(values);
    }

    void restoreModels(ChambyrinthApp app) {
        var session = app.session;
        app.runSeed = runSeed;
        app.loop = loop;
        app.dailyRun = dailyRun;
        app.dailyDate = dailyDate;
        app.stageNumber = stageNumber;
        app.tickets = tickets;
        app.bossDefeated = bossDefeated;
        app.clearedRooms = clearedRooms;
        app.chestsTaken = chestsTaken;
        session.potionHintShown = potionHintShown;
        session.runElapsed = runElapsed;
        session.parryCount = parryCount;
        session.perfectParryCount = perfectParryCount;
        session.trapKills = trapKills;
        app.injuryTime = app.deathTime = app.poseClock = 0;
        app.lastReportText = "";
        app.story = MillStory.restore(story);
        app.weapons = WeaponState.restore(weapons);
        app.weapons.setLoop(loop);
        app.vitals = new PlayerVitals(app.weapons);
        app.vitals.restore(vitals);
        app.reflect = new ReflectShield(app.weapons, app::shieldBroken, app::shieldReady);
        app.reflect.restore(reflect);
        app.economy = new RunEconomy(runSeed, app.vitals, app.weapons, n -> app.tickets += n,
                app.settingsStore::lastGuaranteedWeapon, app.settingsStore::rememberGuaranteedWeapon);
        app.economy.restore(economy);
        app.machine = machine == null ? null : SlotMachine.restore(machine);
    }

    void restoreFloor(ChambyrinthApp app) {
        var session = app.session;
        session.themeMachines.clear();
        themeMachines.forEach((id, state) -> session.themeMachines.put(id, SlotMachine.restore(state)));
        session.roomBounties.clear();
        roomBounties.forEach((id, state) -> session.roomBounties.put(id, RoomBounty.restore(state)));
        session.eventRooms.clear();
        eventRooms.forEach((id, state) -> session.eventRooms.put(id, EventRoom.restore(state)));
        app.currentRoomId = currentRoomId;
        app.playerX = playerX;
        app.playerY = playerY;
        if (location == Location.STAGE) {
            app.exploration.restore(visited, revealed);
            var room = app.gameMap.room(currentRoomId);
            var layout = MeadowStudyLayout.forRoom(room);
            app.activeFloor = loop.label(stageNumber) + "  ·  " +
                    (layout == null ? session.roomName(room.kind()) : layout.title);
            app.battle.markRestoredCleared(clearedRoomIds);
            app.battle.restorePickups(pickups);
            app.studyFerries.forEach((id, ferry) -> {
                if (ferries.containsKey(id)) ferry.restore(ferries.get(id));
            });
            for (var study : app.studyRooms) {
                var state = studyRooms.get(study.id());
                if (state != null) study.restore(state, app.battle);
            }
        }
    }

    PlayerProfile.LastRun abandoned() {
        return new PlayerProfile.LastRun(PlayerProfile.Outcome.ABANDONED, dailyRun, loop.number(), stageNumber,
                PlayerProfile.Cause.NONE, "", jackpotHit, resonance, runElapsed);
    }
}
