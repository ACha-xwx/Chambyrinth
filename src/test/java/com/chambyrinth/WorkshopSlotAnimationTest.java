package com.chambyrinth;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.*;

class WorkshopSlotAnimationTest {
    private static final int[] EMPTY = {-1,-1,-1,-1,-1,-1,-1,-1,-1};
    private static final int[] ORDINARY = {0,1,2,2,3,4,4,5,0};
    private static final int[] TWO = {0,0,1,1,2,3,3,4,5};
    private static final int[] SIX = {2,2,1,2,2,3,2,2,2};
    private static final int[] JACKPOT = {2,2,2,2,2,2,2,2,2};
    private static final int[] PARALLEL = {2,2,2,0,3,4,1,1,1};
    private static final int[] CROSSED = {2,2,2,3,2,4,5,2,3};

    @BeforeAll static void loadJavaFx() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
    }

    private static void onFx(Callable<Void> action) throws Exception {
        var task = new FutureTask<>(action);
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test void jackpotRequiresNineMatchingNonnegativeCells() {
        assertTrue(SlotMachine.isJackpot(JACKPOT));
        assertFalse(SlotMachine.isJackpot(SIX));
        assertFalse(SlotMachine.isJackpot(EMPTY));
        assertFalse(SlotMachine.isJackpot(new int[]{2,2,2}));
        assertFalse(new SlotMachine(null, true, 42).isJackpot());
    }

    @Test void threePacesSettleBeforeThePlaythroughDeadline() throws Exception {
        assertEquals(0, WorkshopSlotView.suspenseMask(ORDINARY));
        assertEquals(1, WorkshopSlotView.suspenseMask(TWO));
        assertTrue(WorkshopSlotView.fullBoardSuspense(SIX));
        assertFalse(WorkshopSlotView.fullBoardSuspense(TWO));
        onFx(() -> {
            verifyDeadline(ORDINARY, .93);
            verifyDeadline(TWO, 1.05);
            verifyDeadline(SIX, 1.08);
            verifyDeadline(JACKPOT, 1.08);
            return null;
        });
    }

    private static void verifyDeadline(int[] result, double deadline) {
        var view = new WorkshopSlotView(new SlotMachine(null, true, 42), null, "System");
        int[] settlements = {0};
        view.startReveal(EMPTY, result, SlotMachine.lines(result), () -> settlements[0]++);
        view.advance(deadline - .01);
        assertTrue(view.isSpinning());
        assertEquals(0, settlements[0]);
        view.advance(.01);
        assertFalse(view.isSpinning());
        assertEquals(1, settlements[0]);
        view.advance(2.5);
        assertEquals(1, settlements[0]);
        view.stop();
    }

    @Test void turboCompletesOnceAndDoesNotChangeMachine() throws Exception {
        onFx(() -> {
            var machine = new SlotMachine(null, true, 42);
            var view = new WorkshopSlotView(machine, null, "System");
            int[] settlements = {0};
            view.startReveal(EMPTY, JACKPOT, List.of(0,1,2,3,4,5,6,7), () -> settlements[0]++);
            view.advance(.20);
            view.turbo();
            view.advance(.10);
            assertFalse(view.isSpinning());
            assertEquals(1, settlements[0]);
            assertEquals(0, machine.spins());
            assertTrue(machine.prizes().isEmpty());
            view.stop();
            return null;
        });
    }

    @Test void parallelElectricArcsStartOnTheSecondBeatAboveTheReels() throws Exception {
        onFx(() -> {
            var view = revealForEffects(PARALLEL);
            view.advance(.23);
            var firstBeat = snapshot(view);
            view.advance(.03);
            var secondBeat = snapshot(view);
            for (int x = 108; x <= 234; x += 63) {
                int before = cyanPixels(firstBeat, x - 12, 258, 25, 27);
                int after = cyanPixels(secondBeat, x - 12, 258, 25, 27);
                assertTrue(after > before + 12,
                        "The second winning row should connect the corresponding reel cell at x=" + x);
            }
            view.stop();
            return null;
        });
    }

    @Test void intersectingLinesLightTheOverlappingCellAfterBeatTwo() throws Exception {
        onFx(() -> {
            var view = revealForEffects(CROSSED);
            view.advance(.23);
            var firstBeat = snapshot(view);
            view.advance(.03);
            var secondBeat = snapshot(view);
            assertTrue(cyanPixels(secondBeat, 143, 228, 58, 24)
                            > cyanPixels(firstBeat, 143, 228, 58, 24) + 24,
                    "The shared cell of the winning row and column should get a blue ring");
            view.stop();
            return null;
        });
    }

    @Test void electricDetailsRespectTheLightIntensitySetting() throws Exception {
        Preferences prefs = Preferences.userRoot().node("chambyrinth-electric-light-" + java.util.UUID.randomUUID());
        try {
            var options = new VisualOptions(prefs);
            options.set(VisualOptions.Channel.LIGHT, 0);
            onFx(() -> {
                var bright = revealForEffects(PARALLEL, null);
                bright.advance(.24);
                var fullLight = snapshot(bright);

                var dimmed = revealForEffects(PARALLEL, options);
                dimmed.advance(.24);
                var noLight = snapshot(dimmed);

                int fullArc = cyanPixels(fullLight, 96, 240, 150, 60);
                int dimArc = cyanPixels(noLight, 96, 240, 150, 60);
                assertTrue(fullArc > dimArc + 24, "setting LIGHT to zero should dim the electric arcs");
                bright.stop();
                dimmed.stop();
                return null;
            });
        } finally {
            prefs.removeNode();
        }
    }

    @Test void prizeBeamsFollowTheirWinningCardsAfterTheFirstCardIsRemoved() throws Exception {
        onFx(() -> {
            var machine = new SlotMachine(null, true, 42);
            var weapons = new WeaponState();
            assertTrue(machine.spin(weapons, 1, () -> {}));
            assertTrue(machine.spin(weapons, 1, () -> {}));
            var view = new WorkshopSlotView(machine, null, "System");
            var overlay = new Canvas(900, 600);
            var beam = new Canvas(900, 600);
            var upper = prizeCard(15, 15, new SlotMachine.Prize(2, 0, WeaponMod.SPLITTER));
            var lower = prizeCard(190, 150, new SlotMachine.Prize(2, 2, WeaponMod.POWER));
            var older = prizeCard(275, 245, new SlotMachine.Prize(1, 2, WeaponMod.FUSE));
            var prizes = new Pane(older, lower, upper);
            prizes.resizeRelocate(420, 80, 410, 360);
            prizes.setManaged(false);
            var root = new Pane(view, prizes, overlay, beam);
            new Scene(root, 900, 600);
            root.applyCss();
            root.layout();
            view.bindOverlay(overlay, prizes, beam);
            view.startReveal(EMPTY, PARALLEL, SlotMachine.lines(PARALLEL), () -> {});
            view.advance(1.08);
            view.advance(.10);
            var first = snapshot(beam).getPixelReader();
            assertTrue(first.getColor(495, 130).getOpacity() > .3, "The first beam targets the upper card");
            assertEquals(0, first.getColor(670, 270).getOpacity(), .01);
            prizes.getChildren().remove(upper);
            view.advance(.42);
            var second = snapshot(beam).getPixelReader();
            assertEquals(0, second.getColor(495, 130).getOpacity(), .01);
            assertTrue(second.getColor(670, 270).getOpacity() > .3, "The second beam stays with the second prize");
            assertEquals(0, second.getColor(755, 365).getOpacity(), .01, "An older prize cannot take its place");
            view.stop();
            return null;
        });
    }

    private static WorkshopSlotView revealForEffects(int[] result) {
        return revealForEffects(result,null);
    }

    private static WorkshopSlotView revealForEffects(int[] result, VisualOptions options) {
        var view = new WorkshopSlotView(new SlotMachine(null, true, 42), options, "System");
        view.startReveal(EMPTY, result, SlotMachine.lines(result), () -> {});
        view.advance(1.08);
        return view;
    }

    private static Region prizeCard(int x, int y, SlotMachine.Prize prize) {
        var card = new Region();
        card.getStyleClass().add("workshop-prize-card");
        card.setUserData(prize);
        card.resizeRelocate(x, y, 120, 90);
        card.setManaged(false);
        return card;
    }

    private static WritableImage snapshot(Canvas canvas) {
        var params = new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        return canvas.snapshot(params, null);
    }

    private static int cyanPixels(WritableImage image, int x, int y, int width, int height) {
        int count = 0;
        var reader = image.getPixelReader();
        for (int dy = y; dy < y + height; dy++) {
            for (int dx = x; dx < x + width; dx++) {
                var color = reader.getColor(dx, dy);
                if (color.getBlue() - color.getRed() > .18 && color.getGreen() > .77 && color.getBlue() > .86) count++;
            }
        }
        return count;
    }

    @Test void zeroEffectsStillSettlesAndCanPlayVisualJackpot() throws Exception {
        Preferences prefs = Preferences.userRoot().node("chambyrinth-slot-test-" + java.util.UUID.randomUUID());
        try {
            var options = new VisualOptions(prefs);
            for (var channel : VisualOptions.Channel.values()) options.set(channel, 0);
            onFx(() -> {
                var machine = new SlotMachine(WeaponMod.Theme.ARC, true, 42);
                var view = new WorkshopSlotView(machine, options, "System");
                view.previewJackpotForTest();
                view.advance(1.08);
                assertFalse(view.isSpinning());
                for (int i = 0; i < 42; i++) view.advance(.06);
                assertEquals(0, machine.spins());
                assertFalse(machine.isJackpot());
                assertTrue(machine.prizes().isEmpty());
                view.stop();
                return null;
            });
        } finally {
            prefs.removeNode();
        }
    }
}
