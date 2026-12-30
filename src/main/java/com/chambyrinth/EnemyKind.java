package com.chambyrinth;

enum EnemyKind {
    RED_BUD("Plant1", 37, 158, .55, 1.35, 65),
    BLUE_BUD("Plant2", 42, 172, .65, 1.50, 85),
    VIOLET_BUD("Plant3", 38, 184, .72, 1.65, 105),
    THORN_CANNON("plant6", 34, 210, .70, 1.85, 0),
    SCOUT("orc1", 138, 34, .20, .37, 0),
    AXEMAN("orc2", 111, 41, .30, .51, 0),
    GUARD("orc3", 124, 37, .25, .44, 0),
    SCAVENGER("slime4", 125, 0, 0, 0, 0),
    BOAR("orc6", 78, 58, .20, .44, 0),
    SHIELD_ORC("orc7", 62, 34, .20, .37, 0),
    MOLE_GOBLIN("mole1", 92, 34, .28, .44, 0);

    final String sheet;
    final double speed, reach, windup, recovery, turnRate;
    EnemyKind(String sheet, double speed, double reach, double windup, double recovery, double turnRate) {
        this.sheet = sheet;
        this.speed = speed;
        this.reach = reach;
        this.windup = windup;
        this.recovery = recovery;
        this.turnRate = Math.toRadians(turnRate);
    }
    boolean ranged() { return turnRate > 0 || this == THORN_CANNON; }
    boolean hasRangedAttack() { return ranged() || this == AXEMAN; }
    double attackRange() { return this == AXEMAN ? RED_BUD.reach : this == SCAVENGER ? 0 : this == BOAR ? 260 : reach; }
    double meleeAttackRange() { return this == SCAVENGER ? 0 : this == BOAR ? 22 : (ranged() ? AXEMAN.reach : reach) + 5; }
    double attackWindup(boolean rangedAttack) {
        if (rangedAttack) return this == AXEMAN ? RED_BUD.windup : windup;
        return switch (this) {
            case RED_BUD -> .35;
            case BLUE_BUD, VIOLET_BUD -> .30;
            case THORN_CANNON -> .32;
            default -> windup;
        };
    }
    boolean leavesPoisonTrap() { return this == VIOLET_BUD; }
    boolean freezesRangedAttack() { return this == BLUE_BUD; }
    int volley() {
        return switch (this) { case RED_BUD -> 2; case BLUE_BUD -> 3; case VIOLET_BUD -> 4;
            case THORN_CANNON -> 1; default -> 0; };
    }
    int hp(boolean elite) {
        if (this == SCAVENGER) return 6;
        if (this == MOLE_GOBLIN) return 8;
        int base = this == BOAR ? 24 : this == SHIELD_ORC ? 16 : 12;
        return elite ? base * 2 : base;
    }
    int damage(boolean elite) { return this == SCAVENGER ? 0 : this == MOLE_GOBLIN ? 1 : elite ? 2 : 1; }
}
