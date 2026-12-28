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
    static final double WALK_MULTIPLIER = .4;
    static final int ENERGY_PER_SECOND = 8, PARRY_ENERGY = 5, PERFECT_ENERGY = 20;
    static final int ROOM_PARRY_ENERGY_LIMIT = 60;
    static final double RADIUS = 26, THICKNESS = 4, INNER_RADIUS = RADIUS - THICKNESS;
    private static final double CONTACT_EPSILON = 1e-9;
    private final WeaponState weapons;
    private final Map<RunEconomy.RoomKey, Double> roomParryEnergy = new HashMap<>();
    private RunEconomy.RoomKey room = new RunEconomy.RoomKey(0, -1);
    private boolean raised;
    private int parryStreak, perfectStreak;
    private double heldTime;
    Point2D direction = new Point2D(1,0);
    double halfAngle = 60;

    ReflectShield() { this(new WeaponState()); }
    ReflectShield(WeaponState weapons) { this.weapons = weapons; }

    static double returnedDamage(double incoming) { return incoming; }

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
        if (raised || mirror() || dashing || !weapons.hasEnergy()
                || aim == null || !Double.isFinite(aim.magnitude())) return false;
        aimAt(aim);
        heldTime = 0;
        raised = true;
        return true;
    }

    void aimAt(Point2D aim) {
        if (aim != null && Double.isFinite(aim.magnitude()) && aim.magnitude() > .001) direction = aim.normalize();
    }

    boolean mirror() { return weapons.slot.active(BattleSlot.Result.MIRROR); }
    boolean raised() { return raised && !mirror() && weapons.hasEnergy(); }
    Point2D returnDirection(Point2D incoming) {
        return mirror() ? incoming.normalize().multiply(-1) : direction;
    }
    boolean parryWindowExpired() { return raised() && heldTime > PARRY_WINDOW; }
    double holdRemaining() { return weapons.shieldEnergy() / ENERGY_PER_SECOND; }
    double energyFraction() { return weapons.shieldEnergy() / weapons.capacity(); }

    void release() {
        raised = false;
    }

    void lowerIfDepleted() {
        if (!weapons.hasEnergy()) raised = false;
    }

    void advance(double dt) {
        if (!Double.isFinite(dt) || dt <= 0) return;
        lowerIfDepleted();
        if (!raised || mirror()) return;
        heldTime += dt;
        weapons.drainShield(dt * ENERGY_PER_SECOND);
        lowerIfDepleted();
    }

    ContactResult intercept(double timeToContact, boolean canAbsorb) {
        if (!Double.isFinite(timeToContact) || timeToContact < 0) return ContactResult.MISS;
        double age = heldTime + timeToContact;
        if (!mirror() && (!raised() || timeToContact >= holdRemaining() - CONTACT_EPSILON)) {
            breakStreak();
            return ContactResult.MISS;
        }
        if (mirror() || age < PERFECT_WINDOW - 1e-9) {
            parryStreak++;
            return new ContactResult(Interception.PERFECT, weapons.restore(PERFECT_ENERGY), ++perfectStreak);
        }
        if (age < PARRY_WINDOW - 1e-9) {
            double restored = weapons.restore(Math.min(PARRY_ENERGY, normalParryEnergyRemaining()));
            if (restored > 0) roomParryEnergy.merge(room, restored, Double::sum);
            perfectStreak = 0;
            return new ContactResult(Interception.PARRIED, restored, ++parryStreak);
        }
        breakStreak();
        return canAbsorb ? ContactResult.ABSORBED : ContactResult.MISS;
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
}
