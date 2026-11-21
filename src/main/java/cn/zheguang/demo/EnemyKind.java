package cn.zheguang.demo;

enum EnemyKind {
    RED_BUD("Plant1", 37, 158, .55, 1.35, 65),
    BLUE_BUD("Plant2", 42, 172, .65, 1.50, 85),
    VIOLET_BUD("Plant3", 38, 184, .72, 1.65, 105),
    SCOUT("orc1", 138, 34, .20, .37, 0),
    AXEMAN("orc2", 111, 41, .30, .51, 0),
    GUARD("orc3", 124, 37, .25, .44, 0);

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
    boolean ranged() { return turnRate > 0; }
    int volley() {
        return switch (this) { case RED_BUD -> 2; case BLUE_BUD -> 3; case VIOLET_BUD -> 4;
            default -> 0; };
    }
    int hp(boolean elite) { return elite ? 24 : 12; }
    int damage(boolean elite) { return elite ? 2 : 1; }
}
