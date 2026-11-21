package cn.zheguang.demo;

import com.almasb.fxgl.dsl.FXGL;

/** Wall-clock spacing matches audible playback even if a frame resolves several pellets or kills. */
enum GameSound {
    PISTOL("pistol-shot", 60), SHOTGUN("shotgun-blast", 100), SWITCH("weapon-switch", 140),
    ORC_HURT("orc-hurt", 220), PLANT_HURT("plant-hurt", 220),
    INTERACT("menu-interact", 650), DASH("dash", 200), MENU("menu-tick", 85),
    TELEPORT("teleport", 550), PLAYER_HURT("player-hurt", 240),
    SHIELD("reflect-raise", 240), REFLECT("reflect-hit", 110), WARNING("wave-warning", 350),
    VICTORY("victory", 1400), DEFEAT("defeat", 900),
    PURCHASE("purchase", 200), ABILITY("ability", 450);

    final String file;
    final long spacing;
    private long available;
    GameSound(String name, int millis) {
        file=name+".wav";
        spacing=millis*1_000_000L;
        available=System.nanoTime()-spacing;
    }
    boolean accept(long now) {
        if(now-available<0) return false;
        available=now+spacing;
        return true;
    }
    void play() {
        if(accept(System.nanoTime())) FXGL.play(file);
    }
}
