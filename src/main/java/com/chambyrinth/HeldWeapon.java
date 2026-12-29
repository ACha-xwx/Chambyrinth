package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.effect.BlendMode;
import javafx.scene.paint.Color;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.transform.Rotate;

/** Positions are in the original 64px character frame. Each row begins with its idle pose. */
final class HeldWeapon extends Group {
    private static final int[][] PALM_X = {
        {37, 37, 38, 38, 38, 38, 38, 38, 38},
        {30, 32, 31, 30, 27, 27, 29, 30, 33},
        {33, 31, 32, 33, 36, 36, 34, 33, 30},
        {37, 38, 38, 38, 38, 38, 38, 38, 38}
    };
    private static final int[][] PALM_Y = {
        {38, 38, 40, 36, 35, 38, 40, 38, 36},
        {38, 38, 40, 38, 36, 38, 40, 38, 36},
        {38, 38, 40, 38, 36, 38, 40, 38, 36},
        {38, 38, 40, 38, 37, 38, 40, 36, 35}
    };

    static int palmX(int row, int column) { return PALM_X[row][column]; }
    static int palmY(int row, int column) { return PALM_Y[row][column]; }
    private final ImageView sprite = new ImageView();
    private double muzzleX, muzzleY, narrowKick;
    private final ImageView flash = new ImageView();
    private final Canvas glow = VisualOptions.glow(94,72,Color.web("#ffc66e"),.74);
    private final javafx.beans.property.DoubleProperty glowEnvelope=new javafx.beans.property.SimpleDoubleProperty();
    // Half a world unit per source pixel at the game's 2x camera scale.
    static final double FLASH_SCALE = .5;
    static final int SOURCE_BARREL_HEIGHT = 26;
    private final PixelFxLayer.Strip pistolFlash = PixelFxLayer.strip("projectiles/muzzle-pistol");
    private final PixelFxLayer.Strip shotgunFlash = PixelFxLayer.strip("projectiles/muzzle-shotgun");
    private PixelFxLayer.Strip flashFrames;
    private double flashAge;
    private boolean wideFlash;
    private final Rotate aim = new Rotate();

    HeldWeapon() {
        sprite.setSmooth(false);
        flash.setVisible(false);
        flash.setSmooth(false);
        glow.setViewOrder(-1.5);
        glow.setBlendMode(BlendMode.SCREEN);
        glow.setVisible(false);
        getChildren().addAll(sprite, flash);
        getTransforms().add(aim);
    }

    private record Anchors(double gripX, double gripY, double muzzleY, double muzzleInset) {}

    void equip(Image image, WeaponState.Profile profile, double scale) {
        flash.setVisible(false);
        glow.setVisible(false);
        sprite.setTranslateX(0);
        if (profile == WeaponState.Profile.SMG) scale *= .65;
        if (profile == WeaponState.Profile.SNIPER) scale *= .72;
        narrowKick = profile == WeaponState.Profile.SMG ? .75
                : profile == WeaponState.Profile.SNIPER ? 3.2 : 2.5;
        sprite.setImage(image);
        sprite.setFitWidth(image.getWidth() * scale);
        sprite.setFitHeight(image.getHeight() * scale);
        // Anchor the right-facing sprite at its grip and place the flash at the barrel tip.
        var anchors = switch (profile) {
            case PISTOL, EMERGENCY -> new Anchors(2.5, 4.5, 2, 0);
            case SHOTGUN -> new Anchors(3, 5, 2, 0);
            case SMG -> new Anchors(9.5, 10.5, 5.5, 0);
            case SNIPER -> new Anchors(10, 10, 10, 2);
        };
        sprite.setX(-anchors.gripX() * scale);
        sprite.setY(-anchors.gripY() * scale);
        muzzleX = sprite.getX() + sprite.getFitWidth() - anchors.muzzleInset() * scale;
        muzzleY = (anchors.muzzleY() - anchors.gripY()) * scale;
    }

    private Point2D muzzleInGrip() {
        return sprite.localToParent(muzzleX, muzzleY);
    }

    javafx.beans.property.DoubleProperty flashOpacityProperty() { return flash.opacityProperty(); }
    void setLighting(VisualOptions options) {
        glow.opacityProperty().bind(glowEnvelope.multiply(options.lightProperty()).multiply(options.flashProperty()));
    }

    Point2D muzzleInFrame() { return localToParent(muzzleInGrip()); }
    Canvas spillLight() { return glow; }

    void showFlash(boolean wide) {
        wideFlash = wide;
        flashFrames = wide ? shotgunFlash : pistolFlash;
        flash.setImage(flashFrames.image());
        flashAge = 0;
        var first = flashFrames.frames()[0];
        flash.setViewport(first);
        flash.setFitWidth(first.getWidth()*FLASH_SCALE);
        flash.setFitHeight(first.getHeight()*FLASH_SCALE);
        flash.setVisible(true);
        glow.setVisible(true);
        updateImpulse();
    }

    void recoilWithoutFlash() {
        wideFlash = false;
        flashFrames = null;
        flashAge = 0;
        flash.setVisible(false);
        updateImpulse();
    }

    private void alignFlash() {
        if (!flash.isVisible() && !glow.isVisible()) return;
        Point2D tip = muzzleInGrip();
        flash.setX(tip.getX() - flashFrames.originX()*FLASH_SCALE);
        flash.setY(tip.getY() - (flashFrames.originY()-SOURCE_BARREL_HEIGHT)*FLASH_SCALE);
        Point2D worldTip = localToParent(tip);
        glow.setTranslateX(worldTip.getX()-glow.getWidth()/2);
        glow.setTranslateY(worldTip.getY()-glow.getHeight()/2);
    }

    double angleRadians() { return Math.toRadians(aim.getAngle()); }

    // A cursor between grip and muzzle must not turn a shot back through the shooter.
    double shotAngle(Point2D muzzle, Point2D cursor) {
        double angle = angleRadians();
        Point2D toCursor = cursor.subtract(muzzle);
        return toCursor.dotProduct(Math.cos(angle),Math.sin(angle)) > 0
                ? Math.atan2(toCursor.getY(),toCursor.getX()) : angle;
    }

    void recover(double dt) {
        if (!flash.isVisible() && !glow.isVisible() && sprite.getTranslateX()==0) return;
        flashAge += dt;
        if (flash.isVisible()) {
            int index = (int)(flashAge * flashFrames.fps());
            if (index >= flashFrames.frames().length) flash.setVisible(false);
            else flash.setViewport(flashFrames.frames()[index]);
        }
        updateImpulse();
    }

    private void updateImpulse() {
        double recovery = Math.max(0, 1 - flashAge / (wideFlash ? .19 : .12));
        sprite.setTranslateX(-(wideFlash ? 5 : narrowKick) * recovery * recovery);
        double t = Math.min(1, flashAge / (wideFlash ? .16 : .115));
        double spread = (wideFlash ? 1.12 : .74) * (.22 + .78 * (1 - (1-t)*(1-t)));
        glow.setScaleX(spread);
        glow.setScaleY(spread);
        // The source atlas supplies the white core. Warm spill peaks a frame later.
        glowEnvelope.set(Math.min(1, t * 7) * (1-t) * (1-t));
        glow.setVisible(flashFrames != null && t < 1);
        alignFlash();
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
        aim.setAngle(Math.toDegrees(Math.atan2(dy, dx)));
        alignFlash();
    }
}
