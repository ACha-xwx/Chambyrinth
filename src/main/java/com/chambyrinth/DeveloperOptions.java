package com.chambyrinth;

/** Session-only cheats for testing combat and progression. */
final class DeveloperOptions {
    boolean infiniteEnergy;
    boolean infiniteHealth;
    boolean ignoreDamage;
    boolean oneHitKill;
    boolean allWeapons;
    boolean showFullMap;
    boolean showFps;

    void applyDamage(PlayerVitals vitals,int damage) {
        if(ignoreDamage) return;
        int health=vitals.health;
        vitals.hit(damage);
        if(infiniteHealth) vitals.health=health;
    }

    void updateVitals(PlayerVitals vitals,double dt,boolean moving) {
        if(ignoreDamage) vitals.clearPoison();
        vitals.update(dt,moving);
        if(infiniteHealth) vitals.health=vitals.maxHealth;
    }
}
