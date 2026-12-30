package com.chambyrinth;
import com.chambyrinth.map.*;
import com.almasb.fxgl.dsl.FXGL;
import com.almasb.fxgl.entity.Entity;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.event.Event;
import java.util.*;
import java.util.concurrent.*;
import static com.almasb.fxgl.dsl.FXGL.*;

public class GrassPlaythrough {
    static ChambyrinthApp app;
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
        double fourPixelStep = 4.0 / ChambyrinthApp.PLAYER_SPEED;
        for (int i=0;i<steps;i++) {getInput().update(fourPixelStep); app.onUpdate(fourPixelStep);}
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
    private static void nextGameplayFrame() throws Exception {
        var stop = (HitStop) field(app, "hitStop");
        tick(1 + (int) (stop.remaining() * 60));
    }
    static void finishTransfer() throws Exception {
        check(field(app,"mode")==RunMode.TRANSFER,"transfer did not begin");
        tick(60);
        check(field(app,"floorTransfer")==null,"transfer animation did not finish");
        if (field(app,"mode")==RunMode.INTERACTION && (boolean)field(app,"workshop")) {
            var overlay=(javafx.scene.layout.StackPane)field(app,"modalOverlay");
            check(overlay.getChildren().getFirst() instanceof StoryScene,"wrong workshop introduction");
            int tickets=(int)field(app,"tickets");
            if (Boolean.getBoolean("play.riverPapers")) {
                for (var beat:MillStory.workshop(1,false)) {
                    if (beat.picture()!=MillStory.Picture.LINE) snapshot("campaign-prologue-"+beat.picture());
                    button(beat.action());
                }
            } else esc();
            check((int)field(app,"tickets")==tickets && ((SlotMachine)field(app,"machine")).spins()==0,
                    "lesson spent a ticket or spun the machine");
            check(field(app,"mode")==RunMode.PLAYING,"lesson did not release controls");
        }
        if (field(app,"page") != null && field(app,"mode") != RunMode.DEFEAT) {
            check(field(app,"mode")==RunMode.INTERACTION,"missing campaign briefing");
            var overlay=(javafx.scene.layout.StackPane)field(app,"modalOverlay");
            check(overlay.getChildren().getFirst() instanceof StoryPanel,"wrong arrival overlay");
            button("出发");
            check(field(app,"mode")==RunMode.PLAYING,"briefing did not release controls");
        }
    }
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
    static void set(String name, Object value) throws Exception {
        var f = ChambyrinthApp.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(app, value);
    }
    static void teleport(Point2D at) throws Exception {
        player().translate(at.getX() - (double) field(app, "playerX"), at.getY() - (double) field(app, "playerY"));
        set("playerX", at.getX());
        set("playerY", at.getY());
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
        boolean expanded = (boolean)field(app,"mapExpanded");
        var grid = CombatNavigationHud.mapGrid(map, canvas, expanded);
        var blank = new CombatNavigationHud("System");
        blank.map().setWidth(canvas.getWidth());
        blank.map().setHeight(canvas.getHeight());
        blank.drawMap("", map, new ExplorationState(map), -1, false, expanded, false, 0, 0);
        var background = blank.map().snapshot(null, null).getPixelReader();
        for(var room:map.rooms()) {
            int x = grid.x(room), y = grid.y(room);
            check((pixels.getArgb(x,y)!=background.getArgb(x,y))==(fullMap || state.isRevealed(room.id())),
                    "room visibility "+room.id());
            for(int id:map.adjacency().get(room.id())) {
                if(id<=room.id()) continue;
                var neighbor=map.room(id);
                int mx = (x + grid.x(neighbor)) / 2;
                int my = (y + grid.y(neighbor)) / 2;
                boolean connected=fullMap || state.isVisited(room.id()) || state.isVisited(id);
                check((pixels.getArgb(mx,my)!=background.getArgb(mx,my))==connected,"link "+room.id()+" to "+id);
                if(connected) check(pixels.getColor(mx,my).equals(CombatNavigationHud.ROUTE),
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
        if (Boolean.getBoolean("demo.roomStudy")) {
            MeadowRoomPlaythrough.verify();
            return;
        }
        app=FXGL.getAppCast();snapshot("title-campaign");button("开始游戏");finishTransfer();
        if (Boolean.getBoolean("play.codexEquip")) {
            esc(); button("开发者选项"); button("图鉴编辑"); button("联动");
            var editor=getPrimaryStage().getScene().getRoot().lookup("#pause-sub-codex-editor");
            var list=(javafx.scene.control.ListView<?>)editor.lookup("#codex-entries");
            list.getSelectionModel().select(ModLink.FLOWER.ordinal());
            button("一键装配");
            check(app.weapons.installed(WeaponMod.Slot.ACTION)==WeaponMod.FULL_CHARGE,"main part");
            check(app.weapons.installed(app.weapons.nextUnlockedWeapon(),WeaponMod.Slot.IMPACT)==WeaponMod.COLLAPSE_CORE,"spare part");
            snapshot("codex-equip-pair");
            list.getSelectionModel().select(ModLink.CIRCUIT.ordinal());
            button("一键装配");
            check(ModLink.CIRCUIT.matches(app.weapons,app.weapons.equipped()),"triple");
            button("快切战技");
            list.getSelectionModel().select(SwitchCombo.Skill.BURST.ordinal());
            button("一键装配");
            var preview=(Label)editor.lookup("#codex-loadout-preview");
            check(preview.getText().contains("霰弹枪") && preview.getText().contains("手枪"),"skill preview");
            // Let the scroll pane render the new editor before taking another snapshot.
            Object pulse=new Object();
            var delay=new javafx.animation.PauseTransition(javafx.util.Duration.millis(100));
            delay.setOnFinished(e -> Platform.exitNestedEventLoop(pulse,null));
            delay.play();
            Platform.enterNestedEventLoop(pulse);
            snapshot("codex-equip-switch");
            button("返回开发者选项"); button("返回暂停菜单"); button("继续游戏"); tick(20);
            check(app.weapons.equipped()==WeaponState.Profile.SHOTGUN,"start with shotgun");
            press(KeyCode.Q);
            check(app.weapons.equipped()==WeaponState.Profile.PISTOL && app.weapons.combos.active()==null,
                    "ordinary switch before fulfilling the skill condition");
            System.out.println("CODEX EQUIP PASS");
            return;
        }
        if (Boolean.getBoolean("play.modLinks")) {
            verifyModLinks();
            return;
        }
        if (Boolean.getBoolean("play.attachments")) {
            verifyAttachments();
            return;
        }
        if (Boolean.getBoolean("play.switch")) {
            verifySwitchControls();
            return;
        }
        if(Boolean.getBoolean("play.defense")) {
            verifyWeaponGrantExpires();
            verifyInteractionHint();
            verifyFreezeAndParry();
            return;
        }
        verifyWalkSpeed();
        if(Boolean.getBoolean("play.loadout")) {
            verifyLoadoutPanel();
            verifyWeaponGrantExpires();
            return;
        }
        mouse(javafx.scene.input.MouseEvent.MOUSE_MOVED,player().getX()+32,player().getY()-32);
        var sprite=(javafx.scene.image.ImageView)field(app,"playerSprite");
        var seenColumns = new java.util.HashSet<Integer>();
        for(int i=0;i<180;i++) {
            tick(1);
            var frame=sprite.getViewport();
            int col = (int)(frame.getMinX() / 64);
            check(frame.getMinY()==192 && col >= 0 && col < 12,"upward idle selected an invalid frame: " + col);
            check(sprite.getScaleX()==1,"upward idle should not mirror asymmetric back sprite");
            seenColumns.add(col);
        }
        check(seenColumns.size() == 12, "upward idle should cycle through all 12 frames, saw " + seenColumns.size());
        snapshot("upward-idle");
        move(KeyCode.D,60);press(KeyCode.E);finishTransfer();
        if (Boolean.getBoolean("play.echoRange")) {
            verifyEchoAtRange();
            return;
        }
        if (Boolean.getBoolean("play.range")) {
            verifyPracticeFeedback();
            return;
        }
        move(KeyCode.D,90);press(KeyCode.E);button(ChambyrinthApp.SKIP_TRAINING);finishTransfer();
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
        if (Boolean.getBoolean("play.counterFrames")) {
            // Fix hit timing and critical rolls so both panels are visible in the same scene.
            for (int i=0;i<5;i++) shots.feedback.hit(1,i%2==0);
            tick(150);
            snapshot("combat-counters-2p5s");
            return;
        }
        // Probe incoming attacks through the normal update; confirm player can shoot a moving mob.
        var vitals=(PlayerVitals)field(app,"vitals");
        boolean fired=false, damaged=false;
        for(int i=0;i<380 && !damaged;i++){
            List<?> actors=(List<?>)field(active,"actors");
            double x=player().getX()+48,y=player().getY()+60;
            GrassEnemy nearest=null;
            for(Object a:actors){var m=(GrassEnemy)field(a,"mob");if(nearest==null||m.feet.distance(x,y)<nearest.feet.distance(x,y))nearest=m;}
            if(i%18==0 && nearest!=null){double mx=nearest.feet.getX(),my=nearest.feet.getY()-12;hold(mx,my);release(mx,my);fired=true;}
            tick(1);damaged=vitals.shield()<6;
        }
        check(fired && damaged,"natural attack reaches player");snapshot("grass-under-fire-"+map.seed());
        if(Boolean.getBoolean("play.real")) {
            playRoom(battle,active,vitals);
            return;
        }
        int shieldAtLastWave=vitals.shield();
        for(int wave=1;wave<=total;wave++){
            if(wave==total) {
                vitals.update(.51,false);
                check(vitals.hit(1),"damage before the final clear");
                shieldAtLastWave=vitals.shield();
            }
            var actors=(List<?>)field(active,"actors");
            for(Object a:List.copyOf(actors)) shots.damageOwner(field(a,"mob"),999);
            nextGameplayFrame();
            if(wave<total){
                check(((List<?>)field(battle,"marks")).isEmpty(),"early marks");tick(61);
                var entities = ((List<?>)field(battle,"marks")).stream().map(Entity.class::cast).toList();
                var markers = entities.stream().map(Entity::getPosition).toList();
                check(markers.size()==6 && markers.equals(field(active,"sites")),"telegraphs at chosen cells");
                var circle = (javafx.scene.image.ImageView)entities.getFirst().getViewComponent().getChildren().getFirst();
                var first = circle.getViewport();
                check(first.getWidth()==176 && first.getHeight()==116 && !circle.isSmooth(),"native summon frame");
                check(circle.getX()==-44 && circle.getY()==-47,"magic circle pivot matches feet");
                tick(80);
                var lit = circle.getViewport();
                check(!lit.equals(first) && actors.isEmpty(),"animated warning before actors arrive");
                snapshot("grass-wave-warning-"+map.seed());
                esc();double before=(Double)field(active,"intermission");tick(180);check((Double)field(active,"intermission")==before,"pause");
                check(lit.equals(circle.getViewport()),"summon effect freezes on pause");
                esc();tick(40);
                check(((List<?>)field(battle,"marks")).isEmpty(),"summon marks removed after spawning");
                var reinforcements = (List<?>)field(active,"actors");
                check(reinforcements.size()==markers.size(),"wave actor count");
                for (int i=0;i<markers.size();i++) {
                    var mob = (GrassEnemy)field(reinforcements.get(i),"mob");
                    check(markers.get(i).equals(mob.feet),"reinforcements must land on their own markers");
                }
            }
        }
        check(!battle.locked() && vitals.shield()==shieldAtLastWave,"clear unlocks without restoring the shield");
        battle.enter(node.id(),javafx.geometry.Point2D.ZERO);check(!battle.locked(),"no respawn");
        tick(16);
        check(gates.bars.isEmpty() && ((List<?>)field(gates,"courses")).isEmpty(),"clear lowers all wall courses");
        verifyLoadoutPanel();
        System.out.println("GRASS PASS seed="+map.seed()+" waves="+total+" first attack, gated waves, pause, six spawn marks, cleared and revisit");
    }

    private static void verifyWalkSpeed() {
        var start=player().getPosition();
        for (var keys : List.of(List.of(KeyCode.D), List.of(KeyCode.D,KeyCode.S))) {
            keys.forEach(getInput()::mockKeyPress);
            // Allow the walk ramp to reach full speed before measuring a tenth of a second.
            tick(8);
            var cruising=player().getPosition();
            check(cruising.distance(start)>0 && cruising.distance(start)<176*8./60,"accelerates from rest");
            tick(6);
            keys.forEach(getInput()::mockKeyRelease);
            var released=player().getPosition();
            check(Math.abs(released.distance(cruising)-17.6)<.001,"176 px/s for both straight and diagonal movement");
            tick(4);
            var stop=player().getPosition();
            check(stop.distance(released)>0 && stop.distance(released)<176*4./60,"brakes on release");
            tick(1);
            check(stop.distance(player().getPosition())<.001,"stationary after braking");
            var reverse=keys.stream().map(key->key==KeyCode.D ? KeyCode.A : KeyCode.W).toList();
            reverse.forEach(getInput()::mockKeyPress);
            tick(14);
            reverse.forEach(getInput()::mockKeyRelease);
            tick(4);
            check(start.distance(player().getPosition())<.001,"symmetric return to start");
        }
    }

    private static void verifyLoadoutPanel() throws Exception {
        var weapons=(WeaponState)field(app,"weapons");
        check(weapons.install(WeaponMod.POWER),"loadout test mod install");
        esc();
        button("已安装配件");
        var root=getPrimaryStage().getScene().getRoot();
        root.applyCss();
        root.layout();
        var actionSlot=root.lookup("#loadout-ACTION");
        check(actionSlot!=null,"action slot missing");
        check(actionSlot.lookupAll(".label").stream().map(javafx.scene.control.Label.class::cast)
                .anyMatch(label->label.getText().equals("强装药")),
                "installed mod name missing: "+((Button)actionSlot).getAccessibleText()+" labels="
                        +actionSlot.lookupAll(".label").stream().map(javafx.scene.control.Label.class::cast)
                        .map(Label::getText).toList());
        var event=new javafx.scene.input.MouseEvent(javafx.scene.input.MouseEvent.MOUSE_ENTERED,
                0,0,0,0,javafx.scene.input.MouseButton.NONE,0,
                false,false,false,false,false,false,false,false,false,false,null);
        javafx.event.Event.fireEvent(actionSlot,event);
        var effect=root.lookup("#loadout-effect");
        check(effect instanceof Label description && description.getText().equals(WeaponMod.POWER.description),
                "hover details missing: "+(effect instanceof Label l?l.getText():"none"));
        snapshot("loadout-installed-mods");
        esc();
        check(root.lookup("#loadout-effect")==null,"Escape did not close loadout details");
        button("继续游戏");
        System.out.println("LOADOUT PASS: installed slots, hover description, Escape and resume");
    }
    private static double checkRangeShot(String weapon) throws Exception {
        var gun=(HeldWeapon)field(app,"equippedGun");
        var plume=(javafx.scene.image.ImageView)field(gun,"flash");
        var scene=getPrimaryStage().getScene();
        var viewport=getGameScene().getViewport();
        mouse(javafx.scene.input.MouseEvent.MOUSE_MOVED,73,-115);
        tick(1);
        viewport.onUpdate(1./60);
        var cameraRest=viewport.getOrigin();
        var barrelRest=gun.muzzleInFrame();
        hold(73,-115);
        double barrelKick=gun.muzzleInFrame().distance(barrelRest);
        check(barrelKick>1,weapon+" barrel did not recoil");
        tick(1);
        release(73,-115);
        snapshot("feedback-"+weapon+"-flash");
        double cameraKick=viewport.getOrigin().distance(cameraRest);
        check(cameraKick>.2,weapon+" viewport did not move");
        var withFlash=scene.snapshot(null);
        var bounds=plume.localToScene(plume.getBoundsInLocal());
        plume.setVisible(false);
        var withoutFlash=scene.snapshot(null);
        plume.setVisible(true);
        int pixels=0;
        for(int y=(int)Math.max(0,bounds.getMinY());y<Math.min(withFlash.getHeight(),bounds.getMaxY());y++)
            for(int x=(int)Math.max(0,bounds.getMinX());x<Math.min(withFlash.getWidth(),bounds.getMaxX());x++)
                if(withFlash.getPixelReader().getArgb(x,y)!=withoutFlash.getPixelReader().getArgb(x,y)) pixels++;
        check(pixels>=12,weapon+" muzzle plume not visible in scene: "+pixels);
        var shots=(ShotField)field(app,"shots");
        var debris=shots.layer.getChildren().stream().filter(n->"muzzle-residue".equals(n.getId()))
                .reduce((older,newer)->newer).orElseThrow();
        var origin=debris.localToParent(0,0);
        var axis=debris.localToParent(1,0);
        double initialY=player().getY(),initialAngle=gun.angleRadians();
        mouse(javafx.scene.input.MouseEvent.MOUSE_MOVED,-130,-50);
        move(KeyCode.S,2);
        check(player().getY()>initialY+4 && Math.abs(gun.angleRadians()-initialAngle)>.5,
                weapon+" smoke test needs actual movement and re-aim");
        check(debris.getParent()==shots.layer && debris.localToParent(0,0).equals(origin)
                && debris.localToParent(1,0).equals(axis),weapon+" smoke followed shooter");
        snapshot("feedback-"+weapon+"-smoke");
        move(KeyCode.W,2);
        tick(20);
        viewport.onUpdate(1./60);
        check(viewport.getOrigin().distance(cameraRest)<.01,weapon+" camera did not recenter");
        System.out.printf(java.util.Locale.ROOT,"%s: barrel=%.2f camera=%.2f visible plume pixels=%d%n",
                weapon,barrelKick,cameraKick,pixels);
        return cameraKick;
    }

    private static void verifyEchoAtRange() throws Exception {
        check(app.workshop && app.weapons.install(WeaponMod.AFTERIMAGE),"install projector in workshop");
        var target=app.stages.practiceTarget;
        teleport(new Point2D(32,0));
        tick(8);
        check(!ShotField.RANGE.contains(app.playerX,app.playerY),"projector starts outside the range");
        mouse(javafx.scene.input.MouseEvent.MOUSE_MOVED,32,-110);
        press(KeyCode.SPACE);
        tick(32);
        check(ShotField.RANGE.contains(app.playerX,app.playerY),"dash into practice");
        hold(73,-115);
        tick(4);
        release(73,-115);
        snapshot("echo-range-flight");
        tick(25);
        double damage = target.getDouble("practiceDamage");
        // Both shots share the critical roll. Only the player adds character damage.
        check(Math.abs(damage-6.6)<1e-6 || Math.abs(damage-13.2)<1e-6,
                "expected player and echo to hit the practice target, got "+damage);
        System.out.println("ECHO RANGE PASS damage="+damage);
    }

    private static void verifyPracticeFeedback() throws Exception {
        check(field(app,"indoorDoor")==null,"workshop target entrance still has an automatic door");
        move(KeyCode.D,61);
        move(KeyCode.W,14);
        check((double)field(app,"playerY") < -50,"could not cross the former front partition");
        move(KeyCode.A,36);
        check((double)field(app,"playerX") < -30,"could not cross the former side partition");
        move(KeyCode.D,39);
        move(KeyCode.W,7);
        Entity target=getGameWorld().getEntitiesByType(EntityType.INTERACTABLE).stream()
                .filter(e->e.getProperties().exists("practiceDamage")).findFirst().orElseThrow();
        var caption=(javafx.scene.control.Label)getPrimaryStage().getScene().lookup("#practice-readout");
        var weapons=(WeaponState)field(app,"weapons");
        int energyBefore=weapons.energy();
        double pistolKick=checkRangeShot("pistol");
        double pistol=target.getDouble("practiceDamage");
        double pistolDamage=WeaponState.Profile.PISTOL.damage+ShotSpec.plain(WeaponState.Profile.PISTOL).characterDamage(false);
        check(pistol==pistolDamage || pistol==2*pistolDamage,"pistol impact not registered: "+pistol);
        check(caption.getText().startsWith("DPS ") && caption.getText().endsWith("累计 "+DamageNumbers.format(pistol)),
                "practice pistol readout: "+caption.getText());
        press(KeyCode.Q);tick(12);
        check(checkRangeShot("shotgun")>pistolKick,"shotgun should kick harder than pistol");
        double volley=target.getDouble("practiceDamage")-pistol;
        check(volley>=10 && volley<=20,"unexpected practice shotgun damage: "+volley);
        check(caption.getText().startsWith("DPS ")
                        && caption.getText().endsWith("累计 "+DamageNumbers.format(pistol+volley)),
                "practice shotgun readout: "+caption.getText());
        check(weapons.energy()==energyBefore,"practice shots should be free");
        snapshot("feedback-range");
        System.out.println("RANGE PASS: pistol="+pistol+" shotgun="+volley+" board="+caption.getText());
    }

    // Move and shoot through FXGL input alone. Inspection is limited to finding visible monsters and free floor.
    static void playRoom(GrassBattle battle,Object room,PlayerVitals vitals) throws Exception {
        ArenaGrid grid=(ArenaGrid)field(room,"grid");
        var keys=new HashSet<KeyCode>();
        press(KeyCode.DIGIT2);
        hold(player().getX()+100,player().getY());
        int ticks=0;
        for(;battle.locked() && vitals.health()>0 && ticks<18000;ticks++){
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
        check(vitals.health()>0 && !battle.locked(),"live clear hp="+vitals.health()+" ticks="+ticks
                +" enemies="+battle.enemyFeet().size());
        System.out.println("LIVE CLEAR through movement and fire, health="+vitals.health()+" ticks="+ticks);
    }
    private static void verifyModLinks() {
        var guns=app.weapons;
        var start=new Point2D(app.playerX,app.playerY-10);
        var at=start.add(85,0);
        Object dummy=new Object();
        app.shots.trackPrecise(dummy,()->new SolidBounds(at.getX()-4,at.getY()-8,8,16),d->{});
        mouse(javafx.scene.input.MouseEvent.MOUSE_MOVED,at.getX(),at.getY());
        check(guns.install(WeaponMod.ION_TRAIL) && guns.install(WeaponMod.FOCUS_HEAT)
                && guns.install(WeaponMod.HEAT_LOCK),"equip circuit");
        hold(at.getX(),at.getY());
        tick(1);
        release(at.getX(),at.getY());
        tick(37);
        snapshot("mod-circuit");
        check(app.saves.profile.modLinks.contains(ModLink.CIRCUIT),"discover circuit");
        check(app.combatLoadout.getAccessibleText().contains(ModLink.CIRCUIT.title),"discovery in weapon bar");
        tick(120);
        check(guns.install(WeaponMod.THIRD) && guns.install(WeaponMod.SHIELD_RESONANCE),"charge strike");
        hold(at.getX(),at.getY());
        tick(64);
        release(at.getX(),at.getY());
        tick(21);
        snapshot("mod-strike");
        tick(100);
        check(guns.install(WeaponMod.COLLAPSE_CORE) && guns.install(WeaponMod.FULL_CHARGE)
                && guns.install(WeaponMod.MAGNET_NOZZLE),"equip core");
        guns.shoot(false,true,false,false,false);
        guns.advance(.51,true);
        guns.shoot(false,true,false,false,false);
        guns.advance(.51,true);
        hold(at.getX(),at.getY());
        tick(1);
        release(at.getX(),at.getY());
        tick(26);
        snapshot("mod-core");
        check(app.saves.profile.modLinks.contains(ModLink.FLOWER),"discover needles");
        tick(48);
        snapshot("mod-needles");
        app.shots.untrack(dummy);
        System.out.println("MOD LINKS PASS");
    }

    private static void verifyAttachments() {
        var guns = app.weapons;
        check(guns.install(WeaponMod.AFTERIMAGE),"install projector");
        guns.unlock(WeaponState.Profile.SHOTGUN);
        check(guns.install(WeaponState.Profile.SHOTGUN,WeaponMod.ION_TRAIL),"install trail");
        double x=app.playerX+160, y=app.playerY-10;
        mouse(javafx.scene.input.MouseEvent.MOUSE_MOVED,x,y);
        press(KeyCode.SPACE);
        tick(27);
        press(KeyCode.Q);
        tick(15);
        hold(x,y);
        tick(7);
        release(x,y);
        check(app.shots.layer.getChildren().stream().anyMatch(DashEcho.class::isInstance),"projection after switch");
        check(guns.remainingEnergy()==238,"only the shotgun consumes energy");
        snapshot("attachment-echo");
        tick(80);
        check(app.shots.layer.getChildren().stream().noneMatch(DashEcho.class::isInstance),"projection expired");
        check(guns.install(WeaponMod.LAST_CHAMBER),"install chamber");
        guns.spendEnergy(236);
        int initial=app.vitals.shield();
        hold(x,y);
        tick(80);
        check(guns.remainingEnergy()==0 && app.vitals.shield()==initial && guns.chamberTime()==0,
                "holding through depletion does not spend shield");
        release(x,y);
        hold(x,y);
        tick(15);
        check(app.vitals.shield()==initial-1 && guns.chamberTime()>0,"next press spends exactly one shield");
        snapshot("attachment-chamber");
        tick(210);
        release(x,y);
        check(app.vitals.shield()==initial-1 && guns.chamberTime()==0,"holding after expiration cannot recharge");
        System.out.println("ATTACHMENT CONTROLS PASS");
    }

    private static void verifySwitchControls() throws Exception {
        var guns=(WeaponState)field(app,"weapons");
        var shield=(ReflectShield)field(app,"reflect");
        esc(); button("开发者选项"); button("图鉴编辑"); button("快切战技");
        var editor = getPrimaryStage().getScene().getRoot().lookup("#pause-sub-codex-editor");
        var skills = (javafx.scene.control.ListView<?>)editor.lookup("#codex-entries");
        check(skills.getItems().size()==16,"all switch skills accessible to developers");
        skills.getSelectionModel().select(SwitchCombo.Skill.SHOCK.ordinal());
        snapshot("switch-developer");
        var description = (javafx.scene.control.TextArea)editor.lookup("#codex-description-editor");
        check(description.getText().equals(CombatManual.technique(SwitchCombo.Skill.SHOCK)),"editor shows current skill rules");
        button("返回开发者选项"); button("选择武器"); button("获取狙击枪");
        button("选择武器"); button("获取冲锋枪"); button("放弃新枪");
        check(guns.unlocked(WeaponState.Profile.SNIPER) && !guns.unlocked(WeaponState.Profile.SMG), "decline");
        button("选择武器"); button("获取霰弹枪"); button("换下手枪");
        check(guns.equipped()==WeaponState.Profile.SHOTGUN && guns.unlockedWeapons().size()==2,"replace active gun");
        button("返回暂停菜单"); button("继续游戏"); tick(20);
        var slot = guns.slot;
        for (int i = 0; i < 5; i++) slot.kill(1, 0, false);
        check(slot.start(), "battle slot ready");
        for (int phase = 0; phase < 2; phase++) {
            if (phase == 1) slot.spin(BattleSlot.SPIN_SECONDS);
            press(KeyCode.Q);
            check(guns.equipped() == WeaponState.Profile.SHOTGUN, "no quick switch while reels or result freeze combat");
            press(KeyCode.DIGIT4);
            check(guns.equipped() == WeaponState.Profile.SHOTGUN, "no manual switch during battle slot");
            press(KeyCode.SPACE);
            check(!((DashState)field(app,"dash")).active(), "no dash during battle slot");
            getInput().mockButtonPress(javafx.scene.input.MouseButton.PRIMARY);
            check(!(boolean)field(app,"triggerHeld") && guns.remainingEnergy() == 240, "no firing during battle slot");
            getInput().mockButtonRelease(javafx.scene.input.MouseButton.PRIMARY);
            getInput().mockButtonPress(javafx.scene.input.MouseButton.SECONDARY);
            check(!shield.raised(), "no shield during battle slot");
            getInput().mockButtonRelease(javafx.scene.input.MouseButton.SECONDARY);
        }
        slot.spin(BattleSlot.RESULT_HOLD_SECONDS);
        slot.advance(10);
        getInput().mockButtonPress(javafx.scene.input.MouseButton.SECONDARY);
        getInput().mockButtonPress(javafx.scene.input.MouseButton.PRIMARY);
        tick(90);
        check(shield.raised() && guns.remainingEnergy()==240,"no firing while holding shield");
        press(KeyCode.DIGIT2);
        check(shield.raised(),"same weapon keeps shield raised");
        press(KeyCode.Q);
        check(!shield.raised() && guns.equipped()==WeaponState.Profile.SNIPER,"switch lowers shield");
        tick(15);
        check(guns.remainingEnergy()==230,"held trigger fires after switch");
        getInput().mockButtonRelease(javafx.scene.input.MouseButton.PRIMARY);
        getInput().mockButtonRelease(javafx.scene.input.MouseButton.SECONDARY);
        press(KeyCode.DIGIT2);
        tick(60);
        var prompt=(SwitchPrompt)field(app,"switchPrompt");
        var dummy=new Object();
        guns.shoot(false,false,false,false,false).round().hit(new SwitchCombo.Hit(dummy,2,1,false,false,false,1,1));
        tick(1);
        check(!prompt.isVisible() && prompt.getAccessibleText()==null,"one pellet does not unlock Q");
        snapshot("switch-streak");
        press(KeyCode.Q);
        check(guns.equipped()==WeaponState.Profile.SNIPER && guns.combos.active()==null,"early Q switches normally");
        press(KeyCode.DIGIT2);
        tick(31);
        guns.shoot(false,false,false,false,false).round().hit(new SwitchCombo.Hit(dummy,2,1,false,false,false,1,4));
        tick(1);
        check(prompt.isVisible() && "[Q] 完美切枪 · 贯穿重击".equals(prompt.getAccessibleText()),"focused volley prompt");
        check(prompt.getParent()==field(app,"combatLoadout"),"prompt belongs to the weapon HUD");
        var fixedPosition=prompt.localToScene(prompt.getBoundsInLocal());
        snapshot("switch-edge");
        mouse(javafx.scene.input.MouseEvent.MOUSE_MOVED,player().getX()+56,player().getY()-36);
        tick(1);
        check(fixedPosition.equals(prompt.localToScene(prompt.getBoundsInLocal())),"aiming never moves the prompt");
        snapshot("switch-charged");
        press(KeyCode.Q);
        check(guns.combos.active().skill()==SwitchCombo.Skill.PIERCE,"charged Q activates gun combo");
        check(prompt.getAccessibleText().contains("贯穿重击"),"skill name revealed after Q");
        press(KeyCode.DIGIT2);
        guns.combos.parry(guns.nextUnlockedWeapon(),new Object(),false);
        press(KeyCode.DIGIT4);
        check(guns.equipped()==WeaponState.Profile.SNIPER && guns.combos.active()==null,
                "number keys never activate a combo");
        press(KeyCode.DIGIT2);
        guns.combos.parry(guns.nextUnlockedWeapon(),new Object(),false);
        nextGameplayFrame();
        check(prompt.isVisible() && prompt.getAccessibleText().contains("完美切枪"),"perfect prompt");
        snapshot("switch-perfect");
        tick(31);
        check(prompt.getAccessibleText().contains("普通快切"),"normal prompt");
        snapshot("switch-normal");
        press(KeyCode.Q);
        check(guns.combos.active().skill()==SwitchCombo.Skill.RIPOSTE,"Q activates parry without gun hits");
        tick(1);
        snapshot("switch-ready");
        System.out.println("SWITCH CONTROLS PASS");
    }

    private static void verifyWeaponGrantExpires() throws Exception {
        var guns = (WeaponState)field(app, "weapons");
        var original = guns.installed(WeaponMod.Slot.ACTION);
        esc(); button("开发者选项"); button("选择武器"); button("获取狙击枪");
        var granted = (WeaponState)field(app, "weapons");
        check(granted.unlockedWeapons().equals(Set.of(WeaponState.Profile.PISTOL,WeaponState.Profile.SNIPER)), "grant second weapon");
        button("返回暂停菜单"); button("继续游戏");
        press(KeyCode.Q);
        check(granted.equipped() != WeaponState.Profile.PISTOL, "granted gun can be equipped");
        check(granted.installed(WeaponMod.Slot.ACTION)==null, "new weapon has empty slots");
        check(granted.installed(WeaponState.Profile.PISTOL, WeaponMod.Slot.ACTION)==original, "pistol keeps loadout");
        esc(); button("返回标题"); button("确认返回标题");
        button("开始游戏"); finishTransfer();
        var fresh = (WeaponState)field(app, "weapons");
        press(KeyCode.Q);
        check(fresh.unlockedWeapons().equals(Set.of(WeaponState.Profile.PISTOL))
                        && fresh.equipped() == WeaponState.Profile.PISTOL, "new run starts with only pistol");
        System.out.println("WEAPON RESET PASS: grant, equip, title, new run, Q");
    }

    private static void verifyInteractionHint() throws Exception {
        var fixtures = (List<?>)field(app, "interactables");
        Label prompt = null;
        Point2D edge = null;
        for (var fixture : fixtures) {
            if ("homeExit".equals(field(fixture, "id"))) {
                prompt = (Label)field(fixture, "prompt");
                edge = new Point2D((double) field(fixture, "x") - 84, (double) field(fixture, "y"));
                break;
            }
        }
        check(prompt != null && prompt.getText().equals("按E交互") && !prompt.isVisible(), "hidden from home spawn");
        // Test the exact interaction boundary independently of acceleration and braking.
        teleport(edge);
        tick(1);
        press(KeyCode.E);
        check(field(app, "mode") == RunMode.PLAYING && !prompt.isVisible(), "84-unit boundary");
        teleport(edge.add(4, 0));
        tick(8);
        check(prompt.isVisible() && prompt.getOpacity() == 1, "portal prompt in range");
        snapshot("portal-interaction-hint");
        teleport(edge);
        tick(1);
        check(prompt.getOpacity() > 0 && prompt.getOpacity() < 1, "prompt fading outside range");
        press(KeyCode.E);
        check(field(app, "mode") == RunMode.PLAYING, "fading prompt cannot activate portal");
        tick(16);
        check(!prompt.isVisible(), "prompt faded out");
        teleport(edge.add(4, 0));
        press(KeyCode.E);
        finishTransfer();
    }

    private static void verifyFreezeAndParry() throws Exception {
        esc(); button("开发者选项"); button("1-1");
        var world=(GrassBattle.World)field(app,"combatWorld");
        var vitals=(PlayerVitals)field(app,"vitals");
        var dash=(DashState)field(app,"dash");
        var ice=(IceFreezeState)field(app,"iceFreeze");
        var shots=(ShotField)field(app,"shots");
        world.hurt(1);
        check(shots.layer.lookupAll("#player-damage").size()==1,"direct hit displays a number");
        world.hurt(1);
        check(shots.layer.lookupAll("#player-damage").size()==1,"invulnerable hits show no damage");
        world.freezePlayerFromSeed();
        var position=player().getPosition();
        press(KeyCode.SPACE);
        getInput().mockKeyPress(KeyCode.W);
        tick(40);
        getInput().mockKeyRelease(KeyCode.W);
        check(ice.active() && !dash.active() && player().getPosition().equals(position),"ice movement lock");
        world.hurt(1);
        check(vitals.shield()==4,"subsequent attack during freeze");
        world.hazard(FloorHazard.Type.SPORE);
        tick(61);
        check(ice.active() && vitals.shield()==3,"poison during freeze");
        check(shots.layer.lookupAll("#player-damage").size()==1,"poison tick displays a number");
        getInput().mockButtonPress(javafx.scene.input.MouseButton.SECONDARY);
        var shield=world.reflector();
        check(shield.raised(),"right click raises the energy shield");
        var contact=new javafx.geometry.Point2D((double)field(app,"playerX"),(double)field(app,"playerY")-10)
                .add(shield.direction.multiply(ReflectShield.RADIUS));
        var weapons=(WeaponState)field(app,"weapons");
        int energyBefore=weapons.energy();
        var parry=shield.intercept(0,true);
        check(parry.perfect(),"immediate parry is perfect");
        world.reflected(contact,parry);
        nextGameplayFrame();
        check(vitals.shield()==4,"perfect parry restores one shield");
        check(weapons.energy()==Math.min(energyBefore+20,weapons.capacity()),"perfect parry restores shared energy");
        check(((CombatLoadoutHud)field(app,"combatLoadout")).getAccessibleText().contains("右键盾 举盾"),"active shield HUD");
        var receipt=(Label)field(app,"noticeText");
        check(receipt.isVisible() && receipt.getText().contains("护盾 +1") && !receipt.isTextTruncated(),"parry receipt");
        var feedback = (ParryFeedback)field(app, "parryFeedback");
        check(feedback.glow.isVisible() && feedback.badge.isVisible(), "perfect parry badge and glow");
        double brightness = feedback.glow.getOpacity(), radius = feedback.glow.getRadius();
        snapshot("freeze-and-parry");
        var normal = shield.intercept(.08, true);
        check(!normal.perfect() && normal.combo() == 2, "regular parry continues total streak");
        world.reflected(contact, normal);
        check(feedback.glow.isVisible() && feedback.glow.getOpacity() < brightness
                && feedback.glow.getRadius() < radius, "smaller, softer ordinary parry light");
        tick(3);
        snapshot("ordinary-parry-combo");
        for (int expected = 3; expected <= 12; expected++) {
            // Hit stop delays shield age, so keep every contact in the ordinary parry window.
            var next = shield.intercept(.08, true);
            check(next.combo() == expected, "successive parries increment the combo");
            world.reflected(contact, next);
        }
        var number = (javafx.scene.text.Text)feedback.badge.getChildren().stream()
                .filter(javafx.scene.text.Text.class::isInstance).findFirst().orElseThrow();
        check(number.getText().equals("12") && feedback.badge.getLayoutBounds().getWidth() < 34,
                "double-digit combo stays compact");
        double peak = feedback.badge.getOpacity();
        tick(18);
        check(feedback.badge.getOpacity() < peak && feedback.badge.isVisible(), "combo fades in place");
        tick(16);
        check(!feedback.glow.isVisible() && !feedback.badge.isVisible(), "parry effects expire");
        getInput().mockButtonRelease(javafx.scene.input.MouseButton.SECONDARY);
        check(!shield.raised(),"shield lowers on release");
        System.out.println("DEFENSE PASS: frozen movement and dash, enemy hit, poison, held shield and perfect parry feedback.");
    }

    public static void main(String[] args) {
        PlaythroughPreferences.isolate();
        Thread runner=new Thread(()->{
            try {
                for(int i=0;i<60;i++){
                    Thread.sleep(250);
                    FutureTask<Boolean> ready=new FutureTask<>(()->getPrimaryStage().getScene().getRoot().lookupAll(".button").stream().anyMatch(n->((Button)n).getText().equals("开始游戏")));
                    try{Platform.runLater(ready); if(ready.get(2,TimeUnit.SECONDS)) break;}catch(Exception ignored){}
                }
                FutureTask<Void> result=new FutureTask<>(()->{verify();return null;});
                Platform.runLater(result);
                // The room study replays every encounter, captures each layout and walks the exits.
                result.get(Boolean.getBoolean("demo.roomStudy") ? 420 : 150, TimeUnit.SECONDS);
                Platform.runLater(()->getGameController().exit());
            }catch(Throwable e){e.printStackTrace();System.exit(1);}
        });
        runner.setDaemon(true);runner.start();
        com.almasb.fxgl.app.GameApplication.launch(ChambyrinthApp.class,args);
    }
}

