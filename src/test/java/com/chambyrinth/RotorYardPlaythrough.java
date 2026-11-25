package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import javafx.geometry.Point2D;
import javafx.scene.input.KeyCode;

import java.util.List;
import java.util.Map;

import static com.almasb.fxgl.dsl.FXGL.getInput;
import static com.chambyrinth.MeadowStudyLayout.ROTOR_YARD;

/** Compares the same opening path with and without the floor rotors. */
final class RotorYardPlaythrough extends GrassPlaythrough {
    private record Replay(int firstHits, int nextHits) {}

    static void verify() throws Exception {
        Replay quiet = replay(KeyCode.DIGIT7,false);
        Replay armed = replay(KeyCode.R,true);
        System.out.printf("ROTOR ROUTES: idle %s, armed %s%n",quiet,armed);
        check(quiet.firstHits==0 && quiet.nextHits==0 && armed.firstHits>0 && armed.nextHits>0,
                "the same route can pull enemies past two independently armed rotors");

        CompactRoomPlaythrough.enter(ROTOR_YARD,KeyCode.R,KeyCode.W);
        move(KeyCode.W,32);
        check((double)field(app,"playerY")<center().getY(),"the opening between the first two rotors reaches the center");

        CompactRoomPlaythrough.enter(ROTOR_YARD,KeyCode.R,KeyCode.W);
        var battle = battle();
        CampaignLiveCombat.fight(app,battle,false);
        check(!battle.locked() && (int)field(app,"clearedRooms")==1,"rotor yard clears through normal combat");
        Object chest = null;
        for (Object fixture : (List<?>)field(app,"interactables")) {
            if ("清房宝箱".equals(field(fixture,"title"))) chest = fixture;
        }
        check(chest!=null,"rotor yard reward appears");
        CampaignPlaythrough.go(((Double)field(chest,"x")).intValue(),((Double)field(chest,"y")).intValue(),40);
        press(KeyCode.E);
        check((int)field(app,"chestsTaken")==1,"rotor yard reward opens");
        button("返回");
        var bridge = center().add(0,ROTOR_YARD.height*8+42);
        CampaignPlaythrough.go((int)bridge.getX(),(int)bridge.getY(),8);
        for (int i=0;i<180 && room()==ROTOR_YARD.roomId;i++) move(KeyCode.S,1);
        check(room()==MeadowStudyLayout.TWIN_GATES.roomId,"south bridge reaches twin gates");
        System.out.println("ROTOR ROOM PASS: entered, cleared, claimed reward and returned");
    }

    private static Replay replay(KeyCode key,boolean arm) throws Exception {
        CompactRoomPlaythrough.enter(ROTOR_YARD,key,KeyCode.W);
        if (!arm) CompactRoomPlaythrough.capture(ROTOR_YARD);
        var rotors = rotors();
        check(rotors.size()==5,"five independent mechanisms");
        var first = rotors.get(1);
        var next = rotors.get(2);
        shot(first,arm);
        check((speed(first)>0)==arm && speed(next)==0 && speed(rotors.getFirst())==0,
                "a shot only winds up the rotor it strikes");
        move(KeyCode.D,28);
        move(KeyCode.W,11);
        int firstHits = hits(first).size();
        if (arm) {
            check(hits(first).keySet().stream().anyMatch(m -> m.hp<=m.kind.hp(m.elite)-3),
                    "first rotor removed actual enemy health");
            check(hits(first).keySet().stream().anyMatch(m -> m.action==GrassEnemy.Action.RECOVER),
                    "struck pursuer is recovering from knockback");
            snapshot("rotor-yard-first-hit");
        }
        shot(next,arm);
        check((speed(next)>0)==arm,"aiming down the east lane can start the next rotor");
        move(KeyCode.W,31);
        int nextHits = 0;
        // Track impacts throughout the pursuers' approach; each victim leaves the cooldown map again.
        for (int i=0; i<30; i++) {
            tick(1);
            nextHits = Math.max(nextHits,hits(next).size());
        }
        if (arm) snapshot("rotor-yard-second-hit");
        check((double)field(app,"playerY")<center().getY()-40,"the east lane reaches the far half");
        return new Replay(firstHits,nextHits);
    }

    private static void shot(Object rotor,boolean arm) throws Exception {
        var at = (Point2D)field(rotor,"at");
        if (arm) hold(at.getX(),at.getY());
        for (int i=0;i<14;i++) {
            getInput().update(1.0/60);
            tick(1);
        }
        if (arm) release(at.getX(),at.getY());
    }

    private static double speed(Object rotor) throws Exception { return (double)field(rotor,"speed"); }
    @SuppressWarnings("unchecked")
    private static Map<GrassEnemy,Double> hits(Object rotor) throws Exception {
        return (Map<GrassEnemy,Double>)field(rotor,"damageReadyAt");
    }
    private static List<?> rotors() throws Exception {
        for (var study : (List<?>)field(app,"studyRooms")) {
            if ((int)field(study,"roomId")==ROTOR_YARD.roomId) return (List<?>)field(study,"rotors");
        }
        throw new AssertionError("rotor yard props missing");
    }
    private static GrassBattle battle() throws Exception { return (GrassBattle)field(app,"battle"); }
    private static int room() throws Exception { return (int)field(app,"currentRoomId"); }
    private static Point2D center() throws Exception {
        var node = ((GameMap)field(app,"gameMap")).room(room());
        return new Point2D(node.centerX()*16,node.centerY()*16);
    }
}
