package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import javafx.geometry.Point2D;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseEvent;

import java.util.List;

import static com.chambyrinth.MeadowStudyLayout.CROSS_WALL_COURT;
import static com.chambyrinth.MeadowStudyLayout.CRATE_LANES;

final class ShapedRoomPlaythrough extends GrassPlaythrough {
    static void verify() throws Exception {
        CompactRoomPlaythrough.enter(CROSS_WALL_COURT,KeyCode.DIGIT8,KeyCode.W);
        CompactRoomPlaythrough.capture(CROSS_WALL_COURT);
        move(KeyCode.W,43);
        check(relativeFeet().getY()>=56,"the long arm blocks a straight approach");
        Point2D flower = center().add(102,-72);
        check(!grid().sight(center().add(-84,50),flower) && grid().sight(center().add(84,50),flower),
                "the east lane opens a firing angle on the flower");
        walkTo(84,-43);
        snapshot("cross-wall-round-end");

        CompactRoomPlaythrough.enter(CROSS_WALL_COURT,KeyCode.R,KeyCode.W);
        walkTo(-84,-43);
        check(relativeFeet().getX()<-80,"the west wall end is passable as well");
        System.out.println("CROSS WALL PASS: center blocks movement, both flanks work, only the east sightline reaches the flower");
        finishAndReturn(CROSS_WALL_COURT,KeyCode.S);

        CompactRoomPlaythrough.enter(CRATE_LANES,KeyCode.DIGIT9,KeyCode.S);
        CompactRoomPlaythrough.capture(CRATE_LANES);
        move(KeyCode.S,30);
        check(relativeFeet().getY()<-36,"the first crate row blocks the center path");
        walkTo(0,-118);
        walkTo(136,81);
        check(relativeFeet().getY()>75,"the edge path reaches the far side while crates are intact");

        CompactRoomPlaythrough.enter(CRATE_LANES,KeyCode.R,KeyCode.S);
        Point2D center = center();
        Point2D start = center.add(0,-94), end = center.add(0,87);
        check(!grid().sight(start,end),"intact rows block the center firing line");
        breakCenterCrate(-36);
        check(!grid().sight(start,end),"the second row still blocks fire after opening the first");
        walkTo(0,-9);
        breakCenterCrate(36);
        check(grid().sight(start,end),"both crates removed open the center firing line");
        walkTo(0,82);
        snapshot("crate-lanes-open");
        System.out.println("CRATE LANES PASS: intact rows block the center, both open by ordinary shots, perimeter stays walkable");
        walkTo(0,112);
        fireAtFlower();
        finishAndReturn(CRATE_LANES,KeyCode.W);
    }

    private static void finishAndReturn(MeadowStudyLayout layout,KeyCode outward) throws Exception {
        CampaignLiveCombat.fight(app,battle(),false);
        check(!battle().locked() && (int)field(app,"clearedRooms")==1,"normal clear "+layout.id);
        Object reward = null;
        for (var fixture : (List<?>)field(app,"interactables")) {
            if ("清房宝箱".equals(field(fixture,"title"))) reward = fixture;
        }
        check(reward!=null,"reward appears "+layout.id);
        CampaignPlaythrough.go(((Double)field(reward,"x")).intValue(),((Double)field(reward,"y")).intValue(),40);
        press(KeyCode.E);
        check((int)field(app,"chestsTaken")==1,"reward opens "+layout.id);
        button("返回");
        var bridge = center().add(0,layout.previewEntry.dy()*(layout.height*8+42));
        CampaignPlaythrough.go((int)bridge.getX(),(int)bridge.getY(),8);
        int parent = map().room(layout.roomId).doors().get(layout.previewEntry);
        for (int i=0;i<180 && room()==layout.roomId;i++) move(outward,1);
        check(room()==parent,"return bridge "+layout.id);
        System.out.println("SHAPED ROOM PASS: entered, cleared, claimed reward and returned "+layout.id);
    }

    private static void breakCenterCrate(int y) throws Exception {
        Point2D at = center().add(0,y);
        var walls = (List<?>)field(app,"solidBounds");
        var crate = walls.stream().map(SolidBounds.class::cast)
                .filter(bounds -> bounds.contains(at.getX(),at.getY())).findFirst().orElseThrow();
        CharcoalYardPlaythrough.breakCrate(walls,crate,at);
    }

    private static void fireAtFlower() throws Exception {
        GrassEnemy flower = null;
        for (var actor : (List<?>)field(field(battle(),"active"),"actors")) {
            var enemy = (GrassEnemy)field(actor,"mob");
            if (enemy.kind.ranged()) flower = enemy;
        }
        check(flower!=null,"the first wave has a flower");
        hold(flower.feet.getX(),flower.feet.getY()-9);
        for (int frame=0; frame<75 && flower.hp>0; frame++) {
            mouse(MouseEvent.MOUSE_MOVED,flower.feet.getX(),flower.feet.getY()-9);
            tick(1);
        }
        release(flower.feet.getX(),flower.feet.getY()-9);
        check(flower.hp==0,"the south entrance to the central lane offers a shot on the flower");
    }

    private static void walkTo(double x,double y) throws Exception {
        for (int frame=0; frame<100; frame++) {
            double delta = x-relativeFeet().getX();
            if (Math.abs(delta)<=2.1) break;
            move(delta>0?KeyCode.D:KeyCode.A,1);
        }
        for (int frame=0; frame<100; frame++) {
            double delta = y-relativeFeet().getY();
            if (Math.abs(delta)<=2.1) break;
            move(delta>0?KeyCode.S:KeyCode.W,1);
        }
        check(relativeFeet().distance(x,y)<3,"walk to "+x+","+y+" reached "+relativeFeet());
    }

    private static ArenaGrid grid() throws Exception { return (ArenaGrid)field(field(battle(),"active"),"grid"); }
    private static GrassBattle battle() throws Exception { return (GrassBattle)field(app,"battle"); }
    private static GameMap map() throws Exception { return (GameMap)field(app,"gameMap"); }
    private static int room() throws Exception { return (int)field(app,"currentRoomId"); }
    private static Point2D center() throws Exception {
        var node = map().room(room());
        return new Point2D(node.centerX()*16,node.centerY()*16);
    }
    private static Point2D relativeFeet() throws Exception {
        return new Point2D((double)field(app,"playerX"),(double)field(app,"playerY")).subtract(center());
    }
}
