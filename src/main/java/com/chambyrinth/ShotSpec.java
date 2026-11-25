package com.chambyrinth;

/** Frozen configuration for one trigger pull. All pellets from the volley share a damage ledger. */
record ShotSpec(WeaponState.Profile profile, WeaponMod trajectory, WeaponMod impact, double power,
                double speed, boolean thirdCharge, boolean homingBee, boolean scheduledBee, double directPower) {
    ShotSpec(WeaponState.Profile profile, WeaponMod trajectory, WeaponMod impact, double power,
             double speed, boolean thirdCharge) {
        this(profile,trajectory,impact,power,speed,thirdCharge,false,false,1);
    }
    static ShotSpec plain(WeaponState.Profile p) { return new ShotSpec(p,null,null,1,440,false); }
    int branches() { return trajectory==WeaponMod.SPLITTER?3:1; }
    int extraBees() { return trajectory==WeaponMod.SWARM_VOLLEY?3:0; }
    int projectiles() { return profile.pellets*branches()+extraBees()+(homingBee?1:0)+scheduledBees(); }
    int scheduledBees() { return scheduledBee ? profile.pellets : 0; }
    double baseDamage() { return profile.damage*profile.pellets*power; }
    double bulletPower() {
        return (trajectory==WeaponMod.MAGNET_STORM?.90:1)*(impact==WeaponMod.RESONANCE?.90:1);
    }
    double range() {
        double multiplier=switch(trajectory) {
            case FOCUS -> profile==WeaponState.Profile.SHOTGUN?1.50:1.0;
            case RAIL, MAGNET_STORM -> 1.30;
            case TRACER -> 1.10;
            case null, default -> 1.0;
        };
        return profile.range*multiplier*(impact==WeaponMod.RESONANCE?1.50:1);
    }
    double radius() {
        double multiplier=switch(trajectory) {
            case HEAVY -> 1.35;
            case MAGNET_NOZZLE -> 1.15;
            case null, default -> 1;
        };
        return multiplier*(impact==WeaponMod.PRECISION && profile==WeaponState.Profile.PISTOL?1.50:1);
    }
    int bounces() {
        return trajectory==WeaponMod.DOUBLE_BOUNCE?2:trajectory==WeaponMod.RICOCHET?1:0;
    }
    int penetrations() {
        return switch(trajectory) {
            case SUPER_PIERCE, LONG_BARREL -> Integer.MAX_VALUE;
            case PIERCE -> 1;
            case null, default -> 0;
        };
    }
    double direction(int pellet,int branch) {
        double spread=profile.offsetDegrees(pellet)*(trajectory==WeaponMod.FOCUS?.75:spreadMultiplier());
        return spread+(trajectory==WeaponMod.SPLITTER?(branch-1)*7:0);
    }
    double spreadMultiplier() { return trajectory==WeaponMod.DENSE_FORMATION?.80:1; }
    double share(int branch) { return trajectory==WeaponMod.SPLITTER && branch!=1?.25:trajectory==WeaponMod.SPLITTER?.5:1; }
}
