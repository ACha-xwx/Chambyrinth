package com.chambyrinth;

import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.*;

class EventAltarAndWorkshopUiTest {
    private static String font = "System";

    @BeforeAll
    static void startFx() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException ignored) {}
        var load = new FutureTask<String>(() -> {
            try (var stream = EventAltarAndWorkshopUiTest.class.getResourceAsStream(
                    "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf")) {
                if (stream != null) {
                    Font loaded = Font.loadFont(stream, 12);
                    if (loaded != null) return loaded.getName();
                }
            }
            return "System";
        });
        Platform.runLater(load);
        font = load.get(10, TimeUnit.SECONDS);
    }

    @Test
    void eventAltarArtRendersRunicCrystalAndSpentWispOffFxThread() {
        var lit = EventAltarArt.image(false);
        var spent = EventAltarArt.image(true);
        assertEquals(EventAltarArt.WIDTH, lit.getWidth());
        assertEquals(EventAltarArt.HEIGHT, lit.getHeight());
        assertEquals(lit.getWidth(), spent.getWidth());
        assertEquals(lit.getHeight(), spent.getHeight());

        PixelReader rLit = lit.getPixelReader();
        PixelReader rSpent = spent.getPixelReader();
        int crystalCrimsonPixels = 0;
        int pillarFlamePixels = 0;
        int diffPixels = 0;
        for (int y = 0; y < EventAltarArt.HEIGHT; y++) {
            for (int x = 0; x < EventAltarArt.WIDTH; x++) {
                int a = rLit.getArgb(x, y);
                int b = rSpent.getArgb(x, y);
                if (a != b) diffPixels++;
                int alpha = (a >>> 24) & 0xFF;
                int red = (a >>> 16) & 0xFF;
                int green = (a >>> 8) & 0xFF;
                int blue = a & 0xFF;
                if (y >= 6 && y <= 18 && x >= 26 && x <= 38 && alpha > 200 && red > 150) {
                    crystalCrimsonPixels++;
                }
                if (y >= 19 && y <= 24 && (x <= 15 || x >= 48) && alpha > 200 && red > 200 && green > 120 && blue < 230) {
                    pillarFlamePixels++;
                }
            }
        }
        assertTrue(crystalCrimsonPixels >= 28, "Lit altar should display a floating crimson Blood-Pact crystal");
        assertTrue(pillarFlamePixels >= 8, "Lit altar should display twin stone pillar spirit flames");
        assertTrue(diffPixels >= 160, "Spent altar should visibly extinguish crystal, pillar flames and dais runes");

        ImageView view = new PixelArt().fixture("event-altar");
        assertSame(lit, view.getImage(), "PixelArt.fixture('event-altar') must use EventAltarArt instead of dining table");
        EventAltarArt.setSpent(view);
        assertSame(spent, view.getImage());
    }

    @Test
    void stageBuilderAltarSpentRespectsRestoringSaveAndRoomIdIsolation() {
        var fresh = new EventRoom(EventRoom.Type.ALTAR, 42L);
        var usedState = new EventRoom.State(EventRoom.Type.ALTAR, 42L, true, WeaponState.Profile.PISTOL);
        var unusedState = new EventRoom.State(EventRoom.Type.ALTAR, 99L, false, null);
        var trialUsedState = new EventRoom.State(EventRoom.Type.TRIAL, 77L, true, null);

        // Restoring save must win over freshly constructed live EventRooms before restoreFloor() runs.
        assertTrue(StageBuilder.isAltarSpent(5, Map.of(5, usedState, 8, unusedState), Map.of(5, fresh)));
        assertFalse(StageBuilder.isAltarSpent(8, Map.of(5, usedState, 8, unusedState), Map.of(5, fresh)));
        assertFalse(StageBuilder.isAltarSpent(9, Map.of(9, trialUsedState), Map.of()));
        assertFalse(StageBuilder.isAltarSpent(5, null, Map.of(5, fresh)));

        var spentLive = EventRoom.restore(usedState);
        assertTrue(StageBuilder.isAltarSpent(5, null, Map.of(5, spentLive)));
        assertFalse(StageBuilder.isAltarSpent(6, null, Map.of(5, spentLive)));
    }

    @Test
    void altarAscensionFxPlaysFourActsRespectsVisualChannelsAndSurvivesAdversarialInputs() throws Exception {
        var prefs = Preferences.userRoot().node("chambyrinth/test-ascension-" + System.nanoTime());
        try {
            var task = new FutureTask<Void>(() -> {
                var visuals = new VisualOptions(prefs);
                var parent = new Group();
                var ascendCount = new AtomicInteger();
                var playerPos = new AtomicReference<>(new Point2D(90, 210));
                var fx = new AltarAscensionFx(
                        parent,
                        playerPos.get(),
                        playerPos::get,
                        new Point2D(160, 170),
                        WeaponMod.ARC_BURST,
                        visuals,
                        ascendCount::incrementAndGet
                );
                assertEquals(1, parent.getChildren().size());

                var params = new SnapshotParameters();
                params.setFill(Color.TRANSPARENT);
                double[] acts = {0.20, 0.80, 1.30, 1.90};
                WritableImage[] frames = new WritableImage[acts.length];
                for (int i = 0; i < acts.length; i++) {
                    fx.renderAt(acts[i]);
                    frames[i] = fx.view().snapshot(params, null);
                    assertTrue(opaquePixels(frames[i]) >= 80, "Act " + (i + 1) + " should render visible pixel craft");
                }
                for (int i = 1; i < frames.length; i++) {
                    assertTrue(diffPixels(frames[i - 1], frames[i]) >= 120,
                            "Act " + i + " and Act " + (i + 1) + " should differ clearly");
                }

                // Moving player far away expands the dynamic canvas so Act 4 relic & starburst never clip.
                double initialWidth = fx.view().getWidth();
                playerPos.set(new Point2D(420, 380));
                assertDoesNotThrow(() -> fx.renderAt(2.05));
                assertTrue(fx.view().getWidth() > initialWidth, "Canvas should expand when player moves away during ritual");

                // Null / non-finite livePlayer coordinates & adversarial clocks must never corrupt state or throw.
                playerPos.set(null);
                assertDoesNotThrow(() -> fx.renderAt(1.85));
                playerPos.set(new Point2D(Double.NaN, Double.POSITIVE_INFINITY));
                assertDoesNotThrow(() -> fx.renderAt(1.85));
                playerPos.set(new Point2D(90, 210));

                assertDoesNotThrow(() -> fx.renderAt(-5.0));
                assertDoesNotThrow(() -> fx.renderAt(Double.NaN));
                assertDoesNotThrow(() -> fx.renderAt(Double.POSITIVE_INFINITY));

                // Adversarial advance(dt) must NOT poison age to NaN or prematurely kill ritual.
                assertTrue(fx.advance(Double.NaN));
                assertTrue(fx.advance(Double.POSITIVE_INFINITY));
                assertTrue(fx.advance(-1.0));
                assertEquals(0, ascendCount.get());

                // Live advancement: onAscend fires once at Act 3 eruption and canvas detaches at DURATION.
                assertTrue(fx.advance(0.60));
                assertEquals(0, ascendCount.get(), "onAscend must wait until Act 3 eruption");
                assertTrue(fx.advance(0.50));
                assertEquals(1, ascendCount.get(), "onAscend must fire when Act 3 begins");
                assertTrue(fx.advance(0.60));
                assertEquals(1, ascendCount.get(), "onAscend must not fire twice");
                assertFalse(fx.advance(0.80), "Ritual must finish past DURATION");
                assertTrue(parent.getChildren().isEmpty(), "Completed ritual canvas must detach from parent");

                // VisualOptions zeroed channels must silence flash/light/particle glow cleanly.
                visuals.set(VisualOptions.Channel.FLASH, 0.0);
                visuals.set(VisualOptions.Channel.LIGHT, 0.0);
                visuals.set(VisualOptions.Channel.PARTICLES, 0.0);
                var quietFx = new AltarAscensionFx(
                        parent, new Point2D(90, 210), () -> new Point2D(90, 210),
                        new Point2D(160, 170), WeaponMod.ARC_BURST, visuals, null);
                quietFx.renderAt(0.80);
                int quietAct2Pixels = opaquePixels(quietFx.view().snapshot(params, null));
                assertEquals(0, quietAct2Pixels, "Act 2 overcharge/runes/motes must stay silent when all visual channels are 0");
                quietFx.dispose();

                // Early dispose before eruption detaches canvas even if onAscend throws, and invokes callback once.
                var throwingCount = new AtomicInteger();
                var earlyFx = new AltarAscensionFx(
                        parent, null, null, new Point2D(Double.NaN, 170),
                        null, null, () -> {
                            throwingCount.incrementAndGet();
                            throw new IllegalStateException("simulated listener error");
                        });
                assertThrows(IllegalStateException.class, earlyFx::dispose);
                assertTrue(parent.getChildren().isEmpty(), "Canvas must detach even when onAscend throws");
                assertDoesNotThrow(earlyFx::dispose);
                assertEquals(1, throwingCount.get());
                return null;
            });
            Platform.runLater(task);
            task.get(15, TimeUnit.SECONDS);
        } finally {
            prefs.removeNode();
        }
    }

    @Test
    void shotFieldAltarRitualLifecycleAndReentrancyAreSafe() throws Exception {
        var task = new FutureTask<Void>(() -> {
            var field = new ShotField(List.of());
            var ascended = new AtomicInteger();

            // Reentrant callback adding a second ritual during ShotField.update must not throw CME.
            field.playAltarAscension(
                    new Point2D(60, 120), () -> new Point2D(60, 120), new Point2D(120, 90),
                    WeaponMod.ARC_BURST, null, () -> {
                        ascended.incrementAndGet();
                        field.playAltarAscension(
                                new Point2D(80, 120), () -> new Point2D(80, 120), new Point2D(140, 90),
                                WeaponMod.PRISM_MATRIX, null, ascended::incrementAndGet);
                    });
            assertEquals(1, field.bodyCueLayer.getChildren().size());

            field.update(1.10, null);
            assertEquals(1, ascended.get());
            assertEquals(2, field.bodyCueLayer.getChildren().size());

            // clearCues() mid-ritual must detach all canvases and finalize pending onAscend callbacks once.
            field.clearCues();
            assertEquals(2, ascended.get());
            assertTrue(field.bodyCueLayer.getChildren().isEmpty());
            return null;
        });
        Platform.runLater(task);
        task.get(15, TimeUnit.SECONDS);
    }

    @Test
    void altarLightFixtureAndRestoredWorkshopDoubleBrassControlsRenderCleanly() throws Exception {
        var prefs = Preferences.userRoot().node("chambyrinth/test-altar-" + System.nanoTime());
        try {
            var task = new FutureTask<Void>(() -> {
                var visuals = new VisualOptions(prefs);
                var group = new Group(EventAltarArt.sprite(false));
                visuals.lightFixture(group, "event-altar", EventAltarArt.WIDTH, EventAltarArt.HEIGHT, null);
                assertNotNull(group.lookup("#fixture-light"), "Lit event-altar should receive a crimson ground glow");

                var weapons = new WeaponState();
                var vitals = new PlayerVitals(weapons);
                var machine = SlotMachine.workshopStrategy(true, 17);
                machine.strategy.bind(vitals, amount -> {});
                var panel = WorkshopPanel.create(machine, weapons, () -> 10, () -> {}, () -> {}, () -> {}, font);
                var root = new StackPane(panel);
                new Scene(root, 1280, 720);
                root.applyCss();
                root.layout();

                var spin = (Button) root.lookup("#workshop-spin");
                assertNotNull(spin);
                var border = spin.getBorder();
                assertNotNull(border);
                assertEquals(2, border.getStrokes().size(), "Restored workshop spin pedal must have double brass border");
                assertEquals(Color.web("#845a20"), border.getStrokes().get(0).getTopStroke());
                assertEquals(Color.web("#d6a03e"), border.getStrokes().get(1).getTopStroke());
                assertEquals(10.0, border.getStrokes().get(0).getRadii().getTopLeftHorizontalRadius(), 0.01);

                var overclock = (Button) root.lookup("#workshop-overclock");
                assertNotNull(overclock);
                assertEquals(10.0, overclock.getBorder().getStrokes().get(0).getRadii().getTopLeftHorizontalRadius(), 0.01);

                // Toggle overclock active state and verify rounded double brass border + readable label.
                overclock.fire();
                root.applyCss();
                root.layout();
                assertTrue(overclock.getStyleClass().contains("workshop-overclock-active"));
                assertEquals(2, overclock.getBorder().getStrokes().size());
                assertEquals(Color.web("#845a20"), overclock.getBorder().getStrokes().get(0).getTopStroke());
                assertEquals(Color.web("#ffe080"), overclock.getBorder().getStrokes().get(1).getTopStroke());
                assertEquals(10.0, overclock.getBorder().getStrokes().get(0).getRadii().getTopLeftHorizontalRadius(), 0.01);

                var loadout = (Region) root.lookup("#workshop-loadout");
                assertNotNull(loadout);
                assertEquals(12.0, loadout.getBorder().getStrokes().get(0).getRadii().getTopLeftHorizontalRadius(), 0.01);

                root.getChildren().clear();
                return null;
            });
            Platform.runLater(task);
            task.get(15, TimeUnit.SECONDS);
        } finally {
            prefs.removeNode();
        }
    }

    private static int opaquePixels(WritableImage img) {
        var r = img.getPixelReader();
        int count = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                if (((r.getArgb(x, y) >>> 24) & 0xFF) > 24) count++;
            }
        }
        return count;
    }

    private static int diffPixels(WritableImage a, WritableImage b) {
        var ra = a.getPixelReader();
        var rb = b.getPixelReader();
        int diff = 0;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                if (ra.getArgb(x, y) != rb.getArgb(x, y)) diff++;
            }
        }
        return diff;
    }
}
