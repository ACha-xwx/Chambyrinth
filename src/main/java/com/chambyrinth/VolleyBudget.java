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
        double weaponDamage;
        int characterPellets;
    }
    private final IdentityHashMap<Object,TargetDamage> received=new IdentityHashMap<>();
    private final IdentityHashMap<Object,Integer> pelletMasks=new IdentityHashMap<>();
    private final IdentityHashMap<Object,Integer> resonanceHits=new IdentityHashMap<>();
    private double spent;
    private boolean proc;
    private boolean sniperRefunded;
    private int pendingMainRounds;
    private int slowDrawPiercedPellets;
    private boolean mainHit, criticalHit;
    private boolean forcedPrismCritical;
    VolleyBudget(ShotSpec spec,double basis) { this(spec,basis,false); }
    VolleyBudget(ShotSpec spec,double basis,boolean practice) {
        this(spec,basis,practice,false);
    }
    VolleyBudget(ShotSpec spec,double basis,boolean practice,boolean mirrorRefraction) {
        this(spec,basis,practice,mirrorRefraction,Point2D.ZERO);
    }
    VolleyBudget(ShotSpec spec,double basis,boolean practice,boolean mirrorRefraction,Point2D launchVelocity) {
        this.spec=spec; this.basis=basis; this.practice=practice; this.mirrorRefraction=mirrorRefraction;
        this.launchVelocity=launchVelocity==null?Point2D.ZERO:launchVelocity;
        pendingMainRounds = spec.profile().pellets * spec.branches() * spec.burstCount();
    }
    boolean claimSniperRefund() {
        if (sniperRefunded) return false;
        sniperRefunded = true;
        return true;
    }
    void armPrismCritical() { forcedPrismCritical=true; }
    boolean claimPrismCritical() {
        if(!forcedPrismCritical) return false;
        forcedPrismCritical=false;
        return true;
    }
    double allocate(Object target, double requested) {
        TargetDamage hits = received.computeIfAbsent(target, key -> new TargetDamage());
        double limit = Math.min(1.50 * basis - hits.weaponDamage, remaining());
        double weaponDamage = Math.max(0, Math.min(requested, limit));
        hits.weaponDamage += weaponDamage;
        spent += weaponDamage;
        return weaponDamage;
    }
    // Split and burst branches share one character hit per original pellet and target.
    double claimCharacterDamage(Object target, int pelletIndex, boolean critical) {
        if (pelletIndex < 0) return 0;
        if(spec.passive(RunEconomy.Passive.SLOW_DRAW)
                && (spec.trajectory()==WeaponMod.PIERCE || spec.trajectory()==WeaponMod.LONG_BARREL
                || spec.trajectory()==WeaponMod.SUPER_PIERCE)) {
            int mask=1<<pelletIndex;
            if((slowDrawPiercedPellets&mask)!=0) return 0;
            slowDrawPiercedPellets|=mask;
        }
        TargetDamage hits = received.computeIfAbsent(target, key -> new TargetDamage());
        int mask = 1 << pelletIndex;
        if ((hits.characterPellets & mask) != 0) return 0;
        hits.characterPellets |= mask;
        return spec.characterDamage(target, critical);
    }
    // One stack per trigger pull, including bursts, spread, penetration and split rounds.
    void recordMainHit(Object target, boolean critical) {
        var talents = spec.talents().source();
        if (talents == null) return;
        if (!mainHit) {
            mainHit = true;
            talents.hit(target);
        }
        if (critical && !criticalHit) {
            criticalHit = true;
            talents.critical();
        }
    }
    void addSplitRounds(int count) { pendingMainRounds += count; }
    void finishMainRound() {
        if (--pendingMainRounds == 0 && !mainHit && spec.talents().source() != null)
            spec.talents().source().miss();
    }
    double remaining() {
        return spec.trajectory()==WeaponMod.SUPER_PIERCE
                ? Double.POSITIVE_INFINITY
                : Math.max(0,1.85*basis-spent);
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
