package com.chambyrinth;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Pos;
import javafx.geometry.Insets;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

/** Brief title-card sequence played as the player crosses into a boss arena. */
final class SlimeIntroduction {
    static final String NAME = "失形之心";
    static final String EPITHET = "孤灯下的三道影";

    private final StackPane overlay = new StackPane();
    private final SequentialTransition sequence;
    private final Runnable finished;
    private boolean complete;

    SlimeIntroduction(String fontFamily, boolean mill, Runnable finished) {
        this(fontFamily,mill,"空格",finished);
    }

    SlimeIntroduction(String fontFamily, boolean mill, String dashKey, Runnable finished) {
        this.finished = finished;
        var content = new PauseSubmenu(600, 184, 202, mill ? "逆流的守闸人" : EPITHET, fontFamily);
        var name = content.label(mill ? MillBattle.NAME : NAME, 38, "#FFE080");
        var colors = content.label(mill ? "避开红圈  /  射击发亮的轮轴，打断重碾" : "青翡翠·冰系  /  紫晶·毒系  /  琥珀·火系", 16, "#DAFDFF");
        var cue = content.label(dashKey+"  跳过", 12, "#ADC5DA");
        name.setAlignment(Pos.CENTER);
        colors.setAlignment(Pos.CENTER);
        cue.setAlignment(Pos.CENTER);
        content.place(name, 32, 50, 536, 48);
        content.place(colors, 32, 102, 536, 24);
        content.place(cue, 32, 132, 536, 22);

        overlay.setAlignment(Pos.BOTTOM_CENTER);
        overlay.setPadding(new Insets(0, 24, 40, 24));
        overlay.setStyle("-fx-background-color: rgba(5,10,20,.24);");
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
