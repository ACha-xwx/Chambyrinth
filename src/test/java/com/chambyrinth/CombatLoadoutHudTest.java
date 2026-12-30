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

    @Test void conditionsShowTheRouteInTheLoadoutWithoutHitPips() throws Exception {
        onFx(options -> {
            var hud = new CombatLoadoutHud("System",new PixelArt());
            var prompt = new SwitchPrompt("System");
            var guns = new WeaponState();
            guns.unlock(WeaponState.Profile.SHOTGUN);
            var vitals = new PlayerVitals(guns);
            var economy = new RunEconomy(42,vitals,guns,n->{});
            var shield = new ReflectShield(guns);
            var dash = new DashState();
            hud.update(0,guns,shield,dash,economy,vitals,false,false,options);
            prompt.update(guns);
            assertFalse(prompt.isVisible());
            var before = dashFace(hud).getPixelReader();
            guns.combos.dashEnded();
            guns.shoot(false,false,false,false,false).round().hit(new SwitchCombo.Hit(this,1,1,false,false,false,1,1));
            hud.update(0,guns,shield,dash,economy,vitals,false,false,options);
            var after = dashFace(hud).getPixelReader();
            for (int x=90; x<186; x++) assertEquals(before.getArgb(x,272),after.getArgb(x,272));
            prompt.update(guns);
            assertTrue(prompt.isVisible());
            assertEquals("[Q] 完美切枪 · 收束爆发",prompt.getAccessibleText());
            guns.advance(.55);
            prompt.update(guns);
            assertEquals("[Q] 普通快切 · 收束爆发",prompt.getAccessibleText());
            guns.advance(.051);
            prompt.update(guns);
            assertFalse(prompt.isVisible());
        });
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
                    int x = quadrants[index][0] + 24, y = quadrants[index][1];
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
            assertNotEquals(ready.getPixelReader().getArgb(98, 168), dashFace(hud).getPixelReader().getArgb(98, 168));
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
            assertEquals(196, hud.getLayoutBounds().getWidth());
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

    @Test void turnaroundSharesShieldFrameAndCountsDownWithoutPaintingAdjacentControls() throws Exception {
        onFx(options -> {
            var slot = new BattleSlot(new java.util.Random(4096));
            var guns = new WeaponState(slot);
            var vitals = new PlayerVitals(guns);
            var economy = new RunEconomy(0, vitals, guns, amount -> {});
            var hud = new CombatLoadoutHud("System", new PixelArt());
            var shield = new ReflectShield(guns);
            var dash = new DashState();
            guns.install(WeaponMod.POWER);
            guns.install(WeaponMod.SPLITTER);
            guns.install(WeaponMod.PRISM_RESONANCE);
            Runnable render = () -> hud.update(0, guns, shield, dash, economy, vitals, false, false, options, true);
            var overlay = new BattleSlotHud("System", 1280, 720);
            assertNull(overlay.lookup("#battle-slot-meter"));
            var reels = overlay.lookup("#battle-slot-reels");
            assertFalse(reels.isVisible());
            slot.kill(1, 0, false);
            render.run();
            assertTrue(hud.getAccessibleText().contains("转机 20/100"));
            var charging = dashFace(hud).getPixelReader();
            assertEquals(Color.web("#70E3DC"), charging.getColor(66, 170));
            assertEquals(Color.web("#17253F"), charging.getColor(66, 100));
            for (int x = 56; x < 76; x++) {
                assertEquals(0, charging.getArgb(x, 22));
                assertEquals(0, charging.getArgb(x, 23));
            }
            for (int i = 0; i < 4; i++) slot.kill(1, 0, false);
            hud.update(0, guns, shield, dash, economy, vitals, false, false, options, false);
            assertFalse(hud.getAccessibleText().contains("[R]"));
            render.run();
            assertTrue(hud.getAccessibleText().contains("[R] 摇转机"));
            var full = dashFace(hud).getPixelReader();
            assertEquals(Color.web("#FFD27C"), full.getColor(66, 30));
            for (int y = 24; y < 190; y++) {
                assertEquals(full.getArgb(38, y), full.getArgb(60, y));
                assertEquals(full.getArgb(49, y), full.getArgb(71, y));
                assertEquals(0, full.getArgb(55, y));
                assertEquals(0, full.getArgb(74, y));
            }
            assertTrue(slot.start());
            overlay.render(slot);
            assertTrue(reels.isVisible());
            var prize = slot.spin(BattleSlot.SPIN_SECONDS);
            assertNotEquals(BattleSlot.Result.MIXED, prize);
            slot.spin(BattleSlot.RESULT_HOLD_SECONDS);
            overlay.render(slot);
            assertFalse(reels.isVisible());
            render.run();
            assertTrue(hud.getAccessibleText().contains(prize.title + " 三连"));
            slot.advance(prize.seconds / 2);
            render.run();
            assertTrue(hud.getAccessibleText().contains(prize.title + " " + (int)(prize.seconds / 2) + "秒"));
            var buff = dashFace(hud).getPixelReader();
            assertEquals(Color.web(prize.theme.color), buff.getColor(66, 150));
            assertEquals(Color.web("#17253F"), buff.getColor(66, 60));
            for (int y = 144; y < 216; y++) for (int x = 78; x < 196; x++)
                assertEquals(charging.getArgb(x, y), buff.getArgb(x, y));
        });
    }

    @Test void battleSlotHudClearsBottomClaspAndRendersSpinningAndSettledStates() throws Exception {
        onFx(options -> {
            var overlay = new BattleSlotHud("System", 1280, 720);
            var reels = (Canvas) overlay.lookup("#battle-slot-reels");
            assertEquals(BattleSlotHud.WIDTH, reels.getWidth());
            assertEquals(BattleSlotHud.HEIGHT, reels.getHeight());
            assertEquals((1280 - BattleSlotHud.WIDTH) / 2.0, reels.getLayoutX());
            assertEquals((720 - BattleSlotHud.HEIGHT) / 2.0, reels.getLayoutY());

            int claspTop = BattleSlotHud.HEIGHT - 16;
            assertTrue(BattleSlotHud.PLAQUE_Y + BattleSlotHud.PLAQUE_H <= claspTop - 8,
                    "result plaque must stay at least 8px above PauseFramePainter bottom clasp");

            var params = new SnapshotParameters();
            params.setFill(Color.TRANSPARENT);
            var frameOnly = new Canvas(BattleSlotHud.WIDTH, BattleSlotHud.HEIGHT);
            PauseFramePainter.draw(frameOnly.getGraphicsContext2D(), BattleSlotHud.WIDTH, BattleSlotHud.HEIGHT, 92);
            var cleanFrame = frameOnly.snapshot(params, null).getPixelReader();

            var slot = new BattleSlot(new java.util.Random(1));
            slot.fillForPractice();
            assertTrue(slot.start());

            overlay.render(slot);
            assertTrue(reels.isVisible());
            assertEquals("绝境老虎机摇奖中", reels.getAccessibleText());
            var spinningStart = reels.snapshot(params, null).getPixelReader();
            assertEquals(Color.web("#365280"), spinningStart.getColor(182, 154));

            slot.spin(BattleSlot.STOP_FIRST + 0.01);
            overlay.render(slot);
            assertEquals("绝境老虎机摇奖中", reels.getAccessibleText());
            var oneLatched = reels.snapshot(params, null).getPixelReader();
            assertEquals(Color.web("#FFE080"), oneLatched.getColor(166, 186));
            assertEquals(Color.web("#263E52"), oneLatched.getColor(198, 188));

            slot.spin(BattleSlot.STOP_GAP + 0.01);
            overlay.render(slot);
            assertEquals("绝境老虎机摇奖中", reels.getAccessibleText());
            var twoLatched = reels.snapshot(params, null).getPixelReader();
            assertEquals(Color.web("#FFE080"), twoLatched.getColor(182, 186));

            slot.spin(BattleSlot.SPIN_SECONDS);
            overlay.render(slot);
            assertEquals(BattleSlot.Result.ARC, slot.roll().prize());
            assertTrue(reels.getAccessibleText().contains("电弧三连"));
            assertTrue(reels.getAccessibleText().contains(BattleSlot.Result.ARC.effect));
            var triple = reels.snapshot(params, null).getPixelReader();
            assertEquals(Color.web("#FFE080"), triple.getColor(182, 154));
            assertEquals(Color.web("#FFE080"), triple.getColor(134, 99));
            for (int y = claspTop; y < claspTop + 12; y++) {
                for (int x = 172; x < 192; x++) {
                    assertEquals(cleanFrame.getArgb(x, y), triple.getArgb(x, y),
                            "triple-match rendering overlapped bottom clasp at (" + x + "," + y + ")");
                }
            }

            for (int k = 0; k < 4; k++) {
                slot.spin(BattleSlot.RESULT_HOLD_SECONDS);
                overlay.render(slot);
                slot.fillForPractice();
                assertTrue(slot.start());
                slot.spin(BattleSlot.SPIN_SECONDS);
                overlay.render(slot);
            }
            assertEquals(BattleSlot.Result.MIXED, slot.roll().prize());
            assertTrue(reels.getAccessibleText().contains("混搭保底"));
            assertTrue(reels.getAccessibleText().contains(BattleSlot.Result.MIXED.effect));
            var mixed = reels.snapshot(params, null).getPixelReader();
            assertEquals(Color.web("#365280"), mixed.getColor(182, 154));
            assertEquals(Color.web("#D6A03E"), mixed.getColor(134, 99));
            for (int y = claspTop; y < claspTop + 12; y++) {
                for (int x = 172; x < 192; x++) {
                    assertEquals(cleanFrame.getArgb(x, y), mixed.getArgb(x, y),
                            "mixed-result rendering overlapped bottom clasp at (" + x + "," + y + ")");
                }
            }
        });
    }

    @Test void parryFeedbackSwitchPromptAndModHintUseV3PixelCraft() throws Exception {
        onFx(options -> {
            // 1. ParryFeedback: crisp pixel Canvas crest, Text child contract, null-font safety, compact bounds.
            String prevFont = ChambyrinthApp.pixelFontFamily;
            ChambyrinthApp.pixelFontFamily = null;
            try {
                var feedback = new ParryFeedback();
                var perfectResult = new ReflectShield.ContactResult(ReflectShield.Interception.PERFECT, 20, 1);
                feedback.show(perfectResult, 1.0, 200, 160);
                assertTrue(feedback.badge.isVisible());
                assertTrue(feedback.badge.getChildren().stream().anyMatch(Canvas.class::isInstance));
                assertEquals(34, feedback.glow.getRadius(), .01);
                var ordinaryResult = new ReflectShield.ContactResult(ReflectShield.Interception.PARRIED, 5, 12);
                feedback.show(ordinaryResult, 1.0, 200, 160);
                assertEquals(23, feedback.glow.getRadius(), .01);
                var number = (javafx.scene.text.Text) feedback.badge.getChildren().stream()
                        .filter(javafx.scene.text.Text.class::isInstance).findFirst().orElseThrow();
                assertEquals("12", number.getText());
                assertTrue(feedback.badge.getLayoutBounds().getWidth() < 34,
                        "double-digit badge width must stay <34, got " + feedback.badge.getLayoutBounds().getWidth());
            } finally {
                ChambyrinthApp.pixelFontFamily = prevFont;
            }

            // 2. CombatModHint: 24px height clears FPS_TOP, intact 2px top/bottom border, true ARC purple, 16x16 icon.
            var weapons = new WeaponState();
            var hint = new CombatModHint("System", weapons);
            assertEquals(24, hint.getHeight(), .01);
            assertTrue(158 + CombatModHint.HEIGHT <= CombatHudLayout.FPS_TOP);
            assertTrue(weapons.install(WeaponMod.PIERCE));
            hint.update(0, weapons);
            assertTrue(hint.isVisible());
            var params = new SnapshotParameters();
            params.setFill(Color.TRANSPARENT);
            var hintPixels = hint.snapshot(params, null).getPixelReader();
            assertEquals(Color.web(WeaponMod.Theme.ARC.color), hintPixels.getColor(16, 2));
            assertEquals(Color.web(WeaponMod.Theme.ARC.color), hintPixels.getColor(16, 3));
            assertNotEquals(Color.web("#050A14"), hintPixels.getColor(16, 20));
            int iconNonBg = 0;
            for (int y = 4; y < 20; y++) for (int x = 6; x < 22; x++) {
                if (!hintPixels.getColor(x, y).equals(Color.web("#07101C"))) iconNonBg++;
            }
            assertTrue(iconNonBg > 30, "expected 16x16 ModArt icon in hint socket, got " + iconNonBg);

            // 3. SwitchPrompt: crisp V3 cut-corner rim, zero bottom clip on parry shield, and weapon-to-weapon route.
            weapons.unlock(WeaponState.Profile.SNIPER);
            weapons.combos.parry(WeaponState.Profile.SNIPER, this, true);
            var prompt = new SwitchPrompt("System");
            prompt.update(weapons);
            assertTrue(prompt.isVisible());
            var promptPixels = prompt.snapshot(params, null).getPixelReader();
            assertEquals(0, promptPixels.getColor(0, 0).getOpacity(), .01);
            assertEquals(Color.web("#FFE080"), promptPixels.getColor(20, 2));
            assertEquals(Color.web("#050A14"), promptPixels.getColor(16, 35));

            var guns2 = new WeaponState();
            guns2.unlock(WeaponState.Profile.SHOTGUN);
            guns2.combos.dashEnded();
            guns2.shoot(false, false, false, false, false).round()
                    .hit(new SwitchCombo.Hit(this, 1, 1, false, false, false, 1, 1));
            prompt.update(guns2);
            var gunRoute = prompt.snapshot(params, null).getPixelReader();
            int gunPixels = 0;
            for (int y = 20; y < 32; y++) for (int x = 7; x < 31; x++) {
                if (!gunRoute.getColor(x, y).equals(Color.web("#0A1524", .96))) gunPixels++;
            }
            assertTrue(gunPixels > 16, "expected trimmed source gun sprite in SwitchPrompt, got " + gunPixels);
        });
    }
}
