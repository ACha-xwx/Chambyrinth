package cn.zheguang.demo;

import com.almasb.fxgl.entity.Entity;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import java.util.ArrayList;
import java.util.List;

/** FXGL presentation and hit-box adapter for the final grassland encounter. */
final class SlimeBattle {
    private static final int SIDE=480, HALF=SIDE/2;
    private static final Color[] COLORS={Color.web("#7bdbb2"),Color.web("#94b8f9"),Color.web("#f9ad62")};
    private static final Color INK=Color.web("#263331"), CREAM=Color.web("#ffedba"), HOT=Color.web("#ff9d6d");
    private final SlimeEncounter model=new SlimeEncounter();
    private final Point2D center;
    private final ShotField shots;
    private final GrassBattle.World world;
    private final Runnable victory;
    private final List<Entity> entities=new ArrayList<>();
    private final Entity[] actors=new Entity[3];
    // Large enough for the 64 px giant frame at 2.7x, including its breathing animation.
    private final Canvas[] sprites=new Canvas[3];
    private final Image[][] sheets=new Image[3][2];
    private final Canvas ground=new Canvas(SIDE,SIDE), air=new Canvas(SIDE,SIDE), meter=new Canvas(340,48);
    private final Label title=new Label(), value=new Label();
    private final Pane panel=new Pane(meter,title,value);
    private final SlimeEncounter.Events events;
    private boolean disposed;
    private final Group energyTrail = new Group();
    private Point2D trailStart=Point2D.ZERO;
    private double clock, energyRise, contactCooldown;
    private int hpShown=-1;
    private String phaseShown="";

    SlimeBattle(Point2D center,ShotField shots,GrassBattle.World world,Runnable onVictory) {
        this.center=center;this.shots=shots;this.world=world;this.victory=onVictory;
        events=new SlimeEncounter.Events() {
            public void hurt(int damage) { world.hurt(damage); }
            public void energy() { world.reward(0,340);energyRise=.72; }
            public ReflectShield reflector() { return world.reflector(); }
            public void reflected() { world.sound(GameSound.REFLECT); }
        };
        entities.add(world.place(ground,center.add(-HALF,-HALF),4));
        entities.add(world.place(air,center.add(-HALF,-HALF),39000));
        for (var b:model.bodies) {
            int i=b.index;
            sheets[i][0]=sheet(i,"Idle"); sheets[i][1]=sheet(i,"Attack");
            sprites[i]=new Canvas(256,256);
            sprites[i].getGraphicsContext2D().setImageSmoothing(false);
            actors[i]=world.place(new Group(sprites[i]),center.add(b.feet),20000);
            entities.add(actors[i]);
            shots.trackPrecise(b,()->worldBox(b),damage->model.damage(b,shots.oneHitKill()?Double.MAX_VALUE:damage));
        }
        for(int i=0;i<6;i++) {
            var pixel=new javafx.scene.shape.Rectangle(i==0?7:4,i==0?7:4,i%2==0?CREAM:COLORS[0]);
            energyTrail.getChildren().add(pixel);
        }
        energyTrail.setManaged(false);
        energyTrail.setVisible(false);
        panel.getChildren().add(energyTrail);
        panel.setTranslateX(32);
        panel.setMouseTransparent(true);panel.setPrefSize(340,48);panel.setMaxSize(340,48);
        title.relocate(13,4);value.relocate(250,4);
        title.setTextFill(CREAM);value.setTextFill(Color.web("#f1e5c2"));
        render();
    }
    private Image sheet(int index,String action) {
        String id="Slime"+(index+1);
        String path="/art/boss/"+id+"/With_shadow/"+id+"_"+action+"_with_shadow.png";
        return new Image(java.util.Objects.requireNonNull(getClass().getResource(path),path).toExternalForm());
    }
    Node hud(String pixelFontFamily) {
        title.setFont(Font.font(pixelFontFamily,15)); value.setFont(Font.font(pixelFontFamily,14));
        return panel;
    }
    boolean finished() { return model.formation==SlimeEncounter.Formation.CLEARED; }
    void completeRoom(Point2D player) {
        model.bodies.forEach(SlimeEncounter.Body::kill);
        update(0, player);
    }
    double walkMultiplier(Point2D player) { return model.sticky(player.subtract(center))?.55:1; }
    private SolidBounds worldBox(SlimeEncounter.Body b) {
        SolidBounds box=model.box(b);
        return new SolidBounds(center.getX()+box.x(),center.getY()+box.y(),box.width(),box.height());
    }
    void update(double dt, Point2D playerFeet) {
        if(disposed) return;
        int pulse=model.pulseCount;
        Point2D oldOrb=model.orb;
        model.update(dt,playerFeet.subtract(center),events);
        contactCooldown=Math.max(0,contactCooldown-dt);
        if(contactCooldown<=0 && model.touchesPlayer(playerFeet.subtract(center))) {
            events.hurt(1);
            contactCooldown=.72;
        }
        if(model.pulseCount!=pulse) com.almasb.fxgl.dsl.FXGL.play("slime-pulse.wav");
        if(energyRise==.72 && oldOrb!=null) {
            trailStart=panel.sceneToLocal(air.localToScene(oldOrb.add(HALF,HALF)));
        }
        clock+=dt;energyRise=Math.max(0,energyRise-dt);
        if(finished()) {dispose();victory.run();return;}
        render();
    }
    void dispose() {
        if(disposed) return;
        disposed=true;
        for(var b:model.bodies) shots.untrack(b);
        entities.forEach(world::remove);entities.clear();
        panel.setVisible(false);
    }
    private void render() {
        GraphicsContext floor=layer(ground), fx=layer(air);
        renderFloor(floor);
        for(var b:model.bodies) {
            int i=b.index;Canvas view=sprites[i];
            view.setVisible(b.alive());
            if(!b.alive()) {shots.untrack(b);continue;}
            double scale=model.scale(b);
            boolean attacking=(b==model.attacker || b==model.partner) && model.move!=SlimeEncounter.Move.NONE && model.time>=model.warning-.27;
            Image image=sheets[i][attacking?1:0];
            int columns=(int)image.getWidth()/64;
            int col=attacking?Math.min(columns-1,(int)(Math.max(0,model.time-model.warning+.27)*12)):
                    (int)(clock*7+i*2)%columns;
            Point2D facing=b==model.partner && model.move==SlimeEncounter.Move.CROSS ? model.crossAim:model.aim;
            int row=Math.abs(facing.getX())>Math.abs(facing.getY())?(facing.getX()<0?2:3):(facing.getY()<0?1:0);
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
            if(b.lift>1 || model.settling>0) {
                floor.setFill(Color.web("#1e322d",.38));
                floor.fillOval(b.feet.getX()-8*scale,b.feet.getY()-2.5*scale,16*scale,4.5*scale);
            }
            if(b.enraged) {
                Point2D p=b.feet.add(0,-model.box(b).height()-b.lift-5);
                fx.setFill(b.shift>0?CREAM:HOT);
                stamp(fx,p.getX(),p.getY()-3,2);
                stamp(fx,p.getX()-4,p.getY(),1);stamp(fx,p.getX()+4,p.getY(),1);
            }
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
            Point2D tail=p.subtract(v.multiply(5));
            fx.setFill(b.friendly?COLORS[0]:HOT);stamp(fx,tail.getX(),tail.getY(),1);
            diamond(fx,p.getX(),p.getY(),b.marked?5:4,INK);
            diamond(fx,p.getX(),p.getY(),b.marked?4:2,b.friendly?COLORS[0]:b.marked?CREAM:HOT);
            if(b.marked)diamond(fx,p.getX(),p.getY(),2,b.friendly?CREAM:Color.web("#a54651"));
        }
        fx.setGlobalAlpha(1);
        renderMeter();
        energyTrail.setVisible(energyRise>0);
        if(energyRise>0) {
            Point2D target=new Point2D(302-panel.getLayoutX()-panel.getTranslateX(),33-panel.getLayoutY());
            int i=0;
            for(Node pixel:energyTrail.getChildren()) {
                double t=Math.clamp((1-energyRise/.72)*1.3-i*.045,0,1);
                Point2D q=trailStart.interpolate(target,t*t);
                pixel.relocate(Math.rint(q.getX()),Math.rint(q.getY()-32*Math.sin(Math.PI*t)));
                pixel.setOpacity(1-t*.45);
                i++;
            }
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
        if(model.goo!=null) drawGoo(g);
        if(model.move==SlimeEncounter.Move.NONE) return;
        double elapsed=model.time-model.warning;
        boolean telegraph=elapsed<0;
        switch(model.move) {
            case RINGS -> {
                if(elapsed>.55) return;
                Point2D c=(elapsed<0?model.attacker:model.partner).feet.add(0,-8);
                Point2D dir=SlimeEncounter.rotate(model.aim,elapsed<0?0:45);
                for(int i=0;i<SlimeEncounter.RING_BULLETS;i++) {
                    Point2D v=SlimeEncounter.rotate(dir,i*360.0/SlimeEncounter.RING_BULLETS);
                    if(v.dotProduct(dir)>.731) continue;
                    Point2D p=c.add(v.multiply(17*model.scale(model.attacker)));g.setFill(HOT);stamp(g,p.getX(),p.getY(),1);
                }
                for(int sign:new int[]{-1,1}) lane(g,c,SlimeEncounter.rotate(dir,sign*38),107,1);
            }
            case CROSS -> {if(telegraph){lane(g,model.origin,model.aim,380,21);
                lane(g,model.partner.feet,model.crossAim,380,21);}}
            case SLAM -> {
                Point2D p=model.mark;g.setFill(Color.web("#b75555",.25));
                double radius=model.slamRadius();
                g.fillOval(p.getX()-radius,p.getY()-radius,2*radius,2*radius);
                ring(g,p,radius,1,INK);ring(g,p,radius-2,2,CREAM);
                double slamPhase=model.formation==SlimeEncounter.Formation.GIANT && elapsed>=0
                        ?elapsed%SlimeEncounter.ENRAGED_SLAM_INTERVAL:Math.max(0,elapsed);
                double slamWindup=model.formation==SlimeEncounter.Formation.GIANT?.24:model.warning;
                ring(g,p,Math.max(3,(radius-2)*Math.min(1,slamPhase/slamWindup)),3,HOT);
                if(slamPhase>=.24)ring(g,p,radius+Math.min(1,(slamPhase-.24)/.19)*12,2,CREAM);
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
                    for(int sign:new int[]{-1,1}) lane(g,model.origin,SlimeEncounter.rotate(model.aim,sign*(model.attacker.enraged?30:22.5)),86,0);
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
            case SWEEP -> {
                double edge=SlimeEncounter.EDGE;
                Point2D normal=SlimeEncounter.rotate(model.sweepAxis,90);
                for(int front=-(int)edge;front<(int)edge;front+=8) {
                    double span=Math.sqrt(Math.max(0,edge*edge-front*front));
                    for(int across=-(int)span;across<=span;across+=8) {
                        Point2D p=model.sweepAxis.multiply(front).add(normal.multiply(across));
                        if(p.magnitude()<SlimeEncounter.SWEEP_SAFE_RADIUS) continue;
                        g.setFill(Color.web("#ac5655",telegraph?.19:.27));stamp(g,p.getX(),p.getY(),1);
                    }
                }
                if(!telegraph) {
                    double front=-edge+2*edge*Math.min(1,elapsed/SlimeEncounter.SWEEP_DURATION);
                    double span=Math.sqrt(Math.max(0,edge*edge-front*front));
                    if(span>12) {
                        for(int across=-(int)span;across<=span;across+=3) {
                            Point2D p=model.sweepAxis.multiply(front).add(normal.multiply(across));
                            if(p.magnitude()<SlimeEncounter.SWEEP_SAFE_RADIUS) continue;
                            g.setFill(HOT);stamp(g,p.getX(),p.getY(),1);
                        }
                        g.setFill(CREAM);
                        for(int across=-(int)span;across<=span;across+=8) {
                            Point2D p=model.sweepAxis.multiply(front).add(normal.multiply(across));
                            if(p.magnitude()<SlimeEncounter.SWEEP_SAFE_RADIUS) continue;
                            stamp(g,p.getX(),p.getY(),1);
                        }
                    }
                }
            }
            default -> { }
        }
    }
    private void drawGoo(GraphicsContext g) {
        Point2D p=model.goo;
        int x=(int)Math.round(p.getX()), y=(int)Math.round(p.getY());
        int radius=(int)SlimeEncounter.GOO_RADIUS;
        if(model.gooAge<SlimeEncounter.GOO_WARNING) {
            ring(g,p,radius,3,Color.web("#31514c"));
            ring(g,p,radius,6,Color.web("#d7f3a2"));
            return;
        }
        Color rim=Color.web("#285244"), gel=Color.web("#54b989",.80), glint=Color.web("#d0f2ac");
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
        g.setFill(Color.web("#8bd39a"));g.fillRect(x-16,y-13,8,2);g.fillRect(x-19,y-11,4,2);
        g.fillRect(x+8,y+12,7,1);g.fillRect(x+14,y+10,4,2);
        for(int i=0;i<5;i++) {
            double angle=i*Math.PI*.4+.38;
            int bx=x+(int)Math.round(Math.cos(angle)*18), by=y+(int)Math.round(Math.sin(angle)*16);
            int h=(int)((clock*5+i)%4);
            g.setFill(glint);g.fillRect(bx,by-h,3,1);g.fillRect(bx-1,by-h+1,1,2);
        }
        g.setGlobalAlpha(1);
    }
    private void renderMeter() {
        String text="三色史莱姆   ·   "+model.title();
        if(!phaseShown.equals(text)) {phaseShown=text;title.setText(text);}
        int hp=(int)Math.ceil(model.total());
        if(hpShown!=hp){hpShown=hp;value.setText(hp+" / "+SlimeEncounter.MAX_TOTAL_HEALTH);}
        var g=meter.getGraphicsContext2D();g.clearRect(0,0,340,48);
        g.setFill(Color.web("#152824",.97));g.fillRect(2,0,336,45);g.fillRect(0,2,340,41);
        g.setFill(Color.web("#afab75"));g.fillRect(3,0,334,1);g.fillRect(3,44,334,1);
        g.setFill(Color.web("#414c40"));g.fillRect(9,25,322,12);
        int width=(int)Math.round(320*Math.clamp(model.total()/SlimeEncounter.MAX_TOTAL_HEALTH,0,1));
        Color fill=model.alive>=3?COLORS[0]:model.alive==2?COLORS[1]:COLORS[2];
        g.setFill(fill);g.fillRect(10,26,width,10);
        g.setFill(Color.web("#d8e3bb",.48));
        for(int x=50;x<330;x+=40) g.fillRect(x,26,1,10);
        for(int i=0;i<model.bodies.size();i++) {
            var body=model.bodies.get(i);
            g.setFill(body.alive()?COLORS[i]:Color.web("#414c40"));
            g.fillRect(13+i*12,40,7,3);
            if(body.alive() && body.enraged) {
                g.setFill(HOT);g.fillRect(15+i*12,39,3,1);
            }
        }
        if(energyRise>0) {
            g.setFill(Color.web("#fff2a7",Math.min(1,energyRise*2)));g.fillRect(8,41,(1-energyRise/.72)*320,2);
        }
    }
}
