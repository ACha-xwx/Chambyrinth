package com.chambyrinth;

import com.almasb.fxgl.dsl.FXGL;
import com.almasb.fxgl.audio.AudioType;
import com.almasb.fxgl.audio.Audio;

import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Game sound effects are assigned to the action or interface mix. */
enum GameSound {
    PISTOL("pistol-shot", 60),
    BURST_PISTOL("pistol", 35),
    SHOTGUN("shotgun-blast", 100),
    SMG("smg-shot", 45),
    SNIPER("sniper-shot", 180),
    EMERGENCY("emergency-shot", 80),
    SNIPER_SCOPE("sniper-scope", 120),
    SNIPER_REFUND("sniper-refund", 120),
    SWITCH("weapon-switch", 140),
    SWITCH_COMBO("switch-combo", 140),
    PERFECT_SWITCH("perfect-switch", 140),

    BULLET_WALL("bullet-wall", 60),
    CRIT_HIT("crit-hit", 80),
    RICOCHET("ricochet", 75),
    ARC_ZAP("arc-zap", 85),
    FIRE_BURST("fire-burst", 110),
    EXPLOSION("explosion", 140),
    HIVE_BEE("hive-bee", 120),
    MAGNET_PULSE("magnet-pulse", 180),

    DASH("dash", 200),
    PLAYER_HURT("player-hurt", 240),
    PLAYER_FREEZE("player-freeze", 250),
    PLAYER_BIND("player-bind", 250),
    PLAYER_POISON("player-poison", 280),
    LAST_STAND("last-stand", 500),

    SHIELD_BLOCK("reflect-block", 70), SHIELD_BREAK("shield-break", 250), SHIELD_READY("shield-ready", 250),
    SHIELD("reflect-raise", 240), REFLECT("reflect-hit", 110), PERFECT_PARRY("reflect-perfect", 100),

    ORC_HURT("orc-hurt", 220),
    ORC_DEATH("orc-death", 140),
    PLANT_HURT("plant-hurt", 220),
    PLANT_DEATH("plant-death", 140),
    ENEMY_SLASH("enemy-slash", 140),
    AXE_THROW("axe-throw", 180),
    CANNON_GLINT("cannon-glint", 90),
    CANNON_RETURN("cannon-return", 90),
    THUNDER_STRIKE("thunder-strike", 200),
    TWIN_TETHER("twin-tether", 220),
    TWIN_DOWNED("twin-downed", 200),
    TWIN_REVIVE("twin-revive", 300),
    TWIN_SHATTER("twin-shatter", 260),
    MOLE_DIG("mole-dig", 140),
    MOLE_POP("mole-pop", 140),
    MIMIC_REVEAL("mimic-reveal", 250),
    MIMIC_STUN("mimic-stun", 250),

    BOSS_PULSE("slime-pulse", 180),
    BOSS_SLAM("boss-slam", 260),
    BOSS_SWEEP("boss-sweep", 450),
    BOSS_PHASE("boss-phase", 600),
    BOSS_SUPPORT("boss-support", 400),

    CRATE_BREAK("crate-break", 90),
    FLOUR_PUFF("flour-puff", 160),
    ROTOR_SPIN("rotor-spin", 140),
    MUSHROOM_BURST("mushroom-burst", 160),
    SPIKE_TRAP("spike-trap", 180),
    FERRY_LEVER("ferry-lever", 280),
    GATE("gate", 200),
    WARNING("wave-warning", 350),

    WORKSHOP_FEED("workshop-feed", 100, SettingsStore.SoundCategory.UI),
    REEL_LATCH("reel-latch", 70, SettingsStore.SoundCategory.UI),
    SLOT_JACKPOT("slot-jackpot", 350, SettingsStore.SoundCategory.UI),
    BATTLE_SLOT_START("battle-slot-start", 350),
    BATTLE_SLOT_WIN("slot-jackpot", 350),
    MOD_INSTALLED("mod-installed", 160, SettingsStore.SoundCategory.UI),

    CHEST("chest", 180),
    PICKUP("pickup", 85),
    PICKUP_ENERGY("pickup-energy", 75),
    PURCHASE("purchase", 200, SettingsStore.SoundCategory.UI),
    POTION("potion", 160),
    ABILITY("ability", 450, SettingsStore.SoundCategory.UI),

    EVENT_ALTAR("event-altar", 400, SettingsStore.SoundCategory.UI),
    EVENT_TRIAL_BELL("event-trial-bell", 450),
    EVENT_FORGE("event-forge", 350, SettingsStore.SoundCategory.UI),
    BOUNTY_COMPLETE("bounty-complete", 350, SettingsStore.SoundCategory.UI),

    TELEPORT("teleport", 500),
    MENU("menu-tick", 45, SettingsStore.SoundCategory.UI),
    INTERACT("menu-interact", 200, SettingsStore.SoundCategory.UI),
    VICTORY("victory", 1400),
    DEFEAT("defeat", 900);

    private static final Map<String,Audio> AUDIO=new HashMap<>();
    private static SettingsStore settings;
    private static Consumer<GameSound> observer;
    final String file;
    final long spacing;
    private final SettingsStore.SoundCategory category;
    private long available;

    GameSound(String name,int millis) {
        this(name,millis,SettingsStore.SoundCategory.ACTION);
    }
    GameSound(String name,int millis,SettingsStore.SoundCategory category) {
        file=name+".wav";
        spacing=millis*1_000_000L;
        this.category=category;
        available=System.nanoTime()-spacing;
    }

    private static final GameSound[] CUES = values();
    private static boolean unavailable;
    private static int nextCue;

    static void configure(SettingsStore store) {
        settings = store;
        unavailable = false;
    }

    private static Audio loadCue(GameSound cue) {
        Audio cached = AUDIO.get(cue.file);
        if (cached != null) return cached;
        URL resource = GameSound.class.getResource("/assets/sounds/" + cue.file);
        if (resource == null) throw new IllegalStateException("Missing sound " + cue.file);
        Audio loaded = FXGL.getAudioPlayer().loadAudio(AudioType.SOUND, resource, false);
        AUDIO.put(cue.file, loaded);
        return loaded;
    }

    private static void disablePrewarm(GameSound cue, RuntimeException failure) {
        if (unavailable) return;
        unavailable = true;
        System.getLogger(GameSound.class.getName()).log(System.Logger.Level.WARNING,
                "Audio unavailable while loading or playing " + cue.file, failure);
    }

    /** Returns true while another audio step is needed. Never starts playback. */
    static boolean prewarmNext(int maxCues) {
        if (settings == null || unavailable) return false;
        while (nextCue < CUES.length && maxCues > 0) {
            GameSound cue = CUES[nextCue];
            try {
                if (!AUDIO.containsKey(cue.file)) {
                    loadCue(cue);
                    maxCues--;
                }
                nextCue++;
            } catch (RuntimeException failure) {
                disablePrewarm(cue, failure);
                return false;
            }
        }
        return !isPrewarmComplete();
    }

    static void prewarmAll() { prewarmNext(CUES.length); }
    static int cachedCountForTest() { return AUDIO.size(); }
    static boolean isPrewarmComplete() { return nextCue == CUES.length; }
    static double prewarmProgress() {
        return unavailable || CUES.length == 0 ? 1.0 : (double) nextCue / CUES.length;
    }

    static void observeForTest(Consumer<GameSound> listener) { observer=listener; }
    static void resetCooldownsForTest() {
        long now=System.nanoTime();
        for (GameSound cue : values()) cue.available=now-cue.spacing;
    }
    boolean accept(long now) {
        if(now-available<0) return false;
        available=now+spacing;
        return true;
    }
    void play() {
        if(!accept(System.nanoTime())) return;
        if(observer!=null) observer.accept(this);
        if (settings == null) return;
        try {
            Audio audio = loadCue(this);
            audio.setVolume(settings.soundGain(category));
            audio.play();
        } catch (RuntimeException failure) {
            disablePrewarm(this, failure);
        }
    }
}
