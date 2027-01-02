package cover;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class OpeningIntroTest {

    @Test
    void creditsMatchRequiredOrderAndFiveTeamMembers() {
        assertEquals(5, OpeningIntro.CREDITS.size());
        assertEquals(
                List.of("郑又祥", "李佳乐", "杨鹏辉", "张云锦", "王睿轩"),
                OpeningIntro.CREDITS.stream().map(OpeningIntro.CreditEntry::member).toList());
        assertTrue(OpeningIntro.CREDITS.get(0).role().contains("组长"));
        assertTrue(OpeningIntro.CREDITS.get(0).role().contains("音乐"));
        assertTrue(OpeningIntro.CREDITS.get(1).role().contains("关卡"));
        assertTrue(OpeningIntro.CREDITS.get(2).role().contains("UI"));
        assertTrue(OpeningIntro.CREDITS.get(3).role().contains("枪械"));
        assertTrue(OpeningIntro.CREDITS.get(3).role().contains("配件"));
        assertTrue(OpeningIntro.CREDITS.get(4).role().contains("怪物"));
        for (var entry : OpeningIntro.CREDITS) {
            assertFalse(entry.role().contains("·"), "Avoid stylized middle-dot separators: " + entry.role());
        }
        assertEquals(19.20, OpeningIntro.VERSE_DROP_SECONDS, 1e-9);
    }

    @Test
    void clockSyncsToAudioAndDropsAtExact1920Seconds() {
        var clock = new OpeningIntro.Clock(OpeningIntro.VERSE_DROP_SECONDS);
        // While audio buffers for 0.30s (< 1.0s), clock stays anchored at 0 so animation begins with music.
        for (int i = 0; i < 18; i++) {
            assertFalse(clock.advance(1.0 / 60.0, -1, true));
        }
        assertEquals(0.0, clock.seconds(), 1e-6);

        // Once audio starts playing, clock tracks live playback smoothly without overtaking 19.20s early.
        assertFalse(clock.advance(0.016, 0.02, true));
        assertEquals(0.02, clock.seconds(), 1e-6);

        assertFalse(clock.advance(0.016, 19.15, true));
        assertEquals(19.15, clock.seconds(), 0.06);
        // Even with several frames of discrete MediaPlayer tick hold, never triggers drop before 19.20s audio.
        for (int i = 0; i < 8; i++) {
            assertFalse(clock.advance(0.016, 19.15, true));
            assertTrue(clock.seconds() < OpeningIntro.VERSE_DROP_SECONDS);
        }

        // Exact frame audio hits 19.20s triggers drop.
        assertTrue(clock.advance(0.016, 19.20, true));
        assertTrue(clock.reachedDrop());
        assertEquals(19.20, clock.seconds(), 1e-6);
    }

    @Test
    void clockFallsBackCleanlyWhenAudioUnavailableOrStalled() {
        // Immediate wall-clock fallback when no audio track exists.
        var noAudio = new OpeningIntro.Clock(1.0);
        for (int i = 0; i < 20; i++) noAudio.advance(0.05, -1, false);
        assertTrue(noAudio.reachedDrop());

        // Stalled MediaPlayer (stuck at 5.0s for > 0.75s) recovers onto wall clock and finishes cleanly.
        var stalled = new OpeningIntro.Clock(6.0);
        assertFalse(stalled.advance(0.05, 5.0, true));
        boolean finished = false;
        for (int i = 0; i < 60 && !finished; i++) {
            finished = stalled.advance(0.05, 5.0, true);
        }
        assertTrue(finished);
    }

    @Test
    void rendersAllThreeActsAndCompletesRevealVeil() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) {}
        var task = new FutureTask<Void>(() -> {
            var intro = new OpeningIntro();
            new Scene(intro, OpeningIntro.WIDTH, OpeningIntro.HEIGHT);

            // Act 1 (Splash), Act 2 (Ensemble Credits), Act 3 (Pre-drop Title Match-Cut) all draw visible pixels.
            int[] counts = new int[3];
            double[] times = {2.5, 10.0, 18.2};
            for (int i = 0; i < times.length; i++) {
                double t = times[i];
                intro.renderAt(t, t < 5 ? 0.45 : 1.0);
                WritableImage snap = intro.snapshot(new SnapshotParameters(), null);
                assertEquals(OpeningIntro.WIDTH, (int) snap.getWidth());
                assertEquals(OpeningIntro.HEIGHT, (int) snap.getHeight());
                counts[i] = countBrightPixels(snap);
                assertTrue(counts[i] > 1200, "Expected rich visible artwork at t=" + t + ", got " + counts[i]);
            }
            assertNotEquals(counts[0], counts[1]);
            assertNotEquals(counts[1], counts[2]);

            // Natural beat drop reveal veil is non-blocking and completes cleanly.
            intro.beginReveal(false);
            assertTrue(intro.isRevealing());
            assertTrue(intro.isMouseTransparent());
            for (int i = 0; i < 15; i++) {
                intro.advance(0.05, 20.0, true, 1.0);
            }
            assertTrue(intro.isVeilFinished());
            return null;
        });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    private static int countBrightPixels(WritableImage image) {
        var reader = image.getPixelReader();
        int count = 0;
        for (int y = 0; y < (int) image.getHeight(); y += 2) {
            for (int x = 0; x < (int) image.getWidth(); x += 2) {
                Color c = reader.getColor(x, y);
                if (c.getBrightness() > 0.35) count++;
            }
        }
        return count;
    }
}
