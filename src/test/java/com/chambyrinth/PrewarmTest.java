package com.chambyrinth;

import javafx.application.Platform;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

class PrewarmTest {
    @Test void stripBudgetAndIdentity() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
        var tracer = PixelFxLayer.strip("projectiles/bullet-tracer");
        int before = PixelFxLayer.cachedStripCount();
        PixelFxLayer.prewarmNext(0);
        assertEquals(before, PixelFxLayer.cachedStripCount());
        PixelFxLayer.prewarmNext(1);
        assertEquals(Math.min(33, before + 1), PixelFxLayer.cachedStripCount());
        PixelFxLayer.prewarmAll();
        assertEquals(33, PixelFxLayer.totalStripCount());
        assertEquals(33, PixelFxLayer.cachedStripCount());
        assertFalse(PixelFxLayer.prewarmNext(1));
        assertSame(tracer, PixelFxLayer.strip("projectiles/bullet-tracer"));
    }

    @Test void unconfiguredAudioDoesNotPlayOrConsumeCooldowns() {
        assertSilentPrewarm(null);
    }

    @Test void configuredWithoutFxglAudioFailsSafely() {
        assertSilentPrewarm(new SettingsStore());
    }

    private void assertSilentPrewarm(SettingsStore settings) {
        GameSound.configure(settings);
        var events = new ArrayList<GameSound>();
        GameSound.observeForTest(events::add);
        GameSound.resetCooldownsForTest();
        try {
            int before = GameSound.cachedCountForTest();
            long now = System.nanoTime();
            assertFalse(GameSound.prewarmNext(3));
            GameSound.prewarmAll();
            assertEquals(before, GameSound.cachedCountForTest());
            assertTrue(events.isEmpty());
            for (var cue : GameSound.values()) assertTrue(cue.accept(now), cue.name());
        } finally {
            GameSound.configure(null);
            GameSound.observeForTest(null);
            GameSound.resetCooldownsForTest();
        }
    }
}
