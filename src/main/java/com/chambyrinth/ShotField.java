package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Rotate;

import java.util.*;
import java.util.function.DoubleConsumer;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

import static com.chambyrinth.WeaponState.Profile;

/** One world layer per floor. Each volley owns its snapshot, budget and single impact proc. */
final class ShotField {
    interface PenetrationGroup { Object penetrationGroup(); }
    static final SolidBounds RANGE=new SolidBounds(-24,-128,200,98);
    private static final double EPS=.001;
    final Group layer=new Group();
    final PixelFxLayer effects;
    final CombatFeedbackHud feedback;
    private final RandomGenerator rolls;
    private VisualOptions visuals;
    private BiConsumer<Double, Double> shake;
    private boolean oneHitKill;
    boolean oneHitKill() { return oneHitKill; }
    void setOneHitKill(boolean enabled) { oneHitKill=enabled; }
    @FunctionalInterface
    interface HitReceiver {
        double hit(double amount, Point2D direction, boolean critical);
    }
    private final DamageNumbers numbers = new DamageNumbers(layer);
    void showDamage(Point2D topOfBody, double amount, boolean critical) {
        numbers.emit(topOfBody, amount, critical);
    }
    void showPlayerDamage(Point2D topOfBody,int shieldLost,int healthLost) {
        numbers.emitPlayer(topOfBody,shieldLost,healthLost);
    }
    private final Random decor=new Random(3086);
    void visuals(VisualOptions options,BiConsumer<Double, Double> shake) {
        this.visuals=options;
        this.shake=shake;
    }
    private final List<SolidBounds> walls;
    private final List<Target> targets=new ArrayList<>();
    private final List<Pellet> pellets=new ArrayList<>();
    private final List<Flash> flashes=new ArrayList<>();
    private final PixelFxLayer.Strip tracer=PixelFxLayer.strip("projectiles/bullet-tracer");
    private final PixelFxLayer.Strip coinBurst=PixelFxLayer.strip("spawn/coin-drop");
    private final PixelFxLayer.Strip hitSpark=PixelFxLayer.strip("impacts/hit-spark");
    private final PixelFxLayer.Strip critSpark=PixelFxLayer.strip("impacts/crit-hit");
    private final PixelFxLayer.Strip wallSpark=PixelFxLayer.strip("impacts/bullet-impact");
    private static class BeeArt {
        static final Image image=amberTracer(PixelFxLayer.strip("projectiles/bullet-tracer").image());
    }
    private static Image amberTracer(Image source) {
        var result=new WritableImage((int)source.getWidth(),(int)source.getHeight());
        var read=source.getPixelReader();
        var write=result.getPixelWriter();
        for(int y=0;y<result.getHeight();y++) for(int x=0;x<result.getWidth();x++) {
            Color pixel=read.getColor(x,y);
            double light=pixel.getBrightness();
            write.setColor(x,y,Color.color(light,.48*light+.35*light*light,.15*light,pixel.getOpacity()));
        }
        return result;
    }
    ShotField(List<SolidBounds> walls) { this(walls,RandomGenerator.getDefault(),null); }
    ShotField(List<SolidBounds> walls,RandomGenerator rolls) { this(walls,rolls,null); }
    ShotField(List<SolidBounds> walls,RandomGenerator rolls,javafx.scene.layout.Pane ui) {
        this.walls=walls;this.rolls=rolls;effects=new PixelFxLayer(layer,ui);
        feedback=new CombatFeedbackHud(ui);
    }

    private final class Target {
        final Object owner;
        final Supplier<SolidBounds> box;
        final HitReceiver receiver;
        final boolean enemy;
        Target(Object owner,Supplier<SolidBounds> box,HitReceiver receiver,boolean enemy) {
            this.owner=owner; this.box=box; this.receiver=receiver; this.enemy=enemy;
        }
        void apply(double value, Point2D direction, boolean critical) {
            if(value<=0) return;
            SolidBounds bounds=box.get();
            double actual=receiver.hit(oneHitKill?1_000_000:value,direction,critical);
            if(enemy && actual>0) feedback.hit(actual,critical);
            showDamage(new Point2D(bounds.x()+bounds.width()/2,bounds.y()),actual,critical);
        }
        Point2D center() {
            SolidBounds b=box.get();
            return new Point2D(b.x()+b.width()/2,b.y()+b.height()/2);
        }
    }
    void target(SolidBounds box,IntConsumer damage) { track(box,()->box,damage); }
    void track(Object owner,Supplier<SolidBounds> box,IntConsumer damage) {
        trackHit(owner,box,new HitReceiver() {
            double remainder;
            public double hit(double amount, Point2D direction, boolean critical) {
                remainder+=amount;
                int whole=(int)Math.floor(remainder+1e-9);
                if(whole>0) { remainder-=whole; damage.accept(whole); }
                return whole;
            }
        });
    }
    void trackPrecise(Object owner,Supplier<SolidBounds> box,DoubleConsumer damage) {
        trackHit(owner,box,(amount,direction,critical)->{damage.accept(amount);return amount;});
    }
    void trackHit(Object owner,Supplier<SolidBounds> box,HitReceiver receiver) {
        targets.add(new Target(owner,box,receiver,true));
    }
    void trackPracticeHit(Object owner,Supplier<SolidBounds> box,HitReceiver receiver) {
        targets.add(new Target(owner,box,receiver,false));
    }
    void untrack(Object owner) { targets.removeIf(t->t.owner==owner); }
    void damageOwner(Object owner,double amount) {
        damageOwner(owner,amount,Point2D.ZERO);
    }
    void damageOwner(Object owner,double amount,Point2D direction) {
        for(Target t:targets) if(t.owner==owner) { t.apply(amount,direction,false); return; }
    }
    void clearPellets() {
        for(Pellet p:pellets) layer.getChildren().remove(p.sprite);
        pellets.clear();
    }
    private static final class Pellet {
        final VolleyBudget volley;
        final boolean practice,critical;
        final double baseDamage;
        final ImageView sprite;
        final Rectangle clip=new Rectangle();
        final Set<Object> struck=Collections.newSetFromMap(new IdentityHashMap<>());
        Point2D point,direction;
        double remaining,age,damage,straightDistance;
        final int pelletIndex;
        int bounces, penetrations;
        Pellet(VolleyBudget volley,boolean practice,boolean critical,double damage,ImageView sprite,
               Point2D origin,Point2D direction,int pelletIndex) {
            this.volley=volley; this.practice=practice; this.critical=critical;
            this.baseDamage=damage;this.damage=damage;this.sprite=sprite;
            this.pelletIndex=pelletIndex;
            this.point=origin; this.direction=direction;remaining=volley.spec.range();
            sprite.setClip(clip);
            revealTrail();
        }
        void revealTrail() {
            double left=Math.max(sprite.getX(),-straightDistance);
            clip.setX(left);clip.setY(sprite.getY());
            clip.setWidth(sprite.getX()+sprite.getFitWidth()-left);clip.setHeight(sprite.getFitHeight());
        }
    }
    private static final class Flash {
        final Node node;
        final int frames;
        final PixelFxLayer.Strip strip;
        double age;
        Flash(Node node,int frames) { this.node=node; this.frames=frames; this.strip=null; }
        Flash(ImageView view,PixelFxLayer.Strip strip) {
            this.node=view; this.frames=strip.frames().length; this.strip=strip;
        }
    }
    private static void place(Node node,Point2D p) {
        node.setTranslateX(Math.rint(p.getX()));node.setTranslateY(Math.rint(p.getY()));
    }
    private ImageView sprite(PixelFxLayer.Strip strip,double scale,int heightAboveGround,double angle,Point2D p) {
        ImageView v=new ImageView(strip.image());
        v.setSmooth(false);
        Rectangle2D frame=strip.frames()[0];
        v.setViewport(frame);
        v.setFitWidth(frame.getWidth()*scale);v.setFitHeight(frame.getHeight()*scale);
        v.setX(-strip.originX()*scale);v.setY((heightAboveGround-strip.originY())*scale);
        v.getTransforms().add(new Rotate(Math.toDegrees(angle),0,0));
        place(v,p);layer.getChildren().add(v);return v;
    }

    void fire(Profile profile,boolean practice,Point2D feet,Point2D muzzle,double angle,SolidBounds door) {
        fire(ShotSpec.plain(profile),practice,feet,muzzle,angle,door);
    }
    void emitMuzzleResidue(boolean shotgun, Point2D muzzle, double barrelAngle) {
        if (visuals != null && visuals.get(VisualOptions.Channel.PARTICLES) == 0) return;
        var strip = PixelFxLayer.strip(shotgun ? "projectiles/muzzle-shotgun-residue" : "projectiles/muzzle-pistol-residue");
        var view = sprite(strip,HeldWeapon.FLASH_SCALE,HeldWeapon.SOURCE_BARREL_HEIGHT,barrelAngle,muzzle);
        view.setId("muzzle-residue");
        if (visuals != null) view.opacityProperty().bind(visuals.particlesProperty());
        flashes.add(new Flash(view,strip));
    }
    void fire(ShotSpec spec,boolean practice,Point2D feet,Point2D muzzle,double angle,SolidBounds door) {
        if(visuals!=null && shake!=null) {
            double strength=visuals.get(VisualOptions.Channel.SHAKE)*(spec.profile()==Profile.SHOTGUN ? 6 : 2.5);
            if(strength>0) shake.accept(angle,strength);
        }
        double[] base=new double[spec.profile().pellets];
        double total=0;
        for(int i=0;i<base.length;i++) {
            base[i]=spec.profile().pelletDamage(rolls.nextDouble())*spec.power();
            total+=base[i];
        }
        VolleyBudget volley=new VolleyBudget(spec,total);
        Contact barrel=trace(feet,muzzle.subtract(feet),practice,door,Set.of(),spec.radius());
        Point2D start=barrel.fraction<=1?feet.interpolate(muzzle,barrel.fraction):muzzle;
        for(int i=0;i<base.length;i++) for(int branch=0;branch<spec.branches();branch++) {
            double dir=angle+Math.toRadians(spec.direction(i,branch));
            if(spec.trajectory()==WeaponMod.SEEK) dir=steer(start,dir,spec.range(),door);
            launch(volley,practice,base[i]>spec.profile().damage*spec.power()+EPS,base[i]*spec.share(branch),
                    i,start,dir,barrel,door);
        }
        for(int bee=0;bee<spec.extraBees();bee++) {
            double dir=angle+Math.toRadians((bee-1)*12);
            launch(volley,practice,false,spec.baseDamage()*.30,-1,start,dir,barrel,door);
        }
    }
    private void launch(VolleyBudget volley,boolean practice,boolean critical,double damage,int pelletIndex,
                        Point2D start,double angle,Contact barrel,SolidBounds door) {
        boolean bee=pelletIndex<0;
        ImageView view=sprite(tracer,(bee?.75:volley.spec.radius())*.5,0,angle,start);
        if(bee) view.setImage(BeeArt.image);
        Point2D direction=new Point2D(Math.cos(angle),Math.sin(angle));
        Pellet pellet=new Pellet(volley,practice,critical,damage,view,start,direction,pelletIndex);
        if(barrel.fraction<=1 && (barrel.target==null || targets.contains(barrel.target))
                && !contact(pellet,barrel,door)) {
            layer.getChildren().remove(view);
            return;
        }
        pellets.add(pellet);
    }

    private record Contact(double fraction,Target target,SolidBounds wall) {}
    private static SolidBounds padded(SolidBounds b,double r) {
        return r==0?b:new SolidBounds(b.x()-r,b.y()-r,b.width()+2*r,b.height()+2*r);
    }
    private Contact trace(Point2D from,Point2D delta,boolean practice,SolidBounds door,Set<Object> skip,double r) {
        double x=from.getX(),y=from.getY(),dx=delta.getX(),dy=delta.getY();
        double nearest=practice?RANGE.exit(x,y,dx,dy):Double.POSITIVE_INFINITY;
        SolidBounds surface=null;
        if(door!=null) {
            SolidBounds b=padded(door,r);
            double t=b.hit(x,y,dx,dy);
            if(t<nearest) { nearest=t; surface=b; }
        }
        for(SolidBounds wall:walls) {
            double t=wall.x()-r>Math.max(x,x+dx) || wall.x()+wall.width()+r<Math.min(x,x+dx)
                    || wall.y()-r>Math.max(y,y+dy) || wall.y()+wall.height()+r<Math.min(y,y+dy)
                    ? Double.POSITIVE_INFINITY : padded(wall,r).hit(x,y,dx,dy);
            if(t<nearest) { nearest=t; surface=padded(wall,r); }
        }
        Target hit=null;
        for(Target target:targets) {
            if(skip.contains(target.owner) || target.owner instanceof PenetrationGroup g && g.penetrationGroup()!=null && skip.contains(g.penetrationGroup())) continue;
            double t=padded(target.box.get(),r).hit(x,y,dx,dy);
            if(t<nearest) { nearest=t; hit=target; surface=null; }
        }
        return new Contact(nearest,hit,surface);
    }
    private boolean visible(Point2D a,Point2D b,SolidBounds door) {
        double dx=b.getX()-a.getX(),dy=b.getY()-a.getY();
        if(door!=null && door.hit(a.getX(),a.getY(),dx,dy)<=1) return false;
        for(SolidBounds wall:walls) if(wall.hit(a.getX(),a.getY(),dx,dy)<=1) return false;
        return true;
    }
    private double steer(Point2D from,double angle,double range,SolidBounds door) {
        double nearest=range,direction=angle;
        for(Target t:targets) {
            Point2D d=t.center().subtract(from);
            double distance=d.magnitude(), da=Math.atan2(d.getY(),d.getX())-angle;
            da=Math.atan2(Math.sin(da),Math.cos(da));
            if(distance<nearest && Math.abs(da)<Math.PI/2 && visible(from,t.center(),door)) {
                nearest=distance;direction=angle+Math.clamp(da,-Math.PI/18,Math.PI/18);
            }
        }
        return direction;
    }

    void update(double dt,SolidBounds door) {
        feedback.update(dt);
        effects.update(dt);
        numbers.update(dt);
        flashes.removeIf(f->{
            f.age+=dt;
            int frame=(int)(f.age*(f.strip==null?30:f.strip.fps()));
            if(frame>=f.frames) {layer.getChildren().remove(f.node);return true;}
            if(f.strip!=null) ((ImageView)f.node).setViewport(f.strip.frames()[frame]);
            else f.node.setOpacity(1-frame/(double)f.frames);
            return false;
        });
        pellets.removeIf(p->{
            boolean keep=advance(p,dt,door);
            if(!keep) layer.getChildren().remove(p.sprite);
            return !keep;
        });
    }
    private boolean advance(Pellet p,double dt,SolidBounds door) {
        double step=Math.min(p.remaining,p.volley.spec.speed()*dt);
        while(step>EPS && p.remaining>EPS) {
            Point2D delta=p.direction.multiply(step);
            Contact hit=trace(p.point,delta,p.practice,door,p.struck,p.volley.spec.radius());
            double travel=step*Math.min(1,hit.fraction);
            p.point=p.point.add(p.direction.multiply(travel));
            p.remaining-=travel; step-=travel; p.straightDistance+=travel;
            if(hit.fraction<=1 && !contact(p,hit,door)) return false;
        }
        if(p.remaining<=EPS) return false;
        p.age+=dt;p.revealTrail();
        p.sprite.setViewport(tracer.frames()[(int)(p.age*tracer.fps())%tracer.frames().length]);
        place(p.sprite,p.point);
        return true;
    }
    private boolean contact(Pellet p,Contact hit,SolidBounds door) {
        if(hit.target!=null) {
            Target target=hit.target;
            p.struck.add(target.owner);
            double amount=p.volley.allocate(target.owner,p.damage);
            target.apply(amount,p.direction,p.critical);
            spark(p.point,p.critical?critSpark:hitSpark,p.direction);
            if(amount>0) {
                if(p.volley.spec.trajectory()==WeaponMod.FIRE_BURST) fireBurst(p,target,door);
                proc(p,target,door);
            }
            if(p.penetrations>=p.volley.spec.penetrations()) return false;
            p.penetrations++;
            if(target.owner instanceof PenetrationGroup g && g.penetrationGroup()!=null) p.struck.add(g.penetrationGroup());
            p.damage=p.baseDamage*(p.volley.spec.trajectory()==WeaponMod.SUPER_PIERCE?.50:.35);
            return true;
        }
        spark(p.point,wallSpark,p.direction);
        if(hit.wall==null || p.bounces>=p.volley.spec.wallBounces()) return false;
        SolidBounds b=hit.wall;
        double nx=Math.min(Math.abs(p.point.getX()-b.x()),Math.abs(p.point.getX()-b.x()-b.width()));
        double ny=Math.min(Math.abs(p.point.getY()-b.y()),Math.abs(p.point.getY()-b.y()-b.height()));
        p.direction=new Point2D(nx<=ny?-p.direction.getX():p.direction.getX(),ny<=nx?-p.direction.getY():p.direction.getY());
        p.bounces++; p.damage*=p.volley.spec.trajectory()==WeaponMod.DOUBLE_BOUNCE?.60:.70; p.straightDistance=0;
        p.point=p.point.add(p.direction.multiply(EPS));
        ((Rotate)p.sprite.getTransforms().getFirst()).setAngle(Math.toDegrees(Math.atan2(p.direction.getY(),p.direction.getX())));
        return true;
    }

    private List<Target> nearby(Point2D point,Target original,double radius,SolidBounds door) {
        return targets.stream().filter(t->t.owner!=original.owner && t.center().distance(point)<=radius
                && visible(point,t.center(),door)).sorted(Comparator.comparingDouble(t->t.center().distance(point))).toList();
    }
    private void fireBurst(Pellet p,Target original,SolidBounds door) {
        double damage=p.volley.spec.baseDamage()*.30;
        if(targets.contains(original)) original.apply(p.volley.allocate(original.owner,damage),p.direction,false);
        for(Target t:nearby(p.point,original,32,door)) {
            t.apply(p.volley.allocate(t.owner,damage),t.center().subtract(p.point).normalize(),false);
            spark(t.center(),hitSpark,p.direction);
        }
        // A handful of ember pixels trace the two-tile blast radius.
        Group ring=new Group();
        for(int i=0;i<12;i++) {
            double angle=2*Math.PI*i/12;
            var ember=new Rectangle(Math.rint(31*Math.cos(angle)),Math.rint(31*Math.sin(angle)),3,2);
            ember.setFill(i%2==0?Color.CORAL:Color.GOLD);
            ring.getChildren().add(ember);
        }
        place(ring,p.point);
        if(visuals!=null) ring.setOpacity(.4+.6*visuals.get(VisualOptions.Channel.FLASH));
        layer.getChildren().add(ring);
        flashes.add(new Flash(ring,4));
    }
    private void proc(Pellet p,Target original,SolidBounds door) {
        ShotSpec spec=p.volley.spec;
        WeaponMod mod=spec.impact();
        if(mod==WeaponMod.SCATTER_COMBO) {
            if(spec.profile()==Profile.SHOTGUN && p.pelletIndex>=0 && targets.contains(original)
                    && p.volley.repeatPelletHit(original.owner,p.pelletIndex)) {
                original.apply(p.volley.allocate(original.owner,spec.baseDamage()*.10),p.direction,false);
            }
            return;
        }
        if(mod==null || !p.volley.claimImpact()) return;
        double traveled=spec.range()-p.remaining;
        if(mod==WeaponMod.COIL || mod==WeaponMod.SHRAPNEL || mod==WeaponMod.ARC_BURST) {
            boolean electric=mod!=WeaponMod.SHRAPNEL;
            int limit=mod==WeaponMod.ARC_BURST?3:mod==WeaponMod.COIL?1:2;
            double ratio=mod==WeaponMod.ARC_BURST?.20:mod==WeaponMod.COIL?.25:.15;
            var nearby=nearby(p.point,original,electric?48:32,door);
            for(Target t:nearby.subList(0,Math.min(limit,nearby.size()))) {
                Point2D end=t.center();
                arc(p.point,end,electric);
                t.apply(p.volley.allocate(t.owner,spec.baseDamage()*ratio),end.subtract(p.point).normalize(),false);
                Point2D direction=end.subtract(p.point);
                if(electric) {
                    double angle=Math.toDegrees(Math.atan2(direction.getY(),direction.getX()));
                    effects.play("lightning/zap-hit",end.getX(),end.getY(),20,.24,angle);
                } else {
                    spark(end,hitSpark,direction);
                }
            }
            return;
        }
        double ratio=switch(mod) {
            case PRECISION -> traveled>spec.profile().range*.60?.15:0;
            case WALL_CATALYST -> p.bounces>0?.25:0;
            case FUSE -> traveled<=48?.20:0;
            case THIRD -> spec.thirdCharge()?.25:0;
            default -> 0;
        };
        if(ratio>0 && targets.contains(original)) original.apply(p.volley.allocate(original.owner,spec.baseDamage()*ratio),p.direction,false);
    }
    private void arc(Point2D from,Point2D to,boolean electric) {
        Group line=new Group();
        double length=from.distance(to);
        Point2D offset=to.subtract(from).normalize();
        for(int d=0;d<=length;d+=2) {
            double jitter=electric && d>3 && d<length-3?(d/5%2==0?1.5:-1.5):0;
            Rectangle bit=new Rectangle(Math.rint(d*offset.getX()-jitter*offset.getY()),
                    Math.rint(d*offset.getY()+jitter*offset.getX()),2,2);
            bit.setFill(electric?Color.web("#d5b9ff"):Color.web("#a4e6c6")); line.getChildren().add(bit);
        }
        place(line,from);layer.getChildren().add(line);flashes.add(new Flash(line,4));
    }
    private void spark(Point2D point,PixelFxLayer.Strip strip,Point2D direction) {
        double angle=Math.atan2(direction.getY(),direction.getX());
        // PixelFX measures the impact above the ground origin of each scene.
        int elevation=strip==hitSpark?20:strip==critSpark?26:24;
        ImageView core=sprite(strip,.5,elevation,angle,point);
        // The small impact silhouette remains visible when flashes are turned down.
        if(visuals!=null) core.setOpacity(.4+.6*visuals.get(VisualOptions.Channel.FLASH));
        flashes.add(new Flash(core,strip));
        if(visuals==null || flashes.size()>85) return;
        int count=(int)Math.round(visuals.get(VisualOptions.Channel.PARTICLES)*(strip==critSpark?5:3));
        for(int i=0;i<count;i++) {
            double a=decor.nextDouble()*Math.PI*2;
            double radius=3+decor.nextDouble()*7;
            var bit=new Rectangle(2,1,strip==critSpark?Color.web("#f8c679"):Color.web("#90ccba"));
            bit.setRotate(Math.toDegrees(a));
            place(bit,point.add(Math.cos(a)*radius,Math.sin(a)*radius));
            layer.getChildren().add(bit);
            flashes.add(new Flash(bit,3+i%2));
        }
    }
    void coinDrop(Point2D feet) {
        ImageView burst=sprite(coinBurst,.5,0,0,feet);
        flashes.add(new Flash(burst,coinBurst));
    }
}
