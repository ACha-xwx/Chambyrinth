package com.chambyrinth;

import javafx.geometry.Rectangle2D;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

/** Sixteen clockwise poses of one native-size weapon, with its pivot at the center of each cell. */
final class ThrownAxeSprite extends ImageView {
    private static final int SIZE = 20;
    private static final int FRAMES = 16;
    private static final double PERIOD = .5;
    private static final Image SHEET = new Image(ThrownAxeSprite.class
            .getResourceAsStream("/art/enemies/Orc2/thrown_axe.png"));
    private double elapsed;

    ThrownAxeSprite() {
        super(SHEET);
        setSmooth(false);
        setX(-SIZE / 2.0);
        setY(-SIZE / 2.0);
        advance(0);
    }

    void advance(double dt) {
        elapsed = (elapsed + dt) % PERIOD;
        int frame = (int)(elapsed * FRAMES / PERIOD);
        setViewport(new Rectangle2D(frame * SIZE, 0, SIZE, SIZE));
    }
}
