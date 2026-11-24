package com.chambyrinth;

/** Player immobilization and alternating-key escape for blue-bud seed hits. */
final class IceFreezeState {
    static final double DURATION = 3;
    static final double MINIMUM_DURATION = 1;
    private static final double MAX_TAP_GAP = .30;
    private static final int TAPS_FOR_FAST_THAW = 6;

    private double elapsed;
    private double lastTapAt = Double.NEGATIVE_INFINITY;
    private int lastDirection;
    private int alternatingTaps;
    private boolean active;

    boolean active() { return active; }
    double remaining() { return active ? DURATION - elapsed : 0; }

    void freeze() {
        if (active) return;
        active = true;
        elapsed = 0;
        lastTapAt = Double.NEGATIVE_INFINITY;
        lastDirection = 0;
        alternatingTaps = 0;
    }

    void clear() {
        active = false;
        elapsed = 0;
        lastTapAt = Double.NEGATIVE_INFINITY;
        lastDirection = 0;
        alternatingTaps = 0;
    }

    void pressHorizontal(int direction) {
        if (!active || direction == 0) return;
        if (elapsed - lastTapAt > MAX_TAP_GAP || direction == lastDirection) {
            alternatingTaps = 1;
        } else {
            alternatingTaps++;
        }
        lastDirection = direction;
        lastTapAt = elapsed;
    }

    void advance(double dt) {
        if (!active) return;
        elapsed = Math.min(DURATION, elapsed + dt);
        boolean rapidEscape = alternatingTaps >= TAPS_FOR_FAST_THAW
                && elapsed - lastTapAt <= MAX_TAP_GAP;
        if (elapsed + 1e-9 >= DURATION
                || rapidEscape && elapsed + 1e-9 >= MINIMUM_DURATION) active = false;
    }
}
