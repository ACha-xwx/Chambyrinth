package com.chambyrinth;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

/** Covers the old floor before replacing it and reveals the new floor on arrival. */
final class FloorTransfer {
    private static final double CLOSE = .32;
    private static final double HOLD = .24;
    private static final double OPEN = .36;
    private static final int BAND_HEIGHT = 12;
    private static final Color SHADE = Color.web("#0b1818");
    private static final Color EDGE = Color.web("#518f83");
    private static final Color LIGHT = Color.web("#9be0ca");

    final Canvas view;
    private final String destination;
    private final Font font;
    private Runnable arrive;
    private double time;

    FloorTransfer(double width, double height, String fontFamily, String destination, Runnable arrive) {
        view = new Canvas(width, height);
        view.setFocusTraversable(true);
        this.destination = destination;
        font = Font.font(fontFamily, 26);
        this.arrive = arrive;
    }

    boolean advance(double dt) {
        time += dt;
        if (time >= CLOSE && arrive != null) {
            draw(1, 1);
            var load = arrive;
            arrive = null;
            load.run();
            return false;
        }
        double openTime = time - CLOSE - HOLD;
        if (openTime >= OPEN) return true;
        double coverage = ease(time / CLOSE) * (1 - ease(openTime / OPEN));
        draw(coverage, ease((coverage - .9) / .1));
        return false;
    }

    private static double ease(double value) {
        double t = Math.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private void draw(double coverage, double labelOpacity) {
        double width = view.getWidth(), height = view.getHeight();
        var g = view.getGraphicsContext2D();
        g.clearRect(0, 0, width, height);
        for (int y = 0; y < height; y += BAND_HEIGHT) {
            double offset = (double)y / height;
            double stagger = (offset - .5) * 104 * Math.sin(coverage * Math.PI);
            double left = Math.clamp(Math.floor(width * coverage / 2 + stagger), 0, width / 2);
            double right = Math.clamp(Math.floor(width * coverage / 2 - stagger), 0, width / 2);
            g.setFill(SHADE);
            g.fillRect(0, y, left, BAND_HEIGHT);
            g.fillRect(width - right, y, right, BAND_HEIGHT);
            if (coverage > 0 && coverage < .995) {
                g.setFill(EDGE);
                if (left >= 4) g.fillRect(left - 4, y, 4, BAND_HEIGHT);
                if (right >= 4) g.fillRect(width - right, y, 4, BAND_HEIGHT);
                g.setFill(LIGHT);
                if (left >= 2) g.fillRect(left - 2, y, 2, BAND_HEIGHT);
                if (right >= 2) g.fillRect(width - right, y, 2, BAND_HEIGHT);
            }
        }
        if (labelOpacity <= 0) return;
        g.setGlobalAlpha(labelOpacity);
        g.setFill(LIGHT);
        g.setFont(font);
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.fillText(destination, width / 2, height / 2);
        g.setFill(EDGE);
        g.fillRect(width / 2 - 28, height / 2 + 26, 56, 2);
        g.setGlobalAlpha(1);
    }
}
