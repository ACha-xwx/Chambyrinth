package com.chambyrinth;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

import java.util.List;

/** Fixed-width pixel frame with a separate, keyboard-accessible control layer. */
final class PauseMenu extends StackPane {
    static final int CONTENT_WIDTH = 344;
    static final int HALF_WIDTH = 166;
    private static final int WIDTH = 448;
    private static final int CONTENT_X = (WIDTH - CONTENT_WIDTH) / 2;
    private static final int ARCHIVE_Y = 60;
    private static final int CHIP_WIDTH = CONTENT_WIDTH - 40;
    private static final Color BRASS = Color.web("#D6A03E");
    private static final Color CYAN = Color.web("#58E6FF");

    enum Kind {
        NORMAL("暂停", "↑↓←→ 选择 · ENTER 确认 · ESC 继续", 462),
        TRAINING("练习暂停", "↑↓ 选择 · ENTER 确认 · ESC 继续", 336),
        CONFIRM("结束本局", "ESC 取消并返回", 266);

        final String title, guide;
        final int height;

        Kind(String title, String guide, int height) {
            this.title = title;
            this.guide = guide;
            this.height = height;
        }
    }

    private final Kind kind;
    private final List<PauseButton> buttons;
    private int lastDanger;

    PauseMenu(double width, double height, String fontFamily, Kind kind, String context,
              long seed, List<String> passives, List<PauseButton> buttons) {
        this.kind = kind;
        this.buttons = List.copyOf(buttons);
        setId("pause-menu");
        setPrefSize(width, height);
        setBackground(Background.fill(Color.rgb(5, 10, 20, .74)));
        setPickOnBounds(true);

        var small = new Font(fontFamily, 12);
        var body = new Font(fontFamily, 14);
        var chips = passives.isEmpty() ? null : passiveChips(passives, small);
        int chipHeight = chips == null ? 0 : evenCeil(chips.prefHeight(CHIP_WIDTH));
        int extra = chips == null ? 0 : 18 + chipHeight;
        int panelHeight = kind.height + extra;
        var panel = new Pane();
        panel.setId("pause-menu-panel");
        panel.setPrefSize(WIDTH, panelHeight);
        panel.setMinSize(USE_PREF_SIZE, USE_PREF_SIZE);
        panel.setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);

        var frame = new Canvas(WIDTH, panelHeight);
        var g = frame.getGraphicsContext2D();
        PauseFramePainter.draw(g, WIDTH, panelHeight);
        panel.getChildren().add(frame);
        place(panel, text(kind.title, new Font(fontFamily, 24), "#E2EEF8"),
                CONTENT_X, PauseFramePainter.TITLE_CENTER_Y - 16, CONTENT_WIDTH, 32);

        int archiveHeight = kind == Kind.NORMAL ? 56 + extra : 36;
        PauseFramePainter.drawRecessedBox(g, CONTENT_X, ARCHIVE_Y, CONTENT_WIDTH, archiveHeight);
        int archiveCenter = ARCHIVE_Y + archiveHeight / 2;
        if (kind == Kind.NORMAL) {
            var floor = text(context, body, "#E2EEF8");
            int floorHalf = evenCeil(textWidth(context, body) / 2);
            WorkshopFramePainter.drawDiamond(g, WIDTH / 2 - floorHalf - 10, ARCHIVE_Y + 18, BRASS);
            WorkshopFramePainter.drawDiamond(g, WIDTH / 2 + floorHalf + 10, ARCHIVE_Y + 18, BRASS);
            place(panel, floor, CONTENT_X, ARCHIVE_Y + 8, CONTENT_WIDTH, 20);
            place(panel, text("种子  " + seed, small, "#829EB8"), CONTENT_X, ARCHIVE_Y + 28, CONTENT_WIDTH, 20);
            if (chips != null) {
                rect(g, CONTENT_X + 20, ARCHIVE_Y + 54, CHIP_WIDTH, 2, Color.web("#243C54"));
                place(panel, chips, CONTENT_X + 20, ARCHIVE_Y + 62, CHIP_WIDTH, chipHeight);
            }
        } else {
            place(panel, text(context, body, kind == Kind.CONFIRM ? "#EABFCB" : "#ADC5DA"),
                    CONTENT_X + 10, archiveCenter - 12, CONTENT_WIDTH - 20, 24);
        }

        if (kind == Kind.NORMAL) {
            placeButton(panel, 0, CONTENT_X, 130 + extra);
            placeButton(panel, 1, CONTENT_X, 186 + extra);
            placeButton(panel, 2, CONTENT_X, 240 + extra);
            placeButton(panel, 3, CONTENT_X, 294 + extra);
            drawDivider(g, 352 + extra);
            placeButton(panel, 4, CONTENT_X, 362 + extra);
            placeButton(panel, 5, CONTENT_X + HALF_WIDTH + 12, 362 + extra);
        } else if (kind == Kind.TRAINING) {
            placeButton(panel, 0, CONTENT_X, 108);
            placeButton(panel, 1, CONTENT_X, 164);
            drawDivider(g, 228);
            placeButton(panel, 2, CONTENT_X, 238);
        } else {
            placeButton(panel, 0, CONTENT_X, 108);
            placeButton(panel, 1, CONTENT_X, 164);
        }
        place(panel, text(kind.guide, small, "#708CAA"), CONTENT_X, panelHeight - 48, CONTENT_WIDTH, 24);

        getChildren().add(panel);
        addEventFilter(KeyEvent.KEY_PRESSED, this::navigateArrows);
        GameUi.navigation(this);
    }

    private void placeButton(Pane panel, int index, int x, int y) {
        var button = buttons.get(index);
        place(panel, button, x, y, button.getPrefWidth(), button.getPrefHeight());
        if (kind == Kind.NORMAL && index >= 4) {
            button.focusedProperty().addListener((observable, wasFocused, focused) -> {
                if (focused) lastDanger = index - 4;
            });
        }
    }

    private void navigateArrows(KeyEvent event) {
        if (event.isAltDown() || event.isControlDown() || event.isMetaDown()) return;
        int current = buttons.indexOf(getScene().getFocusOwner());
        if (current < 0) return;
        int lastRow = kind == Kind.NORMAL ? 4 : buttons.size() - 1;
        int row = Math.min(current, lastRow);
        int next = switch (event.getCode()) {
            case UP -> row == 0 ? lastRow + lastDanger : row - 1;
            case DOWN -> row == lastRow ? 0 : row + 1 == lastRow ? lastRow + lastDanger : row + 1;
            case LEFT -> current == 5 ? 4 : current;
            case RIGHT -> kind == Kind.NORMAL && current == 4 ? 5 : current;
            default -> -1;
        };
        if (next >= 0) {
            event.consume();
            buttons.get(next).requestFocus();
        }
    }

    private static FlowPane passiveChips(List<String> names, Font font) {
        var pane = new FlowPane(12, 6);
        pane.setId("pause-passives");
        pane.setAlignment(Pos.CENTER);
        pane.setPrefWrapLength(CHIP_WIDTH);
        for (String name : names) {
            Label chip = text(name, font, "#FFE080");
            int width = evenCeil(textWidth(name, font) + 12);
            chip.setMinSize(width, 16);
            chip.setPrefSize(width, 16);
            chip.setMaxSize(width, 16);
            chip.setStyle("-fx-background-color: #1A1D18; -fx-border-color: #765C2A; -fx-border-width: 2;");
            pane.getChildren().add(chip);
        }
        return pane;
    }

    private static void drawDivider(GraphicsContext g, int y) {
        Color rule = Color.web("#243A52");
        rect(g, CONTENT_X + 16, y, CONTENT_WIDTH / 2 - 26, 2, rule);
        rect(g, WIDTH / 2 + 10, y, CONTENT_WIDTH / 2 - 26, 2, rule);
        WorkshopFramePainter.drawDiamond(g, WIDTH / 2, y, BRASS);
        rect(g, WIDTH / 2, y, 2, 2, CYAN);
    }

    private static void rect(GraphicsContext g, int x, int y, int width, int height, Color color) {
        g.setFill(color);
        g.fillRect(x, y, width, height);
    }

    private static Label text(String value, Font font, String color) {
        var label = new Label(value);
        label.setFont(font);
        label.setAlignment(Pos.CENTER);
        label.setTextFill(Color.web(color));
        label.setMouseTransparent(true);
        return label;
    }

    private static double textWidth(String value, Font font) {
        var measure = new Text(value);
        measure.setFont(font);
        return measure.getLayoutBounds().getWidth();
    }

    private static int evenCeil(double value) {
        return 2 * (int) Math.ceil(value / 2);
    }

    private static void place(Pane parent, Node node, int x, int y, double width, double height) {
        node.setManaged(false);
        node.resizeRelocate(x, y, width, height);
        parent.getChildren().add(node);
    }
}
