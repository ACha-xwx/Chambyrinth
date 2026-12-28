package com.chambyrinth;

import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.*;

class CombatLoadoutHudTest {
    @BeforeAll static void init() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
    }

    @Test void smgIconUsesTheHorizontalWeaponSprite() throws Exception {
        onFx(options -> {
            var art = new PixelArt();
            var smg = WeaponState.Profile.SMG;
            assertSame(art.weapon(smg), art.weaponIcon(smg));
        });
    }

    @Test void dashWipeFillsClockwiseAndCompletesUnderIceLock() throws Exception {
        onFx(options -> {
            var hud = new CombatLoadoutHud("System", new PixelArt());
            var weapons = new WeaponState();
            var vitals = new PlayerVitals(weapons);
            var economy = new RunEconomy(0, vitals, weapons, amount -> {});
            var reflect = new ReflectShield(weapons);
            var dash = new DashState();
            assertTrue(dash.start(1, 0));
            assertTrue(reflect.start(new Point2D(1, 0), false));
            double quarter = DashState.COOLDOWN / 4;

            hud.update(0, weapons, reflect, dash, economy, vitals, false, false, options);
            var start = dashFace(hud);
            for (int step = 1; step <= 4; step++) {
                dash.advance(quarter);
                hud.update(quarter, weapons, reflect, dash, economy, vitals, false, false, options);
                var now = dashFace(hud);
                int[][] quadrants = {{86, 160}, {86, 168}, {70, 170}, {68, 160}};
                for (int index = 0; index < quadrants.length; index++) {
                    int x = quadrants[index][0], y = quadrants[index][1];
                    int before = start.getPixelReader().getArgb(x, y);
                    int current = now.getPixelReader().getArgb(x, y);
                    if (index < step) assertNotEquals(before, current, "swept quadrant " + index);
                    else assertEquals(before, current, "unreached quadrant " + index);
                }
            }

            var ready = dashFace(hud);
            assertTrue(hud.getAccessibleText().contains("右键盾 举盾 82%"));
            assertTrue(hud.getAccessibleText().contains("冲刺 就绪"));
            hud.update(0, weapons, reflect, dash, economy, vitals, true, false, options);
            assertNotEquals(ready.getPixelReader().getArgb(74, 168), dashFace(hud).getPixelReader().getArgb(74, 168));
            assertTrue(hud.getAccessibleText().contains("冰冻锁定"));
            assertTrue(hud.getAccessibleText().contains("右键盾 举盾 82%"));
        });
    }

    @Test void standbyBadgeWarnsOnlyBelowQuarterChargeAndMatchesBrokenShield() throws Exception {
        onFx(options -> {
            var hud = new CombatLoadoutHud("System", new PixelArt());
            var weapons = new WeaponState();
            var vitals = new PlayerVitals(weapons);
            var economy = new RunEconomy(0, vitals, weapons, amount -> {});
            var shield = new ReflectShield(weapons);
            var dash = new DashState();
            for (int remaining : new int[]{25, 24, 0}) {
                shield.reset();
                assertTrue(shield.start(Point2D.ZERO, false));
                shield.advance((82 - remaining) / 45.);
                shield.release();
                shield.advance(.25);
                assertFalse(shield.raised());
                assertEquals(remaining == 0, shield.broken());
                hud.update(0, weapons, shield, dash, economy, vitals, false, false, options);
                assertEquals(Color.web(remaining < 25 ? "#FF7B92" : "#92B6D6"),
                        dashFace(hud).getPixelReader().getColor(36, 4), "charge " + remaining);
            }
        });
    }

    @Test void equipmentReadoutReportsRulesAndKeepsAStableEnergyAnchor() throws Exception {
        onFx(options -> {
            var hud = new CombatLoadoutHud("System", new PixelArt());
            var weapons = new WeaponState();
            var vitals = new PlayerVitals(weapons);
            var economy = new RunEconomy(0, vitals, weapons, amount -> {});
            var reflect = new ReflectShield(weapons);
            var dash = new DashState();
            var anchor = hud.energyAnchor().getBoundsInParent();
            weapons.increaseCapacity();
            economy.putInBelt(RunEconomy.Potion.ENERGY_SMALL);
            hud.update(0, weapons, reflect, dash, economy, vitals, false, false, options);
            assertTrue(hud.getAccessibleText().contains("340/340"));
            assertFalse(hud.getAccessibleText().contains("Q 换枪"));
            assertTrue(hud.getAccessibleText().contains("小瓶能量药 已满"));
            var readyShield = dashFace(hud).getPixelReader().getColor(42, 78);

            assertTrue(weapons.spendEnergy(340));
            hud.update(0, weapons, reflect, dash, economy, vitals, false, false, options);
            assertTrue(hud.getAccessibleText().contains("0/340 应急弹"));
            assertTrue(hud.getAccessibleText().contains("右键盾 就绪 100%"));
            assertTrue(hud.getAccessibleText().contains("小瓶能量药 ×1"));
            var depletedShield = dashFace(hud).getPixelReader().getColor(42, 78);
            assertEquals(readyShield, depletedShield);
            assertTrue(reflect.start(javafx.geometry.Point2D.ZERO, false));
            reflect.advance(2);
            reflect.advance(.6);
            hud.update(0, weapons, reflect, dash, economy, vitals, false, false, options);
            assertTrue(hud.getAccessibleText().contains("破盾 6.4s"));
            assertEquals(anchor, hud.energyAnchor().getBoundsInParent());
            assertEquals(172, hud.getLayoutBounds().getWidth());
            assertEquals(354, hud.getLayoutBounds().getHeight());

            hud.update(0, weapons, reflect, dash, economy, vitals, false, true, options);
            assertTrue(hud.getAccessibleText().contains("0/340 试射免费"));
        });
    }

    @Test void hintsTrackTheActualModAndSecondaryAction() throws Exception {
        onFx(options -> {
            var weapons = new WeaponState();
            var hint = new CombatModHint("System", weapons);
            assertTrue(weapons.install(WeaponMod.POWER));
            hint.update(0, weapons);
            assertTrue(hint.isVisible());
            assertTrue(hint.getAccessibleText().contains(WeaponMod.POWER.description));
            weapons.unlock(WeaponState.Profile.SMG);
            weapons.select(WeaponState.Profile.SMG);
            hint.update(0, weapons);
            assertFalse(hint.isVisible());
            weapons.select(WeaponState.Profile.PISTOL);
            hint.update(0, weapons);
            assertFalse(hint.isVisible());
            assertTrue(weapons.install(WeaponMod.LIGHT));
            hint.update(0, weapons);
            assertTrue(hint.isVisible());
            assertTrue(weapons.uninstall(WeaponMod.LIGHT.slot));
            hint.update(0, weapons);
            assertFalse(hint.isVisible());
            assertNull(hint.getAccessibleText());

            var hud = new CombatLoadoutHud("System", new PixelArt());
            var vitals = new PlayerVitals(weapons);
            assertTrue(weapons.replaceWeapon(WeaponState.Profile.SMG, WeaponState.Profile.SNIPER));
            weapons.select(WeaponState.Profile.SNIPER);
            hud.update(0, weapons, new ReflectShield(weapons), new DashState(),
                    new RunEconomy(0, vitals, weapons, amount -> {}), vitals, false, false, options);
            assertTrue(hud.getAccessibleText().contains("右键开镜"));
            assertTrue(hud.getAccessibleText().contains("Q 换枪"));
            assertFalse(hud.getAccessibleText().contains("，F "));
            assertFalse(hud.getAccessibleText().contains("右键盾"));
        });
    }

    @Test void shootingReadoutShowsBothActiveBonusesAndClearsAfterFiring() throws Exception {
        onFx(options -> {
            var hud = new CombatLoadoutHud("System", new PixelArt());
            var guns = new WeaponState();
            var vitals = new PlayerVitals(guns);
            var economy = new RunEconomy(0, vitals, guns, amount -> {});
            var reflect = new ReflectShield(guns);
            var dash = new DashState();
            guns.setPassives(java.util.Set.of(RunEconomy.Passive.QUICK_SHOOTER, RunEconomy.Passive.READY_SHOT));
            for (int i=0; i<5; i++) {
                assertNotNull(guns.fire(false));
                guns.advance(.6);
            }
            hud.update(0, guns, reflect, dash, economy, vitals, false, false, options);
            assertTrue(hud.getAccessibleText().contains("快枪手 下一枪 +2"));
            assertTrue(hud.getAccessibleText().contains("蓄势待发 +1.5"));
            assertEquals(4.5, guns.shoot(false,false,false,false,false).characterDamage(false));
            hud.update(0, guns, reflect, dash, economy, vitals, false, false, options);
            assertFalse(hud.getAccessibleText().contains("快枪手"));
            assertFalse(hud.getAccessibleText().contains("蓄势待发"));
        });
    }

    @Test void resonanceHudHidesIncompleteThemesAndShowsOnlyActivatedOnes() throws Exception {
        onFx(options -> {
            var hud = new CombatLoadoutHud("System", new PixelArt());
            var guns = new WeaponState();
            var vitals = new PlayerVitals(guns);
            var economy = new RunEconomy(0, vitals, guns, amount -> {});
            var reflect = new ReflectShield(guns);
            var dash = new DashState();
            assertTrue(guns.install(WeaponMod.POWER));
            hud.update(0, guns, reflect, dash, economy, vitals, false, false, options);
            assertFalse(hud.getAccessibleText().contains("共鸣"));
            assertFalse(hud.getAccessibleText().contains("0/3"));

            assertTrue(guns.install(WeaponMod.SPLITTER));
            assertTrue(guns.install(WeaponMod.PRISM_RESONANCE));
            hud.update(0, guns, reflect, dash, economy, vitals, false, false, options);
            assertTrue(hud.getAccessibleText().contains("已激活共鸣 棱镜"));
            assertFalse(hud.getAccessibleText().contains("镜面"));
        });
    }

    private static void onFx(Consumer<VisualOptions> assertions) throws Exception {
        var task = new FutureTask<Void>(() -> {
            var preferences = Preferences.userRoot().node("chambyrinth-tests/" + UUID.randomUUID());
            try {
                var options = new VisualOptions(preferences);
                options.set(VisualOptions.Channel.FLASH, 0);
                assertions.accept(options);
            } finally {
                preferences.removeNode();
            }
            return null;
        });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }
    private static WritableImage dashFace(CombatLoadoutHud hud) {
        var parameters = new SnapshotParameters();
        parameters.setFill(Color.TRANSPARENT);
        return ((Canvas) hud.lookup("#hud-equipment-art")).snapshot(parameters, null);
    }
}
