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
        return (MediaPlayer) field(field(app, "music"), "meadow");
    }

    private static MediaPlayer bossTransport() throws Exception {
        return (MediaPlayer) field(field(app, "music"), "boss");
    }

    private static MediaPlayer titleTransport() throws Exception {
        return (MediaPlayer) field(field(app, "music"), "title");
    }

    private static void setBossMusic(boolean active) throws Exception {
        var music = (GameMusic) field(app, "music");
        var settings = (SettingsStore) field(app, "settingsStore");
        music.update(GameMusic.Location.GRASS, active, RunMode.PLAYING, settings.musicGainProperty());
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
        var title = fx(() -> {
            app = FXGL.getAppCast();
            check(transport() == null, "meadow music on title");
            var delay = (javafx.animation.PauseTransition) field(field(app, "music"), "titleDelay");
            check(delay != null && delay.getDuration().equals(Duration.seconds(1)), "initial title BGM delay");
            return titleTransport();
        });
        check(title != null, "title music missing");
        Thread.sleep(250);
        check(fx(() -> title.getStatus() != MediaPlayer.Status.PLAYING && title.getCurrentTime().equals(Duration.ZERO)),
                "title theme played during the startup delay");
        await("title MP3 decode/play", () -> title.getCurrentTime().toMillis() > 300);
        fx(() -> {
            check(title.getMedia().getSource().endsWith("CH4M.bered.mp3"), "wrong title track");
            check(title.getCycleCount() == MediaPlayer.INDEFINITE, "title theme must loop");
            button("设置");
            check(titleTransport() == title, "opening title settings restarted the track");
            var root = FXGL.getPrimaryStage().getScene().getRoot();
            root.applyCss();
            root.layout();
            var musicSlider = (Slider) root.lookup("#audio-music");
            var masterSlider = (Slider) root.lookup("#audio-master");
            double originalVolume = musicSlider.getValue();
            double originalMaster = masterSlider.getValue();
            musicSlider.setValue(0);
            check(title.getVolume() == 0, "BGM slider did not mute title track");
            masterSlider.setValue(1);
            musicSlider.setValue(.05);
            check(Math.abs(title.getVolume() - Math.sqrt(.05) * GameMusic.TITLE_MIX_GAIN) < 1e-6,
                    "BGM slider low-volume gain");
            musicSlider.setValue(originalVolume);
            masterSlider.setValue(originalMaster);
            var settings = (SettingsStore) field(app, "settingsStore");
            check(Math.abs(title.getVolume() - settings.musicGainProperty().get() * GameMusic.TITLE_MIX_GAIN) < 1e-6,
                    "title theme mix gain");
            esc();
            check(titleTransport() == title, "returning from title settings restarted the track");
            title.seek(title.getMedia().getDuration().subtract(Duration.seconds(1)));
            return null;
        });
        await("title loop at end of recording", () -> title.getCurrentCount() > 0 && title.getCurrentTime().toSeconds() < 3);
        var indoor = fx(() -> {
            button("开始游戏");
            var transfer = (FloorTransfer) field(app, "floorTransfer");
            check(field(app, "mode") == RunMode.TRANSFER && transfer != null && transfer.view.getScene() != null,
                    "start button did not show the floor transfer");
            tick(10);
            check(field(app, "player") == null, "home loaded before the transfer closed");
            check(transfer.view.snapshot(null, null).getPixelReader().getColor(0, 0).getGreen() < .12,
                    "transfer did not draw its closing bands");
            while (field(app, "player") == null && field(app,"floorTransfer") != null) tick(1);
            check(field(app,"floorTransfer") != null && field(field(app,"music"),"indoor")==null,
                    "home music scheduled while transfer curtain was still closed");
            finishTransfer();
            check(field(app, "mode") == RunMode.PLAYING && field(app, "activeFloor").equals("654184 角色之家"),
                    "opening transfer did not arrive at the house");
            check(titleTransport() == null && title.getStatus() == MediaPlayer.Status.DISPOSED,
                    "title music leaked into the house");
            check(transport() == null, "meadow music in house");
            return (MediaPlayer)field(field(app,"music"), "indoor");
        });
        check(indoor != null && indoor.getMedia().getSource().endsWith("the-light-left-on.mp3"), "house theme");
        fx(() -> {
            var delay = (javafx.animation.PauseTransition) field(field(app,"music"),"homeDelay");
            check(delay != null && delay.getDuration().equals(Duration.seconds(1)), "home arrival delay");
            var settings = (SettingsStore)field(app,"settingsStore");
            check(Math.abs(indoor.getVolume()-.25*settings.musicGainProperty().get()*GameMusic.MEADOW_MIX_GAIN)<1e-6,
                    "home theme starts at one quarter of its target volume");
            return null;
        });
        Thread.sleep(650);
        check(fx(() -> indoor.getStatus()!=MediaPlayer.Status.PLAYING && indoor.getCurrentTime().equals(Duration.ZERO)),
                "home theme played during its one-second delay");
        await("house theme fading in", () -> indoor.currentTimeProperty().get().toMillis() > 200);
        double atPortal = fx(() -> {
            check(indoor.getCycleCount() == MediaPlayer.INDEFINITE, "indoor theme loops");
            var settings = (SettingsStore)field(app,"settingsStore");
            double fraction = .25 + .75 * indoor.currentTimeProperty().get().toSeconds();
            check(fraction>.25 && fraction<1 && Math.abs(indoor.getVolume()
                    -settings.musicGainProperty().get()*GameMusic.MEADOW_MIX_GAIN*fraction)<1e-6,
                    "one-second fade at " + fraction + ", volume " + indoor.getVolume()
                    + ", gain " + settings.musicGainProperty().get() + ", loop " + indoor.getCurrentCount());
            move(KeyCode.D,60); press(KeyCode.E);
            double before = indoor.getCurrentTime().toMillis();
            finishTransfer();
            check(field(app,"music") != null && field(field(app,"music"),"indoor")==indoor && transport()==null,
                    "home portal replaced the indoor track");
            check(indoor.getCurrentTime().toMillis() >= before, "home portal rewound the track");
            return before;
        });
        await("same playhead advances in workshop", () -> indoor.getCurrentTime().toMillis() > atPortal+250);
        await("fade finishes in workshop at meadow level", () -> indoor.getCurrentTime().toSeconds()>=1 &&
                Math.abs(indoor.getVolume()-((SettingsStore)field(app,"settingsStore")).musicGainProperty().get()
                        *GameMusic.MEADOW_MIX_GAIN)<1e-6);
        double beforeTraining = fx(() -> {
            move(KeyCode.D,90); press(KeyCode.E);
            double before = indoor.getCurrentTime().toMillis();
            button(ChambyrinthApp.BEGIN_TRAINING); button("跳过背景"); finishTransfer();
            check(field(app,"training") != null && field(field(app,"music"),"indoor") == indoor
                    && indoor.getStatus()==MediaPlayer.Status.PLAYING && indoor.getCurrentTime().toMillis()>=before,
                    "tutorial portal interrupted the workshop theme");
            return before;
        });
        await("workshop theme advances during training", () -> indoor.getCurrentTime().toMillis()>beforeTraining+300);
        var music = fx(() -> {
            esc(); button("返回工坊"); finishTransfer();
            check(field(field(app,"music"),"indoor")==indoor && indoor.getCurrentTime().toMillis()>=beforeTraining+300,
                    "returning to workshop restarted its theme");
            press(KeyCode.E); button(ChambyrinthApp.SKIP_TRAINING); finishTransfer();
            check(indoor.getStatus()==MediaPlayer.Status.DISPOSED, "indoor theme leaked onto the meadow");
            return transport();
        });
        check(music != null, "grass music missing");
        await("MP3 decode/play: " + music.getError(), () -> music.getCurrentTime().toMillis() > 300);
        fx(() -> {
            check(music.getCycleCount() == MediaPlayer.INDEFINITE, "loop count");
            var settings = (SettingsStore) field(app, "settingsStore");
            check(Math.abs(music.getVolume() - settings.musicGainProperty().get() * GameMusic.MEADOW_MIX_GAIN) < 1e-6,
                    "music mix");
            press(KeyCode.TAB); press(KeyCode.TAB);
            check(transport() == music, "map restarted music");
            setBossMusic(true);
            return null;
        });
        await("boss theme starts", () -> bossTransport() != null && bossTransport().getCurrentTime().toMillis() > 300);
        double meadowPlayhead = fx(() -> {
            check(music.getStatus() == MediaPlayer.Status.PAUSED, "meadow must pause under boss theme");
            check(bossTransport().getCycleCount() == MediaPlayer.INDEFINITE, "boss theme must loop");
            check(bossTransport().getMedia().getSource().contains("a-shape-that-wont-hold.mp3"), "wrong boss theme");
            var settings = (SettingsStore) field(app, "settingsStore");
            check(Math.abs(bossTransport().getVolume() - settings.musicGainProperty().get()
                    * GameMusic.BOSS_MIX_GAIN) < 1e-6, "boss theme mix gain");
            return music.getCurrentTime().toMillis();
        });
        fx(() -> { setBossMusic(false); return null; });
        await("meadow resumes at preserved playhead", () -> music.getStatus() == MediaPlayer.Status.PLAYING
                && music.getCurrentTime().toMillis() > meadowPlayhead + 150);
        fx(() -> { esc(); return null; });
        await("pause", () -> music.getStatus() == MediaPlayer.Status.PAUSED);
        double pausedAt = fx(() -> music.getCurrentTime().toMillis());
        fx(() -> {
            button("设置");
            var root = FXGL.getPrimaryStage().getScene().getRoot();
            root.applyCss();
            root.layout();
            var masterSlider = (Slider) root.lookup("#audio-master");
            var musicSlider = (Slider) root.lookup("#audio-music");
            var actionSlider = (Slider) root.lookup("#audio-actions");
            var uiSlider = (Slider) root.lookup("#audio-ui");
            var settings = (SettingsStore) field(app, "settingsStore");
            double initialMaster = masterSlider.getValue();
            double initialMusic = musicSlider.getValue();
            double initialActions = actionSlider.getValue();
            double initialUi = uiSlider.getValue();
            try {
                masterSlider.setValue(0);
                check(music.getVolume() == 0, "mute");
                masterSlider.setValue(1);
                musicSlider.setValue(1);
                check(Math.abs(music.getVolume() - .20) < 1e-6, "meadow mix gain");
                check(Math.abs(FXGL.getSettings().getGlobalMusicVolume() - 1.0) < 1e-6,
                        "master music slider value");
                actionSlider.setValue(.4);
                uiSlider.setValue(.3);
                check(Math.abs(settings.soundGain(SettingsStore.SoundCategory.ACTION)
                        - Math.sqrt(.4)) < 1e-6,
                        "action sound mix");
                check(Math.abs(settings.soundGain(SettingsStore.SoundCategory.UI)
                        - Math.sqrt(.3)) < 1e-6,
                        "interface sound mix");
            } finally {
                masterSlider.setValue(initialMaster);
                musicSlider.setValue(initialMusic);
                actionSlider.setValue(initialActions);
                uiSlider.setValue(initialUi);
            }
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
            if (field(app,"mode")==RunMode.INTERACTION) button("直接离开");
            finishTransfer();
            var restarted = transport();
            check(restarted != null && restarted != music, "return to meadow");
            esc(); button("返回标题"); button("确认返回标题");
            check(transport() == null && restarted.getStatus() == MediaPlayer.Status.DISPOSED, "music leaked to title");
            check(titleTransport() != null && titleTransport() != title, "title music did not restart on return");
            return null;
        });
        await("title theme plays again after returning", () -> titleTransport().getCurrentTime().toMillis() > 300);
        System.out.println("MUSIC PASS: title loop, settings and start transfer, meadow continuity, boss theme, and return to title");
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
