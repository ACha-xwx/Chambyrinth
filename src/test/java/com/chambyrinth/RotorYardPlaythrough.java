package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import javafx.geometry.Point2D;
import javafx.scene.input.KeyCode;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static com.almasb.fxgl.dsl.FXGL.getInput;
import static com.chambyrinth.MeadowStudyLayout.ROTOR_YARD;

/** Checks blade impacts separately from the ordinary combat and reward route. */
final class RotorYardPlaythrough extends GrassPlaythrough {
    static void verifyImpacts() throws Exception {
        CompactRoomPlaythrough.enter(ROTOR_YARD,KeyCode.DIGIT7,KeyCode.W);
        var rotors = rotors();
        check(rotors.size()==5,"five independent mechanisms");
        var first = rotors.get(1);
        var next = rotors.get(2);
        var at = (Point2D)field(first,"at");
        var scouts = delayEnemies().stream().filter(m -> m.kind==EnemyKind.SCOUT && !m.elite).toList();
        check(scouts.size()>=2,"two ordinary scouts for the blade checks");
        var vitals = (PlayerVitals)field(app,"vitals");
        int shield = vitals.shield();

        // Stop inside the idle blade's reach, with room to be pushed back toward the entrance.
        for (int i=0;i<40 && feet().getX()<at.getX()-12;i++) move(KeyCode.D,1);
        for (int i=0;i<40 && feet().getY()>at.getY()+18;i++) move(KeyCode.W,1);
        tick(10);
        double before = feet().distance(at);
        check(before<MeadowStudyRoom.BLADE_RADIUS && speed(first)==0 && vitals.shield()==shield,
                "the stationary blade is safe to approach");
        strike(first,scouts.getFirst());
        check(vitals.shield()==shield-1,"the blade removes one shield point");
        check(feet().distance(at)>before+20,"the blade pushes the player away");
        check(speed(next)==0 && speed(rotors.getFirst())==0,"only the struck rotor spins");
        snapshot("rotor-impact");
        strike(next,scouts.get(1));
        check(speed(first)>0 && speed(rotors.getFirst())==0,"two rotors spin independently");
        snapshot("rotor-yard-second-hit");
        verifySpikes();
        System.out.println("MILL HAZARDS PASS: blade damage and knockback, timed spike damage");
    }

    private static void strike(Object rotor,GrassEnemy mob) throws Exception {
        var at = (Point2D)field(rotor,"at");
        mob.feet = at.add(20,0);
        mob.arrival = 0;
        double hp = mob.hp;
        // Fire across the axle, not at the enemy. Let the push play out with normal AI active.
        var from = at.add(-26,0);
        var shots = (ShotField)field(app,"shots");
        shots.fire(ShotSpec.plain(WeaponState.Profile.PISTOL),false,from,from,0,null);
        double farthest = 0;
        for (int i=0;i<12;i++) {
            tick(1);
            farthest = Math.max(farthest,mob.feet.getX()-at.getX());
        }
        check(speed(rotor)>0 && hits(rotor).containsKey(mob),"the shot activates a blade strike");
        check(hp-mob.hp==3,"the blade deals three damage to the enemy");
        check(farthest>35,"the blade pushes the enemy away: "+farthest);
    }

    private static void verifySpikes() throws Exception {
        CompactRoomPlaythrough.enter(MeadowStudyLayout.SPIKE_PASSAGE,KeyCode.DIGIT4,KeyCode.S);
        delayEnemies();
        var vitals = (PlayerVitals)field(app,"vitals");
        int shield = vitals.shield();
        var entry = feet();
        var spike = TrapRoomPlaythrough.spikes(0).stream()
                .min(Comparator.comparingDouble(s -> s.at.distance(entry))).orElseThrow();
        for (int i=0;i<60 && feet().getY()<spike.at.getY()-6;i++) move(KeyCode.S,1);
        check(!spike.active() && vitals.shield()==shield,"retracted spikes are safe");
        for (int i=0;i<180 && !spike.active();i++) tick(1);
        check(spike.hits(feet()) && TrapRoomPlaythrough.spikeHit(0),"spikes erupt under the player");
        tick(10);
        check(vitals.shield()==shield-1,"one eruption removes one shield point");
        snapshot("mill-spikes");
    }

    private static List<GrassEnemy> delayEnemies() throws Exception {
        var actors = (List<?>)field(field(battle(),"active"),"actors");
        var enemies = new ArrayList<GrassEnemy>();
        for (var actor : actors) {
            var mob = (GrassEnemy)field(actor,"mob");
            mob.arrival = 4;
            enemies.add(mob);
        }
        return enemies;
    }

    static void verify() throws Exception {
        CompactRoomPlaythrough.enter(ROTOR_YARD,KeyCode.DIGIT7,KeyCode.W);
        CompactRoomPlaythrough.capture(ROTOR_YARD);
        var east = rotors().get(1);
        var target = (Point2D)field(east,"at");
        hold(target.getX(),target.getY());
        for (int i=0;i<30 && speed(east)==0;i++) {
            getInput().update(1.0/60);
            tick(1);
        }
        release(target.getX(),target.getY());
        check(speed(east)>0,"the player can shoot the southeast rotor from the entrance");
        var middle = center();
        for (int i=0;i<60 && feet().getY()>=middle.getY();i++) move(KeyCode.W,1);
        check(feet().getY()<middle.getY(),"the opening between the first two rotors reaches the center");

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

    private static Point2D feet() throws Exception {
        return new Point2D((double)field(app,"playerX"),(double)field(app,"playerY"));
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
