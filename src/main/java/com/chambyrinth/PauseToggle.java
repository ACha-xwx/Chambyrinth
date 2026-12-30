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
    private static final Color INK = Color.web("#050A14");
    private static final Color CYAN = Color.web("#58E6FF"), CYAN_DARK = Color.web("#2594B8");
    private static final Color RIM_ON = Color.web("#47798E"), RIM_OFF = Color.web("#2B455F");
    private static final Color RIM_DISABLED = Color.web("#2E435C");
    private static final Color FACE_ON = Color.web("#152B3A"), FACE_OFF = Color.web("#101D2B");
    private static final Color FACE_DISABLED = Color.web("#0D1722");
    private static final Color SHINE_FOCUS = Color.web("#4A85A0");
    private static final Color SHINE_ON = Color.web("#274C62"), SHINE_OFF = Color.web("#1C3046");
    private static final Color TEXT_ACTIVE = Color.web("#E5F7FF"), TEXT_IDLE = Color.web("#B1C8DF");
    private static final Color TEXT_DISABLED = Color.web("#7E95AC");
    private static final Color TRACK_OFF = Color.web("#304F71"), TRACK_WELL_ON = Color.web("#17485D");
    private static final Color TRACK_WELL_OFF = Color.web("#0C1A27"), TRACK_DISABLED = Color.web("#162333");
    private static final Color THUMB_ON = Color.web("#DCF9FF"), THUMB_OFF = Color.web("#7597B9");
    private static final Color THUMB_DISABLED = Color.web("#546D86"), THUMB_SHINE_OFF = Color.web("#A8C4DF");
    private static final Insets STEADY_PADDING = new Insets(0, 68, 0, 26);

    private final Canvas art;
    private final Font caption;

    static void style(CheckBox check, String font, int width, int height) {
        GameUi.bindActionSound(check);
        check.setFont(Font.font(font, 14));
        check.setAlignment(Pos.CENTER_LEFT);
        check.setPadding(STEADY_PADDING);
        check.setStyle("-fx-background-color: transparent; -fx-border-width: 0;"
                + "-fx-focus-color: transparent; -fx-faint-focus-color: transparent; -fx-graphic-text-gap: 0; -fx-opacity: 1;");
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
        registerInvalidationListener(check.focusedProperty(), observable -> paint());
        registerInvalidationListener(check.selectedProperty(), observable -> paint());
        registerInvalidationListener(check.armedProperty(), observable -> paint());
        registerInvalidationListener(check.disabledProperty(), observable -> paint());
        paint();
    }

    private void paint() {
        var check = getSkinnable();
        boolean disabled = check.isDisabled();
        boolean focused = !disabled && check.isFocused();
        boolean on = check.isSelected();
        boolean armed = !disabled && check.isArmed();

        int width = (int) art.getWidth(), height = (int) art.getHeight();
        var g = art.getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.clearRect(0, 0, width, height);

        Color rim = disabled ? RIM_DISABLED : focused ? CYAN : on ? RIM_ON : RIM_OFF;
        Color baseFace = disabled ? FACE_DISABLED : (focused || on) ? FACE_ON : FACE_OFF;
        Color face = armed ? baseFace.interpolate(INK, .24) : baseFace;
        WorkshopFramePainter.fillOctagon(g, 0, 0, width, height, 6, INK);
        WorkshopFramePainter.fillOctagon(g, 2, 2, width - 2, height - 2, 4, rim);
        WorkshopFramePainter.fillOctagon(g, 4, 4, width - 4, height - 4, 2, face);
        if (!disabled) {
            g.setFill(armed ? INK : focused ? SHINE_FOCUS : on ? SHINE_ON : SHINE_OFF);
            g.fillRect(8, 4, width - 16, 2);
        }
        check.setTextFill(disabled ? TEXT_DISABLED : (on || focused) ? TEXT_ACTIVE : TEXT_IDLE);

        // Steady left indicator slot: pixel cursor on focus, recessed diamond when unfocused (zero label shift).
        int centerY = (height / 2) & ~1;
        if (focused) {
            PauseButton.drawCursor(g, 8, centerY - 6, CYAN, CYAN_DARK);
        } else {
            WorkshopFramePainter.drawDiamond(g, 15, centerY + 1, disabled ? RIM_DISABLED : on ? CYAN : RIM_OFF);
        }

        int y = (height / 2 - 10) & ~1;
        int x = width - 62;
        g.setFill(INK);
        g.fillRect(x, y, 54, 22);
        g.setFill(disabled ? RIM_DISABLED : on ? CYAN : TRACK_OFF);
        g.fillRect(x + 2, y + 2, 50, 18);
        g.setFill(disabled ? TRACK_DISABLED : on ? TRACK_WELL_ON : TRACK_WELL_OFF);
        g.fillRect(x + 4, y + 4, 46, 14);
        int thumbX = x + (on ? 36 : 6);
        g.setFill(disabled ? THUMB_DISABLED : on ? THUMB_ON : THUMB_OFF);
        g.fillRect(thumbX, y + 6, 12, 10);
        if (!disabled) {
            g.setFill(on ? Color.WHITE : THUMB_SHINE_OFF);
            g.fillRect(thumbX, y + 6, 12, 2);
        }
        g.setFont(caption);
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.setFill(disabled ? TEXT_DISABLED : on ? THUMB_ON : THUMB_OFF);
        g.fillText(on ? "开" : "关", x + (on ? 16 : 36), y + 11);
    }
}
