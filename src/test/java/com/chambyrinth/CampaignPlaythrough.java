package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.DoorSide;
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
        snapshot(capture("workshop-"+stage));
        if (Boolean.getBoolean("play.riverPapers")) {
            press(KeyCode.J);
            check(state("mode")==RunMode.INTERACTION,"missing smith replay");
            if (initial) {
                press(KeyCode.E);
                button("上一页");
                esc();
            } else {
                for (var beat:MillStory.workshop(stage,true)) {
                    snapshot(capture("master-"+stage+"-"+beat.picture()));
                    press(KeyCode.E);
                }
                check(economy.passivePending(stage),"lesson claimed ability");
                named("领取"::equals);
                esc();
            }
            check(state("mode")==RunMode.PLAYING,"master did not return control");
        }
        if (!initial && stage==4) {
            int tickets = app.tickets;
            move(KeyCode.D,17);
            press(KeyCode.E);
            named("投入 1 张券"::equals).fire();
            awaitAnimation(1200);
            check(app.machine.spins()==1 && app.tickets==tickets-1,"post-trial workbench refused the voucher");
            snapshot(capture("trial-workshop-spin"));
            esc();
        }
        if(initial) {
            move(KeyCode.D,17);
            press(KeyCode.E);
            snapshot(capture("slot-machine"));
            var machine=(SlotMachine)state("machine");
            var weapons=(WeaponState)state("weapons");
            int before=(int)state("tickets");
            while(machine.prizes().isEmpty() && machine.spins()<before) {
                named("投入 1 张券"::equals).fire();
                awaitAnimation(1200);
            }
            check(!machine.prizes().isEmpty(),"starter machine did not award a mod");
            System.out.println("WORKSHOP BUTTONS "+buttons().stream().map(Button::getText).toList());
            var install=named(text -> text.equals("安装") || text.endsWith("安装"));
            install.fire();
            check(Arrays.stream(WeaponMod.Slot.values()).anyMatch(s->weapons.installed(s)!=null)
                    && ((int)state("tickets"))==before-machine.spins(),"installation or spend");
            if(state("mode")==RunMode.INTERACTION)esc();
        }
        move(KeyCode.D,90);press(KeyCode.E);
        if(initial) button(ChambyrinthApp.SKIP_TRAINING);
        else {
            named("选择能力"::equals).fire();
            snapshot(capture("abilities-"+stage));
            named("领取"::equals).fire();
            check(!economy.passivePending(stage),"passive still pending");
            press(KeyCode.E);
        }
        finishTransfer();
        check(state("gameMap")!=null,"workshop exit");
    }

    private record Cell(int x,int y) {}
    private static boolean standable(Cell c,List<SolidBounds> walls,boolean tight) {
        // Prefer wide lanes, but don't mistake the old 26x26 safety margin for the player's feet.
        SolidBounds feet = tight ? ChambyrinthApp.playerFootprint(c.x, c.y) : new SolidBounds(c.x-13,c.y-13,26,26);
        for (var b : walls) if (feet.overlaps(b)) return false;
        return true;
    }
    private static List<Cell> path(Cell from,Cell goal,List<SolidBounds> walls,MeadowFerry ferry,int tolerance) {
        var route = path(from,goal,walls,ferry,tolerance,8);
        if (route == null) route = path(from,goal,walls,ferry,tolerance,4);
        if (route == null) throw new AssertionError("No path "+from+" -> "+goal);
        return route;
    }
    private static List<Cell> path(Cell from,Cell goal,List<SolidBounds> walls,MeadowFerry ferry,int tolerance,int stride) {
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
            for(var n:List.of(new Cell(c.x+stride,c.y),new Cell(c.x-stride,c.y),new Cell(c.x,c.y+stride),new Cell(c.x,c.y-stride))) {
                if(n.x<minX||n.x>maxX||n.y<minY||n.y>maxY||before.containsKey(n)||!standable(n,local,stride==4)) continue;
                if (ferry!=null && ferry.blocks(n.x,n.y)) continue;
                before.put(n,c);open.add(n);
            }
        }
        return null;
    }
    private static void settleFight() throws Exception {
        var battle=(GrassBattle)state("battle");
        var shots=(ShotField)state("shots");
        boolean active=battle.locked();
        var encounter=(BossBattle)state("boss");
        var intro=(SlimeIntroduction)state("bossIntroduction");
        if(intro!=null) {
            if (encounter instanceof DealerBattle) {
                check(state("mode")==RunMode.INTERACTION && activeDialogue()!=null, "missing spirit challenge");
                check(!encounter.active() && !((BattleDoors)state("battleDoors")).bars.isEmpty(),"fight during challenge");
                revealDialogueLine();
                check(activeDialogue().currentText().contains(DealerBattle.NAME), "spirit did not introduce dealer");
                snapshot(capture("dealer-challenge"));
                if (Boolean.getBoolean("play.skipTrial")) esc(); else finishDialogue(null);
                check(state("mode")==RunMode.PLAYING && !encounter.active(), "challenge bypassed the introduction");
            }
            check(!encounter.active() && !((BattleDoors)state("battleDoors")).bars.isEmpty(),"entrance must lock before AI starts");
            var music=(GameMusic)state("music");
            check(field(music,"boss")!=null,"boss track missing at doorway");
            awaitAnimation(600);
            snapshot(capture(encounter instanceof DealerBattle ? "dealer-introduction" : "boss-introduction"));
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
        if (boss && encounter instanceof DealerBattle) {
            check(!((List<?>)field(app.stages,"trialLights")).isEmpty(),"trial started without blue lamps");
            app.overlays.showExitPortal();
            check(state("mode")==RunMode.PLAYING && app.interactables.stream().noneMatch(f ->
                    f.id().equals("传送门") || f.id().equals("slot-spirit")),"trial exit opened before victory");
            tick(90);
            snapshot(capture("dealer-arena"));
        } else if (boss) snapshot(capture(encounter instanceof MillBattle ? "mill" : "boss"));
        if(REAL || boss && encounter instanceof MillBattle && Boolean.getBoolean("play.millLive")) {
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
                if (boss && encounter instanceof SlimeBattle) {
                    var music = (GameMusic)state("music");
                    check(field(music,"boss")==null && field(music,"meadow")==null,
                            "defeated boss must leave the arena silent");
                    music.update(GameMusic.Location.GRASS,false,RunMode.PLAYING,
                            com.almasb.fxgl.dsl.FXGL.getSettings().globalMusicVolumeProperty());
                    check(field(music,"meadow")==null,"meadow restarted before leaving the boss floor");
                }
                cleared++;
                return;
            }
        }
        throw new AssertionError("Encounter failed to clear: enemies="+battle.enemyFeet().size());
    }
    @SuppressWarnings("unchecked")
    static void go(int x,int y,int tolerance) throws Exception {
        for(int i=0;i<12;i++) {
            var f=feet();
            if(f.distance(x,y)<=tolerance) return;
            var from=new Cell((int)Math.round(f.getX()),(int)Math.round(f.getY()));
            var walls=(List<SolidBounds>)state("solidBounds");
            var ferry=(MeadowFerry)((Map<?,?>)state("studyFerries")).get(state("currentRoomId"));
            var route=path(from,new Cell(x,y),walls,ferry,tolerance-1);
            boolean rebuild=false;
            for(var c:route) {
                var prev=feet();
                var dir=c.x>prev.getX()+1?KeyCode.D:c.x<prev.getX()-1?KeyCode.A:c.y>prev.getY()?KeyCode.S:KeyCode.W;
                // WalkMotion accelerates after a turn. Follow the cell instead of assuming two
                // key frames always travel exactly eight pixels.
                FXGL.getInput().mockKeyPress(dir);
                for (int frame=0;frame<48 && feet().distance(c.x,c.y)>1;frame++) {
                    FXGL.getInput().update(1./240);
                    app.onUpdate(1./240);
                    if (((GrassBattle)state("battle")).locked() || state("bossIntroduction")!=null) break;
                }
                FXGL.getInput().mockKeyRelease(dir);
                var encounter=(BossBattle)state("boss");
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
    private static void visitScrap(MillStory.Paper paper) throws Exception {
        for (var f : (List<?>)state("interactables")) {
            if (field(f,"paper")!=paper) continue;
            go((int)(double)field(f,"x"),(int)(double)field(f,"y"),18);
            press(KeyCode.E);
            if (paper == MillStory.Paper.FERRY) {
                button("敲三下");button("再敲三下");
                check(((MillStory)state("story")).answeredKnock,"missing answer to the oar");
            }
            snapshot(capture("paper-"+paper));
            button("收好");
            check(((MillStory)state("story")).papers().contains(paper),"paper missing from journal");
            return;
        }
        throw new AssertionError("No interaction for "+paper);
    }
    private static void visitFloor(int stage) throws Exception {
        var map=(GameMap)state("gameMap");
        int before=cleared;
        if (Boolean.getBoolean("play.authoredMeadow")) {
            var authored = map.rooms().stream().filter(room -> MeadowStudyLayout.forRoom(room)!=null).toList();
            check(!authored.isEmpty(),"normal start must select handcrafted rooms on floor "+stage);
            var installed = (List<?>)state("studyRooms");
            check(installed.size()==authored.size(),"handcrafted room props must load on floor "+stage);
            System.out.println("AUTHORED FLOOR "+stage+" "+authored.stream().map(room -> room.template().id()).toList());
        }
        if(stage==3 || stage==4 || stage==5) {
            var encounter=(BossBattle)state("boss");
            check(encounter!=null && !encounter.active() && !((javafx.scene.Node)state("bossHud")).isVisible(),"boss must be waiting");
            press(KeyCode.Z);
            check(!encounter.finished() && field(state("music"),"boss")==null,"outside clear engaged or killed boss");
        }
        for(int id:route(map,map.entranceId(),map.exitId())) {
            RoomNode room=map.room(id);
            var previous=map.room((int)state("currentRoomId"));
            if ((stage==3 || stage==5) && previous.id()==map.entranceId() && Boolean.getBoolean("play.riverPapers")) {
                go((room.centerX()+previous.centerX())*8,(room.centerY()+previous.centerY())*8,8);
                snapshot(capture("road-"+stage));
            }
            var previousLayout=MeadowStudyLayout.forRoom(previous);
            if (previousLayout!=null && previousLayout.hasBoat()) {
                var exitSide=direction(previous,room);
                var ferry=boat(previous);
                int exitBank=localBank(ferry,exitSide);
                if (ferry.local(feet().getX(),feet().getY()).getY()*exitBank<0)
                    crossAuthoredFerry(previous,previousLayout,exitBank);
            }
            var layout=MeadowStudyLayout.forRoom(room);
            var center=new Point2D(room.centerX()*16,room.centerY()*16);
            if (layout!=null && layout.hasBoat()) {
                var entry=direction(room,previous);
                var target=center.add(entry.dx()*(room.template().widthTiles()*8+32),
                        entry.dy()*(room.template().heightTiles()*8+32));
                go((int)target.getX(),(int)target.getY(),8);
                for (int step=0;step<80 && (int)state("currentRoomId")!=id;step++)
                    move(towards(entry.opposite()),1);
                check((int)state("currentRoomId")==id,"entered the selected ferry room");
                var ferry=boat(room);
                var options=(DeveloperOptions)state("developer");
                boolean previousDamageSetting=options.ignoreDamage;
                try {
                    if (!REAL) options.ignoreDamage=true;
                    crossAuthoredFerry(room,layout,-localBank(ferry,entry));
                    settleFight();
                } finally {
                    options.ignoreDamage=previousDamageSetting;
                }
            } else go((int)center.getX(),(int)center.getY(),48);
            check((int)state("currentRoomId")==id,"incorrect room after doorway");
            if (Boolean.getBoolean("play.riverPapers")) {
                if (layout==MeadowStudyLayout.MUSHROOM_GARDEN || layout==MeadowStudyLayout.THRESHING_YARD) {
                    press(KeyCode.J);
                    button("道具图鉴");
                    button(layout.title);
                    snapshot(capture("room-guide-"+stage+"-"+layout.name()));
                    esc();esc();
                }
                if (layout==MeadowStudyLayout.THRESHING_YARD) {
                    go((int)center.getX()-96,(int)center.getY()-57,10);
                    press(KeyCode.E);button("关闭");
                }
                if (stage==2 && id==map.exitId()) visitScrap(MillStory.Paper.TAG);
                if (stage==3 && id==MillStory.ferryRoom(map).id()) visitScrap(MillStory.Paper.FERRY);
            }
        }
        RoomNode exit=map.room(map.exitId());
        if(stage==3 || stage==4 || stage==5) {
            check((boolean)state("bossDefeated"),"boss did not unlock exit");
            check(field(state("music"),"boss")==null && (field(state("music"),"meadow")==null)==(stage==5),
                    "only the final boss should leave the arena silent");
            if (stage==3) {
                check(((List<?>)field(app.stages,"trialLights")).isEmpty(),"trial lamps did not change after victory");
                check(app.activeFloor.contains("试炼通过"),"trial title not updated");
            }
            if (stage==3 && Boolean.getBoolean("play.restoreTrial")) {
                var saved = app.saves.store.loadRun().orElseThrow();
                check(saved.bossDefeated() && saved.stageNumber()==3,"trial checkpoint was not committed");
                app.saves.resume(saved);
                tick(2);
                check(app.boss==null && app.bossDefeated && activeDialogue()==null,"trial restarted after victory");
                for (String id : List.of("slot-spirit","传送门","首领宝箱"))
                    check(app.interactables.stream().filter(f -> id.equals(f.id())).count()==1,"restored "+id);
                check(((List<?>)field(app.stages,"trialLights")).isEmpty(),"unlit route after restore");
                snapshot(capture("trial-restored"));
                System.out.println("TRIAL RESTORE PASS: no rechallenge, one spirit, portal and chest");
            }
            if (stage==3 && Boolean.getBoolean("play.riverPapers")) {
                go(exit.centerX()*16 - 68, exit.centerY()*16 + 28, 16);
                awaitAnimation(950);
                snapshot(capture("slot-spirit-exit"));
                press(KeyCode.E);
                check(state("mode")==RunMode.INTERACTION,"slot spirit dialogue did not open");
                revealDialogueLine();
                snapshot(capture("slot-spirit-dialogue"));
                finishDialogue(null);
                check(state("mode")==RunMode.PLAYING,"slot spirit dialogue did not close");
            }
            if (stage==4) {
                go(exit.centerX()*16-84,exit.centerY()*16+36,16);
                snapshot(capture("mill-cleared"));
                press(KeyCode.E);
                button("收好");
                press(KeyCode.J);
                named(t -> t.startsWith("纸条")).fire();
                button("回到图鉴");
                button("出发");
                check(((MillStory)state("story")).papers().contains(MillStory.Paper.BRAKE),"lost the red knot");
            }
            if (stage==5) {
                go(exit.centerX()*16-84,exit.centerY()*16+36,16);
                snapshot(capture("lamp"));
                press(KeyCode.E);
                snapshot(capture("letter"));
                button("收好");
                var story=(MillStory)state("story");
                check(story.papers().contains(MillStory.Paper.LAST) && !story.shared,"letter must precede cellar");
            }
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
            vitals.setShield(vitals.maxShield());
            check(vitals.hit(1), "damage before transfer");
        }
        press(KeyCode.E);
        var crossing = ((MillStory)state("story")).crossing(stage);
        check(getPrimaryStage().getScene().getRoot().lookupAll(".label").stream()
                .map(n -> ((Label)n).getText()).anyMatch(crossing.words()::equals),"missing story at exit "+stage);
        snapshot(capture("milestone-"+stage));
        if (stage==5) {
            var fixtures=(List<?>)state("interactables");
            int entrances=0;
            for (var f:fixtures) {
                check(!field(f,"id").equals("传送门"),"final room must not spawn a portal");
                if (field(f,"id").equals("cellar")) entrances++;
            }
            check(entrances==1,"one staircase into the cellar");
            named("沿石阶下去"::equals).fire();
            check(state("floorTransfer")==null && state("mode")==RunMode.DEFEAT,"stairs go directly to the epilogue");
        } else named("确认传送"::equals).fire();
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
        if (stage!=5) finishTransfer();
        if (stage==3) {
            check((boolean)state("workshop") && (int)state("stageNumber")==4,"trial must lead to workshop");
            check(((List<?>)state("interactables")).stream().anyMatch(f ->
                    ((ChambyrinthApp.Fixture)f).id().equals("改枪老虎机")),"no workbench after trial");
        }
        if (captureTransfer) check(vitals.shield()==vitals.maxShield()-1,"floor transfer restored shield");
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
        int chestX=(int)(double)field(chest,"x"), chestY=(int)(double)field(chest,"y");
        var map=(GameMap)state("gameMap");
        var room=map.room(roomId);
        var layout=MeadowStudyLayout.forRoom(room);
        if (layout!=null && layout.hasBoat()) {
            var ferry=boat(room);
            int bank=ferry.local(chestX,chestY).getY()<0 ? -1 : 1;
            if (ferry.local(feet().getX(),feet().getY()).getY()*bank < -44)
                crossAuthoredFerry(room,layout,bank);
            walkOnBank(ferry,bank);
        }
        go(chestX,chestY,40);
        int before = (int)state("chestsTaken");
        press(KeyCode.E);
        check((int)state("chestsTaken")==before+1,"the player opened the room's chest");
        var run=(RunEconomy)state("economy");
        var loot=run.chest(stage,roomId,RunEconomy.ChestKind.NORMAL);
        check(loot.part==null && loot.opened && loot.coins>=3,"ordinary room must award a supply chest");
        snapshot("first-room-supply");
        named("返回"::equals).fire();
    }

    private static void verifyCampaign() throws Exception {
        app=FXGL.getAppCast();
        button("开始游戏");finishTransfer();snapshot(capture("house"));
        if (Boolean.getBoolean("play.riverPapers")) {
            var homeResident=state("resident");
            var residentView=(javafx.scene.image.ImageView)field(homeResident,"view");
            var art=(PixelArt)state("art");
            check(residentView.getImage()==art.aHeSheet,"the resident at home uses Ah He's walk cycle");
            var frame = residentView.getViewport();
            check(frame != null && frame.getWidth()==32 && frame.getHeight()==40
                    && frame.getMinX()>=0 && frame.getMinY()>=0
                    && frame.getMaxX()<=art.aHeSheet.getWidth() && frame.getMaxY()<=art.aHeSheet.getHeight()
                    && frame.getMinX()%32==0 && frame.getMinY()%40==0,
                    "Ah He's frame is aligned and inside the sprite sheet");
        }
        move(KeyCode.D,60);press(KeyCode.E);finishTransfer();
        String expectedRoom = System.getProperty("play.firstAuthoredRoom");
        if(Boolean.getBoolean("play.firstReward") || expectedRoom!=null) {
            move(KeyCode.D,90);press(KeyCode.E);button(ChambyrinthApp.SKIP_TRAINING);finishTransfer();
            var map=(GameMap)state("gameMap");
            var start=map.room(map.entranceId());
            var next=map.room(map.adjacency().get(start.id()).getFirst());
            KeyCode direction=next.gridX()>start.gridX()?KeyCode.D:next.gridX()<start.gridX()?KeyCode.A:
                    next.gridY()>start.gridY()?KeyCode.S:KeyCode.W;
            var battle=(GrassBattle)state("battle");
            for(int step=0;step<200 && !battle.locked();step++) move(direction,1);
            check(battle.locked(),"could not enter first fight");
            var layout = MeadowStudyLayout.forRoom(next);
            if (expectedRoom!=null) {
                check(layout!=null && layout.id.equals(expectedRoom),"normal start picked "+next.template().id());
                check(((List<?>)state("studyRooms")).stream().anyMatch(room -> {
                    try { return (int)field(room,"roomId")==next.id(); }
                    catch (Exception error) { throw new AssertionError(error); }
                }),"normal start did not install authored props");
                snapshot("first-authored-room-"+map.seed());
                if (layout.hasBoat()) crossAuthoredFerry(next,layout,-localBank(boat(next),direction(next,start)));
            }
            settleFight();
            claimFirstReward(1);
            if (expectedRoom!=null) {
                var exit = next.doors().entrySet().stream()
                        .filter(door -> door.getValue()!=start.id())
                        .min(Map.Entry.comparingByKey()).orElseThrow();
                var side = exit.getKey();
                if (layout.hasBoat()) {
                    var ferry=boat(next);
                    int exitBank=localBank(ferry,side);
                    if (ferry.local(feet().getX(),feet().getY()).getY()*exitBank<0)
                        crossAuthoredFerry(next,layout,exitBank);
                }
                int x = next.centerX()*16 + side.dx()*(next.template().widthTiles()*8+40);
                int y = next.centerY()*16 + side.dy()*(next.template().heightTiles()*8+40);
                go(x,y,8);
                for(int step=0;step<150 && (int)state("currentRoomId")==next.id();step++) move(towards(side),1);
                check((int)state("currentRoomId")==exit.getValue(),"left the authored room through its next door");
                System.out.println("NORMAL ROOM PASS seed="+map.seed()+" room="+next.template().id()
                        +" clear, reward and exit="+side);
            }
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
            if(stage==4||stage==5) workshop(false);
            check((int)state("stageNumber")==stage,"wrong floor");
            press(KeyCode.J);
            check(state("mode")==RunMode.INTERACTION,"journal unavailable");
            snapshot(capture("briefing-"+stage));
            button("1/2  下一页");
            button("怪物图鉴");
            snapshot(capture("new-enemies-"+stage));
            button("普通怪物");
            if (stage==5) snapshot(capture("all-enemies"));
            button("精英怪物");
            if (stage==1) snapshot(capture("elites"));
            button("本关新怪物");
            if (stage==1) esc(); else button("回到图鉴");
            button("道具图鉴");
            snapshot(capture("props-"+stage));
            if (!((MillStory)state("story")).props.fresh().isEmpty()) button("全部道具");
            button("回到图鉴");
            button("2/2  上一页");
            esc();
            if (stage==1) snapshot(capture("miller"));
            press(KeyCode.E);
            revealDialogueLine();
            snapshot(capture("dialogue-"+stage));
            int captureStage = stage;
            finishDialogue(turn -> {
                if (captureStage==2 && turn==3) snapshot(capture("mushroom-tip"));
            });
            check(state("mode")==RunMode.PLAYING,"river dialogue did not close");
            visitFloor(stage);
        }
        check(getPrimaryStage().getScene().getRoot().lookupAll(".label").stream()
                .map(n->((Label)n).getText()).anyMatch("草坪通关"::equals),"settlement missing");
        snapshot(capture("epilogue"));
        button("返回结算");
        snapshot(capture("victory"));
        button("展开饼纸");
        button("分它半块");
        snapshot(capture("cellar-key"));
        check(((MillStory)state("story")).shared,"the skeleton did not receive the bread");
        esc();
        button("展开饼纸");
        check(buttons().stream().noneMatch(b -> b.getText().equals("分它半块")),"bread duplicated");
        button("返回结算");
        button("返回标题");
        named("开始游戏"::equals);
        System.out.println("CAMPAIGN PASS all five stages with "+cleared+" cleared encounters and "+injected+" injected damage callbacks");
    }
    private static RiverDialogue activeDialogue() {
        return getPrimaryStage().getScene().getRoot().lookupAll("*").stream()
                .filter(RiverDialogue.class::isInstance).map(RiverDialogue.class::cast).findFirst().orElse(null);
    }
    private static void revealDialogueLine() {
        var dialogue = activeDialogue();
        if (dialogue != null && !dialogue.isTypingComplete()) press(KeyCode.E);
    }
    private static void finishDialogue(java.util.function.IntConsumer onTurn) throws Exception {
        for (int guard = 0; guard < 40 && state("mode") == RunMode.INTERACTION; guard++) {
            var dialogue = activeDialogue();
            if (dialogue == null) break;
            if (!dialogue.isTypingComplete()) {
                press(KeyCode.E);
                continue;
            }
            press(KeyCode.E);
            var next = activeDialogue();
            if (next != null) {
                if (!next.isTypingComplete()) press(KeyCode.E);
                if (onTurn != null) onTurn.accept(next.currentIndex());
            }
        }
    }
    private static DoorSide direction(RoomNode from,RoomNode to) {
        return from.doors().entrySet().stream().filter(door -> door.getValue()==to.id())
                .map(Map.Entry::getKey).findFirst().orElseThrow();
    }
    private static MeadowFerry boat(RoomNode room) throws Exception {
        var ferry=(MeadowFerry)((Map<?,?>)state("studyFerries")).get(room.id());
        check(ferry!=null,"normal start did not install the selected boat");
        return ferry;
    }
    private static int localBank(MeadowFerry ferry,DoorSide side) {
        return (int)ferry.worldVector(0,1).dotProduct(side.dx(),side.dy());
    }
    private static KeyCode towards(Point2D vector) {
        if (vector.getX()!=0) return vector.getX()>0 ? KeyCode.D : KeyCode.A;
        return vector.getY()>0 ? KeyCode.S : KeyCode.W;
    }
    private static void walkOnBank(MeadowFerry ferry,int bank) throws Exception {
        for (int step=0;step<120 && ferry.local(feet().getX(),feet().getY()).getY()*bank<68;step++)
            move(towards(ferry.worldVector(0,bank)),1);
        check(ferry.local(feet().getX(),feet().getY()).getY()*bank>=54,"landed on the reward chest's bank");
    }
    private static void crossAuthoredFerry(RoomNode room,MeadowStudyLayout layout,int direction) throws Exception {
        var ferry = boat(room);
        KeyCode forward = towards(ferry.worldVector(0,direction));
        KeyCode back = towards(ferry.worldVector(0,-direction));
        for (int step=0;step<120 && ferry.local(feet().getX(),feet().getY()).getY()*direction<-69;step++)
            move(forward,1);
        if (layout==MeadowStudyLayout.CHANNEL_MEADOW) {
            for (int step=0;step<50 && ferry.local(feet().getX(),feet().getY()).getY()*direction>-60;step++)
                move(back,1);
            int dock=room.template().meadow().dockX();
            double delta=dock-ferry.local(feet().getX(),feet().getY()).getX();
            for (int step=0;step<100 && Math.abs(delta)>2.4;step++) {
                move(towards(ferry.worldVector(Math.signum(delta),0)),1);
                delta=dock-ferry.local(feet().getX(),feet().getY()).getX();
            }
            if (ferry.statusAt(feet().getX(),feet().getY()) == MeadowFerry.Status.RECALL) {
                press(KeyCode.E);
                tick(85);
            }
            for (int step=0;step<35 && !ferry.onDeck(feet().getX(),feet().getY());step++) move(forward,1);
            check(ferry.onDeck(feet().getX(),feet().getY()),"walked on the docked ferry at "
                    +ferry.local(feet().getX(),feet().getY())+" dock="+dock+" direction="+direction);
            press(KeyCode.E);
            tick(85);
        }
        for (int step=0;step<480 && ferry.local(feet().getX(),feet().getY()).getY()*direction<70;step++) move(forward,1);
        check(ferry.local(feet().getX(),feet().getY()).getY()*direction>=50,"crossed the selected ferry room at "
                +ferry.local(feet().getX(),feet().getY())+" direction="+direction);
        var placement=room.template().meadow();
        System.out.println("NORMAL FERRY CROSSING PASS "+layout.id+" east-west="+placement.quarterTurn()
                +" dock="+placement.dockX()+" short-shuttle="+placement.alternateProps());
    }
    private static KeyCode towards(DoorSide side) {
        return switch (side) {
            case NORTH -> KeyCode.W;
            case EAST -> KeyCode.D;
            case SOUTH -> KeyCode.S;
            case WEST -> KeyCode.A;
        };
    }
    private static void choosePrize(WeaponMod mod,String action) {
        var root=getPrimaryStage().getScene().getRoot();
        root.lookupAll("#prize-"+mod.name()).stream().findFirst().orElseThrow().lookupAll(".button")
                .stream().map(Button.class::cast)
                .filter(b->action.equals(b.getText()) && !b.isDisabled()).findFirst().orElseThrow().fire();
    }
    /** Seed 968 awards three lines on the first spin. The next workshop follows the 1-3 trial. */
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
        named("永久放弃"::equals).fire();
        check(machine.prizes().isEmpty(),"resolve lines");
        esc();move(KeyCode.D,90);press(KeyCode.E);button(ChambyrinthApp.SKIP_TRAINING);finishTransfer();
        visitFloor(1);visitFloor(2);visitFloor(3);
        check((boolean)state("workshop") && (int)state("stageNumber")==4,"workshop must follow the 1-3 trial");
        int available = (int)state("tickets");
        check(available>=5,"two remaining tickets plus three floor-exit rewards");
        move(KeyCode.D,17);press(KeyCode.E);
        var second=(SlotMachine)state("machine");
        for(int i=1;i<=4;i++) {
            named("投入 1 张券"::equals).fire();
            awaitAnimation(1200);
            check(second.spins()==i && (int)state("tickets")==available-i,"spend on spin "+i);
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
