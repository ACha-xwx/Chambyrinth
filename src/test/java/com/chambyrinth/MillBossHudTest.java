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

import static org.junit.jupiter.api.Assertions.*;

class MillBossHudTest {
    private static String pixelFont = "System";

    @BeforeAll
    static void startFx() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException ignored) {}
        var load = new FutureTask<String>(() -> {
            try (var stream = MillBossHudTest.class.getResourceAsStream(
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
    void millBossHudMatchesSlimeBossDimensionsOpenSilhouetteAndStates() throws Exception {
        runOnFx(() -> {
            var model = new MillEncounter(MillEncounter.MAX_HP);
            var bar = new SlimeMeterMotion(model.maxHp());
            var hud = new MillBossHud();
            hud.setFontFamily(pixelFont);
            hud.setVisible(true);

            assertEquals(SlimeBossHud.HUD_WIDTH, hud.getWidth(), .01);
            assertEquals(SlimeBossHud.HUD_HEIGHT, hud.getHeight(), .01);
            assertEquals("750 / 750", MillBossHud.healthText(model));
            assertTrue(hud.isMouseTransparent());

            // 1. Open sculpted silhouette: top-left & top-right corners outside badge/finial stay transparent (no heavy box!).
            hud.render(model, bar, 0.4, 0.8);
            WritableImage normalSnap = snap(hud);
            PixelReader rNormal = normalSnap.getPixelReader();
            assertEquals(0, (rNormal.getArgb(650, 4) >>> 24), "Top-right above finial must stay open/transparent");
            assertEquals(0, (rNormal.getArgb(180, 88) >>> 24), "Bottom margin outside collar must stay open/transparent");
            assertEquals(0, (rNormal.getArgb(333, 80) >>> 24), "Flour-sack plaque zone must stay transparent when no sacks");
            assertTrue((rNormal.getArgb(44, 38) >>> 24) > 220, "72x72 medallion center must be opaque");
            assertTrue((rNormal.getArgb(642, 45) >>> 24) > 220, "Right sculpted finial must render crisply");
            assertTrue(rNormal.getColor(120, 44).getRed() > 0.65, "Normal HP bar should use high-contrast crimson fill");

            // 2. Hit triggers falling damage chip & white impact burst cleanly.
            double before = model.hp();
            model.damage(120);
            bar.changed(before, model.hp(), 0, 0, null);
            assertNotNull(bar.activeBurst());
            hud.render(model, bar, 0.5, 1.2);
            WritableImage hitSnap = snap(hud);
            assertTrue(countDiff(normalSnap, hitSnap) > 200, "Damage hit must visibly update HP fill and burst flash");

            // Advance past HOLD into mid-fall so the detached chip visibly drops below the HP trough (y=43..61)!
            bar.advance(0.32);
            hud.render(model, bar, 0.82, 1.6);
            WritableImage fallSnap = snap(hud);
            PixelReader rFall = fallSnap.getPixelReader();
            int chipX = 74 + SlimeBossHud.hpPixels(model.hp() + 60, model.maxHp());
            assertTrue((rFall.getArgb(chipX, 60) >>> 24) > 40, "Falling damage chip should visibly drop below track");

            // 3. Half-phase enraged spawns flour sacks & hangs the chamfered flour-sack plaque over (333, 80) with clean bottom edge.
            before = model.hp();
            model.damage(260);
            bar.changed(before, model.hp(), 0, 0, null);
            bar.advance(0.6);
            assertTrue(model.halfPhaseTriggered());
            assertFalse(model.sacks().isEmpty());
            hud.render(model, bar, 1.2, 2.4);
            WritableImage enragedSnap = snap(hud);
            assertTrue(enragedSnap.getPixelReader().getColor(333, 80).getOpacity() > 0.9,
                    "Half-phase live flour sacks must show hanging plaque at (333, 80)");
            assertEquals(0, (enragedSnap.getPixelReader().getArgb(333, 95) >>> 24),
                    "Hanging flour-sack plaque must keep clean transparent pixel at y=95");

            // 4. Stalled 2x damage window switches HP fill to frost-cyan (blue > 0.8 at (100, 44)).
            for (int i = 0; i < MillEncounter.BRAKES.size(); i++) {
                if (model.lit(i)) { model.stop(i); break; }
            }
            assertEquals(MillEncounter.Step.STALLED, model.step());
            hud.render(model, bar, 1.5, 2.4);
            WritableImage stalledSnap = snap(hud);
            assertTrue(stalledSnap.getPixelReader().getColor(100, 44).getBlue() > 0.85,
                    "Stalled state must render vibrant frost-cyan HP fill");

            // 5. Fractional HP rounds up cleanly, and cleared state switches frame & medallion to cold gray without plaque.
            model.damage((model.hp() - 0.1) / 2); // 2x damage leaves 0.1 HP
            assertEquals("1 / 750", MillBossHud.healthText(model));
            model.defeat();
            assertEquals("0 / 750", MillBossHud.healthText(model));
            bar.changed(bar.health, 0, 0, 0, null);
            bar.advance(0.6);
            hud.render(model, bar, 2.0, 2.4);
            WritableImage clearedSnap = snap(hud);
            PixelReader rClr = clearedSnap.getPixelReader();
            assertEquals(0, (rClr.getArgb(333, 80) >>> 24),
                    "Cleared boss must hide hanging flour-sack plaque");
            // Cold-gray retired finial tip shifts warm gold/red into cool blue-gray (blue >= red).
            Color clearedFinial = rClr.getColor(622, 44);
            assertTrue(clearedFinial.getOpacity() > 0.9 && clearedFinial.getBlue() >= clearedFinial.getRed(),
                    "Cleared state must desaturate warm finial palette to cold blue-gray");
        });
    }

    @Test
    void everyEncounterStepClearsTopCrownAndLoop2BadgeSwitchesToStalledTag() throws Exception {
        runOnFx(() -> {
            var hud = new MillBossHud();
            hud.setFontFamily(pixelFont);
            hud.setVisible(true);

            // Walk through every major MillEncounter step (opening Volley, Mark, Impact, Surge, Shockwave, Dual Mark, Stalled, Cleared).
            var walk = new MillEncounter(MillEncounter.MAX_HP);
            Point2D bank = new Point2D(0, 110);
            for (int i = 0; i < 16; i++) {
                assertTrue(hud.statusEndX(walk) <= 309,
                        "Status '" + MillBossHud.statusText(walk) + "' must clear crown at x=313 (ended at " + hud.statusEndX(walk) + ")");
                walk.advance(walk.remaining(), bank);
            }
            walk.damage(MillEncounter.MAX_HP); // triggers half-phase dual-brake MARK
            assertTrue(hud.statusEndX(walk) <= 309);
            walk.stop(0); // STALLED
            assertTrue(hud.statusEndX(walk) <= 309);
            walk.defeat(); // CLEARED
            assertTrue(hud.statusEndX(walk) <= 309);

            // Loop 2 (1000 HP) renders [二周目] chip, then swaps to [2×易伤] when stalled.
            var loop2 = new MillEncounter(CampaignLoop.SECOND.millBossHealth());
            assertEquals("1000 / 1000", MillBossHud.healthText(loop2));
            var bar2 = new SlimeMeterMotion(loop2.maxHp());
            hud.render(loop2, bar2, 0.5, 0.0);
            WritableImage loop2Snap = snap(hud);
            // [二周目] sits right-aligned near VALUE_RIGHT=608 (x=558..608, y=6..18) in gold!
            assertTrue(hasColoredPixels(loop2Snap, 556, 4, 610, 20, c -> c.getRed() > 0.85 && c.getGreen() > 0.75 && c.getBlue() < 0.65),
                    "Loop 2 normal state should render gold [二周目] chip");

            loop2.damage(loop2.maxHp());
            loop2.stop(0);
            bar2.changed(bar2.health, loop2.hp(), 0, 0, null);
            bar2.advance(0.6);
            hud.render(loop2, bar2, 1.2, 0.0);
            WritableImage stalled2Snap = snap(hud);
            assertTrue(hasColoredPixels(stalled2Snap, 548, 4, 610, 20, c -> c.getBlue() > 0.85 && c.getGreen() > 0.80 && c.getRed() < 0.65),
                    "Loop 2 stalled state should swap gold badge for cyan [2×易伤] chip");
        });
    }

    @Test
    void millBattleVolleyHitsBatchIntoOneChipAndHalfPhaseClampIsIdempotent() throws Exception {
        runOnFx(() -> {
            var shots = new ShotField(List.of());
            var world = new GrassBattle.World() {
                @Override public Entity place(Node node, Point2D at, int depth) { return new Entity(); }
                @Override public void remove(Entity e) {}
                @Override public void hurt(int damage) {}
                @Override public ReflectShield reflector() { return null; }
                @Override public void hazard(FloorHazard.Type type) {}
                @Override public void reward(int coins, int energy) {}
                @Override public void cleared(int roomId, Point2D chest) {}
            };
            var battle = new MillBattle(Point2D.ZERO, shots, world, () -> {});
            Canvas hud = (Canvas) battle.hud(pixelFont);
            try {
                battle.activate();
                Point2D origin = new Point2D(0, 35);
                // Real multi-pellet shotgun volley hits MillBattle's hitbox (-35..35, -54..10) under one VolleyBudget!
                shots.fire(WeaponState.Profile.SHOTGUN, false, origin, origin, -Math.PI / 2, null);
                shots.update(0.12, null);
                battle.update(0.02, new Point2D(0, 110));
                WritableImage duringHold = snap(hud);
                assertTrue(hasColoredPixels(duringHold, 74, 32, 616, 58,
                                c -> c.getRed() > 0.95 && c.getGreen() > 0.92 && c.getBlue() > 0.92),
                        "Multi-pellet volley hit should trigger crisp white burst edge & chip");

                // Advance past HOLD into fall; verify burst ends and chip visibly shifts across bottom rail.
                battle.update(SlimeMeterMotion.HOLD + 0.22, new Point2D(0, 110));
                WritableImage afterFall = snap(hud);
                assertTrue(countDiff(duringHold, afterFall) > 40, "Volley chip should detach and fall after HOLD");

                // Half-phase burst clamp & repeated same-tick hits remain stable and reveal hanging flour-sack plaque.
                shots.damageOwner(battle.model, 500);
                shots.damageOwner(battle.model, 500);
                battle.update(0.05, new Point2D(0, 110));
                assertTrue(battle.model.halfPhaseTriggered());
                assertEquals(MillEncounter.MAX_HP / 2, battle.model.hp(), 1e-6);
                WritableImage afterClamp = snap(hud);
                assertTrue(afterClamp.getPixelReader().getColor(333, 80).getOpacity() > 0.9,
                        "Half-phase clamp must spawn sacks and reveal hanging flour-sack plaque");

                // Developer one-hit-kill defeats cleanly and hides plaque without throwing on repeat hit.
                shots.setOneHitKill(true);
                shots.damageOwner(battle.model, 10);
                shots.damageOwner(battle.model, 10);
                battle.update(0.6, new Point2D(0, 110));
                assertEquals(0, battle.model.hp(), 1e-6);
                assertEquals(0, (snap(hud).getPixelReader().getArgb(333, 80) >>> 24),
                        "One-hit-kill defeat must hide hanging flour-sack plaque");
            } finally {
                battle.dispose();
            }
        });
    }

    private static boolean hasColoredPixels(WritableImage img, int x0, int y0, int x1, int y1, java.util.function.Predicate<Color> pred) {
        PixelReader pr = img.getPixelReader();
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                Color c = pr.getColor(x, y);
                if (c.getOpacity() > 0.7 && pred.test(c)) return true;
            }
        }
        return false;
    }

    private static WritableImage snap(javafx.scene.Node node) {
        var params = new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        return node.snapshot(params, null);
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
