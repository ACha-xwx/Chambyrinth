package cn.zheguang.demo;

import javafx.scene.canvas.Canvas;
import javafx.scene.image.Image;

/** A two-sided proximity door. The lintel and jambs stay in place as the leaf swings. */
final class IndoorDoor {
    static final int SIZE = 32;
    private final int centerX, y;
    final Canvas sprite = new Canvas(SIZE, SIZE);
    private final Image sheet;
    private final int atlasX, rowStride;
    private double progress;

    IndoorDoor(int left, int y, Image sheet, boolean workshop) {
        this.centerX = left + SIZE / 2;
        this.y = y;
        this.sheet = sheet;
        atlasX = workshop ? 0 : 32;
        rowStride = workshop ? 96 : 32;
        sprite.getGraphicsContext2D().setImageSmoothing(false);
        drawFrame(0);
    }

    void update(double dt, double feetX, double feetY) {
        boolean near = Math.abs(feetX - centerX) <= 36 && Math.abs(feetY - y) <= 44;
        int previous = (int) progress;
        progress = Math.clamp(progress + (near ? dt : -dt) / 0.09, 0, 3);
        int frame = (int) progress;
        if (frame != previous) drawFrame(frame);
    }

    private void drawFrame(int frame) {
        var g = sprite.getGraphicsContext2D();
        g.clearRect(0, 0, SIZE, SIZE);
        g.drawImage(sheet, atlasX, frame * rowStride, SIZE, SIZE, 0, 0, SIZE, SIZE);
    }

    SolidBounds closedBounds() {
        return progress < 2 ? new SolidBounds(centerX - SIZE / 2, y - 2, SIZE, 4) : null;
    }

    boolean blocks(double feetX, double feetY) {
        return progress < 2 && Math.abs(feetX - centerX) < SIZE / 2 + 12 && Math.abs(feetY - y) < 14;
    }
}
