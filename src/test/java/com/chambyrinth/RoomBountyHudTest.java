package com.chambyrinth;

import javafx.application.Platform;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.*;

class RoomBountyHudTest {
    private static String pixelFont = "System";

    @BeforeAll
    static void startFx() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException ignored) {}
        var load = new FutureTask<String>(() -> {
            try (var stream = RoomBountyHudTest.class.getResourceAsStream(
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
    void activeBountiesRenderChamferedPlaqueFourIconsAndNeverShowPrematureCompletion() throws Exception {
        runOnFx(() -> {
            var hud = new RoomBountyHud(pixelFont);
            assertEquals(RoomBountyHud.WIDTH, hud.getWidth(), .01);
            assertEquals(RoomBountyHud.HEIGHT, hud.getHeight(), .01);
            assertEquals("bounty-hud", hud.getId());
            assertTrue(hud.isMouseTransparent());
            assertFalse(hud.isVisible());
            assertFalse(hud.isManaged());

            // 1. SPEED_CLEAR active must stay ACTIVE (not premature completion!), then switch to URGENT <= 8s, then FAILED > 30s.
            var speed = new RoomBounty(RoomBounty.Kind.SPEED_CLEAR, 1, 30, 1);
            speed.start();
            speed.advance(6.0); // 24s left
            hud.showActive(speed, 0.1);
            assertTrue(hud.isVisible());
            assertEquals(RoomBountyHud.Phase.ACTIVE, hud.currentPhase());
            assertTrue(hud.accessibleSummary().contains("24s"));
            WritableImage snapSpeed = snap(hud);
            PixelReader rSpeed = snapSpeed.getPixelReader();
            assertEquals(0, (rSpeed.getArgb(0, 0) >>> 24), "Top-left outer corner must be chamfered transparent");
            assertEquals(0, (rSpeed.getArgb(RoomBountyHud.WIDTH - 1, RoomBountyHud.HEIGHT - 1) >>> 24),
                    "Bottom-right outer corner must be chamfered transparent");
            assertTrue((rSpeed.getArgb(28, 26) >>> 24) > 220, "Left octagonal medallion must be opaque");
            assertTrue((rSpeed.getArgb(302, 26) >>> 24) > 220, "Right ticket vault must be opaque");
            assertTrue(rSpeed.getColor(120, 38).getBlue() > 0.70, "24s countdown fill should read vibrant cyan");

            speed.advance(19.0); // 5s left -> URGENT!
            hud.showActive(speed, 0.1);
            assertEquals(RoomBountyHud.Phase.URGENT, hud.currentPhase());
            WritableImage snapUrgent = snap(hud);
            assertTrue(snapUrgent.getPixelReader().getColor(80, 38).getRed() > 0.75,
                    "<= 8s urgent countdown bar must shift to molten coral-red");

            speed.advance(6.0); // 31s -> failed
            hud.showActive(speed, 0.1);
            assertEquals(RoomBountyHud.Phase.FAILED, hud.currentPhase());

            // 2. NO_HEALTH_LOSS active stays ACTIVE with crimson vitality bar, never premature completion, fails on healthLost().
            var noHit = new RoomBounty(RoomBounty.Kind.NO_HEALTH_LOSS, 1, 0, 1);
            noHit.start();
            hud.showActive(noHit, 0.1);
            assertEquals(RoomBountyHud.Phase.ACTIVE, hud.currentPhase());
            assertTrue(snap(hud).getPixelReader().getColor(160, 38).getRed() > 0.70,
                    "Unbroken NO_HEALTH_LOSS bar should read ruby-crimson");
            noHit.healthLost();
            hud.showActive(noHit, 0.1);
            assertEquals(RoomBountyHud.Phase.FAILED, hud.currentPhase());

            // 3. PERFECT_PARRY & TRAP_KILL fill segmented pips and transition to OBJECTIVE_MET (emerald-gold) when progress >= target!
            var parry = new RoomBounty(RoomBounty.Kind.PERFECT_PARRY, 2, 0, 1);
            parry.start();
            hud.showActive(parry, 0.1);
            WritableImage p0 = snap(hud);
            parry.perfectParry();
            hud.showActive(parry, 0.1);
            assertEquals(RoomBountyHud.Phase.ACTIVE, hud.currentPhase());
            WritableImage p1 = snap(hud);
            assertTrue(countDiff(p0, p1) > 150, "Progress 0->1 must visibly light first pip segment");
            parry.perfectParry();
            hud.showActive(parry, 0.1);
            assertEquals(RoomBountyHud.Phase.OBJECTIVE_MET, hud.currentPhase());
            assertTrue(snap(hud).getPixelReader().getColor(120, 38).getGreen() > 0.70,
                    "Met objective pips must glow radiant emerald");

            var trap = new RoomBounty(RoomBounty.Kind.TRAP_KILL, 3, 0, 1);
            trap.start();
            trap.trapKill();
            trap.trapKill();
            hud.showActive(trap, 0.1);
            assertEquals(RoomBountyHud.Phase.ACTIVE, hud.currentPhase());
            assertTrue(hud.accessibleSummary().contains("2/3"));
            // 4. Top-center placement inside CombatHudLayout: centered at x=(1280-368)/2=456, y=16, below Tab map backdrop!
            var nav = new CombatNavigationHud(pixelFont);
            var layout = new CombatHudLayout(1280, 720, new javafx.scene.layout.Pane(), new javafx.scene.layout.Pane(),
                    nav.map(), nav.wallet(), new javafx.scene.layout.Pane(), new javafx.scene.layout.Pane(), hud,
                    new javafx.scene.layout.Pane());
            new javafx.scene.Scene(layout, 1280, 720);
            layout.applyCss();
            layout.layout();
            assertEquals(456.0, hud.getLayoutX(), 1.0, "RoomBountyHud must sit horizontally centered at top of 1280px viewport");
            assertEquals(16.0, hud.getLayoutY(), 1.0, "RoomBountyHud must sit at top edge margin y=16");
            var backdrop = layout.lookup("#hud-map-backdrop");
            assertTrue(layout.getChildren().indexOf(hud) < layout.getChildren().indexOf(backdrop),
                    "RoomBountyHud must render below Tab expanded map backdrop");
        });
    }

    @Test
    void settlementCeremonyRespectsVisualOptionsTimersAndCleanlyHides() throws Exception {
        Preferences prefs = Preferences.userRoot().node("chambyrinth/test/bounty-hud-" + System.nanoTime());
        try {
            runOnFx(() -> {
                var visuals = new VisualOptions(prefs);
                var hud = new RoomBountyHud(pixelFont, visuals);
                var bounty = new RoomBounty(RoomBounty.Kind.PERFECT_PARRY, 2, 0, 1);
                bounty.start();
                bounty.perfectParry();
                bounty.perfectParry();
                assertTrue(bounty.completeOnClear());

                // Earned settlement stays visible for 3.0s and advances cleanly under NaN/negative dt guards.
                hud.showSettlement(bounty, true);
                assertEquals(RoomBountyHud.Phase.SETTLED_EARNED, hud.currentPhase());
                assertTrue(hud.isVisible());
                assertTrue(hud.accessibleSummary().contains("+1"));
                // At clock=0 the sheen starts off-canvas to the left and must not paint a clamped slab on the left interior.
                int leftInteriorAtZero = snap(hud).getPixelReader().getArgb(6, 24);
                visuals.set(VisualOptions.Channel.FLASH, 0.0);
                hud.tickIdle(0.0);
                assertEquals(leftInteriorAtZero, snap(hud).getPixelReader().getArgb(6, 24),
                        "Completion sheen must enter off-canvas without clamping a solid gold slab at x=4..20");
                visuals.set(VisualOptions.Channel.FLASH, 1.0);
                // VisualOptions FLASH=0 & PARTICLES=0 suppress sheen/sparkles at the exact same clock tick!
                hud.tickIdle(0.18);
                WritableImage fxOn = snap(hud);
                visuals.set(VisualOptions.Channel.FLASH, 0.0);
                visuals.set(VisualOptions.Channel.PARTICLES, 0.0);
                hud.tickIdle(0.0);
                hud.tickIdle(Double.NaN);
                hud.tickIdle(-1.0);
                WritableImage fxOff = snap(hud);
                assertTrue(countDiff(fxOn, fxOff) > 10, "Disabling FLASH/PARTICLES must visibly suppress sheen and sparkles at same frame");
                assertTrue(hud.isVisible());

                // Back-to-back active room entry cancels an in-flight settlement cleanly.
                var nextBounty = new RoomBounty(RoomBounty.Kind.NO_HEALTH_LOSS, 1, 0, 1);
                nextBounty.start();
                hud.showActive(nextBounty, 0.05);
                assertEquals(RoomBountyHud.Phase.ACTIVE, hud.currentPhase());
                assertTrue(hud.isVisible());
                hud.showSettlement(bounty, true);

                // Expire 3.0s settlement -> hides cleanly.
                for (int i = 0; i < 16; i++) hud.tickIdle(0.25);
                assertFalse(hud.isVisible());
                assertEquals(RoomBountyHud.Phase.HIDDEN, hud.currentPhase());

                // Missed settlement + immediate clear().
                hud.showSettlement(bounty, false);
                assertEquals(RoomBountyHud.Phase.SETTLED_MISSED, hud.currentPhase());
                assertTrue(hud.isVisible());
                hud.clear();
                assertFalse(hud.isVisible());
                assertEquals(RoomBountyHud.Phase.HIDDEN, hud.currentPhase());
            });
        } finally {
            prefs.removeNode();
        }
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
