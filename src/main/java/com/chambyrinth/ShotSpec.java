package com.chambyrinth;

/** The weapon and character use the same unmodified pellet roll, then scale independently. */
record ShotSpec(WeaponState.Profile profile, WeaponMod trajectory, WeaponMod impact, double power,
                double speed, boolean thirdCharge, boolean homingBee, boolean scheduledBee, double directPower,
                WeaponMod action, ShootingTalents.Shot talents, SwitchCombo.Round round,
                int storedRounds, boolean burning, Extras extras) {
    record Extras(java.util.Set<ModLink> links, boolean fullShield, boolean hot, boolean pulse,
                  boolean needles, boolean bees, boolean wings, int prisms, ModLink prismLink) {
        static final Extras NONE=new Extras(java.util.Set.of(),false,false,false,false,false,false,0,null);
    }
    boolean linked(ModLink link) { return extras.links.contains(link); }
    ShotSpec(WeaponState.Profile profile, WeaponMod trajectory, WeaponMod impact, double power,
             double speed, boolean thirdCharge, boolean homingBee, boolean scheduledBee, double directPower,
             WeaponMod action, ShootingTalents.Shot talents, SwitchCombo.Round round,
             int storedRounds, boolean burning) {
        this(profile,trajectory,impact,power,speed,thirdCharge,homingBee,scheduledBee,directPower,action,
                talents,round,storedRounds,burning,Extras.NONE);
    }
    ShotSpec(WeaponState.Profile profile, WeaponMod trajectory, WeaponMod impact, double power,
             double speed, boolean thirdCharge, boolean homingBee, boolean scheduledBee, double directPower,
             WeaponMod action, ShootingTalents.Shot talents, SwitchCombo.Round round) {
        this(profile,trajectory,impact,power,speed,thirdCharge,homingBee,scheduledBee,directPower,action,talents,round,0,false);
    }
    ShotSpec echo() {
        return new ShotSpec(profile,trajectory,impact,power*.4,speed,thirdCharge,homingBee,scheduledBee,
                directPower,action,ShootingTalents.Shot.NONE,round,storedRounds,burning,extras);
    }
    private static final int BASE_CHARACTER_DAMAGE = 1;

    ShotSpec(WeaponState.Profile profile, WeaponMod trajectory, WeaponMod impact, double power,
             double speed, boolean thirdCharge, boolean homingBee, boolean scheduledBee, double directPower,
             WeaponMod action) {
        this(profile,trajectory,impact,power,speed,thirdCharge,homingBee,scheduledBee,directPower,action,ShootingTalents.Shot.NONE,null);
    }
    ShotSpec(WeaponState.Profile profile, WeaponMod trajectory, WeaponMod impact, double power,
             double speed, boolean thirdCharge) {
        this(profile,trajectory,impact,power,speed,thirdCharge,false,false,1,null);
    }
    ShotSpec(WeaponState.Profile profile, WeaponMod trajectory, WeaponMod impact, double power,
             double speed, boolean thirdCharge, boolean homingBee, boolean scheduledBee, double directPower) {
        this(profile,trajectory,impact,power,speed,thirdCharge,homingBee,scheduledBee,directPower,null);
    }
    static ShotSpec plain(WeaponState.Profile p) {
        return new ShotSpec(p,null,null,1,p==WeaponState.Profile.SNIPER?550:440,false);
    }
    SwitchCombo.Move move() { return round == null ? null : round.move(); }
    boolean uses(SwitchCombo.Skill skill) { return move() != null && move().skill() == skill; }
    int branches() { return profile != WeaponState.Profile.SNIPER && trajectory == WeaponMod.SPLITTER ? 3 : 1; }
    int burstCount() { return profile == WeaponState.Profile.PISTOL && action == WeaponMod.SHORT_BURST ? 3 : 1; }
    double burstShare() { return burstCount() == 1 ? 1 : .45; }
    int extraBees() { return profile != WeaponState.Profile.SNIPER && trajectory == WeaponMod.SWARM_VOLLEY ? 3 : 0; }
    boolean launchesHomingBee() { return profile != WeaponState.Profile.SNIPER && homingBee; }
    int projectiles() { return profile.pellets*branches()*burstCount()+extraBees()+(launchesHomingBee()?1:0)+scheduledBees()+storedRounds; }
    boolean splitsInFlight() { return profile != WeaponState.Profile.SNIPER && trajectory == WeaponMod.DELAYED_SPLIT; }
    int scheduledBees() { return profile != WeaponState.Profile.SNIPER && scheduledBee ? profile.pellets : 0; }
    /** Weapon-only basis for attachment effects, before critical hits. */
    double baseDamage() { return profile.damage*profile.pellets*power; }
    double characterDamage(boolean critical) {
        return characterDamage(null, critical);
    }
    double characterDamage(Object target, boolean critical) {
        return (BASE_CHARACTER_DAMAGE + talents.bonusFor(target)) * WeaponState.Profile.criticalMultiplier(critical);
    }
    double mainDamageMultiplier() {
        double boost = move() == null ? 1 : move().damageMultiplier();
        if (profile != WeaponState.Profile.SNIPER) return boost;
        int bonus = switch (trajectory) {
            case SPLITTER, DELAYED_SPLIT, SWARM_VOLLEY -> trajectory.sniperDamageBonus();
            case HOMING_BEE -> homingBee ? trajectory.sniperDamageBonus() : 0;
            case null, default -> 0;
        };
        if (scheduledBee) bonus += WeaponMod.HIVE_SCHEDULER.sniperDamageBonus();
        return (1 + bonus / 100.0) * boost;
    }
    int sniperImpactBonus(boolean bounced) {
        if (profile != WeaponState.Profile.SNIPER) return 0;
        return switch (impact) {
            case SHRAPNEL -> impact.sniperDamageBonus();
            case WALL_CATALYST -> bounced ? impact.sniperDamageBonus() : 0;
            case null, default -> 0;
        };
    }
    double bulletPower() {
        return (trajectory==WeaponMod.MAGNET_STORM?.90:1);
    }
    double range() {
        double multiplier=switch(trajectory) {
            case FOCUS -> profile==WeaponState.Profile.SHOTGUN?1.50:1.0;
            case RAIL, MAGNET_STORM -> 1.30;
            case TRACER -> 1.10;
            case null, default -> 1.0;
        };
        return profile.range*multiplier*(impact==WeaponMod.RESONANCE?1.20:1);
    }
    double flightTime() {
        double multiplier=switch(trajectory) {
            case FOCUS -> profile==WeaponState.Profile.SHOTGUN?1.50:1.0;
            case RAIL, MAGNET_STORM -> 1.30;
            case TRACER -> 1.10;
            case null, default -> 1.0;
        };
        return profile.range/(profile==WeaponState.Profile.SNIPER?550.0:440.0)
                *multiplier*(impact==WeaponMod.RESONANCE?1.20:1);
    }
    double flightDistance() { return flightTime()*speed; }
    double radius() {
        double multiplier=switch(trajectory) {
            case HEAVY -> 1.25;
            case null, default -> 1;
        };
        return multiplier*(impact==WeaponMod.PRECISION && profile==WeaponState.Profile.PISTOL?1.50:1);
    }
    int bounces() {
        return trajectory==WeaponMod.DOUBLE_BOUNCE?2:trajectory==WeaponMod.RICOCHET
                || thirdCharge && linked(ModLink.MIRROR) ? 1 : 0;
    }
    int penetrations() {
        if (uses(SwitchCombo.Skill.PIERCE)) return Integer.MAX_VALUE;
        return switch(trajectory) {
            case SUPER_PIERCE, LONG_BARREL -> Integer.MAX_VALUE;
            case PIERCE -> 1;
            case null, default -> 0;
        };
    }
    double direction(int pellet,int branch) {
        return direction(pellet,branch,0);
    }
    double direction(int pellet,int branch,int burst) {
        double spread=profile.offsetDegrees(pellet)*(trajectory==WeaponMod.FOCUS?.75:spreadMultiplier());
        if (uses(SwitchCombo.Skill.FOCUS)) spread *= move().perfect() ? .25 : .55;
        return spread+(branches()>1?(branch-1)*7:0)+(burstCount()>1?(burst-1)*7:0);
    }
    double spreadMultiplier() { return trajectory==WeaponMod.DENSE_FORMATION?.80:1; }
    double share(int branch) { return branches() == 1 ? 1 : branch == 1 ? .5 : .25; }
}
