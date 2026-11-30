package com.chambyrinth;

import com.almasb.fxgl.app.GameApplication;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import static com.almasb.fxgl.dsl.FXGL.*;
import static com.chambyrinth.GrassPlaythrough.*;

public class WorkshopTrainingPlaythrough {
    static Object state(String key) throws Exception {return field(app,key);}
    private static Point2D feet() throws Exception {
        return new Point2D((double)state("playerX"),(double)state("playerY"));
    }

    private static void dash(KeyCode direction) {
        getInput().mockKeyPress(direction);
        press(KeyCode.SPACE);
        tick(22);
        getInput().mockKeyRelease(direction);
        tick(3);
    }

    static void verify() throws Exception {
        app=(ChambyrinthApp)getApp();
        button("开始游戏");finishTransfer();move(KeyCode.D,60);press(KeyCode.E);finishTransfer();
        move(KeyCode.D,90);press(KeyCode.E);
        snapshot("training-portal");
        button(ChambyrinthApp.SKIP_TRAINING);finishTransfer();
        check(state("gameMap")!=null,"first visit can start campaign directly");
        esc();button("返回标题");button("确认返回标题");
        button("开始游戏");finishTransfer();move(KeyCode.D,60);press(KeyCode.E);finishTransfer();
        var kit=(WeaponState)state("weapons");
        Object economy=state("economy");
        Object workshopTheme=field(state("music"),"indoor");
        check(workshopTheme!=null,"workshop theme loaded");
        var vitals=(PlayerVitals)state("vitals");
        move(KeyCode.D,90);press(KeyCode.E);button(ChambyrinthApp.BEGIN_TRAINING);finishTransfer();
        esc();button("返回工坊");finishTransfer();
        check(state("weapons")==kit && state("economy")==economy,"early return restores workshop");
        press(KeyCode.E);button(ChambyrinthApp.BEGIN_TRAINING);finishTransfer();

        WorkshopTraining yard=yard();
        check(yard.area==WorkshopTraining.Area.RANGE && doorClosed(),"range starts with its east door closed");
        snapshot("training-route");
        move(KeyCode.D,24);
        hold(-58,-4);tick(40);release(-58,-4);
        check(yard.step==WorkshopTraining.Step.SWITCH_WEAPON,"breaking the crate opens the weapon drill");
        var trainingWeapons=(WeaponState)state("weapons");
        check(trainingWeapons.equipped()==WeaponState.Profile.PISTOL
                && trainingWeapons.unlocked(WeaponState.Profile.SHOTGUN),"training shotgun is ready to select");
        press(KeyCode.Q);tick(1);
        check(trainingWeapons.equipped()==WeaponState.Profile.SHOTGUN,"Q selects the shotgun");
        press(KeyCode.DIGIT1);
        check(trainingWeapons.equipped()==WeaponState.Profile.PISTOL,"1 selects the pistol");
        press(KeyCode.DIGIT2);
        check(trainingWeapons.equipped()==WeaponState.Profile.SHOTGUN,"2 selects the shotgun");
        press(KeyCode.Q);
        check(trainingWeapons.equipped()==WeaponState.Profile.PISTOL,"Q cycles back to the pistol");
        move(KeyCode.D,7);move(KeyCode.W,13);
        hold(12,-12);tick(36);release(12,-12);
        check(yard.step==WorkshopTraining.Step.SWITCH_WEAPON && doorClosed(),"pistol hits leave the door closed");
        press(KeyCode.Q);
        hold(12,-12);tick(36);release(12,-12);
        check(yard.step==WorkshopTraining.Step.PASSAGE,"a real shotgun hit opens the range door");
        nextRoom(WorkshopTraining.Area.MACHINE);

        move(KeyCode.D,17);press(KeyCode.E);
        check(state("mode")==RunMode.INTERACTION && doorClosed(),"real slot panel opens before the first fight");
        snapshot("training-machine");
        button("投入 1 张券");esc();press(KeyCode.E);
        var slot=(SlotMachine)state("machine");
        check(!slot.winningLines().isEmpty() && doorClosed(),"spinning guarantees a line and keeps the door closed");
        layoutScene();
        while (!slot.prizes().isEmpty()) {
            button("放弃");
            layoutScene();
        }
        esc();press(KeyCode.E);
        check((int)state("tickets")==1,"discarded practice prize can be retried");
        button("投入 1 张券");esc();press(KeyCode.E);
        layoutScene();
        var prize=slot.prizes().getFirst();
        var install=(javafx.scene.control.Button)getPrimaryStage().getScene().getRoot().lookup("#install-"+prize.mod().name());
        install.fire();esc();tick(1);
        check(trainingWeapons.owns(prize.mod()) && yard().step==WorkshopTraining.Step.PASSAGE,
                "actual installation opens the door");
        move(KeyCode.S,9);move(KeyCode.D,36);
        nextRoom(WorkshopTraining.Area.MELEE);

        yard=yard();
        var battle=(GrassBattle)state("battle");
        move(KeyCode.W,18);
        check((int)field(yard,"dashTarget")==0,"walking doesn't check off a dash waypoint");
        move(KeyCode.S,18);
        dash(KeyCode.W);
        check((int)field(yard,"dashTarget")==1,"north waypoint");
        snapshot("training-dash");
        getInput().mockKeyPress(KeyCode.D);press(KeyCode.SPACE);getInput().mockKeyRelease(KeyCode.D);
        check(!((DashState)state("dash")).active(),"cooldown rejects immediate dash");
        tick(55);dash(KeyCode.D);
        check((int)field(yard,"dashTarget")==2,"east waypoint");
        tick(55);dash(KeyCode.S);
        check(yard.step==WorkshopTraining.Step.MELEE_READY,"third waypoint unlocks melee briefing, feet "+feet());
        readBriefing(battle);
        check(yard.step==WorkshopTraining.Step.MELEE && battle.enemyFeet().size()==3,"three melee enemies after confirmation");
        check(field(state("music"),"indoor")==workshopTheme,"melee lesson keeps the workshop theme");
        snapshot("training-melee");
        move(KeyCode.S,7);
        check(feet().getY()<32,"low wall stops straight movement");
        move(KeyCode.A,17);move(KeyCode.S,11);
        check(feet().getY()>32,"player can circle the wall");
        dash(KeyCode.A);
        clearFight(battle);
        check(yard.step==WorkshopTraining.Step.PASSAGE,"melee clear opens the east door");
        move(KeyCode.W,17);
        nextRoom(WorkshopTraining.Area.SHIELD);

        yard=yard();
        battle=(GrassBattle)state("battle");
        move(KeyCode.D,18);
        var hint=(Label)state("trainingHint");
        var feedback=(Label)state("trainingFeedback");
        String blockText=hint.getText();
        tick(110);
        check(yard.step==WorkshopTraining.Step.BLOCK && hint.getText().equals(blockText),"missed seed leaves the block instruction stable");
        tick(20);
        for(int i=0;i<165 && battle.trainingSeedTimeToShield(feet())>.34;i++) tick(1);
        check(battle.trainingSeedTimeToShield(feet())<=.34,"block seed in reach at "+feet()+" / "+battle.trainingSeedTimeToShield(feet()));
        mouse(MouseEvent.MOUSE_MOVED,122,-6);
        getInput().mockButtonPress(MouseButton.SECONDARY);
        var shield=(ReflectShield)state("reflect");
        check(shield.raised() && shield.direction.getX()>.80,"block starts toward target, direction "+shield.direction+" energy "+trainingWeapons.remainingEnergy());
        tick(34);
        getInput().mockButtonRelease(MouseButton.SECONDARY);
        check(yard.step==WorkshopTraining.Step.PARRY,"held right click blocks a real seed, feet "+feet()+" feedback "+feedback.getText()+" t "+battle.trainingSeedTimeToShield(feet()));
        String parryText=hint.getText();
        String marker=((Label)state("trainingMarker")).getText();
        getInput().mockButtonPress(MouseButton.SECONDARY);tick(65);
        check(((ReflectShield)state("reflect")).overheated() && hint.getText().equals(parryText),
                "shield expiry leaves parry instruction in place");
        getInput().mockButtonRelease(MouseButton.SECONDARY);
        for(int i=0;i<170 && battle.trainingSeedTimeToShield(feet())>.05;i++) tick(1);
        check(battle.trainingSeedTimeToShield(feet())<=.05,"seed enters the perfect timing window");
        getInput().mockButtonPress(MouseButton.SECONDARY);tick(4);getInput().mockButtonRelease(MouseButton.SECONDARY);
        check((boolean)field(yard,"perfect"),"perfect parry uses campaign timing");
        tick(200);
        check(hint.getText().equals(parryText) && ((Label)state("trainingMarker")).getText().equals(marker)
                        && feedback.getText().contains("完美弹反成功"),
                "prompt and marker remain stable and success survives later seeds");
        snapshot("training-parry");
        readBriefing(battle);
        check(yard.step==WorkshopTraining.Step.RANGED && battle.enemyFeet().size()==3,"three flowers after confirmation");
        check(field(state("music"),"indoor")==workshopTheme,"parry lesson keeps the workshop theme");
        snapshot("training-flowers");
        clearFight(battle);
        check(yard.step==WorkshopTraining.Step.RANGED_RETRY && doorClosed(),"shooting every flower leaves the parry goal and retry");
        readBriefing(battle);
        check(yard.step==WorkshopTraining.Step.RANGED && battle.enemyFeet().size()==3,"retry respawns all three flowers");
        reflectFlowerSeed(battle);
        check((boolean)field(yard,"battleParry"),"a live flower seed can be reflected from the practice mark");
        clearFight(battle);
        check(yard.step==WorkshopTraining.Step.PASSAGE,"parry and clear open the supply route");
        nextRoom(WorkshopTraining.Area.SUPPLIES);

        yard=yard();
        move(KeyCode.D,18);press(KeyCode.E);
        check(yard.step==WorkshopTraining.Step.SUPPLY,"opened the training chest");
        var trainingEconomy=(RunEconomy)state("economy");
        check(trainingEconomy.carried()==RunEconomy.Potion.ENERGY_SMALL,"chest reward goes to the potion slot");
        snapshot("training-supply");
        trainingWeapons.restore(trainingWeapons.capacity());
        press(KeyCode.F);tick(1);
        check(yard.step==WorkshopTraining.Step.SUPPLY && trainingEconomy.carried()!=null,"full energy preserves potion");
        hold(110,-20);tick(4);release(110,-20);
        double depleted=trainingWeapons.remainingEnergy();
        press(KeyCode.F);tick(1);
        check(yard.step==WorkshopTraining.Step.EXIT && trainingEconomy.carried()==null
                && trainingWeapons.remainingEnergy()>depleted,"F consumes the potion and restores energy");
        move(KeyCode.S,11);move(KeyCode.D,40);move(KeyCode.W,9);press(KeyCode.E);finishTransfer();
        check(state("gameMap")!=null,"training exit leads straight into 1-1");
        check(field(state("music"),"indoor")==null && field(state("music"),"meadow")!=null,
                "finishing training switches to meadow theme");
        check(state("weapons")==kit && state("economy")==economy && state("vitals")==vitals,"training preserved run state");
        check(!kit.unlocked(WeaponState.Profile.SHOTGUN) && !kit.owns(prize.mod()),"practice equipment stays in training");
        System.out.println("PASS five rooms, real slot installation and retry, melee cover and dash, stable parry prompts, three flowers with parry retry, supplies, 1-1");
    }

    private static void layoutScene() {
        var root=getPrimaryStage().getScene().getRoot();
        root.applyCss();
        root.layout();
    }

    private static WorkshopTraining yard() throws Exception { return (WorkshopTraining)state("training"); }

    private static boolean doorClosed() throws Exception { return !((BattleDoors)state("battleDoors")).bars.isEmpty(); }

    private static void nextRoom(WorkshopTraining.Area area) throws Exception {
        double lane=area==WorkshopTraining.Area.SUPPLIES ? WorkshopTraining.SHIELD_PASSAGE.getY() : 0;
        for(int i=0;i<100 && yard().area!=area;i++) {
            if (feet().getY()>lane+3) move(KeyCode.W,1);
            else if (feet().getY()<lane-3) move(KeyCode.S,1);
            else move(KeyCode.D,1);
        }
        check(yard().area==area,"walked through east door to "+area+", feet "+feet());
    }

    private static void readBriefing(GrassBattle battle) throws Exception {
        Point2D start=feet();
        press(KeyCode.E);move(KeyCode.D,12);tick(300);press(KeyCode.E);
        check(state("mode")==RunMode.INTERACTION && battle.enemyFeet().isEmpty() && feet().equals(start),
                "briefing waits for confirmation while player and enemies are paused");
        button("知道了");
    }

    private static void clearFight(GrassBattle battle) throws Exception {
        press(KeyCode.DIGIT1);
        for(int i=0;i<180 && battle.locked();i++) {
            if (battle.enemyFeet().isEmpty()) {tick(1);continue;}
            var at=battle.enemyFeet().getFirst().add(0,-14);
            hold(at.getX(),at.getY());tick(12);release(at.getX(),at.getY());
            if (i%12==11) move(i%24==11 ? KeyCode.S : KeyCode.W,11);
        }
        check(!battle.locked(),"battle can be cleared by normal shots");
    }

    private static void reflectFlowerSeed(GrassBattle battle) throws Exception {
        for(int i=0;i<540;i++) {
            for (Object missile : (java.util.List<?>)field(battle,"missiles")) {
                var bolt=(SeedBolt)field(missile,"bolt");
                var incoming=bolt.position.subtract(feet().add(0,-10));
                if (bolt.reflected || incoming.magnitude()>ReflectShield.RADIUS+12) continue;
                mouse(MouseEvent.MOUSE_MOVED,bolt.position.getX(),bolt.position.getY());
                getInput().mockButtonPress(MouseButton.SECONDARY);
                tick(5);getInput().mockButtonRelease(MouseButton.SECONDARY);
                if ((boolean)field(yard(),"battleParry")) return;
                break;
            }
            tick(1);
        }
    }

    public static void main(String[] args) {
        PlaythroughPreferences.isolate(false);
        Thread run=new Thread(()->{
            try {
                boolean ready=false;
                for(int i=0;i<100 && !ready;i++) {
                    Thread.sleep(150);
                    var probe=new FutureTask<Boolean>(()->getPrimaryStage().getScene().getRoot().lookup(".button")!=null);
                    try {Platform.runLater(probe);ready=probe.get(1,TimeUnit.SECONDS);} catch(Exception ignored) {}
                }
                check(ready,"title");
                var play=new FutureTask<Void>(()->{verify();return null;});
                Platform.runLater(play);play.get(80,TimeUnit.SECONDS);
                Platform.runLater(()->getGameController().exit());
            } catch(Throwable ex) {ex.printStackTrace();System.exit(1);}
        });
        run.setDaemon(true);run.start();
        GameApplication.launch(ChambyrinthApp.class,args);
    }
}
