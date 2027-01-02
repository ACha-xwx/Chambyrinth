package com.chambyrinth;

import javafx.application.Platform;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.input.KeyCode;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class OpeningIntroFlowTest {

    @Test
    void introAutoSkipsUnderTestsAndRespectsPropertyOverride() {
        String prior = System.getProperty("chambyrinth.intro");
        try {
            System.clearProperty("chambyrinth.intro");
            assertFalse(ChambyrinthApp.shouldPlayOpeningIntro());

            System.setProperty("chambyrinth.intro", "true");
            assertTrue(ChambyrinthApp.shouldPlayOpeningIntro());

            System.setProperty("chambyrinth.intro", "false");
            assertFalse(ChambyrinthApp.shouldPlayOpeningIntro());
        } finally {
            if (prior == null) System.clearProperty("chambyrinth.intro");
            else System.setProperty("chambyrinth.intro", prior);
        }
    }

    @Test
    void skipKeyFilterAllowsExplicitKeyboardSkipOnly() {
        assertTrue(OverlayCoordinator.isIntroSkipKey(KeyCode.SPACE));
        assertTrue(OverlayCoordinator.isIntroSkipKey(KeyCode.ENTER));
        assertTrue(OverlayCoordinator.isIntroSkipKey(KeyCode.ESCAPE));

        assertFalse(OverlayCoordinator.isIntroSkipKey(null));
        assertFalse(OverlayCoordinator.isIntroSkipKey(KeyCode.A));
        assertFalse(OverlayCoordinator.isIntroSkipKey(KeyCode.F11));
        assertFalse(OverlayCoordinator.isIntroSkipKey(KeyCode.F3));
        assertFalse(OverlayCoordinator.isIntroSkipKey(KeyCode.SHIFT));
        assertFalse(OverlayCoordinator.isIntroSkipKey(KeyCode.CONTROL));
        assertFalse(OverlayCoordinator.isIntroSkipKey(KeyCode.ALT));
        assertFalse(OverlayCoordinator.isIntroSkipKey(KeyCode.WINDOWS));
        assertFalse(OverlayCoordinator.isIntroSkipKey(KeyCode.PRINTSCREEN));
    }

    @Test
    void gameMusicSkipsTitleDelayInIntroAndKeepsDelayOnDirectTitle() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) {}
        var task = new FutureTask<Void>(() -> {
            Field delayField = GameMusic.class.getDeclaredField("titleDelay");
            delayField.setAccessible(true);
            Field titleField = GameMusic.class.getDeclaredField("title");
            titleField.setAccessible(true);

            // Entering via INTRO starts immediately with no 1s titleDelay, and transitioning to TITLE keeps same player.
            var introMusic = new GameMusic();
            try {
                introMusic.update(GameMusic.Location.TITLE, false, RunMode.INTRO, new SimpleDoubleProperty(0.0));
                assertNull(delayField.get(introMusic), "Intro mode must start CH4M.bered.mp3 without 1s delay");
                Object playerInIntro = titleField.get(introMusic);
                introMusic.update(GameMusic.Location.TITLE, false, RunMode.TITLE, new SimpleDoubleProperty(0.0));
                assertSame(playerInIntro, titleField.get(introMusic),
                        "Transitioning INTRO -> TITLE must keep playing the exact same MediaPlayer seamlessly");
            } finally {
                introMusic.close();
            }

            // Direct TITLE entry (when intro skipped) retains the 1s titleDelay contract.
            var directMusic = new GameMusic();
            try {
                directMusic.update(GameMusic.Location.TITLE, false, RunMode.TITLE, new SimpleDoubleProperty(0.0));
                assertNotNull(delayField.get(directMusic), "Direct TITLE entry must preserve 1s titleDelay");
            } finally {
                directMusic.close();
            }
            return null;
        });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }
}
