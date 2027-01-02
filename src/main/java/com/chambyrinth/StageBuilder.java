package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.ExplorationState;
import com.chambyrinth.map.MeadowLayout;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import com.almasb.fxgl.entity.Entity;
import com.almasb.fxgl.entity.components.CollidableComponent;
import com.almasb.fxgl.physics.BoundingShape;
import com.almasb.fxgl.physics.HitBox;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.random.RandomGenerator;

import static com.almasb.fxgl.dsl.FXGL.*;

final class StageBuilder {
    private final ChambyrinthApp app;

    StageBuilder(ChambyrinthApp app) { this.app = app; }

    final List<Entity> sceneEntities = new ArrayList<>();
    Label ferryHint, ferryPrompt;
    private MeadowStudyLayout studyCheckpoint = MeadowStudyLayout.THRESHING_YARD;
    PracticeDamageMeter practiceMeter;
    Label practiceReadout;
    Entity practiceTarget;
    Image river;
    MeadowFx entranceButterfly;

    void restartStudy(MeadowStudyLayout layout) {
        studyCheckpoint = layout;
        app.session.startNewGame();
    }

    void showHome() {
        app.saves.beginFloor(false, 0);
        app.gameMap = null;
        app.exploration = null;
        app.activeFloor = "654184 角色之家";
        app.currentRoomId = -1;
        app.uiLayer.getChildren().clear();
        prepareFloor();
        buildIndoorFloor(IndoorPlan.HOME);
        setFloorZoom();
        addMat("bed-rug", -102, -150);
        addFurnishing("bed", -96, -155);
        addFurnishing("nightstand", -55, -150);
        addFurnishing("shelf", 17, -157);
        addFurnishing("stairs", -247, -99);
        addFurnishing("pantry", 179, -156);
        addFurnishing("crates", 89, -141);
        addFurnishing("plant-pot", 209, -103);
        addMat("home-rug", -100, 28);
        addHomeStation("table", "home-codex-desk", "总图鉴与战绩簿", -68, 48);
        addFurnishing("low-table", -239, 84);
        addFurnishing("chair-left", -254, 91);
        addFurnishing("chair-right", -189, 91);
        addHomeStation("weapon-rack", "home-weapon-rack", "武器架", 109, 77);
        for (var d : HomeKeepsakes.ALL) {
            if (!app.saves.profile.keepsakes.contains(d.key())) continue;
            var sprite = HomeKeepsakes.sprite(d);
            registerHomeFixture("home-keepsake", d.title(), d.key().name(), sprite, new Group(sprite),
                    d.x(), d.y(), d.y() - d.height()/2, d.depth());
            var solid = d.solid();
            if (solid != null) addSolidShape(solid.x(), solid.y(), solid.width(), solid.height(), Color.TRANSPARENT);
        }
        addResident(31, -50, new Rectangle2D(-68, -68, 110, 22));
        addFixture("home-note", -144, -64, "老麦的字条", "阿禾一早就得去磨坊送谷子。你来趟村口的工坊，我跟你师父在那儿等你。\n——老麦", Color.web("#d9a75c"));
        addFixture("homeExit", 216, 0, "前往工坊", "离开角色之家并进入安全工坊。", Color.web("#7dd3ad"));
        app.playerSprite.setOpacity(1);
        app.playerX = 0;
        app.playerY = 0;
        app.saves.attachPlayer();
        app.showHud();
        if (!app.settingsStore.trainingSeen())
            app.showTutorialHint(() -> "老麦在工坊等你     "+app.router.movementHint()+" 移动    右侧传送门 "
                    +app.router.bracketKey(InputRouter.Action.INTERACT));
        app.overlays.setMode(RunMode.PLAYING);
        bindCameraToPlayer();
        app.drawRoomMap();
        app.saves.checkpoint();
    }

    void showWorkshop(boolean returning) {
        boolean fromSandbox = app.sandbox != null;
        if (!fromSandbox) app.saves.beginFloor(returning, 0);
        app.gameMap=null; app.exploration=null;
        app.activeFloor = "安全工坊";
        app.currentRoomId = -1;
        app.uiLayer.getChildren().clear();
        prepareFloor(fromSandbox);
        app.workshop = true;
        if (!returning && app.saves.restoring == null) app.machine=SlotMachine.workshopStrategy(app.loop.isOpening(app.stageNumber),app.loop.seed(app.runSeed)+37L*app.stageNumber);
        if(app.economy.passivePending(app.stageNumber)) {
            addFixture("能力选择",24,91,"能力老虎机","三选一，本局生效，不消耗改枪券。",Color.GOLD);
        }
        buildIndoorFloor(IndoorPlan.WORKSHOP);
        setFloorZoom();
        addFurnishing("coal", -151, -93);
        addFurnishing("supply-shelf", -15, -123);
        addFurnishing("supply-shelf", 128, -123);
        addFurnishing("stock", -160, 15);
        addMat("shop-mat", 10, 35);
        addFurnishing("display-counter", -11, 41);
        addFurnishing("display-end", 124, 60);
        addResident(-84, 96, null);
        addSolidShape(-119, 80, 70, 16, Color.TRANSPARENT);
        addFixture("改枪老虎机", -70, -42, "改枪老虎机", "投入一张改枪券，三个相同图案连成一线就能铸出配件。", Color.web("#e1b45e"));
        addFixture("试射靶", 73, -101, "试射位", "工坊内左键免费试射\nDPS 为最近一秒伤害", Color.web("#d07852"));
        addFixture("workshopExit", 152, 20, "进入 "+app.loop.label(app.stageNumber), "离开工坊，进入草坪。", Color.web("#79d5ac"));
        app.playerX = returning ? 146 : -140;
        app.playerY = returning ? 43 : 0;
        if (fromSandbox) app.attachPlayer(true);
        else app.saves.attachPlayer();
        app.showHud();
        if (app.loop.isOpening(app.stageNumber) && !app.settingsStore.trainingSeen())
            app.showTutorialHint(() -> "右侧出口 "+app.router.bracketKey(InputRouter.Action.INTERACT)+"    新手教程或直接出发");
        else if (app.economy.passivePending(app.stageNumber))
            app.showTutorialHint(() -> (app.stageNumber == 4 ? "走近转机 " + app.router.bracketKey(InputRouter.Action.INTERACT)
                    + " 改枪    " : "水闸的灯还亮着    ") + app.router.bracketKey(InputRouter.Action.STORY_JOURNAL)+" 问师父");
        app.overlays.setMode(RunMode.PLAYING);
        bindCameraToPlayer();
        app.drawRoomMap();
        if (!fromSandbox) app.saves.checkpoint();
    }

    void loadTacticalSandbox(TacticalSandbox sandbox) {
        app.uiLayer.getChildren().clear();
        prepareFloor();
        app.sandbox = sandbox;
        var room = TacticalSandbox.ROOM;
        app.currentRoomId = room.id();
        app.activeFloor = sandbox.drill.title;
        var doors = room.doorSides();
        var ground = RoomLandscape.meadow(544,288,false,doors,app.art.grass,73,List.of());
        addWorldNode(ground,null,-272,-144,false);
        buildWalls(-272,-144,34,18,false,doors);
        addFixture("sandbox-console",-192,-46,"切换演练项目","",Color.GOLD);
        if (sandbox.drill.pad != null)
            addFixture("sandbox-pad",-138,76,sandbox.drill.pad,"",Color.GOLD);
        app.combatWorld = app.createCombatWorld();
        app.battleDoors = new BattleDoors(app.solidBounds,app.combatWorld,app.art.paving);
        app.battle = new GrassBattle(room,app.solidBounds,app.shots,app.combatWorld,app.battleDoors);
        app.playerX = -156;
        app.playerY = 0;
        app.attachPlayer();
        app.showHud();
        sandbox.attach(getAppWidth());
        setFloorZoom();
        app.overlays.setMode(RunMode.PLAYING);
        var viewport = getGameScene().getViewport();
        int width = Math.max(288,(int)Math.ceil(getAppWidth()/viewport.getZoom()/2));
        int height = Math.max(160,(int)Math.ceil(getAppHeight()/viewport.getZoom()/2));
        viewport.setBounds(-width,-height,width,height);
        bindCameraToPlayer();
    }

    void loadTrainingArea(WorkshopTraining.Area area) {
        app.reflect.enterRoom(0,area.room.id());
        app.uiLayer.getChildren().clear();
        prepareFloor();
        app.currentRoomId=area.room.id();
        app.activeFloor=area.title;
        int wTiles = area.room.template().widthTiles();
        int hTiles = area.room.template().heightTiles();
        int wPx = wTiles * ChambyrinthApp.TILE;
        int hPx = hTiles * ChambyrinthApp.TILE;
        int halfW = wPx / 2;
        int halfH = hPx / 2;
        var doors=area.room.doorSides();
        var ground=RoomLandscape.meadow(wPx,hPx,false,doors,app.art.grass,31+area.ordinal(),List.of());
        WorkshopTraining.decorateGround(area, ground);
        addWorldNode(ground,null,-halfW,-halfH,false);
        buildWalls(-halfW,-halfH,wTiles,hTiles,false,doors);
        if (doors.contains(DoorSide.EAST)) {
            // Seal the upper doorway jamb and add an opaque 16x64 stone threshold matching the courtyard walls
            // so the rising BattleDoors barricade sits flush across the entire east doorway with zero void gaps.
            Canvas threshold = new Canvas(ChambyrinthApp.TILE, 64);
            var tg = threshold.getGraphicsContext2D();
            tg.setImageSmoothing(false);
            tg.setFill(Color.web("#586168"));
            tg.fillRect(0, 0, ChambyrinthApp.TILE, 64);
            for (int ty = 0; ty < 64; ty += 16) {
                tg.setFill(Color.web("#7B827B"));
                tg.fillRect(1, ty + 1, ChambyrinthApp.TILE - 2, 14);
                tg.setFill(Color.web("#92998E"));
                tg.fillRect(1, ty + 1, ChambyrinthApp.TILE - 2, 2);
                tg.setFill(Color.web("#4D565B"));
                tg.fillRect(1, ty + 14, ChambyrinthApp.TILE - 2, 1);
                tg.fillRect(0, ty, 1, 16);
                tg.fillRect(ChambyrinthApp.TILE - 1, ty, 1, 16);
            }
            addWorldNode(threshold, null, halfW, -32, false);
            boolean[][] jambCell = {{true}};
            Canvas jamb = RoomLandscape.wallRun(app.art.paving, jambCell, 0, 0, 1, false, app.stageNumber);
            addWorldNode(jamb, null, halfW, -32 - RoomLandscape.WALL_RISE, false).setZIndex(depth(-16));
            addWorldShape(halfW, -32, ChambyrinthApp.TILE, ChambyrinthApp.TILE, Color.TRANSPARENT, false, EntityType.SOLID);
        }
        // Place the workshop master watching the apprentice from the top-left timber lookout.
        var masterSprite = new ImageView(app.art.masterIdle);
        masterSprite.setViewport(new Rectangle2D(0, 0, 64, 80));
        masterSprite.setFitWidth(64);
        masterSprite.setFitHeight(80);
        masterSprite.setSmooth(false);
        app.trainingMasterView = masterSprite;
        addWorldNode(masterSprite, null, -halfW + 2, -halfH - 30, false).setZIndex(depth(-halfH + 38));
        var masterTag = app.overlays.label("工坊师父", 10, "#FFE080", true);
        masterTag.setMouseTransparent(true);
        addWorldNode(masterTag, null, -halfW + 14, -halfH + 50, false).setZIndex(depth(-halfH + 40));
        ImageView launcher=null;
        switch (area) {
            case RANGE -> {
                addTrainingWall(-148, -44, 48);
                addTrainingRange();
            }
            case MACHINE -> {
                addFurnishing("coal", 102, -96);
                addFurnishing("supply-shelf", -62, -108);
                addFixture("改枪老虎机",0,0,"练习改枪机","投券摇出三连就掉配件",Color.GOLD);
            }
            case MELEE -> {
                addTrainingWall(-148, -56, 52);
                addTrainingWall(-36, 78, 76);
                addTrainingWall(108, -52, 52);
            }
            case SHIELD -> launcher=addTrainingLauncher();
            case SUPPLIES -> {
                addFurnishing("supply-shelf", -64, -108);
                addFixture("trainingChest",WorkshopTraining.CHEST.getX(),WorkshopTraining.CHEST.getY(),
                        "练习宝箱","打开领取能量药",Color.GOLD);
            }
        }
        app.combatWorld=app.createCombatWorld();
        app.battleDoors=new BattleDoors(app.solidBounds,app.combatWorld,app.art.paving);
        app.battleDoors.close(area.room);
        app.battle=new GrassBattle(area.room,app.solidBounds,app.shots,app.combatWorld,app.battleDoors);
        app.training=new WorkshopTraining(area,launcher,app.battle,app.router);
        addWorldNode(app.training.guides,null,-halfW,-halfH,false).setZIndex(5);
        app.trainingMarker=app.overlays.label("",14,"#FFE080",true);
        app.trainingMarker.setMouseTransparent(true);
        app.trainingMarker.setOpacity(0);
        app.trainingMarker.translateXProperty().bind(app.trainingMarker.widthProperty().multiply(-.5));
        addWorldNode(app.trainingMarker,null,0,0,false).setZIndex(39500);
        Point2D spawn=switch (area) {
            case RANGE -> WorkshopTraining.RANGE_SPAWN;
            case MELEE -> WorkshopTraining.MELEE_START;
            case SHIELD -> new Point2D(-95,4);
            case MACHINE, SUPPLIES -> new Point2D(-110,0);
        };
        app.playerX=spawn.getX();app.playerY=spawn.getY();
        app.attachPlayer();
        app.showHud();
        app.training.drawGuide(new Point2D(app.playerX,app.playerY),app.dash,app.trainingMarker);
        app.trainingHud = new TrainingHud(ChambyrinthApp.pixelFontFamily, getAppWidth(), getAppHeight());
        app.trainingHint = app.trainingHud.hint;
        app.trainingFeedback = app.trainingHud.feedback;
        app.trainingMeterText = app.trainingHud.meterText;
        app.trainingMeterPanel = app.trainingHud.meterPanel;
        app.uiLayer.getChildren().add(app.trainingHud);
        app.trainingMentor = new TrainingMentorPanel(ChambyrinthApp.pixelFontFamily, app.art.masterIdle, getAppWidth(), getAppHeight());
        app.uiLayer.getChildren().add(app.trainingMentor);
        app.trainingSpotlight = new TrainingSpotlightOverlay(ChambyrinthApp.pixelFontFamily, getAppWidth(), getAppHeight());
        app.uiLayer.getChildren().add(app.trainingSpotlight);
        setFloorZoom();
        app.overlays.setMode(RunMode.PLAYING);
        // Keep the whole practice area in view while allowing smooth camera tracking in larger yards.
        var viewport=getGameScene().getViewport();
        int halfViewW=(int)Math.ceil(getAppWidth()/viewport.getZoom()/2);
        int halfViewH=(int)Math.ceil(getAppHeight()/viewport.getZoom()/2);
        int boundW = Math.max(halfViewW + 30, halfW + 48);
        int boundH = Math.max(halfViewH + 18, halfH + 36);
        viewport.setBounds(-boundW,-boundH,boundW,boundH);
        bindCameraToPlayer();
        app.trainingGuide = new TrainingGuideOverlay(app.trainingMarker, viewport, ChambyrinthApp.pixelFontFamily);
        app.uiLayer.getChildren().add(app.trainingGuide);
        app.syncTrainingGuides();
    }

    private void addTrainingWall(double x,double y,int width) {
        var wall=MeadowStudyRoom.image("weathered_wall");
        wall.setFitWidth(width+7);wall.setFitHeight(28);
        addWorldNode(wall,null,x-3,y-15,false).setZIndex(depth(y+5));
        app.solidBounds.add(new SolidBounds(x,y,width,10));
    }

    private void addTrainingRange() {
        // Three angled breakable wooden crates for hands-on pistol crosshair aiming practice (no flat gold plate).
        var crates = WorkshopTraining.RANGE_CRATES;
        for (int i = 0; i < crates.size(); i++) {
            int idx = i;
            SolidBounds bounds = crates.get(i);
            double cx = bounds.x() + bounds.width() / 2.0;
            double cy = bounds.y() + bounds.height() / 2.0;
            var box = MeadowStudyRoom.image("crate");
            box.setFitWidth(25);
            box.setFitHeight(26);
            var crateEntity = addWorldNode(box, null, cx - 12.5, cy - 17, false);
            crateEntity.setZIndex(depth(cy + 3));
            app.solidBounds.add(bounds);
            app.shots.onCrateHit(bounds, () -> {
                app.solidBounds.remove(bounds);
                app.shots.forgetWall(bounds);
                app.combatWorld.remove(crateEntity);
                app.shots.effects.play("impacts/wood-crate-break", cx, cy - 2, 56, .48);
                app.battle.refreshRoomWalls(app.currentRoomId, app.solidBounds);
                GameSound.CRATE_BREAK.play();
                if (app.training.rangeCrateBroken(idx)) {
                    app.weapons.unlock(WeaponState.Profile.SHOTGUN);
                    spawnShotgunTargetCrate();
                }
            });
        }
    }

    private void spawnShotgunTargetCrate() {
        Point2D at = WorkshopTraining.TARGET;
        var targetEntity = addTargetCrate(at);
        app.shots.onPlateHit(WorkshopTraining.TARGET_PLATE, profile -> {
            if (!app.training.targetHit(profile)) return;
            app.shots.forgetPlate(WorkshopTraining.TARGET_PLATE);
            app.combatWorld.remove(targetEntity);
            app.shots.effects.play("impacts/wood-crate-break", at.getX(), at.getY() - 4, 62, .48);
            GameSound.CRATE_BREAK.play();
        });
    }

    void addAttachmentTarget() {
        var target = addTargetCrate(AttachmentLesson.TARGET.add(0, 4));
        // A regular hit receiver (not a breakable plate) lets the real two-tile combo rule run.
        app.shots.trackHit(target, () -> AttachmentLesson.HITBOX, (amount, direction, critical) -> amount);
    }

    private Entity addTargetCrate(Point2D at) {
        var box = MeadowStudyRoom.image("crate");
        box.setFitWidth(30);
        box.setFitHeight(31);
        // Paint a crisp painted target bullseye decal onto the reinforced shotgun crate.
        var ring = new Canvas(30, 31);
        var g = ring.getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.setStroke(Color.web("#E8544A"));
        g.setLineWidth(2);
        g.strokeOval(8, 10, 14, 14);
        g.setFill(Color.web("#FFE080"));
        g.fillOval(13, 15, 4, 4);
        var group = new Group(box, ring);
        var targetEntity = addWorldNode(group, null, at.getX() - 15, at.getY() - 21, false);
        targetEntity.setZIndex(depth(at.getY() + 4));
        app.shots.effects.play("pickups/collect-burst", at.getX(), at.getY() - 6, 44, .42);
        return targetEntity;
    }

    private ImageView addTrainingLauncher() {
        var launcher=app.art.fixture("试射靶");
        addWorldNode(launcher,null,119,-34,false).setZIndex(depth(8));
        app.solidBounds.add(new SolidBounds(130,-1,36,8));
        // A short metal barrel points back along the same line as the practice seed.
        Canvas barrel=new Canvas(14,10);
        var metal=barrel.getGraphicsContext2D();
        metal.setFill(Color.web("#414b4c"));metal.fillRect(0,1,14,8);
        metal.setFill(Color.web("#98a29a"));metal.fillRect(2,2,10,2);
        metal.setFill(Color.web("#252d34"));metal.fillRect(0,3,3,4);
        metal.setFill(Color.web("#d09d61"));metal.fillRect(5,1,2,8);
        barrel.translateYProperty().bind(launcher.translateYProperty());
        addWorldNode(barrel,null,119,-11,false).setZIndex(depth(9));
        return launcher;
    }

    void startCampaignStage() {
        startLevel(app.loop.seed(app.runSeed) + app.stageNumber - 1);
    }

    void startLevel(long seed) {
        switch (chapter()) {
            case MEADOW -> startMeadow(seed);
            case BONE_DUNGEON -> throw new UnsupportedOperationException("Chapter 2");
        }
    }

    enum Chapter { MEADOW, BONE_DUNGEON }

    Chapter chapter() { return Chapter.MEADOW; }

    void startMeadow(long seed) {
        boolean restoredClearedBoss = app.session.bossFloor()
                && app.saves.restoring != null && app.saves.restoring.bossDefeated();
        if (restoredClearedBoss) app.music.silenceAfterBoss();
        else app.music.beginGrass(app.mode, app.settingsStore.musicGainProperty());
        app.saves.beginFloor(false, seed);
        if (app.saves.restoring == null) {
            app.economy.enterFreshFloor(app.stageNumber,app.loop.number());
            app.weapons.enterStage(app.stageNumber);
        }
        boolean preview = ChambyrinthApp.ROOM_STUDY && app.loop.isOpening(app.stageNumber);
        app.gameMap = preview ? MeadowStudyLayout.apply(MeadowStudyLayout.baseMap(seed,app.stageNumber))
                : MeadowStudyLayout.campaign(seed,app.stageNumber);

        app.session.roomBounties.clear();
        app.session.activeBounty=null;
        if (app.bountyHud != null) app.bountyHud.clear();
        app.exploration = new ExplorationState(app.gameMap);
        app.currentRoomId = app.gameMap.entranceId();
        app.activeFloor = app.loop.label(app.stageNumber)+"  " + app.session.roomName(app.gameMap.room(app.currentRoomId).kind());
        app.uiLayer.getChildren().clear();
        prepareFloor();
        app.bossDefeated = app.saves.restoring != null && app.saves.restoring.bossDefeated();
        for (RoomNode room : app.gameMap.rooms()) {
            if(room.kind()==RoomKind.SHOP) app.economy.shop(app.stageNumber,room.id());
            RoomBounty bounty=RoomBounty.forRoom(app.loop.seed(app.runSeed),app.stageNumber,room);
            if (bounty!=null) app.session.roomBounties.put(room.id(),bounty);
            if(room.kind()==RoomKind.EVENT) app.session.eventRooms.put(room.id(),new EventRoom(
                    EventRoom.Type.fromFixtureId(room.template().interactions().getFirst().id()),
                    app.gameMap.seed()^((long)app.stageNumber<<32)^room.id()));
            addMapRoom(room);
        }
        for (RoomNode room : app.gameMap.rooms()) drawBridgeConnections(room);
        app.meadowLighting = new MeadowLighting(app.gameMap, seed, app.stageNumber);
        app.meadowLighting.view.opacityProperty().bind(app.settingsStore.visuals().lightProperty());
        addWorldNode(app.meadowLighting.view, null, 0, 0, false).setZIndex(10000);
        app.meadowAtmosphere = new MeadowAtmosphere(app.meadowLighting,app.stageNumber,seed,app.settingsStore.visuals());
        addWorldNode(app.meadowAtmosphere.view,null,0,0,false).setZIndex(12000);

        app.combatWorld=app.createCombatWorld();
        app.battleDoors=new BattleDoors(app.solidBounds,app.combatWorld,app.art.paving,app.stageNumber);
        for (RoomNode room : app.gameMap.rooms()) app.battleDoors.markEliteEntrances(room);
        for (RoomNode room : app.gameMap.rooms()) {
            var layout = MeadowStudyLayout.forRoom(room);
            if (layout==null) continue;
            app.studyRooms.add(new MeadowStudyRoom(room,layout,app.solidBounds,app.shots,app.combatWorld,this::revealMillersNote));
            if (layout.hasBoat()) app.studyFerries.put(room.id(),new MeadowFerry(room,layout,app.combatWorld));
        }
        app.battle=new GrassBattle(app.gameMap,app.solidBounds,app.shots,app.combatWorld,app.stageNumber,app.battleDoors,app.loop);
        if (app.session.bossFloor()) {
            var exit = app.gameMap.room(app.gameMap.exitId());
            if (app.bossDefeated) {
                app.music.silenceAfterBoss();
                placeBossExit(new Point2D(exit.centerX()*16, exit.centerY()*16));
            } else app.startBoss(exit);
        }
        app.saves.rewardChestPositions.forEach((id, site) -> {
            boolean boss = app.bossDefeated && id == app.gameMap.exitId();
            addFixture(boss ? "首领宝箱" : "宝箱", site.x(), site.y(),
                    boss ? "首领宝箱" : "清房宝箱", boss ? "草坪战利品" : "战斗奖励", Color.GOLD);
            restoreChest(id);
        });
        if (!preview) {
            addWorldNode(RiverLandscape.fields(app.gameMap, app.art, app.stageNumber, dirtyWaterLayers), null, 0, 0, false).setZIndex(-100);
            if (app.loop == CampaignLoop.FIRST) addRiverStory();
        }
        setFloorZoom();
        app.playerX = app.gameMap.room(app.currentRoomId).centerX() * ChambyrinthApp.TILE;
        app.playerY = app.gameMap.room(app.currentRoomId).centerY() * ChambyrinthApp.TILE;
        if (preview && studyCheckpoint!=MeadowStudyLayout.THRESHING_YARD) {
            RoomNode sample = app.gameMap.room(studyCheckpoint.roomId);
            DoorSide side = studyCheckpoint.previewEntry;
            app.currentRoomId = sample.doors().get(side);
            app.playerX = sample.centerX()*ChambyrinthApp.TILE + side.dx()*(sample.template().widthTiles()*8+28);
            app.playerY = sample.centerY()*ChambyrinthApp.TILE + side.dy()*(sample.template().heightTiles()*8+28);
        }
        app.exploration.enter(app.currentRoomId);
        app.saves.attachPlayer();
        app.showHud();
        if (preview) {
            app.noticeText.setText("沿桥进房  F1–F2 / F4 / F6–F10 / F12 / 主键盘 3–9 选房  R 重试");
            app.noticeTime = 12;
        }
        if (app.page != null && app.floorTransfer == null) {
            app.noticeText.setText(app.router.bracketKey(InputRouter.Action.STORY_JOURNAL)+" 查看图鉴");
            app.noticeTime = 3;
        }
        app.announceRoomProps(MeadowStudyLayout.forRoom(app.gameMap.room(app.currentRoomId)));
        app.overlays.setMode(RunMode.PLAYING);
        bindCameraToPlayer();
        app.drawRoomMap();
        app.saves.checkpoint();
    }

    private void prepareFloor() {
        prepareFloor(false);
    }

    private void prepareFloor(boolean preserveKit) {
        if (!preserveKit) {
            app.reflect.reset();
            app.weapons.combos.reset();
            app.weapons.resetShootingStreaks();
        }
        app.dash.thaw();app.playerSprite.setEffect(null);
        removeWorldEntities();
        app.solidBounds.clear();
        app.bridgeRails.clear();
        dirtyWaterLayers.clear();
        trialLights.clear();
        RandomGenerator shotRandom = ChambyrinthApp.ROOM_STUDY
                ? new Random(MeadowStudyRoom.SEED)
                : app.dailyRun ? new Random(app.runSeed ^ 0x53484F545F524E47L)
                : RandomGenerator.getDefault();
        app.shots = new ShotField(app.solidBounds, shotRandom, app.uiLayer);
        app.shots.mods.weapons=app.weapons;
        app.shots.mods.discovered=link -> {
            if (app.training != null) {
                if (app.training.linkActivated(link)) app.tickets = 1;
                return;
            }
            if (app.saves.profile.modLinks.add(link) && app.combatLoadout!=null)
                app.combatLoadout.discover(link);
        };
        app.shots.setLoop(app.loop);
        app.shots.useBattleSlot(app.weapons.slot);
        app.shots.onSniperHit(amount -> app.weapons.restore(amount));
        app.shots.onResonanceEnergy(amount -> app.weapons.restore(amount));
        app.shots.onBurstFire(GameSound.BURST_PISTOL::play);
        app.chestEffects = new PixelFxLayer(app.shots.layer);
        app.shots.setOneHitKill(app.developer.oneHitKill);
        app.shots.visuals(app.settingsStore.visuals(), app.shootingCamera::kick);
        addWorldNode(app.shots.cueLayer, null, 0, 0, false).setZIndex(13000);
        addWorldNode(app.shots.bodyCueLayer, null, 0, 0, false).setZIndex(35000);
        addWorldNode(app.shots.layer, null, 0, 0, false).setZIndex(40000);
        getGameScene().getViewport().setZoom(1.0);
        getGameScene().getViewport().setBounds(-10000, -10000, 20000, 20000);
    }

    private void setFloorZoom() {
        getGameScene().getViewport().setZoom(ChambyrinthApp.WORLD_ZOOM);
    }

    void bindCameraToPlayer() {
        double zoom = getGameScene().getViewport().getZoom();
        getGameScene().getViewport().bindToEntity(app.shootingCamera.follow(app.player),
                getAppWidth() / 2.0 - ChambyrinthApp.PLAYER_FRAME_SIZE / 2 * zoom,
                getAppHeight() / 2.0 - ChambyrinthApp.PLAYER_FRAME_SIZE * 0.625 * zoom);
        getGameScene().getViewport().onUpdate(0);
    }

    void clearFloor() {
        removeWorldEntities();
        app.player = null;
    }

    void clearTrainingRoomSweep() {
        if (app.trainingRoomSweep == null) return;
        app.transferLayer.getChildren().remove(app.trainingRoomSweep.view);
        app.trainingRoomSweep = null;
    }

    private void removeWorldEntities() {
        clearTrainingRoomSweep();
        app.modalOverlay = null;
        app.menuOverlay = null;
        if (app.trainingHud != null) app.uiLayer.getChildren().remove(app.trainingHud);
        app.trainingHud = null;
        if (app.trainingMentor != null) app.uiLayer.getChildren().remove(app.trainingMentor);
        app.trainingMentor = null;
        if (app.trainingSpotlight != null) app.uiLayer.getChildren().remove(app.trainingSpotlight);
        app.trainingSpotlight = null;
        app.trainingMasterView = null;
        if (app.discoveryHud != null) app.uiLayer.getChildren().remove(app.discoveryHud);
        app.discoveryHud = null;
        app.training=null;
        app.sandbox=null;
        app.session.eventRooms.clear();
        app.tutorialCue=null;
        if (app.trainingGuide != null) {
            app.trainingGuide.dispose();
            app.uiLayer.getChildren().remove(app.trainingGuide);
            app.trainingGuide = null;
        }
        app.trainingHint=app.trainingFeedback=app.trainingMarker=app.trainingMeterText=null;
        app.trainingMeterPanel=null;
        app.studyRooms.clear();
        app.studyFerries.clear();
        app.interactables.clear();
        ferryHint = ferryPrompt = null;
        app.combatHud = null;
        app.combatVitals = null;
        app.combatLoadout = null;
        app.combatNavigation = null;
        app.combatModHint = null;
        app.miniMap = null;
        if(app.bossIntroduction!=null) {
            app.bossIntroduction.cancel();
            app.uiLayer.getChildren().remove(app.bossIntroduction.view());
            app.bossIntroduction=null;
        }
        app.treeOcclusion.clear();
        app.meadowLighting = null;
        app.meadowAtmosphere = null;
        app.page = null;
        river = null;
        practiceMeter = null;
        practiceReadout = null;
        practiceTarget = null;
        entranceButterfly=null;
        app.battleDoors=null;
        app.mimic=null;
        app.session.activeBounty=null;
        app.session.roomBounties.clear();
        if (app.bountyHud != null) app.bountyHud.clear();
        app.bountyHud = null;
        if(app.boss!=null){app.boss.dispose();app.boss=null;}
        if(app.bossHud!=null){app.uiLayer.getChildren().remove(app.bossHud);app.bossHud=null;}
        if (app.battle != null) app.battle.dispose();
        app.battle = null;
        app.workshop = false;
        app.triggerHeld = false;
        if (app.shots != null) app.shots.clearCues();
        app.shots = null;
        app.chestEffects = null;
        app.overlays.chestPanelDelay = 0;
        app.resident = null;
        app.indoorDoor = null;
        sceneEntities.forEach(getGameWorld()::removeEntity);
        sceneEntities.clear();
    }

    private void buildIndoorFloor(IndoorPlan plan) {
        var outside = StoryArt.outside(plan == IndoorPlan.HOME ? 1 : app.stageNumber);
        addWorldNode(outside,null,-outside.getWidth()/2,-outside.getHeight()/2,false).setZIndex(-100);
        int left = -plan.width * ChambyrinthApp.TILE / 2, top = -plan.height * ChambyrinthApp.TILE / 2;
        Canvas ground = new Canvas(plan.width * ChambyrinthApp.TILE, plan.height * ChambyrinthApp.TILE);
        var g = ground.getGraphicsContext2D();
        g.setImageSmoothing(false);
        var random = new Random(31L * plan.width + plan.height);
        for (int y = 0; y < ground.getHeight(); y += ChambyrinthApp.TILE)
            for (int x = 0; x < ground.getWidth(); x += ChambyrinthApp.TILE)
                if (plan.hasFloor(x + left, y + top))
                    app.art.indoorTile(g, x, y, plan == IndoorPlan.WORKSHOP, x + left >= -16 && plan == IndoorPlan.WORKSHOP, random);

        var lit = app.settingsStore.visuals().litFloor(ground,true,(x,y)->plan.hasFloor(x+left,y+top));
        addWorldNode(lit, null, left, top, false);
        for (var wall : plan.walls) addIndoorWall(plan, wall);
    }

    private void addIndoorWall(IndoorPlan plan, IndoorPlan.Wall wall) {
        int x = wall.x(), y = wall.y(), length = wall.length();
        if (wall.kind() == IndoorPlan.Kind.DOOR) {
            boolean workshop = plan == IndoorPlan.WORKSHOP;
            app.indoorDoor = new IndoorDoor(x, y, app.art.doorSheet(workshop), workshop);
            // The source wall is 48 px tall. Its bottom 32 rows are the animated door.
            int lintelHeight = IndoorPlan.RISE + IndoorPlan.THICKNESS - IndoorDoor.SIZE;
            Canvas lintel = app.art.indoorWall(plan, wall, lintelHeight);
            addWorldNode(lintel, null, x, y - IndoorPlan.RISE - 2, false).setZIndex(depth(y + 2));
            // Sort the door leaf just behind the player at the sill so a character
            // standing inside the room is drawn in front of the open doorway.
            addWorldNode(app.indoorDoor.sprite, null, x, y + 2 - IndoorDoor.SIZE, false)
                    .setZIndex(depth(y + 1));
            return;
        }
        boolean side = wall.kind() == IndoorPlan.Kind.SIDE;
        int thickness = IndoorPlan.THICKNESS;
        addSolidShape(x - (side ? 2 : 0), y - (side ? 0 : 2),
                side ? thickness : length, side ? length : thickness, Color.TRANSPARENT);
        int drawTop = y - 2;
        int bottom = y + 2;
        if (side) {
            if (plan.hasFacadeAt(x, y)) drawTop -= IndoorPlan.RISE;
            bottom += length;
        } else if (wall.kind() == IndoorPlan.Kind.FACE) drawTop -= IndoorPlan.RISE;
        Canvas visual = app.art.indoorWall(plan, wall, bottom - drawTop);
        addWorldNode(visual, null, x - (side ? 2 : 0), drawTop, false)
                .setZIndex(depth(side ? y + length : y));
    }

    private void addMapRoom(RoomNode room) {
        double centerX = room.centerX() * ChambyrinthApp.TILE;
        double centerY = room.centerY() * ChambyrinthApp.TILE;
        double width = room.template().widthTiles() * ChambyrinthApp.TILE;
        double height = room.template().heightTiles() * ChambyrinthApp.TILE;

        boolean round = room.template().shape() == RoomShape.CIRCLE;
        double left = centerX - width / 2, top = centerY - height / 2;
        long meadowSeed = app.gameMap.seed() + room.id() * 0x9E3779B97F4A7C15L;
        var obstacles=room.template().obstacles();
        var study = MeadowStudyLayout.forRoom(room);
        Canvas ground = RoomLandscape.meadow((int)width,(int)height,round,study!=null ? java.util.Set.of() : room.doorSides(),app.art.grass,
                meadowSeed,obstacles);
        if (app.stageNumber > 1) RiverLandscape.shadeFloor(ground,round,app.stageNumber);
        addWorldNode(ground,null,left,top,false);
        buildWalls(left, top, room.template().widthTiles(), room.template().heightTiles(), round, room.doorSides());
        boolean bossRoom = app.session.bossFloor() && room.kind()==RoomKind.EXIT;
        var meadow=MeadowLayout.grow(room,meadowSeed,bossRoom);
        if(room.kind()==RoomKind.ENTRANCE && !meadow.clusters().isEmpty()) {
            var perch=meadow.clusters().getFirst();
            entranceButterfly=new MeadowFx("critters/butterfly",32);
            entranceButterfly.view.opacityProperty().bind(app.settingsStore.visuals().particlesProperty());
            addWorldNode(entranceButterfly.view,null,centerX+perch.x()-16,centerY+perch.y()-38,false)
                    .setZIndex(depth(centerY+perch.y()+1));
        }
        for(var shrub:meadow.shrubs()) {
            if (study!=null && Math.abs(shrub.x())<width/2-48) continue;
            if (app.stageNumber >= 5 && nearRoomDoorway(room, shrub.x(), shrub.y())) continue;
            int shrubVariant = app.stageNumber >= 5 ? Math.floorMod((int)(shrub.x() * 7 + shrub.y() * 13), 4) : shrub.variant();
            ImageView sprite=app.art.meadowShrub(shrubVariant, app.stageNumber);
            double footX=centerX+shrub.x();
            double footY=centerY+shrub.y();
            double sortY=footY;
            if (app.stageNumber >= 5) {
                // Stage 5 shrubs are solid dead trees, stumps, and fallen logs: add tight physical collision boxes.
                double cw, ch, cyOff;
                switch (shrubVariant) {
                    case 0 -> { cw = 12; ch = 7; cyOff = 8; }   // small withered tree trunk
                    case 1 -> { cw = 24; ch = 8; cyOff = 10; }  // small fallen dead log
                    case 2 -> { cw = 14; ch = 8; cyOff = 9; }   // flat dead stump
                    default -> { cw = 40; ch = 10; cyOff = 12; } // large fallen dead log
                }
                addSolidShape(footX - cw / 2.0, footY - cyOff, cw, ch, Color.TRANSPARENT);
                sortY = footY - cyOff + ch / 2.0;
            }
            addWorldNode(sprite,null,footX-sprite.getFitWidth()/2,
                    footY-sprite.getFitHeight(),false).setZIndex(depth(sortY));
        }
        if (study==null) MeadowGrass.rows(meadow).forEach((row,strip) ->
                addWorldNode(strip,null,centerX,centerY+row,false).setZIndex(depth(centerY+row)));
        for (var obstacle : room.template().obstacles()) {
            double x = centerX + obstacle.x() * ChambyrinthApp.TILE;
            double y = centerY + obstacle.y() * ChambyrinthApp.TILE;
            ImageView visual = app.art.meadowObstacle(obstacle, app.stageNumber);
            double footX = x + obstacle.width() * ChambyrinthApp.TILE / 2.0;
            double footY = y + obstacle.height() * ChambyrinthApp.TILE;
            double sortY;
            if (study != null && obstacle.kind() == RoomTemplate.ObstacleKind.TREE) {
                addSolidShape(footX - 4, footY - 12, 8, 8, Color.TRANSPARENT);
                addSolidShape(footX - 7, footY - 4, 14, 4, Color.TRANSPARENT);
                sortY = footY-6;
            } else {
                var collision = MeadowLayout.collisionBounds(obstacle, ChambyrinthApp.TILE);
                addSolidShape(centerX + collision.x(), centerY + collision.y(), collision.width(),
                        collision.height(), Color.TRANSPARENT);
                sortY = centerY + collision.y() + collision.height()/2;
            }
            double treeLeft = footX - visual.getFitWidth() / 2;
            double treeTop = footY - visual.getFitHeight();
            addWorldNode(visual, null, treeLeft, treeTop, false).setZIndex(depth(sortY));
            if (obstacle.kind() == RoomTemplate.ObstacleKind.TREE)
                app.treeOcclusion.track(visual, treeLeft, treeTop, sortY);
        }
        for (RoomTemplate.InteractionPoint point : room.template().interactions()) {
            double x = centerX + point.position().x();
            double y = centerY + point.position().y();
            String fixtureId = switch (point.id()) {
                case "chest" -> "宝箱";
                case "shop" -> "商店";
                case "elite" -> "精英房";
                case "portal" -> "传送门";
                default -> point.id();
            };
            String description = switch (point.id()) {
                case "portal" -> "穿过传送门，前往下一站。";
                case "chest" -> "打开箱盖，查看里面的物品。";
                case "shop" -> "查看商品与价格。";
                default -> point.label();
            };
            String title = point.label();
            if (bossRoom || room.kind()==RoomKind.ELITE) continue;
            if (app.saves.defeatedMimicRoomIds.contains(room.id())) continue;
            if(room.kind()==RoomKind.CHEST && !app.saves.guaranteedChestLayout){
                Random outcome=new Random(app.gameMap.seed()^((long)room.id()*280049));
                int roll=outcome.nextInt(100);
                if(roll<35) {
                    SlotMachine slot=SlotMachine.chestMachine(outcome.nextLong());
                    app.session.themeMachines.put(room.id(),slot);
                    addFixture("主题机",x,y,slot.theme.name+"老虎机",slot.theme.name+"主题改件，最多免费 3 次",
                            Color.web(slot.theme.color));
                    continue;
                }
                if(roll>=88) {
                    fixtureId="拟态箱";
                }
            }
            installFixture(fixtureId, x, y, title, description, room.kind() == RoomKind.CHEST
                    ? Color.web("#dcaf5d") : room.kind() == RoomKind.ELITE ? Color.web("#df7758") : Color.web("#87c9a0"),
                    null, room.id());
            if (fixtureId.equals("宝箱")) restoreChest(room.id());
        }
    }

    private final List<Node> dirtyWaterLayers = new ArrayList<>();
    private final List<Node> trialLights = new ArrayList<>();

    private static boolean nearRoomDoorway(RoomNode room, double relX, double relY) {
        double hw = room.template().widthTiles() * ChambyrinthApp.TILE / 2.0;
        double hh = room.template().heightTiles() * ChambyrinthApp.TILE / 2.0;
        for (DoorSide side : room.doorSides()) {
            double dx = side.dx() * hw, dy = side.dy() * hh;
            if (Math.hypot(relX - dx, relY - dy) < 56) return true;
        }
        return false;
    }

    private void drawBridgeConnections(RoomNode room) {
        double centerX = room.centerX() * ChambyrinthApp.TILE;
        double centerY = room.centerY() * ChambyrinthApp.TILE;
        double width = room.template().widthTiles() * ChambyrinthApp.TILE;
        double height = room.template().heightTiles() * ChambyrinthApp.TILE;
        for (Map.Entry<DoorSide, Integer> door : room.doors().entrySet()) {
            if (room.id() > door.getValue()) continue;
            DoorSide side = door.getKey();
            RoomNode next = app.gameMap.room(door.getValue());
            double nextX = next.centerX() * ChambyrinthApp.TILE;
            double nextY = next.centerY() * ChambyrinthApp.TILE;
            var surface = ChambyrinthApp.ROOM_STUDY && app.stageNumber == 1 ? RiverLandscape.Surface.TIMBER
                    : RiverLandscape.surface(app.stageNumber, room, next);
            if (side == DoorSide.EAST || side == DoorSide.WEST) {
                double firstExtent = width / 2;
                double nextExtent = next.template().widthTiles() * ChambyrinthApp.TILE / 2;
                double gapLeft = Math.min(centerX + side.dx() * firstExtent, nextX - side.dx() * nextExtent);
                double gapRight = Math.max(centerX + side.dx() * firstExtent, nextX - side.dx() * nextExtent);
                addBridge(room, next, gapLeft, centerY - 32, gapRight - gapLeft, true, surface);
            } else {
                double firstExtent = height / 2;
                double nextExtent = next.template().heightTiles() * ChambyrinthApp.TILE / 2;
                double gapTop = Math.min(centerY + side.dy() * firstExtent, nextY - side.dy() * nextExtent);
                double gapBottom = Math.max(centerY + side.dy() * firstExtent, nextY - side.dy() * nextExtent);
                addBridge(room, next, centerX - 32, gapTop, gapBottom - gapTop, false, surface);
            }
        }
    }

    private void addBridge(RoomNode room, RoomNode next, double x, double y, double length,
                           boolean horizontal, RiverLandscape.Surface surface) {
        boolean timber = surface == RiverLandscape.Surface.TIMBER || surface == RiverLandscape.Surface.CROSSING;
        double pollution = RiverLandscape.bridgePollution(app.gameMap, app.stageNumber, room, next);
        if (surface == RiverLandscape.Surface.CROSSING || app.stageNumber == 4 && length >= 140) {
            if (app.stageNumber == 4) {
                var cleanCanvas = RiverLandscape.channel((int) length, horizontal, app.stageNumber, 0.0);
                var cleanWater = new ImageView(RiverLandscape.transparentSnapshot(cleanCanvas));
                cleanWater.setSmooth(false);
                double wx = x + (horizontal ? 0 : 32 - cleanCanvas.getWidth() / 2);
                double wy = y + (horizontal ? 32 - cleanCanvas.getHeight() / 2 : 0);
                addWorldNode(cleanWater, null, wx, wy, false).setZIndex(-50);
                var dirtyCanvas = RiverLandscape.channel((int) length, horizontal, app.stageNumber, pollution);
                var dirtyWater = new ImageView(RiverLandscape.transparentSnapshot(dirtyCanvas));
                dirtyWater.setSmooth(false);
                addWorldNode(dirtyWater, null, wx, wy, false).setZIndex(-49);
                dirtyWaterLayers.add(dirtyWater);
            } else {
                var water = RiverLandscape.channel((int) length, horizontal, app.stageNumber, pollution);
                addWorldNode(water, null, x + (horizontal ? 0 : 32 - water.getWidth() / 2),
                        y + (horizontal ? 32 - water.getHeight() / 2 : 0), false).setZIndex(-50);
            }
        }
        if (app.stageNumber == 3 && length >= 140) {
            boolean bossCrossing = room.kind() == RoomKind.EXIT || next.kind() == RoomKind.EXIT;
            if (bossCrossing) {
                // Flank the 1-3 Slot Spirit Boss bridge with twin crowned Trial Pillars in the canal.
                if (horizontal) {
                    placeTrialPillar(x + length / 2 - 28, y - 78, true);
                    placeTrialPillar(x + length / 2 - 28, y + 66, true);
                } else {
                    placeTrialPillar(x - 62, y + length / 2 - 41, true);
                    placeTrialPillar(x + 70, y + length / 2 - 41, true);
                }
            } else {
                // Line Stage 1-3 canal bridges with glowing bronze 9-grid Trial Pillars foreshadowing the Spirit Trial.
                int key = Math.floorMod(room.id() * 29 + next.id() * 13, 2);
                if (horizontal) {
                    double py = key == 0 ? y - 62 : y + 66;
                    placeTrialPillar(x + length / 2 - 22, py, false);
                } else {
                    double px = key == 0 ? x - 50 : x + 70;
                    placeTrialPillar(px, y + length / 2 - 33, false);
                }
            }
        }
        if (app.stageNumber == 4 && length >= 140) {
            boolean bossCrossing = room.kind() == RoomKind.EXIT || next.kind() == RoomKind.EXIT;
            int wheelW = RiverLandscape.millWidth((int) length);
            int wheelH = RiverLandscape.millHeight(wheelW);
            int key = Math.floorMod(room.id() * 31 + next.id() * 17, 4);
            if (bossCrossing) {
                // Flank the polluted 1-4 Mill Boss approach crossing with two distinct waterwheel angles.
                if (horizontal) {
                    placeMillWheel(x + (length - wheelW) / 2, y - wheelH - 14, (int) length, 2, pollution);
                    placeMillWheel(x + (length - wheelW) / 2, y + 76, (int) length, 0, pollution);
                } else {
                    placeMillWheel(x - wheelW - 14, y + (length - wheelH) / 2, (int) length, 1, pollution);
                    placeMillWheel(x + 76, y + (length - wheelH) / 2, (int) length, 3, pollution);
                }
            } else if (!timber) {
                // Rotate across all 4 waterwheel perspectives & both banks so Stage 1-4 feels rich and architectural.
                if (horizontal) {
                    int angle = switch (key) { case 0 -> 2; case 1 -> 3; case 2 -> 0; default -> 2; };
                    boolean northSide = key == 3;
                    double wy = northSide ? y - wheelH - 14 : y + 76;
                    placeMillWheel(x + (length - wheelW) / 2, wy, (int) length, angle, pollution);
                } else {
                    int angle = switch (key) { case 0 -> 0; case 1 -> 1; case 2 -> 3; default -> 1; };
                    boolean westSide = angle == 1;
                    double wx = westSide ? x - wheelW - 14 : x + 76;
                    placeMillWheel(wx, y + (length - wheelH) / 2, (int) length, angle, pollution);
                }
            }
        }
        Canvas deck = timber ? app.art.suspensionBridge((int) length, horizontal)
                : RiverLandscape.track((int) length, horizontal, app.stageNumber, app.art);
        addWorldNode(deck, null, x, y, false);
        Color rail = Color.TRANSPARENT;
        if (horizontal) {
            if (timber) addWorldNode(app.art.suspensionNearRail((int) length), null, x, y, false).setZIndex(depth(y + 56));
            else {
                Canvas nearRail = RiverLandscape.trackNearRail((int) length, app.stageNumber, app.art);
                if (nearRail != null) addWorldNode(nearRail, null, x, y, false).setZIndex(depth(y + 56));
            }
            // Seal the 1-tile doorway jamb above horizontal bridge rails so no gap sits between wall and rail.
            boolean[][] jambCell = {{true}};
            for (double jambX : new double[]{x, x + length - ChambyrinthApp.TILE}) {
                Canvas jamb = RoomLandscape.wallRun(app.art.paving, jambCell, 0, 0, 1, false, app.stageNumber);
                addWorldNode(jamb, null, jambX, y - RoomLandscape.WALL_RISE, false).setZIndex(depth(y + ChambyrinthApp.TILE));
            }
            // Moving north, the foot box hits with its top; the visible soles are at its bottom.
            addBridgeRail(x, y, length, PixelArt.HORIZONTAL_BRIDGE_DECK_TOP - ChambyrinthApp.PLAYER_FOOT_HEIGHT, true, rail);
            addBridgeRail(x, y + 56, length, 8, true, rail);
        } else {
            addBridgeRail(x, y, 8, length, false, rail);
            addBridgeRail(x + 56, y, 8, length, false, rail);
        }
    }

    private void placeTrialPillar(double px, double py, boolean grand) {
        addTrialMark(px, py, -35, claimed -> RiverLandscape.trialPillarView(grand, claimed));
    }

    // The gold layer is permanent. A cleared save needs neither the blue layer nor a replay of the wave.
    private void addTrialMark(double x, double y, int z, java.util.function.Function<Boolean, Node> draw) {
        var mark = new Group(draw.apply(true));
        if (!app.bossDefeated) {
            var blue = draw.apply(false);
            mark.getChildren().add(blue);
            trialLights.add(blue);
        }
        addWorldNode(mark, null, x, y, false).setZIndex(z);
    }

    private void lightTrialRoute(Point2D center) {
        for (Node blue : trialLights) {
            var fade = new javafx.animation.FadeTransition(javafx.util.Duration.millis(650), blue);
            fade.setToValue(0);
            fade.setOnFinished(e -> blue.setVisible(false));
            fade.play();
        }
        trialLights.clear();
        // Keep the scorch ring and three inlaid cables under the portal. Nothing blocks movement.
        addWorldNode(DealerBattle.spentDais(), null, center.getX()-128, center.getY()-64, false).setZIndex(1);
        for (int i = 0; i < DealerEncounter.PLATES.size(); i++) {
            var at = center.add(DealerEncounter.PLATES.get(i));
            var seal = RiverLandscape.entranceTrialSeal(true);
            seal.setScaleX(.5);
            seal.setScaleY(.5);
            addWorldNode(seal, null, at.getX()-32, at.getY()-32, false).setZIndex(2);
            if (app.saves.restoring == null) {
                seal.setOpacity(0);
                var fade = new javafx.animation.FadeTransition(javafx.util.Duration.millis(480), seal);
                fade.setDelay(javafx.util.Duration.millis(180 * i));
                fade.setToValue(1);
                fade.play();
            }
        }
    }

    private void placeMillWheel(double wx, double wy, int length, int angle, double pollution) {
        var cleanWheel = RiverLandscape.millView(length, angle, 0.0);
        addWorldNode(cleanWheel, null, wx, wy, false).setZIndex(-40);
        if (pollution > 0.05) {
            var dirtyWheel = RiverLandscape.millView(length, angle, pollution);
            addWorldNode(dirtyWheel, null, wx, wy, false).setZIndex(-39);
            dirtyWaterLayers.add(dirtyWheel);
        }
    }

    void purifyStageWater() {
        for (Node layer : dirtyWaterLayers) {
            var fade = new javafx.animation.FadeTransition(javafx.util.Duration.seconds(2.2), layer);
            fade.setFromValue(layer.getOpacity());
            fade.setToValue(0.0);
            fade.setOnFinished(e -> layer.setVisible(false));
            fade.play();
        }
    }

    private void addBridgeRail(double x, double y, double width, double height, boolean horizontal, Color color) {
        addSolidShape(x, y, width, height, color);
        app.bridgeRails.add(new ChambyrinthApp.BridgeRail(new SolidBounds(x, y, width, height), horizontal));
    }

    static int depth(double feetY) { return 20000 + (int) Math.round(feetY); }

    private void buildWalls(double left, double top, int width, int height, boolean round,
                            java.util.Set<DoorSide> doors) {
        boolean[][] cells = RoomLandscape.perimeter(width, height, round, doors);
        for (int row = 0; row < cells.length; row++) {
            int col = 0;
            while (col < cells[row].length) {
                if (!cells[row][col]) { col++; continue; }
                int first = col;
                while (col < cells[row].length && cells[row][col]) col++;
                double x = left + (first - 1) * ChambyrinthApp.TILE;
                double y = top + (row - 1) * ChambyrinthApp.TILE;
                int runWidth = (col - first) * ChambyrinthApp.TILE;
                addWorldShape(x, y, runWidth, ChambyrinthApp.TILE, Color.TRANSPARENT, false, EntityType.SOLID);
                Canvas wall = RoomLandscape.wallRun(app.art.paving, cells, row, first, col, false, app.stageNumber);
                addWorldNode(wall, null, x, y - RoomLandscape.WALL_RISE, false).setZIndex(depth(y + ChambyrinthApp.TILE));
            }
        }
    }

    private void addRiverStory() {
        app.page = MillStory.page(app.stageNumber, app.gameMap);
        app.story.enterFloor(app.gameMap);
        river = StoryArt.river(app.stageNumber);
        var entry = app.gameMap.room(app.gameMap.entranceId());
        double side = entry.template().obstacles().stream().anyMatch(o -> o.x()<0) ? 1 : -1;
        addFixture("miller", entry.centerX()*ChambyrinthApp.TILE+56*side, entry.centerY()*ChambyrinthApp.TILE-20, "老麦", app.page.question(), Color.GOLD);
        if (app.stageNumber == 2) {
            var exit = app.gameMap.room(app.gameMap.exitId());
            double bankSide = exit.template().obstacles().stream().anyMatch(o -> o.x()<0) ? 1 : -1;
            placePaper(new Point2D(exit.centerX()*ChambyrinthApp.TILE+68*bankSide,exit.centerY()*ChambyrinthApp.TILE+8), MillStory.Paper.TAG);
        } else if (app.stageNumber == 3) {
            addTrialMark(entry.centerX() * ChambyrinthApp.TILE - 32,
                    entry.centerY() * ChambyrinthApp.TILE - 32, 2, RiverLandscape::entranceTrialSeal);
            var ferry = MillStory.ferryRoom(app.gameMap);
            // Keep the oar on the far bank, away from the recall lever on either orientation.
            var placement = ferry.template().meadow();
            int farBank = placement.quarterTurn() ? placement.entry().dx() : -placement.entry().dy();
            var bank = MeadowStudyLayout.transform(placement, 103, 88*farBank);
            placePaper(bank.add(ferry.centerX()*ChambyrinthApp.TILE,ferry.centerY()*ChambyrinthApp.TILE), MillStory.Paper.FERRY);
        }
    }

    void placePaper(Point2D at, MillStory.Paper paper) {
        installFixture("river-paper", at.getX(), at.getY(), paper.title, paper.text, Color.GOLD, paper, -1);
    }

    private void revealMillersNote(Point2D at) {
        addFixture("rotor-note",at.getX(),at.getY(),MillStory.Paper.ORDER.title,
                MillStory.Paper.ORDER.text,Color.GOLD);
        if (app.saves.restoring != null) return;
        app.saves.profile.keepsakes.add(PlayerProfile.Keepsake.MINI_WINDMILL);
        app.saves.checkpoint();
        app.noticeText.setText("五轴齐鸣，北边的轴座里滑出一张工单");
        app.noticeTime=3;
        GameSound.INTERACT.play();
    }

    void addFixture(String id, double x, double y, String title, String description, Color color) {
        installFixture(id, x, y, title, description, color, null, -1);
    }

    static boolean isAltarSpent(int roomId, Map<Integer, EventRoom.State> restoringRooms,
                                Map<Integer, EventRoom> liveRooms) {
        if (restoringRooms != null) {
            EventRoom.State saved = restoringRooms.get(roomId);
            if (saved != null) return saved.type() == EventRoom.Type.ALTAR && saved.used();
        }
        EventRoom room = liveRooms == null ? null : liveRooms.get(roomId);
        return room != null && room.type == EventRoom.Type.ALTAR && room.used();
    }

    static boolean isTrialSpent(int roomId, Map<Integer, EventRoom.State> restoringRooms,
                                Map<Integer, EventRoom> liveRooms) {
        if (restoringRooms != null) {
            EventRoom.State saved = restoringRooms.get(roomId);
            if (saved != null) return saved.type() == EventRoom.Type.TRIAL && saved.used();
        }
        EventRoom room = liveRooms == null ? null : liveRooms.get(roomId);
        return room != null && room.type == EventRoom.Type.TRIAL && room.used();
    }

    static boolean isForgeSpent(int roomId, Map<Integer, EventRoom.State> restoringRooms,
                                Map<Integer, EventRoom> liveRooms) {
        if (restoringRooms != null) {
            EventRoom.State saved = restoringRooms.get(roomId);
            if (saved != null) return saved.type() == EventRoom.Type.FORGE && saved.used();
        }
        EventRoom room = liveRooms == null ? null : liveRooms.get(roomId);
        return room != null && room.type == EventRoom.Type.FORGE && room.used();
    }

    private void installFixture(String id, double x, double y, String title, String description, Color color,
                                MillStory.Paper paper, int roomId) {
        boolean portal = id.equals("传送门") || id.equals("homeExit") || id.equals("workshopExit");
        Map<Integer, EventRoom.State> restoringEventRooms =
                app.saves.restoring == null ? null : app.saves.restoring.eventRooms();
        boolean altarSpent = id.equals("event-altar") && isAltarSpent(roomId, restoringEventRooms, app.session.eventRooms);
        boolean forgeSpent = id.equals("event-forge") && isForgeSpent(roomId, restoringEventRooms, app.session.eventRooms);
        boolean trialSpent = id.equals("event-trial") && isTrialSpent(roomId, restoringEventRooms, app.session.eventRooms);
        ImageView object = id.equals("cellar") ? StoryArt.cellarEntrance() :
                id.equals("能力选择") ? StoryArt.abilityMachine(app.economy.passives(app.stageNumber)) :
                id.equals("event-altar") ? EventAltarArt.sprite(altarSpent) :
                id.equals("event-trial") ? EventTrialBellArt.sprite(trialSpent) :
                id.equals("event-forge") ? EventForgeArt.sprite(forgeSpent) :
                paper != null ? app.art.paper(paper) : app.art.fixture(portal ? "传送门" : switch(id){
            case "sandbox-console" -> "home-note"; case "sandbox-pad" -> "weapon-rack";
            case "trainingExit"->"传送门";case "trainingChest","拟态箱"->"宝箱";case "主题机"->"改枪老虎机";default->id;});
        Label caption = app.overlays.label(title, 12, "#E2EEF8", true);
        // World fixtures render at WORLD_ZOOM (2x), so 1px world border/shadow maps to the V3 2px grid.
        String plaqueBorder = id.equals("主题机") && color != null ? ChambyrinthApp.toHex(color) : "#365280";
        if (id.equals("主题机") && color != null) caption.setTextFill(color);
        caption.setStyle("-fx-background-color: rgba(8,17,27,.92); -fx-background-insets: 0; -fx-background-radius: 0; "
                + "-fx-border-color: " + plaqueBorder + "; -fx-border-width: 1; -fx-border-radius: 0; "
                + "-fx-padding: 1 4; -fx-effect: dropshadow(one-pass-box, #050A14, 0, 1, 1, 1);");
        double width = object.getFitWidth();
        boolean captionAbove = id.equals("商店") || id.equals("传送门") && app.stageNumber == 3 && app.bossDefeated;
        if (captionAbove) {
            caption.translateYProperty().bind(caption.heightProperty().negate().subtract(3));
        } else {
            caption.setTranslateY(object.getFitHeight() + 2);
        }
        caption.translateXProperty().bind(caption.widthProperty().multiply(-0.5).add(width / 2));
        Group fixture = new Group(object);
        if (id.equals("主题机") || app.workshop && id.equals("改枪老虎机")) {
            var stamp = new Canvas(42,22);
            var brush = stamp.getGraphicsContext2D();
            brush.setImageSmoothing(false);
            if (app.workshop && id.equals("改枪老虎机"))
                StoryArt.trialSeal(brush,12,2,1,app.stageNumber >= 4 || app.loop == CampaignLoop.SECOND);
            else StoryArt.seal(brush,12,2,1,color);
            if (id.equals("主题机")) object.setOpacity(.78);
            stamp.relocate((width-42)/2,object.getFitHeight()-39);
            fixture.getChildren().add(stamp);
        }
        if (id.equals("home-note")) {
            var note=StoryArt.letter();
            note.relocate(12,1);
            fixture.getChildren().add(note);
        }
        if (paper == MillStory.Paper.LAST) {
            var lamp=StoryArt.lampAtGate();
            lamp.relocate(-25,-12);
            fixture.getChildren().add(lamp);
        }
        if(id.equals("主题机") || (app.workshop || app.training==null && app.currentRoomId==WorkshopTraining.Area.MACHINE.room.id()) && id.equals("改枪老虎机"))
            WorkshopPanel.circuit(fixture,width,object.getFitHeight(),app.weapons);
        if (!altarSpent && !trialSpent && !forgeSpent) {
            app.settingsStore.visuals().lightFixture(fixture, id, width, object.getFitHeight(),
                    id.equals("主题机") ? color : null);
        }
        double top = y - object.getFitHeight() + (portal ? 0 : 6);
        boolean chest = id.equals("宝箱") || id.equals("首领宝箱") || id.equals("拟态箱");
        Label prompt = ChestInteractCue.createPrompt(app.router);
        prompt.setTranslateX(Math.round((width - ChestInteractCue.WIDTH) / 2.0));
        if (chest) {
            // Keep the hidden caption in captions so disguise/playthrough checks still read its label.
            caption.setVisible(false);
            caption.setManaged(false);
            prompt.setTranslateY(-20);
        } else if (id.equals("event-altar")) {
            // Keep the [E] cue inside the sanctuary arch above the lotus flame instead of clipping into the north wall.
            prompt.setTranslateY(12);
        } else if (id.equals("event-forge")) {
            // Keep the [E] cue clear of the north wall over the blacksmith chimney shadow.
            prompt.setTranslateY(8);
        } else if (captionAbove) {
            prompt.translateYProperty().bind(caption.translateYProperty().subtract(ChestInteractCue.HEIGHT + 1));
        } else if (id.equals("event-trial")) {
            // Keep the [E] cue perched neatly over the belfry roof brow without clipping into the north wall.
            prompt.setTranslateY(6);
        } else {
            prompt.setTranslateY(-ChestInteractCue.HEIGHT);
        }
        // Keep both lines above the foliage, including the live readout on the practice target.
        Group captions = new Group(caption, prompt);
        captions.setMouseTransparent(true);
        // Tutorial fixtures use the larger guide marker for their interaction cue.
        if (id.equals("trainingChest") || id.equals("trainingExit")
                || (id.equals("改枪老虎机") && app.currentRoomId==WorkshopTraining.Area.MACHINE.room.id()))
            captions.setVisible(false);
        Entity captionEntity = addWorldNode(captions, null, x - width / 2, top, false);
        captionEntity.setZIndex(39000);
        Entity entity = addWorldNode(fixture, EntityType.INTERACTABLE, x - width / 2, top, false);
        if (portal || id.equals("cellar")) {
            entity.setZIndex(15000);
        } else if (id.equals("trainingChest") || id.equals("宝箱") || id.equals("首领宝箱") || id.equals("拟态箱")) {
            SolidBounds plinth = ArenaGrid.chestFootprint(x,y);
            addSolidShape(plinth.x(),plinth.y(),plinth.width(),plinth.height(),Color.TRANSPARENT);
            entity.setZIndex(depth(plinth.y()+plinth.height()/2));
        } else if (id.equals("商店")) {
            addSolidShape(x - 22, top + 51, 44, 9, Color.TRANSPARENT);
            entity.setZIndex(depth(top + 60));
        } else if (id.equals("home-note")) {
            addSolidShape(x-20,y-18,40,22,Color.TRANSPARENT);
            entity.setZIndex(depth(y));
        } else if (id.equals("改枪老虎机") || id.equals("主题机")) {
            // The forge's brick plinth occupies the bottom 22 px of its sprite.
            addSolidShape(x - 20, top + 54, 40, 22, Color.TRANSPARENT);
            entity.setZIndex(depth(top + 76));
        } else if (id.equals("event-altar")) {
            addSolidShape(x - 40, y - 14, 80, 18, Color.TRANSPARENT);
            entity.setZIndex(depth(y));
        } else if (id.equals("event-trial")) {
            addSolidShape(x - 30, y - 10, 60, 14, Color.TRANSPARENT);
            entity.setZIndex(depth(y));
        } else if (id.equals("event-forge")) {
            addSolidShape(x - 36, y - 12, 72, 16, Color.TRANSPARENT);
            entity.setZIndex(depth(y));
        } else if (id.startsWith("event-")) {
            addSolidShape(x - 21, y - 7, 42, 10, Color.TRANSPARENT);
            entity.setZIndex(depth(y));
        } else if (id.equals("试射靶")) {
            practiceMeter = new PracticeDamageMeter();
            practiceReadout = caption;
            practiceTarget = entity;
            caption.setText("试射靶");
            caption.setId("practice-readout");
            caption.setTranslateY(object.getFitHeight()-23);
            caption.setMouseTransparent(true);
            SolidBounds plate=new SolidBounds(x-28,top+2,56,42);
            entity.setProperty("damage",0);
            entity.setProperty("practiceDamage",0.0);
            entity.setProperty("practiceDps",0.0);
            app.shots.trackPracticeHit(entity,()->plate,(amount,direction,critical)->{
                practiceMeter.hit(amount);
                entity.setProperty("practiceDamage",practiceMeter.total());
                entity.setProperty("practiceDps",practiceMeter.dps());
                entity.setProperty("damage",(int)Math.floor(practiceMeter.total()+1e-9));
                caption.setText("DPS "+DamageNumbers.format(practiceMeter.dps())+"   累计 "
                        +DamageNumbers.format(practiceMeter.total()));
                return amount;
            });
            addSolidShape(x - 27, top + 37, 54, 6, Color.TRANSPARENT);
            entity.setZIndex(depth(top + 43));
        } else if (id.startsWith("sandbox-") || id.equals("miller") || id.equals("slot-spirit") || id.equals("river-paper") || id.equals("能力选择")) {
            entity.setZIndex(depth(y));
            caption.setTextFill(Color.web("#FFE080"));
            if (id.equals("slot-spirit")) {
                var hover = new javafx.animation.TranslateTransition(javafx.util.Duration.seconds(1.2), object);
                hover.setFromY(-2);
                hover.setToY(2);
                hover.setAutoReverse(true);
                hover.setCycleCount(javafx.animation.Animation.INDEFINITE);
                object.sceneProperty().addListener((obs, old, scene) -> {
                    if (scene == null) hover.stop();
                    else hover.play();
                });
                if (object.getScene() != null) hover.play();
            }
        } else if (id.equals("harvest-mark")) {
            addSolidShape(x-width/2+3,top+4,width-6,object.getFitHeight()-5,Color.TRANSPARENT);
            entity.setZIndex(depth(y));
        }
        app.interactables.add(new ChambyrinthApp.Fixture(id, x, y, title, description, object,entity,captionEntity,prompt,paper));
    }

    static final double DESK_REACH = 58;

    static Point2D homeStationAnchor(String id, double left, double width, double bottom) {
        return new Point2D(left + width / 2, "home-codex-desk".equals(id) ? 88 : bottom - 6);
    }

    private void addHomeStation(String furniture, String id, String title, int left, int top) {
        var sprite = app.art.fixture(furniture);
        var group = new Group(sprite);
        if (id.equals("home-codex-desk")) {
            var book = HomeKeepsakes.ledger();
            book.relocate(27, 13);
            group.getChildren().add(book);
        } else {
            int row = 0;
            for (var gun : WeaponState.WEAPONS) {
                if (!app.saves.profile.weapons.contains(gun)) continue;
                var icon = new ImageView(PixelArt.weaponSprite(gun));
                icon.setSmooth(false);
                icon.setPreserveRatio(true);
                icon.setFitWidth(30);
                icon.setFitHeight(8);
                icon.relocate(Math.round((42 - icon.getBoundsInLocal().getWidth()) / 2), 2 + 9 * row++);
                group.getChildren().add(icon);
            }
        }
        double bottom = top + sprite.getFitHeight();
        var anchor = homeStationAnchor(id, left, sprite.getFitWidth(), bottom);
        registerHomeFixture(id, title, "", sprite, group, anchor.getX(), anchor.getY(), top, bottom - 2);
        addSolidShape(left + 2, top + 8, sprite.getFitWidth() - 4, sprite.getFitHeight() - 10, Color.TRANSPARENT);
    }

    private void registerHomeFixture(String id, String title, String description, ImageView sprite, Group view,
                                     double x, double y, double top, double sortY) {
        double left = x - sprite.getBoundsInLocal().getWidth()/2;
        var body = addWorldNode(view, EntityType.INTERACTABLE, left, top, false);
        body.setZIndex(depth(sortY));
        var prompt = ChestInteractCue.createPrompt(app.router);
        var cue = addWorldNode(new Group(prompt), null, x - ChestInteractCue.WIDTH/2, top - ChestInteractCue.HEIGHT, false);
        cue.setZIndex(39000);
        app.interactables.add(new ChambyrinthApp.Fixture(id, x, y, title, description, sprite, body, cue, prompt, null));
    }

    private void addFurnishing(String id, double x, double y) {
        ImageView object = app.art.fixture(id);
        addWorldNode(object, null, x, y, false).setZIndex(depth(y + object.getFitHeight() - 2));
        addWorldShape(x + 2, y + 8, object.getFitWidth() - 4, object.getFitHeight() - 10,
                Color.TRANSPARENT, false, EntityType.SOLID);
    }

    private void addMat(String id, int x, int y) {
        addWorldNode(app.art.fixture(id), null, x, y, false).setZIndex(1);
    }

    private void addResident(double x, double y, Rectangle2D walkingArea) {
        ImageView sprite = new ImageView();
        Entity body = addWorldNode(sprite, EntityType.RESIDENT, x, y, false);
        app.resident = new RoomResident(body, sprite, app.art, new Random(app.runSeed ^ app.activeFloor.hashCode()),
                x, y, walkingArea);
        var role = walkingArea == null ? ResidentBubbleLines.Role.MASTER_WORKSHOP : ResidentBubbleLines.Role.AHE_HOME;
        app.resident.attachBubble(this, () -> ResidentBubbleLines.pick(role, app.saves.profile,
                app.stageNumber, app.loop, app.weapons));
        if (walkingArea==null) {
            var prompt=app.interactionPrompt(11);
            var name=app.overlays.label("工坊老匠",12,"#FFE080",true);
            name.setStyle("-fx-background-color: rgba(12,24,34,.85); -fx-padding: 1 3;");
            var captions=new VBox(2,name,prompt);
            captions.setPrefWidth(90);
            captions.resize(90,45);
            captions.setAlignment(Pos.TOP_CENTER);
            captions.setMouseTransparent(true);
            var marker=addWorldNode(captions,null,x-45,y+10,false);
            marker.setZIndex(39000);
            app.interactables.add(new ChambyrinthApp.Fixture("master",x,y,"工坊老匠","",sprite,body,marker,prompt,null));
        }
    }

    private void addSolidShape(double x, double y, double width, double height, Color color) {
        addWorldShape(x, y, width, height, color, false, EntityType.SOLID);
    }

    private void addWorldShape(double x, double y, double width, double height, Color color, boolean rounded, EntityType type) {
        Rectangle shape = new Rectangle(width, height, color);
        if (rounded) { shape.setArcWidth(5); shape.setArcHeight(5); }
        if (type == EntityType.SOLID) app.solidBounds.add(new SolidBounds(x, y, width, height));
        addWorldNode(shape, type, x, y, type == EntityType.SOLID);
    }

    Entity addWorldNode(Node node, EntityType type, double x, double y, boolean useBounds) {
        var builder = entityBuilder().at(x, y).view(node);
        if (type != null) builder.type(type);
        if (useBounds) builder.bbox(new HitBox(BoundingShape.box(node.getLayoutBounds().getWidth(),
                node.getLayoutBounds().getHeight()))).with(new CollidableComponent(true));
        Entity entity = builder.buildAndAttach();
        sceneEntities.add(entity);
        return entity;
    }

    void placeRewardChest(int roomId, Point2D preferred,String title,String description) {
        RoomNode room = app.gameMap.room(roomId);
        ArenaGrid arena = new ArenaGrid(room,app.solidBounds);
        Point2D site = arena.rewardSite(preferred,new Point2D(app.playerX,app.playerY));
        String chestId = room.kind()==RoomKind.EXIT && app.bossDefeated ? "首领宝箱" : "宝箱";
        app.saves.rewardChestPositions.put(roomId, new RunSaveData.Site(site.getX(), site.getY()));
        addFixture(chestId,site.getX(),site.getY(),title,description,Color.GOLD);
    }

    void checkRoomTransition() { checkRoomTransition(app.playerX, app.playerY); }

    void checkRoomTransition(double previousX, double previousY) {
        if (app.gameMap == null || app.currentRoomId < 0) return;
        // playerX/Y locate the feet, not the center of the sprite.
        Point2D playerCenter = new Point2D(app.playerX, app.playerY);
        for (int neighborId : app.gameMap.adjacency().get(app.currentRoomId)) {
            RoomNode room = app.gameMap.room(app.currentRoomId);
            RoomNode next = app.gameMap.room(neighborId);
            if (RoomEntryTrigger.entered(room, next, playerCenter)) {
                if (!app.saves.clearedRoomIds.contains(neighborId)
                        && (next.kind() == RoomKind.COMBAT || next.kind() == RoomKind.ELITE
                        || next.kind() == RoomKind.EXIT && app.boss != null && !app.bossDefeated))
                    app.saves.beforeCombat(previousX, previousY);
                app.currentRoomId = neighborId;
                app.reflect.release();
                app.reflect.enterRoom(app.loop.floorId(app.stageNumber),neighborId);
                app.weapons.slot.enterRoom(app.loop.floorId(app.stageNumber),neighborId);
                app.weapons.combos.reset();
                app.parryFeedback.clear();
                app.exploration.enter(neighborId);
                if(app.boss!=null && next.kind()==RoomKind.EXIT && !app.bossDefeated) app.beginBossIntroduction(next);
                if (app.battle!=null) {
                    app.battle.enter(neighborId,new Point2D(app.playerX,app.playerY));
                    if(app.battle.locked()) {
                        GameSound.GATE.play();app.economy.beginBattle();
                        app.session.activeBounty=app.session.roomBounties.get(neighborId);
                        if (app.session.activeBounty!=null) {
                            app.session.activeBounty.start();
                            if (app.bountyHud != null) app.bountyHud.showActive(app.session.activeBounty, 0);
                        }
                    }
                }
                var layout = MeadowStudyLayout.forRoom(next);
                app.saves.visit(layout);
                app.announceRoomProps(layout);
                if (ChambyrinthApp.ROOM_STUDY && layout!=null) studyCheckpoint = layout;
                app.activeFloor = app.loop.label(app.stageNumber)+"  " + (layout==null ? app.session.roomName(next.kind()) : layout.title);
                app.drawRoomMap();
                app.saves.checkpoint();
                return;
            }
        }
    }

    private Color roomFloorColor(RoomKind kind) {
        return switch (kind) {
            case ENTRANCE -> Color.web("#71835b");
            case COMBAT -> Color.web("#75885c");
            case CHEST -> Color.web("#8c7951");
            case SHOP -> Color.web("#647f68");
            case ELITE -> Color.web("#895f4e");
            case EVENT -> Color.web("#846b92");
            case EXIT -> Color.web("#5e827a");
        };
    }

    private void restoreChest(int roomId) {
        if (!app.economy.opened(app.stageNumber, roomId)) return;
        var sprite = app.interactables.getLast().sprite();
        app.art.showOpenedChest(sprite);
        app.session.openedChests.add(sprite);
    }

    void placeBossExit(Point2D center) {
        if (app.stageNumber == 3) lightTrialRoute(center);
        if (app.loop == CampaignLoop.SECOND) {
            addFixture("传送门",center.getX(),center.getY(),"草坪出口",
                    app.stageNumber < CampaignLoop.LAST_STAGE ? "领取奖励后继续" : "领取奖励并结束探险",Color.AQUAMARINE);
        } else if (app.stageNumber==5) {
            addFixture("cellar",center.getX(),center.getY(),"磨坊地窖","沿石阶下去",Color.AQUAMARINE);
        } else if (app.stageNumber==3) {
            addFixture("传送门",center.getX(),center.getY(),"回工坊改枪","试炼通过，带上改枪券去找师父。",Color.AQUAMARINE);
            double sx = center.getX() - 68, sy = center.getY() + 28;
            addWorldNode(RiverLandscape.entranceTrialSeal(true), null, sx - 32, sy - 32, false).setZIndex(2);
            addFixture("slot-spirit", sx, sy, "转机机灵", "机灵正坐在发亮的铜印上，等你伸手。", Color.GOLD);
        } else {
            addFixture("传送门",center.getX(),center.getY(),"去上游","领取奖励后继续",Color.AQUAMARINE);
        }
        if (app.loop == CampaignLoop.FIRST && (app.stageNumber == 4 || app.stageNumber == 5)) {
            placePaper(center.add(-84,36), app.stageNumber == 4 ? MillStory.Paper.BRAKE : MillStory.Paper.LAST);
        }
    }
}
