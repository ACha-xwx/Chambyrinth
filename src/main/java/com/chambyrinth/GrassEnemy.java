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
            if (type == EliteType.BOMB_ORC) {
                var choices = new Affix[]{ SWIFT, MIRROR, FRENZIED };
                return choices[spawn.nextInt(choices.length)];
            }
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

    enum Action { WAIT, WALK, WINDUP, BETWEEN_SLASHES, RECOVER, RETURN, RUN, EAT, BURROW, DOWNED, REVIVE, CHARGE, STUN, BLOCK, SHIELD_BREAK,
        MOLE_DIVE, MOLE_TUNNEL, MOLE_WARN, MOLE_POP }
    enum EliteType { NONE, ARMORED_GOBLIN, THUNDER_WIZARD, VINE_PLANT, LILY_ACOLYTE, TWIN_HEART, VORTEX_PLANT, BOMB_ORC }
    static final double DOUBLE_SLASH_GAP = .18;
    static final double AXE_RELEASE_AFTER_WINDUP = .10;
    private static final double MELEE_RECOVERY = .13;
    static final double CASTER_RECOVERY = .32;
    static final double VORTEX_COOLDOWN = 4.2;
    static final double HIT_FLASH_SECONDS = .06;
    static final double CANNON_GLINT_LEAD = .14;
    static final double CANNON_LOCK_TIME = .48;
    static final double CANNON_RETURN_DURATION = .32;
    static final double TWIN_REVIVE_SECONDS = 4.0;
    static final double TWIN_REVIVE_ANIM_SECONDS = .42;
    static final double TWIN_TETHER_COOLDOWN = .60;
    static final int TWIN_TETHER_DAMAGE = 1;
    static final double TWIN_SPEED = 128;
    static final double TWIN_RANGED_SPEED = 112;
    static final double TWIN_MELEE_REACH = 46;
    static final double TWIN_WINDUP = .34;
    static final double TWIN_RANGED_WINDUP = .52;
    static final double TWIN_RECOVERY = .20;
    static final double TWIN_RANGED_COOLDOWN = 1.25;
    static final double BOMB_ORC_SPEED = 78;
    static final double BOMB_ORC_FUSE_SPEED = 150;
    static final double BOMB_ORC_THROW_RANGE = 175;
    static final double BOMB_ORC_WINDUP = .48;
    static final double BOMB_ORC_RECOVERY = .42;
    static final double BOMB_ORC_COOLDOWN = 1.45;
    static final double BOMB_ORC_FUSE_THRESHOLD = .35;
    static final double BOMB_ORC_FUSE_SECONDS = 3.0;
    static final double BOMB_ORC_BLAST_RADIUS = 80;
    static final int BOMB_ORC_BLAST_PLAYER_DAMAGE = 3;
    static final double BOMB_ORC_BLAST_ENEMY_DAMAGE = 10;
    static final double SCAVENGER_EVADE_SPEED = 125;
    static final double SCAVENGER_SPRINT_SPEED = 158;
    static final double SCAVENGER_PICKUP_RANGE = 22;
    static final double SCAVENGER_EAT_SECONDS = .34;
    static final double SCAVENGER_ESCAPE_SECONDS = 5.0;
    static final double SCAVENGER_FULL_ESCAPE_SECONDS = 1.6;
    static final double SCAVENGER_LONE_ESCAPE_SECONDS = 2.5;
    static final double SCAVENGER_BURROW_SECONDS = 1.0;
    static final double SCAVENGER_HURT_ANIM_SECONDS = .20;
    static final int SCAVENGER_BASE_COINS = 2;
    static final int SCAVENGER_BASE_ENERGY = 6;
    static final int SCAVENGER_MAX_EATEN = 5;
    static final int SCAVENGER_MAX_BONUS_COINS = 20;
    static final int SCAVENGER_MAX_BONUS_ENERGY = 40;
    static final double BOAR_WINDUP = .60;
    static final double BOAR_LOCK_TIME = .35;
    static final double BOAR_CHARGE_SPEED = 290;
    static final double BOAR_MAX_CHARGE = 260;
    static final double BOAR_STUN = 2.0;
    static final double SHIELD_TURN_RATE = Math.toRadians(105);
    static final double SHIELD_ESCORT_DISTANCE = 32;
    static final double SHIELD_BLOCK_SECONDS = .22;
    static final double SHIELD_BREAK_SECONDS = .42;
    static final double SHIELD_HURT_SECONDS = .24;
    static final double SHIELD_ARC_DOT = .35;
    static final double MOLE_DIVE_SECONDS = .28;
    static final double MOLE_TUNNEL_MAX_SECONDS = 1.15;
    static final double MOLE_TUNNEL_SPEED = 195;
    static final double MOLE_WARN_SECONDS = .30;
    static final double MOLE_POP_SECONDS = .26;
    static final double MOLE_POP_STRIKE_AT = .10;
    static final double MOLE_BURROW_COOLDOWN = 2.6;
    static final double MOLE_POP_REACH = 38;
    static final double MOLE_AMBUSH_TRIGGER_MIN = 42;
    static final double MOLE_AMBUSH_TRIGGER_MAX = 240;
    static final double MOLE_TUNNEL_ARRIVE_DIST = 6;
    final EnemyKind kind;
    final boolean elite;
    final boolean thunderElite;
    final boolean vineElite;
    final boolean supportElite;
    final boolean twinElite;
    final boolean vortexElite;
    final boolean bombElite;
    final EliteType eliteType;
    private boolean twinAzure;
    private GrassEnemy twinPartner;
    private double twinReviveRemaining;
    private final RandomGenerator attackRolls;
    Point2D feet, facing = new Point2D(0,1);
    double hp;
    double hitFlash;
    private boolean defeatSettled;
    private boolean fuseLit;
    private double fuseRemaining;
    private boolean bombDetonated;
    private int lastFuseSecond = (int) Math.ceil(BOMB_ORC_FUSE_SECONDS);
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
    private int stashedCoins;
    private int stashedEnergy;
    private int eatenDrops;
    private double escapeCountdown = -1;
    private double scavengerHurtAnim;
    private double scavengerOrbitDir = 1;
    private boolean escaped;
    private double chargeDistance;
    private boolean chargeHitPlayer;
    private boolean chargeHitWall;
    private double vulnerability;
    private double stunTime;
    private final java.util.Set<GrassEnemy> chargeStruckAllies = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private boolean shieldIntact;
    private double hurtTimer;
    private double moleBurrowCooldown = .35;
    private boolean molePopStruck;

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
        if (direction.magnitude() == 0) return;
        if (isBoar() && action == Action.CHARGE) {
            interruptCharge(true);
        }
        if (isShieldOrc() && shieldIntact) breakShield();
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
        // Special ordinary enemies never spawn as elites or carry elite affixes.
        this.eliteType = (kind == EnemyKind.THORN_CANNON || kind == EnemyKind.SCAVENGER
                || kind == EnemyKind.BOAR || kind == EnemyKind.SHIELD_ORC || kind == EnemyKind.MOLE_GOBLIN)
                ? EliteType.NONE : eliteType;
        this.elite=this.eliteType!=EliteType.NONE;
        this.thunderElite=this.eliteType==EliteType.THUNDER_WIZARD;
        this.vineElite=this.eliteType==EliteType.VINE_PLANT;
        this.supportElite=this.eliteType==EliteType.LILY_ACOLYTE;
        this.twinElite=this.eliteType==EliteType.TWIN_HEART;
        this.vortexElite=this.eliteType==EliteType.VORTEX_PLANT;
        this.bombElite=this.eliteType==EliteType.BOMB_ORC;
        this.feet=feet;
        this.attackRolls=attackRolls;
        this.scavengerOrbitDir = kind == EnemyKind.SCAVENGER && attackRolls.nextBoolean() ? -1 : 1;
        this.affix = this.elite && affix != null ? affix : Affix.NONE;
        mirrorShield = this.affix == Affix.MIRROR;
        shieldIntact = kind == EnemyKind.SHIELD_ORC;
        hp = maxHp = Math.ceil(kind.hp(this.elite) * healthMultiplier);
    }
    void wake(Point2D entry, double delay) {
        lastKnown=entry;
        waypoint=feet;
        if (isShieldOrc() && entry != null && entry.distance(feet) > .001) {
            facing = entry.subtract(feet).normalize();
        }
        sensor=delay;
        cooldown=delay+(hasRangedAttack()?.30:.08);
    }
    // Plant-kind elites share the Orc4 armored-goblin presentation, so use its melee-and-axe kit.
    private boolean armoredGoblin() { return eliteType==EliteType.ARMORED_GOBLIN && kind.ranged(); }
    boolean hasRangedAttack() {
        if (bombElite) return !fuseLit;
        if (twinElite) return twinAzure;
        return !isScavenger() && !supportElite && (thunderElite || vineElite || vortexElite || armoredGoblin() || kind.hasRangedAttack());
    }
    boolean throwsAxe() { return !isScavenger() && !supportElite && !twinElite && !thunderElite && !vineElite && !vortexElite && !bombElite && (armoredGoblin() || kind==EnemyKind.AXEMAN); }
    boolean throwsCrescent() { return twinElite && twinAzure; }
    boolean isBombElite() { return bombElite; }
    boolean throwsBomb() { return bombElite && !fuseLit; }
    boolean isFuseLit() { return fuseLit; }
    double fuseRemaining() { return fuseRemaining; }
    double fuseProgress() {
        return fuseLit ? Math.clamp(1.0 - fuseRemaining / BOMB_ORC_FUSE_SECONDS, 0, 1) : 0;
    }
    boolean igniteBombFuseIfLow() {
        if (!bombElite || fuseLit || hp <= 0 || hp > maxHp * BOMB_ORC_FUSE_THRESHOLD + 1e-9) return false;
        fuseLit = true;
        fuseRemaining = BOMB_ORC_FUSE_SECONDS;
        lastFuseSecond = (int) Math.ceil(BOMB_ORC_FUSE_SECONDS);
        rangedAttack = false;
        rangedReleasePending = false;
        change(Action.RUN);
        return true;
    }
    boolean consumeFuseSecondTick() {
        if (!fuseLit) return false;
        int current = Math.max(0, (int) Math.ceil(fuseRemaining));
        if (current < lastFuseSecond && current > 0) {
            lastFuseSecond = current;
            return true;
        }
        return false;
    }
    boolean claimBombDetonation() {
        if (bombDetonated) return false;
        bombDetonated = true;
        return true;
    }
    boolean isSupportElite() { return supportElite; }
    boolean isTwinElite() { return twinElite; }
    boolean isTwinAzure() { return twinElite && twinAzure; }
    GrassEnemy twinPartner() { return twinPartner; }
    boolean isTwinDowned() { return twinElite && action == Action.DOWNED; }
    boolean isTwinReviving() { return twinElite && action == Action.REVIVE; }
    double twinReviveRemaining() { return isTwinDowned() ? twinReviveRemaining : 0; }
    double twinReviveFraction() {
        return isTwinDowned() ? Math.clamp(twinReviveRemaining / TWIN_REVIVE_SECONDS, 0, 1) : 0;
    }
    boolean hasLivingTwinPartner() {
        return twinElite && twinPartner != null && twinPartner.hp > 0 && !twinPartner.isTwinDowned();
    }
    boolean isTwinChannelingRevive() {
        return twinElite && hp > 0 && !isTwinDowned() && twinPartner != null && twinPartner.isTwinDowned();
    }
    static void bindTwins(GrassEnemy crimson, GrassEnemy azure) {
        crimson.twinAzure = false;
        azure.twinAzure = true;
        crimson.twinPartner = azure;
        azure.twinPartner = crimson;
    }
    Point2D heartAnchor() {
        if (isTwinDowned()) return feet.add(0, -13.5);
        return switch (row()) {
            case 2 -> feet.add(-6, -18);
            case 3 -> feet.add(6, -18);
            default -> feet.add(0, -18);
        };
    }
    void enterTwinDowned() {
        if (!twinElite) return;
        hp = 0;
        twinReviveRemaining = TWIN_REVIVE_SECONDS;
        rangedAttack = false;
        rangedReleasePending = false;
        doubleSlash = false;
        recoil = Point2D.ZERO;
        magneticPush = Point2D.ZERO;
        change(Action.DOWNED);
    }
    boolean advanceTwinDowned(double dt) {
        if (!isTwinDowned()) return false;
        time += dt;
        twinReviveRemaining = Math.max(0, twinReviveRemaining - dt);
        return twinReviveRemaining <= 0 && hasLivingTwinPartner();
    }
    void reviveFromTwinDowned() {
        if (!isTwinDowned()) return;
        hp = Math.ceil(maxHp * .5);
        twinReviveRemaining = 0;
        cooldown = .50;
        change(Action.REVIVE);
    }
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
    boolean isScavenger() { return kind == EnemyKind.SCAVENGER; }
    boolean isMoleGoblin() { return kind == EnemyKind.MOLE_GOBLIN; }
    boolean isMoleUnderground() {
        return isMoleGoblin() && (action == Action.MOLE_TUNNEL || action == Action.MOLE_WARN);
    }
    boolean isMoleWarning() { return isMoleGoblin() && action == Action.MOLE_WARN; }
    double moleWarnProgress() { return isMoleWarning() ? Math.clamp(time / MOLE_WARN_SECONDS, 0, 1) : 0; }
    void readyMoleBurrowForTest() { moleBurrowCooldown = 0; }
    boolean isScavengerStuffed() { return isScavenger() && eatenDrops > 0; }
    boolean isScavengerHurtAnim() { return isScavenger() && scavengerHurtAnim > 0; }
    double scavengerHurtProgress() {
        return isScavengerHurtAnim() ? Math.clamp(1.0 - scavengerHurtAnim / SCAVENGER_HURT_ANIM_SECONDS, 0, 1) : 0;
    }
    boolean canScavengerEat() {
        return isScavenger() && arrival <= 0 && hp > 0
                && action != Action.BURROW && action != Action.EAT
                && eatenDrops < SCAVENGER_MAX_EATEN;
    }
    int scavengerEatenCount() { return eatenDrops; }
    int scavengerStashedCoins() { return stashedCoins; }
    int scavengerStashedEnergy() { return stashedEnergy; }
    int scavengerRewardCoins() { return SCAVENGER_BASE_COINS + Math.min(SCAVENGER_MAX_BONUS_COINS, stashedCoins * 2); }
    int scavengerRewardEnergy() { return SCAVENGER_BASE_ENERGY + Math.min(SCAVENGER_MAX_BONUS_ENERGY, stashedEnergy * 2); }
    double scavengerBurrowProgress() {
        return isScavenger() && action == Action.BURROW ? Math.clamp(time / SCAVENGER_BURROW_SECONDS, 0, 1) : 0;
    }
    double scavengerEscapeRemaining() { return escapeCountdown; }
    boolean hasEscaped() { return escaped; }
    double scavengerSpeedMultiplier() { return Math.max(.82, 1.0 - .04 * eatenDrops); }
    double scavengerScale() {
        if (!isScavengerStuffed()) return 1.0;
        return 1.0 + .06 * Math.min(3, eatenDrops - 1);
    }
    void triggerScavengerHurt() {
        // Hits during burrowing simply deal damage without interrupting the burrow timer.
        if (isScavenger() && action != Action.BURROW && action != Action.EAT) {
            scavengerHurtAnim = SCAVENGER_HURT_ANIM_SECONDS;
        }
    }
    void consumeLoot(int coins, int energy) {
        if (!isScavenger() || action == Action.BURROW) return;
        stashedCoins += Math.max(0, coins);
        stashedEnergy += Math.max(0, energy);
        eatenDrops++;
        if (escapeCountdown < 0) escapeCountdown = SCAVENGER_ESCAPE_SECONDS;
        if (eatenDrops >= 4) escapeCountdown = Math.min(escapeCountdown, SCAVENGER_FULL_ESCAPE_SECONDS);
        change(Action.EAT);
    }
    boolean isBoar() { return kind == EnemyKind.BOAR; }
    boolean isVulnerable() { return vulnerability > 0; }
    double vulnerabilityMultiplier() { return isVulnerable() ? 2 : 1; }
    boolean chargeHitPlayer() { return chargeHitPlayer; }
    boolean chargeHitWall() { return chargeHitWall; }
    void clearChargeEvents() { chargeHitPlayer=false; chargeHitWall=false; }
    boolean claimChargeAllyHit(GrassEnemy other) {
        return isBoar() && action == Action.CHARGE && other != null && other != this && chargeStruckAllies.add(other);
    }
    void resolveChargePlayer(ReflectShield.Interception shieldResult) {
        if (!isBoar() || !chargeHitPlayer) return;
        chargeHitPlayer=false;
        if (shieldResult==ReflectShield.Interception.PARRIED
                || shieldResult==ReflectShield.Interception.PERFECT) {
            change(Action.STUN);
            stunTime=1.2;
            vulnerability=1.2;
        } else if (shieldResult==ReflectShield.Interception.ABSORBED) {
            change(Action.STUN);
            stunTime=.45;
            vulnerability=0;
            cooldown=.45;
        } else {
            change(Action.RECOVER);
            cooldown=.30;
        }
    }
    private void startCharge() {
        change(Action.CHARGE);
        chargeDistance=0;
        chargeHitPlayer=false;
        chargeHitWall=false;
        chargeStruckAllies.clear();
        stunTime=0;
        vulnerability=0;
    }
    void interruptCharge(boolean wallImpact) {
        if (!isBoar() || action != Action.CHARGE) return;
        chargeHitWall |= wallImpact;
        if (wallImpact) {
            stunTime=BOAR_STUN;
            vulnerability=BOAR_STUN;
            change(Action.STUN);
        } else {
            change(Action.RECOVER);
            cooldown=.30;
        }
    }

    boolean isShieldOrc() { return kind == EnemyKind.SHIELD_ORC; }
    boolean shieldIntact() { return shieldIntact; }
    boolean isHurtAnimating() { return hurtTimer > 0; }
    double hurtProgress() { return Math.clamp(1 - hurtTimer / SHIELD_HURT_SECONDS, 0, .999); }
    void triggerHurtVisual() {
        if (isShieldOrc()) hurtTimer = SHIELD_HURT_SECONDS;
    }
    boolean blocksFrontHit(Point2D incomingDirection) {
        return shieldIntact && incomingDirection != null && incomingDirection.magnitude() > 1e-6
                && facing.dotProduct(incomingDirection.normalize()) < -SHIELD_ARC_DOT;
    }
    boolean isBackstabHit(Point2D incomingDirection) {
        return shieldIntact && incomingDirection != null && incomingDirection.magnitude() > 1e-6
                && facing.dotProduct(incomingDirection.normalize()) > SHIELD_ARC_DOT;
    }
    void onShieldBlock() {
        if (!shieldIntact || action == Action.SHIELD_BREAK) return;
        change(Action.BLOCK);
    }
    boolean breakShield() {
        if (!shieldIntact) return false;
        shieldIntact = false;
        hurtTimer = 0;
        cooldown = .20;
        change(Action.SHIELD_BREAK);
        return true;
    }
    private void turnSlowlyToward(Point2D targetDirection, double dt) {
        if (targetDirection.magnitude() <= 1e-6) return;
        double current = Math.atan2(facing.getY(), facing.getX());
        double desired = Math.atan2(targetDirection.getY(), targetDirection.getX());
        double delta = Math.atan2(Math.sin(desired - current), Math.cos(desired - current));
        double maxTurn = SHIELD_TURN_RATE * dt;
        double next = current + Math.clamp(delta, -maxTurn, maxTurn);
        facing = new Point2D(Math.cos(next), Math.sin(next));
    }
    private Point2D resolveGuardSpot(ArenaGrid grid, Point2D escortTarget, Point2D guardDir,
                                     java.util.List<SolidBounds> others) {
        double baseAngle = Math.atan2(guardDir.getY(), guardDir.getX());
        double[] radii = {SHIELD_ESCORT_DISTANCE, 28, 36, 24};
        double[] angleOffsets = {0, Math.toRadians(25), Math.toRadians(-25), Math.toRadians(50), Math.toRadians(-50)};
        for (double r : radii) {
            for (double off : angleOffsets) {
                Point2D candidate = escortTarget.add(Math.cos(baseAngle + off) * r, Math.sin(baseAngle + off) * r);
                if (!blocked(grid, candidate, others) && grid.sight(escortTarget, candidate)) return candidate;
            }
        }
        return escortTarget.add(guardDir.multiply(SHIELD_ESCORT_DISTANCE));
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
        if(supportElite || isScavenger() || shieldIntact) return 0;
        if(twinElite) return twinAzure ? EnemyKind.RED_BUD.reach : TWIN_MELEE_REACH;
        if(bombElite) return fuseLit ? 0 : BOMB_ORC_THROW_RANGE;
        if(vineElite) return EnemyKind.RED_BUD.meleeAttackRange()*2.5;
        if(isShieldOrc()) return EnemyKind.SCOUT.attackRange();
        if(vortexElite) return EnemyKind.VIOLET_BUD.reach;
        return armoredGoblin() || thunderElite ? EnemyKind.RED_BUD.reach : kind.attackRange();
    }
    double meleeAttackRange() {
        if(supportElite || bombElite || vortexElite || isScavenger() || shieldIntact) return 0;
        if(twinElite) return TWIN_MELEE_REACH;
        if(vineElite) return EnemyKind.RED_BUD.meleeAttackRange();
        if(isShieldOrc()) return EnemyKind.SCOUT.meleeAttackRange();
        return armoredGoblin() ? EnemyKind.AXEMAN.meleeAttackRange()
                : thunderElite ? EnemyKind.SCOUT.meleeAttackRange() : kind.meleeAttackRange();
    }
    double attackWindup(boolean ranged) {
        if(twinElite) return ranged ? TWIN_RANGED_WINDUP : TWIN_WINDUP;
        if(vortexElite) return .62;
        if(bombElite) return BOMB_ORC_WINDUP;
        if(vineElite) return ranged?.55:.35;
        if(thunderElite && ranged) return kind.attackWindup(true)+.1;
        if(isShieldOrc()) return EnemyKind.SCOUT.attackWindup(ranged);
        return armoredGoblin() && ranged ? EnemyKind.AXEMAN.attackWindup(true) : kind.attackWindup(ranged);
    }
    double movementSpeed() {
        if (isScavenger()) {
            double base = action == Action.RUN ? SCAVENGER_SPRINT_SPEED : SCAVENGER_EVADE_SPEED;
            return base * scavengerSpeedMultiplier();
        }
        if (bombElite) return affix.speed * (fuseLit ? BOMB_ORC_FUSE_SPEED : BOMB_ORC_SPEED);
        if (twinElite) {
            double base = twinAzure ? TWIN_RANGED_SPEED : TWIN_SPEED;
            return affix.speed * (isTwinChannelingRevive() ? base * 1.12 : base);
        }
        double baseSpeed = vineElite || supportElite || vortexElite ? 40
                : (isShieldOrc() && !shieldIntact ? EnemyKind.SCOUT.speed : kind.speed);
        return affix.speed * baseSpeed;
    }
    private void change(Action next) { action=next; time=0; }
    boolean update(double dt, ArenaGrid grid, Point2D player, Point2D separation, java.util.List<SolidBounds> others) {
        return update(dt, grid, player, separation, others, null);
    }
    boolean update(double dt, ArenaGrid grid, Point2D player, Point2D separation,
                   java.util.List<SolidBounds> others, Point2D escortTarget) {
        if (isScavenger()) {
            updateScavenger(dt, grid, player, null, false, separation, others);
            return false;
        }
        if (isMoleGoblin()) {
            return updateMole(dt, grid, player, separation, others);
        }
        if (bombElite && fuseLit) {
            updateBombFuse(dt, grid, player, separation, others);
            return false;
        }
        applyPush(dt,grid,others);
        if(supportElite || isTwinDowned()) return false;
        applyRecoil(dt,grid,others);
        if(hurtTimer>0) hurtTimer=Math.max(0,hurtTimer-dt);
        if(arrival>0) {arrival=Math.max(0,arrival-dt);return false;}
        if(action==Action.SHIELD_BREAK) {
            time+=dt;
            if(time+1e-9>=SHIELD_BREAK_SECONDS) change(Action.WAIT);
            return false;
        }
        if(action==Action.BLOCK) {
            time+=dt;
            if(time+1e-9>=SHIELD_BLOCK_SECONDS) change(Action.WAIT);
            return false;
        }
        double combatDt=dt*attackSpeedMultiplier();
        if (action == Action.REVIVE) {
            time += dt;
            cooldown = Math.max(0, cooldown - combatDt);
            if (time + 1e-9 >= TWIN_REVIVE_ANIM_SECONDS) change(Action.WAIT);
            return false;
        }
        if (action == Action.RETURN) {
            time += dt;
            cooldown = Math.max(0, cooldown - combatDt);
            if (time + 1e-9 >= CANNON_RETURN_DURATION) change(Action.WAIT);
            return false;
        }
        if (isBoar() && action==Action.STUN) {
            vulnerability=Math.max(0,vulnerability-dt);
            stunTime=Math.max(0,stunTime-dt);
            time+=dt;
            if (stunTime<=0) {
                vulnerability=0;
                sensor=0;
                sees=false;
                cooldown=.35;
                change(Action.WAIT);
            }
            return false;
        }
        if (isBoar() && action==Action.CHARGE) {
            time+=dt;
            Point2D step=facing.multiply(BOAR_CHARGE_SPEED*dt);
            Point2D moved=feet.add(step);
            if (moved.distance(feet)>0 && !grid.walkable(moved)) {
                chargeHitWall=true;
                stunTime=BOAR_STUN;
                vulnerability=BOAR_STUN;
                change(Action.STUN);
                return false;
            }
            if (moved.distance(player)<=22) {
                chargeHitPlayer=true;
                change(Action.RECOVER);
                cooldown=.45;
                sensor=0;
                sees=false;
                return true;
            }
            feet=moved;
            chargeDistance+=step.magnitude();
            if(chargeDistance>=BOAR_MAX_CHARGE) {
                change(Action.RECOVER);
                cooldown=.45;
                sensor=0;
                sees=false;
            }
            return false;
        }
        time+=action==Action.WINDUP || action==Action.BETWEEN_SLASHES || action==Action.RECOVER
                ? combatDt : dt;
        cooldown-=combatDt;
        if (action==Action.WINDUP) {
            if (isBoar()) {
                // Actively track the live player during early windup, then lock direction for the final 0.25s dodge window.
                if (time < BOAR_LOCK_TIME) {
                    Point2D toPlayer=player.subtract(feet);
                    if (toPlayer.magnitude()>.001 && grid.sight(feet,player)) {
                        facing=toPlayer.normalize();
                        lastKnown=player;
                    }
                }
                if (time + 1e-9 < BOAR_WINDUP) return false;
                startCharge();
                return false;
            }
            Point2D targetDelta=player.subtract(feet);
            if (isThornCannon() && rangedAttack && time < CANNON_LOCK_TIME
                    && targetDelta.magnitude() > .001 && grid.sight(feet, player)) {
                facing = targetDelta.normalize();
                lastKnown = player;
            }
            if (!vortexElite && rangedAttack && hasRangedAttack() && targetDelta.magnitude()<=meleeAttackRange()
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
            cooldown=twinElite ? (rangedAttack ? TWIN_RANGED_COOLDOWN : TWIN_RECOVERY + .22) : vortexElite ? VORTEX_COOLDOWN : bombElite ? BOMB_ORC_COOLDOWN : kind.recovery;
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
        double recoveryDuration=twinElite ? TWIN_RECOVERY : MELEE_RECOVERY;
        if(rangedAttack) recoveryDuration=bombElite ? BOMB_ORC_RECOVERY : (isThornCannon()?.32:.28);
        if(thunderElite || vineElite || vortexElite) recoveryDuration=CASTER_RECOVERY;
        if(action==Action.RECOVER && time<recoveryDuration) return false;
        sensor-=dt;
        if (sensor<=0 || isBoar()) {
            if (sensor<=0) sensor=hasRangedAttack()?.14:.08;
            sees=grid.sight(feet,player) && !(hasRangedAttack() && grid.flourBlocksAim(feet,player)
                    && feet.distance(player)>meleeAttackRange());
            if (sees) lastKnown=player;
            if(sees || waypoint==null || feet.distance(waypoint)<12 || !grid.sight(feet,waypoint))
                waypoint=grid.waypoint(feet,lastKnown);
        }
        Point2D aim=(isBoar() && sees ? player : lastKnown).subtract(feet);
        if (shieldIntact) {
            if (escortTarget != null) {
                Point2D threat = sees ? player : lastKnown;
                Point2D threatDir = threat.subtract(feet);
                turnSlowlyToward(threatDir.magnitude() > .001 ? threatDir : facing, dt);

                Point2D fromAllyToThreat = threat.subtract(escortTarget);
                Point2D guardDir = fromAllyToThreat.magnitude() > .001 ? fromAllyToThreat.normalize() : facing;
                Point2D guardSpot = resolveGuardSpot(grid, escortTarget, guardDir, others);
                double distToGuard = feet.distance(guardSpot);
                if (distToGuard <= 3.5) {
                    if (action != Action.WAIT) change(Action.WAIT);
                    return false;
                }
                Point2D moveTarget = guardSpot;
                Point2D fromAllyToSelf = feet.subtract(escortTarget);
                double distToAlly = fromAllyToSelf.magnitude();
                if (distToAlly > .001 && distToAlly <= 54
                        && fromAllyToSelf.normalize().dotProduct(guardDir) < .45) {
                    // Orbit smoothly around the Lily Acolyte instead of walking through her collision box.
                    double curAngle = Math.atan2(fromAllyToSelf.getY(), fromAllyToSelf.getX());
                    double desAngle = Math.atan2(guardDir.getY(), guardDir.getX());
                    double diff = Math.atan2(Math.sin(desAngle - curAngle), Math.cos(desAngle - curAngle));
                    double stepAngle = Math.clamp(diff, -.55, .55);
                    double nextAngle = curAngle + stepAngle;
                    moveTarget = escortTarget.add(Math.cos(nextAngle) * SHIELD_ESCORT_DISTANCE,
                            Math.sin(nextAngle) * SHIELD_ESCORT_DISTANCE);
                } else if (!grid.sight(feet, guardSpot)) {
                    moveTarget = grid.waypoint(feet, guardSpot);
                }
                Point2D direction = moveTarget.subtract(feet);
                Point2D step = direction.normalize().multiply(Math.min(movementSpeed() * dt, direction.magnitude()));
                Point2D moved = feet.add(step);
                if (blocked(grid, moved, others)) {
                    Point2D horizontal = feet.add(step.getX(), 0);
                    Point2D vertical = feet.add(0, step.getY());
                    boolean canMoveX = !blocked(grid, horizontal, others);
                    boolean canMoveY = !blocked(grid, vertical, others);
                    if (canMoveX && canMoveY) {
                        moved = horizontal.distance(moveTarget) <= vertical.distance(moveTarget) ? horizontal : vertical;
                    } else if (canMoveX) moved = horizontal;
                    else if (canMoveY) moved = vertical;
                    else moved = feet;
                }
                if (!blocked(grid, moved, others) && moved.distance(feet) > .001) {
                    feet = moved;
                    if (action != Action.WALK) change(Action.WALK);
                } else if (action != Action.WAIT) change(Action.WAIT);
                return false;
            }
            Point2D desiredFacing = sees && aim.magnitude() > .001 ? aim
                    : (waypoint != null && waypoint.distance(feet) > .001 ? waypoint.subtract(feet) : aim);
            turnSlowlyToward(desiredFacing, dt);
            // Shielded orcs cannot attack; they pivot slowly toward the player and advance behind their door.
            Point2D direction = sees ? aim : waypoint.subtract(feet);
            boolean close = sees && aim.magnitude() <= 26;
            boolean aligned = desiredFacing.magnitude() <= .001
                    || facing.dotProduct(desiredFacing.normalize()) >= .50;
            if (close || !aligned) direction = Point2D.ZERO;
            Point2D velocity = direction.normalize().add(separation.multiply(.7));
            double travel = close && !aligned ? 0 : Math.min(movementSpeed() * dt,
                    Math.max(direction.magnitude(), separation.magnitude() * 8));
            Point2D step = velocity.normalize().multiply(travel);
            Point2D moved = feet.add(step);
            if (blocked(grid, moved, others)) {
                Point2D horizontal = feet.add(step.getX(), 0);
                Point2D vertical = feet.add(0, step.getY());
                boolean canMoveX = !blocked(grid, horizontal, others);
                boolean canMoveY = !blocked(grid, vertical, others);
                if (canMoveX && canMoveY) {
                    moved = horizontal.distance(waypoint) <= vertical.distance(waypoint) ? horizontal : vertical;
                } else if (canMoveX) moved = horizontal;
                else if (canMoveY) moved = vertical;
                else moved = feet;
            }
            if (!blocked(grid, moved, others) && moved.distance(feet) > .001) {
                feet = moved;
                if (action != Action.WALK) change(Action.WALK);
            } else if (action != Action.WAIT) change(Action.WAIT);
            return false;
        }
        boolean inRange=sees && aim.magnitude()<=attackRange();
        if (inRange && cooldown<=0) {
            if (aim.magnitude()>.001) facing=aim.normalize();
            rangedAttack=hasRangedAttack() && (vortexElite || bombElite || aim.magnitude()>meleeAttackRange());
            freezingAttack=!armoredGoblin() && !thunderElite && !vineElite && !twinElite && !vortexElite && !bombElite
                    && rangedAttack && kind.freezesRangedAttack()
                    && freezesOnRoll(attackRolls.nextDouble());
            if(isBoar()) {
                Point2D toPlayer=player.subtract(feet);
                if(toPlayer.magnitude()>0.001) facing=toPlayer.normalize();
                lastKnown=player;
                rangedAttack=false;
                change(Action.WINDUP);
                return false;
            }
            doubleSlash=!elite && kind==EnemyKind.GUARD && attackRolls.nextBoolean();
            cannonGlintPlayed=false;
            change(Action.WINDUP);
            return false;
        }
        Point2D direction=sees && (!kind.ranged() || armoredGoblin() || thunderElite || twinElite || bombElite)?aim:waypoint.subtract(feet);
        if (inRange) {
            direction=Point2D.ZERO;
            if (hasRangedAttack() && (bombElite || aim.magnitude()>meleeAttackRange())
                    && aim.magnitude()<attackRange()*.55) direction=aim.multiply(-1);
        } else if (twinElite && sees && hasLivingTwinPartner()
                && aim.magnitude() > 70 && feet.distance(twinPartner.feet) < 160) {
            // Fan out to opposite flanks so the glowing umbilical tether sweeps across the arena.
            Point2D flank = rotate(aim.normalize(), Math.toRadians(twinAzure ? -42 : 42));
            if (!blocked(grid, feet.add(flank.multiply(12)), others)) direction = flank.multiply(aim.magnitude());
        } else if (sees && aim.magnitude()<24) direction=aim;
        Point2D velocity=direction.normalize().add(separation.multiply(.7));
        Point2D step=velocity.normalize().multiply(Math.min(movementSpeed()*dt, Math.max(direction.magnitude(),separation.magnitude()*8)));
        Point2D moved=feet.add(step);
        if (blocked(grid,moved,others)) {
            SolidBounds allyBlocker = grid.walkable(moved) ? firstOverlap(moved, others) : null;
            if (allyBlocker != null && step.magnitude() > .001) {
                // Slide strictly parallel to the actual collided face of an allied body to clear its corner cleanly.
                Point2D selfCenter = new Point2D(feet.getX(), feet.getY() - (elite ? 15 : 10));
                Point2D blockerCenter = new Point2D(allyBlocker.x() + allyBlocker.width() / 2,
                        allyBlocker.y() + allyBlocker.height() / 2);
                Point2D away = selfCenter.subtract(blockerCenter);
                double len = step.magnitude();
                boolean hitVerticalFace = firstOverlap(feet.add(step.getX(), 0), others) != null;
                boolean hitHorizontalFace = firstOverlap(feet.add(0, step.getY()), others) != null;
                Point2D primary, secondary;
                if (hitVerticalFace && !hitHorizontalFace) {
                    double sign = Math.abs(step.getY()) > Math.abs(step.getX())
                            ? (step.getY() >= 0 ? 1 : -1)
                            : (away.getY() >= 0 ? 1 : -1);
                    primary = new Point2D(0, sign * len);
                    secondary = new Point2D(0, -sign * len);
                } else if (hitHorizontalFace && !hitVerticalFace) {
                    double sign = Math.abs(step.getX()) > Math.abs(step.getY())
                            ? (step.getX() >= 0 ? 1 : -1)
                            : (away.getX() >= 0 ? 1 : -1);
                    primary = new Point2D(sign * len, 0);
                    secondary = new Point2D(-sign * len, 0);
                } else {
                    double sign = away.getY() >= 0 ? 1 : -1;
                    primary = new Point2D(0, sign * len);
                    secondary = new Point2D(away.getX() >= 0 ? len : -len, 0);
                }
                Point2D candA = feet.add(primary);
                Point2D candB = feet.add(secondary);
                if (!blocked(grid, candA, others)) moved = candA;
                else if (!blocked(grid, candB, others)) moved = candB;
                else moved = feet;
            } else {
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
        }
        if (!blocked(grid,moved,others) && moved.distance(feet)>.001) {
            facing=moved.subtract(feet).normalize();
            feet=moved;
            if (action!=Action.WALK) change(Action.WALK);
        } else if (action!=Action.WAIT) change(Action.WAIT);
        return false;
    }

    /** Advances Bomb Orc's 3s suicide rush; returns true on the tick the fuse expires and detonates. */
    boolean updateBombFuse(double dt, ArenaGrid grid, Point2D player, Point2D separation,
                           java.util.List<SolidBounds> others) {
        applyPush(dt, grid, others);
        applyRecoil(dt, grid, others);
        if (arrival > 0) arrival = Math.max(0, arrival - dt);
        time += dt;
        fuseRemaining = Math.max(0, fuseRemaining - dt);
        if (fuseRemaining <= 1e-9) return true;
        sensor -= dt;
        if (sensor <= 0) {
            sensor = .08;
            sees = grid.sight(feet, player);
            if (sees) lastKnown = player;
            if (sees || waypoint == null || feet.distance(waypoint) < 12 || !grid.sight(feet, waypoint))
                waypoint = grid.waypoint(feet, lastKnown == null ? player : lastKnown);
        }
        Point2D target = sees ? player : (waypoint == null ? player : waypoint);
        Point2D aim = target.subtract(feet);
        Point2D velocity = aim.magnitude() > 1e-4
                ? aim.normalize().add(separation.multiply(.45))
                : separation.multiply(.7);
        double speed = movementSpeed();
        Point2D step = velocity.magnitude() > 1e-4
                ? velocity.normalize().multiply(Math.min(speed * dt, Math.max(aim.magnitude(), separation.magnitude() * 8)))
                : Point2D.ZERO;
        Point2D moved = feet.add(step);
        if (blocked(grid, moved, others)) {
            Point2D horizontal = feet.add(step.getX(), 0);
            Point2D vertical = feet.add(0, step.getY());
            boolean canX = !blocked(grid, horizontal, others);
            boolean canY = !blocked(grid, vertical, others);
            if (canX && canY) moved = horizontal.distance(target) <= vertical.distance(target) ? horizontal : vertical;
            else if (canX) moved = horizontal;
            else if (canY) moved = vertical;
            else moved = feet;
        }
        if (!blocked(grid, moved, others) && moved.distance(feet) > .001) {
            facing = moved.subtract(feet).normalize();
            feet = moved;
        } else if (aim.magnitude() > .001) {
            facing = aim.normalize();
        }
        if (action != Action.RUN) action = Action.RUN;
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

    // A shared ambush site can leave bodies overlapping. Only move out of existing
    // overlaps, without entering another body or moving the telegraphed strike.
    private boolean separateAfterPop(double dt, ArenaGrid grid, java.util.List<SolidBounds> others) {
        SolidBounds current = collisionbox();
        double distance = Math.min(movementSpeed() * dt, current.width() / 2);
        Point2D best = feet;
        double bestGain = 0;
        for (Point2D step : new Point2D[]{new Point2D(distance,0), new Point2D(-distance,0),
                new Point2D(0,distance), new Point2D(0,-distance)}) {
            Point2D next = feet.add(step);
            if (!grid.walkable(next)) continue;
            SolidBounds candidate = collisionboxAt(next);
            double gain = 0;
            for (SolidBounds other : others) {
                double reduction = overlapArea(current, other) - overlapArea(candidate, other);
                if (reduction < 0) { gain = 0; break; }
                gain += reduction;
            }
            if (gain > bestGain) { best = next; bestGain = gain; }
        }
        if (bestGain <= 0) return false;
        facing = best.subtract(feet).normalize();
        feet = best;
        if (action != Action.WALK) change(Action.WALK);
        return true;
    }

    private static double overlapArea(SolidBounds a, SolidBounds b) {
        double w = Math.min(a.x()+a.width(), b.x()+b.width()) - Math.max(a.x(), b.x());
        double h = Math.min(a.y()+a.height(), b.y()+b.height()) - Math.max(a.y(), b.y());
        return Math.max(0,w) * Math.max(0,h);
    }

    /** Advances Mole Goblin burrow/warn/pop/daze AI; returns true on shovel strike tick. */
    boolean updateMole(double dt, ArenaGrid grid, Point2D player, Point2D separation, java.util.List<SolidBounds> others) {
        if (!isMoleUnderground()) {
            applyPush(dt, grid, others);
            applyRecoil(dt, grid, others);
        }
        if (arrival > 0) {
            arrival = Math.max(0, arrival - dt);
            return false;
        }
        double combatDt = dt * attackSpeedMultiplier();
        if (action == Action.MOLE_DIVE) {
            time += dt;
            if (time + 1e-9 >= MOLE_DIVE_SECONDS) {
                change(Action.MOLE_TUNNEL);
            }
            return false;
        }
        if (action == Action.MOLE_TUNNEL) {
            time += dt;
            Point2D toPlayer = player.subtract(feet);
            double dist = toPlayer.magnitude();
            boolean stalled = false;
            if (dist > MOLE_TUNNEL_ARRIVE_DIST && time < MOLE_TUNNEL_MAX_SECONDS) {
                Point2D target = grid.sight(feet, player) ? player : grid.waypoint(feet, player);
                Point2D delta = target.subtract(feet);
                if (delta.magnitude() > 1e-4) {
                    double maxStep = Math.min(MOLE_TUNNEL_SPEED * dt, delta.magnitude());
                    Point2D step = delta.normalize().multiply(maxStep);
                    Point2D next = feet.add(step);
                    if (!grid.walkable(next)) {
                        Point2D horiz = feet.add(step.getX(), 0);
                        Point2D vert = feet.add(0, step.getY());
                        boolean canX = grid.walkable(horiz) && horiz.distance(target) < feet.distance(target) - .01;
                        boolean canY = grid.walkable(vert) && vert.distance(target) < feet.distance(target) - .01;
                        if (canX && canY) next = horiz.distance(target) <= vert.distance(target) ? horiz : vert;
                        else if (canX) next = horiz;
                        else if (canY) next = vert;
                        else next = feet;
                    }
                    if (grid.walkable(next) && next.distance(feet) > .001) {
                        facing = next.subtract(feet).normalize();
                        feet = next;
                    } else {
                        stalled = true;
                    }
                } else {
                    stalled = true;
                }
            }
            if (stalled || feet.distance(player) <= MOLE_TUNNEL_ARRIVE_DIST || time + 1e-9 >= MOLE_TUNNEL_MAX_SECONDS) {
                Point2D aim = player.subtract(feet);
                if (aim.magnitude() > .001) facing = aim.normalize();
                change(Action.MOLE_WARN);
            }
            return false;
        }
        if (action == Action.MOLE_WARN) {
            time += dt;
            Point2D aim = player.subtract(feet);
            if (aim.magnitude() > .001) facing = aim.normalize();
            if (time + 1e-9 >= MOLE_WARN_SECONDS) {
                molePopStruck = false;
                change(Action.MOLE_POP);
            }
            return false;
        }
        if (action == Action.MOLE_POP) {
            time += combatDt;
            if (!molePopStruck && time + 1e-9 >= MOLE_POP_STRIKE_AT) {
                molePopStruck = true;
                return true;
            }
            if (time + 1e-9 >= MOLE_POP_SECONDS) {
                moleBurrowCooldown = MOLE_BURROW_COOLDOWN;
                cooldown = .35;
                change(Action.WAIT);
            }
            return false;
        }

        // Surface combat & approach
        moleBurrowCooldown = Math.max(0, moleBurrowCooldown - dt);
        time += action == Action.WINDUP || action == Action.RECOVER ? combatDt : dt;
        cooldown -= combatDt;
        if (action == Action.WINDUP) {
            if (time + 1e-9 < attackWindup(false)) return false;
            change(Action.RECOVER);
            cooldown = kind.recovery;
            return true;
        }
        if (action == Action.RECOVER && time < .16) return false;
        sensor -= dt;
        if (sensor <= 0) {
            sensor = .08;
            sees = grid.sight(feet, player);
            if (sees) lastKnown = player;
            if (sees || waypoint == null || feet.distance(waypoint) < 12 || !grid.sight(feet, waypoint))
                waypoint = grid.waypoint(feet, lastKnown);
        }
        Point2D aim = lastKnown.subtract(feet);
        double dist = aim.magnitude();
        if (firstOverlap(feet, others) != null && separateAfterPop(dt,grid,others)) return false;
        if (sees && moleBurrowCooldown <= 0 && dist > MOLE_AMBUSH_TRIGGER_MIN && dist <= MOLE_AMBUSH_TRIGGER_MAX) {
            if (dist > .001) facing = aim.normalize();
            change(Action.MOLE_DIVE);
            return false;
        }
        if (sees && dist <= meleeAttackRange() && cooldown <= 0) {
            if (dist > .001) facing = aim.normalize();
            rangedAttack = false;
            change(Action.WINDUP);
            return false;
        }
        Point2D direction = sees ? aim : waypoint.subtract(feet);
        if (sees && dist <= meleeAttackRange()) direction = Point2D.ZERO;
        Point2D velocity = direction.normalize().add(separation.multiply(.7));
        Point2D step = velocity.normalize().multiply(Math.min(movementSpeed() * dt,
                Math.max(direction.magnitude(), separation.magnitude() * 8)));
        Point2D moved = feet.add(step);
        if (blocked(grid, moved, others)) {
            Point2D horizontal = feet.add(step.getX(), 0);
            Point2D vertical = feet.add(0, step.getY());
            boolean canX = !blocked(grid, horizontal, others);
            boolean canY = !blocked(grid, vertical, others);
            if (canX && canY) moved = horizontal.distance(waypoint) <= vertical.distance(waypoint) ? horizontal : vertical;
            else if (canX) moved = horizontal;
            else if (canY) moved = vertical;
            else moved = feet;
        }
        if (!blocked(grid, moved, others) && moved.distance(feet) > .001) {
            facing = moved.subtract(feet).normalize();
            feet = moved;
            if (action != Action.WALK) change(Action.WALK);
        } else if (action != Action.WAIT) change(Action.WAIT);
        return false;
    }

    /** Advances scavenger slime AI; returns true on the tick it completes burrowing away. */
    boolean updateScavenger(double dt, ArenaGrid grid, Point2D player, Point2D nearestDrop,
                            boolean aloneInWave, Point2D separation, java.util.List<SolidBounds> others) {
        applyPush(dt, grid, others);
        applyRecoil(dt, grid, others);
        if (scavengerHurtAnim > 0) scavengerHurtAnim = Math.max(0, scavengerHurtAnim - dt);
        if (arrival > 0) {
            arrival = Math.max(0, arrival - dt);
            return false;
        }
        if (action == Action.BURROW) {
            time += dt;
            if (time + 1e-9 >= SCAVENGER_BURROW_SECONDS) {
                escaped = true;
                return true;
            }
            return false;
        }
        if (aloneInWave) {
            if (escapeCountdown < 0 || escapeCountdown > SCAVENGER_LONE_ESCAPE_SECONDS) {
                escapeCountdown = SCAVENGER_LONE_ESCAPE_SECONDS;
            }
        }
        if (escapeCountdown >= 0) {
            escapeCountdown = Math.max(0, escapeCountdown - dt);
        }
        if (action == Action.EAT) {
            time += dt;
            if (time + 1e-9 < SCAVENGER_EAT_SECONDS) return false;
            if (escapeCountdown == 0) {
                change(Action.BURROW);
                return false;
            }
            change(Action.WAIT);
        }
        if (escapeCountdown == 0) {
            change(Action.BURROW);
            return false;
        }
        time += dt;

        Point2D desiredDir;
        boolean sprinting;
        double distToPlayer = feet.distance(player);
        Point2D roomCenter = new Point2D(grid.room.centerX() * 16, grid.room.centerY() * 16);

        if (nearestDrop != null && eatenDrops < SCAVENGER_MAX_EATEN) {
            Point2D target = grid.sight(feet, nearestDrop) ? nearestDrop : grid.waypoint(feet, nearestDrop);
            desiredDir = target.subtract(feet);
            sprinting = true;
        } else if (escapeCountdown >= 0 || distToPlayer < 120) {
            Point2D away = feet.subtract(player);
            if (away.magnitude() < 1e-3) away = new Point2D(1, 0);
            desiredDir = pickEscapeDirection(grid, away.normalize(), roomCenter, others);
            sprinting = true;
        } else {
            // Skitter mischievously around the mid-field until drops appear.
            Point2D away = feet.subtract(player);
            if (away.magnitude() < 1e-3) away = new Point2D(1, 0);
            Point2D normAway = away.normalize();
            Point2D tangent = new Point2D(-normAway.getY() * scavengerOrbitDir, normAway.getX() * scavengerOrbitDir);
            Point2D toCenter = roomCenter.subtract(feet);
            Point2D centerPull = toCenter.magnitude() > 64 ? toCenter.normalize().multiply(.45) : Point2D.ZERO;
            desiredDir = tangent.add(centerPull);
            if (distToPlayer > 185) desiredDir = desiredDir.add(normAway.multiply(-.35));
            sprinting = false;
        }

        Action moveAction = sprinting ? Action.RUN : Action.WALK;
        double speed = (sprinting ? SCAVENGER_SPRINT_SPEED : SCAVENGER_EVADE_SPEED) * scavengerSpeedMultiplier();
        Point2D velocity = desiredDir.magnitude() > 1e-4
                ? desiredDir.normalize().add(separation.multiply(.55))
                : separation.multiply(.7);
        Point2D moved = feet;
        if (velocity.magnitude() > 1e-4) {
            double maxStep = speed * dt;
            if (nearestDrop != null && sprinting && grid.sight(feet, nearestDrop)) {
                maxStep = Math.min(maxStep, feet.distance(nearestDrop));
            }
            Point2D step = velocity.normalize().multiply(maxStep);
            Point2D candidate = feet.add(step);
            if (!blocked(grid, candidate, others)) {
                moved = candidate;
            } else {
                Point2D horizontal = feet.add(step.getX(), 0);
                Point2D vertical = feet.add(0, step.getY());
                boolean canX = !blocked(grid, horizontal, others);
                boolean canY = !blocked(grid, vertical, others);
                if (canX && canY) {
                    moved = Math.abs(step.getX()) >= Math.abs(step.getY()) ? horizontal : vertical;
                } else if (canX) moved = horizontal;
                else if (canY) moved = vertical;
                else if (nearestDrop == null) {
                    scavengerOrbitDir = -scavengerOrbitDir;
                }
            }
        }
        if (moved.distance(feet) > .001) {
            facing = moved.subtract(feet).normalize();
            feet = moved;
            if (action != moveAction) change(moveAction);
        } else if (action != Action.WAIT) {
            change(Action.WAIT);
        }
        return false;
    }

    private Point2D pickEscapeDirection(ArenaGrid grid, Point2D away, Point2D roomCenter, java.util.List<SolidBounds> others) {
        double[] angles = {0, Math.toRadians(50), Math.toRadians(-50), Math.toRadians(95), Math.toRadians(-95)};
        for (double angle : angles) {
            Point2D dir = rotate(away, angle);
            if (!blocked(grid, feet.add(dir.multiply(14)), others)) return dir;
        }
        Point2D toCenter = roomCenter.subtract(feet);
        return toCenter.magnitude() > 1e-3 ? toCenter.normalize() : away;
    }

    private static Point2D rotate(Point2D v, double radians) {
        double c = Math.cos(radians), s = Math.sin(radians);
        return new Point2D(v.getX() * c - v.getY() * s, v.getX() * s + v.getY() * c);
    }
    private boolean blocked(ArenaGrid grid,Point2D point,java.util.List<SolidBounds> others) {
        if(!grid.walkable(point)) return true;
        SolidBounds box=collisionboxAt(point);
        return others.stream().anyMatch(box::overlaps);
    }
    private SolidBounds firstOverlap(Point2D point, java.util.List<SolidBounds> others) {
        SolidBounds box = collisionboxAt(point);
        for (SolidBounds other : others) if (box.overlaps(other)) return other;
        return null;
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
