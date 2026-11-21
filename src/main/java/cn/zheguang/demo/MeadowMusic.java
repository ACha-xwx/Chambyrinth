package cn.zheguang.demo;

import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.scene.media.Media;
import javafx.scene.media.MediaException;
import javafx.scene.media.MediaPlayer;

/** One transport for the entire meadow, including its bridges, shops and boss arena. */
final class MeadowMusic {
    private static final double MIX_GAIN = 0.10; // −20 dB below the original master
    private static final System.Logger LOG = System.getLogger(MeadowMusic.class.getName());
    private MediaPlayer player;

    void update(boolean onGrass, RunMode mode, ReadOnlyDoubleProperty masterVolume) {
        if (!onGrass || mode == RunMode.TITLE || mode == RunMode.DEFEAT || mode == RunMode.DYING) {
            close();
        } else if (mode == RunMode.PLAYING) {
            if (player == null) {
                var track = MeadowMusic.class.getResource("/assets/music/Meadow.mp3");
                try {
                    player = new MediaPlayer(new Media(track.toExternalForm()));
                    player.volumeProperty().bind(masterVolume.multiply(MIX_GAIN));
                    player.setCycleCount(MediaPlayer.INDEFINITE);
                    player.setOnError(() -> LOG.log(System.Logger.Level.WARNING, "Meadow playback failed", player.getError()));
                } catch (MediaException unavailable) {
                    LOG.log(System.Logger.Level.WARNING, "Could not play Meadow", unavailable);
                    return;
                }
            }
            player.play();
        } else if (player != null && (mode == RunMode.PAUSED || mode == RunMode.SETTINGS)) {
            player.pause();
        }
    }

    void close() {
        if (player != null) {
            player.setOnError(null);
            player.volumeProperty().unbind();
            player.dispose();
            player = null;
        }
    }
}
