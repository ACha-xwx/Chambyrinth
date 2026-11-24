package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.RoomNode;
import com.almasb.fxgl.dsl.FXGL;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.util.Duration;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.Predicate;
import static com.chambyrinth.GrassPlaythrough.*;
import static com.almasb.fxgl.dsl.FXGL.getPrimaryStage;

/** Optional headed regression. All movement/doors/menus use their normal inputs.
 * Wave enemies and Boss layers receive injected hit damage at their registered hurtboxes. */
public final class CampaignPlaythrough {
    private static final boolean REAL = Boolean.getBoolean("play.real");
    private static int cleared, injected;
    private static String capture(String base) {
        return REAL ? "campaign-live-"+System.getProperty("demo.seed","default")+"-"+base : "campaign-"+base;
    }
    private static Object state(String fieldName) throws Exception { return field(app,fieldName); }
    private static Point2D feet() throws Exception {
        return new Point2D((double)state("playerX"),(double)state("playerY"));
    }
    private static List<Button> buttons() {
        var root=getPrimaryStage().getScene().getRoot();
        root.applyCss();root.layout();
        return root.lookupAll(".button").stream().filter(n->n.isVisible() && !n.isDisabled()).map(n->(Button)n).toList();
    }
    private static Button named(Predicate<String> match) {
        return buttons().stream().filter(b->match.test(b.getText())).findFirst().orElseThrow(
                ()->new AssertionError("missing button, available "+buttons().stream().map(Button::getText).toList()));
    }
    private static void awaitAnimation(int millis) {
        Object eventLoop=new Object();
        var timer=new PauseTransition(Duration.millis(millis));
        timer.setOnFinished(event->Platform.exitNestedEventLoop(eventLoop,null));
        timer.play();
        Platform.enterNestedEventLoop(eventLoop);
    }

    private static void workshop(boolean initial) throws Exception {
        check((boolean)state("workshop"),"expected workshop");
        var economy=(RunEconomy)state("economy");
        int stage=(int)state("stageNumber");
        if(initial) {
            move(KeyCode.D,17);
            press(KeyCode.E);
            var machine=(SlotMachine)state("machine");
            var weapons=(WeaponState)state("weapons");
            int before=(int)state("tickets");
            while(machine.prizes().isEmpty() && machine.spins()<before) {
                named("投入 1 张券"::equals).fire();
                awaitAnimation(1200);
            }
            check(!machine.prizes().isEmpty(),"starter machine did not award a mod");
            System.out.println("WORKSHOP BUTTONS "+buttons().stream().map(Button::getText).toList());
            var install=named("安装"::equals);
            install.fire();
            check(Arrays.stream(WeaponMod.Slot.values()).anyMatch(s->weapons.installed(s)!=null)
                    && ((int)state("tickets"))==before-machine.spins(),"installation or spend");
            if(state("mode")==RunMode.INTERACTION)esc();
        }
        move(KeyCode.D,90);press(KeyCode.E);
        if(!initial) {
            named("选择能力"::equals).fire();
            named("领取"::equals).fire();
            check(!economy.passivePending(stage),"passive still pending");
            press(KeyCode.E);
        }
        finishTransfer();
        check(state("gameMap")!=null,"workshop exit");
    }

    private record Cell(int x,int y) {}
    private static boolean standable(Cell c,List<SolidBounds> walls) {
        for(var b:walls) if(c.x+13>b.x() && c.x-13<b.x()+b.width() && c.y+13>b.y() && c.y-13<b.y()+b.height()) return false;
        return true;
    }
    // A short navigation search for each traversed doorway. Only reads solid geometry.
    private static List<Cell> path(Cell from,Cell goal,List<SolidBounds> walls,int tolerance) {
        int minX=Math.min(from.x,goal.x)-128,maxX=Math.max(from.x,goal.x)+128;
        int minY=Math.min(from.y,goal.y)-128,maxY=Math.max(from.y,goal.y)+128;
        var local=walls.stream().filter(b->b.x()+b.width()>=minX-12&&b.y()+b.height()>=minY-12
                && b.x()<=maxX+12 && b.y()<=maxY+12).toList();
        Queue<Cell> open=new ArrayDeque<>();
        Map<Cell,Cell> before=new HashMap<>();
        before.put(from,from); open.add(from);
        while(!open.isEmpty()) {
            Cell c=open.remove();
            if(Math.hypot(c.x-goal.x,c.y-goal.y)<=tolerance) {
                var steps=new ArrayList<Cell>();
                while(!c.equals(from)) {steps.add(c);c=before.get(c);}
                Collections.reverse(steps);return steps;
            }
            for(var n:List.of(new Cell(c.x+8,c.y),new Cell(c.x-8,c.y),new Cell(c.x,c.y+8),new Cell(c.x,c.y-8))) {
                if(n.x<minX||n.x>maxX||n.y<minY||n.y>maxY||before.containsKey(n)||!standable(n,local)) continue;
                before.put(n,c);open.add(n);
            }
        }
        throw new AssertionError("No path "+from+" -> "+goal);
    }
    private static void settleFight() throws Exception {
        var battle=(GrassBattle)state("battle");
        var shots=(ShotField)state("shots");
        boolean active=battle.locked();
        var encounter=(SlimeBattle)state("boss");
        var intro=(SlimeIntroduction)state("bossIntroduction");
        if(intro!=null) {
            check(!encounter.active() && !((BattleDoors)state("battleDoors")).bars.isEmpty(),"entrance must lock before AI starts");
            var music=(MeadowMusic)state("meadowMusic");
            check(field(music,"boss")!=null,"boss track missing at doorway");
            awaitAnimation(600);
            snapshot(capture("boss-introduction"));
            var origin=feet();
            move(KeyCode.W,5);
            check(feet().equals(origin),"player moved during title");
            var escape=app.getClass().getDeclaredMethod("handleEscape");
            escape.setAccessible(true);
            escape.invoke(app);
            check(state("mode")==RunMode.PAUSED,"intro cannot pause");
            awaitAnimation(3600);
            check(state("bossIntroduction")==intro && !encounter.active(),"intro advanced during pause");
            button("继续游戏");
            press(KeyCode.SPACE);
            check(state("bossIntroduction")==null && encounter.active(),"skip did not engage the waiting boss");
        }
        boolean boss=encounter!=null && encounter.active();
        if(!active && !boss) return;
        if(boss) snapshot(capture("boss"));
        if(REAL) {
            CampaignLiveCombat.fight(app,battle,boss);
            cleared++;
            return;
        }
        for(int tickNo=0;tickNo<1500;tickNo++) {
            var targets=(List<?>)field(shots,"targets");
            for(var target:List.copyOf(targets)) {
                shots.damageOwner(field(target,"owner"),999);
                injected++;
            }
            tick(1);
            if(!battle.locked() && (!boss || (boolean)state("bossDefeated"))) {
                if (boss) {
                    var music = (MeadowMusic)state("meadowMusic");
                    check(field(music,"boss")==null && field(music,"meadow")==null,
                            "defeated boss must leave the arena silent");
                    music.update(true,false,RunMode.PLAYING,
                            com.almasb.fxgl.dsl.FXGL.getSettings().globalMusicVolumeProperty());
                    check(field(music,"meadow")==null,"meadow restarted before leaving the boss floor");
                }
                cleared++;
                return;
            }
        }
        throw new AssertionError("Encounter failed to clear: "+battle.status());
    }
    @SuppressWarnings("unchecked")
    private static void go(int x,int y,int tolerance) throws Exception {
        for(int i=0;i<12;i++) {
            var f=feet();
            if(f.distance(x,y)<=tolerance) return;
            var from=new Cell((int)Math.round(f.getX()),(int)Math.round(f.getY()));
            var walls=(List<SolidBounds>)state("solidBounds");
            var route=path(from,new Cell(x,y),walls,tolerance-1);
            boolean rebuild=false;
            for(var c:route) {
                var prev=feet();
                var dir=c.x>prev.getX()+1?KeyCode.D:c.x<prev.getX()-1?KeyCode.A:c.y>prev.getY()?KeyCode.S:KeyCode.W;
                move(dir,2);
                var encounter=(SlimeBattle)state("boss");
                if(((GrassBattle)state("battle")).locked() || state("bossIntroduction")!=null || encounter!=null && encounter.active()) {
                    settleFight();rebuild=true;break;
                }
                if(feet().distance(c.x,c.y)>1) {
                    if(i>=8) System.out.println("TRAVEL "+i+" from="+prev+" target="+c+" after="+feet());
                    rebuild=true;break;
                }
            }
            if(!rebuild && feet().distance(x,y)<=tolerance) return;
        }
        throw new AssertionError("Could not walk to "+x+","+y+" from "+feet());
    }

    private static List<Integer> route(GameMap map,int from,int to) {
        var open=new ArrayDeque<Integer>();open.add(from);
        var via=new HashMap<Integer,Integer>();via.put(from,from);
        while(!open.isEmpty()) {
            int at=open.remove();
            if(at==to) break;
            for(int n:map.adjacency().get(at)) if(!via.containsKey(n)){via.put(n,at);open.add(n);}
        }
        var path=new ArrayList<Integer>();for(int n=to;n!=from;n=via.get(n))path.add(n);
        Collections.reverse(path);return path;
    }
    private static void visitFloor(int stage) throws Exception {
        var map=(GameMap)state("gameMap");
        int before=cleared;
        if(stage==5) {
            var encounter=(SlimeBattle)state("boss");
            check(encounter!=null && !encounter.active() && !((javafx.scene.Node)state("bossHud")).isVisible(),"boss must be waiting");
            press(KeyCode.Z);
            check(!encounter.finished() && field(state("meadowMusic"),"boss")==null,"outside clear engaged or killed boss");
        }
        for(int id:route(map,map.entranceId(),map.exitId())) {
            RoomNode room=map.room(id);
            go(room.centerX()*16,room.centerY()*16,48);
            check((int)state("currentRoomId")==id,"incorrect room after doorway");
        }
        RoomNode exit=map.room(map.exitId());
        if(stage==5) {
            check((boolean)state("bossDefeated"),"boss did not unlock exit");
            check(field(state("meadowMusic"),"boss")==null && field(state("meadowMusic"),"meadow")==null,"victory should leave boss arena silent");
            go(exit.centerX()*16+48,exit.centerY()*16+32,28);
            press(KeyCode.E);
            named("返回"::equals).fire();
            check(((int)state("chestsTaken"))>0,"boss chest");
            press(KeyCode.F);
        }
        if (stage == 1 && Boolean.getBoolean("play.portalLayers")) {
            go(exit.centerX()*16-48,exit.centerY()*16,5);
            snapshot("portal-beside");
            go(exit.centerX()*16,exit.centerY()*16-16,5);
            snapshot("portal-overlap");
        }
        go(exit.centerX()*16,exit.centerY()*16,16);
        int ticketsBefore = (int)state("tickets");
        boolean captureTransfer = stage==1 && Boolean.getBoolean("play.captureTransfer");
        var vitals = (PlayerVitals)state("vitals");
        if (captureTransfer) {
            vitals.shield = vitals.maxShield;
            check(vitals.hit(1), "damage before transfer");
        }
        press(KeyCode.E);named("确认传送"::equals).fire();
        if (captureTransfer) {
            tick(10);
            check(state("gameMap")==map,"destination loaded before screen was covered");
            snapshot("floor-transfer-departure");
            tick(11);
            check(state("gameMap")!=map,"destination failed to load behind screen");
            check(state("mode")==RunMode.TRANSFER,"control returned behind transition");
            snapshot("floor-transfer-destination");
            tick(23);
            snapshot("floor-transfer-arrival");
        }
        finishTransfer();
        if (captureTransfer) check(vitals.shield==vitals.maxShield-1,"floor transfer restored shield");
        check((int)state("tickets")==ticketsBefore+1,"exit reward was not granted exactly once");
        check(cleared>before,"route had no combat");
        System.out.println("CAMPAIGN FLOOR "+stage+" passed ("+(cleared-before)+" encounters, seed="+map.seed()+")");
    }
    private static void claimFirstReward(int stage) throws Exception {
        var fixtures=(List<?>)state("interactables");
        int roomId=(int)state("currentRoomId");
        var chest=fixtures.stream().filter(item->{
            try {return field(item,"title").equals("清房宝箱");}
            catch(Exception ex) {throw new RuntimeException(ex);}
        }).findFirst().orElseThrow();
        go((int)(double)field(chest,"x"),(int)(double)field(chest,"y"),58);
        press(KeyCode.E);
        var run=(RunEconomy)state("economy");
        var loot=run.chest(stage,roomId,RunEconomy.ChestKind.NORMAL);
        check(loot.part==null && loot.opened && loot.coins>=3,"ordinary room must award a supply chest");
        snapshot("first-room-supply");
        named("返回"::equals).fire();
    }

    private static void verifyCampaign() throws Exception {
        app=FXGL.getAppCast();
        button("开始游戏");move(KeyCode.D,60);press(KeyCode.E);finishTransfer();
        if(Boolean.getBoolean("play.firstReward")) {
            move(KeyCode.D,90);press(KeyCode.E);finishTransfer();
            var map=(GameMap)state("gameMap");
            var start=map.room(map.entranceId());
            var next=map.room(map.adjacency().get(start.id()).getFirst());
            KeyCode direction=next.gridX()>start.gridX()?KeyCode.D:next.gridX()<start.gridX()?KeyCode.A:
                    next.gridY()>start.gridY()?KeyCode.S:KeyCode.W;
            var battle=(GrassBattle)state("battle");
            for(int step=0;step<200 && !battle.locked();step++) move(direction,1);
            check(battle.locked(),"could not enter first fight");
            settleFight();
            claimFirstReward(1);
            System.out.println("FIRST REWARD PASS stage=1-1 normal supply chest, injected="+injected);
            return;
        }
        if(Boolean.getBoolean("play.bossIntro")) {
            esc();button("开发者选项");button("1-5");
            visitFloor(5);
            System.out.println("BOSS INTRO PASS: waiting, doorway, music, pause, resume, skip, victory, meadow");
            return;
        }
        if(Boolean.getBoolean("play.workshopLines")) {
            verifyLineAwards();
            return;
        }
        workshop(true);
        for(int stage=1;stage<=5;stage++) {
            if(stage==3||stage==5) workshop(false);
            check((int)state("stageNumber")==stage,"wrong floor");
            visitFloor(stage);
        }
        check(getPrimaryStage().getScene().getRoot().lookupAll(".label").stream()
                .map(n->((Label)n).getText()).anyMatch("草坪通关"::equals),"settlement missing");
        snapshot(capture("victory"));button("返回标题");
        named("开始游戏"::equals);
        System.out.println("CAMPAIGN PASS all five stages with "+cleared+" cleared encounters and "+injected+" injected damage callbacks");
    }
    private static void choosePrize(WeaponMod mod,String action) {
        var root=getPrimaryStage().getScene().getRoot();
        root.lookupAll("#prize-"+mod.name()).stream().findFirst().orElseThrow().lookupAll(".button")
                .stream().map(Button.class::cast)
                .filter(b->action.equals(b.getText()) && !b.isDisabled()).findFirst().orElseThrow().fire();
    }
    /** Use seed 521 for three natural lines on the first spin. Two floor rewards fund the fourth later. */
    private static void verifyLineAwards() throws Exception {
        move(KeyCode.D,17);press(KeyCode.E);
        var machine=(SlotMachine)state("machine");
        var weapons=(WeaponState)state("weapons");
        named("投入 1 张券"::equals).fire();
        awaitAnimation(1200);
        var three=machine.prizes();
        check(three.size()==3 && ((int)state("tickets"))==2,"three-line draw");
        check(three.stream().map(SlotMachine.Prize::mod).distinct().count()==3,"duplicate prize cards");
        snapshot("workshop-three-lines");
        var prizesTab=named(text->text.startsWith("中奖配件"));
        named("我的配件"::equals).fire();
        check(getPrimaryStage().getScene().getRoot().lookup("#equipped-SPLITTER")==null,
                "unowned prize incorrectly listed as installed");
        named(text->text.startsWith("中奖配件")).fire();
        check(prizesTab.isVisible(),"prize tab disappeared after inventory view");
        var first=three.get(1).mod();
        var replacement=three.get(2).mod();
        check(first.slot==replacement.slot,"fixture must cover same-slot replacement");
        choosePrize(first,"安装");
        check(weapons.installed(first.slot)==first,"initial prize installation");
        named("我的配件"::equals).fire();
        check(getPrimaryStage().getScene().getRoot().lookup("#equipped-"+first.name())!=null,
                "installed mod missing from machine inventory");
        snapshot("workshop-inventory-installed");
        named(text->text.startsWith("中奖配件")).fire();
        var remaining=machine.prizes();
        esc();press(KeyCode.E);
        check(machine.prizes().equals(remaining) && remaining.size()==2,"pending awards on reopen");
        snapshot("workshop-reopened-lines");
        choosePrize(replacement,"替换");
        check(weapons.installed(first.slot)==replacement && weapons.reserveMods().contains(first),
                "replacement must move old mod to reserve");
        named("我的配件"::equals).fire();
        check(getPrimaryStage().getScene().getRoot().lookup("#reserve-"+first.name())!=null,
                "replaced mod missing from reserve inventory");
        snapshot("workshop-inventory-reserve");
        named("重新安装"::equals).fire();
        check(weapons.installed(first.slot)==first && weapons.reserveMods().contains(replacement),
                "reinstalling a stored mod must preserve the displaced mod");
        snapshot("workshop-inventory-restored");
        named(text->text.startsWith("中奖配件")).fire();
        named("放弃"::equals).fire();
        check(machine.prizes().isEmpty(),"resolve lines");
        esc();move(KeyCode.D,90);press(KeyCode.E);finishTransfer();
        visitFloor(1);visitFloor(2);
        check((int)state("tickets")==4,"two floor-exit tickets");
        move(KeyCode.D,17);press(KeyCode.E);
        var second=(SlotMachine)state("machine");
        for(int i=1;i<=4;i++) {
            named("投入 1 张券"::equals).fire();
            awaitAnimation(1200);
            check(second.spins()==i && (int)state("tickets")==4-i,"spend on spin "+i);
        }
        snapshot("workshop-fourth-spin");
        System.out.println("WORKSHOP LINES PASS three awards, install, replace, discard, reopen, four paid spins");
    }
    public static void main(String[] args) {
        PlaythroughPreferences.isolate();
        if (Boolean.getBoolean("play.workshopLines")) System.setProperty("demo.seed","968");
        Thread run=new Thread(()->{
            try {
                boolean ready=false;
                for(int i=0;i<80 && !ready;i++) {
                    Thread.sleep(200);
                    var title=new FutureTask<Boolean>(()->buttons().stream().anyMatch(b->b.getText().equals("开始游戏")));
                    try{Platform.runLater(title);ready=title.get(2,TimeUnit.SECONDS);}catch(Exception ignored){}
                }
                check(ready,"title did not appear");
                var test=new FutureTask<Void>(()->{verifyCampaign();return null;});
                Platform.runLater(test);
                test.get(180,TimeUnit.SECONDS);
                Platform.runLater(() -> FXGL.getGameController().exit());
            } catch(Throwable failure) {failure.printStackTrace();System.exit(1);}
        });
        run.setDaemon(true);run.start();
        com.almasb.fxgl.app.GameApplication.launch(ChambyrinthApp.class,args);
    }
}
