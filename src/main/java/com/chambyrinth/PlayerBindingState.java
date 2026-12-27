package com.chambyrinth;

/** Temporary root effect. It blocks player actions while leaving combat damage active. */
final class PlayerBindingState {
    private static final double RELEASE_GRACE = 1.5;
    private double untilNextBind;

    boolean active() { return remaining() > 1e-9; }
    double remaining() { return Math.max(0, untilNextBind - RELEASE_GRACE); }

    boolean bind(double duration) {
        if (untilNextBind > 1e-9 || !Double.isFinite(duration) || duration <= 0) return false;
        untilNextBind = duration + RELEASE_GRACE;
        return true;
    }

    void advance(double dt) {
        if (!Double.isFinite(dt) || dt <= 0) return;
        untilNextBind = Math.max(0, untilNextBind - dt);
    }

    void clear() { untilNextBind = 0; }
}
