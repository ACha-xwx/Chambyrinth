package com.chambyrinth;

import com.chambyrinth.map.ExplorationState;
import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.RoomKind;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.stage.FileChooser;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Map;

import static com.almasb.fxgl.dsl.FXGL.*;

final class RunSession {
    /** In-memory checkpoint. Collections are copied, mutable game objects retain their identity. */
    record Snapshot(long runSeed,
                    CampaignLoop loop,
                    boolean dailyRun,
                    LocalDate dailyDate,
                    int stageNumber,
                    int tickets,
                    int clearedRooms,
                    int chestsTaken,
                    boolean bossDefeated,
                    String lastReportText,
                    WeaponState weapons,
                    PlayerVitals vitals,
                    RunEconomy economy,
                    ReflectShield reflect,
                    SlotMachine machine,
                    MillStory story,
                    GameMap gameMap,
                    ExplorationState exploration,
                    int currentRoomId,
                    String activeFloor,
                    double runElapsed,
                    int parryCount,
                    int perfectParryCount,
                    int trapKills,
                    boolean potionHintShown,
                    WorkshopKit savedKit,
                    RoomBounty activeBounty,
                    Map<Integer,SlotMachine> themeMachines,
                    Map<Integer,RoomBounty> roomBounties,
                    Map<Integer,EventRoom> eventRooms,
                    java.util.Set<ImageView> openedChests) {}

    Snapshot capture() {
        return new Snapshot(app.runSeed,
                app.loop,
                app.dailyRun,
                app.dailyDate,
                app.stageNumber,
                app.tickets,
                app.clearedRooms,
                app.chestsTaken,
                app.bossDefeated,
                app.lastReportText,
                app.weapons,
                app.vitals,
                app.economy,
                app.reflect,
                app.machine,
                app.story,
                app.gameMap,
                app.exploration,
                app.currentRoomId,
                app.activeFloor,
                runElapsed,
                parryCount,
                perfectParryCount,
                trapKills,
                potionHintShown,
                savedKit,
                activeBounty,
                Map.copyOf(themeMachines),
                Map.copyOf(roomBounties),
                Map.copyOf(eventRooms),
                java.util.Set.copyOf(openedChests));
    }

    void restore(Snapshot snapshot) {
        app.runSeed = snapshot.runSeed();
        app.loop = snapshot.loop();
        app.dailyRun = snapshot.dailyRun();
        app.dailyDate = snapshot.dailyDate();
        app.stageNumber = snapshot.stageNumber();
        app.tickets = snapshot.tickets();
        app.clearedRooms = snapshot.clearedRooms();
        app.chestsTaken = snapshot.chestsTaken();
        app.bossDefeated = snapshot.bossDefeated();
        app.lastReportText = snapshot.lastReportText();
        app.weapons = snapshot.weapons();
        app.weapons.setLoop(app.loop);
        app.vitals = snapshot.vitals();
        app.economy = snapshot.economy();
        app.reflect = snapshot.reflect();
        app.machine = snapshot.machine();
        app.story = snapshot.story();
        app.gameMap = snapshot.gameMap();
        app.exploration = snapshot.exploration();
        app.currentRoomId = snapshot.currentRoomId();
        app.activeFloor = snapshot.activeFloor();
        runElapsed = snapshot.runElapsed();
        parryCount = snapshot.parryCount();
        perfectParryCount = snapshot.perfectParryCount();
        trapKills = snapshot.trapKills();
        potionHintShown = snapshot.potionHintShown();
        savedKit = snapshot.savedKit();
        activeBounty = snapshot.activeBounty();
        themeMachines.clear();
        themeMachines.putAll(snapshot.themeMachines());
        roomBounties.clear();
        roomBounties.putAll(snapshot.roomBounties());
        eventRooms.clear();
        eventRooms.putAll(snapshot.eventRooms());
        openedChests.clear();
        openedChests.addAll(snapshot.openedChests());
    }

    private final ChambyrinthApp app;

    RunSession(ChambyrinthApp app) { this.app = app; }

    double runElapsed;
    int parryCount;
    int perfectParryCount;
    int trapKills;
    final Map<Integer,SlotMachine> themeMachines=new java.util.HashMap<>();
    final Map<Integer,RoomBounty> roomBounties=new java.util.HashMap<>();
    RoomBounty activeBounty;
    final Map<Integer,EventRoom> eventRooms=new java.util.HashMap<>();
    private record WorkshopKit(WeaponState weapons, PlayerVitals vitals, RunEconomy economy,
                               ReflectShield shield, SlotMachine machine, int tickets) {}
    private WorkshopKit savedKit;
    boolean potionHintShown;

    final java.util.Set<ImageView> openedChests = new java.util.HashSet<>();
    final java.util.Set<String> announcedDiscoveries = new java.util.HashSet<>();
    final java.util.Set<WeaponState.Profile> runWeapons = java.util.EnumSet.noneOf(WeaponState.Profile.class);
    final java.util.Set<String> runEnemies = new java.util.HashSet<>();
    final java.util.Set<RiverProp> runProps = java.util.EnumSet.noneOf(RiverProp.class);

    void resetRunCodex(WeaponState.Profile starter) {
        announcedDiscoveries.clear();
        runWeapons.clear();
        runEnemies.clear();
        runProps.clear();
        if (starter != null) {
            runWeapons.add(starter);
            announcedDiscoveries.add("WEAPON:" + starter.name());
        }
    }

    void resetRunCodexForResume(WeaponState weapons) {
        announcedDiscoveries.clear();
        runWeapons.clear();
        runEnemies.clear();
        runProps.clear();
        if (weapons != null) {
            for (var profile : WeaponState.WEAPONS) {
                if (weapons.unlocked(profile)) {
                    runWeapons.add(profile);
                    announcedDiscoveries.add("WEAPON:" + profile.name());
                }
            }
        }
    }

    void startNewGame() { beginRun(false); }

    void startDailyChallenge() { beginRun(true); }

    void restartCurrentRun() { beginRun(app.dailyRun); }

    private void beginRun(boolean daily) {
        app.dailyRun = daily;
        app.dailyDate = daily ? DailyChallenge.today() : null;
        if (ChambyrinthApp.ROOM_STUDY) loadNewRun();
        else app.overlays.transferTo("\u89d2\u8272\u4e4b\u5bb6", this::loadNewRun);
    }

    private void loadNewRun() {
        app.story = new MillStory();
        app.weapons = new WeaponState();
        if (!ChambyrinthApp.ROOM_STUDY)
            app.weapons.selectStarter(app.saves.profile.preferredStarterWeapon, app.saves.profile, app.dailyRun);
        app.vitals = new PlayerVitals(app.weapons);
        app.reflect = new ReflectShield(app.weapons, app::shieldBroken, app::shieldReady);
        app.iceFreeze.clear();
        app.vineBinding.clear();
        app.runSeed=ChambyrinthApp.ROOM_STUDY ? MeadowStudyRoom.SEED
                : app.dailyRun ? DailyChallenge.seed(app.dailyDate)
                : Long.getLong("demo.seed",java.util.concurrent.ThreadLocalRandom.current().nextLong());
        app.injuryTime=app.deathTime=app.poseClock=0;
        runElapsed=0;
        parryCount=0;
        perfectParryCount=0;
        trapKills=0;
        app.lastReportText="";
        resetRunCodex(app.weapons.equipped());
        savedKit=null;
        potionHintShown=false;
        app.loop=CampaignLoop.FIRST;
        app.weapons.setLoop(app.loop);
        app.stageNumber=1; app.bossDefeated=false; app.clearedRooms=0; app.chestsTaken=0;
        app.tickets = 3;
        app.economy=new RunEconomy(app.runSeed,app.vitals,app.weapons,n->app.tickets+=n,
                app.settingsStore::lastGuaranteedWeapon,app.settingsStore::rememberGuaranteedWeapon);
        if (ChambyrinthApp.ROOM_STUDY) app.stages.startLevel(app.runSeed);
        else {
            app.saves.start();
            app.stages.showHome();
        }
    }

    void enterSandbox() {
        if (app.inPracticeMode()) return;
        storeWorkshopKit();
        loadDrill(TacticalSandbox.Drill.SWITCH_COMBO);
    }

    void storeWorkshopKit() {
        app.saves.checkpoint();
        savedKit = new WorkshopKit(app.weapons,app.vitals,app.economy,app.reflect,app.machine,app.tickets);
    }

    void loadDrill(TacticalSandbox.Drill drill) {
        var sandbox = new TacticalSandbox(app, drill);
        app.stages.loadTacticalSandbox(sandbox);
    }

    void leaveSandbox() {
        app.overlays.transferTo("安全工坊", () -> {
            restoreTrainingKit();
            app.stages.showWorkshop(true);
        });
    }

    void enterTraining() {
        storeWorkshopKit();
        app.weapons=new WeaponState();
        app.vitals=new PlayerVitals(app.weapons);
        app.reflect=new ReflectShield(app.weapons, app::shieldBroken, app::shieldReady);
        app.economy=new RunEconomy(app.runSeed,app.vitals,app.weapons,n->{});
        app.tickets=1;
        app.machine=SlotMachine.trainingWorkshop(app.runSeed);
        app.machine.strategy.bind(app.vitals, amount -> app.tickets += amount);
        app.stages.loadTrainingArea(WorkshopTraining.Area.RANGE);
    }

    void retryTrainingArea() {
        if (app.training == null) return;
        var area = app.training.area;
        app.vitals.recoverForSecondLoop();
        app.weapons.refill();
        app.reflect.reset();
        app.injuryTime = 0;
        app.deathTime = 0;
        app.stages.loadTrainingArea(area);
    }

    void leaveTraining(boolean startCampaign) {
        app.settingsStore.markTrainingSeen();
        app.overlays.transferTo(startCampaign ? "运粮河 "+app.loop.label(app.stageNumber) : "安全工坊",()->{
            restoreTrainingKit();

            if (startCampaign) app.stages.startCampaignStage();
            else app.stages.showWorkshop(true);
        });
    }

    void restoreTrainingKit() {
        app.weapons=savedKit.weapons();app.vitals=savedKit.vitals();app.economy=savedKit.economy();
        app.reflect=savedKit.shield();app.machine=savedKit.machine();app.tickets=savedKit.tickets();
        savedKit=null;
    }

    String floorCaption() {
        return app.activeFloor.equals("654184 角色之家") ? "角色之家" : app.activeFloor;
    }

    void startSecondLoop() {
        if (!app.loop.canRepeat(app.stageNumber, app.bossDefeated)) return;
        app.tickets++;
        app.vitals.recoverForSecondLoop();
        app.weapons.refill();
        app.loop = CampaignLoop.SECOND;
        app.weapons.setLoop(app.loop);
        app.stageNumber = 1;
        app.stages.startCampaignStage();
    }

    void advanceStage() {
        app.tickets++;
        if(app.stageNumber==CampaignLoop.LAST_STAGE) {
            app.overlays.result(true);
            return;
        }
        app.stageNumber++;
        if(CampaignLoop.workshopBefore(app.stageNumber)) app.showWorkshop();
        else app.stages.startCampaignStage();
    }

    String buildRunReport(boolean won) {
        StringBuilder report = new StringBuilder("Chambyrinth \u672c\u5730\u6218\u62a5\n");
        if (app.dailyRun) report.append("\u65e5\u671f\uff1a").append(app.dailyDate).append('\n');
        report.append("\u6a21\u5f0f\uff1a").append(app.dailyRun ? "\u6bcf\u65e5\u6311\u6218" : "\u666e\u901a");
        if (app.loop == CampaignLoop.SECOND) report.append(" \u00b7 \u4e8c\u5468\u76ee");
        report.append('\n');
        report.append("\u79cd\u5b50\uff1a").append(app.runSeed).append("\n")
                .append("关卡：").append(app.loop.label(app.stageNumber)).append("\n")
                .append("\u7ed3\u679c\uff1a").append(won ? "\u901a\u5173" : "\u5931\u8d25").append("\n")
                .append("\u7528\u65f6\uff1a").append(formatDuration(runElapsed)).append("\n")
                .append("\u67aa\u68b0\uff1a").append(app.weapons.equipped().displayName).append("\n")
                .append("\u6d41\u6d3e\uff1a").append(archetypeText()).append("\n")
                .append("\u914d\u4ef6\uff1a").append(app.weapons.loadoutText()).append("\n")
                .append("\u80fd\u529b\uff1a").append(app.economy.passiveText()).append("\n")
                .append("\u5f39\u53cd\uff1a\u666e\u901a ").append(parryCount - perfectParryCount)
                .append(" / \u5b8c\u7f8e ").append(perfectParryCount).append("\n")
                .append("\u673a\u5173\u51fb\u6740\uff1a").append(trapKills).append("\n")
                .append("\u6e05\u623f\uff1a").append(app.clearedRooms).append("\n")
                .append("\u5f00\u7bb1\uff1a").append(app.chestsTaken).append("\n")
                .append("\u91d1\u5e01\uff1a").append(app.vitals.coins());
        return report.toString();
    }

    private String archetypeText() {
        var themes = app.economy.resonances().stream().map(theme -> theme.name).toList();
        if (!themes.isEmpty()) return String.join(" \u00b7 ", themes);
        String passive = app.economy.passiveText();
        return passive.isEmpty() ? "\u672a\u5f62\u6210" : passive;
    }

    static String formatDuration(double seconds) {
        long total = Math.max(0, Math.round(seconds));
        return String.format("%d:%02d", total / 60, total % 60);
    }

    void copyRunReport() {
        var content = new ClipboardContent();
        content.putString(app.lastReportText);
        Clipboard.getSystemClipboard().setContent(content);
        app.noticeText.setText("\u6218\u62a5\u5df2\u590d\u5236");
        app.noticeTime = 1.5;
    }

    void exportRunReport() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("\u5bfc\u51fa\u672c\u5730\u6218\u62a5");
        chooser.setInitialFileName("chambyrinth-report-" + (app.dailyRun ? app.dailyDate : LocalDate.now()) + ".txt");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("\u6587\u672c\u6587\u4ef6", "*.txt"));
        var file = chooser.showSaveDialog(getPrimaryStage());
        if (file == null) return;
        try {
            Files.writeString(file.toPath(), app.lastReportText, StandardCharsets.UTF_8);
            app.noticeText.setText("\u6218\u62a5\u5df2\u5bfc\u51fa");
            app.noticeTime = 1.5;
        } catch (IOException ex) {
            app.noticeText.setText("\u5bfc\u51fa\u5931\u8d25");
            app.noticeTime = 1.5;
        }
    }
    boolean bossFloor() { return app.stageNumber == 3 || app.stageNumber == 4 || app.stageNumber == 5; }
    String roomName(RoomKind kind) {
        return switch (kind) {
            case ENTRANCE -> "安全入口";
            case COMBAT -> "草坪房间";
            case CHEST -> "宝箱房";
            case SHOP -> "商店";
            case ELITE -> "精英房";
            case EVENT -> eventRooms.containsKey(app.currentRoomId)?eventRooms.get(app.currentRoomId).type.title:"事件房";
            case EXIT -> switch (app.stageNumber) {
                case 3 -> app.bossDefeated ? "试炼通过" : DealerBattle.NAME;
                case 4 -> MillBattle.NAME;
                case 5 -> SlimeIntroduction.NAME;
                default -> "传送门";
            };
        };
    }
}
