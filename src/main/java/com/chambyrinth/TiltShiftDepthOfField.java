package com.chambyrinth;

import com.almasb.fxgl.app.scene.GameScene;
import com.almasb.fxgl.app.scene.Viewport;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.effect.Blend;
import javafx.scene.effect.BlendMode;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.effect.ImageInput;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.shape.Rectangle;

/** Screen-relative tilt-shift blur applied to FXGL's world root, before its clear UI root. */
final class TiltShiftDepthOfField {
    static final double FOCUS_CENTER_Y = .46;
    static final double SHARP_HALF_HEIGHT = .10;
    static final double TRANSITION_WIDTH = .20;
    static final double FOCUS_CENTER_X = .50;
    static final double SHARP_HALF_WIDTH = .18;
    static final double HORIZONTAL_TRANSITION_WIDTH = .30;
    static final double BASE_SCREEN_RADIUS_AT_720 = 5.0;

    private final Group effectRoot;
    private final Rectangle viewportClip = new Rectangle();
    private final Viewport viewport;
    private final VisualOptions options;
    private final GaussianBlur blur = new GaussianBlur();
    private final ImageInput maskInput = new ImageInput();
    private final Blend maskedBlur = new Blend(BlendMode.SRC_ATOP);
    private final Blend composite = new Blend(BlendMode.SRC_OVER);
    private WritableImage mask;
    private PixelWriter maskWriter;
    private int maskWidth, maskHeight;
    private boolean enabled = true;
    private boolean scopeActive;
    private double lastStrength = -1;

    TiltShiftDepthOfField(GameScene scene, VisualOptions options) {
        this.viewport = scene.getViewport();
        this.options = options;
        Node gameRoot = scene.getContentRoot().getChildren().removeFirst();
        effectRoot = new Group(gameRoot);
        effectRoot.setClip(null);
        scene.getContentRoot().getChildren().addFirst(effectRoot);
        options.getProperty(VisualOptions.Channel.DEPTH_OF_FIELD)
                .addListener((observable, oldValue, newValue) -> update());

        maskedBlur.setMode(BlendMode.SRC_ATOP);
        maskedBlur.setTopInput(blur);
        maskedBlur.setBottomInput(maskInput);
        composite.setTopInput(maskedBlur);
        composite.setBottomInput(null);
        effectRoot.setEffect(composite);
        viewport.widthProperty().addListener((observable, oldValue, newValue) -> update());
        viewport.heightProperty().addListener((observable, oldValue, newValue) -> update());
        update();
    }

    void setEnabled(boolean enabled) {
        this.enabled = enabled;
        refreshEffect();
    }

    void setScoped(boolean scoped) {
        if (scopeActive == scoped) return;
        scopeActive = scoped;
        lastStrength = -1;
        if (maskWidth > 0 && maskHeight > 0) {
            resizeMask(maskWidth, maskHeight);
        }
        double strength = options.get(VisualOptions.Channel.DEPTH_OF_FIELD);
        double screenRadius = BASE_SCREEN_RADIUS_AT_720 * Math.max(1, viewport.getHeight()) / 720.0 * strength;
        blur.setRadius(Math.max(.1, scopeActive ? Math.max(5.5, screenRadius) : screenRadius));
        lastStrength = strength;
        refreshEffect();
    }

    void update() {
        int width = Math.max(1, (int) Math.ceil(viewport.getWidth()));
        int height = Math.max(1, (int) Math.ceil(viewport.getHeight()));
        if (!depthOfFieldActive(enabled, options.get(VisualOptions.Channel.DEPTH_OF_FIELD)) && !scopeActive) {
            refreshEffect();
            return;
        }
        viewportClip.setWidth(width);
        viewportClip.setHeight(height);
        refreshEffect();

        if (width != maskWidth || height != maskHeight) {
            resizeMask(width, height);
        }

        double strength = options.get(VisualOptions.Channel.DEPTH_OF_FIELD);
        if (strength != lastStrength) {
            double screenRadius = BASE_SCREEN_RADIUS_AT_720 * height / 720.0 * strength;
            blur.setRadius(Math.max(.1, scopeActive ? Math.max(5.5, screenRadius) : screenRadius));
            lastStrength = strength;
        }
    }

    static boolean depthOfFieldActive(boolean enabled, double strength) {
        return enabled && strength > 0;
    }

    private void refreshEffect() {
        boolean visible = depthOfFieldActive(enabled, options.get(VisualOptions.Channel.DEPTH_OF_FIELD)) || scopeActive;
        effectRoot.setClip(visible ? viewportClip : null);
        if (effectRoot.getEffect() != (visible ? composite : null))
            effectRoot.setEffect(visible ? composite : null);
    }

    private void resizeMask(int width, int height) {
        maskWidth = width;
        maskHeight = height;
        mask = new WritableImage(width, height);
        maskWriter = mask.getPixelWriter();
        for (int y = 0; y < height; y++) {
            double normalizedY = (y + .5) / height;
            for (int x = 0; x < width; x++) {
                double normalizedX = (x + .5) / width;
                double weight = blurWeight(normalizedX, normalizedY);
                if (scopeActive) weight = Math.max(weight, scopeBlurWeight(normalizedX, normalizedY, width, height));
                int alpha = (int) Math.round(255 * weight);
                maskWriter.setArgb(x, y, alpha << 24);
            }
        }
        maskInput.setSource(mask);
        maskInput.setX(0);
        maskInput.setY(0);
    }

    static double blurWeight(double normalizedX, double normalizedY) {
        double horizontalWeight = smoothTransition(
                Math.abs(normalizedX - FOCUS_CENTER_X), SHARP_HALF_WIDTH, HORIZONTAL_TRANSITION_WIDTH);
        return Math.max(horizontalWeight, verticalBlurWeight(normalizedY));
    }

    private static double scopeBlurWeight(double normalizedX, double normalizedY, int width, int height) {
        double radius = .28;
        double transition = .045;
        double dx = (normalizedX - .5) * width / height;
        double dy = normalizedY - FOCUS_CENTER_Y;
        return smoothTransition(Math.hypot(dx, dy), radius, transition);
    }

    private static double verticalBlurWeight(double normalizedY) {
        return smoothTransition(Math.abs(normalizedY - FOCUS_CENTER_Y), SHARP_HALF_HEIGHT, TRANSITION_WIDTH);
    }

    private static double smoothTransition(double distance, double sharpRadius, double transitionWidth) {
        double progress = Math.clamp((distance - sharpRadius) / transitionWidth, 0, 1);
        return progress * progress * (3 - 2 * progress);
    }
}
