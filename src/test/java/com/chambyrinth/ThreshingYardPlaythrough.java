package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import javafx.geometry.Point2D;
import javafx.scene.input.KeyCode;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;

import static com.almasb.fxgl.dsl.FXGL.getGameScene;
import static com.almasb.fxgl.dsl.FXGL.getInput;

/** Checks the optional paper note and two ways to cross the open study room. */
final class ThreshingYardPlaythrough extends GrassPlaythrough {
    private static final MeadowStudyLayout YARD = MeadowStudyLayout.THRESHING_YARD;
    private static final double STEP = 1.0 / 60;

    static void verify() throws Exception {
        enter(KeyCode.F9);
        CompactRoomPlaythrough.capture(YARD);
        var view = getGameScene().getViewport();
        view.onUpdate(0);
        double x = view.getX();
        move(KeyCode.A,10);
        view.onUpdate(0);
        check(view.getZoom()==2 && view.getX()<x-35, "open room camera follows the player");
        move(KeyCode.S,22);
        move(KeyCode.A,58);
        check(feet().getX()<-70 && feet().getY()>70, "open south-side route: "+feet());
        System.out.println("YARD PASS: south route open and follow camera stable");

        int bare = crossing(false);
        int screened = crossing(true);
        System.out.printf("YARD CUT: seed bolts with intact sack %d, broken sack %d%n",bare,screened);
        check(bare>=screened, "breaking the sack must not increase incoming seed bolts");

        enter(KeyCode.R);
        var battle = (GrassBattle)field(app,"battle");
        CampaignLiveCombat.fight(app,battle,false);
        check(!battle.locked() && (int)field(app,"clearedRooms")==1, "open room clears through regular combat");

        Point2D center = center();
        CampaignPlaythrough.go((int)center.getX()-96,(int)center.getY()-57,9);
        double energy = ((WeaponState)field(app,"weapons")).energy();
        int chests = (int)field(app,"chestsTaken");
        press(KeyCode.E);
        check("箱缝里的纸条".equals(((javafx.scene.control.Label)field(app,"interactionTitle")).getText()),
                "the packing table reveals its optional note");
        snapshot("harvest-note");
        check((int)field(app,"chestsTaken")==chests && ((WeaponState)field(app,"weapons")).energy()==energy,
                "the optional note does not award the battle reward");
        button("关闭");

        Object chest = null;
        for (Object fixture : (List<?>)field(app,"interactables")) {
            if ("清房宝箱".equals(field(fixture,"title"))) chest = fixture;
        }
        check(chest!=null, "yard reward chest");
        CampaignPlaythrough.go(((Double)field(chest,"x")).intValue(),((Double)field(chest,"y")).intValue(),39);
        press(KeyCode.E);
        check((int)field(app,"chestsTaken")==chests+1, "yard battle reward opens on its own");
        button("返回");

        CampaignPlaythrough.go((int)center.getX()-223,(int)center.getY(),8);
        for (int i=0;i<90 && currentRoom()==YARD.roomId;i++) move(KeyCode.A,1);
        check(currentRoom()==MeadowStudyLayout.DEPOT.roomId && battle.locked(), "west bridge leads to the depot");
        System.out.println("YARD PASS: clear, optional note, separate reward chest and next encounter");

        enter(KeyCode.F9);
        battle = (GrassBattle)field(app,"battle");
        CampaignLiveCombat.fight(app,battle,false);
        CampaignPlaythrough.go((int)center.getX(),(int)center.getY()+YARD.height*8+40,8);
        for (int i=0;i<150 && currentRoom()==YARD.roomId;i++) move(KeyCode.S,1);
        check(currentRoom()==MeadowStudyLayout.CHANNEL_MEADOW.roomId && battle.locked(),
                "south bridge leads to the channel meadow");
        System.out.println("YARD PASS: cleared yard connects directly to the channel meadow");
    }

    private static int crossing(boolean fire) throws Exception {
        enter(KeyCode.R);
        var battle = (GrassBattle)field(app,"battle");
        var missiles = Collections.newSetFromMap(new IdentityHashMap<>());
        Point2D sack = center().add(66,48);
        // Shoot through the same patch twice more after the bag has broken.
        var shots=(ShotField)field(app,"shots");
        for (int i=0;i<20;i++) {
            if (fire && i%7==0) {
                var from=sack.add(32,2);
                shots.fire(ShotSpec.plain(WeaponState.Profile.PISTOL),false,from,from,Math.PI,null);
            }
            getInput().update(STEP);
            app.onUpdate(STEP);
            missiles.addAll((List<?>)field(battle,"missiles"));
        }
        var grid = (ArenaGrid)field(field(battle,"active"),"grid");
        check((!grid.flourClouds.isEmpty())==fire,"powder state before moving");
        check(grid.flourBlocksAim(sack.add(0,-55),sack.add(0,55))==fire,
                "the powder screen blocks aim through the broken sack");
        move(KeyCode.S,20);
        move(KeyCode.A,23);
        getInput().mockKeyPress(KeyCode.A);
        try {
            for (int i=0;i<55;i++) {
                getInput().update(STEP);
                app.onUpdate(STEP);
                missiles.addAll((List<?>)field(battle,"missiles"));
                if (fire && i==15) snapshot("harvest-dust");
            }
        } finally {
            getInput().mockKeyRelease(KeyCode.A);
        }
        check(feet().getX()<0,"cut across the room");
        if (fire) {
            tick(126);
            grid=(ArenaGrid)field(field(battle,"active"),"grid");
            check(grid.flourBlocksAim(sack.add(0,-55),sack.add(0,55)),"dust survives repeated fire and lasts beyond four seconds");
            tick(72);
            check(grid.flourClouds.isEmpty(),"dust clears after five seconds");
        }
        return missiles.size();
    }

    private static void enter(KeyCode shortcut) throws Exception {
        press(shortcut);
        var map = (GameMap)field(app,"gameMap");
        check(currentRoom()==map.entranceId(), "yard starts from the normal entrance");
        for (int i=0;i<200 && currentRoom()==map.entranceId();i++) move(KeyCode.A,1);
        check(currentRoom()==YARD.roomId && ((GrassBattle)field(app,"battle")).locked(),"yard first entry");
    }

    private static int currentRoom() throws Exception { return (int)field(app,"currentRoomId"); }

    private static Point2D center() throws Exception {
        var yard = ((GameMap)field(app,"gameMap")).room(YARD.roomId);
        return new Point2D(yard.centerX()*16,yard.centerY()*16);
    }

    private static Point2D feet() throws Exception {
        return new Point2D((double)field(app,"playerX"),(double)field(app,"playerY")).subtract(center());
    }
}
