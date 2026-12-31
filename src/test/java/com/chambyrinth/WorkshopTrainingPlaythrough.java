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
        move(KeyCode.D,90);press(KeyCode.E);button(ChambyrinthApp.BEGIN_TRAINING);button("跳过背景");finishTransfer();
        esc();button("返回工坊");finishTransfer();
        check(state("weapons")==kit && state("economy")==economy,"early return restores workshop");
        press(KeyCode.E);button(ChambyrinthApp.BEGIN_TRAINING);button("跳过背景");finishTransfer();

        WorkshopTraining yard=yard();
        var hint=(Label)state("trainingHint");
        var marker=(Label)state("trainingMarker");
        check(yard.area==WorkshopTraining.Area.RANGE && doorClosed(),"range starts with its east door closed");
        snapshot("training-route");
        move(KeyCode.D,34);
        check(yard.step==WorkshopTraining.Step.CRATE && marker.getText().equals("左键射击"),
                "stepping onto the stance line begins crosshair pistol practice");
        for (var crate : WorkshopTraining.RANGE_CRATES) {
            double cx = crate.x() + crate.width() / 2.0, cy = crate.y() + crate.height() / 2.0;
            hold(cx, cy);tick(36);release(cx, cy);
        }
        check(yard.step==WorkshopTraining.Step.SWITCH_WEAPON && marker.getText().equals("按 Q 换枪"),
                "breaking the three crosshair crates unlocks shotgun switch");
        snapshot("training-weapon-switch");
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
        move(KeyCode.D,24);
        hold(WorkshopTraining.TARGET.getX(),WorkshopTraining.TARGET.getY());tick(36);release(WorkshopTraining.TARGET.getX(),WorkshopTraining.TARGET.getY());
        check(yard.step==WorkshopTraining.Step.SWITCH_WEAPON && doorClosed(),"pistol hits leave the door closed");
        press(KeyCode.Q);
        hold(WorkshopTraining.TARGET.getX(),WorkshopTraining.TARGET.getY());tick(36);release(WorkshopTraining.TARGET.getX(),WorkshopTraining.TARGET.getY());
        check(yard.step==WorkshopTraining.Step.PASSAGE,"a real shotgun hit opens the range door");
        nextRoom(WorkshopTraining.Area.MACHINE);
        marker=(Label)state("trainingMarker");
        check(marker.isVisible() && marker.getText().equals("按 E 打开改枪机"),
                "the machine shows a single interaction guide from the entrance");
        snapshot("training-machine-guide");

        move(KeyCode.D,17);press(KeyCode.E);
        check(state("mode")==RunMode.INTERACTION && doorClosed(),"real slot panel opens before the first fight");
        snapshot("training-machine");
        button("投入 1 张券");esc();press(KeyCode.E);
        var slot=(SlotMachine)state("machine");
        check(!slot.winningLines().isEmpty() && doorClosed(),"spinning guarantees a line and keeps the door closed");
        layoutScene();
        var target=AttachmentLesson.TARGET;
        var stance=AttachmentLesson.STANCE;
        var startEnergy=trainingWeapons.remainingEnergy();
        snapshot("training-attachment-bees");
        button("装到手枪");layoutScene();button("装到手枪");button("去试射");tick(20);
        check(AttachmentLesson.assembled(trainingWeapons,ModLink.FLAME) && doorClosed(), "first recipe mounted on pistol");
        move(KeyCode.W,9);tick(12);
        snapshot("training-attachment-flame");
        hold(target.getX(),target.getY());tick(24);
        check(slot.lessonRecipe()==ModLink.FLAME,"a cold hit cannot complete the lesson");
        for(int i=0;i<150 && slot.lessonRecipe()==ModLink.FLAME;i++) tick(1);
        release(target.getX(),target.getY());tick(3);
        check(slot.lessonRecipe()==ModLink.KALEIDOSCOPE && (int)state("tickets")==1 && doorClosed(),
                "actual burning bee hit grants one second voucher at "+feet());
        snapshot("training-attachment-burning");
        move(KeyCode.S,9);tick(8);press(KeyCode.E);layoutScene();
        button("投入 1 张券");esc();press(KeyCode.E);layoutScene();
        snapshot("training-attachment-prizes");
        button("装到霰弹枪");esc();tick(1);
        check(doorClosed() && slot.prizes().size()==1 && AttachmentLesson.fitted(trainingWeapons,WeaponMod.CONSTANT),
                "one installed part cannot finish the lesson");
        press(KeyCode.E);layoutScene();button("装到手枪");
        snapshot("training-attachment-plan");
        button("去试射");tick(20);
        check(AttachmentLesson.assembled(trainingWeapons,ModLink.KALEIDOSCOPE) && doorClosed(), "assembly alone keeps the east door closed");
        check(trainingWeapons.reserveCount(WeaponMod.SWARM_VOLLEY)==1,"replaced volley goes to inventory");
        check(trainingWeapons.equipped()==WeaponState.Profile.SHOTGUN,"shotgun ready without manual switching");
        move(KeyCode.W,9);tick(12);
        for (int i=0;i<44 && feet().getX()<stance.getX()-5;i++) move(KeyCode.D,1);
        tick(8);
        for (int i=0;i<8 && feet().getY()<stance.getY()-4;i++) move(KeyCode.S,1);
        tick(12);
        snapshot("training-attachment-charge");
        hold(target.getX(),target.getY());tick(64);
        var prompt = (Label)state("trainingHint");
        check(trainingWeapons.prisms()>0 && prompt.getText().contains("现在按") && doorClosed(),
                "close shotgun hit readies the real burst window: "+feet()+" / "+prompt.getText());
        release(target.getX(),target.getY());tick(180);
        check(prompt.getText().contains("现在按") && doorClosed(),"green ring waits after releasing the mouse");
        snapshot("training-attachment-ready");
        press(KeyCode.Q);tick(9);
        check(yard().step==WorkshopTraining.Step.PASSAGE && !doorClosed() && trainingWeapons.remainingEnergy()==startEnergy,
                "real burst fires the prism link without using campaign ammo");
        snapshot("training-attachment-linked");
        System.out.println("ATTACHMENT LESSON PASS: four installs, burning swarm, guided shotgun, delayed burst and kaleidoscope");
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
        marker=(Label)state("trainingMarker");
        check(yard.step==WorkshopTraining.Step.MELEE_READY && marker.isVisible()
                        && marker.getText().equals("按 E 开始实战"),
                "the third waypoint unlocks and highlights the melee briefing");
        snapshot("training-melee-continue");
        readBriefing(battle,false);
        check(yard.step==WorkshopTraining.Step.MELEE && battle.enemyFeet().size()==5,"five mixed kiting enemies after confirmation");
        check(field(state("music"),"indoor")==workshopTheme,"melee lesson keeps the workshop theme");
        snapshot("training-melee");
        dash(KeyCode.A);
        clearFight(battle);
        check(yard.step==WorkshopTraining.Step.PASSAGE,"kiting clear opens the east door");
        move(KeyCode.W,17);
        nextRoom(WorkshopTraining.Area.SHIELD);

        yard=yard();
        battle=(GrassBattle)state("battle");
        move(KeyCode.D,18);
        hint=(Label)state("trainingHint");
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
        marker=(Label)state("trainingMarker");
        var meter=(javafx.scene.layout.VBox)state("trainingMeterPanel");
        String parryText=hint.getText();
        check(parryText.contains("金框") && meter.isVisible() && !marker.isVisible() && shield.chargeFraction()==1 && !shield.raised(),
                "parry practice begins with full independent charge");
        getInput().mockButtonPress(MouseButton.SECONDARY);tick(65);
        check(shield.raised() && hint.getText().equals(parryText) && feedback.getText().equals("松开右键"),
                "release the held shield before another parry attempt");
        getInput().mockButtonRelease(MouseButton.SECONDARY);

        for(int i=0;i<170 && battle.trainingSeedTimeToShield(feet())>.12;i++) tick(1);
        check(battle.trainingSeedTimeToShield(feet())>ReflectShield.PERFECT_WINDOW,
                "practice seed is still outside the perfect window");
        getInput().mockButtonPress(MouseButton.SECONDARY);tick(9);getInput().mockButtonRelease(MouseButton.SECONDARY);
        check(yard.readyForFight() && marker.isVisible() && marker.getText().equals("按 E 继续")
                        && hint.getText().equals(parryText) && !((boolean)field(yard,"perfect")),
                "a normal parry highlights E and allows another attempt at a perfect parry");
        for(int i=0;i<170 && battle.trainingSeedTimeToShield(feet())>.05;i++) tick(1);
        check(battle.trainingSeedTimeToShield(feet())<=.05,"another seed enters the perfect timing frame");
        snapshot("training-parry-timing");
        getInput().mockButtonPress(MouseButton.SECONDARY);tick(4);getInput().mockButtonRelease(MouseButton.SECONDARY);
        check((boolean)field(yard,"perfect") && hint.getText().equals("完美弹反成功"),
                "perfect parry replaces the practice instruction with success");
        check(!((java.util.List<?>)field(battle,"missiles")).isEmpty(),"the successful parry visibly returns a seed");
        tick(200);
        check(hint.getText().equals("完美弹反成功") && marker.isVisible() && marker.getText().equals("按 E 继续")
                        && !feedback.isVisible()
                        && ((java.util.List<?>)field(battle,"missiles")).isEmpty(),
                "E stays prominent and practice fire stops after a perfect parry");
        move(KeyCode.A,4);
        check(marker.getLayoutX()==feet().getX(),"the E prompt follows the player");
        move(KeyCode.D,4);
        snapshot("training-parry-continue");
        readBriefing(battle,true);
        check(yard.step==WorkshopTraining.Step.RANGED && battle.enemyFeet().size()==1 && doorClosed(),
                "one flower after confirmation, with the door closed");
        check(field(state("music"),"indoor")==workshopTheme,"parry lesson keeps the workshop theme");
        var flower=battle.enemyFeet().getFirst().add(0,-12);
        double beforeClick=trainingWeapons.remainingEnergy();
        hold(flower.getX(),flower.getY());tick(33);
        check(!((boolean)state("triggerHeld")) && trainingWeapons.remainingEnergy()==beforeClick
                        && battle.enemyFeet().size()==1 && doorClosed(),
                "left click cannot fire or clear the parry fight");
        release(flower.getX(),flower.getY());
        snapshot("training-parry-fight");
        blockFlowerVolley(battle, flower);
        check(yard.step==WorkshopTraining.Step.RANGED && battle.enemyFeet().size()==1 && doorClosed(),
                "blocking a live volley leaves the flower and door in place");
        reflectFlowerSeed(battle);
        check(yard.step==WorkshopTraining.Step.PASSAGE && battle.enemyFeet().isEmpty() && !doorClosed(),
                "one reflected seed returning to the flower opens the supply route");
        check(hint.getText().equals("弹反实战通过") && !feedback.isVisible()
                        && marker.getText().equals("前往补给站 →") && marker.isVisible(),
                "the banner confirms success and the door marker gives the direction");
        snapshot("training-shield-passage");
        nextRoom(WorkshopTraining.Area.SUPPLIES);
        marker=(Label)state("trainingMarker");
        check(marker.isVisible() && marker.getText().equals("按 E 开宝箱"),"the chest shows the interaction key");
        snapshot("training-chest-guide");

        yard=yard();
        // Walking accelerates from rest at the new spawn. Approach the chest before pressing E.
        for (int i=0; i<30 && feet().distance(WorkshopTraining.CHEST)>40; i++) move(KeyCode.D,1);
        press(KeyCode.E);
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
        check(marker.isVisible() && marker.getText().equals("按 E 进入 1-1"),"the exit portal shows the destination and key");
        check(yard.allowsBattleSlot() && trainingWeapons.slot.full(),"turnaround appears after the attachment lesson");
        press(KeyCode.R);tick(150);
        check(yard.battleSlotTested() && !trainingWeapons.slot.spinning(),"practice battle slot completes");
        move(KeyCode.S,11);move(KeyCode.D,40);move(KeyCode.W,9);press(KeyCode.E);finishTransfer();
        check(state("gameMap")!=null,"training exit leads straight into 1-1");
        check(field(state("music"),"indoor")==null && field(state("music"),"meadow")!=null,
                "finishing training switches to meadow theme");
        check(state("weapons")==kit && state("economy")==economy && state("vitals")==vitals,"training preserved run state");
        check(!kit.unlocked(WeaponState.Profile.SHOTGUN),"practice shotgun stays in training");
        for (var recipe : java.util.List.of(ModLink.FLAME, ModLink.KALEIDOSCOPE)) {
            for (var part : recipe.parts) check(!kit.owns(part),"practice equipment stays in training: "+part);
        }
        System.out.println("PASS five rooms, real slot installation, melee cover and dash, stable parry prompts, one flower defeated by its own reflected seed, supplies, 1-1");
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

    private static void readBriefing(GrassBattle battle, boolean parry) throws Exception {
        Point2D start=feet();
        press(KeyCode.E);move(KeyCode.D,12);tick(300);press(KeyCode.E);
        check(state("mode")==RunMode.INTERACTION && battle.enemyFeet().isEmpty() && feet().equals(start),
                "briefing waits for confirmation while player and enemies are paused");
        if (parry) {
            var overlay=(javafx.scene.layout.StackPane)state("menuOverlay");
            var panel=(javafx.scene.layout.VBox)overlay.getChildren().getFirst();
            var instruction=(Label)panel.getChildren().get(1);
            check(((Label)panel.getChildren().getFirst()).getText().equals("弹反实战")
                            && instruction.getText().contains("完美弹反"),
                    "the parry briefing shows the goal and a single timing cue");
            snapshot("training-parry-briefing");
        }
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

    private static void blockFlowerVolley(GrassBattle battle, Point2D flower) throws Exception {
        var missiles=(java.util.List<?>)field(battle,"missiles");
        for (int i=0;i<150 && missiles.isEmpty();i++) tick(1);
        check(!missiles.isEmpty(),"the flower fires a live volley");
        mouse(MouseEvent.MOUSE_MOVED,flower.getX(),flower.getY());
        getInput().mockButtonPress(MouseButton.SECONDARY);
        var feedback=(Label)state("trainingFeedback");
        for (int i=0;i<50 && !feedback.getText().startsWith("挡住了");i++) tick(1);
        getInput().mockButtonRelease(MouseButton.SECONDARY);
        check(feedback.getText().startsWith("挡住了"),"holding from launch absorbs a seed");
    }

    private static void reflectFlowerSeed(GrassBattle battle) throws Exception {
        for(int i=0;i<540;i++) {
            for (Object missile : (java.util.List<?>)field(battle,"missiles")) {
                var bolt=(SeedBolt)field(missile,"bolt");
                var incoming=bolt.position.subtract(feet().add(0,-10));
                if (bolt.reflected || incoming.magnitude()>ReflectShield.RADIUS+12) continue;
                var flower=battle.enemyFeet().getFirst().add(0,-12);
                mouse(MouseEvent.MOUSE_MOVED,flower.getX(),flower.getY());
                getInput().mockButtonPress(MouseButton.SECONDARY);
                tick(5);getInput().mockButtonRelease(MouseButton.SECONDARY);
                if (bolt.reflected) {
                    for (int frame=0;frame<45 && battle.locked();frame++) tick(1);
                    return;
                }
                break;
            }
            tick(1);
        }
        throw new AssertionError("a live flower seed was not reflected");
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
