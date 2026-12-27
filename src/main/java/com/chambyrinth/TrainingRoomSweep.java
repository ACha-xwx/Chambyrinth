package com.chambyrinth;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

/** A reveal over the already playable training room. The game loop owns its lifetime. */
final class TrainingRoomSweep {
    static final double DURATION = .26;
    private static final int WIDTH = 1280, HEIGHT = 720, CELL = 64;
    private static final int COLS = WIDTH / CELL, ROWS = Math.ceilDiv(HEIGHT, CELL);
    private static final Color INK = Color.web("#050A14");
    private static final Color ICE = Color.web("#DAFDFF");
    private static final Image[] SOLID = diamonds(INK, true);
    private static final Image[] BLUE = diamonds(Color.web("#30A1F1"), false);
    private static final Image[] CYAN = diamonds(Color.web("#58E6FF"), false);

    final Canvas view = new Canvas(WIDTH, HEIGHT);
    private final boolean glints;
    private double time;

    TrainingRoomSweep(double flashStrength) {
        glints = flashStrength >= .5;
        view.setMouseTransparent(true);
        view.setFocusTraversable(false);
        var g = view.getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.setFill(INK);
        g.fillRect(0, 0, WIDTH, HEIGHT);
    }

    boolean advance(double dt) {
        if (time >= DURATION) return true;
        if (!(dt > 0)) return false;
        time += dt;
        var g = view.getGraphicsContext2D();
        g.clearRect(0, 0, WIDTH, HEIGHT);
        if (time >= DURATION) return true;

        // The largest diamonds overlap their neighbours. Paint the rims last so no tip gets cut off.
        drawLayer(g, time / DURATION, false);
        drawLayer(g, time / DURATION, true);
        return false;
    }

    private void drawLayer(GraphicsContext g, double u, boolean outlines) {
        if (!outlines) g.setFill(INK);
        for (int gy = 0; gy < ROWS; gy++) {
            double bend = Math.abs((double) gy / ROWS - .5) * .22;
            for (int gx = 0; gx < COLS; gx++) {
                double delay = (double) gx / COLS * .78 + bend;
                double remain = 1 - Math.clamp((u * 1.65 - delay) / .45, 0, 1);
                if (remain == 1) {
                    // The rest of this row is still sealed, including the partial bottom row.
                    if (!outlines) g.fillRect(gx * CELL, gy * CELL, WIDTH - gx * CELL, CELL);
                    break;
                }
                int radius = 2 * (int) Math.round(easeInOutCubic(remain) * CELL / 2);
                if (radius > 0) drawCell(g, gx, gy, radius, outlines);
            }
        }
    }

    private void drawCell(GraphicsContext g, int gx, int gy, int radius, boolean outlines) {
        int x = gx * CELL + CELL / 2, y = gy * CELL + CELL / 2;
        var tiles = !outlines ? SOLID : (gx + gy) % 2 == 0 ? BLUE : CYAN;
        g.drawImage(tiles[radius / 2], x - radius, y - radius, 2 * radius, 2 * radius);
        if (outlines && glints && radius >= 6 && radius <= 18 && (gx + 3 * gy) % 5 == 0) {
            WorkshopFramePainter.drawDiamond(g, x - radius + 1, y + 1, ICE);
        }
    }

    private static double easeInOutCubic(double t) {
        double s = Math.min(t, 1 - t);
        double eased = 4 * s * s * s;
        return t < .5 ? eased : 1 - eased;
    }

    /** Pre-render at half resolution. Each texel covers a 2×2 screen pixel block. */
    private static Image[] diamonds(Color color, boolean solid) {
        var tiles = new Image[CELL / 2 + 1];
        for (int r = 2; r <= CELL; r += 2) {
            var tile = new WritableImage(r, r);
            var pixels = tile.getPixelWriter();
            for (int y = 0; y < r; y++) {
                for (int x = 0; x < r; x++) {
                    int distance = Math.abs(2 * x + 1 - r) + Math.abs(2 * y + 1 - r);
                    if (distance <= r && (solid || distance > r - 4)) pixels.setColor(x, y, color);
                }
            }
            tiles[r / 2] = tile;
        }
        return tiles;
    }
}
