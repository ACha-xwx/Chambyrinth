package com.chambyrinth;

import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.layout.AnchorPane;

/** Coordinates use the FXGL logical viewport. */
final class CombatHudLayout extends AnchorPane {
    private static final double EDGE = 16;
    private final Canvas map;

    CombatHudLayout(double width, double height, Node vitals, Node equipment, Canvas map,
                    Node wallet, Node modHint, Node wave, Node notices) {
        this.map = map;
        setId("combat-hud");
        setPrefSize(width, height);
        setMinSize(width, height);
        setMouseTransparent(true);
        getChildren().addAll(vitals, equipment, wallet, modHint, wave, notices, map);
        setTopAnchor(vitals, EDGE);
        setLeftAnchor(vitals, EDGE);
        setBottomAnchor(equipment, EDGE);
        setLeftAnchor(equipment, EDGE);
        setBottomAnchor(wallet, EDGE);
        setRightAnchor(wallet, EDGE);
        setTopAnchor(modHint, 110.0);
        setLeftAnchor(modHint, EDGE);
        setTopAnchor(wave, 86.0);
        setLeftAnchor(wave, 322.0);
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
