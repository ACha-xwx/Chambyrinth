package com.chambyrinth;

import javafx.geometry.Point2D;

/** Heavy straight-line cannon orb supporting perfect-parry instakill and tennis rallies. */
final class CannonOrb {
    enum Stage {
        INITIAL,
        PARRIED_NORMAL,
        SMASHED_BACK,
        OVERLOAD
    }

    static final double INITIAL_SPEED = 360;
    static final double PARRIED_NORMAL_SPEED = 460;
    static final double SMASHED_BACK_SPEED = 520;
    static final double OVERLOAD_SPEED = 660;
    static final int BASE_DAMAGE = 2;
    static final double RETURN_HOLD_SECONDS = .12;
    static final double PERFECT_BLAST_RADIUS = 72;
    static final double PERFECT_BLAST_DAMAGE = 6;
    static final double SUPER_BLAST_RADIUS = 136;
    static final double SUPER_BLAST_DAMAGE = 12;
    static final int SUPER_ENERGY_DROPS = 5;
    static final int SUPER_ENERGY_PER_DROP = 6;
    static final double HIT_PADDING = 4;

    private static final double PARRIED_TURN_RATE = Math.toRadians(320);
    private static final double OVERLOAD_TURN_RATE = Math.toRadians(620);

    final int baseDamage;
    Point2D position;
    double angle;
    double life = 3.2;
    Stage stage = Stage.INITIAL;
    int rallyCount;
    boolean superOverload;
    double returnHold;

    CannonOrb(Point2D start, Point2D direction, int baseDamage) {
        this.position = start;
        Point2D dir = direction != null && direction.magnitude() > 1e-9 ? direction.normalize() : new Point2D(1, 0);
        this.angle = Math.atan2(dir.getY(), dir.getX());
        this.baseDamage = baseDamage;
    }

    boolean hostileToPlayer() {
        return stage == Stage.INITIAL || stage == Stage.SMASHED_BACK;
    }

    boolean friendlyToPlayer() {
        return stage == Stage.PARRIED_NORMAL || stage == Stage.OVERLOAD;
    }

    boolean waitingAtFlower() {
        return returnHold > 0;
    }

    double speed() {
        return switch (stage) {
            case INITIAL -> INITIAL_SPEED;
            case PARRIED_NORMAL -> PARRIED_NORMAL_SPEED;
            case SMASHED_BACK -> SMASHED_BACK_SPEED;
            case OVERLOAD -> OVERLOAD_SPEED;
        };
    }

    int playerDamage() {
        return stage == Stage.SMASHED_BACK ? baseDamage + 1 : baseDamage;
    }

    double blastRadius() {
        return superOverload ? SUPER_BLAST_RADIUS : PERFECT_BLAST_RADIUS;
    }

    double blastDamage() {
        return superOverload ? SUPER_BLAST_DAMAGE : PERFECT_BLAST_DAMAGE;
    }

    int spriteIndex() {
        return stage.ordinal();
    }

    boolean canReflect(boolean perfect) {
        return stage == Stage.INITIAL || (stage == Stage.SMASHED_BACK && perfect);
    }

    void parry(boolean perfect, Point2D fallbackDirection, Point2D ownerCenter) {
        if (!canReflect(perfect)) return;
        rallyCount++;
        if (stage == Stage.SMASHED_BACK) {
            superOverload = true;
            stage = Stage.OVERLOAD;
        } else if (perfect) {
            superOverload = false;
            stage = Stage.OVERLOAD;
        } else {
            superOverload = false;
            stage = Stage.PARRIED_NORMAL;
        }
        Point2D aim = ownerCenter != null && ownerCenter.distance(position) > 1e-6
                ? ownerCenter.subtract(position)
                : fallbackDirection;
        if (aim != null && aim.magnitude() > 1e-9) {
            angle = Math.atan2(aim.getY(), aim.getX());
        }
        returnHold = 0;
        life = 2.6;
    }

    boolean canBeSmashedBack(GrassEnemy target, GrassEnemy owner) {
        return stage == Stage.PARRIED_NORMAL && target == owner
                && target != null && target.isThornCannon() && target.hp > 0;
    }

    void catchForSmashBack(Point2D muzzle, Point2D playerChest) {
        position = muzzle;
        stage = Stage.SMASHED_BACK;
        returnHold = RETURN_HOLD_SECONDS;
        life = 3.2;
        if (playerChest != null && playerChest.distance(position) > 1e-6) {
            Point2D aim = playerChest.subtract(position);
            angle = Math.atan2(aim.getY(), aim.getX());
        }
    }

    /** Advances the brief catch-and-smash windup; returns true on the exact frame the red orb launches. */
    boolean advanceReturnHold(double dt, Point2D muzzle, Point2D playerChest) {
        if (returnHold <= 0) return false;
        position = muzzle;
        if (playerChest != null && playerChest.distance(position) > 1e-6) {
            Point2D aim = playerChest.subtract(position);
            angle = Math.atan2(aim.getY(), aim.getX());
        }
        returnHold = Math.max(0, returnHold - dt);
        return returnHold <= 1e-9;
    }

    Point2D step(double dt, Point2D ownerCenter) {
        if (waitingAtFlower()) return Point2D.ZERO;
        if (friendlyToPlayer() && ownerCenter != null && ownerCenter.distance(position) > 1e-6) {
            double desired = Math.atan2(ownerCenter.getY() - position.getY(), ownerCenter.getX() - position.getX());
            double delta = Math.atan2(Math.sin(desired - angle), Math.cos(desired - angle));
            double turn = stage == Stage.OVERLOAD ? OVERLOAD_TURN_RATE : PARRIED_TURN_RATE;
            angle += Math.clamp(delta, -turn * dt, turn * dt);
        }
        life -= dt;
        double distance = speed() * dt;
        return new Point2D(Math.cos(angle) * distance, Math.sin(angle) * distance);
    }
}
