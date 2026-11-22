package com.chambyrinth;

import com.almasb.fxgl.app.GameApplication;
import com.almasb.fxgl.dsl.FXGL;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Slider;
import javafx.scene.input.KeyCode;
import javafx.scene.media.MediaPlayer;
import javafx.util.Duration;

import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static com.chambyrinth.GrassPlaythrough.*;

/** Run against classes or the shipped JAR. Let JavaFX's native MP3 decoder advance in real time. */
public class MeadowMusicPlaythrough {
    private static <T> T fx(Callable<T> action) throws Exception {
        var task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(12, TimeUnit.SECONDS);
    }

    private static void await(String description, Callable<Boolean> ready) throws Exception {
        for (int attempt = 0; attempt < 100; attempt++) {
            if (fx(ready)) return;
            Thread.sleep(100);
        }
        throw new AssertionError(description);
    }

    private static MediaPlayer transport() throws Exception {
        return (MediaPlayer) field(field(app, "meadowMusic"), "player");
    }

    private static void run() throws Exception {
        while (true) {
            try { fx(() -> true); break; }
            catch (IllegalStateException starting) { Thread.sleep(100); }
        }
        await("title", () -> javafx.stage.Window.getWindows().stream()
                .filter(w -> w.getScene() != null)
                .flatMap(w -> w.getScene().getRoot().lookupAll(".button").stream())
                        .map(Button.class::cast).anyMatch(b -> b.getText().equals("开始游戏")));
        var music = fx(() -> {
            app = FXGL.getAppCast();
            check(transport() == null, "music on title");
            button("开始游戏");
            check(transport() == null, "music in house");
            move(KeyCode.D,60); press(KeyCode.E);
            check(transport() == null, "music in workshop");
            move(KeyCode.D,90); press(KeyCode.E);
            return transport();
        });
        check(music != null, "grass music missing");
        await("MP3 decode/play: " + music.getError(), () -> music.getCurrentTime().toMillis() > 300);
        fx(() -> {
            check(music.getCycleCount() == MediaPlayer.INDEFINITE, "loop count");
            check(Math.abs(music.getVolume() - FXGL.getSettings().getGlobalMusicVolume() * .1) < 1e-6, "music mix");
            press(KeyCode.TAB); press(KeyCode.TAB);
            check(transport() == music, "map restarted music");
            esc(); return null;
        });
        await("pause", () -> music.getStatus() == MediaPlayer.Status.PAUSED);
        double pausedAt = fx(() -> music.getCurrentTime().toMillis());
        fx(() -> {
            button("设置");
            var slider = (Slider) FXGL.getPrimaryStage().getScene().getRoot().lookup(".slider");
            double initial = slider.getValue();
            try {
                slider.setValue(0);
                check(music.getVolume() == 0, "mute");
                slider.setValue(1);
                check(Math.abs(music.getVolume() - .1) < 1e-6, "full master still attenuates music");
            } finally { slider.setValue(initial); }
            esc(); button("继续游戏"); return null;
        });
        await("resume at playhead", () -> music.getCurrentTime().toMillis() > pausedAt + 150);
        fx(() -> {
            var duration = music.getMedia().getDuration();
            check(duration.toSeconds() > 68 && duration.toSeconds() < 71, "unexpected track duration " + duration);
            music.seek(duration.subtract(Duration.seconds(1)));
            return null;
        });
        await("loop at end of recording", () -> music.getCurrentCount() > 0 && music.getCurrentTime().toSeconds() < 3);
        fx(() -> {
            var advance = app.getClass().getDeclaredMethod("advanceStage");
            advance.setAccessible(true);
            advance.invoke(app); // 1-1 -> 1-2
            check(transport() == music && music.getCurrentCount() > 0, "direct stage change reset track");
            advance.invoke(app); // 1-2 -> workshop
            check(transport() == null && music.getStatus() == MediaPlayer.Status.DISPOSED, "music leaked to workshop");
            move(KeyCode.D,90); press(KeyCode.E);
            if (transport() == null) button("直接离开");
            var restarted = transport();
            check(restarted != null && restarted != music, "return to meadow");
            esc(); button("返回标题"); button("确认返回标题");
            check(transport() == null && restarted.getStatus() == MediaPlayer.Status.DISPOSED, "music leaked to title");
            System.out.println("MEADOW PASS: native MP3 playback, map and stage continuity, pause/resume, mute, end-of-track repeat, workshop and title disposal");
            return null;
        });
    }

    public static void main(String[] args) {
        PlaythroughPreferences.isolate();
        var driver = new Thread(() -> {
            try { run(); Platform.runLater(() -> FXGL.getGameController().exit()); }
            catch (Throwable failure) { failure.printStackTrace(); System.exit(1); }
        });
        driver.setDaemon(true);
        driver.start();
        GameApplication.launch(ChambyrinthApp.class,args);
    }
}
