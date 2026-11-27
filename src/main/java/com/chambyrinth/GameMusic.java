package com.chambyrinth;

import javafx.animation.PauseTransition;
import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.scene.media.Media;
import javafx.scene.media.MediaException;
import javafx.scene.media.MediaPlayer;
import javafx.util.Duration;

/** Plays one soundtrack at a time and preserves the meadow playhead during boss fights. */
final class GameMusic {
    enum Location { TITLE, INDOORS, GRASS, SILENT }
    static final double TITLE_MIX_GAIN = 0.32;
    static final double INDOOR_MIX_GAIN = 0.14;
    private static final Duration TITLE_START_DELAY = Duration.seconds(1);
    static final double MEADOW_MIX_GAIN = 0.20;
    static final double BOSS_MIX_GAIN = 0.25;
    private static final System.Logger LOG = System.getLogger(GameMusic.class.getName());
    private MediaPlayer title;
    private MediaPlayer indoor;
    private MediaPlayer meadow;
    private MediaPlayer boss;
    private PauseTransition titleDelay;
    private boolean firstTitle = true;
    private boolean silentAfterBoss;

    void update(Location location, boolean bossActive, RunMode mode, ReadOnlyDoubleProperty musicGain) {
        if (location != Location.INDOORS || mode == RunMode.DEFEAT || mode == RunMode.DYING) closeIndoor();
        if (location == Location.TITLE) {
            closeGrass();
            if (title == null) {
                title = open("CH4M.bered.mp3", musicGain, TITLE_MIX_GAIN);
                if (firstTitle) {
                    firstTitle = false;
                    titleDelay = new PauseTransition(TITLE_START_DELAY);
                    titleDelay.setOnFinished(event -> {
                        titleDelay = null;
                        playOrPause(title, false);
                    });
                    titleDelay.play();
                } else {
                    playOrPause(title, false);
                }
            }
            return;
        }

        closeTitle();
        if (location == Location.SILENT || mode == RunMode.DEFEAT || mode == RunMode.DYING) {
            closeGrass();
            return;
        }

        boolean paused = mode == RunMode.PAUSED || mode == RunMode.SETTINGS || mode == RunMode.LOADOUT
                || mode == RunMode.MOD_TEST;
        if (location == Location.INDOORS) {
            closeGrass();
            if (indoor == null && !paused)
                indoor = open("the-light-left-on.mp3", musicGain, INDOOR_MIX_GAIN);
            playOrPause(indoor, paused);
            return;
        }
        if (silentAfterBoss && !bossActive) return;
        if (bossActive) {
            silentAfterBoss = false;
            if (meadow != null) meadow.pause();
            if (boss == null && !paused) boss = open("a-shape-that-wont-hold.mp3", musicGain, BOSS_MIX_GAIN);
            playOrPause(boss, paused);
        } else {
            if (boss != null) {
                dispose(boss);
                boss = null;
            }
            if (meadow == null && !paused) meadow = open("Meadow.mp3", musicGain, MEADOW_MIX_GAIN);
            playOrPause(meadow, paused);
        }
    }

    void silenceAfterBoss() {
        closeGrass();
        silentAfterBoss = true;
    }

    void beginGrass(RunMode mode, ReadOnlyDoubleProperty musicGain) {
        silentAfterBoss = false;
        update(Location.GRASS, false, mode, musicGain);
    }

    private static MediaPlayer open(String filename, ReadOnlyDoubleProperty musicGain, double mixGain) {
        var track = GameMusic.class.getResource("/assets/music/" + filename);
        if (track == null) {
            LOG.log(System.Logger.Level.WARNING, "Music resource missing: " + filename);
            return null;
        }
        try {
            var player = new MediaPlayer(new Media(track.toExternalForm()));
            player.volumeProperty().bind(musicGain.multiply(mixGain));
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
        closeTitle();
        closeIndoor();
        closeGrass();
    }

    private void closeIndoor() {
        dispose(indoor);
        indoor = null;
    }

    private void closeTitle() {
        if (titleDelay != null) {
            titleDelay.stop();
            titleDelay = null;
        }
        dispose(title);
        title = null;
    }

    private void closeGrass() {
        dispose(meadow);
        dispose(boss);
        meadow = null;
        boss = null;
        silentAfterBoss = false;
    }
}
