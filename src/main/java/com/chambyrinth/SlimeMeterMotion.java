package com.chambyrinth;

/** Stores HP-space spans so a burst of pellets in one game tick leaves separate chips. */
final class SlimeMeterMotion implements SlimeEncounter.VitalListener {
    static final double HOLD=.14, FALL=.42;
    static final double HIT_BURST_FLASH=.20;
    static final class Chip {
        double left, right, age=HOLD+FALL;
        boolean shield;
        boolean visible() { return age<HOLD+FALL; }
        double fall() { return Math.clamp((age-HOLD)/FALL,0,1); }
    }
    final Chip[] chips=new Chip[64];
    private int next;
    double health=SlimeEncounter.MAX_TOTAL_HEALTH, red=health, shield, edge, flash;
    private double healWait;
    SlimeMeterMotion() {
        for(int i=0;i<chips.length;i++) chips[i]=new Chip();
    }
    @Override public void changed(double oldHp,double hp,double oldShield,double newShield) {
        if(newShield<oldShield) chip(oldHp+newShield,oldHp+oldShield,true);
        if(hp<oldHp) {
            chip(hp,oldHp,false);
            red=hp;
            healWait=0;
        } else if(hp>oldHp) {
            healWait=.14;
        }
        health=hp;
        shield=newShield;
    }
    void advance(double dt) {
        flash=Math.max(0,flash-dt);
        for(Chip chip:chips) if(chip.visible()) chip.age+=dt;
        double growTime=Math.max(0,dt-healWait);
        healWait=Math.max(0,healWait-dt);
        red=Math.min(health,red+55*growTime);
    }
    private void chip(double left,double right,boolean armor) {
        Chip c=chips[next];
        next=(next+1)%chips.length;
        c.left=left;
        c.right=right;
        c.shield=armor;
        c.age=0;
        edge=left;
        // Pellets in one volley can land on different frames. Keep the edge lit
        // through the volley without restarting its flash phase on each hit.
        flash=Math.max(flash,HIT_BURST_FLASH);
    }
}
