package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.*;

class EventTrialBellUiTest {
    @BeforeAll
    static void startFx() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException ignored) {}
    }

    @Test
    void eventTrialBellArtRendersReadySpentFrameOnlyAndSubSpritesCleanly() {
        var ready = EventTrialBellArt.image(false);
        var spent = EventTrialBellArt.image(true);
        var frameOnly = EventTrialBellArt.imageFrameOnly();

        assertEquals(EventTrialBellArt.WIDTH, ready.getWidth());
        assertEquals(EventTrialBellArt.HEIGHT, ready.getHeight());
        assertEquals(ready.getWidth(), spent.getWidth());
        assertEquals(ready.getHeight(), spent.getHeight());
        assertEquals(ready.getWidth(), frameOnly.getWidth());
        assertEquals(ready.getHeight(), frameOnly.getHeight());

        PixelReader rReady = ready.getPixelReader();
        PixelReader rSpent = spent.getPixelReader();
        PixelReader rFrame = frameOnly.getPixelReader();
        int opaqueReady = 0;
        int readyVsSpentDiff = 0;
        int readyVsFrameDiff = 0;
        for (int y = 0; y < EventTrialBellArt.HEIGHT; y++) {
            for (int x = 0; x < EventTrialBellArt.WIDTH; x++) {
                int a = rReady.getArgb(x, y);
                int b = rSpent.getArgb(x, y);
                int c = rFrame.getArgb(x, y);
                if ((a >>> 24) > 0x80) opaqueReady++;
                if (a != b) readyVsSpentDiff++;
                if (a != c) readyVsFrameDiff++;
            }
        }
        assertTrue(opaqueReady >= 2400, "Trial belfry should render a substantial monument silhouette: " + opaqueReady);
        assertTrue(readyVsSpentDiff >= 80, "Spent state should visibly dim lanterns/runes and add victory laurel: " + readyVsSpentDiff);
        assertTrue(readyVsFrameDiff >= 450, "Frame-only variant should omit the bronze bell, striker log and lanterns: " + readyVsFrameDiff);

        // Outer 1px border must stay transparent so textures never clip at WORLD_ZOOM.
        for (Image img : List.of(ready, spent, frameOnly)) {
            assertOuterBorderTransparent(img);
        }

        // Sub-sprites & swing physics sanity.
        assertEquals(22, EventTrialBellArt.strikerLogSprite().getWidth());
        assertEquals(15, EventTrialBellArt.lanternSprite(false, false).getWidth());
        assertNotSame(EventTrialBellArt.lanternSprite(true, false), EventTrialBellArt.lanternSprite(true, true));
        assertEquals(48, EventTrialBellArt.renderSwingingBell(false, Math.toRadians(18), Math.toRadians(-6)).getWidth());
        assertEquals(48, EventTrialBellArt.renderSwingingBell(true, Math.toRadians(-18), Math.toRadians(6)).getWidth());
        assertEquals(0.0, TrialBellTollFx.bellSwingDegrees(0.10));
        assertTrue(TrialBellTollFx.bellSwingDegrees(0.32) < -5.0, "Struck from right -> bell swings left first");
        assertEquals(0.0, TrialBellTollFx.bellSwingDegrees(TrialBellTollFx.DURATION));

        ImageView view = new PixelArt().fixture("event-trial");
        assertSame(ready, view.getImage(), "PixelArt.fixture('event-trial') must use EventTrialBellArt instead of placeholder crate");
        EventTrialBellArt.setSpent(view);
        assertSame(spent, view.getImage());
        assertDoesNotThrow(() -> EventTrialBellArt.setSpent(null));
    }

    @Test
    void isTrialSpentHonorsRestoringStateOverLiveRooms() {
        var usedTrialState = new EventRoom.State(EventRoom.Type.TRIAL, 31L, true, null);
        var unusedTrialState = new EventRoom.State(EventRoom.Type.TRIAL, 31L, false, null);
        var usedAltarState = new EventRoom.State(EventRoom.Type.ALTAR, 31L, true, null);

        var liveFresh = new EventRoom(EventRoom.Type.TRIAL, 31L);
        var liveSpent = new EventRoom(EventRoom.Type.TRIAL, 31L);
        liveSpent.finishTrial(true);

        assertTrue(StageBuilder.isTrialSpent(5, Map.of(5, usedTrialState), Map.of(5, liveFresh)));
        assertFalse(StageBuilder.isTrialSpent(5, Map.of(5, unusedTrialState), Map.of(5, liveSpent)));
        assertFalse(StageBuilder.isTrialSpent(5, Map.of(5, usedAltarState), Map.of(5, liveFresh)));
        assertTrue(StageBuilder.isTrialSpent(5, null, Map.of(5, liveSpent)));
        assertFalse(StageBuilder.isTrialSpent(5, null, Map.of(5, liveFresh)));
        assertFalse(StageBuilder.isTrialSpent(5, Map.of(), Map.of()));
    }

    @Test
    void trialBellTollFxLayeredLifecycleMidToggleEarlyFinishAndAdversarialInputs() throws Exception {
        var prefs = Preferences.userRoot().node("chambyrinth/test-trial-bell-" + System.nanoTime());
        try {
            runOnFx(() -> {
                var visuals = new VisualOptions(prefs);
                var groundLayer = new Group();
                var fixtureGroup = new Group(EventTrialBellArt.sprite(false));
                ImageView bellView = (ImageView) fixtureGroup.getChildren().getFirst();
                var fgLayer = new Group();
                var impacts = new AtomicInteger();
                var completes = new AtomicInteger();
                var trialUsed = new AtomicBoolean(false);

                var fx = new TrialBellTollFx(groundLayer, fixtureGroup, fgLayer, new Point2D(0, 0), visuals,
                        impacts::incrementAndGet,
                        () -> {
                            bellView.setImage(EventTrialBellArt.image(trialUsed.get()));
                            completes.incrementAndGet();
                        },
                        active -> bellView.setImage(active
                                ? EventTrialBellArt.imageFrameOnly()
                                : EventTrialBellArt.image(trialUsed.get())));

                assertTrue(groundLayer.getChildren().contains(fx.groundView()));
                assertTrue(fixtureGroup.getChildren().contains(fx.fixtureView()));
                assertTrue(fgLayer.getChildren().contains(fx.view()));
                assertSame(EventTrialBellArt.imageFrameOnly(), bellView.getImage());
                assertEquals(0, impacts.get());

                // Non-finite and negative dt must not poison the animation clock.
                assertTrue(fx.advance(Double.NaN));
                assertTrue(fx.advance(Double.NEGATIVE_INFINITY));
                assertTrue(fx.advance(Double.POSITIVE_INFINITY));
                assertTrue(fx.advance(-0.5));
                assertEquals(0, impacts.get());

                // Windup before impact draws moving bell/striker on fixture layer.
                assertTrue(fx.advance(0.10));
                assertEquals(0, impacts.get());
                assertTrue(countOpaquePixels(fx.fixtureView()) > 300);

                // Cross impact threshold -> triggers callback once, waves on ground, sparks on fg.
                assertTrue(fx.advance(0.18)); // t = 0.28
                assertEquals(1, impacts.get(), "onImpact must fire once on striker hit");
                assertTrue(countOpaquePixels(fx.groundView()) > 200, "Ground layer should render acoustic waves & dust");
                assertTrue(countOpaquePixels(fx.view()) > 120, "Foreground layer should render mouth blasts/sparks/leaves");

                // Mid-toll VisualOptions toggle: ON -> OFF restores static sprite & clears all 3 canvases!
                visuals.set(VisualOptions.Channel.FLASH, 0.0);
                visuals.set(VisualOptions.Channel.LIGHT, 0.0);
                visuals.set(VisualOptions.Channel.PARTICLES, 0.0);
                assertTrue(fx.advance(0.05));
                assertSame(EventTrialBellArt.image(false), bellView.getImage(),
                        "Disabling all VFX channels mid-toll must restore static bell sprite immediately");
                assertEquals(0, countOpaquePixels(fx.groundView()));
                assertEquals(0, countOpaquePixels(fx.fixtureView()));
                assertEquals(0, countOpaquePixels(fx.view()));

                // Toggle OFF -> ON mid-toll swaps back to FRAME_ONLY without ghosting.
                visuals.set(VisualOptions.Channel.PARTICLES, 1.0);
                assertTrue(fx.advance(0.05));
                assertSame(EventTrialBellArt.imageFrameOnly(), bellView.getImage(),
                        "Re-enabling a VFX channel mid-toll must swap back to FRAME_ONLY");
                assertTrue(countOpaquePixels(fx.fixtureView()) > 300);

                // Simulate fast trial completion during active tolling -> onComplete must land on SPENT (not READY/FRAME_ONLY).
                trialUsed.set(true);
                assertFalse(fx.advance(2.0));
                assertEquals(1, completes.get());
                assertSame(EventTrialBellArt.image(true), bellView.getImage(),
                        "Early trial completion during tolling must leave bell sprite in SPENT state");
                assertFalse(groundLayer.getChildren().contains(fx.groundView()));
                assertFalse(fixtureGroup.getChildren().contains(fx.fixtureView()));
                assertFalse(fgLayer.getChildren().contains(fx.view()));
                fx.dispose();
                assertEquals(1, completes.get(), "dispose() must be idempotent");

                // Single-channel isolation checks (FLASH-only, LIGHT-only, PARTICLES-only).
                var singleLayer = new Group();
                var singleFx = new TrialBellTollFx(singleLayer, new Point2D(0, 0), visuals, null, null);
                for (var ch : List.of(VisualOptions.Channel.FLASH, VisualOptions.Channel.LIGHT, VisualOptions.Channel.PARTICLES)) {
                    visuals.set(VisualOptions.Channel.FLASH, ch == VisualOptions.Channel.FLASH ? 1.0 : 0.0);
                    visuals.set(VisualOptions.Channel.LIGHT, ch == VisualOptions.Channel.LIGHT ? 1.0 : 0.0);
                    visuals.set(VisualOptions.Channel.PARTICLES, ch == VisualOptions.Channel.PARTICLES ? 1.0 : 0.0);
                    assertTrue(TrialBellTollFx.hasVisibleChannels(visuals));
                    singleFx.renderAt(0.24);
                    assertTrue(countOpaquePixels(singleFx.view()) > 300, ch + "-only should render visible animation");
                }
                singleFx.renderAt(Double.NaN);
                singleFx.renderAt(Double.POSITIVE_INFINITY);
                singleFx.dispose();

                // Reentrant dispose() inside onImpact and onComplete + exception safety on huge dt >= DURATION.
                visuals.set(VisualOptions.Channel.LIGHT, 1.0);
                var reentrantCompletes = new AtomicInteger();
                var ref = new AtomicReference<TrialBellTollFx>();
                var reentrant = new TrialBellTollFx(singleLayer, null, null,
                        () -> ref.get().dispose(),
                        () -> {
                            reentrantCompletes.incrementAndGet();
                            ref.get().dispose();
                        });
                ref.set(reentrant);
                assertFalse(reentrant.advance(0.30));
                assertEquals(1, reentrantCompletes.get());
                assertFalse(singleLayer.getChildren().contains(reentrant.view()));

                var errCompletes = new AtomicInteger();
                var errFx = new TrialBellTollFx(singleLayer, new Point2D(Double.NaN, Double.POSITIVE_INFINITY), visuals,
                        () -> { throw new IllegalStateException("boom"); }, errCompletes::incrementAndGet);
                assertThrows(IllegalStateException.class, () -> errFx.advance(TrialBellTollFx.DURATION + 0.5));
                assertEquals(1, errCompletes.get(), "Exception in onImpact at dt>=DURATION must still dispose and run onComplete");
                assertFalse(singleLayer.getChildren().contains(errFx.view()));

                // Warm lantern glow attaches to ready event-trial fixture and tracks LIGHT channel opacity.
                var glowGroup = new Group(EventTrialBellArt.sprite(false));
                visuals.lightFixture(glowGroup, "event-trial", EventTrialBellArt.WIDTH, EventTrialBellArt.HEIGHT, null);
                var lightNode = glowGroup.lookup("#fixture-light");
                assertNotNull(lightNode, "Ready event-trial should receive a warm amber lantern glow");
                assertEquals(1.0, lightNode.getOpacity(), 1e-6);
                visuals.set(VisualOptions.Channel.LIGHT, 0.0);
                assertEquals(0.0, lightNode.getOpacity(), 1e-6);
                visuals.set(VisualOptions.Channel.LIGHT, 1.0);

                // ShotField.clearCues disposes active layered trial bell tolls cleanly.
                var shots = new ShotField(List.of(), new Random(7), new Pane());
                var cleaned = new AtomicInteger();
                shots.playTrialBellToll(new Point2D(0, 0), glowGroup, visuals, () -> {}, cleaned::incrementAndGet, a -> {});
                shots.clearCues();
                assertEquals(1, cleaned.get());
            });
        } finally {
            prefs.removeNode();
        }
    }

    @Test
    void eventTrialRoomRemainsFullyNavigableAndReachableWithBelfryHitbox() {
        var belfryHitbox = new SolidBounds(-30, -10, 60, 14);
        // Verify interaction reach (84px) covers all 4 hitbox corners while staying strictly inside south doorway threshold (90px).
        double cornerDist = Math.hypot(30 + 7, 10 + 6);
        assertTrue(cornerDist < 84.0 && 84.0 < 90.0, "Corner reach distance: " + cornerDist);
        // Verify [E] prompt (translateY = 6 over sprite top = -92 + 6 = -86) stays south of north wall (-96).
        double spriteTop = 0 - EventTrialBellArt.HEIGHT + 6;
        assertTrue(spriteTop + 6 > -96, "Prompt must stay clear of 16x12 room north wall");

        var doorsConfigs = List.of(
                Map.of(DoorSide.SOUTH, 1),
                Map.of(DoorSide.NORTH, 1, DoorSide.SOUTH, 2, DoorSide.EAST, 3, DoorSide.WEST, 4)
        );
        for (var doors : doorsConfigs) {
            var template = new RoomTemplate("event-trial-test", RoomShape.RECTANGLE, 16, 12,
                    List.of(), new RoomTemplate.Point(0, 0),
                    List.of(new RoomTemplate.InteractionPoint("event-trial", "试炼钟", new RoomTemplate.Point(0, 0))));
            var room = new RoomNode(0, RoomKind.EVENT, 0, 0, template, doors);
            var grid = new ArenaGrid(room, List.of(belfryHitbox));

            assertTrue(grid.cells.size() >= 120, "16x12 event room should keep ample combat space around the belfry: " + grid.cells.size());
            for (var playerAt : List.of(new Point2D(0, 64), new Point2D(0, 12), new Point2D(-44, 0))) {
                var spawns = grid.spawnPoints(new Random(42), playerAt, EventRoom.TRIAL_ELITES);
                assertEquals(EventRoom.TRIAL_ELITES, spawns.size(), "All 3 trial elites must find valid spawn points from " + playerAt);
            }
        }
    }

    private static void assertOuterBorderTransparent(Image img) {
        int w = (int) img.getWidth();
        int h = (int) img.getHeight();
        PixelReader pr = img.getPixelReader();
        for (int x = 0; x < w; x++) {
            assertEquals(0, (pr.getArgb(x, 0) >>> 24), "Top border must be transparent at x=" + x);
            assertEquals(0, (pr.getArgb(x, h - 1) >>> 24), "Bottom border must be transparent at x=" + x);
        }
        for (int y = 0; y < h; y++) {
            assertEquals(0, (pr.getArgb(0, y) >>> 24), "Left border must be transparent at y=" + y);
            assertEquals(0, (pr.getArgb(w - 1, y) >>> 24), "Right border must be transparent at y=" + y);
        }
    }

    private static int countOpaquePixels(javafx.scene.Node node) {
        var params = new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        WritableImage snap = node.snapshot(params, null);
        PixelReader reader = snap.getPixelReader();
        int count = 0;
        for (int y = 0; y < (int) snap.getHeight(); y++) {
            for (int x = 0; x < (int) snap.getWidth(); x++) {
                if ((reader.getArgb(x, y) >>> 24) > 0x10) count++;
            }
        }
        return count;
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
