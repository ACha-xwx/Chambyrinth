package com.chambyrinth;

import javafx.animation.AnimationTimer;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.stage.Window;

import java.util.function.BooleanSupplier;

/** Fixed logical-pixel canvas behind the submenu's native controls. */
class PauseSubmenu extends Pane {
    final GraphicsContext g;
    final String font;
    final Label heading;

    PauseSubmenu(int width, int height, int titleHalfWidth, String title, String font) {
        this.font = font;
        setPrefSize(width, height);
        setMinSize(USE_PREF_SIZE, USE_PREF_SIZE);
        setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
        var frame = new Canvas(width, height);
        frame.setMouseTransparent(true);
        g = frame.getGraphicsContext2D();
        PauseFramePainter.draw(g, width, height, titleHalfWidth);
        getChildren().add(frame);
        heading = label(title, 24, "#E2EEF8");
        heading.setAlignment(Pos.CENTER);
        place(heading, width / 2 - titleHalfWidth + 34, PauseFramePainter.TITLE_CENTER_Y - 16,
                2 * (titleHalfWidth - 34), 32);
    }

    final void place(Node node, int x, int y, int width, int height) {
        node.setManaged(false);
        node.resizeRelocate(x, y, width, height);
        getChildren().add(node);
    }

    final Label label(String text, int size, String color) {
        var label = new Label(text);
        label.setFont(Font.font(font, size));
        label.setTextFill(Color.web(color));
        label.setEffect(new DropShadow(BlurType.ONE_PASS_BOX, Color.web("#050A14"), 0, 0, 2, 2));
        label.setMouseTransparent(true);
        return label;
    }

    final void recess(int x, int y, int width, int height) {
        PauseFramePainter.drawRecessedBox(g, x, y, width, height);
    }

    final void section(String title, int x, int y, int width, String color) {
        Label heading = label(title, 14, color);
        var measure = new Text(title);
        measure.setFont(heading.getFont());
        int textWidth = 2 * (int) Math.ceil(measure.getLayoutBounds().getWidth() / 2) + 2;
        PauseFramePainter.drawSection(g, x, y, width, textWidth + 24, Color.web(color));
        place(heading, x + 16, y, textWidth, 20);
    }

    final void verticalRule(int x, int top, int bottom) {
        PauseFramePainter.drawVerticalRule(g, x, top, bottom);
    }

    final void rule(int x, int y, int width) {
        PauseFramePainter.drawRule(g, x, y, width);
    }

    final Label guide(String text, int x, int y, int width) {
        var keys = label(text, 14, "#ADC5DA");
        place(keys, x, y, width, 20);
        GameUi.keyboardHint(this, keys);
        return keys;
    }

    final void focusArrows() {
        focusArrows(false);
    }

    final void focusArrows(boolean horizontal) {
        addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.isConsumed() || event.isAltDown() || event.isControlDown() || event.isMetaDown()) return;
            KeyCode key = event.getCode();
            boolean back = key == KeyCode.UP || (horizontal && key == KeyCode.LEFT);
            boolean forward = key == KeyCode.DOWN || (horizontal && key == KeyCode.RIGHT);
            if ((back || forward) && GameUi.moveFocus(this, back)) event.consume();
        });
    }

    /** Starts an AnimationTimer strictly while this node is attached to a live, showing Window (prevents headless leaks). */
    static void bindAnimation(Node host, AnimationTimer timer, BooleanSupplier shouldRun,
                              Runnable onStart, Runnable onStop) {
        Runnable sync = () -> {
            var scene = host.getScene();
            var window = scene == null ? null : scene.getWindow();
            if (window != null && window.isShowing() && shouldRun.getAsBoolean()) {
                if (onStart != null) onStart.run();
                timer.start();
            } else {
                timer.stop();
                if (onStop != null) onStop.run();
            }
        };
        ChangeListener<Boolean> showingListener = (obs, was, now) -> sync.run();
        ChangeListener<Window> windowListener = (obs, oldWin, newWin) -> {
            if (oldWin != null) oldWin.showingProperty().removeListener(showingListener);
            if (newWin != null) newWin.showingProperty().addListener(showingListener);
            sync.run();
        };
        host.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (oldScene != null) {
                oldScene.windowProperty().removeListener(windowListener);
                var oldWin = oldScene.getWindow();
                if (oldWin != null) oldWin.showingProperty().removeListener(showingListener);
            }
            if (newScene != null) {
                newScene.windowProperty().addListener(windowListener);
                var newWin = newScene.getWindow();
                if (newWin != null) newWin.showingProperty().addListener(showingListener);
            }
            sync.run();
        });
    }

    static double sanitizeClock(double seconds) {
        return Double.isFinite(seconds) ? Math.max(0.0, seconds) : 0.0;
    }

    static double visualFactor(VisualOptions options, VisualOptions.Channel channel) {
        return options == null ? 1.0 : options.get(channel);
    }

    static Node partBadge(WeaponMod mod, int size) {
        var badge = WorkshopFramePainter.partBadge(mod == null ? null : Color.web(mod.theme.color), size);
        if (mod != null) {
            var gc = badge.getGraphicsContext2D();
            gc.setImageSmoothing(false);
            int iconSize = size - 12 >= 32 ? 32 : 16;
            int inset = (size - iconSize) / 2;
            gc.drawImage(ModArt.icon(mod), inset, inset, iconSize, iconSize);
        }
        return badge;
    }
}
