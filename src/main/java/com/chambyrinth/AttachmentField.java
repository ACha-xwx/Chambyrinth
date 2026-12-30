package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.Rectangle;

import java.util.*;

import static com.chambyrinth.RoomLandscape.TILE;
import com.chambyrinth.ShotField.Target;
import static com.chambyrinth.WeaponState.Profile;

/** Timed effects live in the combat room. Their damage retains the firing gun's snapshot. */
final class AttachmentField {
    private static final double EPS = 1e-9;
    private static final Color ARC = Color.web("#beadff"), FIRE = Color.web("#ff9059"),
            MAGNET = Color.web("#e7b4ff"), HIVE = Color.web("#b6ff77");
    private final ShotField field;
    private final List<Target> targets;
    private final Group visuals = new Group();
    private final Map<Target,Mark> bombs = new IdentityHashMap<>(), eggs = new IdentityHashMap<>();
    private final Map<Target,Double> ionReady = new IdentityHashMap<>();
    private final Map<Profile,Double> coreReady = new EnumMap<>(Profile.class);
    private final Map<Profile,Target> poles = new EnumMap<>(Profile.class);
    private final List<Link> links = new ArrayList<>();
    private final List<Core> cores = new ArrayList<>();
    private final List<Trail> trails = new ArrayList<>();
    private final Deque<Death> deaths = new ArrayDeque<>();

    AttachmentField(ShotField field,List<Target> targets) {
        this.field = field;
        this.targets = targets;
        visuals.setMouseTransparent(true);
    }

    void clear() {
        bombs.clear();
        eggs.clear();
        ionReady.clear();
        coreReady.clear();
        poles.clear();
        links.clear();
        cores.clear();
        trails.clear();
        deaths.clear();
        visuals.getChildren().clear();
        field.layer.getChildren().remove(visuals);
    }

    private void add(Node view) {
        if (visuals.getParent() == null) field.layer.getChildren().add(visuals);
        visuals.getChildren().add(view);
    }

    private static final class Mark {
        final Group view = new Group();
        final List<VolleyBudget> layers = new ArrayList<>(4);
        final double deadline;
        Mark(double deadline) { this.deadline = deadline; }
        void stack(VolleyBudget volley, boolean egg) {
            if (layers.size() >= (egg ? 3 : 4)) return;
            var pip = new Rectangle(layers.size()*4,0,3,egg ? 3 : 2);
            pip.setFill(egg ? HIVE : FIRE);
            view.getChildren().add(pip);
            layers.add(volley);
        }
    }

    private record Death(Target target,Point2D point) {}
    void death(Target target,Point2D center) {
        if (bombs.containsKey(target) || eggs.containsKey(target)) deaths.add(new Death(target,center));
    }

    void hit(VolleyBudget volley, Target target, Point2D point, double time, SolidBounds door) {
        var spec = volley.spec;
        var mod = spec.impact();
        if (mod == WeaponMod.COLLAPSE_CORE) {
            if (time+EPS < coreReady.getOrDefault(spec.profile(),0.0) || !volley.claimImpact()) return;
            coreReady.put(spec.profile(),time+3);
            field.mods.fx.fan(point,ModFx.GOLD,3*TILE,0,Math.PI*2,true);
            field.cues.play("explosions/implosion",point.getX(),point.getY(),96,.95,0,.68);
            var view = new Circle(point.getX(),point.getY(),3*TILE,Color.web("#915fff",.08));
            view.setStroke(MAGNET);
            view.getStrokeDashArray().setAll(3d,6d);
            add(view);
            cores.add(new Core(volley,point,time+1,view));
            GameSound.MAGNET_PULSE.play();
            return;
        }
        if (!volley.markOnce(target.owner)) return;
        boolean alive = target.defeatedAt == null && targets.contains(target);
        if (mod == WeaponMod.POLARITY) {
            if (alive) connect(volley,target,time,door);
            return;
        }
        plantMark(volley,target,point,time,door,mod==WeaponMod.PARASITE,alive);
    }
    void plant(VolleyBudget volley,Target target,double time,SolidBounds door) {
        if (!targets.contains(target) || !volley.markOnce(target.owner)) return;
        plantMark(volley,target,target.center(),time,door,true,true);
    }
    private void plantMark(VolleyBudget volley,Target target,Point2D point,double time,SolidBounds door,
                           boolean egg,boolean alive) {
        var marks = egg ? eggs : bombs;
        var mark = marks.computeIfAbsent(target,key -> {
            var created = new Mark(time+1.5);
            add(created.view);
            return created;
        });
        mark.stack(volley,egg);
        if (!alive) death(target,target.defeatedAt == null ? point : target.defeatedAt);
        else if (egg && target.boss && mark.layers.size()==3) hatch(target,target.center(),door);
    }

    private void hatch(Target target,Point2D at,SolidBounds door) {
        Mark mark = eggs.remove(target);
        if (mark == null) return;
        visuals.getChildren().remove(mark.view);
        GameSound.HIVE_BEE.play();
        for (int i=0;i<mark.layers.size();i++)
            field.seeker(mark.layers.get(i),at,i*Math.PI*2/mark.layers.size(),.30,WeaponMod.PARASITE,door);
    }

    private void detonate(Target target,Point2D at,SolidBounds door) {
        Mark mark = bombs.remove(target);
        if (mark == null) return;
        visuals.getChildren().remove(mark.view);
        var source = mark.layers.getFirst();
        burst(source,at,2*TILE,.4+.2*(mark.layers.size()-1),FIRE,door);
    }

    private void burst(VolleyBudget volley,Point2D at,double radius,double ratio,Color tint,SolidBounds door) {
        field.attachmentBurst(at,radius,tint);
        for (Target target : List.copyOf(targets)) {
            Point2D delta = target.center().subtract(at);
            if (delta.magnitude() <= radius && field.visible(at,target.center(),door))
                field.attachmentDamage(volley,target,volley.spec.baseDamage()*ratio,delta.normalize());
        }
    }

    private record Stored(VolleyBudget volley,Object victim) {}
    private static final class Core {
        final VolleyBudget volley;
        final Point2D center;
        final double end;
        final Circle view;
        final List<Stored> needles=new ArrayList<>();
        int captured;
        Core(VolleyBudget volley,Point2D center,double end,Circle view) {
            this.volley=volley;
            this.center=center;
            this.end=end;
            this.view=view;
        }
    }
    boolean absorb(Point2D from,Point2D to,SolidBounds door) {
        for (var core:cores) {
            if (!core.volley.spec.linked(ModLink.HOLE) || core.captured>=6
                    || ShotField.distanceToSegment(core.center,from,to)>3*TILE
                    || !field.visible(from,core.center,door)) continue;
            core.captured++;
            field.beam(from,core.center,ModFx.GOLD);
            field.mods.discovered.accept(ModLink.HOLE);
            return true;
        }
        return false;
    }
    boolean storeNeedles(VolleyBudget v,Object victim,Point2D point,SolidBounds door) {
        for (var core:cores) if (core.center.distance(point)<=3*TILE && field.visible(point,core.center,door)) {
            core.needles.add(new Stored(v,victim));
            field.mods.fx.fan(core.center,ModFx.GOLD,32,0,Math.PI*2,true);
            field.mods.discovered.accept(ModLink.FLOWER);
            return true;
        }
        return false;
    }
    boolean ionAt(VolleyBudget v,Point2D at) {
        for (var trail:trails) if (trail.volley==v && ShotField.distanceToSegment(at,trail.from,trail.end)<4) return true;
        return false;
    }
    void pulse(Point2D point,double time,SolidBounds door) {
        for (var link:links) {
            var a=link.first.center();
            var b=link.ground!=null?link.ground:link.second.center();
            if (ShotField.distanceToSegment(point,a,b)>3*TILE || !field.visible(a,b,door)
                    || !field.visible(point,a,door)) continue;
            field.mods.discovered.accept(ModLink.STORM);
            field.arc(a,b);
            shockLine(link.volley,a,b,time,false,door,List.copyOf(targets));
        }
    }
    void carry(Target source,Point2D at,SolidBounds door) {
        if (!bombs.containsKey(source)) return;
        var next=targets.stream().filter(t -> t!=source && t.center().distance(at)<6*TILE
                        && field.visible(at,t.center(),door))
                .min(Comparator.comparingDouble(t -> t.center().distance(at))).orElse(null);
        if (next==null) return;
        var mark=bombs.remove(source);
        visuals.getChildren().remove(mark.view);
        field.mods.discovered.accept(ModLink.CARRIER);
        field.beam(at,next.center(),ModFx.HIVE);
        burst(mark.layers.getFirst(),next.center(),2*TILE,.4+.2*(mark.layers.size()-1),FIRE,door);
    }
    private void updateCores(double time,double dt,SolidBounds door) {
        cores.removeIf(core -> {
            double left = Math.max(0,core.end-time);
            core.view.setRadius(3*TILE*(.2+.8*left));
            core.view.setStrokeDashOffset(left*48);
            if ((int)(left*7)!=(int)((left+dt)*7))
                field.mods.fx.fan(core.center,ModFx.GOLD,core.view.getRadius(),left*10,Math.PI*2,true);
            double duration = Math.max(0,Math.min(time,core.end)-Math.max(time-dt,core.end-1));
            for (Target target : targets) {
                if (target.boss || !(target.owner instanceof GrassEnemy mob) || mob.elite) continue;
                var vector = core.center.subtract(target.center());
                double distance = vector.magnitude();
                if (distance<=3*TILE && field.visible(target.center(),core.center,door))
                    mob.pushMagnetic(vector.normalize().multiply(Math.min(distance,3*TILE*duration)));
            }
            if (left>EPS) return false;
            visuals.getChildren().remove(core.view);
            burst(core.volley,core.center,3*TILE,.5,MAGNET,door);
            for (var stored:core.needles) field.needles(stored.volley,core.center,stored.victim);
            for (int i=0;i<core.captured;i++)
                field.seeker(core.volley,core.center,i*Math.PI/3,.25,WeaponMod.MAGNET_STORM,door);
            return true;
        });
    }

    private static final class Link {
        final Target first,second;
        final Point2D ground;
        final VolleyBudget volley;
        final Polyline view = new Polyline();
        double next;
        int ticks;
        Link(VolleyBudget volley,Target first,Target second,Point2D ground,double now) {
            this.volley=volley;
            this.first=first;
            this.second=second;
            this.ground=ground;
            next=now+.5;
            view.setStroke(ARC);
            view.setStrokeWidth(1.75);
        }
    }

    private void connect(VolleyBudget volley,Target target,double time,SolidBounds door) {
        var previous = poles.put(volley.spec.profile(),target);
        if (previous==null || !targets.contains(previous)) return;
        if (previous==target && !target.boss) return;
        var at = target.center();
        Point2D ground = null;
        if (previous==target) {
            var box = target.box.get();
            ground = new Point2D(at.getX(),box.y()+box.height());
        }
        if (!field.visible(previous.center(),ground==null ? at : ground,door)) return;
        if (links.size()==3) visuals.getChildren().remove(links.removeFirst().view);
        var link = new Link(volley,previous,target,ground,time);
        add(link.view);
        links.add(link);
        GameSound.ARC_ZAP.play();
    }

    private void updateLinks(double time,SolidBounds door) {
        links.removeIf(link -> {
            if (targets.contains(link.first) && targets.contains(link.second)) {
                var from = link.first.center();
                var to = link.ground==null ? link.second.center() : link.ground;
                ModFx.zigzag(link.view,from,to,time,3);
                link.view.setVisible(field.visible(from,to,door));
                while (link.ticks<4 && time+EPS>=link.next) {
                    link.ticks++;
                    link.next+=.5;
                    if (link.view.isVisible()) {
                        field.arc(from,to);
                        shockLine(link.volley,from,to,time,false,door,List.copyOf(targets));
                    }
                }
                if (link.ticks<4) return false;
            }
            visuals.getChildren().remove(link.view);
            return true;
        });
    }

    static final class Trail {
        final VolleyBudget volley;
        final Point2D from;
        final double start;
        final Polyline view = new Polyline();
        Point2D end;
        double last;
        Trail(VolleyBudget volley,Point2D from,double time) {
            this.volley=volley;
            this.from=from;
            this.start=time;
            view.setStroke(ARC);
            view.setStrokeWidth(1.35);
        }
    }

    Trail path(VolleyBudget volley,Trail trail,Point2D from,Point2D to,double now,SolidBounds door) {
        if (volley.spec.trajectory()==WeaponMod.ION_TRAIL) {
            if (trail==null) {
                trail = new Trail(volley,from,now);
                trails.add(trail);
                add(trail.view);
            }
            trail.last=now;
            trail.end=to;
        } else if (volley.spec.trajectory()==WeaponMod.GRAVITY_ROUND) {
            Point2D axis=to.subtract(from);
            double length=axis.dotProduct(axis);
            for (Target target : targets) {
                if (target.boss || !(target.owner instanceof GrassEnemy mob) || mob.elite) continue;
                Point2D center=target.center();
                double t=center.subtract(from).dotProduct(axis)/length;
                if (t<0 || t>1) continue;
                Point2D foot=from.interpolate(to,t);
                double gap=foot.distance(center);
                if (gap<=1.5*TILE && gap>EPS && field.visible(foot,center,door) && volley.pullOnce(target.owner)) {
                    mob.pushMagnetic(foot.subtract(center).normalize().multiply(Math.min(TILE*.5,gap)));
                    field.beam(center,foot,MAGNET);
                }
            }
        }
        return trail;
    }

    private void shockLine(VolleyBudget volley,Point2D from,Point2D to,double now,boolean ion,
                           SolidBounds door,List<Target> candidates) {
        double dx=to.getX()-from.getX(),dy=to.getY()-from.getY();
        for (Target target : candidates) {
            if (target.defeatedAt != null) continue;
            if (ion && now+EPS<ionReady.getOrDefault(target,0.0)) continue;
            var box=target.box.get();
            var bounds=new SolidBounds(box.x()-1,box.y()-1,box.width()+2,box.height()+2);
            double t=bounds.hit(from.getX(),from.getY(),dx,dy);
            if (t>1 || !field.visible(from.interpolate(to,t),target.center(),door)) continue;
            if (ion) ionReady.put(target,now+.3);
            field.attachmentDamage(volley,target,volley.spec.baseDamage()*.15,Point2D.ZERO);
        }
    }

    private void updateTrails(double now,SolidBounds door) {
        // A lethal tick can detach a target. Share one stable list across all active paths.
        var candidates = List.copyOf(targets);
        trails.removeIf(trail -> {
            double left=trail.last+.8-now;
            if (left<=EPS) {
                visuals.getChildren().remove(trail.view);
                return true;
            }
            double duration=trail.last-trail.start;
            Point2D start=duration<=left ? trail.from : trail.from.interpolate(trail.end,1-left/duration);
            ModFx.zigzag(trail.view,start,trail.end,now,1.5);
            trail.view.setOpacity(Math.min(.72,left*2));
            shockLine(trail.volley,start,trail.end,now,true,door,candidates);
            return false;
        });
        ionReady.entrySet().removeIf(entry -> now>=entry.getValue());
    }

    private void positionMarks(Map<Target,Mark> marks,boolean egg,double time) {
        marks.entrySet().removeIf(entry -> {
            Mark mark=entry.getValue();
            if (!targets.contains(entry.getKey())) {
                visuals.getChildren().remove(mark.view);
                return true;
            }
            var box=entry.getKey().box.get();
            mark.view.setTranslateX(box.x()+box.width()/2-2*mark.layers.size());
            mark.view.setTranslateY(box.y()-(egg ? 5 : 9));
            if (!egg) mark.view.setOpacity(.7+.3*Math.sin((mark.deadline-time)*20));
            return false;
        });
    }

    void update(double time,double dt,SolidBounds door) {
        if (!cores.isEmpty()) updateCores(time,dt,door);
        if (!links.isEmpty()) updateLinks(time,door);
        if (!trails.isEmpty() || !ionReady.isEmpty()) updateTrails(time,door);
        if (!bombs.isEmpty()) {
            for (var target : List.copyOf(bombs.keySet()))
                if (targets.contains(target) && bombs.get(target).deadline<=time+EPS)
                    detonate(target,target.center(),door);
        }
        while (!deaths.isEmpty()) {
            Death dead = deaths.removeFirst();
            detonate(dead.target,dead.point,door);
            hatch(dead.target,dead.point,door);
        }
        if (!bombs.isEmpty()) positionMarks(bombs,false,time);
        if (!eggs.isEmpty()) positionMarks(eggs,true,time);
        if (!poles.isEmpty()) poles.values().removeIf(t -> !targets.contains(t));
    }
}
