package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.image.ImageView;
import javafx.scene.transform.Affine;

/** Actor-local lash. The impact frame's tip and the root are the two aiming anchors. */
final class VineWhip extends ImageView {
    private static final int IMPACT_FRAME = 17;
    private static final Point2D IMPACT_TIP = new Point2D(70, -20);
    private final PixelFxLayer.Strip strip = PixelFxLayer.strip("nature/vine-whip");
    private final Affine aim = new Affine();
    private boolean released;

    VineWhip() {
        setImage(strip.image());
        setViewport(strip.frames()[0]);
        setX(-strip.originX());
        setY(-strip.originY());
        getTransforms().add(aim);
        setSmooth(false);
        setMouseTransparent(true);
        setVisible(false);
    }

    void windUp(Point2D target, double progress) {
        released = false;
        pointAt(target);
        setViewport(strip.frames()[(int)(IMPACT_FRAME * Math.clamp(progress, 0, 1))]);
    }

    void strike(Point2D target) {
        released = true;
        pointAt(target);
        setViewport(strip.frames()[IMPACT_FRAME]);
    }

    void recover(double progress) {
        if (!released || progress >= 1) {
            cancel();
            return;
        }
        int frames = strip.frames().length - IMPACT_FRAME;
        setViewport(strip.frames()[IMPACT_FRAME + (int)(frames * Math.max(0, progress))]);
    }

    void cancel() {
        released = false;
        setVisible(false);
    }

    private void pointAt(Point2D target) {
        // Mirror leftward lashes before rotating so the vine still rears up from the ground.
        double side = target.getX() < 0 ? -1 : 1;
        double angle = Math.atan2(target.getY(), target.getX())
                - Math.atan2(IMPACT_TIP.getY(), side * IMPACT_TIP.getX());
        double scale = target.magnitude() / IMPACT_TIP.magnitude();
        double c = scale * Math.cos(angle), s = scale * Math.sin(angle);
        aim.setToTransform(side * c, -s, 0, side * s, c, 0);
        setVisible(scale > 0);
    }
}
