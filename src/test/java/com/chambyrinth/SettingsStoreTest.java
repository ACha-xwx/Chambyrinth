package com.chambyrinth;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SettingsStoreTest {
    private Preferences preferences;

    @BeforeEach void createPreferences() {
        preferences = Preferences.userRoot().node("com/chambyrinth/audio-test/" + UUID.randomUUID());
    }

    @AfterEach void removePreferences() throws Exception {
        preferences.removeNode();
    }

    @Test void customKeysPersistSwapsAndRemoveDefaults() {
        var settings = new SettingsStore(preferences);
        var router = new InputRouter(null,false);
        router.rebind(InputRouter.Action.DASH,javafx.scene.input.KeyCode.Q);
        router.rebind(InputRouter.Action.INTERACT,javafx.scene.input.KeyCode.UP);
        settings.saveKeyBindings(router);
        assertEquals("SPACE",preferences.get("keybind.SWITCH_WEAPON",null));
        var reopened = new SettingsStore(preferences);
        var loaded = new InputRouter(null,false);
        loaded.load(reopened);
        for (var action : InputRouter.Action.values()) assertEquals(router.keyOf(action),loaded.keyOf(action));
        loaded.resetDefaults();
        reopened.saveKeyBindings(loaded);
        assertEquals(0,settings.keyBindings().size());
        settings.saveKeyBindings(router);
        preferences.put("keybind.DASH","UNKNOWN_KEY");
        preferences.put("keybind.MAP","F11");
        loaded.load(settings);
        assertEquals("Tab",loaded.keyLabel(InputRouter.Action.MAP));
        settings.clearKeyBindings();
        loaded.load(settings);
        for (var action : InputRouter.Action.values()) assertEquals(action.defaultKey,loaded.keyOf(action));
    }

    @Test void briefingsAreOptInAndRememberEachStageIndependently() {
        var store = new SettingsStore(preferences);
        assertEquals(false,store.briefingFirstTimeOnly());
        store.setBriefingFirstTimeOnly(true);
        for (int i=1;i<=5;i++) {
            assertEquals(false,store.briefingSeen(i));
            store.markBriefingSeen(i);
            store.markBriefingSeen(i);
            store = new SettingsStore(preferences);
            assertEquals(true,store.briefingFirstTimeOnly());
            for (int j=1;j<=5;j++) assertEquals(j<=i,store.briefingSeen(j));
        }
        store.setBriefingFirstTimeOnly(false);
        assertEquals(false,new SettingsStore(preferences).briefingFirstTimeOnly());
        assertEquals(false,store.briefingSeen(6));
    }

    @Test void categoryVolumesPersistAndCombineWithMasterVolume() {
        var settings = new SettingsStore(preferences);
        settings.setVolume(.8);
        settings.setActionVolume(.5);
        settings.setUiVolume(.25);
        settings.setMusicVolume(.6);

        assertEquals(Math.sqrt(.8*.5), settings.soundGain(SettingsStore.SoundCategory.ACTION), 1e-9);
        assertEquals(Math.sqrt(.8*.25), settings.soundGain(SettingsStore.SoundCategory.UI), 1e-9);
        assertEquals(Math.sqrt(.8 * .6), settings.musicGainProperty().get(), 1e-9);

        var reopened = new SettingsStore(preferences);
        assertEquals(.8, reopened.volume(), 1e-9);
        assertEquals(.5, reopened.actionVolume(), 1e-9);
        assertEquals(.25, reopened.uiVolume(), 1e-9);
        assertEquals(.6, reopened.musicVolume(), 1e-9);
    }

    @Test void lowVolumesReachEveryChannelAndZeroMutes() {
        var settings = new SettingsStore(preferences);
        for (double level : new double[]{0, .05, .10, .25, .50, 1}) {
            settings.setVolume(1);
            settings.setActionVolume(level);
            settings.setUiVolume(level);
            settings.setMusicVolume(level);
            assertGains(settings, Math.sqrt(level));

            settings.setActionVolume(1);
            settings.setUiVolume(1);
            settings.setMusicVolume(1);
            settings.setVolume(level);
            assertGains(settings, Math.sqrt(level));
        }
    }

    private static void assertGains(SettingsStore settings, double gain) {
        assertEquals(gain, settings.soundGain(SettingsStore.SoundCategory.ACTION), 1e-9);
        assertEquals(gain, settings.soundGain(SettingsStore.SoundCategory.UI), 1e-9);
        assertEquals(gain, settings.musicGainProperty().get(), 1e-9);
    }
}
