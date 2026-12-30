package com.chambyrinth;

import javafx.geometry.Point2D;
import java.util.*;
import java.util.function.Consumer;
import com.chambyrinth.ShotField.Target;
import static com.chambyrinth.RoomLandscape.TILE;
import static com.chambyrinth.ModFx.*;
import static com.chambyrinth.WeaponMod.*;

/** Room-local effects. A secondary hit cannot launch a new volley or a switch technique. */
final class CombatMods {
    final ShotField field;
    final List<Target> targets;
    final ModFx fx;
    final AttachmentField attachments;
    WeaponState weapons;
    Consumer<ModLink> discovered=link -> {};
    private record Timer(double when,Consumer<SolidBounds> action) {}
    private final PriorityQueue<Timer> timers=new PriorityQueue<>(Comparator.comparingDouble(Timer::when));
    private final Map<WeaponState.Profile,Double> hunts=new EnumMap<>(WeaponState.Profile.class);
    private record Ember(Point2D at,double expires) {}
    private final Deque<Ember> embers=new ArrayDeque<>();
    void flame(Point2D at) {
        if (embers.size()>=48) embers.removeFirst();
        embers.addLast(new Ember(at,time+.45));
    }
    private boolean drawFire(Point2D at,SolidBounds door) {
        for (var it=embers.iterator();it.hasNext();) {
            var e=it.next();
            if (e.at.distance(at)>2*TILE || !field.visible(e.at,at,door)) continue;
            it.remove();
            field.beam(e.at,at,FIRE);
            return true;
        }
        return field.embers(at,door);
    }
    private double time, anchorUntil, pulseUntil;
    private Point2D anchor, pulse;
    private VolleyBudget anchorSource;
    private long pulseId;
    CombatMods(ShotField field,List<Target> targets,AttachmentField attachments) {
        this.field=field;
        this.targets=targets;
        this.attachments=attachments;
        fx=new ModFx(field);
    }
    void clear() {
        timers.clear();
        embers.clear();
        anchor=pulse=null;
        anchorSource=null;
        hunts.clear();
        fx.clear();
    }
    void update(double now,double dt,Point2D center,SolidBounds door) {
        time=now;
        while (!embers.isEmpty() && embers.getFirst().expires<=now) embers.removeFirst();
        fx.update(dt,weapons,center);
        while (!timers.isEmpty() && timers.peek().when<=time+1e-9) timers.remove().action.accept(door);
        if (time>=anchorUntil) { anchor=null; anchorSource=null; }
        if (anchor!=null && (int)(now*8)!=(int)((now-dt)*8))
            fx.fan(anchor,GOLD,21,now*6,Math.PI*2,true);
        if ((int)(now*5)!=(int)((now-dt)*5))
            for (var target:targets) if (target.burn!=null)
                field.bodyCues.anchored("fire/flame-pillar",target.center().add(0,5),16,.26,.85);
    }
    void later(double delay,Consumer<SolidBounds> action) { timers.add(new Timer(time+delay,action)); }
    Point2D steer(VolleyBudget volley,Point2D at,Point2D dir,SolidBounds door) {
        if (anchor==null || volley==anchorSource || anchor.distance(at)>2*TILE || !field.visible(at,anchor,door)) return dir;
        var d=anchor.subtract(at).normalize();
        return dir.dotProduct(d)>0 ? dir.interpolate(d,.45).normalize() : dir;
    }
    private List<Target> near(Point2D at,double radius,SolidBounds door) {
        return targets.stream().filter(t -> at.distance(t.center())<=radius && field.visible(at,t.center(),door)).toList();
    }
    void area(VolleyBudget volley,Point2D at,double radius,double ratio,SolidBounds door) {
        for (Target t:near(at,radius,door))
            field.attachmentDamage(volley,t,volley.spec.baseDamage()*ratio,t.center().subtract(at).normalize());
    }
    void thunder(VolleyBudget v,Point2D at) {
        fx.fan(at,ARC,13,0,Math.PI*2,true);
        later(.15,door -> {
            fx.lightning(at);
            GameSound.ARC_ZAP.play();
            area(v,at,1.5*TILE,.35,door);
        });
    }
    void launch(VolleyBudget v,Point2D center,Point2D start,Point2D aim,double angle,SolidBounds door,SwitchCombo.Move area) {
        var spec=v.spec;
        var e=spec.extras();
        Point2D forward=unit(angle);
        Point2D sight=aim==null || center.distance(aim)<1 ? center.add(forward.multiply(spec.range())) : aim;
        if (!v.isEcho()) {
            if (e.pulse()) {
                pulse=center;
                pulseUntil=time+.12;
                pulseId++;
                fx.spray(center,GOLD,3*TILE);
                field.cues.play("explosions/implosion",center.getX(),center.getY(),100,.26,0,.52);
                if (spec.linked(ModLink.STORM)) attachments.pulse(center,time,door);
            }
            for (int i=0;i<e.prisms();i++) {
                var source=prism(center,i);
                var from=field.visible(center,source,door)?source:center;
                later(.045*i,d -> {
                    ModLink link=e.prismLink();
                    if (link!=null) discovered.accept(link);
                    int spread=link==ModLink.KALEIDOSCOPE?1:0;
                    for (int j=-spread;j<=spread;j++) {
                        double ratio=spread==0?.25:j==0?.125:.0625;
                        if (area==null || link==ModLink.MATRIX) {
                            field.modBeam(v,from,sight,j*.13,ratio,link,d);
                            continue;
                        }
                        double radius=area.radiusTiles()*TILE*spec.range()/WeaponState.Profile.SHOTGUN.range;
                        double arc=Math.toRadians(area.angle());
                        double heading=angle+j*.13;
                        var axis=unit(heading);
                        fx.fan(from,JADE,Math.min(52,radius),heading,arc,false);
                        for (var target:near(from,radius,d)) {
                            var dir=target.center().subtract(from).normalize();
                            if (dir.dotProduct(axis)>=Math.cos(arc*.5))
                                field.attachmentDamage(v,target,v.basis*ratio,dir);
                        }
                    }
                });
            }
        }
        if (e.bees()) bees(v,center,2,.20,HIGH_FREQUENCY,door);
        if (spec.thirdCharge()) fx.spray(start,ARC,12);
        if (e.needles()) fx.fan(start,GOLD,16,angle,2,true);
        if (area!=null) return;
        if (spec.action()==INTERLOCK || e.wings() || (spec.trajectory()==MAGNET_NOZZLE && spec.linked(ModLink.TWIN))) {
            int count=e.fullShield() || e.wings()?2:1;
            for (int i=0;i<count;i++) {
                var side=center.add(unit(angle+(i==0?1:-1)*Math.PI/2).multiply(13));
                if (!field.visible(center,side,door)) side=center;
                field.modBeam(v,side,sight,0,e.wings()?.25:.15,
                        spec.linked(ModLink.JUDGE)?ModLink.JUDGE:null,door);
            }
        }
        if (spec.trajectory()==MAGNET_NOZZLE) field.orbit(v,start,angle,sight);
    }
    void bees(VolleyBudget v,Point2D center,int count,double ratio,WeaponMod source,SolidBounds door) {
        GameSound.HIVE_BEE.play();
        fx.spray(center,HIVE,16);
        for (int i=0;i<count;i++) {
            double angle=i*Math.PI*2/count;
            field.seeker(v,center,angle,ratio,source,door);
        }
    }
    void ignite(VolleyBudget v,Target t,double ratio) {
        if (!targets.contains(t) || t.burn!=null) return;
        t.burn=v;
        t.burnAt=time+1;
        t.burnRatio=ratio;
        field.bodyCues.anchored("fire/flame-pillar",t.center().add(0,6),24,.38,.9);
    }
    void impact(VolleyBudget v,Target victim,Point2D at,Point2D dir,Point2D origin,SolidBounds door) {
        ShotSpec s=v.spec;
        boolean first=v.firstModHit();
        boolean hall=s.trajectory()==SUPER_PIERCE && s.linked(ModLink.HALL);
        if (first && s.action()==HEAT_LOCK || hall && (first || v.automatic==null)) {
            int index=hall?v.registerBackfire(victim.owner):1;
            if (index>0) {
                if (index>1 || s.action()!=HEAT_LOCK) discovered.accept(ModLink.HALL);
                burnBack(v,at,origin,.35+.07*(index-1));
            }
        }
        if (!first) return;
        if (s.action()==POWER || s.trajectory()==HEAVY) {
            boolean heavy=s.trajectory()==HEAVY;
            var center=victim.defeatedAt==null?victim.center():victim.defeatedAt;
            if (heavy) {
                field.bodyCues.anchored("ice/frost-nova",center,61,.32,.82);
                fx.spray(center,ICE,24);
            }
            if (s.action()==POWER) fx.fan(center,JADE,36,Math.atan2(dir.getY(),dir.getX()),1.9,false);
            for (var other:near(center,2*TILE,door)) {
                var delta=other.center().subtract(center);
                if (heavy && delta.magnitude()<=1.5*TILE) {
                    var push=other==victim?dir:delta.normalize();
                    field.attachmentDamage(v,other,s.baseDamage()*.15,push);
                    if (!other.boss && other.owner instanceof GrassEnemy mob && !mob.elite)
                        mob.pushMagnetic(push.multiply(TILE*.5));
                }
                if (s.action()==POWER && other!=victim && delta.normalize().dotProduct(dir)>.5) {
                    if (s.linked(ModLink.EGGS)) {
                        attachments.plant(v,other,time,door);
                        discovered.accept(ModLink.EGGS);
                    }
                    field.attachmentDamage(v,other,s.baseDamage()*.25,dir);
                }
            }
        }
        if (s.extras().needles()) {
            if (!(s.linked(ModLink.FLOWER) && attachments.storeNeedles(v,victim.owner,at,door)))
                field.needles(v,at,victim.owner);
        }
        if (s.action()==AIR_FUEL && s.extras().hot() && s.impact()!=FOCUS_HEAT) ignite(v,victim,.15);
    }
    private void burnBack(VolleyBudget v,Point2D from,Point2D to,double delay) {
        int n=(int)Math.ceil(from.distance(to)/TILE);
        for (int i=0;i<=n;i++) {
            Point2D point=from.interpolate(to,(double)i/Math.max(1,n));
            later(delay+i*.035,door -> {
                if (!field.visible(from,point,door)) return;
                flame(point);
                field.bodyCues.anchored("fire/flame-pillar",point.add(0,6),32,.29,.9);
                boolean electric=v.spec.linked(ModLink.CIRCUIT) && attachments.ionAt(v,point);
                if (electric) {
                    discovered.accept(ModLink.CIRCUIT);
                    field.arc(point,point.add(0,-17));
                }
                for (var t:near(point,TILE,door)) if (v.backfireHit(t.owner)) {
                    if (electric) ignite(v,t,.15);
                    field.attachmentDamage(v,t,v.spec.baseDamage()*(electric?.55:.4),Point2D.ZERO);
                }
            });
        }
    }
    void effect(VolleyBudget v,Target target,Point2D at,SolidBounds door) {
        var s=v.spec;
        switch (s.impact()) {
            case THIRD -> { if (s.thirdCharge()) thunder(v,at); }
            case RESONANCE -> {
                anchor=at;
                anchorSource=v;
                anchorUntil=time+2;
                fx.fan(at,GOLD,32,0,Math.PI*2,true);
            }
            case PREDATORY -> {
                if (time>=hunts.getOrDefault(s.profile(),0d) && target.healthFraction.getAsDouble()<.35) {
                    hunts.put(s.profile(),time+1.5);
                    bees(v,at,2,.25,PREDATORY,door);
                }
            }
            case FOCUS_HEAT -> {
                if (!targets.contains(target)) return;
                if (!field.isolated(target)) {
                    if (s.action()==AIR_FUEL && s.extras().hot()) ignite(v,target,.15);
                    return;
                }
                if ((target.burn!=null && target.burn!=v) || drawFire(at,door)) {
                    fx.fan(at,FIRE,31,0,Math.PI*2,true);
                    field.attachmentDamage(v,target,s.baseDamage()*.30,Point2D.ZERO);
                }
                if (target.burn==v && !s.burning()) target.burnRatio=.15;
                else ignite(v,target,.15);
            }
            default -> { }
        }
    }
    void beeHit(VolleyBudget v,Target target,Point2D at,WeaponMod source,SolidBounds door) {
        var s=v.spec;
        if (source==HIVE_CELL) {
            field.bodyCues.anchored("nature/spore-burst",at.add(0,7),39,.3,.82);
            for (var other:near(at,TILE,door)) if (other!=target)
                field.attachmentDamage(v,other,s.baseDamage()*.30,other.center().subtract(at).normalize());
        }
        if (source==PARASITE && s.extras().hot() && s.linked(ModLink.QUEEN)) {
            discovered.accept(ModLink.QUEEN);
            fx.explosion(at,21,false);
            area(v,at,21,.30,door);
        }
        if (source==SWARM_VOLLEY && s.extras().hot() && s.linked(ModLink.FLAME)) {
            ignite(v,target,.15);
            discovered.accept(ModLink.FLAME);
        }
        if (source==HOMING_BEE && v.isEcho() && s.linked(ModLink.GHOST)) {
            discovered.accept(ModLink.GHOST);
            later(.45,d -> {
                var point=targets.contains(target)?target.center():at;
                fx.explosion(point,21,false);
                area(v,point,21,.4,d);
            });
        }
        if (source==HIGH_FREQUENCY && s.linked(ModLink.CARRIER)) attachments.carry(target,at,door);
    }

    // Manual reflection has priority. Only ordinary hostile projectiles enter this path.
    boolean intercept(SeedBolt bolt,Point2D center,Point2D step,double wall,double hit,SolidBounds door) {
        if (weapons==null || bolt.reflected) return false;
        var end=bolt.position.add(step.multiply(Math.min(1,Math.min(wall,hit))));
        if (attachments.absorb(bolt.position,end,door)) return true;
        if (pulse!=null && time<pulseUntil && bolt.pulse!=pulseId
                && ShotField.distanceToSegment(pulse,bolt.position,end)<=3*TILE && field.visible(pulse,bolt.position,door)) {
            bolt.pulse=pulseId;
            var delta=bolt.position.subtract(pulse);
            bolt.angle+=Math.copySign(Math.PI*.37,step.getX()*delta.getY()-step.getY()*delta.getX());
            bolt.homing=0;
            fx.spray(bolt.position,GOLD,11);
        }
        if (mirror(center,bolt.position,end,door)) {
            bolt.reflect(step.multiply(-1));
            bolt.nest=nest();
        } else if (!bolt.grazed && hit>1) bolt.grazed=graze(center,bolt.position,end,door);
        return false;
    }
    boolean mirror(Point2D center,Point2D from,Point2D end,SolidBounds door) {
        if (weapons==null) return false;
        for (int i=0;i<weapons.mirrors();i++) {
            var point=shield(center,i,time);
            if (ShotField.distanceToSegment(point,from,end)>9 || !field.visible(center,point,door)) continue;
            weapons.breakMirror();
            fx.spray(point,ICE,22);
            field.bodyCues.anchored("impacts/parry",point.add(0,6),37,.23,.9);
            return true;
        }
        return false;
    }
    boolean graze(Point2D center,Point2D from,Point2D end,SolidBounds door) {
        if (weapons==null || weapons.active(WeaponMod.Slot.ACTION)!=MOBILE) return false;
        // Only award the closest pass, never a bullet still heading straight for the player.
        var delta=end.subtract(from);
        if (delta.dotProduct(center.subtract(from))<0 || delta.dotProduct(center.subtract(end))>0
                || ShotField.distanceToSegment(center,from,end)>17 || !field.visible(center,end,door)) return false;
        fx.spray(end,ICE,15);
        return weapons.graze();
    }
    WeaponState.Profile nest() {
        return ModLink.NEST.matches(weapons,weapons.equipped()) ? weapons.equipped() : null;
    }
    void reflectedHit(WeaponState.Profile nest,Object owner,SolidBounds door) {
        if (nest==null) return;
        for (var t:targets) if (t.owner==owner) {
            var s=ShotSpec.plain(nest);
            var v=new VolleyBudget(s,s.baseDamage());
            v.suppressRefund();
            attachments.plant(v,t,time,door);
            discovered.accept(ModLink.NEST);
            return;
        }
    }
}
