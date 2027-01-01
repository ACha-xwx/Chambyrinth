package com.chambyrinth;

/** Stage numbers stay in 1..5 for maps and combat. Each loop has its own floor IDs and seeds. */
enum CampaignLoop {
    FIRST(1), SECOND(2);

    static final int LAST_STAGE = 5;
    static final double SECOND_LOOP_ENEMY_DAMAGE_MULTIPLIER = 1.5;
    static final double SECOND_LOOP_ENEMY_HEALTH_MULTIPLIER = 1.40;
    private final int number;

    double damageOverflowRetention() { return this == SECOND ? .75 : .50; }
    double enemyHealthMultiplier() { return this == SECOND ? SECOND_LOOP_ENEMY_HEALTH_MULTIPLIER : 1; }
    int scaleEnemyHealth(int base) { return (int)Math.ceil(base * enemyHealthMultiplier()); }
    double dealerBossHealth() { return this == SECOND ? DealerEncounter.LOOP2_MAX_HP : DealerEncounter.MAX_HP; }
    double millBossHealth() { return this == SECOND ? MillEncounter.LOOP2_MAX_HP : MillEncounter.MAX_HP; }
    int slimeBossHealth() {
        return this == SECOND ? SlimeEncounter.LOOP2_MAX_TOTAL_HEALTH : SlimeEncounter.MAX_TOTAL_HEALTH;
    }
    int shopFreeRefreshes() { return this == SECOND ? 1 : 0; }

    CampaignLoop(int number) { this.number = number; }

    int number() { return number; }

    String label(int stage) { return number + "-" + stage; }

    int floorId(int stage) { return (number - 1) * LAST_STAGE + stage; }

    long seed(long runSeed) { return runSeed + floorId(1) - 1; }

    boolean isOpening(int stage) { return this == FIRST && stage == 1; }

    double enemyDamageMultiplier() {
        return this == SECOND ? SECOND_LOOP_ENEMY_DAMAGE_MULTIPLIER : 1.0;
    }

    int scaleEnemyDamage(int baseDamage) {
        if (baseDamage <= 0) return 0;
        return (int) Math.ceil(baseDamage * enemyDamageMultiplier());
    }

    boolean canRepeat(int stage, boolean bossDefeated) {
        return this == FIRST && stage == LAST_STAGE && bossDefeated;
    }

    static boolean workshopBefore(int stage) { return stage == 4 || stage == LAST_STAGE; }

    String destinationAfter(int stage) {
        if (stage == LAST_STAGE) return "草坪结算";
        return workshopBefore(stage + 1) ? "独立改枪层" : "草坪 " + label(stage + 1);
    }

    String settlementTitle(boolean won) {
        if (!won) return "本局结束";
        return this == SECOND ? "二周目通关" : "草坪通关";
    }
}
