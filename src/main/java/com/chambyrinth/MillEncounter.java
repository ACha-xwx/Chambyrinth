package com.chambyrinth;

import javafx.geometry.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Collections;

/** The mill's safety clutch is the same mechanism taught in the five-axle yard. */
final class MillEncounter {
    enum Step { WIND_UP, VOLLEY, SURGE_WARN, SURGE, SHOCK_WARN, SHOCKWAVE, MARK, IMPACT, STALLED, CLEARED }
    record Kernel(Point2D at, Point2D velocity, boolean heavy) {
        Kernel(Point2D at, Point2D velocity) { this(at, velocity, false); }
        int counter(boolean perfect) { return heavy ? (perfect ? 45 : 28) : (perfect ? 24 : 12); }
    }
    static final double MAX_HP = 750, LOOP2_MAX_HP = 1000, RADIUS = 49;
    static final double SURGE_HALF_WIDTH = 55, DUST_RADIUS = 44;
    static final Point2D SPOUT = new Point2D(0, -12);
    static final List<Point2D> BRAKES = List.of(new Point2D(-94, 40), new Point2D(94, 40));
    static final List<Point2D> SACKS = List.of(new Point2D(-118, -68), new Point2D(118, -68));
    private final List<Kernel> kernels = new ArrayList<>();
    private final List<Point2D> marks = new ArrayList<>();
    private final List<Point2D> sacks = new ArrayList<>();
    private final double[] dust = new double[SACKS.size()];
    private final double maxHp;
    private Step step = Step.WIND_UP;
    private Point2D aim = new Point2D(0, 1);
    private Point2D player = Point2D.ZERO;
    private double hp, remaining = 1.25, duration = remaining;
    private int brake;
    private boolean halfPhaseTriggered, dualBrake;
    private boolean opening = true, gateLocked, surgeHit, shockwaveHit;
    private Point2D energyOrb;
    private boolean energyOrbSpawned, energyOrbCollected;
    private int bursts;

    MillEncounter() { this(MAX_HP); }
    MillEncounter(double maxHp) { hp = this.maxHp = maxHp; }

    double hp() { return hp; }
    Step step() { return step; }
    Point2D aim() { return aim; }
    double remaining() { return remaining; }
    double duration() { return duration; }
    int brake() { return brake; }
    List<Kernel> kernels() { return Collections.unmodifiableList(kernels); }
    List<Point2D> marks() { return Collections.unmodifiableList(marks); }
    void clearKernels() { kernels.clear(); }
    void removeKernel(int index) { kernels.remove(index); }
    void updateKernel(int index, Kernel kernel) { kernels.set(index, kernel); }

    double maxHp() { return maxHp; }
    boolean dualBrake() { return dualBrake; }
    boolean halfPhaseTriggered() { return halfPhaseTriggered; }
    Point2D energyOrb() { return energyOrb; }
    boolean pollEnergyOrbCollected() {
        boolean collected = energyOrbCollected;
        energyOrbCollected = false;
        return collected;
    }
    List<Point2D> sacks() { return Collections.unmodifiableList(sacks); }
    double dust(int index) { return dust[index]; }
    void addKernel(Kernel kernel) { kernels.add(kernel); }

    boolean enraged() { return hp <= maxHp / 2; }
    boolean lit(int index) {
        return step == Step.MARK && index >= 0 && index < BRAKES.size() && (dualBrake || index == brake);
    }

    double damage(double amount) {
        if (gateLocked || !Double.isFinite(amount) || !(amount > 0) || hp == 0) return 0;
        double before = hp;
        hp = Math.max(0, hp - amount * (step == Step.STALLED ? 2 : 1));
        if (!halfPhaseTriggered && enraged()) {
            hp = maxHp / 2;
            halfPhaseTriggered = gateLocked = true;
            if (!energyOrbSpawned) {
                energyOrbSpawned = true;
                energyOrb = BossEnergyOrb.spawnPoint(player, 180, 64);
            }
            kernels.clear();
            mark();
        } else if (hp == 0) defeat();
        return before - hp;
    }

    void defeat() {
        hp = 0;
        energyOrb = null;
        kernels.clear();
        marks.clear();
        sacks.clear();
        java.util.Arrays.fill(dust, 0);
        dualBrake = gateLocked = false;
        step = Step.CLEARED;
    }

    private void begin(Step next, double seconds) {
        step = next;
        duration = remaining = seconds;
    }

    private void mark() {
        opening = false;
        marks.clear();
        marks.add(player);
        dualBrake = enraged();
        if (dualBrake) {
            var side = player.magnitude() > 1 ? new Point2D(-player.getY(), player.getX()).normalize() : new Point2D(1,0);
            marks.add(player.add(side.multiply(86)));
            marks.add(player.subtract(side.multiply(86)));
            sacks.clear();
            sacks.addAll(SACKS);
        }
        begin(Step.MARK, 1.45);
    }

    boolean stop(int index) {
        if (!lit(index)) return false;
        marks.clear();
        kernels.clear();
        dualBrake = gateLocked = false;
        begin(Step.STALLED, 2.35);
        return true;
    }

    boolean burstSack(int index) {
        if (!sacks.remove(SACKS.get(index))) return false;
        dust[index] = 4.5;
        return true;
    }

    // First intersection along this frame's flight, so fast kernels cannot tunnel through flour.
    double dustContact(Point2D from, Point2D delta, double dt) {
        double first = Double.POSITIVE_INFINITY;
        for (int i=0; i<dust.length; i++) {
            if (dust[i] <= 0) continue;
            var offset = from.subtract(SACKS.get(i));
            double outside = offset.dotProduct(offset) - DUST_RADIUS * DUST_RADIUS;
            if (outside <= 0) return 0;
            double approach = -offset.dotProduct(delta);
            double discriminant = approach * approach - delta.dotProduct(delta) * outside;
            if (approach > 0 && discriminant >= 0) {
                double entry = outside / (approach + Math.sqrt(discriminant));
                if (entry * dt <= dust[i]) first = Math.min(first, entry);
            }
        }
        return first;
    }

    double progress() { return 1 - remaining / duration; }
    double crest() { return -196 + 392 * progress(); }
    double shockRadius() { return 42 + 156 * progress(); }

    // Sweep the whole interval, including the final frame of each attack.
    boolean waveHits(Point2D feet, double dt) {
        if (step == Step.SURGE && !surgeHit) {
            double along = feet.dotProduct(aim);
            double across = feet.getX()*aim.getY() - feet.getY()*aim.getX();
            surgeHit = Math.abs(across) <= SURGE_HALF_WIDTH && along >= crest()-9
                    && along <= Math.min(196, crest()+392*dt/duration)+9;
            return surgeHit;
        }
        if (step == Step.SHOCKWAVE && !shockwaveHit) {
            double distance = feet.magnitude();
            shockwaveHit = distance >= shockRadius()-9 && distance <= Math.min(198, shockRadius()+156*dt/duration)+9;
            return shockwaveHit;
        }
        return false;
    }

    private void volley(boolean first) {
        int n = enraged() ? 3 : 2;
        double base = Math.atan2(aim.getY(), aim.getX());
        for (int i=-n; i<=n; i++) {
            double angle = base + i*.34 + (first || bursts == 0 ? 0 : .17);
            kernels.add(new Kernel(SPOUT, new Point2D(Math.cos(angle),Math.sin(angle)).multiply(155)));
        }
        if (first) kernels.add(new Kernel(SPOUT, aim.multiply(130), true));
        begin(Step.VOLLEY, bursts == 0 ? .92 : .48);
    }

    void advance(double dt, Point2D feet) {
        if (step == Step.CLEARED || !Double.isFinite(dt) || dt <= 0
                || feet == null || !Double.isFinite(feet.getX()) || !Double.isFinite(feet.getY())) return;
        player = feet;
        if (energyOrb != null) {
            energyOrb = BossEnergyOrb.stepPickup(energyOrb, feet, dt);
            if (energyOrb == null) energyOrbCollected = true;
        }
        for (int i=0; i<dust.length; i++) dust[i] = Math.max(0, dust[i]-dt);
        if (step == Step.WIND_UP && remaining > .45) {
            Point2D toward = feet.add(0, -10).subtract(SPOUT);
            if (toward.magnitude() > 1) aim = toward.normalize();
        }
        remaining -= dt;
        if (remaining > 1e-9) return;
        switch (step) {
            case WIND_UP -> {
                bursts = enraged() ? 2 : 1;
                volley(true);
            }
            case VOLLEY -> {
                if (bursts > 0) {
                    bursts--;
                    volley(false);
                } else if (opening) mark();
                else {
                    if (feet.magnitude() > 1) aim = feet.normalize();
                    surgeHit = false;
                    begin(Step.SURGE_WARN, .95);
                }
            }
            case SURGE_WARN -> begin(Step.SURGE, 1.1);
            case SURGE -> begin(Step.SHOCK_WARN, .85);
            case SHOCK_WARN -> {
                shockwaveHit = false;
                begin(Step.SHOCKWAVE, .92);
            }
            case SHOCKWAVE -> mark();
            case MARK -> {
                dualBrake = gateLocked = false;
                begin(Step.IMPACT, .32);
            }
            case IMPACT, STALLED -> {
                brake = 1 - brake;
                marks.clear();
                begin(Step.WIND_UP, enraged() ? .95 : 1.3);
            }
            case CLEARED -> { }
        }
    }
}
