package com.chambyrinth;

import java.util.Set;
import org.junit.jupiter.api.Test;

import static com.chambyrinth.WeaponMod.*;
import static com.chambyrinth.WeaponState.Profile.*;
import static org.junit.jupiter.api.Assertions.*;

class DeveloperLoadoutTest {
    @Test void allTechniquesHandleAnyStarterAndPreviouslyDiscardedGuns() {
        for (var first:WeaponState.WEAPONS) for (var second:WeaponState.WEAPONS) {
            if (first==second) continue;
            var guns=new WeaponState();
            if (first!=PISTOL) guns.unlock(first);
            if (second!=PISTOL && !guns.unlock(second)) guns.replaceForTesting(PISTOL,second);
            guns.select(first);
            int[] activated={0};
            guns.combos.onActivated=skill -> activated[0]++;
            for (var skill:SwitchCombo.Skill.values()) {
                DeveloperLoadout.technique(guns,skill).apply(guns);
                assertEquals(2,guns.unlockedWeapons().size());
                assertEquals(skill.to,guns.nextUnlockedWeapon());
                if (skill.from!=null) assertEquals(skill.from,guns.equipped());
                else assertNotEquals(SNIPER,guns.equipped());
                assertNull(guns.combos.active());
                assertNull(guns.combos.preview(guns.equipped(),skill.to));
                assertEquals(0,activated[0]);
            }
        }
    }

    @Test void everyRecipeCanBeAppliedTwiceWithoutDuplicatingInventory() {
        for (var main:WeaponState.WEAPONS) {
            var guns=new WeaponState();
            if (main!=PISTOL) guns.unlock(main);
            guns.select(main);
            for (var link:ModLink.values()) {
                var plan=DeveloperLoadout.recipe(guns,link);
                plan.apply(guns);
                assertEquals(main,guns.equipped());
                assertTrue(ModLink.active(guns,main).contains(link),link.title);
                var spare=guns.nextUnlockedWeapon();
                for (var part:link.parts) {
                    if (link.parts.size()==2)
                        assertNotEquals(guns.installed(main,part.slot)==part,guns.installed(spare,part.slot)==part);
                    else assertEquals(part,guns.installed(main,part.slot));
                }
                var saved=guns.save();
                plan.apply(guns);
                assertEquals(saved,guns.save());
            }
        }
    }

    @Test void preservesUnrelatedSlotsMovesExistingCopiesAndReturnsDisplacedParts() {
        var guns=new WeaponState();
        guns.install(AIR_FUEL);
        guns.install(SWARM_VOLLEY);
        guns.install(PARASITE);
        guns.unlock(SMG);
        guns.install(SMG,HEAVY);
        guns.install(SMG,ECONOMY);
        DeveloperLoadout.recipe(guns,ModLink.FLAME).apply(guns);
        assertEquals(AIR_FUEL,guns.installed(Slot.ACTION));
        assertEquals(PARASITE,guns.installed(Slot.IMPACT));
        assertNull(guns.installed(Slot.TRAJECTORY));
        assertEquals(SWARM_VOLLEY,guns.installed(SMG,Slot.TRAJECTORY));
        assertEquals(ECONOMY,guns.installed(SMG,Slot.ACTION));
        assertEquals(Set.of(HEAVY),guns.reserveMods());
        assertEquals(1,guns.reserveSize());
        assertFalse(ModLink.QUEEN.matches(guns,PISTOL));
        DeveloperLoadout.technique(guns,SwitchCombo.Skill.PIERCE).apply(guns);
        assertEquals(Set.of(SHOTGUN,SNIPER),guns.unlockedWeapons());
        assertEquals(5,guns.reserveSize());
        assertEquals(WeaponState.CAPACITY,guns.energy());
    }

    @Test void oneGunGetsBackupOnlyWhenItIsRequired() {
        var guns=new WeaponState();
        DeveloperLoadout.recipe(guns,ModLink.GHOST).apply(guns);
        assertEquals(Set.of(PISTOL),guns.unlockedWeapons());
        DeveloperLoadout.recipe(guns,ModLink.MATRIX).apply(guns);
        assertEquals(SHOTGUN,guns.nextUnlockedWeapon());
        var sniper=new WeaponState();
        sniper.unlock(SNIPER);
        DeveloperLoadout.recipe(sniper,ModLink.FLAME).apply(sniper);
        assertEquals(SWARM_VOLLEY,sniper.installed(Slot.TRAJECTORY));
        assertEquals(AIR_FUEL,sniper.installed(SNIPER,Slot.ACTION));
    }
}
