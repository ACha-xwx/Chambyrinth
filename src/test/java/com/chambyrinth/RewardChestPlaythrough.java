package com.chambyrinth;

import com.chambyrinth.map.*;
import com.almasb.fxgl.app.GameApplication;
import com.almasb.fxgl.dsl.FXGL;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import java.util.*;
import java.util.concurrent.*;
import static com.chambyrinth.GrassPlaythrough.*;
import static com.almasb.fxgl.dsl.FXGL.getPrimaryStage;

/** Headed drop regression. Room checkpoints and lethal hits are injected; production encounter updates,
 * chest placement, movement, E input and the reward panel perform the rest. */
public class RewardChestPlaythrough {
    private static Object state(String key) throws Exception {return field(app,key);}
    private static void set(String name,Object value) throws Exception {
        var f=app.getClass().getDeclaredField(name);f.setAccessible(true);f.set(app,value);
    }
    private static Object call(String name,Class<?>[] types,Object... args) throws Exception {
        var m=app.getClass().getDeclaredMethod(name,types);m.setAccessible(true);return m.invoke(app,args);
    }
    private static Point2D feet() throws Exception {
        return new Point2D((double)state("playerX"),(double)state("playerY"));
    }
    private static void teleport(Point2D at) throws Exception {
        var delta=at.subtract(feet());
        player().translate(delta.getX(),delta.getY());set("playerX",at.getX());set("playerY",at.getY());
    }
    private static Point2D position(Object fixture) throws Exception {
        return new Point2D((double)field(fixture,"x"),(double)field(fixture,"y"));
    }
    private static List<?> fixtures() throws Exception {return (List<?>)state("interactables");}
    private static Object fixture(String fieldName,String match) throws Exception {
        var list=fixtures();
        for(int i=list.size()-1;i>=0;i--)if(match.equals(field(list.get(i),fieldName)))return list.get(i);
        throw new AssertionError("fixture missing "+match);
    }
    @SuppressWarnings("unchecked")
    private static List<SolidBounds> walls() throws Exception {return (List<SolidBounds>)state("solidBounds");}
    private static GameMap map() throws Exception {return (GameMap)state("gameMap");}
    private static Point2D center(RoomNode r){return new Point2D(16*r.centerX(),16*r.centerY());}
    private static void enter(RoomNode room,Point2D at) throws Exception {
        int previous = map().adjacency().get(room.id()).getFirst();
        set("currentRoomId",previous);
        ((ChambyrinthApp)app).exploration.enter(previous);
        teleport(at);call("checkRoomTransition",new Class<?>[0]);
        check((int)state("currentRoomId")==room.id(),"room-entry checkpoint");
    }
    private static boolean scenarioReady() throws Exception {
        for(var f:fixtures())if("拟态箱".equals(field(f,"id")))return true;
        return false;
    }
    private static void killTargets() throws Exception {
        var shots=(ShotField)state("shots");
        for(var t:List.copyOf((List<?>)field(shots,"targets")))shots.damageOwner(field(t,"owner"),10000);
    }
    private static void clearRoom() throws Exception {
        var battle=(GrassBattle)state("battle");
        check(battle.locked(),"normal room did not lock");
        for(int i=0;i<1200 && battle.locked();i++){killTargets();tick(1);}
        check(!battle.locked(),"ordinary room stayed locked");
    }
    private static boolean clearAt(Point2D at,List<SolidBounds> walls) {
        var box=ChambyrinthApp.playerFootprint(at.getX(),at.getY());
        return walls.stream().noneMatch(box::overlaps);
    }

    private static void verifyHorizontalBridge() throws Exception {
        System.setProperty("demo.seed", "1");
        app=FXGL.getAppCast();
        button("开始游戏"); finishTransfer();
        move(KeyCode.D,60); press(KeyCode.E); finishTransfer();
        move(KeyCode.D,90); press(KeyCode.E); finishTransfer();
        var entrance = map().room(map().entranceId());
        var west = map().room(entrance.doors().get(DoorSide.WEST));
        double eastEnd = center(entrance).getX() - entrance.template().widthTiles()*8;
        double westEnd = center(west).getX() + west.template().widthTiles()*8;
        double axis = center(entrance).getY();
        // In the rendered timber, the far fence ends at row 14 of the 40-pixel crop.
        double boardEdge = axis - 32 + 14 * 64.0 / 40;
        for (double x : new double[]{eastEnd-8, (eastEnd+westEnd)/2, westEnd+8}) {
            int steps = (int)Math.round((feet().getX()-x)/4);
            move(KeyCode.A,steps);
            check(Math.abs(feet().getX()-x)<=2,"could not reach bridge checkpoint "+x);
            move(KeyCode.W,16);
            var box = ChambyrinthApp.playerFootprint(feet().getX(),feet().getY());
            double sole = box.y() + box.height();
            check(sole>=boardEdge && sole<boardEdge+5,
                    "shoe soles must reach the timber seam at "+boardEdge+", actual "+sole);
            if (x==(eastEnd+westEnd)/2) {
                snapshot("horizontal-bridge-north-limit");
                move(KeyCode.S,2);
                var input = FXGL.getInput();
                input.mockKeyPress(KeyCode.W); input.mockKeyPress(KeyCode.A);
                press(KeyCode.SPACE);
                check(((DashState)state("dash")).active(),"diagonal dash started");
                tick(24);
                input.mockKeyRelease(KeyCode.A); input.mockKeyRelease(KeyCode.W);
                var afterDash = ChambyrinthApp.playerFootprint(feet().getX(),feet().getY());
                check(afterDash.y()+afterDash.height()>=boardEdge, "diagonal dash crossed the rail");
            }
        }
        move(KeyCode.A,6);
        check((int)state("currentRoomId")==west.id() && ((GrassBattle)state("battle")).locked(),
                "walking along the rail should still enter the room and start combat");
        System.out.println("HORIZONTAL BRIDGE PASS: both sills, timber, diagonal dash and room entry");
    }

    private static void verifyGroundClearance() throws Exception {
        app=FXGL.getAppCast();
        button("开始游戏");
        long seed = 0;
        while (MeadowStudyLayout.campaign(seed,1).rooms()
                .stream().noneMatch(r -> r.template().obstacles().stream().anyMatch(o -> o.kind()==RoomTemplate.ObstacleKind.STUMP))) seed++;
        call("startLevel",new Class<?>[]{long.class},seed);
        var room=map().rooms().stream().filter(r->r.doors().containsKey(DoorSide.SOUTH)).findFirst().orElseThrow();
        var threshold=center(room).add(0,8*room.template().heightTiles());
        set("currentRoomId",room.id());
        teleport(threshold.add(15,-12));
        move(KeyCode.S,8);
        check(feet().getY()>threshold.getY()+16,"visible south passage snagged on the rail end");
        move(KeyCode.D,8);
        check(feet().getX()<=threshold.getX()+17,"bridge rail let the player walk off the deck");
        snapshot("footprint-bridge");

        var stumpRoom=map().rooms().stream().filter(r->r.template().obstacles().stream()
                .anyMatch(o->o.kind()==RoomTemplate.ObstacleKind.STUMP)).findFirst().orElseThrow();
        var stump=stumpRoom.template().obstacles().stream().filter(o->o.kind()==RoomTemplate.ObstacleKind.STUMP)
                .findFirst().orElseThrow();
        var root=center(stumpRoom).add(MeadowLayout.footX(stump),MeadowLayout.footY(stump));
        set("currentRoomId",stumpRoom.id());
        teleport(root.add(-24,-20));
        move(KeyCode.D,12);
        check(feet().getX()>root.getX()+20,"stump blocked a walk behind its root");
        teleport(root.add(0,12));
        move(KeyCode.W,8);
        check(feet().getY()>root.getY()-3,"player walked through the stump root");
        snapshot("footprint-stump");

        var tree=stumpRoom.template().obstacles().stream().filter(o->o.kind()==RoomTemplate.ObstacleKind.TREE)
                .findFirst().orElseThrow();
        var trunk=center(stumpRoom).add(MeadowLayout.footX(tree),MeadowLayout.footY(tree));
        teleport(trunk.add(-24,-20));
        move(KeyCode.D,12);
        check(feet().getX()>trunk.getX()+20,"tree canopy blocked the player's feet");
        teleport(trunk.add(0,12));
        move(KeyCode.W,8);
        check(feet().getY()>=trunk.getY()-1,"player walked through the trunk");

        Point2D site=center(room);
        call("addFixture",new Class<?>[]{String.class,double.class,double.class,String.class,String.class,javafx.scene.paint.Color.class},
                "宝箱",site.getX(),site.getY(),"碰撞测试宝箱","",javafx.scene.paint.Color.GOLD);
        set("currentRoomId",room.id());
        teleport(site.add(-24,9));
        move(KeyCode.D,12);
        check(feet().getX()>site.getX()+20,"chest shadow blocked the player's feet");
        teleport(site.add(0,16));
        move(KeyCode.W,8);
        check(feet().getY()>=site.getY(),"player walked through the chest base");
        snapshot("footprint-chest");
        press(KeyCode.E);
        check((int)state("chestsTaken")==1,"chest interaction failed beside the smaller base");
        System.out.println("FOOTPRINT PASS: bridge sill and rail, tree and stump roots, chest base and interaction");
    }
    private static final Map<KeyCode,Point2D> DELTA=Map.of(KeyCode.W,new Point2D(0,-4),KeyCode.S,new Point2D(0,4),
            KeyCode.A,new Point2D(-4,0),KeyCode.D,new Point2D(4,0));
    private static List<KeyCode> walkRoute(Point2D start,Point2D site,List<SolidBounds> walls,List<Point2D> otherFixtures) {
        var from=new HashMap<Point2D,KeyCode>();var queue=new ArrayDeque<Point2D>();
        from.put(start,null);queue.add(start);
        while(!queue.isEmpty()){
            var p=queue.remove();
            Point2D standing = p;
            double reach = standing.distance(site);
            if(reach<=31 && !p.equals(start) && otherFixtures.stream().noneMatch(f -> f.distance(standing) <= reach)){
                var route=new ArrayList<KeyCode>();
                while(!p.equals(start)){var key=from.get(p);route.add(key);p=p.subtract(DELTA.get(key));}
                Collections.reverse(route);return route;
            }
            for(var entry:DELTA.entrySet()){
                var next=p.add(entry.getValue());
                if(next.distance(start)>180 || from.containsKey(next) || !clearAt(next,walls))continue;
                from.put(next,entry.getKey());queue.add(next);
            }
        }
        throw new AssertionError("no player-sized route to chest from "+start+" to "+site);
    }
    private static void inspect(String label,String title,RoomNode room) throws Exception {
        var f=fixture("title",title);Point2D site=position(f),start=feet();
        var bounds=ArenaGrid.chestFootprint(site.getX(),site.getY());
        var all=walls();
        check(all.contains(bounds),"missing real chest collision");
        check(FXGL.getGameWorld().getEntitiesByType(EntityType.SOLID).stream()
                .anyMatch(e->e.getX()==bounds.x() && e.getY()==bounds.y()),"missing FXGL solid entity");
        check(clearAt(start,all),"player starts inside wall or chest");
        check(new ArenaGrid(room,all.stream().filter(w->!w.equals(bounds)).toList()).walkable(site),"chest outside floor");
        check(site.distance(start)>=46,"chest too near overlapping player");
        var box=ChambyrinthApp.playerFootprint(start.getX(),start.getY());
        check(!bounds.overlaps(box),"player inside loot");
        var otherFixtures=new ArrayList<Point2D>();
        for(var other:fixtures()) if(other != f) otherFixtures.add(position(other));
        var route=walkRoute(start,site,all,otherFixtures);
        // WalkMotion accelerates from rest and after turns. Follow the planned
        // four-pixel waypoints without assuming four pixels per input tick.
        Point2D waypoint = start;
        for (var key : route) {
            waypoint = waypoint.add(DELTA.get(key));
            var direction = DELTA.get(key).normalize();
            for (int i=0; i<12 && waypoint.subtract(feet()).dotProduct(direction)>1.99; i++) move(key,1);
            check(feet().distance(waypoint)<3,"WASD blocked before "+waypoint);
        }
        snapshot("drop-"+label+"-walk");
        int opens=(int)state("chestsTaken");
        var economy=(RunEconomy)state("economy");
        var kind=switch(room.kind()) {
            case EXIT -> RunEconomy.ChestKind.BOSS;
            case ELITE -> RunEconomy.ChestKind.ELITE;
            default -> RunEconomy.ChestKind.NORMAL;
        };
        String panelTitle=switch(kind) {
            case BOSS -> "草坪首领宝箱";
            case ELITE -> "精英宝箱";
            case NORMAL -> "补给宝箱";
        };
        var reward=economy.prepareChest((int)state("stageNumber"),room.id(),kind);
        var sprite=(javafx.scene.image.ImageView)field(f,"sprite");
        var closed=sprite.getViewport();
        check(!sprite.isSmooth() && closed.getWidth()==sprite.getFitWidth() && closed.getHeight()==sprite.getFitHeight(),
                "chest uses its native pixel size");
        check(closed.getMinY()==(kind==RunEconomy.ChestKind.BOSS ? 36 : 0),"chest style in "+label);
        int coins=economy.vitals.coins(),tickets=(int)state("tickets");
        press(KeyCode.E);
        check(sprite.getViewport().equals(new javafx.geometry.Rectangle2D(36,closed.getMinY(),36,36)),
                "opening preserves the chest style");
        var overlay=(javafx.scene.Node)state("modalOverlay");
        var layer=((ShotField)state("shots")).layer;
        var strip=PixelFxLayer.strip("pickups/chest-open");
        var burst=layer.getChildren().stream().filter(javafx.scene.image.ImageView.class::isInstance)
                .map(javafx.scene.image.ImageView.class::cast).filter(v->v.getImage()==strip.image())
                .reduce((previous,last)->last).orElseThrow();
        check(!overlay.isVisible() && burst.getViewport().equals(strip.frames()[0]),"coins visible on lid-open frame");
        if(label.equals("normal") || label.equals("boss")) snapshot("chest-first-coins-"+label);
        tick(12);
        check(!overlay.isVisible() && !burst.getViewport().equals(strip.frames()[0]),"coins move before loot panel");
        if(label.equals("normal") || label.equals("boss")) snapshot("chest-flying-coins-"+label);
        tick(12);
        check(overlay.isVisible(),"loot panel follows the first spray");
        check((int)state("chestsTaken")==opens+1,"E did not open chest");
        var panel=getPrimaryStage().getScene().getRoot();
        check(panel.lookupAll(".label").stream().map(Label.class::cast)
                .anyMatch(l->l.getText().equals(panelTitle)),"wrong loot screen");
        if(reward.waiting!=null) button("换入药槽并留下旧药");
        if(reward.part!=null) button("确认安装");
        check(reward.opened && (!reward.receipts.isEmpty() || reward.lastTaken!=null),"empty receipt");
        check(economy.vitals.coins()==coins+reward.coins && (int)state("tickets")==tickets+reward.tickets,"wallet mismatch");
        button("返回");
        if (label.equals("normal")) {
            tick(61);
            snapshot("reward-chest-gold-burst");
            tick(144);
            snapshot("reward-chest-fading-dust");
        }
        int coinsBeforeReopen=economy.vitals.coins(), ticketsBeforeReopen=(int)state("tickets");
        long burstsBefore=layer.getChildren().stream().filter(v->v instanceof javafx.scene.image.ImageView i && i.getImage()==strip.image()).count();
        press(KeyCode.E);check((int)state("chestsTaken")==opens+1,"duplicate chest");
        check(((javafx.scene.Node)state("modalOverlay")).isVisible(),"reopen shows loot immediately");
        check(layer.getChildren().stream().filter(v->v instanceof javafx.scene.image.ImageView i && i.getImage()==strip.image()).count()==burstsBefore,
                "reopen does not replay coins");
        button("返回");
        check(economy.vitals.coins()==coinsBeforeReopen && (int)state("tickets")==ticketsBeforeReopen,"duplicate award");
        System.out.printf("DROP PASS %s start=(%.0f,%.0f) chest=(%.0f,%.0f) distance=%.2f walkSteps=%d E+reopen%n",
                label,start.getX(),start.getY(),site.getX(),site.getY(),site.distance(start),route.size());
    }
    private static void verifyEliteFloor(int stage, int waves) throws Exception {
        long seed = switch (stage) {
            case 3 -> 3L;
            case 4 -> 1L;
            case 5 -> 2L;
            default -> throw new AssertionError(stage);
        };
        set("stageNumber",stage);
        call("startLevel",new Class<?>[]{long.class},seed);
        var room=map().rooms().stream().filter(r->r.kind()==RoomKind.ELITE).findFirst().orElseThrow();
        var battle=(GrassBattle)state("battle");
        var doors=(BattleDoors)state("battleDoors");
        enter(room,center(room));
        var active=field(battle,"active");
        check((int)field(active,"total")==waves,"elite wave count");
        var counts=new ArrayList<Integer>();
        for(int wave=1;wave<=waves;wave++) {
            var actors=(List<?>)field(active,"actors");
            counts.add(actors.size());
            check(actors.size()==stage+1,"elite group size");
            int plants=0;
            for(var actor:actors) {
                var mob=(GrassEnemy)field(actor,"mob");
                check(mob.elite && mob.hp==2*mob.kind.hp(false),"expected full-health elite");
                if(mob.kind.ranged()) plants++;
            }
            check(plants>=1 && plants<=2,"elite plant mix");
            check(battle.locked() && !doors.bars.isEmpty(),"elite room unexpectedly open");
            killTargets();
            tick(1 + (int)Math.ceil(((ChambyrinthApp)app).hitStop.remaining()*60));
            if(wave<waves) {
                tick(65);
                check(!((List<?>)field(battle,"marks")).isEmpty(),"missing reinforcement warnings");
                for(int frame=0;frame<135 && actors.isEmpty();frame++) tick(1);
            }
        }
        check(!battle.locked() && doors.bars.isEmpty(),"elite room did not open");
        inspect("elite-"+stage,"清房宝箱",room);
        int cleared=(int)state("clearedRooms"), before=fixtures().size();
        enter(room,center(room));
        tick(1);
        check(!battle.locked() && doors.bars.isEmpty() && fixtures().size()==before
                && (int)state("clearedRooms")==cleared,"elite room reset on revisit");
        System.out.printf("ELITE PASS stage=1-%d floorSeed=%d room=%d waveSizes=%s%n",
                stage,seed,room.id(),counts);
    }
    private static void developerMenu() {
        esc();
        button("开发者选项");
    }
    private static void warp(int stage) throws Exception {
        int tickets = (int)state("tickets");
        developerMenu();
        button("1-" + stage);
        check((int)state("stageNumber") == stage && (int)state("currentRoomId") == map().entranceId()
                && state("mode") == RunMode.PLAYING, "wrong warp destination");
        check((int)state("tickets") == tickets && !(boolean)field(state("economy"),"fighting"),
                "warp produced a floor reward or carried a battle to the entrance");
    }
    private static void verifyDeveloperCommands() throws Exception {
        app=FXGL.getAppCast();
        button("开始游戏");finishTransfer();
        var vitals = (PlayerVitals)state("vitals");
        vitals.hit(4);
        tick(300);
        check(vitals.shield() == 2, "shield recovered during five-second delay");
        Point2D start=feet();
        // move() advances four pixels per tick; use half-second legs at the current speed.
        int halfSecond = (int) Math.ceil(ChambyrinthApp.PLAYER_SPEED / 8);
        move(KeyCode.D,halfSecond);
        check(feet().distance(start)>71, "walking test path blocked");
        move(KeyCode.A,halfSecond);
        check(vitals.shield() == 2, "walking recovered a whole point in one second");
        move(KeyCode.D,halfSecond); move(KeyCode.A,halfSecond);
        check(vitals.shield() == 3, "two seconds walking");
        tick(60);
        check(vitals.shield() == 4, "one second standing");
        System.out.println("SHIELD PASS normal input: 5s delay, 2s walking, 1s standing");
        press(KeyCode.Z);
        for (int stage : List.of(2,4,1,3)) warp(stage);
        // The floor-three fixture used by verifyEliteFloor always has elite reinforcements.
        call("startLevel", new Class<?>[]{long.class}, 3L);
        int before = (int)state("clearedRooms");
        press(KeyCode.Z);
        check((int)state("clearedRooms")==before, "safe room cleared");
        RoomNode elite = map().rooms().stream().filter(r->r.kind()==RoomKind.ELITE).findFirst().orElseThrow();
        enter(elite,center(elite));
        killTargets(); tick(70);
        var battle = (GrassBattle)state("battle");
        check(!((List<?>)field(battle,"marks")).isEmpty(), "expected pending elite reinforcements");
        developerMenu();
        press(KeyCode.Z);
        check(battle.locked(), "shortcut fired while paused");
        snapshot("developer-travel");
        button("完成当前房间");
        tick(240);
        check(!battle.locked() && ((List<?>)field(battle,"marks")).isEmpty()
                && ((BattleDoors)state("battleDoors")).bars.isEmpty(), "reinforcement or gate survived clear");
        press(KeyCode.Z);
        check((int)state("clearedRooms")==before+1, "duplicate elite clear");
        inspect("developer-elite","清房宝箱",elite);

        RoomNode ordinary = map().rooms().stream().filter(r->r.kind()==RoomKind.COMBAT).findFirst().orElseThrow();
        enter(ordinary,center(ordinary));
        press(KeyCode.Z);
        check(!battle.locked() && (int)state("clearedRooms")==before+2, "ordinary Z");
        enter(ordinary,center(ordinary)); press(KeyCode.Z);
        check((int)state("clearedRooms")==before+2, "ordinary revisit");
        var other = map().rooms().stream().filter(r->r.kind()==RoomKind.COMBAT && r.id()!=ordinary.id()).findFirst().orElseThrow();
        enter(other,center(other));
        check(battle.locked(), "neighbour was cleared too");
        warp(5);
        RoomNode boss=map().room(map().exitId());
        enter(boss,center(boss));
        if (state("bossIntroduction") != null) press(KeyCode.SPACE);
        press(KeyCode.Z);
        check((boolean)state("bossDefeated") && (int)state("clearedRooms")==before+3, "boss Z");
        fixture("id","传送门");
        inspect("developer-boss","首领宝箱",boss);
        warp(1);
        for(boolean awakened : List.of(false,true)) {
            call("startLevel",new Class<?>[]{long.class},1L);
            var chest=map().rooms().stream().filter(r->r.kind()==RoomKind.CHEST).findFirst().orElseThrow();
            enter(chest,position(fixture("id","拟态箱")).add(0,30));
            if(awakened) press(KeyCode.E);
            press(KeyCode.Z); press(KeyCode.Z);
            check(state("mimic")==null && (int)state("clearedRooms")==before+(awakened?5:4), "mimic clear");
            inspect("developer-mimic-"+awakened,"清房宝箱",chest);
        }
        System.out.println("DEVELOPER PASS five floors, mid-battle warp, elite intermission, ordinary revisit, boss portal, dormant and active mimic");
    }

    private static void walkThrough(Point2D target,String encounter) throws Exception {
        teleport(target.add(-40,0));
        move(KeyCode.D,10);
        check(feet().distance(target)<0.01,encounter+" stopped the player before its centre");
        move(KeyCode.D,10);
        check(feet().distance(target.add(40,0))<0.01,encounter+" trapped the player inside");
        System.out.println("WALK THROUGH "+encounter+" distance=80 px");
    }

    private static void verifyEnemyPassage() throws Exception {
        app=FXGL.getAppCast();
        button("开始游戏");finishTransfer();
        call("startLevel",new Class<?>[]{long.class},654184L);
        RoomNode normal=map().rooms().stream().filter(r->r.kind()==RoomKind.COMBAT).findFirst().orElseThrow();
        enter(normal,center(normal));
        var active=field(state("battle"),"active");
        var grid=(ArenaGrid)field(active,"grid");
        var solids=walls();
        // Arrange one live melee attacker in a clear lane so a blocked step is unambiguous.
        var lane=grid.cells.stream().map(grid::point).filter(p->p.distance(center(normal))<80)
                .filter(p->java.util.stream.IntStream.rangeClosed(-10,10)
                        .allMatch(i->clearAt(p.add(4*i,0),solids))).findFirst().orElseThrow();
        GrassEnemy enemy=null;
        for(var actor:(List<?>)field(active,"actors")) {
            var candidate=(GrassEnemy)field(actor,"mob");
            if(!candidate.kind.ranged()) {enemy=candidate;break;}
        }
        check(enemy!=null,"missing melee actor");
        enemy.feet=lane;
        enemy.action=GrassEnemy.Action.WINDUP;
        enemy.facing=new Point2D(-1,0);
        enemy.time=Math.max(0,enemy.kind.windup-.20);
        var vitals=(PlayerVitals)state("vitals");
        int shield=vitals.shield();
        walkThrough(lane,"ordinary melee");
        check(vitals.shield()<shield,"walking through a swing cancelled its damage");
        press(KeyCode.Z);
        var site=position(fixture("title","清房宝箱"));
        var footprint=ArenaGrid.chestFootprint(site.getX(),site.getY());
        teleport(site.add(0,42));
        move(KeyCode.W,18);
        check(feet().getY()>footprint.y()+footprint.height() && feet().getY()<site.getY()+42,
                "reward chest lost its solid boundary");

        var chest=map().rooms().stream().filter(r->r.kind()==RoomKind.CHEST).findFirst().orElseThrow();
        var mimicSite=position(fixture("id","拟态箱"));
        enter(chest,mimicSite.add(0,30));press(KeyCode.E);
        check(state("mimic")!=null,"mimic didn't wake");
        walkThrough(mimicSite,"awakened mimic");

        set("stageNumber",5);
        call("startLevel",new Class<?>[]{long.class},654188L);
        var bossRoom=map().room(map().exitId());
        enter(bossRoom,center(bossRoom).add(60,0));
        check(state("boss")!=null,"boss did not activate");
        walkThrough(center(bossRoom),"slime stack");
        var arenaCentre=center(bossRoom);
        FXGL.getInput().mockKeyPress(KeyCode.A);
        press(KeyCode.SPACE);
        FXGL.getInput().mockKeyRelease(KeyCode.A);
        tick(25);
        check(feet().distance(arenaCentre.add(-40,0))<0.01,"dash stopped at a slime body");
        double rim=arenaCentre.getX()+bossRoom.template().widthTiles()*8;
        teleport(new Point2D(rim-64,arenaCentre.getY()+32));
        move(KeyCode.D,30);
        check(feet().getX()<rim && feet().getX()>rim-64,"boss arena wall did not stop forward movement");
        System.out.println("PASSAGE PASS: enemy overlap, melee damage, chest and arena boundaries");
    }

    private static void requirePotionArt(RunEconomy.Potion potion) {
        var shown=getPrimaryStage().getScene().getRoot().lookupAll("*").stream()
                .filter(javafx.scene.image.ImageView.class::isInstance)
                .map(javafx.scene.image.ImageView.class::cast)
                .filter(v->potion.title.equals(v.getAccessibleText())).findFirst().orElseThrow();
        check(!shown.isSmooth() && shown.getViewport().getMinX()==potion.icon*24
                && shown.getFitWidth()==(potion.large()?48:24),"potion atlas cell or scale");
    }
    private static void verifyPotionExchange() throws Exception {
        app=FXGL.getAppCast();button("开始游戏");finishTransfer();
        call("startLevel",new Class<?>[]{long.class},654184L);
        var room=map().rooms().stream().filter(r->r.kind()==RoomKind.COMBAT).findFirst().orElseThrow();
        enter(room,center(room));
        press(KeyCode.Z);
        teleport(position(fixture("title","清房宝箱")).add(0,28));
        var economy=(RunEconomy)state("economy");
        economy.vitals.setCoins(20);
        check(economy.purchase(economy.shop(1,0),1,false),"start with energy potion");
        var chest=economy.prepareChest(1,room.id(),RunEconomy.ChestKind.NORMAL);
        chest.waiting=RunEconomy.Potion.LIFE_LARGE;
        press(KeyCode.E);
        requirePotionArt(RunEconomy.Potion.LIFE_LARGE);requirePotionArt(RunEconomy.Potion.ENERGY_SMALL);
        snapshot("chest-potions-compare");
        button("换入药槽并留下旧药");button("返回");
        press(KeyCode.E);
        check(chest.waiting==RunEconomy.Potion.ENERGY_SMALL && economy.carried()==RunEconomy.Potion.LIFE_LARGE,"room lost its previous potion");
        requirePotionArt(RunEconomy.Potion.ENERGY_SMALL);
        button("换入药槽并留下旧药");button("返回");
        check(economy.carried()==RunEconomy.Potion.ENERGY_SMALL,"failed to swap back");
        ((WeaponState)state("weapons")).fire(false);press(KeyCode.F);
        check(economy.carried()==null,"drink did not clear belt");
        press(KeyCode.E);
        check(chest.waiting==null && economy.carried()==RunEconomy.Potion.LIFE_LARGE,"auto pickup after revisit");
        requirePotionArt(RunEconomy.Potion.LIFE_LARGE);snapshot("chest-potions-collected");
        System.out.println("POTION PASS: compare both sprites, exchange, reopen, swap back, drink, auto-collect with receipt sprite");
    }

    private static void prepareMimic() throws Exception {
        // Consume the guaranteed weapon before the next floor layout is chosen.
        var economy = (RunEconomy) state("economy");
        economy.chest(1,-1,RunEconomy.ChestKind.NORMAL);
        for (long seed=1; seed<=30 && !scenarioReady(); seed++)
            call("startLevel",new Class<?>[]{long.class},seed);
        check(scenarioReady(),"missing mimic after the guaranteed chest");
    }

    private static boolean hasStars(ShotField shots) {
        return shots.bodyCueLayer.getChildren().stream().anyMatch(node ->
                node instanceof javafx.scene.image.ImageView image
                        && image.getImage()==PixelFxLayer.strip("status/stunned").image());
    }

    private static void verifyMimicReveal() throws Exception {
        app=FXGL.getAppCast();button("开始游戏");finishTransfer();move(KeyCode.D,60);press(KeyCode.E);finishTransfer();
        move(KeyCode.D,90);press(KeyCode.E);button(ChambyrinthApp.SKIP_TRAINING);finishTransfer();
        prepareMimic();
        var dormant=fixture("id","拟态箱");
        var chest=map().rooms().stream().filter(r->r.kind()==RoomKind.CHEST).findFirst().orElseThrow();
        enter(chest,position(dormant).add(0,30));
        tick(1);
        check(state("mimic")==null,"dormant mimic woke before being shot");
        check(Math.abs(((javafx.scene.image.ImageView)field(dormant,"sprite")).getTranslateX())==1,
                "dormant chest tell did not tremble");
        var shots=(ShotField)state("shots");
        var hitOwner=field(dormant,"entity");
        teleport(position(dormant).add(-48,-20));
        Point2D playerAt=feet();
        shots.fire(ShotSpec.plain(WeaponState.Profile.PISTOL),false,playerAt,playerAt,0,null);
        tick(20);
        var mimic=(MimicFight)state("mimic");
        check(mimic!=null && mimic.stunned(),"preemptive shot did not stun the mimic");
        check(hasStars(shots),"missing stars during reveal stun");
        check(mimic.rewardCoins()==16,"preemptive mimic did not double its coin drop");
        check(mimic.healthFill.getWidth()<24,"opening shot did not damage the revealed mimic");
        double before=mimic.healthFill.getWidth();
        shots.damageOwner(hitOwner,2,new Point2D(1,0));
        check(Math.abs((before-mimic.healthFill.getWidth())-72/MimicFight.healthForStage((int)state("stageNumber")))<.01,
                "stunned mimic did not take exposed damage");
        tick(70);
        check(mimic.stunned(),"mimic stun ended before 1.5 seconds");
        tick(30);
        check(!mimic.stunned(),"mimic stun lasted beyond 1.5 seconds");
        check(!hasStars(shots),"stars persisted after reveal stun");
        System.out.println("MIMIC REVEAL PASS tell, early-shot stun, exposed damage, doubled reward");
    }

    private static void run() throws Exception {
        if (Boolean.getBoolean("play.horizontalBridge")) { verifyHorizontalBridge(); return; }
        if (Boolean.getBoolean("play.footprints")) { verifyGroundClearance(); return; }
        if (Boolean.getBoolean("play.potionExchange")) { verifyPotionExchange(); return; }
        if (Boolean.getBoolean("play.enemyPassage")) { verifyEnemyPassage(); return; }
        if (Boolean.getBoolean("play.developerCommands")) { verifyDeveloperCommands(); return; }
        if (Boolean.getBoolean("play.mimicReveal")) { verifyMimicReveal(); return; }
        app=FXGL.getAppCast();button("开始游戏");finishTransfer();move(KeyCode.D,60);press(KeyCode.E);finishTransfer();
        move(KeyCode.D,90);press(KeyCode.E);button(ChambyrinthApp.SKIP_TRAINING);finishTransfer();
        prepareMimic();
        var dormant=fixture("id","拟态箱");
        var mimicSite=position(dormant);
        var chest=map().rooms().stream().filter(r->r.kind()==RoomKind.CHEST).findFirst().orElseThrow();
        System.out.println("MIMIC seed="+map().seed());
        enter(chest,mimicSite.add(0,30));
        var prompt=(Label)field(dormant,"prompt");
        var captions=(javafx.scene.Group)prompt.getParent();
        check(captions.getChildren().stream().anyMatch(node -> node instanceof Label label
                && label.getText().equals("普通宝箱")), "dormant mimic caption revealed its identity");
        check(prompt.getText().equals("按E交互") && field(dormant,"description").equals("打开箱盖，查看里面的物品。"),
                "dormant mimic should use ordinary chest interaction text");
        check(state("mimic")==null,"approaching the disguised chest woke it early");
        press(KeyCode.E);
        var mimic=(MimicFight)state("mimic");check(mimic!=null,"E did not start mimic");
        check(Math.abs(mimic.healthFill.getWidth()-24)<.01,"mimic health bar missing at full health");
        teleport(mimic.feet());killTargets();
        check(mimic.healthFill.getWidth()==0,"mimic health bar did not follow damage");
        tick(1);
        check(state("mimic")==null,"mimic still alive");inspect("mimic","清房宝箱",chest);
        var normal=map().rooms().stream().filter(r->r.kind()==RoomKind.COMBAT).findFirst().orElseThrow();
        enter(normal,center(normal));clearRoom();inspect("normal","清房宝箱",normal);
        if (Boolean.getBoolean("play.chestOnly")) return;
        verifyEliteFloor(3,3);
        verifyEliteFloor(4,2);
        verifyEliteFloor(5,1);
        var boss=map().room(map().exitId());
        enter(boss,center(boss).add(48,32));check(state("boss")!=null,"boss inactive");
        if (state("bossIntroduction") != null) press(KeyCode.SPACE);
        for(int i=0;i<150 && !(boolean)state("bossDefeated");i++){killTargets();tick(1);}
        check((boolean)state("bossDefeated"),"boss alive");
        inspect("boss","首领宝箱",boss);
    }
    public static void main(String[] args) {
        PlaythroughPreferences.isolate();
        var driver=new Thread(()->{
            try {
                for(int i=0;i<80;i++){
                    Thread.sleep(200);var ready=new FutureTask<Boolean>(()->getPrimaryStage().getScene().getRoot()
                            .lookupAll(".button").stream().map(Button.class::cast).anyMatch(b->b.getText().equals("开始游戏")));
                    try{Platform.runLater(ready);if(ready.get(2,TimeUnit.SECONDS))break;}catch(Exception ignored){}
                }
                var result=new FutureTask<Void>(()->{run();return null;});
                Platform.runLater(result);result.get(90,TimeUnit.SECONDS);
                Platform.runLater(()->FXGL.getGameController().exit());
            }catch(Throwable failure){failure.printStackTrace();System.exit(1);}
        });
        driver.setDaemon(true);driver.start();GameApplication.launch(ChambyrinthApp.class,args);
    }
}
