package com.chambyrinth;

import java.util.List;
import java.util.Set;

/** Run-scoped rules. Every pellet keeps its immutable shot profile until impact. */
final class WeaponState {
    enum Profile {
        PISTOL("手枪", 1, 4, 4, .50, 192, 0, .15),
        SHOTGUN("霰弹枪", 5, 1, 8, .50, 96, 30, .25),
        SMG("冲锋枪", 1, 2, 2, .14, 128, 6, .10),
        SNIPER("狙击枪", 1, 12, 40, .80, 420, 18, .25),
        EMERGENCY("应急弹", 1, 4, 0, .50, 96, 0, 0);

        final String displayName;
        final int pellets, damage, costQuarters, range, spread;
        final double interval, critChance;
        Profile(String displayName, int pellets, int damage, int costQuarters, double interval, int range,
                int spread, double critChance) {
            this.displayName = displayName;
            this.pellets = pellets;
            this.damage = damage;
            this.costQuarters = costQuarters;
            this.interval = interval;
            this.range = range;
            this.spread = spread;
            this.critChance = critChance;
        }
        int pelletDamage(double roll) {
            return damage * criticalMultiplier(roll < critChance);
        }
        static int criticalMultiplier(boolean critical) {
            return critical ? 2 : 1;
        }
        double offsetDegrees(int index) {
            return pellets == 1 ? 0 : spread * ((double) index / (pellets - 1) - .5);
        }
    }

    static final List<Profile> WEAPONS = List.of(Profile.PISTOL, Profile.SHOTGUN, Profile.SMG, Profile.SNIPER);
    static final int CAPACITY = 240;
    static final int RESONANCE_PARTS = 3;
    private static final int QUARTERS_PER_ENERGY = 4;
    private final java.util.EnumMap<WeaponMod.Slot,WeaponMod> mods = new java.util.EnumMap<>(WeaponMod.Slot.class);
    private final java.util.EnumSet<WeaponMod> reserve = java.util.EnumSet.noneOf(WeaponMod.class);
    private final java.util.EnumSet<Profile> unlocked = java.util.EnumSet.of(Profile.PISTOL);
    private Profile equipped = Profile.PISTOL;
    private int energyQuarters = CAPACITY * QUARTERS_PER_ENERGY, baseCapacity = CAPACITY;
    private int paidShots, practiceShots;
    private int alternatingShots, alternatingPracticeShots;
    private int economyShots, homingShots, practiceHomingShots, schedulerShots, practiceSchedulerShots;
    private boolean economyDamageReady;
    private int comboCount;
    private double comboRemaining;
    private boolean comboExpired;
    private double lock, overheat;
    private ShootingTalents talents = new ShootingTalents(Set.of());
    private Boolean practicing;

    void setPassives(Set<RunEconomy.Passive> passives) { talents = new ShootingTalents(passives); }
    ShootingTalents.Status shootingStatus() { return talents.status(); }
    void resetShootingStreaks() {
        talents = talents.fresh();
        practicing = null;
    }
    int recordComboHit() { comboCount++; comboRemaining=2; comboExpired=false; return comboCount; }
    void resetCombo() { if(comboCount>0) comboExpired=true; comboCount=0; comboRemaining=0; }
    boolean consumeComboExpired() { boolean expired=comboExpired; comboExpired=false; return expired; }
    int comboCount() { return comboCount; }
    private double comboRateBonus() { return comboCount>=30 ? .10 : comboCount>=15 ? .05 : 0; }
    private double comboDamageBonus() { return comboRateBonus(); }

    Profile equipped() { return equipped; }
    boolean unlocked(Profile profile) { return unlocked.contains(profile); }
    java.util.Set<Profile> unlockedWeapons() { return java.util.Set.copyOf(unlocked); }
    void unlock(Profile profile) {
        if (WEAPONS.contains(profile)) unlocked.add(profile);
    }
    void unlockAll() {
        unlocked.addAll(WEAPONS);
    }
    boolean canSwitchWeapon() { return unlocked.size() > 1; }
    Profile nextUnlockedWeapon() {
        int index = WEAPONS.indexOf(equipped);
        Profile next;
        do {
            index = (index + 1) % WEAPONS.size();
            next = WEAPONS.get(index);
        } while (!unlocked(next));
        return next;
    }
    int energy() { return energyQuarters / QUARTERS_PER_ENERGY; }
    double remainingEnergy() { return (double) energyQuarters / QUARTERS_PER_ENERGY; }
    int capacity() {
        WeaponMod action=installed(WeaponMod.Slot.ACTION);
        return baseCapacity + (action==WeaponMod.CAPACITOR || action==WeaponMod.FURNACE ? 25 : 0);
    }
    boolean hasPassive(RunEconomy.Passive passive) { return talents.has(passive); }
    int shieldBonus() { return active(WeaponMod.Slot.ACTION)==WeaponMod.HIVE_CELL ? 1 : 0; }
    void increaseCapacity() {
        if (baseCapacity==CAPACITY) { baseCapacity+=100; restore(100); }
    }
    WeaponMod installed(WeaponMod.Slot slot) { return mods.get(slot); }
    boolean owns(WeaponMod mod) { return reserve.contains(mod) || installed(mod.slot)==mod; }
    java.util.Set<WeaponMod> reserveMods() { return java.util.Set.copyOf(reserve); }
    Profile compatibleProfile(WeaponMod mod) {
        if (mod.supports(equipped)) return equipped;
        for (Profile profile : WEAPONS) {
            if (unlocked(profile) && mod.supports(profile)) return profile;
        }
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
    int resonanceCount(WeaponMod.Theme theme) {
        int count=0;
        for (WeaponMod mod:mods.values()) {
            if (mod.theme==theme && mod.supports(equipped)) count++;
        }
        return count;
    }
    boolean hasResonance(WeaponMod.Theme theme) { return resonanceCount(theme)==RESONANCE_PARTS; }
    boolean install(WeaponMod mod) {
        if(!mod.supports(equipped) || installed(mod.slot)==mod) return false;
        int oldCapacity=capacity();
        WeaponMod replaced=installed(mod.slot);
        if(replaced!=null) reserve.add(replaced);
        reserve.remove(mod);
        mods.put(mod.slot,mod);
        if(mod==WeaponMod.THIRD) { paidShots=0; practiceShots=0; }
        if(mod==WeaponMod.ALTERNATOR) { alternatingShots=0; alternatingPracticeShots=0; }
        if(mod==WeaponMod.ECONOMY) { economyShots=0; economyDamageReady=false; }
        if(mod==WeaponMod.HOMING_BEE) { homingShots=0; practiceHomingShots=0; }
        if(mod==WeaponMod.HIVE_SCHEDULER) { schedulerShots=0; practiceSchedulerShots=0; }
        int newCapacity=capacity();
        if(newCapacity>oldCapacity) restore(newCapacity-oldCapacity);
        else energyQuarters=Math.min(energyQuarters,newCapacity*QUARTERS_PER_ENERGY);
        return true;
    }
    boolean uninstall(WeaponMod.Slot slot) {
        WeaponMod removed = mods.remove(slot);
        if(removed==WeaponMod.CAPACITOR || removed==WeaponMod.FURNACE)
            energyQuarters=Math.min(energyQuarters,capacity()*QUARTERS_PER_ENERGY);
        return removed != null && reserve.add(removed);
    }
    String loadoutText() {
        java.util.StringJoiner text=new java.util.StringJoiner("  ·  ");
        for (var slot:WeaponMod.Slot.values()) {
            var mod=installed(slot);
            if (mod==null) continue;
            String part=mod.name+(mod.supports(equipped) ? "" : "（休眠）");
            text.add(slot.name+" "+part);
        }
        return text.toString();
    }
    double restore(double amount) {
        int restoredQuarters = Math.min(capacity() * QUARTERS_PER_ENERGY - energyQuarters,
                (int)Math.round(amount * QUARTERS_PER_ENERGY));
        energyQuarters += restoredQuarters;
        return (double)restoredQuarters / QUARTERS_PER_ENERGY;
    }
    boolean hasEnergy() { return energyQuarters > 0; }
    boolean spendEnergy(int amount) {
        int cost = amount * QUARTERS_PER_ENERGY;
        if (energyQuarters < cost) return false;
        energyQuarters -= cost;
        return true;
    }
    void enterFirstLevel() { enterStage(1); }
    void enterStage(int stage) {
        int reserve=new int[]{32,40,48,56,72}[stage-1];
        energyQuarters=Math.max(energyQuarters,reserve*QUARTERS_PER_ENERGY);
    }
    void select(Profile next) {
        if (equipped == next || !unlocked(next)) return;
        equipped = next;
        resetShootingStreaks();
        lock=Math.max(lock,.18);
    }
    void advance(double dt) {
        advance(dt, false);
    }
    void advance(double dt, boolean continuousFire) {
        if(comboCount>0) { comboRemaining-=dt; if(comboRemaining<=0) resetCombo(); }
        double fixedTime = Math.min(overheat, dt);
        overheat -= fixedTime;
        double progress = talents.advance(dt, continuousFire, fixedTime);
        // Carry the fractional frame into the next rapid shot while the trigger is held.
        lock = continuousFire && (equipped == Profile.SMG || equipped == Profile.SNIPER) && lock > 0
                ? lock - progress : Math.max(0, lock - progress);
    }
    private int costQuarters(boolean savingPotion) {
        return savingPotion ? equipped.costQuarters / 2 : equipped.costQuarters;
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
        if (practicing != null && practice != practicing) resetShootingStreaks();
        practicing = practice;
        double passiveFireRate = talents.baseRate();
        WeaponMod action=active(WeaponMod.Slot.ACTION);
        WeaponMod impact=active(WeaponMod.Slot.IMPACT);
        int cost=costQuarters(savingPotion);
        if(action==WeaponMod.AGED_CAPACITOR) cost=Math.max(1,(int)Math.round(cost*.75));
        if(impact==WeaponMod.OVERLOAD) cost=(int)Math.ceil(cost*1.15);
        if(impact==WeaponMod.EQUALIZE) cost=(int)Math.ceil(cost*1.25);
        if(!practice && energyQuarters<cost) {
            lock=Profile.EMERGENCY.interval/passiveFireRate;
            return new ShotSpec(Profile.EMERGENCY,null,null,1,440,false,false,false,1,null,
                    talents.fire(Profile.EMERGENCY, 1),fullShield);
        }
        double bonus=switch(action) {
            case POWER -> .20;
            case LIGHT -> -.05;
            case INTERLOCK -> fullShield ? .15 : 0;
            case CONSTANT -> .20;
            case SHIELD_RESONANCE -> fullShield ? .20 : 0;
            case FULL_CHARGE -> energyQuarters*10>=capacity()*QUARTERS_PER_ENERGY*9 ? .20 : 0;
            case ALTERNATOR -> (practice ? alternatingPracticeShots++ : alternatingShots++)%2==0 ? 1 : -1;
            case HEAT_LOCK -> 1;
            case AGED_CAPACITOR -> impact==WeaponMod.LOW_ENERGY && energyQuarters<60*QUARTERS_PER_ENERGY ? -.10 : -.20;
            case PERFECT_REFLECT -> .30;
            case null, default -> 0;
        };
        if(impact==WeaponMod.LOW_ENERGY && energyQuarters<60*QUARTERS_PER_ENERGY) bonus+=1;
        if(impact==WeaponMod.OVERLOAD || impact==WeaponMod.EQUALIZE) bonus+=.25;
        if(economyDamageReady && !practice) { bonus+=.10; economyDamageReady=false; }
        if (bonus!=-1) bonus+=comboDamageBonus();
        double rate=switch(action) {
            case POWER -> .90;
            case LIGHT, HIGH_FREQUENCY -> 1.20;
            case MOBILE -> fullShield && !moving ? 1.35 : 1;
            case CONSTANT, AIR_FUEL -> 1.10;
            case SHIELD_RESONANCE -> fullShield ? 1.20 : 1;
            case ELECTROMAGNETIC -> 1.12;
            case null, default -> 1;
        };
        rate*=1+comboRateBonus();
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
        double velocity=(equipped==Profile.SNIPER ? 550 : 440)*speedMultiplier;
        overheat = action == WeaponMod.HEAT_LOCK ? .30 : 0;
        lock += equipped.interval / (rate * passiveFireRate) + overheat;
        if(!practice) {
            energyQuarters-=cost;
            if(action==WeaponMod.ECONOMY && ++economyShots%3==0) {
                if(restore(2)>0 && impact==WeaponMod.EQUALIZE) economyDamageReady=true;
            }
        }
        boolean charged=false;
        if(impact==WeaponMod.THIRD) {
            int count=practice?++practiceShots:++paidShots;
            charged=count%3==0;
        }
        boolean homingBee=trajectory==WeaponMod.HOMING_BEE
                && (practice ? ++practiceHomingShots : ++homingShots)%3==0;
        boolean scheduledBee=action==WeaponMod.HIVE_SCHEDULER
                && (practice ? ++practiceSchedulerShots : ++schedulerShots)%4==0;
        return new ShotSpec(equipped,trajectory,impact,power,velocity,charged,homingBee,scheduledBee,
                directPower,action,talents.fire(equipped, rate),fullShield);
    }
}
