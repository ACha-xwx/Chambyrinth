package com.chambyrinth;

import com.chambyrinth.map.ExplorationState;
import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.almasb.fxgl.app.GameApplication;
import com.almasb.fxgl.app.GameSettings;
import com.almasb.fxgl.entity.Entity;
import com.almasb.fxgl.entity.components.CollidableComponent;
import com.almasb.fxgl.physics.BoundingShape;
import com.almasb.fxgl.physics.HitBox;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Insets;
import javafx.application.Platform;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import javafx.stage.Screen;
import javafx.stage.StageStyle;

import java.net.URL;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.almasb.fxgl.dsl.FXGL.*;

public final class ChambyrinthApp extends GameApplication {
    static final int TILE = 16;
    static final double WORLD_ZOOM = 2.0;
    static final double PLAYER_FRAME_SIZE = 64;
    private static final double WEAPON_SCALE = 1.2;
    static final int PLAYER_FOOT_WIDTH = 14, PLAYER_FOOT_HEIGHT = 8;
    private static final int PLAYER_FOOT_TOP = -2;
    static final double PLAYER_SPEED = 11 * TILE;
    private static final double RUN_FRAME_DISTANCE = 12;
    private static final double WINDOW_WIDTH = 1280;
    private static final double WINDOW_HEIGHT = 720;
    long runSeed;
    CampaignLoop loop = CampaignLoop.FIRST;
    boolean dailyRun;
    LocalDate dailyDate;
    String lastReportText = "";
    RunEconomy economy;
    SlotMachine machine;
    MimicFight mimic;
    Label noticeText;
    SwitchPrompt switchPrompt;
    Label tutorialCue;
    TrainingGuideOverlay trainingGuide;
    double noticeTime;
    Fixture trackedDormantMimic;
    private MimicRevealState dormantMimicReveal;
    Label bountyText;
    double bountyNoticeTime;
    private String renderedBountyStatus;
    private int lastTrialTenths = -1, lastTrialKills = -1, lastTrialTotal = -1;
    final SettingsStore settingsStore = new SettingsStore();
    private TiltShiftDepthOfField depthOfField;
    private final Pane fpsLayer = new Pane();
    final Pane transferLayer = new Pane();
    FloorTransfer.Art transferArt;
    FloorTransfer floorTransfer;
    final GameMusic music = new GameMusic();
    final DeveloperOptions developer = new DeveloperOptions();
    RoomResident resident;
    IndoorDoor indoorDoor;
    record BridgeRail(SolidBounds bounds, boolean horizontal) {}
    final List<BridgeRail> bridgeRails = new ArrayList<>();
    final List<SolidBounds> solidBounds = new ArrayList<>();
    final Pane uiLayer = new Pane();
    Canvas miniMap;
    final ImageView playerSprite = new ImageView();
    PixelArt art;
    Image idleSheet;
    private Image runSheet,hurtSheet,deathSheet;
    double injuryTime,deathTime,poseClock;
    Entity player;
    HeldWeapon equippedGun;
    final CameraRecoil shootingCamera = new CameraRecoil();
    DashState dash = new DashState();
    final IceFreezeState iceFreeze = new IceFreezeState();
    final PlayerBindingState vineBinding = new PlayerBindingState();
    private final ImageView dashTrail = new ImageView();
    WeaponState weapons = new WeaponState();
    ShotField shots;
    private VolleyBudget.AutomaticEffects automaticEffects;
    PixelFxLayer chestEffects;
    static final boolean ROOM_STUDY = Boolean.getBoolean("demo.roomStudy");
    final List<MeadowStudyRoom> studyRooms = new ArrayList<>();
    final Map<Integer,MeadowFerry> studyFerries = new java.util.HashMap<>();
    static final String INTERACT_HINT = "按E交互";
    boolean triggerHeld;
    boolean scoped;
    boolean secondaryScope;
    private Cursor lastDepthCursor;
    boolean workshop;
    WorkshopTraining training;
    TacticalSandbox sandbox;
    boolean inPracticeMode() { return training != null || sandbox != null; }
    boolean allowsBattleSlot() {
        return sandbox != null ? sandbox.drill == TacticalSandbox.Drill.BATTLE_SLOT
                : training != null ? training.allowsBattleSlot() : inBattle();
    }
    TrainingRoomSweep trainingRoomSweep;
    static final String ENTER_SANDBOX = "进阶战术演武场";
    static final String BEGIN_TRAINING="进入新手教程";
    static final String SKIP_TRAINING="跳过教程，进入 1-1";
    Label trainingHint, trainingFeedback, trainingMarker, trainingMeterText;
    TrainingHud trainingHud;
    TrainingMentorPanel trainingMentor;
    TrainingSpotlightOverlay trainingSpotlight;
    ImageView trainingMasterView;
    DiscoveryAlertHud discoveryHud;
    VBox trainingMeterPanel;
    PlayerVitals vitals = new PlayerVitals(weapons);
    GrassBattle battle;
    final TreeOcclusion treeOcclusion = new TreeOcclusion();
    MeadowLighting meadowLighting;
    MeadowAtmosphere meadowAtmosphere;
    GrassBattle.World combatWorld;
    BattleDoors battleDoors;
    BossBattle boss;
    MillStory story = new MillStory();
    MillStory.Page page;
    SlimeIntroduction bossIntroduction;
    MeadowFx poisonPulse, slowDial;
    Node bossHud;
    boolean bossDefeated;
    ReflectShield reflect = new ReflectShield(weapons, this::shieldBroken, this::shieldReady);
    private final Canvas shieldView = new Canvas(60,60);
    private final javafx.scene.transform.Rotate shieldAngle = new javafx.scene.transform.Rotate(0,30,30);
    final ParryFeedback parryFeedback = new ParryFeedback();
    final HitStop hitStop = new HitStop();
    CombatHudLayout combatHud;
    CombatVitalsHud combatVitals;
    CombatLoadoutHud combatLoadout;
    CombatNavigationHud combatNavigation;
    private BattleSlotHud battleSlotHud;
    CombatModHint combatModHint;
    private double hudClock;
    private int lastCoins, lastTickets;
    int tickets, stageNumber=1, clearedRooms, chestsTaken;
    GameMap gameMap;
    ExplorationState exploration;
    RunMode mode = RunMode.TITLE;
    String activeFloor = "标题";
    int currentRoomId;
    double playerX;
    double playerY;
    private Point2D playerVelocity=Point2D.ZERO;
    private final BladePush bladePush = new BladePush();
    private Point2D vortexPull = Point2D.ZERO;
    private final WalkMotion walkMotion = new WalkMotion();
    private int frame;
    private double strideDistance;
    boolean mapExpanded;
    boolean fullscreen;
    Label fpsLabel;
    private double smoothedFrameTime;
    private int displayedFps = -1;
    private int displayedFrameMillis = -1;
    final BorderlessWindow borderlessWindow = new BorderlessWindow();
    private double windowedX = Double.NaN, windowedY = Double.NaN;
    private double windowedWidth = WINDOW_WIDTH, windowedHeight = WINDOW_HEIGHT;
    private int facingRow;
    static String pixelFontFamily = "System";
    StackPane menuOverlay;
    StackPane modalOverlay;
    Label interactionTitle;

    final RunPersistence saves;

    public ChambyrinthApp() { this(new SaveStore()); }

    ChambyrinthApp(SaveStore store) { saves = new RunPersistence(this, store); }

    final InputRouter router = new InputRouter(this);
    final RunSession session = new RunSession(this);
    final StageBuilder stages = new StageBuilder(this);
    final OverlayCoordinator overlays = new OverlayCoordinator(this);

    void showWorkshop() { stages.showWorkshop(false); }
    void refreshStats() { overlays.refreshStats(); }
    void setMode(RunMode next) { overlays.setMode(next); }
    void loadTrainingArea(WorkshopTraining.Area area) { stages.loadTrainingArea(area); }
    void startCampaignStage() { stages.startCampaignStage(); }
    void startLevel(long seed) { stages.startLevel(seed); }
    void bindCameraToPlayer() { stages.bindCameraToPlayer(); }
    void addFixture(String id, double x, double y, String title, String description, Color color) { stages.addFixture(id, x, y, title, description, color); }
    void advanceStage() { session.advanceStage(); }
    void result(boolean won) { overlays.result(won); }
    void checkRoomTransition() { stages.checkRoomTransition(); }
    void handleEscape() { overlays.handleEscape(); }

    @Override
    protected void initSettings(GameSettings settings) {
        settings.setWidth((int) WINDOW_WIDTH);
        settings.setHeight((int) WINDOW_HEIGHT);
        settings.setStageStyle(StageStyle.DECORATED);
        settings.setFullScreenAllowed(false);
        settings.setManualResizeEnabled(true);
        settings.setScaleAffectedOnResize(true);
        settings.setTitle("转机 | Chambyrinth");
        settings.setVersion("1.8 Demo");
        settings.setIntroEnabled(false);
        settings.setMainMenuEnabled(false);
        settings.setGameMenuEnabled(false);
        settings.setPreserveResizeRatio(true);
        fullscreen = settingsStore.fullscreen();
        settings.setFullScreenFromStart(false);
    }

    @Override
    protected void initGame() {
        getGameScene().setBackgroundColor(Color.web("#162720"));
        getGameScene().addUINode(uiLayer);
        getGameScene().addUINode(fpsLayer);
        getGameScene().addUINode(transferLayer);
        transferLayer.setPickOnBounds(false);
        Stage stage=getPrimaryStage();
        if(stage!=null) {
            Platform.runLater(() -> {
                stage.setFullScreenExitKeyCombination(KeyCombination.NO_MATCH);
                BorderlessWindow.bindFxglClientSize(stage.getScene());
                applyWindowMode(fullscreen);
            });
        }
        overlays.setVolume(settingsStore.volume());
        GameSound.configure(settingsStore);
        try(var stream=getClass().getResourceAsStream("/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf")) {
            Font loaded=Font.loadFont(stream,12);
            if(loaded!=null) pixelFontFamily=loaded.getName();
        } catch(java.io.IOException ex) { throw new IllegalStateException("Failed to load Fusion Pixel",ex); }
        art = new PixelArt();
        transferArt = new FloorTransfer.Art(getAppWidth(), getAppHeight(), pixelFontFamily);
        GameUi.theme(uiLayer);
        depthOfField = new TiltShiftDepthOfField(getGameScene(), settingsStore.visuals());
        fpsLabel = overlays.label("FPS --", 12, "#DAFDFF", true);
        fpsLabel.setTranslateX(16);
        fpsLabel.setTranslateY(CombatHudLayout.FPS_TOP);
        GameUi.panel(fpsLabel);
        fpsLabel.setPadding(new Insets(4, 12, 4, 12));
        fpsLabel.setMouseTransparent(true);
        fpsLabel.setVisible(false);
        fpsLayer.getChildren().add(fpsLabel);

        loadCharacterFrames();
        if (shouldPlayOpeningIntro()) overlays.showOpeningIntro();
        else overlays.showTitle();
    }

    static boolean shouldPlayOpeningIntro() {
        String configured = System.getProperty("chambyrinth.intro");
        if (configured != null && !configured.isBlank()) return Boolean.parseBoolean(configured.trim());
        return !ROOM_STUDY
                && System.getProperty("surefire.test.class.path") == null
                && ChambyrinthApp.class.getResource("GrassPlaythrough.class") == null
                && !"com.chambyrinth.PlaythroughPreferences".equals(
                        System.getProperty("java.util.prefs.PreferencesFactory"));
    }

    @Override
    protected void initInput() {
        router.load(settingsStore);
        router.initInput(getInput());
    }

    void toggleFullscreen() {
        applyWindowMode(!fullscreen);
    }

    void applyWindowMode(boolean borderlessFullscreen) {
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(() -> applyWindowMode(borderlessFullscreen));
            return;
        }
        boolean wasFullscreen = fullscreen;
        fullscreen = borderlessFullscreen;
        settingsStore.setFullscreen(borderlessFullscreen);
        if (overlays.fullscreenToggle != null && overlays.fullscreenToggle.isSelected() != borderlessFullscreen) {
            overlays.fullscreenToggle.setSelected(borderlessFullscreen);
        }

        Stage stage = getPrimaryStage();
        if (stage == null) return;

        stage.setMaximized(false);
        stage.setFullScreen(false);
        if (borderlessFullscreen) {
            if (!wasFullscreen) {
                windowedX = stage.getX();
                windowedY = stage.getY();
                windowedWidth = stage.getWidth();
                windowedHeight = stage.getHeight();
            }
            borderlessWindow.setBorderless(stage, true);
            var bounds = Screen.getPrimary().getBounds();
            stage.setX(bounds.getMinX());
            stage.setY(bounds.getMinY());
            stage.setWidth(bounds.getWidth());
            stage.setHeight(bounds.getHeight());
        } else {
            borderlessWindow.setBorderless(stage, false);
            if (Double.isNaN(windowedX)) {
                var bounds = Screen.getPrimary().getVisualBounds();
                windowedX = bounds.getMinX() + (bounds.getWidth() - WINDOW_WIDTH) / 2;
                windowedY = bounds.getMinY() + (bounds.getHeight() - WINDOW_HEIGHT) / 2;
            }
            stage.setX(windowedX);
            stage.setY(windowedY);
            stage.setWidth(windowedWidth);
            stage.setHeight(windowedHeight);
        }
    }

    void equip(WeaponState.Profile profile) {
        equip(profile, false);
    }

    void equip(WeaponState.Profile profile, boolean quickSwitch) {
        if (!weapons.unlocked(profile)) {
            noticeText.setText("尚未获得" + profile.displayName);
            noticeTime = 1.5;
            return;
        }
        boolean changed = weapons.equipped() != profile;
        if (changed) {
            reflect.release();
            if (shots != null) shots.cancelBurst();
            updateShieldView();
        }
        SwitchCombo.Move move = null;
        chamberPress = null;
        if (quickSwitch) move = weapons.switchTo(profile);
        else weapons.select(profile);
        if (move != null && sandbox != null) sandbox.lastMove = move.label();
        if (move != null && move.sustained() && shots != null)
            SwitchComboFx.play(shots.bodyCues,move,new Point2D(playerX,playerY),0);
        if (move != null && move.perfect()) {
            GameSound.PERFECT_SWITCH.play();
            hitStop.request(HitStop.Impact.PERFECT_SWITCH);
            shots.switchAfterimage(equippedGun.muzzleInFrame().add(player.getX(),player.getY()),
                    equippedGun.angleRadians());
        } else if (move != null) GameSound.SWITCH_COMBO.play();
        else if (changed) GameSound.SWITCH.play();
        vitals.clampShield();
        if (profile != WeaponState.Profile.SNIPER) scoped = false;
        updateDepthOfField();
        equippedGun.equip(art.weapon(profile), profile, WEAPON_SCALE);
        if (move != null && move.automaticRounds() > 0) {
            automaticEffects = new VolleyBudget.AutomaticEffects();
            fireAutomatic();
        }
        updateLoadoutHud(0);
        if (mode == RunMode.PLAYING) updateSwitchPrompt();
        if (training!=null) {
            training.weaponEquipped(profile);
            if (trainingGuide != null) refreshTrainingGuide();
        }
    }

    void updateDepthOfField() {
        if (depthOfField == null) return;
        if (vineBinding.active() || bossIntroduction != null) scoped = false;
        boolean scopeVisible = mode == RunMode.PLAYING && scoped;
        depthOfField.setEnabled(mode != RunMode.TITLE && mode != RunMode.INTRO);
        depthOfField.setScopeCenter(scopeVisible ? router.screenAimPoint() : null);
        var cursor = switch (mode) {
            case PLAYING -> scopeVisible ? Cursor.NONE : equippedGun == null ? art.pointer : art.aim;
            case MAP -> art.inspect;
            default -> art.pointer;
        };
        if (lastDepthCursor != cursor) {
            lastDepthCursor = cursor;
            uiLayer.setCursor(cursor);
            getGameScene().getRoot().setCursor(cursor);
        }
    }

    /** Move the sniper lens without rebuilding the cursor state every frame. */
    private void updateScopePosition() {
        if (depthOfField == null) return;
        if (vineBinding.active() || bossIntroduction != null) {
            if (scoped) {
                scoped = false;
                updateDepthOfField();
            }
            return;
        }
        if (mode == RunMode.PLAYING && scoped) depthOfField.setScopeCenter(router.screenAimPoint());
    }

    private void updateSniperCameraAim() {
        if (player == null || weapons.equipped() != WeaponState.Profile.SNIPER || mode != RunMode.PLAYING) {
            shootingCamera.setAimOffset(0, 0);
            return;
        }
        Point2D mouse = router.screenAimPoint();
        var viewport = getGameScene().getViewport();
        double width = Math.max(1, viewport.getWidth()), height = Math.max(1, viewport.getHeight());
        double edge = .22;
        double nx = mouse.getX() / width, ny = mouse.getY() / height;
        double x = Math.abs(nx - .5) > .5 - edge
                ? Math.copySign(Math.clamp((Math.abs(nx - .5) - (.5 - edge)) / edge, 0, 1) * 24, nx - .5) : 0;
        double y = Math.abs(ny - .5) > .5 - edge
                ? Math.copySign(Math.clamp((Math.abs(ny - .5) - (.5 - edge)) / edge, 0, 1) * 18, ny - .5) : 0;
        shootingCamera.setAimOffset(x, y);
    }

    void updateMusic() {
        boolean onTitle = mode == RunMode.TITLE || mode == RunMode.INTRO
                || (mode == RunMode.SETTINGS && !overlays.settingsFromPause);
        GameMusic.Location location;
        if (onTitle) location = GameMusic.Location.TITLE;
        else if (player == null) location = GameMusic.Location.SILENT;
        else if (inPracticeMode() || workshop) location = GameMusic.Location.WORKSHOP;
        else if (gameMap != null) location = GameMusic.Location.GRASS;
        else location = GameMusic.Location.HOME;
        // Home is built behind the closed transfer curtain. Start its intro when the curtain opens.
        if (location == GameMusic.Location.HOME && floorTransfer != null) return;
        music.update(location, bossMusicActive(), stageNumber == 3 || stageNumber == 4 ? GameMusic.MILL_BOSS_TRACK : GameMusic.SLIME_BOSS_TRACK,
                mode, settingsStore.musicGainProperty());
    }

    void startDash() {
        if (mode != RunMode.PLAYING || player == null || weapons.slot.spinning()) return;
        if (bossIntroduction != null) {
            bossIntroduction.finish();
            return;
        }
        if (iceFreeze.active() || vineBinding.active()
                || boss!=null && boss.dashDisabled(new Point2D(playerX,playerY))) return;
        double x = router.inputX(), y = router.inputY();
        if (!router.moving()) {
            Point2D mouse = router.aimPoint();
            x = mouse.getX() - playerX;
            y = mouse.getY() - (playerY - 10);
        }
        double sniperDistance = weapons.equipped() == WeaponState.Profile.SNIPER ? .90 : 1;
        double sniperCooldown = weapons.equipped() == WeaponState.Profile.SNIPER ? 1.10 : 1;
        double arenaDash=boss==null?1:boss.dashDistanceMultiplier(new Point2D(playerX,playerY));
        if (!reflect.raised() && dash.start(x, y,economy.dashDistanceMultiplier() * sniperDistance * arenaDash,
                economy.dashCooldownMultiplier() * sniperCooldown)) {
            GameSound.DASH.play();
            weapons.dashMods();
            shots.dashAction(weapons.active(WeaponMod.Slot.ACTION), weapons.equipped(), inPractice(),
                    new Point2D(playerX,playerY), new Point2D(x,y).normalize(), idleSheet);
            if (training!=null) training.dashStarted(new Point2D(playerX,playerY));
        }
    }

    void startBattleSlot() {
        if (!allowsBattleSlot() || !weapons.slot.start()) return;
        GameSound.BATTLE_SLOT_START.play();
        shots.slotCues.play("arcane/time-stop",playerX,playerY-12,96,.75,0,.75);
        triggerHeld=false;
        reflect.release();
        shots.cancelBurst();
        weapons.combos.cancelAutomatic();
        updateShieldView();
        updateLoadoutHud(0);
        if (battleSlotHud!=null) battleSlotHud.render(weapons.slot);
    }

    private void resolveBattleSlot(BattleSlot.Result result) {
        (result==BattleSlot.Result.MIXED ? GameSound.ABILITY : GameSound.BATTLE_SLOT_WIN).play();
        var feet = new Point2D(playerX,playerY);
        switch (result) {
            case ARC -> {
                shots.slotCues.anchored("lightning/thunderclap",feet,136,.48,.80);
                noticeText.setText("三电弧：8 秒免费开火，命中连锁闪电");
            }
            case MIRROR -> {
                updatePlayerCues();
                noticeText.setText("三镜面：6 秒全向完美弹反");
            }
            case FIRE -> noticeText.setText("三燃点：8 秒疾行火轨与冲刺爆破");
            case HIVE -> {
                shots.slotCues.play("explosions/plasma-explosion",playerX,playerY-10,96,.48,0,.80);
                noticeText.setText("三蜂巢：8 秒每四枪召唤追踪蜂");
            }
            case MIXED -> {
                shots.slotCues.anchored("lightning/thunderclap",feet,152,.48,.75);
                shots.slotCues.playRing(playerX,playerY-10,72,.48);
                if (battle!=null) battle.clearHostileShots();
                if (boss!=null) boss.clearHostileShots();
                vitals.setShield(vitals.shieldCapacity());
                dash.refresh();
                noticeText.setText("混搭保底：弹幕清空，护盾、冲刺恢复");
            }
        }
        noticeTime=3;
        if (training != null) training.battleSlotTried();
        updateShieldView();
        updateCombatHud(0);
        if (battleSlotHud!=null) battleSlotHud.render(weapons.slot);
        syncTrainingHud();
    }

    @Override
    protected void onUpdate(double tpf) {
        updateFps(tpf);
        if (trainingRoomSweep != null && trainingRoomSweep.advance(tpf)) stages.clearTrainingRoomSweep();
        double realFrameElapsed=Math.min(tpf,.05);
        music.advance(realFrameElapsed, mode);
        if (battle!=null) battle.advanceHitFlashes(realFrameElapsed);
        if ((mode == RunMode.TITLE || mode == RunMode.INTRO) && !GameSound.prewarmNext(3)) PixelFxLayer.prewarmNext(1);
        overlays.advanceOpeningIntro(realFrameElapsed);
        if (floorTransfer != null) {
            overlays.advanceTransfer(tpf);
            return;
        }
        if (mode==RunMode.DYING) {
            deathTime+=Math.min(tpf,.05);
            playerSprite.setViewport(new Rectangle2D(Math.min(6,(int)(deathTime*10))*64,facingRow*64,64,64));
            if(deathTime>=.75) overlays.result(false);
            return;
        }
        if (chestEffects!=null && (mode==RunMode.PLAYING || mode==RunMode.INTERACTION)) {
            chestEffects.update(realFrameElapsed);
            overlays.advanceChestPanel(realFrameElapsed);
        }
        if (mode != RunMode.PLAYING || player == null) return;
        if (weapons.slot.spinning()) {
            var result=shots.advanceSlot(realFrameElapsed);
            if (result!=null) resolveBattleSlot(result);
            if (battleSlotHud!=null) battleSlotHud.render(weapons.slot);
            return;
        }
        double dt = hitStop.advance(realFrameElapsed);
        if (dt <= 1e-9) {
            if (battleSlotHud!=null) battleSlotHud.render(weapons.slot);
            return;
        }
        weapons.slot.advance(dt);
        if (!inPracticeMode()) session.runElapsed += dt;
        if (session.activeBounty!=null) session.activeBounty.advance(dt);
        var ferry = studyFerries.get(currentRoomId);
        if (ferry!=null) {
            Point2D carry = ferry.advance(dt,playerX,playerY);
            if (!Point2D.ZERO.equals(carry)) {
                playerX += carry.getX();
                playerY += carry.getY();
                player.translate(carry.getX(),carry.getY());
                player.setZIndex(StageBuilder.depth(playerY));
            }
        }
        if (meadowLighting != null) {
            var visible = getGameScene().getViewport().getVisibleArea();
            meadowLighting.update(dt, visible.getMinX(), visible.getMinY(), visible.getMaxX(), visible.getMaxY());
            if (meadowAtmosphere != null) meadowAtmosphere.update(dt, visible.getMinX(), visible.getMinY(), visible.getMaxX(), visible.getMaxY());
        }
        if (stages.practiceMeter != null) {
            stages.practiceMeter.advance(dt);
            if (stages.practiceReadout != null && stages.practiceMeter.total() > 0)
                stages.practiceReadout.setText("DPS " + DamageNumbers.format(stages.practiceMeter.dps())
                        + "   累计 " + DamageNumbers.format(stages.practiceMeter.total()));
            if (stages.practiceTarget != null) stages.practiceTarget.setProperty("practiceDps", stages.practiceMeter.dps());
        }
        if (indoorDoor != null) indoorDoor.update(dt, playerX, playerY);
        if (resident != null) {
            resident.update(dt, (x, y) -> overlapsSolid(x, y)
                    || Math.abs(x - playerX) < 12 && Math.abs(y - playerY) < 10);
            resident.updateBubble(dt, playerX, playerY);
        }
        iceFreeze.advance(dt);
        vineBinding.advance(dt);
        boolean dashing = dash.active();
        boolean frozen = dash.frozen() || iceFreeze.active();
        boolean bound = vineBinding.active();
        double burst = dash.advance(dt);
        boolean introducingBoss=bossIntroduction!=null;
        double initialX = playerX, initialY = playerY;
        Point2D travel;
        if (frozen || bound || introducingBoss) {
            resetWalkMotion();
            travel = Point2D.ZERO;
        } else if (dashing) {
            walkMotion.reset();
            travel=new Point2D(dash.directionX()*burst,dash.directionY()*burst);
        } else {
            double groundSpeed=boss==null?1:boss.walkMultiplier(new Point2D(playerX,playerY));
            double shieldSpeed = reflect.raised() ? ReflectShield.WALK_MULTIPLIER : 1;
            double sniperMove = weapons.equipped() == WeaponState.Profile.SNIPER ? .90 : 1;
            double slotStride=weapons.slot.active(BattleSlot.Result.FIRE)?1.40:1;
            double maxSpeed=PLAYER_SPEED * economy.walkMultiplier() * groundSpeed * shieldSpeed * sniperMove * slotStride;
            travel=walkMotion.advance(router.inputX(),router.inputY(),maxSpeed,dt);
            if(boss!=null) travel=boss.adjustWalkingTravel(new Point2D(playerX,playerY),travel,dt);
        }
        if (bladePush.active()) {
            if (dashing) bladePush.clear();
            else travel=travel.add(bladePush.advance(dt));
        }
        if (!vortexPull.equals(Point2D.ZERO)) {
            if (!dashing && !bound && !introducingBoss) travel=travel.add(vortexPull);
            vortexPull=Point2D.ZERO;
        }
        double length = travel.magnitude();
        if (length > 1e-9) {
            int steps = Math.max(1, (int) Math.ceil(length / 4));
            double dx = travel.getX() / steps, dy = travel.getY() / steps;
            for (int i = 0; i < steps; i++) {
                if(dashing && boss!=null && boss.dashDisabled(new Point2D(playerX,playerY))) {
                    dash.stopAtWall();
                    break;
                }
                boolean freeX = tryMove(dx, 0);
                boolean freeY = tryMove(0, dy);
                if (!dashing && (!freeX || !freeY)) {
                    if (!freeX && dy == 0 && tryBridgeEntrySlide(dx, 0)) freeX = true;
                    else if (!freeY && dx == 0 && tryBridgeEntrySlide(0, dy)) freeY = true;
                }
                if (!dashing && (!freeX || !freeY)) {
                    // Finish this frame's remaining substeps along the wall.
                    walkMotion.blockAxes(!freeX, !freeY);
                    if (!freeX) dx = 0;
                    if (!freeY) dy = 0;
                    if (dx == 0 && dy == 0) break;
                }
                if(dashing && boss!=null && boss.dashDisabled(new Point2D(playerX,playerY))) {
                    dash.stopAtWall();
                    break;
                }
                if (dashing && !(freeX && freeY)) { dash.stopAtWall(); break; }
                if (weapons.slot.active(BattleSlot.Result.FIRE)) shots.fireTrail(new Point2D(playerX,playerY));
            }
            if (dashing && !dash.active() && weapons.slot.active(BattleSlot.Result.FIRE))
                shots.fireBurst(new Point2D(playerX,playerY),3*RoomLandscape.TILE,6,closedDoor());
            if (dashing && (playerX != initialX || playerY != initialY)) {
                shots.dashResonance(new Point2D(initialX,initialY),new Point2D(playerX,playerY),closedDoor());
            }
            if (dashing) frame = Math.min(7, (int) (dash.progress() * 8));
            else {
                strideDistance += Math.hypot(playerX - initialX, playerY - initialY);
                frame = (frame + (int)(strideDistance / RUN_FRAME_DISTANCE)) % 8;
                strideDistance %= RUN_FRAME_DISTANCE;
            }
            player.setZIndex(StageBuilder.depth(playerY));
            if (training!=null && training.passedEastDoor(playerX)) {
                stages.loadTrainingArea(training.area.next());
                trainingRoomSweep = new TrainingRoomSweep(settingsStore.visuals().get(VisualOptions.Channel.FLASH));
                transferLayer.getChildren().add(trainingRoomSweep.view);
                return;
            }
            stages.checkRoomTransition(initialX, initialY);
        }
        if (dashing) {
            playerVelocity = dt > 1e-9
                    ? new Point2D((playerX-initialX)/dt,(playerY-initialY)/dt)
                    : Point2D.ZERO;
        } else {
            // Use the post-acceleration state, rather than this frame's average displacement.
            playerVelocity = walkMotion.velocity();
        }
        parryFeedback.update(dt, playerX, playerY, settingsStore.visuals().get(VisualOptions.Channel.FLASH));
        equippedGun.recover(dt);
        updateSniperCameraAim();
        shootingCamera.advance(dt);
        playerSprite.setEffect(bound ? vineBindTint : frozen ? frostTint : null);
        poseClock+=dt;
        updatePose(dashing || playerX != initialX || playerY != initialY);
        weapons.advance(dt, triggerHeld && !reflect.raised() && !iceFreeze.active() && !bound && !introducingBoss);
        if (dashing && !dash.active()) weapons.combos.dashEnded();
        vitals.clampShield();
        weapons.shieldFull(vitals.shield()==vitals.shieldCapacity());
        if(developer.infiniteEnergy) weapons.restore(weapons.capacity());
        shots.mods.weapons=weapons;
        shots.setOneHitKill(developer.oneHitKill);
        updateDormantMimic(dt);
        updatePlayerCues();
        if(bossIntroduction==null) {
            SolidBounds door=closedDoor();
            shots.setResonances(economy.resonances());
            shots.updateMagneticField(dt,new Point2D(playerX,playerY),door,
                    weapons.active(WeaponMod.Slot.IMPACT)==WeaponMod.MAGNET_LOCK);
            shots.playerPose(new Point2D(playerX,playerY),router.aimPoint(),weapons.equipped());
            shots.update(dt,door);
            if (hitStop.active()) {
                updateSwitchPrompt();
                return;
            }
        }
        reflect.halfAngle=economy.shieldHalfAngle();
        if (reflect.raised()) reflect.aimAt(router.aimPoint().subtract(playerX, playerY - 10));
        int shieldBeforeTick=vitals.shield();
        int healthBeforeTick=vitals.health();
        boolean lastStandReady=vitals.lastStandAvailable();
        developer.updateVitals(vitals,dt,playerX != initialX || playerY != initialY);
        reportPlayerDamage(shieldBeforeTick,healthBeforeTick, PlayerProfile.Cause.POISON, "POISON");
        if(lastStandReady && !vitals.lastStandAvailable() && vitals.health()>0) announceLastStand();
        if (battleDoors != null) battleDoors.update(dt);
        if (battle != null) {
            var feet = new Point2D(playerX,playerY);
            for (var room : studyRooms) room.update(dt,feet,battle,currentRoomId);
            battle.update(dt,feet,currentRoomId);
            if (hitStop.active()) return;
        }
        var feet = new Point2D(playerX, playerY);
        treeOcclusion.update(battle == null ? List.of() : battle.enemyFeet(), feet, dt);
        if(boss!=null && vitals.health()>0) boss.update(dt,new Point2D(playerX,playerY));
        if(mimic!=null && vitals.health()>0) mimic.update(dt,new Point2D(playerX,playerY));
        if(stages.entranceButterfly!=null && currentRoomId==gameMap.entranceId())
            stages.entranceButterfly.sample(poseClock/3.2);
        poisonPulse.view.setVisible(vitals.poison()>=0);
        if(vitals.poison()>=0) poisonPulse.sample((vitals.poisonDuration()-vitals.poison())/1.6);
        boolean inGoo=boss!=null && boss.walkMultiplier(new Point2D(playerX,playerY))<1;
        slowDial.view.setVisible(inGoo);
        if(inGoo) slowDial.sample(poseClock/2.4);
        if (!session.potionHintShown && training==null && economy.carried()!=null) {
            session.potionHintShown=true;
            noticeText.setText(router.bracketKey(InputRouter.Action.DRINK_POTION)+" 饮用随身药水");
            noticeTime=2.5;
        }
        if (training!=null) {
            if (!weapons.hasEnergy()) weapons.restore(weapons.capacity());
            training.update(dt,feet,dashing,reflect);
            var milestone = training.consumeDashMilestone();
            if (milestone != null) shots.effects.play("pickups/collect-burst", milestone.getX(), milestone.getY() - 6, 40, .48);
            if (training.step==WorkshopTraining.Step.PASSAGE) battleDoors.open();
            training.drawGuide(feet,dash,trainingMarker);
            if (trainingMasterView != null) {
                int cols = Math.max(1, (int) art.masterIdle.getWidth() / 64);
                int f = (int) (hudClock * 6) % cols;
                trainingMasterView.setViewport(new Rectangle2D(f * 64, 0, 64, 80));
            }
        }
        if (sandbox != null) sandbox.update(dt,feet);
        reflect.advance(dt);
        if (trainingHud != null) trainingHud.update(training, feet, dash, reflect);
        if (trainingMentor != null) trainingMentor.update(training, feet, reflect,
                mode == RunMode.PLAYING && floorTransfer == null && !weapons.slot.spinning());
        if (trainingSpotlight != null) {
            Point2D machineScreen = training != null && training.area == WorkshopTraining.Area.MACHINE
                    ? worldToScreen(WorkshopTraining.MACHINE.getX(), WorkshopTraining.MACHINE.getY()) : null;
            trainingSpotlight.update(dt, training, feet, reflect, weapons, router, machineScreen,
                    mode == RunMode.PLAYING && floorTransfer == null && !weapons.slot.spinning());
        }
        if (discoveryHud != null) {
            if (!inPracticeMode() && gameMap != null) {
                for (var profile : WeaponState.WEAPONS) {
                    if (weapons.unlocked(profile)) {
                        saves.recordWeapon(profile);
                        if (session.runWeapons.add(profile)
                                && session.announcedDiscoveries.add("WEAPON:" + profile.name()))
                            discoveryHud.enqueueWeapon(profile);
                    }
                }
            }
            discoveryHud.update(dt, mode == RunMode.PLAYING && !mapExpanded && floorTransfer == null
                    && !weapons.slot.spinning() && bossIntroduction == null);
        }
        updateScopePosition();
        if (battle != null && battle.eventTrialProgress() instanceof GrassBattle.TrialProgress trial) {
            int remainingTenths = Math.max(0, (int) Math.ceil(trial.remaining() * 10));
            if (remainingTenths != lastTrialTenths || trial.kills() != lastTrialKills
                    || trial.total() != lastTrialTotal) {
                noticeText.setText("精英试炼  " + remainingTenths / 10 + "." + remainingTenths % 10
                        + " 秒  " + trial.kills() + " / " + trial.total());
                lastTrialTenths = remainingTenths;
                lastTrialKills = trial.kills();
                lastTrialTotal = trial.total();
            }
            noticeTime = .1;
        } else {
            lastTrialTenths = lastTrialKills = lastTrialTotal = -1;
        }
        noticeTime=Math.max(0,noticeTime-dt);
        noticeText.setVisible(mode == RunMode.PLAYING && noticeTime > 0);
        if (trainingGuide != null) syncTrainingGuides();
        updateInteractionHints(dt);
        if(injuryTime>0){
            injuryTime=Math.max(0,injuryTime-dt);
            playerSprite.setImage(hurtSheet);
            playerSprite.setViewport(new Rectangle2D(Math.min(4,(int)((.24-injuryTime)*20))*64,facingRow*64,64,64));
        }
        playerSprite.setOpacity(vitals.recentlyHit() ? .75 : 1);
        if (vitals.health()==0) {
            beginDying(dt);
            return;
        }
        fireAutomatic();
        if (triggerHeld && bossIntroduction==null) fireWeapon();
        updateSwitchPrompt();
        if (battleSlotHud!=null) battleSlotHud.render(weapons.slot);
        updateShieldView();
        updateCombatHud(dt);
        dashTrail.setVisible(dash.active());
        if (dash.active()) {
            dashTrail.setImage(runSheet);
            dashTrail.setViewport(playerSprite.getViewport());
            dashTrail.setOpacity(dash.immuneToDirectHit() ? 0.56 : 0.24);
            double trailLength = 10 * Math.sin(Math.PI * dash.progress());
            dashTrail.setTranslateX(-dash.directionX() * trailLength);
            dashTrail.setTranslateY(-dash.directionY() * trailLength);
        }
    }

    void beginDying(double dt) {
        // Close the save before the death animation, even if the process stops during it.
        if (!inPracticeMode()) saves.settle(false);
        updateCombatHud(dt);
        overlays.setMode(RunMode.DYING);
        deathTime = 0;
        playerSprite.setImage(deathSheet);
        equippedGun.setVisible(false);
        equippedGun.spillLight().setVisible(false);
        dashTrail.setVisible(false);
        playerSprite.setOpacity(1);
    }

    private void updateFps(double tpf) {
        if (!developer.showFps || fpsLabel == null || !Double.isFinite(tpf) || tpf <= 0) return;
        smoothedFrameTime = smoothedFrameTime == 0
                ? tpf : smoothedFrameTime + (tpf - smoothedFrameTime) * .18;
        int fps = (int) Math.round(1.0 / smoothedFrameTime);
        int frameMillis = (int) Math.round(smoothedFrameTime * 1000);
        if (fps != displayedFps || frameMillis != displayedFrameMillis) {
            fpsLabel.setText("FPS " + fps + "  " + frameMillis + " ms");
            displayedFps = fps;
            displayedFrameMillis = frameMillis;
        }
    }

    void setFpsVisible(boolean visible) {
        developer.showFps = visible;
        if (fpsLabel != null) {
            fpsLabel.setVisible(visible);
            if (visible) fpsLabel.toFront();
        }
        smoothedFrameTime = 0;
        displayedFps = -1;
        displayedFrameMillis = -1;
    }

    private SolidBounds closedDoor() { return indoorDoor == null ? null : indoorDoor.closedBounds(); }
    private boolean inPractice() { return workshop && ShotField.RANGE.contains(playerX, playerY); }

    void shieldBroken() {
        if (mode == RunMode.PLAYING && floorTransfer == null) {
            GameSound.SHIELD_BREAK.play();
            var visuals = settingsStore.visuals();
            if (visuals.get(VisualOptions.Channel.PARTICLES) > 0) {
                Point2D at = new Point2D(playerX, playerY - 10).add(reflect.direction.multiply(ReflectShield.RADIUS));
                shots.effects.play("impacts/parry", at.getX(), at.getY(), 48, .36);
            }
            shootingCamera.slam(.35 * visuals.get(VisualOptions.Channel.SHAKE));
            noticeText.setText("护盾破损，冷却 7 秒");
            noticeTime = 1.4;
        }
        updateShieldView();
        updateLoadoutHud(0);
        syncTrainingHud();
    }

    void shieldReady() {
        if (mode == RunMode.PLAYING && floorTransfer == null) GameSound.SHIELD_READY.play();
        updateLoadoutHud(0);
        syncTrainingHud();
    }

    private void updatePlayerCues() {
        shots.slotCues.follow("holy/divine-shield",weapons.slot.active(BattleSlot.Result.MIRROR),playerX,playerY,62,.62);
        shots.bodyCues.follow("nature/root-snare",vineBinding.active(),playerX,playerY,68,.88);
    }

    void updateShieldView() {
        shieldView.setVisible(reflect.raised());
        shieldAngle.setAngle(Math.toDegrees(Math.atan2(reflect.direction.getY(),reflect.direction.getX())));
    }

    private void syncShotResonances() {
        shots.setResonances(economy.resonances());
        shots.setMirrorResonance(economy.resonance(WeaponMod.Theme.MIRROR)
                && vitals.shield()==vitals.shieldCapacity());
    }

    private void fireAutomatic() {
        if (reflect.raised() || iceFreeze.active() || vineBinding.active() || bossIntroduction != null
                || training != null && training.step == WorkshopTraining.Step.RANGED) {
            weapons.combos.cancelAutomatic();
            automaticEffects = null;
            return;
        }
        SwitchCombo.Move move;
        while ((move = weapons.combos.takeAutomatic()) != null) {
            updatePose(dash.active() || router.inputX()!=0 || router.inputY()!=0);
            Point2D muzzle = equippedGun.muzzleInFrame().add(player.getX(), player.getY());
            boolean wide = move.skill().to == WeaponState.Profile.SHOTGUN;
            boolean freePractice = freeFirePractice();
            var spec = weapons.automaticShot(freePractice, vitals.shield()==vitals.shieldCapacity(),
                    dash.active() || walkMotion.velocity().magnitude() > 1e-9, economy.power());
            shots.playerPose(new Point2D(playerX,playerY),router.aimPoint(),weapons.equipped());
            syncShotResonances();
            var volley = shots.automaticVolley(move,spec,inPractice(),automaticEffects);
            if (shots.fireAutomatic(move, volley, new Point2D(playerX, playerY), muzzle,
                    equippedGun.angleRadians(), closedDoor())) {
                weapons.automaticFired(spec,freePractice);
                if (training != null) training.automaticFired(move, spec);
                (wide ? GameSound.SHOTGUN : move.skill().to == WeaponState.Profile.SMG
                        ? GameSound.SMG : GameSound.BURST_PISTOL).play();
                shots.emitMuzzleResidue(wide, muzzle, equippedGun.angleRadians());
                equippedGun.showFlash(wide);
            }
        }
        if (weapons.combos.active() == null) automaticEffects = null;
    }

    private WeaponState.Profile chamberPress;

    void pressTrigger() {
        chamberPress = !reflect.raised() && !iceFreeze.active() && !vineBinding.active()
                && weapons.active(WeaponMod.Slot.ACTION) == WeaponMod.LAST_CHAMBER
                && !weapons.canAfford(economy.saving()) ? weapons.equipped() : null;
        fireWeapon();
    }

    boolean freeFirePractice() {
        return workshop || sandbox != null || (training != null && training.area == WorkshopTraining.Area.MACHINE);
    }

    void fireWeapon() {
        if (reflect.raised() || iceFreeze.active() || vineBinding.active()) return;
        boolean practice = inPractice();
        vitals.clampShield();
        // Mouse-down can arrive between update frames. Read the motion state here so
        // the shot follows the hand immediately instead of using the previous frame.
        Point2D launchVelocity = dash.frozen() ? Point2D.ZERO
                : dash.active() ? playerVelocity : walkMotion.slingReady() ? walkMotion.velocity() : Point2D.ZERO;
        boolean moving = dash.active() || launchVelocity.magnitude() > 1e-9;
        shots.playerPose(new Point2D(playerX,playerY),router.aimPoint(),weapons.equipped());
        var shot = weapons.shoot(freeFirePractice(),vitals.shield()==vitals.shieldCapacity(),
                moving,economy.power(),economy.saving(),weapons.slot.active(BattleSlot.Result.ARC),
                chamberPress == weapons.equipped() ? vitals : null);
        if (shot == null) return;
        chamberPress = null;
        syncShotResonances();
        shots.setLaunchVelocity(launchVelocity);
        boolean wide = shot.profile() == WeaponState.Profile.SHOTGUN;
        var shotSound = switch (shot.profile()) {
            case PISTOL -> shot.action()==WeaponMod.SHORT_BURST ? GameSound.BURST_PISTOL : GameSound.PISTOL;
            case EMERGENCY -> GameSound.EMERGENCY;
            case SHOTGUN -> GameSound.SHOTGUN;
            case SMG -> GameSound.SMG;
            case SNIPER -> GameSound.SNIPER;
        };
        shotSound.play();
        // Aim also updates on the press, including clicks between two render frames.
        updatePose(moving);
        Point2D muzzle = equippedGun.muzzleInFrame().add(player.getX(), player.getY());
        double angle = equippedGun.shotAngle(muzzle,router.aimPoint());
        shots.fire(shot, practice, new Point2D(playerX, playerY), muzzle, angle, closedDoor(), scoped);
        if (shot.profile() == WeaponState.Profile.SNIPER) {
            shots.emitSniperMuzzleFlash(muzzle, equippedGun.angleRadians());
            equippedGun.recoilWithoutFlash();
        } else {
            shots.emitMuzzleResidue(wide, muzzle, equippedGun.angleRadians());
            equippedGun.showFlash(wide);
        }
        updateLoadoutHud(0);
    }

    void updateLoadoutHud(double dt) {
        if (combatLoadout == null) return;
        combatLoadout.update(dt, weapons, reflect, dash, economy, vitals,
                dash.frozen() || iceFreeze.active(), workshop || sandbox != null, settingsStore.visuals(), allowsBattleSlot());
    }
    private void updateSwitchPrompt() {
        if (switchPrompt == null) return;
        if (!weapons.canSwitchWeapon() || training != null && training.step == WorkshopTraining.Step.RANGED) {
            switchPrompt.setVisible(false);
            return;
        }
        switchPrompt.update(weapons, router.keyLabel(InputRouter.Action.SWITCH_WEAPON));
    }

    /** Gently funnels single-axis doorway movement past a bridge rail end cap so entering bridges never snags. */
    private boolean tryBridgeEntrySlide(double dx, double dy) {
        if (bridgeRails.isEmpty()) return false;
        boolean horizontalMove = dx != 0 && dy == 0;
        SolidBounds nextFeet = playerFootprint(playerX + dx, playerY + dy);
        boolean hitRailEnd = false;
        for (BridgeRail rail : bridgeRails) {
            if (rail.horizontal() == horizontalMove && nextFeet.overlaps(rail.bounds())) {
                hitRailEnd = true;
                break;
            }
        }
        if (!hitRailEnd) return false;
        int maxSearch = horizontalMove ? 16 : 12;
        double step = Math.abs(horizontalMove ? dx : dy);
        for (int dist = 1; dist <= maxSearch; dist++) {
            for (int sign : new int[]{-1, 1}) {
                double offX = horizontalMove ? 0 : sign * dist;
                double offY = horizontalMove ? sign * dist : 0;
                if (!overlapsSolid(playerX + dx + offX, playerY + dy + offY)) {
                    double slide = sign * Math.min(step, dist);
                    boolean nudged = horizontalMove ? tryMove(0, slide) : tryMove(slide, 0);
                    if (nudged) {
                        tryMove(dx, dy);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean tryMove(double dx, double dy) {
        if (dx == 0 && dy == 0) return true;
        var ferry = studyFerries.get(currentRoomId);
        if (ferry!=null && ferry.blocks(playerX+dx,playerY+dy)) return false;
        if (overlapsSolid(playerX + dx, playerY + dy)) return false;
        if (resident != null && resident.blocks(playerX + dx, playerY + dy)) return false;
        player.translate(dx, dy);
        playerX += dx;
        playerY += dy;
        return true;
    }

    void resetWalkMotion() {
        walkMotion.reset();
        playerVelocity = Point2D.ZERO;
    }

    private void damagePlayer(int damage, PlayerProfile.Cause cause, String source) {
        int shieldBefore=vitals.shield();
        int healthBefore=vitals.health();
        boolean lastStandReady=vitals.lastStandAvailable();
        developer.applyDamage(vitals,damage);
        if (sandbox != null && vitals.health() < 1) vitals.setHealth(1);
        reportPlayerDamage(shieldBefore,healthBefore,cause,source);
        if(lastStandReady && !vitals.lastStandAvailable() && vitals.health()>0) announceLastStand();
    }

    private void damageTrainingPlayer(int rawDamage, String source) {
        if (vitals.recentlyHit()) return;
        int reduced = Math.max(1, rawDamage / 2);
        damagePlayer(reduced, PlayerProfile.Cause.ENEMY, source);
        if (vitals.recentlyHit()) vitals.extendInvulnerability(1.0);
        if (training != null) training.hit(reflect);
    }

    static String bossKey(int stage) {
        return switch (stage) {
            case 3 -> "DEALER_FURNACE";
            case 4 -> "MILL_PUPPET";
            default -> "SLIME_HEART";
        };
    }

    private void damageEnemy(int damage) {
        var cause = mimic != null ? PlayerProfile.Cause.MIMIC :
                bossMusicActive() ? PlayerProfile.Cause.BOSS : PlayerProfile.Cause.ENEMY;
        String source = cause == PlayerProfile.Cause.BOSS ? bossKey(stageNumber) : cause.name();
        damagePlayer(loop.scaleEnemyDamage(damage), cause, source);
    }

    private void announceLastStand() {
        noticeText.setText("不屈发动，免死 2 秒");
        noticeTime=1.5;
        GameSound.LAST_STAND.play();
    }

    private void reportPlayerDamage(int shieldBefore,int healthBefore, PlayerProfile.Cause cause, String source) {
        int shieldLost=Math.max(0,shieldBefore-vitals.shield());
        boolean enemyHit=cause==PlayerProfile.Cause.ENEMY || cause==PlayerProfile.Cause.BOSS
                || cause==PlayerProfile.Cause.MIMIC;
        if (shieldLost>0 && vitals.shield()==0 && weapons.shieldBroken() && enemyHit && shots!=null) {
            var spec=ShotSpec.plain(weapons.equipped());
            var volley=new VolleyBudget(spec,spec.baseDamage(),inPractice());
            volley.suppressRefund();
            shots.mods.bees(volley,new Point2D(playerX,playerY-10),4,.30,WeaponMod.HIVE_CELL,closedDoor());
        }
        int healthLost=Math.max(0,healthBefore-vitals.health());
        if(shieldLost+healthLost==0) return;
        if (!inPracticeMode()) {
            saves.lastDamageCause = cause;
            saves.lastDamageSource = source;
        }
        if (healthBefore>1 && vitals.health()==1 && weapons.slot.full()) startBattleSlot();
        reflect.breakStreak();
        if (healthLost>0 && session.activeBounty!=null) session.activeBounty.healthLost();
        shots.showPlayerDamage(new Point2D(playerX,playerY-30),shieldLost,healthLost);
        injuryTime=.24;
        GameSound.PLAYER_HURT.play();
    }

    private void updatePose(boolean moving) {
        Point2D target = router.aimPoint().subtract(player.getX(), player.getY());
        double scale = PLAYER_FRAME_SIZE / 64;
        double dx = target.getX() - 32 * scale, dy = target.getY() - 34 * scale;
        if (dash.active()) {
            dx = dash.directionX();
            dy = dash.directionY();
        }
        if (Math.hypot(dx, dy) > 1e-8)
            facingRow = Math.abs(dx) > Math.abs(dy) ? (dx < 0 ? 1 : 2) : (dy < 0 ? 3 : 0);
        int column = moving ? frame : (int)(poseClock*6)%12;
        playerSprite.setImage(moving ? runSheet : idleSheet);
        playerSprite.setViewport(new javafx.geometry.Rectangle2D(column * 64, facingRow * 64, 64, 64));
        playerSprite.setScaleX(1);
        equippedGun.pose(facingRow, moving ? frame + 1 : 0, scale, target);
        equippedGun.setViewOrder(facingRow == 3 ? 1 : -1);
    }

    private void loadCharacterFrames() {
        hurtSheet=loadImage("/sprites/player/Unarmed_Hurt_with_shadow.png");
        deathSheet=loadImage("/sprites/player/Unarmed_Death_with_shadow.png");
        idleSheet = loadImage("/sprites/player/Unarmed_Idle_with_shadow.png");
        runSheet = loadImage("/sprites/player/Unarmed_Run_with_shadow.png");
        playerSprite.setImage(idleSheet);
        playerSprite.setViewport(new javafx.geometry.Rectangle2D(0, 0, 64, 64));
        playerSprite.setFitWidth(PLAYER_FRAME_SIZE);
        playerSprite.setFitHeight(PLAYER_FRAME_SIZE);
        playerSprite.setPreserveRatio(false);
        playerSprite.setSmooth(false);
    }

    private Image loadImage(String path) {
        URL resource = getClass().getResource(path);
        if (resource == null) throw new IllegalStateException("Missing player sprite " + path);
        return new Image(resource.toExternalForm(), false);
    }

    private java.util.function.Supplier<String> tutorialText;

    private String thawHint() {
        return "冰冻中  交替按 "+router.keyLabel(InputRouter.Action.MOVE_A)+" / "
                +router.keyLabel(InputRouter.Action.MOVE_D)+" 快速解冻";
    }

    void refreshKeybindHints() {
        for (var fixture : interactables) ChestInteractCue.refresh(fixture.prompt(),router);
        if (stages.ferryPrompt != null) stages.ferryPrompt.setText(router.interactHint());
        if (tutorialCue != null && tutorialText != null) {
            tutorialCue.setText(tutorialText.get());
            tutorialCue.relocate((getAppWidth()-tutorialCue.getGraphic().getLayoutBounds().getWidth())/2,14);
        }
        if (noticeText != null) {
            String text = noticeText.getText();
            if (text.endsWith(" 快速解冻")) noticeText.setText(thawHint());
            if (text.endsWith(" 饮用随身药水")) noticeText.setText(router.bracketKey(InputRouter.Action.DRINK_POTION)+" 饮用随身药水");
            if (text.endsWith(" 查看图鉴") || text.endsWith(" 运粮河手记")) noticeText.setText(router.bracketKey(InputRouter.Action.STORY_JOURNAL)+" 查看图鉴");
        }
        if (training != null) refreshTrainingGuide();
        updateLoadoutHud(0);
        drawRoomMap();
    }

    void showTutorialHint(java.util.function.Supplier<String> text) {
        tutorialText = text;
        tutorialCue = GuidePrompts.tutorialCue(text.get(),pixelFontFamily,getAppWidth(),router);
        uiLayer.getChildren().add(tutorialCue);
    }

    // Input callbacks can change the lesson between game ticks.
    private void refreshTrainingGuide() {
        training.drawGuide(new Point2D(playerX, playerY), dash, trainingMarker);
        syncTrainingGuides();
    }

    void syncTrainingGuides() {
        boolean playing = mode == RunMode.PLAYING && floorTransfer == null;
        if (tutorialCue != null) tutorialCue.setVisible(playing);
        if (trainingGuide != null) trainingGuide.update(playing, hudClock);
    }

    void syncTrainingHud() {
        boolean active = mode == RunMode.PLAYING && floorTransfer == null;
        if (trainingHud != null) {
            trainingHud.setPlaying(active);
            trainingHud.update(training, new Point2D(playerX, playerY), dash, reflect);
        }
        if (trainingMentor != null) {
            trainingMentor.update(training, new Point2D(playerX, playerY), reflect, active && !weapons.slot.spinning());
        }
        if (trainingSpotlight != null) {
            Point2D machineScreen = training != null && training.area == WorkshopTraining.Area.MACHINE
                    ? worldToScreen(WorkshopTraining.MACHINE.getX(), WorkshopTraining.MACHINE.getY()) : null;
            trainingSpotlight.update(0, training, new Point2D(playerX, playerY), reflect, weapons, router, machineScreen,
                    active && !weapons.slot.spinning());
        }
    }

    private Point2D worldToScreen(double x, double y) {
        var viewport = getGameScene().getViewport();
        return new Point2D((x - viewport.getX()) * viewport.getZoom(),
                (y - viewport.getY()) * viewport.getZoom());
    }

    void showTrainingExit() {
        weapons.slot.fillForPractice();
        stages.addFixture("trainingExit",WorkshopTraining.EXIT.getX(),WorkshopTraining.EXIT.getY(),
                "前往草坪","进入运粮河 1-1",Color.AQUAMARINE);
        refreshTrainingGuide();
        updateLoadoutHud(0);
        syncTrainingHud();
    }

    void skipTrainingStep() {
        switch(training.step) {
            case WALK, CRATE, SWITCH_WEAPON -> {
                if (!weapons.unlocked(WeaponState.Profile.SHOTGUN)) weapons.unlock(WeaponState.Profile.SHOTGUN);
                training.passage("配枪坪已通过");
            }
            case MACHINE -> training.passage("改枪间已通过");
            case DASH, BLOCK, PARRY -> {
                if (training.step == WorkshopTraining.Step.BLOCK) reflect.reset();
                training.skipToBriefing();
                overlays.showTrainingFightBriefing();
            }
            case MELEE -> battle.completeRoom(new Point2D(playerX,playerY));
            case RANGED -> {
                training.passage("试盾场已通过");
                battle.completeRoom(new Point2D(playerX,playerY));
            }
            case SUPPLY, CHEST -> {
                training.step=WorkshopTraining.Step.EXIT;
                showTrainingExit();
            }
            case PASSAGE, EXIT -> { }
        }
        if (training.step == WorkshopTraining.Step.PASSAGE) refreshTrainingGuide();
    }

    GrassBattle.World createCombatWorld() {
        return new GrassBattle.World() {
            public Entity place(Node n, Point2D p, int depth) {
                Entity e = stages.addWorldNode(n, null, p.getX(), p.getY(), false);
                e.setZIndex(depth);
                return e;
            }
            public void remove(Entity e) { stages.sceneEntities.remove(e); e.removeFromWorld(); }
            public void sound(GameSound cue) { cue.play(); }
            public void enemyDefeated() { economy.enemyDefeated(); }
            public void enemyDefeated(Point2D at, boolean burning) {
                enemyDefeated(at,burning,false);
            }
            public void enemyDefeated(Point2D at, boolean burning, boolean environmental) {
                economy.enemyDefeated();
                if (training==null) weapons.slot.kill(vitals.health(),vitals.shield(),environmental);
                if (environmental) {
                    session.trapKills++;
                    if (session.activeBounty!=null) session.activeBounty.trapKill();
                }
                shots.enemyDefeated(at,burning);
            }
            public void absorbed(Point2D at) {
                GameSound.SHIELD_BLOCK.play();
                if (particleStrength() > 0) shots.effects.play("impacts/parry", at.getX(), at.getY(), 28, .25);
                if (sandbox != null) sandbox.blocked();
                if (training != null) {
                    training.absorbed();
                    if (!reflect.broken()) {
                        noticeText.setText("挡住了！");
                        noticeTime = 1.2;
                    }
                }
            }
            public void reflected(Point2D at, ReflectShield.ContactResult result) {
                weapons.storeParry(result.perfect());
                if (sandbox != null) sandbox.parried(result);
                weapons.combos.parry(weapons.nextUnlockedWeapon(),
                        result.attacker() == null && sandbox != null ? sandbox.launcherTarget() : result.attacker(),
                        result.perfect());
                updateSwitchPrompt();
                updateLoadoutHud(0);
                if (!inPracticeMode()) {
                    session.parryCount++;
                    if (result.perfect()) session.perfectParryCount++;
                }
                if (result.perfect() && !reflect.mirror() && sandbox == null) {
                    weapons.slot.perfectParry();
                    if (battleSlotHud!=null) battleSlotHud.render(weapons.slot);
                }
                if (training!=null) training.reflected(result);
                if (result.perfect()) {
                    hitStop.request(HitStop.Impact.PERFECT_PARRY);
                    if (session.activeBounty!=null) session.activeBounty.perfectParry();
                }
                (result.perfect() ? GameSound.PERFECT_PARRY : GameSound.REFLECT).play();
                var visuals = settingsStore.visuals();
                double particles = visuals.get(VisualOptions.Channel.PARTICLES);
                parryFeedback.show(result, visuals.get(VisualOptions.Channel.FLASH), playerX, playerY);
                if (particles > 0) {
                    shots.effects.play("impacts/parry",at.getX(),at.getY(),32,.28);
                }
                boolean recovered = result.perfect() && vitals.health()>0 && vitals.shield()<vitals.shieldCapacity();
                shots.parryResonance(at);
                if (recovered) vitals.setShield(vitals.shield() + 1);
                String message = result.perfect() ? "完美弹反" : "弹反成功";
                if (result.energyRestored() > 0) message += "  能量 +" + DamageNumbers.format(result.energyRestored());
                else if (!result.perfect() && reflect.normalParryEnergyRemaining() == 0)
                    message += "  本房间普通回能已达上限";
                noticeText.setText(message + (recovered ? "  护盾 +1" : ""));
                noticeTime=1.1;
            }
            public void slamImpact() {
                GameSound.BOSS_SLAM.play();
                shootingCamera.slam(settingsStore.visuals().get(VisualOptions.Channel.SHAKE));
            }
            public void freeze(double duration) {
                if(developer.ignoreDamage || dash.immuneToDirectHit() || vitals.recentlyHit() || dash.frozen()) return;
                dash.freeze(duration);
                if(dash.frozen()) GameSound.PLAYER_FREEZE.play();
                damageEnemy(1);
                shots.effects.play("ice/frost-nova",playerX,playerY-10,40,.48);
            }
            public void freezePlayerFromSeed() {
                if(developer.ignoreDamage || dash.immuneToDirectHit() || !iceFreeze.freeze()) return;
                GameSound.PLAYER_FREEZE.play();
                noticeText.setText(thawHint());
                noticeTime=3;
                shots.effects.play("ice/frost-nova",playerX,playerY-10,40,.48);
            }
            public void poisonPlayer(double duration) {
                poisonPlayer(duration,1);
            }
            public void poisonPlayer(double duration,double damageMultiplier) {
                if(developer.ignoreDamage || dash.immuneToDirectHit() || economy.poisonImmune()) return;
                if(vitals.applyPoison((int)Math.round(duration),damageMultiplier*loop.enemyDamageMultiplier()))
                    GameSound.PLAYER_POISON.play();
            }
            public void bindPlayer(double duration) {
                if(developer.ignoreDamage || dash.immuneToDirectHit() || !vineBinding.bind(duration)) return;
                GameSound.PLAYER_BIND.play();
                noticeText.setText("藤蔓缠绕  无法行动");
                noticeTime=duration;
                updatePlayerCues();
            }
            public void vortexPull(Point2D displacement) {
                if (!dash.active() && !vineBinding.active() && bossIntroduction == null)
                    vortexPull = vortexPull.add(displacement);
            }
            public double particleStrength() { return settingsStore.visuals().get(VisualOptions.Channel.PARTICLES); }
            public boolean bladeHit(Point2D push) {
                if (developer.ignoreDamage || dash.immuneToDirectHit() || economy.trapImmune() || vitals.recentlyHit()) return false;
                damagePlayer(1, PlayerProfile.Cause.TRAP, "ROTOR");
                bladePush.start(push);
                return true;
            }
            public void hazard(FloorHazard.Type type) {
                if(developer.ignoreDamage || dash.immuneToDirectHit() || type==FloorHazard.Type.SPIKE && economy.trapImmune()
                        || type==FloorHazard.Type.FIRE && economy.fireImmune()
                        || type==FloorHazard.Type.SPORE && economy.poisonImmune()) return;
                if(type==FloorHazard.Type.SPORE) {
                    if(vitals.applyPoison()) GameSound.PLAYER_POISON.play();
                } else damagePlayer(1, type == FloorHazard.Type.FIRE ? PlayerProfile.Cause.FIRE
                        : PlayerProfile.Cause.TRAP, type.name());
            }
            public ReflectShield reflector() { return reflect; }
            public void encountered(GrassEnemy enemy) {
                saves.encountered(enemy);
                if (!inPracticeMode() && discoveryHud != null) {
                    if (enemy.elite && enemy.eliteType != GrassEnemy.EliteType.NONE) {
                        if (session.runEnemies.add(enemy.eliteType.name())
                                && session.announcedDiscoveries.add("ELITE:" + enemy.eliteType.name()))
                            discoveryHud.enqueueElite(enemy.eliteType, enemy.kind);
                    } else if (session.runEnemies.add(enemy.kind.name())
                            && session.announcedDiscoveries.add("ENEMY:" + enemy.kind.name())) {
                        discoveryHud.enqueueEnemy(enemy.kind);
                    }
                }
            }
            public void fireBarrelHit(int damage) {
                if (dash.immuneToDirectHit()) {
                    if (training != null) training.dashEvaded();
                    return;
                }
                if (training != null) { damageTrainingPlayer(damage, "FIRE_BARREL"); return; }
                damagePlayer(loop.scaleEnemyDamage(damage), PlayerProfile.Cause.FIRE, "FIRE_BARREL");
            }
            public void explosiveHit() {
                if (!dash.immuneToDirectHit()) damagePlayer(2, PlayerProfile.Cause.ENEMY, "EXPLOSIVE");
            }
            public void hurt(int damage, String source) {
                if (dash.immuneToDirectHit()) {
                    if (training != null) training.dashEvaded();
                    return;
                }
                if (training != null) { damageTrainingPlayer(damage, source); return; }
                damagePlayer(loop.scaleEnemyDamage(damage), PlayerProfile.Cause.ENEMY, source);
            }
            public void hurt(int damage) {
                if (dash.immuneToDirectHit()) {
                    if (training != null) training.dashEvaded();
                    return;
                }
                if (training==null) { damageEnemy(damage); return; }
                damageTrainingPlayer(damage, "TRAINING");
            }
            public void millSurge(Point2D push) {
                if (developer.ignoreDamage || dash.immuneToDirectHit() || vitals.recentlyHit()) return;
                damageEnemy(1);
                bladePush.start(push);
            }
            public void knockback(Point2D direction,double distance) {
                if(developer.ignoreDamage || dash.immuneToDirectHit() || direction.magnitude()<.001) return;
                Point2D unit=direction.normalize();
                double moved=0;
                while(moved<distance) {
                    double step=Math.min(4,distance-moved);
                    double beforeX=playerX,beforeY=playerY;
                    if(!tryMove(unit.getX()*step,unit.getY()*step)) break;
                    double actual=Math.hypot(playerX-beforeX,playerY-beforeY);
                    if(actual<.001) break;
                    moved+=actual;
                }
                player.setZIndex(StageBuilder.depth(playerY));
            }
            public void bossZoneDamage(SlimeEncounter.ZoneElement element) {
                if(dash.immuneToDirectHit() || element==SlimeEncounter.ZoneElement.POISON && economy.poisonImmune()
                        || element==SlimeEncounter.ZoneElement.FIRE && economy.fireImmune()) return;
                damagePlayer(loop.scaleEnemyDamage(1), switch (element) {
                    case FIRE -> PlayerProfile.Cause.FIRE;
                    case POISON -> PlayerProfile.Cause.POISON;
                    case ICE -> PlayerProfile.Cause.BOSS;
                }, "SLIME_HEART");
            }
            public void reward(int coins,int energy) {
                vitals.addCoins(coins);
                weapons.restore(energy);
                updateLoadoutHud(0);
            }
            public void chargeBattleSlot(int amount) {
                weapons.slot.addBonusCharge(amount);
                updateLoadoutHud(0);
                if (battleSlotHud != null) battleSlotHud.render(weapons.slot);
            }
            public void healPlayer(int amount) {
                if (amount <= 0 || vitals.health() <= 0) return;
                vitals.setHealth(vitals.health() + amount);
                GameSound.POTION.play();
                updateCombatHud(0);
            }
            public void cleared(int roomId, Point2D p) {
                GameSound.CHEST.play();
                if (training!=null) {
                    shots.clearPellets();
                    if (training.step!=WorkshopTraining.Step.PASSAGE) training.fightCleared();
                    return;
                }
                economy.clearBattle();
                clearedRooms++;
                shots.clearPellets();
                if (session.activeBounty!=null) {
                    boolean earned=session.activeBounty.completeOnClear();
                    bountyText.setText(earned
                            ? "悬赏完成：改枪券 +"+session.activeBounty.rewardTickets()
                            : "悬赏未完成：" + session.activeBounty.description());
                    bountyNoticeTime=3;
                    if (earned) {
                        tickets+=session.activeBounty.rewardTickets();
                        GameSound.BOUNTY_COMPLETE.play();
                    }
                    session.activeBounty=null;
                }
                economy.prepareChest(stageNumber,roomId,gameMap.room(roomId).kind()==RoomKind.ELITE?
                        RunEconomy.ChestKind.ELITE:RunEconomy.ChestKind.NORMAL);
                stages.placeRewardChest(roomId, p,"清房宝箱","战斗奖励");
                saves.cleared(roomId);
            }
            public void enemyHit(VolleyBudget volley, boolean critical, boolean majorImpact) {
                hitStop.enemyHit(volley,critical,majorImpact);
            }
            public double flashStrength() {
                return settingsStore.visuals().get(VisualOptions.Channel.FLASH);
            }
            public void trialExpired() {
                noticeText.setText("试炼超时，击败剩余精英后离开");
                noticeTime = 3;
            }
            public void trialFinished(int roomId, boolean success) {
                var event = session.eventRooms.get(roomId);
                if (event == null || event.used()) return;
                int earned = event.finishTrial(success);
                economy.clearBattle();
                clearedRooms++;
                if (earned > 0) {
                    tickets += earned;
                    GameSound.CHEST.play();
                }
                var bell = interactables.stream().filter(f -> "event-trial".equals(f.id()))
                        .min(java.util.Comparator.comparingDouble(f -> Math.hypot(f.x() - playerX, f.y() - playerY)))
                        .orElse(null);
                if (bell != null && bell.sprite() != null) {
                    if (bell.sprite().getImage() != EventTrialBellArt.imageFrameOnly()) {
                        EventTrialBellArt.setSpent(bell.sprite());
                    }
                    if (bell.sprite().getParent() instanceof javafx.scene.Group group) {
                        var light = group.lookup("#fixture-light");
                        if (light != null) {
                            light.opacityProperty().unbind();
                            group.getChildren().remove(light);
                        }
                    }
                }
                saves.cleared(roomId);
                noticeText.setText(earned > 0 ? "试炼完成：改枪券 +" + earned
                        : "试炼结束：未获得改枪券");
                noticeTime=3;
                updateCombatHud(0);
            }
        };
    }

    final List<Fixture> interactables = new ArrayList<>();
    private final javafx.scene.effect.ColorAdjust frostTint=new javafx.scene.effect.ColorAdjust(.40,-.4,.3,.1);
    private final javafx.scene.effect.ColorAdjust vineBindTint=new javafx.scene.effect.ColorAdjust(.28,.45,-.12,.05);

    void attachPlayer() { attachPlayer(false); }

    void attachPlayer(boolean preserveKit) {
        bladePush.clear();
        vortexPull = Point2D.ZERO;
        resetWalkMotion();
        dash = new DashState();
        iceFreeze.clear();
        vineBinding.clear();
        dashTrail.setVisible(false);
        dashTrail.setFitWidth(PLAYER_FRAME_SIZE);
        dashTrail.setFitHeight(PLAYER_FRAME_SIZE);
        dashTrail.setSmooth(false);
        dashTrail.setOpacity(0.28);
        dashTrail.setViewOrder(2);
        playerSprite.setImage(idleSheet);
        playerSprite.setOpacity(1);
        javafx.scene.Group view = new javafx.scene.Group(dashTrail, playerSprite);
        equippedGun = new HeldWeapon();
        equippedGun.flashOpacityProperty().bind(settingsStore.visuals().flashProperty());
        equippedGun.setLighting(settingsStore.visuals());
        equip(weapons.equipped());
        if (!preserveKit) {
            reflect.release();
            reflect.aimAt(new Point2D(1,0));
            reflect.enterRoom(loop.floorId(stageNumber),currentRoomId);
            weapons.slot.enterRoom(loop.floorId(stageNumber),currentRoomId);
        }
        shieldView.getTransforms().setAll(shieldAngle);
        shieldView.setTranslateX(PLAYER_FRAME_SIZE/2-30);
        shieldView.setTranslateY(PLAYER_FRAME_SIZE*.625-40);
        shieldView.setVisible(false);
        var brush=shieldView.getGraphicsContext2D();
        brush.clearRect(0,0,60,60);
        double halfArc = Math.toRadians(economy.shieldHalfAngle());
        int reach = (int)Math.ceil(ReflectShield.RADIUS);
        Color innerRim = Color.web("#245d72");
        Color shieldFace = Color.web("#7ce5e4", .70);
        Color outerRim = Color.web("#acfff1");
        for (int y=-reach;y<reach;y++) for (int x=-reach;x<reach;x++) {
            double px = x + .5, py = y + .5;
            double radius = Math.hypot(px, py);
            if (radius < ReflectShield.INNER_RADIUS || radius > ReflectShield.RADIUS
                    || Math.abs(Math.atan2(py, px)) > halfArc) continue;
            brush.setFill(radius < ReflectShield.INNER_RADIUS + 1 ? innerRim
                    : radius > ReflectShield.RADIUS - 1 ? outerRim : shieldFace);
            brush.fillRect(30+x,30+y,1,1);
        }
        parryFeedback.clear();
        parryFeedback.glow.setCenterX(PLAYER_FRAME_SIZE / 2);
        parryFeedback.glow.setCenterY(PLAYER_FRAME_SIZE * .625 - 10);
        view.getChildren().addAll(equippedGun,equippedGun.spillLight(),shieldView,parryFeedback.glow);
        shots.layer.getChildren().add(parryFeedback.badge);
        poisonPulse=new MeadowFx("status/poisoned",36);
        poisonPulse.view.relocate(PLAYER_FRAME_SIZE*.5-18,PLAYER_FRAME_SIZE*.625-18);
        poisonPulse.view.setViewOrder(1);
        slowDial=new MeadowFx("status/slowed",16);
        slowDial.view.relocate(PLAYER_FRAME_SIZE*.5-22,PLAYER_FRAME_SIZE*.625-43);
        slowDial.view.setViewOrder(-2);
        poisonPulse.view.setVisible(false);slowDial.view.setVisible(false);
        view.getChildren().addAll(poisonPulse.view,slowDial.view);
        shieldView.setViewOrder(-2);
        player = entityBuilder().zIndex(StageBuilder.depth(playerY)).at(playerX - PLAYER_FRAME_SIZE / 2, playerY - PLAYER_FRAME_SIZE * 0.625).type(EntityType.PLAYER)
                .view(view)
                .bbox(new HitBox(new Point2D(PLAYER_FRAME_SIZE / 2 - PLAYER_FOOT_WIDTH / 2.0,
                        PLAYER_FRAME_SIZE * 0.625 + PLAYER_FOOT_TOP),
                        BoundingShape.box(PLAYER_FOOT_WIDTH, PLAYER_FOOT_HEIGHT)))
                .with(new CollidableComponent(true)).buildAndAttach();
        stages.sceneEntities.add(player);
        updatePose(false);
    }

    private boolean overlapsSolid(double centerX, double centerY) {
        SolidBounds feet = playerFootprint(centerX, centerY);
        SolidBounds door = closedDoor();
        return door != null && feet.overlaps(door) || solidBounds.stream().anyMatch(feet::overlaps);
    }

    static SolidBounds playerFootprint(double x, double y) {
        // The sprite's foot anchor is near the top of its contact patch.
        return new SolidBounds(x - PLAYER_FOOT_WIDTH / 2.0, y + PLAYER_FOOT_TOP,
                PLAYER_FOOT_WIDTH, PLAYER_FOOT_HEIGHT);
    }

    void showHud() {
        combatVitals = new CombatVitalsHud(pixelFontFamily, settingsStore.visuals());
        combatLoadout = new CombatLoadoutHud(pixelFontFamily, art, router);
        combatNavigation = new CombatNavigationHud(pixelFontFamily);
        combatModHint = new CombatModHint(pixelFontFamily, weapons);
        miniMap = combatNavigation.map();
        hudClock = 0;
        lastCoins = lastTickets = -1;
        noticeText = GuidePrompts.notice(pixelFontFamily);
        noticeTime = 0;
        VBox notices = new VBox(4, noticeText);
        notices.setFillWidth(false);
        notices.setMaxWidth(CombatHudLayout.NOTICES_MAX_WIDTH);
        bountyText = hudCapsule(14, "#FFE7A3", "#58E6FF");
        notices.getChildren().add(bountyText);
        if (!studyFerries.isEmpty()) {
            stages.ferryHint = hudCapsule(15, "#F3DE9E", "#58E6FF");
            stages.ferryPrompt = interactionPrompt(14);
            stages.ferryPrompt.managedProperty().bind(stages.ferryPrompt.visibleProperty());
            notices.getChildren().addAll(stages.ferryHint, stages.ferryPrompt);
        }
        mapExpanded = false;
        battleSlotHud = new BattleSlotHud(pixelFontFamily, getAppWidth(), getAppHeight());
        combatHud = new CombatHudLayout(getAppWidth(), getAppHeight(), combatVitals, combatLoadout,
                miniMap, combatNavigation.wallet(), combatModHint, notices, battleSlotHud);
        switchPrompt = new SwitchPrompt(pixelFontFamily);
        combatLoadout.getChildren().add(switchPrompt);
        uiLayer.getChildren().add(combatHud);
        if (!inPracticeMode() && gameMap != null) {
            discoveryHud = new DiscoveryAlertHud(pixelFontFamily, getAppWidth(), getAppHeight(),
                    overlays::showDiscoveryDetail);
            uiLayer.getChildren().add(discoveryHud);
        } else {
            discoveryHud = null;
        }
        if (boss != null) boss.aimEnergyTrailAt(combatLoadout.energyAnchor());
        updateCombatHud(0);
    }

    void announceRoomProps(MeadowStudyLayout layout) {
        if (layout == null || inPracticeMode()) return;
        for (var prop : RiverProp.inRoom(layout)) {
            saves.recordProp(prop);
            if (session.runProps.add(prop) && discoveryHud != null && DiscoveryAlertHud.SPECIAL_PROPS.contains(prop)
                    && session.announcedDiscoveries.add("PROP:" + prop.name())) {
                discoveryHud.enqueueProp(prop);
            }
        }
    }

    private Label hudCapsule(double size, String color, String accent) {
        Label text = overlays.label("", size, color, true);
        text.setStyle("-fx-background-color: rgba(8,17,27,.88); -fx-background-insets: 0; -fx-background-radius: 0; "
                + "-fx-border-color: transparent transparent transparent " + accent + "; "
                + "-fx-border-width: 0 0 0 2; -fx-border-radius: 0; -fx-padding: 4 10; "
                + "-fx-effect: dropshadow(one-pass-box, #050A14, 0, 1, 2, 2);");
        text.setWrapText(true);
        text.setMinWidth(0);
        text.setMaxWidth(CombatHudLayout.NOTICES_MAX_WIDTH);
        text.setVisible(false);
        text.managedProperty().bind(text.visibleProperty());
        return text;
    }

    private static boolean hasText(Label label) {
        return label != null && label.getText() != null && !label.getText().isBlank();
    }

    private void hudSurface(Region node) {
        node.setPadding(new Insets(8, 12, 8, 12));
        GameUi.panel(node);
    }

    void updateCombatHud(double dt) {
        if (combatHud == null) return;
        hudClock += dt;
        bountyNoticeTime=Math.max(0,bountyNoticeTime-dt);
        if (bountyText!=null) {
            if (session.activeBounty!=null) {
                String status = session.activeBounty.status();
                if (!status.equals(renderedBountyStatus)) {
                    bountyText.setText(status);
                    renderedBountyStatus = status;
                }
                bountyText.setVisible(hasText(bountyText));
            } else {
                renderedBountyStatus = null;
                bountyText.setVisible(bountyNoticeTime > 0 && hasText(bountyText));
            }
        }
        combatVitals.render(dt, vitals, Math.max(dash.freezeRemaining(), iceFreeze.remaining()), economy);
        combatModHint.update(dt, weapons);
        updateLoadoutHud(dt);
        double flash = settingsStore.visuals().get(VisualOptions.Channel.FLASH);
        if (lastCoins != vitals.coins() || lastTickets != tickets) {
            var wallet = combatNavigation.wallet();
            if (lastCoins >= 0 && vitals.coins() > lastCoins) {
                combatNavigation.pulseCoins();
                if (shots != null && wallet.getScene() != null) {
                    var center = uiLayer.sceneToLocal(wallet.localToScene(combatNavigation.coinAnchor()));
                    shots.effects.collectCoins(center.getX(), center.getY(), settingsStore.visuals().get(VisualOptions.Channel.PARTICLES));
                }
            }
            if (lastTickets >= 0 && tickets > lastTickets) {
                combatNavigation.pulseTickets();
            }
            combatNavigation.drawWallet(vitals.coins(), tickets, flash);
            lastCoins = vitals.coins();
            lastTickets = tickets;
        } else {
            combatNavigation.tickWallet(dt, flash);
        }
        drawRoomMap();
    }

    void drawRoomMap() {
        if (combatNavigation == null) return;
        var visuals = settingsStore.visuals();
        combatNavigation.drawMap(!inPracticeMode() ? session.floorCaption() : "", gameMap, exploration, currentRoomId,
                developer.showFullMap, mapExpanded, inBattle(), hudClock, visuals.get(VisualOptions.Channel.LIGHT),router.keyLabel(InputRouter.Action.MAP));
    }

    static String toHex(Color color) {
        return String.format("#%02X%02X%02X",
                (int) Math.round(color.getRed() * 255),
                (int) Math.round(color.getGreen() * 255),
                (int) Math.round(color.getBlue() * 255));
    }

    Label interactionPrompt(int size) {
        Label prompt = overlays.label(router.interactHint(), size, "#FFE080", true);
        prompt.setStyle("-fx-background-color: rgba(8,17,27,.92); -fx-background-insets: 0; -fx-background-radius: 0; "
                + "-fx-border-color: #D6A03E; -fx-border-width: 2; -fx-border-radius: 0; -fx-padding: 2 8; "
                + "-fx-effect: dropshadow(one-pass-box, #050A14, 0, 1, 2, 2);");
        prompt.setMouseTransparent(true);
        prompt.setOpacity(0);
        prompt.setVisible(false);
        return prompt;
    }

    private record InteractionTarget(Fixture fixture, MeadowFerry.Status ferryStatus) {
        static final InteractionTarget NONE = new InteractionTarget(null, MeadowFerry.Status.NONE);
    }

    private InteractionTarget interactionTarget() {
        if (mode != RunMode.PLAYING || player == null || floorTransfer != null
                || bossIntroduction != null || vineBinding.active()) return InteractionTarget.NONE;
        MeadowFerry ferry = studyFerries.get(currentRoomId);
        var status = ferry == null ? MeadowFerry.Status.NONE : ferry.statusAt(playerX, playerY);
        if (status == MeadowFerry.Status.DEPART || status == MeadowFerry.Status.SAILING)
            return new InteractionTarget(null, status);
        Fixture closest = null;
        double best = Double.POSITIVE_INFINITY;
        if (!inBattle()) {
            for (Fixture fixture : interactables) {
                if (training!=null && training.step!=WorkshopTraining.Step.CHEST && fixture.id().equals("trainingChest")) continue;
                double distance = Math.hypot(fixture.x() - playerX, fixture.y() - playerY);
                double reach = switch (fixture.id()) {
                    case "sandbox-pad" -> 46;
                    case "sandbox-console" -> 64;
                    case "trainingChest", "trainingExit" -> 43;
                    case "harvest-mark", "river-paper", "cellar" -> 51;
                    case "miller", "slot-spirit" -> 66;
                    case "master" -> 58;
                    case "home-codex-desk" -> StageBuilder.DESK_REACH;
                    case "home-weapon-rack" -> 56;
                    case "home-keepsake" -> HomeKeepsakes.REACH;
                    default -> 84;
                };
                if (distance < best && distance < reach) {
                    best = distance;
                    closest = fixture;
                }
            }
        }
        if (status.actionable()) {
            if (best >= 48) return new InteractionTarget(null, status);
            status = MeadowFerry.Status.NONE;
        }
        return new InteractionTarget(closest, status);
    }

    void updateInteractionHints(double dt) {
        InteractionTarget target = interactionTarget();
        for (Fixture fixture : interactables) {
            fadePrompt(fixture.prompt(), fixture == target.fixture(), dt);
            if (fixture.prompt().isVisible()) ChestInteractCue.update(fixture.prompt(), poseClock);
        }
        if (stages.ferryHint == null) return;
        var status = target.ferryStatus();
        fadePrompt(stages.ferryPrompt, status.actionable(), dt);
        if (status != MeadowFerry.Status.NONE) stages.ferryHint.setText(status.caption);
        stages.ferryHint.setVisible((status != MeadowFerry.Status.NONE || stages.ferryPrompt.isVisible()) && hasText(stages.ferryHint));
        stages.ferryHint.setOpacity(status == MeadowFerry.Status.NONE ? stages.ferryPrompt.getOpacity() : 1);
    }

    private static void fadePrompt(Label prompt, boolean active, double dt) {
        double opacity = Math.clamp(prompt.getOpacity() + (active ? dt / .12 : -dt / .24), 0, 1);
        prompt.setOpacity(opacity);
        prompt.setVisible(opacity > 0);
    }

    void tryInteract() {
        if (weapons.slot.spinning()) return;
        if (mode == RunMode.INTERACTION) {
            if (modalOverlay == null || modalOverlay.getChildren().isEmpty()
                    || !uiLayer.getChildren().contains(modalOverlay)) {
                overlays.closeInteraction();
                return;
            }
            var content = modalOverlay.getChildren().getFirst();
            if (content instanceof RiverDialogue dialogue) dialogue.advance();
            else if (content instanceof StoryScene scene) scene.advance();
            return;
        }
        if (training!=null && training.readyForFight() && mode==RunMode.PLAYING
                && floorTransfer==null) {
            overlays.showTrainingFightBriefing();
            return;
        }
        var target = interactionTarget();
        if (target.ferryStatus().actionable()) {
            if (studyFerries.get(currentRoomId).interact(playerX, playerY)) GameSound.FERRY_LEVER.play();
            return;
        }
        Fixture closest = target.fixture();
        if (sandbox != null && mode == RunMode.PLAYING && floorTransfer == null) {
            if (closest != null && closest.id().equals("sandbox-pad")) sandbox.usePad();
            else overlays.sandboxMenu();
            return;
        }
        if (closest == null) return;
        switch (closest.id()) {
            case "宝箱", "首领宝箱" -> {
                GameSound.INTERACT.play();
                art.showOpenedChest(closest.sprite());
                boolean first = session.openedChests.add(closest.sprite());
                if(first) {
                    GameSound.CHEST.play();chestsTaken++;
                    // Frame centre is 40 source pixels above the emitter. Place the coins at the lid seam.
                    chestEffects.play("pickups/chest-open",closest.x(),closest.y()-28,72,3.7);
                }
                var kind=gameMap.room(currentRoomId).kind();
                var chest=economy.chest(stageNumber,currentRoomId,kind==RoomKind.ELITE?RunEconomy.ChestKind.ELITE:
                        kind==RoomKind.EXIT?RunEconomy.ChestKind.BOSS:RunEconomy.ChestKind.NORMAL);
                overlays.panel(EconomyPanel.chest(economy,chest,this::refreshStats,overlays::closeInteraction,pixelFontFamily,router));
                if (first) overlays.delayChestPanel();
                refreshStats();
            }
            case "home-weapon-rack" -> overlays.showWeaponRack();
            case "home-codex-desk" -> overlays.showHomeRecords();
            case "home-keepsake" -> HomeKeepsakes.ALL.stream()
                    .filter(d -> d.key().name().equals(closest.description())).findFirst().ifPresent(overlays::showMemory);
            case "homeExit" -> overlays.transferTo("安全工坊", this::showWorkshop);
            case "workshopExit" -> {
                if (loop.isOpening(stageNumber)) { overlays.trainingMenu(); break; }
                overlays.requestWorkshopDeparture();
            }
            case "trainingChest" -> {
                if (training.step==WorkshopTraining.Step.CHEST) {
                    art.showOpenedChest(closest.sprite());
                    GameSound.CHEST.play();
                    chestEffects.play("pickups/chest-open",closest.x(),closest.y()-28,72,3.7);
                    economy.putInBelt(RunEconomy.Potion.ENERGY_SMALL);
                    training.step=WorkshopTraining.Step.SUPPLY;
                    refreshTrainingGuide();
                    fadePrompt(closest.prompt(),false,.24);
                    updateCombatHud(0);
                }
            }
            case "trainingExit" -> session.leaveTraining(true);
            case "改枪老虎机","主题机" -> {
                GameSound.INTERACT.play();
                boolean practice=training!=null && training.area==WorkshopTraining.Area.MACHINE;
                if (practice) training.machineOpened();
                if (practice && training.step==WorkshopTraining.Step.MACHINE && machine.prizes().isEmpty()
                        && !AttachmentLesson.assembled(weapons, machine.lessonRecipe())) tickets=1;
                var slot=workshop || practice ? machine : session.themeMachines.get(currentRoomId);
                overlays.panel(WorkshopPanel.create(slot,weapons,()->tickets,()->tickets--,()->{
                    refreshStats();
                    var group=(Group)closest.entity().getViewComponent().getChildren().getFirst();
                    WorkshopPanel.circuit(group,closest.sprite().getFitWidth(),closest.sprite().getFitHeight(),weapons);
                    if (practice && training.startAttachmentPractice(weapons, machine)) {
                        stages.addAttachmentTarget();
                        refreshTrainingGuide();
                    }
                },overlays::closeInteraction,pixelFontFamily,settingsStore.visuals()));
            }
            case "能力选择" -> {
                if (economy.passivePending(stageNumber)) overlays.showPassives();
                else overlays.showInteraction("能力老虎机","转轮停了。这回的能力你已经选过了。","#FFE6A8","收好");
            }
            case "event-altar", "event-trial", "event-forge" -> overlays.openEventRoom(EventRoom.Type.fromFixtureId(closest.id()));
            case "拟态箱" -> startMimic(closest);
            case "home-note" -> overlays.showInteraction(closest.title(),closest.description(),"#FFE6A8","收好");
            case "试射靶" -> overlays.practiceRange();
            case "miller" -> overlays.startDialogue();
            case "slot-spirit" -> overlays.startSpiritDialogue(story.slotSpiritDialogue());
            case "master" -> overlays.showWorkshopStory();
            case "harvest-mark" -> overlays.readPaper(MillStory.Paper.PACKING);
            case "rotor-note" -> overlays.readPaper(MillStory.Paper.ORDER);
            case "river-paper" -> overlays.readPaper(closest.paper());
            case "商店" -> {
                GameSound.INTERACT.play();
                overlays.panel(EconomyPanel.shop(economy,economy.shop(stageNumber,currentRoomId),this::refreshStats,overlays::closeInteraction,pixelFontFamily));
            }
            case "cellar" -> {
                if (!loop.canRepeat(stageNumber, bossDefeated)) return;
                overlays.showStoryScene(StoryScene.crossing(pixelFontFamily,stageNumber,story.crossing(stageNumber),
                        "磨坊地窖", () -> {
                            if (mode != RunMode.INTERACTION) return;
                            overlays.closeInteraction();
                            session.advanceStage();
                        }, overlays::closeInteraction, () -> overlays.transferTo("运粮河 " + CampaignLoop.SECOND.label(1), session::startSecondLoop)));
            }
            case "传送门" -> overlays.showExitPortal();
            default -> overlays.showInteraction(closest.title(), closest.description());
        }
    }

    private void startMimic(Fixture fixture) {
        startMimic(fixture,new MimicRevealState(),0);
    }

    private void startMimic(Fixture fixture,MimicRevealState reveal,double openingDamage) {
        saves.recordEnemy("MIMIC");
        session.runEnemies.add("MIMIC");
        saves.profile.keepsakes.add(PlayerProfile.Keepsake.SLEEPING_CHEST);
        saves.beforeCombat();
        (reveal.stunned() ? GameSound.MIMIC_STUN : GameSound.MIMIC_REVEAL).play();
        shots.untrack(fixture.entity());
        if(fixture==trackedDormantMimic) {
            fixture.sprite().setTranslateX(0);
            trackedDormantMimic=null;
            dormantMimicReveal=null;
        }
        interactables.remove(fixture);combatWorld.remove(fixture.entity());
        combatWorld.remove(fixture.captionEntity());
        // Detach the chest's static plinth before the first hop.
        var box=ArenaGrid.chestFootprint(fixture.x(),fixture.y());
        solidBounds.remove(box);
        stages.sceneEntities.stream().filter(e->e.getType()==EntityType.SOLID && e.getX()==box.x() && e.getY()==box.y())
                .findFirst().ifPresent(combatWorld::remove);
        var room=gameMap.room(currentRoomId);
        battleDoors.close(room);
        economy.beginBattle();
        saves.checkpoint();
        var open=art.fixture("宝箱");art.showOpenedChest(open);
        mimic=new MimicFight(new Point2D(fixture.x(),fixture.y()),stageNumber,open,new ArenaGrid(room,solidBounds),
                shots,combatWorld,fixture.entity(),reveal,openingDamage,()->{
            var defeated=mimic;
            var at=defeated.feet();
            int coins=defeated.rewardCoins();
            mimic=null;economy.enemyDefeated();shots.enemyDefeated(at,false);
            if (training==null) weapons.slot.kill(vitals.health(),vitals.shield(),false);
            if (saves.defeatedMimicRoomIds.add(room.id())) saves.profile.totalMimicsDefeated++;
            combatWorld.reward(coins,0);combatWorld.cleared(room.id(), at);
            battleDoors.open();
        });
    }

    private void updateDormantMimic(double dt) {
        Fixture chest=dormantMimicInRoom();
        if(chest!=trackedDormantMimic) {
            if(trackedDormantMimic!=null) {
                shots.untrack(trackedDormantMimic.entity());
                trackedDormantMimic.sprite().setTranslateX(0);
            }
            trackedDormantMimic=chest;
            dormantMimicReveal=chest==null?null:new MimicRevealState();
            if(chest!=null) {
                Fixture target=chest;
                MimicRevealState reveal=dormantMimicReveal;
                SolidBounds hitbox=new SolidBounds(chest.x()-14,chest.y()-34,28,20);
                shots.trackPracticeHit(chest.entity(),()->hitbox,
                        (amount,direction,critical)->revealMimicFromShot(target,reveal,amount));
            }
        }
        if(trackedDormantMimic!=null) {
            dormantMimicReveal.advance(dt);
            trackedDormantMimic.sprite().setTranslateX(dormantMimicReveal.trembleOffset());
        }
    }

    private double revealMimicFromShot(Fixture fixture,MimicRevealState reveal,double amount) {
        if(fixture!=trackedDormantMimic || mimic!=null) return 0;
        double damage=Math.min(Math.max(0,amount),MimicFight.healthForStage(stageNumber));
        reveal.revealByShot();
        startMimic(fixture,reveal,damage);
        return damage;
    }

    private boolean bossMusicActive() {
        return bossIntroduction!=null || boss!=null && !bossDefeated && (boss.active() || boss.finished());
    }
    boolean inBattle() {
        return mimic!=null || battle!=null && battle.locked() || bossMusicActive();
    }

    void startBoss(RoomNode room) {
        if(boss!=null) return;
        Point2D center=new Point2D(room.centerX()*16,room.centerY()*16);
        Runnable victory = () -> {
            if(vitals.health()==0 || bossDefeated) return;
            economy.bossDefeated();
            weapons.slot.kill(vitals.health(),vitals.shield(),false);
            shots.enemyDefeated(center,false);
            shots.clearPellets();
            bossDefeated=true;economy.clearBattle();clearedRooms++;
            stages.purifyStageWater();
            uiLayer.getChildren().remove(bossHud);
            stages.placeRewardChest(room.id(), center.add(48,32),"首领宝箱","草坪战利品");
            battleDoors.open();
            stages.placeBossExit(center);
            if (stageNumber == 3) activeFloor = loop.label(stageNumber) + "  " + session.roomName(room.kind());
            saves.profile.bossCleared(loop, stageNumber);
            saves.cleared(room.id());
            if (loop == CampaignLoop.FIRST) {
                noticeText.setText(switch (stageNumber) {
                    case 3 -> "试炼通过！九格铜印亮了。走进传送门，回工坊改枪。";
                    case 4 -> "磨偶停了，渠水渐渐转清，一块红布从轴心掉了出来。";
                    default -> "水退了。灯下压着阿禾的信。";
                });
                noticeTime = 4;
            }
            music.fadeOutBossAfterVictory();
        };
        boss = switch (stageNumber) {
            case 3 -> new DealerBattle(center,shots,combatWorld,victory,loop);
            case 4 -> new MillBattle(center,shots,combatWorld,victory,loop);
            default -> new SlimeBattle(center,shots,combatWorld,victory,loop);
        };
        bossHud=boss.hud(pixelFontFamily);
        bossHud.relocate((getAppWidth() - SlimeBattle.HUD_WIDTH) / 2.0, 10);
        uiLayer.getChildren().add(bossHud);
    }

    void beginBossIntroduction(RoomNode room) {
        if(boss==null || boss.active() || bossIntroduction!=null || bossDefeated) return;
        String bossKey = bossKey(stageNumber);
        saves.recordEnemy(bossKey);
        boolean newBoss = session.runEnemies.add(bossKey);
        battleDoors.close(room);
        GameSound.GATE.play();
        economy.beginBattle();
        triggerHeld=false;
        reflect.release();
        updateShieldView();
        bossIntroduction=new SlimeIntroduction(pixelFontFamily,stageNumber,router.keyLabel(InputRouter.Action.DASH),()->{
            uiLayer.getChildren().remove(bossIntroduction.view());
            bossIntroduction=null;
            if(vitals.health()>0 && !bossDefeated && boss!=null) {
                boss.activate();
                if (newBoss && discoveryHud != null && session.announcedDiscoveries.add("BOSS:" + stageNumber))
                    discoveryHud.enqueueBoss(stageNumber);
            }
            updateMusic();
        }, settingsStore.visuals());
        bossIntroduction.view().setPrefSize(getAppWidth(),getAppHeight());
        uiLayer.getChildren().add(bossIntroduction.view());
        bossIntroduction.play();
        // The dialogue uses INTERACTION to pause the introduction. Both E and Esc resume it.
        if (stageNumber == 3 && loop == CampaignLoop.FIRST && !dailyRun) {
            boolean rangBell = session.eventRooms.values().stream()
                    .anyMatch(roomEvent -> roomEvent.type == EventRoom.Type.TRIAL && roomEvent.used());
            overlays.startSpiritDialogue(MillStory.trialChallenge(rangBell));
        }
        updateMusic();
    }

    static String altarNotice(WeaponMod mod, WeaponState.Profile target) {
        String destination = target == null ? "已放入背包" : "已自动装配至 " + target.displayName;
        String headline = "旧炉祭坛：" + mod.name + " " + destination + "（最大生命 -1）";
        return target == null ? headline + "\n非战斗时可在暂停页「已安装配件」替换" : headline;
    }

    void refreshLoadout() {
        vitals.clampShield();
        refreshStats();
        for (var fixture : interactables) {
            if (fixture.id().equals("主题机") || workshop && fixture.id().equals("改枪老虎机")) {
                var group = (Group) fixture.entity().getViewComponent().getChildren().getFirst();
                WorkshopPanel.circuit(group, fixture.sprite().getFitWidth(), fixture.sprite().getFitHeight(), weapons);
            }
        }
    }

    Fixture dormantMimicInRoom() {
        if (gameMap == null) return null;
        var room = gameMap.room(currentRoomId);
        if (room.kind() != RoomKind.CHEST) return null;
        return interactables.stream().filter(f -> f.id().equals("拟态箱")
                && Math.abs(f.x() - room.centerX()*TILE) <= room.template().widthTiles()*TILE/2
                && Math.abs(f.y() - room.centerY()*TILE) <= room.template().heightTiles()*TILE/2)
                .findFirst().orElse(null);
    }

    void completeCurrentRoom() {
        if (gameMap == null || vitals.health() <= 0) return;
        var feet = new Point2D(playerX, playerY);
        if (battle.locked()) {
            battle.completeRoom(feet);
        } else if (bossMusicActive()) {
            if (bossIntroduction != null) bossIntroduction.finish();
            boss.completeRoom(feet);
        } else {
            if (mimic == null) {
                var chest = dormantMimicInRoom();
                if (chest == null) return;
                startMimic(chest);
            }
            mimic.completeRoom();
        }
        shots.clearPellets();
        refreshStats();
    }

    @Override
    protected void onExit() { saves.suspend(); music.close(); }

    void exitGame() { getGameController().exit(); }

    public static void main(String[] args) { launch(args); }

    record Fixture(String id, double x, double y, String title, String description,
                           ImageView sprite, Entity entity, Entity captionEntity, Label prompt, MillStory.Paper paper) { }
}
