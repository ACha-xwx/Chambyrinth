package cn.zheguang.demo;

import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.transform.Rotate;

/** Positions are in the original 64px character frame. Each row begins with its idle pose. */
final class HeldWeapon extends Group {
    private static final int[][] PALM_X = {
        {36,36,36,36,34,36,36,36,34},
        {29,27,28,28,27,29,28,28,27},
        {34,36,35,34,35,36,35,34,35},
        {36,37,36,36,35,36,36,36,35}
    };
    private static final int[][] PALM_Y = {
        {37,34,37,32,36,35,37,32,36},
        {38,37,39,38,33,37,39,38,33},
        {37,37,38,37,34,37,38,37,34},
        {38,34,37,36,37,34,37,36,37}
    };
    private final ImageView sprite = new ImageView();
    private final ImageView flash = new ImageView();
    private final javafx.scene.canvas.Canvas glow = VisualOptions.glow(44,32,javafx.scene.paint.Color.web("#fff1ad"),.56);
    private final javafx.beans.property.DoubleProperty glowEnvelope=new javafx.beans.property.SimpleDoubleProperty();
    private final Image pistolFlash = ShotField.image("muzzle-pistol");
    private final Image shotgunFlash = ShotField.image("muzzle-shotgun");
    private double flashAge;
    private final Rotate aim = new Rotate();

    HeldWeapon() {
        sprite.setSmooth(false);
        flash.setVisible(false);
        flash.setSmooth(false);
        glow.setViewOrder(1);
        glow.setVisible(false);
        getChildren().addAll(sprite, flash,glow);
        getTransforms().add(aim);
    }

    void equip(Image image, boolean shotgun, double scale) {
        flash.setVisible(false);
        glow.setVisible(false);
        sprite.setImage(image);
        sprite.setFitWidth(image.getWidth() * scale);
        sprite.setFitHeight(image.getHeight() * scale);
        // Both source images point right. Put the grip at this group's origin.
        sprite.setX(-(shotgun ? 3 : 2.5) * scale);
        sprite.setY(-(shotgun ? 5 : 4.5) * scale);
    }

    private Point2D muzzleInGrip() {
        double tipX = sprite.getX() + sprite.getFitWidth();
        double tipY = sprite.getY() + 2 * sprite.getFitHeight() / sprite.getImage().getHeight();
        return sprite.localToParent(tipX, tipY);
    }

    javafx.beans.property.DoubleProperty flashOpacityProperty() { return flash.opacityProperty(); }
    void setLighting(VisualOptions options) {
        glow.opacityProperty().bind(glowEnvelope.multiply(options.lightProperty()).multiply(options.flashProperty()));
    }

    Point2D muzzleInFrame() { return localToParent(muzzleInGrip()); }

    void showFlash(boolean wide) {
        flash.setImage(wide ? shotgunFlash : pistolFlash);
        flashAge = 0;
        flash.setViewport(new Rectangle2D(0, 0, 16, 16));
        flash.setVisible(true);
        glow.setVisible(true);
        glowEnvelope.set(1);
        alignFlash();
    }

    private void alignFlash() {
        if (!flash.isVisible()) return;
        Point2D tip = muzzleInGrip();
        flash.setX(tip.getX() - 2);
        flash.setY(tip.getY() - 8);
        glow.setTranslateX(tip.getX()-glow.getWidth()/2);
        glow.setTranslateY(tip.getY()-glow.getHeight()/2);
    }

    double angleRadians() { return Math.toRadians(aim.getAngle()); }

    void kick(double pixels) { sprite.setTranslateX(-pixels); alignFlash(); }

    void recover(double dt) {
        sprite.setTranslateX(Math.min(0, sprite.getTranslateX() + dt * 32));
        if (flash.isVisible()) {
            flashAge += dt;
            glowEnvelope.set(Math.max(0,1-flashAge/.10));
            glow.setVisible(flashAge<.10);
            int column = (int)(flashAge * 30);
            if (column * 16 >= flash.getImage().getWidth()) flash.setVisible(false);
            else flash.setViewport(new Rectangle2D(column * 16, 0, 16, 16));
            alignFlash();
        }
    }

    void pose(int row, int column, double scale, Point2D targetInFrame) {
        double handX = (PALM_X[row][column] + 0.5) * scale;
        double handY = (PALM_Y[row][column] + 0.5) * scale;
        setTranslateX(handX);
        setTranslateY(handY);
        double dx = targetInFrame.getX() - handX;
        double dy = targetInFrame.getY() - handY;
        // Mirror about the grip when aiming left so the grip remains under the barrel.
        sprite.setScaleY(dx < 0 ? -1 : 1);
        sprite.setTranslateY(dx < 0 ? -2 * sprite.getY() - sprite.getFitHeight() : 0);
        alignFlash();
        aim.setAngle(Math.toDegrees(Math.atan2(dy, dx)));
    }
}
