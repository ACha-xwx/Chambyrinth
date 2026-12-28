package com.chambyrinth;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.CheckBox;
import javafx.scene.control.skin.CheckBoxSkin;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

/** Pixel switch face on the native checkbox's keyboard and action behavior. */
final class PauseToggle extends CheckBoxSkin {
    private static final Color INK = Color.web("#050A14"), CYAN = Color.web("#58E6FF");
    private final Canvas art;
    private final Font caption;

    static void style(CheckBox check, String font, int width, int height) {
        GameUi.bindActionSound(check);
        check.setFont(Font.font(font, 14));
        check.setAlignment(Pos.CENTER_LEFT);
        check.setStyle("-fx-background-color: transparent; -fx-border-width: 0;"
                + "-fx-focus-color: transparent; -fx-faint-focus-color: transparent; -fx-graphic-text-gap: 0;");
        check.setSkin(new PauseToggle(check, font, width, height));
        check.addEventHandler(MouseEvent.MOUSE_ENTERED, event -> {
            if (!check.isDisabled()) check.requestFocus();
        });
    }

    private PauseToggle(CheckBox check, String font, int width, int height) {
        super(check);
        caption = Font.font(font, 12);
        art = new Canvas(width, height);
        art.setManaged(false);
        art.setMouseTransparent(true);
        getChildren().stream().filter(node -> node.getStyleClass().contains("box")).findFirst().ifPresent(node -> {
            var box = (Region) node;
            box.setOpacity(0);
            box.setMinSize(0, 0);
            box.setPrefSize(0, 0);
            box.setMaxSize(0, 0);
            box.setPadding(Insets.EMPTY);
        });
        getChildren().addFirst(art);
        check.focusedProperty().addListener(observable -> paint());
        check.selectedProperty().addListener(observable -> paint());
        check.armedProperty().addListener(observable -> paint());
        paint();
    }

    private void paint() {
        var check = getSkinnable();
        boolean focused = check.isFocused(), on = check.isSelected();
        check.setPadding(new Insets(0, 68, 0, focused ? 28 : 12));
        int width = (int) art.getWidth(), height = (int) art.getHeight();
        var g = art.getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.clearRect(0, 0, width, height);
        WorkshopFramePainter.fillOctagon(g, 0, 0, width, height, 6, INK);
        WorkshopFramePainter.fillOctagon(g, 2, 2, width - 2, height - 2, 4,
                focused ? CYAN : Color.web(on ? "#47798E" : "#2B455F"));
        WorkshopFramePainter.fillOctagon(g, 4, 4, width - 4, height - 4, 2,
                Color.web(focused || on ? "#152B3A" : "#101D2B"));
        check.setTextFill(Color.web(on || focused ? "#E5F7FF" : "#B1C8DF"));
        int y = (height / 2 - 10) & ~1;
        int x = width - 62;
        g.setFill(INK);
        g.fillRect(x, y, 54, 22);
        g.setFill(on ? CYAN : Color.web("#304F71"));
        g.fillRect(x + 2, y + 2, 50, 18);
        g.setFill(Color.web(on ? "#17485D" : "#0C1A27"));
        g.fillRect(x + 4, y + 4, 46, 14);
        g.setFill(Color.web(on ? "#DCF9FF" : "#7597B9"));
        g.fillRect(x + (on ? 36 : 6), y + 6, 12, 10);
        g.setFont(caption);
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.fillText(on ? "开" : "关", x + (on ? 16 : 36), y + 11);
        if (focused) PauseButton.drawCursor(g, 8, (height / 2 - 6) & ~1, CYAN, Color.web("#2594B8"));
    }
}
