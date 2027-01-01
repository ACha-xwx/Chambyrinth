package com.chambyrinth;

import com.almasb.fxgl.app.GameApplication;
import com.almasb.fxgl.dsl.FXGL;
import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Labeled;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderStrokeStyle;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import static com.chambyrinth.GrassPlaythrough.*;

/** Headed checks against the production scene. Checkpoints position the player at fixtures
 * and seed room/economy states. Input, rewards, installations and screen transitions are live. */
public final class UiDesignPlaythrough {
    private record LoopChestRoll(int coins, int tickets, RunEconomy.Potion waiting,
                                 WeaponState.Profile weapon, WeaponMod part) {}
    private static final int WIDTH = Integer.getInteger("ui.width",1280);
    private static final int HEIGHT = WIDTH*9/16;
    private static final boolean TRAINING_KEYCAPS = Boolean.getBoolean("ui.trainingKeycaps");
    private static final boolean COMBAT_HUD = Boolean.getBoolean("ui.combatHud");
    private static final boolean PAUSE_MENU = Boolean.getBoolean("ui.pauseMenu");
    private static final boolean PAUSE_SUBMENUS = Boolean.getBoolean("ui.pauseSubmenus");
    private static final boolean UI_DETAILS = Boolean.getBoolean("ui.details");
    private static final boolean REMAINING_FRAMES = Boolean.getBoolean("ui.remainingFrames");
    private static final boolean PORTAL_TRANSFER = Boolean.getBoolean("ui.portalTransfer");
    private static final boolean TRAINING_SWEEP = Boolean.getBoolean("ui.trainingSweep");
    private static final boolean TRAINING_HUD = Boolean.getBoolean("ui.trainingHud");
    private static final Path OUT = PORTAL_TRANSFER ? Path.of("target", "portal-transfer-qa")
            : TRAINING_SWEEP ? Path.of("target", "training-sweep-qa")
            : TRAINING_HUD ? Path.of("target", "training-hud-qa")
            : REMAINING_FRAMES ? Path.of("target", "remaining-frames-qa")
            : UI_DETAILS ? Path.of("target", "ui-polish-qa")
            : PAUSE_MENU || PAUSE_SUBMENUS ? Path.of("target", "pause-menu-qa")
            : COMBAT_HUD ? Path.of("target", "combat-hud-qa")
            : TRAINING_KEYCAPS ? Path.of("target", "training-keycaps-qa")
            : Path.of("target", "ui-review", WIDTH+"x"+HEIGHT);
    private static final boolean SAMPLES = Boolean.getBoolean("ui.samples");
    private static final List<String> defects = new ArrayList<>();

    private static <T> T fx(Callable<T> callback) throws Exception {
        var task=new FutureTask<>(callback);
        Platform.runLater(task);
        return task.get(25,TimeUnit.SECONDS);
    }
    private interface Step {void run() throws Exception;}
    private static void step(Step callback) throws Exception {
        fx(()->{callback.run();return null;});
    }
    private static Scene scene() { return FXGL.getPrimaryStage().getScene(); }
    private static Object state(String name) throws Exception {return field(app,name);}
    private static void call(String name,Class<?>[] types,Object...args) throws Exception {
        var method=ChambyrinthApp.class.getDeclaredMethod(name,types);
        method.setAccessible(true);method.invoke(app,args);
    }
    private static Parent visibleUi() throws Exception {
        return ((Pane)state("uiLayer")).getChildren().reversed().stream()
                .filter(Parent.class::isInstance).map(Parent.class::cast)
                .filter(Node::isVisible).findFirst().orElseThrow();
    }
    private static Button actionMatching(Predicate<String> match) throws Exception {
        return visibleUi().lookupAll(".button").stream().map(Button.class::cast)
                .filter(b->match.test(b.getText()) && !b.isDisabled() && b.isVisible()).findFirst().orElseThrow(
                        ()->new AssertionError("Missing action; buttons="+scene().getRoot().lookupAll(".button")));
    }
    private static void click(String...names) throws Exception {
        step(()->actionMatching(Arrays.asList(names)::contains).fire());
    }
    private static boolean inside(Node child, Parent ancestor) {
        for(Node current=child;current!=null;current=current.getParent()) if(current==ancestor)return true;
        return false;
    }
    private static boolean drawn(Node child) {
        var bounds = child.localToScene(child.getLayoutBounds());
        for (Node current = child; current != null; current = current.getParent()) {
            if (!current.isVisible() || current.getOpacity() == 0) return false;
            if (current.getStyleClass().contains("viewport") && current.getParent() instanceof ScrollPane
                    && !current.localToScene(current.getLayoutBounds()).intersects(bounds)) return false;
        }
        return true;
    }
    private static void capture(String name,boolean modal) throws Exception {
        // Separate pulses allow layout, focus-on-show and window scaling to settle.
        Thread.sleep(160);
        step(() -> snapshot(name, modal));
    }

    private static void inspectScreen(String name, boolean modal) throws Exception {
        FXGL.getGameScene().getViewport().onUpdate(1. / 60);
        var scene=scene();scene.getRoot().applyCss();scene.getRoot().layout();
        var root=modal?visibleUi():(Parent)state("uiLayer");
        check(Math.abs(scene.getWidth()-WIDTH)<1 && Math.abs(scene.getHeight()-HEIGHT)<1,"unexpected client area "+scene.getWidth()+"x"+scene.getHeight());
        if(modal && !inside(scene.getFocusOwner(),root)) defects.add(name+" focus outside top screen: "+scene.getFocusOwner());
        if (REMAINING_FRAMES && modal) {
            var frame = root.getChildrenUnmodifiable().getFirst().getLayoutBounds();
            double width = frame.getWidth(), height = frame.getHeight();
            check(height % 2 == 0 && height <= 720, name + " even frame height: " + frame);
            if (name.contains("-shop-")) check(width == 740, "shop frame width");
            if (name.equals("03-ability-3pick")) check(width == 740 && height == 464, "passive frame dimensions");
            if (name.contains("chest")) {
                // The two-weapon swap prompt can add a 112 px row below the mod and potion cards.
                check(width == 640 && height >= 216 && height <= 638, name + " loot frame dimensions: " + frame);
            }
            check(root.lookupAll(".button").stream().allMatch(PauseButton.class::isInstance),
                    name + " uses the shared button painter");
        }
        for(Node node:root.lookupAll("*")) {
            if(!drawn(node))continue;
            if(node instanceof Labeled label && !label.getText().isBlank()) {
                var bounds=label.localToScene(label.getLayoutBounds());
                if(bounds.getMinX() < -1 || bounds.getMinY() < -1 || bounds.getMaxX()>WIDTH+1 || bounds.getMaxY()>HEIGHT+1)
                    defects.add(name+" text outside scene: "+label.getText()+" "+bounds);
                if(label.isTextTruncated()) defects.add(name+" truncated: "+label.getText());
            }
            if(node instanceof ImageView sprite && sprite.isSmooth() && sprite.getImage()!=null)
                defects.add(name+" sprite filtering: "+sprite.getId()+" "+sprite.getImage().getUrl());
        }
    }

    private static void snapshot(String name, boolean modal) throws Exception {
        inspectScreen(name, modal);
        var shot=scene().snapshot(null);
        int w=(int)shot.getWidth(),h=(int)shot.getHeight();
        check(w==WIDTH && h==HEIGHT,"snapshot size "+w+"x"+h);
        int[] pixels=new int[w*h];
        shot.getPixelReader().getPixels(0,0,w,h,PixelFormat.getIntArgbInstance(),pixels,0,w);
        var out=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        out.setRGB(0,0,w,h,pixels,0,w);
        ImageIO.write(out,"png",OUT.resolve(name+".png").toFile());
        System.out.println("UI CAPTURE "+name+" "+w+"x"+h);
    }
    private static void sizeWindow() throws Exception {
        for(int attempt=0;attempt<6;attempt++) {
            boolean ready=fx(()->{
                var stage=FXGL.getPrimaryStage();
                double dx=WIDTH-scene().getWidth(),dy=HEIGHT-scene().getHeight();
                if (Math.abs(dx)<1 && Math.abs(dy)<1)return true;
                stage.setWidth(stage.getWidth()+dx);stage.setHeight(stage.getHeight()+dy);return false;
            });
            if(ready)return;
            Thread.sleep(180);
        }
        throw new AssertionError("Cannot resize native scene to "+WIDTH+"x"+HEIGHT);
    }
    private static void use(String name) throws Exception {
        for(Object fixture:(List<?>)state("interactables")) {
            if(!name.equals(field(fixture,"id")) && !name.equals(field(fixture,"title")))continue;
            teleport(new Point2D((double)field(fixture,"x"),(double)field(fixture,"y")));
            press(KeyCode.E);return;
        }
        throw new AssertionError("Missing fixture "+name);
    }
    private static void enter(RoomKind kind) throws Exception {
        var map=(GameMap)state("gameMap");
        RoomNode room=map.rooms().stream().filter(r->r.kind()==kind).findFirst().orElseThrow();
        set("currentRoomId",map.adjacency().get(room.id()).getFirst());
        teleport(new Point2D(room.centerX()*16,room.centerY()*16));
        call("checkRoomTransition",new Class<?>[0]);
    }

    private static void verify() throws Exception {
        Files.createDirectories(OUT);
        for(int i=0;i<120;i++) {
            try {
                if(fx(()->scene().getRoot().lookupAll(".button").stream().map(Button.class::cast)
                        .anyMatch(b->b.getText().equals("开始游戏"))))break;
            } catch(Exception starting) { }
            Thread.sleep(100);
        }
        app=fx(FXGL::getAppCast);
        sizeWindow();
        if (PORTAL_TRANSFER) {
            step(UiDesignPlaythrough::capturePortalTransfer);
            if (!defects.isEmpty()) throw new AssertionError(String.join("\n", defects));
            return;
        }
        if (TRAINING_SWEEP) {
            step(UiDesignPlaythrough::captureTrainingSweep);
            if (!defects.isEmpty()) throw new AssertionError(String.join("\n", defects));
            return;
        }
        if (TRAINING_HUD) {
            captureTrainingHud();
            if (!defects.isEmpty()) throw new AssertionError(String.join("\n", defects));
            return;
        }
        if (Boolean.getBoolean("ui.loop")) {
            verifyLoopPortal();
            if (!defects.isEmpty()) throw new AssertionError(String.join("\n", defects));
            return;
        }
        if (REMAINING_FRAMES) {
            captureRemainingFrames();
            if (!defects.isEmpty()) throw new AssertionError(String.join("\n", defects));
            return;
        }
        if (UI_DETAILS) {
            capturePolishDetails();
            if (!defects.isEmpty()) throw new AssertionError(String.join("\n", defects));
            return;
        }
        if (PAUSE_SUBMENUS) {
            capturePauseSubmenus();
            if (!defects.isEmpty()) throw new AssertionError(String.join("\n", defects));
            return;
        }
        if (PAUSE_MENU) {
            capturePauseMenu();
            if (!defects.isEmpty()) throw new AssertionError(String.join("\n", defects));
            return;
        }
        if (COMBAT_HUD) {
            captureCombatHud();
            if (!defects.isEmpty()) throw new AssertionError(String.join("\n", defects));
            return;
        }
        if (TRAINING_KEYCAPS) {
            captureTrainingKeycaps();
            if (!defects.isEmpty()) throw new AssertionError(String.join("\n", defects));
            return;
        }
        if(!SAMPLES)capture("title",true);
        step(()->{actionMatching("开始游戏"::equals).fire();finishTransfer();});
        if(!SAMPLES)capture("home",false);
        step(()->{use("homeExit");finishTransfer();});
        if(!SAMPLES)capture("workshop-room",false);
        step(()->use("改枪老虎机"));
        capture("workshop",true);
        for(int spin=0;spin<3;spin++){
            click("投入 1 张券");
            Thread.sleep(1200);
            if(fx(()->!((SlotMachine)state("machine")).prizes().isEmpty()))break;
        }
        capture("workshop-prize",true);
        int wallet = fx(() -> (int)state("tickets"));
        step(() -> {
            esc();
            set("tickets", 0);
            use("改枪老虎机");
        });
        step(() -> {
            var help = (Button)visibleUi().lookup("#workshop-help");
            var focus = scene().getFocusOwner();
            check(focus instanceof Button && focus.getId() != null && focus.getId().startsWith("install-"),
                    "out of tickets: initial focus goes to pending prize, got " + focus);
            check(!help.getTooltip().isShowing(), "pool tooltip stays closed on entry");
            help.requestFocus();
            menuKey(KeyCode.ENTER, false);
            check(help.getTooltip().isShowing(), "keyboard opens pool details");
            menuKey(KeyCode.TAB, false);
            check(!help.getTooltip().isShowing(), "leaving help hides pool details");
            set("tickets", wallet);
        });
        step(()->{
            var machine=(SlotMachine)state("machine");
            int before=machine.prizes().size();check(before>0,"starter guarantee");
            actionMatching(t->t.contains("安装") || t.equals("替换")).fire();
            check(machine.prizes().size()==before-1,"prize installation");
        });
        capture("workshop-installed",true);
        click("我的配件");
        capture("workshop-inventory",true);
        step(GrassPlaythrough::esc);
        step(()->{use("workshopExit");button(ChambyrinthApp.SKIP_TRAINING);finishTransfer();});
        if(!SAMPLES){
            step(GrassPlaythrough::esc);
            capture("pause",true);
            click("设置");
            capture("settings",true);
            step(()->{
                for(var channel:VisualOptions.Channel.values()){
                    Slider slider=(Slider)visibleUi().lookup("#"+channel.key);
                    slider.setValue(0);
                }
            });
            click("返回");
            click("继续游戏");
        }
        step(()->enter(RoomKind.COMBAT));
        capture("hud",false);
        if(!SAMPLES)verifyOtherScreens();
        if(!defects.isEmpty())throw new AssertionError(String.join("\n",defects));
    }
    private static void capturePortalTransfer() throws Exception {
        actionMatching("开始游戏"::equals).fire();
        finishTransfer();
        use("homeExit");
        tick(21);
        check((boolean) state("workshop") && state("mode") == RunMode.TRANSFER, "workshop behind the iris");
        snapshot("03-transfer-hold-workshop", false);
        tick(39);
        check(state("floorTransfer") == null, "workshop transfer finished by tick 60");
        if (state("mode") == RunMode.INTERACTION) esc();

        use("workshopExit");
        button(ChambyrinthApp.SKIP_TRAINING);
        finishTransfer();
        enter(RoomKind.EXIT);
        use("传送门");
        var previousMap = state("gameMap");
        // The fixture checkpoint moves the player between scene pulses.
        FXGL.getGameScene().getViewport().onUpdate(0);
        actionMatching("确认传送"::equals).fire();
        tick(10);
        check(state("gameMap") == previousMap, "departure stays live until the iris closes");
        FXGL.getGameScene().update(0);
        snapshot("01-transfer-close", false);
        tick(11);
        check(state("gameMap") != previousMap && state("mode") == RunMode.TRANSFER, "load behind sealed iris");
        FXGL.getGameScene().update(0);
        snapshot("02-transfer-hold-meadow", false);
        tick(23);
        check(state("floorTransfer") != null, "iris still opening at tick 44");
        FXGL.getGameScene().update(0);
        snapshot("04-transfer-open", false);
        tick(16);
        button("出发");
        check(state("floorTransfer") == null && state("mode") == RunMode.PLAYING, "control restored by tick 60");
    }

    private static void captureTrainingSweep() throws Exception {
        button("开始游戏");
        finishTransfer();
        use("homeExit");
        finishTransfer();
        use("workshopExit");
        button(ChambyrinthApp.BEGIN_TRAINING);
        button("跳过背景");
        tick(21);
        check(state("training") != null && state("trainingRoomSweep") == null
                && state("floorTransfer") != null, "first room uses only the floor transfer");
        tick(39);

        var layer = (Pane) state("transferLayer");
        walkThroughTrainingDoor(WorkshopTraining.Area.MACHINE);
        double spawnX = (double) state("playerX");
        FXGL.getInput().mockKeyPress(KeyCode.D);
        try {
            app.onUpdate(.02);
            check((double) state("playerX") > spawnX, "movement works on the first reveal frame");
            FXGL.getGameScene().update(0);
            snapshot("01-sweep-start", false);
            tick(6);
            check(state("trainingRoomSweep") != null && state("mode") == RunMode.PLAYING,
                    "mid-reveal remains playable");
            FXGL.getGameScene().update(0);
            snapshot("02-sweep-mid", false);
            tick(9);
            check(state("trainingRoomSweep") == null && layer.getChildren().isEmpty(),
                    "no overlay remains after the reveal");
            FXGL.getGameScene().update(0);
            snapshot("03-sweep-done", false);
        } finally {
            FXGL.getInput().mockKeyRelease(KeyCode.D);
        }

        walkThroughTrainingDoor(WorkshopTraining.Area.MELEE);
        esc();
        button("返回工坊");
        check(state("trainingRoomSweep") == null && layer.getChildren().size() == 1,
                "leaving mid-reveal keeps only the floor transfer");
        finishTransfer();
        check(state("training") == null && layer.getChildren().isEmpty(), "clean return to workshop");
    }

    private static void walkThroughTrainingDoor(WorkshopTraining.Area next) throws Exception {
        call("skipTrainingStep", new Class<?>[0]);
        tick(1);
        teleport(((WorkshopTraining) state("training")).area.eastDoor());
        for (int i = 0; i < 20 && state("trainingRoomSweep") == null; i++) move(KeyCode.D, 1);
        var sweep = (TrainingRoomSweep) state("trainingRoomSweep");
        check(((WorkshopTraining) state("training")).area == next && state("mode") == RunMode.PLAYING
                && state("floorTransfer") == null && sweep != null && sweep.view.getParent() == state("transferLayer"),
                "east door immediately loads " + next + " under a non-blocking reveal");
    }

    private static void captureTrainingHud() throws Exception {
        step(() -> {
            actionMatching("开始游戏"::equals).fire();
            finishTransfer();
            use("homeExit");
            finishTransfer();
            use("workshopExit");
            button(ChambyrinthApp.BEGIN_TRAINING);
            button("跳过背景");
            finishTransfer();
            call("loadTrainingArea", new Class<?>[]{WorkshopTraining.Area.class}, WorkshopTraining.Area.MELEE);
            var hud = (TrainingHud) state("trainingHud");
            FXGL.getInput().mockKeyPress(KeyCode.W);
            press(KeyCode.SPACE);
            tick(25);
            FXGL.getInput().mockKeyRelease(KeyCode.W);
            move(KeyCode.S, 22);
            tick(2);
            FXGL.getGameScene().update(0);
            check(drawn(hud.hint) && drawn(hud.meterPanel) && hud.meterText.getText().equals("冲刺冷却中"),
                    "dash lesson shows live cooldown");
            snapshot("01-hud-dash-meter", false);
            esc();
            check(state("mode") == RunMode.PAUSED && !drawn(hud.hint) && !hud.meterPanel.isVisible(),
                    "pause hides the instruction and active meter");
            esc();
            check(drawn(hud.hint) && drawn(hud.meterPanel), "resume immediately restores dash HUD");
        });
        step(() -> {
            call("loadTrainingArea", new Class<?>[]{WorkshopTraining.Area.class}, WorkshopTraining.Area.SHIELD);
            var training = (WorkshopTraining) state("training");
            var hud = (TrainingHud) state("trainingHud");
            var battle = (GrassBattle) state("battle");
            teleport(WorkshopTraining.PAD);
            mouse(MouseEvent.MOUSE_MOVED, WorkshopTraining.MUZZLE.getX(), WorkshopTraining.MUZZLE.getY());
            waitForTrainingSeed(battle, .34);
            FXGL.getInput().mockButtonPress(MouseButton.SECONDARY);
            tick(12);
            FXGL.getGameScene().update(0);
            check(training.step == WorkshopTraining.Step.BLOCK && ((ReflectShield) state("reflect")).raised()
                    && drawn(hud.meterPanel), "a raised shield shows its remaining hold time");
            snapshot("02-hud-shield-meter", false);
            tick(22);
            FXGL.getInput().mockButtonRelease(MouseButton.SECONDARY);
            check(training.step == WorkshopTraining.Step.PARRY, "holding the shield blocked a practice seed");
            waitForTrainingSeed(battle, .12);
            FXGL.getInput().mockButtonPress(MouseButton.SECONDARY);
            tick(9);
            FXGL.getInput().mockButtonRelease(MouseButton.SECONDARY);
            // Capture the next incoming seed after the parry impact has cleared the interaction marker.
            waitForTrainingSeed(battle, .05);
            FXGL.getGameScene().update(0);
            check(training.readyForFight() && drawn(hud.feedback) && hud.feedback.getText().equals("弹反成功")
                    && !hud.meterPanel.isVisible(), "normal parry shows independent feedback without a meter");
            snapshot("03-hud-parry-feedback", false);
            press(KeyCode.E);
            check(state("mode") == RunMode.INTERACTION && !drawn(hud.hint) && !drawn(hud.feedback)
                    && hud.feedback.isVisible() && !hud.meterPanel.isVisible(), "briefing covers all tutorial HUD");
        });
        capture("04-hud-modal-hidden", true);
        step(() -> {
            var hud = (TrainingHud) state("trainingHud");
            button("知道了");
            check(drawn(hud.hint) && !hud.feedback.isVisible() && !hud.meterPanel.isVisible(),
                    "the fight starts with its current instruction");
            esc();
            button("返回工坊");
            finishTransfer();
            check(state("trainingHud") == null && hud.getParent() == null, "leaving detaches the training HUD");
        });
    }

    private static void waitForTrainingSeed(GrassBattle battle, double seconds) {
        for (int i = 0; i < 150; i++) {
            if (battle.trainingSeedTimeToShield(WorkshopTraining.PAD) <= seconds) return;
            tick(1);
        }
        throw new AssertionError("No practice seed reached the " + seconds + "s window");
    }

    private static void openBossExit() throws Exception {
        enter(RoomKind.EXIT);
        if (state("boss") instanceof DealerBattle && state("mode")==RunMode.INTERACTION) esc();
        if (state("bossIntroduction") != null) press(KeyCode.SPACE);
        press(KeyCode.Z);
        check((boolean)state("bossDefeated"), "boss defeated before using exit");
        use(state("loop")==CampaignLoop.FIRST && (int)state("stageNumber")==5 ? "cellar" : "传送门");
    }

    private static void reachFirstLoopBoss() throws Exception {
        for (int floor = 1; floor < CampaignLoop.LAST_STAGE; floor++) {
            final int currentFloor = floor;
            step(() -> {
                check((int)state("stageNumber") == currentFloor
                        && state("loop") == CampaignLoop.FIRST,
                        "first-loop route reached the wrong floor before 1-" + currentFloor);
                if (state("boss")!=null) openBossExit();
                else { enter(RoomKind.EXIT); use("传送门"); }
                actionMatching("确认传送"::equals).fire();
                finishTransfer();
                if (CampaignLoop.workshopBefore(currentFloor + 1)) {
                    check((boolean)state("workshop"), "first-loop workshop after 1-" + currentFloor);
                    use("workshopExit");
                    if (state("mode") == RunMode.INTERACTION) actionMatching("直接离开"::equals).fire();
                    finishTransfer();
                }
            });
        }
        step(() -> {
            check((int)state("stageNumber") == CampaignLoop.LAST_STAGE
                    && state("activeFloor").toString().startsWith("1-5 "), "first-loop route reaches 1-5");
            openBossExit();
        });
    }

    private static List<List<RunEconomy.Offer>> loopShopRolls(RunEconomy economy) {
        var rolls = new ArrayList<List<RunEconomy.Offer>>();
        for (int id = 0; id < 24; id++) rolls.add(economy.shop(1, id).goods);
        return List.copyOf(rolls);
    }

    private static List<LoopChestRoll> loopChestRolls(RunEconomy economy) {
        var rolls = new ArrayList<LoopChestRoll>();
        for (int id = 0; id < 24; id++) {
            var chest = economy.prepareChest(1, id, RunEconomy.ChestKind.NORMAL);
            rolls.add(new LoopChestRoll(chest.coins, chest.tickets, chest.waiting, chest.weapon, chest.part));
        }
        return List.copyOf(rolls);
    }

    private static void verifyLoopPortal() throws Exception {
        step(() -> {
            actionMatching("开始游戏"::equals).fire();
            finishTransfer();
            call("startCampaignStage", new Class<?>[0]);
        });
        reachFirstLoopBoss();
        capture("loop-choice", true);
        step(() -> {
            int tickets = (int)state("tickets");
            checkFocused("沿石阶下去");
            menuKey(KeyCode.DOWN, false);
            checkFocused("再转一轮");
            menuKey(KeyCode.DOWN, false);
            checkFocused("继续探索");
            menuKey(KeyCode.ENTER, false);
            check(state("mode") == RunMode.PLAYING && (int)state("tickets") == tickets, "cancel grants nothing");
            use("cellar");
            esc();
            check(state("mode") == RunMode.PLAYING && (int)state("tickets") == tickets, "Escape cancels");
            use("cellar");
            actionMatching("沿石阶下去"::equals).fire();
            check(state("floorTransfer")==null,"no transition to the cellar");
            esc();
            check(state("mode") == RunMode.DEFEAT && (int)state("tickets") == tickets+1
                    && state("lastReportText").toString().contains("关卡：1-5"), "settle first loop");
            check(visibleUi().lookupAll(".label").stream().map(Labeled.class::cast)
                    .anyMatch(label -> "草坪通关".equals(label.getText())), "first-loop settlement title");
            esc();
            actionMatching("每日挑战"::equals).fire();
            finishTransfer();
            call("startCampaignStage", new Class<?>[0]);
        });
        reachFirstLoopBoss();
        step(() -> {
            long seed = (long)state("runSeed");
            int tickets = (int)state("tickets");
            var weapons = (WeaponState)state("weapons");
            var economy = (RunEconomy)state("economy");
            weapons.unlock(WeaponState.Profile.SHOTGUN);
            weapons.install(WeaponMod.FIRE_BURST);
            weapons.install(WeaponMod.LONG_BARREL);
            weapons.install(WeaponMod.HIVE_CELL);
            weapons.increaseCapacity();
            check(weapons.spendEnergy(180), "seed a partly spent energy reserve");
            economy.putInBelt(RunEconomy.Potion.ARMOR);
            economy.choose(3, economy.passives(3).getFirst());
            economy.enterFreshFloor(5);
            economy.beginBattle();
            economy.putInBelt(RunEconomy.Potion.POWER);
            economy.drink();
            economy.clearBattle();
            economy.putInBelt(RunEconomy.Potion.ARMOR);
            var vitals = (PlayerVitals)state("vitals");
            vitals.setMaxHealth(9);
            vitals.setMaxShield(8);
            vitals.setHealth(3);
            vitals.setShield(1);
            vitals.setCoins(37);
            check(vitals.hit(1), "seed a temporary hit invulnerability");
            check(vitals.applyPoison(), "seed an uncleared poison status");
            check(((IceFreezeState)state("iceFreeze")).freeze()
                    && ((PlayerBindingState)state("vineBinding")).bind(5),
                    "seed temporary freeze and binding");
            int maxHealth = vitals.maxHealth();
            int maxShield = vitals.shieldCapacity();
            int maxEnergy = weapons.capacity();
            int carriedTickets = (int)state("tickets");
            var passiveNames = economy.passiveNames();
            var reserve = weapons.reserveMods();
            var firstLoopShops = loopShopRolls(economy);
            var firstLoopChests = loopChestRolls(economy);
            var repeat = actionMatching("再转一轮"::equals);
            repeat.fire();
            repeat.fire();
            finishTransfer();
            check(state("loop") == CampaignLoop.SECOND && (int)state("stageNumber") == 1
                    && state("mode") == RunMode.PLAYING && state("boss") == null && !(boolean)state("bossDefeated"),
                    "enter 2-1 directly with a clean arena");
            check((int)state("tickets") == tickets+1 && (long)state("runSeed") == seed && (boolean)state("dailyRun")
                    && state("dailyDate") != null, "one exit reward and original daily identity");
            check(weapons == state("weapons") && economy == state("economy")
                    && weapons.unlocked(WeaponState.Profile.SHOTGUN) && weapons.owns(WeaponMod.FIRE_BURST)
                    && weapons.owns(WeaponMod.LONG_BARREL) && weapons.reserveMods().equals(reserve)
                    && weapons.installed(WeaponMod.Slot.ACTION) == WeaponMod.HIVE_CELL
                    && economy.carried() == RunEconomy.Potion.ARMOR && economy.passiveNames().equals(passiveNames)
                    && economy.hudDoses().equals(List.of(new RunEconomy.HudDose(RunEconomy.Potion.POWER, 1, false)))
                    && vitals.coins() == 37 && carriedTickets == tickets,
                    "loop preserves equipment, upgrades, currency, carried potions and active doses");
            check(vitals.health() == maxHealth && vitals.shield() == maxShield && weapons.energy() == maxEnergy
                    && vitals.poison() < 0 && !vitals.recentlyHit()
                    && !((IceFreezeState)state("iceFreeze")).active()
                    && !((PlayerBindingState)state("vineBinding")).active()
                    && !((DashState)state("dash")).frozen(),
                    "loop refills resources and clears temporary status and movement lock");
            check(!firstLoopShops.equals(loopShopRolls(economy)), "second loop rerolls shop inventory");
            check(!firstLoopChests.equals(loopChestRolls(economy)), "second loop rerolls chest inventory");
        });
        capture("loop-2-1", false);
        for (int stage = 1; stage <= 5; stage++) {
            final int floor = stage;
            step(() -> {
                var map = (GameMap)state("gameMap");
                check(state("activeFloor").toString().startsWith("2-"+floor+" ")
                        && map.seed() == (long)state("runSeed")+4+floor, "wrong second-loop floor " + floor);
                if (floor == 5) {
                    openBossExit();
                    return;
                }
                if (state("boss")!=null) openBossExit();
                else { enter(RoomKind.EXIT); use("传送门"); }
                actionMatching("确认传送"::equals).fire();
                finishTransfer();
                if (CampaignLoop.workshopBefore(floor + 1)) {
                    check((boolean)state("workshop"), "workshop after 2-"+floor);
                    use("workshopExit");
                    if (state("mode") == RunMode.INTERACTION) actionMatching("直接离开"::equals).fire();
                    finishTransfer();
                }
            });
        }
        capture("loop-final-exit", true);
        step(() -> {
            check(visibleUi().lookupAll(".button").stream().map(Button.class::cast)
                    .noneMatch(b -> "再转一轮".equals(b.getText())), "no third loop");
            actionMatching("凯旋回家"::equals).fire();
            finishTransfer();
            check(state("lastReportText").toString().contains("关卡：2-5")
                    && state("lastReportText").toString().contains("模式：每日挑战 · 二周目"),
                    "second-loop settlement reports its numbered stage and mode");
            check(visibleUi().lookupAll(".label").stream().map(Labeled.class::cast)
                    .anyMatch(label -> "二周目通关".equals(label.getText())), "second-loop settlement title");
            actionMatching("重试"::equals).fire();
            finishTransfer();
            check(state("loop") == CampaignLoop.FIRST && (int)state("stageNumber") == 1
                    && ((RunEconomy)state("economy")).passiveNames().isEmpty(), "retry starts a fresh first loop");
            var weapons = (WeaponState)state("weapons");
            var economy = (RunEconomy)state("economy");
            var vitals = (PlayerVitals)state("vitals");
            check(weapons.unlockedWeapons().equals(java.util.Set.of(WeaponState.Profile.PISTOL))
                    && weapons.energy() == weapons.capacity() && economy.carried() == null
                    && economy.hudDoses().isEmpty() && vitals.coins() == 0
                    && vitals.health() == vitals.maxHealth() && vitals.shield() == vitals.shieldCapacity(),
                    "fresh game does not inherit second-loop inventory");
        });
    }

    private static void captureRemainingFrames() throws Exception {
        step(() -> {
            actionMatching("开始游戏"::equals).fire();
            finishTransfer();
            use("homeExit");
            finishTransfer();
            use("master");
        });
        for (var beat:MillStory.workshop(1,false)) {
            if (beat.picture()==MillStory.Picture.LINE) Thread.sleep(900);
            capture("prologue-"+beat.picture(),true);
            step(()->actionMatching(beat.action()::equals).fire());
        }
        step(() -> {
            check(state("mode")==RunMode.PLAYING,"talking to the smith returns to the workshop");
            use("试射靶");
        });
        step(() -> {
            inspectScreen("workshop target instructions", true);
            checkFocused("关闭");
            esc();
            use("workshopExit");
        });
        click(ChambyrinthApp.BEGIN_TRAINING);
        click("跳过背景");
        step(() -> {
            finishTransfer();
            call("loadTrainingArea", new Class<?>[]{WorkshopTraining.Area.class}, WorkshopTraining.Area.MELEE);
            press(KeyCode.F3);
            tick(3);
        });
        capture("07-training-light-hud", false);
        step(() -> {
            var fps = (Labeled) state("fpsLabel");
            check(drawn(fps) && !fps.isTextTruncated() && fps.getText().endsWith("ms")
                    && scene().getRoot().getLayoutBounds().contains(fps.localToScene(fps.getLayoutBounds())),
                    "F3 frame counter fits the screen");
            check(drawn((Node) state("trainingHint")) && drawn((Node) state("trainingMeterPanel")),
                    "training hint and dash meter are both visible");
            press(KeyCode.F3);
            esc();
            actionMatching("返回工坊"::equals).fire();
            finishTransfer();
            set("stageNumber", 4);
            call("showWorkshop", new Class<?>[0]);
            use("workshopExit");
        });
        step(() -> {
            inspectScreen("unclaimed ability reminder", true);
            checkFocused("选择能力");
            menuKey(KeyCode.ENTER, false);
        });
        step(() -> {
            var choices = visibleUi().lookupAll(".button").stream().map(Button.class::cast)
                    .filter(b -> b.getText().equals("领取")).toList();
            check(choices.size() == 3, "three passive cards");
            var first = scene().getFocusOwner();
            menuKey(KeyCode.RIGHT, false);
            check(choices.contains(scene().getFocusOwner()) && first != scene().getFocusOwner(), "select next passive");
        });
        capture("03-ability-3pick", true);
        step(() -> {
            menuKey(KeyCode.ENTER, false);
            var run = (RunEconomy) state("economy");
            check(!run.passivePending(4), "Enter claims the selected passive");
            openShop();
        });
        step(() -> checkFocused("购买 · 12 金币"));
        capture("01-shop-potions", true);
        step(() -> menuKey(KeyCode.TAB, false));
        step(() -> {
            checkFocused("购买 · 16 金币");
            for (int i = 0; i < 4; i++) {
                Event.fireEvent(scene().getFocusOwner(), new KeyEvent(KeyEvent.KEY_PRESSED, "", "",
                        KeyCode.ENTER, false, false, false, false));
            }
            Event.fireEvent(scene().getFocusOwner(), new KeyEvent(KeyEvent.KEY_RELEASED, "", "",
                    KeyCode.ENTER, false, false, false, false));
            check(((PlayerVitals) state("vitals")).coins() == 100, "holding Enter cannot authorize payment");
        });
        capture("02-shop-parts-confirm", true);
        step(() -> {
            checkFocused("支付 14 金币");
            actionMatching("取消"::equals).fire();
            var run = (RunEconomy) state("economy");
            check(run.vitals.coins() == 100, "cancel leaves the wallet untouched");
            run.putInBelt(RunEconomy.Potion.DASH);
            actionMatching("药水"::equals).fire();
            actionMatching("购买 · 8 金币"::equals).fire();
        });
        step(() -> {
            inspectScreen("full potion slot confirmation", true);
            checkFocused("支付 8 金币");
            menuKey(KeyCode.ENTER, false);
            actionMatching("交换随身药"::equals).fire();
            var run = (RunEconomy) state("economy");
            check(run.carried() == RunEconomy.Potion.DASH && run.vitals.coins() == 92, "free counter swap");
            esc();
            call("startLevel", new Class<?>[]{long.class}, 3L);
            enter(RoomKind.ELITE);
            press(KeyCode.Z);
            // Combine independent drops in the live chest before its first opening.
            var chest = run.prepareChest(3, (int) state("currentRoomId"), RunEconomy.ChestKind.ELITE);
            chest.waiting = RunEconomy.Potion.ARMOR;
            chest.part = WeaponMod.COIL;
            chest.weapon = null;
            chest.tickets = 1;
            use("清房宝箱");
            tick(24);
        });
        capture("04-chest-loot", true);
        step(() -> {
            checkFocused("换入药槽并留下旧药");
            menuKey(KeyCode.ENTER, false);
            var run = (RunEconomy) state("economy");
            check(run.carried() == RunEconomy.Potion.ARMOR, "chest potion exchange");
            var chest = run.prepareChest(3, (int) state("currentRoomId"), RunEconomy.ChestKind.ELITE);
            chest.waiting = RunEconomy.Potion.POWER;
            chest.part = WeaponMod.PRECISION;
            chest.weapon = WeaponState.Profile.SHOTGUN;
            esc();
            use("清房宝箱");
        });
        step(() -> {
            inspectScreen("chest with long potion, mod and weapon", true);
            actionMatching("确认安装"::equals).fire();
        });
        step(() -> {
            inspectScreen("claimed chest part", true);
            esc();
            enter(RoomKind.EXIT);
            press(KeyCode.SPACE);
            press(KeyCode.Z);
            use("传送门");
        });
        capture("06-portal-and-note", true);
        step(() -> {
            checkFocused("确认传送");
            menuKey(KeyCode.DOWN, false);
            checkFocused("继续探索");
            menuKey(KeyCode.TAB, false);
            checkFocused("确认传送");
            esc();
            check(state("mode") == RunMode.PLAYING, "Escape cancels the portal");
            var run = (RunEconomy) state("economy");
            check(run.choose(5, run.passives(5).getFirst()), "second passive for settlement");
            var weapons = (WeaponState) state("weapons");
            weapons.install(WeaponMod.FIRE_BURST);
            weapons.install(WeaponMod.ECONOMY);
            set("stageNumber", 5);
            call("startLevel", new Class<?>[]{long.class}, 654188L);
            enter(RoomKind.EXIT);
            press(KeyCode.SPACE);
            press(KeyCode.Z);
            use("cellar");
            actionMatching("沿石阶下去"::equals).fire();
            check(state("floorTransfer")==null,"the cellar has no teleport animation");
        });
        capture("05-cellar", true);
        step(() -> {
            checkFocused("分它半块");
            esc();
        });
        capture("05-result-settlement", true);
        step(() -> {
            checkFocused("展开饼纸");
            var names = visibleUi().lookupAll(".label").stream().map(Labeled.class::cast).map(Labeled::getText).toList();
            check(names.contains("草坪通关") && names.containsAll(((RunEconomy) state("economy")).passiveNames()),
                    "victory archive includes both passive chips");
            esc();
            check(state("mode") == RunMode.TITLE, "Escape leaves the settlement");
            actionMatching("开始游戏"::equals).fire();
            finishTransfer();
            check(((RunEconomy) state("economy")).passiveNames().isEmpty(), "fresh run has no passive chips");
            call("result", new Class<?>[]{boolean.class}, false);
        });
        step(() -> {
            snapshot("08-defeat", true);
            checkFocused("复制战报");
            actionMatching("重试"::equals);
            check(visibleUi().lookupAll(".label").stream().map(Labeled.class::cast)
                    .anyMatch(label -> "本局结束".equals(label.getText())), "defeat title");
            esc();
            check(state("mode") == RunMode.TITLE, "Escape leaves the defeat screen");
        });
    }

    private static void capturePolishDetails() throws Exception {
        step(() -> {
            actionMatching("开始游戏"::equals).fire();
            finishTransfer();
            use("homeExit");
            finishTransfer();
            use("改枪老虎机");
        });
        capture("01-workshop-footer", true);
        step(() -> {
            var ui = visibleUi();
            var frame = (Canvas) ui.lookup("#workshop-frame");
            var cabinet = (Canvas) ui.lookup("#workshop-cabinet");
            var assembly = ui.lookup("#workshop-loadout");
            var close = actionMatching("返回工坊"::equals);
            check(frame.getWidth() == 1120 && frame.getHeight() == 688, "workshop frame size");
            var screenFrame = frame.localToScene(frame.getLayoutBounds());
            check(Math.abs(screenFrame.getCenterX() - WIDTH / 2.) < .01
                            && Math.abs(screenFrame.getCenterY() - HEIGHT / 2.) < .01
                            && Math.abs(screenFrame.getMinY() - 16 * HEIGHT / 720.) < .01,
                    "workshop frame is centered at the current scale: " + screenFrame);
            check(cabinet.getWidth() == 512 && cabinet.getHeight() == 552
                            && frame.sceneToLocal(cabinet.localToScene(0, 0)).getY() == 28,
                    "workshop cabinet scale and local top remain fixed");
            var button = frame.sceneToLocal(close.localToScene(close.getLayoutBounds()));
            var loadout = frame.sceneToLocal(assembly.localToScene(assembly.getLayoutBounds()));
            check(button.getHeight() == 36 && button.getMaxX() <= 1082 && button.getMaxY() <= 666
                            && button.getMinY() > loadout.getMaxY(),
                    "workshop footer clears equipment, bottom rule and right filigree: " + button);
            var label = (Text) close.lookup(".text");
            var caption = close.sceneToLocal(label.localToScene(label.getLayoutBounds()));
            check(!close.isTextTruncated() && close.getText().equals(label.getText())
                            && close.getLayoutBounds().contains(caption)
                            && Math.abs(caption.getCenterY() - 18) <= 2,
                    "workshop close text is complete and vertically centered: " + caption);
            close.fire();
            use("workshopExit");
            actionMatching(ChambyrinthApp.SKIP_TRAINING::equals).fire();
            finishTransfer();
            enter(RoomKind.COMBAT);

            var weapons = (WeaponState) state("weapons");
            var shield = (ReflectShield) state("reflect");
            tick(12);
            check(weapons.capacity() == 240 && !shield.raised(), "normal energy and standby shield");
            checkEquipmentArt(8, "#FFFCE4", "#92B6D6");
            snapshot("02-hud-eight-standby", false);

            weapons.increaseCapacity();
            tick(1);
            check(weapons.capacity() == 340, "extended battery");
            checkEquipmentArt(10, "#F4FEFF", "#92B6D6");
            snapshot("03-hud-ten-extended", false);

            check(weapons.spendEnergy(255), "set reserve at exactly 25%");
            tick(1);
            checkEquipmentArt(10, "#FFECBA", "#92B6D6");

            weapons.unlock(WeaponState.Profile.SHOTGUN);
            press(KeyCode.Q);
            check(weapons.equipped() == WeaponState.Profile.SHOTGUN && weapons.spendEnergy(84)
                            && weapons.remainingEnergy() == 1 && !weapons.canAfford(false),
                    "one energy requires emergency ammo");
            FXGL.getInput().mockButtonPress(MouseButton.SECONDARY);
            tick(3);
            check(shield.raised() && shield.chargeFraction() < .82 && weapons.remainingEnergy() == 1, "right-click spends only shield charge");
            checkEquipmentArt(10, "#FFEEF2", "#F0FAFF");
            snapshot("04-hud-emergency-raised", false);

            tick(120);
            check(weapons.remainingEnergy() == 1 && shield.broken(), "shield breaks without spending ammo");
            checkEquipmentArt(10, "#FFEEF2", "#FF7B92");
            snapshot("05-hud-emergency-depleted", false);
            FXGL.getInput().mockButtonRelease(MouseButton.SECONDARY);
            tick(1);
            checkEquipmentArt(10, "#FFEEF2", "#FF7B92");
        });
    }

    private static void checkEquipmentArt(int count, String boltHighlight, String shieldRim) {
        var sceneRoot = scene().getRoot();
        var canvas = (Canvas) sceneRoot.lookup("#hud-equipment-art");
        var anchor = sceneRoot.lookup("#hud-energy-anchor");
        check(canvas.getWidth() == CombatLoadoutHud.WIDTH && canvas.getHeight() == 354
                        && anchor.getBoundsInParent().getMinX() == 14 && anchor.getBoundsInParent().getMinY() == 102,
                "equipment canvas and energy anchor retain logical coordinates");
        var params = new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        var pixels = canvas.snapshot(params, null).getPixelReader();
        var ink = Color.web("#050A14");
        check(pixels.getColor(14, 2).equals(ink) && pixels.getColor(36, 2).equals(ink)
                        && pixels.getColor(12, 20).equals(ink) && pixels.getColor(42, 20).equals(ink),
                "both icons start at y=2 and end before y=22");
        check(pixels.getColor(14, 4).equals(Color.web(boltHighlight)), "bolt highlight " + boltHighlight);
        check(pixels.getColor(36, 4).equals(Color.web(shieldRim)), "shield rim " + shieldRim);
        for (int x = 6; x < 76; x++) {
            check(pixels.getArgb(x, 22) == 0 && pixels.getArgb(x, 23) == 0, "two clear pixels above the bars");
        }
        int pitch = count == 8 ? 20 : 16;
        int bottom = 24 + (count - 1) * pitch + 14;
        for (int y = 24; y <= bottom; y++) {
            boolean segment = y < bottom && (y - 24) % pitch < 14;
            check(pixels.getColor(26, y).equals(segment ? ink : Color.TRANSPARENT),
                    count + " energy tips start at y=24 with " + pitch + "px pitch at y=" + y);
        }
    }

    private static void capturePauseSubmenus() throws Exception {
        click("设置");
        step(() -> {
            verifySettings();
            esc();
            check(state("mode") == RunMode.TITLE, "title Settings returns to the title");
        });
        step(() -> {
            actionMatching("开始游戏"::equals).fire();
            finishTransfer();
            set("stageNumber", 1);
            call("startLevel", new Class<?>[]{long.class}, 654184L);
            var weapons = (WeaponState) state("weapons");
            check(weapons.install(WeaponMod.SPLITTER), "install trajectory fixture");
            check(weapons.install(WeaponMod.POWER), "install action fixture");
            call("refreshStats", new Class<?>[0]);
            esc();
        });
        click("已安装配件");
        capture("05-pause-sub-loadout", true);
        step(() -> {
            var panel = visibleUi().lookup("#pause-sub-loadout");
            var trajectory = panel.lookup("#loadout-TRAJECTORY");
            var action = panel.lookup("#loadout-ACTION");
            check(scene().getFocusOwner() == trajectory, "first occupied slot is focused");
            menuKey(KeyCode.DOWN, false);
            check(scene().getFocusOwner() == action, "slot arrow navigation skips the empty slot");
            check(((Labeled) panel.lookup("#loadout-effect")).getText().equals(WeaponMod.POWER.description),
                    "keyboard focus updates the selected detail");
            Event.fireEvent(trajectory, new MouseEvent(MouseEvent.MOUSE_ENTERED,
                    1, 1, 1, 1, MouseButton.NONE, 0,
                    false, false, false, false, false, false, false, false, false, false, null));
            check(scene().getFocusOwner() == trajectory, "slot hover follows keyboard focus");
            esc();
        });
        click("设置");
        step(UiDesignPlaythrough::verifySettings);
        capture("06-pause-sub-settings", true);
        step(() -> {
            esc();
            check(visibleUi().lookup("#pause-menu") != null, "pause Settings returns to pause");
        });
        click("开发者选项");
        capture("07-pause-sub-devtools", true);
        step(() -> {
            Parent panel = (Parent) visibleUi().lookup("#pause-sub-devtools");
            check(panel.lookupAll(".check-box").size() == 6, "all six native developer toggles");
            var first = (CheckBox) scene().getFocusOwner();
            boolean wasOn = first.isSelected();
            menuKey(KeyCode.SPACE, false);
            check(first.isSelected() != wasOn, "Space toggles the actual developer setting");
            menuKey(KeyCode.SPACE, false);
            actionMatching("1-1"::equals).requestFocus();
            menuKey(KeyCode.RIGHT, false);
            checkFocused("1-2");
            menuKey(KeyCode.DOWN, false);
            checkFocused("1-5");
            check(panel.lookupAll(".button").stream().map(Button.class::cast)
                    .anyMatch(item -> item.getText().equals("完成当前房间") && item.isDisabled()),
                    "clear-room action disabled outside combat");
            esc();
            check(visibleUi().lookup("#pause-menu") != null, "developer Escape returns to pause");
        });
        click("开发者选项");
        click("配件测试");
        step(() -> {
            scene().getRoot().applyCss();
            scene().getRoot().layout();
            actionMatching("安装"::equals).requestFocus();
        });
        capture("08-pause-sub-modtest", true);
        step(() -> {
            var panel = (Parent) visibleUi().lookup("#pause-sub-modtest");
            var library = (ScrollPane) panel.lookup(".pause-mod-library");
            check(library.getContent().getBoundsInLocal().getHeight() > library.getViewportBounds().getHeight(),
                    "developer library scrolls");
            check(panel.lookupAll(".button").stream().map(Button.class::cast)
                    .filter(item -> item.getText().equals("卸下")).count() == 3, "visible quick-uninstall controls");
            check(panel.lookupAll(".button").stream().map(Button.class::cast)
                    .anyMatch(item -> item.getText().equals("武器未获得") && item.isDisabled()), "locked library actions");
            actionMatching("卸下"::equals).fire();
            var weapons = (WeaponState) state("weapons");
            int before = weapons.reserveMods().size();
            check(before == 1, "quick-uninstall updates live reserve");
            actionMatching("安装"::equals).fire();
            check(weapons.installed(WeaponMod.Slot.TRAJECTORY) == WeaponMod.SPLITTER,
                    "library installs the selected part");
            actionMatching("返回开发者选项"::equals).fire();
            actionMatching("配件测试"::equals).fire();
            esc();
            check(state("mode") == RunMode.PLAYING, "mod test ESC keycap resumes gameplay");
            enter(RoomKind.COMBAT);
            tick(12);
            check(((GrassBattle) state("battle")).locked(), "combat is live and doors remain locked");
            check(scene().getRoot().lookup("#hud-wave") == null, "wave label removed during combat");
            check(scene().getRoot().lookup("#combat-hud") != null, "combat HUD still attached");
            press(KeyCode.TAB);
            check(!(boolean) state("mapExpanded"), "expanded map remains locked during battle");
        });
        capture("09-combat-no-wave-hud", false);
    }

    private static void verifySettings() throws Exception {
        var panel = (Parent) visibleUi().lookup("#pause-sub-settings");
        check(panel.lookup(".scroll-pane") == null, "Settings fits without a scrollbar");
        var expected = new ArrayList<>(List.of("audio-master", "audio-actions", "audio-ui", "audio-music"));
        for (var channel : VisualOptions.Channel.values()) expected.add(channel.key);
        for (String id : expected) check(panel.lookup("#" + id) instanceof Slider, "native slider " + id);
        check(panel.lookupAll(".check-box").stream().map(CheckBox.class::cast)
                .anyMatch(check -> check.getText().equals("无边框全屏")), "native fullscreen toggle");
        var slider = (Slider) panel.lookup("#audio-master");
        var keys = panel.lookup("#keyboard-hint");
        check(keys != null && !keys.isVisible(), "shortcut hint hidden on entry");
        slider.requestFocus();
        double value = slider.getValue();
        menuKey(value > .9 ? KeyCode.LEFT : KeyCode.RIGHT, false);
        check(slider.getValue() != value, "left/right adjusts the native Slider");
        slider.setValue(value);
        menuKey(KeyCode.TAB, false);
        check(scene().getFocusOwner() == panel.lookup("#audio-actions"), "Settings Tab advances native controls");
        check(keys.isVisible(), "keyboard navigation reveals shortcuts");
        Event.fireEvent(panel, new MouseEvent(MouseEvent.MOUSE_MOVED,
                1, 1, 1, 1, MouseButton.NONE, 0,
                false, false, false, false, false, false, false, false, false, false, null));
        check(!keys.isVisible(), "pointer navigation retires shortcut hint");
        slider.requestFocus();
    }

    private static void capturePauseMenu() throws Exception {
        step(() -> {
            actionMatching("开始游戏"::equals).fire();
            finishTransfer();
            use("homeExit");
            finishTransfer();
            set("runSeed", Long.MIN_VALUE);
            esc();
        });
        step(() -> {
            checkPausePanel(418, "暂停", "继续游戏", "已安装配件", "设置", "开发者选项", "返回标题", "退出游戏");
            check(visibleUi().lookup("#pause-passives") == null, "empty passives have no layout node");
            check(visibleUi().lookupAll(".label").stream().map(Labeled.class::cast)
                    .noneMatch(label -> label.getText().contains(Long.toString(Long.MIN_VALUE))),
                    "seed hidden on pause");
            actionMatching("开发者选项"::equals).fire();
            check(visibleUi().lookupAll(".label").stream().map(Labeled.class::cast)
                    .anyMatch(label -> label.getText().contains(Long.toString(Long.MIN_VALUE))),
                    "developer panel retains full signed seed");
            esc();
        });
        step(() -> {
            checkFocused("继续游戏");
            menuKey(KeyCode.TAB, true);
            checkFocused("退出游戏");
            menuKey(KeyCode.TAB, false);
            checkFocused("继续游戏");
            menuKey(KeyCode.DOWN, false);
            checkFocused("已安装配件");
            menuKey(KeyCode.DOWN, false);
            checkFocused("设置");
            menuKey(KeyCode.DOWN, false);
            checkFocused("开发者选项");
            menuKey(KeyCode.DOWN, false);
            checkFocused("退出游戏");
            menuKey(KeyCode.LEFT, false);
            checkFocused("返回标题");
            menuKey(KeyCode.RIGHT, false);
            checkFocused("退出游戏");
            menuKey(KeyCode.UP, false);
            checkFocused("开发者选项");
            var exit = actionMatching("退出游戏"::equals);
            Event.fireEvent(exit, new MouseEvent(MouseEvent.MOUSE_ENTERED,
                    8, 8, 8, 8, MouseButton.NONE, 0, false, false, false, false,
                    false, false, false, false, false, false, null));
            checkFocused("退出游戏");
        });
        capture("02-pause-danger-hover", true);
        step(() -> menuKey(KeyCode.ENTER, false));
        step(() -> {
            checkPausePanel(242, "结束本局", "继续游戏", "确认退出");
            checkFocused("继续游戏");
        });
        capture("04-pause-confirm-leave", true);
        step(GrassPlaythrough::esc);
        step(() -> {
            check(state("mode") == RunMode.PAUSED, "Escape cancels confirmation to pause");
            actionMatching("返回标题"::equals).fire();
        });
        step(() -> {
            checkPausePanel(242, "结束本局", "继续游戏", "确认返回标题");
            checkFocused("继续游戏");
            menuKey(KeyCode.ENTER, false);
            check(state("mode") == RunMode.PLAYING, "confirmation's continue resumes play");
            use("workshopExit");
            actionMatching(ChambyrinthApp.BEGIN_TRAINING::equals).fire();
            finishTransfer();
            esc();
        });
        step(() -> {
            checkPausePanel(254, "练习暂停", "继续练习", "返回工坊");
            checkFocused("继续练习");
        });
        capture("03-pause-training", true);
        step(() -> {
            menuKey(KeyCode.DOWN, false);
            checkFocused("返回工坊");
            menuKey(KeyCode.ENTER, false);
            finishTransfer();
            check(state("training") == null, "return action leaves training");
            set("stageNumber", 1);
            set("runSeed", 8059552144892023310L);
            var economy = (RunEconomy) state("economy");
            for (int stage : new int[]{3, 5}) {
                var passive = economy.passives(stage).stream()
                        .filter(option -> option != RunEconomy.Passive.SLOW_DRAW).findFirst().orElseThrow();
                check(economy.choose(stage, passive), "fixture awards real passive");
            }
            var weapons = (WeaponState) state("weapons");
            for (WeaponMod mod : List.of(WeaponMod.SPLITTER, WeaponMod.MIRROR_HIT, WeaponMod.ECONOMY)) {
                check(weapons.install(mod), "fixture installs " + mod.name);
            }
            call("startLevel", new Class<?>[]{long.class}, 654184L);
            tick(1);
            esc();
        });
        step(() -> {
            checkPausePanel(458, "暂停", "继续游戏", "已安装配件", "设置", "开发者选项", "返回标题", "退出游戏");
            checkFocused("继续游戏");
            var chips = visibleUi().lookup("#pause-passives");
            check(chips != null, "acquired passives shown");
            String text = ((RunEconomy) state("economy")).passiveText();
            var names = chips.lookupAll(".label").stream().map(Labeled.class::cast).map(Labeled::getText).toList();
            check(names.containsAll(List.of(text.split(" · "))), "all acquired passive names rendered");
            checkInstalledSlotColors((WeaponState) state("weapons"));
        });
        capture("01-pause-default-passives", true);
        step(() -> {
            esc();
            check(state("mode") == RunMode.PLAYING, "Escape resumes default pause");
            seedWrappedPassives();
            esc();
        });
        step(() -> {
            checkPausePanel(0, "暂停", "继续游戏", "已安装配件", "设置", "开发者选项", "返回标题", "退出游戏");
            var chips = visibleUi().lookup("#pause-passives");
            var chipBounds = chips.localToScene(chips.getLayoutBounds());
            var names = chips.lookupAll(".label").stream().map(Labeled.class::cast).toList();
            check(names.size() == RunEconomy.Passive.values().length, "wrapped game archive shows every passive");
            check(names.stream().map(Node::getLayoutY).distinct().count() > 1, "passives wrap across multiple rows");
            for (var name : names) {
                check(!name.isTextTruncated() && chipBounds.contains(name.localToScene(name.getLayoutBounds())),
                        "wrapped passive fits the archive: " + name.getText());
            }
            esc();
            check(state("mode") == RunMode.PLAYING, "Escape resumes pause with wrapped passives");
        });
    }

    @SuppressWarnings("unchecked")
    private static void seedWrappedPassives() throws Exception {
        // A campaign normally awards two passives. Exercise the archive with a larger model set.
        var acquired = (EnumSet<RunEconomy.Passive>) field(state("economy"), "acquired");
        acquired.addAll(EnumSet.allOf(RunEconomy.Passive.class));
    }

    private static void checkInstalledSlotColors(WeaponState weapons) throws Exception {
        var art = (Canvas) actionMatching("已安装配件"::equals).lookup("#pause-mod-slots");
        check(art != null, "mod lights canvas exists");
        check(!art.getGraphicsContext2D().isImageSmoothing(), "mod lights use crisp Canvas rendering");
        var image = art.snapshot(null, null);
        var reader = image.getPixelReader();
        for (WeaponMod.Slot slot : WeaponMod.Slot.values()) {
            var theme = weapons.installed(slot).theme;
            Color color = Color.web(theme.color);
            boolean found = false;
            for (int x = 280; x < image.getWidth() && !found; x++) {
                for (int y = 12; y < 34 && !found; y++) found = color.equals(reader.getColor(x, y));
            }
            check(found, "installed slot uses its theme color " + theme.name);
        }
    }

    private static void checkPausePanel(int height, String title, String... labels) throws Exception {
        var overlay = visibleUi();
        check("pause-menu".equals(overlay.getId()), "pause screens use the V1 overlay");
        var panel = overlay.lookup("#pause-menu-panel");
        check(panel != null, "pause V1 frame exists");
        scene().getRoot().applyCss();
        scene().getRoot().layout();
        var bounds = panel.getLayoutBounds();
        boolean expectedHeight = height == 0 ? bounds.getHeight() > 458 && bounds.getHeight() <= HEIGHT
                : bounds.getHeight() == height;
        check(bounds.getWidth() == 448 && expectedHeight,
                "pause frame expected 448x" + (height == 0 ? "expanded" : height) + ", got " + bounds);
        var buttons = overlay.lookupAll(".button").stream().map(Button.class::cast).toList();
        check(buttons.size() == labels.length && buttons.stream().map(Button::getText).toList().containsAll(List.of(labels)),
                "exact pause button labels " + buttons.stream().map(Button::getText).toList());
        var texts = overlay.lookupAll(".label").stream().map(Labeled.class::cast).toList();
        check(texts.stream().anyMatch(label -> label.getText().equals(title)), "pause title " + title);
        check(texts.stream().noneMatch(label -> label.getText().contains("ENTER 确认")),
                "pause omits redundant control instructions");
        var panelBounds = panel.localToScene(bounds);
        for (Button button : buttons) {
            var buttonBounds = button.localToScene(button.getLayoutBounds());
            check(buttonBounds.getMaxY() <= panelBounds.getMaxY() - 24, "pause frame overlaps " + button.getText());
            boolean halfWidth = labels.length == 6 && List.of("返回标题", "退出游戏").contains(button.getText());
            int expectedHeightPx = switch (button.getText()) {
                case "继续游戏", "继续练习" -> 46;
                case "开发者选项" -> 40;
                case "返回工坊" -> 42;
                default -> 44;
            };
            check(button.getWidth() == (halfWidth ? 166 : 344) && button.getHeight() == expectedHeightPx,
                    "pause action has exact dimensions: " + button.getText());
            if (!"退出游戏".equals(button.getText())) {
                check(button.getLayoutX() == 52, "left edge of " + button.getText() + " matches the content column");
            }
        }
        if (labels.length == 6) {
            var titleAction = actionMatching("返回标题"::equals);
            var exitAction = actionMatching("退出游戏"::equals);
            check(titleAction.getLayoutY() == exitAction.getLayoutY()
                    && exitAction.getLayoutX() - titleAction.getLayoutX() - titleAction.getWidth() == 12,
                    "danger actions align with a 12px gutter");
        }
    }

    private static void checkFocused(String text) throws Exception {
        Button expected = actionMatching(text::equals);
        check(scene().getFocusOwner() == expected, "focus expected " + text + ", got " + scene().getFocusOwner());
        var border = expected.getBorder();
        check(border == null || border.getStrokes().stream().noneMatch(stroke ->
                        List.of(stroke.getTopStyle(), stroke.getRightStyle(), stroke.getBottomStyle(), stroke.getLeftStyle())
                                .contains(BorderStrokeStyle.DASHED)),
                "focused pause action has a dashed border: " + text);
    }

    private static void menuKey(KeyCode code, boolean shift) {
        var owner = scene().getFocusOwner();
        check(owner != null, "pause menu has a key event target");
        Event.fireEvent(owner, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, shift, false, false, false));
        Event.fireEvent(owner, new KeyEvent(KeyEvent.KEY_RELEASED, "", "", code, shift, false, false, false));
    }

    private static void captureCombatHud() throws Exception {
        step(() -> {
            actionMatching("开始游戏"::equals).fire();
            finishTransfer();
            set("stageNumber", 1);
            call("startLevel", new Class<?>[]{long.class}, 654184L);
        });
        capture("01-grass-exploration", false);
        step(() -> {
            press(KeyCode.TAB);
            check(state("mode") == RunMode.MAP, "Tab opens exploration map");
        });
        capture("05-tab-map", false);
        step(() -> {
            press(KeyCode.TAB);
            var dash = (DashState) state("dash");
            check(dash.start(1, 0), "dash preview started");
            tick(54);
            check(Math.abs(dash.cooldownProgress() - .75) < 1e-9, "dash countdown at three quarters");
            snapshot("06-dash-75-percent", false);
            enter(RoomKind.COMBAT);
            tick(24);
            var vitals = (PlayerVitals) state("vitals");
            vitals.enableLastStand();
            vitals.setCoins(120);
            ((RunEconomy) state("economy")).putInBelt(RunEconomy.Potion.LIFE_SMALL);
            set("tickets", 1);
            vitals.setHealth(2);
            vitals.setShield(2);
            vitals.shortenRechargeDelay(0);
            vitals.update(.52, false);
            vitals.applyPoison();
            var weapons = (WeaponState) state("weapons");
            check(weapons.install(WeaponMod.SHIELD_RESONANCE), "shield resonance fixture");
            tick(1);
            check(vitals.shieldRecharging() && vitals.shieldRechargeFraction() > .5, "real shield charge progress");
            snapshot("02-low-health-poison-recharge", false);

            weapons.unlock(WeaponState.Profile.SHOTGUN);
            press(KeyCode.Q);
            check(weapons.equipped() == WeaponState.Profile.SHOTGUN, "switched to shotgun");
            check(weapons.spendEnergy(weapons.energy() - 1) && !weapons.canAfford(false), "emergency ammo fixture");
            var shield = (ReflectShield) state("reflect");
            check(shield.start(new Point2D(1, 0), false), "reflect shield raised with reserve energy");
            tick(3);
            check(shield.raised() && shield.chargeFraction() < .82 && weapons.remainingEnergy() == 1, "reflect shield energy drain in progress");
            snapshot("03-reflect-emergency", false);
        });
        step(() -> {
            var vitals = (PlayerVitals) state("vitals");
            vitals.setHealth(vitals.maxHealth());
            vitals.setShield(vitals.shieldCapacity());
            vitals.clearPoison();
            var weapons = (WeaponState) state("weapons");
            weapons.restore(weapons.capacity());
            set("stageNumber", 5);
            call("startLevel", new Class<?>[]{long.class}, 654188L);
            enter(RoomKind.EXIT);
            double x = (double) state("playerX");
            double y = (double) state("playerY");
            teleport(new Point2D(x - 86, y + 36));
            ((SlimeIntroduction) state("bossIntroduction")).finish();
            var shotField = (ShotField) state("shots");
            shotField.feedback.hit(4, false);
            shotField.feedback.hit(8, true);
            tick(30);
            check(((SlimeBattle) state("boss")).active(), "stage 1-5 boss active");
            snapshot("04-boss-combo-crit", false);
        });
    }

    private static void captureTrainingKeycaps() throws Exception {
        step(() -> {
            actionMatching("开始游戏"::equals).fire();
            tick(21);
            check(!((Node) state("tutorialCue")).isVisible(), "home cue waits for the transfer");
            finishTransfer();
            teleport(new Point2D(136, 0));
            tick(12);
            var cue = (Labeled) state("tutorialCue");
            check(drawn(cue) && cue.getLayoutY() == 14, "first visit shows the home cue");
            boolean interact = false;
            for (Object fixture : (List<?>) state("interactables")) {
                if ("homeExit".equals(field(fixture, "id"))) interact = drawn((Node) field(fixture, "prompt"));
            }
            check(interact, "the nearby portal displays its interaction prompt");
        });
        capture("01-home-pre-hint", false);
        step(() -> {
            use("homeExit");
            finishTransfer();
            var cue = (Labeled) state("tutorialCue");
            check(drawn(cue) && cue.getLayoutY() == 14, "workshop cue clears the target readout");
            use("workshopExit");
            check(!cue.isVisible(), "the route dialog hides the cue");
            check(visibleUi().lookupAll(".label").stream().map(Labeled.class::cast)
                    .anyMatch(label -> label.getText().startsWith("1 配枪") && label.getText().endsWith("5 补给")),
                    "five-stop preview below the subtitle");
        });
        capture("02-workshop-portal-modal", true);
        step(() -> {
            button(ChambyrinthApp.BEGIN_TRAINING);
            tick(21);
            check(!((Node) state("trainingGuide")).isVisible(), "marker waits for transfer completion");
            finishTransfer();
            move(KeyCode.D, 20);
            checkGuide("左键射击");
        });
        capture("03-training-range-keycaps", false);
        step(() -> {
            var range = (Node) state("trainingGuide");
            call("loadTrainingArea", new Class<?>[]{WorkshopTraining.Area.class}, WorkshopTraining.Area.MELEE);
            tick(8);
            check(range.getParent() == null, "room change detaches the old projection");
            checkGuide("W ＋ 空格   1/3");
            esc();
            check(!((Node) state("trainingGuide")).isVisible(), "pause hides the marker");
            esc();
            checkGuide("W ＋ 空格   1/3");
        });
        capture("04-training-dash-keycaps", false);
        step(() -> {
            call("loadTrainingArea", new Class<?>[]{WorkshopTraining.Area.class}, WorkshopTraining.Area.SHIELD);
            var battle = (GrassBattle) state("battle");
            teleport(WorkshopTraining.PAD);
            mouse(MouseEvent.MOUSE_MOVED, WorkshopTraining.MUZZLE.getX(), WorkshopTraining.MUZZLE.getY());
            approachShield(battle, .34);
            FXGL.getInput().mockButtonPress(MouseButton.SECONDARY);
            tick(34);
            FXGL.getInput().mockButtonRelease(MouseButton.SECONDARY);
            approachShield(battle, .12);
            FXGL.getInput().mockButtonPress(MouseButton.SECONDARY);
            tick(9);
            FXGL.getInput().mockButtonRelease(MouseButton.SECONDARY);
            // A normal parry leaves the next seed and its timing window available for practice.
            approachShield(battle, .05);
            FXGL.getGameScene().update(0);
            checkGuide("按 E 继续");
            snapshot("05-training-parry-caliper", false);
            press(KeyCode.E);
            check(state("mode") == RunMode.INTERACTION && !((Node) state("trainingGuide")).isVisible(),
                    "briefing hides the projection");
            button("知道了");
            check(!((Node) state("trainingGuide")).isVisible(), "the fight starts without a stale E badge");
            call("loadTrainingArea", new Class<?>[]{WorkshopTraining.Area.class}, WorkshopTraining.Area.SUPPLIES);
            checkGuide("按 E 开宝箱");
            use("trainingChest");
            check(!((Node) state("trainingGuide")).isVisible(), "opening the chest retires its badge immediately");
            esc();
            button("返回工坊");
            finishTransfer();
            check(state("trainingGuide") == null, "leaving training releases the guide");
            use("workshopExit");
            button(ChambyrinthApp.SKIP_TRAINING);
            finishTransfer();
            ((RunEconomy) state("economy")).putInBelt(RunEconomy.Potion.ENERGY_SMALL);
            tick(2);
            var notice = (Labeled) state("noticeText");
            check(notice.isVisible() && notice.getText().equals("[F] 饮用随身药水"), "real potion hint");
        });
        capture("06-run-notice-pill", false);
        step(() -> {
            var notice = (Labeled) state("noticeText");
            esc();
            check(!notice.isVisible(), "pause hides the receipt");
            esc();
            check(notice.isVisible(), "resume restores unexpired receipt");
            tick(160);
            check(!notice.isVisible(), "expired receipt is hidden");
        });
    }

    private static void checkGuide(String text) throws Exception {
        var marker = (Labeled) state("trainingMarker");
        var projection = (Canvas) state("trainingGuide");
        check(marker.getOpacity() == 0 && marker.isVisible() && text.equals(marker.getText())
                && drawn(projection) && text.equals(projection.getAccessibleText()), "one sharp marker: " + text);
    }

    private static void approachShield(GrassBattle battle, double seconds) {
        for (int i = 0; i < 150 && battle.trainingSeedTimeToShield(WorkshopTraining.PAD) > seconds; i++) tick(1);
        check(battle.trainingSeedTimeToShield(WorkshopTraining.PAD) <= seconds, "incoming seed at " + seconds);
    }

    private static void verifyOtherScreens() throws Exception {
        step(()->press(KeyCode.Z));
        step(()->{
            use("宝箱");
            // Let the chest-opening effect finish before checking the reward panel.
            tick(24);
        });
        capture("chest",true);
        step(GrassPlaythrough::esc);
        step(()->{
            set("stageNumber",4);call("showWorkshop",new Class<?>[0]);
            use("能力选择");
        });
        capture("ability",true);
        click("领取");
        step(UiDesignPlaythrough::openShop);
        capture("shop",true);
        click("枪械配件");
        capture("shop-parts",true);
        step(()->{
            int coins=((PlayerVitals)state("vitals")).coins();
            actionMatching("购买 · 16 金币"::equals).fire();
            check(((PlayerVitals)state("vitals")).coins()==coins,"part payment before confirmation");
            actionMatching("支付 16 金币"::equals).fire();
            check(((PlayerVitals)state("vitals")).coins()==coins-16,"stage 1-4 part price");
        });
        click("药水");
        step(()->check(actionMatching("购买 · 10 金币"::equals)!=null,"stage 1-4 energy bottle on potion shelf"));
        step(GrassPlaythrough::esc);
        step(()->call("result",new Class<?>[]{boolean.class},true));
        step(GrassPlaythrough::esc);
        capture("result",true);
        click("返回标题");
        step(()->check(actionMatching("开始游戏"::equals)!=null,"return to title"));
    }
    private static void openShop() throws Exception {
        var run = (RunEconomy) state("economy");
        run.vitals.setCoins(100);
        long seed = 100;
        while (MeadowStudyLayout.baseMap(seed, 3).rooms().stream().noneMatch(r -> r.kind() == RoomKind.SHOP)) seed++;
        call("startLevel", new Class<?>[]{long.class}, seed);
        enter(RoomKind.SHOP);
        if (REMAINING_FRAMES) {
            var shelf = run.shop(3, (int) state("currentRoomId"));
            run.vitals.addCoins(shelf.goods.get(3).price());
            check(run.purchase(shelf, 3, false), "one potion sold before entering the shop");
            run.drink();
        }
        use("商店");
    }

    public static void main(String[] args) {
        PlaythroughPreferences.isolate(!TRAINING_KEYCAPS);
        System.setProperty("demo.seed", REMAINING_FRAMES ? "28312" : "654184");
        var runner=new Thread(()->{
            try{
                verify();
                System.out.println("UI DESIGN PASS "+WIDTH+"x"+HEIGHT);
                Platform.runLater(()->FXGL.getGameController().exit());
            }catch(Throwable problem){problem.printStackTrace();System.exit(1);}
        },"ui-design-playthrough");
        runner.setDaemon(true);runner.start();
        GameApplication.launch(ChambyrinthApp.class,args);
    }
}
