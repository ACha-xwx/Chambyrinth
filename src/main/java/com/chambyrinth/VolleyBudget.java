package com.chambyrinth;

import java.util.IdentityHashMap;

/** Limits apply to this one paid or practice volley, never to later shots or reflected enemy fire. */
final class VolleyBudget {
    final ShotSpec spec;
    final double basis;
    private final IdentityHashMap<Object,Double> received=new IdentityHashMap<>();
    private final IdentityHashMap<Object,Integer> pelletMasks=new IdentityHashMap<>();
    private double spent;
    private boolean proc;
    VolleyBudget(ShotSpec spec,double basis) { this.spec=spec; this.basis=basis; }

    double allocate(Object target,double requested) {
        // Superconducting pierce carries the full pellet damage through every
        // enemy. The ordinary volley cap would stop it after one or two targets.
        if (spec.trajectory()==WeaponMod.SUPER_PIERCE) {
            double previous=received.getOrDefault(target,0.0);
            double value=Math.max(0,Math.min(requested,1.50*basis-previous));
            received.put(target,previous+value);
            spent+=value;
            return value;
        }
        double previous=received.getOrDefault(target,0.0);
        double value=Math.max(0,Math.min(requested,Math.min(1.50*basis-previous,1.85*basis-spent)));
        received.put(target,previous+value);
        spent+=value;
        return value;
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
    boolean repeatPelletHit(Object target,int pellet) {
        int previous=pelletMasks.getOrDefault(target,0);
        int mask=1<<pellet;
        pelletMasks.put(target,previous|mask);
        return previous!=0 && (previous&mask)==0;
    }
}
