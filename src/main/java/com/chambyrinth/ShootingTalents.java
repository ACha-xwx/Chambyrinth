package com.chambyrinth;

import java.util.Set;
import static com.chambyrinth.RunEconomy.Passive.*;

/** One continuous use of a weapon. Old shots can only report back to their original state. */
final class ShootingTalents {
    private static final double BREAK_SECONDS = 2;
    private static final double EPS = 1e-9;
    private final Set<RunEconomy.Passive> passives;
    private int quickShots, consecutiveHits, focusedHits;
    private double sinceShot, released, criticalTime;
    private Object focusedTarget;

    ShootingTalents(Set<RunEconomy.Passive> passives) {
        this.passives = Set.copyOf(passives);
    }

    ShootingTalents fresh() { return new ShootingTalents(passives); }

    record Status(int quickShots, double readyDamage, int momentumPercent, double criticalTime, double focusDamage) {}

    Status status() {
        return new Status(quickShots, readyDamage(), consecutiveHits * 3, criticalTime, focusedHits * .2);
    }

    private double readyDamage() {
        return passives.contains(READY_SHOT) ? .5 * Math.min(6, Math.floor((released + EPS) / .2)) : 0;
    }

    double baseRate() {
        return (passives.contains(QUICK_SHOOTER) ? 1.15 : 1)
                * (passives.contains(SLOW_DRAW) ? .75 : 1);
    }

    // Apply hit bonuses to the cooldown already in progress, only during their active time.
    double advance(double dt, boolean firing, double fixedTime) {
        if (!Double.isFinite(dt) || dt <= 0 || !Double.isFinite(fixedTime) || fixedTime < 0) return 0;
        double momentumTime = Math.max(0, Math.min(dt, BREAK_SECONDS - sinceShot) - fixedTime);
        double precisionTime = Math.max(0, Math.min(dt, criticalTime) - fixedTime);
        double progress = dt + momentumTime * consecutiveHits * .03 + precisionTime * .20
                + Math.min(momentumTime, precisionTime) * consecutiveHits * .03 * .20;
        criticalTime = Math.max(0, criticalTime - dt);
        sinceShot = Math.min(BREAK_SECONDS, sinceShot + dt);
        if (!firing) released = Math.min(1.2, released + dt);
        if (sinceShot + EPS >= BREAK_SECONDS) {
            quickShots = 0;
            consecutiveHits = 0;
        }
        return progress;
    }

    Shot fire(WeaponState.Profile profile, double modRate) {
        if (!Double.isFinite(modRate) || modRate <= 0) return Shot.NONE;
        double bonus = passives.contains(SLOW_DRAW) ? profile.damage * .5 : 0;
        if (passives.contains(QUICK_SHOOTER) && ++quickShots == 6) {
            bonus += 2;
            quickShots = 0;
        }
        if (passives.contains(KINETIC_CONVERSION)) {
            bonus += .2 * Math.max(0, Math.floor((modRate - 1 + EPS) / .10));
        }
        bonus += readyDamage();
        released = sinceShot = 0;
        return new Shot(bonus, focusedTarget, focusedHits * .2, this);
    }

    void hit(Object target) {
        if (passives.contains(MOMENTUM) && sinceShot < BREAK_SECONDS)
            consecutiveHits = Math.min(10, consecutiveHits + 1);
        if (passives.contains(SUPPRESSIVE_FIRE)) {
            focusedHits = target == focusedTarget ? Math.min(10, focusedHits + 1) : 1;
            focusedTarget = target;
        }
    }

    void miss() {
        consecutiveHits = focusedHits = 0;
        focusedTarget = null;
    }

    void critical() {
        if (passives.contains(PRECISE_STRIKE)) criticalTime = 2;
    }

    // Freeze damage at launch, even when several shots are travelling at once.
    record Shot(double bonus, Object focusedTarget, double focusBonus, ShootingTalents source) {
        static final Shot NONE = new Shot(0, null, 0, null);

        double bonusFor(Object target) {
            return bonus + (target == focusedTarget ? focusBonus : 0);
        }
    }
}
