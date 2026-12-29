package com.chambyrinth;

import javafx.geometry.Point2D;
import java.util.random.RandomGenerator;

final class GrassEnemy {
    enum Affix {
        NONE("", "#ffffff", 1), EXPLOSIVE("爆裂", "#ff7252", 1), SWIFT("迅捷", "#69f0ff", 1.25),
        MIRROR("镜盾", "#c8f6ff", 1), FRENZIED("狂暴", "#ffcb57", 1.20);

        final String title, color;
        final double speed;
        Affix(String title, String color, double speed) {
            this.title = title;
            this.color = color;
            this.speed = speed;
        }

        static Affix roll(CampaignLoop loop, EliteType type, RandomGenerator spawn) {
            if (loop != CampaignLoop.SECOND || type == EliteType.NONE) return NONE;
            var choices = values();
            return choices[1 + spawn.nextInt(choices.length - 1)];
        }
    }

    final Affix affix;
    final double maxHp;
    private boolean mirrorShield;
    double maxHp() { return maxHp; }
    boolean consumeMirrorShield() {
        if (!mirrorShield) return false;
        mirrorShield = false;
        return true;
    }

    enum Action { WAIT, WALK, WINDUP, BETWEEN_SLASHES, RECOVER, RETURN }
    enum EliteType { NONE, ARMORED_GOBLIN, THUNDER_WIZARD, VINE_PLANT, LILY_ACOLYTE }
    static final double DOUBLE_SLASH_GAP = .18;
    static final double AXE_RELEASE_AFTER_WINDUP = .10;
    private static final double MELEE_RECOVERY = .13;
    static final double CASTER_RECOVERY = .32;
    static final double HIT_FLASH_SECONDS = .06;
    static final double CANNON_GLINT_LEAD = .14;
    static final double CANNON_LOCK_TIME = .48;
    static final double CANNON_RETURN_DURATION = .32;
    final EnemyKind kind;
    final boolean elite;
    final boolean thunderElite;
    final boolean vineElite;
    final boolean supportElite;
    final EliteType eliteType;
    private final RandomGenerator attackRolls;
    Point2D feet, facing = new Point2D(0,1);
    double hp;
    double hitFlash;
    private boolean defeatSettled;
    Action action = Action.WAIT;
    double time, cooldown, arrival;
    private boolean rangedAttack;
    private boolean rangedReleasePending;
    private boolean freezingAttack;
    private boolean doubleSlash;
    private boolean cannonGlintPlayed;
    private boolean supportBuffed;
    private boolean supportingAllies;
    private double supportDamageRemainder;
    private double sensor;
    private Point2D lastKnown, waypoint;
    private boolean sees;
    private Point2D recoil = Point2D.ZERO;
    private Point2D magneticPush = Point2D.ZERO;

    void pushMagnetic(Point2D displacement) { magneticPush=magneticPush.add(displacement); }

    private void applyPush(double dt,ArenaGrid grid,java.util.List<SolidBounds> others) {
        Point2D displacement=magneticPush;
        if (bladePush.active()) displacement=displacement.add(bladePush.advance(dt));
        int steps=(int)Math.ceil(displacement.magnitude()/2);
        if(steps==0) return;
        Point2D step=displacement.multiply(1.0/steps);
        magneticPush=Point2D.ZERO;
        for(int i=0;i<steps;i++) {
            Point2D next=feet.add(step);
            if(blocked(grid,next,others) || !grid.sight(feet,next)) break;
            feet=next;
        }
    }

    private final BladePush bladePush = new BladePush();

    void pushFromBlade(Point2D direction, double distance) {
        bladePush.start(direction.normalize().multiply(distance * (elite ? .65 : 1)));
    }

    void pushFromHit(Point2D direction, boolean critical) {
        if (direction.magnitude()==0) return;
        double impulse=(critical?78:56)*(elite?.65:1);
        Point2D sum=recoil.add(direction.normalize().multiply(impulse));
        recoil=sum.normalize().multiply(Math.min(90,sum.magnitude()));
    }

    boolean claimDefeatSettlement() {
        if (defeatSettled) return false;
        defeatSettled=true;
        return true;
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
        this(kind,elite,false,feet,RandomGenerator.getDefault());
    }
    GrassEnemy(EnemyKind kind, boolean elite, Point2D feet, RandomGenerator attackRolls) {
        this(kind,elite,false,feet,attackRolls);
    }
    GrassEnemy(EnemyKind kind, boolean elite, boolean thunderElite, Point2D feet, RandomGenerator attackRolls) {
        this(kind,elite?(thunderElite?EliteType.THUNDER_WIZARD:EliteType.ARMORED_GOBLIN):EliteType.NONE,feet,attackRolls);
    }
    GrassEnemy(EnemyKind kind, EliteType eliteType, Point2D feet, RandomGenerator attackRolls) {
        this(kind, eliteType, feet, attackRolls, 1, Affix.NONE);
    }
    GrassEnemy(EnemyKind kind, EliteType eliteType, Point2D feet, RandomGenerator attackRolls,
               double healthMultiplier, Affix affix) {
        this.kind=kind;
        // Thorn Cannon Flowers are strictly ordinary ranged specialists; they keep their dedicated Plant6 kit.
        this.eliteType = kind == EnemyKind.THORN_CANNON ? EliteType.NONE : eliteType;
        this.elite=this.eliteType!=EliteType.NONE;
        this.thunderElite=this.eliteType==EliteType.THUNDER_WIZARD;
        this.vineElite=this.eliteType==EliteType.VINE_PLANT;
        this.supportElite=this.eliteType==EliteType.LILY_ACOLYTE;
        this.feet=feet;
        this.attackRolls=attackRolls;
        this.affix = this.elite && affix != null ? affix : Affix.NONE;
        mirrorShield = this.affix == Affix.MIRROR;
        hp = maxHp = Math.ceil(kind.hp(this.elite) * healthMultiplier);
    }
    void wake(Point2D entry, double delay) {
        lastKnown=entry;
        waypoint=feet;
        sensor=delay;
        cooldown=delay+(hasRangedAttack()?.30:.08);
    }
    // Plant-kind elites share the Orc4 armored-goblin presentation, so use its melee-and-axe kit.
    private boolean armoredGoblin() { return eliteType==EliteType.ARMORED_GOBLIN && kind.ranged(); }
    boolean hasRangedAttack() { return !supportElite && (thunderElite || vineElite || armoredGoblin() || kind.hasRangedAttack()); }
    boolean throwsAxe() { return !supportElite && !thunderElite && !vineElite && (armoredGoblin() || kind==EnemyKind.AXEMAN); }
    boolean isSupportElite() { return supportElite; }
    boolean isSupportBuffed() { return supportBuffed; }
    boolean isSupportingAllies() { return supportingAllies; }
    boolean isThornCannon() { return kind == EnemyKind.THORN_CANNON; }
    int cannonOrbDamage() { return (int) Math.round(CannonOrb.BASE_DAMAGE * damageMultiplier()); }
    boolean cannonGlintActive() {
        return isThornCannon() && action == Action.WINDUP && rangedAttack
                && time + 1e-9 >= attackWindup(true) - CANNON_GLINT_LEAD;
    }
    double cannonGlintProgress() {
        if (!cannonGlintActive()) return 0;
        return Math.clamp((time - (attackWindup(true) - CANNON_GLINT_LEAD)) / CANNON_GLINT_LEAD, 0, 1);
    }
    boolean consumeCannonGlint() {
        if (!cannonGlintActive() || cannonGlintPlayed) return false;
        cannonGlintPlayed = true;
        return true;
    }
    void beginCannonReturn(Point2D toPlayer) {
        if (!isThornCannon()) return;
        if (toPlayer != null && toPlayer.magnitude() > .001) facing = toPlayer.normalize();
        rangedAttack = true;
        cannonGlintPlayed = false;
        cooldown = .95;
        change(Action.RETURN);
    }
    void setSupportBuffed(boolean value) {
        if(supportBuffed && !value) supportDamageRemainder=0;
        supportBuffed=value;
    }
    void setSupportingAllies(boolean value) { supportingAllies=value; }
    double attackSpeedMultiplier() { return affix.speed * (supportBuffed ? 1.2 : 1); }
    double damageMultiplier() { return supportBuffed ? 1.5 : 1; }
    int attackDamage() {
        int damage=kind.damage(elite);
        if(!supportBuffed) return damage;
        double increasedDamage=damage*damageMultiplier();
        int wholeDamage=(int)Math.floor(increasedDamage);
        supportDamageRemainder+=increasedDamage-wholeDamage;
        if(supportDamageRemainder>=1) {
            wholeDamage++;
            supportDamageRemainder-=1;
        }
        return wholeDamage;
    }
    double attackRange() {
        if(supportElite) return 0;
        if(vineElite) return EnemyKind.RED_BUD.meleeAttackRange()*2.5;
        return armoredGoblin() || thunderElite ? EnemyKind.RED_BUD.reach : kind.attackRange();
    }
    double meleeAttackRange() {
        if(supportElite) return 0;
        if(vineElite) return EnemyKind.RED_BUD.meleeAttackRange();
        return armoredGoblin() ? EnemyKind.AXEMAN.meleeAttackRange()
                : thunderElite ? EnemyKind.SCOUT.meleeAttackRange() : kind.meleeAttackRange();
    }
    double attackWindup(boolean ranged) {
        if(vineElite) return ranged?.55:.35;
        if(thunderElite && ranged) return kind.attackWindup(true)+.1;
        return armoredGoblin() && ranged ? EnemyKind.AXEMAN.attackWindup(true) : kind.attackWindup(ranged);
    }
    double movementSpeed() {
        return affix.speed * (vineElite || supportElite ? 40 : kind.speed);
    }
    private void change(Action next) { action=next; time=0; }
    boolean update(double dt, ArenaGrid grid, Point2D player, Point2D separation, java.util.List<SolidBounds> others) {
        applyPush(dt,grid,others);
        if(supportElite) return false;
        applyRecoil(dt,grid,others);
        if(arrival>0) {arrival=Math.max(0,arrival-dt);return false;}
        double combatDt=dt*attackSpeedMultiplier();
        if (action == Action.RETURN) {
            time += dt;
            cooldown = Math.max(0, cooldown - combatDt);
            if (time + 1e-9 >= CANNON_RETURN_DURATION) change(Action.WAIT);
            return false;
        }
        time+=action==Action.WINDUP || action==Action.BETWEEN_SLASHES || action==Action.RECOVER
                ? combatDt : dt;
        cooldown-=combatDt;
        if (action==Action.WINDUP) {
            Point2D targetDelta=player.subtract(feet);
            if (isThornCannon() && rangedAttack && time < CANNON_LOCK_TIME
                    && targetDelta.magnitude() > .001 && grid.sight(feet, player)) {
                facing = targetDelta.normalize();
                lastKnown = player;
            }
            if (rangedAttack && hasRangedAttack() && targetDelta.magnitude()<=meleeAttackRange()
                    && grid.sight(feet,player)) {
                rangedAttack=false;
                freezingAttack=false;
                cannonGlintPlayed=false;
                facing=targetDelta.magnitude()>.001?targetDelta.normalize():facing;
                change(Action.WINDUP);
                return false;
            }
            if (rangedAttack && grid.flourBlocksAim(feet,player)) {
                cannonGlintPlayed=false;
                change(Action.WAIT);
                sensor=0;
                return false;
            }
            if (time + 1e-9 < attackWindup(rangedAttack)) return false;
            if (doubleSlash) {
                change(Action.BETWEEN_SLASHES);
                return true;
            }
            rangedReleasePending=rangedAttack && throwsAxe();
            cannonGlintPlayed=false;
            change(Action.RECOVER);
            cooldown=kind.recovery;
            return !rangedReleasePending;
        }
        if (action==Action.BETWEEN_SLASHES) {
            if (time < DOUBLE_SLASH_GAP) return false;
            change(Action.RECOVER);
            cooldown=kind.recovery;
            return true;
        }
        if(action==Action.RECOVER && rangedReleasePending) {
            if(time + 1e-9 < AXE_RELEASE_AFTER_WINDUP) return false;
            rangedReleasePending=false;
            return true;
        }
        double recoveryDuration=MELEE_RECOVERY;
        if(rangedAttack) recoveryDuration=isThornCannon()?.32:.28;
        if(thunderElite || vineElite) recoveryDuration=CASTER_RECOVERY;
        if(action==Action.RECOVER && time<recoveryDuration) return false;
        sensor-=dt;
        if (sensor<=0) {
            sensor=hasRangedAttack()?.14:.08;
            sees=grid.sight(feet,player) && !(hasRangedAttack() && grid.flourBlocksAim(feet,player)
                    && feet.distance(player)>meleeAttackRange());
            if (sees) lastKnown=player;
            if(sees || waypoint==null || feet.distance(waypoint)<12 || !grid.sight(feet,waypoint))
                waypoint=grid.waypoint(feet,lastKnown);
        }
        Point2D aim=lastKnown.subtract(feet);
        boolean inRange=sees && aim.magnitude()<=attackRange();
        if (inRange && cooldown<=0) {
            if (aim.magnitude()>.001) facing=aim.normalize();
            rangedAttack=hasRangedAttack() && aim.magnitude()>meleeAttackRange();
            freezingAttack=!armoredGoblin() && !thunderElite && !vineElite
                    && rangedAttack && kind.freezesRangedAttack()
                    && freezesOnRoll(attackRolls.nextDouble());
            doubleSlash=!elite && kind==EnemyKind.GUARD && attackRolls.nextBoolean();
            cannonGlintPlayed=false;
            change(Action.WINDUP);
            return false;
        }
        Point2D direction=sees && (!kind.ranged() || armoredGoblin() || thunderElite)?aim:waypoint.subtract(feet);
        if (inRange) {
            direction=Point2D.ZERO;
            if (hasRangedAttack() && aim.magnitude()>meleeAttackRange()
                    && aim.magnitude()<attackRange()*.55) direction=aim.multiply(-1);
        } else if (sees && aim.magnitude()<24) direction=aim;
        Point2D velocity=direction.normalize().add(separation.multiply(.7));
        Point2D step=velocity.normalize().multiply(Math.min(movementSpeed()*dt, Math.max(direction.magnitude(),separation.magnitude()*8)));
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

    boolean updateSupport(double dt,ArenaGrid grid,Point2D allyCenter,Point2D separation,
                          java.util.List<SolidBounds> others) {
        applyPush(dt,grid,others);
        applyRecoil(dt,grid,others);
        if(arrival>0) {arrival=Math.max(0,arrival-dt);return false;}
        time+=dt;
        if(allyCenter==null || feet.distance(allyCenter)<=42) {
            if(action!=Action.WAIT) change(Action.WAIT);
            return false;
        }
        Point2D direction=allyCenter.subtract(feet);
        Point2D velocity=direction.normalize().add(separation.multiply(.7));
        Point2D step=velocity.normalize().multiply(Math.min(movementSpeed()*dt,
                Math.max(direction.magnitude()-42,separation.magnitude()*8)));
        Point2D moved=feet.add(step);
        if(blocked(grid,moved,others)) {
            Point2D horizontal=feet.add(step.getX(),0);
            Point2D vertical=feet.add(0,step.getY());
            boolean canMoveX=!blocked(grid,horizontal,others);
            boolean canMoveY=!blocked(grid,vertical,others);
            if(canMoveX && canMoveY)
                moved=horizontal.distance(allyCenter)<=vertical.distance(allyCenter)?horizontal:vertical;
            else if(canMoveX) moved=horizontal;
            else if(canMoveY) moved=vertical;
            else moved=feet;
        }
        if(!blocked(grid,moved,others) && moved.distance(feet)>.001) {
            facing=moved.subtract(feet).normalize();
            feet=moved;
            if(action!=Action.WALK) change(Action.WALK);
        } else if(action!=Action.WAIT) change(Action.WAIT);
        return false;
    }
    private boolean blocked(ArenaGrid grid,Point2D point,java.util.List<SolidBounds> others) {
        if(!grid.walkable(point)) return true;
        SolidBounds box=collisionboxAt(point);
        return others.stream().anyMatch(box::overlaps);
    }
    boolean meleeConnects(ArenaGrid grid, Point2D player) {
        Point2D delta=player.subtract(feet);
        return delta.magnitude()<=meleeAttackRange() && (delta.magnitude()<6 || facing.dotProduct(delta.normalize())>.35)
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
        double k=elite?1.5:1;
        return new SolidBounds(feet.getX()-10*k,feet.getY()-23*k,20*k,24*k);
    }
    SolidBounds collisionbox() {
        return collisionboxAt(feet);
    }
    private SolidBounds collisionboxAt(Point2D point) {
        double k=elite?1.5:1;
        return new SolidBounds(point.getX()-9*k,point.getY()-20*k,18*k,20*k);
    }
}
