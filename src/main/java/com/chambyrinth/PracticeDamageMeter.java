package com.chambyrinth;

import java.util.ArrayDeque;
import java.util.Deque;

final class PracticeDamageMeter {
    private static final double WINDOW_SECONDS = 1.0;
    private record Hit(double time, double damage) { }

    private final Deque<Hit> hits = new ArrayDeque<>();
    private double time;
    private double total;
    private double recent;

    void hit(double damage) {
        if (damage <= 0) return;
        total += damage;
        recent += damage;
        hits.addLast(new Hit(time, damage));
    }

    void advance(double dt) {
        time += Math.max(0, dt);
        while (!hits.isEmpty() && time - hits.getFirst().time() >= WINDOW_SECONDS) {
            recent -= hits.removeFirst().damage();
        }
        if (recent < 1e-9) recent = 0;
    }

    double dps() { return recent / WINDOW_SECONDS; }
    double total() { return total; }
}
