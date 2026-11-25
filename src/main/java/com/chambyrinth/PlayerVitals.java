package com.chambyrinth;

final class PlayerVitals {
    int health = 6, shield = 6, maxHealth=6,maxShield=6,coins;
    double poison=-1,regenDelay=5;
    static final int POISON_SECONDS = 3;
    private int poisonTicksLeft;
    private double invulnerable, rechargeDelayLeft = 5, rechargeProgress;
    private final WeaponState weapons;
    private boolean lastStandAvailable;

    PlayerVitals() { this(null); }
    PlayerVitals(WeaponState weapons) { this.weapons=weapons; }
    int shieldCapacity() { return maxShield+(weapons==null?0:weapons.shieldBonus()); }
    void clampShield() { shield=Math.min(shield,shieldCapacity()); }

    boolean hit(int amount) {
        if (invulnerable > 0 || health == 0) return false;
        clampShield();
        int absorbed = Math.min(amount, shield);
        shield -= absorbed;
        int remainingHealth=Math.max(0,health-amount+absorbed);
        if(remainingHealth==0 && lastStandAvailable) {
            health=1;
            lastStandAvailable=false;
            invulnerable=2;
            clearPoison();
        } else {
            health=remainingHealth;
            invulnerable=.5;
        }
        rechargeDelayLeft = regenDelay;
        rechargeProgress = 0;
        return true;
    }

    void enableLastStand() { lastStandAvailable=true; }
    boolean lastStandAvailable() { return lastStandAvailable; }

    boolean applyPoison() {
        if(poisonTicksLeft>0) return false;
        poison = POISON_SECONDS;
        poisonTicksLeft=POISON_SECONDS;
        return true;
    }

    void clearPoison() {
        poison=-1;
        poisonTicksLeft=0;
    }

    void update(double dt, boolean moving) {
        while (poisonTicksLeft > 0) {
            // The three ticks are due at 2, 1 and 0 seconds remaining.
            double untilDue = Math.max(0, poison - (poisonTicksLeft - 1));
            double untilHit = Math.max(untilDue, invulnerable);
            double step = Math.min(dt, untilHit);
            advanceTimers(step, moving);
            poison = Math.max(0, poison - step);
            dt -= step;
            if (untilHit - step > 1e-9) return;
            invulnerable = 0;
            hit(1);
            if(poisonTicksLeft>0 && (--poisonTicksLeft == 0 || health == 0)) clearPoison();
        }
        advanceTimers(dt, moving);
    }

    private void advanceTimers(double dt, boolean moving) {
        clampShield();
        int capacity=shieldCapacity();
        invulnerable = Math.max(0, invulnerable - dt);
        double waiting = Math.min(dt, rechargeDelayLeft);
        rechargeDelayLeft -= waiting;
        if (health <= 0 || shield >= capacity) { rechargeProgress = 0; return; }
        rechargeProgress += (dt - waiting) * (moving ? .5 : 1);
        int recovered = (int)Math.floor(rechargeProgress + 1e-9);
        shield = Math.min(capacity, shield + recovered);
        rechargeProgress = shield == capacity ? 0 : Math.max(0, rechargeProgress - recovered);
    }
    void shortenRechargeDelay(double seconds) {
        regenDelay=seconds;
        rechargeDelayLeft=Math.min(rechargeDelayLeft,seconds);
    }

    boolean recentlyHit() { return invulnerable > 0; }
}
