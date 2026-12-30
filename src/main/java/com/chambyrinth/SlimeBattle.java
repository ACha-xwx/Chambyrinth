package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import java.util.ArrayList;
import java.util.List;

/** FXGL presentation and hit-box adapter for the final grassland encounter. */
final class SlimeBattle extends BossBattle {
    private static final int SIDE=480, HALF=SIDE/2;
    private static final double FINAL_CRYSTAL_HP=12, FINAL_CRYSTAL_DAMAGE=90;
    private static final List<Point2D> FINAL_CRYSTAL_POSITIONS=List.of(
            new Point2D(-145,-93),new Point2D(145,-93),new Point2D(0,160));
    static final int TRACK_WIDTH = SlimeBossHud.TRACK_WIDTH, TRACK_HEIGHT = SlimeBossHud.TRACK_HEIGHT;
    static final int HUD_WIDTH = SlimeBossHud.HUD_WIDTH, HUD_HEIGHT = SlimeBossHud.HUD_HEIGHT;
    private static final Color[] COLORS={Color.web("#7bdbb2"),Color.web("#bb91e8"),Color.web("#f9ad62")};
    private static final Color INK=Color.web("#263331"), CREAM=Color.web("#ffedba"), HOT=Color.web("#ff9d6d");
    private static final Color HEAL_GLINT = Color.web("#a4ffae");
    private final SlimeEncounter model;
    private final SlimeSweepView sweepView=new SlimeSweepView();
    private final SlimeMeterMotion bar;
    private final SlamDebris debris=new SlamDebris();
    private final Point2D center;
    private final ShotField shots;
    private final GrassBattle.World world;
    private final Runnable victory;
    private final List<Entity> entities=new ArrayList<>();
    private final Entity[] actors=new Entity[3];
    // Large enough for the 64 px giant frame at 2.7x, including its breathing animation.
    private final Canvas[] sprites=new Canvas[3];
    private final Image[][] sheets=new Image[3][3];
    private final double[] deathTime={-1,-1,-1}, lastScale={2.5,2.5,2.5};
    private final int[] facingRow=new int[3], deathFrame={-1,-1,-1};
    private final ColorAdjust corpseGray=new ColorAdjust(0,-.85,-.16,-.08);
    private final ColorAdjust amethystTint=new ColorAdjust(.32,.22,.03,0);
    private final Canvas ground=new Canvas(SIDE,SIDE), air=new Canvas(SIDE,SIDE);
    private static final class FinalCrystal {
        final Point2D at;
        double hp=FINAL_CRYSTAL_HP;
        boolean destroyed;
        FinalCrystal(Point2D at) { this.at=at; }
    }
    private final List<FinalCrystal> finalCrystals=new ArrayList<>(3);
    private final SlimeBossHud panel;
    private final SlimeEncounter.Events events;
    private SlimeEncounter.FinalArena arenaMode=SlimeEncounter.FinalArena.NONE;
    private Point2D iceVelocity=Point2D.ZERO;
    private boolean engaged, disposed, rewarded;
    private final Group energyTrail = new Group();
    private Node energyGauge;
    private Point2D trailStart=Point2D.ZERO;
    private double clock, energyRise, contactCooldown;
    private double victoryDelay=SlimeMeterMotion.HOLD+SlimeMeterMotion.FALL;

    SlimeBattle(Point2D center,ShotField shots,GrassBattle.World world,Runnable onVictory) {
        this(center, shots, world, onVictory, CampaignLoop.FIRST);
    }

    SlimeBattle(Point2D center, ShotField shots, GrassBattle.World world, Runnable onVictory, CampaignLoop loop) {
        model = new SlimeEncounter(loop);
        bar = new SlimeMeterMotion(model.maxTotalHealth());
        this.center=center;this.shots=shots;this.world=world;this.victory=onVictory;
        model.onVitalsChanged(bar);
        events=new SlimeEncounter.Events() {
            public void hurt(int damage) { world.hurt(damage); }
            public void energy() { world.reward(0,340);energyRise=.72; }
            public ReflectShield reflector() { return world.reflector(); }
            public void absorbed(Point2D at) { world.absorbed(center.add(at)); }
            public void reflected(Point2D at, ReflectShield.ContactResult result) { world.reflected(center.add(at),result); }
            public void freezePlayer(double duration) {world.freeze(duration);}
            public void poisonPlayer(double duration) {world.poisonPlayer(duration);}
            public void zoneDamage(SlimeEncounter.ZoneElement element) {world.bossZoneDamage(element);}
            public void specialFx(SlimeSpecials.Skill skill,Point2D at) {
                String id=switch(skill) {
                    case GEL, SPORES -> "ice/frost-nova";
                    case PILLARS -> "fire/flame-pillar";
                    default -> "nature/acid-splash";
                };
                var p=center.add(at);shots.effects.play(id,p.getX(),p.getY()-4,skill.radius*2,.46);
            }
            public void pass(SlimeEncounter.Bolt b,Point2D chest,Point2D end,boolean misses) {
                var from=center.add(b.at);
                var to=center.add(end);
                var player=center.add(chest);
                if (!b.finalFireball && !b.poisons && !b.freezes && shots.mods.mirror(player,from,to,null)) {
                    b.friendly=true;
                    b.velocity=b.velocity.multiply(-1);
                    b.nest=shots.mods.nest();
                } else if (misses && !b.grazed) b.grazed=shots.mods.graze(player,from,to,null);
            }
            public void returned(SlimeEncounter.Bolt b,SlimeEncounter.Body hit) {
                shots.mods.reflectedHit(b.nest,hit,null);
            }
            public void slamLanded(Point2D at) {
                debris.land(at,model.slamRadius(),world.particleStrength());
                world.slamImpact();
            }
        };
        entities.add(world.place(ground,center.add(-HALF,-HALF),4));
        entities.add(world.place(air,center.add(-HALF,-HALF),39000));
        for (var b:model.bodies) {
            int i=b.index;
            sheets[i][0]=sheet(i,"Idle"); sheets[i][1]=sheet(i,"Attack"); sheets[i][2]=sheet(i,"Death");
            sprites[i]=new Canvas(256,256);
            sprites[i].getGraphicsContext2D().setImageSmoothing(false);
            if(i==1) sprites[i].setEffect(amethystTint);
            actors[i]=world.place(new Group(sprites[i]),center.add(b.feet),20000);
            entities.add(actors[i]);
        }
        panel = new SlimeBossHud(new Image[]{sheets[0][0], sheets[1][0], sheets[2][0]});
        for(int i=0;i<6;i++) {
            var pixel=new javafx.scene.shape.Rectangle(i==0?7:4,i==0?7:4,i%2==0?CREAM:COLORS[0]);
            energyTrail.getChildren().add(pixel);
        }
        energyTrail.setManaged(false);
        energyTrail.setVisible(false);
        panel.getChildren().add(energyTrail);
        ground.setVisible(false);
        air.setVisible(false);
        model.bodies.forEach(this::drawBody);
    }
    boolean active() { return engaged && !disposed && !finished(); }
    @Override void clearHostileShots() { model.bolts.removeIf(b -> !b.friendly); }

    /** Arms the bodies already standing in the arena when the player crosses its threshold. */
    boolean activate() {
        if (engaged || disposed) return false;
        engaged = true;
        for (var body : model.bodies) {
            shots.trackVolleyHit(body, () -> worldBox(body), () -> model.total()>=model.maxTotalHealth(),
                    (damage, direction, critical, volley) ->
                    shots.oneHitKill() ? model.defeat() : model.damage(body, damage, volley));
            shots.trackBossHealth(body, () -> model.total() / model.maxTotalHealth());
        }
        ground.setVisible(true);
        air.setVisible(true);
        panel.setVisible(true);
        render();
        return true;
    }
    static Image sheet(int index,String action) {
        String id="Slime"+(index+1);
        String path="/art/boss/"+id+"/With_shadow/"+id+"_"+action+"_with_shadow.png";
        return new Image(java.util.Objects.requireNonNull(SlimeBattle.class.getResource(path),path).toExternalForm());
    }
    Node hud(String pixelFontFamily) {
        panel.setFontFamily(pixelFontFamily);
        return panel;
    }
    void aimEnergyTrailAt(Node gauge) { energyGauge = gauge; }
    boolean finished() { return model.formation==SlimeEncounter.Formation.CLEARED; }
    void completeRoom(Point2D player) {
        if (!active()) return;
        victoryDelay=0;
        model.defeat();
        update(0, player);
    }
    double walkMultiplier(Point2D player) { return model.movementMultiplier(player.subtract(center)); }
    boolean dashDisabled(Point2D player) { return model.dashDisabled(player.subtract(center)); }
    double dashDistanceMultiplier(Point2D player) {
        return inFinalArena(player) && arenaMode==SlimeEncounter.FinalArena.ICE ? 1.30 : 1;
    }
    Point2D adjustWalkingTravel(Point2D player,Point2D requested,double dt) {
        if(dt<=0 || !inFinalArena(player) || arenaMode!=SlimeEncounter.FinalArena.ICE) {
            iceVelocity=Point2D.ZERO;
            return requested;
        }
        Point2D desiredVelocity=requested.multiply(1/dt);
        double response=1-Math.exp(-5*dt);
        iceVelocity=iceVelocity.add(desiredVelocity.subtract(iceVelocity).multiply(response));
        return requested.add(iceVelocity.multiply(dt*.22));
    }
    private boolean inFinalArena(Point2D player) {
        return player.subtract(center).magnitude()<=SlimeEncounter.EDGE+8;
    }

    private void syncFinalArena() {
        var next=model.finalArena();
        if(next==arenaMode) return;
        clearFinalArena();
        arenaMode=next;
        if(next!=SlimeEncounter.FinalArena.POISON) return;
        for(Point2D at:FINAL_CRYSTAL_POSITIONS) {
            var crystal=new FinalCrystal(at);
            finalCrystals.add(crystal);
            shots.trackHit(crystal,()->new SolidBounds(center.getX()+crystal.at.getX()-11,
                            center.getY()+crystal.at.getY()-24,22,28),
                    (amount,direction,critical)->damageFinalCrystal(crystal,amount));
        }
    }

    private double damageFinalCrystal(FinalCrystal crystal,double amount) {
        if(crystal.destroyed || arenaMode!=SlimeEncounter.FinalArena.POISON) return 0;
        double damage=Math.min(crystal.hp,amount);
        crystal.hp-=damage;
        if(crystal.hp<=0) {
            crystal.destroyed=true;
            world.sound(GameSound.BOSS_PHASE);
            shots.untrack(crystal);
            Point2D at=center.add(crystal.at);
            shots.effects.play("nature/spore-burst",at.getX(),at.getY()-8,76,.54);
            model.damageFromFinalArena(FINAL_CRYSTAL_DAMAGE);
        }
        return damage;
    }

    private void clearFinalArena() {
        for(var crystal:finalCrystals) shots.untrack(crystal);
        finalCrystals.clear();
        iceVelocity=Point2D.ZERO;
        arenaMode=SlimeEncounter.FinalArena.NONE;
    }
    private SolidBounds worldBox(SlimeEncounter.Body b) {
        SolidBounds box=model.box(b);
        return new SolidBounds(center.getX()+box.x(),center.getY()+box.y(),box.width(),box.height());
    }
    void update(double dt, Point2D playerFeet) {
        if(disposed || rewarded) return;
        if (!engaged) {
            int lastFrame = (int)(clock * 7);
            clock += dt;
            if ((int)(clock * 7) != lastFrame) model.bodies.forEach(this::drawBody);
            return;
        }
        bar.advance(dt);
        debris.advance(dt);
        int pulse=model.pulseCount;
        Point2D oldOrb=model.orb;
        var previousMove=model.move;
        boolean sweepWarning=previousMove==SlimeEncounter.Move.SWEEP && model.time<model.warning;
        int previousAlive=model.alive;
        var previousFormation=model.formation;
        var previousSupport=model.support;
        model.update(dt,playerFeet.subtract(center),events);
        syncFinalArena();
        if(previousMove!=model.move && model.move==SlimeEncounter.Move.SWEEP) world.sound(GameSound.WARNING);
        if(sweepWarning && model.move==SlimeEncounter.Move.SWEEP && model.time>=model.warning)
            world.sound(GameSound.BOSS_SWEEP);
        if(model.alive<previousAlive || (previousFormation!=model.formation && model.formation==SlimeEncounter.Formation.GIANT))
            world.sound(GameSound.BOSS_PHASE);
        if(previousSupport!=model.support && model.support!=SlimeEncounter.Support.NONE)
            world.sound(GameSound.BOSS_SUPPORT);
        contactCooldown=Math.max(0,contactCooldown-dt);
        if(contactCooldown<=0 && model.touchesPlayer(playerFeet.subtract(center))) {
            events.hurt(1);
            contactCooldown=.72;
        }
        if(model.pulseCount!=pulse) GameSound.BOSS_PULSE.play();
        if(energyRise==.72 && oldOrb!=null) {
            trailStart=panel.sceneToLocal(air.localToScene(oldOrb.add(HALF,HALF)));
        }
        clock+=dt;energyRise=Math.max(0,energyRise-dt);
        if(finished()) {
            victoryDelay-=dt;
            if(victoryDelay<=0) {
                for(var b:model.bodies) drawCorpse(b,true);
                ground.setVisible(false);
                air.setVisible(false);
                panel.setVisible(false);
                clearFinalArena();
                rewarded=true;
                victory.run();
                return;
            }
        }
        render();
    }
    void dispose() {
        if(disposed) return;
        disposed=true;
        clearFinalArena();
        for(var b:model.bodies) shots.untrack(b);
        entities.forEach(world::remove);entities.clear();
        panel.setVisible(false);
    }
    private void render() {
        GraphicsContext floor=layer(ground), fx=layer(air);
        renderFloor(floor);
        drawSpecial(floor,fx);
        if(model.move==SlimeEncounter.Move.SWEEP)
            sweepView.draw(fx,model.sweepAxis,model.time-model.warning,model.warning);
        debris.draw(floor,fx);
        for(var b:model.bodies) {
            if(!b.alive()) {drawCorpse(b,false);continue;}
            drawBody(b);
            double scale=lastScale[b.index];
            if(b.lift>1 || model.settling>0) {
                floor.setFill(Color.web("#1e322d",.38));
                floor.fillOval(b.feet.getX()-8*scale,b.feet.getY()-2.5*scale,16*scale,4.5*scale);
            }
            if(model.hasSuperArmor(b)) {
                double edge=12*scale;
                double x=Math.rint(b.feet.getX()), y=Math.rint(b.feet.getY()-6*scale);
                fx.setFill(HOT);
                fx.fillRect(x-edge-2,y,3,12);
                fx.fillRect(x+edge-1,y,3,12);
                fx.setFill(CREAM);
                fx.fillRect(x-edge-2,y,7,2);
                fx.fillRect(x+edge-5,y,7,2);
            }
            if(b.enraged) {
                Point2D p=b.feet.add(0,-model.box(b).height()-b.lift-5);
                fx.setFill(b.shift>0?CREAM:HOT);
                stamp(fx,p.getX(),p.getY()-3,2);
                stamp(fx,p.getX()-4,p.getY(),1);stamp(fx,p.getX()+4,p.getY(),1);
            }
            if(b==model.caster) drawSupport(fx,b);
        }
        if(model.goo!=null && model.gooAge<SlimeEncounter.GOO_WARNING) {
            double t=model.gooAge/SlimeEncounter.GOO_WARNING;
            Point2D p=model.gooFrom.interpolate(model.goo,t);
            double y=p.getY()-24*4*t*(1-t);
            diamond(fx,p.getX(),y,4,INK);
            diamond(fx,p.getX(),y,3,COLORS[0]);
            stamp(fx,p.getX(),y-1,1);
        }
        if(model.orb!=null) {
            Point2D p=model.orb;
            double bob=Math.rint(Math.sin(clock*5)*2);
            diamond(fx,p.getX(),p.getY()+bob,7,INK);
            diamond(fx,p.getX(),p.getY()+bob,5,Color.web("#efda74"));
            diamond(fx,p.getX(),p.getY()+bob-1,2,CREAM);
            ring(floor,p,9,1,Color.web("#dbc87e"));
        }
        for(var b:model.bolts) {
            fx.setGlobalAlpha(b.fade>0?Math.min(1,b.fade/.18):1);
            Point2D v=b.velocity.normalize(), p=b.at;
            Point2D tail=p.subtract(v.multiply(b.finalFireball?9:5));
            fx.setFill(b.finalFireball?Color.web("#ff8f52"):b.friendly?COLORS[0]:HOT);
            stamp(fx,tail.getX(),tail.getY(),b.finalFireball?2:1);
            if(b.finalFireball) ring(fx,p,8,2,Color.web("#ffd37a",.8));
            int element = b.freezes ? 0 : b.poisons ? 1 : 2;
            if (b.marked) ring(fx,p,7,1,CREAM);
            drawElementMotif(fx,element,p.getX(),p.getY(),7,b.friendly ? CREAM : COLORS[element]);
        }
        fx.setGlobalAlpha(1);
        panel.render(model, bar, clock, energyRise);
        energyTrail.setVisible(energyRise>0);
        if(energyRise>0) {
            Point2D target = null;
            if (energyGauge != null && energyGauge.getScene() != null) {
                var bounds = energyGauge.getBoundsInLocal();
                target = panel.sceneToLocal(energyGauge.localToScene(bounds.getCenterX(), bounds.getCenterY()));
            }
            if (target == null) target = panel.parentToLocal(32, 454);
            if (target == null) return;
            int i=0;
            for(Node pixel:energyTrail.getChildren()) {
                double t=Math.clamp((1-energyRise/.72)*1.3-i*.045,0,1);
                Point2D q=trailStart.interpolate(target,t*t);
                pixel.relocate(Math.rint(q.getX() - pixel.getLayoutBounds().getWidth() / 2),
                        Math.rint(q.getY() - 32 * Math.sin(Math.PI * t) - pixel.getLayoutBounds().getHeight() / 2));
                pixel.setOpacity(1-t*.45);
                i++;
            }
        }
    }
    private void drawBody(SlimeEncounter.Body b) {
        int i=b.index;Canvas view=sprites[i];
        double scale=model.scale(b);
        lastScale[i]=scale;
        var independent=model.independentAttacks.stream().filter(action->action.body==b).findFirst().orElse(null);
        double attackElapsed=independent!=null
                ? independent.age-independent.delay-independent.warning()+.27
                : model.time-model.warning+.27;
        boolean attacking=independent!=null
                ? attackElapsed>=0
                : (b==model.attacker || b==model.partner) && model.move!=SlimeEncounter.Move.NONE
                        && attackElapsed>=0;
        Image image=sheets[i][attacking?1:0];
        int columns=(int)image.getWidth()/64;
        int col=attacking?attackFrame(columns,attackElapsed):
                (int)(clock*7+i*2)%columns;
        Point2D facing=independent!=null?independent.aim:
                b==model.partner && model.move==SlimeEncounter.Move.CROSS ? model.crossAim:model.aim;
        int row=!engaged?0:Math.abs(facing.getX())>Math.abs(facing.getY())
                ?(facing.getX()<0?2:3):(facing.getY()<0?1:0);
        facingRow[i]=row;
        double squash=1+Math.sin(clock*8+i*1.1)*.025;
        if(model.settling>0 && model.settling<.13) squash+=.15*Math.sin(Math.PI*model.settling/.13);
        int width=(int)Math.round(scale*64*squash),height=(int)Math.round(scale*64/squash);
        var pixels=view.getGraphicsContext2D();
        pixels.clearRect(0,0,view.getWidth(),view.getHeight());
        pixels.drawImage(image,col*64,row*64,64,64,0,0,width,height);
        view.relocate(-Math.round(width*.5),-Math.round(height*42./64+b.lift));
        actors[i].setPosition(center.add(Math.rint(b.feet.getX()),Math.rint(b.feet.getY())));
        actors[i].setZIndex(20000+(int)Math.round(center.getY()+b.feet.getY())+(b.stacked?i*60:0));
        view.setOpacity(b.flash>0?.62:1);
    }
    static int attackFrame(int columns,double elapsed) {
        return (int)(Math.max(0,elapsed)*12)%columns;
    }
    private void drawCorpse(SlimeEncounter.Body body,boolean finish) {
        int i=body.index;
        if(deathTime[i]<0) {
            deathTime[i]=clock;
            shots.untrack(body);
            actors[i].setPosition(center.add(Math.rint(body.feet.getX()),Math.rint(body.feet.getY())));
            actors[i].setZIndex(5);
        }
        Image image=sheets[i][2];
        int last=(int)(image.getWidth()/64)-1;
        int frame=finish?last:Math.min(last,(int)((clock-deathTime[i])*18));
        if(frame==deathFrame[i]) return;
        deathFrame[i]=frame;
        var view=sprites[i];
        var pixels=view.getGraphicsContext2D();
        int size=(int)Math.round(lastScale[i]*64);
        pixels.clearRect(0,0,view.getWidth(),view.getHeight());
        pixels.drawImage(image,frame*64,facingRow[i]*64,64,64,0,0,size,size);
        view.relocate(-Math.round(size*.5),-Math.round(size*42./64));
        view.setOpacity(frame==last?.78:1);
        if(frame==last) view.setEffect(corpseGray);
    }
    private void drawSupport(GraphicsContext g,SlimeEncounter.Body body) {
        double progress=1-model.castTimeLeft/SlimeEncounter.CAST_TIME;
        Point2D middle=body.feet.add(0,-model.box(body).height()*.65);
        boolean heal=model.support==SlimeEncounter.Support.MEND;
        int radius=(int)Math.round(28-15*progress);
        for(int i=0;i<6;i++) {
            double a=i*Math.PI/3+progress*1.4;
            double x=Math.rint(middle.getX()+radius*Math.cos(a));
            double y=Math.rint(middle.getY()+radius*.65*Math.sin(a)-5*progress);
            if(heal) {
                g.setFill(HEAL_GLINT);g.fillRect(x-2,y,5,1);g.fillRect(x,y-2,1,5);
            } else diamond(g,x,y,3,CREAM);
        }
    }
    private GraphicsContext layer(Canvas layer) {
        var g=layer.getGraphicsContext2D();g.setTransform(1,0,0,1,0,0);g.clearRect(0,0,SIDE,SIDE);
        g.translate(HALF,HALF);g.setImageSmoothing(false);return g;
    }
    private void stamp(GraphicsContext g,double x,double y,int radius) {
        g.fillRect(Math.rint(x)-radius,Math.rint(y)-radius,2*radius,2*radius);
    }
    private void diamond(GraphicsContext g,double x,double y,int r,Color color) {
        g.setFill(color);
        for(int dy=-r;dy<=r;dy++) {
            int dx=r-Math.abs(dy);g.fillRect(Math.rint(x)-dx,Math.rint(y)+dy,dx*2+1,1);
        }
    }
    private void ring(GraphicsContext g,Point2D c,double r,int step,Color color) {
        g.setFill(color);
        for(int i=0;i<72;i+=step) {
            double t=i*Math.PI/36;stamp(g,c.getX()+r*Math.cos(t),c.getY()+r*Math.sin(t),1);
        }
    }
    private void lane(GraphicsContext g,Point2D start,Point2D dir,double length,double width) {
        Point2D normal=SlimeEncounter.rotate(dir,90);
        for(int d=3;d<length;d+=3) {
            Point2D c=start.add(dir.multiply(d));
            if(c.magnitude()>SlimeEncounter.EDGE) continue;
            boolean hatch=d%18<6;
            for(int sign:new int[]{-1,1}) {
                Point2D edge=c.add(normal.multiply(sign*width));
                g.setFill(Color.web("#743f48"));stamp(g,edge.getX(),edge.getY(),1);
                if(hatch) {
                    g.setFill(CREAM);stamp(g,edge.getX(),edge.getY(),1);
                    if(width>5) {
                        Point2D inside=edge.subtract(normal.multiply(sign*3)).subtract(dir.multiply(2));
                        g.setFill(HOT);stamp(g,inside.getX(),inside.getY(),1);
                    }
                }
            }
        }
    }
    private void renderFloor(GraphicsContext g) {
        for(var action:model.independentAttacks) drawIndependentWarning(g,action);
        drawSlamZones(g);
        if(model.goo!=null) drawGoo(g);
        drawFinalArenaFloor(g);
        if(model.move==SlimeEncounter.Move.NONE) return;
        double elapsed=model.time-model.warning;
        boolean telegraph=elapsed<0;
        switch(model.move) {
            case RINGS -> {
                if(elapsed>.55) return;
                Point2D c=(elapsed<0?model.attacker:model.partner).feet.add(0,-8);
                Point2D dir=SlimeEncounter.rotate(model.aim,elapsed<0?0:45);
                for(int i=SlimeEncounter.RING_FIRST_LANE;i<=SlimeEncounter.RING_BULLETS-SlimeEncounter.RING_FIRST_LANE;i++) {
                    Point2D v=SlimeEncounter.rotate(dir,i*360.0/SlimeEncounter.RING_BULLETS);
                    Point2D p=c.add(v.multiply(17*model.scale(model.attacker)));g.setFill(HOT);stamp(g,p.getX(),p.getY(),1);
                }
                for(int sign:new int[]{-1,1}) lane(g,c,SlimeEncounter.rotate(dir,sign*(SlimeEncounter.RING_FIRST_LANE-.5)*360.0/SlimeEncounter.RING_BULLETS),107,1);
            }
            case CROSS -> {
                if(telegraph) {
                    double halfWidth=SlimeEncounter.CROSS_LANES_PER_SIDE*SlimeEncounter.CROSS_LANE_SPACING+1;
                    lane(g,model.origin,model.aim,380,halfWidth);
                    lane(g,model.partner.feet,model.crossAim,380,halfWidth);
                }
            }
            case SLAM -> {
                Point2D p=model.mark;g.setFill(Color.web("#b75555",.25));
                double radius=model.slamRadius();
                g.fillOval(p.getX()-radius,p.getY()-radius,2*radius,2*radius);
                ring(g,p,radius,1,INK);ring(g,p,radius-2,2,CREAM);
                double slamPhase=model.formation==SlimeEncounter.Formation.GIANT && elapsed>=0
                        ?elapsed%SlimeEncounter.ENRAGED_SLAM_INTERVAL:Math.max(0,elapsed);
                double flight=SlimeEncounter.SLAM_FLIGHT;
                if(slamPhase<flight) {
                    ring(g,p,Math.max(3,(radius-2)*slamPhase/flight),3,HOT);
                } else if(slamPhase<flight+.23) {
                    ring(g,p,radius+(slamPhase-flight)/.23*12,2,CREAM);
                }
            }
            case CHARGE -> {
                double impactAge=elapsed-model.chargeDuration();
                if(impactAge<0) lane(g,model.origin,model.aim,model.origin.distance(model.mark),model.chargeRadius());
                double inner=model.ruptureInner(), outer=model.ruptureOuter();
                ring(g,model.mark,inner,3,INK);
                ring(g,model.mark,outer,2,COLORS[2]);
                if(impactAge>=0) {
                    boolean erupt=impactAge>=SlimeEncounter.RUPTURE_DELAY;
                    double radius=inner+(outer-inner)*Math.clamp(impactAge/SlimeEncounter.RUPTURE_DELAY,0,1);
                    ring(g,model.mark,radius,1,erupt?CREAM:HOT);
                    for(int i=0;i<12;i++) {
                        Point2D ray=SlimeEncounter.rotate(model.aim,i*30);
                        for(double d=inner+3;d<=radius-2;d+=3) {
                            Point2D p=model.mark.add(ray.multiply(d)).add(d%2==0?2:0,0);
                            g.setFill(erupt?HOT:INK);stamp(g,p.getX(),p.getY(),1);
                        }
                    }
                }
            }
            case FAN -> {
                if(telegraph) {
                    double spread=(model.fanCount(model.attacker.enraged)-1)*SlimeEncounter.FAN_STEP/2;
                    double offset=model.second?SlimeEncounter.FAN_STEP/2:0;
                    for(int sign:new int[]{-1,1}) lane(g,model.origin.add(0,-9),SlimeEncounter.rotate(model.aim,offset+sign*spread),86,0);
                }
                if(elapsed<SlimeEncounter.CRYSTAL_DELAY) {
                    for(int sign:new int[]{-1,1}) {
                        Point2D source=model.crystalSource(sign);
                        diamond(g,source.getX(),source.getY(),4,INK);
                        diamond(g,source.getX(),source.getY(),3,COLORS[1]);
                        for(int i=1;i<8;i++) {
                            Point2D p=source.interpolate(model.mark,i/8.);
                            g.setFill(COLORS[1]);stamp(g,p.getX(),p.getY(),1);
                        }
                    }
                    ring(g,model.mark,6,6,CREAM);
                }
            }
            default -> { }
        }
    }

    private void drawFinalArenaFloor(GraphicsContext g) {
        if(arenaMode==SlimeEncounter.FinalArena.ICE) {
            int edge=(int)SlimeEncounter.EDGE;
            g.setFill(Color.web("#73c8e9",.10));
            for(int y=-edge;y<=edge;y+=16)
                for(int x=-edge;x<=edge;x+=16)
                    if(x*x+y*y<=SlimeEncounter.EDGE*SlimeEncounter.EDGE) g.fillRect(x,y,16,16);
            g.setStroke(Color.web("#d7f8ff",.30));g.setLineWidth(1);
            for(int y=-192;y<=192;y+=24) {
                for(int x=-192;x<=192;x+=24) if(x*x+y*y<SlimeEncounter.EDGE*SlimeEncounter.EDGE) {
                    g.strokeLine(x-5,y,x+5,y);
                    if((x-y)%48==0) g.strokeLine(x,y-4,x,y+4);
                }
            }
            for(int i=0;i<7;i++) {
                double t=model.finalArenaAge()*1.35+i*Math.PI*2/7;
                Point2D ray=new Point2D(Math.cos(t),Math.sin(t));
                Point2D at=ray.multiply(130+(i%3)*18);
                g.setFill(Color.web("#e5fbff",.56));stamp(g,at.getX(),at.getY(),1);
            }
        } else if(arenaMode==SlimeEncounter.FinalArena.POISON) {
            for(var crystal:finalCrystals) drawFinalCrystal(g,crystal);
        } else if(arenaMode==SlimeEncounter.FinalArena.FIRE) {
            int pulse=(int)Math.floor(model.finalArenaAge()*6)%3;
            for(int i=0;i<SlimeEncounter.FINAL_FIRE_VENTS.size();i++)
                drawFireVent(g,SlimeEncounter.FINAL_FIRE_VENTS.get(i),i==pulse);
        }
    }

    private void drawFinalCrystal(GraphicsContext g,FinalCrystal crystal) {
        Point2D at=crystal.at;
        ring(g,at,17,1,Color.web("#4d315c",.9));
        if(crystal.destroyed) {
            g.setFill(Color.web("#d4a2e5",.45));
            for(int i=-1;i<=1;i++) diamond(g,at.getX()+i*5,at.getY()+3,2,Color.web("#d4a2e5",.45));
            return;
        }
        double pulse=.5+.5*Math.sin(model.finalArenaAge()*5+at.getX());
        ring(g,at,20,2,Color.web("#d7a4f4",.35+.30*pulse));
        diamond(g,at.getX(),at.getY()-5,10,Color.web("#573564"));
        diamond(g,at.getX(),at.getY()-7,8,Color.web("#ad71d5"));
        diamond(g,at.getX(),at.getY()-10,5,Color.web("#e4b3f4"));
        diamond(g,at.getX()-3,at.getY()-12,2,Color.web("#fff0ff"));
        g.setFill(Color.web("#f2dcff"));
        g.fillRect(at.getX()-10,at.getY()+12,6,2);
        g.fillRect(at.getX()+4,at.getY()+12,6,2);
        double health=crystal.hp/FINAL_CRYSTAL_HP;
        g.setFill(Color.web("#422d4b"));g.fillRect(at.getX()-12,at.getY()+18,24,3);
        g.setFill(Color.web("#d7a4f4"));g.fillRect(at.getX()-12,at.getY()+18,24*health,3);
    }

    private void drawFireVent(GraphicsContext g,Point2D at,boolean active) {
        g.setStroke(Color.web("#452f35",.95));g.setLineWidth(7);
        g.strokeLine(at.getX()-13,at.getY()+6,at.getX()-4,at.getY()-2);
        g.strokeLine(at.getX()-4,at.getY()-2,at.getX()+3,at.getY()+3);
        g.strokeLine(at.getX()+3,at.getY()+3,at.getX()+14,at.getY()-7);
        g.setStroke(Color.web(active?"#ffd17b":"#b05c49",active?.88:.48));g.setLineWidth(2);
        g.strokeLine(at.getX()-13,at.getY()+6,at.getX()-4,at.getY()-2);
        g.strokeLine(at.getX()-4,at.getY()-2,at.getX()+3,at.getY()+3);
        g.strokeLine(at.getX()+3,at.getY()+3,at.getX()+14,at.getY()-7);
        if(active) {
            diamond(g,at.getX(),at.getY()-5,5,Color.web("#ffb064",.7));
            diamond(g,at.getX(),at.getY()-7,2,CREAM);
        }
    }
    static void drawElementMotif(GraphicsContext g,int element,double x,double y,int size,Color core) {
        var motif = switch (element) {
            case 0 -> PixelMotif.CRYSTAL;
            case 1 -> PixelMotif.SPORES;
            case 2 -> PixelMotif.STAR;
            default -> throw new IllegalArgumentException("Unknown slime element");
        };
        g.setImageSmoothing(false);
        motif.draw(g,x-1,y,size,INK);
        motif.draw(g,x+1,y,size,INK);
        motif.draw(g,x,y-1,size,INK);
        motif.draw(g,x,y+1,size,INK);
        motif.draw(g,x,y,size,core);
    }

    private void drawIndependentWarning(GraphicsContext g,SlimeEncounter.IndependentAttack action) {
        double elapsed=action.age-action.delay;
        Color tint=COLORS[action.body.index];
        double warning=action.warning();
        if(elapsed<0) return;
        if(action.move==SlimeEncounter.Move.FAN) {
            if(!action.released && elapsed<warning) {
                double spread=(model.fanCount(false)-1)*SlimeEncounter.FAN_STEP/2;
                for(int sign:new int[]{-1,1})
                    lane(g,action.origin.add(0,-9),SlimeEncounter.rotate(action.aim,sign*spread),86,0);
            } else if(action.released && !action.followupReleased) {
                Point2D side=SlimeEncounter.rotate(action.aim,90);
                for(int sign:new int[]{-1,1}) {
                    Point2D source=action.origin.add(0,-9).add(side.multiply(24*sign));
                    Point2D direction=action.mark.subtract(source).normalize();
                    lane(g,source,direction,source.distance(action.mark),0);
                }
                ring(g,action.mark,6,6,tint);
                drawElementMotif(g,action.body.index,action.mark.getX(),action.mark.getY(),7,CREAM);
            }
            return;
        }
        if(action.released) return;
        if(action.move==SlimeEncounter.Move.SLAM) {
            if(elapsed>warning+SlimeEncounter.SLAM_FLIGHT) return;
            double radius=18*model.scale(action.body);
            g.setFill(Color.color(tint.getRed(),tint.getGreen(),tint.getBlue(),.22));
            g.fillOval(action.mark.getX()-radius,action.mark.getY()-radius,2*radius,2*radius);
            ring(g,action.mark,radius,2,tint);
            drawElementMotif(g,action.body.index,action.mark.getX(),action.mark.getY(),7,CREAM);
        } else {
            double duration=action.origin.distance(action.mark)/460;
            if(elapsed<warning) lane(g,action.origin,action.aim,action.origin.distance(action.mark),model.chargeRadius());
            double impact=elapsed-warning-duration;
            if (impact >= 0) {
                ring(g,action.mark,model.ruptureOuter(),2,tint);
                drawElementMotif(g,action.body.index,action.mark.getX(),action.mark.getY(),7,CREAM);
            }
        }
    }
    private void drawGoo(GraphicsContext g) {
        Point2D p=model.goo;
        int x=(int)Math.round(p.getX()), y=(int)Math.round(p.getY());
        int radius=(int)SlimeEncounter.GOO_RADIUS;
        if(model.gooAge<SlimeEncounter.GOO_WARNING) {
            ring(g,p,radius,3,Color.web("#315c70"));
            ring(g,p,radius,6,Color.web("#d7f8ff"));
            drawElementMotif(g,0,x,y,14,CREAM);
            return;
        }
        Color rim=Color.web("#315c70"), gel=Color.web("#7bd9eb",.80), glint=Color.web("#e1fbff");
        double remaining=SlimeEncounter.GOO_LIFETIME+SlimeEncounter.GOO_WARNING-model.gooAge;
        g.setGlobalAlpha(Math.min(1,.50+remaining));
        for(int row=-radius;row<=radius;row+=2) {
            int span=(int)Math.sqrt(radius*radius-row*row);
            int left=x-span+(int)Math.round(Math.sin(row*.43));
            int width=2*span+1+(int)Math.round(2*Math.cos(row*.37));
            g.setFill(rim);g.fillRect(left,y+row,width,2);
            if(width>5 && Math.abs(row)<radius-2) {
                g.setFill(gel);g.fillRect(left+2,y+row,width-4,2);
                if(row>10) {g.setFill(Color.web("#80cf92",.7));g.fillRect(left+3,y+row,width*.35,1);}
            }
        }
        g.setFill(Color.web("#b9f3f4"));g.fillRect(x-16,y-13,8,2);g.fillRect(x-19,y-11,4,2);
        g.fillRect(x+8,y+12,7,1);g.fillRect(x+14,y+10,4,2);
        for(int i=0;i<5;i++) {
            double angle=i*Math.PI*.4+.38;
            int bx=x+(int)Math.round(Math.cos(angle)*18), by=y+(int)Math.round(Math.sin(angle)*16);
            int h=(int)((clock*5+i)%4);
            g.setFill(glint);g.fillRect(bx,by-h,3,1);g.fillRect(bx-1,by-h+1,1,2);
        }
        drawElementMotif(g,0,x,y,7,glint);
        g.setGlobalAlpha(1);
    }
    private void drawSlamZones(GraphicsContext g) {
        for(var zone:model.slamZones) {
            Color tint=switch(zone.element) {
                case ICE -> Color.web("#a8eaff");
                case POISON -> Color.web("#bd83df");
                case FIRE -> Color.web("#ff8955");
            };
            double fade=Math.min(1,(SlimeEncounter.SLAM_ZONE_LIFETIME-zone.age)/.35);
            double radius=SlimeEncounter.SLAM_ZONE_RADIUS;
            g.setGlobalAlpha(.16*Math.max(0,fade));
            g.setFill(tint);
            g.fillOval(zone.center.getX()-radius,zone.center.getY()-radius,radius*2,radius*2);
            g.setGlobalAlpha(.9*Math.max(0,fade));
            int element = zone.element.ordinal();
            ring(g,zone.center,radius,element == 1 ? 3 : 1,tint);
            int count = element == 0 ? 6 : 12;
            for (int i=0;i<count;i++) {
                double angle = i*2*Math.PI/count;
                double dx = Math.cos(angle), dy = Math.sin(angle);
                double x = zone.center.getX()+dx*(radius-4), y = zone.center.getY()+dy*(radius-4);
                g.setFill(CREAM);
                switch (zone.element) {
                    case ICE -> {
                        for (int j=0;j<=5;j++) stamp(g,x+dx*j,y+dy*j,1);
                    }
                    case POISON -> stamp(g,x,y,1);
                    case FIRE -> {
                        for (int j=-3;j<=3;j++) {
                            int length = 3-Math.abs(j);
                            stamp(g,x+dx*length-dy*j,y+dy*length+dx*j,1);
                        }
                    }
                }
            }
            drawElementMotif(g,element,zone.center.getX(),zone.center.getY(),14,CREAM);
        }
        g.setGlobalAlpha(1);
    }
    private void drawSpecial(GraphicsContext floor,GraphicsContext g) {
        var cast=model.specials;
        if(cast.skill==null) return;
        Color tint=COLORS[cast.skill.ordinal()/2];
        double active=cast.age-SlimeSpecials.WARNING;
        if(cast.skill==SlimeSpecials.Skill.SPORES || cast.skill==SlimeSpecials.Skill.SHARDS) {
            double spread=SlimeSpecials.SPECIAL_HALF_ANGLE;
            if(active<0) for(int sign:new int[]{-1,1}) {
                Point2D dir=SlimeEncounter.rotate(cast.aim,sign*spread);
                for(int step=12;step<116;step+=6) {
                    var p=cast.origin.add(dir.multiply(step));
                    if (p.magnitude()>SlimeEncounter.EDGE) continue;
                    if (step%42 == 0) drawElementMotif(g,cast.skill.ordinal()/2,p.getX(),p.getY(),7,CREAM);
                    else diamond(g,p.getX(),p.getY(),2,tint);
                }
            }
        } else if(cast.skill==SlimeSpecials.Skill.FIRE_RING) {
            SlimeFireRingView.draw(floor,g,cast.origin,active,world.particleStrength());
        } else for(int i=0;i<cast.marks.size();i++) {
            if(active>i*.43+.25) continue;
            var at=cast.marks.get(i);
            ring(g,at,cast.skill.radius,1,tint);
            ring(g,at,Math.max(3,cast.skill.radius*(1-Math.clamp((cast.age-i*.43)/SlimeSpecials.WARNING,0,1))),2,CREAM);
            drawElementMotif(g,cast.skill.ordinal()/2,at.getX(),at.getY(),14,CREAM);
        }
    }
}
