package com.chambyrinth;

import javafx.geometry.Point2D;
import java.util.random.RandomGenerator;

final class GrassEnemy {
    enum Action { WAIT, WALK, WINDUP, BETWEEN_SLASHES, RECOVER }
    static final double DOUBLE_SLASH_GAP = .18;
    private static final double MELEE_RECOVERY = .13;
    final EnemyKind kind;
    final boolean elite;
    private final RandomGenerator attackRolls;
    Point2D feet, facing = new Point2D(0,1);
    double hp;
    Action action = Action.WAIT;
    double time, cooldown, arrival;
    private boolean rangedAttack;
    private boolean freezingAttack;
    private boolean doubleSlash;
    private double sensor;
    private Point2D lastKnown, waypoint;
    private boolean sees;
    private Point2D recoil = Point2D.ZERO;
    private Point2D magneticPush = Point2D.ZERO;

    void pushMagnetic(Point2D displacement) { magneticPush=magneticPush.add(displacement); }

    private void applyMagneticPush(ArenaGrid grid,java.util.List<SolidBounds> others) {
        int steps=(int)Math.ceil(magneticPush.magnitude()/2);
        if(steps==0) return;
        Point2D step=magneticPush.multiply(1.0/steps);
        magneticPush=Point2D.ZERO;
        for(int i=0;i<steps;i++) {
            Point2D next=feet.add(step);
            if(blocked(grid,next,others) || !grid.sight(feet,next)) break;
            feet=next;
        }
    }

    private double stumble;

    void pushFromBlade(Point2D direction, double strength) {
        if (direction.magnitude() == 0) return;
        recoil = direction.normalize().multiply(strength * (elite ? .65 : 1));
        // Regain footing after a blade strike before winding up the next attack.
        stumble = elite ? .24 : .52;
        change(Action.RECOVER);
    }

    void pushFromHit(Point2D direction, boolean critical) {
        if (direction.magnitude()==0) return;
        double impulse=(critical?78:56)*(elite?.65:1);
        Point2D sum=recoil.add(direction.normalize().multiply(impulse));
        recoil=sum.normalize().multiply(Math.min(90,sum.magnitude()));
    }

    private void applyRecoil(double dt, ArenaGrid grid, java.util.List<SolidBounds> others) {
        if(recoil==Point2D.ZERO) return;
        double decay=Math.exp(-14*dt);
        Point2D step=recoil.multiply((1-decay)/14);
        Point2D next=feet.add(step);
        if (!blocked(grid,next,others) && grid.sight(feet,next)) feet=next;
        recoil=recoil.magnitude()*decay<1?Point2D.ZERO:recoil.multiply(decay);
    }

    GrassEnemy(EnemyKind kind, boolean elite, Point2D feet) {
        this(kind,elite,feet,RandomGenerator.getDefault());
    }
    GrassEnemy(EnemyKind kind, boolean elite, Point2D feet, RandomGenerator attackRolls) {
        this.kind=kind;
        this.elite=elite;
        this.feet=feet;
        this.attackRolls=attackRolls;
        hp=kind.hp(elite);
    }
    void wake(Point2D entry, double delay) {
        lastKnown=entry;
        waypoint=feet;
        sensor=delay;
        cooldown=delay+(kind.ranged()?.30:.08);
    }
    private void change(Action next) { action=next; time=0; }
    boolean update(double dt, ArenaGrid grid, Point2D player, Point2D separation, java.util.List<SolidBounds> others) {
        applyMagneticPush(grid,others);
        applyRecoil(dt,grid,others);
        if(arrival>0) {arrival=Math.max(0,arrival-dt);return false;}
        if (stumble>0) {
            stumble=Math.max(0,stumble-dt);
            return false;
        }
        time+=dt;
        cooldown-=dt;
        if (action==Action.WINDUP) {
            Point2D targetDelta=player.subtract(feet);
            if (rangedAttack && kind.hasRangedAttack() && targetDelta.magnitude()<=kind.meleeAttackRange()
                    && grid.sight(feet,player)) {
                rangedAttack=false;
                freezingAttack=false;
                facing=targetDelta.magnitude()>.001?targetDelta.normalize():facing;
                change(Action.WINDUP);
                return false;
            }
            if (rangedAttack && grid.flourBlocksAim(feet,player)) {
                change(Action.WAIT);
                sensor=0;
                return false;
            }
            if (time + 1e-9 < kind.attackWindup(rangedAttack)) return false;
            if (doubleSlash) {
                change(Action.BETWEEN_SLASHES);
                return true;
            }
            change(Action.RECOVER);
            cooldown=kind.recovery;
            return true;
        }
        if (action==Action.BETWEEN_SLASHES) {
            if (time < DOUBLE_SLASH_GAP) return false;
            change(Action.RECOVER);
            cooldown=kind.recovery;
            return true;
        }
        if (action==Action.RECOVER && time<(rangedAttack?.28:MELEE_RECOVERY)) return false;
        sensor-=dt;
        if (sensor<=0) {
            sensor=kind.hasRangedAttack()?.14:.08;
            sees=grid.sight(feet,player) && !(kind.hasRangedAttack() && grid.flourBlocksAim(feet,player)
                    && feet.distance(player)>kind.meleeAttackRange());
            if (sees) lastKnown=player;
            if(sees || waypoint==null || feet.distance(waypoint)<12 || !grid.sight(feet,waypoint))
                waypoint=grid.waypoint(feet,lastKnown);
        }
        Point2D aim=lastKnown.subtract(feet);
        boolean inRange=sees && aim.magnitude()<=kind.attackRange();
        if (inRange && cooldown<=0) {
            if (aim.magnitude()>.001) facing=aim.normalize();
            rangedAttack=kind.hasRangedAttack() && aim.magnitude()>kind.meleeAttackRange();
            freezingAttack=rangedAttack && kind.freezesRangedAttack()
                    && freezesOnRoll(attackRolls.nextDouble());
            doubleSlash=kind==EnemyKind.GUARD && attackRolls.nextBoolean();
            change(Action.WINDUP);
            return false;
        }
        Point2D direction=sees && !kind.ranged()?aim:waypoint.subtract(feet);
        if (inRange) {
            direction=Point2D.ZERO;
            if (kind.hasRangedAttack() && aim.magnitude()>kind.meleeAttackRange()
                    && aim.magnitude()<kind.attackRange()*.55) direction=aim.multiply(-1);
        } else if (sees && aim.magnitude()<24) direction=aim;
        Point2D velocity=direction.normalize().add(separation.multiply(.7));
        Point2D step=velocity.normalize().multiply(Math.min(kind.speed*dt, Math.max(direction.magnitude(),separation.magnitude()*8)));
        Point2D moved=feet.add(step);
        if (blocked(grid,moved,others)) {
            Point2D horizontal=feet.add(step.getX(),0);
            Point2D vertical=feet.add(0,step.getY());
            boolean canMoveX=!blocked(grid,horizontal,others);
            boolean canMoveY=!blocked(grid,vertical,others);
            if(canMoveX && canMoveY) {
                moved=horizontal.distance(waypoint)<=vertical.distance(waypoint)?horizontal:vertical;
            } else if(canMoveX) moved=horizontal;
            else if(canMoveY) moved=vertical;
            else moved=feet;
        }
        if (!blocked(grid,moved,others) && moved.distance(feet)>.001) {
            facing=moved.subtract(feet).normalize();
            feet=moved;
            if (action!=Action.WALK) change(Action.WALK);
        } else if (action!=Action.WAIT) change(Action.WAIT);
        return false;
    }
    private boolean blocked(ArenaGrid grid,Point2D point,java.util.List<SolidBounds> others) {
        if(!grid.walkable(point)) return true;
        SolidBounds box=collisionboxAt(point);
        return others.stream().anyMatch(box::overlaps);
    }
    boolean meleeConnects(ArenaGrid grid, Point2D player) {
        Point2D delta=player.subtract(feet);
        return delta.magnitude()<=kind.meleeAttackRange() && (delta.magnitude()<6 || facing.dotProduct(delta.normalize())>.35)
                && grid.sight(feet,player);
    }
    boolean rangedAttack() { return rangedAttack; }
    boolean freezesRangedAttack() { return freezingAttack; }
    static boolean freezesOnRoll(double roll) { return roll < .30; }
    int row() {
        if (Math.abs(facing.getX())>Math.abs(facing.getY())) return facing.getX()<0 ? 2:3;
        return facing.getY()<0 ? 1:0;
    }
    SolidBounds hurtbox() {
        double k=elite?1.25:1;
        return new SolidBounds(feet.getX()-10*k,feet.getY()-23*k,20*k,24*k);
    }
    SolidBounds collisionbox() {
        return collisionboxAt(feet);
    }
    private SolidBounds collisionboxAt(Point2D point) {
        double k=elite?1.15:1;
        return new SolidBounds(point.getX()-9*k,point.getY()-20*k,18*k,20*k);
    }
}
