package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import javafx.geometry.Rectangle2D;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.util.Random;
import java.util.function.BiPredicate;

/** One resident's action clock, foot position and sprite. Updated only during play. */
final class RoomResident {
    private enum Action { IDLE, WALK, WORK }

    private final Entity entity;
    private final ImageView view;
    private final PixelArt art;
    private final Random random;
    private final Rectangle2D walkingArea;
    private double x, y, targetX, targetY;
    private double elapsed, duration;
    private Action action = Action.IDLE;
    private int direction;

    RoomResident(Entity entity, ImageView view, PixelArt art, Random random,
                 double x, double y, Rectangle2D walkingArea) {
        this.entity = entity;
        this.view = view;
        this.art = art;
        this.random = random;
        this.x = x;
        this.y = y;
        this.walkingArea = walkingArea;
        duration = 0.8;
        render();
    }

    void update(double dt, BiPredicate<Double, Double> occupied) {
        if (elapsed >= duration) chooseAction();
        elapsed += dt;
        if (action == Action.WALK) {
            double dx = targetX - x, dy = targetY - y;
            double distance = Math.hypot(dx, dy);
            double step = Math.min(distance, 24 * dt);
            if (distance > 0) {
                double nextX = x + dx * step / distance, nextY = y + dy * step / distance;
                if (occupied.test(nextX, nextY)) {
                    idle();
                } else {
                    x = nextX;
                    y = nextY;
                    if (step == distance) idle();
                }
            } else idle();
        }
        render();
    }

    private void chooseAction() {
        idle();
        if (walkingArea == null) {
            if (random.nextInt(4) != 0) {
                action = Action.WORK;
                duration = 33 * 0.15; // 5 full rows and 3 frames in Characters.tmx.
            }
        } else if (random.nextInt(4) != 0) {
            targetX = walkingArea.getMinX() + random.nextDouble() * walkingArea.getWidth();
            targetY = walkingArea.getMinY() + random.nextDouble() * walkingArea.getHeight();
            double dx = targetX - x, dy = targetY - y;
            direction = Math.abs(dx) > Math.abs(dy) ? (dx < 0 ? 1 : 2) : (dy < 0 ? 3 : 0);
            action = Action.WALK;
            duration = Double.POSITIVE_INFINITY;
        } else direction = random.nextInt(4);
    }

    boolean blocks(double playerX, double playerY) {
        return Math.abs(x - playerX) < 20 && Math.abs(y - playerY) < 18;
    }

    private void idle() {
        action = Action.IDLE;
        elapsed = 0;
        duration = 0.8 + random.nextDouble() * 2;
    }

    private void render() {
        view.setSmooth(false);
        if (walkingArea != null) {
            // Same portrait as the prologue, with a two-beat walk and a fixed foot anchor.
            boolean walking = action == Action.WALK;
            int bob = walking ? (int)(elapsed / .14) % 2 : 0;
            view.setImage(art.aHe);
            view.setFitWidth(32);
            view.setFitHeight(40);
            if (direction == 1 || direction == 2) view.setScaleX(direction == 1 ? -1 : 1);
            view.setTranslateY(-bob);
            entity.setPosition(Math.round(x - 16), Math.round(y - 36));
        } else {
            Image sheet = action == Action.WORK ? art.masterWork : art.masterIdle;
            int columns = (int) sheet.getWidth() / 64;
            int frame = (int) (elapsed / .15);
            if (action == Action.WORK) frame = Math.min(frame, 32);
            int row = action == Action.WORK ? frame / columns : 0;
            view.setImage(sheet);
            view.setViewport(new Rectangle2D(frame % columns * 64, row * 80, 64, 80));
            view.setFitWidth(80);
            view.setFitHeight(100);
            entity.setPosition(Math.round(x - 40), Math.round(y - 84));
        }
        entity.setZIndex(20000 + (int) Math.round(y));
    }
}
