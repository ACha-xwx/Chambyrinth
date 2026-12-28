package com.chambyrinth;

import javafx.geometry.Point2D;
import java.util.ArrayList;
import java.util.List;

/** The mill's safety clutch is the same mechanism taught in the five-axle yard. */
final class MillEncounter {
    enum Step { WIND_UP, VOLLEY, MARK, IMPACT, STALLED, CLEARED }
    record Kernel(Point2D at, Point2D velocity) {}
    static final double MAX_HP = 240, RADIUS = 49;
    static final Point2D SPOUT = new Point2D(0, -12);
    static final List<Point2D> BRAKES = List.of(new Point2D(-94, 40), new Point2D(94, 40));
    final List<Kernel> kernels = new ArrayList<>();
    final List<Point2D> marks = new ArrayList<>();
    Step step = Step.WIND_UP;
    Point2D aim = new Point2D(0, 1);
    double hp = MAX_HP, remaining = 1.25, duration = remaining;
    int brake;
    private int bursts;

    boolean enraged() { return hp <= MAX_HP / 2; }
    double damage(double amount) {
        double actual = Math.min(hp, amount * (step == Step.STALLED ? 2 : 1));
        hp -= actual;
        if (hp == 0) {
            kernels.clear();
            marks.clear();
            step = Step.CLEARED;
        }
        return actual;
    }

    private void begin(Step next, double seconds) {
        step = next;
        duration = remaining = seconds;
    }

    boolean stop(int index) {
        if (step != Step.MARK || index != brake) return false;
        marks.clear();
        kernels.clear();
        begin(Step.STALLED, 2.35);
        return true;
    }

    /** Targets lock before the warning, never following the player during the wind-up. */
    void advance(double dt, Point2D feet) {
        if (step == Step.CLEARED) return;
        if (step == Step.WIND_UP && remaining > .45) {
            Point2D toward = feet.add(0, -10).subtract(SPOUT);
            if (toward.magnitude() > 1) aim = toward.normalize();
        }
        remaining -= dt;
        if (remaining > 0) return;
        switch (step) {
            case WIND_UP, VOLLEY -> {
                boolean first = step == Step.WIND_UP;
                if (first) bursts = enraged() ? 3 : 2;
                if (bursts-- > 0) {
                    double base = Math.atan2(aim.getY(), aim.getX());
                    int n = enraged() ? 3 : 2;
                    for (int i = -n; i <= n; i++) {
                        double angle = base + i * .34 + (first || bursts == 0 ? 0 : .17);
                        kernels.add(new Kernel(SPOUT, new Point2D(Math.cos(angle), Math.sin(angle)).multiply(145)));
                    }
                    begin(Step.VOLLEY, bursts == 0 ? .92 : .48);
                } else {
                    marks.add(feet);
                    if (enraged()) {
                        var side = feet.magnitude() > 1 ? new Point2D(-feet.getY(), feet.getX()).normalize() : new Point2D(1,0);
                        marks.add(feet.add(side.multiply(86)));
                        marks.add(feet.subtract(side.multiply(86)));
                    }
                    begin(Step.MARK, 1.45);
                }
            }
            case MARK -> begin(Step.IMPACT, .32);
            case IMPACT, STALLED -> {
                brake = 1 - brake;
                marks.clear();
                begin(Step.WIND_UP, enraged() ? .95 : 1.3);
            }
            case CLEARED -> { }
        }
    }
}
