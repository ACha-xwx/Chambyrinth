package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.RoomNode;
import javafx.geometry.Point2D;
import javafx.scene.input.KeyCode;

import java.util.List;

import static com.chambyrinth.MeadowStudyLayout.SPIKE_COURT;
import static com.chambyrinth.MeadowStudyLayout.SPIKE_PASSAGE;
import static com.chambyrinth.MeadowStudyLayout.TWIN_GATES;
import static com.chambyrinth.MeadowStudyLayout.BLAST_GAP;

/** Uses normal movement to compare the routes, then clears and leaves both rooms. */
final class TrapRoomPlaythrough extends GrassPlaythrough {
    static void verify() throws Exception {
        CompactRoomPlaythrough.enter(SPIKE_COURT,KeyCode.DIGIT3,KeyCode.W);
        CompactRoomPlaythrough.capture(SPIKE_COURT);
        walkTo(0,76);
        waitForSpikes();
        walkTo(0,26);
        check(spikeHit(),"entering the courtyard across the live southern band hurts");

        CompactRoomPlaythrough.enter(SPIKE_COURT,KeyCode.R,KeyCode.W);
        walkTo(134,101);
        walkTo(134,-11);
        waitForSpikes();
        walkTo(53,-11);
        check(!spikeHit() && spikes().getFirst().active(),"the east opening works through an eruption");
        snapshot("spike-court-route");

        CompactRoomPlaythrough.enter(SPIKE_PASSAGE,KeyCode.DIGIT4,KeyCode.S);
        CompactRoomPlaythrough.capture(SPIKE_PASSAGE);
        walkTo(0,72);
        check(!spikeHit(),"the retracted rows allow a direct crossing");

        CompactRoomPlaythrough.enter(SPIKE_PASSAGE,KeyCode.R,KeyCode.S);
        walkTo(0,-64);
        waitForSpikes();
        walkTo(0,-13);
        check(spikeHit(),"the same direct line is dangerous during the eruption");

        CompactRoomPlaythrough.enter(SPIKE_PASSAGE,KeyCode.R,KeyCode.S);
        var grid = (ArenaGrid)field(active(),"grid");
        Point2D center = center();
        var flower = center.add(99,83);
        check(!grid.sight(center.add(110,-3),flower) && grid.sight(center.add(-100,-3),flower),
                "the south wall blocks sight of the flower from the east but not from the west");
        walkTo(100,-100);
        walkTo(100,0);
        move(KeyCode.S,16);
        check(feet().getY()-center.getY()<25,"the south wall blocks the east lane");
        walkTo(100,0);
        walkTo(-100,0);
        waitForSpikes();
        walkTo(-100,78);
        check(!spikeHit(),"switching sides reaches the far section without stepping on a live plate");
        snapshot("spike-passage-route");
        System.out.println("TRAP ROUTES PASS: courtyard opening, timed crossings, staggered wall and side switch");

        verifyClear(SPIKE_COURT,KeyCode.DIGIT3,KeyCode.W,KeyCode.S);
        verifyClear(SPIKE_PASSAGE,KeyCode.DIGIT4,KeyCode.S,KeyCode.W);
        verifyTimedRooms();
    }

    private static void verifyTimedRooms() throws Exception {
        verifyTwinGates();
        verifyBlastGap();
        verifyClear(TWIN_GATES,KeyCode.DIGIT5,KeyCode.W,KeyCode.S);
        verifyClear(BLAST_GAP,KeyCode.DIGIT6,KeyCode.S,KeyCode.W);
    }

    private static void verifyTwinGates() throws Exception {
        CompactRoomPlaythrough.enter(TWIN_GATES,KeyCode.DIGIT5,KeyCode.W);
        CompactRoomPlaythrough.capture(TWIN_GATES);
        walkTo(64,30);
        waitForSpikes(0);
        walkTo(64,-22);
        check(spikes(0).getFirst().active() && !spikes(1).getFirst().active()
                && !spikeHit(1),"east passage is open during the west strike");
        snapshot("twin-gates-crossing");

        CompactRoomPlaythrough.enter(TWIN_GATES,KeyCode.R,KeyCode.W);
        walkTo(-64,26);
        waitForSpikes(0);
        walkTo(-64,-26);
        check(spikeHit(0),"taking the west passage in the same phase hits the player");
        waitForSpikes(1);
        check(!spikes(0).getFirst().active(),"the groups never erupt together");
        walkTo(-64,24);
        check(!spikeHit(0) && spikes(1).getFirst().active(),"west is open during the east strike");
        System.out.println("TWIN GATES PASS: each gate offers a crossing while the other strikes");
    }

    private static void verifyBlastGap() throws Exception {
        CompactRoomPlaythrough.enter(BLAST_GAP,KeyCode.DIGIT6,KeyCode.S);
        CompactRoomPlaythrough.capture(BLAST_GAP);
        walkTo(-64,-72);
        move(KeyCode.S,25);
        check(feet().getY()<center().getY()-8,"the intact fire crate blocks the west gap");

        CompactRoomPlaythrough.enter(BLAST_GAP,KeyCode.R,KeyCode.S);
        walkTo(-64,-72);
        var box = center().add(-66,0);
        var walls = (List<?>)field(app,"solidBounds");
        var crate = walls.stream().map(SolidBounds.class::cast)
                .filter(bound -> bound.contains(box.getX(),box.getY())).findFirst().orElseThrow();
        CharcoalYardPlaythrough.breakCrate(walls,crate,box);
        snapshot("blast-gap-open");
        waitForSpikes();
        walkTo(-64,28);
        check(!spikeHit(),"the opened west gap is passable during the east eruption");

        CompactRoomPlaythrough.enter(BLAST_GAP,KeyCode.R,KeyCode.S);
        walkTo(64,-30);
        waitForSpikes();
        walkTo(64,26);
        check(spikeHit(),"the east gap still has its timed hazard");
        System.out.println("BLAST GAP PASS: crate blocks the west gap, a normal shot opens it, east remains timed");
    }

    private static void verifyClear(MeadowStudyLayout layout,KeyCode key,KeyCode inward,KeyCode outward) throws Exception {
        CompactRoomPlaythrough.enter(layout,key,inward);
        var groups = (List<?>)field(active(),"spikeGroups");
        CampaignLiveCombat.fight(app,battle(),false);
        check(!battle().locked() && (int)field(app,"clearedRooms")==1,"clear "+layout.id);
        for (var group : groups) {
            var spike = (FloorHazard)((List<?>)field(group,"spikes")).getFirst();
            double phase = (double)field(spike,"elapsed");
            tick(1);
            check((double)field(spike,"elapsed")!=phase,"plates still advance after clear");
        }
        var fixtures = (List<?>)field(app,"interactables");
        Object chest = null;
        for (var fixture : fixtures) {
            if ("清房宝箱".equals(field(fixture,"title"))) chest = fixture;
        }
        check(chest!=null,"reward chest appears");
        CampaignPlaythrough.go(((Double)field(chest,"x")).intValue(),((Double)field(chest,"y")).intValue(),40);
        press(KeyCode.E);
        check((int)field(app,"chestsTaken")==1,"reward chest opens");
        button("返回");
        var bridge = center().add(0,layout.previewEntry.dy()*(layout.height*8+42));
        CampaignPlaythrough.go((int)bridge.getX(),(int)bridge.getY(),8);
        int parent = roomNode().doors().get(layout.previewEntry);
        for (int i=0;i<180 && room()==layout.roomId;i++) move(outward,1);
        check(room()==parent,"return bridge connects "+layout.id);
        System.out.println("TRAP ROOM PASS: entered, cleared, plates cycling, claimed reward and returned "+layout.id);
    }

    private static void walkTo(double x,double y) throws Exception {
        var target = center().add(x,y);
        walkAxis(target.getX(),true);
        walkAxis(target.getY(),false);
    }

    private static void walkAxis(double target,boolean horizontal) throws Exception {
        for (int step=0;step<120;step++) {
            Point2D p = feet();
            double delta = target-(horizontal?p.getX():p.getY());
            if (Math.abs(delta)<=2.1) return;
            move(horizontal?(delta>0?KeyCode.D:KeyCode.A):(delta>0?KeyCode.S:KeyCode.W),1);
        }
        throw new AssertionError("route stalled at "+feet().subtract(center())+" approaching "+target);
    }

    private static void waitForSpikes() throws Exception {
        waitForSpikes(0);
    }

    private static void waitForSpikes(int group) throws Exception {
        var spike = spikes(group).getFirst();
        for (int i=0;i<240 && !spike.active();i++) tick(1);
        check(spike.active(),"plates reached the live phase");
    }

    private static boolean spikeHit() throws Exception { return spikeHit(0); }
    static boolean spikeHit(int group) throws Exception { return (boolean)field(spikeGroup(group),"playerHit"); }
    private static GrassBattle battle() throws Exception { return (GrassBattle)field(app,"battle"); }
    private static Object active() throws Exception { return field(battle(),"active"); }
    static Object spikeGroup(int group) throws Exception { return ((List<?>)field(active(),"spikeGroups")).get(group); }
    @SuppressWarnings("unchecked")
    static List<FloorHazard> spikes(int group) throws Exception { return (List<FloorHazard>)field(spikeGroup(group),"spikes"); }
    private static List<FloorHazard> spikes() throws Exception { return spikes(0); }
    private static int room() throws Exception { return (int)field(app,"currentRoomId"); }
    private static RoomNode roomNode() throws Exception {
        return ((GameMap)field(app,"gameMap")).room(room());
    }
    private static Point2D center() throws Exception {
        var node = roomNode();
        return new Point2D(node.centerX()*16,node.centerY()*16);
    }
    private static Point2D feet() throws Exception {
        return new Point2D((double)field(app,"playerX"),(double)field(app,"playerY"));
    }
}
