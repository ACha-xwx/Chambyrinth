package com.chambyrinth;

import javafx.beans.binding.Bindings;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.property.ReadOnlyDoubleWrapper;
import javafx.beans.property.SimpleDoubleProperty;

import javafx.scene.input.KeyCode;
import java.util.EnumMap;
import java.util.Map;
import java.util.prefs.Preferences;

public final class SettingsStore {
    private static final String VOLUME = "master-volume";
    private static final String ACTION_VOLUME = "action-sfx-volume";
    private static final String UI_VOLUME = "ui-sfx-volume";
    private static final String MUSIC_VOLUME = "bgm-volume";
    private static final String FULLSCREEN = "fullscreen";
    private static final String LAST_GUARANTEED_WEAPON = "last-guaranteed-weapon";
    private final Preferences preferences;
    private final VisualOptions visuals;
    private final DoubleProperty master = new SimpleDoubleProperty();
    private final DoubleProperty actions = new SimpleDoubleProperty();
    private final DoubleProperty ui = new SimpleDoubleProperty();
    private final DoubleProperty music = new SimpleDoubleProperty();
    private final ReadOnlyDoubleWrapper effectiveMusic = new ReadOnlyDoubleWrapper();

    enum SoundCategory { ACTION, UI }

    public SettingsStore() { this(Preferences.userNodeForPackage(SettingsStore.class)); }
    SettingsStore(Preferences preferences) {
        this.preferences=preferences;
        visuals=new VisualOptions(preferences);
        master.set(clamp(preferences.getDouble(VOLUME, .65), .65));
        actions.set(clamp(preferences.getDouble(ACTION_VOLUME, 1), 1));
        ui.set(clamp(preferences.getDouble(UI_VOLUME, 1), 1));
        music.set(clamp(preferences.getDouble(MUSIC_VOLUME, 1), 1));
        master.addListener((o,a,b)->preferences.putDouble(VOLUME,b.doubleValue()));
        actions.addListener((o,a,b)->preferences.putDouble(ACTION_VOLUME,b.doubleValue()));
        ui.addListener((o,a,b)->preferences.putDouble(UI_VOLUME,b.doubleValue()));
        music.addListener((o,a,b)->preferences.putDouble(MUSIC_VOLUME,b.doubleValue()));
        effectiveMusic.bind(Bindings.createDoubleBinding(
                () -> mixedGain(master.get(), music.get()), master, music));
    }
    private static double clamp(double value,double fallback) {
        return Double.isFinite(value)?Math.clamp(value,0,1):fallback;
    }
    Map<InputRouter.Action,KeyCode> keyBindings() {
        var keys = new EnumMap<InputRouter.Action,KeyCode>(InputRouter.Action.class);
        for (var action : InputRouter.Action.values()) {
            if (!action.rebindable) continue;
            String value = preferences.get("keybind."+action.name(),null);
            if (value == null) continue;
            try { keys.put(action,KeyCode.valueOf(value)); }
            catch (IllegalArgumentException ignored) { /* Ignore obsolete key names. */ }
        }
        return keys;
    }

    void saveKeyBindings(InputRouter router) {
        for (var action : InputRouter.Action.values()) {
            if (!action.rebindable) continue;
            String name = "keybind."+action.name();
            var key = router.keyOf(action);
            if (key == action.defaultKey) preferences.remove(name);
            else preferences.put(name,key.name());
        }
    }

    void clearKeyBindings() {
        for (var action : InputRouter.Action.values()) preferences.remove("keybind."+action.name());
    }

    boolean briefingFirstTimeOnly() { return preferences.getBoolean("briefing-first-only",false); }
    void setBriefingFirstTimeOnly(boolean enabled) { preferences.putBoolean("briefing-first-only",enabled); }
    boolean skipAutoBriefing(int stage) {
        return briefingFirstTimeOnly() && briefingSeen(stage);
    }
    boolean briefingSeen(int stage) {
        return stage >= 1 && stage <= 5 && (preferences.getInt("briefings-seen",0) & (1 << (stage-1))) != 0;
    }
    void markBriefingSeen(int stage) {
        if (stage >= 1 && stage <= 5 && !briefingSeen(stage))
            preferences.putInt("briefings-seen",preferences.getInt("briefings-seen",0) | (1 << (stage-1)));
    }

    boolean trainingSeen() { return preferences.getBoolean("workshop-training-seen",false); }
    void markTrainingSeen() { preferences.putBoolean("workshop-training-seen",true); }
    WeaponState.Profile lastGuaranteedWeapon() {
        String stored=preferences.get(LAST_GUARANTEED_WEAPON,"");
        try { return stored.isBlank()?null:WeaponState.Profile.valueOf(stored); }
        catch (IllegalArgumentException invalid) { return null; }
    }
    void rememberGuaranteedWeapon(WeaponState.Profile profile) {
        if (profile!=null) preferences.put(LAST_GUARANTEED_WEAPON,profile.name());
    }
    VisualOptions visuals() { return visuals; }

    public double volume() { return master.get(); }
    public double actionVolume() { return actions.get(); }
    public double uiVolume() { return ui.get(); }
    public double musicVolume() { return music.get(); }
    public boolean fullscreen() { return preferences.getBoolean(FULLSCREEN, false); }
    public void setVolume(double value) { master.set(clamp(value,.65)); }
    public void setActionVolume(double value) { actions.set(clamp(value,1)); }
    public void setUiVolume(double value) { ui.set(clamp(value,1)); }
    public void setMusicVolume(double value) { music.set(clamp(value,1)); }
    double soundGain(SoundCategory category) {
        double level=category==SoundCategory.ACTION?actionVolume():uiVolume();
        return mixedGain(master.get(), level);
    }

    private static double mixedGain(double masterLevel, double channelLevel) {
        // Lift quiet settings while keeping zero silent and one at full gain.
        return Math.sqrt(masterLevel * channelLevel);
    }

    ReadOnlyDoubleProperty musicGainProperty() { return effectiveMusic.getReadOnlyProperty(); }
    public void setFullscreen(boolean value) { preferences.putBoolean(FULLSCREEN, value); }
}
