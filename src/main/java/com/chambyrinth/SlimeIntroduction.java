package com.chambyrinth;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Pos;
import javafx.geometry.Insets;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.util.Duration;

/** Brief title-card sequence played as the player crosses into the final arena. */
final class SlimeIntroduction {
    static final String NAME = "失形之心";
    static final String EPITHET = "THE SHAPE THAT WON'T HOLD";

    private final StackPane overlay = new StackPane();
    private final SequentialTransition sequence;
    private final Runnable finished;
    private boolean complete;

    SlimeIntroduction(String fontFamily, Runnable finished) {
        this.finished = finished;
        var name = new PixelText(NAME, fontFamily, 38, "#fff0c4");
        var epithet = new PixelText(EPITHET, fontFamily, 17, "#e6c78d");
        var colors = new PixelText("翡翠 · 寒晶 · 琥珀    /    三相共生体", fontFamily, 15, "#a9dbc3");
        var cue = new PixelText("空格  跳过", fontFamily, 12, "#c5cbb5");
        var content = new VBox(6, epithet, name, colors, cue);
        content.setAlignment(Pos.CENTER);
        content.setMaxWidth(720);
        content.setMaxHeight(Region.USE_PREF_SIZE);
        content.setPadding(new Insets(12, 32, 12, 32));
        content.setStyle("-fx-background-color: rgba(19,35,32,.96);"
                + "-fx-border-color: #c6b77d, #344c43;"
                + "-fx-border-insets: 0, 4; -fx-border-width: 2, 1;");

        overlay.setAlignment(Pos.BOTTOM_CENTER);
        overlay.setPadding(new Insets(0, 24, 40, 24));
        overlay.setStyle("-fx-background-color: rgba(7,13,13,.24);");
        overlay.setFocusTraversable(true);
        overlay.getChildren().add(content);
        overlay.setOpacity(0);
        overlay.setMouseTransparent(false);

        var overlayFade = new FadeTransition(Duration.millis(420), overlay);
        overlayFade.setFromValue(0);
        overlayFade.setToValue(1);
        var scale = new ScaleTransition(Duration.millis(900), content);
        scale.setFromX(.92);
        scale.setFromY(.92);
        scale.setToX(1);
        scale.setToY(1);
        var rise = new TranslateTransition(Duration.millis(900), content);
        rise.setFromY(10);
        rise.setToY(0);
        var appear = new ParallelTransition(overlayFade, scale, rise);
        var hold = new FadeTransition(Duration.millis(2100), overlay);
        hold.setFromValue(1);
        hold.setToValue(1);
        var fade = new FadeTransition(Duration.millis(440), overlay);
        fade.setFromValue(1);
        fade.setToValue(0);
        sequence = new SequentialTransition(appear, hold, fade);
        sequence.setOnFinished(event -> finish());
    }

    private static final class PixelText extends javafx.scene.control.Label {
        PixelText(String value, String fontFamily, double size, String color) {
            super(value);
            setFont(Font.font(fontFamily, size));
            setTextFill(Color.web(color));
        }
    }

    StackPane view() { return overlay; }

    void play() {
        overlay.setOpacity(0);
        overlay.requestFocus();
        sequence.playFromStart();
    }

    void setPaused(boolean paused) {
        if (complete) return;
        if (paused) sequence.pause();
        else {
            overlay.requestFocus();
            sequence.play();
        }
    }

    void finish() {
        if (complete) return;
        cancel();
        finished.run();
    }

    void cancel() {
        complete = true;
        sequence.stop();
        overlay.setVisible(false);
        overlay.setMouseTransparent(true);
    }
}
