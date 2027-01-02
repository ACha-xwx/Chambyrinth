package com.chambyrinth;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Slider;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.text.Font;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

final class GameUi {
    private static final Object ACTION_SOUND = new Object();
    private static final String SHEET = GameUi.class.getResource("/ui/chambyrinth.css").toExternalForm();

    static void theme(Parent root) {
        if (!root.getStylesheets().contains(SHEET)) root.getStylesheets().add(SHEET);
    }
    static void panel(Region node) {
        theme(node);
        node.getStyleClass().add("game-panel");
    }
    static void card(Region node) {
        node.getStyleClass().add("game-card");
    }

    static Tooltip tooltip(String text, String font) {
        var tip = new Tooltip(text);
        if (font != null && !font.isBlank()) tip.setFont(Font.font(font, 13));
        tip.setShowDelay(Duration.millis(220));
        return tip;
    }

    static void bindActionSound(ButtonBase control) {
        bindActionSound(control, () -> true);
    }

    static void bindActionSound(ButtonBase control, BooleanSupplier enabled) {
        // Restyling a tab or changing its guard must not install a second filter.
        if (control.getProperties().put(ACTION_SOUND, enabled) != null) return;
        control.addEventFilter(ActionEvent.ACTION, event -> {
            if (event.getTarget() == control && !control.isDisabled()
                    && ((BooleanSupplier) control.getProperties().get(ACTION_SOUND)).getAsBoolean()) {
                GameSound.MENU.play();
            }
        });
    }

    static void button(Button button, boolean primary) {
        bindActionSound(button);
        button.setFocusTraversable(true);
        button.getStyleClass().removeAll("game-action", "game-primary");
        button.getStyleClass().add("game-action");
        if (primary) button.getStyleClass().add("game-primary");
    }

    // Fade only newly attached content. Never move a hit target or animate the game canvas.
    static void reveal(Node content) {
        var fade = new FadeTransition(Duration.millis(110), content);
        fade.setFromValue(.68);
        fade.setToValue(1);
        fade.setInterpolator(Interpolator.EASE_OUT);
        fade.play();
    }

    static void keyboardHint(Parent scope, Label hint) {
        hint.setId("keyboard-hint");
        hint.setVisible(false);
        scope.setAccessibleHelp(hint.getText());
        // Parent navigation consumes Tab/arrow presses before they reach the page.
        scope.addEventFilter(KeyEvent.KEY_RELEASED, e -> {
            if (!hint.isVisible() && (e.getCode().isArrowKey() || e.getCode() == KeyCode.TAB)) {
                hint.setVisible(true);
                reveal(hint);
            }
        });
        scope.addEventFilter(MouseEvent.MOUSE_MOVED, e -> hint.setVisible(false));
        scope.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> hint.setVisible(false));
    }

    private static void controls(Node node, List<Node> result) {
        if (!node.isVisible() || node.isDisabled()) return;
        if (node instanceof Button || node instanceof CheckBox || node instanceof Slider
                || node instanceof javafx.scene.control.TextArea || node instanceof ListView<?>) {
            if (node.isFocusTraversable()) result.add(node);
        } else if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) controls(child, result);
        }
    }
    static void focusFirst(Parent scope) {
        Platform.runLater(() -> {
            if (scope.getScene() == null || scope.isDisabled()) return;
            var items = new ArrayList<Node>();
            controls(scope, items);
            if (!items.isEmpty()) items.getFirst().requestFocus();
        });
    }
    static void navigation(Parent scope) {
        navigation(scope, true);
    }

    static void navigation(Parent scope, boolean activateOnEnter) {
        navigation(scope, activateOnEnter, scope);
    }

    static void navigation(Parent scope, boolean activateOnEnter, Parent initialFocus) {
        scope.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.isConsumed()) return;
            if (activateOnEnter && e.getCode() == KeyCode.ENTER && scope.getScene().getFocusOwner() instanceof Button b) {
                e.consume();
                b.fire();
                return;
            }
            if (e.getCode() != KeyCode.TAB || e.isControlDown() || e.isAltDown()) return;
            if (moveFocus(scope, e.isShiftDown())) e.consume();
        });
        focusFirst(initialFocus);
    }

    static boolean moveFocus(Parent scope, boolean backwards) {
        var items = new ArrayList<Node>();
        controls(scope, items);
        if (items.isEmpty() || scope.getScene() == null) return false;
        Node current = scope.getScene().getFocusOwner();
        int index = items.indexOf(current);
        int next = backwards ? (index <= 0 ? items.size() - 1 : index - 1) : (index + 1) % items.size();
        if (items.size() == 1) items.getFirst().requestFocus();
        else focusFromKeyboard(items.get(next));
        return true;
    }

    static void focusFromKeyboard(Node target) {
        var scene = target.getScene();
        if (scene == null || target == scene.getFocusOwner()) return;
        target.requestFocus();
        if (scene.getFocusOwner() == target) GameSound.MENU.play();
    }
}
