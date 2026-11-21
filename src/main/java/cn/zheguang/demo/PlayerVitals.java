package cn.zheguang.demo;

final class PlayerVitals {
    int health = 6, shield = 6, maxHealth=6,maxShield=6,coins;
    double poison=-1,regenDelay=5;
    private double invulnerable, rechargeDelayLeft = 5, rechargeProgress;

    boolean hit(int amount) {
        if (invulnerable > 0 || health == 0) return false;
        int absorbed = Math.min(amount, shield);
        shield -= absorbed;
        health = Math.max(0, health - amount + absorbed);
        invulnerable = .5;
        rechargeDelayLeft = regenDelay;
        rechargeProgress = 0;
        return true;
    }

    void update(double dt, boolean moving) {
        invulnerable = Math.max(0, invulnerable - dt);
        if(poison>=0) {
            poison=Math.max(0,poison-dt);
            if(poison==0 && invulnerable<=0) {poison=-1;hit(1);return;}
        }
        double waiting = Math.min(dt, rechargeDelayLeft);
        rechargeDelayLeft -= waiting;
        if (health <= 0 || shield >= maxShield) { rechargeProgress = 0; return; }
        rechargeProgress += (dt - waiting) * (moving ? .5 : 1);
        int recovered = (int)Math.floor(rechargeProgress + 1e-9);
        shield = Math.min(maxShield, shield + recovered);
        rechargeProgress = shield == maxShield ? 0 : Math.max(0, rechargeProgress - recovered);
    }
    boolean recentlyHit() { return invulnerable > 0; }
}
