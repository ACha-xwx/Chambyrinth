package com.chambyrinth;

import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

/** Coordinates use the FXGL logical viewport. */
final class CombatHudLayout extends AnchorPane {
    private static final double EDGE = 16;
    static final double FPS_TOP = 184.0;
    static final double LEFT_STACK_RIGHT = EDGE + CombatModHint.WIDTH + 8;
    static final double LEFT_STACK_BOTTOM = FPS_TOP + 36;
    static final double NOTICES_LEFT = EDGE + CombatLoadoutHud.WIDTH + 24;
    static final double NOTICES_MAX_WIDTH = 640.0;
    private final Canvas map;
    private final Rectangle mapBackdrop;

    CombatHudLayout(double width, double height, Node vitals, Node equipment, Canvas map,
                    Node wallet, Node modHint, Node notices, Node slot) {
        this(width, height, vitals, equipment, map, wallet, modHint, notices, null, slot);
    }

    CombatHudLayout(double width, double height, Node vitals, Node equipment, Canvas map,
                    Node wallet, Node modHint, Node notices, Node bounty, Node slot) {
        this.map = map;
        mapBackdrop = new Rectangle(width, height, Color.web("#050A14", .60));
        mapBackdrop.setId("hud-map-backdrop");
        mapBackdrop.setManaged(false);
        mapBackdrop.setMouseTransparent(true);
        mapBackdrop.setVisible(false);
        mapBackdrop.widthProperty().bind(prefWidthProperty());
        mapBackdrop.heightProperty().bind(prefHeightProperty());
        setId("combat-hud");
        setPrefSize(width, height);
        setMinSize(width, height);
        setMouseTransparent(true);
        getChildren().addAll(vitals, equipment, wallet, modHint, notices);
        if (bounty != null) {
            getChildren().add(bounty);
            setTopAnchor(bounty, EDGE);
            setLeftAnchor(bounty, Math.rint((width - RoomBountyHud.WIDTH) / 2.0));
        }
        getChildren().addAll(mapBackdrop, map, slot);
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
        mapBackdrop.setVisible(open);
        map.setWidth(open ? 736 : CombatNavigationHud.MAP_WIDTH);
        map.setHeight(open ? 492 : CombatNavigationHud.MAP_HEIGHT);
        setTopAnchor(map, open ? (getPrefHeight() - map.getHeight()) / 2 : EDGE);
        setRightAnchor(map, open ? (getPrefWidth() - map.getWidth()) / 2 : EDGE);
    }
}
