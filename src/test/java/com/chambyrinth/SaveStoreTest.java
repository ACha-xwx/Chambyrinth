package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import com.chambyrinth.map.*;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class SaveStoreTest {
    @TempDir Path dir;

    private ChambyrinthApp fresh() {
        var app = new ChambyrinthApp(new SaveStore(dir));
        app.runSeed = Long.MIN_VALUE + 731;
        app.currentRoomId = -1;
        app.tickets = 3;
        app.economy = new RunEconomy(app.runSeed, app.vitals, app.weapons, n -> app.tickets += n);
        app.saves.start();
        return app;
    }

    @Test void profileRoundTripAndAtomicReplacement() throws Exception {
        var store = new SaveStore(dir);
        var p = store.loadProfile();
        assertEquals(Set.of(WeaponState.Profile.PISTOL), p.weapons);
        assertNull(p.fastestWinSeconds);
        assertTrue(store.saveProfile(p));
        p.mods.add(WeaponMod.SPLITTER);
        p.passives.add(RunEconomy.Passive.HEART);
        p.weapons.add(WeaponState.Profile.SMG);
        p.enemies.addAll(List.of("SLIME_HEART", "MIMIC"));
        p.rooms.add("THRESHING_YARD");
        p.papers.add(MillStory.Paper.LAST);
        p.switchCombos.add(SwitchCombo.Skill.RAPID);
        p.resonances.add(WeaponMod.Theme.PRISM);
        p.preferredStarterWeapon = WeaponState.Profile.SMG;
        p.totalRuns = 7;
        p.dailyRuns = 2;
        p.totalParries = 88;
        p.totalClearedRooms = 23;
        p.jackpotCount = 2;
        p.bossCleared(CampaignLoop.FIRST, 4);
        p.bossCleared(CampaignLoop.SECOND, 5);
        p.finish(new PlayerProfile.LastRun(PlayerProfile.Outcome.WIN_LOOP2, true, 2, 5,
                PlayerProfile.Cause.NONE, "", true, true, 721.75), LocalDate.of(2026,12,28), 13);
        p.finish(new PlayerProfile.LastRun(PlayerProfile.Outcome.DEFEAT, true, 1, 3,
                PlayerProfile.Cause.BOSS, "磨偶", false, false, 200), LocalDate.of(2026,12,29), 5);
        assertTrue(store.saveProfile(p));
        assertFalse(Files.exists(dir.resolve("profile.json.tmp")));
        assertTrue(Files.readString(dir.resolve("profile.json")).contains("磨偶"));
        var loaded = new SaveStore(dir).loadProfile();
        assertEquals(p.save(), loaded.save());
        assertEquals(721.75, loaded.fastestLoop2WinSeconds);
        assertTrue(loaded.bestDaily.won());
        assertEquals(1, loaded.dailyWins);
        assertEquals(1, loaded.loop2Wins);
        assertTrue(loaded.keepsakes.contains(PlayerProfile.Keepsake.MILL_RIBBON));
        loaded.preferredStarterWeapon = WeaponState.Profile.SNIPER;
        assertTrue(store.saveProfile(loaded));
        var app = fresh();
        assertEquals(WeaponState.Profile.PISTOL, app.saves.profile.preferredStarterWeapon);
        assertTrue(app.economy.codexUnlocked(WeaponMod.SPLITTER));
        assertFalse(app.weapons.owns(WeaponMod.SPLITTER));
    }

    @Test void missingCorruptAndUnsupportedFilesDoNotOfferContinue() throws Exception {
        var store = new SaveStore(dir);
        assertTrue(store.loadRun().isEmpty());
        for (String broken : List.of("{", "null", "[]", "{\"schemaVersion\":2}", "{\"schemaVersion\":1}")) {
            Files.writeString(dir.resolve("active_run.json"), broken);
            Files.writeString(dir.resolve("profile.json"), broken);
            assertTrue(store.loadRun().isEmpty());
            assertEquals(new PlayerProfile().save(), store.loadProfile().save());
        }
        var app = fresh();
        app.saves.checkpoint();
        var path = dir.resolve("active_run.json");
        String json = Files.readString(path);
        Files.writeString(path, json.replace("\"schemaVersion\":1", "\"schemaVersion\":99"));
        assertTrue(store.loadRun().isEmpty());
        Files.writeString(path, json.substring(0, json.length()/2));
        assertTrue(store.loadRun().isEmpty());
    }

    @Test void workshopRestoresMachineCursorAndPendingPrizes() {
        var app = fresh();
        app.workshop = true;
        app.saves.beginFloor(true, 0);
        app.machine = new SlotMachine(null, true, 85);
        for (int i=0; i<3; i++) assertTrue(app.machine.spin(app.weapons, 1, () -> {}));
        assertFalse(app.machine.prizes().isEmpty());
        app.playerX = 37.125;
        app.playerY = -26.75;
        app.saves.checkpoint();
        var data = new SaveStore(dir).loadRun().orElseThrow();
        assertEquals(RunSaveData.capture(app), data);
        assertTrue(data.workshopReturning());
        assertEquals(RunSaveData.Location.WORKSHOP, data.location());
        var restored = SlotMachine.restore(data.machine());
        assertEquals(app.machine.prizes(), restored.prizes());
        for (int i=0; i<8; i++) {
            assertTrue(app.machine.spin(app.weapons, 1, () -> {}));
            assertTrue(restored.spin(app.weapons, 1, () -> {}));
            assertEquals(app.machine.save(), restored.save());
        }
    }

    @Test void stageRestoresEquipmentEconomyAndWorldState() {
        var app = fresh();
        app.stageNumber = 3;
        app.loop = CampaignLoop.SECOND;
        app.dailyRun = true;
        app.dailyDate = LocalDate.of(2026,12,29);
        app.gameMap = MeadowStudyLayout.campaign(78, 3);
        app.exploration = new ExplorationState(app.gameMap);
        app.currentRoomId = app.gameMap.entranceId();
        app.exploration.enter(app.currentRoomId);
        app.saves.beginFloor(false, 78);
        app.economy.enterFreshFloor(3, 2);
        app.economy.beginBattle();
        app.economy.clearBattle();
        var shop = app.economy.shop(3, 2);
        app.economy.putInBelt(RunEconomy.Potion.POWER);
        assertTrue(app.economy.purchase(shop, 0, true));
        int credit = app.economy.shopCredit(shop);
        assertTrue(credit > 0);
        app.economy.chest(3, 1, RunEconomy.ChestKind.ELITE);
        assertTrue(app.economy.choose(4, app.economy.passives(4).getFirst()));
        app.weapons.unlock(WeaponState.Profile.SMG);
        for (var gun : app.weapons.unlockedWeapons()) {
            for (var mod : List.of(WeaponMod.POWER, WeaponMod.SPLITTER, WeaponMod.FUSE)) {
                app.weapons.acquire(mod);
                assertTrue(app.weapons.install(gun, mod));
            }
        }
        app.weapons.combos.activate(new SwitchCombo.Move(SwitchCombo.Skill.RAPID, false, null, false));
        app.weapons.select(WeaponState.Profile.SMG);
        app.weapons.advance(1);
        app.weapons.fire(false);
        app.weapons.slot.enterRoom(8, 2);
        app.weapons.slot.perfectParry();
        app.vitals.enableLastStand();
        app.session.themeMachines.put(4, SlotMachine.chestMachine(42));
        var event = new EventRoom(EventRoom.Type.TRIAL, 76);
        event.finishTrial(true);
        app.session.eventRooms.put(3, event);
        app.session.roomBounties.put(1, new RoomBounty(RoomBounty.Kind.TRAP_KILL, 1, 30, 2));
        app.saves.rewardChestPositions.put(1, new RunSaveData.Site(4.5, 6));
        app.saves.defeatedMimicRoomIds.add(1);
        app.saves.clearedRoomIds.add(1);
        app.story.introduced = app.story.shared = app.story.answeredKnock = true;
        app.story.keep(MillStory.Paper.ORDER);
        app.story.enterFloor(app.gameMap);
        app.saves.checkpoint();
        assertFalse(Files.exists(dir.resolve("active_run.json.tmp")));
        var data = new SaveStore(dir).loadRun().orElseThrow();
        assertEquals(RunSaveData.capture(app), data);
        var restored = new ChambyrinthApp(new SaveStore(dir));
        data.restoreModels(restored);
        assertEquals(data.weapons(), restored.weapons.save());
        assertEquals(data.vitals(), restored.vitals.save());
        assertEquals(data.story(), restored.story.save());
        assertEquals(data.economy(), restored.economy.save(3));
        assertEquals(credit, restored.economy.shopCredit(restored.economy.shop(3, 2)));
        assertTrue(restored.economy.opened(3, 1));
        assertTrue(restored.vitals.lastStandAvailable());
        assertTrue(EventRoom.restore(data.eventRooms().get(3)).used());
        assertTrue(data.resonance());
        assertTrue(restored.saves.profile.switchCombos.contains(SwitchCombo.Skill.RAPID));
        assertTrue(restored.saves.profile.resonances.contains(WeaponMod.Theme.PRISM));
    }

    @Test void midCombatSuspendUsesFrozenEntryAndSettlementDeletesRun() {
        var app = fresh();
        app.playerX = 104.5;
        app.tickets = 7;
        app.vitals.setHealth(5);
        app.vitals.setShield(4);
        app.economy.putInBelt(RunEconomy.Potion.POWER);
        var entry = RunSaveData.capture(app);
        app.playerX = 120;
        app.saves.beforeCombat(104.5, app.playerY);
        app.economy.beginBattle();
        app.tickets--;
        app.economy.drink();
        app.vitals.setHealth(1);
        app.vitals.setShield(0);
        app.weapons.spendEnergy(10);
        app.playerX = 600;
        app.session.parryCount = 2;
        app.saves.checkpoint();
        assertEquals(entry, app.saves.store.loadRun().orElseThrow());
        app.saves.settle(false);
        assertTrue(app.saves.store.loadRun().isEmpty());
        assertEquals(2, app.saves.store.loadProfile().totalParries);
        app.saves.checkpoint();
        assertTrue(app.saves.store.loadRun().isEmpty());
    }

    private static void onFx(Runnable checks) throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) {}
        var test = new FutureTask<Void>(checks, null);
        Platform.runLater(test);
        test.get(10, TimeUnit.SECONDS);
    }

    @Test void clearedRoomRemovesPreSpawnedEnemiesWithoutRewards() throws Exception {
        onFx(() -> {
            var template = new RoomTemplate("arena", RoomShape.RECTANGLE, 32, 24, List.of(),
                    new RoomTemplate.Point(0, 0), List.of());
            var node = new RoomNode(0, RoomKind.COMBAT, 0, 0, template, Map.of(DoorSide.NORTH,1));
            var map = new GameMap(42, List.of(node), 0, 0, Map.of());
            var world = new GrassBattle.World() {
                int removed;
                public Entity place(Node node, Point2D at, int depth) { return new Entity(); }
                public void remove(Entity e) { removed++; }
                public void hurt(int damage) {}
                public ReflectShield reflector() { return new ReflectShield(); }
                public void hazard(FloorHazard.Type type) {}
                public void reward(int coins, int energy) { fail("duplicate reward"); }
                public void cleared(int id, Point2D chest) { fail("duplicate clear"); }
            };
            var walls = new ArrayList<SolidBounds>();
            var battle = new GrassBattle(map, walls, new ShotField(walls), world, 3, null);
            int count = battle.enemyFeet().size();
            assertTrue(count > 0);
            battle.markRestoredCleared(Set.of(0));
            battle.markRestoredCleared(Set.of(0));
            assertEquals(count, world.removed);
            assertTrue(battle.enemyFeet().isEmpty());
            battle.enter(0, Point2D.ZERO);
            assertFalse(battle.locked());
            var ferry = new MeadowFerry(node, MeadowStudyLayout.CHANNEL_MEADOW, world);
            assertTrue(ferry.interact(24, -27));
            ferry.advance(.5, 24, -27);
            var resumed = new MeadowFerry(node, MeadowStudyLayout.CHANNEL_MEADOW, world);
            resumed.restore(ferry.save());
            assertTrue(resumed.onDeck(24, -4));
            assertEquals(ferry.advance(.1, 24, -4), resumed.advance(.1, 24, -4));
        });
    }

    @Test void suspendAndRestartDoNotDuplicateRunRecords() {
        var app = fresh();
        app.session.parryCount = 3;
        app.clearedRooms = 2;
        app.saves.checkpoint();
        app.saves.suspend();
        var store = new SaveStore(dir);
        assertEquals(3, store.loadProfile().totalParries);
        assertEquals(2, store.loadProfile().totalClearedRooms);
        assertTrue(store.loadRun().isPresent());
        var next = fresh();
        assertEquals(PlayerProfile.Outcome.ABANDONED, next.saves.profile.lastRun.outcome());
        assertTrue(store.loadRun().isEmpty());
        next.saves.settle(true);
        next.saves.suspend();
        assertEquals(1, store.loadProfile().totalWins);
        assertEquals(2, store.loadProfile().totalRuns);
    }

    @Test void directoryOverrideIsSharedAcrossStoreInstances() throws Exception {
        var key = "chambyrinth.saveDir";
        String previous = System.getProperty(key);
        try {
            System.setProperty(key, dir.toString());
            var p = new PlayerProfile();
            p.totalRuns = 9;
            assertTrue(new SaveStore().saveProfile(p));
            assertEquals(9, new SaveStore().loadProfile().totalRuns);
            assertTrue(Files.isRegularFile(dir.resolve("profile.json")));
        } finally {
            if (previous == null) System.clearProperty(key);
            else System.setProperty(key, previous);
        }
    }

    @Test void corruptEconomyFieldsInvalidateContinue() throws Exception {
        var app = fresh();
        app.economy.prepareChest(1, 3, RunEconomy.ChestKind.NORMAL);
        app.economy.shop(1, 4);
        app.economy.putInBelt(RunEconomy.Potion.POWER);
        app.economy.drink();
        app.saves.checkpoint();
        var file = dir.resolve("active_run.json");
        String valid = Files.readString(file);
        assertTrue(app.saves.store.loadRun().isPresent());
        for (String corrupt : List.of(
                valid.replace("\"kind\":\"NORMAL\"", "\"kind\":null"),
                valid.replace("\"key\":{\"stage\":1,\"id\":3}", "\"key\":null"),
                valid.replace("\"key\":{\"stage\":1,\"id\":4}", "\"key\":null"),
                valid.replace("\"loopNumber\":1", "\"loopNumber\":0"),
                valid.replace("\"POWER\":2", "\"POWER\":0"))) {
            assertNotEquals(valid, corrupt);
            Files.writeString(file, corrupt);
            assertTrue(app.saves.store.loadRun().isEmpty());
        }
    }

    @Test void corruptLastRunFallsBackToFreshProfile() throws Exception {
        var store = new SaveStore(dir);
        var profile = new PlayerProfile();
        profile.totalRuns = 8;
        assertTrue(store.saveProfile(profile));
        var path = dir.resolve("profile.json");
        String valid = Files.readString(path);
        for (String field : List.of("outcome", "causeOfDeath", "lastKiller")) {
            String corrupt = valid.replaceFirst("\"" + field + "\":\"[^\"]*\"", "\"" + field + "\":null");
            assertNotEquals(valid, corrupt);
            Files.writeString(path, corrupt);
            assertEquals(new PlayerProfile().save(), store.loadProfile().save());
        }
    }

    @Test void fatalBarrelSettlesBeforeTheDeathAnimationEnds() throws Exception {
        onFx(() -> {
            var app = fresh();
            app.mode = RunMode.PLAYING;
            app.equippedGun = new HeldWeapon();
            app.shots = new ShotField(app.solidBounds);
            app.vitals.setShield(0);
            app.vitals.setHealth(2);
            app.saves.checkpoint();
            assertTrue(app.saves.store.loadRun().isPresent());
            app.createCombatWorld().fireBarrelHit(2);
            assertEquals(0, app.vitals.health());
            app.beginDying(.016);
            assertEquals(RunMode.DYING, app.mode);
            assertFalse(Files.exists(dir.resolve("active_run.json")));
            var settled = app.saves.store.loadProfile();
            assertEquals(PlayerProfile.Outcome.DEFEAT, settled.lastRun.outcome());
            assertEquals(PlayerProfile.Cause.FIRE, settled.lastRun.causeOfDeath());
            app.saves.settle(false);
            app.onExit();
            assertEquals(settled.save(), app.saves.store.loadProfile().save());
        });
    }

    @Test void tutorialParriesDoNotEnterEitherSaveLayer() throws Exception {
        onFx(() -> {
            var app = fresh();
            app.shots = new ShotField(app.solidBounds);
            app.noticeText = new javafx.scene.control.Label();
            app.training = new WorkshopTraining(WorkshopTraining.Area.SHIELD, null, null);
            var world = app.createCombatWorld();
            var perfect = new ReflectShield.ContactResult(ReflectShield.Interception.PERFECT, 0, 1);
            world.reflected(Point2D.ZERO, perfect);
            app.training = null;
            world.reflected(Point2D.ZERO, perfect);
            app.saves.checkpoint();
            var saved = app.saves.store.loadRun().orElseThrow();
            var profile = app.saves.store.loadProfile();
            assertEquals(1, saved.parryCount());
            assertEquals(1, saved.perfectParryCount());
            assertEquals(1, profile.totalParries);
            assertEquals(1, profile.totalPerfectParries);
        });
    }

    @Test void cancelledTrialCannotReuseEarlierEntryResources() {
        var app = fresh();
        app.saves.beforeCombat();
        app.saves.checkpoint();
        app.tickets = 8;
        app.saves.beforeCombat();
        app.economy.beginBattle();
        app.tickets = 0;
        app.saves.suspend();
        assertEquals(8, app.saves.store.loadRun().orElseThrow().tickets());
    }

    @Test void workshopOffersKeepTheirOrderOnBothPassiveFloors() {
        for (int stage : List.of(4, 5)) {
            var app = fresh();
            app.stageNumber = stage;
            app.workshop = true;
            app.machine = new SlotMachine(null, false, stage);
            var offers = app.economy.passives(stage);
            assertEquals(3, offers.size());
            app.saves.checkpoint();
            var saved = app.saves.store.loadRun().orElseThrow();
            assertEquals(offers, saved.economy().deals().get(stage));
            var resumed = new ChambyrinthApp(new SaveStore(dir));
            saved.restoreModels(resumed);
            assertEquals(offers, resumed.economy.passives(stage));
            assertTrue(resumed.economy.choose(stage, offers.getFirst()));
            assertFalse(resumed.economy.passivePending(stage));
        }
    }
}
