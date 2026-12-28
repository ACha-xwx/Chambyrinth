package com.chambyrinth;

import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.Region;

/** Coordinates use the FXGL logical viewport. */
final class CombatHudLayout extends AnchorPane {
    private static final double EDGE = 16;
    static final double FPS_TOP = 184.0;
    static final double LEFT_STACK_RIGHT = EDGE + CombatModHint.WIDTH + 8;
    static final double LEFT_STACK_BOTTOM = FPS_TOP + 36;
    static final double NOTICES_LEFT = EDGE + CombatLoadoutHud.WIDTH + 24;
    static final double NOTICES_MAX_WIDTH = 640.0;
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
        setTopAnchor(wallet, 114.0);
        setLeftAnchor(wallet, EDGE);
        setTopAnchor(modHint, 158.0);
        setLeftAnchor(modHint, EDGE);
        setLeftAnchor(notices, NOTICES_LEFT);
        setBottomAnchor(notices, 24.0);
        if (notices instanceof Region region) region.setMaxWidth(NOTICES_MAX_WIDTH);
        expandMap(false);
    }

    void expandMap(boolean open) {
        map.setWidth(open ? 736 : CombatNavigationHud.MAP_WIDTH);
        map.setHeight(open ? 492 : CombatNavigationHud.MAP_HEIGHT);
        setTopAnchor(map, open ? (getPrefHeight() - map.getHeight()) / 2 : EDGE);
        setRightAnchor(map, open ? (getPrefWidth() - map.getWidth()) / 2 : EDGE);
    }
}
