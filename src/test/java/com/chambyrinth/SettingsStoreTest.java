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

    @Test void categoryVolumesPersistAndCombineWithMasterVolume() {
        var settings = new SettingsStore(preferences);
        settings.setVolume(.8);
        settings.setActionVolume(.5);
        settings.setUiVolume(.25);
        settings.setMusicVolume(.6);

        assertEquals(.2, settings.soundGain(SettingsStore.SoundCategory.ACTION), 1e-9);
        assertEquals(.05, settings.soundGain(SettingsStore.SoundCategory.UI), 1e-9);
        assertEquals(.288, settings.musicGainProperty().get(), 1e-9);

        var reopened = new SettingsStore(preferences);
        assertEquals(.8, reopened.volume(), 1e-9);
        assertEquals(.5, reopened.actionVolume(), 1e-9);
        assertEquals(.25, reopened.uiVolume(), 1e-9);
        assertEquals(.6, reopened.musicVolume(), 1e-9);
    }
}
