package com.chambyrinth;

import javafx.application.Platform;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.PixelFormat;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class TrainingRoomSweepTest {
    @BeforeAll static void toolkit() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
    }

    @Test void sealsTheFirstFrameAndRevealsEastwardWithoutTakingInput() throws Exception {
        onFx(() -> {
            var sweep = new TrainingRoomSweep(1);
            assertTrue(sweep.view.isMouseTransparent());
            assertFalse(sweep.view.isFocusTraversable());
            assertFalse(sweep.view.getGraphicsContext2D().isImageSmoothing());
            assertEquals(1280, sweep.view.getWidth());
            assertEquals(720, sweep.view.getHeight());
            assertTrue(Arrays.stream(pixels(sweep)).allMatch(p -> p == 0xff050a14));

            assertFalse(sweep.advance(.12));
            int[] mid = pixels(sweep);
            for (int y = 0; y < 720; y++) {
                assertEquals(0, mid[y * 1280 + 32], "west edge");
                assertEquals(0xff, mid[y * 1280 + 1248] >>> 24, "east edge");
            }
            assertEquals(0, mid[416 * 1280 + 750], "the middle opens ahead of the corners");
            assertNotEquals(0, mid[32 * 1280 + 750]);
            assertTrue(Arrays.stream(mid).anyMatch(p -> p == 0xff30a1f1));
            assertTrue(Arrays.stream(mid).anyMatch(p -> p == 0xff58e6ff));
            assertTrue(Arrays.stream(mid).anyMatch(p -> p == 0xffdafdff));
            for (int y = 0; y < 720; y += 2) {
                for (int x = 0; x < 1280; x += 2) {
                    int i = y * 1280 + x;
                    if (mid[i] != mid[i+1] || mid[i] != mid[i+1280] || mid[i] != mid[i+1281])
                        fail("split 2px block at " + x + "," + y);
                }
            }
        });
    }

    @Test void finishesAtTheDeadlineAndToleratesExtremeFrameTimes() throws Exception {
        onFx(() -> {
            var sweep = new TrainingRoomSweep(0);
            assertFalse(sweep.advance(0));
            assertFalse(sweep.advance(-1));
            assertFalse(sweep.advance(Double.NaN));
            assertFalse(sweep.advance(Double.MIN_VALUE));
            assertTrue(Arrays.stream(pixels(sweep)).allMatch(p -> p == 0xff050a14));
            assertFalse(sweep.advance(.12));
            var quiet = pixels(sweep);
            assertTrue(Arrays.stream(quiet).noneMatch(p -> p == 0xffdafdff));
            assertTrue(Arrays.stream(quiet).anyMatch(p -> p == 0xff58e6ff));
            assertFalse(sweep.advance(.139));
            assertTrue(sweep.advance(.001));
            assertTrue(Arrays.stream(pixels(sweep)).allMatch(p -> p == 0));
            assertTrue(sweep.advance(0));

            var skipped = new TrainingRoomSweep(1);
            assertTrue(skipped.advance(Double.MAX_VALUE));
            assertTrue(Arrays.stream(pixels(skipped)).allMatch(p -> p == 0));
        });
    }

    private static int[] pixels(TrainingRoomSweep sweep) {
        var params = new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        var reader = sweep.view.snapshot(params, null).getPixelReader();
        int[] pixels = new int[1280 * 720];
        reader.getPixels(0, 0, 1280, 720, PixelFormat.getIntArgbInstance(), pixels, 0, 1280);
        return pixels;
    }

    private static void onFx(Runnable checks) throws Exception {
        var task = new FutureTask<Void>(checks, null);
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }
}
