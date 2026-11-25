package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import javafx.geometry.Point2D;
import javafx.scene.input.KeyCode;

import java.util.ArrayList;
import java.util.List;

import static com.almasb.fxgl.dsl.FXGL.getInput;

/** Exercises the two garden paths and walks the normal side-room loop. */
final class MushroomGardenPlaythrough extends GrassPlaythrough {
    private static final MeadowStudyLayout GARDEN = MeadowStudyLayout.MUSHROOM_GARDEN;
    private static final MeadowStudyLayout DEPOT = MeadowStudyLayout.DEPOT;

    static void verify() throws Exception {
        Result quiet = replay(KeyCode.F2,false,false);
        Result safe = replay(KeyCode.R,true,false);
        Result risky = replay(KeyCode.R,true,true);
        System.out.printf("GARDEN PATHS: idle %s, safe %s, crossed %s%n",quiet,safe,risky);
        check(quiet.scoutsHit()==0 && safe.scoutsHit()>0 && !safe.poisoned() && risky.poisoned(),
                "the chain can hit pursuers while the player stays clear, and entering the patch poisons them");
        check(safe.order().equals(List.of(0,1,2)) && reverse().equals(List.of(2,1,0)),
                "the first mushroom shot determines the direction of the relay");

        CompactRoomPlaythrough.enter(DEPOT,KeyCode.F6,KeyCode.A);
        var battle = battle();
        CampaignLiveCombat.fight(app,battle,false);
        Point2D depotBridge = center().add(0,DEPOT.height*8+40);
        CampaignPlaythrough.go((int)depotBridge.getX(),(int)depotBridge.getY(),8);
        walkInto(DEPOT.roomId,GARDEN.roomId,KeyCode.S);
        check(battle.locked(),"the garden starts combat from the depot");
        CampaignLiveCombat.fight(app,battle,false);
        check(!battle.locked() && (int)field(app,"clearedRooms")==2,"standard combat clears both rooms");

        Point2D garden = center();
        Object reward = null;
        for (Object fixture : (List<?>)field(app,"interactables")) {
            if (!"清房宝箱".equals(field(fixture,"title"))) continue;
            double x = (double)field(fixture,"x"), y = (double)field(fixture,"y");
            if (garden.distance(x,y)<180) reward = fixture;
        }
        check(reward!=null,"garden reward exists");
        CampaignPlaythrough.go(((Double)field(reward,"x")).intValue(),((Double)field(reward,"y")).intValue(),40);
        press(KeyCode.E);
        check((int)field(app,"chestsTaken")==1,"garden reward opens");
        button("返回");
        Point2D northBridge = garden.add(0,-GARDEN.height*8-40);
        CampaignPlaythrough.go((int)northBridge.getX(),(int)northBridge.getY(),8);
        walkInto(GARDEN.roomId,DEPOT.roomId,KeyCode.W);
        check(!battle.locked(),"return bridge leads to the already cleared depot");
        System.out.println("GARDEN PASS: entered from depot, cleared, opened reward, returned");
    }

    private record Result(boolean poisoned, int scoutsHit, List<Integer> order) {}

    private static Result replay(KeyCode select, boolean fire, boolean cross) throws Exception {
        CompactRoomPlaythrough.enter(GARDEN,select,KeyCode.S);
        if (!fire) CompactRoomPlaythrough.capture(GARDEN);
        var caps = caps();
        var scouts = new ArrayList<GrassEnemy>();
        for (Object actor : (List<?>)field(field(battle(),"active"),"actors")) {
            GrassEnemy mob = (GrassEnemy)field(actor,"mob");
            if (!mob.kind.ranged()) scouts.add(mob);
        }
        Point2D at = (Point2D)field(caps.getFirst(),"at");
        if (fire) shoot(at);
        else tick(10);
        var vitals = (PlayerVitals)field(app,"vitals");
        List<Integer> order = new ArrayList<>();
        int approach = cross ? 23 : 16;
        getInput().mockKeyPress(KeyCode.A);
        for (int i=0; i<105; i++) {
            if (i<approach) move(KeyCode.S,1);
            else if (!cross && i<54) move(KeyCode.D,1);
            else if (!cross && i<79) move(KeyCode.S,1);
            else tick(1);
            if (i==approach-1) getInput().mockKeyRelease(KeyCode.A);
            collectBursts(caps,order);
            if (fire && !cross && i==24) snapshot("garden-chain");
        }
        if (!cross) {
            Point2D feet = new Point2D((double)field(app,"playerX"),(double)field(app,"playerY")).subtract(center());
            check(feet.getX()>90 && feet.getY()>20,"the east detour reaches the far half: "+feet);
            if (fire) {
                check(scouts.stream().anyMatch(m -> m.kind.hp(m.elite)-m.hp==6),
                        "a single spore burst removes six enemy health");
            }
        }
        return new Result(vitals.poison>=0,(int)scouts.stream().filter(m -> m.hp<m.kind.hp(m.elite)).count(),order);
    }

    private static List<Integer> reverse() throws Exception {
        CompactRoomPlaythrough.enter(GARDEN,KeyCode.R,KeyCode.S);
        var caps = caps();
        shoot((Point2D)field(caps.getLast(),"at"));
        List<Integer> order = new ArrayList<>();
        for (int i=0;i<105;i++) {
            tick(1);
            collectBursts(caps,order);
        }
        return order;
    }

    private static void shoot(Point2D at) {
        hold(at.getX(),at.getY()-6);
        for (int i=0;i<10;i++) {
            getInput().update(1.0/60);
            tick(1);
        }
        release(at.getX(),at.getY()-6);
    }

    private static void collectBursts(List<?> caps,List<Integer> order) throws Exception {
        for (int i=0;i<caps.size();i++) {
            if ((boolean)field(caps.get(i),"spent") && !order.contains(i)) order.add(i);
        }
    }

    private static List<?> caps() throws Exception {
        for (var study : (List<?>)field(app,"studyRooms")) {
            if ((int)field(study,"roomId")==GARDEN.roomId) return (List<?>)field(field(study,"mushrooms"),"caps");
        }
        throw new AssertionError("mushroom chain missing");
    }

    private static void walkInto(int from,int into,KeyCode direction) throws Exception {
        for (int i=0; i<150 && room()==from; i++) move(direction,1);
        check(room()==into,"walked through the garden connection into room "+into);
    }

    private static GrassBattle battle() throws Exception { return (GrassBattle)field(app,"battle"); }
    private static int room() throws Exception { return (int)field(app,"currentRoomId"); }
    private static Point2D center() throws Exception {
        var node = ((GameMap)field(app,"gameMap")).room(room());
        return new Point2D(node.centerX()*16,node.centerY()*16);
    }
}
