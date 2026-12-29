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
        int characterPellets;
    }
    private final IdentityHashMap<Object,TargetDamage> received=new IdentityHashMap<>();
    private final IdentityHashMap<Object,Integer> pelletMasks=new IdentityHashMap<>();
    private final IdentityHashMap<Object,Integer> resonanceHits=new IdentityHashMap<>();
    final double overflowRetention;
    private double rawTotal, spent;
    private boolean proc;
    private boolean sniperRefunded;
    private int pendingMainRounds;
    private boolean mainHit, criticalHit;
    boolean arcReady, scoped, comboImpactShown;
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
    boolean claimSniperRefund() {
        if (sniperRefunded) return false;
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
        return spec.trajectory() == WeaponMod.SUPER_PIERCE || spec.uses(SwitchCombo.Skill.PIERCE);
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
        if (pelletIndex < 0) return 0;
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
            if (spec.round() != null) spec.round().hit(spec.profile(), target);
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
            if (spec.round() != null) spec.round().miss(spec.profile());
        }
    }
    double remaining() {
        return uncapped() ? Double.POSITIVE_INFINITY : Math.max(0, 1.85 * basis - rawTotal);
    }
    boolean claimImpact() {
        if(proc) return false;
        proc=true;
        return true;
    }
    boolean impactClaimed() { return proc; }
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
