package com.chambyrinth;

import cover.TitleCover;
import com.chambyrinth.PauseButton.Decoration;
import com.chambyrinth.PauseButton.Tier;
import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.ExplorationState;
import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.MeadowLayout;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import com.almasb.fxgl.app.GameApplication;
import com.almasb.fxgl.app.GameSettings;
import com.almasb.fxgl.entity.Entity;
import com.almasb.fxgl.entity.components.CollidableComponent;
import com.almasb.fxgl.input.UserAction;
import com.almasb.fxgl.physics.BoundingShape;
import com.almasb.fxgl.physics.HitBox;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.application.Platform;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.Background;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import javafx.stage.Screen;
import javafx.stage.StageStyle;
import javafx.stage.FileChooser;

import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.random.RandomGenerator;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;

import static com.almasb.fxgl.dsl.FXGL.*;

public final class ChambyrinthApp extends GameApplication {
    private static final int TILE = 16;
    private static final double WORLD_ZOOM = 2.0;
    private static final double PLAYER_FRAME_SIZE = 64;
    private static final double WEAPON_SCALE = 1.2;
    private static final int PLAYER_FOOT_WIDTH = 14, PLAYER_FOOT_HEIGHT = 8;
    private static final int PLAYER_FOOT_TOP = -2;
    static final double PLAYER_SPEED = 11 * TILE;
    private static final double RUN_FRAME_DISTANCE = 12;
    private static final double WINDOW_WIDTH = 1280;
    private static final double WINDOW_HEIGHT = 720;
    private long runSeed;
    private CampaignLoop loop = CampaignLoop.FIRST;
    private boolean dailyRun;
    private LocalDate dailyDate;
    private double runElapsed;
    private int parryCount;
    private int perfectParryCount;
    private int trapKills;
    private String lastReportText = "";
    private RunEconomy economy;
    private SlotMachine machine;
    private MimicFight mimic;
    private Label noticeText;
    private SwitchPrompt switchPrompt;
    private Label tutorialCue;
    private TrainingGuideOverlay trainingGuide;
    private double noticeTime;
    private final Map<Integer,SlotMachine> themeMachines=new java.util.HashMap<>();
    private Fixture trackedDormantMimic;
    private MimicRevealState dormantMimicReveal;
    private final Map<Integer,RoomBounty> roomBounties=new java.util.HashMap<>();
    private RoomBounty activeBounty;
    private Label bountyText;
    private double bountyNoticeTime;
    private String renderedBountyStatus;
    private int lastTrialTenths = -1, lastTrialKills = -1, lastTrialTotal = -1;
    private final Map<Integer,EventRoom> eventRooms=new java.util.HashMap<>();
    private final SettingsStore settingsStore = new SettingsStore();
    private TiltShiftDepthOfField depthOfField;
    private final Pane fpsLayer = new Pane();
    private final Pane transferLayer = new Pane();
    private FloorTransfer.Art transferArt;
    private FloorTransfer floorTransfer;
    private RunMode arrivalMode;
    private final GameMusic music = new GameMusic();
    private final DeveloperOptions developer = new DeveloperOptions();
    private final List<Entity> sceneEntities = new ArrayList<>();
    private RoomResident resident;
    private IndoorDoor indoorDoor;
    private final List<SolidBounds> solidBounds = new ArrayList<>();
    private final Pane uiLayer = new Pane();
    private Canvas miniMap;
    private final ImageView playerSprite = new ImageView();
    private PixelArt art;
    private Image idleSheet;
    private Image runSheet,hurtSheet,deathSheet;
    private double injuryTime,deathTime,poseClock;
    private Entity player;
    private HeldWeapon equippedGun;
    private final CameraRecoil shootingCamera = new CameraRecoil();
    private DashState dash = new DashState();
    private final IceFreezeState iceFreeze = new IceFreezeState();
    private final PlayerBindingState vineBinding = new PlayerBindingState();
    private final ImageView dashTrail = new ImageView();
    private WeaponState weapons = new WeaponState();
    private CodexPanel codexEditor;
    private ShotField shots;
    private PixelFxLayer chestEffects;
    private double chestPanelDelay;
    private static final boolean ROOM_STUDY = Boolean.getBoolean("demo.roomStudy");
    private final List<MeadowStudyRoom> studyRooms = new ArrayList<>();
    private final Map<Integer,MeadowFerry> studyFerries = new java.util.HashMap<>();
    private static final String INTERACT_HINT = "按E交互";
    private Label ferryHint, ferryPrompt;
    private MeadowStudyLayout studyCheckpoint = MeadowStudyLayout.THRESHING_YARD;
    private boolean triggerHeld;
    private boolean scoped;
    private boolean secondaryScope;
    private Cursor lastDepthCursor;
    private boolean workshop;
    private WorkshopTraining training;
    private TrainingRoomSweep trainingRoomSweep;
    static final String BEGIN_TRAINING="进入新手教程";
    static final String SKIP_TRAINING="跳过教程，进入 1-1";
    private Label trainingHint, trainingFeedback, trainingMarker, trainingMeterText;
    private TrainingHud trainingHud;
    private VBox trainingMeterPanel;
    private record WorkshopKit(WeaponState weapons, PlayerVitals vitals, RunEconomy economy,
                               ReflectShield shield, SlotMachine machine, int tickets) {}
    private WorkshopKit savedKit;
    private boolean potionHintShown;

    private final java.util.Set<ImageView> openedChests = new java.util.HashSet<>();
    private PlayerVitals vitals = new PlayerVitals(weapons);
    private GrassBattle battle;
    private final TreeOcclusion treeOcclusion = new TreeOcclusion();
    private MeadowLighting meadowLighting;
    private MeadowAtmosphere meadowAtmosphere;
    private PracticeDamageMeter practiceMeter;
    private Label practiceReadout;
    private Entity practiceTarget;
    private GrassBattle.World combatWorld;
    private BattleDoors battleDoors;
    private BossBattle boss;
    private MillStory story = new MillStory();
    private MillStory.Page page;
    private Image river;
    private SlimeIntroduction bossIntroduction;
    private MeadowFx entranceButterfly, poisonPulse, slowDial;
    private Node bossHud;
    private boolean bossDefeated;
    private ReflectShield reflect = new ReflectShield(weapons, this::shieldBroken, this::shieldReady);
    private final Canvas shieldView = new Canvas(60,60);
    private final javafx.scene.transform.Rotate shieldAngle = new javafx.scene.transform.Rotate(0,30,30);
    private final ParryFeedback parryFeedback = new ParryFeedback();
    private final HitStop hitStop = new HitStop();
    private CombatHudLayout combatHud;
    private CombatVitalsHud combatVitals;
    private CombatLoadoutHud combatLoadout;
    private CombatNavigationHud combatNavigation;
    private BattleSlotHud battleSlotHud;
    private CombatModHint combatModHint;
    private double hudClock;
    private int lastCoins, lastTickets;
    private int tickets, stageNumber=1, clearedRooms, chestsTaken;
    private GameMap gameMap;
    private ExplorationState exploration;
    private RunMode mode = RunMode.TITLE;
    private String activeFloor = "标题";
    private int currentRoomId;
    private double playerX;
    private double playerY;
    private Point2D playerVelocity=Point2D.ZERO;
    private final BladePush bladePush = new BladePush();
    private final WalkMotion walkMotion = new WalkMotion();
    private int frame;
    private double strideDistance;
    private boolean moveNorth;
    private boolean moveSouth;
    private boolean moveWest;
    private boolean moveEast;
    private boolean mapExpanded;
    private boolean settingsFromPause;
    private boolean fullscreen;
    private Label fpsLabel;
    private double smoothedFrameTime;
    private int displayedFps = -1;
    private int displayedFrameMillis = -1;
    private final BorderlessWindow borderlessWindow = new BorderlessWindow();
    private double windowedX = Double.NaN, windowedY = Double.NaN;
    private double windowedWidth = WINDOW_WIDTH, windowedHeight = WINDOW_HEIGHT;
    private int facingRow;
    private static String pixelFontFamily = "System";
    private StackPane menuOverlay;
    private StackPane modalOverlay;
    private Label interactionTitle;
    private Label interactionBody;
    private PauseButton interactionClose;
    private CheckBox fullscreenToggle;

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
        setVolume(settingsStore.volume());
        GameSound.configure(settingsStore);
        try(var stream=getClass().getResourceAsStream("/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf")) {
            Font loaded=Font.loadFont(stream,12);
            if(loaded!=null) pixelFontFamily=loaded.getName();
        } catch(java.io.IOException ex) { throw new IllegalStateException("Failed to load Fusion Pixel",ex); }
        art = new PixelArt();
        transferArt = new FloorTransfer.Art(getAppWidth(), getAppHeight(), pixelFontFamily);
        GameUi.theme(uiLayer);
        depthOfField = new TiltShiftDepthOfField(getGameScene(), settingsStore.visuals());
        fpsLabel = label("FPS --", 12, "#DAFDFF", true);
        fpsLabel.setTranslateX(16);
        fpsLabel.setTranslateY(CombatHudLayout.FPS_TOP);
        GameUi.panel(fpsLabel);
        fpsLabel.setPadding(new Insets(4, 12, 4, 12));
        fpsLabel.setMouseTransparent(true);
        fpsLabel.setVisible(false);
        fpsLayer.getChildren().add(fpsLabel);

        loadCharacterFrames();
        showTitle();
    }

    @Override
    protected void initInput() {
        bindMovement("Move north", KeyCode.W, () -> moveNorth = true, () -> moveNorth = false);
        bindMovement("Move south", KeyCode.S, () -> moveSouth = true, () -> moveSouth = false);
        bindMovement("Move west", KeyCode.A, () -> moveWest = true, () -> moveWest = false,
                () -> iceFreeze.pressHorizontal(-1));
        bindMovement("Move east", KeyCode.D, () -> moveEast = true, () -> moveEast = false,
                () -> iceFreeze.pressHorizontal(1));
        getInput().addAction(new UserAction("冲刺") {
            @Override protected void onActionBegin() { startDash(); }
        }, KeyCode.SPACE);
        getInput().addAction(new UserAction("开火") {
            @Override protected void onActionBegin() {
                if (combatInputEnabled() && player != null
                        && (training==null || training.step!=WorkshopTraining.Step.RANGED)) {
                    triggerHeld = true;
                    fireWeapon();
                }
            }
            @Override protected void onActionEnd() { triggerHeld = false; }
        }, javafx.scene.input.MouseButton.PRIMARY);
        getInput().addAction(new UserAction("右键防御/开镜") {
            @Override protected void onActionBegin() {
                if (!combatInputEnabled() || player == null) return;
                secondaryScope = weapons.equipped() == WeaponState.Profile.SNIPER;
                if (secondaryScope) {
                    if (!vineBinding.active() && !scoped) {
                        scoped = true;
                        GameSound.SNIPER_SCOPE.play();
                    }
                    updateDepthOfField();
                    return;
                }
                if(!vineBinding.active()
                        && reflect.start(aimPoint().subtract(playerX,playerY-10),dash.active())) {
                    shots.cancelBurst();
                    weapons.combos.cancelAutomatic();
                    GameSound.SHIELD.play();
                    updateShieldView();
                    updateLoadoutHud(0);
                }
            }
            @Override protected void onActionEnd() {
                if (secondaryScope) {
                    scoped = false;
                    secondaryScope = false;
                    updateDepthOfField();
                    return;
                }
                reflect.release();
                updateShieldView();
                updateLoadoutHud(0);
            }
        }, javafx.scene.input.MouseButton.SECONDARY);
        bindWeapon("饮用药水",KeyCode.F,()->{
            var before=economy.carried();
            noticeText.setText(economy.drink());noticeTime=2;
            if (before!=null && economy.carried()==null) {
                GameSound.POTION.play();
            }
            if (training!=null && training.step==WorkshopTraining.Step.SUPPLY) {
                if (economy.carried()==null) {
                    training.potionDrunk();
                    showTrainingExit();
                } else training.potionStillFull();
            }
            updateCombatHud(0);
        });
        bindWeapon("手枪", KeyCode.DIGIT1, () -> equip(WeaponState.Profile.PISTOL));
        bindWeapon("霰弹枪", KeyCode.DIGIT2, () -> equip(WeaponState.Profile.SHOTGUN));
        if (!ROOM_STUDY) bindWeapon("冲锋枪", KeyCode.DIGIT3, () -> equip(WeaponState.Profile.SMG));
        if (!ROOM_STUDY) bindWeapon("狙击枪", KeyCode.DIGIT4, () -> equip(WeaponState.Profile.SNIPER));
        bindWeapon("切换武器", KeyCode.Q, () -> equip(weapons.nextUnlockedWeapon(), true));
        if (ROOM_STUDY) {
            bindPlayAction("重试当前样板", KeyCode.R, this::startNewGame);
            bindPlayAction("试玩旧哨口", KeyCode.F1, () -> restartStudy(MeadowStudyLayout.SPIKE_GATE));
            bindPlayAction("试玩环刺庭", KeyCode.DIGIT3, () -> restartStudy(MeadowStudyLayout.SPIKE_COURT));
            bindPlayAction("试玩折径廊", KeyCode.DIGIT4, () -> restartStudy(MeadowStudyLayout.SPIKE_PASSAGE));
            bindPlayAction("试玩双闸径", KeyCode.DIGIT5, () -> restartStudy(MeadowStudyLayout.TWIN_GATES));
            bindPlayAction("试玩窑墙豁口", KeyCode.DIGIT6, () -> restartStudy(MeadowStudyLayout.BLAST_GAP));
            bindPlayAction("试玩五轴场", KeyCode.DIGIT7, () -> restartStudy(MeadowStudyLayout.ROTOR_YARD));
            bindPlayAction("试玩十字垣庭", KeyCode.DIGIT8, () -> restartStudy(MeadowStudyLayout.CROSS_WALL_COURT));
            bindPlayAction("试玩箱阵货场", KeyCode.DIGIT9, () -> restartStudy(MeadowStudyLayout.CRATE_LANES));
            bindPlayAction("试玩林下菌圃", KeyCode.F2, () -> restartStudy(MeadowStudyLayout.MUSHROOM_GARDEN));
            bindPlayAction("试玩窑前堆场", KeyCode.F4, () -> restartStudy(MeadowStudyLayout.CHARCOAL_YARD));
            bindPlayAction("试玩运粮场", KeyCode.F6, () -> restartStudy(MeadowStudyLayout.DEPOT));
            bindPlayAction("试玩晒粉场", KeyCode.F7, () -> restartStudy(MeadowStudyLayout.FLOUR_YARD));
            bindPlayAction("试玩断垣庭", KeyCode.F8, () -> restartStudy(MeadowStudyLayout.RUINS));
            bindPlayAction("试玩晒谷坪", KeyCode.F9, () -> restartStudy(MeadowStudyLayout.THRESHING_YARD));
            bindPlayAction("试玩渠口草场", KeyCode.F10, () -> restartStudy(MeadowStudyLayout.CHANNEL_MEADOW));
            bindPlayAction("试玩浅渠货场", KeyCode.F12, () -> restartStudy(MeadowStudyLayout.SHUTTLE_YARD));
        } else bindPlayAction("摇绝境老虎机",KeyCode.R,this::startBattleSlot);
        bindWeapon("运粮河手记", KeyCode.J, () -> {
            showBriefing();
            if (mode == RunMode.INTERACTION) GameSound.MENU.play();
        });
        bindWeapon("开发者清房", KeyCode.Z, this::completeCurrentRoom);
        getInput().addAction(new UserAction("Interact") {
            @Override protected void onActionBegin() { tryInteract(); }
        }, KeyCode.E);
        getInput().addAction(new UserAction("Toggle map") {
            @Override protected void onActionBegin() { if (mode == RunMode.PLAYING || mode == RunMode.MAP) toggleMap(); }
        }, KeyCode.TAB);
        getInput().addAction(new UserAction("Pause") {
            @Override protected void onActionBegin() { handleEscape(); }
        }, KeyCode.ESCAPE);
        getInput().addAction(new UserAction("Toggle fullscreen") {
            @Override protected void onActionBegin() { toggleFullscreen(); }
        }, KeyCode.F11);
        getInput().addAction(new UserAction("Toggle FPS display") {
            @Override protected void onActionBegin() { setFpsVisible(!developer.showFps); }
        }, KeyCode.F3);
    }

    private void toggleFullscreen() {
        applyWindowMode(!fullscreen);
    }

    private void applyWindowMode(boolean borderlessFullscreen) {
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(() -> applyWindowMode(borderlessFullscreen));
            return;
        }
        boolean wasFullscreen = fullscreen;
        fullscreen = borderlessFullscreen;
        settingsStore.setFullscreen(borderlessFullscreen);
        if (fullscreenToggle != null && fullscreenToggle.isSelected() != borderlessFullscreen) {
            fullscreenToggle.setSelected(borderlessFullscreen);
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

    private void bindWeapon(String name, KeyCode key, Runnable action) {
        bindPlayAction(name,key,() -> {
            if (!vineBinding.active()) action.run();
        });
    }

    private boolean combatInputEnabled() {
        return mode == RunMode.PLAYING && bossIntroduction == null && !weapons.slot.spinning();
    }

    private void bindPlayAction(String name, KeyCode key, Runnable action) {
        getInput().addAction(new UserAction(name) {
            @Override protected void onActionBegin() {
                if (combatInputEnabled()) action.run();
            }
        }, key);
    }

    private void equip(WeaponState.Profile profile) {
        equip(profile, false);
    }

    private void equip(WeaponState.Profile profile, boolean quickSwitch) {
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
        if (quickSwitch) move = weapons.switchTo(profile);
        else weapons.select(profile);
        if (move != null) GameSound.SWITCH_COMBO.play();
        else if (changed) GameSound.SWITCH.play();
        vitals.clampShield();
        if (profile != WeaponState.Profile.SNIPER) scoped = false;
        updateDepthOfField();
        equippedGun.equip(art.weapon(profile), profile, WEAPON_SCALE);
        if (move != null && move.automaticRounds() > 0) fireAutomatic();
        updateLoadoutHud(0);
        if (mode == RunMode.PLAYING) updateSwitchPrompt();
        if (training!=null) {
            training.weaponEquipped(profile);
            if (trainingGuide != null) refreshTrainingGuide();
        }
    }

    private void setMode(RunMode next) {
        triggerHeld = false;
        scoped = false;
        secondaryScope = false;
        // Releasing an empty shield synchronously calls shieldBroken().
        mode = next;
        reflect.release();
        parryFeedback.clear();
        updateShieldView();
        if (next != RunMode.PLAYING) {
            clearTrainingRoomSweep();
            if (switchPrompt != null) switchPrompt.setVisible(false);
            shootingCamera.reset();
            resetWalkMotion();
        }
        syncTrainingHud();
        if (noticeText != null) noticeText.setVisible(next == RunMode.PLAYING && noticeTime > 0);
        syncTrainingGuides();
        if (next != RunMode.PLAYING) updateInteractionHints(1);
        if (bossIntroduction != null) bossIntroduction.setPaused(next != RunMode.PLAYING);
        updateDepthOfField();
        updateMusic();
    }

    private void updateDepthOfField() {
        if (depthOfField == null) return;
        if (vineBinding.active() || bossIntroduction != null) scoped = false;
        boolean scopeVisible = mode == RunMode.PLAYING && scoped;
        depthOfField.setEnabled(mode != RunMode.TITLE);
        depthOfField.setScopeCenter(scopeVisible ? screenAimPoint() : null);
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
        if (mode == RunMode.PLAYING && scoped) depthOfField.setScopeCenter(screenAimPoint());
    }

    private Point2D screenAimPoint() {
        return getInput().getMousePositionUI().multiply(getGameScene().getViewport().getZoom());
    }

    private void updateSniperCameraAim() {
        if (player == null || weapons.equipped() != WeaponState.Profile.SNIPER || mode != RunMode.PLAYING) {
            shootingCamera.setAimOffset(0, 0);
            return;
        }
        Point2D mouse = screenAimPoint();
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

    private void updateMusic() {
        boolean onTitle = mode == RunMode.TITLE || (mode == RunMode.SETTINGS && !settingsFromPause);
        GameMusic.Location location;
        if (onTitle) location = GameMusic.Location.TITLE;
        else if (player == null) location = GameMusic.Location.SILENT;
        else if (training != null || workshop) location = GameMusic.Location.WORKSHOP;
        else if (gameMap != null) location = GameMusic.Location.GRASS;
        else location = GameMusic.Location.HOME;
        // Home is built behind the closed transfer curtain. Start its intro when the curtain opens.
        if (location == GameMusic.Location.HOME && floorTransfer != null) return;
        music.update(location, bossMusicActive(), mode, settingsStore.musicGainProperty());
    }

    private void bindMovement(String name, KeyCode key, Runnable start, Runnable stop) {
        bindMovement(name,key,start,stop,()->{});
    }

    private void bindMovement(String name, KeyCode key, Runnable start, Runnable stop, Runnable tap) {
        getInput().addAction(new UserAction(name) {
            @Override protected void onActionBegin() { start.run(); if (!weapons.slot.spinning()) tap.run(); }
            @Override protected void onAction() { start.run(); }
            @Override protected void onActionEnd() { stop.run(); }
        }, key);
    }

    private double inputX() { return (moveEast ? 1 : 0) - (moveWest ? 1 : 0); }
    private double inputY() { return (moveSouth ? 1 : 0) - (moveNorth ? 1 : 0); }

    private Point2D aimPoint() {
        // FXGL stores the local mouse coordinates in zoom-adjusted world units.
        var viewport = getGameScene().getViewport();
        return getInput().getMousePositionUI().add(viewport.getX(), viewport.getY());
    }

    private void startDash() {
        if (mode != RunMode.PLAYING || player == null || weapons.slot.spinning()) return;
        if (bossIntroduction != null) {
            bossIntroduction.finish();
            return;
        }
        if (iceFreeze.active() || vineBinding.active()
                || boss!=null && boss.dashDisabled(new Point2D(playerX,playerY))) return;
        double x = inputX(), y = inputY();
        if (!(moveWest || moveEast || moveNorth || moveSouth)) {
            Point2D mouse = aimPoint();
            x = mouse.getX() - playerX;
            y = mouse.getY() - (playerY - 10);
        }
        double sniperDistance = weapons.equipped() == WeaponState.Profile.SNIPER ? .90 : 1;
        double sniperCooldown = weapons.equipped() == WeaponState.Profile.SNIPER ? 1.10 : 1;
        double arenaDash=boss==null?1:boss.dashDistanceMultiplier(new Point2D(playerX,playerY));
        if (!reflect.raised() && dash.start(x, y,economy.dashDistanceMultiplier() * sniperDistance * arenaDash,
                economy.dashCooldownMultiplier() * sniperCooldown)) {
            GameSound.DASH.play();
            if (training!=null) training.dashStarted(new Point2D(playerX,playerY));
        }
    }

    private void startBattleSlot() {
        if (!inBattle() || training!=null || !weapons.slot.start()) return;
        GameSound.BATTLE_SLOT_START.play();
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
        switch(result) {
            case ARC -> noticeText.setText("三电弧 · 8 秒免费开火，命中连锁闪电");
            case MIRROR -> noticeText.setText("三镜面 · 6 秒全向完美弹反");
            case FIRE -> noticeText.setText("三燃点 · 8 秒疾行火轨与冲刺爆破");
            case HIVE -> noticeText.setText("三蜂巢 · 8 秒每四枪召唤追踪蜂");
            case MIXED -> {
                if (battle!=null) battle.clearHostileShots();
                if (boss!=null) boss.clearHostileShots();
                vitals.setShield(vitals.shieldCapacity());
                dash.refresh();
                noticeText.setText("混搭保底 · 弹幕清空，护盾、冲刺恢复");
            }
        }
        noticeTime=3;
        updateShieldView();
        updateCombatHud(0);
        if (battleSlotHud!=null) battleSlotHud.render(weapons.slot);
    }

    @Override
    protected void onUpdate(double tpf) {
        updateFps(tpf);
        if (trainingRoomSweep != null && trainingRoomSweep.advance(tpf)) clearTrainingRoomSweep();
        double realFrameElapsed=Math.min(tpf,.05);
        if (battle!=null) battle.advanceHitFlashes(realFrameElapsed);
        if (floorTransfer != null) {
            if (floorTransfer.advance(Math.min(tpf, .05))) {
                transferLayer.getChildren().clear();
                floorTransfer = null;
                mode = arrivalMode;
                syncTrainingHud();
                updateMusic();
                syncTrainingGuides();
                if (mode == RunMode.PLAYING && page != null) showBriefing();
                else if (mode == RunMode.PLAYING && workshop && loop.isOpening(stageNumber) && !dailyRun && !story.introduced)
                    showWorkshopStory();
            }
            return;
        }
        if (mode==RunMode.DYING) {
            deathTime+=Math.min(tpf,.05);
            playerSprite.setViewport(new Rectangle2D(Math.min(6,(int)(deathTime*10))*64,facingRow*64,64,64));
            if(deathTime>=.75) result(false);
            return;
        }
        if (chestEffects!=null && (mode==RunMode.PLAYING || mode==RunMode.INTERACTION)) {
            double elapsed=realFrameElapsed;
            chestEffects.update(elapsed);
            if (chestPanelDelay>0) {
                chestPanelDelay=Math.max(0,chestPanelDelay-elapsed);
                if (chestPanelDelay==0) {
                    modalOverlay.setVisible(true);
                    GameUi.reveal(modalOverlay.getChildren().getFirst());
                    GameUi.focusFirst(modalOverlay);
                }
            }
        }
        if (mode != RunMode.PLAYING || player == null) return;
        if (weapons.slot.spinning()) {
            var result=weapons.slot.spin(realFrameElapsed);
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
        runElapsed += dt;
        if (activeBounty!=null) activeBounty.advance(dt);
        var ferry = studyFerries.get(currentRoomId);
        if (ferry!=null) {
            Point2D carry = ferry.advance(dt,playerX,playerY);
            if (!Point2D.ZERO.equals(carry)) {
                playerX += carry.getX();
                playerY += carry.getY();
                player.translate(carry.getX(),carry.getY());
                player.setZIndex(depth(playerY));
            }
        }
        if (meadowLighting != null) {
            var visible = getGameScene().getViewport().getVisibleArea();
            meadowLighting.update(dt, visible.getMinX(), visible.getMinY(), visible.getMaxX(), visible.getMaxY());
            if (meadowAtmosphere != null) meadowAtmosphere.update(dt, visible.getMinX(), visible.getMinY(), visible.getMaxX(), visible.getMaxY());
        }
        if (practiceMeter != null) {
            practiceMeter.advance(dt);
            if (practiceReadout != null && practiceMeter.total() > 0)
                practiceReadout.setText("DPS " + DamageNumbers.format(practiceMeter.dps())
                        + "   累计 " + DamageNumbers.format(practiceMeter.total()));
            if (practiceTarget != null) practiceTarget.setProperty("practiceDps", practiceMeter.dps());
        }
        if (indoorDoor != null) indoorDoor.update(dt, playerX, playerY);
        if (resident != null) resident.update(dt, (x, y) -> overlapsSolid(x, y)
                || Math.abs(x - playerX) < 20 && Math.abs(y - playerY) < 18);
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
            travel=walkMotion.advance(inputX(),inputY(),maxSpeed,dt);
            if(boss!=null) travel=boss.adjustWalkingTravel(new Point2D(playerX,playerY),travel,dt);
        }
        if (bladePush.active()) {
            if (dashing) bladePush.clear();
            else travel=travel.add(bladePush.advance(dt));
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
            player.setZIndex(depth(playerY));
            if (training!=null && training.passedEastDoor(playerX)) {
                loadTrainingArea(training.area.next());
                trainingRoomSweep = new TrainingRoomSweep(settingsStore.visuals().get(VisualOptions.Channel.FLASH));
                transferLayer.getChildren().add(trainingRoomSweep.view);
                return;
            }
            checkRoomTransition();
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
        vitals.clampShield();
        if(developer.infiniteEnergy) weapons.restore(weapons.capacity());
        shots.setOneHitKill(developer.oneHitKill);
        updateDormantMimic(dt);
        if(bossIntroduction==null) {
            SolidBounds door=closedDoor();
            shots.setResonances(economy.resonances());
            shots.updateMagneticField(dt,new Point2D(playerX,playerY),door,
                    weapons.active(WeaponMod.Slot.IMPACT)==WeaponMod.MAGNET_LOCK);
            shots.update(dt,door);
            if (hitStop.active()) {
                updateSwitchPrompt();
                return;
            }
        }
        reflect.halfAngle=economy.shieldHalfAngle();
        if (reflect.raised()) reflect.aimAt(aimPoint().subtract(playerX, playerY - 10));
        int shieldBeforeTick=vitals.shield();
        int healthBeforeTick=vitals.health();
        boolean lastStandReady=vitals.lastStandAvailable();
        developer.updateVitals(vitals,dt,playerX != initialX || playerY != initialY);
        reportPlayerDamage(shieldBeforeTick,healthBeforeTick);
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
        if(entranceButterfly!=null && currentRoomId==gameMap.entranceId())
            entranceButterfly.sample(poseClock/3.2);
        poisonPulse.view.setVisible(vitals.poison()>=0);
        if(vitals.poison()>=0) poisonPulse.sample((vitals.poisonDuration()-vitals.poison())/1.6);
        boolean inGoo=boss!=null && boss.walkMultiplier(new Point2D(playerX,playerY))<1;
        slowDial.view.setVisible(inGoo);
        if(inGoo) slowDial.sample(poseClock/2.4);
        if (!potionHintShown && training==null && economy.carried()!=null) {
            potionHintShown=true;
            noticeText.setText("[F] 饮用随身药水");
            noticeTime=2.5;
        }
        if (training!=null) {
            if (!weapons.hasEnergy()) weapons.restore(weapons.capacity());
            training.update(dt,feet,dashing,reflect);
            if (training.step==WorkshopTraining.Step.PASSAGE) battleDoors.open();
            training.drawGuide(feet,dash,trainingMarker);
        }
        reflect.advance(dt);
        if (trainingHud != null) trainingHud.update(training, feet, dash, reflect);
        updateScopePosition();
        if (battle != null && battle.eventTrialProgress() instanceof GrassBattle.TrialProgress trial) {
            int remainingTenths = Math.max(0, (int) Math.ceil(trial.remaining() * 10));
            if (remainingTenths != lastTrialTenths || trial.kills() != lastTrialKills
                    || trial.total() != lastTrialTotal) {
                noticeText.setText("精英试炼  " + remainingTenths / 10 + "." + remainingTenths % 10
                        + " 秒  ·  " + trial.kills() + " / " + trial.total());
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
            updateCombatHud(dt);
            setMode(RunMode.DYING);
            deathTime=0; playerSprite.setImage(deathSheet);equippedGun.setVisible(false);
            equippedGun.spillLight().setVisible(false);
            dashTrail.setVisible(false);playerSprite.setOpacity(1);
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
            double trailLength = 10 * Math.sin(Math.PI * dash.progress());
            dashTrail.setTranslateX(-dash.directionX() * trailLength);
            dashTrail.setTranslateY(-dash.directionY() * trailLength);
        }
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

    private void setFpsVisible(boolean visible) {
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

    private void shieldBroken() {
        if (mode == RunMode.PLAYING && floorTransfer == null) {
            GameSound.SHIELD_BREAK.play();
            var visuals = settingsStore.visuals();
            if (visuals.get(VisualOptions.Channel.PARTICLES) > 0) {
                Point2D at = new Point2D(playerX, playerY - 10).add(reflect.direction.multiply(ReflectShield.RADIUS));
                shots.effects.play("impacts/parry", at.getX(), at.getY(), 48, .36);
            }
            shootingCamera.slam(.35 * visuals.get(VisualOptions.Channel.SHAKE));
            noticeText.setText("护盾破损 · 冷却 7 秒");
            noticeTime = 1.4;
        }
        updateShieldView();
        updateLoadoutHud(0);
        syncTrainingHud();
    }

    private void shieldReady() {
        if (mode == RunMode.PLAYING && floorTransfer == null) GameSound.SHIELD_READY.play();
        updateLoadoutHud(0);
        syncTrainingHud();
    }

    private void updateShieldView() {
        shieldView.setVisible(reflect.raised());
        shieldAngle.setAngle(Math.toDegrees(Math.atan2(reflect.direction.getY(),reflect.direction.getX())));
    }

    private void fireAutomatic() {
        if (reflect.raised() || iceFreeze.active() || vineBinding.active() || bossIntroduction != null
                || training != null && training.step == WorkshopTraining.Step.RANGED) {
            weapons.combos.cancelAutomatic();
            return;
        }
        SwitchCombo.Move move;
        while ((move = weapons.combos.takeAutomatic()) != null) {
            updatePose(dash.active() || inputX()!=0 || inputY()!=0);
            Point2D muzzle = equippedGun.muzzleInFrame().add(player.getX(), player.getY());
            boolean wide = move.skill().to == WeaponState.Profile.SHOTGUN;
            if (shots.fireAutomatic(move, inPractice(), new Point2D(playerX, playerY), muzzle,
                    equippedGun.angleRadians(), closedDoor())) {
                (wide ? GameSound.SHOTGUN : move.skill().to == WeaponState.Profile.SMG
                        ? GameSound.SMG : GameSound.BURST_PISTOL).play();
                shots.emitMuzzleResidue(wide, muzzle, equippedGun.angleRadians());
                equippedGun.showFlash(wide);
            }
        }
    }

    private void fireWeapon() {
        if (reflect.raised() || iceFreeze.active() || vineBinding.active()) return;
        boolean practice = inPractice();
        vitals.clampShield();
        // Mouse-down can arrive between update frames. Read the motion state here so
        // the shot follows the hand immediately instead of using the previous frame.
        Point2D launchVelocity = dash.frozen() ? Point2D.ZERO
                : dash.active() ? playerVelocity : walkMotion.slingReady() ? walkMotion.velocity() : Point2D.ZERO;
        boolean moving = dash.active() || launchVelocity.magnitude() > 1e-9;
        var shot = weapons.shoot(workshop,vitals.shield()==vitals.shieldCapacity(),
                moving,economy.power(),economy.saving(),weapons.slot.active(BattleSlot.Result.ARC));
        if (shot == null) return;
        shots.setResonances(economy.resonances());
        shots.setMirrorResonance(economy.resonance(WeaponMod.Theme.MIRROR)
                && vitals.shield()==vitals.shieldCapacity());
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
        Point2D toCursor = aimPoint().subtract(muzzle);
        double angle = equippedGun.angleRadians();
        if (toCursor.dotProduct(Math.cos(angle), Math.sin(angle)) > 0)
            angle = Math.atan2(toCursor.getY(), toCursor.getX());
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

    private void updateLoadoutHud(double dt) {
        if (combatLoadout == null) return;
        combatLoadout.update(dt, weapons, reflect, dash, economy, vitals,
                dash.frozen() || iceFreeze.active(), workshop, settingsStore.visuals(), inBattle() && training == null);
    }
    private void updateSwitchPrompt() {
        if (switchPrompt == null) return;
        if (!weapons.canSwitchWeapon() || training != null && training.step == WorkshopTraining.Step.RANGED) {
            switchPrompt.setVisible(false);
            return;
        }
        switchPrompt.update(weapons, screenAimPoint(), getAppWidth(), getAppHeight());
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

    private void resetWalkMotion() {
        walkMotion.reset();
        playerVelocity = Point2D.ZERO;
    }

    private void damagePlayer(int damage) {
        int shieldBefore=vitals.shield();
        int healthBefore=vitals.health();
        boolean lastStandReady=vitals.lastStandAvailable();
        developer.applyDamage(vitals,damage);
        reportPlayerDamage(shieldBefore,healthBefore);
        if(lastStandReady && !vitals.lastStandAvailable() && vitals.health()>0) announceLastStand();
    }

    private void damageEnemy(int damage) {
        damagePlayer(loop.scaleEnemyDamage(damage));
    }

    private void announceLastStand() {
        noticeText.setText("不屈发动 · 免死 2 秒");
        noticeTime=1.5;
        GameSound.LAST_STAND.play();
    }

    private void reportPlayerDamage(int shieldBefore,int healthBefore) {
        int shieldLost=Math.max(0,shieldBefore-vitals.shield());
        int healthLost=Math.max(0,healthBefore-vitals.health());
        if(shieldLost+healthLost==0) return;
        if (healthBefore>1 && vitals.health()==1 && weapons.slot.full()) startBattleSlot();
        reflect.breakStreak();
        if (healthLost>0 && activeBounty!=null) activeBounty.healthLost();
        shots.showPlayerDamage(new Point2D(playerX,playerY-30),shieldLost,healthLost);
        injuryTime=.24;
        GameSound.PLAYER_HURT.play();
    }

    private void updatePose(boolean moving) {
        Point2D target = aimPoint().subtract(player.getX(), player.getY());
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

    private void showTitle() {
        setMode(RunMode.TITLE);
        clearFloor();
        uiLayer.getChildren().clear();
        String packagedVersion = System.getProperty("jpackage.app-version");
        Pane backdrop = new TitleCover(
                button("\u5f00\u59cb\u6e38\u620f", () -> restartStudy(MeadowStudyLayout.THRESHING_YARD), true),
                button("\u6bcf\u65e5\u6311\u6218", this::startDailyChallenge, false),
                button("\u8bbe\u7f6e", () -> showSettings(false), false),
                button("\u9000\u51fa", this::exitGame, false),
                packagedVersion == null ? "\u5f00\u53d1\u7248" : "V" + packagedVersion,
                target -> {
                    if (mode == RunMode.TITLE) GameUi.focusFromKeyboard(target);
                });
        uiLayer.getChildren().add(backdrop);
        GameUi.navigation(backdrop);
    }

    private void restartStudy(MeadowStudyLayout layout) {
        studyCheckpoint = layout;
        startNewGame();
    }

    private void startNewGame() { beginRun(false); }

    private void startDailyChallenge() { beginRun(true); }

    private void restartCurrentRun() { beginRun(dailyRun); }

    private void beginRun(boolean daily) {
        dailyRun = daily;
        dailyDate = daily ? DailyChallenge.today() : null;
        if (ROOM_STUDY) loadNewRun();
        else transferTo("\u89d2\u8272\u4e4b\u5bb6", this::loadNewRun);
    }

    private void loadNewRun() {
        story = new MillStory();
        weapons = new WeaponState();
        vitals = new PlayerVitals(weapons);
        reflect = new ReflectShield(weapons, this::shieldBroken, this::shieldReady);
        iceFreeze.clear();
        vineBinding.clear();
        runSeed=ROOM_STUDY ? MeadowStudyRoom.SEED
                : dailyRun ? DailyChallenge.seed(dailyDate)
                : Long.getLong("demo.seed",java.util.concurrent.ThreadLocalRandom.current().nextLong());
        injuryTime=deathTime=poseClock=0;
        runElapsed=0;
        parryCount=0;
        perfectParryCount=0;
        trapKills=0;
        lastReportText="";
        savedKit=null;
        potionHintShown=false;
        loop=CampaignLoop.FIRST;
        stageNumber=1; bossDefeated=false; clearedRooms=0; chestsTaken=0;
        tickets = 3;
        economy=new RunEconomy(runSeed,vitals,weapons,n->tickets+=n,
                settingsStore::lastGuaranteedWeapon,settingsStore::rememberGuaranteedWeapon);
        if (ROOM_STUDY) startLevel(runSeed);
        else showHome();
    }

    private void showHome() {
        gameMap = null;
        exploration = null;
        activeFloor = "654184 角色之家";
        currentRoomId = -1;
        uiLayer.getChildren().clear();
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
        addFurnishing("table", -68, 48);
        addFurnishing("low-table", -239, 84);
        addFurnishing("chair-left", -254, 91);
        addFurnishing("chair-right", -189, 91);
        addFurnishing("weapon-rack", 109, 77);
        addResident(31, -50, new Rectangle2D(-68, -68, 110, 42));
        addFixture("home-note", -144, -64, "老麦的字条", "阿禾一早就得去磨坊送谷子。你来趟村口的工坊，我跟你师父在那儿等你。\n——老麦", Color.web("#d9a75c"));
        addFixture("homeExit", 216, 0, "前往工坊", "离开角色之家并进入安全工坊。", Color.web("#7dd3ad"));
        playerSprite.setOpacity(1);
        playerX = 0;
        playerY = 0;
        attachPlayer();
        showHud();
        if (!settingsStore.trainingSeen())
            showTutorialHint("老麦在工坊等你     WASD 移动    右侧传送门 [E]");
        setMode(RunMode.PLAYING);
        bindCameraToPlayer();
        drawRoomMap();
    }

    private void showWorkshop() { showWorkshop(false); }

    private void showWorkshop(boolean returning) {
        gameMap=null; exploration=null;
        activeFloor = "安全工坊";
        currentRoomId = -1;
        uiLayer.getChildren().clear();
        prepareFloor();
        workshop = true;
        if (!returning) machine=new SlotMachine(null,loop.isOpening(stageNumber),loop.seed(runSeed)+37L*stageNumber);
        if(economy.passivePending(stageNumber)) {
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
        addFixture("改枪老虎机", -70, -42, "转机 · 改枪老虎机", "投入一张改枪券，三个相同图案连成一线就能铸出配件。", Color.web("#e1b45e"));
        addFixture("试射靶", 73, -101, "试射位", "工坊内左键免费试射\nDPS 为最近一秒伤害", Color.web("#d07852"));
        addFixture("workshopExit", 152, 20, "进入 "+loop.label(stageNumber), "离开工坊，进入草坪。", Color.web("#79d5ac"));
        playerX = returning ? 146 : -140;
        playerY = returning ? 43 : 0;
        attachPlayer();
        showHud();
        if (loop.isOpening(stageNumber) && !settingsStore.trainingSeen())
            showTutorialHint("右侧出口 [E]    练习或出发");
        else if (economy.passivePending(stageNumber))
            showTutorialHint(stageNumber == 3 ? "掌心的印记变了    [J] 问师父" : "水闸的灯还亮着    [J] 问师父");
        setMode(RunMode.PLAYING);
        bindCameraToPlayer();
        drawRoomMap();
    }

    private void trainingMenu() {
        setMode(RunMode.INTERACTION);
        var route = new OverlayPanel("前往草坪 1-1", pixelFontFamily);
        route.line("练习改枪、冲刺与弹反", 16, "#E2EEF8");
        route.line("1 配枪  →  2 改枪  →  3 冲刺  →  4 弹反  →  5 补给", 12, "#829EB8");
        showOverlay(route, List.of(
                overlayButton(BEGIN_TRAINING, Tier.PRIMARY, Decoration.NONE, ()->transferTo("配枪坪",this::enterTraining)),
                overlayButton(SKIP_TRAINING, Tier.STANDARD, Decoration.NONE, ()->{
                    settingsStore.markTrainingSeen();
                    closeInteraction();
                    requestWorkshopDeparture();
                })));
    }

    private void enterTraining() {
        savedKit=new WorkshopKit(weapons,vitals,economy,reflect,machine,tickets);
        weapons=new WeaponState();
        vitals=new PlayerVitals(weapons);
        reflect=new ReflectShield(weapons, this::shieldBroken, this::shieldReady);
        economy=new RunEconomy(runSeed,vitals,weapons,n->{});
        tickets=1;
        machine=SlotMachine.training(runSeed);
        loadTrainingArea(WorkshopTraining.Area.RANGE);
    }

    private void loadTrainingArea(WorkshopTraining.Area area) {
        reflect.enterRoom(0,area.room.id());
        uiLayer.getChildren().clear();
        prepareFloor();
        currentRoomId=area.room.id();
        activeFloor=area.title;
        var doors=area.room.doorSides();
        var ground=RoomLandscape.meadow(352,224,false,doors,art.grass,31+area.ordinal(),List.of());
        if (area==WorkshopTraining.Area.RANGE) WorkshopTraining.markGround(ground);
        addWorldNode(ground,null,-176,-112,false);
        buildWalls(-176,-112,22,14,false,doors);
        ImageView launcher=null;
        switch (area) {
            case RANGE -> {
                addTrainingWall(-121,18,54);
                addTrainingRange();
            }
            case MACHINE -> addFixture("改枪老虎机",0,0,"练习改枪机","",Color.GOLD);
            case MELEE -> {
                addTrainingWall(-109,-32,57);
                addTrainingWall(25,32,65);
            }
            case SHIELD -> launcher=addTrainingLauncher();
            case SUPPLIES -> addFixture("trainingChest",WorkshopTraining.CHEST.getX(),WorkshopTraining.CHEST.getY(),
                    "练习宝箱","",Color.GOLD);
        }
        combatWorld=createCombatWorld();
        battleDoors=new BattleDoors(solidBounds,combatWorld,art.paving);
        battleDoors.close(area.room);
        battle=new GrassBattle(area.room,solidBounds,shots,combatWorld,battleDoors);
        training=new WorkshopTraining(area,launcher,battle);
        addWorldNode(training.guides,null,-176,-112,false).setZIndex(5);
        trainingMarker=label("",14,"#FFE080",true);
        trainingMarker.setMouseTransparent(true);
        trainingMarker.setOpacity(0);
        trainingMarker.translateXProperty().bind(trainingMarker.widthProperty().multiply(-.5));
        addWorldNode(trainingMarker,null,0,0,false).setZIndex(39500);
        Point2D spawn=switch (area) {
            case RANGE -> new Point2D(-147,55);
            case MELEE -> WorkshopTraining.PAD;
            case SHIELD -> new Point2D(-95,4);
            case MACHINE, SUPPLIES -> new Point2D(-110,0);
        };
        playerX=spawn.getX();playerY=spawn.getY();
        attachPlayer();
        showHud();
        training.drawGuide(new Point2D(playerX,playerY),dash,trainingMarker);
        trainingHud = new TrainingHud(pixelFontFamily, getAppWidth(), getAppHeight());
        trainingHint = trainingHud.hint;
        trainingFeedback = trainingHud.feedback;
        trainingMeterText = trainingHud.meterText;
        trainingMeterPanel = trainingHud.meterPanel;
        uiLayer.getChildren().add(trainingHud);
        setFloorZoom();
        setMode(RunMode.PLAYING);
        // Keep the whole practice area in view while allowing small camera shifts with movement.
        var viewport=getGameScene().getViewport();
        int halfWidth=(int)Math.ceil(getAppWidth()/viewport.getZoom()/2);
        int halfHeight=(int)Math.ceil(getAppHeight()/viewport.getZoom()/2);
        viewport.setBounds(-halfWidth-30,-halfHeight-18,halfWidth+30,halfHeight+18);
        bindCameraToPlayer();
        trainingGuide = new TrainingGuideOverlay(trainingMarker, viewport, pixelFontFamily);
        uiLayer.getChildren().add(trainingGuide);
        syncTrainingGuides();
    }

    private void addTrainingWall(double x,double y,int width) {
        var wall=MeadowStudyRoom.image("weathered_wall");
        wall.setFitWidth(width+7);wall.setFitHeight(28);
        addWorldNode(wall,null,x-3,y-15,false).setZIndex(depth(y+5));
        solidBounds.add(new SolidBounds(x,y,width,10));
    }

    private void addTrainingRange() {
        shots.onPlateHit(WorkshopTraining.TARGET_PLATE, profile -> {
            if (!training.targetHit(profile)) return;
            shots.forgetPlate(WorkshopTraining.TARGET_PLATE);
            shots.effects.play("impacts/parry",WorkshopTraining.TARGET.getX(),WorkshopTraining.TARGET.getY(),22,.28);
        });
        var box=MeadowStudyRoom.image("crate");
        box.setFitWidth(25);box.setFitHeight(26);
        var crate=addWorldNode(box,null,-70,-17,false);
        crate.setZIndex(depth(3));
        solidBounds.add(WorkshopTraining.BOX);
        shots.onCrateHit(WorkshopTraining.BOX,()->{
            solidBounds.remove(WorkshopTraining.BOX);
            shots.forgetWall(WorkshopTraining.BOX);
            combatWorld.remove(crate);
            shots.effects.play("impacts/wood-crate-break",-57,-3,56,.48);
            battle.refreshRoomWalls(currentRoomId,solidBounds);
            weapons.unlock(WeaponState.Profile.SHOTGUN);
            training.boxBroken();
            GameSound.CRATE_BREAK.play();
        });
    }

    private ImageView addTrainingLauncher() {
        var launcher=art.fixture("试射靶");
        addWorldNode(launcher,null,119,-34,false).setZIndex(depth(8));
        solidBounds.add(new SolidBounds(130,-1,36,8));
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

    private void showTutorialHint(String text) {
        tutorialCue = GuidePrompts.tutorialCue(text, pixelFontFamily, getAppWidth());
        uiLayer.getChildren().add(tutorialCue);
    }

    // Input callbacks can change the lesson between game ticks.
    private void refreshTrainingGuide() {
        training.drawGuide(new Point2D(playerX, playerY), dash, trainingMarker);
        syncTrainingGuides();
    }

    private void syncTrainingGuides() {
        boolean playing = mode == RunMode.PLAYING && floorTransfer == null;
        if (tutorialCue != null) tutorialCue.setVisible(playing);
        if (trainingGuide != null) trainingGuide.update(playing, hudClock);
    }

    private void syncTrainingHud() {
        if (trainingHud == null) return;
        trainingHud.setPlaying(mode == RunMode.PLAYING && floorTransfer == null);
        trainingHud.update(training, new Point2D(playerX, playerY), dash, reflect);
    }

    private void showTrainingExit() {
        addFixture("trainingExit",WorkshopTraining.EXIT.getX(),WorkshopTraining.EXIT.getY(),
                "前往草坪","",Color.AQUAMARINE);
        refreshTrainingGuide();
    }

    private void skipTrainingStep() {
        switch(training.step) {
            case WALK, CRATE, SWITCH_WEAPON -> {
                if (!weapons.unlocked(WeaponState.Profile.SHOTGUN)) weapons.unlock(WeaponState.Profile.SHOTGUN);
                training.passage("配枪坪已通过");
            }
            case MACHINE -> training.passage("改枪间已通过");
            case DASH, BLOCK, PARRY -> {
                if (training.step == WorkshopTraining.Step.BLOCK) reflect.reset();
                training.skipToBriefing();
                showTrainingFightBriefing();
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

    private void showTrainingFightBriefing() {
        boolean melee=training.area==WorkshopTraining.Area.MELEE;
        String instructions=melee ? """
                绕墙让兽人多跑几步。
                被追近时，按空格拉开距离。""" : "鼠标对准来弹，种弹贴近时点右键。";
        setMode(RunMode.INTERACTION);
        showOverlay(melee ? "近战实战" : "用弹反击败吐籽花",instructions,
                List.of(overlayButton("知道了", Tier.PRIMARY, Decoration.NONE, () -> {
                    // Retire the E prompt before the dialog restores the playing layer.
                    trainingMarker.setVisible(false);
                    closeInteraction();
                    shots.clearPellets();
                    reflect.release();
                    battleDoors.close(training.area.room);
                    training.startFight(new Point2D(playerX,playerY));
                    syncTrainingHud();
                })));
    }

    private void leaveTraining(boolean startCampaign) {
        settingsStore.markTrainingSeen();
        transferTo(startCampaign ? "运粮河 "+loop.label(stageNumber) : "安全工坊",()->{
            weapons=savedKit.weapons();vitals=savedKit.vitals();economy=savedKit.economy();
            reflect=savedKit.shield();machine=savedKit.machine();tickets=savedKit.tickets();
            savedKit=null;
            if (startCampaign) startCampaignStage();
            else showWorkshop(true);
        });
    }

    private void startCampaignStage() {
        startLevel(loop.seed(runSeed) + stageNumber - 1);
    }

    private void startLevel(long seed) {
        music.beginGrass(mode, settingsStore.musicGainProperty());
        economy.enterFreshFloor(stageNumber,loop.number());
        weapons.enterStage(stageNumber);
        boolean preview = ROOM_STUDY && loop.isOpening(stageNumber);
        gameMap = preview ? MeadowStudyLayout.apply(MeadowStudyLayout.baseMap(seed,stageNumber))
                : MeadowStudyLayout.campaign(seed,stageNumber);
        themeMachines.clear();
        roomBounties.clear();
        activeBounty=null;
        bountyNoticeTime=0;
        exploration = new ExplorationState(gameMap);
        currentRoomId = gameMap.entranceId();
        activeFloor = loop.label(stageNumber)+"  ·  " + roomName(gameMap.room(currentRoomId).kind());
        uiLayer.getChildren().clear();
        prepareFloor();
        for (RoomNode room : gameMap.rooms()) {
            if(room.kind()==RoomKind.SHOP) economy.shop(stageNumber,room.id());
            RoomBounty bounty=RoomBounty.forRoom(loop.seed(runSeed),stageNumber,room);
            if (bounty!=null) roomBounties.put(room.id(),bounty);
            if(room.kind()==RoomKind.EVENT) eventRooms.put(room.id(),new EventRoom(
                    EventRoom.Type.fromFixtureId(room.template().interactions().getFirst().id()),
                    gameMap.seed()^((long)stageNumber<<32)^room.id()));
            addMapRoom(room);
        }
        for (RoomNode room : gameMap.rooms()) drawBridgeConnections(room);
        meadowLighting = new MeadowLighting(gameMap, seed, stageNumber);
        meadowLighting.view.opacityProperty().bind(settingsStore.visuals().lightProperty());
        addWorldNode(meadowLighting.view, null, 0, 0, false).setZIndex(10000);
        meadowAtmosphere = new MeadowAtmosphere(meadowLighting,stageNumber,seed,settingsStore.visuals());
        addWorldNode(meadowAtmosphere.view,null,0,0,false).setZIndex(12000);
        openedChests.clear();
        combatWorld=createCombatWorld();
        battleDoors=new BattleDoors(solidBounds,combatWorld,art.paving,stageNumber);
        for (RoomNode room : gameMap.rooms()) battleDoors.markEliteEntrances(room);
        for (RoomNode room : gameMap.rooms()) {
            var layout = MeadowStudyLayout.forRoom(room);
            if (layout==null) continue;
            studyRooms.add(new MeadowStudyRoom(room,layout,solidBounds,shots,combatWorld,this::revealMillersNote));
            if (layout.hasBoat()) studyFerries.put(room.id(),new MeadowFerry(room,layout,combatWorld));
        }
        battle=new GrassBattle(gameMap,solidBounds,shots,combatWorld,stageNumber,battleDoors);
        bossDefeated=false;
        if (bossFloor()) startBoss(gameMap.room(gameMap.exitId()));
        if (!preview) {
            addWorldNode(RiverLandscape.fields(gameMap, art, stageNumber), null, 0, 0, false).setZIndex(-100);
            if (loop == CampaignLoop.FIRST) addRiverStory();
        }
        setFloorZoom();
        playerX = gameMap.room(currentRoomId).centerX() * TILE;
        playerY = gameMap.room(currentRoomId).centerY() * TILE;
        if (preview && studyCheckpoint!=MeadowStudyLayout.THRESHING_YARD) {
            RoomNode sample = gameMap.room(studyCheckpoint.roomId);
            DoorSide side = studyCheckpoint.previewEntry;
            currentRoomId = sample.doors().get(side);
            playerX = sample.centerX()*TILE + side.dx()*(sample.template().widthTiles()*8+28);
            playerY = sample.centerY()*TILE + side.dy()*(sample.template().heightTiles()*8+28);
        }
        exploration.enter(currentRoomId);
        attachPlayer();
        showHud();
        if (preview) {
            noticeText.setText("沿桥进房 · F1–F2 / F4 / F6–F10 / F12 / 主键盘 3–9 选房 · R 重试");
            noticeTime = 12;
        }
        if (page != null && floorTransfer == null) {
            noticeText.setText("[J] 运粮河手记");
            noticeTime = 3;
        }
        setMode(RunMode.PLAYING);
        bindCameraToPlayer();
        drawRoomMap();
    }

    private GrassBattle.World createCombatWorld() {
        return new GrassBattle.World() {
            public Entity place(Node n, Point2D p, int depth) {
                Entity e = addWorldNode(n, null, p.getX(), p.getY(), false);
                e.setZIndex(depth);
                return e;
            }
            public void remove(Entity e) { sceneEntities.remove(e); e.removeFromWorld(); }
            public void sound(GameSound cue) { cue.play(); }
            public void enemyDefeated() { economy.enemyDefeated(); }
            public void enemyDefeated(Point2D at, boolean burning) {
                enemyDefeated(at,burning,false);
            }
            public void enemyDefeated(Point2D at, boolean burning, boolean environmental) {
                economy.enemyDefeated();
                if (training==null) weapons.slot.kill(vitals.health(),vitals.shield(),environmental);
                if (environmental) {
                    trapKills++;
                    if (activeBounty!=null) activeBounty.trapKill();
                }
                shots.enemyDefeated(at,burning);
            }
            public void absorbed(Point2D at) {
                GameSound.SHIELD_BLOCK.play();
                if (particleStrength() > 0) shots.effects.play("impacts/parry", at.getX(), at.getY(), 28, .25);
                if (training != null) {
                    training.absorbed();
                    if (!reflect.broken()) {
                        noticeText.setText("挡住了！");
                        noticeTime = 1.2;
                    }
                }
            }
            public void reflected(Point2D at, ReflectShield.ContactResult result) {
                weapons.combos.parry(result.attacker());
                updateSwitchPrompt();
                updateLoadoutHud(0);
                parryCount++;
                if (result.perfect()) perfectParryCount++;
                if (result.perfect() && !reflect.mirror() && training==null) {
                    weapons.slot.perfectParry();
                    if (battleSlotHud!=null) battleSlotHud.render(weapons.slot);
                }
                if (training!=null) training.reflected(result);
                if (result.perfect()) {
                    hitStop.request(HitStop.Impact.PERFECT_PARRY);
                    if (activeBounty!=null) activeBounty.perfectParry();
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
                noticeText.setText("冰冻中  交替按 A / D 快速解冻");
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
                shots.effects.play("nature/earth-spike",playerX,playerY-5,40,.42);
            }
            public double particleStrength() { return settingsStore.visuals().get(VisualOptions.Channel.PARTICLES); }
            public boolean bladeHit(Point2D push) {
                if (developer.ignoreDamage || dash.immuneToDirectHit() || economy.trapImmune() || vitals.recentlyHit()) return false;
                damagePlayer(1);
                bladePush.start(push);
                return true;
            }
            public void hazard(FloorHazard.Type type) {
                if(developer.ignoreDamage || dash.immuneToDirectHit() || type==FloorHazard.Type.SPIKE && economy.trapImmune()
                        || type==FloorHazard.Type.FIRE && economy.fireImmune()
                        || type==FloorHazard.Type.SPORE && economy.poisonImmune()) return;
                if(type==FloorHazard.Type.SPORE) {
                    if(vitals.applyPoison()) GameSound.PLAYER_POISON.play();
                } else damagePlayer(1);
            }
            public ReflectShield reflector() { return reflect; }
            public void hurt(int damage) {
                if (dash.immuneToDirectHit()) return;
                if (training==null) { damageEnemy(damage); return; }
                training.hit(reflect);
                injuryTime=.24;
                weapons.restore(weapons.capacity());
            }
            public void bossZoneDamage(SlimeEncounter.ZoneElement element) {
                if(dash.immuneToDirectHit() || element==SlimeEncounter.ZoneElement.POISON && economy.poisonImmune()
                        || element==SlimeEncounter.ZoneElement.FIRE && economy.fireImmune()) return;
                damageEnemy(1);
            }
            public void reward(int coins,int energy) {
                vitals.addCoins(coins);
                weapons.restore(energy);
                updateLoadoutHud(0);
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
                if (activeBounty!=null) {
                    boolean earned=activeBounty.completeOnClear();
                    bountyText.setText(earned
                            ? "悬赏完成 · 改枪券 +"+activeBounty.rewardTickets()
                            : "悬赏未完成 · " + activeBounty.description());
                    bountyNoticeTime=3;
                    if (earned) {
                        tickets+=activeBounty.rewardTickets();
                        GameSound.BOUNTY_COMPLETE.play();
                    }
                    activeBounty=null;
                }
                economy.prepareChest(stageNumber,roomId,gameMap.room(roomId).kind()==RoomKind.ELITE?
                        RunEconomy.ChestKind.ELITE:RunEconomy.ChestKind.NORMAL);
                placeRewardChest(roomId, p,"清房宝箱","战斗奖励");
            }
            public void enemyHit(boolean sniper,boolean critical,boolean majorImpact) {
                if (majorImpact) hitStop.request(HitStop.Impact.ELITE_DEFEAT_OR_ROOM_CLEAR);
                else if (sniper || critical) hitStop.request(HitStop.Impact.SNIPER_OR_CRITICAL);
            }
            public double flashStrength() {
                return settingsStore.visuals().get(VisualOptions.Channel.FLASH);
            }
            public void trialExpired() {
                noticeText.setText("试炼超时  ·  击败剩余精英后离开");
                noticeTime = 3;
            }
            public void trialFinished(int roomId, boolean success) {
                var event = eventRooms.get(roomId);
                if (event == null || event.used()) return;
                int earned = event.finishTrial(success);
                economy.clearBattle();
                clearedRooms++;
                if (earned > 0) {
                    tickets += earned;
                    GameSound.CHEST.play();
                }
                noticeText.setText(earned > 0 ? "试炼完成  ·  改枪券 +" + earned
                        : "试炼结束  ·  未获得改枪券");
                noticeTime=3;
                updateCombatHud(0);
            }
        };
    }

    private void prepareFloor() {
        reflect.reset();
        weapons.combos.reset();
        weapons.resetShootingStreaks();
        dash.thaw();playerSprite.setEffect(null);
        removeWorldEntities();
        solidBounds.clear();
        RandomGenerator shotRandom = ROOM_STUDY
                ? new Random(MeadowStudyRoom.SEED)
                : dailyRun ? new Random(runSeed ^ 0x53484F545F524E47L)
                : RandomGenerator.getDefault();
        shots = new ShotField(solidBounds, shotRandom, uiLayer);
        shots.useBattleSlot(weapons.slot);
        shots.onSniperHit(amount -> weapons.restore(amount));
        shots.onResonanceEnergy(amount -> weapons.restore(amount));
        shots.onBurstFire(GameSound.BURST_PISTOL::play);
        chestEffects = new PixelFxLayer(shots.layer);
        shots.setOneHitKill(developer.oneHitKill);
        shots.visuals(settingsStore.visuals(), shootingCamera::kick);
        addWorldNode(shots.layer, null, 0, 0, false).setZIndex(40000);
        getGameScene().getViewport().setZoom(1.0);
        getGameScene().getViewport().setBounds(-10000, -10000, 20000, 20000);
    }

    private void setFloorZoom() {
        getGameScene().getViewport().setZoom(WORLD_ZOOM);
    }

    private void bindCameraToPlayer() {
        double zoom = getGameScene().getViewport().getZoom();
        getGameScene().getViewport().bindToEntity(shootingCamera.follow(player),
                getAppWidth() / 2.0 - PLAYER_FRAME_SIZE / 2 * zoom,
                getAppHeight() / 2.0 - PLAYER_FRAME_SIZE * 0.625 * zoom);
        getGameScene().getViewport().onUpdate(0);
    }

    private void clearFloor() {
        removeWorldEntities();
        player = null;
    }

    private void clearTrainingRoomSweep() {
        if (trainingRoomSweep == null) return;
        transferLayer.getChildren().remove(trainingRoomSweep.view);
        trainingRoomSweep = null;
    }

    private void removeWorldEntities() {
        clearTrainingRoomSweep();
        if (trainingHud != null) uiLayer.getChildren().remove(trainingHud);
        trainingHud = null;
        training=null;
        eventRooms.clear();
        tutorialCue=null;
        if (trainingGuide != null) {
            trainingGuide.dispose();
            uiLayer.getChildren().remove(trainingGuide);
            trainingGuide = null;
        }
        trainingHint=trainingFeedback=trainingMarker=trainingMeterText=null;
        trainingMeterPanel=null;
        studyRooms.clear();
        studyFerries.clear();
        interactables.clear();
        ferryHint = ferryPrompt = null;
        combatHud = null;
        combatVitals = null;
        combatLoadout = null;
        combatNavigation = null;
        combatModHint = null;
        miniMap = null;
        if(bossIntroduction!=null) {
            bossIntroduction.cancel();
            uiLayer.getChildren().remove(bossIntroduction.view());
            bossIntroduction=null;
        }
        treeOcclusion.clear();
        meadowLighting = null;
        meadowAtmosphere = null;
        page = null;
        river = null;
        practiceMeter = null;
        practiceReadout = null;
        practiceTarget = null;
        entranceButterfly=null;
        battleDoors=null;
        mimic=null;
        activeBounty=null;
        roomBounties.clear();
        bountyText=null;
        bountyNoticeTime=0;
        if(boss!=null){boss.dispose();boss=null;}
        if(bossHud!=null){uiLayer.getChildren().remove(bossHud);bossHud=null;}
        battle = null;
        workshop = false;
        triggerHeld = false;
        shots = null;
        chestEffects = null;
        chestPanelDelay = 0;
        resident = null;
        indoorDoor = null;
        sceneEntities.forEach(getGameWorld()::removeEntity);
        sceneEntities.clear();
    }

    private void buildIndoorFloor(IndoorPlan plan) {
        var outside = StoryArt.outside(plan == IndoorPlan.HOME ? 1 : stageNumber);
        addWorldNode(outside,null,-outside.getWidth()/2,-outside.getHeight()/2,false).setZIndex(-100);
        int left = -plan.width * TILE / 2, top = -plan.height * TILE / 2;
        Canvas ground = new Canvas(plan.width * TILE, plan.height * TILE);
        var g = ground.getGraphicsContext2D();
        g.setImageSmoothing(false);
        var random = new Random(31L * plan.width + plan.height);
        for (int y = 0; y < ground.getHeight(); y += TILE)
            for (int x = 0; x < ground.getWidth(); x += TILE)
                if (plan.hasFloor(x + left, y + top))
                    art.indoorTile(g, x, y, plan == IndoorPlan.WORKSHOP, x + left >= -16 && plan == IndoorPlan.WORKSHOP, random);

        var lit = settingsStore.visuals().litFloor(ground,true,(x,y)->plan.hasFloor(x+left,y+top));
        addWorldNode(lit, null, left, top, false);
        for (var wall : plan.walls) addIndoorWall(plan, wall);
    }

    private void addIndoorWall(IndoorPlan plan, IndoorPlan.Wall wall) {
        int x = wall.x(), y = wall.y(), length = wall.length();
        if (wall.kind() == IndoorPlan.Kind.DOOR) {
            boolean workshop = plan == IndoorPlan.WORKSHOP;
            indoorDoor = new IndoorDoor(x, y, art.doorSheet(workshop), workshop);
            // The source wall is 48 px tall. Its bottom 32 rows are the animated door.
            int lintelHeight = IndoorPlan.RISE + IndoorPlan.THICKNESS - IndoorDoor.SIZE;
            Canvas lintel = art.indoorWall(plan, wall, lintelHeight);
            addWorldNode(lintel, null, x, y - IndoorPlan.RISE - 2, false).setZIndex(depth(y + 2));
            // Sort the door leaf just behind the player at the sill so a character
            // standing inside the room is drawn in front of the open doorway.
            addWorldNode(indoorDoor.sprite, null, x, y + 2 - IndoorDoor.SIZE, false)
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
        Canvas visual = art.indoorWall(plan, wall, bottom - drawTop);
        addWorldNode(visual, null, x - (side ? 2 : 0), drawTop, false)
                .setZIndex(depth(side ? y + length : y));
    }

    private void addMapRoom(RoomNode room) {
        double centerX = room.centerX() * TILE;
        double centerY = room.centerY() * TILE;
        double width = room.template().widthTiles() * TILE;
        double height = room.template().heightTiles() * TILE;

        boolean round = room.template().shape() == RoomShape.CIRCLE;
        double left = centerX - width / 2, top = centerY - height / 2;
        long meadowSeed = gameMap.seed() + room.id() * 0x9E3779B97F4A7C15L;
        var obstacles=room.template().obstacles();
        var study = MeadowStudyLayout.forRoom(room);
        Canvas ground = RoomLandscape.meadow((int)width,(int)height,round,study!=null ? java.util.Set.of() : room.doorSides(),art.grass,
                meadowSeed,obstacles);
        if (stageNumber > 1) RiverLandscape.shadeFloor(ground,round,stageNumber);
        addWorldNode(ground,null,left,top,false);
        buildWalls(left, top, room.template().widthTiles(), room.template().heightTiles(), round, room.doorSides());
        boolean bossRoom = bossFloor() && room.kind()==RoomKind.EXIT;
        var meadow=MeadowLayout.grow(room,meadowSeed,bossRoom);
        if(room.kind()==RoomKind.ENTRANCE && !meadow.clusters().isEmpty()) {
            var perch=meadow.clusters().getFirst();
            entranceButterfly=new MeadowFx("critters/butterfly",32);
            entranceButterfly.view.opacityProperty().bind(settingsStore.visuals().particlesProperty());
            addWorldNode(entranceButterfly.view,null,centerX+perch.x()-16,centerY+perch.y()-38,false)
                    .setZIndex(depth(centerY+perch.y()+1));
        }
        for(var shrub:meadow.shrubs()) {
            if (study!=null && Math.abs(shrub.x())<width/2-48) continue;
            ImageView sprite=art.meadowShrub(shrub.variant());
            double footY=centerY+shrub.y();
            addWorldNode(sprite,null,centerX+shrub.x()-sprite.getFitWidth()/2,
                    footY-sprite.getFitHeight(),false).setZIndex(depth(footY));
        }
        if (study==null) MeadowGrass.rows(meadow).forEach((row,strip) ->
                addWorldNode(strip,null,centerX,centerY+row,false).setZIndex(depth(centerY+row)));
        for (var obstacle : room.template().obstacles()) {
            double x = centerX + obstacle.x() * TILE;
            double y = centerY + obstacle.y() * TILE;
            ImageView visual = art.meadowObstacle(obstacle);
            double footX = x + obstacle.width() * TILE / 2.0;
            double footY = y + obstacle.height() * TILE;
            double sortY;
            if (study != null && obstacle.kind() == RoomTemplate.ObstacleKind.TREE) {
                addSolidShape(footX - 4, footY - 12, 8, 8, Color.TRANSPARENT);
                addSolidShape(footX - 7, footY - 4, 14, 4, Color.TRANSPARENT);
                sortY = footY-6;
            } else {
                var collision = MeadowLayout.collisionBounds(obstacle, TILE);
                addSolidShape(centerX + collision.x(), centerY + collision.y(), collision.width(),
                        collision.height(), Color.TRANSPARENT);
                sortY = centerY + collision.y() + collision.height()/2;
            }
            double treeLeft = footX - visual.getFitWidth() / 2;
            double treeTop = footY - visual.getFitHeight();
            addWorldNode(visual, null, treeLeft, treeTop, false).setZIndex(depth(sortY));
            if (obstacle.kind() == RoomTemplate.ObstacleKind.TREE)
                treeOcclusion.track(visual, treeLeft, treeTop, sortY);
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
            if(room.kind()==RoomKind.CHEST && !economy.guaranteedWeaponChestPending(stageNumber)){
                Random outcome=new Random(gameMap.seed()^((long)room.id()*280049));
                int roll=outcome.nextInt(100);
                if(roll<35) {
                    SlotMachine slot=SlotMachine.chestMachine(outcome.nextLong());
                    themeMachines.put(room.id(),slot);
                    addFixture("主题机",x,y,slot.theme.name+"老虎机",slot.theme.name+"主题改件 · 最多免费3次",
                            Color.web(slot.theme.color));
                    continue;
                }
                if(roll>=88) {
                    fixtureId="拟态箱";
                }
            }
            addFixture(fixtureId, x, y, title, description, room.kind() == RoomKind.CHEST
                    ? Color.web("#dcaf5d") : room.kind() == RoomKind.ELITE ? Color.web("#df7758") : Color.web("#87c9a0"));
        }
    }

    private void drawBridgeConnections(RoomNode room) {
        double centerX = room.centerX() * TILE;
        double centerY = room.centerY() * TILE;
        double width = room.template().widthTiles() * TILE;
        double height = room.template().heightTiles() * TILE;
        for (Map.Entry<DoorSide, Integer> door : room.doors().entrySet()) {
            if (room.id() > door.getValue()) continue;
            DoorSide side = door.getKey();
            RoomNode next = gameMap.room(door.getValue());
            double nextX = next.centerX() * TILE;
            double nextY = next.centerY() * TILE;
            var surface = ROOM_STUDY && stageNumber == 1 ? RiverLandscape.Surface.TIMBER
                    : RiverLandscape.surface(stageNumber, room, next);
            if (side == DoorSide.EAST || side == DoorSide.WEST) {
                double firstExtent = width / 2;
                double nextExtent = next.template().widthTiles() * TILE / 2;
                double gapLeft = Math.min(centerX + side.dx() * firstExtent, nextX - side.dx() * nextExtent);
                double gapRight = Math.max(centerX + side.dx() * firstExtent, nextX - side.dx() * nextExtent);
                addBridge(gapLeft, centerY - 32, gapRight - gapLeft, true, surface);
            } else {
                double firstExtent = height / 2;
                double nextExtent = next.template().heightTiles() * TILE / 2;
                double gapTop = Math.min(centerY + side.dy() * firstExtent, nextY - side.dy() * nextExtent);
                double gapBottom = Math.max(centerY + side.dy() * firstExtent, nextY - side.dy() * nextExtent);
                addBridge(centerX - 32, gapTop, gapBottom - gapTop, false, surface);
            }
        }
    }

    private void addBridge(double x, double y, double length, boolean horizontal, RiverLandscape.Surface surface) {
        boolean timber = surface == RiverLandscape.Surface.TIMBER || surface == RiverLandscape.Surface.CROSSING;
        if (surface == RiverLandscape.Surface.CROSSING || stageNumber==3 && length>=140) {
            var water = RiverLandscape.channel((int) length, horizontal, stageNumber);
            addWorldNode(water, null, x + (horizontal ? 0 : 32 - water.getWidth()/2),
                    y + (horizontal ? 32 - water.getHeight()/2 : 0), false).setZIndex(-50);
        }
        if (stageNumber == 3 && !timber && length >= 140) {
            var wheel = RiverLandscape.mill((int) length);
            addWorldNode(wheel, null, x + (horizontal ? (length-wheel.getWidth())/2 : 80),
                    y + (horizontal ? 80 : (length-wheel.getHeight())/2), false).setZIndex(-40);
        }
        Canvas deck = timber ? art.bridge((int) length, horizontal)
                : RiverLandscape.track((int) length, horizontal, stageNumber);
        addWorldNode(deck, null, x, y, false);
        Color rail = Color.TRANSPARENT;
        if (horizontal) {
            if (timber) addWorldNode(art.bridgeNearRail((int) length), null, x, y, false).setZIndex(depth(y + 56));
            // Moving north, the foot box hits with its top; the visible soles are at its bottom.
            addSolidShape(x, y, length, PixelArt.HORIZONTAL_BRIDGE_DECK_TOP - PLAYER_FOOT_HEIGHT, rail);
            addSolidShape(x, y + 56, length, 8, rail);
        } else {
            addSolidShape(x, y, 8, length, rail);
            addSolidShape(x + 48, y, 16, length, rail);
        }
    }

    private static int depth(double feetY) { return 20000 + (int) Math.round(feetY); }

    private void buildWalls(double left, double top, int width, int height, boolean round,
                            java.util.Set<DoorSide> doors) {
        boolean[][] cells = RoomLandscape.perimeter(width, height, round, doors);
        for (int row = 0; row < cells.length; row++) {
            int col = 0;
            while (col < cells[row].length) {
                if (!cells[row][col]) { col++; continue; }
                int first = col;
                while (col < cells[row].length && cells[row][col]) col++;
                double x = left + (first - 1) * TILE;
                double y = top + (row - 1) * TILE;
                int runWidth = (col - first) * TILE;
                addWorldShape(x, y, runWidth, TILE, Color.TRANSPARENT, false, EntityType.SOLID);
                Canvas wall = RoomLandscape.wallRun(art.paving, cells, row, first, col, false, stageNumber);
                addWorldNode(wall, null, x, y - RoomLandscape.WALL_RISE, false).setZIndex(depth(y + TILE));
            }
        }
    }

    private void addRiverStory() {
        page = MillStory.page(stageNumber, gameMap);
        story.enterFloor(gameMap);
        river = StoryArt.river(stageNumber);
        var entry = gameMap.room(gameMap.entranceId());
        double side = entry.template().obstacles().stream().anyMatch(o -> o.x()<0) ? 1 : -1;
        addFixture("miller", entry.centerX()*TILE+56*side, entry.centerY()*TILE-20, "老麦", page.question(), Color.GOLD);
        if (stageNumber == 2) {
            var exit = gameMap.room(gameMap.exitId());
            double bankSide = exit.template().obstacles().stream().anyMatch(o -> o.x()<0) ? 1 : -1;
            placePaper(new Point2D(exit.centerX()*TILE+68*bankSide,exit.centerY()*TILE+8), MillStory.Paper.TAG);
        } else if (stageNumber == 4) {
            var ferry = MillStory.ferryRoom(gameMap);
            // Keep the oar on the far bank, away from the recall lever on either orientation.
            var placement = ferry.template().meadow();
            int farBank = placement.quarterTurn() ? placement.entry().dx() : -placement.entry().dy();
            var bank = MeadowStudyLayout.transform(placement, 103, 88*farBank);
            placePaper(bank.add(ferry.centerX()*TILE,ferry.centerY()*TILE), MillStory.Paper.FERRY);
        }
    }

    private void placePaper(Point2D at, MillStory.Paper paper) {
        installFixture("river-paper", at.getX(), at.getY(), paper.title, paper.text, Color.GOLD, paper);
    }

    private void readPaper(MillStory.Paper paper) {
        GameSound.INTERACT.play();
        story.keep(paper);
        if (paper == MillStory.Paper.FERRY && !story.answeredKnock) {
            showOar(false);
            return;
        }
        boolean original = paper == MillStory.Paper.PACKING || paper == MillStory.Paper.ORDER;
        showInteraction(paper.title, paper.text, "#FFE6A8", original ? "关闭" : "收好");
    }

    private void showOar(boolean again) {
        setMode(RunMode.INTERACTION);
        var oar = MillStory.Paper.FERRY;
        var panel = new OverlayPanel(oar.title,pixelFontFamily);
        panel.line(oar.text,16,"#FFE6A8");
        if (again) panel.line("笃、笃、笃。对岸的灯亮了。",16,"#8EE9F6");
        showOverlay(panel,List.of(
                overlayButton(again ? "再敲三下" : "敲三下",Tier.BRASS,Decoration.NONE,() -> {
                    GameSound.REEL_LATCH.play();
                    if (!again) { showOar(true); return; }
                    story.answeredKnock = true;
                    showInteraction("水下的回音", "老麦在岸上喊：「听见啦！」\n你刚要放下桨，船底下也响了三声。", "#FFE6A8", "收好");
                }), overlayButton("收好",Tier.STANDARD,Decoration.ESC,this::closeInteraction)));
    }

    private void showStoryScene(StoryScene scene) {
        setMode(RunMode.INTERACTION);
        modalOverlay = centeredOverlay(scene);
        uiLayer.getChildren().add(modalOverlay);
        GameUi.navigation(modalOverlay);
    }

    private void showWorkshopStory() {
        story.introduced = true;
        int visit = stageNumber >= 5 ? 5 : stageNumber >= 3 ? 3 : 1;
        showStoryScene(StoryScene.workshop(pixelFontFamily, art, idleSheet, visit,
                economy.passives(stageNumber), () -> { closeInteraction(); showPassives(); }, this::closeInteraction));
    }

    private void startDialogue() {
        setMode(RunMode.INTERACTION);
        var dialogue = new RiverDialogue(pixelFontFamily,story,page,stageNumber,this::closeInteraction);
        modalOverlay = centeredOverlay(dialogue);
        modalOverlay.setBackground(Background.fill(Color.rgb(5,10,20,.27)));
        StackPane.setAlignment(dialogue,Pos.BOTTOM_CENTER);
        StackPane.setMargin(dialogue,new Insets(0,0,34,0));
        uiLayer.getChildren().add(modalOverlay);
        GameUi.navigation(modalOverlay);
    }

    private void showBriefing() {
        if (floorTransfer != null || inBattle() || mode != RunMode.PLAYING) return;
        if (workshop) { showWorkshopStory(); return; }
        if (page == null) return;
        setMode(RunMode.INTERACTION);
        var panel = new StoryPanel(pixelFontFamily, stageNumber, river, page,
                story.question(stageNumber,page),story.reply(stageNumber,page),
                this::closeInteraction, () -> showPaper(0), story.papers().size(), () -> showGuide(false), () -> showGuide(true));
        modalOverlay = centeredOverlay(panel);
        uiLayer.getChildren().add(modalOverlay);
        GameUi.navigation(modalOverlay);
    }

    private void showGuide(boolean props) {
        var journal = modalOverlay;
        uiLayer.getChildren().remove(journal);
        Runnable back = () -> {
            uiLayer.getChildren().remove(modalOverlay);
            modalOverlay = journal;
            uiLayer.getChildren().add(journal);
            GameUi.focusFirst(journal);
        };
        var guide = props ? new PropGuidePanel(pixelFontFamily, stageNumber, story.props,
                MeadowStudyLayout.forRoom(gameMap.room(currentRoomId)), back, this::closeInteraction)
                : new BestiaryPanel(pixelFontFamily, stageNumber, back, this::closeInteraction);
        modalOverlay = centeredOverlay(guide);
        uiLayer.getChildren().add(modalOverlay);
        GameUi.navigation(modalOverlay);
    }

    private void showPaper(int index) {
        uiLayer.getChildren().remove(modalOverlay);
        var papers = story.papers();
        var paper = papers.get(index);
        var panel = new OverlayPanel(paper.title, pixelFontFamily);
        panel.line("手记   " + (index+1) + " / " + papers.size(),14,"#8EE9F6");
        panel.line(paper.text,16,"#FFE6A8");
        var actions = new ArrayList<PauseButton>();
        if (papers.size()>1) actions.add(overlayButton("下一张",Tier.BRASS,Decoration.NONE,
                () -> showPaper((index+1)%papers.size())));
        actions.add(overlayButton("回到手记",Tier.PRIMARY,Decoration.NONE, () -> {
            closeInteraction();
            showBriefing();
        }));
        showOverlay(panel,actions);
    }

    private void showEpilogue() {
        menuOverlay.setVisible(false);
        story.keep(MillStory.Paper.LAST);
        var panel = new EpiloguePanel(pixelFontFamily, story, () -> {
            uiLayer.getChildren().remove(modalOverlay);
            modalOverlay = null;
            menuOverlay.setVisible(true);
            GameUi.focusFirst(menuOverlay);
        });
        modalOverlay = centeredOverlay(panel);
        uiLayer.getChildren().add(modalOverlay);
        GameUi.navigation(modalOverlay);
    }

    private void revealMillersNote(Point2D at) {
        addFixture("rotor-note",at.getX(),at.getY(),MillStory.Paper.ORDER.title,
                MillStory.Paper.ORDER.text,Color.GOLD);
        noticeText.setText("五轴齐鸣 · 北边的轴座里滑出一张工单");
        noticeTime=3;
        GameSound.INTERACT.play();
    }

    private void addFixture(String id, double x, double y, String title, String description, Color color) {
        installFixture(id,x,y,title,description,color,null);
    }

    private void installFixture(String id, double x, double y, String title, String description, Color color, MillStory.Paper paper) {
        boolean portal = id.equals("传送门") || id.equals("homeExit") || id.equals("workshopExit");
        ImageView object = id.equals("cellar") ? StoryArt.cellarEntrance() :
                id.equals("能力选择") ? StoryArt.abilityMachine(economy.passives(stageNumber)) :
                paper != null ? art.paper(paper) : art.fixture(portal ? "传送门" : switch(id){
            case "trainingExit"->"传送门";case "trainingChest","拟态箱"->"宝箱";case "主题机"->"改枪老虎机";default->id;});
        Label caption = label(title, 12, "#E2EEF8", true);
        // World fixtures render at WORLD_ZOOM (2x), so 1px world border/shadow maps to the V3 2px grid.
        String plaqueBorder = id.equals("主题机") && color != null ? toHex(color) : "#365280";
        if (id.equals("主题机") && color != null) caption.setTextFill(color);
        caption.setStyle("-fx-background-color: rgba(8,17,27,.92); -fx-background-insets: 0; -fx-background-radius: 0; "
                + "-fx-border-color: " + plaqueBorder + "; -fx-border-width: 1; -fx-border-radius: 0; "
                + "-fx-padding: 1 4; -fx-effect: dropshadow(one-pass-box, #050A14, 0, 1, 1, 1);");
        double width = object.getFitWidth();
        boolean captionAbove = id.equals("商店");
        if (captionAbove) {
            caption.translateYProperty().bind(caption.heightProperty().negate().subtract(3));
        } else {
            caption.setTranslateY(object.getFitHeight() + 2);
        }
        caption.translateXProperty().bind(caption.widthProperty().multiply(-0.5).add(width / 2));
        Group fixture = new Group(object);
        if (id.equals("主题机") || workshop && id.equals("改枪老虎机")) {
            var stamp = new Canvas(42,22);
            var brush = stamp.getGraphicsContext2D();
            brush.setImageSmoothing(false);
            StoryArt.seal(brush,12,2,1,color);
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
        if(id.equals("主题机") || (workshop || training==null && currentRoomId==WorkshopTraining.Area.MACHINE.room.id()) && id.equals("改枪老虎机"))
            WorkshopPanel.circuit(fixture,width,object.getFitHeight(),weapons);
        settingsStore.visuals().lightFixture(fixture,id,width,object.getFitHeight(),
                id.equals("主题机") ? color : null);
        double top = y - object.getFitHeight() + (portal ? 0 : 6);
        boolean chest = id.equals("宝箱") || id.equals("首领宝箱") || id.equals("拟态箱");
        Label prompt = ChestInteractCue.createPrompt(INTERACT_HINT);
        prompt.setTranslateX(Math.round((width - ChestInteractCue.WIDTH) / 2.0));
        if (chest) {
            // Keep the hidden caption in captions so disguise/playthrough checks still read its label.
            caption.setVisible(false);
            caption.setManaged(false);
            prompt.setTranslateY(-20);
        } else if (captionAbove) {
            prompt.translateYProperty().bind(caption.translateYProperty().subtract(ChestInteractCue.HEIGHT + 1));
        } else {
            prompt.setTranslateY(-ChestInteractCue.HEIGHT);
        }
        // Keep both lines above the foliage, including the live readout on the practice target.
        Group captions = new Group(caption, prompt);
        captions.setMouseTransparent(true);
        // Tutorial fixtures use the larger guide marker for their interaction cue.
        if (id.equals("trainingChest") || id.equals("trainingExit")
                || (id.equals("改枪老虎机") && currentRoomId==WorkshopTraining.Area.MACHINE.room.id()))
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
            shots.trackPracticeHit(entity,()->plate,(amount,direction,critical)->{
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
        } else if (id.equals("miller") || id.equals("river-paper") || id.equals("能力选择")) {
            entity.setZIndex(depth(y));
            caption.setTextFill(Color.web("#FFE080"));
        } else if (id.equals("harvest-mark")) {
            addSolidShape(x-width/2+3,top+4,width-6,object.getFitHeight()-5,Color.TRANSPARENT);
            entity.setZIndex(depth(y));
        }
        interactables.add(new Fixture(id, x, y, title, description, object,entity,captionEntity,prompt,paper));
    }

    private void addFurnishing(String id, double x, double y) {
        ImageView object = art.fixture(id);
        addWorldNode(object, null, x, y, false).setZIndex(depth(y + object.getFitHeight() - 2));
        addWorldShape(x + 2, y + 8, object.getFitWidth() - 4, object.getFitHeight() - 10,
                Color.TRANSPARENT, false, EntityType.SOLID);
    }

    private void addMat(String id, int x, int y) {
        addWorldNode(art.fixture(id), null, x, y, false).setZIndex(1);
    }

    private void addResident(double x, double y, Rectangle2D walkingArea) {
        ImageView sprite = new ImageView();
        Entity body = addWorldNode(sprite, EntityType.RESIDENT, x, y, false);
        resident = new RoomResident(body, sprite, art, new Random(runSeed ^ activeFloor.hashCode()),
                x, y, walkingArea);
        if (walkingArea==null) {
            var prompt=interactionPrompt(11);
            var name=label("工坊老匠",12,"#FFE080",true);
            name.setStyle("-fx-background-color: rgba(12,24,34,.85); -fx-padding: 1 3;");
            var captions=new VBox(2,name,prompt);
            captions.setPrefWidth(90);
            captions.resize(90,45);
            captions.setAlignment(Pos.TOP_CENTER);
            captions.setMouseTransparent(true);
            var marker=addWorldNode(captions,null,x-33,y+10,false);
            marker.setZIndex(39000);
            interactables.add(new Fixture("master",x,y,"工坊老匠","",sprite,body,marker,prompt,null));
        }
    }

    private final List<Fixture> interactables = new ArrayList<>();
    private final javafx.scene.effect.ColorAdjust frostTint=new javafx.scene.effect.ColorAdjust(.40,-.4,.3,.1);
    private final javafx.scene.effect.ColorAdjust vineBindTint=new javafx.scene.effect.ColorAdjust(.28,.45,-.12,.05);

    private void attachPlayer() {
        bladePush.clear();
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
        javafx.scene.Group view = new javafx.scene.Group(dashTrail, playerSprite);
        equippedGun = new HeldWeapon();
        equippedGun.flashOpacityProperty().bind(settingsStore.visuals().flashProperty());
        equippedGun.setLighting(settingsStore.visuals());
        equip(weapons.equipped());
        reflect.release();
        reflect.aimAt(new Point2D(1,0));
        reflect.enterRoom(loop.floorId(stageNumber),currentRoomId);
        weapons.slot.enterRoom(loop.floorId(stageNumber),currentRoomId);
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
        player = entityBuilder().zIndex(depth(playerY)).at(playerX - PLAYER_FRAME_SIZE / 2, playerY - PLAYER_FRAME_SIZE * 0.625).type(EntityType.PLAYER)
                .view(view)
                .bbox(new HitBox(new Point2D(PLAYER_FRAME_SIZE / 2 - PLAYER_FOOT_WIDTH / 2.0,
                        PLAYER_FRAME_SIZE * 0.625 + PLAYER_FOOT_TOP),
                        BoundingShape.box(PLAYER_FOOT_WIDTH, PLAYER_FOOT_HEIGHT)))
                .with(new CollidableComponent(true)).buildAndAttach();
        sceneEntities.add(player);
        updatePose(false);
    }

    private void addSolidShape(double x, double y, double width, double height, Color color) {
        addWorldShape(x, y, width, height, color, false, EntityType.SOLID);
    }

    private void addWorldShape(double x, double y, double width, double height, Color color, boolean rounded, EntityType type) {
        Rectangle shape = new Rectangle(width, height, color);
        if (rounded) { shape.setArcWidth(5); shape.setArcHeight(5); }
        if (type == EntityType.SOLID) solidBounds.add(new SolidBounds(x, y, width, height));
        addWorldNode(shape, type, x, y, type == EntityType.SOLID);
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

    private Entity addWorldNode(Node node, EntityType type, double x, double y, boolean useBounds) {
        var builder = entityBuilder().at(x, y).view(node);
        if (type != null) builder.type(type);
        if (useBounds) builder.bbox(new HitBox(BoundingShape.box(node.getLayoutBounds().getWidth(),
                node.getLayoutBounds().getHeight()))).with(new CollidableComponent(true));
        Entity entity = builder.buildAndAttach();
        sceneEntities.add(entity);
        return entity;
    }

    private void showHud() {
        combatVitals = new CombatVitalsHud(pixelFontFamily, settingsStore.visuals());
        combatLoadout = new CombatLoadoutHud(pixelFontFamily, art);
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
            ferryHint = hudCapsule(15, "#F3DE9E", "#58E6FF");
            ferryPrompt = interactionPrompt(14);
            ferryPrompt.managedProperty().bind(ferryPrompt.visibleProperty());
            notices.getChildren().addAll(ferryHint, ferryPrompt);
        }
        mapExpanded = false;
        battleSlotHud = new BattleSlotHud(pixelFontFamily, getAppWidth(), getAppHeight());
        combatHud = new CombatHudLayout(getAppWidth(), getAppHeight(), combatVitals, combatLoadout,
                miniMap, combatNavigation.wallet(), combatModHint, notices, battleSlotHud);
        switchPrompt = new SwitchPrompt(pixelFontFamily);
        combatHud.getChildren().add(switchPrompt);
        uiLayer.getChildren().add(combatHud);
        if (boss != null) boss.aimEnergyTrailAt(combatLoadout.energyAnchor());
        updateCombatHud(0);
    }

    private Label hudCapsule(double size, String color, String accent) {
        Label text = label("", size, color, true);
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

    private void updateCombatHud(double dt) {
        if (combatHud == null) return;
        hudClock += dt;
        bountyNoticeTime=Math.max(0,bountyNoticeTime-dt);
        if (bountyText!=null) {
            if (activeBounty!=null) {
                String status = activeBounty.status();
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

    private String floorCaption() {
        return activeFloor.equals("654184 角色之家") ? "角色之家" : activeFloor;
    }

    private void drawRoomMap() {
        if (combatNavigation == null) return;
        var visuals = settingsStore.visuals();
        combatNavigation.drawMap(training==null ? floorCaption() : "", gameMap, exploration, currentRoomId,
                developer.showFullMap, mapExpanded, inBattle(), hudClock, visuals.get(VisualOptions.Channel.LIGHT));
    }

    private void toggleMap() {
        if (combatHud == null || gameMap == null || inBattle()) return;
        GameSound.MENU.play();
        mapExpanded = !mapExpanded;
        setMode(mapExpanded ? RunMode.MAP : RunMode.PLAYING);
        combatHud.expandMap(mapExpanded);
        if (shots != null) shots.feedback.setVisible(!mapExpanded);
        drawRoomMap();
    }

    private static String toHex(Color color) {
        return String.format("#%02X%02X%02X",
                (int) Math.round(color.getRed() * 255),
                (int) Math.round(color.getGreen() * 255),
                (int) Math.round(color.getBlue() * 255));
    }

    private Label interactionPrompt(int size) {
        Label prompt = label(INTERACT_HINT, size, "#FFE080", true);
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
                    case "trainingChest", "trainingExit" -> 43;
                    case "harvest-mark", "river-paper", "cellar" -> 51;
                    case "miller" -> 66;
                    case "master" -> 58;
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

    private void updateInteractionHints(double dt) {
        InteractionTarget target = interactionTarget();
        for (Fixture fixture : interactables) {
            fadePrompt(fixture.prompt(), fixture == target.fixture(), dt);
            if (fixture.prompt().isVisible()) ChestInteractCue.update(fixture.prompt(), poseClock);
        }
        if (ferryHint == null) return;
        var status = target.ferryStatus();
        fadePrompt(ferryPrompt, status.actionable(), dt);
        if (status != MeadowFerry.Status.NONE) ferryHint.setText(status.caption);
        ferryHint.setVisible((status != MeadowFerry.Status.NONE || ferryPrompt.isVisible()) && hasText(ferryHint));
        ferryHint.setOpacity(status == MeadowFerry.Status.NONE ? ferryPrompt.getOpacity() : 1);
    }

    private static void fadePrompt(Label prompt, boolean active, double dt) {
        double opacity = Math.clamp(prompt.getOpacity() + (active ? dt / .12 : -dt / .24), 0, 1);
        prompt.setOpacity(opacity);
        prompt.setVisible(opacity > 0);
    }

    private void tryInteract() {
        if (weapons.slot.spinning()) return;
        if (mode == RunMode.INTERACTION && modalOverlay != null) {
            var content = modalOverlay.getChildren().getFirst();
            if (content instanceof RiverDialogue dialogue) dialogue.advance();
            else if (content instanceof StoryScene scene) scene.advance();
            return;
        }
        if (training!=null && training.readyForFight() && mode==RunMode.PLAYING
                && floorTransfer==null) {
            showTrainingFightBriefing();
            return;
        }
        var target = interactionTarget();
        if (target.ferryStatus().actionable()) {
            if (studyFerries.get(currentRoomId).interact(playerX, playerY)) GameSound.FERRY_LEVER.play();
            return;
        }
        Fixture closest = target.fixture();
        if (closest == null) return;
        switch (closest.id()) {
            case "宝箱", "首领宝箱" -> {
                GameSound.INTERACT.play();
                art.showOpenedChest(closest.sprite());
                boolean first = openedChests.add(closest.sprite());
                if(first) {
                    GameSound.CHEST.play();chestsTaken++;
                    // Frame centre is 40 source pixels above the emitter. Place the coins at the lid seam.
                    chestEffects.play("pickups/chest-open",closest.x(),closest.y()-28,72,3.7);
                }
                var kind=gameMap.room(currentRoomId).kind();
                var chest=economy.chest(stageNumber,currentRoomId,kind==RoomKind.ELITE?RunEconomy.ChestKind.ELITE:
                        kind==RoomKind.EXIT?RunEconomy.ChestKind.BOSS:RunEconomy.ChestKind.NORMAL);
                panel(EconomyPanel.chest(economy,chest,this::refreshStats,this::closeInteraction,pixelFontFamily));
                if (first) {
                    chestPanelDelay=.35;
                    modalOverlay.setVisible(false);
                }
                refreshStats();
            }
            case "homeExit" -> transferTo("安全工坊", this::showWorkshop);
            case "workshopExit" -> {
                if (loop.isOpening(stageNumber)) { trainingMenu(); break; }
                requestWorkshopDeparture();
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
            case "trainingExit" -> leaveTraining(true);
            case "改枪老虎机","主题机" -> {
                GameSound.INTERACT.play();
                boolean practice=training!=null && training.area==WorkshopTraining.Area.MACHINE;
                if (practice && training.step==WorkshopTraining.Step.MACHINE && machine.prizes().isEmpty()) tickets=1;
                var slot=workshop || practice ? machine : themeMachines.get(currentRoomId);
                panel(WorkshopPanel.create(slot,weapons,()->tickets,()->tickets--,()->{
                    refreshStats();
                    var group=(Group)closest.entity().getViewComponent().getChildren().getFirst();
                    WorkshopPanel.circuit(group,closest.sprite().getFitWidth(),closest.sprite().getFitHeight(),weapons);
                    if (practice && training.step==WorkshopTraining.Step.MACHINE
                            && java.util.Arrays.stream(WeaponMod.Slot.values()).anyMatch(part->weapons.installed(part)!=null)) {
                        training.passage("改件已安装");
                        refreshTrainingGuide();
                    }
                },this::closeInteraction,pixelFontFamily,settingsStore.visuals()));
            }
            case "能力选择" -> {
                if (economy.passivePending(stageNumber)) showPassives();
                else showInteraction("能力老虎机","转轮停了。这回的能力你已经选过了。","#FFE6A8","收好");
            }
            case "event-altar", "event-trial", "event-forge" -> openEventRoom(EventRoom.Type.fromFixtureId(closest.id()));
            case "拟态箱" -> startMimic(closest);
            case "home-note" -> showInteraction(closest.title(),closest.description(),"#FFE6A8","收好");
            case "试射靶" -> showInteraction(closest.title(), closest.description());
            case "miller" -> startDialogue();
            case "master" -> showWorkshopStory();
            case "harvest-mark" -> readPaper(MillStory.Paper.PACKING);
            case "rotor-note" -> readPaper(MillStory.Paper.ORDER);
            case "river-paper" -> readPaper(closest.paper());
            case "商店" -> {
                GameSound.INTERACT.play();
                panel(EconomyPanel.shop(economy,economy.shop(stageNumber,currentRoomId),this::refreshStats,this::closeInteraction,pixelFontFamily));
            }
            case "cellar" -> {
                if (!loop.canRepeat(stageNumber, bossDefeated)) return;
                showStoryScene(StoryScene.crossing(pixelFontFamily,stageNumber,story.crossing(stageNumber),
                        "磨坊地窖", () -> {
                            if (mode != RunMode.INTERACTION) return;
                            closeInteraction();
                            advanceStage();
                        }, this::closeInteraction, () -> transferTo("运粮河 " + CampaignLoop.SECOND.label(1), this::startSecondLoop)));
            }
            case "传送门" -> showExitPortal();
            default -> showInteraction(closest.title(), closest.description());
        }
    }

    private void refreshStats() {equip(weapons.equipped());updateCombatHud(0);}
    private void panel(VBox content) {
        setMode(RunMode.INTERACTION);
        modalOverlay=centeredOverlay(content);
        uiLayer.getChildren().add(modalOverlay);
        if (EconomyPanel.SHOP_ID.equals(content.getId())) GameUi.focusFirst(modalOverlay);
        else if (!WorkshopPanel.ID.equals(content.getId())) GameUi.navigation(modalOverlay);
    }
    private void showPassives() {
        panel(EconomyPanel.passives(economy,stageNumber,loop.label(stageNumber),()->{
            refreshStats();
            if (tutorialCue!=null) {
                uiLayer.getChildren().remove(tutorialCue);
                tutorialCue=null;
            }
            for (var f:interactables) if (f.id().equals("能力选择")) f.sprite().setOpacity(.5);
        },this::closeInteraction,pixelFontFamily));
    }
    private void placeRewardChest(int roomId, Point2D preferred,String title,String description) {
        RoomNode room = gameMap.room(roomId);
        ArenaGrid arena = new ArenaGrid(room,solidBounds);
        Point2D site = arena.rewardSite(preferred,new Point2D(playerX,playerY));
        String chestId = room.kind()==RoomKind.EXIT && bossDefeated ? "首领宝箱" : "宝箱";
        addFixture(chestId,site.getX(),site.getY(),title,description,Color.GOLD);
    }

    private void startMimic(Fixture fixture) {
        startMimic(fixture,new MimicRevealState(),0);
    }

    private void startMimic(Fixture fixture,MimicRevealState reveal,double openingDamage) {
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
        sceneEntities.stream().filter(e->e.getType()==EntityType.SOLID && e.getX()==box.x() && e.getY()==box.y())
                .findFirst().ifPresent(combatWorld::remove);
        var room=gameMap.room(currentRoomId);
        battleDoors.close(room);
        economy.beginBattle();
        var open=art.fixture("宝箱");art.showOpenedChest(open);
        mimic=new MimicFight(new Point2D(fixture.x(),fixture.y()),stageNumber,open,new ArenaGrid(room,solidBounds),
                shots,combatWorld,fixture.entity(),reveal,openingDamage,()->{
            var defeated=mimic;
            var at=defeated.feet();
            int coins=defeated.rewardCoins();
            mimic=null;economy.enemyDefeated();shots.enemyDefeated(at,false);
            if (training==null) weapons.slot.kill(vitals.health(),vitals.shield(),false);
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

    private void showExitPortal() {
        boolean finalStage = stageNumber == CampaignLoop.LAST_STAGE;
        if (finalStage && !bossDefeated) return;
        if (loop == CampaignLoop.FIRST) {
            String next = CampaignLoop.workshopBefore(stageNumber+1) ? "安全工坊" : "运粮河 " + loop.label(stageNumber+1);
            showStoryScene(StoryScene.crossing(pixelFontFamily,stageNumber,story.crossing(stageNumber),next,
                    () -> transferTo(next,this::advanceStage),this::closeInteraction,null));
            return;
        }
        setMode(RunMode.INTERACTION);
        String next = loop.destinationAfter(stageNumber);
        var portal = new OverlayPanel(finalStage ? "草坪通关" : "出口传送门", pixelFontFamily);
        portal.line(finalStage ? "凯旋回家，查看本局战报" : "前往 " + next, 20, "#E2EEF8");
        var actions = new ArrayList<PauseButton>();
        actions.add(overlayButton(finalStage ? "凯旋回家" : "确认传送", Tier.PRIMARY, Decoration.NONE,
                () -> transferTo(next, this::advanceStage)));
        portal.line("传送奖励  ·  改枪券 +1", 16, "#58E6FF");
        actions.add(overlayButton("继续探索", Tier.STANDARD, Decoration.ESC, this::closeInteraction));
        showOverlay(portal, actions);
    }

    private void requestWorkshopDeparture() {
        if (!economy.passivePending(stageNumber)) {
            leaveWorkshop();
            return;
        }
        setMode(RunMode.INTERACTION);
        var departure = new OverlayPanel("离开工坊", pixelFontFamily);
        departure.line("能力老虎机还亮着。现在离开，就错过这次选择了。", 18, "#FFE080");
        showOverlay(departure, List.of(
                overlayButton("选择能力", Tier.PRIMARY, Decoration.NONE, ()->{closeInteraction();showPassives();}),
                overlayButton("直接离开", Tier.STANDARD, Decoration.NONE, this::leaveWorkshop),
                overlayButton("留下", Tier.STANDARD, Decoration.ESC, this::closeInteraction)));
    }

    private void leaveWorkshop() {
        transferTo("运粮河 " + loop.label(stageNumber), this::startCampaignStage);
    }

    private void transferTo(String destination, Runnable loadFloor) {
        if (floorTransfer != null) return;
        Point2D departure = transferAnchor(true);
        if (mode == RunMode.INTERACTION) uiLayer.getChildren().remove(modalOverlay);
        setMode(RunMode.TRANSFER);
        GameSound.TELEPORT.play();
        floorTransfer = new FloorTransfer(transferArt, destination, departure, settingsStore.visuals(), () -> {
            loadFloor.run();
            floorTransfer.arriveAt(transferAnchor(false));
            arrivalMode = mode;
            mode = RunMode.TRANSFER;
        });
        transferLayer.getChildren().add(floorTransfer.view);
        floorTransfer.view.requestFocus();
    }

    private Point2D transferAnchor(boolean departing) {
        if (player == null || mode == RunMode.TITLE || mode == RunMode.DEFEAT)
            return new Point2D(getAppWidth() / 2.0, getAppHeight() / 2.0);

        double x = playerX, y = playerY;
        if (departing && (mode == RunMode.PLAYING || mode == RunMode.INTERACTION)) {
            // By the time the player confirms, the modal has disabled interactionTarget().
            for (Fixture fixture : interactables) {
                boolean portal = switch (fixture.id()) {
                    case "homeExit", "workshopExit", "trainingExit", "传送门" -> true;
                    default -> false;
                };
                if (portal && Math.hypot(fixture.x() - playerX, fixture.y() - playerY) < 84) {
                    x = fixture.x();
                    y = fixture.entity().getY() + fixture.sprite().getFitHeight() / 2;
                    break;
                }
            }
        }
        var viewport = getGameScene().getViewport();
        return new Point2D((x - viewport.getX()) * viewport.getZoom(),
                           (y - viewport.getY()) * viewport.getZoom());
    }

    private void startSecondLoop() {
        if (!loop.canRepeat(stageNumber, bossDefeated)) return;
        tickets++;
        vitals.recoverForSecondLoop();
        weapons.refill();
        loop = CampaignLoop.SECOND;
        stageNumber = 1;
        startCampaignStage();
    }

    private void advanceStage() {
        tickets++;
        if(stageNumber==CampaignLoop.LAST_STAGE) {
            result(true);
            return;
        }
        stageNumber++;
        if(CampaignLoop.workshopBefore(stageNumber)) showWorkshop();
        else startCampaignStage();
    }

    private void result(boolean won) {
        (won ? GameSound.VICTORY : GameSound.DEFEAT).play();
        setMode(RunMode.DEFEAT);
        var summary = new OverlayPanel(loop.settlementTitle(won), pixelFontFamily, 520);
        int half = summary.halfButtonWidth();
        lastReportText = buildRunReport(won);
        if (dailyRun) summary.line(DailyChallenge.label(dailyDate) + "  \u00b7  \u79cd\u5b50 " + runSeed, 15, "#FFE080");
        summary.line(loop.label(stageNumber) + "  \u00b7  \u7528\u65f6 " + formatDuration(runElapsed)
                + "  \u00b7  \u6e05\u623f " + clearedRooms, 16, "#E2EEF8");
        summary.line("\u5f39\u53cd " + parryCount + "\uff08\u5b8c\u7f8e " + perfectParryCount
                + "\uff09  \u00b7  \u673a\u5173\u51fb\u6740 " + trapKills, 15, "#B8E6D0");
        summary.line("\u5f00\u7bb1 " + chestsTaken + "  \u00b7  \u91d1\u5e01 " + vitals.coins(), 16, "#FFE080");
        String equipment = weapons.loadoutText();
        if (!equipment.isEmpty()) {
            summary.separator();
            summary.line(equipment, 14, "#BADAF8");
        }
        summary.passives(economy.passiveNames());
        if (won) {
            summary.separator();
            summary.line("阿禾还在铁门后面。地窖里的铁盖响了三声。", 16, "#FFE080");
            summary.button(overlayButton("展开饼纸", Tier.BRASS, summary.buttonWidth(), Decoration.NONE, this::showEpilogue));
        }
        var copy = overlayButton("\u590d\u5236\u6218\u62a5", Tier.STANDARD, half, 44, Decoration.NONE, this::copyRunReport);
        var export = overlayButton("\u5bfc\u51fa\u6218\u62a5", Tier.STANDARD, half, 44, Decoration.NONE, this::exportRunReport);
        var retry = overlayButton("\u91cd\u8bd5", Tier.PRIMARY, half, 44, Decoration.NONE, this::restartCurrentRun);
        var title = overlayButton("\u8fd4\u56de\u6807\u9898", Tier.STANDARD, half, 44, Decoration.ESC, this::showTitle);
        summary.buttonRow(List.of(copy, export));
        summary.buttonRow(List.of(retry, title));
        summary.finish();
        showOverlay(summary);
        if (won && !dailyRun && loop == CampaignLoop.FIRST) showEpilogue();
    }

    private String buildRunReport(boolean won) {
        StringBuilder report = new StringBuilder("Chambyrinth \u672c\u5730\u6218\u62a5\n");
        if (dailyRun) report.append("\u65e5\u671f\uff1a").append(dailyDate).append('\n');
        report.append("\u6a21\u5f0f\uff1a").append(dailyRun ? "\u6bcf\u65e5\u6311\u6218" : "\u666e\u901a");
        if (loop == CampaignLoop.SECOND) report.append(" \u00b7 \u4e8c\u5468\u76ee");
        report.append('\n');
        report.append("\u79cd\u5b50\uff1a").append(runSeed).append("\n")
                .append("关卡：").append(loop.label(stageNumber)).append("\n")
                .append("\u7ed3\u679c\uff1a").append(won ? "\u901a\u5173" : "\u5931\u8d25").append("\n")
                .append("\u7528\u65f6\uff1a").append(formatDuration(runElapsed)).append("\n")
                .append("\u67aa\u68b0\uff1a").append(weapons.equipped().displayName).append("\n")
                .append("\u6d41\u6d3e\uff1a").append(archetypeText()).append("\n")
                .append("\u914d\u4ef6\uff1a").append(weapons.loadoutText()).append("\n")
                .append("\u80fd\u529b\uff1a").append(economy.passiveText()).append("\n")
                .append("\u5f39\u53cd\uff1a\u666e\u901a ").append(parryCount - perfectParryCount)
                .append(" / \u5b8c\u7f8e ").append(perfectParryCount).append("\n")
                .append("\u673a\u5173\u51fb\u6740\uff1a").append(trapKills).append("\n")
                .append("\u6e05\u623f\uff1a").append(clearedRooms).append("\n")
                .append("\u5f00\u7bb1\uff1a").append(chestsTaken).append("\n")
                .append("\u91d1\u5e01\uff1a").append(vitals.coins());
        return report.toString();
    }

    private String archetypeText() {
        var themes = economy.resonances().stream().map(theme -> theme.name).toList();
        if (!themes.isEmpty()) return String.join(" \u00b7 ", themes);
        String passive = economy.passiveText();
        return passive.isEmpty() ? "\u672a\u5f62\u6210" : passive;
    }

    private static String formatDuration(double seconds) {
        long total = Math.max(0, Math.round(seconds));
        return String.format("%d:%02d", total / 60, total % 60);
    }

    private void copyRunReport() {
        var content = new ClipboardContent();
        content.putString(lastReportText);
        Clipboard.getSystemClipboard().setContent(content);
        noticeText.setText("\u6218\u62a5\u5df2\u590d\u5236");
        noticeTime = 1.5;
    }

    private void exportRunReport() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("\u5bfc\u51fa\u672c\u5730\u6218\u62a5");
        chooser.setInitialFileName("chambyrinth-report-" + (dailyRun ? dailyDate : LocalDate.now()) + ".txt");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("\u6587\u672c\u6587\u4ef6", "*.txt"));
        var file = chooser.showSaveDialog(getPrimaryStage());
        if (file == null) return;
        try {
            Files.writeString(file.toPath(), lastReportText, StandardCharsets.UTF_8);
            noticeText.setText("\u6218\u62a5\u5df2\u5bfc\u51fa");
            noticeTime = 1.5;
        } catch (IOException ex) {
            noticeText.setText("\u5bfc\u51fa\u5931\u8d25");
            noticeTime = 1.5;
        }
    }
    private boolean bossMusicActive() {
        return bossIntroduction!=null || boss!=null && !bossDefeated && (boss.active() || boss.finished());
    }
    private boolean inBattle() {
        return mimic!=null || battle!=null && battle.locked() || bossMusicActive();
    }

    private boolean bossFloor() { return stageNumber == 3 || stageNumber == 5; }

    private void startBoss(RoomNode room) {
        if(boss!=null) return;
        Point2D center=new Point2D(room.centerX()*16,room.centerY()*16);
        Runnable victory = () -> {
            if(vitals.health()==0 || bossDefeated) return;
            economy.bossDefeated();
            weapons.slot.kill(vitals.health(),vitals.shield(),false);
            shots.enemyDefeated(center,false);
            shots.clearPellets();
            bossDefeated=true;economy.clearBattle();clearedRooms++;
            uiLayer.getChildren().remove(bossHud);
            placeRewardChest(room.id(), center.add(48,32),"首领宝箱","草坪战利品");
            battleDoors.open();
            if (loop == CampaignLoop.SECOND) {
                addFixture("传送门",center.getX(),center.getY(),"草坪出口",
                        stageNumber == 3 ? "领取奖励后继续" : "领取奖励并结束探险",Color.AQUAMARINE);
            } else if (stageNumber==5) {
                addFixture("cellar",center.getX(),center.getY(),"磨坊地窖","沿石阶下去",Color.AQUAMARINE);
            } else {
                addFixture("传送门",center.getX(),center.getY(),"去上游","领取奖励后继续",Color.AQUAMARINE);
            }
            if (loop == CampaignLoop.FIRST) {
                placePaper(center.add(-84,36), stageNumber == 3 ? MillStory.Paper.BRAKE : MillStory.Paper.LAST);
                noticeText.setText(stageNumber == 3 ? "磨偶停了，一块红布从轴心掉了出来。" : "水退了。灯下压着阿禾的信。");
                noticeTime = 4;
            }
            if (stageNumber == 5) music.silenceAfterBoss();
            else updateMusic();
        };
        boss = stageNumber == 3 ? new MillBattle(center,shots,combatWorld,victory)
                : new SlimeBattle(center,shots,combatWorld,victory);
        bossHud=boss.hud(pixelFontFamily);
        bossHud.relocate((getAppWidth() - SlimeBattle.HUD_WIDTH) / 2.0, 10);
        uiLayer.getChildren().add(bossHud);
    }

    private void beginBossIntroduction(RoomNode room) {
        if(boss==null || boss.active() || bossIntroduction!=null || bossDefeated) return;
        battleDoors.close(room);
        GameSound.GATE.play();
        economy.beginBattle();
        triggerHeld=false;
        reflect.release();
        updateShieldView();
        bossIntroduction=new SlimeIntroduction(pixelFontFamily,stageNumber == 3,()->{
            uiLayer.getChildren().remove(bossIntroduction.view());
            bossIntroduction=null;
            if(vitals.health()>0 && !bossDefeated && boss!=null) boss.activate();
            updateMusic();
        });
        bossIntroduction.view().setPrefSize(getAppWidth(),getAppHeight());
        uiLayer.getChildren().add(bossIntroduction.view());
        bossIntroduction.play();
        updateMusic();
    }

    private void checkRoomTransition() {
        if (gameMap == null || currentRoomId < 0) return;
        // playerX/Y locate the feet, not the center of the sprite.
        Point2D playerCenter = new Point2D(playerX, playerY);
        for (int neighborId : gameMap.adjacency().get(currentRoomId)) {
            RoomNode room = gameMap.room(currentRoomId);
            RoomNode next = gameMap.room(neighborId);
            if (RoomEntryTrigger.entered(room, next, playerCenter)) {
                currentRoomId = neighborId;
                reflect.release();
                reflect.enterRoom(loop.floorId(stageNumber),neighborId);
                weapons.slot.enterRoom(loop.floorId(stageNumber),neighborId);
                weapons.combos.reset();
                parryFeedback.clear();
                exploration.enter(neighborId);
                if(boss!=null && next.kind()==RoomKind.EXIT && !bossDefeated) beginBossIntroduction(next);
                if (battle!=null) {
                    battle.enter(neighborId,new Point2D(playerX,playerY));
                    if(battle.locked()) {
                        GameSound.GATE.play();economy.beginBattle();
                        activeBounty=roomBounties.get(neighborId);
                        if (activeBounty!=null) {
                            activeBounty.start();
                            bountyText.setText(activeBounty.description());
                            bountyNoticeTime=0;
                        }
                    }
                }
                var layout = MeadowStudyLayout.forRoom(next);
                if (ROOM_STUDY && layout!=null) studyCheckpoint = layout;
                activeFloor = loop.label(stageNumber)+"  ·  " + (layout==null ? roomName(next.kind()) : layout.title);
                drawRoomMap();
                return;
            }
        }
    }

    private void showInteraction(String title, String body) { showInteraction(title, body, "#E2EEF8", "关闭", 14); }

    private void showInteraction(String title, String body, String accent, String closeText) {
        showInteraction(title, body, accent, closeText, 18);
    }

    private void showInteraction(String title, String body, String accent, String closeText, int size) {
        setMode(RunMode.INTERACTION);
        var panel = new OverlayPanel(title, pixelFontFamily);
        interactionTitle = panel.heading;
        interactionBody = panel.line(body, size, accent);
        interactionClose = pauseButton(closeText, Tier.PRIMARY, 216, 42, Decoration.ESC, this::closeInteraction);
        showOverlay(panel, List.of(interactionClose));
    }

    private void openEventRoom(EventRoom.Type type) {
        EventRoom event=eventRooms.get(currentRoomId);
        if(event==null || event.type!=type) {
            showInteraction(type.title,"这个事件房当前不可用。","#E2EEF8","关闭");
            return;
        }
        if(event.used()) {
            showInteraction(type.title,"这里已经完成了事件。","#A9B7C6","关闭");
            return;
        }
        if (type == EventRoom.Type.FORGE) {
            showEventForge(event, null, 0);
            return;
        }
        setMode(RunMode.INTERACTION);
        var panel = new OverlayPanel(type.title, pixelFontFamily, 520);
        int full = panel.buttonWidth();
        switch (type) {
            case ALTAR -> {
                var offers = event.altarOffers(weapons);
                panel.line("最大生命 -1  ·  顶级改件优先装入空槽，否则放入背包", 14, "#FF7B92");
                if (vitals.maxHealth() <= 1) {
                    panel.line("最大生命仅剩 1 点，无法献祭", 14, "#A9B7C6");
                } else if (offers.isEmpty()) {
                    panel.line("当前无可选顶级改件", 14, "#A9B7C6");
                } else {
                    var preview = new LinkedHashMap<PauseButton, WeaponMod>();
                    for (var mod : offers) {
                        var choice = overlayButton(mod.name + "  ·  " + mod.theme.name + "流派",
                                Tier.PRIMARY, full, Decoration.NONE, () -> claimAltar(event, mod));
                        choice.setAccessibleText("献祭最大生命 1 点，换取" + mod.name);
                        choice.setAccessibleHelp(mod.name + "\n" + economy.partDetails(mod));
                        preview.put(choice, mod);
                        panel.button(choice);
                    }
                    panel.partPreview(preview, mod -> mod.descriptionFor(weapons.compatibleProfile(mod)));
                }
            }
            case TRIAL -> {
                panel.line("%d 秒内击败 %d 只精英  →  改枪券 +%d".formatted(
                        EventRoom.TRIAL_SECONDS, EventRoom.TRIAL_ELITES, EventRoom.TRIAL_TICKETS), 16, "#FFE080");
                panel.line("敲钟后封锁房间，超时仍需清场才能离开", 14, "#FF7B92");
                var start = overlayButton("敲钟开始试炼", Tier.PRIMARY, full, Decoration.NONE, () -> startEventTrial(event));
                start.setAccessibleText("敲钟开始精英试炼");
                start.setAccessibleHelp("%d 秒内击败 %d 只精英可获 %d 张改枪券，超时仍需清场。".formatted(
                        EventRoom.TRIAL_SECONDS, EventRoom.TRIAL_ELITES, EventRoom.TRIAL_TICKETS));
                panel.button(start);
            }
            case FORGE -> throw new IllegalStateException("Opened through the forge picker");
        }
        var leave = overlayButton("离开", Tier.STANDARD, full, Decoration.ESC, this::closeInteraction);
        leave.setAccessibleText("离开" + type.title);
        panel.button(leave);
        panel.finish();
        showOverlay(panel);
    }

    private void claimAltar(EventRoom event,WeaponMod mod) {
        if (!event.claimAltar(weapons, vitals, mod)) { closeInteraction(); return; }
        GameSound.EVENT_ALTAR.play();
        closeInteraction();
        noticeText.setText(altarNotice(mod, event.altarTarget()));
        noticeTime = 5;
        refreshLoadout();
    }

    static String altarNotice(WeaponMod mod, WeaponState.Profile target) {
        String destination = target == null ? "已放入背包" : "已自动装配至 " + target.displayName;
        String headline = "旧炉祭坛  ·  " + mod.name + " " + destination + "  ·  最大生命 -1";
        return target == null ? headline + "\n非战斗时可在暂停页「已安装配件」替换" : headline;
    }

    private void startEventTrial(EventRoom event) {
        if (!event.used() && battle != null
                && battle.startEventTrial(currentRoomId, new Point2D(playerX,playerY))) {
            GameSound.EVENT_TRIAL_BELL.play();
            economy.beginBattle();
        }
        closeInteraction();
    }

    private void showEventForge(EventRoom event, WeaponMod first, int page) {
        setMode(RunMode.INTERACTION);
        var choices = event.forgeMaterials(weapons, first);
        var panel = new OverlayPanel(event.type.title, pixelFontFamily, 520);
        int full = panel.buttonWidth();
        int half = panel.halfButtonWidth();
        int pageSize = 4;
        int pages = Math.max(1, (choices.size() + pageSize - 1) / pageSize);
        String stepLine = first == null ? "选择第 1 件库存改件（不耗已装备）" : "已选 " + first.name + "  ·  选择第 2 件";
        if (pages > 1) stepLine += "  ·  %d/%d".formatted(page + 1, pages);
        panel.line(stepLine, 14, "#91E7CC");
        if (choices.isEmpty()) panel.line("库存中无可重铸为更高品质的组合", 14, "#A9B7C6");
        var preview = new LinkedHashMap<PauseButton, WeaponMod>();
        for (var mod : choices.stream().skip((long) page * pageSize).limit(pageSize).toList()) {
            int count = weapons.reserveCount(mod) - (first == mod ? 1 : 0);
            var choice = overlayButton(mod.name + "  ×" + count + "  ·  " + mod.quality.label,
                    Tier.STANDARD, full, Decoration.NONE, () -> {
                        if (first == null) showEventForge(event, mod, 0);
                        else confirmEventForge(event, event.forgeOffer(weapons, first, mod), page);
                    });
            choice.setAccessibleText((first == null ? "选择第 1 件材料 " : "选择第 2 件材料 ")
                    + mod.name + "，可用 " + count + " 件，" + mod.quality.label);
            choice.setAccessibleHelp(mod.name + "\n" + economy.partDetails(mod));
            preview.put(choice, mod);
            panel.button(choice);
        }
        if (!preview.isEmpty()) {
            panel.partPreview(preview, mod -> mod.descriptionFor(weapons.compatibleProfile(mod)));
        }
        if (pages > 1) {
            var prev = overlayButton("上一页", Tier.STANDARD, half, 44, Decoration.NONE,
                    () -> showEventForge(event, first, page - 1));
            prev.setAccessibleText("上一页材料列表");
            if (page == 0) {
                prev.setDisable(true);
                prev.setAccessibleHelp("已在第一页");
            }
            var next = overlayButton("下一页", Tier.STANDARD, half, 44, Decoration.NONE,
                    () -> showEventForge(event, first, page + 1));
            next.setAccessibleText("下一页材料列表");
            if (page + 1 >= pages) {
                next.setDisable(true);
                next.setAccessibleHelp("已在最后一页");
            }
            panel.buttonRow(List.of(prev, next));
        }
        if (first != null) {
            var reselect = overlayButton("重选第一件", Tier.STANDARD, half, 44, Decoration.NONE,
                    () -> showEventForge(event, null, 0));
            reselect.setAccessibleText("返回重选第一件材料");
            var leave = overlayButton("离开", Tier.STANDARD, half, 44, Decoration.ESC, this::closeInteraction);
            leave.setAccessibleText("离开" + event.type.title);
            panel.buttonRow(List.of(reselect, leave));
        } else {
            var leave = overlayButton("离开", Tier.STANDARD, full, 44, Decoration.ESC, this::closeInteraction);
            leave.setAccessibleText("离开" + event.type.title);
            panel.button(leave);
        }
        panel.finish();
        showOverlay(panel);
    }

    private void confirmEventForge(EventRoom event, EventRoom.ForgeOffer offer, int page) {
        if (offer == null) { showEventForge(event, null, 0); return; }
        var panel = new OverlayPanel(event.type.title, pixelFontFamily, 520);
        int full = panel.buttonWidth();
        int half = panel.halfButtonWidth();
        panel.line("消耗库存  ·  " + offer.first().name + " + " + offer.second().name, 14, "#FF7B92");
        panel.line("重铸获得  →  " + offer.result().name + "（入库）", 15, "#91E7CC");
        var confirm = overlayButton("确认重铸", Tier.PRIMARY, full, Decoration.NONE, () -> forgeEvent(event, offer));
        confirm.setAccessibleText("确认消耗 " + offer.first().name + " 与 " + offer.second().name
                + "，重铸获得 " + offer.result().name);
        confirm.setAccessibleHelp(offer.result().name + "\n" + economy.partDetails(offer.result()));
        var preview = new LinkedHashMap<PauseButton, WeaponMod>();
        preview.put(confirm, offer.result());
        panel.partPreview(preview, mod -> mod.descriptionFor(weapons.compatibleProfile(mod)));
        panel.button(confirm);
        var reselect = overlayButton("重选第二件", Tier.STANDARD, half, 44, Decoration.NONE,
                () -> showEventForge(event, offer.first(), page));
        reselect.setAccessibleText("返回重选第二件材料");
        var leave = overlayButton("离开", Tier.STANDARD, half, 44, Decoration.ESC, this::closeInteraction);
        leave.setAccessibleText("取消重铸并离开" + event.type.title);
        panel.buttonRow(List.of(reselect, leave));
        panel.finish();
        showOverlay(panel);
    }

    private void forgeEvent(EventRoom event,EventRoom.ForgeOffer offer) {
        if (!event.claimForge(weapons, offer)) {
            closeInteraction();
            return;
        }
        GameSound.EVENT_FORGE.play();
        closeInteraction();
        noticeText.setText("改件熔炉  ·  "+offer.result().name+" 已入库\n"+economy.partDetails(offer.result()));
        noticeTime=5;
        updateCombatHud(0);
    }

    private void closeInteraction() {
        chestPanelDelay=0;
        uiLayer.getChildren().remove(modalOverlay);
        setMode(RunMode.PLAYING);
    }

    private void handleEscape() {
        // Delegated actions own their tick. Blocked modes stay silent.
        switch (mode) {
            case MAP -> { toggleMap(); return; }
            case DEFEAT -> {
                if (modalOverlay != null && uiLayer.getChildren().contains(modalOverlay)
                        && modalOverlay.getChildren().getFirst() instanceof EpiloguePanel end) {
                    end.back.fire();
                    return;
                }
                showTitle();
            }
            case LOADOUT, PLAYING -> showPause();
            case MOD_TEST -> resume();
            case SETTINGS -> closeSettings();
            case INTERACTION -> {
                if (modalOverlay instanceof PauseMenu) showPause();
                else if (modalOverlay.getChildren().getFirst() instanceof FieldGuidePanel guide) {
                    guide.back.fire();
                    return;
                } else closeInteraction();
            }
            case PAUSED -> {
                if (menuOverlay != null && "weapon-picker".equals(menuOverlay.getId())) {
                    showDeveloperOptions();
                } else if (menuOverlay != null && menuOverlay.getChildren().getFirst() instanceof DeveloperPanel) {
                    showPause();
                } else {
                    resume();
                }
            }
            default -> { return; }
        }
        GameSound.MENU.play();
    }

    private StackPane centeredOverlay(Region panel) {
        panel.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane overlay = new StackPane(panel);
        GameUi.reveal(panel);
        overlay.setPrefSize(getAppWidth(), getAppHeight());
        overlay.setBackground(Background.fill(Color.rgb(5, 10, 20, .74)));
        return overlay;
    }

    private void showPause() {
        setMode(RunMode.PAUSED);
        if (training != null) {
            showPauseMenu(PauseMenu.Kind.TRAINING, "返回工坊将结束本次练习", List.of(), List.of(
                    pauseButton("继续练习", Tier.PRIMARY, PauseMenu.CONTENT_WIDTH, 46, Decoration.ESC, this::resume),
                    pauseButton("跳过本站", Tier.STANDARD, PauseMenu.CONTENT_WIDTH, 44, Decoration.NONE,
                            () -> { resume(); skipTrainingStep(); }),
                    pauseButton("返回工坊", Tier.DANGER, PauseMenu.CONTENT_WIDTH, 42, Decoration.NONE,
                            () -> leaveTraining(false))));
            return;
        }
        showPauseMenu(PauseMenu.Kind.NORMAL, floorCaption(), economy.passiveNames(), List.of(
                pauseButton("继续游戏", Tier.PRIMARY, PauseMenu.CONTENT_WIDTH, 46, Decoration.ESC, this::resume),
                pauseButton("已安装配件", Tier.STANDARD, PauseMenu.CONTENT_WIDTH, 44, Decoration.MODS, this::showLoadout),
                pauseButton("设置", Tier.STANDARD, PauseMenu.CONTENT_WIDTH, 44, Decoration.NONE, () -> showSettings(true)),
                pauseButton("开发者选项", Tier.DEV, PauseMenu.CONTENT_WIDTH, 40, Decoration.DEV, this::showDeveloperOptions),
                pauseButton("返回标题", Tier.DANGER, PauseMenu.HALF_WIDTH, 44, Decoration.NONE, () -> confirmLeave(false)),
                pauseButton("退出游戏", Tier.DANGER, PauseMenu.HALF_WIDTH, 44, Decoration.NONE, () -> confirmLeave(true))));
    }

    private PauseButton pauseButton(String text, Tier tier, int width, int height, Decoration decoration, Runnable action) {
        var button = new PauseButton(text, pixelFontFamily, tier, width, height, decoration, weapons, action);
        button.setCursor(art.hand);
        return button;
    }

    private void showPauseMenu(PauseMenu.Kind kind, String context, List<String> passives, List<PauseButton> buttons) {
        if (modalOverlay == menuOverlay) modalOverlay = null;
        uiLayer.getChildren().remove(menuOverlay);
        menuOverlay = new PauseMenu(getAppWidth(), getAppHeight(), pixelFontFamily, kind, context, passives, buttons);
        uiLayer.getChildren().add(menuOverlay);
    }

    private void showLoadout() {
        setMode(RunMode.LOADOUT);
        var back = submenuButton("返回暂停菜单", Tier.STANDARD, 194, 40, Decoration.ESC, this::showPause);
        var codex = submenuButton("图鉴", Tier.DEV, 194, 40, Decoration.NONE, this::showCodex);
        showPauseSubmenu(new LoadoutPanel(weapons, pixelFontFamily, back, codex,
                !inBattle(), this::refreshLoadout, art::weaponIcon));
    }

    private void showCodex() {
        setMode(RunMode.LOADOUT);
        var back = submenuButton("返回已安装配件", Tier.STANDARD, 194, 40, Decoration.ESC, this::showLoadout);
        showPauseSubmenu(new CodexPanel(weapons, economy, pixelFontFamily, back, false, null));
    }

    private void showCodexEditor() {
        setMode(RunMode.LOADOUT);
        var back = submenuButton("返回开发者选项", Tier.STANDARD, 194, 40, Decoration.ESC, this::showDeveloperOptions);
        var save = submenuButton("保存文案", Tier.PRIMARY, 194, 40, Decoration.NONE, () -> {
            if (codexEditor != null) codexEditor.saveDescription();
        });
        codexEditor = new CodexPanel(weapons, economy, pixelFontFamily, back, true, save);
        showPauseSubmenu(codexEditor);
    }

    private void showDeveloperOptions() {
        setMode(RunMode.PAUSED);
        var floors = new ArrayList<PauseButton>();
        for (int stage = 1; stage <= CampaignLoop.LAST_STAGE; stage++) {
            final int destination = stage;
            floors.add(submenuButton(loop.label(stage), Tier.STANDARD, 94, 40, Decoration.NONE, () -> {
                stageNumber = destination;
                GameSound.TELEPORT.play();
                startCampaignStage();
            }));
        }
        floors.add(submenuButton("改枪房", Tier.BRASS, 94, 40, Decoration.NONE, () -> {
            GameSound.TELEPORT.play();
            showWorkshop();
        }));
        var complete = submenuButton("完成当前房间", Tier.STANDARD, 322, 40, Decoration.NONE, () -> {
            completeCurrentRoom();
            resume();
        });
        complete.setDisable(!inBattle() && dormantMimicInRoom() == null);
        var unlockWeapons = submenuButton("选择武器", Tier.STANDARD, 322, 40, Decoration.NONE,
                () -> showWeaponPicker(null));
        var toggles = List.of(
                developerToggle("无限能量",developer.infiniteEnergy,value->developer.infiniteEnergy=value),
                developerToggle("无限生命",developer.infiniteHealth,value->developer.infiniteHealth=value),
                developerToggle("无视伤害判定",developer.ignoreDamage,value->developer.ignoreDamage=value),
                developerToggle("一击必杀",developer.oneHitKill,value->{
                    developer.oneHitKill=value;
                    if(shots!=null) shots.setOneHitKill(value);
                }),
                developerToggle("显示全图所有房间", developer.showFullMap, value -> {
                    developer.showFullMap = value;
                    drawRoomMap();
                }),
                developerToggle("显示实时 FPS (F3)", developer.showFps, this::setFpsVisible));
        var lab = submenuButton("配件测试", Tier.DEV, 322, 40, Decoration.LAB, this::showModTest);
        var codex = submenuButton("图鉴编辑", Tier.DEV, 322, 40, Decoration.NONE, this::showCodexEditor);
        var back = submenuButton("返回暂停菜单", Tier.PRIMARY, 194, 42, Decoration.ESC, this::showPause);
        showPauseSubmenu(new DeveloperPanel(pixelFontFamily, runSeed, toggles,
                List.of(unlockWeapons, lab, complete, codex), floors, back));
    }

    private void showWeaponPicker(WeaponState.Profile incoming) {
        var choices = new ArrayList<PauseButton>();
        for (var gun : WeaponState.WEAPONS) {
            if (incoming == null && !weapons.unlocked(gun)) {
                choices.add(overlayButton("获取" + gun.displayName, Tier.STANDARD, Decoration.NONE, () -> {
                    if (weapons.unlock(gun)) {
                        refreshLoadout();
                        showDeveloperOptions();
                    } else showWeaponPicker(gun);
                }));
            } else if (incoming != null && weapons.unlocked(gun)) {
                choices.add(overlayButton("换下" + gun.displayName, Tier.STANDARD, Decoration.NONE, () -> {
                    weapons.replaceForTesting(gun, incoming);
                    refreshLoadout();
                    showDeveloperOptions();
                }));
            }
        }
        choices.add(overlayButton(incoming == null ? "返回开发者选项" : "放弃新枪", Tier.PRIMARY,
                Decoration.ESC, this::showDeveloperOptions));
        showOverlay(incoming == null ? "选择武器" : "获取" + incoming.displayName,
                incoming == null ? "最多同时携带两把武器" : "已携带两把武器，选择要换下的枪", choices);
        menuOverlay.setId("weapon-picker");
    }

    private void showModTest() {
        setMode(RunMode.MOD_TEST);
        var back = submenuButton("返回开发者选项", Tier.STANDARD, 182, 40, Decoration.NONE, this::showDeveloperOptions);
        var resume = submenuButton("继续游戏", Tier.PRIMARY, 166, 40, Decoration.ESC, this::resume);
        showPauseSubmenu(new ModTestPanel(weapons, pixelFontFamily, this::refreshLoadout, back, resume, art.hand));
    }

    private PauseButton submenuButton(String text, Tier tier, int width, int height,
                                      Decoration decoration, Runnable action) {
        var button = pauseButton(text, tier, width, height, decoration, action);
        button.setFont(Font.font(pixelFontFamily, 14));
        return button;
    }

    private void showPauseSubmenu(PauseSubmenu content) {
        uiLayer.getChildren().remove(menuOverlay);
        menuOverlay = centeredOverlay(content);
        uiLayer.getChildren().add(menuOverlay);
        GameUi.navigation(menuOverlay);
    }

    private void refreshLoadout() {
        vitals.clampShield();
        refreshStats();
        for (var fixture : interactables) {
            if (fixture.id().equals("主题机") || workshop && fixture.id().equals("改枪老虎机")) {
                var group = (Group) fixture.entity().getViewComponent().getChildren().getFirst();
                WorkshopPanel.circuit(group, fixture.sprite().getFitWidth(), fixture.sprite().getFitHeight(), weapons);
            }
        }
    }

    private Fixture dormantMimicInRoom() {
        if (gameMap == null) return null;
        var room = gameMap.room(currentRoomId);
        if (room.kind() != RoomKind.CHEST) return null;
        return interactables.stream().filter(f -> f.id().equals("拟态箱")
                && Math.abs(f.x() - room.centerX()*TILE) <= room.template().widthTiles()*TILE/2
                && Math.abs(f.y() - room.centerY()*TILE) <= room.template().heightTiles()*TILE/2)
                .findFirst().orElse(null);
    }

    private void completeCurrentRoom() {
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

    private CheckBox developerToggle(String text,boolean selected,Consumer<Boolean> changed) {
        CheckBox check=new CheckBox(text);
        check.setCursor(art.hand);
        check.setFont(Font.font(pixelFontFamily,16));
        check.setSelected(selected);
        check.setTextFill(Color.web("#e8e7d5"));
        check.selectedProperty().addListener((observable,previous,value)->changed.accept(value));
        return check;
    }

    private void confirmLeave(boolean exit) {
        setMode(RunMode.INTERACTION);
        showPauseMenu(PauseMenu.Kind.CONFIRM, "离开将结束本局，进度不会保留", List.of(), List.of(
                pauseButton("继续游戏", Tier.PRIMARY, PauseMenu.CONTENT_WIDTH, 46, Decoration.ESC, this::resume),
                pauseButton(exit ? "确认退出" : "确认返回标题", Tier.DANGER, PauseMenu.CONTENT_WIDTH, 44,
                        Decoration.NONE, exit ? this::exitGame : this::showTitle)));
        modalOverlay = menuOverlay;
    }

    private void resume() {
        if (modalOverlay == menuOverlay) modalOverlay = null;
        uiLayer.getChildren().remove(menuOverlay);
        setMode(RunMode.PLAYING);
    }

    private void setVolume(double value) {
        settingsStore.setVolume(value);
        getSettings().setGlobalMusicVolume(value);
        getSettings().setGlobalSoundVolume(value);
    }

    private Slider settingsSlider(String title, double initial, DoubleConsumer update, String id) {
        Slider slider=new Slider(0,1,initial);
        slider.setCursor(art.adjust);
        slider.setBlockIncrement(.05);
        slider.setAccessibleText(title);
        slider.setId(id);
        slider.valueProperty().addListener((o,a,b)->update.accept(b.doubleValue()));
        return slider;
    }

    private void closeSettings() {
        if (settingsFromPause) showPause();
        else showTitle();
    }

    private void showSettings(boolean fromPause) {
        settingsFromPause = fromPause;
        setMode(RunMode.SETTINGS);
        fullscreenToggle = new CheckBox("无边框全屏");
        fullscreenToggle.setCursor(art.hand);
        fullscreenToggle.setSelected(fullscreen);
        fullscreenToggle.selectedProperty().addListener((obs, oldValue, selected) -> applyWindowMode(selected));
        var audio = List.of(
                settingsSlider("总音量", settingsStore.volume(), this::setVolume, "audio-master"),
                settingsSlider("动作音效", settingsStore.actionVolume(), settingsStore::setActionVolume, "audio-actions"),
                settingsSlider("界面音效", settingsStore.uiVolume(), settingsStore::setUiVolume, "audio-ui"),
                settingsSlider("背景音乐", settingsStore.musicVolume(), settingsStore::setMusicVolume, "audio-music"));
        var visuals = new ArrayList<Slider>();
        for (var channel:VisualOptions.Channel.values()) {
            visuals.add(settingsSlider(channel.label, settingsStore.visuals().get(channel),
                    value -> settingsStore.visuals().set(channel, value), channel.key));
        }
        var back = submenuButton("返回", Tier.PRIMARY, 158, 42, Decoration.ESC, this::closeSettings);
        showPauseSubmenu(new SettingsPanel(pixelFontFamily, audio, visuals, fullscreenToggle, back));
    }

    private PauseButton overlayButton(String text, Tier tier, Decoration decoration, Runnable action) {
        return overlayButton(text, tier, PauseMenu.CONTENT_WIDTH, tier == Tier.PRIMARY ? 46 : 44, decoration, action);
    }

    private PauseButton overlayButton(String text, Tier tier, int width, Decoration decoration, Runnable action) {
        return overlayButton(text, tier, width, tier == Tier.PRIMARY ? 46 : 44, decoration, action);
    }

    private PauseButton overlayButton(String text, Tier tier, int width, int height, Decoration decoration, Runnable action) {
        var button = pauseButton(text, tier, width, height, decoration, () -> {
            if (mode != RunMode.TRANSFER) action.run();
        });
        GameUi.bindActionSound(button, () -> mode != RunMode.TRANSFER);
        return button;
    }

    private void showOverlay(String titleText, String subtitleText, List<PauseButton> buttons) {
        var panel = new OverlayPanel(titleText, pixelFontFamily);
        panel.line(subtitleText, 16, "#E2EEF8");
        showOverlay(panel, buttons);
    }

    private void showOverlay(OverlayPanel panel) {
        showOverlay(panel, List.of());
    }

    private void showOverlay(OverlayPanel panel, List<PauseButton> buttons) {
        panel.finish(buttons);
        uiLayer.getChildren().remove(menuOverlay);
        menuOverlay = centeredOverlay(panel);
        if (mode == RunMode.INTERACTION) modalOverlay = menuOverlay;
        uiLayer.getChildren().add(menuOverlay);
        GameUi.navigation(menuOverlay);
    }

    private Button button(String text, Runnable action, boolean primary) {
        Button button = new Button(text);
        button.setCursor(art.hand);
        button.setFont(new Font(pixelFontFamily, 18));
        button.setTextFill(Color.web(primary ? "#19241e" : "#e8eadc"));
        button.setPrefHeight(44);
        button.setMaxWidth(Double.MAX_VALUE);
        GameUi.button(button,primary);
        GameUi.bindActionSound(button, () -> mode != RunMode.TRANSFER);
        button.setOnAction(event -> {
            if (mode != RunMode.TRANSFER) action.run();
        });
        return button;
    }

    private Label label(String text, double size, String color, boolean bold) {
        Label label = new Label(text);
        label.setFont(new Font(pixelFontFamily, size));
        label.setMinWidth(Label.USE_PREF_SIZE);
        label.setTextFill(Color.web(color));
        return label;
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

    private String roomName(RoomKind kind) {
        return switch (kind) {
            case ENTRANCE -> "安全入口";
            case COMBAT -> "草坪房间";
            case CHEST -> "宝箱房";
            case SHOP -> "商店";
            case ELITE -> "精英房";
            case EVENT -> eventRooms.containsKey(currentRoomId)?eventRooms.get(currentRoomId).type.title:"事件房";
            case EXIT -> stageNumber==5 ? SlimeIntroduction.NAME : stageNumber==3 ? MillBattle.NAME : "传送门";
        };
    }

    @Override
    protected void onExit() { music.close(); }

    private void exitGame() { getGameController().exit(); }

    public static void main(String[] args) { launch(args); }

    private record Fixture(String id, double x, double y, String title, String description,
                           ImageView sprite, Entity entity, Entity captionEntity, Label prompt, MillStory.Paper paper) { }
}
