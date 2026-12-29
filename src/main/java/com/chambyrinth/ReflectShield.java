package com.chambyrinth;

import javafx.geometry.Point2D;
import java.util.HashMap;
import java.util.Map;

final class ReflectShield {
    enum Interception {
        MISS, ABSORBED, PARRIED, PERFECT
    }

    record ContactResult(Interception type, double energyRestored, int combo, Object attacker) {
        ContactResult(Interception type, double energyRestored, int combo) {
            this(type, energyRestored, combo, null);
        }
        ContactResult from(Object owner) { return new ContactResult(type, energyRestored, combo, owner); }
        private static final ContactResult MISS = new ContactResult(Interception.MISS, 0, 0);
        private static final ContactResult ABSORBED = new ContactResult(Interception.ABSORBED, 0, 0);

        boolean reflected() { return type == Interception.PARRIED || type == Interception.PERFECT; }
        boolean perfect() { return type == Interception.PERFECT; }
    }

    static final double PARRY_WINDOW = .15, PERFECT_WINDOW = .07;
    static final double WALK_MULTIPLIER = .68;
    static final double MAX_CHARGE = 100, RAISE_COST = 18, HOLD_DRAIN_PER_SECOND = 45, BLOCK_COST = 12;
    static final double RELEASE_COOLDOWN = .25, REGEN_DELAY = 2.2, REGEN_PER_SECOND = 25, BREAK_COOLDOWN = 7;
    static final double PERFECT_CHARGE = 20, PARRY_CHARGE = 10;
    static final int PARRY_ENERGY = 5, PERFECT_ENERGY = 20;
    static final int ROOM_PARRY_ENERGY_LIMIT = 60;
    static final double RADIUS = 26, THICKNESS = 4, INNER_RADIUS = RADIUS - THICKNESS;
    private static final double CONTACT_EPSILON = 1e-9;
    private final WeaponState weapons;
    private final Map<RunEconomy.RoomKey, Double> roomParryEnergy = new HashMap<>();
    private RunEconomy.RoomKey room = new RunEconomy.RoomKey(0, -1);
    private final Runnable onBreak, onReady;
    private boolean raised, parried;
    private double charge = MAX_CHARGE, paidRaiseCost, releaseCooldown, regenDelay, breakCooldown;
    private int parryStreak, perfectStreak;
    private double heldTime;
    Point2D direction = new Point2D(1,0);
    double halfAngle = 60;

    ReflectShield() { this(new WeaponState()); }
    ReflectShield(WeaponState weapons) { this(weapons, () -> {}, () -> {}); }
    ReflectShield(WeaponState weapons, Runnable onBreak, Runnable onReady) {
        this.weapons = weapons;
        this.onBreak = onBreak;
        this.onReady = onReady;
    }

    void reset() {
        raised = parried = false;
        charge = MAX_CHARGE;
        heldTime = paidRaiseCost = releaseCooldown = regenDelay = breakCooldown = 0;
        breakStreak();
    }

    static double returnedDamage(double incoming) { return incoming; }

    void lowerForPractice() {
        reset();
        charge = 8;
        regenDelay = REGEN_DELAY;
    }

    void enterRoom(int stage, int roomId) {
        room = new RunEconomy.RoomKey(stage, roomId);
        breakStreak();
    }

    void breakStreak() {
        parryStreak = 0;
        perfectStreak = 0;
    }

    double normalParryEnergyRemaining() {
        return ROOM_PARRY_ENERGY_LIMIT - roomParryEnergy.getOrDefault(room, 0.0);
    }

    boolean start(Point2D aim, boolean dashing) {
        if (raised || mirror() || dashing || broken() || releaseCooldown > 0 || charge <= 0
                || aim == null || !Double.isFinite(aim.magnitude())) return false;
        aimAt(aim);
        paidRaiseCost = Math.min(charge, RAISE_COST);
        charge -= paidRaiseCost;
        parried = false;
        regenDelay = REGEN_DELAY;
        heldTime = 0;
        raised = true;
        return true;
    }

    void aimAt(Point2D aim) {
        if (aim != null && Double.isFinite(aim.magnitude()) && aim.magnitude() > .001) direction = aim.normalize();
    }

    boolean mirror() { return weapons.slot.active(BattleSlot.Result.MIRROR); }
    boolean raised() { return raised && !mirror(); }
    Point2D returnDirection(Point2D incoming) {
        return mirror() ? incoming.normalize().multiply(-1) : direction;
    }
    boolean parryWindowExpired() { return raised() && heldTime > PARRY_WINDOW + CONTACT_EPSILON; }
    double chargeFraction() { return charge / MAX_CHARGE; }
    double holdRemaining() { return charge / HOLD_DRAIN_PER_SECOND; }
    boolean broken() { return breakCooldown > 0; }
    double breakRemaining() { return breakCooldown; }
    double meterFraction() { return broken() ? 1 - breakCooldown / BREAK_COOLDOWN : chargeFraction(); }
    boolean recovering() { return !raised && !broken() && charge < MAX_CHARGE && regenDelay == 0; }
    boolean releasing() { return releaseCooldown > 0; }

    void release() {
        if (!raised) return;
        if (charge <= CONTACT_EPSILON) {
            breakShield();
            return;
        }
        raised = false;
        releaseCooldown = parried ? 0 : RELEASE_COOLDOWN;
        regenDelay = REGEN_DELAY;
    }

    void breakForPractice() { breakShield(); }

    private void breakShield() {
        raised = false;
        charge = releaseCooldown = regenDelay = 0;
        breakCooldown = BREAK_COOLDOWN;
        breakStreak();
        onBreak.run();
    }

    void advance(double dt) {
        if (!Double.isFinite(dt) || dt <= 0) return;
        if (broken()) {
            breakCooldown = Math.max(0, breakCooldown - dt);
            if (breakCooldown <= CONTACT_EPSILON) {
                breakCooldown = 0;
                charge = MAX_CHARGE;
                onReady.run();
            }
        } else if (raised) {
            if (mirror()) return;
            heldTime += dt;
            charge = Math.max(0, charge - dt * HOLD_DRAIN_PER_SECOND);
            // Every raise keeps the full parry window even if the hold drain empties it.
            if (charge <= CONTACT_EPSILON && parryWindowExpired()) breakShield();
        } else {
            releaseCooldown = releaseCooldown <= dt + CONTACT_EPSILON ? 0 : releaseCooldown - dt;
            double regenTime = Math.max(0, dt - regenDelay);
            regenDelay = Math.max(0, regenDelay - dt);
            charge = Math.min(MAX_CHARGE, charge + regenTime * REGEN_PER_SECOND);
        }
    }

    private void rewardParry(double bonus) {
        if (!parried) charge += paidRaiseCost;
        parried = true;
        charge = Math.min(MAX_CHARGE, charge + bonus);
    }

    ContactResult intercept(double timeToContact, boolean canAbsorb) {
        if (!Double.isFinite(timeToContact) || timeToContact < 0) return ContactResult.MISS;
        double age = heldTime + timeToContact;
        boolean inParryWindow = age <= PARRY_WINDOW + CONTACT_EPSILON;
        boolean expires = !inParryWindow && timeToContact >= holdRemaining() - CONTACT_EPSILON;
        if (!mirror() && (!raised || expires)) {
            breakStreak();
            return ContactResult.MISS;
        }
        if (mirror() || age < PERFECT_WINDOW - CONTACT_EPSILON) {
            if (!mirror()) rewardParry(PERFECT_CHARGE);
            parryStreak++;
            return new ContactResult(Interception.PERFECT, weapons.restore(PERFECT_ENERGY), ++perfectStreak);
        }
        if (inParryWindow) {
            rewardParry(PARRY_CHARGE);
            double restored = weapons.restore(Math.min(PARRY_ENERGY, normalParryEnergyRemaining()));
            if (restored > 0) roomParryEnergy.merge(room, restored, Double::sum);
            perfectStreak = 0;
            return new ContactResult(Interception.PARRIED, restored, ++parryStreak);
        }
        breakStreak();
        if (!canAbsorb) return ContactResult.MISS;
        charge -= BLOCK_COST;
        if (charge <= CONTACT_EPSILON) breakShield();
        return ContactResult.ABSORBED;
    }

    /** First entry into the shield band along an inward-moving projectile's displacement. */
    double contact(Point2D fromCenter, Point2D step) {
        if ((!raised() && !mirror()) || !Double.isFinite(fromCenter.magnitude()) || !Double.isFinite(step.magnitude()))
            return Double.POSITIVE_INFINITY;
        double startRadiusSquared = fromCenter.dotProduct(fromCenter);
        double radialStep = fromCenter.dotProduct(step);
        double innerRadiusSquared = INNER_RADIUS * INNER_RADIUS;
        if (startRadiusSquared < innerRadiusSquared - CONTACT_EPSILON || radialStep >= 0)
            return Double.POSITIVE_INFINITY;

        double outside = startRadiusSquared - RADIUS * RADIUS;
        double discriminant = radialStep * radialStep - step.dotProduct(step) * outside;
        if (discriminant <= 0) return Double.POSITIVE_INFINITY;
        // Keep an entry before this frame negative so a shield raised over a projectile cannot catch it.
        double entry = outside / (Math.sqrt(discriminant) - radialStep);
        if (entry > 1 + CONTACT_EPSILON) return Double.POSITIVE_INFINITY;
        double exit = 1;
        if (!mirror() && halfAngle < 180) {
            double angle = Math.toRadians(halfAngle);
            Point2D forward = direction.multiply(Math.sin(angle));
            Point2D side = new Point2D(-direction.getY(), direction.getX()).multiply(Math.cos(angle));
            for (Point2D normal : new Point2D[]{forward.add(side), forward.subtract(side)}) {
                double start = normal.dotProduct(fromCenter);
                double delta = normal.dotProduct(step);
                if (delta > CONTACT_EPSILON) entry = Math.max(entry, -start / delta);
                else if (delta < -CONTACT_EPSILON) exit = Math.min(exit, -start / delta);
                else if (start < -CONTACT_EPSILON) return Double.POSITIVE_INFINITY;
            }
        }
        if (entry < -CONTACT_EPSILON || entry > exit + CONTACT_EPSILON) return Double.POSITIVE_INFINITY;

        entry = Math.clamp(entry, 0, 1);
        Point2D impact = fromCenter.add(step.multiply(entry));
        if (impact.dotProduct(impact) < innerRadiusSquared - CONTACT_EPSILON || impact.dotProduct(step) >= 0)
            return Double.POSITIVE_INFINITY;
        return entry;
    }

    record Credit(RunEconomy.RoomKey key, double energy) {}
    record State(RunEconomy.RoomKey room, java.util.List<Credit> roomParryEnergy, double charge,
                 double releaseCooldown, double regenDelay, double breakCooldown) {}

    State save() {
        return new State(room, roomParryEnergy.entrySet().stream()
                .map(e -> new Credit(e.getKey(), e.getValue())).toList(),
                charge, releaseCooldown, regenDelay, breakCooldown);
    }

    void restore(State state) {
        room = state.room;
        roomParryEnergy.clear();
        state.roomParryEnergy.forEach(c -> roomParryEnergy.put(c.key, c.energy));
        charge = state.charge;
        releaseCooldown = state.releaseCooldown;
        regenDelay = state.regenDelay;
        breakCooldown = state.breakCooldown;
    }
}
