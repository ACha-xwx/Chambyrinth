package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.util.Random;
import java.util.function.BiPredicate;
import java.util.function.Supplier;

/** One resident's action clock, foot position and sprite. Updated only during play. */
final class RoomResident {
    enum Phase { IDLE, FADE_IN, HOLD, FADE_OUT, COOLDOWN }

    static final class BubbleClock {
        private Phase phase = Phase.IDLE;
        private double elapsed;
        private boolean entering = true;

        Phase phase() { return phase; }

        double opacity() {
            return switch (phase) {
                case FADE_IN -> elapsed / .25;
                case HOLD -> 1;
                case FADE_OUT -> 1 - elapsed / .45;
                default -> 0;
            };
        }

        void tick(double dt, double distance) {
            if (!Double.isFinite(dt) || dt <= 0) return;
            if (phase == Phase.IDLE && !entering && distance > 115) return;
            elapsed += dt;
            while (true) {
                double duration = switch (phase) {
                    case IDLE -> distance <= 115 ? 0 : .8;
                    case FADE_IN -> .25;
                    case HOLD -> 3.6;
                    case FADE_OUT -> .45;
                    case COOLDOWN -> 9;
                };
                if (elapsed + 1e-9 < duration) return;
                elapsed = Math.max(0, elapsed - duration);
                phase = switch (phase) {
                    case IDLE -> Phase.FADE_IN;
                    case FADE_IN -> Phase.HOLD;
                    case HOLD -> Phase.FADE_OUT;
                    case FADE_OUT -> Phase.COOLDOWN;
                    case COOLDOWN -> Phase.IDLE;
                };
                entering = false;
                if (phase == Phase.IDLE) {
                    elapsed = 0;
                    return;
                }
            }
        }
    }

    private final BubbleClock clock = new BubbleClock();
    private Entity bubble;
    private Supplier<String> line;
    private final Text speech = new Text();
    private final Rectangle frame = new Rectangle();

    void attachBubble(StageBuilder stage, Supplier<String> line) {
        this.line = line;
        speech.setFont(Font.font(ChambyrinthApp.pixelFontFamily, 11));
        speech.setFill(Color.web("#FFF1CD"));
        speech.setY(-10);
        frame.setFill(Color.web("#0B1626EB"));
        frame.setStroke(Color.web("#5A7FA6"));
        frame.setY(-23.5);
        frame.setHeight(20);
        var tail = new Rectangle(-2, -3, 4, 2);
        var tip = new Rectangle(-1, -1, 2, 1);
        tail.setFill(frame.getStroke());
        tip.setFill(frame.getStroke());
        var group = new Group(frame, tail, tip, speech);
        group.setMouseTransparent(true);
        group.setFocusTraversable(false);
        bubble = stage.addWorldNode(group, null, x, y, false);
        bubble.setZIndex(39500);
        bubble.setVisible(false);
    }

    void updateBubble(double dt, double playerX, double playerY) {
        if (bubble == null) return;
        var before = clock.phase();
        clock.tick(dt, Math.hypot(x - playerX, y - playerY));
        if (before == Phase.IDLE && clock.phase() != Phase.IDLE) {
            speech.setText(line.get());
            double half = Math.ceil(speech.getLayoutBounds().getWidth() / 2);
            speech.setX(-half);
            frame.setX(-half - 6.5);
            frame.setWidth(2 * half + 13);
        }
        bubble.setPosition(x, y - (walkingArea == null ? 58 : 46));
        bubble.setVisible(clock.opacity() > 0);
        bubble.getViewComponent().setOpacity(clock.opacity());
    }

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
        if (!Double.isFinite(dt) || dt <= 0) return;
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
        return walkingArea != null
                ? Math.abs(x - playerX) < 12 && Math.abs(y - playerY) < 10
                : Math.abs(x - playerX) < 20 && Math.abs(y - playerY) < 18;
    }

    private void idle() {
        action = Action.IDLE;
        elapsed = 0;
        duration = 0.8 + random.nextDouble() * 2;
    }

    private void render() {
        view.setSmooth(false);
        if (walkingArea != null) {
            // 4-direction animated sprite sheet matching boatwoman.png: row 0=DOWN, 1=LEFT, 2=RIGHT, 3=UP.
            boolean walking = action == Action.WALK;
            int col = walking ? (int) (elapsed / 0.16) % 4 : 0;
            view.setImage(art.aHeSheet);
            view.setViewport(new Rectangle2D(col * 32, direction * 40, 32, 40));
            view.setFitWidth(32);
            view.setFitHeight(40);
            view.setScaleX(1);
            view.setTranslateY(0);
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
