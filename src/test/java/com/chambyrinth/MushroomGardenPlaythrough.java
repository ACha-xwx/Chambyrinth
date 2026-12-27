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

        var options=(DeveloperOptions)field(app,"developer");
        boolean ignoreDamage=options.ignoreDamage;
        try {
            options.ignoreDamage=true;
            verifyRepeatedDamage();
        } finally {
            options.ignoreDamage=ignoreDamage;
        }

        CompactRoomPlaythrough.enter(DEPOT,KeyCode.F6,KeyCode.A);
        var battle = battle();
        CampaignLiveCombat.fight(app,battle,false);
        Point2D depotBridge = center().add(0,DEPOT.height*8+40);
        CampaignPlaythrough.go((int)depotBridge.getX(),(int)depotBridge.getY(),8);
        walkInto(DEPOT.roomId,GARDEN.roomId,KeyCode.S);
        check(battle.locked(),"the garden starts combat from the depot");
        shoot((Point2D)field(caps().getFirst(),"at"));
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
        var chest = new Point2D((double)field(reward,"x"),(double)field(reward,"y"));
        var gardenCaps = caps();
        for (Object cap : gardenCaps) check(chest.distance((Point2D)field(cap,"at"))>=MushroomChain.RADIUS+24,
                "the chest and its approach clear all three spore circles");
        waitForNextBurst(gardenCaps.getFirst());
        check(sporeEffectVisible(),"spores still burst after combat ends");
        CampaignPlaythrough.go(((Double)field(reward,"x")).intValue(),((Double)field(reward,"y")).intValue(),40);
        press(KeyCode.E);
        check((int)field(app,"chestsTaken")==1,"garden reward opens");
        button("返回");
        Point2D northBridge = garden.add(0,-GARDEN.height*8-40);
        CampaignPlaythrough.go((int)northBridge.getX(),(int)northBridge.getY(),8);
        walkInto(GARDEN.roomId,DEPOT.roomId,KeyCode.W);
        check(!battle.locked(),"return bridge leads to the already cleared depot");
        tick(6);
        check(!(boolean)field(gardenCaps.getFirst(),"spent"),"leaving resets the warning phase");
        walkInto(DEPOT.roomId,GARDEN.roomId,KeyCode.S);
        check(!battle.locked(),"revisit keeps the garden clear");
        var first=gardenCaps.getFirst();
        tick(10);
        check(warningVisible(first) && !(boolean)field(first,"spent"),
                "returning restarts with a visible warning");
        waitForNextBurst(first);
        check(sporeEffectVisible(),"revisited garden emits spores without a second shot");
        var west=(Point2D)field(first,"at");
        CampaignPlaythrough.go((int)west.getX(),(int)west.getY(),8);
        var vitals=(PlayerVitals)field(app,"vitals");
        for (int i=0; i<250 && vitals.poison()<0; i++) tick(1);
        check(vitals.poison()>=0,"a repeated spore pulse poisons the player in the cleared room");
        System.out.println("GARDEN PASS: cleared, safe reward, warned on revisit and poisoned in the active circle");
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
        return new Result(vitals.poison()>=0,(int)scouts.stream().filter(m -> m.hp<m.kind.hp(m.elite)).count(),order);
    }

    private static void verifyRepeatedDamage() throws Exception {
        CompactRoomPlaythrough.enter(GARDEN,KeyCode.R,KeyCode.S);
        Object first=caps().getFirst();
        var at=(Point2D)field(first,"at");
        shoot(at);
        var actors=(List<?>)field(field(battle(),"active"),"actors");
        for (int round=0;round<3;round++) {
            for (int frame=0; frame<250 && !warningVisible(first); frame++) tick(1);
            check(warningVisible(first),"warns before round "+round+" mode="+field(app,"mode")+" room="+room());
            GrassEnemy target=null;
            for (Object actor : actors) {
                var mob=(GrassEnemy)field(actor,"mob");
                if (mob.hp>=6 && mob.feet.distance(at)>34) { target=mob; break; }
            }
            check(target!=null,"live damage target");
            // Hold one enemy in the circle to measure this pulse independently of its AI route.
            double health=target.hp;
            for (int frame=0; frame<45 && !(boolean)field(first,"spent"); frame++) {
                target.feet=at;
                tick(1);
            }
            if (round==0) { tick(6); snapshot("garden-purple-mist"); }
            check((boolean)field(first,"spent") && health-target.hp==6 && sporeEffectVisible(),
                    "round "+round+" emits the spore effect and applies six damage");
        }
        System.out.println("GARDEN REPEAT PASS: one shot, three damage pulses with warning and spore animation");
    }

    private static boolean sporeEffectVisible() throws Exception {
        var strip = PixelFxLayer.strip("nature/garden-mist");
        for (var cap : caps()) {
            var mist=(javafx.scene.image.ImageView)field(cap,"mist");
            if ((boolean)field(cap,"spent") && mist.isVisible() && mist.getImage()==strip.image()) return true;
        }
        return false;
    }

    private static boolean warningVisible(Object cap) throws Exception {
        return !(boolean)field(cap,"spent") && ((javafx.scene.image.ImageView)field(cap,"mist")).isVisible();
    }

    private static void waitForNextBurst(Object cap) throws Exception {
        for (int frame=0; frame<250 && (boolean)field(cap,"spent"); frame++) tick(1);
        for (int frame=0; frame<250 && !(boolean)field(cap,"spent"); frame++) tick(1);
        check((boolean)field(cap,"spent"),"a new burst arrives");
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
