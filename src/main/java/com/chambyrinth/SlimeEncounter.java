package com.chambyrinth;

import javafx.geometry.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Local world coordinates, relative to the centre of the round, 32-tile boss arena. */
final class SlimeEncounter {
    enum Formation { STACK, CROSS, SPLIT, GIANT, CLEARED }
    enum Move { NONE, RINGS, CROSS, SLAM, FAN, CHARGE, SWEEP }
    enum Support { NONE, MEND, WARD }
    enum ZoneElement { ICE, POISON, FIRE }
    enum FinalArena { NONE, ICE, POISON, FIRE }
    static final double CAST_TIME=.72;
    static final int MEND_POINTS=12, WARD_POINTS=16;

    static final int RING_BULLETS = 56;
    static final int RING_FIRST_LANE = 6;
    static final int CROSS_LANES_PER_SIDE = 3, CROSS_LANE_SPACING = 8;
    static final double FAN_STEP = 6.5;
    static final int ENRAGED_SLAM_HITS = 3;
    static final int PHASE_HEALTH = 300;
    static final int MAX_TOTAL_HEALTH = 3 * PHASE_HEALTH;
    static final int LOOP2_MAX_TOTAL_HEALTH = 1250;
    private final double maxTotalHealth, phaseHealth;
    double maxTotalHealth() { return maxTotalHealth; }
    double phaseHealth() { return phaseHealth; }
    static final double ENRAGED_SLAM_INTERVAL = 1.20;
    static final double SLAM_FLIGHT = .84;
    static final double SWEEP_DURATION = .68;
    static final double SWEEP_WARNING = 1.10;
    static final double SWEEP_SAFE_RADIUS = 28;
    static final double EDGE = 218;
    private static final double BASE_SCALE = 2.5, GIANT_SCALE = BASE_SCALE * 1.35;
    private static final double STACK_STEP = 10 * BASE_SCALE;
    private static final double RELOCATE = .48;
    static final double GOO_WARNING=.65, GOO_LIFETIME=2.6, GOO_RADIUS=26;
    static final double SLAM_ZONE_LIFETIME=GOO_LIFETIME, SLAM_ZONE_RADIUS=GOO_RADIUS;
    static final double FROST_WALK_MULTIPLIER=.55;
    static final double CRYSTAL_DELAY=.30, RUPTURE_DELAY=.45, RUPTURE_FLASH=.20;
    static final List<Point2D> FINAL_FIRE_VENTS=List.of(
            new Point2D(-146,-110),new Point2D(153,-82),new Point2D(2,151));
    Point2D goo, gooFrom;
    double gooAge, gooCooldown=2.0;
    static final class SlamZone {
        final int owner;
        final ZoneElement element;
        final Point2D center;
        double age, damageClock;
        SlamZone(int owner,ZoneElement element,Point2D center) {
            this.owner=owner;this.element=element;this.center=center;
        }
    }
    final List<SlamZone> slamZones=new ArrayList<>();
    final SlimeSpecials specials=new SlimeSpecials();
    boolean sticky(Point2D player) {
        return goo!=null && gooAge>=GOO_WARNING && goo.distance(player)<=GOO_RADIUS;
    }
    boolean frosted(Point2D player) {
        return slamZones.stream().anyMatch(zone->zone.element==ZoneElement.ICE
                && zone.center.distance(player)<=SLAM_ZONE_RADIUS);
    }
    boolean dashDisabled(Point2D player) { return frosted(player); }
    double movementMultiplier(Point2D player) {
        return sticky(player)||frosted(player)?FROST_WALK_MULTIPLIER:1;
    }
    void addSlamZone(int owner,Point2D center) {
        ZoneElement element=switch(owner) {case 0->ZoneElement.ICE;case 1->ZoneElement.POISON;default->ZoneElement.FIRE;};
        slamZones.removeIf(zone->zone.owner==owner);
        slamZones.add(new SlamZone(owner,element,center));
    }
    void updateSlamZones(double dt,Point2D player,Events events) {
        for(var it=slamZones.iterator();it.hasNext();) {
            SlamZone zone=it.next();
            zone.age+=dt;
            if(zone.element!=ZoneElement.ICE && zone.center.distance(player)<=SLAM_ZONE_RADIUS) {
                zone.damageClock+=dt;
                while(zone.damageClock>=1) {
                    events.zoneDamage(zone.element);
                    zone.damageClock-=1;
                }
            } else if(zone.element!=ZoneElement.ICE) zone.damageClock=0;
            if(zone.age>=SLAM_ZONE_LIFETIME) it.remove();
        }
    }
    private void updateGoo(double dt,Point2D player) {
        Body caster=bodies.getFirst();
        if(!caster.alive()) { goo=null; return; }
        if(goo!=null) {
            gooAge+=dt;
            if(gooAge>=GOO_WARNING+GOO_LIFETIME) goo=null;
        }
        gooCooldown-=dt;
        if(gooCooldown<=0 && caster.shift<=0) {
            goo=clampArena(player,EDGE);
            gooFrom=caster.feet.add(0,-12-caster.lift);
            gooAge=0;
            gooCooldown=4.8/attackRate();
        }
    }
    static final class Body implements ShotField.PenetrationGroup {
        private Object formationId;
        public Object penetrationGroup() { return stacked?formationId:null; }
        final int index;
        double phaseDamage, lifetimeDamage;
        boolean retired, enraged, stacked;
        double shift, flash, lift;
        Point2D feet, from, landing;
        Body(int index, Point2D feet) {
            this.index=index;
            this.feet=this.from=this.landing=feet;
        }
        void recordHit(double amount, double phaseHealth) {
            phaseDamage+=amount;
            lifetimeDamage+=amount;
            if (!enraged && lifetimeDamage>=phaseHealth*.5) {
                enraged=true;
                shift=.5;
            }
            flash=.12;
        }
        boolean alive() { return !retired; }
    }

    static final class IndependentAttack {
        final Body body;
        final Move move;
        final double delay;
        Point2D origin, mark, aim;
        double age;
        boolean released, followupReleased, contact;
        IndependentAttack(Body body,double delay,Point2D player) {
            this.body=body;this.delay=delay;this.move=switch(body.index) {
                case 0 -> Move.SLAM; case 1 -> Move.FAN; default -> Move.CHARGE;
            };
            origin=body.feet;
            Point2D delta=player.subtract(origin);
            aim=delta.magnitude()<1?new Point2D(1,0):delta.normalize();
            mark=clampArena(player,EDGE-22);
        }
        double warning() {
            return switch(move) {case SLAM->.61;case FAN->.52;default->.65;};
        }
    }

    private static final Point2D[] STATIONS={
        new Point2D(-85,28), new Point2D(79,-60),new Point2D(58,78)
    };
    private static Point2D stackFeet(Point2D anchor, int layer) {
        return anchor.add(layer==1?-5:layer==2?4:0, (1-layer)*STACK_STEP);
    }
    private static final Point2D ENTRY_STACK = new Point2D(0,-10);
    final List<Body> bodies=List.of(new Body(0,stackFeet(ENTRY_STACK,0)),
            new Body(1,stackFeet(ENTRY_STACK,1)),new Body(2,stackFeet(ENTRY_STACK,2)));
    Formation formation=Formation.STACK;
    Move move=Move.NONE;
    Body attacker, partner;
    Point2D origin=Point2D.ZERO, mark=Point2D.ZERO, aim=new Point2D(1,0), crossAim=aim;
    double time, recovery=.32, warning, settling, transitionLength=RELOCATE;
    boolean second;
    int sweepSide=-1;
    Point2D sweepAxis=new Point2D(1,0);
    int cycle;
    int slamHitIndex;
    private final Random patterns;
    int alive=3;
    private int turn;
    private boolean volley, contact, signatureReleased;
    boolean dropTriggered;
    private double sweepFront;
    Point2D orb;
    final List<Bolt> bolts=new ArrayList<>();
    final List<IndependentAttack> independentAttacks=new ArrayList<>();
    private boolean independentRoundStarted;
    private FinalArena previousFinalArena=FinalArena.NONE;
    private double finalArenaAge, finalFireballCooldown;
    private int finalFireballVent;
    private double health;
    private boolean phaseChanging;
    int pulseCount;
    double shield, castTimeLeft;
    Support support=Support.NONE;
    Body caster;
    private double supportCooldown=5;
    private final Random supportRolls;
    private final Random retirements;
    interface VitalListener {
        void changed(double previousHp,double hp,double previousShield,double shield,VolleyBudget volley);
    }
    private VitalListener vitalListener=(before,after,oldShield,newShield,volley)->{};
    void onVitalsChanged(VitalListener listener) { vitalListener=listener; }

    interface Events {
        void hurt(int damage);
        void energy();
        default void poisonPlayer(double duration) {}
        default void zoneDamage(ZoneElement element) { if(element!=ZoneElement.ICE) hurt(1); }
        default void absorbed(Point2D at) {}
        default void reflected(Point2D at, ReflectShield.ContactResult result) {}
        default void slamLanded(Point2D at) {}
        default void pass(Bolt bolt,Point2D chest,Point2D end,boolean misses) {}
        default void returned(Bolt bolt,Body hit) {}
        default void freezePlayer(double duration) {}
        default void specialFx(SlimeSpecials.Skill skill,Point2D at) {}
        ReflectShield reflector();
    }
    static final class Bolt {
        Body owner;
        Bolt from(Body source) { owner=source; return this; }
        Point2D at,velocity;
        final boolean marked;
        boolean friendly,grazed;
        WeaponState.Profile nest;
        final int damage;
        final boolean freezes;
        final boolean poisons;
        final boolean finalFireball;
        double fade;
        Bolt(Point2D at,Point2D v,boolean marked,int damage) {this(at,v,marked,damage,false,false,false);}
        Bolt(Point2D at,Point2D v,boolean marked,int damage,boolean freezes) {
            this(at,v,marked,damage,freezes,false,false);
        }
        Bolt(Point2D at,Point2D v,boolean marked,int damage,boolean freezes,boolean poisons) {
            this(at,v,marked,damage,freezes,poisons,false);
        }
        Bolt(Point2D at,Point2D v,boolean marked,int damage,boolean freezes,boolean poisons,boolean finalFireball) {
            this.at=at;velocity=v;this.marked=marked;this.damage=damage;
            this.freezes=freezes;this.poisons=poisons;this.finalFireball=finalFireball;
        }
    }

    SlimeEncounter() { this(new Random().nextLong()); }
    SlimeEncounter(long seed) { this(seed, CampaignLoop.FIRST); }
    SlimeEncounter(CampaignLoop loop) { this(new Random().nextLong(), loop); }
    SlimeEncounter(long seed, CampaignLoop loop) {
        health = maxTotalHealth = loop.slimeBossHealth();
        phaseHealth = maxTotalHealth / 3.0;
        patterns=new Random(seed);
        supportRolls=new Random(seed ^ 0x5ff31ab7L);
        retirements=new Random(seed ^ 0x17ac93e1L);
        bodies.forEach(b->{b.stacked=true;b.formationId=this;});
    }
    double damage(Body body,double amount) {
        return damage(body,amount,null);
    }
    double damage(Body body,double amount,VolleyBudget volley) {
        return damage(body,amount,volley,false);
    }
    private double damage(Body body,double amount,VolleyBudget volley,boolean finalArenaHit) {
        if(body==null || !body.alive() || phaseChanging || !finalArenaHit && hasSuperArmor(body) || !(amount>0)) return 0;
        double previousHp=total(), previousShield=shield;
        double absorbed=Math.min(shield,amount);
        shield-=absorbed;
        double nextGate=(alive-1)*phaseHealth;
        double through=Math.min(amount-absorbed,health-nextGate);
        if(through>0) {
            health-=through;
            body.recordHit(through, phaseHealth);
            if(health<=nextGate + 1e-9) {
                health=nextGate;
                List<Body> candidates=bodies.stream().filter(Body::alive).toList();
                Body retiring=candidates.get(retirements.nextInt(candidates.size()));
                retiring.retired=true;
                phaseChanging=true;
                for(Body other:bodies) other.phaseDamage=0;
            }
        }
        if(absorbed>0) body.flash=.12;
        double hp=total();
        if(previousHp!=hp || absorbed>0) vitalListener.changed(previousHp,hp,previousShield,shield,volley);
        return previousHp-hp+absorbed;
    }
    boolean hasSuperArmor(Body body) { return move==Move.SWEEP && body==attacker; }
    double total() { return health; }
    double damageFromFinalArena(double amount) {
        Body survivor=survivor();
        if(finalArena()!=FinalArena.POISON || survivor==null) return 0;
        return damage(survivor,amount,null,true);
    }
    FinalArena finalArena() {
        if(formation!=Formation.GIANT || alive!=1 || settling>0 || phaseChanging) return FinalArena.NONE;
        Body survivor=survivor();
        if(survivor==null) return FinalArena.NONE;
        return switch(survivor.index) {
            case 0 -> FinalArena.ICE;
            case 1 -> FinalArena.POISON;
            default -> FinalArena.FIRE;
        };
    }
    double finalArenaAge() { return finalArenaAge; }
    private Body survivor() { return bodies.stream().filter(Body::alive).findFirst().orElse(null); }

    private void updateFinalArena(double dt,Point2D player) {
        FinalArena current=finalArena();
        if(current!=previousFinalArena) {
            previousFinalArena=current;
            finalArenaAge=0;
            finalFireballVent=0;
            finalFireballCooldown=.42;
        }
        if(current==FinalArena.NONE) return;
        finalArenaAge+=dt;
        if(current!=FinalArena.FIRE) return;
        finalFireballCooldown-=dt;
        if(finalFireballCooldown>0) return;
        Point2D vent=FINAL_FIRE_VENTS.get(finalFireballVent++%FINAL_FIRE_VENTS.size());
        bolts.add(new Bolt(vent,direction(vent,player).multiply(235),false,2,false,false,true));
        finalFireballCooldown+=.86;
    }
    double attackRate() { return 1+.55*(3-alive); }
    int awakeningLevel() { return 3-alive; }

    double defeat() {
        double remaining=health+shield;
        vitalListener.changed(health,0,shield,0,null);
        health=0;
        shield=0;
        for(Body body:bodies) body.retired=true;
        return remaining;
    }

    private Body mostWounded() {
        Body result=null;
        for(Body b:bodies) if(b.alive() && (result==null || b.phaseDamage>result.phaseDamage)) result=b;
        return result;
    }
    static double supportChance(int survivors) { return survivors==1?.62:.28; }
    private boolean attemptSupport() {
        if(supportCooldown>0 || health>=alive*phaseHealth) return false;
        Body wounded=mostWounded();
        if(wounded==null) return false;
        supportCooldown=3.5/attackRate();
        if(supportRolls.nextDouble()>=supportChance(alive)) return false;
        beginSupport(shield<=0 && supportRolls.nextBoolean()?Support.WARD:Support.MEND,wounded);
        return support!=Support.NONE;
    }
    private void beginSupport(Support skill,Body wounded) {
        double available=alive*phaseHealth-health-shield;
        if(available<=0) return;
        caster=wounded;
        support=skill;
        castTimeLeft=CAST_TIME;
        supportCooldown=8/attackRate();
    }
    private void updateSupport(double dt) {
        castTimeLeft-=dt;
        if(castTimeLeft>0 && caster.alive()) return;
        if(caster.alive() && !phaseChanging) {
            double hp=total(), oldShield=shield;
            double room=Math.max(0,alive*phaseHealth-hp-shield);
            if(support==Support.WARD) shield+=Math.min(WARD_POINTS,room);
            else health+=Math.min(MEND_POINTS,room);
            vitalListener.changed(hp,total(),oldShield,shield,null);
        }
        cancelSupport();
    }
    private void cancelSupport() { support=Support.NONE; caster=null; castTimeLeft=0; }
    SolidBounds box(Body b) {
        // Each exposed band can be hit from the side or above.
        double scale=scale(b), halfWidth=11*scale;
        double height=(b.stacked && b.index!=2 ? 10:20)*scale;
        return new SolidBounds(b.feet.getX()-halfWidth,b.feet.getY()-b.lift-height,halfWidth*2,height);
    }
    boolean touchesPlayer(Point2D feet) {
        var player=new SolidBounds(feet.getX()-8,feet.getY()-18,16,18);
        return bodies.stream().filter(Body::alive).map(this::box).anyMatch(player::overlaps);
    }
    double scale(Body b) { return formation==Formation.GIANT && settling<=0?GIANT_SCALE:BASE_SCALE; }
    double slamRadius() { return 18*scale(attacker); }
    double chargeRadius() { return 10.5*scale(attacker); }
    double chargeDuration() { return origin.distance(mark)/460; }
    double ruptureInner() { return 8*scale(attacker); }
    double ruptureOuter() { return 20*scale(attacker); }
    Point2D crystalSource(int side) {
        return clampArena(origin.add(0,-9).add(rotate(aim,90).multiply(24*side)),EDGE);
    }
    static Point2D clampArena(Point2D p, double radius) {
        return p.magnitude()>radius?p.normalize().multiply(radius):p;
    }
    private Point2D safeLanding(Point2D preferred,Point2D player) {
        // Reserve the landed body's full extent plus the player's 20 x 18 collision box.
        // The stack feet are spread either side of its anchor.
        double scale=formation==Formation.GIANT?GIANT_SCALE:BASE_SCALE;
        double halfWidth=11*scale+(formation==Formation.STACK?5:0);
        double above=20*scale+(formation==Formation.STACK?STACK_STEP:0);
        double clearance=Math.hypot(halfWidth+10,above+18)+2;
        Point2D p=clampArena(preferred,EDGE-24);
        if (p.distance(player)>=clearance) return p;
        Point2D landing=player.add(direction(player,p).multiply(clearance));
        return landing.magnitude()<=EDGE-24?landing:player.subtract(player.normalize().multiply(clearance));
    }

    void update(double dt,Point2D player,Events events) {
        if (formation==Formation.CLEARED) return;
        boolean personalShift=move!=Move.NONE &&
                ((attacker!=null && attacker.shift>=.5) || (partner!=null && partner.shift>=.5));
        double total=total();
        int count=(int)bodies.stream().filter(Body::alive).count();
        boolean countChanged=alive!=count;
        alive=count;
        boolean half=!dropTriggered && total<=maxTotalHealth*.5;
        if (count==0) {
            formation=Formation.CLEARED;
            specials.reset();
            independentAttacks.clear();
            slamZones.clear();
            shield=0;
            cancelSupport();
            bolts.clear(); orb=null;goo=null;move=Move.NONE;
            previousFinalArena=FinalArena.NONE;finalArenaAge=0;finalFireballCooldown=0;
            return;
        }
        if (half) {
            dropTriggered=true;
            Point2D inward=player.magnitude()>.001?player.normalize().multiply(-30):new Point2D(0,30);
            orb=clampArena(player.add(inward),EDGE-18);
        }
        if (countChanged || half) {
            cancelSupport();
            reform(groupFor(count),player,half?1.2:RELOCATE,true);
            specials.reset();
            goo=null;gooCooldown=1.8;
        } else if (personalShift) {
            // Cancel only the pending action; fired projectiles keep their velocity.
            finishMove(player);
        }
        for (Body b:bodies) {
            b.shift=Math.max(0,b.shift-dt);
            b.flash=Math.max(0,b.flash-dt);
        }
        if (orb!=null && orb.distance(player)<=16) {
            orb=null; events.energy();
        }
        if (settling>0) {
            settling=Math.max(0,settling-dt);
            if(settling==0) phaseChanging=false;
            double t=1-settling/transitionLength;
            for (Body b:bodies) if (b.alive()) {
                b.feet=b.from.interpolate(b.landing,t*t*(3-2*t));
                b.lift=Math.sin(t*Math.PI)*17;
            }
            updateSlamZones(dt,player,events);
            updateFinalArena(dt,player);
            updateBolts(dt,player,events);
            return;
        }
        updateGoo(dt,player);
        updateSlamZones(dt,player,events);
        specials.tickCooldown(dt);
        supportCooldown=Math.max(0,supportCooldown-dt);
        if(formation==Formation.SPLIT) {
            updateIndependentAttacks(dt,player,events);
            if(specials.skill!=null) specials.advance(dt,this,player,events);
            else if(support!=Support.NONE) updateSupport(dt);
            else if(!specials.begin(this,player)) attemptSupport();
            updateFinalArena(dt,player);
            updateBolts(dt,player,events);
            return;
        }
        if(specials.skill!=null) {
            specials.advance(dt,this,player,events);
        } else if(support!=Support.NONE) {
            updateSupport(dt);
        } else if (move==Move.NONE) {
            recovery-=dt;
            if(recovery<=0 && (second || (!specials.begin(this,player) && !attemptSupport()))) begin(player);
        } else {
            time+=dt;
            act(dt,player,events);
        }
        updateFinalArena(dt,player);
        updateBolts(dt,player,events);
    }
    private Formation groupFor(int count) {
        return count==3?Formation.STACK:count==2?Formation.CROSS:Formation.GIANT;
    }
    private void reform(Formation next,Point2D player,double duration,boolean clearShots) {
        formation=next; move=Move.NONE; attacker=null;partner=null;turn=0;second=false;
        independentAttacks.clear();
        independentRoundStarted=false;
        if (clearShots) bolts.forEach(b->b.fade=.18);
        settling=transitionLength=duration;recovery=.55/attackRate();
        int index=0;
        Point2D pile=safeLanding(new Point2D(0,-15),player);
        for (Body b:bodies) {
            b.stacked=next==Formation.STACK;
            if (!b.alive()) continue;
            b.from=b.feet;
            b.lift=0;
            b.landing=switch(next) {
                case STACK -> stackFeet(pile,b.index);
                case CROSS -> safeLanding(index==0?new Point2D(-95,-64):new Point2D(95,64),player);
                case GIANT -> safeLanding(new Point2D(0,-54),player);
                default -> safeLanding(STATIONS[b.index],player);
            };
            index++;
        }
    }
    private List<Body> living() { return bodies.stream().filter(Body::alive).toList(); }
    private void updateIndependentAttacks(double dt,Point2D player,Events events) {
        if(!independentRoundStarted) {
            independentRoundStarted=true;
            int index=0;
            for(Body body:living()) independentAttacks.add(new IndependentAttack(body,index++*.28,player));
        }
        for(var action:independentAttacks) {
            action.age+=dt;
            double elapsed=action.age-action.delay;
            double warning=action.warning();
            if(elapsed<warning) continue;
            double active=elapsed-warning;
            if(action.move==Move.SLAM) {
                double t=Math.min(1,active/SLAM_FLIGHT);
                action.body.feet=action.origin.interpolate(action.mark,t);
                action.body.lift=4*t*(1-t)*43;
                if(t>=1 && !action.released) {
                    action.released=true;action.body.lift=0;
                    pulseCount++;
                    events.slamLanded(action.mark);
                    addSlamZone(action.body.index,action.mark);
                    if(player.distance(action.mark)<=slamRadiusFor(action.body)) events.hurt(2);
                    if(awakeningLevel()>0) {
                        int count=awakeningLevel()==1?3:5;
                        for(int i=0;i<count;i++) {
                            Point2D dir=rotate(action.aim,(i-(count-1)/2.0)*18);
                            bolts.add(new Bolt(action.mark,dir.multiply(177),true,1,true).from(action.body));
                        }
                    }
                }
            } else if(action.move==Move.FAN) {
                if(!action.released) {
                    action.released=true;
                    pulseCount++;
                    int count=fanCount(false);
                    for(int i=0;i<count;i++) {
                        Point2D dir=rotate(action.aim,(i-(count-1)/2.0)*FAN_STEP);
                        bolts.add(new Bolt(action.origin.add(0,-9),dir.multiply(233),i==count/2,1,false,true).from(action.body));
                    }
                }
                if(active>=CRYSTAL_DELAY && !action.followupReleased) {
                    action.followupReleased=true;
                    Point2D side=rotate(action.aim,90);
                    for(int sign:new int[]{-1,1}) {
                        Point2D source=clampArena(action.origin.add(0,-9).add(side.multiply(24*sign)),EDGE);
                        bolts.add(new Bolt(source,direction(source,action.mark).multiply(233),true,1,false,true).from(action.body));
                    }
                }
            } else {
                double duration=action.origin.distance(action.mark)/460;
                Point2D previous=action.body.feet;
                double t=Math.min(1,active/Math.max(.001,duration));
                action.body.feet=action.origin.interpolate(action.mark,t);
                if(!action.contact && !previous.equals(action.body.feet)
                        && segmentDistance(previous,action.body.feet,player)<chargeRadiusFor(action.body)) {
                    events.hurt(3);action.contact=true;
                }
                if(active>=duration+RUPTURE_DELAY && !action.released) {
                    action.released=true;
                    pulseCount++;
                    double distance=player.distance(action.mark);
                    double inner=8*scaleFor(action.body),outer=20*scaleFor(action.body);
                    if(distance>=inner && distance<=outer) events.hurt(1);
                    radialBurst(action.body,action.mark,ruptureBoltCount(),cycle*17);
                }
            }
        }
        boolean done=independentAttacks.stream().allMatch(action->action.move==Move.FAN
                ?action.followupReleased:action.released);
        if(done) {
            cycle++;
            reform(groupFor(alive),player,RELOCATE,false);
        }
    }
    private double scaleFor(Body body) { return scale(body); }
    private double slamRadiusFor(Body body) { return 18*scaleFor(body); }
    private double chargeRadiusFor(Body body) { return 10.5*scaleFor(body); }
    private static Point2D direction(Point2D origin,Point2D dest) {
        Point2D p=dest.subtract(origin);
        return p.magnitude()<.001?new Point2D(0,1):p.normalize();
    }
    static Point2D rotate(Point2D p,double degrees) {
        double r=Math.toRadians(degrees);
        return new Point2D(Math.cos(r)*p.getX()-Math.sin(r)*p.getY(),Math.sin(r)*p.getX()+Math.cos(r)*p.getY());
    }

    private void begin(Point2D player) {
        List<Body> live=living();
        attacker=switch(formation) {
            case STACK -> bodies.get(1);
            case SPLIT -> live.get(turn);
            default -> live.getFirst();
        };
        if (attacker.shift>0) return;
        origin=attacker.feet; partner=null;
        aim=direction(origin,player);
        mark=clampArena(player,EDGE-22);
        time=0;volley=false;contact=false;signatureReleased=false;
        switch(formation) {
            case STACK -> { move=Move.RINGS; partner=bodies.get(2);warning=.68; }
            case CROSS -> {
                move=Move.CROSS;warning=.70;partner=live.getLast();
                crossAim=rotate(direction(partner.feet,player),29);
            }
            case SPLIT -> beginSolo();
            case GIANT -> {
                if (turn==0) {
                    move=Move.SWEEP;warning=SWEEP_WARNING;sweepFront=0;
                    sweepAxis=second ? sweepAxis.multiply(-1) : rotate(new Point2D(1,0),patterns.nextDouble()*360);
                } else beginSolo();
            }
            default -> { }
        }
    }
    private void beginSolo() {
        boolean enragedSlam=formation==Formation.GIANT && patterns.nextBoolean();
        move=enragedSlam?Move.SLAM:switch(attacker.index) {case 0->Move.SLAM;case 1->Move.FAN;default->Move.CHARGE;};
        warning=switch(move) {case SLAM->.61;case FAN->.52;default->.65;};
        if(move==Move.FAN) {
            if(second) aim=previousFan; else previousFan=aim;
            mark=clampArena(origin.add(0,-9).add(aim.multiply(Math.clamp(origin.distance(mark),48,132))),EDGE);
        }
        if(move==Move.CHARGE) {
            if(second) aim=rotate(previousCharge,previousCharge.getX()<0?90:-90);
            previousCharge=aim;
            mark=clampArena(origin.add(aim.multiply(330)),EDGE-24);
            aim=direction(origin,mark);
        }
        if(move==Move.SLAM && formation==Formation.GIANT) slamHitIndex=0;
    }
    private Point2D previousFan=new Point2D(1,0);
    private Point2D previousCharge=new Point2D(1,0);
    private void shoot(Body owner,Point2D from,Point2D dir,double speed,boolean marked) {
        bolts.add(new Bolt(from,dir.multiply(speed),marked,1).from(owner));
    }
    private void shoot(Point2D from,Point2D dir,double speed,boolean marked,boolean freezes,boolean poisons) {
        bolts.add(new Bolt(from,dir.multiply(speed),marked,1,freezes,poisons).from(attacker));
    }
    int fanCount(boolean enraged) {
        return 9+awakeningLevel()*2+(enraged?2:0);
    }
    private int ruptureBoltCount() {
        return switch(awakeningLevel()) {case 0 -> 0; case 1 -> 10; default -> 22;};
    }
    private void radialBurst(Body owner,Point2D from,int count,double offset) {
        Point2D origin=clampArena(from,EDGE-28);
        for(int i=0;i<count;i++) shoot(owner,origin,rotate(new Point2D(1,0),offset+i*360.0/count),136,false);
    }
    private void ring(Body source,double offset) {
        Point2D gap=rotate(aim,offset);
        for(int i=RING_FIRST_LANE;i<=RING_BULLETS-RING_FIRST_LANE;i++) {
            Point2D dir=rotate(gap,i*360.0/RING_BULLETS);
            shoot(source,source.feet.add(0,-8),dir,136,false);
        }
    }
    private void irregularRing(Point2D from,int count) {
        double[] gaps=new double[count];
        double total=0;
        for(int i=0;i<count;i++) {gaps[i]=.72+patterns.nextDouble()*.56;total+=gaps[i];}
        double angle=patterns.nextDouble()*360;
        for(double gap:gaps) {
            Point2D direction=rotate(new Point2D(1,0),angle);
            double speed=82+patterns.nextDouble()*28;
            shoot(attacker,from.add(direction.multiply(28+patterns.nextDouble()*5)),direction,speed,false);
            angle+=gap*360/total;
        }
    }
    private void lanes(Body source,Point2D dir) {
        Point2D normal=rotate(dir,90);
        for(int i=-CROSS_LANES_PER_SIDE;i<=CROSS_LANES_PER_SIDE;i++) shoot(source,source.feet.add(normal.multiply(i*CROSS_LANE_SPACING)),dir,200,i==0);
    }
    private void act(double dt,Point2D player,Events events) {
        if(time<warning) return;
        double elapsed=time-warning;
        if (!volley) {
            volley=true;
            pulseCount++;
            switch(move) {
                case RINGS -> ring(attacker,0);
                case CROSS -> {lanes(attacker,aim); lanes(partner,crossAim);}
                case FAN -> {
                    int count=fanCount(attacker.enraged);
                    for(int i=0;i<count;i++) shoot(origin.add(0,-9),
                            rotate(aim,(i-(count-1)/2.0)*FAN_STEP+(second?FAN_STEP/2:0)),233,i==count/2,
                            false,attacker.index==1);
                }
                default -> { }
            }
        }
        switch(move) {
            case RINGS -> {
                if(elapsed>=.55 && !second) {ring(partner,45);second=true;pulseCount++;}
                if(elapsed>=.90) finishMove(player);
            }
            case SLAM -> {
                boolean combo=formation==Formation.GIANT;
                int beat=combo?(int)(elapsed/ENRAGED_SLAM_INTERVAL):0;
                if(beat>=ENRAGED_SLAM_HITS) {finishMove(player);break;}
                if(combo && beat!=slamHitIndex) {
                    slamHitIndex=beat;
                    origin=attacker.feet;
                    mark=clampArena(player,EDGE-22);
                    aim=direction(origin,mark);
                    contact=false;
                }
                double beatTime=elapsed-beat*ENRAGED_SLAM_INTERVAL;
                double t=Math.min(1,beatTime/SLAM_FLIGHT);
                attacker.feet=origin.interpolate(mark,t);
                attacker.lift=4*t*(1-t)*43;
                if(t>=1 && !contact) {
                    contact=true;
                    pulseCount++;
                    events.slamLanded(mark);
                    if(player.distance(mark)<=slamRadius()) events.hurt(2);
                    addSlamZone(attacker.index,mark);
                    if(attacker.index==0 && awakeningLevel()>0) {
                        int shards=awakeningLevel()==1?3:beat==ENRAGED_SLAM_HITS-1?5:0;
                        for(int i=0;i<shards;i++) {
                            double angle=(i-(shards-1)/2.0)*18;
                            Point2D dir=rotate(aim,angle);
                            bolts.add(new Bolt(mark,dir.multiply(177),true,1,true).from(attacker));
                        }
                    }
                    if(combo) irregularRing(mark,24);
                }
                if(!combo && beatTime>=SLAM_FLIGHT+.23) finishMove(player);
            }
            case FAN -> {
                if(elapsed>=CRYSTAL_DELAY && !signatureReleased) {
                    signatureReleased=true; pulseCount++;
                    for(int side : new int[]{-1,1}) {
                        Point2D source=crystalSource(side);
                        shoot(source,direction(source,mark),233,true,false,attacker.index==1);
                    }
                }
                if(elapsed>=CRYSTAL_DELAY+.16) finishMove(player);
            }
            case CHARGE -> {
                Point2D before=attacker.feet;
                double t=Math.min(1,elapsed/Math.max(.001,chargeDuration()));
                attacker.feet=origin.interpolate(mark,t);
                if(!contact && !before.equals(attacker.feet) && segmentDistance(before,attacker.feet,player)<chargeRadius()) {
                    events.hurt(3);contact=true;
                }
                double afterImpact=elapsed-chargeDuration();
                if(afterImpact>=RUPTURE_DELAY && !signatureReleased) {
                    signatureReleased=true; pulseCount++;
                    double distance=player.distance(mark);
                    if(distance>=ruptureInner() && distance<=ruptureOuter()) events.hurt(1);
                    if(attacker.index==2 && awakeningLevel()>0)
                        radialBurst(attacker,mark,ruptureBoltCount(),cycle*17);
                }
                if(afterImpact>=RUPTURE_DELAY+RUPTURE_FLASH) finishMove(player);
            }
            case SWEEP -> {
                double front=sweepPosition(elapsed);
                if(!contact && inSweepArea(player.getX(),player.getY(),sweepAxis)
                        && front>sweepFront)
                    sweepContact(dt,player,events,sweepFront,front);
                sweepFront=front;
                if(elapsed>=SWEEP_DURATION+.15) finishMove(player);
            }
            default -> { if(elapsed>=.38) finishMove(player); }
        }
    }
    static boolean inSweepArea(double x,double y,Point2D axis) {
        double r2=x*x+y*y;
        return x*axis.getX()+y*axis.getY()>=0 && r2>=SWEEP_SAFE_RADIUS*SWEEP_SAFE_RADIUS && r2<=EDGE*EDGE;
    }
    static double sweepPosition(double elapsed) {
        return EDGE*Math.clamp(elapsed/SWEEP_DURATION,0,1);
    }
    private void sweepContact(double dt,Point2D player,Events events,double before,double after) {
        Point2D chest=player.add(0,-10);
        double chestFront=chest.dotProduct(sweepAxis);
        if (chestFront < before-ReflectShield.RADIUS || chestFront > after+ReflectShield.RADIUS) return;
        Point2D fromCenter=sweepAxis.multiply(before-chestFront);
        Point2D from=chest.add(fromCenter);
        Point2D step=sweepAxis.multiply(after-before);
        var shield=events.reflector();
        double t=shield.contact(fromCenter,step);
        double body=new SolidBounds(chest.getX()-8,chest.getY()-10,16,20)
                .hit(from.getX(),from.getY(),step.getX(),step.getY());
        if(t<=1 && t<=body) {
            var result = shield.intercept(dt*t,false);
            if (result.reflected()) {
                Bolt echo=new Bolt(from.add(step.multiply(t)),shield.returnDirection(step).multiply(300),true,2);
                events.reflected(echo.at,result.from(attacker));
                echo.friendly=true;
                bolts.add(echo);contact=true;
                return;
            }
        }
        if(body<=1) {events.hurt(2);contact=true;}
    }
    private void finishMove(Point2D player) {
        Move done=move;
        move=Move.NONE; attacker.lift=0;
        recovery=(attacker.enraged?.82:1.05)/attackRate();
        if (formation==Formation.GIANT && done==Move.SWEEP) {
            if(!second) {second=true;recovery=.45;return;}
            second=false;turn=1;return;
        }
        if(formation==Formation.GIANT && done==Move.SLAM) {second=false;turn=0;return;}
        if(formation==Formation.SPLIT || formation==Formation.GIANT) {
            if(attacker.enraged && !second && attacker.shift<=0) {
                second=true;recovery=(done==Move.FAN?.40:.50)/attackRate();return;
            }
            second=false;
            if(formation==Formation.GIANT) {turn=0;return;}
            if(++turn<alive) return;
            cycle++;
            reform(groupFor(alive),player,RELOCATE,false);
        } else reform(Formation.SPLIT,player,RELOCATE,false);
    }
    private void updateBolts(double dt,Point2D player,Events events) {
        for(var it=bolts.iterator();it.hasNext();) {
            Bolt b=it.next();
            if(b.fade>0) {b.fade-=dt;if(b.fade<=0) it.remove();continue;}
            Point2D from=b.at,to=from.add(b.velocity.multiply(dt));
            if(b.friendly) {
                Body hit=null;double nearest=Double.POSITIVE_INFINITY;
                for(Body s:bodies) if(s.alive()) {
                    double t=box(s).hit(from.getX(),from.getY(),to.getX()-from.getX(),to.getY()-from.getY());
                    if(t<nearest) {nearest=t;hit=s;}
                }
                if(hit!=null) {
                    events.returned(b,hit);
                    damage(hit,ReflectShield.returnedDamage(b.damage));
                    it.remove();
                    continue;
                }
            } else {
                Point2D chest=player.add(0,-10);
                Point2D step=to.subtract(from);
                double body=new SolidBounds(chest.getX()-8,chest.getY()-10,16,20)
                        .hit(from.getX(),from.getY(),step.getX(),step.getY());
                var shield=events.reflector();
                double contact=shield.contact(from.subtract(chest),step);
                if(contact<=1 && contact<=body) {
                    var result = shield.intercept(dt*contact,true);
                    if (result.type() == ReflectShield.Interception.ABSORBED) {
                        events.absorbed(from.add(step.multiply(contact)));
                        it.remove();
                        continue;
                    }
                    if (result.reflected()) {
                        b.at=from.add(step.multiply(contact));
                        events.reflected(b.at,result.from(b.owner));
                        b.friendly=true;b.velocity=shield.returnDirection(step).multiply(300);
                        continue;
                    }
                }
                events.pass(b,chest,from.add(step.multiply(Math.min(body,1))),body>1);
                if (b.friendly) continue;
                if(body<=1) {
                    if(b.freezes) events.freezePlayer(.55);
                    else if(b.poisons) events.poisonPlayer(2);
                    else events.hurt(b.damage);
                    it.remove();continue;
                }
            }
            b.at=to;
            if(to.magnitude()>EDGE+4) it.remove();
        }
    }
    private static double segmentDistance(Point2D a,Point2D b,Point2D p) {
        Point2D d=b.subtract(a);
        double t=d.dotProduct(d)==0?0:Math.clamp(p.subtract(a).dotProduct(d)/d.dotProduct(d),0,1);
        return p.distance(a.add(d.multiply(t)));
    }

    String title() {
        return switch(formation) {
            case STACK -> "叠阵 双环弹幕";
            case CROSS -> "夹击 交叉弹幕";
            case SPLIT -> "散阵 各自出招";
            case GIANT -> switch(finalArena()) {
                case ICE -> "青翡翠终局 冰面滑行";
                case POISON -> "紫晶终局 击碎毒晶";
                case FIRE -> "琥珀终局 弹反火球";
                case NONE -> "巨型 扫射与专属招式";
            };
            case CLEARED -> "平息";
        };
    }
}
