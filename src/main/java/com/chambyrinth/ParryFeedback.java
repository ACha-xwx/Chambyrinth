package com.chambyrinth;

import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.effect.BlendMode;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextBoundsType;

/** A small pixel-craft combo emblem above the player's shoulder and a separate light on the character. */
final class ParryFeedback {
    private static final double HOLD = .18, FADE = .36;
    private static final int CREST_W = 32, CREST_H = 22;
    private static final Color INK = Color.web("#050A14");
    private static final Color CORE_PERFECT = Color.web("#0A1B2C");
    private static final Color CORE_NORMAL = Color.web("#131E2E");
    private static final Color GOLD = Color.web("#FFE080");
    private static final Color BRASS = Color.web("#D6A03E");
    private static final Color BRASS_DARK = Color.web("#845A20");
    private static final Color CYAN = Color.web("#58E6FF");
    private static final Color ICE = Color.web("#E2FAFF");
    private static final Color STEEL = Color.web("#5A7A9E");

    private static final RadialGradient BRASS_GLOW = light("#FFE49A", "#D6A03E");
    private static final RadialGradient PRISM_GLOW = light("#DAFDFF", "#58E6FF");

    private final Canvas crest = new Canvas(CREST_W, CREST_H);
    private final Text count = new Text();
    final Group badge = new Group(crest, count);
    final Circle glow = new Circle();
    private String loadedFont = "";
    private boolean perfect;
    private double age;

    ParryFeedback() {
        crest.relocate(-CREST_W / 2.0, -CREST_H / 2.0);
        crest.getGraphicsContext2D().setImageSmoothing(false);
        count.setBoundsType(TextBoundsType.VISUAL);
        count.setEffect(new DropShadow(BlurType.ONE_PASS_BOX, INK, 0, 1, 1, 1));
        syncFont();
        badge.setMouseTransparent(true);
        glow.setBlendMode(BlendMode.ADD);
        glow.setMouseTransparent(true);
        glow.setViewOrder(-3);
        clear();
    }

    private void syncFont() {
        String family = ChambyrinthApp.pixelFontFamily;
        if (family == null || family.isBlank()) family = "System";
        if (!family.equals(loadedFont)) {
            loadedFont = family;
            count.setFont(Font.font(family, 12));
        }
    }

    void show(ReflectShield.ContactResult result, double flash, double playerX, double playerY) {
        perfect = result.perfect();
        syncFont();
        paintCrest(perfect);
        count.setFill(Color.web(perfect ? "#FFF8DC" : "#FFE6B2"));
        count.setText(Integer.toString(result.combo()));
        var ink = count.getLayoutBounds();
        count.setTranslateX(Math.round(-ink.getCenterX()));
        count.setTranslateY(Math.round(-ink.getCenterY()));

        glow.setRadius(perfect ? 34 : 23);
        glow.setFill(perfect ? PRISM_GLOW : BRASS_GLOW);
        badge.setVisible(true);
        age = 0;
        update(0, playerX, playerY, flash);
    }

    private void paintCrest(boolean perfect) {
        var g = crest.getGraphicsContext2D();
        g.clearRect(0, 0, CREST_W, CREST_H);
        // 2px-grid pixel emblem: stepped hexagonal parry crest with corner sparkles on perfect.
        if (perfect) {
            // Outer ink silhouette with flared side wings
            WorkshopFramePainter.fillOctagon(g, 2, 0, CREST_W - 2, CREST_H, 6, INK);
            g.setFill(INK);
            g.fillRect(0, 8, CREST_W, 6);
            // Forged-gold outer rim
            WorkshopFramePainter.fillOctagon(g, 4, 2, CREST_W - 4, CREST_H - 2, 4, GOLD);
            g.setFill(CYAN);
            g.fillRect(2, 10, 4, 2);
            g.fillRect(CREST_W - 6, 10, 4, 2);
            // Recessed deep-prism core
            WorkshopFramePainter.fillOctagon(g, 6, 4, CREST_W - 6, CREST_H - 4, 2, CORE_PERFECT);
            // Top prism shine & corner glint
            g.setFill(ICE);
            g.fillRect(10, 2, CREST_W - 20, 2);
            g.setFill(CYAN);
            g.fillRect(8, 4, CREST_W - 16, 2);
            g.setFill(BRASS);
            g.fillRect(10, CREST_H - 4, CREST_W - 20, 2);
        } else {
            // Compact forged-brass octagon emblem on the shared 2px grid for ordinary parry streak
            WorkshopFramePainter.fillOctagon(g, 2, 2, CREST_W - 2, CREST_H - 2, 6, INK);
            WorkshopFramePainter.fillOctagon(g, 4, 4, CREST_W - 4, CREST_H - 4, 4, BRASS);
            WorkshopFramePainter.fillOctagon(g, 6, 6, CREST_W - 6, CREST_H - 6, 2, CORE_NORMAL);
            g.setFill(GOLD);
            g.fillRect(10, 4, CREST_W - 20, 2);
            g.setFill(BRASS_DARK);
            g.fillRect(10, CREST_H - 6, CREST_W - 20, 2);
            g.setFill(STEEL);
            g.fillRect(4, 10, 2, 2);
            g.fillRect(CREST_W - 6, 10, 2, 2);
        }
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
        badge.setOpacity(.94 * Math.clamp((HOLD + FADE - age) / FADE, 0, 1));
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
