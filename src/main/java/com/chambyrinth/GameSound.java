package com.chambyrinth;

import com.almasb.fxgl.dsl.FXGL;
import com.almasb.fxgl.audio.AudioType;
import javafx.scene.media.MediaException;

import java.net.URL;
import java.util.HashMap;
import java.util.Map;

/** Game sound effects are assigned to the action or interface mix. */
enum GameSound {
    PISTOL("pistol-shot", 60), BURST_PISTOL("pistol", 35), SHOTGUN("shotgun-blast", 100), SMG("pistol-shot", 0),
    SWITCH("weapon-switch", 140),
    ORC_HURT("orc-hurt", 220), PLANT_HURT("plant-hurt", 220),
    INTERACT("menu-interact", 650, SettingsStore.SoundCategory.UI), DASH("dash", 200),
    MENU("menu-tick", 85, SettingsStore.SoundCategory.UI),
    TELEPORT("teleport", 550), PLAYER_HURT("player-hurt", 240),
    SHIELD_BLOCK("reflect-block", 70), SHIELD_BREAK("shield-break", 250), SHIELD_READY("shield-ready", 250),
    SHIELD("reflect-raise", 240), REFLECT("reflect-hit", 110), PERFECT_PARRY("reflect-perfect", 100),
    SNIPER("shotgun-blast", 180),
    WARNING("wave-warning", 350),
    VICTORY("victory", 1400), DEFEAT("defeat", 900),
    PURCHASE("purchase", 200, SettingsStore.SoundCategory.UI),
    ABILITY("ability", 450, SettingsStore.SoundCategory.UI),
    POTION("potion", 160), PICKUP("pickup", 100), CHEST("chest", 180),
    GATE("gate", 200), BOSS_PULSE("slime-pulse", 180),
    WORKSHOP_FEED("workshop-feed", 100, SettingsStore.SoundCategory.UI),
    REEL_LATCH("reel-latch", 85, SettingsStore.SoundCategory.UI),
    MOD_INSTALLED("mod-installed", 160, SettingsStore.SoundCategory.UI);

    private static final Map<String,com.almasb.fxgl.audio.Audio> AUDIO=new HashMap<>();
    private static SettingsStore settings;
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
    static void configure(SettingsStore store) { settings=store; }
    boolean accept(long now) {
        if(now-available<0) return false;
        available=now+spacing;
        return true;
    }
    void play() {
        if(!accept(System.nanoTime()) || settings==null) return;
        try {
            var audio=AUDIO.get(file);
            if(audio==null) {
                URL resource=GameSound.class.getResource("/assets/sounds/"+file);
                if(resource==null) throw new IllegalStateException("Missing sound "+file);
                audio=FXGL.getAudioPlayer().loadAudio(AudioType.SOUND,resource,false);
                AUDIO.put(file,audio);
            }
            audio.setVolume(settings.soundGain(category));
            audio.play();
        } catch(MediaException unavailable) {
            System.getLogger(GameSound.class.getName()).log(System.Logger.Level.WARNING,
                    "Could not play "+file,unavailable);
        }
    }
}
