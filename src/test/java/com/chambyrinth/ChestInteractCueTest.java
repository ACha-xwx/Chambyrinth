package com.chambyrinth;

import javafx.application.Platform;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.ContentDisplay;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChestInteractCueTest {
    @BeforeAll
    static void startJavaFx() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException alreadyStarted) {
            latch.countDown();
        }
        assertTrue(latch.await(5, TimeUnit.SECONDS));
    }

    @Test
    void promptPreservesAccessibleTextAndRendersBrassKeycapWithCyanArrow() throws Exception {
        var task = new FutureTask<Void>(() -> {
            var prompt = ChestInteractCue.createPrompt("按E交互");
            assertEquals("按E交互", prompt.getText());
            assertEquals(ContentDisplay.GRAPHIC_ONLY, prompt.getContentDisplay());
            assertFalse(prompt.isVisible());
            assertEquals(0, prompt.getOpacity(), 1e-9);

            var cue = assertInstanceOf(ChestInteractCue.class, prompt.getGraphic());
            assertEquals(ChestInteractCue.WIDTH, cue.getWidth(), 1e-9);
            assertEquals(ChestInteractCue.HEIGHT, cue.getHeight(), 1e-9);

            var params = new SnapshotParameters();
            params.setFill(Color.TRANSPARENT);

            WritableImage rest = cue.snapshot(params, null);
            assertTrue(hasColor(rest, Color.web("#FFE080")), "Missing gold keycap face");
            assertTrue(hasColor(rest, Color.web("#58E6FF")), "Missing prism cyan downward arrow");
            assertTrue(hasColor(rest, Color.web("#050A14")), "Missing crisp ink outline/letter E");
            // Arrow tip must align dead-center at column 7.
            assertEquals(Color.web("#050A14"), rest.getPixelReader().getColor(7, 20));

            // Advancing clock bobs keycap up and arrow down cleanly inside the 15x22 canvas.
            ChestInteractCue.update(prompt, 0.35);
            WritableImage bobbed = cue.snapshot(params, null);
            assertEquals(Color.web("#050A14"), bobbed.getPixelReader().getColor(7, 0));
            return null;
        });
        Platform.runLater(task);
        task.get(5, TimeUnit.SECONDS);
    }

    private static boolean hasColor(WritableImage image, Color target) {
        var reader = image.getPixelReader();
        for (int y = 0; y < (int) image.getHeight(); y++) {
            for (int x = 0; x < (int) image.getWidth(); x++) {
                if (reader.getColor(x, y).equals(target)) return true;
            }
        }
        return false;
    }
}
