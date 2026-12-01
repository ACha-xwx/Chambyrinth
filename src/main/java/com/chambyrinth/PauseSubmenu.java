package com.chambyrinth;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

/** Fixed logical-pixel canvas behind the submenu's native controls. */
class PauseSubmenu extends Pane {
    final GraphicsContext g;
    final String font;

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
        var heading = label(title, 24, "#E2EEF8");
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

    final void guide(String text, int x, int y, int width) {
        place(label(text, 12, "#829EB8"), x, y, width, 20);
    }

    final void focusArrows() {
        addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.isAltDown() || event.isControlDown() || event.isMetaDown()) return;
            KeyCode key = event.getCode();
            if ((key == KeyCode.UP || key == KeyCode.DOWN)
                    && GameUi.moveFocus(this, key == KeyCode.UP)) event.consume();
        });
    }

    static Node partBadge(WeaponMod mod, int size) {
        var badge = WorkshopFramePainter.partBadge(mod == null ? null : Color.web(mod.theme.color), size);
        var holder = new StackPane(badge);
        holder.setMinSize(size, size);
        holder.setPrefSize(size, size);
        holder.setMaxSize(size, size);
        holder.setMouseTransparent(true);
        if (mod != null) {
            var icon = new ImageView(ModArt.icon(mod));
            icon.setFitWidth(32);
            icon.setFitHeight(32);
            icon.setPreserveRatio(true);
            icon.setSmooth(false);
            holder.getChildren().add(icon);
        }
        return holder;
    }
}
