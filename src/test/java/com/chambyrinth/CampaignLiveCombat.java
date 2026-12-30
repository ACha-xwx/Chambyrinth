package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import javafx.geometry.Point2D;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseEvent;

import java.util.*;
import static com.chambyrinth.GrassPlaythrough.*;
import static com.almasb.fxgl.dsl.FXGL.getInput;

/** Optional playtester. Observes actor positions and routes all actions through game input. */
final class CampaignLiveCombat {
    private static final int STALLED_DECISIONS = 90;
    private record Target(Point2D feet, Point2D aim, boolean melee, boolean winding, int hp) {}
    private record Threat(Point2D at, Point2D velocity) {}
    private final EnumSet<KeyCode> held=EnumSet.noneOf(KeyCode.class);
    private final ChambyrinthApp game;
    private final GrassBattle grass;
    private ArenaGrid grid;
    private final Set<SolidBounds> crates;
    private final SlimeEncounter slime;
    private final MillEncounter mill;
    private final PlayerVitals vitals;
    private final WeaponState guns;
    private final Point2D center;
    private final Object room;
    private final int stage;
    private final boolean canal;
    private Point2D previous=Point2D.ZERO;
    private int flank=1, stuck;
    private boolean firing;
    private int oldHp=-1, stale;

    @SuppressWarnings("unchecked")
    private CampaignLiveCombat(ChambyrinthApp game,GrassBattle grass,boolean boss) throws Exception {
        this.game=game;this.grass=grass;
        vitals=(PlayerVitals)field(game,"vitals");
        guns=(WeaponState)field(game,"weapons");
        crates=(Set<SolidBounds>)field(field(game,"shots"),"ordinaryCrates");
        stage=(int)field(game,"stageNumber");
        room=field(grass,"active");
        if(boss) {
            var battle=field(game,"boss");
            var model=field(battle,"model");
            slime=model instanceof SlimeEncounter s ? s : null;
            mill=model instanceof MillEncounter m ? m : null;
            var map=(GameMap)field(game,"gameMap");
            grid=new ArenaGrid(map.room(map.exitId()),(List<SolidBounds>)field(game,"solidBounds"));
        } else {
            slime=null;mill=null;
            grid=(ArenaGrid)field(room,"grid");
        }
        center=new Point2D(grid.room.centerX()*16,grid.room.centerY()*16);
        var layout = MeadowStudyLayout.forRoom(grid.room);
        canal = layout!=null && layout.hasBoat();
    }
    static void fight(ChambyrinthApp game,GrassBattle grass,boolean boss) throws Exception {
        new CampaignLiveCombat(game,grass,boss).play();
    }
    private Point2D feet() throws Exception {
        return new Point2D((double)field(game,"playerX"),(double)field(game,"playerY"));
    }
    private void keys(int x,int y) {
        var next=EnumSet.noneOf(KeyCode.class);
        if(x!=0) next.add(x>0?KeyCode.D:KeyCode.A);
        if(y!=0) next.add(y>0?KeyCode.S:KeyCode.W);
        for(var key:held) if(!next.contains(key))getInput().mockKeyRelease(key);
        for(var key:next) if(!held.contains(key))getInput().mockKeyPress(key);
        held.clear();held.addAll(next);
    }
    private List<Target> targets() throws Exception {
        var list=new ArrayList<Target>();
        if (mill!=null) {
            list.add(new Target(center,center.add(0,-16),true,false,(int)Math.ceil(mill.hp())));
        } else if(slime==null) {
            for(var actor:(List<?>)field(room,"actors")) {
                var mob=(GrassEnemy)field(actor,"mob");
                list.add(new Target(mob.feet,mob.feet.add(0,-12),!mob.kind.ranged(),
                        mob.action==GrassEnemy.Action.WINDUP,(int)Math.ceil(mob.hp)));
            }
        } else {
            for(var body:slime.bodies) if(body.alive()) {
                var box=slime.box(body);
                list.add(new Target(center.add(body.feet),center.add(box.x()+box.width()/2,box.y()+box.height()/2),
                        true,false,(int)Math.ceil(slime.total())));
            }
        }
        return list;
    }
    private List<Threat> threats() throws Exception {
        var list=new ArrayList<Threat>();
        if (mill!=null) {
            for (var k:mill.kernels()) list.add(new Threat(center.add(k.at()),k.velocity()));
        } else if(slime==null) {
            for(var missile:(List<?>)field(grass,"missiles")) {
                var bolt=(SeedBolt)field(missile,"bolt");
                if(!bolt.reflected) list.add(new Threat(bolt.position,new Point2D(Math.cos(bolt.angle),Math.sin(bolt.angle)).multiply(SeedBolt.SPEED)));
            }
        } else {
            for(var bolt:slime.bolts) if(!bolt.friendly) list.add(new Threat(center.add(bolt.at),bolt.velocity));
        }
        return list;
    }
    private boolean inside(Point2D pos) {
        return grid.walkable(pos) && grid.walkable(pos.add(5,0)) && grid.walkable(pos.add(-5,0))
                &&grid.walkable(pos.add(0,5)) && grid.walkable(pos.add(0,-5));
    }
    private void steer(Point2D feet,List<Target> actors,Target target,List<Threat> missiles) {
        if (canal && actors.size()==1 && grid.bankPosition(feet)*grid.bankPosition(target.feet())<0) {
            // A lone enemy across the water calls for approaching the shoreline to gain range.
            double along = grid.crosswise ? feet.getY()-center.getY() : feet.getX()-center.getX();
            double targetAlong = grid.crosswise ? target.feet().getY()-center.getY() : target.feet().getX()-center.getX();
            double shore = grid.bankPosition(feet);
            // If shoreline fire stalls, walk to the shuttle route and board as the deck passes.
            boolean cross = stale>48 && MeadowStudyLayout.forRoom(grid.room)==MeadowStudyLayout.SHUTTLE_YARD;
            double delta = (cross ? 0 : targetAlong)-along;
            int alongKey = Math.abs(delta)>9 ? (int)Math.signum(delta) : 0;
            int acrossKey = Math.abs(shore)>MeadowFerry.WATER_HALF+13 || cross && alongKey==0 ? (int)-Math.signum(shore) : 0;
            keys(grid.crosswise ? -acrossKey : alongKey,grid.crosswise ? alongKey : acrossKey);
            return;
        }
        if (!canal && slime==null && mill==null && stale>=STALLED_DECISIONS && !grid.sight(feet,target.feet)) {
            Point2D step=grid.waypoint(feet,target.feet).subtract(feet);
            if (step.magnitude()>6) {
                keys(Math.abs(step.getX())>4?(int)Math.signum(step.getX()):0,
                        Math.abs(step.getY())>4?(int)Math.signum(step.getY()):0);
                return;
            }
        }
        int dx=0,dy=0;double best=-Double.MAX_VALUE;
        Point2D radial=feet.subtract(center).normalize();
        for(int x=-1;x<=1;x++) for(int y=-1;y<=1;y++) {
            Point2D dir=new Point2D(x,y).normalize(),future=feet.add(dir.multiply(28));
            if(!inside(future)||!grid.sight(feet,future)) continue;
            double safety=actors.stream().filter(Target::melee).mapToDouble(t->future.distance(t.feet)).min().orElse(120);
            double ideal=slime==null && mill==null?(stale>40?44:(guns.energy()>0?83:55)):81;
            double score=Math.min(safety,80)*1.9-Math.abs(future.distance(target.feet)-ideal)*.65
                    +(grid.sight(future.add(0,-12),target.aim)?38:0)+dir.dotProduct(-radial.getY(),radial.getX())*flank*17;
            // Avoid choosing a cul-de-sac just because the first short step looks safe.
            if(!inside(future.add(dir.multiply(20)))) score-=55;
            for(var enemy:actors) if(enemy.melee) score-=Math.max(0,49-future.distance(enemy.feet))*1.6;
            double trapDistance=grid.spikeSites.stream().mapToDouble(site -> future.distance(site.at()))
                    .min().orElse(Double.POSITIVE_INFINITY);
            score-=Math.max(0,28-trapDistance)*4;
            if(slime!=null && slime.goo!=null && future.distance(center.add(slime.goo))<31) score-=65;
            if(x==0&&y==0)score-=22;
            for(var threat:missiles){
                Point2D relative=threat.at.subtract(feet);
                Point2D velocity=threat.velocity.subtract(dir.multiply(ChambyrinthApp.PLAYER_SPEED));
                double t=Math.clamp(-relative.dotProduct(velocity)/Math.max(1,velocity.dotProduct(velocity)),0,.28);
                score-=Math.max(0,28-relative.add(velocity.multiply(t)).magnitude())*3;
            }
            if(slime!=null && slime.orb!=null && guns.energy()<75)score-=future.distance(center.add(slime.orb))*2.1;
            if(score>best){best=score;dx=x;dy=y;}
        }
        if(best==-Double.MAX_VALUE) {
            // If combat began in the doorway, step fully into its interior before circling.
            Point2D inward=center.subtract(feet);
            if(Math.abs(inward.getX())>Math.abs(inward.getY()))dx=(int)Math.signum(inward.getX());
            else dy=(int)Math.signum(inward.getY());
        }
        keys(dx,dy);
        double nearestMelee=actors.stream().filter(Target::melee).mapToDouble(t->feet.distance(t.feet)).min().orElse(Double.POSITIVE_INFINITY);
        boolean immediate=actors.stream().anyMatch(t->t.melee&&feet.distance(t.feet)<(t.winding?68:56));
        if(nearestMelee<52 && (dx!=0||dy!=0))press(KeyCode.SPACE);
    }
    private void decide() throws Exception {
        var feet=feet();var actors=targets();
        int hp=actors.stream().mapToInt(Target::hp).sum();
        stale=hp==oldHp?stale+1:0;
        if (slime==null && mill==null && stale>=STALLED_DECISIONS) grid=(ArenaGrid)field(room,"grid");
        oldHp=hp;
        if(stale>0&&stale%36==0)flank=-flank;
        if(actors.isEmpty()){
            if(firing)release(0,0);
            firing=false;
            var spike=grid.spikeSites.stream().map(ArenaGrid.SpikeSite::at)
                    .min(Comparator.comparingDouble(feet::distance)).orElse(null);
            if (spike!=null && feet.distance(spike)<18) {
                var away=feet.subtract(spike);
                if (Math.abs(away.getX())>Math.abs(away.getY())) keys(away.getX()<0 ? -1 : 1,0);
                else keys(0,away.getY()<0 ? -1 : 1);
            } else keys(0,0);
            return;
        }
        stuck=previous.distance(feet)<1?stuck+1:0;
        if(stuck>=8){flank=-flank;stuck=0;}
        previous=feet;
        Target target=actors.stream().min(Comparator.comparingDouble(t->feet.distance(t.feet)
                +(grid.sight(feet,t.feet)?0:180)+t.hp*.15-(t.melee?92:0)-(t.winding?52:0))).orElseThrow();
        double dist=feet.distance(target.feet);
        if(dist<94 && guns.unlockedWeapons().contains(WeaponState.Profile.SHOTGUN))press(KeyCode.DIGIT2);
        if(dist>112)press(KeyCode.DIGIT1);
        Point2D aim=(slime==null && mill==null && stale>28)?target.feet.add(0,-2):target.aim;
        mouse(MouseEvent.MOUSE_MOVED,aim.getX(),aim.getY());
        // Open a firing lane through destructible crates if circling cover stops making progress.
        Point2D origin=feet.add(0,-12), line=aim.subtract(origin);
        boolean breakCover=stale>=STALLED_DECISIONS && crates.stream().anyMatch(crate ->
                crate.hit(origin.getX(),origin.getY(),line.getX(),line.getY())<=1);
        boolean inRange=dist<=(guns.energy()==0?105:guns.equipped().range+9)
                && (grid.sight(feet,target.feet) || breakCover);
        if(inRange&&!firing)hold(aim.getX(),aim.getY());
        if(!inRange&&firing)release(target.aim.getX(),target.aim.getY());
        firing=inRange;
        var missiles=threats();
        steer(feet,actors,target,missiles);
        // Press the normal secondary action when an incoming volley is about to arrive.
        var shield=(ReflectShield)field(game,"reflect");
        if(!shield.broken() && !shield.releasing() && !shield.raised()) {
            var chest=feet.add(0,-10);
            var incoming=missiles.stream().filter(m->{
                Point2D delta=chest.subtract(m.at);
                double time=delta.dotProduct(m.velocity)/Math.max(1,m.velocity.dotProduct(m.velocity));
                return time>=0 && time<.20 && delta.subtract(m.velocity.multiply(time)).magnitude()<21;
            }).min(Comparator.comparingDouble(m->chest.distance(m.at)));
            if(incoming.isPresent()) {
                var p=incoming.get().at;
                mouse(MouseEvent.MOUSE_MOVED,p.getX(),p.getY());
                getInput().mockButtonPress(javafx.scene.input.MouseButton.SECONDARY);
            }
        }
    }
    private void play() throws Exception {
        int tickNo=0,initialEnergy=guns.energy(),minimumShield=vitals.shield();
        String id="stage="+stage+" room="+grid.room.id()+" "+grid.room.kind();
        try{
            while((slime==null && mill==null?grass.locked():!(boolean)field(game,"bossDefeated"))&&vitals.health()>0&&tickNo<18000){
                if(tickNo%5==0) {
                    getInput().mockButtonRelease(javafx.scene.input.MouseButton.SECONDARY);
                    decide();
                }
                tick(1);tickNo++;
                if (mill!=null && tickNo==187) snapshot("campaign-mill-attack");
                minimumShield=Math.min(minimumShield,vitals.shield());
            }
            String status=id+" steps="+tickNo+" health="+vitals.health()+" shield="+vitals.shield()
                    +" lowShield="+minimumShield+" energy="+initialEnergy+"->"+guns.energy()
                    +" enemies="+grass.enemyFeet().size();
            if(vitals.health()==0||tickNo>=18000){
                snapshot("campaign-live-"+System.getProperty("demo.seed","default")+"-stopped");
                throw new AssertionError("LIVE STOP "+status+" feet="+feet()+" targets="+targets());
            }
            System.out.println("LIVE CLEAR "+status);
        } finally {
            getInput().mockButtonRelease(javafx.scene.input.MouseButton.SECONDARY);
            keys(0,0);
            if(firing)release(0,0);
        }
    }
}
