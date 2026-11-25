package com.chambyrinth;

/** Run-scoped rules. Every pellet keeps its immutable shot profile until impact. */
final class WeaponState {
    enum Profile {
        PISTOL(1, 4, 1, 1.0 / 3.0, 192, 0, .15),
        SHOTGUN(5, 1, 2, .50, 96, 30, .25),
        EMERGENCY(1, 4, 0, .50, 96, 0, 0);

        final int pellets, damage, cost, range, spread;
        final double interval, critChance;
        Profile(int pellets, int damage, int cost, double interval, int range, int spread, double critChance) {
            this.pellets = pellets;
            this.damage = damage;
            this.cost = cost;
            this.interval = interval;
            this.range = range;
            this.spread = spread;
            this.critChance = critChance;
        }
        int pelletDamage(double roll) {
            return roll < critChance ? damage * 2 : damage;
        }
        double offsetDegrees(int index) {
            return pellets == 1 ? 0 : spread * ((double) index / (pellets - 1) - .5);
        }
    }

    static final int CAPACITY = 240;
    private static final int QUARTERS_PER_ENERGY = 4;
    private final java.util.EnumMap<WeaponMod.Slot,WeaponMod> mods = new java.util.EnumMap<>(WeaponMod.Slot.class);
    private final java.util.EnumSet<WeaponMod> reserve = java.util.EnumSet.noneOf(WeaponMod.class);
    private Profile equipped = Profile.PISTOL;
    private int energyQuarters = CAPACITY * QUARTERS_PER_ENERGY, baseCapacity = CAPACITY;
    private int paidShots, practiceShots;
    private int alternatingShots, alternatingPracticeShots;
    private int economyShots, homingShots, practiceHomingShots, schedulerShots, practiceSchedulerShots;
    private boolean fastDraw;
    private double lock, quickShotWindow;

    Profile equipped() { return equipped; }
    int energy() { return energyQuarters / QUARTERS_PER_ENERGY; }
    int capacity() { return baseCapacity; }
    int shieldBonus() { return active(WeaponMod.Slot.ACTION)==WeaponMod.HIVE_CELL ? 1 : 0; }
    void increaseCapacity() {
        if (baseCapacity==CAPACITY) { baseCapacity+=100; restore(100); }
    }
    void setFastDraw(boolean enabled) { fastDraw=enabled; }
    WeaponMod installed(WeaponMod.Slot slot) { return mods.get(slot); }
    boolean owns(WeaponMod mod) { return reserve.contains(mod) || installed(mod.slot)==mod; }
    java.util.Set<WeaponMod> reserveMods() { return java.util.Set.copyOf(reserve); }
    Profile compatibleProfile(WeaponMod mod) {
        if(mod.supports(equipped)) return equipped;
        if(mod.supports(Profile.PISTOL)) return Profile.PISTOL;
        if(mod.supports(Profile.SHOTGUN)) return Profile.SHOTGUN;
        return null;
    }
    boolean installCompatible(WeaponMod mod) {
        Profile target=compatibleProfile(mod);
        if(target==null) return false;
        select(target);
        return install(mod);
    }
    WeaponMod active(WeaponMod.Slot slot) {
        WeaponMod mod=installed(slot);
        return mod!=null && mod.supports(equipped) ? mod : null;
    }
    boolean install(WeaponMod mod) {
        if(!mod.supports(equipped) || installed(mod.slot)==mod) return false;
        WeaponMod replaced=installed(mod.slot);
        if(replaced!=null) reserve.add(replaced);
        reserve.remove(mod);
        mods.put(mod.slot,mod);
        if(mod==WeaponMod.THIRD) { paidShots=0; practiceShots=0; }
        if(mod==WeaponMod.ALTERNATOR) { alternatingShots=0; alternatingPracticeShots=0; }
        if(mod==WeaponMod.ECONOMY) economyShots=0;
        if(mod==WeaponMod.HOMING_BEE) { homingShots=0; practiceHomingShots=0; }
        if(mod==WeaponMod.HIVE_SCHEDULER) { schedulerShots=0; practiceSchedulerShots=0; }
        return true;
    }
    boolean uninstall(WeaponMod.Slot slot) {
        WeaponMod removed = mods.remove(slot);
        return removed != null && reserve.add(removed);
    }
    String loadoutText() {
        java.util.StringJoiner text=new java.util.StringJoiner("  ·  ");
        for (var slot:WeaponMod.Slot.values()) {
            var mod=installed(slot);
            String part=mod==null ? "空" : mod.name+(mod.supports(equipped) ? "" : "（休眠）");
            text.add(slot.name+" "+part);
        }
        return text.toString();
    }
    void restore(int amount) {
        energyQuarters=Math.min(capacity()*QUARTERS_PER_ENERGY,energyQuarters+amount*QUARTERS_PER_ENERGY);
    }
    void enterFirstLevel() { enterStage(1); }
    void enterStage(int stage) {
        int reserve=new int[]{32,40,48,56,72}[stage-1];
        energyQuarters=Math.max(energyQuarters,reserve*QUARTERS_PER_ENERGY);
    }
    void select(Profile next) {
        if (equipped == next) return;
        equipped = next;
        double drawTime=fastDraw?.08:.18;
        lock=Math.max(lock,drawTime);
        quickShotWindow=fastDraw?1+drawTime:0;
    }
    void advance(double dt) {
        lock=Math.max(0,lock-dt);
        quickShotWindow=Math.max(0,quickShotWindow-dt);
    }
    private int costQuarters(boolean savingPotion) {
        int discount=savingPotion?2:0;
        return equipped.cost*(QUARTERS_PER_ENERGY-discount);
    }
    String shotCostText(boolean savingPotion) {
        int quarters=costQuarters(savingPotion);
        return quarters%QUARTERS_PER_ENERGY==0 ? Integer.toString(quarters/QUARTERS_PER_ENERGY)
                : Double.toString((double)quarters/QUARTERS_PER_ENERGY);
    }
    boolean canAfford(boolean savingPotion) {
        return energyQuarters>=costQuarters(savingPotion);
    }
    Profile fire(boolean practice) {
        ShotSpec shot=shoot(practice,false,false,false,false);
        return shot==null?null:shot.profile();
    }
    ShotSpec shoot(boolean practice,boolean fullShield,boolean moving,boolean powerPotion,boolean savingPotion) {
        if(lock>1e-9) return null;
        int cost=costQuarters(savingPotion);
        if(!practice && energyQuarters<cost) {
            lock=Profile.EMERGENCY.interval;
            return ShotSpec.plain(Profile.EMERGENCY);
        }
        WeaponMod action=active(WeaponMod.Slot.ACTION);
        double bonus=switch(action) {
            case POWER -> .20;
            case LIGHT -> -.05;
            case INTERLOCK -> fullShield ? .15 : 0;
            case LOW_ENERGY -> energyQuarters<60*QUARTERS_PER_ENERGY ? 1 : 0;
            case CONSTANT -> .20;
            case SHIELD_RESONANCE -> fullShield ? .20 : 0;
            case FULL_CHARGE -> energyQuarters*10>=capacity()*QUARTERS_PER_ENERGY*9 ? .20 : 0;
            case ALTERNATOR -> (practice ? alternatingPracticeShots++ : alternatingShots++)%2==0 ? 1 : -1;
            case HEAT_LOCK -> 1;
            case null, default -> 0;
        };
        double rate=switch(action) {
            case POWER -> .90;
            case LIGHT, HIGH_FREQUENCY -> 1.20;
            case MOBILE -> fullShield && !moving ? 1.35 : 1;
            case CONSTANT, AIR_FUEL -> 1.10;
            case SHIELD_RESONANCE -> fullShield ? 1.20 : 1;
            case ELECTROMAGNETIC -> 1.12;
            case null, default -> 1;
        };
        double power=bonus==-1?0:Math.min(1.35,1+bonus+(powerPotion?.5:0));
        // The three high-damage actions boost the direct pellet after setting the capped volley basis.
        double directPower=bonus==1?1.60/power:1;
        WeaponMod trajectory=active(WeaponMod.Slot.TRAJECTORY);
        double speedMultiplier=switch(trajectory) {
            case HEAVY, TRACER -> 1.15;
            case FOCUS -> .90;
            case SEEK -> .70;
            case RAIL -> 1.30;
            case MAGNET_NOZZLE -> 1.20;
            case null, default -> 1;
        };
        double velocity=440*speedMultiplier*(quickShotWindow>0?1.3:1);
        quickShotWindow=0;
        lock=equipped.interval/rate+(action==WeaponMod.HEAT_LOCK ? .30 : 0);
        if(!practice) {
            energyQuarters-=cost;
            if(action==WeaponMod.ECONOMY && ++economyShots%3==0) restore(5);
        }
        WeaponMod impact=active(WeaponMod.Slot.IMPACT);
        boolean charged=false;
        if(impact==WeaponMod.THIRD) {
            int count=practice?++practiceShots:++paidShots;
            charged=count%3==0;
        }
        boolean homingBee=trajectory==WeaponMod.HOMING_BEE
                && (practice ? ++practiceHomingShots : ++homingShots)%3==0;
        boolean scheduledBee=action==WeaponMod.HIVE_SCHEDULER
                && (practice ? ++practiceSchedulerShots : ++schedulerShots)%4==0;
        return new ShotSpec(equipped,trajectory,impact,power,velocity,charged,homingBee,scheduledBee,directPower);
    }
}
