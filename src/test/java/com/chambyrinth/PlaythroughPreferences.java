package com.chambyrinth;

import java.util.HashMap;
import java.util.Map;
import java.util.prefs.AbstractPreferences;
import java.util.prefs.Preferences;
import java.util.prefs.PreferencesFactory;

/** Each headed playthrough gets fresh settings for the lifetime of its own JVM. */
public final class PlaythroughPreferences implements PreferencesFactory {
    private final Preferences user = new MemoryNode(null, "");
    private final Preferences system = new MemoryNode(null, "");

    // Campaign replays model a returning player. The tutorial replay starts with a fresh profile.
    static void isolate() { isolate(true); }
    static void isolate(boolean returningPlayer) {
        System.setProperty("java.util.prefs.PreferencesFactory", PlaythroughPreferences.class.getName());
        if (!(Preferences.userRoot() instanceof MemoryNode)) {
            throw new IllegalStateException("Playthrough must isolate settings before loading Preferences");
        }
        if (returningPlayer) new SettingsStore().markTrainingSeen();
    }

    public Preferences userRoot() { return user; }
    public Preferences systemRoot() { return system; }

    private static final class MemoryNode extends AbstractPreferences {
        private final Map<String,String> values = new HashMap<>();

        MemoryNode(AbstractPreferences parent, String name) { super(parent, name); }
        protected void putSpi(String key, String value) { values.put(key, value); }
        protected String getSpi(String key) { return values.get(key); }
        protected void removeSpi(String key) { values.remove(key); }
        protected String[] keysSpi() { return values.keySet().toArray(String[]::new); }
        protected AbstractPreferences childSpi(String name) { return new MemoryNode(this, name); }
        protected String[] childrenNamesSpi() { return new String[0]; } // Live children are cached by AbstractPreferences.
        protected void removeNodeSpi() { values.clear(); }
        protected void syncSpi() {}
        protected void flushSpi() {}
    }
}
