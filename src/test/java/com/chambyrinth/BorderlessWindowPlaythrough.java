package com.chambyrinth;

import com.almasb.fxgl.app.GameApplication;
import com.almasb.fxgl.dsl.FXGL;
import javafx.application.Platform;
import javafx.scene.input.KeyCode;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

public final class BorderlessWindowPlaythrough {
    private static <T> T fx(Callable<T> action) throws Exception {
        var task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(8, TimeUnit.SECONDS);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void pressF11(ChambyrinthApp app) throws Exception {
        fx(() -> {
            FXGL.getInput().mockKeyPress(KeyCode.F11);
            for (int frame = 0; frame < 3; frame++) {
                FXGL.getInput().update(1.0 / 60);
                app.onUpdate(1.0 / 60);
            }
            FXGL.getInput().mockKeyRelease(KeyCode.F11);
            FXGL.getInput().update(1.0 / 60);
            return null;
        });
        Thread.sleep(250);
    }

    private static void verify() throws Exception {
        var app = (ChambyrinthApp) FXGL.getAppCast();
        Stage stage = fx(FXGL::getPrimaryStage);
        check(stage.getStyle() == javafx.stage.StageStyle.DECORATED, "regular window must retain native decorations");
        check(!stage.isFullScreen(), "native exclusive fullscreen must stay disabled");
        var nativeWindowField = ChambyrinthApp.class.getDeclaredField("borderlessWindow");
        nativeWindowField.setAccessible(true);
        var nativeWindow = (BorderlessWindow) nativeWindowField.get(app);
        for (int attempt = 0; attempt < 40 && !fx(nativeWindow::isNativeWindowValid); attempt++) {
            Thread.sleep(50);
        }
        long initialStyle = fx(nativeWindow::currentStyle);
        check(fx(nativeWindow::hasCaptionAndResizeBorder),
                "regular window caption/resize border missing title=" + stage.getTitle()
                        + " hwnd=" + nativeWindow.nativeWindowHandle()
                        + " valid=" + nativeWindow.isNativeWindowValid()
                        + " style=0x" + Long.toHexString(initialStyle));

        pressF11(app);
        var screenBounds = Screen.getPrimary().getBounds();
        fx(() -> {
            check(!stage.isFullScreen(), "borderless fullscreen used JavaFX fullscreen");
            check(Math.abs(stage.getX() - screenBounds.getMinX()) < 1, "fullscreen x");
            check(Math.abs(stage.getY() - screenBounds.getMinY()) < 1, "fullscreen y");
            check(Math.abs(stage.getWidth() - screenBounds.getWidth()) < 1, "fullscreen width");
            check(Math.abs(stage.getHeight() - screenBounds.getHeight()) < 1, "fullscreen height");
            var scene = stage.getScene();
            check(Math.abs(scene.getWidth() - screenBounds.getWidth()) < 1
                            && Math.abs(scene.getHeight() - screenBounds.getHeight()) < 1,
                    "fullscreen client area " + scene.getWidth() + "x" + scene.getHeight()
                            + " does not fill " + screenBounds);
            var cover = scene.getRoot().lookup(".cover-action").getParent();
            var rendered = cover.localToScene(cover.getLayoutBounds());
            double scale = Math.min(scene.getWidth() / 1280, scene.getHeight() / 720);
            check(Math.abs(rendered.getWidth() - 1280 * scale) < 1
                            && Math.abs(rendered.getHeight() - 720 * scale) < 1,
                    "fullscreen cover " + rendered + " inside "
                            + scene.getWidth() + "x" + scene.getHeight());
            check(Math.abs(rendered.getCenterX() - scene.getWidth() / 2) < 1
                            && Math.abs(rendered.getCenterY() - scene.getHeight() / 2) < 1,
                    "fullscreen cover is off center: " + rendered);
            check(!nativeWindow.hasCaptionAndResizeBorder(), "borderless window still has title/caption border");
            check(new SettingsStore().fullscreen(), "fullscreen preference was not persisted");
            return null;
        });
        pressF11(app);
        fx(() -> {
            check(!stage.isFullScreen(), "returned window entered native fullscreen");
            check(Math.abs(stage.getWidth() - 1280) < 1, "restored window width");
            check(Math.abs(stage.getHeight() - 720) < 1, "restored window height");
            check(nativeWindow.hasCaptionAndResizeBorder(), "window decorations were not restored");
            check(!new SettingsStore().fullscreen(), "window preference was not persisted");
            System.out.println("BORDERLESS WINDOW PASS: decorated window, borderless screen-size toggle, style restoration, persistent setting");
            return null;
        });
    }

    private static void awaitTitle() throws Exception {
        for (int attempt = 0; attempt < 100; attempt++) {
            try {
                if (fx(() -> FXGL.getPrimaryStage().getScene().getRoot().lookup(".cover-action") != null)) return;
            } catch (IllegalStateException | ExecutionException starting) {
                // FXGL may still be installing the title scene.
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Title scene did not finish loading before the fullscreen check");
    }

    public static void main(String[] args) {
        PlaythroughPreferences.isolate();
        var driver = new Thread(() -> {
            try {
                awaitTitle();
                verify();
                Platform.runLater(() -> FXGL.getGameController().exit());
            } catch (Throwable failure) {
                failure.printStackTrace();
                System.exit(1);
            }
        }, "borderless-window-playthrough");
        driver.setDaemon(true);
        driver.start();
        GameApplication.launch(ChambyrinthApp.class, args);
    }
}
