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
        NORMAL("暂停", 418),
        TRAINING("练习暂停", 312),
        CONFIRM("结束本局", 242);

        final String title;
        final int height;

        Kind(String title, int height) {
            this.title = title;
            this.height = height;
        }
    }

    private final Kind kind;
    private final List<PauseButton> buttons;
    private int lastDanger;

    PauseMenu(double width, double height, String fontFamily, Kind kind, String context,
              List<String> passives, List<PauseButton> buttons) {
        this.kind = kind;
        this.buttons = List.copyOf(buttons);
        setId("pause-menu");
        setPrefSize(width, height);
        setBackground(Background.fill(Color.rgb(5, 10, 20, .74)));
        setPickOnBounds(true);

        var small = new Font(fontFamily, 12);
        var body = new Font(fontFamily, 16);
        var chips = passives.isEmpty() ? null : passiveChips(passives, small);
        int chipHeight = chips == null ? 0 : evenCeil(chips.prefHeight(CHIP_WIDTH));
        int extra = chips == null ? 0 : 18 + chipHeight;
        int baseHeight = (kind == Kind.TRAINING && this.buttons.size() == 2) ? 258 : kind.height;
        int panelHeight = baseHeight + extra;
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

        int archiveHeight = 36 + extra;
        PauseFramePainter.drawRecessedBox(g, CONTENT_X, ARCHIVE_Y, CONTENT_WIDTH, archiveHeight);
        int archiveCenter = ARCHIVE_Y + archiveHeight / 2;
        if (kind == Kind.NORMAL) {
            var floor = text(context, body, "#E2EEF8");
            int floorHalf = Math.min(evenCeil(textWidth(context, body) / 2), CONTENT_WIDTH / 2 - 22);
            WorkshopFramePainter.drawDiamond(g, WIDTH / 2 - floorHalf - 10, ARCHIVE_Y + 18, BRASS);
            WorkshopFramePainter.drawDiamond(g, WIDTH / 2 + floorHalf + 10, ARCHIVE_Y + 18, BRASS);
            place(panel, floor, CONTENT_X + 20, ARCHIVE_Y + 8, CONTENT_WIDTH - 40, 20);
            if (chips != null) {
                rect(g, CONTENT_X + 20, ARCHIVE_Y + 34, CHIP_WIDTH, 2, Color.web("#243C54"));
                place(panel, chips, CONTENT_X + 20, ARCHIVE_Y + 42, CHIP_WIDTH, chipHeight);
            }
        } else {
            place(panel, text(context, body, kind == Kind.CONFIRM ? "#EABFCB" : "#ADC5DA"),
                    CONTENT_X + 10, archiveCenter - 12, CONTENT_WIDTH - 20, 24);
        }

        if (kind == Kind.NORMAL) {
            placeButton(panel, 0, CONTENT_X, 110 + extra);
            placeButton(panel, 1, CONTENT_X, 166 + extra);
            placeButton(panel, 2, CONTENT_X, 220 + extra);
            placeButton(panel, 3, CONTENT_X, 274 + extra);
            drawDivider(g, 332 + extra);
            placeButton(panel, 4, CONTENT_X, 342 + extra);
            placeButton(panel, 5, CONTENT_X + HALF_WIDTH + 12, 342 + extra);
        } else if (kind == Kind.TRAINING) {
            if (this.buttons.size() >= 3) {
                placeButton(panel, 0, CONTENT_X, 108);
                placeButton(panel, 1, CONTENT_X, 164);
                drawDivider(g, 228);
                placeButton(panel, 2, CONTENT_X, 238);
            } else {
                placeButton(panel, 0, CONTENT_X, 108);
                drawDivider(g, 172);
                if (this.buttons.size() > 1) placeButton(panel, 1, CONTENT_X, 182);
            }
        } else {
            placeButton(panel, 0, CONTENT_X, 108);
            placeButton(panel, 1, CONTENT_X, 164);
        }
        setAccessibleHelp(kind == Kind.CONFIRM ? "Esc 取消并返回暂停菜单" : "方向键选择，Enter 确认，Esc 继续");
        GameUi.reveal(panel);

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
            GameUi.focusFromKeyboard(buttons.get(next));
        }
    }

    static FlowPane passiveChips(List<String> names, Font font) {
        var pane = new FlowPane(8, 6);
        pane.setId("pause-passives");
        pane.setAlignment(Pos.CENTER);
        pane.setPrefWrapLength(CHIP_WIDTH);
        for (String name : names) {
            Label chip = text(name, font, "#FFE080");
            int width = evenCeil(textWidth(name, font) + 16);
            chip.setMinSize(width, 22);
            chip.setPrefSize(width, 22);
            chip.setMaxSize(width, 22);
            chip.setStyle("-fx-background-color: #0E1B28; -fx-background-insets: 2;"
                    + " -fx-border-color: #050A14, #BC803B; -fx-border-insets: 0, 2; -fx-border-width: 2;"
                    + " -fx-effect: dropshadow(one-pass-box, #050a14, 0, 1, 1, 1);");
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
