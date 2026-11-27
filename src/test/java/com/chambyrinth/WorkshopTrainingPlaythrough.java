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
        Object kit=state("weapons"), economy=state("economy");
        Object workshopTheme=field(state("music"),"indoor");
        check(workshopTheme!=null,"workshop theme loaded");
        var vitals=(PlayerVitals)state("vitals");
        move(KeyCode.D,90);press(KeyCode.E);button(ChambyrinthApp.BEGIN_TRAINING);finishTransfer();
        esc();button("返回工坊");finishTransfer();
        check(state("weapons")==kit && state("economy")==economy,"early return restores workshop");
        press(KeyCode.E);button(ChambyrinthApp.BEGIN_TRAINING);finishTransfer();

        WorkshopTraining yard=(WorkshopTraining)state("training");
        snapshot("training-route");
        move(KeyCode.D,24);
        hold(-58,-4);tick(40);release(-58,-4);
        check(yard.step==WorkshopTraining.Step.DASH,"breaking the crate opens the dash route");
        move(KeyCode.D,7);move(KeyCode.W,13);
        var battle=(GrassBattle)state("battle");
        check(Double.isInfinite(battle.trainingSeedTimeToShield(feet())),"dash practice has no incoming seeds");
        // Walking over a waypoint leaves the dash challenge in place.
        move(KeyCode.W,18);
        check((int)field(yard,"dashTarget")==0,"walking doesn't check off a dash waypoint");
        move(KeyCode.S,18);
        dash(KeyCode.W);
        check((int)field(yard,"dashTarget")==1,"north waypoint");
        snapshot("training-dash");
        Point2D first=feet();
        getInput().mockKeyPress(KeyCode.D);press(KeyCode.SPACE);getInput().mockKeyRelease(KeyCode.D);
        check(!((DashState)state("dash")).active() && feet().equals(first),"cooldown rejects immediate dash");
        tick(55);dash(KeyCode.D);
        check((int)field(yard,"dashTarget")==2,"east waypoint");
        tick(55);dash(KeyCode.S);
        check(yard.step==WorkshopTraining.Step.BLOCK,"third waypoint unlocks shield practice");

        move(KeyCode.A,20);
        for(int i=0;i<24 && feet().getY()>8;i++) move(KeyCode.W,1);
        Point2D mark=feet();
        for(int i=0;i<95 && (double)field(yard,"correctionTime")==0;i++) tick(1);
        check(yard.step==WorkshopTraining.Step.BLOCK && (double)field(yard,"correctionTime")>0,
                "a missed block gives a retry hint");
        check(feet().equals(mark),"failed block preserves position");
        Label marker=(Label)state("trainingMarker");
        for(int i=0;i<155 && !marker.getText().equals("按住右键");i++) tick(1);
        check(marker.isVisible() && marker.getText().equals("按住右键"),"block cue");
        mouse(MouseEvent.MOUSE_MOVED,122,-6);
        getInput().mockButtonPress(MouseButton.SECONDARY);
        tick(6);snapshot("training-block");
        tick(30);getInput().mockButtonRelease(MouseButton.SECONDARY);
        check(yard.step==WorkshopTraining.Step.PARRY,"a normal block unlocks optional parry practice");

        getInput().mockButtonPress(MouseButton.SECONDARY);tick(65);
        check(((ReflectShield)state("reflect")).overheated(),"shield expires after one second");
        getInput().mockButtonRelease(MouseButton.SECONDARY);
        check(!((ReflectShield)state("reflect")).overheated(),"release resets the shield");
        // The normal input is issued inside the real perfect timing window.
        for(int i=0;i<170 && battle.trainingSeedTimeToShield(feet())>.05;i++) tick(1);
        check(battle.trainingSeedTimeToShield(feet())<=.05,"seed close to shield");
        getInput().mockButtonPress(MouseButton.SECONDARY);
        tick(4);getInput().mockButtonRelease(MouseButton.SECONDARY);
        check((boolean)field(yard,"perfect"),"perfect parry used campaign timing");
        snapshot("training-parry");

        esc();button("跳过本站");
        check(state("mode")==RunMode.INTERACTION && battle.enemyFeet().isEmpty(),
                "skipping parry also opens the briefing before spawning enemies");
        esc();
        check(yard.step==WorkshopTraining.Step.PARRY && battle.enemyFeet().isEmpty(),
                "dismissing the briefing returns to practice");
        press(KeyCode.E);
        Point2D readingPosition=feet();
        move(KeyCode.D,12);tick(300);press(KeyCode.E);
        check(state("mode")==RunMode.INTERACTION && yard.step==WorkshopTraining.Step.PARRY
                        && battle.enemyFeet().isEmpty() && feet().equals(readingPosition),
                "briefing waits for explicit confirmation with the yard paused");
        snapshot("training-briefing");
        button("知道了");
        check(field(state("music"),"indoor")==workshopTheme,"combat lesson changed workshop theme");
        check(yard.step==WorkshopTraining.Step.FIGHT && battle.enemyFeet().size()==2,"one melee and one ranged enemy");
        snapshot("training-fight");
        move(KeyCode.S,11);
        dash(KeyCode.D);
        for(int i=0;i<150 && yard.step==WorkshopTraining.Step.FIGHT;i++) {
            if (battle.enemyFeet().isEmpty()) {tick(1);continue;}
            var at=battle.enemyFeet().getFirst().add(0,-15);
            hold(at.getX(),at.getY());tick(12);release(at.getX(),at.getY());
            if (i%11==10) move(i%22==10 ? KeyCode.W : KeyCode.S,15);
        }
        check(yard.step==WorkshopTraining.Step.CHEST,"normal shots clear both foes");
        // Route around the south wall's end before walking north to the chest.
        for(int i=0;i<64 && feet().getX()<89;i++) move(KeyCode.D,1);
        for(int i=0;i<64 && feet().getY()>-24;i++) move(KeyCode.W,1);
        press(KeyCode.E);
        check(yard.step==WorkshopTraining.Step.EXIT,"opened the training chest, feet "+feet());
        move(KeyCode.W,8);move(KeyCode.D,20);press(KeyCode.E);finishTransfer();
        check(state("gameMap")!=null,"training exit leads straight into 1-1");
        check(field(state("music"),"indoor")==null && field(state("music"),"meadow")!=null,
                "finishing training switches to meadow theme");
        check(state("weapons")==kit && state("economy")==economy && state("vitals")==vitals,"training preserved run state");
        System.out.println("PASS portal options, early return, dash waypoints and cooldown, block/retry/overheat, perfect parry, confirmed briefing, mixed fight and 1-1");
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
