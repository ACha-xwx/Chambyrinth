package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import com.almasb.fxgl.entity.Entity;
import javafx.geometry.Point2D;
import javafx.scene.input.KeyCode;

import java.util.List;
import java.util.Map;

import static com.almasb.fxgl.dsl.FXGL.getGameScene;
import static com.almasb.fxgl.dsl.FXGL.getInput;

/** Replays ferry controls during a live encounter and verifies both room links. */
final class ChannelMeadowPlaythrough extends GrassPlaythrough {
    private static final MeadowStudyLayout CHANNEL = MeadowStudyLayout.CHANNEL_MEADOW;
    private static final MeadowStudyLayout SHUTTLE = MeadowStudyLayout.SHUTTLE_YARD;

    static void verify() throws Exception {
        enter(KeyCode.F10);
        CompactRoomPlaythrough.capture(CHANNEL);
        Point2D center = center();
        var grid = (ArenaGrid)field(field(battle(),"active"),"grid");
        check(grid.cells.stream().map(grid::point).anyMatch(p -> p.getY()<center.getY()-39)
                        && grid.cells.stream().map(grid::point).anyMatch(p -> p.getY()>center.getY()+39),
                "both banks have spawn and reward cells");
        check(!grid.walkable(center.add(-110,36)) && grid.walkable(center.add(-110,40)),
                "64-pixel water and expanded dry bank");
        check(grid.sight(center.add(72,94),center.add(24,-85)), "shots can cross the water");
        move(KeyCode.S,14);
        move(KeyCode.A,9);
        move(KeyCode.S,36);
        check(position().getY()<=center.getY()-44,"water beside the manual ferry blocks movement");

        enter(KeyCode.R);
        boardNorth();
        var view = getGameScene().getViewport();
        var ferry = currentFerry();
        press(KeyCode.E);
        check(ferry.statusAt(position().getX(),position().getY()) == MeadowFerry.Status.SAILING, "departed with player");
        view.onUpdate(0);
        Point2D previous = position();
        double cameraY = view.getY();
        move(KeyCode.D,4);
        view.onUpdate(0);
        Point2D carried = position().subtract(previous);
        check(carried.getX()>12 && carried.getY()>4 && view.getZoom()==2
                && Math.abs(view.getY()-cameraY-carried.getY())<.1,"movement on deck and follow camera");

        var live = (List<?>)field(field(battle(),"active"),"actors");
        // A non-piercing pistol round can be intercepted by scouts in front of the flower.
        Point2D rider = position();
        GrassEnemy enemy = live.stream().map(ChannelMeadowPlaythrough::mob)
                .filter(m -> m.feet.getY() > center.getY())
                .min(java.util.Comparator.comparingDouble(m -> m.feet.distance(rider))).orElseThrow();
        Point2D target = enemy.feet.add(0,-12);
        double hp = enemy.hp;
        hold(target.getX(),target.getY());
        for (int i=0;i<60 && enemy.hp==hp;i++) {
            target = enemy.feet.add(0,-12);
            mouse(javafx.scene.input.MouseEvent.MOUSE_MOVED,target.getX(),target.getY());
            getInput().update(1.0/60);
            tick(1);
        }
        release(target.getX(),target.getY());
        check(enemy.hp<hp && ferry.statusAt(position().getX(),position().getY()) == MeadowFerry.Status.SAILING,
                "a live shot from the moving deck damages its south-bank target before docking");
        snapshot("channel-underway");
        move(KeyCode.D,10);
        check(position().getX()<=center.getX()+66.1,"deck edge holds the rider");
        tick(110);
        check(!(boolean)field(ferry,"passenger"),"automatic disembark access when docked");
        move(KeyCode.S,27);
        check(position().getY()>center.getY()+75,"walked off onto the south bank");
        System.out.println("FERRY PASS: boarded, carried, walked on deck, hit a live enemy and disembarked");

        // Cross the other way and walk out at the north dock.
        move(KeyCode.W,27);
        press(KeyCode.E);
        tick(110);
        move(KeyCode.W,27);
        check(position().getY()<center.getY()-75,"returned and walked off on the north bank");
        verifyRecall();
        verifyDeckEdges();

        enter(KeyCode.R);
        boardNorth();
        press(KeyCode.E);
        tick(110);
        move(KeyCode.S,27);
        check(position().getY()>center.getY()+75,"rode to south for clear test");
        var battle = battle();
        CampaignLiveCombat.fight(app,battle,false);
        openReward(battle);
        continueSouth(CHANNEL, MeadowStudyLayout.RUINS);
        verifyShuttle();
    }

    private static void openReward(GrassBattle battle) throws Exception {
        check(!battle.locked() && (int)field(app,"clearedRooms")==1,"regular channel combat clears");
        Object chest = null;
        for (Object fixture : (List<?>)field(app,"interactables")) {
            if ("清房宝箱".equals(field(fixture,"title"))) chest = fixture;
        }
        check(chest!=null,"channel reward chest exists");
        // Walk off the deck before interacting with the bank reward.
        CampaignPlaythrough.go(((Double)field(chest,"x")).intValue(),((Double)field(chest,"y")).intValue(),47);
        press(KeyCode.E);
        check((int)field(app,"chestsTaken")==1,"channel reward chest opens");
        button("返回");
    }

    private static void verifyRecall() throws Exception {
        enter(KeyCode.R);
        var ferry = currentFerry();
        Point2D center = center();
        // Set up a deserted boat on the far bank, then use the real interaction from shore.
        check(ferry.interact(center.getX()+24,center.getY()+70),"south winch calls the empty boat");
        ferry.advance(2,position().getX(),position().getY());
        move(KeyCode.S,12);
        move(KeyCode.D,6);
        move(KeyCode.S,5);
        Point2D shore = position();
        check(ferry.statusAt(shore.getX(),shore.getY()) == MeadowFerry.Status.RECALL,"absent ferry prompt");
        press(KeyCode.E);
        tick(110);
        check(position().equals(shore) && ferry.statusAt(shore.getX(),shore.getY()) == MeadowFerry.Status.BOARD,
                "empty recall moves only the ferry");
        move(KeyCode.S,6);
        check(ferry.statusAt(position().getX(),position().getY()) == MeadowFerry.Status.DEPART,"recalled deck can be boarded");
        System.out.println("FERRY PASS: return crossing and empty recall");
    }

    private static void verifyDeckEdges() throws Exception {
        enter(KeyCode.R);
        var ferry=currentFerry();
        Point2D north=center().add(24,-51);
        Point2D south=center().add(24,51);
        for (Point2D feet : List.of(north,south)) {
            check(ferry.onDeck(feet.getX(),feet.getY()) && !ferry.blocks(feet.getX(),feet.getY()),"outer plank is walkable");
            check(ferry.statusAt(feet.getX(),feet.getY()) == MeadowFerry.Status.DEPART && ferry.interact(feet.getX(),feet.getY()),"outer plank departs");
            ferry.advance(.18,feet.getX(),feet.getY());
            var lever=(javafx.scene.image.ImageView)((List<?>)field(ferry,"levers")).getFirst();
            check(lever.getViewport().getMinX()==(feet==north?96:0),"lever reaches opposite stop");
            ferry.advance(2,feet.getX(),feet.getY());
        }
    }

    private static void verifyShuttle() throws Exception {
        enterShuttle(KeyCode.F12);
        Point2D center = center();
        var ferry = currentFerry();
        var shuttle = (Entity)field(ferry,"hull");
        CompactRoomPlaythrough.capture(SHUTTLE);
        check(!ferry.interact(center.getX(),center.getY()-70),"the shuttle is automatic");

        approachShuttle(9);
        check(position().getY()>center.getY()-44,"stepped aboard without interacting");
        Point2D rider = position();
        double deckX = shuttle.getX();
        tick(12);
        check(Math.abs(shuttle.getX()-deckX)>2
                && Math.abs((position().getX()-rider.getX())-(shuttle.getX()-deckX))<.01,
                "idle rider follows the shuttle");
        move(KeyCode.W,9);
        rider = position();
        check(rider.getY()<center.getY()-44,"walked back onto north bank while shuttle moves");
        tick(18);
        check(position().equals(rider),"bank player stops moving with the shuttle");

        enterShuttle(KeyCode.R);
        approachShuttle(17);
        check(Math.abs(position().getY()-center.getY())<21,"walked across the moving deck");
        var live = (List<?>)field(field(battle(),"active"),"actors");
        GrassEnemy target = live.stream().map(ChannelMeadowPlaythrough::mob)
                .filter(m -> m.feet.getY()>center.getY())
                .min(java.util.Comparator.comparingDouble(m -> m.feet.distance(center.add(-40,20))))
                .orElseThrow();
        double hp = target.hp;
        Point2D aim = target.feet.add(0,-10);
        hold(aim.getX(),aim.getY());
        for (int i=0;i<42 && target.hp==hp;i++) {
            aim = target.feet.add(0,-10);
            mouse(javafx.scene.input.MouseEvent.MOUSE_MOVED,aim.getX(),aim.getY());
            getInput().update(1.0/60);
            tick(1);
        }
        release(aim.getX(),aim.getY());
        check(target.hp<hp,"shot from the shuttle hits a south-bank enemy");
        snapshot("channel-shuttle");
        move(KeyCode.S,23);
        check(position().getY()>center.getY()+44,"landed on the south bank without interacting");
        System.out.println("SHUTTLE PASS: boarded in motion, carried, hit an enemy and stepped off on both banks");

        double immediate = shuttleLanding(0);
        double delayed = shuttleLanding(38);
        check(Math.abs(immediate-delayed)>16,"deck timing changes the landing position");
        System.out.printf(java.util.Locale.ROOT,"SHUTTLE LANDINGS: immediate %.1f, waiting 38 frames %.1f%n",immediate,delayed);

        enterShuttle(KeyCode.R);
        approachShuttle(37);
        var battle = battle();
        CampaignLiveCombat.fight(app,battle,false);
        openReward(battle);
        Point2D south = center().add(0,SHUTTLE.height*8+40);
        int shop = ((GameMap)field(app,"gameMap")).room(SHUTTLE.roomId).doors().get(com.chambyrinth.map.DoorSide.SOUTH);
        CampaignPlaythrough.go((int)south.getX(),(int)south.getY(),8);
        for (int i=0; i<150 && room()==SHUTTLE.roomId; i++) move(KeyCode.S,1);
        check(room()==shop && !battle.locked(),"shuttle yard exits to the shop");
        System.out.println("SHUTTLE ROOM PASS: cleared, opened reward and walked to the shop");
    }

    private static double shuttleLanding(int pauseFrames) throws Exception {
        enterShuttle(KeyCode.R);
        approachShuttle(17);
        tick(pauseFrames);
        move(KeyCode.S,18);
        Point2D relative = position().subtract(center());
        check(relative.getY()>44,"timed crossing reaches the south bank");
        return relative.getX();
    }

    private static void continueSouth(MeadowStudyLayout from, MeadowStudyLayout to) throws Exception {
        Point2D center = center();
        CampaignPlaythrough.go((int)center.getX(),(int)center.getY()+from.height*8+40,8);
        walkSouthInto(from.roomId,to.roomId);
        System.out.printf("CHANNEL LINK PASS: %s -> %s%n",from.id,to.id);
    }

    private static void boardNorth() throws Exception {
        move(KeyCode.S,12);
        move(KeyCode.D,6);
        move(KeyCode.S,14);
        check(position().getY()>center().getY()-40,"walked onto moored north deck");
    }

    private static GrassEnemy mob(Object actor) {
        try {
            return (GrassEnemy)field(actor,"mob");
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private static void enter(KeyCode shortcut) throws Exception {
        press(shortcut);
        var yard = MeadowStudyLayout.THRESHING_YARD;
        check(room()==yard.roomId, "preview starts on the north bridge from the threshing yard");
        walkSouthInto(yard.roomId,CHANNEL.roomId);
    }

    private static void enterShuttle(KeyCode shortcut) throws Exception {
        press(shortcut);
        walkSouthInto(MeadowStudyLayout.RUINS.roomId,SHUTTLE.roomId);
    }

    private static void approachShuttle(int forwardSteps) {
        move(KeyCode.S,16);
        move(KeyCode.A,13);
        move(KeyCode.S,forwardSteps);
    }

    private static MeadowFerry currentFerry() throws Exception {
        return (MeadowFerry)((Map<?,?>)field(app,"studyFerries")).get(room());
    }

    private static void walkSouthInto(int from,int to) throws Exception {
        for (int i=0; i<150 && room()==from; i++) move(KeyCode.S,1);
        check(room()==to && battle().locked(),"entered study room "+to);
    }

    private static int room() throws Exception { return (int)field(app,"currentRoomId"); }
    private static GrassBattle battle() throws Exception { return (GrassBattle)field(app,"battle"); }
    private static Point2D center() throws Exception {
        var node = ((GameMap)field(app,"gameMap")).room(room());
        return new Point2D(node.centerX()*16,node.centerY()*16);
    }
    private static Point2D position() throws Exception {
        return new Point2D((double)field(app,"playerX"),(double)field(app,"playerY"));
    }
}
