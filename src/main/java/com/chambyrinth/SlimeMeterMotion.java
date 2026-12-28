package com.chambyrinth;

/** Holds contiguous hits from the same shot in one HP-space span. */
final class SlimeMeterMotion implements SlimeEncounter.VitalListener {
    static final double HOLD=.08, FALL=.42;
    static final class Chip {
        double left, right, shieldFrom, age=HOLD+FALL;
        boolean visible() { return age<HOLD+FALL; }
        double fall() { return Math.clamp((age-HOLD)/FALL,0,1); }
    }
    final Chip[] chips=new Chip[64];
    private int next;
    private Chip burst;
    private VolleyBudget burstVolley;
    final double maxHealth;
    double health, red, shield;
    private double healWait;
    SlimeMeterMotion() { this(SlimeEncounter.MAX_TOTAL_HEALTH); }
    SlimeMeterMotion(double maxHealth) {
        this.maxHealth = maxHealth;
        health = red = maxHealth;
        for(int i=0;i<chips.length;i++) chips[i]=new Chip();
    }
    @Override public void changed(double oldHp,double hp,double oldShield,double newShield,VolleyBudget volley) {
        if (hp < oldHp || newShield < oldShield) {
            recordLoss(hp + newShield, oldHp + oldShield, oldShield > newShield ? oldHp + newShield : oldHp, volley);
        } else if (burst != null && (hp > oldHp || newShield > oldShield)) {
            finishBurst();
        }
        if(hp<oldHp) {
            red=hp;
            healWait=0;
        } else if(hp>oldHp) {
            healWait=.14;
        }
        health=hp;
        shield=newShield;
    }
    void advance(double dt) {
        for(Chip chip:chips) if(chip.visible()) chip.age+=dt;
        if (burst != null && burst.age >= HOLD) finishBurst();
        double growTime=Math.max(0,dt-healWait);
        healWait=Math.max(0,healWait-dt);
        red=Math.min(health,red+55*growTime);
    }
    Chip activeBurst() { return burst; }

    private void finishBurst() {
        burst.age = Math.max(burst.age, HOLD);
        burst = null;
        burstVolley = null;
    }

    private void recordLoss(double left, double right, double shieldFrom, VolleyBudget volley) {
        if (burst == null || volley == null || burstVolley != volley || Math.abs(burst.left - right) > 1e-6) {
            if (burst != null) finishBurst();
            burst = chips[next];
            next = (next + 1) % chips.length;
            burstVolley = volley;
            burst.right = right;
            burst.shieldFrom = right;
        }
        burst.left = left;
        if (shieldFrom < right) burst.shieldFrom = shieldFrom;
        burst.age = 0;
    }
}
