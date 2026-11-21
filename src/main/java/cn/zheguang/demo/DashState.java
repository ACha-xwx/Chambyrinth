package cn.zheguang.demo;

/** Distance and timers use world pixels and seconds of active gameplay. */
final class DashState {
    static final double DURATION = 0.40;
    static final double COOLDOWN = 1.20;
    static final double DISTANCE = 80;
    private double elapsed = DURATION;
    private double cooldown;
    private double dx, dy, distance=DISTANCE;

    boolean start(double x,double y) {return start(x,y,1,1);}
    boolean start(double x, double y,double distanceScale,double cooldownScale) {
        double length = Math.hypot(x, y);
        if (cooldown > 1e-9 || length < 1e-9) return false;
        dx = x / length;
        dy = y / length;
        elapsed = 0;
        distance=DISTANCE*distanceScale;
        cooldown = COOLDOWN*cooldownScale;
        return true;
    }

    boolean active() { return elapsed < DURATION; }
    boolean immuneToDirectHit() { return elapsed < 0.16; }
    double directionX() { return dx; }
    double directionY() { return dy; }
    double progress() { return elapsed / DURATION; }
    void stopAtWall() { elapsed = DURATION; }

    double advance(double seconds) {
        cooldown = Math.max(0, cooldown - seconds);
        double before = 1 - progress();
        elapsed = Math.min(DURATION, elapsed + seconds);
        double after = 1 - progress();
        return distance * (before * before - after * after);
    }
}
