package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import javafx.geometry.Point2D;
import javafx.scene.input.KeyCode;

import java.util.ArrayList;
import java.util.List;

import static com.almasb.fxgl.dsl.FXGL.getInput;

/** Exercises fire-crate timing and the normal clear-to-exit route in the game window. */
final class CharcoalYardPlaythrough extends GrassPlaythrough {
    private static final MeadowStudyLayout YARD = MeadowStudyLayout.CHARCOAL_YARD;

    static void verify() throws Exception {
        CompactRoomPlaythrough.enter(YARD,KeyCode.F4,KeyCode.W);
        var walls = (List<?>)field(app,"solidBounds");
        var west = center().add(-68,12);
        var east = center().add(64,32);
        var added = center().add(-116,72);
        SolidBounds westCrate = crateAt(walls,west), eastCrate = crateAt(walls,east);
        SolidBounds addedCrate = crateAt(walls,added);
        breakCrate(walls,addedCrate,added);
        check(walls.contains(westCrate) && walls.contains(eastCrate), "the third crate can be triggered on its own");

        var early = replay(KeyCode.R,0);
        var late = replay(KeyCode.R,31);
        System.out.printf("CHARCOAL CRATE: early %s, late %s%n", early, late);
        check(early.scoutsHit()==0 && late.scoutsHit()>=2 && late.shieldLost()==0,
                "waiting for the scouts makes the same fire crate more useful");

        CompactRoomPlaythrough.enter(YARD,KeyCode.R,KeyCode.W);
        Point2D center = center();
        move(KeyCode.W,34);
        check((double)field(app,"playerY")<center.getY()-12, "the intact crates leave the middle open");
        System.out.println("CHARCOAL THIRD CRATE PASS: independent shot, central lane open with all three intact");

        CompactRoomPlaythrough.enter(YARD,KeyCode.R,KeyCode.W);
        var battle = battle();
        CampaignLiveCombat.fight(app,battle,false);
        check(!battle.locked() && (int)field(app,"clearedRooms")==1,"standard combat clears the charcoal yard");
        Object chest = null;
        for (Object fixture : (List<?>)field(app,"interactables")) {
            if ("清房宝箱".equals(field(fixture,"title"))) chest = fixture;
        }
        check(chest!=null,"charcoal yard reward spawn");
        CampaignPlaythrough.go(((Double)field(chest,"x")).intValue(),((Double)field(chest,"y")).intValue(),40);
        press(KeyCode.E);
        check((int)field(app,"chestsTaken")==1,"charcoal yard reward opens");
        button("返回");
        Point2D exitBridge = center().add(0,-YARD.height*8-40);
        CampaignPlaythrough.go((int)exitBridge.getX(),(int)exitBridge.getY(),8);
        for (int i=0; i<150 && room()==YARD.roomId; i++) move(KeyCode.W,1);
        check(room()==map().exitId() && !battle.locked(),"charcoal yard connects to the floor exit");
        System.out.println("CHARCOAL PASS: cleared, opened reward and reached the exit");
    }

    private record Result(int scoutsHit, int shieldLost) {}

    private static Result replay(KeyCode reset, int delay) throws Exception {
        CompactRoomPlaythrough.enter(YARD,reset,KeyCode.W);
        if (delay==0) CompactRoomPlaythrough.capture(YARD);
        var combat = battle();
        List<GrassEnemy> scouts = new ArrayList<>();
        for (Object actor : (List<?>)field(field(combat,"active"),"actors")) {
            GrassEnemy mob = (GrassEnemy)field(actor,"mob");
            if (!mob.kind.ranged()) scouts.add(mob);
        }
        Point2D box = center().add(64,32);
        var bounds = (List<?>)field(app,"solidBounds");
        SolidBounds crate = crateAt(bounds,box);
        var vitals = (PlayerVitals)field(app,"vitals");
        int startShield = vitals.shield();
        tick(delay);
        breakCrate(bounds,crate,box);
        tick(5);
        if (delay>0) snapshot("charcoal-blast");
        return new Result((int)scouts.stream().filter(m -> m.hp<m.kind.hp(m.elite)).count(),
                startShield-vitals.shield());
    }

    private static SolidBounds crateAt(List<?> walls, Point2D at) {
        return walls.stream().map(SolidBounds.class::cast)
                .filter(b -> b.contains(at.getX(),at.getY())).findFirst().orElseThrow();
    }

    static void breakCrate(List<?> bounds, SolidBounds crate, Point2D box) {
        hold(box.getX(),box.getY());
        for (int i=0; i<28 && bounds.contains(crate); i++) {
            getInput().update(1.0/60);
            tick(1);
        }
        release(box.getX(),box.getY());
        check(!bounds.contains(crate),"the aimed shot broke the crate at "+box);
    }

    private static GameMap map() throws Exception { return (GameMap)field(app,"gameMap"); }
    private static GrassBattle battle() throws Exception { return (GrassBattle)field(app,"battle"); }
    private static int room() throws Exception { return (int)field(app,"currentRoomId"); }
    private static Point2D center() throws Exception {
        var node = map().room(room());
        return new Point2D(node.centerX()*16,node.centerY()*16);
    }
}
