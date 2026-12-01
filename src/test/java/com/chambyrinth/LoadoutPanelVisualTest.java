package com.chambyrinth;

import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Stage;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Focused live JavaFX rendering and hover smoke for the installed-mod panel. */
public final class LoadoutPanelVisualTest {
    public static void main(String[] args) throws Exception {
        var finished = new CountDownLatch(1);
        var failure = new Throwable[1];
        Platform.startup(() -> {
            try {
                var loaded = Font.loadFont(LoadoutPanelVisualTest.class.getResourceAsStream(
                        "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf"), 16);
                String font = loaded == null ? "System" : loaded.getName();
                var weapons = new WeaponState();
                if (!weapons.install(WeaponMod.POWER)) throw new AssertionError("failed to install fixture mod");
                var back = new Button("返回暂停菜单");
                back.setFont(Font.font(font, 16));
                back.setTextFill(Color.web("#e9ebd7"));
                back.setStyle("-fx-background-radius: 0; -fx-background-color: #30423c;"
                        + "-fx-border-color: #607266; -fx-padding: 5 12;");
                var panel = new LoadoutPanel(weapons, font, back);
                var root = new StackPane(panel);
                var scene = new Scene(root, 900, 480);
                var stage = new Stage();
                stage.setScene(scene);
                stage.show();
                root.applyCss();
                root.layout();

                var slot = root.lookup("#loadout-ACTION");
                if (slot == null || !slot.lookupAll(".label").stream().map(Label.class::cast)
                        .anyMatch(label -> label.getText().equals("强装药"))) {
                    throw new AssertionError("installed trajectory mod is not shown");
                }
                Event.fireEvent(slot, new MouseEvent(MouseEvent.MOUSE_ENTERED,
                        1, 1, 1, 1, MouseButton.NONE, 0,
                        false, false, false, false, false, false, false, false, false, false, null));
                var effect = root.lookup("#loadout-effect");
                if (!(effect instanceof Label label) || !label.getText().equals(WeaponMod.POWER.description)) {
                    throw new AssertionError("hover detail does not show the installed mod description");
                }

                var image = scene.snapshot(null);
                var screenshot = new BufferedImage((int) image.getWidth(), (int) image.getHeight(),
                        BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < screenshot.getHeight(); y++) {
                    for (int x = 0; x < screenshot.getWidth(); x++) {
                        screenshot.setRGB(x, y, image.getPixelReader().getArgb(x, y));
                    }
                }
                ImageIO.write(screenshot, "png", new File("target/loadout-installed-mods.png"));
                Event.fireEvent(scene, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE,
                        false, false, false, false));
                stage.close();
                System.out.println("LOADOUT PANEL PASS: equipped slot, icon, hover description, screenshot");
            } catch (Throwable ex) {
                failure[0] = ex;
            } finally {
                Platform.runLater(Platform::exit);
                finished.countDown();
            }
        });
        if (!finished.await(30, TimeUnit.SECONDS)) throw new AssertionError("JavaFX panel smoke timed out");
        if (failure[0] != null) throw new AssertionError("JavaFX panel smoke failed", failure[0]);
    }
}
