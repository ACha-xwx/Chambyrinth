package com.chambyrinth;

/** Merges overlapping combat impacts into one short gameplay pause. */
final class HitStop {
    enum Impact {
        PERFECT_SWITCH(.035),
        SNIPER_OR_CRITICAL(.035),
        PERFECT_PARRY(.055),
        ELITE_DEFEAT_OR_ROOM_CLEAR(.065);

        final double seconds;

        Impact(double seconds) {
            this.seconds = seconds;
        }
    }

    private double remaining;

    void enemyHit(VolleyBudget volley, boolean critical, boolean majorImpact) {
        boolean sniper = volley != null && !volley.practice && volley.spec.profile() == WeaponState.Profile.SNIPER;
        if (!critical && !sniper && !majorImpact) return;
        // A kill can upgrade the current pause, but a late pellet cannot start a second one.
        if (volley != null && !volley.claimHitStop() && !(majorImpact && active())) return;
        request(majorImpact ? Impact.ELITE_DEFEAT_OR_ROOM_CLEAR : Impact.SNIPER_OR_CRITICAL);
    }

    void request(Impact impact) {
        remaining = Math.max(remaining, impact.seconds);
    }

    /** Returns the portion of elapsed time that gameplay may advance. */
    double advance(double elapsed) {
        if (!Double.isFinite(elapsed) || elapsed <= 0) return 0;
        if (remaining <= 0) return elapsed;
        double stopped = Math.min(remaining, elapsed);
        remaining -= stopped;
        if (remaining < 1e-9) remaining = 0;
        return elapsed - stopped;
    }

    boolean active() {
        return remaining > 0;
    }

    double remaining() {
        return remaining;
    }
}
