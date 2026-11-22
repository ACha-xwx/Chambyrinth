package com.chambyrinth;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Coordinates use the FXGL logical viewport; the engine scales the entire UI together. */
final class CombatHudLayout extends AnchorPane {
    private static final double EDGE = 16;
    private final VBox navigation;
    private final StackPane expanded = new StackPane();
    private final Canvas map;

    CombatHudLayout(double width, double height, Node vitals, VBox navigation, Node equipment, Canvas map) {
        this.navigation = navigation;
        this.map = map;
        setId("combat-hud");
        setPrefSize(width, height);
        setMinSize(width, height);
        setMouseTransparent(true);
        getChildren().addAll(vitals, navigation, equipment);
        setTopAnchor(vitals, EDGE);
        setLeftAnchor(vitals, EDGE);
        setTopAnchor(navigation, EDGE);
        setRightAnchor(navigation, EDGE);
        setBottomAnchor(equipment, EDGE);
        setLeftAnchor(equipment, EDGE);
        if (map != null) {
            if (map.getParent() instanceof javafx.scene.layout.Pane old) old.getChildren().remove(map);
            expanded.setAlignment(Pos.CENTER);
            setTopAnchor(expanded, EDGE);
            setRightAnchor(expanded, EDGE);
            setBottomAnchor(expanded, EDGE);
            setLeftAnchor(expanded, EDGE);
            getChildren().add(expanded);
            expandMap(false);
        }
    }

    void expandMap(boolean open) {
        if (map == null) return;
        map.setMouseTransparent(!open);
        (open ? navigation : expanded).getChildren().remove(map);
        if (open) {
            map.setWidth(Math.floor(getPrefWidth() * .60));
            map.setHeight(Math.floor(getPrefHeight() * .75));
            expanded.getChildren().setAll(map);
        } else {
            map.setWidth(200);
            map.setHeight(116);
            navigation.getChildren().add(map);
        }
        expanded.setVisible(open);
        expanded.setManaged(open);
    }
}
