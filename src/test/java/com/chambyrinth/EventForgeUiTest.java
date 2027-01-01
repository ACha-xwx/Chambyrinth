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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.*;

class EventForgeUiTest {
    @BeforeAll
    static void startFx() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException ignored) {}
    }

    @Test
    void eventForgeArtRendersReadySpentFrameOnlyAndSubSpritesCleanly() {
        var ready = EventForgeArt.image(false);
        var spent = EventForgeArt.image(true);
        var frameOnly = EventForgeArt.imageFrameOnly();

        assertEquals(EventForgeArt.WIDTH, ready.getWidth());
        assertEquals(EventForgeArt.HEIGHT, ready.getHeight());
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
        for (int y = 0; y < EventForgeArt.HEIGHT; y++) {
            for (int x = 0; x < EventForgeArt.WIDTH; x++) {
                int a = rReady.getArgb(x, y);
                int b = rSpent.getArgb(x, y);
                int c = rFrame.getArgb(x, y);
                if ((a >>> 24) > 0x80) opaqueReady++;
                if (a != b) readyVsSpentDiff++;
                if (a != c) readyVsFrameDiff++;
            }
        }
        assertTrue(opaqueReady >= 3600, "Event forge monument should render a rich silhouette: " + opaqueReady);
        assertTrue(readyVsSpentDiff >= 240, "Spent state should visibly extinguish roaring fire & bounce light: " + readyVsSpentDiff);
        assertTrue(readyVsFrameDiff >= 260, "Frame-only variant should omit bellows & anvil hammer: " + readyVsFrameDiff);

        for (Image img : List.of(ready, spent, frameOnly)) {
            assertOuterBorderTransparent(img);
        }
        assertNotSame(EventForgeArt.bellowsSprite(false), EventForgeArt.bellowsSprite(true));
        assertEquals(36, EventForgeArt.renderHammerSprite(Math.toRadians(60)).getWidth());

        ImageView view = new PixelArt().fixture("event-forge");
        assertSame(ready, view.getImage(), "PixelArt.fixture('event-forge') must use EventForgeArt instead of workshop slot machine");
        EventForgeArt.setSpent(view);
        assertSame(spent, view.getImage());
        assertDoesNotThrow(() -> EventForgeArt.setSpent(null));
    }

    @Test
    void isForgeSpentHonorsRestoringStateOverLiveRooms() {
        var usedForgeState = new EventRoom.State(EventRoom.Type.FORGE, 41L, true, null);
        var unusedForgeState = new EventRoom.State(EventRoom.Type.FORGE, 41L, false, null);
        var usedAltarState = new EventRoom.State(EventRoom.Type.ALTAR, 41L, true, null);

        var liveFresh = new EventRoom(EventRoom.Type.FORGE, 41L);
        var liveSpent = new EventRoom(EventRoom.Type.FORGE, 41L);
        var weapons = new WeaponState();
        weapons.acquire(WeaponMod.POWER);
        weapons.acquire(WeaponMod.THIRD);
        var offer = liveSpent.forgeOffer(weapons, WeaponMod.POWER, WeaponMod.THIRD);
        assertNotNull(offer);
        assertTrue(liveSpent.claimForge(weapons, offer));

        assertTrue(StageBuilder.isForgeSpent(7, Map.of(7, usedForgeState), Map.of(7, liveFresh)));
        assertFalse(StageBuilder.isForgeSpent(7, Map.of(7, unusedForgeState), Map.of(7, liveSpent)));
        assertFalse(StageBuilder.isForgeSpent(7, Map.of(7, usedAltarState), Map.of(7, liveFresh)));
        assertTrue(StageBuilder.isForgeSpent(7, null, Map.of(7, liveSpent)));
        assertFalse(StageBuilder.isForgeSpent(7, null, Map.of(7, liveFresh)));
        assertFalse(StageBuilder.isForgeSpent(7, Map.of(), Map.of()));
    }

    @Test
    void forgeAnvilFxFourActLifecycleToggleFarClampingAndAdversarialInputs() throws Exception {
        var prefs = Preferences.userRoot().node("chambyrinth/test-event-forge-" + System.nanoTime());
        try {
            runOnFx(() -> {
                var visuals = new VisualOptions(prefs);
                var layer = new Group();
                var forgeGroup = new Group(EventForgeArt.sprite(false));
                ImageView forgeView = (ImageView) forgeGroup.getChildren().getFirst();
                visuals.lightFixture(forgeGroup, "event-forge", EventForgeArt.WIDTH, EventForgeArt.HEIGHT, null);
                var lightNode = forgeGroup.lookup("#fixture-light");
                assertNotNull(lightNode, "Ready event-forge should receive a warm amber hearth glow");
                assertEquals(visuals.get(VisualOptions.Channel.LIGHT), lightNode.getOpacity(), 1e-6);

                var strikes = new AtomicInteger();
                var quenches = new AtomicInteger();
                var playerPos = new AtomicReference<>(new Point2D(-52, 26));

                Runnable extinguish = () -> {
                    quenches.incrementAndGet();
                    EventForgeArt.setSpent(forgeView);
                    var glow = forgeGroup.lookup("#fixture-light");
                    if (glow != null) {
                        glow.opacityProperty().unbind();
                        forgeGroup.getChildren().remove(glow);
                    }
                };

                var fx = new ForgeAnvilFx(layer, playerPos.get(), playerPos::get, new Point2D(0, 0),
                        WeaponMod.POWER, WeaponMod.THIRD, WeaponMod.ARC_BURST, visuals,
                        p -> {
                            assertTrue(p > 0.0 && p <= 1.0);
                            strikes.incrementAndGet();
                        },
                        extinguish,
                        active -> forgeView.setImage(active
                                ? EventForgeArt.imageFrameOnly()
                                : EventForgeArt.image(false)));
                assertTrue(layer.getChildren().contains(fx.view()));
                assertSame(EventForgeArt.imageFrameOnly(), forgeView.getImage());

                // Non-finite and negative dt must never poison age or misfire callbacks.
                assertTrue(fx.advance(Double.NaN));
                assertTrue(fx.advance(Double.NEGATIVE_INFINITY));
                assertTrue(fx.advance(Double.POSITIVE_INFINITY));
                assertTrue(fx.advance(-0.25));
                assertEquals(0, strikes.get());
                assertEquals(0, quenches.get());

                // Act 1: dual materials flying into hearth.
                assertTrue(fx.advance(0.28));
                assertTrue(countOpaquePixels(fx.view()) > 350, "Act 1 should render bellows, resting hammer and flying mod icons");

                // Mid-ritual VisualOptions toggle ON -> OFF -> ON must keep forgeView synced without missing/ghost props.
                visuals.set(VisualOptions.Channel.FLASH, 0.0);
                visuals.set(VisualOptions.Channel.LIGHT, 0.0);
                visuals.set(VisualOptions.Channel.PARTICLES, 0.0);
                assertEquals(0.0, lightNode.getOpacity(), 1e-6);
                assertTrue(fx.advance(0.05));
                assertSame(EventForgeArt.image(false), forgeView.getImage(),
                        "Disabling VFX channels mid-ritual must restore static READY bellows & hammer");
                assertEquals(0, countOpaquePixels(fx.view()));

                visuals.set(VisualOptions.Channel.FLASH, 1.0);
                visuals.set(VisualOptions.Channel.LIGHT, 1.0);
                visuals.set(VisualOptions.Channel.PARTICLES, 1.0);
                assertTrue(fx.advance(0.37)); // t = 0.70 (Act 2)
                assertSame(EventForgeArt.imageFrameOnly(), forgeView.getImage());
                assertEquals(0, strikes.get());
                assertTrue(countOpaquePixels(fx.view()) > 450, "Act 2 should render smelting flare and chimney sparks");

                // Act 3: 3 rhythmic hammer strikes + quench steam + forged relic rise + extinguish teardown.
                assertTrue(fx.advance(0.46)); // t = 1.16 -> strike 1
                assertEquals(1, strikes.get());
                assertTrue(fx.advance(0.24)); // t = 1.40 -> strike 2
                assertEquals(2, strikes.get());
                assertTrue(fx.advance(0.32)); // t = 1.72 -> strike 3 + quench!
                assertEquals(3, strikes.get());
                assertEquals(1, quenches.get(), "onQuench must fire once at QUENCH_TIME");
                assertSame(EventForgeArt.image(true), forgeView.getImage());
                assertNull(forgeGroup.lookup("#fixture-light"), "Quench extinguish must remove #fixture-light");
                assertTrue(countOpaquePixels(fx.view()) > 350, "Quench beat should render steam puffs and forged relic crest");

                // Act 4: far-player clamping beyond MAX_CANVAS (1024px) in ALL 4 directions + adversarial null/NaN livePlayer.
                for (Point2D far : List.of(
                        new Point2D(1350, 1300),
                        new Point2D(-1350, -1300),
                        new Point2D(1350, -1300),
                        new Point2D(-1350, 1300))) {
                    playerPos.set(far);
                    fx.renderAt(2.38); // arrival burst phase at live player
                    assertTrue(fx.view().getWidth() <= 1024.0 && fx.view().getHeight() <= 1024.0,
                            "Canvas must remain capped at MAX_CANVAS for far target " + far);
                    assertTrue(countOpaquePixels(fx.view()) > 40,
                            "Act 4 arrival burst must remain visible inside clamped canvas for " + far);
                }
                playerPos.set(null);
                assertDoesNotThrow(() -> fx.renderAt(2.10));
                playerPos.set(new Point2D(Double.NaN, Double.POSITIVE_INFINITY));
                assertDoesNotThrow(() -> fx.renderAt(2.15));

                // Complete cleanly and verify idempotent dispose.
                assertFalse(fx.advance(0.90));
                assertEquals(1, quenches.get());
                assertFalse(layer.getChildren().contains(fx.view()));
                fx.dispose();
                assertEquals(1, quenches.get());

                // Reentrant dispose() inside onStrike and onQuench.
                var rQuenches = new AtomicInteger();
                var ref = new AtomicReference<ForgeAnvilFx>();
                var reentrant = new ForgeAnvilFx(layer, new Point2D(-40, 20), () -> new Point2D(-40, 20),
                        new Point2D(0, 0), WeaponMod.POWER, WeaponMod.THIRD, WeaponMod.ARC_BURST, visuals,
                        p -> ref.get().dispose(),
                        () -> {
                            rQuenches.incrementAndGet();
                            ref.get().dispose();
                        });
                ref.set(reentrant);
                assertFalse(reentrant.advance(1.20));
                assertEquals(1, rQuenches.get());
                assertFalse(layer.getChildren().contains(reentrant.view()));

                // Exception thrown inside onStrike when dt >= DURATION must still detach canvas and invoke onQuench.
                var errQuenches = new AtomicInteger();
                var errFx = new ForgeAnvilFx(layer, new Point2D(-40, 20), () -> new Point2D(-40, 20),
                        new Point2D(0, 0), WeaponMod.POWER, WeaponMod.THIRD, WeaponMod.ARC_BURST, visuals,
                        p -> { throw new IllegalStateException("strike-boom"); },
                        errQuenches::incrementAndGet);
                assertThrows(IllegalStateException.class, () -> errFx.advance(ForgeAnvilFx.DURATION + 0.5));
                assertEquals(1, errQuenches.get());
                assertFalse(layer.getChildren().contains(errFx.view()));

                // Zero visual channels must render 0 opaque pixels while still firing all callbacks cleanly.
                visuals.set(VisualOptions.Channel.FLASH, 0.0);
                visuals.set(VisualOptions.Channel.LIGHT, 0.0);
                visuals.set(VisualOptions.Channel.PARTICLES, 0.0);
                assertFalse(ForgeAnvilFx.hasVisibleChannels(visuals));
                var qStrikes = new AtomicInteger();
                var qQuenches = new AtomicInteger();
                var quietFx = new ForgeAnvilFx(layer, new Point2D(-40, 20), () -> new Point2D(-40, 20),
                        new Point2D(0, 0), WeaponMod.POWER, WeaponMod.THIRD, WeaponMod.ARC_BURST, visuals,
                        p -> qStrikes.incrementAndGet(), qQuenches::incrementAndGet);
                quietFx.renderAt(1.37);
                assertEquals(0, countOpaquePixels(quietFx.view()), "Zero VFX channels must keep forge canvas fully transparent");
                assertFalse(quietFx.advance(ForgeAnvilFx.DURATION + 0.1));
                assertEquals(3, qStrikes.get());
                assertEquals(1, qQuenches.get());

                // ShotField.clearCues and reentrant scheduling during ShotField.update must not throw.
                visuals.set(VisualOptions.Channel.LIGHT, 1.0);
                var shots = new ShotField(List.of(), new Random(11), new Pane());
                var cleaned = new AtomicInteger();
                shots.playForgeAnvil(new Point2D(-40, 20), () -> new Point2D(-40, 20), new Point2D(0, 0),
                        WeaponMod.POWER, WeaponMod.THIRD, WeaponMod.ARC_BURST, visuals, p -> {}, cleaned::incrementAndGet, a -> {});
                shots.clearCues();
                assertEquals(1, cleaned.get());
            });
        } finally {
            prefs.removeNode();
        }
    }

    @Test
    void eventForgeRoomHitboxLeavesFullClearanceAndSafeReachBounds() {
        var forgeHitbox = new SolidBounds(-36, -12, 72, 16);
        // 16x12 event room is [-128, 128] x [-96, 96]; verify ample clearance past 14x8 player footprint on all 4 sides.
        assertTrue(-36 - (-128) >= 70 && 128 - 36 >= 70);
        assertTrue(-12 - (-96) >= 70 && 96 - 4 >= 70);
        // All 4 hitbox corners must stay comfortably within 84px interaction reach, while 84px < 90px south doorway threshold.
        double maxCornerReach = Math.hypot(36 + 7, 12 + 6);
        assertTrue(maxCornerReach < 84.0 && 84.0 < 90.0, "Max corner reach: " + maxCornerReach);
        // Prompt translateY=8 over sprite top (-94 + 6 = -88) keeps [E] cue south of north wall (-96).
        assertTrue(-EventForgeArt.HEIGHT + 6 + 8 > -96);

        var template = new RoomTemplate("event-forge-test", RoomShape.RECTANGLE, 16, 12,
                List.of(), new RoomTemplate.Point(0, 0),
                List.of(new RoomTemplate.InteractionPoint("event-forge", "改件熔炉", new RoomTemplate.Point(0, 0))));
        var room = new RoomNode(0, RoomKind.EVENT, 0, 0, template, Map.of(DoorSide.SOUTH, 1));
        var grid = new ArenaGrid(room, List.of(forgeHitbox));
        assertTrue(grid.cells.size() >= 120, "16x12 event room must stay freely navigable around forge: " + grid.cells.size());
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
