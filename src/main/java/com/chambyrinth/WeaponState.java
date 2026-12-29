package com.chambyrinth;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Run-scoped rules. Every pellet keeps its immutable shot profile until impact. */
final class WeaponState {
    enum Profile {
        PISTOL("手枪", 1, 4, 4, .50, 192, 0, .15),
        SHOTGUN("霰弹枪", 5, 1, 8, .50, 96, 30, .25),
        SMG("冲锋枪", 1, 2, 2, .14, 128, 6, .10),
        SNIPER("狙击枪", 1, 12, 40, .80, 420, 45, .25),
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
    static final int CARRY_LIMIT = 2;
    private static final class Loadout {
        final EnumMap<WeaponMod.Slot,WeaponMod> mods = new EnumMap<>(WeaponMod.Slot.class);
        int storedRounds;
        double chamberTime;
        void resetAction() {
            storedRounds = 0;
            chamberTime = 0;
        }
        int releaseRounds() {
            int count = storedRounds;
            storedRounds = 0;
            return count;
        }
        int paidShots, practiceShots, alternatingShots, alternatingPracticeShots;
        int economyShots, homingShots, practiceHomingShots, schedulerShots, practiceSchedulerShots;
    }
    private final EnumMap<Profile,Loadout> carried = new EnumMap<>(Profile.class);
    private final EnumSet<WeaponMod> collectedMods = EnumSet.noneOf(WeaponMod.class);
    private final EnumSet<Profile> collected = EnumSet.noneOf(Profile.class);
    private final EnumMap<WeaponMod,Integer> reserve = new EnumMap<>(WeaponMod.class);
    private double overflowRetention = CampaignLoop.FIRST.damageOverflowRetention();
    void setLoop(CampaignLoop loop) { overflowRetention = loop.damageOverflowRetention(); }

    private Profile equipped = Profile.PISTOL;
    private int energyQuarters = CAPACITY * QUARTERS_PER_ENERGY, baseCapacity = CAPACITY;
    private double lock, overheat;
    private ShootingTalents talents = new ShootingTalents(Set.of());
    final SwitchCombo combos = new SwitchCombo();
    final BattleSlot slot;
    WeaponState() { this(new BattleSlot(new java.util.Random())); }
    WeaponState(BattleSlot slot) { this.slot = slot; }
    private Boolean practicing;

    void setPassives(Set<RunEconomy.Passive> passives) { talents = new ShootingTalents(passives); }
    ShootingTalents.Status shootingStatus() { return talents.status(); }
    void resetShootingStreaks() {
        talents = talents.fresh();
        practicing = null;
    }

    { unlock(Profile.PISTOL); }
    boolean canSelectStarter(Profile next, PlayerProfile profile, boolean daily) {
        return !daily && next != null && WEAPONS.contains(next) && profile.weapons.contains(next)
                && carried.size() == 1 && collected.size() == 1 && carried.get(equipped).mods.isEmpty();
    }

    boolean selectStarter(Profile next, PlayerProfile profile, boolean daily) {
        if (!canSelectStarter(next, profile, daily)) return false;
        if (next != equipped) {
            carried.clear();
            collected.clear();
            unlock(next);
            select(next);
        }
        profile.preferredStarterWeapon = next;
        return true;
    }

    Profile equipped() { return equipped; }
    boolean unlocked(Profile profile) { return carried.containsKey(profile); }
    Set<Profile> unlockedWeapons() { return Set.copyOf(carried.keySet()); }
    boolean collected(Profile profile) { return collected.contains(profile); }
    boolean unlock(Profile profile) {
        if (!WEAPONS.contains(profile) || collected(profile) || carried.size() >= CARRY_LIMIT) return false;
        carried.put(profile, new Loadout());
        collected.add(profile);
        return true;
    }
    boolean replaceWeapon(Profile old, Profile next) {
        return !collected(next) && swapWeapon(old, next);
    }
    // The developer picker can bring back a discarded model, with empty slots.
    boolean replaceForTesting(Profile old, Profile next) {
        return swapWeapon(old, next);
    }
    private boolean swapWeapon(Profile old, Profile next) {
        if (!unlocked(old) || !WEAPONS.contains(next) || unlocked(next) || carried.size()!=CARRY_LIMIT)
            return false;
        carried.remove(old).mods.values().forEach(this::store);
        carried.put(next, new Loadout());
        collected.add(next);
        if (equipped == old) select(next);
        else combos.reset();
        return true;
    }
    boolean canSwitchWeapon() { return carried.size() > 1; }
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
    int capacity() { return baseCapacity; }
    int shieldBonus() { return active(WeaponMod.Slot.ACTION)==WeaponMod.HIVE_CELL ? 1 : 0; }
    void increaseCapacity() {
        if (baseCapacity==CAPACITY) { baseCapacity+=100; restore(100); }
    }
    WeaponMod installed(WeaponMod.Slot slot) { return installed(equipped,slot); }
    WeaponMod installed(Profile profile,WeaponMod.Slot slot) {
        var gun = carried.get(profile);
        return gun == null ? null : gun.mods.get(slot);
    }
    boolean owns(WeaponMod mod) {
        return reserve.containsKey(mod) || carried.values().stream().anyMatch(g -> g.mods.get(mod.slot)==mod);
    }
    Set<WeaponMod> reserveMods() { return Set.copyOf(reserve.keySet()); }
    int reserveCount(WeaponMod mod) { return reserve.getOrDefault(mod,0); }
    int reserveSize() { return reserve.values().stream().mapToInt(Integer::intValue).sum(); }
    boolean collectedMod(WeaponMod mod) { return collectedMods.contains(mod); }
    private void store(WeaponMod mod) {
        collectedMods.add(mod);
        reserve.merge(mod,1,Integer::sum);
    }
    boolean consumeReserve(WeaponMod mod) {
        if (reserveCount(mod) == 0) return false;
        take(mod);
        return true;
    }
    private void take(WeaponMod mod) { reserve.computeIfPresent(mod,(key,n)->n==1 ? null : n-1); }
    Profile compatibleProfile(WeaponMod mod) {
        // Prefer the current gun, then another carried gun with a free copy of this model.
        // This lets duplicate rewards occupy separate loadouts without sharing an instance.
        if (mod.supports(equipped) && installed(equipped,mod.slot) != mod) return equipped;
        for (Profile profile : WEAPONS) {
            if (unlocked(profile) && mod.supports(profile) && installed(profile,mod.slot) != mod) return profile;
        }
        if (mod.supports(equipped)) return equipped;
        return null;
    }
    private boolean canInstall(Profile target,WeaponMod mod) {
        return mod!=null && unlocked(target) && mod.supports(target) && installed(target,mod.slot)!=mod
                && (reserveCount(mod)>0 || !owns(mod));
    }
    boolean installCompatible(WeaponMod mod) {
        Profile target=compatibleProfile(mod);
        if(!canInstall(target,mod)) return false;
        select(target);
        return install(mod);
    }
    boolean installFromReserve(WeaponMod mod) {
        return reserveCount(mod)>0 && installCompatible(mod);
    }
    // A reward adds exactly one copy. Keep it in stock if its slot already holds this model.
    boolean receive(WeaponMod mod) {
        if (!acquire(mod)) return false;
        installFromReserve(mod);
        return true;
    }
    WeaponMod active(WeaponMod.Slot slot) {
        WeaponMod mod=installed(slot);
        return mod!=null && mod.supports(equipped) ? mod : null;
    }
    int resonanceCount(WeaponMod.Theme theme) {
        int count=0;
        for (WeaponMod mod:carried.get(equipped).mods.values()) {
            if (mod.theme==theme && mod.supports(equipped)) count++;
        }
        return count;
    }
    boolean hasResonance(WeaponMod.Theme theme) { return resonanceCount(theme)==RESONANCE_PARTS; }
    Profile acquireAndEquipEmptySlot(WeaponMod mod) {
        if (!acquire(mod)) return null;
        if (installed(equipped, mod.slot) == null && install(equipped, mod)) return equipped;
        for (var target : WEAPONS) {
            if (target != equipped && unlocked(target) && installed(target, mod.slot) == null
                    && install(target, mod)) return target;
        }
        return null;
    }

    boolean install(WeaponMod mod) { return install(equipped, mod); }

    boolean install(Profile target, WeaponMod mod) {
        if (!canInstall(target, mod)) return false;
        Loadout gun = carried.get(target);
        collectedMods.add(mod);
        WeaponMod replaced=gun.mods.put(mod.slot,mod);
        if (gun.mods.size() == RESONANCE_PARTS && gun.mods.values().stream().allMatch(m -> m.theme == mod.theme))
            onResonance.accept(mod.theme);
        if (mod.slot==WeaponMod.Slot.ACTION) gun.resetAction();
        if(replaced!=null) store(replaced);
        take(mod);
        if(mod==WeaponMod.THIRD) { gun.paidShots=0; gun.practiceShots=0; }
        if(mod==WeaponMod.ALTERNATOR) { gun.alternatingShots=0; gun.alternatingPracticeShots=0; }
        if(mod==WeaponMod.ECONOMY) gun.economyShots=0;
        if(mod==WeaponMod.HOMING_BEE) { gun.homingShots=0; gun.practiceHomingShots=0; }
        if(mod==WeaponMod.HIVE_SCHEDULER) { gun.schedulerShots=0; gun.practiceSchedulerShots=0; }
        return true;
    }
    boolean uninstall(WeaponMod.Slot slot) { return uninstall(equipped, slot); }

    boolean uninstall(Profile target, WeaponMod.Slot slot) {
        if (!unlocked(target)) return false;
        WeaponMod removed = carried.get(target).mods.remove(slot);
        if (removed==null) return false;
        if (slot==WeaponMod.Slot.ACTION) carried.get(target).resetAction();
        store(removed);
        return true;
    }
    boolean acquire(WeaponMod mod) {
        if(mod==null || !mod.availableInDemo()) return false;
        store(mod);
        return true;
    }
    boolean forge(WeaponMod first,WeaponMod second,WeaponMod result) {
        if(first==null || second==null || result==null || reserveCount(first)<1
                || reserveCount(second)<(first==second?2:1) || !result.availableInDemo()
                || result.quality.rank<=Math.max(first.quality.rank,second.quality.rank)
                || compatibleProfile(result)==null) return false;
        take(first);
        take(second);
        store(result);
        return true;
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
    void refill() {
        energyQuarters = capacity() * QUARTERS_PER_ENERGY;
    }
    boolean hasEnergy() { return energyQuarters > 0; }
    boolean spendEnergy(int amount) {
        if (amount <= 0) return false;
        long cost = (long) amount * QUARTERS_PER_ENERGY;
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
        combos.reset();
        resetShootingStreaks();
        lock=Math.max(lock,.18);
    }
    SwitchCombo.Move switchTo(Profile next) {
        if (equipped == next || !unlocked(next)) return null;
        var move = combos.preview(equipped, next);
        select(next);
        if (move != null) {
            combos.activate(move);
            overheat = 0;
            lock = move.perfect() ? 0 : Math.min(lock, .09);
            lock += move.automaticRounds() * SwitchCombo.AUTO_INTERVAL;
        }
        return move;
    }
    void advance(double dt) {
        advance(dt, false);
    }
    void advance(double dt, boolean continuousFire) {
        if (!Double.isFinite(dt) || dt <= 0) return;
        if (!continuousFire) combos.stopSpray();
        combos.advance(dt);
        for (var gun : carried.values()) gun.chamberTime = Math.max(0,gun.chamberTime-dt);
        double fixedTime = Math.min(overheat, dt);
        overheat -= fixedTime;
        double progress = talents.advance(dt, continuousFire, fixedTime);
        // Carry the fractional frame into the next rapid shot while the trigger is held.
        lock = continuousFire && (equipped == Profile.SMG || equipped == Profile.SNIPER) && lock > 0
                ? lock - progress : Math.max(0, lock - progress);
    }
    void storeParry(boolean perfect) {
        if (active(WeaponMod.Slot.ACTION) != WeaponMod.REVERSAL) return;
        Loadout gun = carried.get(equipped);
        gun.storedRounds = Math.min(6,gun.storedRounds + (perfect ? 3 : 1));
    }
    int storedRounds() { return carried.get(equipped).storedRounds; }
    double chamberTime() { return carried.get(equipped).chamberTime; }

    private int costQuarters(boolean savingPotion) {
        if (chamberTime() > 1e-9) return 0;
        if (slot.active(BattleSlot.Result.ARC)) return 0;
        if (combos.active() != null && combos.active().skill() == SwitchCombo.Skill.FREE) return 0;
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
        return shoot(practice,fullShield,moving,powerPotion,savingPotion,false);
    }
    ShotSpec shoot(boolean practice,boolean fullShield,boolean moving,boolean powerPotion,boolean savingPotion,
                   boolean freeFire) {
        return shoot(practice,fullShield,moving,powerPotion,savingPotion,freeFire,null);
    }
    ShotSpec shoot(boolean practice,boolean fullShield,boolean moving,boolean powerPotion,boolean savingPotion,
                   boolean freeFire, PlayerVitals fuelOnPress) {
        if(lock>1e-9 || combos.active() != null && combos.active().automaticRounds() > 0) return null;
        if (practicing != null && practice != practicing) resetShootingStreaks();
        practicing = practice;
        int cost=freeFire ? 0 : costQuarters(savingPotion);
        if (!practice && energyQuarters < cost && fuelOnPress != null
                && active(WeaponMod.Slot.ACTION) == WeaponMod.LAST_CHAMBER && fuelOnPress.fuelChamber()) {
            carried.get(equipped).chamberTime = 3;
            cost = 0;
        }
        if(!practice && energyQuarters<cost) {
            combos.stopSpray();
            lock=Profile.EMERGENCY.interval/talents.baseRate();
            return new ShotSpec(Profile.EMERGENCY,null,null,1,440,false,false,false,1,null,
                    talents.fire(Profile.EMERGENCY, 1),null);
        }
        return buildShot(practice,fullShield,moving,powerPotion,cost,false);
    }

    // Execute can lose its target before it fires. Only spend the reserve after launch.
    void automaticFired(ShotSpec spec, boolean practice) {
        var gun = carried.get(spec.profile());
        if (spec.storedRounds() > 0) gun.releaseRounds();
        advanceCounters(gun, spec.action(), spec.trajectory(), practice, spec.profile() != Profile.SHOTGUN);
    }

    private static void advanceCounters(Loadout gun, WeaponMod action, WeaponMod trajectory,
                                        boolean practice, boolean projectile) {
        if (action == WeaponMod.ALTERNATOR) {
            if (practice) gun.alternatingPracticeShots++;
            else gun.alternatingShots++;
        }
        if (projectile && trajectory == WeaponMod.HOMING_BEE) {
            if (practice) gun.practiceHomingShots++;
            else gun.homingShots++;
        }
        if (projectile && action == WeaponMod.HIVE_SCHEDULER) {
            if (practice) gun.practiceSchedulerShots++;
            else gun.schedulerShots++;
        }
    }

    // One attachment snapshot per automatic round. It is free and has no talent or combo round.
    ShotSpec automaticShot(boolean practice, boolean fullShield, boolean moving, boolean powerPotion) {
        return buildShot(practice,fullShield,moving,powerPotion,0,true);
    }

    private ShotSpec buildShot(boolean practice, boolean fullShield, boolean moving, boolean powerPotion,
                               int cost, boolean automatic) {
        WeaponMod action=active(WeaponMod.Slot.ACTION);
        Loadout gun=carried.get(equipped);
        double bonus=switch(action) {
            case POWER -> .20;
            case LIGHT -> -.05;
            case INTERLOCK -> fullShield ? .15 : 0;
            case LOW_ENERGY -> energyQuarters<60*QUARTERS_PER_ENERGY ? 1 : 0;
            case CONSTANT -> .20;
            case SHIELD_RESONANCE -> fullShield ? .20 : 0;
            case FULL_CHARGE -> energyQuarters*10>=capacity()*QUARTERS_PER_ENERGY*9 ? .20 : 0;
            case ALTERNATOR -> (practice ? gun.alternatingPracticeShots : gun.alternatingShots)%2==0 ? 1 : -1;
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
        double rawPower = 1 + bonus + (powerPotion ? .5 : 0);
        double power = bonus == -1 ? 0 : VolleyBudget.softCap(rawPower, 1.35, overflowRetention);
        boolean burning = gun.chamberTime > 1e-9;
        if (burning) power *= 1.5;
        double directPower = bonus == 1 ? Math.max(1.0, 1.60 / power) : 1;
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
        SwitchCombo.Round round = null;
        if (!automatic) {
            overheat = action == WeaponMod.HEAT_LOCK ? .30 : 0;
            if (!practice) {
                energyQuarters-=cost;
                if(cost>0 && action==WeaponMod.ECONOMY && ++gun.economyShots%3==0) restore(1);
            }
            round = combos.fire(equipped, nextUnlockedWeapon(), remainingEnergy() < 60);
            double switchRate = round.move() == null ? 1 : round.move().rate();
            lock += equipped.interval / (rate * talents.baseRate() * switchRate) + overheat;
        }
        WeaponMod impact=active(WeaponMod.Slot.IMPACT);
        boolean charged=false;
        if(impact==WeaponMod.THIRD && cost>0) {
            int count=practice?++gun.practiceShots:++gun.paidShots;
            charged=count%3==0;
        }
        // Area techniques do not launch projectiles or consume a scheduled bee.
        boolean projectile = !automatic || equipped != Profile.SHOTGUN;
        boolean homingBee=projectile && trajectory==WeaponMod.HOMING_BEE
                && ((practice ? gun.practiceHomingShots : gun.homingShots)+1)%3==0;
        boolean scheduledBee=projectile && action==WeaponMod.HIVE_SCHEDULER
                && ((practice ? gun.practiceSchedulerShots : gun.schedulerShots)+1)%4==0;
        if (!automatic) advanceCounters(gun,action,trajectory,practice,projectile);
        return new ShotSpec(equipped,trajectory,impact,power,velocity,charged,homingBee,scheduledBee,
                directPower,action,automatic ? ShootingTalents.Shot.NONE : talents.fire(equipped, rate),round,
                automatic ? gun.storedRounds : gun.releaseRounds(),burning);
    }

    java.util.function.Consumer<WeaponMod.Theme> onResonance = theme -> {};

    record Gun(Map<WeaponMod.Slot,WeaponMod> mods, int paidShots, int practiceShots, int alternatingShots,
               int alternatingPracticeShots, int economyShots, int homingShots, int practiceHomingShots,
               int schedulerShots, int practiceSchedulerShots, int storedRounds, double chamberTime) {
        Gun(Loadout g) {
            this(Map.copyOf(g.mods), g.paidShots, g.practiceShots, g.alternatingShots, g.alternatingPracticeShots,
                    g.economyShots, g.homingShots, g.practiceHomingShots, g.schedulerShots, g.practiceSchedulerShots, g.storedRounds, g.chamberTime);
        }

        Loadout loadout() {
            var g = new Loadout();
            g.mods.putAll(mods);
            g.storedRounds = Math.clamp(storedRounds,0,6);
            g.chamberTime = Math.clamp(chamberTime,0,3);
            g.paidShots = paidShots;
            g.practiceShots = practiceShots;
            g.alternatingShots = alternatingShots;
            g.alternatingPracticeShots = alternatingPracticeShots;
            g.economyShots = economyShots;
            g.homingShots = homingShots;
            g.practiceHomingShots = practiceHomingShots;
            g.schedulerShots = schedulerShots;
            g.practiceSchedulerShots = practiceSchedulerShots;
            return g;
        }
    }

    record State(Profile equipped, int energyQuarters, int baseCapacity, Map<Profile,Gun> carried,
                 Set<Profile> collected, Set<WeaponMod> collectedMods, Map<WeaponMod,Integer> reserve,
                 BattleSlot.State battleSlot) {
        State {
            if (!carried.containsKey(equipped) || !WEAPONS.containsAll(carried.keySet())
                    || carried.size() > CARRY_LIMIT || baseCapacity <= 0 || energyQuarters < 0
                    || battleSlot.remaining().size() != BattleSlot.Result.values().length)
                throw new IllegalArgumentException("Invalid loadout");
        }
    }

    State save() {
        var guns = new EnumMap<Profile,Gun>(Profile.class);
        carried.forEach((profile, gun) -> guns.put(profile, new Gun(gun)));
        return new State(equipped, energyQuarters, baseCapacity, java.util.Collections.unmodifiableMap(guns),
                Set.copyOf(collected), Set.copyOf(collectedMods), Map.copyOf(reserve), slot.save());
    }

    static WeaponState restore(State s) {
        var weapons = new WeaponState();
        weapons.carried.clear();
        weapons.collected.clear();
        s.carried.forEach((profile, gun) -> weapons.carried.put(profile, gun.loadout()));
        weapons.equipped = s.equipped;
        weapons.energyQuarters = s.energyQuarters;
        weapons.baseCapacity = s.baseCapacity;
        weapons.collected.addAll(s.collected);
        weapons.collectedMods.addAll(s.collectedMods);
        weapons.reserve.putAll(s.reserve);
        weapons.slot.restore(s.battleSlot);
        return weapons;
    }
}
