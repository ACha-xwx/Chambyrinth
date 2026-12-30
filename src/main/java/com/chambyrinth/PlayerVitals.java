package com.chambyrinth;

final class PlayerVitals {
    private int health = 6, shield = 6, maxHealth=6,maxShield=6,coins;
    private double poison=-1,regenDelay=5;
    private int poisonDuration=POISON_SECONDS;
    static final int POISON_SECONDS = 3;
    private int poisonTicksLeft;
    private int poisonDamageWhole=1;
    private double poisonDamageFraction, poisonDamageRemainder;
    private double invulnerable, rechargeDelayLeft = 5, rechargeProgress;
    private final WeaponState weapons;
    private boolean lastStandAvailable;

    PlayerVitals() { this(null); }
    PlayerVitals(WeaponState weapons) { this.weapons=weapons; }
    int health() { return health; }
    int maxHealth() { return maxHealth; }
    int shield() {
        // A removed HIVE_CELL must discard its extra point even between gameplay ticks.
        clampShield();
        return shield;
    }
    int maxShield() { return maxShield; }
    int coins() { return coins; }
    double poison() { return poison; }
    int poisonDuration() { return poisonDuration; }
    double regenDelay() { return regenDelay; }

    void setHealth(int value) { health = Math.clamp(value, 0, maxHealth); }
    void setMaxHealth(int value) {
        maxHealth = Math.max(1, value);
        health = Math.min(health, maxHealth);
    }
    void setShield(int value) { shield = Math.clamp(value, 0, shieldCapacity()); }
    void setMaxShield(int value) {
        maxShield = Math.max(0, value);
        clampShield();
    }
    void setCoins(int value) { coins = Math.max(0, value); }
    void addCoins(int amount) { coins = Math.clamp((long) coins + amount, 0, Integer.MAX_VALUE); }
    void setRegenDelay(double seconds) {
        if (Double.isFinite(seconds) && seconds >= 0) regenDelay = seconds;
    }

    void recoverForSecondLoop() {
        setHealth(maxHealth);
        setShield(shieldCapacity());
        clearPoison();
        invulnerable = 0;
        rechargeDelayLeft = regenDelay;
        rechargeProgress = 0;
    }

    int shieldCapacity() {
        int bonus = weapons == null ? 0 : weapons.shieldBonus();
        return Math.clamp((long) maxShield + bonus, 0, Integer.MAX_VALUE);
    }
    void clampShield() { shield=Math.min(shield,shieldCapacity()); }

    boolean shieldRecharging() { return health > 0 && shield < shieldCapacity() && rechargeDelayLeft <= 0; }
    double shieldRechargeFraction() { return shieldRecharging() ? rechargeProgress : 0; }

    boolean fuelChamber() {
        if (health == 0) return false;
        if (shield() > 0) shield--;
        else if (health > 1) health--;
        else return false;
        rechargeDelayLeft = regenDelay;
        rechargeProgress = 0;
        return true;
    }

    boolean hit(int amount) {
        if (amount <= 0 || invulnerable > 0 || health == 0) return false;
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
        return applyPoison(POISON_SECONDS);
    }

    boolean applyPoison(int durationSeconds) {
        return applyPoison(durationSeconds,1);
    }

    boolean applyPoison(int durationSeconds,double damageMultiplier) {
        if(durationSeconds<=0 || !Double.isFinite(damageMultiplier) || damageMultiplier<=0) return false;
        if(poisonTicksLeft>0) return false;
        poisonDuration=durationSeconds;
        poison=durationSeconds;
        poisonTicksLeft=durationSeconds;
        double damagePerTick=Math.min(Integer.MAX_VALUE, damageMultiplier);
        poisonDamageWhole=(int)Math.floor(damagePerTick);
        poisonDamageFraction=damagePerTick-poisonDamageWhole;
        poisonDamageRemainder=0;
        return true;
    }

    void clearPoison() {
        poison=-1;
        poisonTicksLeft=0;
        poisonDamageWhole=1;
        poisonDamageFraction=0;
        poisonDamageRemainder=0;
    }

    void update(double dt, boolean moving) {
        if (!Double.isFinite(dt) || dt <= 0) return;
        while (poisonTicksLeft > 0) {
            // Poison deals one tick each second until its duration expires.
            double untilDue = Math.max(0, poison - (poisonTicksLeft - 1));
            double untilHit = Math.max(untilDue, invulnerable);
            double step = Math.min(dt, untilHit);
            advanceTimers(step, moving);
            poison = Math.max(0, poison - step);
            dt -= step;
            if (untilHit - step > 1e-9) return;
            invulnerable = 0;
            int poisonDamage=poisonDamageWhole;
            poisonDamageRemainder+=poisonDamageFraction;
            if(poisonDamageRemainder>=1) {
                poisonDamage++;
                poisonDamageRemainder-=1;
            }
            hit(poisonDamage);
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
        shield += Math.min(capacity - shield, recovered);
        rechargeProgress = shield == capacity ? 0 : Math.max(0, rechargeProgress - recovered);
    }
    void shortenRechargeDelay(double seconds) {
        if (!Double.isFinite(seconds) || seconds < 0) return;
        regenDelay=seconds;
        rechargeDelayLeft=Math.min(rechargeDelayLeft,seconds);
    }

    boolean recentlyHit() { return invulnerable > 0; }
    void extendInvulnerability(double seconds) {
        if (Double.isFinite(seconds) && seconds > invulnerable) invulnerable = seconds;
    }

    record State(int health, int shield, int maxHealth, int maxShield, int coins, boolean lastStandAvailable,
                 double regenDelay, double poison, int poisonDuration, int poisonTicksLeft,
                 int poisonDamageWhole, double poisonDamageFraction, double poisonDamageRemainder,
                 double invulnerable, double rechargeDelayLeft, double rechargeProgress) {}

    State save() {
        return new State(health, shield, maxHealth, maxShield, coins, lastStandAvailable, regenDelay, poison,
                poisonDuration, poisonTicksLeft, poisonDamageWhole, poisonDamageFraction,
                poisonDamageRemainder, invulnerable, rechargeDelayLeft, rechargeProgress);
    }

    void restore(State s) {
        health = s.health;
        shield = s.shield;
        maxHealth = s.maxHealth;
        maxShield = s.maxShield;
        coins = s.coins;
        lastStandAvailable = s.lastStandAvailable;
        regenDelay = s.regenDelay;
        poison = s.poison;
        poisonDuration = s.poisonDuration;
        poisonTicksLeft = s.poisonTicksLeft;
        poisonDamageWhole = s.poisonDamageWhole;
        poisonDamageFraction = s.poisonDamageFraction;
        poisonDamageRemainder = s.poisonDamageRemainder;
        invulnerable = s.invulnerable;
        rechargeDelayLeft = s.rechargeDelayLeft;
        rechargeProgress = s.rechargeProgress;
    }
}
