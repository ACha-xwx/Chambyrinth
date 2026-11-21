package cn.zheguang.demo;

import java.util.prefs.Preferences;

public final class SettingsStore {
    private static final String VOLUME = "master-volume";
    private static final String FULLSCREEN = "fullscreen";
    private final Preferences preferences;
    private final VisualOptions visuals;
    public SettingsStore() { this(Preferences.userNodeForPackage(SettingsStore.class)); }
    SettingsStore(Preferences preferences) {
        this.preferences=preferences;
        visuals=new VisualOptions(preferences);
    }
    VisualOptions visuals() { return visuals; }

    public double volume() { return preferences.getDouble(VOLUME, 0.65); }
    public boolean fullscreen() { return preferences.getBoolean(FULLSCREEN, false); }
    public void setVolume(double value) { preferences.putDouble(VOLUME, Math.max(0, Math.min(1, value))); }
    public void setFullscreen(boolean value) { preferences.putBoolean(FULLSCREEN, value); }
}
