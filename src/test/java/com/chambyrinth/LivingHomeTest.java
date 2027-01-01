package com.chambyrinth;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

import static com.chambyrinth.PlayerProfile.Cause.*;
import static com.chambyrinth.PlayerProfile.Outcome.DEFEAT;
import static com.chambyrinth.PlayerProfile.Outcome.WIN_LOOP1;
import static com.chambyrinth.PlayerProfile.Outcome.WIN_LOOP2;
import static com.chambyrinth.ResidentBubbleLines.Role.*;
import static com.chambyrinth.RoomResident.Phase.*;
import static com.chambyrinth.WeaponState.Profile.*;
import static org.junit.jupiter.api.Assertions.*;

class LivingHomeTest {
    private final PlayerProfile profile = new PlayerProfile();
    private final WeaponState guns = new WeaponState();

    private String line(ResidentBubbleLines.Role role, int stage) {
        var text = ResidentBubbleLines.pick(role, profile, stage, CampaignLoop.FIRST, guns);
        assertTrue(text.length() <= 18);
        return text;
    }

    private String ahe(PlayerProfile.Outcome outcome, PlayerProfile.Cause cause, int stage) {
        profile.lastRun = new PlayerProfile.LastRun(outcome, false, outcome == WIN_LOOP2 ? 2 : 1,
                stage, cause, "", false, false, 90);
        return line(AHE_HOME, 1);
    }

    @Test void aheRemembersVictoriesAndGivesCauseSpecificAdviceBeforeStageAdvice() {
        assertTrue(line(AHE_HOME, 1).contains("老麦"));
        assertTrue(ahe(WIN_LOOP2, NONE, 5).contains("天亮"));
        assertTrue(ahe(WIN_LOOP1, NONE, 5).contains("灯还亮"));
        assertTrue(ahe(DEFEAT, MIMIC, 4).contains("箱盖"));
        var dealer = ahe(DEFEAT, BOSS, 3);
        assertTrue(dealer.contains("靶盘") && dealer.contains("炉心"));
        assertTrue(ahe(DEFEAT, BOSS, 4).contains("亮轴"));
        assertTrue(ahe(DEFEAT, BOSS, 5).contains("毒"));
        for (var cause : Set.of(POISON, TRAP, FIRE)) assertTrue(ahe(DEFEAT, cause, 4).contains("脚下"));
        assertTrue(ahe(DEFEAT, ENEMY, 3).contains("叫船"));
        assertTrue(ahe(DEFEAT, ENEMY, 2).contains("回来就好"));
    }

    @Test void masterReactsToCurrentLoadoutStageAndJackpot() {
        assertTrue(line(MASTER_WORKSHOP, 1).contains("摇杆"));
        ahe(DEFEAT, ENEMY, 1);
        assertTrue(line(MASTER_WORKSHOP, 1).contains("别灰心"));
        for (var part : Set.of(WeaponMod.POWER, WeaponMod.FUSE, WeaponMod.SPLITTER)) assertTrue(guns.receive(part));
        assertTrue(line(MASTER_WORKSHOP, 1).contains("共鸣"));
        assertTrue(line(MASTER_WORKSHOP, 3).contains("试炼"));
        assertTrue(line(MASTER_WORKSHOP, 4).contains("磨坊"));
        assertTrue(line(MASTER_WORKSHOP, 5).contains("失形之心"));
        profile.lastRun = new PlayerProfile.LastRun(DEFEAT, false, 1, 2, ENEMY, "", true, false, 60);
        assertTrue(line(MASTER_WORKSHOP, 5).contains("九格"));
    }

    @Test void normalSelectionReplacesOnlyTheStarterAndSurvivesRestore() {
        assertFalse(guns.selectStarter(SMG, profile, false));
        profile.weapons.addAll(WeaponState.WEAPONS);
        assertFalse(guns.selectStarter(EMERGENCY, profile, false));
        assertTrue(guns.selectStarter(SHOTGUN, profile, false));
        assertTrue(guns.selectStarter(SMG, profile, false));
        assertEquals(SMG, profile.preferredStarterWeapon);
        var restored = WeaponState.restore(guns.save());
        assertEquals(Set.of(SMG), restored.unlockedWeapons());
        assertEquals(SMG, restored.equipped());
        assertFalse(restored.collected(PISTOL));
        assertFalse(restored.collected(SHOTGUN));
        assertTrue(restored.unlock(PISTOL));
        assertFalse(restored.selectStarter(SNIPER, profile, false));
    }

    @Test void starterChangesAreBlockedByAnInstalledModOrSecondGun() {
        profile.weapons.add(SMG);
        assertTrue(guns.canSelectStarter(SMG, profile, false));
        assertTrue(guns.receive(WeaponMod.POWER));
        assertFalse(guns.canSelectStarter(SMG, profile, false));
        assertFalse(guns.selectStarter(SMG, profile, false));

        var dual = new WeaponState();
        assertTrue(dual.unlock(SHOTGUN));
        assertFalse(dual.canSelectStarter(SMG, profile, false));
        assertFalse(dual.selectStarter(SMG, profile, false));
    }

    @Test void deskIsReachableFromEverySideAndOutsideTheEastLane() {
        var desk = StageBuilder.homeStationAnchor("home-codex-desk", -68, 78, 115);
        assertEquals(-29, desk.getX());
        assertEquals(88, desk.getY());
        assertEquals(58, StageBuilder.DESK_REACH);
        for (int[] at : new int[][]{{-29, 50}, {-29, 119}, {-76, 88}, {18, 88}})
            assertTrue(desk.distance(at[0], at[1]) < StageBuilder.DESK_REACH);
        // The nearest point bounds the distance for the entire continuous corridor.
        assertTrue(desk.distance(Math.clamp(desk.getX(), 0, 216), Math.clamp(desk.getY(), -28, 28))
                > StageBuilder.DESK_REACH);
    }

    @Test void dailyPreviewCannotChangePistolOrNormalPreference() {
        profile.weapons.add(SNIPER);
        profile.preferredStarterWeapon = SNIPER;
        assertFalse(guns.selectStarter(profile.preferredStarterWeapon, profile, true));
        assertEquals(PISTOL, guns.equipped());
        assertEquals(Set.of(PISTOL), guns.unlockedWeapons());
        assertEquals(SNIPER, profile.preferredStarterWeapon);
    }

    @Test void earlyChestRerollsEvenWhenAlreadyPreparedWithTheChosenStarter() {
        profile.weapons.addAll(WeaponState.WEAPONS);
        for (var starter : WeaponState.WEAPONS) {
            var guns = new WeaponState();
            assertTrue(guns.selectStarter(starter, profile, false));
            var economy = new RunEconomy(42, new PlayerVitals(guns), guns, ignored -> {});
            var kind = RunEconomy.ChestKind.NORMAL;
            economy.prepareChest(1, 3, kind).weapon = starter;
            var reward = economy.chest(1, 3, kind).weapon;
            assertNotNull(reward);
            assertNotEquals(starter, reward);
            assertEquals(Set.of(starter, reward), guns.unlockedWeapons());
        }
    }

    @Test void everyKeepsakeLeavesTheWholeEastLaneClear() {
        assertEquals(6, HomeKeepsakes.ALL.size());
        assertEquals(EnumSet.allOf(PlayerProfile.Keepsake.class),
                HomeKeepsakes.ALL.stream().map(HomeKeepsakes.Display::key).collect(Collectors.toSet()));
        var lane = new SolidBounds(0, -28, 216, 56);
        for (var d : HomeKeepsakes.ALL) {
            assertTrue(IndoorPlan.HOME.hasFloor(d.x(), d.y()));
            assertFalse(new SolidBounds(d.x()-d.width()/2, d.y()-d.height()/2, d.width(), d.height()).overlaps(lane));
            if (d.solid() != null) assertFalse(d.solid().overlaps(lane));
            double dx = d.x() - Math.clamp(d.x(), 0, 216);
            double dy = d.y() - Math.clamp(d.y(), -28, 28);
            assertTrue(Math.hypot(dx, dy) > HomeKeepsakes.REACH);
            assertFalse(d.memory().isBlank() || d.condition().isBlank());
        }
    }

    @Test void entryFadeHoldCooldownAndProximityAreIndependentOfInvalidTicks() {
        var clock = new RoomResident.BubbleClock();
        for (double dt : new double[]{Double.NaN, 0, -1, Double.POSITIVE_INFINITY}) clock.tick(dt, 0);
        clock.tick(.79, 116);
        assertEquals(IDLE, clock.phase());
        clock.tick(.01, 116);
        assertEquals(FADE_IN, clock.phase());
        clock.tick(.125, 116);
        assertEquals(.5, clock.opacity(), 1e-8);
        clock.tick(.125, 116);
        assertEquals(HOLD, clock.phase());
        clock.tick(3.6, 116);
        assertEquals(FADE_OUT, clock.phase());
        clock.tick(.45, 0);
        assertEquals(COOLDOWN, clock.phase());
        assertEquals(0, clock.opacity());
        clock.tick(9, 0);
        assertEquals(IDLE, clock.phase());
        clock.tick(1, 116);
        assertEquals(IDLE, clock.phase());
        clock.tick(.1, 115);
        assertEquals(FADE_IN, clock.phase());
    }
}
