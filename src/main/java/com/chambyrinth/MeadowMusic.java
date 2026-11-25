package com.chambyrinth;

import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.scene.media.Media;
import javafx.scene.media.MediaException;
import javafx.scene.media.MediaPlayer;

/** Keeps the meadow playhead while the boss theme owns the music channel. */
final class MeadowMusic {
    static final double MEADOW_MIX_GAIN = 0.10;
    static final double BOSS_MIX_GAIN = 0.22;
    private static final System.Logger LOG = System.getLogger(MeadowMusic.class.getName());
    private MediaPlayer meadow;
    private MediaPlayer boss;
    private boolean bossActive;
    private boolean silentAfterBoss;

    void update(boolean onGrass, RunMode mode, ReadOnlyDoubleProperty masterVolume) {
        update(onGrass, bossActive, mode, masterVolume);
    }

    void update(boolean onGrass, boolean bossActive, RunMode mode, ReadOnlyDoubleProperty masterVolume) {
        this.bossActive = bossActive;
        if (!onGrass || mode == RunMode.TITLE || mode == RunMode.DEFEAT || mode == RunMode.DYING) {
            close();
            return;
        }

        boolean paused = mode == RunMode.PAUSED || mode == RunMode.SETTINGS || mode == RunMode.LOADOUT
                || mode == RunMode.MOD_TEST;
        if (silentAfterBoss && !bossActive) return;
        if (bossActive) {
            silentAfterBoss = false;
            if (meadow != null) meadow.pause();
            if (boss == null && !paused) boss = open("a-shape-that-wont-hold.mp3", masterVolume, BOSS_MIX_GAIN);
            playOrPause(boss, paused);
        } else {
            if (boss != null) {
                dispose(boss);
                boss = null;
            }
            if (meadow == null && !paused) meadow = open("Meadow.mp3", masterVolume, MEADOW_MIX_GAIN);
            playOrPause(meadow, paused);
        }
    }

    void silenceAfterBoss() {
        dispose(meadow);
        dispose(boss);
        meadow = null;
        boss = null;
        bossActive = false;
        silentAfterBoss = true;
    }

    void beginGrass(boolean onGrass, RunMode mode, ReadOnlyDoubleProperty masterVolume) {
        silentAfterBoss = false;
        update(onGrass, false, mode, masterVolume);
    }

    private static MediaPlayer open(String filename, ReadOnlyDoubleProperty masterVolume, double mixGain) {
        var track = MeadowMusic.class.getResource("/assets/music/" + filename);
        if (track == null) {
            LOG.log(System.Logger.Level.WARNING, "Music resource missing: " + filename);
            return null;
        }
        try {
            var player = new MediaPlayer(new Media(track.toExternalForm()));
            player.volumeProperty().bind(masterVolume.multiply(mixGain));
            player.setCycleCount(MediaPlayer.INDEFINITE);
            player.setOnError(() -> LOG.log(System.Logger.Level.WARNING, "Playback failed: " + filename, player.getError()));
            return player;
        } catch (MediaException unavailable) {
            LOG.log(System.Logger.Level.WARNING, "Could not play " + filename, unavailable);
            return null;
        }
    }

    private static void playOrPause(MediaPlayer player, boolean paused) {
        if (player == null) return;
        if (paused) player.pause();
        else player.play();
    }

    private static void dispose(MediaPlayer player) {
        if (player == null) return;
        player.setOnError(null);
        player.volumeProperty().unbind();
        player.dispose();
    }

    void close() {
        dispose(meadow);
        dispose(boss);
        meadow = null;
        boss = null;
        bossActive = false;
        silentAfterBoss = false;
    }
}
