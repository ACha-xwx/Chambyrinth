package com.chambyrinth;

import java.util.List;
import static com.chambyrinth.WeaponState.Profile;
import static com.chambyrinth.WeaponState.Profile.*;

/** A developer preset previews exactly the guns and slots the button will change. */
record DeveloperLoadout(Profile main, Profile spare, ModLink link, List<WeaponMod> parts) {
    static DeveloperLoadout technique(WeaponState guns, SwitchCombo.Skill skill) {
        Profile start=skill.from;
        if (start==null) {
            // The sniper scopes on secondary fire. Prefer an existing shield gun.
            start=guns.equipped();
            if (start==SNIPER || start==skill.to) start=guns.nextUnlockedWeapon();
            if (start==SNIPER || start==skill.to) start=backup(skill.to);
        }
        return new DeveloperLoadout(start,skill.to,null,List.of());
    }

    static DeveloperLoadout recipe(WeaponState guns, ModLink link) {
        var main=guns.equipped();
        var spare=guns.canSwitchWeapon()?guns.nextUnlockedWeapon():backup(main);
        var parts=link.parts;
        // A sniper converts Swarm Volley into raw damage and cannot launch a fire bee.
        if (link==ModLink.FLAME && spare==SNIPER) parts=parts.reversed();
        return new DeveloperLoadout(main,spare,link,parts);
    }

    private static Profile backup(Profile gun) { return gun==PISTOL?SHOTGUN:PISTOL; }
    private boolean split() { return parts.size()==2; }
    private boolean needsPair() { return link==null || split() || link==ModLink.MATRIX; }

    String preview() {
        if (link==null) return "起手  "+main.displayName+"   →   切入  "+spare.displayName;
        if (split()) return main.displayName+" · "+parts.getFirst().name+"     "+spare.displayName+" · "+parts.getLast().name;
        return main.displayName+" · "+link.recipe();
    }

    String note() {
        if (link==ModLink.GHOST && main==SNIPER) return "狙击枪会把归巢蜂转为增伤，试招请先换枪。";
        if (link==ModLink.MATRIX) return "快切至"+spare.displayName+"时释放已蓄好的棱镜。";
        return link==null ? "按原条件触发战技，换下的枪械配件退回库存。"
                : "缺件免费补齐，换下的配件退回库存。";
    }

    void apply(WeaponState guns) {
        if (needsPair()) {
            for (var gun:List.of(main,spare)) {
                if (guns.unlocked(gun) || guns.unlock(gun)) continue;
                var removed=guns.unlockedWeapons().stream().filter(p -> p!=main && p!=spare)
                        .findFirst().orElseThrow();
                if (!guns.replaceForTesting(removed,gun)) throw new IllegalStateException("Unable to equip "+gun);
            }
        }
        guns.select(main);
        guns.combos.reset();
        if (split()) {
            // Moving the two pieces apart also removes a previous triple that would override the pair.
            removeIfInstalled(guns,main,parts.getLast());
            removeIfInstalled(guns,spare,parts.getFirst());
        }
        for (int i=0;i<parts.size();i++) {
            var gun=split() && i==1 ? spare : main;
            var mod=parts.get(i);
            if (guns.installed(gun,mod.slot)==mod) continue;
            if (guns.reserveCount(mod)==0) guns.acquire(mod);
            if (!guns.install(gun,mod)) throw new IllegalStateException("Unable to install "+mod);
        }
    }

    private static void removeIfInstalled(WeaponState guns,Profile gun,WeaponMod mod) {
        if (guns.installed(gun,mod.slot)==mod) guns.uninstall(gun,mod.slot);
    }
}
