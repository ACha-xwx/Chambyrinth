package com.chambyrinth;

import javafx.scene.Group;
import javafx.scene.effect.BlendMode;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextBoundsType;

/** A small combo marker above the player's shoulder and a separate light on the character. */
final class ParryFeedback {
    private static final double HOLD = .18, FADE = .36;
    private static final RadialGradient AMBER_GLOW = light("#fff07a", "#ef7025");
    private static final RadialGradient ROYAL_GLOW = light("#ffe3a0", "#9852cc");

    private final Polygon burst = new Polygon(
            -13, 1, -9, -2, -10, -6, -5, -5, -2, -8, 1, -6,
            6, -7, 6, -5, 12, -6, 10, -2, 13, 0, 9, 2,
            10, 6, 5, 5, 2, 8, -1, 6, -7, 7, -7, 5, -12, 6, -10, 2);
    private final Text count = new Text();
    final Group badge = new Group(burst, count);
    final Circle glow = new Circle();
    private boolean perfect;
    private double age;

    ParryFeedback() {
        burst.setStrokeWidth(.55);
        burst.setStrokeLineJoin(StrokeLineJoin.ROUND);
        count.setFont(Font.font("System", FontWeight.SEMI_BOLD, 10));
        count.setBoundsType(TextBoundsType.VISUAL);
        badge.setMouseTransparent(true);
        glow.setBlendMode(BlendMode.ADD);
        glow.setMouseTransparent(true);
        glow.setViewOrder(-3);
        clear();
    }

    void show(ReflectShield.ContactResult result, double flash, double playerX, double playerY) {
        perfect = result.perfect();
        burst.setFill(Color.web(perfect ? "#463754" : "#4d392d", .67));
        burst.setStroke(Color.web(perfect ? "#d6bd89" : "#c3a074", .72));
        count.setFill(Color.web(perfect ? "#f6ebff" : "#fff0d8"));
        count.setText(Integer.toString(result.combo()));
        var ink = count.getLayoutBounds();
        count.setTranslateX(-ink.getCenterX());
        count.setTranslateY(-ink.getCenterY());
        burst.setScaleX(Math.max(1, (ink.getWidth() + 4) / 16));

        glow.setRadius(perfect ? 34 : 23);
        glow.setFill(perfect ? ROYAL_GLOW : AMBER_GLOW);
        badge.setVisible(true);
        age = 0;
        update(0, playerX, playerY, flash);
    }

    void clear() {
        glow.setVisible(false);
        badge.setVisible(false);
    }

    void update(double dt, double playerX, double playerY, double flash) {
        if (!badge.isVisible()) return;
        age += dt;
        if (age >= HOLD + FADE) {
            clear();
            return;
        }
        badge.setLayoutX(playerX + 16);
        badge.setLayoutY(playerY - 43);
        badge.setOpacity(.88 * Math.clamp((HOLD + FADE - age) / FADE, 0, 1));
        double intensity = Math.max(0, 1 - age / (perfect ? .36 : .20)) * flash * (perfect ? 1 : .58);
        glow.setOpacity(intensity);
        glow.setVisible(intensity > 0);
    }

    private static RadialGradient light(String rim, String middle) {
        return new RadialGradient(0, 0, .5, .5, .5, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.WHITE), new Stop(.37, Color.web(rim)), new Stop(.68, Color.web(middle, .5)),
                new Stop(1, Color.TRANSPARENT));
    }
}
