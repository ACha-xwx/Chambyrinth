package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.MapValidator;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.input.KeyCode;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;

import static com.almasb.fxgl.dsl.FXGL.getGameScene;

/** Headed checks for the layout choices, authored entrances and normal battle flow. */
final class CompactRoomPlaythrough extends GrassPlaythrough {
    private static final int STEP_LIMIT = 150;

    private static final List<MeadowStudyLayout> ROOMS = List.of(
            MeadowStudyLayout.DEPOT, MeadowStudyLayout.FLOUR_YARD, MeadowStudyLayout.RUINS);

    static void verify() throws Exception {
        var issues=MapValidator.validateRoomStudy(map());
        check(issues.isEmpty(), "preview floor topology: "+issues);
        enter(MeadowStudyLayout.DEPOT,KeyCode.F6,KeyCode.A);
        Point2D depot = center();
        capture(MeadowStudyLayout.DEPOT);
        move(KeyCode.A,42);
        check(feet().getX()>depot.getX()+60, "crates block the straight approach");
        enter(MeadowStudyLayout.DEPOT,KeyCode.R,KeyCode.A);
        shootAt(depot.add(48,-8),34);
        shootAt(depot.add(48,8),28);
        move(KeyCode.A,40);
        check(feet().getX()<depot.getX()+9, "straight approach opens after shooting crates");
        enter(MeadowStudyLayout.DEPOT,KeyCode.R,KeyCode.A);
        // Turn in the gap between the millstone and the tree roots.
        move(KeyCode.S,17);
        move(KeyCode.A,51);
        check(feet().getX()<depot.getX()+9, "south detour stays open with crates intact");
        System.out.println("DEPOT PASS: blocked straight, shot open, south detour");

        int quiet = flour(false);
        int dust = flour(true);
        System.out.printf("FLOUR PASS: seed bolts during the approach %d -> %d%n",quiet,dust);
        check(quiet>dust, "the sack interrupts the same red bud opening shot");

        enter(MeadowStudyLayout.RUINS,KeyCode.F8,KeyCode.S);
        Point2D ruins = center();
        var grid = (ArenaGrid)field(field(battle(),"active"),"grid");
        check(!grid.sight(ruins.add(32,-29),ruins.add(32,40))
                        && grid.sight(ruins.add(-35,-29),ruins.add(-35,40)),
                "same firing line changes when crossing the end of the wall");
        capture(MeadowStudyLayout.RUINS);
        move(KeyCode.S,40);
        check(feet().getY()<ruins.getY()-65, "the north wall stops a straight approach");
        move(KeyCode.D,9);
        move(KeyCode.S,12);
        move(KeyCode.A,18);
        move(KeyCode.S,16);
        move(KeyCode.D,18);
        move(KeyCode.S,13);
        check(feet().getY()>ruins.getY()+78, "alternating wall ends can be traversed at player width");
        System.out.println("RUINS PASS: straight line blocked, side sightline and alternating path open");

        for (int i=0; i<ROOMS.size(); i++) {
            var layout = ROOMS.get(i);
            enter(layout,List.of(KeyCode.F6,KeyCode.F7,KeyCode.F8).get(i),
                    List.of(KeyCode.A,KeyCode.W,KeyCode.S).get(i));
            if (layout==MeadowStudyLayout.DEPOT) verifyDepotBlast();
            var battle = battle();
            CampaignLiveCombat.fight(app,battle,false);
            check(!battle.locked() && (int)field(app,"clearedRooms")==1, "normal clear "+layout.id);
            Object chest = null;
            for (Object fixture : (List<?>)field(app,"interactables")) {
                if ("清房宝箱".equals(field(fixture,"title"))) chest = fixture;
            }
            check(chest!=null, "spawned reward chest "+layout.id);
            CampaignPlaythrough.go(((Double)field(chest,"x")).intValue(),((Double)field(chest,"y")).intValue(),50);
            press(KeyCode.E);
            check((int)field(app,"chestsTaken")==1, "opened reward chest "+layout.id);
            button("返回");
            check(getGameScene().getViewport().getZoom()==2, "camera after clear");

            if (layout==MeadowStudyLayout.DEPOT) {
                Point2D northBridge = center().add(0,-layout.height*8-40);
                CampaignPlaythrough.go((int)northBridge.getX(),(int)northBridge.getY(),8);
                for (int step=0;step<150 && currentRoom()==layout.roomId;step++) move(KeyCode.W,1);
                check(currentRoom()==MeadowStudyLayout.FLOUR_YARD.roomId && battle.locked(),
                        "normal exit across the depot bridge starts the flour yard");
            }
            if (layout==MeadowStudyLayout.FLOUR_YARD) {
                Point2D northBridge = center().add(0,-layout.height*8-40);
                CampaignPlaythrough.go((int)northBridge.getX(),(int)northBridge.getY(),8);
                for (int step=0; step<150 && currentRoom()==layout.roomId; step++) move(KeyCode.W,1);
                check(currentRoom()==MeadowStudyLayout.CHARCOAL_YARD.roomId && battle.locked(),
                        "north bridge from the flour yard starts the charcoal encounter");
            }
        }
    }

    private static void verifyDepotBlast() throws Exception {
        Point2D box = center().add(-64,-50);
        var actors = (List<?>)field(field(battle(),"active"),"actors");
        GrassEnemy bud = null;
        for (var actor : actors) {
            var mob = (GrassEnemy)field(actor,"mob");
            if (mob.kind == EnemyKind.RED_BUD) bud = mob;
        }
        check(bud!=null,"depot red bud starts near the loading apron");
        var walls = (List<?>)field(app,"solidBounds");
        var crate = walls.stream().map(SolidBounds.class::cast)
                .filter(wall -> wall.contains(box.getX(),box.getY())).findFirst().orElseThrow();
        move(KeyCode.W,18);
        move(KeyCode.A,22);
        check(feet().distance(box)>MeadowStudyRoom.BLAST_RADIUS,"north lane offers a shot outside the blast");
        hold(box.getX(),box.getY());
        double hpBeforeBlast = bud.hp;
        // Front-line scouts can intercept several pistol rounds before one reaches the crate.
        for (int i=0;i<240 && walls.contains(crate);i++) {
            hpBeforeBlast = bud.hp;
            tick(1);
        }
        release(box.getX(),box.getY());
        check(!walls.contains(crate),"the north-lane volley reaches and breaks the fire crate");
        check(hpBeforeBlast-bud.hp==6,"the explosion damages the nearby red bud");
        tick(4);
        snapshot("depot-loading-apron-blast");
        System.out.println("DEPOT BLAST PASS: north-lane shot, red bud takes 6 blast damage");
    }

    private static int flour(boolean fire) throws Exception {
        enter(MeadowStudyLayout.FLOUR_YARD, fire ? KeyCode.R : KeyCode.F7, KeyCode.W);
        var battle = battle();
        if (!fire) capture(MeadowStudyLayout.FLOUR_YARD);
        var shots = Collections.newSetFromMap(new IdentityHashMap<>());
        move(KeyCode.W,7);
        if (fire) shootAt(center().add(25,43),12);
        else tick(12);
        for (int i=0; i<80; i++) {
            shots.addAll((List<?>)field(battle,"missiles"));
            if (fire && i==20) snapshot("meadow-flour-in-action");
            tick(1);
        }
        return shots.size();
    }

    static void enter(MeadowStudyLayout layout, KeyCode shortcut, KeyCode direction) throws Exception {
        press(shortcut);
        check(currentRoom() == map().room(layout.roomId).doors().get(layout.previewEntry), "approach "+layout.id);
        for (int i=0; i<STEP_LIMIT && currentRoom()!=layout.roomId; i++) move(direction,1);
        check(currentRoom()==layout.roomId && battle().locked(), "battle entrance "+layout.id);
        var view = getGameScene().getViewport();
        Point2D before = feet();
        view.onUpdate(0);
        Point2D camera = new Point2D(view.getX(),view.getY());
        move(direction,3);
        view.onUpdate(0);
        Point2D moved = feet().subtract(before);
        Point2D followed = new Point2D(view.getX(),view.getY()).subtract(camera);
        check(view.getZoom()==2 && moved.magnitude()>8 && followed.distance(moved)<.01, "player camera "+layout.id);
        var active = field(battle(),"active");
        var grid = (ArenaGrid)field(active,"grid");
        for (Object actor : (List<?>)field(active,"actors")) {
            var mob = (GrassEnemy)field(actor,"mob");
            check(grid.walkable(mob.feet), layout.id+" spawn clearance: "+mob.feet);
        }
    }

    private static void shootAt(Point2D target,int frames) {
        hold(target.getX(),target.getY());
        for (int i=0; i<frames; i++) {
            com.almasb.fxgl.dsl.FXGL.getInput().update(1.0/60);
            app.onUpdate(1.0/60);
        }
        release(target.getX(),target.getY());
    }

    static void capture(MeadowStudyLayout layout) throws Exception {
        var hud = (Node)field(app,"uiLayer");
        var view = getGameScene().getViewport();
        Point2D center = center();
        var restore = ChambyrinthApp.class.getDeclaredMethod("bindCameraToPlayer");
        restore.setAccessible(true);
        view.unbind();
        view.setX(center.getX()-view.getWidth()/(2*view.getZoom()));
        view.setY(center.getY()-view.getHeight()/(2*view.getZoom()));
        hud.setVisible(false);
        try { snapshot(layout.id); }
        finally {
            hud.setVisible(true);
            restore.invoke(app);
        }
    }

    private static GameMap map() throws Exception { return (GameMap)field(app,"gameMap"); }
    private static GrassBattle battle() throws Exception { return (GrassBattle)field(app,"battle"); }
    private static int currentRoom() throws Exception { return (int)field(app,"currentRoomId"); }
    private static Point2D feet() throws Exception {
        return new Point2D((double)field(app,"playerX"),(double)field(app,"playerY"));
    }
    private static Point2D center() throws Exception {
        var room = map().room(currentRoom());
        return new Point2D(room.centerX()*16,room.centerY()*16);
    }
}
