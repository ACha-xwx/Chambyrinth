package com.chambyrinth;

import com.almasb.fxgl.app.GameApplication;
import com.almasb.fxgl.dsl.FXGL;
import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Labeled;
import javafx.scene.control.Slider;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Pane;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import static com.chambyrinth.GrassPlaythrough.*;

/** Headed checks against the production scene. Checkpoints position the player at fixtures
 * and seed room/economy states. Input, rewards, installations and screen transitions are live. */
public final class UiDesignPlaythrough {
    private static final int WIDTH = Integer.getInteger("ui.width",1280);
    private static final int HEIGHT = WIDTH*9/16;
    private static final boolean COMBAT_HUD = Boolean.getBoolean("ui.combatHud");
    private static final Path OUT = COMBAT_HUD ? Path.of("target", "combat-hud-qa")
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
    private static void set(String name,Object value) throws Exception {
        var f=ChambyrinthApp.class.getDeclaredField(name);
        f.setAccessible(true);f.set(app,value);
    }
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
        for(Node current=child;current!=null;current=current.getParent()) if(!current.isVisible() || current.getOpacity()==0)return false;
        return true;
    }
    private static void capture(String name,boolean modal) throws Exception {
        // Separate pulses allow layout, focus-on-show and window scaling to settle.
        Thread.sleep(160);
        step(() -> snapshot(name, modal));
    }

    private static void snapshot(String name, boolean modal) throws Exception {
        FXGL.getGameScene().getViewport().onUpdate(1. / 60);
        var scene=scene();scene.getRoot().applyCss();scene.getRoot().layout();
        var root=modal?visibleUi():(Parent)state("uiLayer");
        check(Math.abs(scene.getWidth()-WIDTH)<1 && Math.abs(scene.getHeight()-HEIGHT)<1,"unexpected client area "+scene.getWidth()+"x"+scene.getHeight());
        if(modal && !inside(scene.getFocusOwner(),root)) defects.add(name+" focus outside top screen: "+scene.getFocusOwner());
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
        var shot=scene.snapshot(null);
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
    private static void teleport(Point2D at) throws Exception {
        player().translate(at.getX()-(double)state("playerX"),at.getY()-(double)state("playerY"));
        set("playerX",at.getX());set("playerY",at.getY());
    }
    private static void use(String name) throws Exception {
        for(Object fixture:(List<?>)state("interactables")) {
            if(!name.equals(field(fixture,"id")))continue;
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
        if (COMBAT_HUD) {
            captureCombatHud();
            if (!defects.isEmpty()) throw new AssertionError(String.join("\n", defects));
            return;
        }
        if(!SAMPLES)capture("title",true);
        step(()->{actionMatching("开始游戏"::equals).fire();finishTransfer();});
        step(()->{use("homeExit");finishTransfer();});
        step(()->use("改枪老虎机"));
        capture("workshop",true);
        for(int spin=0;spin<3;spin++){
            click("投入 1 张券");
            Thread.sleep(1200);
            if(fx(()->!((SlotMachine)state("machine")).prizes().isEmpty()))break;
        }
        capture("workshop-prize",true);
        step(()->{
            var machine=(SlotMachine)state("machine");
            int before=machine.prizes().size();check(before>0,"starter guarantee");
            actionMatching(t->t.contains("安装") || t.equals("替换")).fire();
            check(machine.prizes().size()==before-1,"prize installation");
        });
        capture("workshop-installed",true);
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
            vitals.coins = 120;
            ((RunEconomy) state("economy")).putInBelt(RunEconomy.Potion.LIFE_SMALL);
            set("tickets", 1);
            vitals.health = 2;
            vitals.shield = 2;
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
            tick(19);
            check(shield.raised() && shield.holdRemaining() < .75, "reflect shield countdown in progress");
            snapshot("03-reflect-emergency", false);
        });
        step(() -> {
            var vitals = (PlayerVitals) state("vitals");
            vitals.health = vitals.maxHealth;
            vitals.shield = vitals.shieldCapacity();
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
            set("stageNumber",3);call("showWorkshop",new Class<?>[0]);
            use("能力选择");
        });
        capture("ability",true);
        click("领取");
        step(()->{
            var vitals=(PlayerVitals)state("vitals");
            vitals.coins=100;
            long seed=100;
            while(MeadowStudyLayout.baseMap(seed,3).rooms().stream().noneMatch(r->r.kind()==RoomKind.SHOP))seed++;
            call("startLevel",new Class<?>[]{long.class},seed);enter(RoomKind.SHOP);use("商店");
        });
        capture("shop",true);
        click("枪械配件");
        capture("shop-parts",true);
        step(()->{
            int coins=((PlayerVitals)state("vitals")).coins;
            actionMatching("30 金币"::equals).fire();
            check(((PlayerVitals)state("vitals")).coins==coins,"part payment before confirmation");
            actionMatching("支付 30 金币"::equals).fire();
            check(((PlayerVitals)state("vitals")).coins==coins-30,"stage 1-3 part price");
        });
        click("药水");
        step(()->check(actionMatching("24 金币"::equals)!=null,"stage 1-3 energy bottle on potion shelf"));
        step(GrassPlaythrough::esc);
        step(()->call("result",new Class<?>[]{boolean.class},true));
        capture("result",true);
        click("返回标题");
        step(()->check(actionMatching("开始游戏"::equals)!=null,"return to title"));
    }
    public static void main(String[] args) {
        PlaythroughPreferences.isolate();
        System.setProperty("demo.seed","654184");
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
