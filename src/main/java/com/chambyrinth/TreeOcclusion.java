package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.image.ImageView;

import java.util.ArrayList;
import java.util.List;

/** Fades a tree sprite only while its crown covers a character behind it. */
final class TreeOcclusion {
    private static final double OCCLUDED_OPACITY = .32;
    private static final double RESPONSE_SECONDS = .10;
    private static final double ENEMY_HALF_WIDTH = 32;
    private static final double ENEMY_TOP = 44;
    private static final double ENEMY_BOTTOM = 20;
    private static final double PLAYER_HALF_WIDTH = 26;
    private static final double PLAYER_TOP = 48;
    private static final double PLAYER_BOTTOM = 18;

    private record Tree(ImageView sprite, Rectangle2D crown, double feetY) {}

    private final List<Tree> trees = new ArrayList<>();

    void track(ImageView sprite, double left, double top, double feetY) {
        double width = sprite.getFitWidth();
        double height = sprite.getFitHeight() * .72;
        trees.add(new Tree(sprite, new Rectangle2D(left, top, width, height), feetY));
    }

    void update(List<Point2D> enemyFeet, double dt) {
        update(enemyFeet, null, dt);
    }

    void update(List<Point2D> enemyFeet, Point2D playerFeet, double dt) {
        for (Tree tree : trees) {
            boolean obscured = playerFeet != null && obscures(tree.crown(), tree.feetY(), playerFeet,
                    PLAYER_HALF_WIDTH, PLAYER_TOP, PLAYER_BOTTOM)
                    || enemyFeet.stream().anyMatch(feet -> obscures(tree.crown(), tree.feetY(), feet));
            double target = obscured ? OCCLUDED_OPACITY : 1;
            tree.sprite().setOpacity(approach(tree.sprite().getOpacity(), target, dt));
        }
    }

    void clear() {
        trees.clear();
    }

    static boolean obscures(Rectangle2D crown, double treeFeetY, Point2D enemyFeet) {
        return obscures(crown, treeFeetY, enemyFeet, ENEMY_HALF_WIDTH, ENEMY_TOP, ENEMY_BOTTOM);
    }

    private static boolean obscures(Rectangle2D crown, double treeFeetY, Point2D feet,
                                    double halfWidth, double top, double bottom) {
        if (feet.getY() >= treeFeetY) return false;
        double actorLeft = feet.getX() - halfWidth;
        double actorRight = feet.getX() + halfWidth;
        double actorTop = feet.getY() - top;
        double actorBottom = feet.getY() + bottom;
        return actorRight > crown.getMinX() && actorLeft < crown.getMaxX()
                && actorBottom > crown.getMinY() && actorTop < crown.getMaxY();
    }

    private static double approach(double current, double target, double dt) {
        double amount = 1 - Math.exp(-Math.max(0, dt) / RESPONSE_SECONDS);
        return current + (target - current) * amount;
    }
}
