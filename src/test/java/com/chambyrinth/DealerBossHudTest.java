package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import static com.chambyrinth.DealerEncounter.*;
import static org.junit.jupiter.api.Assertions.*;

class DealerBossHudTest {
    private static String pixelFont = "System";

    @BeforeAll
    static void startFx() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException ignored) {}
        var load = new FutureTask<String>(() -> {
            try (var stream = DealerBossHudTest.class.getResourceAsStream(
                    "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf")) {
                if (stream != null) {
                    Font f = Font.loadFont(stream, 12);
                    if (f != null) return f.getName();
                }
            }
            return "System";
        });
        Platform.runLater(load);
        pixelFont = load.get(10, TimeUnit.SECONDS);
    }

    @Test
    void dealerBossHudMatchesSculptedDimensionsOpenSilhouetteAndCoreStates() throws Exception {
        runOnFx(() -> {
            var model = new DealerEncounter(MAX_HP);
            var bar = new SlimeMeterMotion(model.maxHp());
            var hud = new DealerBossHud();
            hud.setFontFamily(pixelFont);
            hud.setVisible(true);

            assertEquals(SlimeBossHud.HUD_WIDTH, hud.getWidth(), .01);
            assertEquals(SlimeBossHud.HUD_HEIGHT, hud.getHeight(), .01);
            assertEquals("600 / 600", DealerBossHud.healthText(model));
            assertTrue(hud.isMouseTransparent());

            // 1. Open sculpted silhouette: margins outside medallion/finial/3-reel collar stay transparent!
            model.advance(TRANSITION_SECONDS + 0.05, new Point2D(0, 120));
            assertEquals(Step.SPIN_REELS, model.step());
            hud.render(model, bar, 0.45);
            WritableImage normalSnap = snap(hud);
            PixelReader rNormal = normalSnap.getPixelReader();
            assertEquals(0, (rNormal.getArgb(650, 4) >>> 24), "Top-right above finial must stay open/transparent");
            assertEquals(0, (rNormal.getArgb(180, 88) >>> 24), "Bottom margin outside 3-reel collar must stay transparent");
            assertEquals(0, (rNormal.getArgb(344, 94) >>> 24), "Bottom edge below sculpted 3-reel collar must stay open");
            assertTrue((rNormal.getArgb(44, 38) >>> 24) > 220, "72x72 octagonal medallion must be opaque");
            assertTrue((rNormal.getArgb(642, 45) >>> 24) > 220, "Right halberd finial must render crisply");
            assertTrue((rNormal.getArgb(344, 72) >>> 24) > 220, "Bottom-center sculpted 3-reel collar must render crisply");
            assertTrue(rNormal.getColor(120, 44).getRed() > 0.65, "Normal HP bar should use high-contrast crimson fill");

            // 2. Hit triggers falling damage chip & white impact burst cleanly.
            double before = model.hp();
            model.damage(150); // 150 * 0.8 = 120 actual
            bar.changed(before, model.hp(), 0, 0, null);
            assertNotNull(bar.activeBurst());
            hud.render(model, bar, 0.55);
            WritableImage hitSnap = snap(hud);
            assertTrue(countDiff(normalSnap, hitSnap) > 200, "Damage hit must visibly update HP fill and burst flash");

            // Advance past HOLD into tail fade (t > 0.78), then trigger a fresh HOLD hit to verify no stale alpha leaks!
            bar.advance(0.45); // chip 0 at t = 0.88 (alpha ~ 0.45)
            double before2 = model.hp();
            model.damage(100); // 80 actual
            bar.changed(before2, model.hp(), 0, 0, null);
            hud.render(model, bar, 1.00);
            WritableImage holdAfterFade = snap(hud);
            int freshX = 74 + SlimeBossHud.hpPixels(model.hp() + 40, model.maxHp());
            assertEquals(255, (holdAfterFade.getPixelReader().getArgb(freshX, 42) >>> 24),
                    "Fresh HOLD chip must stay 100% opaque even when preceded by a fading chip");

            // Advance past HOLD into mid-fall so the detached chip drops visibly below the HP trough!
            bar.advance(0.32);
            hud.render(model, bar, 1.32);
            WritableImage fallSnap = snap(hud);
            int chipX = 74 + SlimeBossHud.hpPixels(model.hp() + 40, model.maxHp());
            assertTrue((fallSnap.getPixelReader().getArgb(chipX, 60) >>> 24) > 200,
                    "Falling damage chip should visibly drop below track");

            // 3. Phase 2 + Cheat Window renders violet [出千!] badge & arcane-violet reel bezel.
            model.damage(10_000); // triggers Phase 2 clamp at 300
            bar.changed(bar.health, model.hp(), 0, 0, null);
            bar.advance(0.6);
            assertTrue(model.phase2());
            model.advance(PHASE_SHIFT_SECONDS, new Point2D(0, 120));
            model.advance(TRANSITION_SECONDS, new Point2D(0, 120));
            for (int c = 0; c < 3; c++) model.advance(REEL_WINDOW_SECONDS, new Point2D(0, 120));
            assertEquals(Step.RESULT_HOLD, model.step());
            model.forceNextCheatForTest(true);
            model.setGridForTest(new Symbol[][]{
                    {Symbol.ARC, Symbol.FIRE, Symbol.HIVE},
                    {Symbol.JAM, Symbol.JAM, Symbol.ARC},
                    {Symbol.MIRROR, Symbol.HIVE, Symbol.FIRE}
            });
            model.advance(RESULT_HOLD_SECONDS, new Point2D(0, 120));
            assertEquals(Step.CHEAT_WINDOW, model.step());
            hud.render(model, bar, 1.5);
            WritableImage cheatSnap = snap(hud);
            assertTrue(hasColoredPixels(cheatSnap, 540, 4, 610, 22,
                            c -> c.getRed() > 0.70 && c.getBlue() > 0.80 && c.getGreen() < 0.70),
                    "Cheat window should render arcane-violet [出千!] chip");

            // 4. Catching cheat enters OVERHEAT -> frost-cyan diagonal striped HP bar + [2×易伤] tag!
            assertEquals(PlateHitResult.CHEAT_CAUGHT, model.hitPlate(model.cheatColumn(), WeaponState.Profile.PISTOL, false));
            assertEquals(Step.OVERHEAT, model.step());
            hud.render(model, bar, 1.8);
            WritableImage overheatSnap = snap(hud);
            assertTrue(overheatSnap.getPixelReader().getColor(100, 44).getBlue() > 0.85,
                    "Overheat 2x window must render vibrant frost-cyan HP fill");
            assertTrue(hasColoredPixels(overheatSnap, 540, 4, 610, 22,
                            c -> c.getBlue() > 0.85 && c.getGreen() > 0.80 && c.getRed() < 0.65),
                    "Overheat 2x window must render cyan [2×易伤] chip");

            // 5. Fractional HP rounds up cleanly, and cleared state desaturates finial to cold gray.
            model.damage(149.95); // 2x = 299.9 -> 0.1 remaining
            assertEquals("1 / 600", DealerBossHud.healthText(model));
            model.defeat();
            assertEquals("0 / 600", DealerBossHud.healthText(model));
            bar.changed(bar.health, 0, 0, 0, null);
            bar.advance(0.6);
            hud.render(model, bar, 2.2);
            WritableImage clearedSnap = snap(hud);
            Color clearedFinial = clearedSnap.getPixelReader().getColor(622, 44);
            assertTrue(clearedFinial.getOpacity() > 0.9 && clearedFinial.getBlue() >= clearedFinial.getRed(),
                    "Cleared state must desaturate warm finial palette to cold blue-gray");
        });
    }

    @Test
    void everyDealerStepClearsTopCrownAndLoop2AndMirrorShieldBadgesRender() throws Exception {
        runOnFx(() -> {
            var hud = new DealerBossHud();
            hud.setFontFamily(pixelFont);
            hud.setVisible(true);
            Point2D front = new Point2D(0, 120);

            // Walk through every DealerEncounter step verifying Fusion Pixel status text always clears crown (x=313).
            var m = new DealerEncounter(MAX_HP);
            assertTrue(hud.statusEndX(m) <= 309, "TRANSITION P1: " + DealerBossHud.statusText(m));
            m.advance(TRANSITION_SECONDS, front); // SPIN_REELS
            assertTrue(hud.statusEndX(m) <= 309, "SPIN_REELS: " + DealerBossHud.statusText(m));
            for (int c = 0; c < 3; c++) m.advance(REEL_WINDOW_SECONDS, front); // RESULT_HOLD
            assertTrue(hud.statusEndX(m) <= 309, "RESULT_HOLD: " + DealerBossHud.statusText(m));
            m.setGridForTest(new Symbol[][]{
                    {Symbol.ARC, Symbol.FIRE, Symbol.HIVE},
                    {Symbol.MIRROR, Symbol.MIRROR, Symbol.MIRROR},
                    {Symbol.ARC, Symbol.FIRE, Symbol.HIVE}
            });
            m.advance(RESULT_HOLD_SECONDS, front); // ATTACK with mirror shield!
            assertEquals(Step.ATTACK, m.step());
            assertTrue(m.mirrorShieldActive());
            assertTrue(hud.statusEndX(m) <= 309, "ATTACK mirrorShield: " + DealerBossHud.statusText(m));

            // Render mirror shield state and verify [镜盾] chip appears in cyan-white.
            var shieldBar = new SlimeMeterMotion(m.maxHp());
            hud.render(m, shieldBar, 0.7);
            WritableImage shieldSnap = snap(hud);
            assertTrue(hasColoredPixels(shieldSnap, 550, 4, 610, 22,
                            c -> c.getBlue() > 0.85 && c.getGreen() > 0.85),
                    "Active mirror shield should display [镜盾] chip");

            // Attack tier priority: Tier-3 HIVE jackpot must outrank incidental Tier-1 ARC/FIRE, and clear crown!
            var mTier = new DealerEncounter(MAX_HP);
            mTier.damage(10_000);
            mTier.advance(PHASE_SHIFT_SECONDS, front);
            mTier.advance(TRANSITION_SECONDS, front);
            for (int c = 0; c < 3; c++) mTier.advance(REEL_WINDOW_SECONDS, front);
            mTier.setGridForTest(new Symbol[][]{
                    {Symbol.HIVE, Symbol.FIRE, Symbol.ARC},
                    {Symbol.ARC, Symbol.HIVE, Symbol.FIRE},
                    {Symbol.FIRE, Symbol.ARC, Symbol.HIVE}
            });
            mTier.advance(RESULT_HOLD_SECONDS, front);
            assertEquals(Step.ATTACK, mTier.step());
            String tierText = DealerBossHud.statusText(mTier);
            assertTrue(tierText.startsWith("蜂巢×3"), "Tier-3 jackpot must appear first in ATTACK status, got: " + tierText);
            assertTrue(hud.statusEndX(mTier) <= 309, "2-symbol ATTACK status must clear crown: " + tierText);
            // Advance ATTACK into COOLDOWN and verify COOLDOWN status clears crown.
            for (int i = 0; i < 40 && mTier.step() == Step.ATTACK; i++) mTier.advance(0.25, front);
            assertEquals(Step.COOLDOWN, mTier.step());
            assertTrue(hud.statusEndX(mTier) <= 309, "COOLDOWN: " + DealerBossHud.statusText(mTier));

            // Phase 2 transition, phase shift, cheat, overheat, explicitly shielded column, cleared!
            var m2 = new DealerEncounter(MAX_HP);
            m2.damage(10_000);
            assertEquals(Step.PHASE_SHIFT, m2.step());
            assertTrue(hud.statusEndX(m2) <= 309, "PHASE_SHIFT: " + DealerBossHud.statusText(m2));
            m2.advance(PHASE_SHIFT_SECONDS, front); // TRANSITION P2
            assertEquals(Step.TRANSITION, m2.step());
            assertTrue(hud.statusEndX(m2) <= 309, "TRANSITION P2: " + DealerBossHud.statusText(m2));
            m2.advance(TRANSITION_SECONDS, front); // SPIN_REELS P2
            assertEquals(Step.SPIN_REELS, m2.step());
            assertTrue(hud.statusEndX(m2) <= 309, "SPIN_REELS P2: " + DealerBossHud.statusText(m2));
            for (int c = 0; c < 3; c++) m2.advance(REEL_WINDOW_SECONDS, front);
            m2.forceNextCheatForTest(true);
            m2.setGridForTest(new Symbol[][]{
                    {Symbol.ARC, Symbol.FIRE, Symbol.HIVE},
                    {Symbol.JAM, Symbol.JAM, Symbol.FIRE},
                    {Symbol.FIRE, Symbol.HIVE, Symbol.ARC}
            });
            m2.advance(RESULT_HOLD_SECONDS, front); // CHEAT_WINDOW
            assertEquals(Step.CHEAT_WINDOW, m2.step());
            assertTrue(hud.statusEndX(m2) <= 309, "CHEAT_WINDOW: " + DealerBossHud.statusText(m2));
            m2.hitPlate(m2.cheatColumn(), WeaponState.Profile.PISTOL, false); // OVERHEAT (arms shieldNextRound!)
            assertEquals(Step.OVERHEAT, m2.step());
            assertTrue(hud.statusEndX(m2) <= 309, "OVERHEAT: " + DealerBossHud.statusText(m2));
            m2.advance(10.0, front); // TRANSITION
            m2.advance(TRANSITION_SECONDS, front); // SPIN_REELS with a shielded column!
            while (m2.step() == Step.SPIN_REELS && !m2.isColumnShielded(m2.activeColumn())) {
                m2.advance(REEL_WINDOW_SECONDS, front);
            }
            assertTrue(m2.isColumnShielded(m2.activeColumn()), "Post-overheat round must reach shielded column");
            assertEquals("破盾·狙可穿透", DealerBossHud.statusText(m2));
            assertTrue(hud.statusEndX(m2) <= 309, "SHIELDED SPIN_REELS: " + DealerBossHud.statusText(m2));
            m2.defeat();
            assertTrue(hud.statusEndX(m2) <= 309, "CLEARED: " + DealerBossHud.statusText(m2));

            // Loop 2 (850 HP) displays gold [二周目] chip.
            var loop2 = new DealerEncounter(CampaignLoop.SECOND.dealerBossHealth());
            assertEquals("850 / 850", DealerBossHud.healthText(loop2));
            hud.render(loop2, new SlimeMeterMotion(loop2.maxHp()), 0.5);
            WritableImage loop2Snap = snap(hud);
            assertTrue(hasColoredPixels(loop2Snap, 550, 4, 610, 22,
                            c -> c.getRed() > 0.85 && c.getGreen() > 0.75 && c.getBlue() < 0.65),
                    "Loop 2 normal state should render gold [二周目] chip");
        });
    }

    @Test
    void dealerBattleVolleyHitsBatchIntoOneChipAndPhaseClampIsIdempotent() throws Exception {
        runOnFx(() -> {
            var shots = new ShotField(List.of());
            var world = new GrassBattle.World() {
                @Override public Entity place(Node node, Point2D at, int depth) { return new Entity(); }
                @Override public void remove(Entity e) {}
                @Override public void hurt(int damage) {}
                @Override public ReflectShield reflector() { return new ReflectShield(); }
                @Override public void hazard(FloorHazard.Type type) {}
                @Override public void reward(int coins, int energy) {}
                @Override public void cleared(int roomId, Point2D chest) {}
            };
            var battle = new DealerBattle(Point2D.ZERO, shots, world, () -> {});
            Canvas hud = (Canvas) battle.hud(pixelFont);
            try {
                battle.activate();
                Point2D origin = new Point2D(0, 35);
                // Real multi-pellet shotgun volley hits DealerBattle's hitbox (-36..36, -68..6) under one VolleyBudget!
                shots.fire(WeaponState.Profile.SHOTGUN, false, origin, origin, -Math.PI / 2, null);
                shots.update(0.12, null);
                battle.update(0.02, new Point2D(0, 120));
                WritableImage duringHold = snap(hud);
                assertTrue(hasColoredPixels(duringHold, 74, 32, 616, 58,
                                c -> c.getRed() > 0.95 && c.getGreen() > 0.92 && c.getBlue() > 0.92),
                        "Multi-pellet volley hit should trigger crisp white burst edge & chip");

                battle.update(SlimeMeterMotion.HOLD + 0.22, new Point2D(0, 120));
                WritableImage afterFall = snap(hud);
                assertTrue(countDiff(duringHold, afterFall) > 40, "Volley chip should detach and fall after HOLD");

                // Parried heavy Mirror Orb (applyOrbCounter bypasses trackVolleyHit) still syncs into HUD damage burst!
                battle.update(0.6, new Point2D(0, 120)); // settle prior chips
                battle.model.applyOrbCounter(true);
                battle.update(0.02, new Point2D(0, 120));
                WritableImage afterParry = snap(hud);
                assertTrue(hasColoredPixels(afterParry, 74, 26, 616, 62,
                                c -> c.getRed() > 0.95 && c.getGreen() > 0.95 && c.getBlue() > 0.95),
                        "Parried heavy orb counter damage must sync into HUD burst edge");

                // Half-phase clamp & repeated same-tick hits stay clamped cleanly at 300 HP.
                shots.damageOwner(battle.model, 800);
                shots.damageOwner(battle.model, 800);
                battle.update(0.05, new Point2D(0, 120));
                assertTrue(battle.model.phase2());
                assertEquals(MAX_HP / 2, battle.model.hp(), 1e-6);

                // Developer one-hit-kill defeats cleanly without throwing on repeat hit.
                shots.setOneHitKill(true);
                shots.damageOwner(battle.model, 10);
                shots.damageOwner(battle.model, 10);
                battle.update(0.05, new Point2D(0, 120));
                assertEquals(0, battle.model.hp(), 1e-6);
            } finally {
                battle.dispose();
            }
        });
    }

    private static WritableImage snap(Node node) {
        var params = new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        return node.snapshot(params, null);
    }

    private static boolean hasColoredPixels(WritableImage img, int x0, int y0, int x1, int y1, Predicate<Color> pred) {
        PixelReader pr = img.getPixelReader();
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                Color c = pr.getColor(x, y);
                if (c.getOpacity() > 0.7 && pred.test(c)) return true;
            }
        }
        return false;
    }

    private static int countDiff(WritableImage a, WritableImage b) {
        PixelReader pa = a.getPixelReader(), pb = b.getPixelReader();
        int diff = 0;
        for (int y = 0; y < (int) a.getHeight(); y++) {
            for (int x = 0; x < (int) a.getWidth(); x++) {
                if (pa.getArgb(x, y) != pb.getArgb(x, y)) diff++;
            }
        }
        return diff;
    }

    private static void runOnFx(Runnable action) throws Exception {
        var task = new FutureTask<Void>(() -> {
            action.run();
            return null;
        });
        Platform.runLater(task);
        task.get(15, TimeUnit.SECONDS);
    }
}
