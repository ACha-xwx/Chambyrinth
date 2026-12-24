package com.chambyrinth;

import javafx.scene.Group;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeType;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

/** Two floor-local HUD slots advanced by the same clock as hits and projectiles. */
final class CombatFeedbackHud {
    private static final double DISPLAY_HOLD = 3;
    private static final double FADE_DURATION = .2;
    private static final double SHAKE_DURATION = .18;
    private static final double BURST_GAP = .12;
    private final Pane ui;
    private Banner combo, crit;

    CombatFeedbackHud(Pane ui) { this.ui = ui; }

    void hit(double actual, boolean critical) {
        if (ui == null || !(actual > 0) || !Double.isFinite(actual)) return;
        if (combo == null) combo = new Banner(true);
        combo.hit(ui);
        if (critical) {
            if (crit == null) crit = new Banner(false);
            crit.hit(ui);
        }
    }

    void hit(double actual, boolean critical, int comboCount) {
        if (ui == null || !(actual > 0) || !Double.isFinite(actual)) return;
        if (combo == null) combo = new Banner(true);
        combo.setCount(ui, comboCount);
        if (critical) {
            if (crit == null) crit = new Banner(false);
            crit.hit(ui);
        }
    }

    void resetCombo() { if (combo != null) combo.reset(ui); }

    void update(double dt) {
        if (combo != null) combo.update(ui, dt);
        if (crit != null) crit.update(ui, dt);
    }

    private static final class Banner {
        private static final Font PIXEL;
        static {
            try (var stream = CombatFeedbackHud.class.getResourceAsStream(
                    "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf")) {
                PIXEL = Font.loadFont(stream, 36);
            } catch (java.io.IOException e) {
                throw new ExceptionInInitializerError(e);
            }
        }
        private final boolean combo;
        private final PixelFxLayer.Strip strip;
        private final ImageView animation;
        private final Group node, words;
        private final Text value, tag;
        private int count;
        private double idle, entrance, shakeAge;

        Banner(boolean combo) {
            this.combo = combo;
            var id = combo ? "ui/combo-counter" : "ui/crit-number";
            strip = PixelFxLayer.strip(id);
            animation = PixelFxLayer.sprite(id);
            value = lettering(36, combo ? "#ff73dd" : "#ffb04d");
            tag = lettering(24, "#ff9eea");
            words = new Group(value);
            if (combo) {
                tag.setText("COMBO");
                words.getChildren().add(tag);
            }
            node = new Group(animation, words);
            node.setId(combo ? "combat-combo" : "combat-crit");
            node.setManaged(false);
            node.setMouseTransparent(true);
            node.setLayoutX(combo ? 10 : 38);
            node.setLayoutY(combo ? 132 : 236);
        }

        private static Text lettering(int size, String accent) {
            var text = new Text();
            text.setFont(new Font(PIXEL.getName(), size));
            text.setStrokeType(StrokeType.OUTSIDE);
            text.setStrokeWidth(1.5);
            text.setStroke(Color.web("#321a31"));
            text.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.WHITE), new Stop(.45, Color.web("#fff2df")),
                    new Stop(1, Color.web(accent))));
            return text;
        }

        void hit(Pane ui) {
            boolean visible = node.getParent() == ui;
            if (!visible || idle >= DISPLAY_HOLD) {
                count = 0;
                entrance = 0;
            }
            if (count == 0 || idle >= BURST_GAP) shakeAge = 0;
            idle = 0;
            count++;
            value.setText("×" + count);
            double width = value.getLayoutBounds().getWidth();
            tag.setX(Math.ceil(width) + 5);
            if (combo) width += 5 + tag.getLayoutBounds().getWidth();
            double fit = Math.min(1, (combo ? 170 : 108) / width);
            words.setScaleX(fit);
            words.setScaleY(fit);
            if (!visible) ui.getChildren().add(node);
            draw();
        }

        void setCount(Pane ui, int next) {
            if (next<=0) { reset(ui); return; }
            boolean visible=node.getParent()==ui;
            if (!visible || idle>=DISPLAY_HOLD) entrance=0;
            if (!visible) ui.getChildren().add(node);
            idle=0; count=next; value.setText("×"+count);
            double width=value.getLayoutBounds().getWidth(); tag.setX(Math.ceil(width)+5);
            width+=5+tag.getLayoutBounds().getWidth();
            double fit=Math.min(1,170/width); words.setScaleX(fit); words.setScaleY(fit); draw();
        }
        void reset(Pane ui) { count=0; idle=0; if(node.getParent()==ui) ui.getChildren().remove(node); }

        void update(Pane ui, double dt) {
            if (node.getParent() != ui) return;
            idle += dt;
            entrance += dt;
            shakeAge += dt;
            if (idle >= DISPLAY_HOLD + FADE_DURATION) {
                ui.getChildren().remove(node);
                return;
            }
            draw();
        }

        private void draw() {
            // The native bottom bar drains between .30 and 1.10 s. Sample that
            // section against the actual combo deadline. CRIT folds after .80 s.
            double t = entrance < .30 ? entrance : combo
                    ? .30 + .79 * Math.clamp(idle / DISPLAY_HOLD, 0, 1)
                    : Math.min(entrance, .75);
            int frame = (int)(t * strip.fps());
            animation.setViewport(strip.frames()[frame]);
            double entry = Math.min(1, entrance / .10);
            double slide = combo ? -28 * Math.pow(1 - entry, 2) : 0;
            double shake = shakeAge < SHAKE_DURATION
                    ? Math.rint(Math.sin(shakeAge * Math.PI * 44) * 3 * (1 - shakeAge / SHAKE_DURATION)) : 0;
            words.setTranslateX(Math.rint(strip.originX() + slide + shake - words.getLayoutBounds().getCenterX()));
            words.setTranslateY(strip.originY() + (combo ? 12 : 16));
            node.setOpacity(Math.clamp((DISPLAY_HOLD + FADE_DURATION - idle) / FADE_DURATION, 0, 1));
        }
    }
}
