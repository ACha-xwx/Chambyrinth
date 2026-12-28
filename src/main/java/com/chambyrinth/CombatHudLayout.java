package com.chambyrinth;

import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.layout.AnchorPane;

/** Coordinates use the FXGL logical viewport. */
final class CombatHudLayout extends AnchorPane {
    private static final double EDGE = 16;
    private final Canvas map;

    CombatHudLayout(double width, double height, Node vitals, Node equipment, Canvas map,
                    Node wallet, Node modHint, Node notices, Node slot) {
        this.map = map;
        setId("combat-hud");
        setPrefSize(width, height);
        setMinSize(width, height);
        setMouseTransparent(true);
        getChildren().addAll(vitals, equipment, wallet, modHint, notices, map, slot);
        setTopAnchor(vitals, EDGE);
        setLeftAnchor(vitals, EDGE);
        setBottomAnchor(equipment, EDGE);
        setLeftAnchor(equipment, EDGE);
        setBottomAnchor(wallet, EDGE);
        setRightAnchor(wallet, EDGE);
        setRightAnchor(slot, EDGE);
        setBottomAnchor(slot, 68.0);
        setTopAnchor(modHint, 110.0);
        setLeftAnchor(modHint, EDGE);
        setLeftAnchor(notices, 196.0);
        setBottomAnchor(notices, 24.0);
        expandMap(false);
    }

    void expandMap(boolean open) {
        map.setWidth(open ? 736 : CombatNavigationHud.MAP_WIDTH);
        map.setHeight(open ? 492 : CombatNavigationHud.MAP_HEIGHT);
        setTopAnchor(map, open ? (getPrefHeight() - map.getHeight()) / 2 : EDGE);
        setRightAnchor(map, open ? (getPrefWidth() - map.getWidth()) / 2 : EDGE);
    }
}
