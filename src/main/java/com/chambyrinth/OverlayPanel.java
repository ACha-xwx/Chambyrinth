package com.chambyrinth;

import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.List;

/** A title, a content-sized archive and one or more actions on the pause frame. */
final class OverlayPanel extends VBox {
    private static final int WIDTH = 464, ARCHIVE_TOP = 60, INSET = 44;
    private static final int TEXT_WIDTH = WIDTH - 2 * (INSET + 16);
    private final String font;
    private final List<Integer> rules = new ArrayList<>();
    final Label heading;
    private int y = ARCHIVE_TOP + 10;

    OverlayPanel(String title, String font) {
        this.font = font;
        heading = label(title, 24, "#E2EEF8");
        place(heading, PauseFramePainter.TITLE_CENTER_Y - 16, TEXT_WIDTH, 32);
        addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.isAltDown() || event.isControlDown() || event.isMetaDown()) return;
            KeyCode key = event.getCode();
            if ((key == KeyCode.UP || key == KeyCode.DOWN)
                    && GameUi.moveFocus(this, key == KeyCode.UP)) event.consume();
        });
    }

    Label line(String text, int size, String color) {
        var row = label(text, size, color);
        row.setWrapText(true);
        row.setLineSpacing(6);
        addRow(row, textHeight(row, text));
        return row;
    }

    // Reserve enough height for every choice so focus changes never move the buttons.
    void partPreview(List<PauseButton> choices) {
        if (choices.isEmpty()) return;
        var preview = label(choices.getFirst().getAccessibleHelp(), 14, "#E2EEF8");
        preview.setWrapText(true);
        preview.setLineSpacing(3);
        int height = 0;
        for (var button : choices) {
            String text = button.getAccessibleHelp();
            height = Math.max(height, textHeight(preview, text));
            button.focusedProperty().addListener((o, old, focused) -> {
                if (focused) preview.setText(text);
            });
            button.hoverProperty().addListener((o, old, hovered) -> {
                if (hovered) preview.setText(text);
            });
        }
        addRow(preview, height);
    }

    private int textHeight(Label row, String text) {
        var measure = new Text(text);
        measure.setFont(row.getFont());
        measure.setLineSpacing(row.getLineSpacing());
        measure.setWrappingWidth(TEXT_WIDTH - 4);
        return evenCeil(measure.getLayoutBounds().getHeight()) + 6;
    }

    private void addRow(Label row, int height) {
        place(row, y, TEXT_WIDTH, height);
        y += height;
    }

    void separator() {
        rules.add(y + 8);
        y += 18;
    }

    void passives(List<String> names) {
        if (names.isEmpty()) return;
        separator();
        var chips = PauseMenu.passiveChips(names, Font.font(font, 12));
        int height = evenCeil(chips.prefHeight(TEXT_WIDTH));
        place(chips, y + 6, TEXT_WIDTH, height);
        y += height + 12;
    }

    void finish(List<PauseButton> buttons) {
        int archiveBottom = y + 10;
        y = archiveBottom + 18;
        for (var button : buttons) {
            int height = (int) button.getPrefHeight();
            place(button, y, (int) button.getPrefWidth(), height);
            y += height + 10;
        }
        int height = (y + 32) & ~3;
        setPrefSize(WIDTH, height);
        setMinSize(USE_PREF_SIZE, USE_PREF_SIZE);
        setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);

        var frame = new Canvas(WIDTH, height);
        frame.setManaged(false);
        frame.setMouseTransparent(true);
        frame.setViewOrder(1);
        var g = frame.getGraphicsContext2D();
        int titleHalfWidth = Math.max(106, 12 * heading.getText().length() + 40);
        PauseFramePainter.draw(g, WIDTH, height, titleHalfWidth);
        PauseFramePainter.drawRecessedBox(g, INSET, ARCHIVE_TOP, WIDTH - 2 * INSET, archiveBottom - ARCHIVE_TOP);
        for (int ruleY : rules) PauseFramePainter.drawRule(g, INSET + 16, ruleY, TEXT_WIDTH);
        getChildren().add(frame);
    }

    private Label label(String text, int size, String color) {
        var label = new Label(text);
        label.setFont(Font.font(font, size));
        label.setTextFill(Color.web(color));
        label.setAlignment(Pos.CENTER);
        label.setTextAlignment(TextAlignment.CENTER);
        label.setMouseTransparent(true);
        label.setStyle("-fx-effect: dropshadow(one-pass-box, #050a14, 0, 1, 2, 2);");
        return label;
    }

    private void place(Region node, int top, int width, int height) {
        node.setManaged(false);
        node.resizeRelocate((WIDTH - width) / 2, top, width, height);
        getChildren().add(node);
    }

    private static int evenCeil(double value) {
        return 2 * (int) Math.ceil(value / 2);
    }
}
