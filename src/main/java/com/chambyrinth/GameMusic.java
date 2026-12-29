package com.chambyrinth;

import javafx.animation.PauseTransition;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.scene.media.Media;
import javafx.scene.media.MediaException;
import javafx.scene.media.MediaPlayer;
import javafx.util.Duration;

/** Plays one soundtrack at a time and preserves the meadow playhead during boss fights. */
final class GameMusic {
    enum Location { TITLE, HOME, WORKSHOP, GRASS, SILENT }
    static final double TITLE_MIX_GAIN = 0.32;
    private static final Duration TITLE_START_DELAY = Duration.seconds(1);
    static final double MEADOW_MIX_GAIN = 0.20;
    private static final Duration HOME_START_DELAY = Duration.seconds(1);
    private static final double HOME_FADE_SECONDS = 1;
    private static final double HOME_START_FRACTION = 0.25;
    static final double BOSS_MIX_GAIN = 0.25;
    private static final System.Logger LOG = System.getLogger(GameMusic.class.getName());
    private MediaPlayer title;
    private MediaPlayer indoor;
    private MediaPlayer meadow;
    static final String SLIME_BOSS_TRACK = "a-shape-that-wont-hold.mp3";
    static final String MILL_BOSS_TRACK = "mill-boss.mp3";
    private MediaPlayer boss;
    private String bossTrackName;

    static String resolveBossTrack(String preferred) {
        return preferred != null && !preferred.isBlank() && GameMusic.class.getResource("/assets/music/" + preferred) != null
                ? preferred : SLIME_BOSS_TRACK;
    }
    private PauseTransition titleDelay;
    private PauseTransition homeDelay;
    private boolean firstTitle = true;
    private boolean silentAfterBoss;

    void update(Location location, boolean bossActive, RunMode mode, ReadOnlyDoubleProperty musicGain) {
        update(location, bossActive, SLIME_BOSS_TRACK, mode, musicGain);
    }

    void update(Location location, boolean bossActive, String preferredBossTrack, RunMode mode,
                ReadOnlyDoubleProperty musicGain) {
        boolean indoors = location == Location.HOME || location == Location.WORKSHOP;
        if (!indoors || mode == RunMode.DEFEAT || mode == RunMode.DYING) closeIndoor();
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
        if (indoors) {
            closeGrass();
            if (indoor == null && !paused) {
                indoor = open("the-light-left-on.mp3", musicGain, MEADOW_MIX_GAIN);
                if (indoor != null && location == Location.HOME) prepareHomeIntro(indoor, musicGain);
            }
            if (homeDelay == null) playOrPause(indoor, paused);
            else if (paused) homeDelay.pause();
            else homeDelay.play();
            return;
        }
        if (silentAfterBoss && !bossActive) return;
        if (bossActive) {
            silentAfterBoss = false;
            if (meadow != null) meadow.pause();
            String track = resolveBossTrack(preferredBossTrack);
            if (!track.equals(bossTrackName)) {
                dispose(boss);
                boss = null;
                bossTrackName = track;
            }
            if (boss == null && !paused) boss = open(track, musicGain, BOSS_MIX_GAIN);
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

    private void prepareHomeIntro(MediaPlayer player, ReadOnlyDoubleProperty musicGain) {
        // Follow decoded playback time so pauses and decoder startup do not consume the fade.
        var fade = Bindings.createDoubleBinding(() -> player.getCurrentCount() > 0 ? 1.0
                        : HOME_START_FRACTION + (1 - HOME_START_FRACTION) * Math.clamp(
                                player.currentTimeProperty().get().toSeconds() / HOME_FADE_SECONDS, 0, 1),
                player.currentTimeProperty(), player.currentCountProperty());
        player.volumeProperty().bind(musicGain.multiply(MEADOW_MIX_GAIN).multiply(fade));
        homeDelay = new PauseTransition(HOME_START_DELAY);
        homeDelay.setOnFinished(event -> {
            homeDelay = null;
            player.play();
        });
    }

    private void closeIndoor() {
        if (homeDelay != null) {
            homeDelay.stop();
            homeDelay = null;
        }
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
