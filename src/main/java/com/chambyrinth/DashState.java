package com.chambyrinth;

/** Distance and timers use world pixels and seconds of active gameplay. */
final class DashState {
    static final double DURATION = 0.40;
    static final double COOLDOWN = 1.20;
    static final double DISTANCE = 80;
    private double elapsed = DURATION;
    private double cooldown, cooldownDuration;
    private double freezeRemaining;
    private double dx, dy, distance=DISTANCE;

    boolean start(double x,double y) {return start(x,y,1,1);}
    boolean start(double x, double y,double distanceScale,double cooldownScale) {
        double length = Math.hypot(x, y);
        if (frozen() || cooldown > 1e-9 || !Double.isFinite(length) || length < 1e-9
                || distanceScale <= 0 || !Double.isFinite(DISTANCE * distanceScale)
                || cooldownScale <= 0 || !Double.isFinite(COOLDOWN * cooldownScale)) return false;
        dx = x / length;
        dy = y / length;
        elapsed = 0;
        distance=DISTANCE*distanceScale;
        cooldownDuration = COOLDOWN * cooldownScale;
        cooldown = cooldownDuration;
        return true;
    }

    double cooldownRemaining() { return cooldown; }
    void refresh() { cooldown = 0; }
    double cooldownProgress() {
        return cooldown <= 1e-9 ? 1 : Math.clamp(1 - cooldown / cooldownDuration, 0, 1);
    }

    boolean active() { return elapsed < DURATION; }
    boolean immuneToDirectHit() { return elapsed < 0.16; }
    double directionX() { return dx; }
    double directionY() { return dy; }
    double progress() { return elapsed / DURATION; }
    void stopAtWall() { elapsed = DURATION; }
    boolean frozen() { return freezeRemaining > 1e-9; }
    double freezeRemaining() { return freezeRemaining; }
    void freeze(double seconds) {
        if (!Double.isFinite(seconds) || seconds <= 0) return;
        freezeRemaining = Math.max(freezeRemaining, seconds);
        elapsed = DURATION;
    }
    void thaw() { freezeRemaining = 0; }

    double advance(double seconds) {
        if (!Double.isFinite(seconds) || seconds <= 0) return 0;
        freezeRemaining = Math.max(0, freezeRemaining - seconds);
        cooldown = Math.max(0, cooldown - seconds);
        double before = 1 - progress();
        elapsed = Math.min(DURATION, elapsed + seconds);
        double after = 1 - progress();
        return distance * (before * before - after * after);
    }
}
