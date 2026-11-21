package cn.zheguang.demo;
import cn.zheguang.demo.map.*;
import com.almasb.fxgl.dsl.FXGL;
import com.almasb.fxgl.entity.Entity;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.event.Event;
import java.util.*;
import java.util.concurrent.*;
import static com.almasb.fxgl.dsl.FXGL.*;

public class GrassPlaythrough {
    static RefractionWorkshopApp app;
    static Entity player() { return getGameWorld().getEntitiesByType(EntityType.PLAYER).getFirst(); }
    static void button(String name) {
        Button b = (Button)getPrimaryStage().getScene().getRoot().lookupAll(".button").stream()
          .filter(n -> ((Button)n).getText().equals(name)).findFirst().orElseThrow();
        b.fire();
    }
    static void press(KeyCode key) {
        getInput().mockKeyPress(key); getInput().mockKeyRelease(key);
    }
    static void esc() {
        var scene = getPrimaryStage().getScene();
        Event.fireEvent(scene, new KeyEvent(KeyEvent.KEY_PRESSED,"","",KeyCode.ESCAPE,false,false,false,false));
        Event.fireEvent(scene, new KeyEvent(KeyEvent.KEY_RELEASED,"","",KeyCode.ESCAPE,false,false,false,false));
    }
    static void move(KeyCode key, int steps) {
        getInput().mockKeyPress(key);
        for (int i=0;i<steps;i++) {getInput().update(4./144); app.onUpdate(4./144);}
        getInput().mockKeyRelease(key);
    }
    static void check(boolean ok,String msg) { if (!ok) throw new AssertionError(msg); }
    static void snapshot(String name) {
        getGameScene().update(0);
        getGameScene().getViewport().onUpdate(1./60);
        var scene = getPrimaryStage().getScene();
        scene.getRoot().applyCss();
        scene.getRoot().layout();
        var snapshot = scene.snapshot(null);
        var out=new java.awt.image.BufferedImage((int)snapshot.getWidth(),(int)snapshot.getHeight(),java.awt.image.BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<out.getHeight();y++)for(int x=0;x<out.getWidth();x++)out.setRGB(x,y,snapshot.getPixelReader().getArgb(x,y));
        try{javax.imageio.ImageIO.write(out,"png",new java.io.File("target/"+name+".png"));}catch(Exception ex){throw new RuntimeException(ex);}
    }
    static void tick(int n) { for(int i=0;i<n;i++) app.onUpdate(1./60); }
    static void mouse(javafx.event.EventType<javafx.scene.input.MouseEvent> type,double x,double y) {
        var view=getGameScene().getViewport(); view.onUpdate(1./60);
        double mx=(x-view.getX())*view.getZoom(), my=(y-view.getY())*view.getZoom();
        var button=type==javafx.scene.input.MouseEvent.MOUSE_MOVED?javafx.scene.input.MouseButton.NONE:javafx.scene.input.MouseButton.PRIMARY;
        var ev=new javafx.scene.input.MouseEvent(type,mx,my,mx,my,button,1,false,false,false,false,type==javafx.scene.input.MouseEvent.MOUSE_PRESSED,false,false,false,false,false,null);
        getInput().onMouseEvent(ev,javafx.geometry.Point2D.ZERO,new javafx.geometry.Point2D(view.getX(),view.getY()),view.getZoom(),1,1);
    }
    static void hold(double x,double y) {mouse(javafx.scene.input.MouseEvent.MOUSE_MOVED,x,y);mouse(javafx.scene.input.MouseEvent.MOUSE_PRESSED,x,y);}
    static void release(double x,double y) {mouse(javafx.scene.input.MouseEvent.MOUSE_RELEASED,x,y);}
    static Object field(Object obj,String name) throws Exception {
        var f=obj.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(obj);
    }
    private static void toggleFullMap(boolean expectedBefore) {
        esc();
        button("开发者选项");
        var toggle=getPrimaryStage().getScene().getRoot().lookupAll(".check-box").stream()
                .map(javafx.scene.control.CheckBox.class::cast)
                .filter(box->box.getText().equals("显示全图所有房间")).findFirst().orElseThrow();
        check(toggle.isSelected()==expectedBefore,"full-map selection");
        toggle.fire();
        button("返回暂停菜单");
        button("继续游戏");
    }
    private static void checkMapPixels(GameMap map, boolean fullMap) throws Exception {
        var state=(ExplorationState)field(app,"exploration");
        var canvas=(javafx.scene.canvas.Canvas)field(app,"miniMap");
        var pixels=canvas.snapshot(null,null).getPixelReader();
        int background=pixels.getArgb(2,2);
        var xs=map.rooms().stream().mapToInt(RoomNode::gridX).summaryStatistics();
        var ys=map.rooms().stream().mapToInt(RoomNode::gridY).summaryStatistics();
        int columns=xs.getMax()-xs.getMin()+1, rows=ys.getMax()-ys.getMin()+1;
        double unit=Math.min((canvas.getWidth()-36)/columns,(canvas.getHeight()-45)/rows);
        for(var room:map.rooms()) {
            double x=canvas.getWidth()/2+(room.gridX()-xs.getMin()+.5-columns*.5)*unit;
            double y=(canvas.getHeight()+1)/2+(room.gridY()-ys.getMin()+.5-rows*.5)*unit;
            check((pixels.getArgb((int)x,(int)y)!=background)==(fullMap || state.isRevealed(room.id())),
                    "room visibility "+room.id());
            for(int id:map.adjacency().get(room.id())) {
                if(id<=room.id()) continue;
                var neighbor=map.room(id);
                int mx=(int)(x+(neighbor.gridX()-room.gridX())*unit*.5);
                int my=(int)(y+(neighbor.gridY()-room.gridY())*unit*.5);
                boolean connected=fullMap || state.isVisited(room.id()) || state.isVisited(id);
                check((pixels.getArgb(mx,my)!=background)==connected,"link "+room.id()+" to "+id);
                if(connected) check(pixels.getColor(mx,my).equals(javafx.scene.paint.Color.web("#a9b78d")),
                        "room marker covered corridor "+room.id()+" to "+id);
            }
        }
    }
    private static void verifyFullMap(GameMap map) throws Exception {
        var state=(ExplorationState)field(app,"exploration");
        var revealed=state.revealedRooms();
        var visited=state.visitedRooms();
        check(revealed.size()<map.rooms().size(),"test starts with hidden rooms");
        toggleFullMap(false);
        for(boolean fullMap:List.of(true,false)) {
            checkMapPixels(map,fullMap);
            press(KeyCode.TAB);
            check((boolean)field(app,"mapExpanded"),"Tab expanded map");
            checkMapPixels(map,fullMap);
            press(KeyCode.TAB);
            if(fullMap) toggleFullMap(true);
        }
        check(visited.equals(state.visitedRooms()) && revealed.equals(state.revealedRooms()),"exploration preserved");
        System.out.println("FULL MAP PASS seed="+map.seed()+" rooms="+map.rooms().size()+" revealed="+revealed.size());
    }
    static void verify() throws Exception {
        app=FXGL.getAppCast();snapshot("title-campaign");button("开始游戏");
        mouse(javafx.scene.input.MouseEvent.MOUSE_MOVED,player().getX()+48,player().getY()-32);
        var sprite=(javafx.scene.image.ImageView)field(app,"playerSprite");
        for(int i=0;i<150;i++) {
            tick(1);
            var frame=sprite.getViewport();
            check(frame.getMinY()==192 && frame.getMinX()<4*64,"upward idle selected a blank frame");
        }
        mouse(javafx.scene.input.MouseEvent.MOUSE_MOVED,player().getX()+44,player().getY()+31);
        tick(1);
        check(sprite.getViewport().getMinY()==192 && sprite.getScaleX()==-1,
                "upward idle looking left should mirror the right-facing head tilt");
        snapshot("upward-idle-left");
        mouse(javafx.scene.input.MouseEvent.MOUSE_MOVED,player().getX()+52,player().getY()+31);
        tick(1);
        check(sprite.getViewport().getMinY()==192 && sprite.getScaleX()==1,
                "upward idle looking right should keep the native head tilt");
        snapshot("upward-idle-right");
        move(KeyCode.D,60);press(KeyCode.E);move(KeyCode.D,90);press(KeyCode.E);
        var battle=(GrassBattle)field(app,"battle");var map=(GameMap)field(app,"gameMap");
        check(battle!=null,"normal portal route");
        verifyFullMap(map);
        var node=map.room(map.adjacency().get(0).getFirst());
        var key=node.gridX()>0?KeyCode.D:node.gridX()<0?KeyCode.A:node.gridY()>0?KeyCode.S:KeyCode.W;
        for(int i=0;i<162 && !battle.locked();i++)move(key,1);
        check(battle.locked(),"first room activation");
        var gates=(BattleDoors)field(app,"battleDoors");
        KeyCode reverse=switch(key){case D->KeyCode.A;case A->KeyCode.D;case S->KeyCode.W;default->KeyCode.S;};
        move(reverse,12);
        check(((int)field(app,"currentRoomId"))==node.id() && !gates.bars.isEmpty(),"sealed room");
        double px=(double)field(app,"playerX"), py=(double)field(app,"playerY");
        check(Math.abs(px-node.centerX()*16)<=node.template().widthTiles()*8 &&
                Math.abs(py-node.centerY()*16)<=node.template().heightTiles()*8,"wall stops retreat onto bridge");
        move(key,18);tick(20);snapshot("grass-battle-"+map.seed());
        var active=field(battle,"active");int total=(Integer)field(active,"total");
        var shots=(ShotField)field(app,"shots");
        // Probe incoming attacks through the normal update; confirm player can shoot a moving mob.
        var vitals=(PlayerVitals)field(app,"vitals");
        boolean fired=false, damaged=false;
        for(int i=0;i<380 && !damaged;i++){
            List<?> actors=(List<?>)field(active,"actors");
            double x=player().getX()+48,y=player().getY()+60;
            GrassEnemy nearest=null;
            for(Object a:actors){var m=(GrassEnemy)field(a,"mob");if(nearest==null||m.feet.distance(x,y)<nearest.feet.distance(x,y))nearest=m;}
            if(i%18==0 && nearest!=null){double mx=nearest.feet.getX(),my=nearest.feet.getY()-12;hold(mx,my);release(mx,my);fired=true;}
            tick(1);damaged=vitals.shield<6;
        }
        check(fired && damaged,"natural attack reaches player");snapshot("grass-under-fire-"+map.seed());
        if(Boolean.getBoolean("play.real")) {
            playRoom(battle,active,vitals);
            return;
        }
        for(int wave=1;wave<=total;wave++){
            var actors=(List<?>)field(active,"actors");
            for(Object a:List.copyOf(actors)) shots.damageOwner(field(a,"mob"),999);
            tick(1);
            if(wave<total){
                check(((List<?>)field(battle,"marks")).isEmpty(),"early marks");tick(61);
                var markers = ((List<?>)field(battle,"marks")).stream().map(e -> ((Entity)e).getPosition()).toList();
                check(markers.size()==10 && markers.equals(field(active,"sites")),"telegraphs at chosen cells");
                snapshot("grass-wave-warning-"+map.seed());
                esc();double before=(Double)field(active,"intermission");tick(180);check((Double)field(active,"intermission")==before,"pause");
                esc();tick(120);
                var reinforcements = (List<?>)field(active,"actors");
                check(reinforcements.size()==markers.size(),"wave actor count");
                for (int i=0;i<markers.size();i++) {
                    var mob = (GrassEnemy)field(reinforcements.get(i),"mob");
                    check(markers.get(i).equals(mob.feet),"reinforcements must land on their own markers");
                }
            }
        }
        check(!battle.locked() && vitals.shield==6,"clear unlock and restore");battle.enter(node.id(),javafx.geometry.Point2D.ZERO);check(!battle.locked(),"no respawn");
        tick(16);
        check(gates.bars.isEmpty() && ((List<?>)field(gates,"courses")).isEmpty(),"clear lowers all wall courses");
        System.out.println("GRASS PASS seed="+map.seed()+" waves="+total+" first attack, gated waves, pause, ten spawn marks, cleared and revisit");
    }
    // Move and shoot through FXGL input alone. Inspection is limited to finding visible monsters and free floor.
    static void playRoom(GrassBattle battle,Object room,PlayerVitals vitals) throws Exception {
        ArenaGrid grid=(ArenaGrid)field(room,"grid");
        var keys=new HashSet<KeyCode>();
        press(KeyCode.DIGIT2);
        hold(player().getX()+100,player().getY());
        int ticks=0;
        for(;battle.locked() && vitals.health>0 && ticks<18000;ticks++){
            var feet=new javafx.geometry.Point2D(player().getX()+48,player().getY()+60);
            var actors=(List<?>)field(room,"actors");
            if(ticks%5==0 && !actors.isEmpty()){
                var mobs=new ArrayList<GrassEnemy>();
                for(Object a:actors)mobs.add((GrassEnemy)field(a,"mob"));
                GrassEnemy target=mobs.stream().min(Comparator.comparingDouble(m->feet.distance(m.feet)+(grid.sight(feet,m.feet)?0:150))).orElseThrow();
                var aim=target.feet.add(0,-13);
                mouse(javafx.scene.input.MouseEvent.MOUSE_MOVED,aim.getX(),aim.getY());
                var want=feet.distance(target.feet)<85?KeyCode.DIGIT2:KeyCode.DIGIT1;press(want);
                double best=-1e9; int bestX=0,bestY=0;
                for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++){
                    var dir=new javafx.geometry.Point2D(x,y).normalize();
                    var pos=feet.add(dir.multiply(32));
                    if(!grid.walkable(pos)||!grid.walkable(pos.add(6,0))||!grid.walkable(pos.add(-6,0))
                        ||!grid.walkable(pos.add(0,6))||!grid.walkable(pos.add(0,-6))||!grid.sight(feet,pos))continue;
                    double nearest=mobs.stream().filter(m->!m.kind.ranged()).mapToDouble(m->pos.distance(m.feet)).min().orElse(70);
                    double score=Math.min(75,nearest)*1.4-Math.abs(69-pos.distance(target.feet))*.75
                        +(grid.sight(pos,target.feet)?15:0)+(x==0&&y==0?-10:0);
                    var radial=feet.subtract(grid.room.centerX()*16,grid.room.centerY()*16).normalize();
                    score+=dir.dotProduct(-radial.getY(),radial.getX())*12;
                    if(score>best){best=score;bestX=x;bestY=y;}
                }
                var next=EnumSet.noneOf(KeyCode.class);
                if(bestX!=0) next.add(bestX>0?KeyCode.D:KeyCode.A);
                if(bestY!=0) next.add(bestY>0?KeyCode.S:KeyCode.W);
                for(var k:keys) if(!next.contains(k))getInput().mockKeyRelease(k);
                for(var k:next) if(!keys.contains(k))getInput().mockKeyPress(k);
                keys=new HashSet<>(next);
                if(feet.distance(target.feet)<28 && (bestX!=0 || bestY!=0))press(KeyCode.SPACE);
            }
            tick(1);
            if(ticks==450)snapshot("grass-live-"+grid.room.id());
        }
        keys.forEach(getInput()::mockKeyRelease);release(0,0);
        check(vitals.health>0 && !battle.locked(),"live clear hp="+vitals.health+" ticks="+ticks+" "+battle.status());
        System.out.println("LIVE CLEAR through movement and fire, health="+vitals.health+" ticks="+ticks);
    }
    public static void main(String[] args) {
        Thread runner=new Thread(()->{
            try {
                for(int i=0;i<60;i++){
                    Thread.sleep(250);
                    FutureTask<Boolean> ready=new FutureTask<>(()->getPrimaryStage().getScene().getRoot().lookupAll(".button").stream().anyMatch(n->((Button)n).getText().equals("开始游戏")));
                    try{Platform.runLater(ready); if(ready.get(2,TimeUnit.SECONDS)) break;}catch(Exception ignored){}
                }
                FutureTask<Void> result=new FutureTask<>(()->{verify();return null;});
                Platform.runLater(result);result.get(150,TimeUnit.SECONDS);System.exit(0);
            }catch(Throwable e){e.printStackTrace();System.exit(1);}
        });
        runner.setDaemon(true);runner.start();
        com.almasb.fxgl.app.GameApplication.launch(RefractionWorkshopApp.class,args);
    }
}

