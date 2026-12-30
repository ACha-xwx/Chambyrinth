package com.chambyrinth;

import javafx.geometry.Point2D;
import java.util.IdentityHashMap;

/** Limits apply to this one paid or practice volley, never to later shots or reflected enemy fire. */
final class VolleyBudget {
    final ShotSpec spec;
    final double basis;
    final boolean practice;
    final boolean mirrorRefraction;
    final Point2D launchVelocity;
    private static final class TargetDamage {
        double rawWeaponDamage, weaponDamage;
        int characterPellets, comboPellets;
    }
    private final IdentityHashMap<Object,TargetDamage> received=new IdentityHashMap<>();
    private final IdentityHashMap<Object,Integer> pelletMasks=new IdentityHashMap<>();
    private final IdentityHashMap<Object,Integer> resonanceHits=new IdentityHashMap<>();
    final double overflowRetention;
    private double rawTotal, spent;
    private boolean proc;
    private boolean sniperRefunded, hitStopClaimed;
    private int pendingMainRounds;
    private boolean mainHit, criticalHit;
    Object orbitTarget;
    boolean mainContact, bouncedThunder;
    private IdentityHashMap<Object,Boolean> burned, backfireHits;
    int registerBackfire(Object owner) {
        if (burned==null) burned=new IdentityHashMap<>();
        return burned.put(owner,true)==null ? burned.size() : 0;
    }
    boolean backfireHit(Object owner) {
        if (backfireHits==null) backfireHits=new IdentityHashMap<>();
        return backfireHits.put(owner,true)==null;
    }
    boolean firstModHit() {
        if (original!=null) return original.firstModHit();
        if (automatic!=null) {
            if (automatic.modHit) return false;
            automatic.modHit=true;
        }
        if (mainContact) return false;
        return mainContact=true;
    }
    boolean arcReady, scoped, comboImpactShown;
    private VolleyBudget original;
    private IdentityHashMap<Object,Boolean> marked, pulled;

    VolleyBudget echo(boolean echoPractice) {
        var copy = new VolleyBudget(spec.echo(),basis*.4,echoPractice,mirrorRefraction,Point2D.ZERO,overflowRetention);
        copy.original = this;
        copy.automatic = automatic;
        return copy;
    }

    boolean isEcho() { return original != null; }

    boolean markOnce(Object owner) {
        if (original != null) return original.markOnce(owner);
        if (automatic != null) return claimImpact();
        if (marked == null) marked = new IdentityHashMap<>();
        return marked.put(owner,true) == null;
    }

    boolean pullOnce(Object owner) {
        if (original != null) return original.pullOnce(owner);
        if (pulled == null) pulled = new IdentityHashMap<>();
        return pulled.put(owner,true) == null;
    }
    Point2D shooter;
    private int comboTargets;

    // One instance shared by the rounds of a free technique, including delayed impacts.
    static final class AutomaticEffects {
        private boolean impact, trajectory, heat, hitStop, modHit;
    }
    AutomaticEffects automatic;

    // All pellets and later branches from one trigger pull share this pause.
    boolean claimHitStop() {
        if (original != null) return original.claimHitStop();
        if (automatic != null) {
            if (automatic.hitStop) return false;
            automatic.hitStop = true;
        } else {
            if (hitStopClaimed) return false;
            hitStopClaimed = true;
        }
        return true;
    }

    boolean claimTrajectoryEffect() {
        if (automatic == null) return true;
        if (automatic.trajectory) return false;
        automatic.trajectory = true;
        return true;
    }

    boolean claimHeatHit() {
        if (automatic == null) return true;
        if (automatic.heat) return false;
        automatic.heat = true;
        return true;
    }

    void comboHit(Object target, int index, boolean critical, Point2D center, double health, boolean boss) {
        var round = spec.round();
        if (round == null || !round.current()) return;
        var hit = received.get(target);
        if (hit.comboPellets == 0) comboTargets++;
        hit.comboPellets |= 1 << index;
        round.hit(new SwitchCombo.Hit(target, shooter.distance(center) / RoomLandscape.TILE,
                health,boss,critical,scoped,comboTargets,Integer.bitCount(hit.comboPellets)));
    }
    VolleyBudget(ShotSpec spec,double basis) { this(spec,basis,false); }
    VolleyBudget(ShotSpec spec,double basis,boolean practice) {
        this(spec,basis,practice,false);
    }
    VolleyBudget(ShotSpec spec,double basis,boolean practice,boolean mirrorRefraction) {
        this(spec,basis,practice,mirrorRefraction,Point2D.ZERO);
    }
    VolleyBudget(ShotSpec spec,double basis,boolean practice,boolean mirrorRefraction,Point2D launchVelocity) {
        this(spec,basis,practice,mirrorRefraction,launchVelocity,CampaignLoop.FIRST.damageOverflowRetention());
    }
    VolleyBudget(ShotSpec spec, double basis, double overflowRetention) {
        this(spec, basis, false, false, Point2D.ZERO, overflowRetention);
    }
    VolleyBudget(ShotSpec spec, double basis, boolean practice, boolean mirrorRefraction,
                 Point2D launchVelocity, double overflowRetention) {
        this.overflowRetention = overflowRetention;
        this.spec=spec; this.basis=basis; this.practice=practice; this.mirrorRefraction=mirrorRefraction;
        this.launchVelocity=launchVelocity==null?Point2D.ZERO:launchVelocity;
        pendingMainRounds = spec.profile().pellets * spec.branches() * spec.burstCount();
    }
    void suppressRefund() { sniperRefunded = true; }
    boolean claimSniperRefund() {
        if (isEcho() || sniperRefunded) return false;
        sniperRefunded = true;
        return true;
    }
    static double softCap(double value, double threshold, double retention) {
        return value <= threshold ? value : threshold + (value - threshold) * retention;
    }

    private double marginal(double prior, double requested, double limit) {
        return softCap(prior + requested, limit, overflowRetention) - softCap(prior, limit, overflowRetention);
    }

    private boolean uncapped() {
        return spec.trajectory() == WeaponMod.RETURN_PRISM || spec.trajectory() == WeaponMod.SUPER_PIERCE || spec.uses(SwitchCombo.Skill.PIERCE);
    }

    double projectedTotal(double requested) {
        if (!(requested > 0)) return 0;
        return uncapped() ? requested : marginal(rawTotal, requested, 1.85 * basis);
    }

    private double targetShare(TargetDamage hits, double requested) {
        if (!(requested > 0)) return 0;
        double share = marginal(hits.rawWeaponDamage, requested, 1.50 * basis);
        hits.rawWeaponDamage += requested;
        return share;
    }

    double allocate(Object target, double requested) {
        var hits = received.computeIfAbsent(target, key -> new TargetDamage());
        double afterTarget = targetShare(hits, requested);
        double actual = projectedTotal(afterTarget);
        rawTotal += afterTarget;
        spent += actual;
        hits.weaponDamage += actual;
        return actual;
    }

    // Simultaneous arcs share one total marginal proportionally, independent of hop order.
    void allocateBatch(Object[] targets, double[] amounts) {
        double requested = 0;
        for (int i = 0; i < targets.length; i++) {
            var hits = received.computeIfAbsent(targets[i], key -> new TargetDamage());
            amounts[i] = targetShare(hits, amounts[i]);
            requested += amounts[i];
        }
        if (requested == 0) return;
        double actual = projectedTotal(requested);
        rawTotal += requested;
        spent += actual;
        for (int i = 0; i < targets.length; i++) {
            amounts[i] *= actual / requested;
            received.get(targets[i]).weaponDamage += amounts[i];
        }
    }
    // Split and burst branches share one character hit per original pellet and target.
    double claimCharacterDamage(Object target, int pelletIndex, boolean critical) {
        if (pelletIndex < 0 || isEcho()) return 0;
        TargetDamage hits = received.computeIfAbsent(target, key -> new TargetDamage());
        int mask = 1 << pelletIndex;
        if ((hits.characterPellets & mask) != 0) return 0;
        hits.characterPellets |= mask;
        return spec.characterDamage(target, critical);
    }
    // One stack per trigger pull, including bursts, spread, penetration and split rounds.
    void recordMainHit(Object target, boolean critical) {
        var talents = spec.talents().source();
        if (!mainHit) {
            mainHit = true;
            if (talents != null) talents.hit(target);
        }
        if (talents != null && critical && !criticalHit) {
            criticalHit = true;
            talents.critical();
        }
    }
    void addSplitRounds(int count) { pendingMainRounds += count; }
    void finishMainRound() {
        if (--pendingMainRounds == 0 && !mainHit) {
            if (spec.talents().source() != null) spec.talents().source().miss();
        }
    }
    double remaining() {
        return uncapped() ? Double.POSITIVE_INFINITY : Math.max(0, 1.85 * basis - rawTotal);
    }
    boolean claimImpact() {
        if (impactClaimed()) return false;
        if (automatic != null) automatic.impact = true;
        else proc = true;
        return true;
    }
    boolean impactClaimed() { return automatic != null ? automatic.impact : proc; }
    boolean repeatPelletHit(Object target,int pellet) {
        int previous=pelletMasks.getOrDefault(target,0);
        int mask=1<<pellet;
        pelletMasks.put(target,previous|mask);
        return previous!=0 && (previous&mask)==0;
    }
    boolean markResonanceHit(Object target) {
        int previous=resonanceHits.getOrDefault(target,0);
        resonanceHits.put(target,previous+1);
        return previous>0;
    }
}
