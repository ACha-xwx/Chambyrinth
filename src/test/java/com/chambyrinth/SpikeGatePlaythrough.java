package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import javafx.geometry.Point2D;
import javafx.scene.input.KeyCode;

import java.util.List;
import java.util.Set;

/** Replays timed crossings and the ordinary transition to and from the spike room. */
final class SpikeGatePlaythrough extends GrassPlaythrough {
    private static final MeadowStudyLayout GATE = MeadowStudyLayout.SPIKE_GATE;
    private static final MeadowStudyLayout YARD = MeadowStudyLayout.THRESHING_YARD;

    static void verify() throws Exception {
        CompactRoomPlaythrough.enter(GATE,KeyCode.F1,KeyCode.W);
        CompactRoomPlaythrough.capture(GATE);
        var origin = center();
        walkNorthTo(origin.getY()-28);
        check(!spikeHit(),"the direct route is safe while the plates are retracted");

        CompactRoomPlaythrough.enter(GATE,KeyCode.R,KeyCode.W);
        walkNorthTo(origin.getY()+28);
        waitUntilPhase(.76);
        walkNorthTo(origin.getY()-15);
        check(spikeHit(),"crossing during the active phase triggers a player hit");

        CompactRoomPlaythrough.enter(GATE,KeyCode.R,KeyCode.W);
        move(KeyCode.D,26);
        walkNorthTo(origin.getY()+27);
        waitUntilPhase(.76);
        walkNorthTo(origin.getY()-15);
        check(!spikeHit() && feet().getX()>origin.getX()+95,"east detour works during the active phase");

        CompactRoomPlaythrough.enter(GATE,KeyCode.R,KeyCode.W);
        walkNorthTo(origin.getY()+28);
        waitUntilPhase(.38);
        walkNorthTo(origin.getY()-74);
        Set<?> struck = (Set<?>)field(TrapRoomPlaythrough.spikeGroup(0),"victims");
        long victims = struck.stream().map(GrassEnemy.class::cast)
                .filter(enemy -> enemy.hp==enemy.kind.hp(enemy.elite)-4).count();
        System.out.printf("SPIKE PATHS: early crossing safe, late crossing hit, east detour safe, lure hit %d enemies%n",victims);
        check(!spikeHit() && victims>=2,"crossing just before eruption lets it strike multiple pursuers");
        snapshot("spike-gate-live");

        press(KeyCode.F9);
        for (int i=0;i<180 && room()!=YARD.roomId;i++) move(KeyCode.A,1);
        check(room()==YARD.roomId && battle().locked(),"ordinary yard entrance");
        var battle = battle();
        CampaignLiveCombat.fight(app,battle,false);
        Point2D bridge = center().add(0,-YARD.height*8-40);
        CampaignPlaythrough.go((int)bridge.getX(),(int)bridge.getY(),8);
        walkBetween(YARD.roomId,GATE.roomId,KeyCode.W);
        check(battle.locked(),"old sentry gate encounter starts from the yard");
        var spikes = spikes();
        CampaignLiveCombat.fight(app,battle,false);
        check(!battle.locked() && (int)field(app,"clearedRooms")==2,"ordinary combat clears both rooms");
        double clearedPhase = phase(spikes);
        tick(1);
        check(phase(spikes)!=clearedPhase,"clearing combat does not stop the plates");

        var gate = center();
        Object reward = null;
        for (Object fixture : (List<?>)field(app,"interactables")) {
            if (!"清房宝箱".equals(field(fixture,"title"))) continue;
            double x = (double)field(fixture,"x"), y = (double)field(fixture,"y");
            if (gate.distance(x,y)<180) reward = fixture;
        }
        check(reward!=null,"sentry gate reward exists");
        CampaignPlaythrough.go(((Double)field(reward,"x")).intValue(),((Double)field(reward,"y")).intValue(),40);
        press(KeyCode.E);
        check((int)field(app,"chestsTaken")==1,"sentry gate reward opens normally");
        button("返回");
        bridge = gate.add(0,GATE.height*8+40);
        CampaignPlaythrough.go((int)bridge.getX(),(int)bridge.getY(),8);
        walkBetween(GATE.roomId,YARD.roomId,KeyCode.S);
        check(!battle.locked(),"exit leads back to the cleared yard");
        double leftPhase = phase(spikes);
        tick(35);
        check(phase(spikes)==leftPhase,"plate clock pauses while the player is outside");
        walkBetween(YARD.roomId,GATE.roomId,KeyCode.W);
        check(!battle.locked(),"returning to the cleared room does not restart combat");
        walkNorthTo(gate.getY()+25);
        move(KeyCode.D,9);
        for (int i=0;i<215 && phase(spikes)>=0;i++) tick(1);
        waitUntilPhase(.76, spikes);
        var vitals = (PlayerVitals)field(app,"vitals");
        int protection = vitals.health() + vitals.shield();
        walkNorthTo(gate.getY()-15);
        var rooms = (java.util.Map<?,?>)field(battle,"rooms");
        var group = ((List<?>)field(rooms.get(GATE.roomId),"spikeGroups")).getFirst();
        check((boolean)field(group,"playerHit") && vitals.health()+vitals.shield()==protection-1,
                "raised plates still deal one damage after revisiting a cleared room");
        snapshot("spike-gate-cleared-live");
        System.out.println("SPIKE PASS: clear, reward, exit, re-entry and live damage without resetting combat");
    }

    private static void walkNorthTo(double y) throws Exception {
        for (int i=0;i<110 && feet().getY()>y;i++) move(KeyCode.W,1);
        check(feet().getY()<=y,"can reach a point north of the strip");
    }

    private static void waitUntilPhase(double threshold) throws Exception {
        waitUntilPhase(threshold, spikes());
    }

    private static void waitUntilPhase(double threshold, List<FloorHazard> spikes) throws Exception {
        check(phase(spikes)<threshold,"arrived before the intended phase");
        for (int i=0;i<190 && phase(spikes)<threshold;i++) tick(1);
        check(phase(spikes)>=threshold,"spike cycle advanced");
    }

    private static void walkBetween(int from,int to,KeyCode direction) throws Exception {
        for (int i=0;i<150 && room()==from;i++) move(direction,1);
        check(room()==to,"walked through the sentry gate connection");
    }

    private static boolean spikeHit() throws Exception { return TrapRoomPlaythrough.spikeHit(0); }
    private static double phase(List<FloorHazard> spikes) throws Exception {
        return (double)field(spikes.getFirst(),"elapsed");
    }
    private static List<FloorHazard> spikes() throws Exception {
        return TrapRoomPlaythrough.spikes(0);
    }
    private static GrassBattle battle() throws Exception { return (GrassBattle)field(app,"battle"); }
    private static int room() throws Exception { return (int)field(app,"currentRoomId"); }
    private static Point2D feet() throws Exception {
        return new Point2D((double)field(app,"playerX"),(double)field(app,"playerY"));
    }
    private static Point2D center() throws Exception {
        var node = ((GameMap)field(app,"gameMap")).room(room());
        return new Point2D(node.centerX()*16,node.centerY()*16);
    }
}
