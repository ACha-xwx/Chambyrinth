package com.chambyrinth;

/** Timing and reward rules for a disguised chest's tell and preemptive reveal. */
final class MimicRevealState {
    static final double TELL_PERIOD = 4.0;
    static final double STUN_DURATION = 1.5;
    static final double EXPOSED_DAMAGE_MULTIPLIER = 1.5;
    private static final double TELL_HALF_STEP = .06;
    private static final double TELL_WINDOW = TELL_HALF_STEP * 2;

    private double tellClock;
    private double stunRemaining;
    private boolean preemptive;

    void advance(double dt) {
        if (!Double.isFinite(dt) || dt <= 0) return;
        tellClock = (tellClock + dt) % TELL_PERIOD;
        stunRemaining = Math.max(0, stunRemaining - dt);
    }

    double trembleOffset() {
        if (tellClock >= TELL_WINDOW) return 0;
        return tellClock < TELL_HALF_STEP ? 1 : -1;
    }

    void revealByShot() {
        preemptive = true;
        stunRemaining = STUN_DURATION;
    }

    boolean preemptive() { return preemptive; }
    boolean stunned() { return stunRemaining > 0; }
    double damageMultiplier() { return stunned() ? EXPOSED_DAMAGE_MULTIPLIER : 1; }
    int rewardCoins(int ordinaryCoins) { return preemptive ? ordinaryCoins * 2 : ordinaryCoins; }
}
