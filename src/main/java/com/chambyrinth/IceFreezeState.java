package com.chambyrinth;

/** Player immobilization and alternating-key escape for blue-bud seed hits. */
final class IceFreezeState {
    static final double DURATION = 3;
    static final double MINIMUM_DURATION = 1;
    static final double THAW_GRACE = 1.2;
    private static final double MAX_TAP_GAP = .30;
    private static final int TAPS_FOR_FAST_THAW = 6;

    private double elapsed;
    private double thawGrace;
    private double lastTapAt = Double.NEGATIVE_INFINITY;
    private int lastDirection;
    private int alternatingTaps;
    private boolean active;

    boolean active() { return active; }
    double remaining() { return active ? DURATION - elapsed : 0; }

    boolean freeze() {
        if (active || thawGrace > 0) return false;
        active = true;
        elapsed = 0;
        lastTapAt = Double.NEGATIVE_INFINITY;
        lastDirection = 0;
        alternatingTaps = 0;
        return true;
    }

    void clear() {
        active = false;
        thawGrace = 0;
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
        if (!Double.isFinite(dt) || dt <= 0) return;
        if (!active) {
            thawGrace = Math.max(0, thawGrace - dt);
            return;
        }
        elapsed = Math.min(DURATION, elapsed + dt);
        boolean rapidEscape = alternatingTaps >= TAPS_FOR_FAST_THAW
                && elapsed - lastTapAt <= MAX_TAP_GAP;
        if (elapsed + 1e-9 >= DURATION
                || rapidEscape && elapsed + 1e-9 >= MINIMUM_DURATION) {
            active = false;
            thawGrace = THAW_GRACE;
        }
    }
}
