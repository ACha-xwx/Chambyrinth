package cn.zheguang.demo;

/** Frozen configuration for one trigger pull. All pellets from the volley share a damage ledger. */
record ShotSpec(WeaponState.Profile profile, WeaponMod trajectory, WeaponMod impact, double power,
                double speed, boolean thirdCharge) {
    static ShotSpec plain(WeaponState.Profile p) { return new ShotSpec(p,null,null,1,440,false); }
    int branches() { return trajectory==WeaponMod.SPLITTER?3:1; }
    int extraBees() { return trajectory==WeaponMod.SWARM_VOLLEY?3:0; }
    int projectiles() { return profile.pellets*branches()+extraBees(); }
    double baseDamage() { return profile.damage*profile.pellets*power; }
    double range() {
        return profile.range*switch(trajectory) {
            case FOCUS -> profile==WeaponState.Profile.SHOTGUN?1.25:1.0;
            case LONG_BARREL -> 1.30;
            case RAIL -> 1.10;
            case null, default -> 1.0;
        };
    }
    double radius() {
        return switch(trajectory) {
            case HEAVY -> 1.35;
            case MAGNET_NOZZLE -> 1.15;
            case null, default -> 1;
        };
    }
    int wallBounces() {
        return trajectory==WeaponMod.DOUBLE_BOUNCE?2:trajectory==WeaponMod.RICOCHET?1:0;
    }
    int penetrations() {
        return trajectory==WeaponMod.SUPER_PIERCE?2:trajectory==WeaponMod.PIERCE?1:0;
    }
    double direction(int pellet,int branch) {
        double spread=profile.offsetDegrees(pellet)
                *(trajectory==WeaponMod.FOCUS && profile==WeaponState.Profile.SHOTGUN?.75:1);
        return spread+(trajectory==WeaponMod.SPLITTER?(branch-1)*7:0);
    }
    double share(int branch) { return trajectory==WeaponMod.SPLITTER && branch!=1?.25:trajectory==WeaponMod.SPLITTER?.5:1; }
}
