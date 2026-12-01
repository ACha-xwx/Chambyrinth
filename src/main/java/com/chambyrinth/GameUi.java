package com.chambyrinth;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ListView;
import javafx.scene.control.Slider;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Region;
import java.util.ArrayList;
import java.util.List;

final class GameUi {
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
    static void button(Button button, boolean primary) {
        button.setFocusTraversable(true);
        button.getStyleClass().removeAll("game-action", "game-primary");
        button.getStyleClass().add("game-action");
        if (primary) button.getStyleClass().add("game-primary");
    }

    private static void controls(Node node, List<Node> result) {
        if (!node.isVisible() || node.isDisabled()) return;
        if (node instanceof Button || node instanceof CheckBox || node instanceof Slider || node instanceof ListView<?>) {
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
        scope.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (activateOnEnter && e.getCode() == KeyCode.ENTER && scope.getScene().getFocusOwner() instanceof Button b) {
                e.consume();
                b.fire();
                return;
            }
            if (e.getCode() != KeyCode.TAB || e.isControlDown() || e.isAltDown()) return;
            if (moveFocus(scope, e.isShiftDown())) e.consume();
        });
        focusFirst(scope);
    }

    static boolean moveFocus(Parent scope, boolean backwards) {
        var items = new ArrayList<Node>();
        controls(scope, items);
        if (items.isEmpty() || scope.getScene() == null) return false;
        int index = items.indexOf(scope.getScene().getFocusOwner());
        int next = backwards ? (index <= 0 ? items.size() - 1 : index - 1) : (index + 1) % items.size();
        items.get(next).requestFocus();
        return true;
    }
}
