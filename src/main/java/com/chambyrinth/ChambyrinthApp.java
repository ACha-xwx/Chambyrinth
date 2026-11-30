package com.chambyrinth;

import cover.TitleCover;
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
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import javafx.stage.Screen;
import javafx.stage.StageStyle;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.random.RandomGenerator;
import java.util.function.Consumer;

import static com.almasb.fxgl.dsl.FXGL.*;

public final class ChambyrinthApp extends GameApplication {
    private static final int TILE = 16;
    private static final double WORLD_ZOOM = 2.0;
    private static final double PLAYER_FRAME_SIZE = 96;
    private static final int PLAYER_FOOT_WIDTH = 14, PLAYER_FOOT_HEIGHT = 8;
    private static final int PLAYER_FOOT_TOP = -2;
    static final double PLAYER_SPEED = 11 * TILE;
    private static final double RUN_FRAME_DISTANCE = 12;
    private static final double WINDOW_WIDTH = 1280;
    private static final double WINDOW_HEIGHT = 720;
    private long runSeed;
    private RunEconomy economy;
    private SlotMachine machine;
    private MimicFight mimic;
    private Label ticketText, beltText, defenseText, noticeText;
    private double noticeTime;
    private final Map<Integer,SlotMachine> themeMachines=new java.util.HashMap<>();
    private final SettingsStore settingsStore = new SettingsStore();
    private TiltShiftDepthOfField depthOfField;
    private final Pane fpsLayer = new Pane();
    private final Pane transferLayer = new Pane();
    private FloorTransfer floorTransfer;
    private RunMode arrivalMode;
    private final GameMusic music = new GameMusic();
    private final DeveloperOptions developer = new DeveloperOptions();
    private final List<Entity> sceneEntities = new ArrayList<>();
    private RoomResident resident;
    private IndoorDoor indoorDoor;
    private final List<SolidBounds> solidBounds = new ArrayList<>();
    private final Pane uiLayer = new Pane();
    private final Canvas miniMap = new Canvas(250, 160);
    private final ImageView playerSprite = new ImageView();
    private PixelArt art;
    private Image idleSheet;
    private Image runSheet,hurtSheet,deathSheet;
    private double injuryTime,deathTime,poseClock;
    // The back row contains one straight pose followed by three right-glance poses.
    private static final int[] UP_IDLE_GLANCE = {0, 0, 1, 2, 3, 2, 1, 0};
    private int upIdleLead;
    private double upIdleStarted;
    private Entity player;
    private HeldWeapon equippedGun;
    private final CameraRecoil shootingCamera = new CameraRecoil();
    private DashState dash = new DashState();
    private final IceFreezeState iceFreeze = new IceFreezeState();
    private final PlayerBindingState vineBinding = new PlayerBindingState();
    private final ImageView dashTrail = new ImageView();
    private WeaponState weapons = new WeaponState();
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
    private boolean workshop;
    private WorkshopTraining training;
    static final String BEGIN_TRAINING="我是新手，进入新手教程";
    static final String SKIP_TRAINING="我是大神，直接开打";
    private Label trainingHint, trainingDetail, trainingFeedback, trainingMarker, trainingMeterText;
    private static final double TRAINING_METER_WIDTH=180;
    private Rectangle trainingMeterFill;
    private VBox trainingMeterPanel;
    private record WorkshopKit(WeaponState weapons, PlayerVitals vitals, RunEconomy economy,
                               ReflectShield shield, SlotMachine machine, int tickets) {}
    private WorkshopKit savedKit;
    private boolean mapHintShown, potionHintShown;
    private Label energyLabel;
    private Rectangle energyBar;

    private final java.util.Set<ImageView> openedChests = new java.util.HashSet<>();
    private PlayerVitals vitals = new PlayerVitals(weapons);
    private GrassBattle battle;
    private final TreeOcclusion treeOcclusion = new TreeOcclusion();
    private MeadowLighting meadowLighting;
    private PracticeDamageMeter practiceMeter;
    private Label practiceReadout;
    private Entity practiceTarget;
    private GrassBattle.World combatWorld;
    private BattleDoors battleDoors;
    private SlimeBattle boss;
    private SlimeIntroduction bossIntroduction;
    private MeadowFx entranceButterfly, poisonPulse, slowDial;
    private Node bossHud;
    private boolean bossDefeated;
    private ReflectShield reflect = new ReflectShield(weapons);
    private final Canvas shieldView = new Canvas(60,60);
    private final javafx.scene.transform.Rotate shieldAngle = new javafx.scene.transform.Rotate(0,30,30);
    private final ParryFeedback parryFeedback = new ParryFeedback();
    private Label heartText, shieldText, coinsText, waveText;
    private HBox heartMeter, shieldMeter;
    private CombatHudLayout combatHud;
    private final ImageView weaponHudIcon = new ImageView();
    private int lastHealth=-1,lastShield=-1,lastShieldCapacity=-1,lastCoins=-1;
    private int tickets, stageNumber=1, clearedRooms, chestsTaken;
    private Label weaponLabel;
    private GameMap gameMap;
    private ExplorationState exploration;
    private RunMode mode = RunMode.TITLE;
    private String activeFloor = "标题";
    private int currentRoomId;
    private double playerX;
    private double playerY;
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
    private Label activeFloorLabel;
    private static String pixelFontFamily = "System";
    private StackPane menuOverlay;
    private StackPane modalOverlay;
    private Label interactionTitle;
    private Label interactionBody;
    private Button interactionClose;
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
        GameUi.theme(uiLayer);
        depthOfField = new TiltShiftDepthOfField(getGameScene(), settingsStore.visuals());
        fpsLabel = label("FPS --", 13, "#dce8cc", true);
        fpsLabel.setTranslateX(24);
        fpsLabel.setTranslateY(154);
        fpsLabel.setStyle("-fx-background-color: rgba(11,26,23,0.90); -fx-border-color: #b7ba8b; "
                + "-fx-border-width: 1; -fx-padding: 3 8;");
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
                if (mode == RunMode.PLAYING && player != null && bossIntroduction==null) {
                    triggerHeld = true;
                    fireWeapon();
                }
            }
            @Override protected void onActionEnd() { triggerHeld = false; }
        }, javafx.scene.input.MouseButton.PRIMARY);
        getInput().addAction(new UserAction("反弹盾") {
            @Override protected void onActionBegin() {
                if(mode==RunMode.PLAYING && player!=null && bossIntroduction==null
                        && !vineBinding.active()
                        && reflect.start(aimPoint().subtract(playerX,playerY-10),dash.active())) {
                    GameSound.SHIELD.play();
                    updateShieldView();
                }
            }
            @Override protected void onActionEnd() {
                reflect.release();
                updateShieldView();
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
            refreshWeaponHud();updateCombatHud();
        });
        bindWeapon("手枪", KeyCode.DIGIT1, () -> equip(WeaponState.Profile.PISTOL));
        bindWeapon("霰弹枪", KeyCode.DIGIT2, () -> equip(WeaponState.Profile.SHOTGUN));
        if (!ROOM_STUDY) bindWeapon("冲锋枪", KeyCode.DIGIT3, () -> equip(WeaponState.Profile.SMG));
        bindWeapon("切换武器", KeyCode.Q, () -> equip(weapons.nextUnlockedWeapon()));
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
        }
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

    private void bindPlayAction(String name, KeyCode key, Runnable action) {
        getInput().addAction(new UserAction(name) {
            @Override protected void onActionBegin() {
                if (mode == RunMode.PLAYING && bossIntroduction==null) action.run();
            }
        }, key);
    }

    private void equip(WeaponState.Profile profile) {
        if (!weapons.unlocked(profile)) {
            noticeText.setText("尚未获得" + profile.displayName);
            noticeTime = 1.5;
            return;
        }
        if (weapons.equipped() != profile) GameSound.SWITCH.play();
        weapons.select(profile);
        equippedGun.equip(art.weapon(profile), profile, PLAYER_FRAME_SIZE / 64 * 0.8);
        refreshWeaponHud();
        if (training!=null) training.weaponEquipped(profile);
    }

    private void setMode(RunMode next) {
        triggerHeld = false;
        reflect.release();
        parryFeedback.clear();
        updateShieldView();
        if (next != RunMode.PLAYING) shootingCamera.reset();
        mode = next;
        if (next != RunMode.PLAYING) updateInteractionHints(1);
        if (bossIntroduction != null) bossIntroduction.setPaused(next != RunMode.PLAYING);
        updateDepthOfField();
        updateMusic();
        var cursor = switch (next) {
            case PLAYING -> equippedGun == null ? art.pointer : art.aim;
            case MAP -> art.inspect;
            default -> art.pointer;
        };
        uiLayer.setCursor(cursor);
        getGameScene().getRoot().setCursor(cursor);
    }

    private void updateDepthOfField() {
        if (depthOfField != null) depthOfField.setEnabled(mode != RunMode.TITLE);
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
            @Override protected void onActionBegin() { start.run(); tap.run(); }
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
        if (mode != RunMode.PLAYING || player == null) return;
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
        if (!reflect.raised() && dash.start(x, y,economy.dashDistanceMultiplier(),economy.dashCooldownMultiplier())) {
            GameSound.DASH.play();
            if (training!=null) training.dashStarted(new Point2D(playerX,playerY));
        }
    }

    @Override
    protected void onUpdate(double tpf) {
        updateFps(tpf);
        if (floorTransfer != null) {
            if (floorTransfer.advance(Math.min(tpf, .05))) {
                transferLayer.getChildren().clear();
                floorTransfer = null;
                mode = arrivalMode;
                updateMusic();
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
            double elapsed=Math.min(tpf,.05);
            chestEffects.update(elapsed);
            if (chestPanelDelay>0) {
                chestPanelDelay=Math.max(0,chestPanelDelay-elapsed);
                if (chestPanelDelay==0) {
                    modalOverlay.setVisible(true);
                    GameUi.focusFirst(modalOverlay);
                }
            }
        }
        if (mode != RunMode.PLAYING || player == null) return;
        double dt = Math.min(tpf, 0.05);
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
        double energyBeforeTick = weapons.remainingEnergy();
        if (meadowLighting != null) meadowLighting.update(dt);
        if (practiceMeter != null) {
            practiceMeter.advance(dt);
            if (practiceReadout != null)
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
        double x = frozen || bound || introducingBoss ? 0 : dashing ? dash.directionX() : inputX();
        double y = frozen || bound || introducingBoss ? 0 : dashing ? dash.directionY() : inputY();
        double length = Math.hypot(x, y);
        double initialX = playerX, initialY = playerY;
        if (length > 0) {
            double groundSpeed=boss==null?1:boss.walkMultiplier(new Point2D(playerX,playerY));
            double shieldSpeed = reflect.raised() ? ReflectShield.WALK_MULTIPLIER : 1;
            double distance = dashing ? burst : PLAYER_SPEED * economy.walkMultiplier() * groundSpeed * shieldSpeed * dt;
            int steps = Math.max(1, (int) Math.ceil(distance / 4));
            double dx = x / length * distance / steps, dy = y / length * distance / steps;
            for (int i = 0; i < steps; i++) {
                if(dashing && boss!=null && boss.dashDisabled(new Point2D(playerX,playerY))) {
                    dash.stopAtWall();
                    break;
                }
                boolean freeX = tryMove(dx, 0);
                boolean freeY = tryMove(0, dy);
                if(dashing && boss!=null && boss.dashDisabled(new Point2D(playerX,playerY))) {
                    dash.stopAtWall();
                    break;
                }
                if (dashing && !(freeX && freeY)) { dash.stopAtWall(); break; }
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
                return;
            }
            checkRoomTransition();
        }
        parryFeedback.update(dt, playerX, playerY, settingsStore.visuals().get(VisualOptions.Channel.FLASH));
        equippedGun.recover(dt);
        shootingCamera.advance(dt);
        playerSprite.setEffect(bound ? vineBindTint : frozen ? frostTint : null);
        poseClock+=dt;
        updatePose(dashing || playerX != initialX || playerY != initialY);
        weapons.advance(dt, triggerHeld && !iceFreeze.active() && !bound && !introducingBoss);
        vitals.clampShield();
        if(developer.infiniteEnergy) weapons.restore(weapons.capacity());
        shots.setOneHitKill(developer.oneHitKill);
        if(bossIntroduction==null) {
            SolidBounds door=closedDoor();
            shots.updateMagneticField(dt,new Point2D(playerX,playerY),door,
                    weapons.active(WeaponMod.Slot.IMPACT)==WeaponMod.MAGNET_LOCK);
            shots.update(dt,door);
        }
        reflect.halfAngle=economy.shieldHalfAngle();
        if (reflect.raised()) reflect.aimAt(aimPoint().subtract(playerX, playerY - 10));
        int shieldBeforeTick=vitals.shield;
        int healthBeforeTick=vitals.health;
        boolean lastStandReady=vitals.lastStandAvailable();
        developer.updateVitals(vitals,dt,playerX != initialX || playerY != initialY);
        reportPlayerDamage(shieldBeforeTick,healthBeforeTick);
        if(lastStandReady && !vitals.lastStandAvailable() && vitals.health>0) announceLastStand();
        if (battleDoors != null) battleDoors.update(dt);
        if (battle != null) {
            var feet = new Point2D(playerX,playerY);
            for (var room : studyRooms) room.update(dt,feet,battle,currentRoomId);
            battle.update(dt,feet,currentRoomId);
        }
        treeOcclusion.update(battle == null ? List.of() : battle.enemyFeet(),
                new Point2D(playerX, playerY), dt);
        if(boss!=null && vitals.health>0) boss.update(dt,new Point2D(playerX,playerY));
        if(mimic!=null && vitals.health>0) mimic.update(dt,new Point2D(playerX,playerY));
        if(entranceButterfly!=null && currentRoomId==gameMap.entranceId())
            entranceButterfly.sample(poseClock/3.2);
        poisonPulse.view.setVisible(vitals.poison>=0);
        if(vitals.poison>=0) poisonPulse.sample((vitals.poisonDuration-vitals.poison)/1.6);
        boolean inGoo=boss!=null && boss.walkMultiplier(new Point2D(playerX,playerY))<1;
        slowDial.view.setVisible(inGoo);
        if(inGoo) slowDial.sample(poseClock/2.4);
        if (!potionHintShown && training==null && economy.carried()!=null) {
            potionHintShown=true;
            noticeText.setText("药水已放入随身药槽，需要时按 F 饮用");
            noticeTime=6;
        }
        if (training!=null) {
            if (!weapons.hasEnergy()) weapons.restore(weapons.capacity());
            var feet=new Point2D(playerX,playerY);
            training.update(dt,feet,dashing,reflect);
            if (training.step==WorkshopTraining.Step.PASSAGE) battleDoors.open();
            updateTrainingPrompt();
            training.drawGuide(feet,dash,trainingMarker);
            updateTrainingMeter();
        }
        reflect.advance(dt);
        noticeTime=Math.max(0,noticeTime-dt);
        noticeText.setVisible(noticeTime>0);
        updateInteractionHints(dt);
        if(injuryTime>0){
            injuryTime=Math.max(0,injuryTime-dt);
            playerSprite.setImage(hurtSheet);
            playerSprite.setViewport(new Rectangle2D(Math.min(4,(int)((.24-injuryTime)*20))*64,facingRow*64,64,64));
        }
        playerSprite.setOpacity(vitals.recentlyHit() ? .75 : 1);
        if (vitals.health==0) {
            updateCombatHud();
            setMode(RunMode.DYING);
            deathTime=0; playerSprite.setImage(deathSheet);equippedGun.setVisible(false);
            equippedGun.spillLight().setVisible(false);
            dashTrail.setVisible(false);playerSprite.setOpacity(1);
            return;
        }
        if (triggerHeld && bossIntroduction==null) fireWeapon();
        if (energyBeforeTick != weapons.remainingEnergy()) refreshWeaponHud();
        updateShieldView();
        updateCombatHud();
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

    private void updateShieldView() {
        shieldView.setVisible(reflect.raised());
        shieldAngle.setAngle(Math.toDegrees(Math.atan2(reflect.direction.getY(),reflect.direction.getX())));
    }

    private void fireWeapon() {
        if (iceFreeze.active() || vineBinding.active()) return;
        boolean practice = inPractice();
        vitals.clampShield();
        boolean moving=dash.active() || !dash.frozen() && (inputX()!=0 || inputY()!=0);
        var shot = weapons.shoot(workshop,vitals.shield==vitals.shieldCapacity(),
                moving,economy.power(),economy.saving(),economy.fireRateMultiplier(),economy.extraBaseDamage());
        if (shot == null) return;
        reflect.lowerIfDepleted();
        boolean wide = shot.profile() == WeaponState.Profile.SHOTGUN;
        var shotSound = switch (shot.profile()) {
            case PISTOL, EMERGENCY -> GameSound.PISTOL;
            case SHOTGUN -> GameSound.SHOTGUN;
            case SMG -> GameSound.SMG;
        };
        shotSound.play();
        // Aim also updates on the press, including clicks between two render frames.
        updatePose(!dash.frozen() && !iceFreeze.active() && !vineBinding.active()
                && (dash.active() || inputX() != 0 || inputY() != 0));
        Point2D muzzle = equippedGun.muzzleInFrame().add(player.getX(), player.getY());
        Point2D toCursor = aimPoint().subtract(muzzle);
        double angle = equippedGun.angleRadians();
        if (toCursor.dotProduct(Math.cos(angle), Math.sin(angle)) > 0)
            angle = Math.atan2(toCursor.getY(), toCursor.getX());
        shots.fire(shot, practice, new Point2D(playerX, playerY), muzzle, angle, closedDoor());
        shots.emitMuzzleResidue(wide, muzzle, equippedGun.angleRadians());
        equippedGun.showFlash(wide);
        refreshWeaponHud();
    }

    private void refreshWeaponHud() {
        if (energyLabel == null || weaponLabel == null) return;
        double remainingEnergy = weapons.remainingEnergy();
        energyLabel.setText(DamageNumbers.format(remainingEnergy) + " / " + weapons.capacity());
        energyBar.setWidth(62.0 * remainingEnergy / weapons.capacity());
        String suffix = workshop ? "  ·  免费开火"
                : !weapons.canAfford(economy.saving()) ? "  ·  应急弹"
                : "  ·  每发 " + weapons.shotCostText(economy.saving()) + " 能量";
        var profile = weapons.equipped();
        Image gun = art.weaponIcon(profile);
        if (weaponHudIcon.getImage() != gun) {
            weaponHudIcon.setImage(gun);
            weaponHudIcon.setFitWidth(gun.getWidth() * 2);
            weaponHudIcon.setFitHeight(gun.getHeight() * 2);
        }
        weaponLabel.setText(profile.displayName + "   [Q] 换枪" + suffix);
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

    private void damagePlayer(int damage) {
        int shieldBefore=vitals.shield;
        int healthBefore=vitals.health;
        boolean lastStandReady=vitals.lastStandAvailable();
        developer.applyDamage(vitals,damage);
        reportPlayerDamage(shieldBefore,healthBefore);
        if(lastStandReady && !vitals.lastStandAvailable() && vitals.health>0) announceLastStand();
    }

    private void announceLastStand() {
        noticeText.setText("不屈发动 · 免死 2 秒");
        noticeTime=1.5;
        GameSound.ABILITY.play();
    }

    private void reportPlayerDamage(int shieldBefore,int healthBefore) {
        int shieldLost=Math.max(0,shieldBefore-vitals.shield);
        int healthLost=Math.max(0,healthBefore-vitals.health);
        if(shieldLost+healthLost==0) return;
        reflect.breakStreak();
        shots.showPlayerDamage(new Point2D(playerX,playerY-30),shieldLost,healthLost);
        if(healthLost>0) shots.effects.playHud("ui/heart-lost",42,34,48,1.5);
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
        int mirror = 1;
        if (!moving && facingRow == 3) {
            // Start towards the cursor. A fixed cursor still lets the head glance both ways.
            int lead = Math.abs(dx) < 2 && upIdleLead != 0 ? upIdleLead : dx < 0 ? -1 : 1;
            if (lead != upIdleLead) {
                upIdleLead = lead;
                upIdleStarted = poseClock;
            }
            int step = (int)((poseClock - upIdleStarted)*6) % (2 * UP_IDLE_GLANCE.length);
            column = UP_IDLE_GLANCE[step % UP_IDLE_GLANCE.length];
            mirror = step < UP_IDLE_GLANCE.length ? lead : -lead;
        } else {
            upIdleLead = 0;
        }
        playerSprite.setImage(moving ? runSheet : idleSheet);
        playerSprite.setViewport(new javafx.geometry.Rectangle2D(column * 64, facingRow * 64, 64, 64));
        playerSprite.setScaleX(mirror);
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
                button("开始游戏", () -> restartStudy(MeadowStudyLayout.THRESHING_YARD), true),
                button("设置", () -> showSettings(false), false),
                button("退出", this::exitGame, false),
                packagedVersion == null ? "开发版" : "V" + packagedVersion);
        uiLayer.getChildren().add(backdrop);
        GameUi.navigation(backdrop);
    }

    private void restartStudy(MeadowStudyLayout layout) {
        studyCheckpoint = layout;
        startNewGame();
    }

    private void startNewGame() {
        if (ROOM_STUDY) loadNewRun();
        else transferTo("角色之家", this::loadNewRun);
    }

    private void loadNewRun() {
        weapons = new WeaponState();
        vitals = new PlayerVitals(weapons);
        reflect = new ReflectShield(weapons);
        iceFreeze.clear();
        vineBinding.clear();
        runSeed=ROOM_STUDY ? MeadowStudyRoom.SEED
                : Long.getLong("demo.seed",java.util.concurrent.ThreadLocalRandom.current().nextLong());
        injuryTime=deathTime=poseClock=0;
        savedKit=null;
        mapHintShown=false;potionHintShown=false;
        stageNumber=1; clearedRooms=0; chestsTaken=0;
        tickets = 3;
        economy=new RunEconomy(runSeed,vitals,weapons,n->tickets+=n);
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
        addFixture("改枪老虎机", -144, -64, "改枪老虎机", "三枚槽位保持空置。", Color.web("#d9a75c"));
        addFixture("homeExit", 216, 0, "前往独立改枪层", "离开角色之家并进入安全工坊。", Color.web("#7dd3ad"));
        playerSprite.setOpacity(1);
        playerX = 0;
        playerY = 0;
        attachPlayer();
        showHud();
        if (!settingsStore.trainingSeen())
            showTutorialHint("W A S D 移动 · 向右走，靠近传送门按 E");
        setMode(RunMode.PLAYING);
        bindCameraToPlayer();
        drawRoomMap();
    }

    private void showWorkshop() { showWorkshop(false); }

    private void showWorkshop(boolean returning) {
        gameMap=null; exploration=null;
        activeFloor = "独立改枪层";
        currentRoomId = -1;
        uiLayer.getChildren().clear();
        prepareFloor();
        workshop = true;
        if (!returning) machine=new SlotMachine(null,stageNumber==1,runSeed+37L*stageNumber);
        if(economy.passivePending(stageNumber)) {
            economy.passives(stageNumber);
            addFixture("能力选择",24,91,"被动能力","选择一项本局能力",Color.GOLD);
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
        addFixture("改枪老虎机", -70, -42, "改枪老虎机", "三种武器共用三个配件槽。", Color.web("#e1b45e"));
        addFixture("试射靶", 73, -101, "试射位", "改枪层开火不消耗能量。按住左键开火，按 Q 换枪。靶牌显示近一秒 DPS 与本次试射的累计伤害。", Color.web("#d07852"));
        addFixture("workshopExit", 152, 20, "进入 1-"+stageNumber, "离开工坊，进入草坪。", Color.web("#79d5ac"));
        playerX = returning ? 146 : -140;
        playerY = returning ? 43 : 0;
        attachPlayer();
        showHud();
        if (stageNumber==1 && !settingsStore.trainingSeen())
            showTutorialHint("向右走到草坪出口，按 E 选择练习或出发");
        setMode(RunMode.PLAYING);
        bindCameraToPlayer();
        drawRoomMap();
    }

    private void trainingMenu() {
        setMode(RunMode.INTERACTION);
        showOverlay("前往草坪 1-1","出发前练习改枪、冲刺和举盾，再打两场实战。",List.of(
                button(BEGIN_TRAINING,()->transferTo("配枪坪",this::enterTraining),true),
                button(SKIP_TRAINING,()->{
                    settingsStore.markTrainingSeen();
                    closeInteraction();
                    requestWorkshopDeparture();
                },false)));
        modalOverlay=menuOverlay;
    }

    private void enterTraining() {
        savedKit=new WorkshopKit(weapons,vitals,economy,reflect,machine,tickets);
        weapons=new WeaponState();
        vitals=new PlayerVitals(weapons);
        reflect=new ReflectShield(weapons);
        economy=new RunEconomy(runSeed,vitals,weapons,n->{});
        tickets=1;
        machine=SlotMachine.training(runSeed);
        loadTrainingArea(WorkshopTraining.Area.RANGE);
    }

    private void loadTrainingArea(WorkshopTraining.Area area) {
        reflect.release();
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
        trainingMarker=label("",14,"#fff1c7",true);
        trainingMarker.setMouseTransparent(true);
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
        showTrainingPrompt();
        trainingMeterText=label("",15,"#e6f2da",true);
        Rectangle meterTrack=new Rectangle(TRAINING_METER_WIDTH,6,Color.web("#32463e"));
        trainingMeterFill=new Rectangle(TRAINING_METER_WIDTH,6,Color.web("#82ccae"));
        StackPane meter=new StackPane(meterTrack,trainingMeterFill);
        meter.setAlignment(Pos.CENTER_LEFT);
        meter.setMaxWidth(TRAINING_METER_WIDTH);
        trainingMeterPanel=new VBox(5,trainingMeterText,meter);
        trainingMeterPanel.setAlignment(Pos.CENTER);
        trainingMeterPanel.setMouseTransparent(true);
        hudSurface(trainingMeterPanel);
        trainingMeterPanel.layoutXProperty().bind(trainingMeterPanel.widthProperty().multiply(-.5).add(getAppWidth()/2.0));
        trainingMeterPanel.setLayoutY(getAppHeight()-82);
        uiLayer.getChildren().add(trainingMeterPanel);
        updateTrainingMeter();
        setFloorZoom();
        setMode(RunMode.PLAYING);
        // Keep the whole practice area in view while allowing small camera shifts with movement.
        var viewport=getGameScene().getViewport();
        int halfWidth=(int)Math.ceil(getAppWidth()/viewport.getZoom()/2);
        int halfHeight=(int)Math.ceil(getAppHeight()/viewport.getZoom()/2);
        viewport.setBounds(-halfWidth-30,-halfHeight-18,halfWidth+30,halfHeight+18);
        bindCameraToPlayer();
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
        Label cue=label(text,18,"#fff0c6",true);
        cue.setMouseTransparent(true);
        hudSurface(cue);
        cue.layoutXProperty().bind(cue.widthProperty().multiply(-.5).add(getAppWidth()/2.0));
        cue.setLayoutY(80);
        uiLayer.getChildren().add(cue);
    }

    private void showTrainingPrompt() {
        Label section=label(training.section(),16,"#b9ddc5",true);
        trainingHint=label("",28,"#fff0c6",true);
        trainingDetail=label("",16,"#e9e8d4",false);
        trainingFeedback=label("",16,"#c2f4bf",true);
        var prompt=new VBox(5,section,trainingHint,trainingDetail,trainingFeedback);
        prompt.setAlignment(Pos.CENTER);
        prompt.setMouseTransparent(true);
        prompt.setMinWidth(440);
        hudSurface(prompt);
        prompt.layoutXProperty().bind(prompt.widthProperty().multiply(-.5).add(getAppWidth()/2.0));
        prompt.setLayoutY(24);
        uiLayer.getChildren().add(prompt);
        updateTrainingPrompt();
    }

    private void updateTrainingPrompt() {
        trainingHint.setText(training.hint());
        trainingDetail.setText(training.detail());
        trainingFeedback.setText(training.feedbackText());
        trainingFeedback.setTextFill(Color.web(training.showAchievement() ? "#c2f4bf" : "#ffcf95"));
    }

    private void updateTrainingMeter() {
        var step=training.step;
        boolean showShield=step==WorkshopTraining.Step.BLOCK || step==WorkshopTraining.Step.PARRY
                || step==WorkshopTraining.Step.RANGED;
        boolean showDash=step==WorkshopTraining.Step.DASH || step==WorkshopTraining.Step.MELEE;
        trainingMeterPanel.setVisible(showShield || showDash);
        if (showShield) {
            double remaining=reflect.overheated() ? 0 :
                    reflect.raised() ? reflect.holdRemaining()/ReflectShield.MAX_HOLD : 1;
            trainingMeterFill.setWidth(TRAINING_METER_WIDTH*remaining);
            trainingMeterText.setText("举盾最多 1 秒 · 松开右键复位");
        }
        if (showDash) {
            double remaining=dash.cooldownRemaining();
            trainingMeterFill.setWidth(TRAINING_METER_WIDTH*Math.clamp(1-remaining/DashState.COOLDOWN,0,1));
            trainingMeterText.setText("冲刺冷却");
        }
    }

    private void showTrainingExit() {
        addFixture("trainingExit",WorkshopTraining.EXIT.getX(),WorkshopTraining.EXIT.getY(),
                "前往草坪","",Color.AQUAMARINE);
    }

    private void skipTrainingStep() {
        switch(training.step) {
            case WALK, CRATE, SWITCH_WEAPON -> {
                if (!weapons.unlocked(WeaponState.Profile.SHOTGUN)) weapons.unlock(WeaponState.Profile.SHOTGUN);
                training.passage("配枪坪已通过");
            }
            case MACHINE -> training.passage("改枪间已通过");
            case DASH, BLOCK, PARRY -> {
                training.skipToBriefing();
                showTrainingFightBriefing();
            }
            case MELEE -> battle.completeRoom(new Point2D(playerX,playerY));
            case RANGED, RANGED_RETRY -> {
                training.passage("试盾场已通过");
                battle.completeRoom(new Point2D(playerX,playerY));
            }
            case SUPPLY, CHEST -> {
                training.step=WorkshopTraining.Step.EXIT;
                showTrainingExit();
            }
            case PASSAGE, EXIT -> { }
        }
    }

    private void showTrainingFightBriefing() {
        boolean melee=training.area==WorkshopTraining.Area.MELEE;
        String instructions=melee ? """
                绕墙　让矮墙挡住兽人，趁它绕路时换位。

                冲刺　兽人贴近时按空格拉开距离，再回身射击。""" : """
                格挡　鼠标对准来弹，按住右键耗 5 能量挡弹。

                弹反　种弹近身时轻点右键，弹回去可回 5 能量。

                完美弹反　贴近盾面时举盾，可回 20 能量。举盾最多 1 秒，松开即可再举。""";
        setMode(RunMode.INTERACTION);
        showOverlay(melee ? "近战实战" : "弹反实战",instructions,
                List.of(button("知道了", () -> {
                    closeInteraction();
                    shots.clearPellets();
                    reflect.release();
                    battleDoors.close(training.area.room);
                    training.startFight(new Point2D(playerX,playerY));
                }, true)));
        modalOverlay=menuOverlay;
    }

    private void leaveTraining(boolean startCampaign) {
        settingsStore.markTrainingSeen();
        transferTo(startCampaign ? "草坪 1-"+stageNumber : "独立改枪层",()->{
            weapons=savedKit.weapons();vitals=savedKit.vitals();economy=savedKit.economy();
            reflect=savedKit.shield();machine=savedKit.machine();tickets=savedKit.tickets();
            savedKit=null;
            if (startCampaign) startLevel(runSeed+stageNumber-1);
            else showWorkshop(true);
        });
    }

    private void startLevel(long seed) {
        music.beginGrass(mode, settingsStore.musicGainProperty());
        economy.enterFreshFloor(stageNumber);
        weapons.enterStage(stageNumber);
        boolean preview = ROOM_STUDY && stageNumber==1;
        gameMap = preview ? MeadowStudyLayout.apply(MeadowStudyLayout.baseMap(seed,stageNumber))
                : MeadowStudyLayout.campaign(seed,stageNumber);
        themeMachines.clear();
        exploration = new ExplorationState(gameMap);
        currentRoomId = gameMap.entranceId();
        activeFloor = "1-"+stageNumber+"  ·  " + roomName(gameMap.room(currentRoomId).kind());
        uiLayer.getChildren().clear();
        prepareFloor();
        for (RoomNode room : gameMap.rooms()) {
            if(room.kind()==RoomKind.SHOP) economy.shop(stageNumber,room.id());
            addMapRoom(room);
        }
        for (RoomNode room : gameMap.rooms()) drawBridgeConnections(room);
        meadowLighting = new MeadowLighting(gameMap, seed);
        meadowLighting.view.opacityProperty().bind(settingsStore.visuals().lightProperty());
        addWorldNode(meadowLighting.view, null, 0, 0, false).setZIndex(10000);
        openedChests.clear();
        combatWorld=createCombatWorld();
        battleDoors=new BattleDoors(solidBounds,combatWorld,art.paving);
        for (RoomNode room : gameMap.rooms()) battleDoors.markEliteEntrances(room);
        for (RoomNode room : gameMap.rooms()) {
            var layout = MeadowStudyLayout.forRoom(room);
            if (layout==null) continue;
            studyRooms.add(new MeadowStudyRoom(room,layout,solidBounds,shots,combatWorld,this::revealMillersNote));
            if (layout.hasBoat()) studyFerries.put(room.id(),new MeadowFerry(room,layout,combatWorld));
        }
        battle=new GrassBattle(gameMap,solidBounds,shots,combatWorld,stageNumber,battleDoors);
        bossDefeated=false;
        if(stageNumber==5) startBoss(gameMap.room(gameMap.exitId()));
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
            public void absorbed() {
                if (training!=null) {
                    training.absorbed();
                    GameSound.SHIELD.play();
                    noticeText.setText("挡住了！");noticeTime=1.2;
                    shots.effects.play("impacts/parry",playerX+reflect.direction.getX()*24,playerY-10,28,.25);
                }
            }
            public void reflected(Point2D at, ReflectShield.ContactResult result) {
                if (training!=null) training.reflected(result);
                (result.perfect() ? GameSound.PERFECT_PARRY : GameSound.REFLECT).play();
                var visuals = settingsStore.visuals();
                double particles = visuals.get(VisualOptions.Channel.PARTICLES);
                parryFeedback.show(result, visuals.get(VisualOptions.Channel.FLASH), playerX, playerY);
                if (particles > 0) {
                    shots.effects.play("impacts/parry",at.getX(),at.getY(),32,.28);
                }
                boolean recovered = result.perfect() && vitals.health>0 && vitals.shield<vitals.shieldCapacity();
                if (recovered) vitals.shield++;
                String message = result.perfect() ? "完美弹反" : "弹反成功";
                if (result.energyRestored() > 0) message += "  能量 +" + DamageNumbers.format(result.energyRestored());
                else if (!result.perfect() && reflect.normalParryEnergyRemaining() == 0)
                    message += "  本房间普通回能已达上限";
                noticeText.setText(message + (recovered ? "  护盾 +1" : ""));
                noticeTime=1.1;
            }
            public void slamImpact() { shootingCamera.slam(settingsStore.visuals().get(VisualOptions.Channel.SHAKE)); }
            public void freeze(double duration) {
                if(developer.ignoreDamage || dash.immuneToDirectHit() || vitals.recentlyHit() || dash.frozen()) return;
                dash.freeze(duration);
                damagePlayer(1);
                shots.effects.play("ice/frost-nova",playerX,playerY-10,40,.48);
            }
            public void freezePlayerFromSeed() {
                if(developer.ignoreDamage || dash.immuneToDirectHit() || !iceFreeze.freeze()) return;
                noticeText.setText("冰冻中  交替按 A / D 快速解冻");
                noticeTime=3;
                shots.effects.play("ice/frost-nova",playerX,playerY-10,40,.48);
            }
            public void poisonPlayer(double duration) {
                poisonPlayer(duration,1);
            }
            public void poisonPlayer(double duration,double damageMultiplier) {
                if(developer.ignoreDamage || dash.immuneToDirectHit() || economy.poisonImmune()) return;
                vitals.applyPoison((int)Math.round(duration),damageMultiplier);
            }
            public void bindPlayer(double duration) {
                if(developer.ignoreDamage || dash.immuneToDirectHit() || !vineBinding.bind(duration)) return;
                noticeText.setText("藤蔓缠绕  无法行动");
                noticeTime=duration;
                shots.effects.play("nature/earth-spike",playerX,playerY-5,40,.42);
            }
            public double particleStrength() { return settingsStore.visuals().get(VisualOptions.Channel.PARTICLES); }
            public void hazard(FloorHazard.Type type) {
                if(developer.ignoreDamage || dash.immuneToDirectHit() || type==FloorHazard.Type.SPIKE && economy.trapImmune()
                        || type==FloorHazard.Type.FIRE && economy.fireImmune()
                        || type==FloorHazard.Type.SPORE && economy.poisonImmune()) return;
                if(type==FloorHazard.Type.SPORE) vitals.applyPoison();
                else damagePlayer(1);
            }
            public ReflectShield reflector() { return reflect; }
            public void hurt(int damage) {
                if (dash.immuneToDirectHit()) return;
                if (training==null) { damagePlayer(damage); return; }
                training.hit(reflect);
                injuryTime=.24;
                weapons.restore(weapons.capacity());
            }
            public void bossZoneDamage(SlimeEncounter.ZoneElement element) {
                if(dash.immuneToDirectHit() || element==SlimeEncounter.ZoneElement.POISON && economy.poisonImmune()
                        || element==SlimeEncounter.ZoneElement.FIRE && economy.fireImmune()) return;
                damagePlayer(1);
            }
            public void reward(int coins,int energy) {
                vitals.coins+=coins;
                weapons.restore(energy);
                refreshWeaponHud();
            }
            public void cleared(Point2D p) {
                GameSound.CHEST.play();
                if (training!=null) {
                    shots.clearPellets();
                    if (training.step!=WorkshopTraining.Step.PASSAGE && !training.fightCleared())
                        battleDoors.close(training.area.room);
                    return;
                }
                economy.clearBattle();
                clearedRooms++;
                shots.clearPellets();
                economy.prepareChest(stageNumber,currentRoomId,gameMap.room(currentRoomId).kind()==RoomKind.ELITE?
                        RunEconomy.ChestKind.ELITE:RunEconomy.ChestKind.NORMAL);
                placeRewardChest(p,"清房宝箱","战斗奖励");
            }
        };
    }

    private void prepareFloor() {
        dash.thaw();playerSprite.setEffect(null);
        removeWorldEntities();
        solidBounds.clear();
        shots = new ShotField(solidBounds, ROOM_STUDY ? new Random(MeadowStudyRoom.SEED) : RandomGenerator.getDefault(), uiLayer);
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

    private void removeWorldEntities() {
        training=null;
        trainingHint=trainingDetail=trainingFeedback=trainingMarker=trainingMeterText=null;
        trainingMeterFill=null;
        trainingMeterPanel=null;
        studyRooms.clear();
        studyFerries.clear();
        interactables.clear();
        ferryHint = ferryPrompt = null;
        if(bossIntroduction!=null) {
            bossIntroduction.cancel();
            uiLayer.getChildren().remove(bossIntroduction.view());
            bossIntroduction=null;
        }
        treeOcclusion.clear();
        meadowLighting = null;
        practiceMeter = null;
        practiceReadout = null;
        practiceTarget = null;
        entranceButterfly=null;
        battleDoors=null;
        mimic=null;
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
        addWorldNode(ground,null,left,top,false);
        buildWalls(left, top, room.template().widthTiles(), room.template().heightTiles(), round, room.doorSides());
        var meadow=MeadowLayout.grow(room,meadowSeed,stageNumber==5 && room.kind()==RoomKind.EXIT);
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
            if (stageNumber==5 && room.kind()==RoomKind.EXIT || room.kind()==RoomKind.ELITE) continue;
            if(room.kind()==RoomKind.CHEST){
                Random outcome=new Random(gameMap.seed()^((long)room.id()*280049));
                int roll=outcome.nextInt(100);
                if(roll<35) {
                    SlotMachine slot=new SlotMachine(null,false,outcome.nextLong(),3);
                    themeMachines.put(room.id(),slot);
                    addFixture("主题机",x,y,slot.title(),"主题改件",Color.AQUAMARINE);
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
            if (side == DoorSide.EAST || side == DoorSide.WEST) {
                double firstExtent = width / 2;
                double nextExtent = next.template().widthTiles() * TILE / 2;
                double gapLeft = Math.min(centerX + side.dx() * firstExtent, nextX - side.dx() * nextExtent);
                double gapRight = Math.max(centerX + side.dx() * firstExtent, nextX - side.dx() * nextExtent);
                addBridge(gapLeft, centerY - 32, gapRight - gapLeft, true);
            } else {
                double firstExtent = height / 2;
                double nextExtent = next.template().heightTiles() * TILE / 2;
                double gapTop = Math.min(centerY + side.dy() * firstExtent, nextY - side.dy() * nextExtent);
                double gapBottom = Math.max(centerY + side.dy() * firstExtent, nextY - side.dy() * nextExtent);
                addBridge(centerX - 32, gapTop, gapBottom - gapTop, false);
            }
        }
    }

    private void addBridge(double x, double y, double length, boolean horizontal) {
        Canvas deck = art.bridge((int) length, horizontal);
        addWorldNode(deck, null, x, y, false);
        Color rail = Color.TRANSPARENT;
        if (horizontal) {
            addWorldNode(art.bridgeNearRail((int) length), null, x, y, false).setZIndex(depth(y + 56));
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
                Canvas wall = RoomLandscape.wallRun(art.paving, cells, row, first, col);
                addWorldNode(wall, null, x, y - RoomLandscape.WALL_RISE, false).setZIndex(depth(y + TILE));
            }
        }
    }

    private void revealMillersNote(Point2D at) {
        addFixture("rotor-note",at.getX(),at.getY(),"五轴工单",
                "五根轴一齐转，第一袋面才算磨好。给晒谷坪捎个信：今晚烤饼，给装箱的人留一块。",Color.GOLD);
        noticeText.setText("五轴齐鸣 · 北边的轴座里滑出一张工单");
        noticeTime=3;
        GameSound.INTERACT.play();
    }

    private void addFixture(String id, double x, double y, String title, String description, Color color) {
        boolean portal = id.equals("传送门") || id.equals("homeExit") || id.equals("workshopExit");
        ImageView object = art.fixture(portal ? "传送门" : switch(id){
            case "trainingExit"->"传送门";case "trainingChest","拟态箱"->"宝箱";case "主题机"->"改枪老虎机";case "能力选择"->"plant-pot";default->id;});
        Label caption = label(title, 12, "#fff2d6", true);
        caption.setStyle("-fx-background-color: rgba(24,26,25,.85); -fx-padding: 1 3;");
        double width = object.getFitWidth();
        caption.setTranslateY(object.getFitHeight() + 1);
        if (id.equals("商店")) {
            caption.translateYProperty().bind(caption.heightProperty().negate().subtract(2));
        }
        caption.translateXProperty().bind(caption.widthProperty().multiply(-0.5).add(width / 2));
        Group fixture = new Group(object);
        if(id.equals("主题机") || (workshop || training==null && currentRoomId==WorkshopTraining.Area.MACHINE.room.id()) && id.equals("改枪老虎机"))
            WorkshopPanel.circuit(fixture,width,object.getFitHeight(),weapons);
        settingsStore.visuals().lightFixture(fixture,id,width,object.getFitHeight());
        double top = y - object.getFitHeight() + (portal ? 0 : 6);
        Label prompt = interactionPrompt(11);
        prompt.translateXProperty().bind(prompt.widthProperty().multiply(-.5).add(width / 2));
        prompt.translateYProperty().bind(caption.translateYProperty().add(caption.heightProperty()).add(1));
        // Keep both lines above the foliage, including the live readout on the practice target.
        Group captions = new Group(caption, prompt);
        captions.setMouseTransparent(true);
        Entity captionEntity = addWorldNode(captions, null, x - width / 2, top, false);
        captionEntity.setZIndex(39000);
        Entity entity = addWorldNode(fixture, EntityType.INTERACTABLE, x - width / 2, top, false);
        if (portal) {
            entity.setZIndex(15000);
        } else if (id.equals("trainingChest") || id.equals("宝箱") || id.equals("首领宝箱") || id.equals("拟态箱")) {
            SolidBounds plinth = ArenaGrid.chestFootprint(x,y);
            addSolidShape(plinth.x(),plinth.y(),plinth.width(),plinth.height(),Color.TRANSPARENT);
            entity.setZIndex(depth(plinth.y()+plinth.height()/2));
        } else if (id.equals("商店")) {
            addSolidShape(x - 22, top + 51, 44, 9, Color.TRANSPARENT);
            entity.setZIndex(depth(top + 60));
        } else if (id.equals("改枪老虎机") || id.equals("主题机")) {
            // The forge's brick plinth occupies the bottom 22 px of its sprite.
            addSolidShape(x - 20, top + 54, 40, 22, Color.TRANSPARENT);
            entity.setZIndex(depth(top + 76));
        } else if (id.equals("试射靶")) {
            practiceMeter = new PracticeDamageMeter();
            practiceReadout = caption;
            practiceTarget = entity;
            caption.setText("DPS 0   累计 0");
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
        } else if (id.equals("harvest-mark")) {
            addSolidShape(x-width/2+3,top+4,width-6,object.getFitHeight()-5,Color.TRANSPARENT);
            entity.setZIndex(depth(y));
        }
        interactables.add(new Fixture(id, x, y, title, description, object,entity,captionEntity,prompt));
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
    }

    private final List<Fixture> interactables = new ArrayList<>();
    private final javafx.scene.effect.ColorAdjust frostTint=new javafx.scene.effect.ColorAdjust(.40,-.4,.3,.1);
    private final javafx.scene.effect.ColorAdjust vineBindTint=new javafx.scene.effect.ColorAdjust(.28,.45,-.12,.05);

    private void attachPlayer() {
        upIdleLead = 0;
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
        reflect.enterRoom(stageNumber,currentRoomId);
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
        HBox status = new HBox(16,
                vital("♥", "生命", "#f08a79"),
                vital("◆", "护盾", "#8bc9ec"),
                vital("ϟ", "能量", "#edce83"));
        status.setId("hud-vitals");
        hudSurface(status);

        waveText = label("", 16, "#edce83", true);
        waveText.setId("hud-wave");
        waveText.setVisible(false);
        waveText.managedProperty().bind(waveText.visibleProperty());
        VBox topLeft = new VBox(4, status, waveText);

        coinsText = label("", 14, "#eef0de", false);
        ticketText = label("", 14, "#eef0de", false);
        walletIcon = hudIcon("◈");
        HBox wallet = new HBox(8, walletIcon, coinsText, hudIcon("▣"), ticketText);
        wallet.setAlignment(Pos.CENTER_RIGHT);
        activeFloorLabel = label(activeFloor, 16, "#eef0de", true);
        VBox navigation = new VBox(4, activeFloorLabel, wallet);
        navigation.setAlignment(Pos.TOP_RIGHT);
        navigation.setId("hud-navigation");
        hudSurface(navigation);

        weaponLabel = label("", 16, "#eef0de", true);
        weaponHudIcon.setSmooth(false);
        HBox weapon = new HBox(8, weaponHudIcon, weaponLabel);
        weapon.setAlignment(Pos.CENTER_LEFT);
        beltText = label("", 14, "#eef0de", false);
        defenseText = label("", 14, "#bed0bf", false);
        VBox equipment = new VBox(4, weapon, beltText, defenseText);
        equipment.setId("hud-equipment");
        hudSurface(equipment);

        noticeText = label("", 16, "#edce83", true);
        noticeText.setVisible(false);
        noticeText.managedProperty().bind(noticeText.visibleProperty());
        noticeTime = 0;
        VBox lowerLeft = new VBox(4, noticeText, equipment);
        if (!studyFerries.isEmpty()) {
            ferryHint = label("", 16, "#f3de9e", true);
            ferryHint.setVisible(false);
            ferryHint.managedProperty().bind(ferryHint.visibleProperty());
            ferryPrompt = interactionPrompt(14);
            ferryPrompt.managedProperty().bind(ferryPrompt.visibleProperty());
            lowerLeft.getChildren().add(1, new VBox(1, ferryHint, ferryPrompt));
        }

        miniMap.setWidth(200);
        miniMap.setHeight(116);
        miniMap.setMouseTransparent(true);
        mapExpanded = false;
        combatHud = new CombatHudLayout(getAppWidth(), getAppHeight(), topLeft, navigation, lowerLeft,
                gameMap == null ? null : miniMap);
        uiLayer.getChildren().add(combatHud);
        if (boss != null) boss.aimEnergyTrailAt(energyBar.getParent());
        lastHealth = lastShield = lastShieldCapacity = lastCoins = -1;
        refreshWeaponHud();
        updateCombatHud();
        drawRoomMap();
    }

    private VBox vital(String symbol, String name, String color) {
        Label value = label("", 16, "#eef0de", true);
        ImageView icon = hudIcon(symbol);
        var caption = label(name, 12, "#bed0bf", false);
        HBox heading = new HBox(4, icon, caption);
        heading.setAlignment(Pos.CENTER_LEFT);
        HBox meter = new HBox(1);
        if (symbol.equals("ϟ")) {
            energyLabel = value;
            energyBar = new Rectangle(62, 4, Color.web(color));
            meter.getChildren().add(energyBar);
            meter.setPrefWidth(62);
        } else {
            for (int i = 0; i < 6; i++) meter.getChildren().add(new Rectangle(9, 4, Color.web(color)));
            if (symbol.equals("♥")) {heartText = value; heartMeter = meter;}
            else {shieldText = value; shieldMeter = meter;}
        }
        return new VBox(2, heading, value, meter);
    }

    private ImageView hudIcon(String symbol) {
        ImageView icon = art.icon(symbol);
        icon.setFitWidth(16);
        icon.setFitHeight(16);
        icon.setSmooth(false);
        return icon;
    }

    private void hudSurface(javafx.scene.layout.Region node) {
        node.setPadding(new Insets(8, 12, 8, 12));
        GameUi.panel(node);
    }

    private ImageView walletIcon;
    private void updateCombatHud() {
        if (lastHealth!=vitals.health) {setMeter(heartText,heartMeter,vitals.health,vitals.maxHealth);lastHealth=vitals.health;}
        int shieldCapacity=vitals.shieldCapacity();
        if (lastShield!=vitals.shield || lastShieldCapacity!=shieldCapacity) {
            setMeter(shieldText,shieldMeter,vitals.shield,shieldCapacity);
            lastShield=vitals.shield;
            lastShieldCapacity=shieldCapacity;
        }
        if (lastCoins!=vitals.coins) {
            if(lastCoins>=0 && vitals.coins>lastCoins && shots!=null && walletIcon.getScene()!=null) {
                var bounds=walletIcon.getBoundsInLocal();
                var center=uiLayer.sceneToLocal(walletIcon.localToScene(bounds.getCenterX(),bounds.getCenterY()));
                shots.effects.collectCoins(center.getX(),center.getY());
            }
            coinsText.setText(vitals.coins+" 金币");lastCoins=vitals.coins;
        }
        ticketText.setText(tickets+" 改枪券");
        beltText.setText("随身药  [F]  "+economy.slotText()
                +(economy.effectText().isEmpty()?"":"\n"+economy.effectText()));
        String shieldState = reflect.overheated() ? "过热，松开右键" : !weapons.hasEnergy() ? "能量耗尽" :
                reflect.raised() ? "展开中" : "长按格挡";
        defenseText.setText("能量盾  [右键]  "+shieldState);
        String state=battle==null?"":battle.status();
        waveText.setVisible(!state.isEmpty());
        if (!waveText.getText().equals(state)) waveText.setText(state);
    }
    private void setMeter(Label text,HBox bar,int n,int max) {
        text.setText(n+" / "+max);
        while(bar.getChildren().size()<max) bar.getChildren().add(new Rectangle(9,4,((Rectangle)bar.getChildren().getFirst()).getFill()));
        for(int i=0;i<max;i++) bar.getChildren().get(i).setOpacity(i<n?1:.18);
    }

    private void drawRoomMap() {
        if (gameMap == null || exploration == null || miniMap.getScene() == null) return;
        GraphicsContext g = miniMap.getGraphicsContext2D();
        double width = miniMap.getWidth();
        double height = miniMap.getHeight();
        g.clearRect(0, 0, width, height);
        g.setImageSmoothing(false);
        g.setFill(Color.color(0.08, 0.13, 0.12, 0.94));
        g.fillRect(0, 0, width, height);
        drawMapContents(g, 18, 23, width - 36, height - 45);
    }

    private void drawMapContents(GraphicsContext g, double left, double top, double width, double height) {
        boolean fullMap = developer.showFullMap;
        List<RoomNode> visible = fullMap ? gameMap.rooms()
                : gameMap.rooms().stream().filter(room -> exploration.isRevealed(room.id())).toList();
        if (visible.isEmpty()) return;
        int minX = gameMap.rooms().stream().mapToInt(RoomNode::gridX).min().orElse(0);
        int maxX = gameMap.rooms().stream().mapToInt(RoomNode::gridX).max().orElse(1);
        int minY = gameMap.rooms().stream().mapToInt(RoomNode::gridY).min().orElse(0);
        int maxY = gameMap.rooms().stream().mapToInt(RoomNode::gridY).max().orElse(1);
        double unitX = width / Math.max(1, maxX - minX + 1);
        double unitY = height / Math.max(1, maxY - minY + 1);
        double unit = Math.min(unitX, unitY);
        double offsetX = left + (width - (maxX - minX + 1) * unit) / 2;
        double offsetY = top + (height - (maxY - minY + 1) * unit) / 2;
        for (RoomNode room : visible) for (int neighborId : gameMap.adjacency().get(room.id())) {
            if (room.id() > neighborId) continue;
            if (!fullMap && (!exploration.isRevealed(neighborId)
                    || (!exploration.isVisited(room.id()) && !exploration.isVisited(neighborId)))) continue;
            RoomNode neighbor = gameMap.room(neighborId);
            g.setStroke(Color.web("#a9b78d"));
            g.setLineWidth(mapExpanded ? 5 : 2.5);
            g.strokeLine(offsetX + (room.gridX() - minX + 0.5) * unit, offsetY + (room.gridY() - minY + 0.5) * unit,
                    offsetX + (neighbor.gridX() - minX + 0.5) * unit, offsetY + (neighbor.gridY() - minY + 0.5) * unit);
        }
        for (RoomNode room : visible) {
            double x = offsetX + (room.gridX() - minX + 0.5) * unit;
            double y = offsetY + (room.gridY() - minY + 0.5) * unit;
            double box = Math.min(mapExpanded ? 35 : 17, Math.floor(unit * .59));
            boolean showKind = fullMap || exploration.isVisited(room.id());
            g.setFill(showKind ? mapColor(room.kind()) : Color.web("#18221f"));
            g.setStroke(room.id() == currentRoomId ? Color.WHITE : Color.web("#9baa89"));
            g.setLineWidth(room.id() == currentRoomId ? 3 : 1.4);
            if (room.template().shape() == RoomShape.CIRCLE) g.fillOval(x - box / 2, y - box / 2, box, box);
            else g.fillRect(x - box / 2, y - box / 2, box, box);
            if (room.template().shape() == RoomShape.CIRCLE) g.strokeOval(x - box / 2, y - box / 2, box, box);
            else g.strokeRect(x - box / 2, y - box / 2, box, box);
            if (showKind) art.mapMarker(g, room.kind(), x, y, Math.min(mapExpanded ? 16 : 8, (int)box - 2));
        }
    }

    private void toggleMap() {
        if (gameMap == null || inBattle()) return;
        mapExpanded = !mapExpanded;
        setMode(mapExpanded ? RunMode.MAP : RunMode.PLAYING);
        combatHud.expandMap(mapExpanded);
        drawRoomMap();
    }

    private Label interactionPrompt(int size) {
        Label prompt = label(INTERACT_HINT, size, "#ffe4a0", true);
        prompt.setStyle("-fx-background-color: rgba(24,26,25,.90); -fx-padding: 1 4;");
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
                    case "harvest-mark" -> 51;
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
        for (Fixture fixture : interactables)
            fadePrompt(fixture.prompt(), fixture == target.fixture(), dt);
        if (ferryHint == null) return;
        var status = target.ferryStatus();
        fadePrompt(ferryPrompt, status.actionable(), dt);
        if (status != MeadowFerry.Status.NONE) ferryHint.setText(status.caption);
        ferryHint.setVisible(status != MeadowFerry.Status.NONE || ferryPrompt.isVisible());
        ferryHint.setOpacity(status == MeadowFerry.Status.NONE ? ferryPrompt.getOpacity() : 1);
    }

    private static void fadePrompt(Label prompt, boolean active, double dt) {
        double opacity = Math.clamp(prompt.getOpacity() + (active ? dt / .12 : -dt / .24), 0, 1);
        prompt.setOpacity(opacity);
        prompt.setVisible(opacity > 0);
    }

    private void tryInteract() {
        if (training!=null && training.readyForFight() && mode==RunMode.PLAYING
                && floorTransfer==null) {
            showTrainingFightBriefing();
            return;
        }
        var target = interactionTarget();
        if (target.ferryStatus().actionable()) {
            studyFerries.get(currentRoomId).interact(playerX, playerY);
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
            case "homeExit" -> transferTo("独立改枪层", this::showWorkshop);
            case "workshopExit" -> {
                if (stageNumber==1) { trainingMenu(); break; }
                requestWorkshopDeparture();
            }
            case "trainingChest" -> {
                if (training.step==WorkshopTraining.Step.CHEST) {
                    art.showOpenedChest(closest.sprite());
                    GameSound.CHEST.play();
                    chestEffects.play("pickups/chest-open",closest.x(),closest.y()-28,72,3.7);
                    economy.putInBelt(RunEconomy.Potion.ENERGY_SMALL);
                    training.step=WorkshopTraining.Step.SUPPLY;
                    fadePrompt(closest.prompt(),false,.24);
                    updateCombatHud();
                }
            }
            case "trainingExit" -> leaveTraining(true);
            case "改枪老虎机","主题机" -> {
                GameSound.INTERACT.play();
                boolean practice=training!=null && training.area==WorkshopTraining.Area.MACHINE;
                if (practice && training.step==WorkshopTraining.Step.MACHINE && machine.prizes().isEmpty()) tickets=1;
                if(!workshop && !practice && closest.id().equals("改枪老虎机")) {showInteraction("家用工作台","前往工坊可以安装改件。");break;}
                var slot=workshop || practice ? machine : themeMachines.get(currentRoomId);
                panel(WorkshopPanel.create(slot,weapons,()->tickets,()->tickets--,()->{
                    refreshStats();
                    var group=(Group)closest.entity().getViewComponent().getChildren().getFirst();
                    WorkshopPanel.circuit(group,closest.sprite().getFitWidth(),closest.sprite().getFitHeight(),weapons);
                    if (practice && training.step==WorkshopTraining.Step.MACHINE
                            && java.util.Arrays.stream(WeaponMod.Slot.values()).anyMatch(part->weapons.installed(part)!=null))
                        training.passage("改件已安装 · 东门开启");
                },this::closeInteraction,pixelFontFamily,settingsStore.visuals()));
            }
            case "能力选择" -> showPassives();
            case "拟态箱" -> startMimic(closest);
            case "试射靶", "rotor-note" -> showInteraction(closest.title(), closest.description());
            case "harvest-mark" -> {
                GameSound.INTERACT.play();
                showInteraction("箱缝里的纸条", "青盖装空袋，金盖留新谷。谷晒好就装车，等第一袋面回来，就在这里烤饼。");
            }
            case "商店" -> {
                GameSound.INTERACT.play();
                panel(EconomyPanel.shop(economy,economy.shop(stageNumber,currentRoomId),this::refreshStats,this::closeInteraction,pixelFontFamily));
            }
            case "传送门" -> {
                setMode(RunMode.INTERACTION);
                String next=nextDestination();
                showOverlay("出口传送门", "目的地 · "+next+"    通关奖励 1 张改枪券", List.of(
                        button("确认传送", () -> transferTo(next, this::advanceStage), true),
                        button("继续探索", this::closeInteraction, false)));
                modalOverlay = menuOverlay;
            }
            default -> showInteraction(closest.title(), closest.description());
        }
    }

    private void refreshStats() {equip(weapons.equipped());updateCombatHud();}
    private void panel(VBox content) {
        setMode(RunMode.INTERACTION);
        modalOverlay=centeredOverlay(content);
        modalOverlay.setStyle("-fx-background-color: rgba(8,16,15,.76);");
        uiLayer.getChildren().add(modalOverlay);
        GameUi.navigation(modalOverlay, !WorkshopPanel.ID.equals(content.getId()));
    }
    private void showPassives() {
        panel(EconomyPanel.passives(economy,stageNumber,this::refreshStats,this::closeInteraction,pixelFontFamily));
    }
    private void placeRewardChest(Point2D preferred,String title,String description) {
        RoomNode room = gameMap.room(currentRoomId);
        ArenaGrid arena = new ArenaGrid(room,solidBounds);
        Point2D site = arena.rewardSite(preferred,new Point2D(playerX,playerY));
        String chestId = room.kind()==RoomKind.EXIT && bossDefeated ? "首领宝箱" : "宝箱";
        addFixture(chestId,site.getX(),site.getY(),title,description,Color.GOLD);
    }

    private void startMimic(Fixture fixture) {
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
        mimic=new MimicFight(new Point2D(fixture.x(),fixture.y()),stageNumber,open,new ArenaGrid(room,solidBounds),shots,combatWorld,()->{
            var at=mimic.feet();mimic=null;battleDoors.open();economy.enemyDefeated();combatWorld.reward(8,0);combatWorld.cleared(at);
        });
    }

    private String nextDestination() {
        return switch (stageNumber) {
            case 5 -> "草坪结算";
            case 2, 4 -> "独立改枪层";
            default -> "草坪 1-" + (stageNumber + 1);
        };
    }

    private void requestWorkshopDeparture() {
        if (!economy.passivePending(stageNumber)) {
            leaveWorkshop();
            return;
        }
        setMode(RunMode.INTERACTION);
        showOverlay("离开工坊","还有一项被动能力可以领取。",List.of(
                button("选择能力",()->{closeInteraction();showPassives();},true),
                button("直接离开",this::leaveWorkshop,false),
                button("留下",this::closeInteraction,false)));
        modalOverlay=menuOverlay;
    }

    private void leaveWorkshop() {
        transferTo("草坪 1-" + stageNumber, () -> startLevel(runSeed + stageNumber - 1));
    }

    private void transferTo(String destination, Runnable loadFloor) {
        if (floorTransfer != null) return;
        if (mode == RunMode.INTERACTION) uiLayer.getChildren().remove(modalOverlay);
        setMode(RunMode.TRANSFER);
        GameSound.TELEPORT.play();
        floorTransfer = new FloorTransfer(getAppWidth(), getAppHeight(), pixelFontFamily, destination, () -> {
            loadFloor.run();
            arrivalMode = mode;
            mode = RunMode.TRANSFER;
        });
        transferLayer.getChildren().add(floorTransfer.view);
        floorTransfer.view.requestFocus();
    }

    private void advanceStage() {
        tickets++;
        if(stageNumber==5) {
            result(true);
            return;
        }
        stageNumber++;
        if(stageNumber==3 || stageNumber==5) showWorkshop();
        else startLevel(runSeed+stageNumber-1);
    }

    private void result(boolean won) {
        (won? GameSound.VICTORY : GameSound.DEFEAT).play();
        setMode(RunMode.DEFEAT);
        String summary="草坪 1-"+stageNumber+"   ·   清房 "+clearedRooms+"   ·   开箱 "+chestsTaken+"   ·   "+vitals.coins+" 金币"
                +"\n"+weapons.loadoutText()+"\n"+economy.passiveText();
        showOverlay(won?"草坪通关":"本局结束",summary,List.of(button("重新开始",this::startNewGame,true),button("返回标题",this::showTitle,false)));
    }
    private boolean bossMusicActive() {
        return bossIntroduction!=null || boss!=null && !bossDefeated && (boss.active() || boss.finished());
    }
    private boolean inBattle() {
        return mimic!=null || battle!=null && battle.locked() || bossMusicActive();
    }

    private void startBoss(RoomNode room) {
        if(boss!=null) return;
        Point2D center=new Point2D(room.centerX()*16,room.centerY()*16);
        boss=new SlimeBattle(center,shots,combatWorld,()->{
            if(vitals.health==0 || bossDefeated) return;
            economy.bossDefeated();
            bossDefeated=true;battleDoors.open();economy.clearBattle();clearedRooms++;
            uiLayer.getChildren().remove(bossHud);
            placeRewardChest(center.add(48,32),"首领宝箱","草坪战利品");
            addFixture("传送门",center.getX(),center.getY(),"草坪出口","领取奖励并结束探险",Color.AQUAMARINE);
            music.silenceAfterBoss();
        });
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
        bossIntroduction=new SlimeIntroduction(pixelFontFamily,()->{
            uiLayer.getChildren().remove(bossIntroduction.view());
            bossIntroduction=null;
            if(vitals.health>0 && !bossDefeated && boss!=null) boss.activate();
            updateMusic();
        });
        bossIntroduction.view().setPrefSize(getAppWidth(),getAppHeight());
        uiLayer.getChildren().add(bossIntroduction.view());
        bossIntroduction.play();
        updateMusic();
    }

    private void checkRoomTransition() {
        if (gameMap == null || currentRoomId < 0) return;
        // playerX/Y locate the feet while the 96 px sprite extends above them.
        Point2D playerCenter = new Point2D(playerX, playerY);
        for (int neighborId : gameMap.adjacency().get(currentRoomId)) {
            RoomNode room = gameMap.room(currentRoomId);
            RoomNode next = gameMap.room(neighborId);
            if (RoomEntryTrigger.entered(room, next, playerCenter)) {
                currentRoomId = neighborId;
                reflect.enterRoom(stageNumber,neighborId);
                parryFeedback.clear();
                exploration.enter(neighborId);
                if (!mapHintShown && next.doors().size()>2) {
                    mapHintShown=true;
                    noticeText.setText("前方有岔路，按 Tab 查看地图，再按一次收起");
                    noticeTime=6;
                }
                if(stageNumber==5 && next.kind()==RoomKind.EXIT && !bossDefeated) beginBossIntroduction(next);
                if (battle!=null) {
                    battle.enter(neighborId,new Point2D(playerX,playerY));
                    if(battle.locked()) {GameSound.GATE.play();economy.beginBattle();}
                }
                var layout = MeadowStudyLayout.forRoom(next);
                if (ROOM_STUDY && layout!=null) studyCheckpoint = layout;
                activeFloor = "1-"+stageNumber+"  ·  " + (layout==null ? roomName(next.kind()) : layout.title);
                if (activeFloorLabel != null) activeFloorLabel.setText(activeFloor);
                drawRoomMap();
                return;
            }
        }
    }

    private void showInteraction(String title, String body) { showInteraction(title, body, "#e7c873", "关闭"); }

    private void showInteraction(String title, String body, String accent, String closeText) {
        setMode(RunMode.INTERACTION);
        interactionTitle = label(title, 27, accent, true);
        interactionBody = label(body, 16, "#d9dfd0", false);
        interactionBody.setWrapText(true);
        interactionBody.setMaxWidth(520);
        interactionClose = button(closeText, this::closeInteraction, true);
        VBox panel = new VBox(20, interactionTitle, interactionBody, interactionClose);
        panel.setAlignment(Pos.CENTER);
        panel.setPadding(new Insets(34));
        panel.setMaxWidth(620);
        panel.setStyle("-fx-background-color: rgba(24,35,31,0.98); -fx-border-color: #b7ba8b; -fx-border-width: 2; -fx-background-radius: 0;");
        modalOverlay = centeredOverlay(panel);
        modalOverlay.setStyle("-fx-background-color: rgba(7,12,10,0.65);");
        uiLayer.getChildren().add(modalOverlay);
        StackPane.setAlignment(panel, Pos.CENTER);
        GameUi.navigation(modalOverlay);
    }

    private void closeInteraction() {
        chestPanelDelay=0;
        uiLayer.getChildren().remove(modalOverlay);
        setMode(RunMode.PLAYING);
    }

    private void handleEscape() {
        if (mode == RunMode.LOADOUT) { showPause(); return; }
        if (mode == RunMode.MOD_TEST) { showDeveloperOptions(); return; }
        if (mode == RunMode.SETTINGS) { closeSettings(); return; }
        if (mode == RunMode.INTERACTION) { closeInteraction(); return; }
        if (mode == RunMode.MAP) { toggleMap(); return; }
        if (mode == RunMode.PLAYING) showPause();
        else if (mode == RunMode.PAUSED) resume();
    }

    private StackPane centeredOverlay(VBox panel) {
        panel.setMaxSize(VBox.USE_PREF_SIZE, VBox.USE_PREF_SIZE);
        StackPane overlay = new StackPane(panel);
        overlay.setPrefSize(getAppWidth(), getAppHeight());
        return overlay;
    }

    private void showPause() {
        setMode(RunMode.PAUSED);
        if (training!=null) {
            showOverlay("练习暂停","可从工坊传送门再次开始练习。",List.of(
                    actionRow("继续练习",this::resume),
                    actionRow("跳过本站",()->{resume();skipTrainingStep();}),
                    actionRow("返回工坊",()->leaveTraining(false))));
            return;
        }
        showOverlay("暂停", activeFloor+"  ·  种子 "+runSeed+"\n"+economy.passiveText(), List.of(
                actionRow("继续游戏", this::resume),
                actionRow("已安装配件", this::showLoadout),
                actionRow("设置", () -> showSettings(true)),
                actionRow("开发者选项", this::showDeveloperOptions),
                actionRow("返回标题", ()->confirmLeave(false)),
                actionRow("退出游戏", ()->confirmLeave(true))));
    }

    private void showLoadout() {
        setMode(RunMode.LOADOUT);
        uiLayer.getChildren().remove(menuOverlay);
        var back = button("返回暂停菜单", this::showPause, false);
        var panel = new LoadoutPanel(weapons, pixelFontFamily, back);
        menuOverlay = centeredOverlay(panel);
        menuOverlay.setStyle("-fx-background-color: rgba(7,12,10,0.78);");
        uiLayer.getChildren().add(menuOverlay);
        GameUi.navigation(menuOverlay);
    }

    private void showDeveloperOptions() {
        setMode(RunMode.PAUSED);
        if(menuOverlay!=null) uiLayer.getChildren().remove(menuOverlay);
        Label title=label("开发者选项",28,"#f2e9d0",true);
        Label note=label("仅当前运行会话生效",13,"#aebcaf",false);
        HBox floors = new HBox(6);
        for (int stage = 1; stage <= 5; stage++) {
            final int destination = stage;
            floors.getChildren().add(button("1-" + stage, () -> {
                stageNumber = destination;
                GameSound.TELEPORT.play();
                startLevel(runSeed + destination - 1);
            }, false));
        }
        floors.getChildren().add(button("改枪房", () -> {
            GameSound.TELEPORT.play();
            showWorkshop();
        }, false));
        Button complete = button("完成当前房间", () -> {
            completeCurrentRoom();
            resume();
        }, false);
        complete.setDisable(!inBattle() && dormantMimicInRoom() == null);
        Button unlockWeapons = button("获得全部武器", () -> {
            weapons.unlockAll();
            refreshStats();
            showDeveloperOptions();
        }, false);
        unlockWeapons.setDisable(weapons.unlockedWeapons().containsAll(WeaponState.WEAPONS));
        VBox options=new VBox(12,title,note,
                developerToggle("无限能量",developer.infiniteEnergy,value->developer.infiniteEnergy=value),
                developerToggle("无限生命",developer.infiniteHealth,value->developer.infiniteHealth=value),
                developerToggle("无视伤害判定",developer.ignoreDamage,value->developer.ignoreDamage=value),
                developerToggle("一击必杀",developer.oneHitKill,value->{
                    developer.oneHitKill=value;
                    if(shots!=null) shots.setOneHitKill(value);
                }),
                unlockWeapons,
                developerToggle("显示全图所有房间", developer.showFullMap, value -> {
                    developer.showFullMap = value;
                    drawRoomMap();
                }),
                developerToggle("显示实时 FPS (F3)", developer.showFps, this::setFpsVisible),
                button("配件测试", this::showModTest, false),
                label("传送到草坪层", 18, "#f2e9d0", true),
                label("重新载入所选层，从入口出发，保留随身物品。", 13, "#aebcaf", false),
                floors, complete,
                button("返回暂停菜单",this::showPause,true));
        options.setAlignment(Pos.CENTER_LEFT);
        options.setPadding(new Insets(30,40,30,40));
        options.setStyle("-fx-background-color: rgba(24,35,31,0.98); -fx-border-color: #b7ba8b; -fx-border-width: 2;");
        menuOverlay=centeredOverlay(options);
        menuOverlay.setAlignment(Pos.CENTER);
        menuOverlay.setStyle("-fx-background-color: rgba(7,12,10,0.78);");
        uiLayer.getChildren().add(menuOverlay);
        GameUi.navigation(menuOverlay);
    }

    private void showModTest() {
        setMode(RunMode.MOD_TEST);
        uiLayer.getChildren().remove(menuOverlay);
        var test = new ModTestPanel(weapons, pixelFontFamily, this::refreshTestLoadout,
                button("返回开发者选项", this::showDeveloperOptions, false),
                button("继续游戏", this::resume, true));
        menuOverlay = centeredOverlay(test);
        menuOverlay.getStyleClass().add("game-veil");
        GameUi.theme(menuOverlay);
        uiLayer.getChildren().add(menuOverlay);
        GameUi.navigation(menuOverlay);
    }

    private void refreshTestLoadout() {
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
        if (gameMap == null || vitals.health <= 0) return;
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
        showOverlay("结束本局","本局探索会结束。",List.of(button("继续游戏",this::resume,true),
                button(exit?"确认退出":"确认返回标题",exit?this::exitGame:this::showTitle,false)));
        modalOverlay=menuOverlay;
    }
    private void resume() {
        uiLayer.getChildren().remove(menuOverlay);
        setMode(RunMode.PLAYING);
    }

    private void setVolume(double value) {
        settingsStore.setVolume(value);
        getSettings().setGlobalMusicVolume(value);
        getSettings().setGlobalSoundVolume(value);
    }

    private void addAudioSlider(VBox controls,String title,double initial,
                                java.util.function.DoubleConsumer update,String id) {
        Label name=label(title,15,"#d9e3cf",false);
        Label amount=label("",14,"#bbd5c2",false);
        javafx.scene.layout.Region spacer=new javafx.scene.layout.Region();
        HBox.setHgrow(spacer,javafx.scene.layout.Priority.ALWAYS);
        HBox caption=new HBox(name,spacer,amount);
        Slider slider=new Slider(0,1,initial);
        slider.setCursor(art.adjust);
        slider.setBlockIncrement(.05);
        slider.setAccessibleText(title);
        slider.setId(id);
        amount.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(
                ()->Math.round(slider.getValue()*100)+"%",slider.valueProperty()));
        slider.valueProperty().addListener((o,a,b)->update.accept(b.doubleValue()));
        controls.getChildren().addAll(caption,slider);
    }

    private void closeSettings() {
        if (settingsFromPause) showPause();
        else showTitle();
    }

    private void showSettings(boolean fromPause) {
        settingsFromPause = fromPause;
        setMode(RunMode.SETTINGS);
        if (menuOverlay != null) uiLayer.getChildren().remove(menuOverlay);
        Label title = label("设置", 30, "#f2e9d0", true);
        fullscreenToggle = new CheckBox("无边框全屏");
        fullscreenToggle.setCursor(art.hand);
        fullscreenToggle.setFont(Font.font(pixelFontFamily, 16));
        fullscreenToggle.setSelected(fullscreen);
        fullscreenToggle.setTextFill(Color.web("#e8e7d5"));
        fullscreenToggle.selectedProperty().addListener((obs, oldValue, selected) -> applyWindowMode(selected));
        VBox controls = new VBox(9);
        addAudioSlider(controls,"总音量",settingsStore.volume(),this::setVolume,"audio-master");
        addAudioSlider(controls,"动作音效",settingsStore.actionVolume(),settingsStore::setActionVolume,"audio-actions");
        addAudioSlider(controls,"界面音效",settingsStore.uiVolume(),settingsStore::setUiVolume,"audio-ui");
        addAudioSlider(controls,"背景音乐",settingsStore.musicVolume(),settingsStore::setMusicVolume,"audio-music");
        controls.getChildren().add(fullscreenToggle);
        for (var channel:VisualOptions.Channel.values()) {
            Label name=label(channel.label,15,"#d9e3cf",false);
            Label amount=label("",14,"#bbd5c2",false);
            javafx.scene.layout.Region spacer=new javafx.scene.layout.Region();
            HBox.setHgrow(spacer,javafx.scene.layout.Priority.ALWAYS);
            HBox caption=new HBox(name,spacer,amount);
            Slider slider=new Slider(0,1,settingsStore.visuals().get(channel));
            slider.setCursor(art.adjust);
            slider.setBlockIncrement(.05);
            slider.setAccessibleText(channel.label);
            slider.setId(channel.key);
            amount.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(
                    ()->Math.round(slider.getValue()*100)+"%",slider.valueProperty()));
            slider.valueProperty().addListener((o,a,b)->settingsStore.visuals().set(channel,b.doubleValue()));
            controls.getChildren().addAll(caption,slider);
        }
        var scroll=new ScrollPane(controls);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setPrefViewportHeight(460);
        scroll.setMaxHeight(460);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        Button back = button("返回", this::closeSettings, true);
        VBox panel = new VBox(16, title, scroll, back);
        panel.setAlignment(Pos.CENTER_LEFT);
        panel.setPadding(new Insets(34));
        panel.setMinWidth(460);
        GameUi.panel(panel);
        menuOverlay = centeredOverlay(panel);
        menuOverlay.setAlignment(Pos.CENTER);
        menuOverlay.setStyle("-fx-background-color: rgba(7,12,10,0.78);");
        uiLayer.getChildren().add(menuOverlay);
        GameUi.navigation(menuOverlay);
    }

    private Button actionRow(String text, Runnable action) { return button(text, action, false); }

    private void showOverlay(String titleText, String subtitleText, List<Button> buttons) {
        if (menuOverlay != null) uiLayer.getChildren().remove(menuOverlay);
        Label title = label(titleText, 32, "#f2e9d0", true);
        Label subtitle = label(subtitleText, 14, "#c3ccbc", false);
        VBox panel = new VBox(16, title, subtitle);
        panel.setAlignment(Pos.CENTER);
        panel.getChildren().addAll(buttons);
        panel.setPadding(new Insets(35, 48, 35, 48));
        panel.setStyle("-fx-background-color: rgba(24,35,31,0.98); -fx-border-color: #b7ba8b; -fx-border-width: 2; -fx-background-radius: 0;");
        menuOverlay = centeredOverlay(panel);
        menuOverlay.setStyle("-fx-background-color: rgba(7,12,10,0.78);");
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
        button.setOnAction(event -> {
            if (mode == RunMode.TRANSFER) return;
            GameSound.MENU.play();
            action.run();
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
            case EXIT -> Color.web("#5e827a");
        };
    }

    private Color mapColor(RoomKind kind) {
        return switch (kind) {
            case ENTRANCE -> Color.web("#a5c67c");
            case COMBAT -> Color.web("#8ea987");
            case CHEST -> Color.web("#e5be68");
            case SHOP -> Color.web("#7ed0a0");
            case ELITE -> Color.web("#e47c63");
            case EXIT -> Color.web("#83ded0");
        };
    }

    private String roomName(RoomKind kind) {
        return switch (kind) {
            case ENTRANCE -> "安全入口";
            case COMBAT -> "草坪房间";
            case CHEST -> "宝箱房";
            case SHOP -> "商店";
            case ELITE -> "精英房";
            case EXIT -> stageNumber==5?"三史莱姆":"传送门";
        };
    }

    @Override
    protected void onExit() { music.close(); }

    private void exitGame() { getGameController().exit(); }

    public static void main(String[] args) { launch(args); }

    private record Fixture(String id, double x, double y, String title, String description,
                           ImageView sprite, Entity entity, Entity captionEntity, Label prompt) { }
}
