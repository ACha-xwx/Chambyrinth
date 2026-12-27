package com.chambyrinth;

import javafx.geometry.Point2D;
import java.util.List;

/** A signature cast occupies its own attack window. The warning and impact share these coordinates. */
final class SlimeSpecials {
    enum Skill {
        GEL("霜核爆点", 30), SPORES("裂隙冰环", 0), ICE("腐晶地刺", 24), SHARDS("孢晶扇射", 0),
        PILLARS("连锁火柱", 24), FIRE_RING("熔核火环", 0);
        final String title;
        final int radius;
        Skill(String title,int radius) { this.title=title;this.radius=radius; }
    }
    static final double WARNING=.95;
    static final double SPECIAL_HALF_ANGLE=36;
    private final int[] casts=new int[3];
    private int nextColor, beats;
    private double cooldown=3.5;
    double age;
    Skill skill;
    private SlimeEncounter.Body caster;
    Point2D origin=Point2D.ZERO, aim=new Point2D(1,0);
    List<Point2D> marks=List.of();
    boolean ringHit;

    void reset() {skill=null;cooldown=2.8;marks=List.of();}
    void tickCooldown(double dt) {cooldown=Math.max(0,cooldown-dt);}
    boolean begin(SlimeEncounter boss,Point2D player) {
        if(cooldown>0) return false;
        for(int i=0;i<3;i++) {
            int index=nextColor;
            nextColor=(nextColor+1)%3;
            var body=boss.bodies.get(index);
            if(!body.alive()) continue;
            skill=Skill.values()[2*index+(casts[index]++%2)];
            age=0;beats=0;ringHit=false;
            origin=body.feet;
            caster=body;
            Point2D delta=player.subtract(origin);
            aim=delta.magnitude()<1?new Point2D(1,0):delta.normalize();
            Point2D side=SlimeEncounter.rotate(aim,90);
            Point2D mark=SlimeEncounter.clampArena(player,SlimeEncounter.EDGE-31);
            marks=switch(skill) {
                case GEL -> List.of(mark,SlimeEncounter.clampArena(mark.add(side.multiply(44)),SlimeEncounter.EDGE-31));
                case ICE -> List.of(mark,SlimeEncounter.clampArena(mark.add(side.multiply(43)),SlimeEncounter.EDGE-27),
                        SlimeEncounter.clampArena(mark.add(aim.multiply(70)),SlimeEncounter.EDGE-27));
                case PILLARS -> List.of(mark,SlimeEncounter.clampArena(mark.add(aim.multiply(43)),SlimeEncounter.EDGE-27),
                        SlimeEncounter.clampArena(mark.add(aim.multiply(86)),SlimeEncounter.EDGE-27));
                default -> List.of(mark);
            };
            return true;
        }
        return false;
    }
    static double ringRadius(double activeTime) {return 16+Math.clamp(activeTime,0,1)*184;}
    void advance(double dt,SlimeEncounter boss,Point2D player,SlimeEncounter.Events events) {
        age+=dt;
        double active=age-WARNING;
        if(active<0) return;
        if(skill==Skill.FIRE_RING) {
            double radius=ringRadius(active);
            if(!ringHit && Math.abs(origin.distance(player)-radius)<=7) {
                ringHit=true;events.hurt(2);
            }
        } else if(skill==Skill.SHARDS || skill==Skill.SPORES) {
            if(beats==0) {
                boolean icy=skill==Skill.SPORES;
                int count=icy?28:9;
                for(int i=0;i<count;i++) {
                    double angle=icy?i*360./count:(2.0*i/(count-1)-1)*SPECIAL_HALF_ANGLE;
                    if(icy && (angle<SPECIAL_HALF_ANGLE || angle>360-SPECIAL_HALF_ANGLE)) continue;
                    var dir=SlimeEncounter.rotate(aim,angle);
                    boss.bolts.add(new SlimeEncounter.Bolt(origin.add(dir.multiply(15)),dir.multiply(icy?115:187),
                            icy,1,icy,!icy).from(caster));
                }
                beats++;
            }
        } else if(beats<marks.size() && active>=beats*.43) {
            Point2D at=marks.get(beats++);
            events.specialFx(skill,at);
            if(player.distance(at)<=skill.radius) {
                if(skill==Skill.GEL) events.freezePlayer(.35);
                else {
                    events.hurt(skill==Skill.GEL?1:2);
                    if(skill==Skill.ICE) events.poisonPlayer(2);
                }
            }
        }
        double end=skill==Skill.FIRE_RING?1.08:(marks.size()-1)*.43+.34;
        if(active>=end) {skill=null;cooldown=6.0/boss.attackRate();}
    }
}
