package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

/** Spinning azure crescent moon-blade hurled by the ranged Twin-Heart Elite. */
final class CrescentBlade {
    static final double SPEED = 265;
    static final double REFLECTED_SPEED = 320;
    static final double MAX_LIFE = 1.6;

    final int damage;
    Point2D position;
    private Point2D velocity;
    double life = MAX_LIFE;
    boolean reflected;

    CrescentBlade(Point2D start, Point2D direction, int damage) {
        this.position = start;
        Point2D dir = direction.magnitude() > 1e-9 ? direction.normalize() : new Point2D(1, 0);
        this.velocity = dir.multiply(SPEED);
        this.damage = damage;
    }

    Point2D step(double dt) {
        life -= dt;
        return velocity.multiply(dt);
    }

    void reflect(Point2D direction) {
        reflected = true;
        life = 1.2;
        Point2D dir = direction.magnitude() > 1e-9 ? direction.normalize() : velocity.multiply(-1).normalize();
        velocity = dir.multiply(REFLECTED_SPEED);
    }

    /** Sixteen clockwise spinning frames of the glowing azure crescent moon-blade. */
    static final class Sprite extends ImageView {
        private static final int SIZE = 24;
        private static final int FRAMES = 16;
        private static final double PERIOD = .34;
        private static final Image SHEET = new Image(Sprite.class
                .getResourceAsStream("/art/enemies/Twin1/thrown_crescent.png"));
        private double elapsed;

        Sprite() {
            super(SHEET);
            setSmooth(false);
            setX(-SIZE / 2.0);
            setY(-SIZE / 2.0);
            setMouseTransparent(true);
            advance(0);
        }

        void advance(double dt) {
            elapsed = (elapsed + dt) % PERIOD;
            int frame = (int) (elapsed * FRAMES / PERIOD);
            setViewport(new Rectangle2D(frame * SIZE, 0, SIZE, SIZE));
        }
    }
}
