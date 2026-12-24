package com.chambyrinth;

import com.almasb.fxgl.app.scene.GameScene;
import com.almasb.fxgl.app.scene.Viewport;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.effect.Blend;
import javafx.scene.effect.BlendMode;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.effect.ImageInput;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;

import java.util.Arrays;

/** Screen-relative tilt-shift blur applied to FXGL's world root, before its clear UI root. */
final class TiltShiftDepthOfField {
    static final double FOCUS_CENTER_Y = .46;
    static final double SHARP_HALF_HEIGHT = .10;
    static final double TRANSITION_WIDTH = .20;
    static final double FOCUS_CENTER_X = .50;
    static final double SHARP_HALF_WIDTH = .18;
    static final double HORIZONTAL_TRANSITION_WIDTH = .30;
    static final double BASE_SCREEN_RADIUS_AT_720 = 5.0;
    private static final double SCOPE_RADIUS_RATIO = .21;
    // Keep the lens readable while avoiding a large full-screen Gaussian kernel.
    // Scope movement invalidates the ImageInput mask, so this cost is paid again
    // whenever the cursor moves.
    private static final double SCOPE_BLUR_AT_720 = 7.5;
    private static final double SCOPE_POSITION_QUANTUM = 2.0;

    private final Group effectRoot;
    private final Circle scopeRim = new Circle(0, Color.TRANSPARENT);
    private final Circle scopeRing = new Circle(0, Color.TRANSPARENT);
    private final Group scopeOverlay = new Group(scopeRim, scopeRing,
            scopeTick(-18, 0, -5, 0), scopeTick(5, 0, 18, 0),
            scopeTick(0, -18, 0, -5), scopeTick(0, 5, 0, 18));
    private final Rectangle viewportClip = new Rectangle();
    private final Viewport viewport;
    private final VisualOptions options;
    private final GaussianBlur blur = new GaussianBlur();
    private final ImageInput maskInput = new ImageInput();
    private final Blend maskedBlur = new Blend(BlendMode.SRC_ATOP);
    private final Blend composite = new Blend(BlendMode.SRC_OVER);
    private WritableImage ambientMask, scopeMask;
    private int maskWidth, maskHeight;
    private boolean enabled = true;
    private Point2D scopeCenter;
    private double lastScopeMaskX = Double.NaN;
    private double lastScopeMaskY = Double.NaN;

    TiltShiftDepthOfField(GameScene scene, VisualOptions options) {
        this.viewport = scene.getViewport();
        this.options = options;
        Node gameRoot = scene.getContentRoot().getChildren().removeFirst();
        effectRoot = new Group(gameRoot);
        scene.getContentRoot().getChildren().addFirst(effectRoot);
        scopeOverlay.setId("sniper-scope");
        scopeOverlay.setManaged(false);
        scopeOverlay.setMouseTransparent(true);
        scopeOverlay.setVisible(false);
        scopeRim.setStroke(Color.web("#101a17", .94));
        scopeRim.setStrokeWidth(9);
        scopeRing.setStroke(Color.web("#92aa93", .9));
        scopeRing.setStrokeWidth(2);
        scene.addUINode(scopeOverlay);
        options.getProperty(VisualOptions.Channel.DEPTH_OF_FIELD)
                .addListener((observable, oldValue, newValue) -> update());

        maskedBlur.setTopInput(blur);
        maskedBlur.setBottomInput(maskInput);
        composite.setTopInput(maskedBlur);
        composite.setBottomInput(null);
        viewport.widthProperty().addListener((observable, oldValue, newValue) -> update());
        viewport.heightProperty().addListener((observable, oldValue, newValue) -> update());
        update();
    }

    void setEnabled(boolean enabled) {
        if (this.enabled == enabled) return;
        this.enabled = enabled;
        update();
    }

    void setScopeCenter(Point2D center) {
        boolean wasScoped = scopeCenter != null;
        scopeCenter = center;
        if (wasScoped != (center != null)) {
            if (center == null) {
                lastScopeMaskX = Double.NaN;
                lastScopeMaskY = Double.NaN;
            }
            update();
        } else if (center != null) {
            positionScope();
        }
    }

    private void update() {
        int width = Math.max(1, (int) Math.ceil(viewport.getWidth()));
        int height = Math.max(1, (int) Math.ceil(viewport.getHeight()));
        boolean scoped = scopeCenter != null;
        double strength = options.get(VisualOptions.Channel.DEPTH_OF_FIELD);
        boolean active = scoped || depthOfFieldActive(enabled, strength);
        scopeOverlay.setVisible(scoped);
        effectRoot.setEffect(active ? composite : null);
        effectRoot.setClip(active ? viewportClip : null);
        if (!active) return;

        viewportClip.setWidth(width);
        viewportClip.setHeight(height);
        if (width != maskWidth || height != maskHeight) {
            maskWidth = width;
            maskHeight = height;
            ambientMask = null;
            scopeMask = null;
            lastScopeMaskX = Double.NaN;
            lastScopeMaskY = Double.NaN;
        }
        if (scoped) {
            double radius = Math.min(width, height) * SCOPE_RADIUS_RATIO;
            scopeRim.setRadius(radius);
            scopeRing.setRadius(radius);
            if (scopeMask == null) scopeMask = createScopeMask(width, height, radius);
            maskInput.setSource(scopeMask);
            positionScope();
        } else {
            if (ambientMask == null) ambientMask = createAmbientMask(width, height);
            maskInput.setSource(ambientMask);
            maskInput.setX(0);
            maskInput.setY(0);
        }
        double blurRadius = (scoped ? SCOPE_BLUR_AT_720 : BASE_SCREEN_RADIUS_AT_720 * strength) * height / 720.0;
        blur.setRadius(Math.clamp(blurRadius, .1, 63));
    }

    static boolean depthOfFieldActive(boolean enabled, double strength) {
        return enabled && strength > 0;
    }

    private void positionScope() {
        double x = Math.clamp(scopeCenter.getX(), 0, maskWidth);
        double y = Math.clamp(scopeCenter.getY(), 0, maskHeight);
        // Cursor events can arrive much faster than the render loop. Quantizing
        // the lens to two screen pixels keeps the reticle stable and prevents a
        // full effect-graph invalidation for every single mouse coordinate.
        double displayX = Math.rint(x / SCOPE_POSITION_QUANTUM) * SCOPE_POSITION_QUANTUM;
        double displayY = Math.rint(y / SCOPE_POSITION_QUANTUM) * SCOPE_POSITION_QUANTUM;
        scopeOverlay.setTranslateX(displayX);
        scopeOverlay.setTranslateY(displayY);
        if (displayX == lastScopeMaskX && displayY == lastScopeMaskY) return;
        lastScopeMaskX = displayX;
        lastScopeMaskY = displayY;
        maskInput.setX(displayX - maskWidth);
        maskInput.setY(displayY - maskHeight);
    }

    private static WritableImage createAmbientMask(int width, int height) {
        var mask = new WritableImage(width, height);
        var writer = mask.getPixelWriter();
        for (int y = 0; y < height; y++) {
            double normalizedY = (y + .5) / height;
            for (int x = 0; x < width; x++) {
                double normalizedX = (x + .5) / width;
                writer.setArgb(x, y, alpha(blurWeight(normalizedX, normalizedY)));
            }
        }
        return mask;
    }

    private static WritableImage createScopeMask(int width, int height, double radius) {
        // The extra border keeps the viewport covered even when the lens moves into a corner.
        int maskWidth = width * 2, maskHeight = height * 2;
        int[] pixels = new int[maskWidth * maskHeight];
        Arrays.fill(pixels, 0xff000000);
        double feather = Math.min(radius * .4, 8);
        int extent = (int) Math.ceil(radius + feather * .5);
        for (int y = height - extent; y < height + extent; y++) {
            for (int x = width - extent; x < width + extent; x++) {
                double distance = Math.hypot(x + .5 - width, y + .5 - height);
                pixels[y * maskWidth + x] = alpha(smoothTransition(distance, radius - feather * .5, feather));
            }
        }
        var mask = new WritableImage(maskWidth, maskHeight);
        mask.getPixelWriter().setPixels(0, 0, maskWidth, maskHeight, PixelFormat.getIntArgbPreInstance(),
                pixels, 0, maskWidth);
        return mask;
    }

    private static int alpha(double weight) {
        return (int) Math.round(255 * weight) << 24;
    }

    static double blurWeight(double normalizedX, double normalizedY) {
        double horizontalWeight = smoothTransition(
                Math.abs(normalizedX - FOCUS_CENTER_X), SHARP_HALF_WIDTH, HORIZONTAL_TRANSITION_WIDTH);
        return Math.max(horizontalWeight, verticalBlurWeight(normalizedY));
    }

    private static Line scopeTick(double x1, double y1, double x2, double y2) {
        var tick = new Line(x1, y1, x2, y2);
        tick.setStroke(Color.web("#c1ddbe"));
        tick.setStrokeWidth(1.5);
        return tick;
    }

    private static double verticalBlurWeight(double normalizedY) {
        return smoothTransition(Math.abs(normalizedY - FOCUS_CENTER_Y), SHARP_HALF_HEIGHT, TRANSITION_WIDTH);
    }

    private static double smoothTransition(double distance, double sharpRadius, double transitionWidth) {
        double progress = Math.clamp((distance - sharpRadius) / transitionWidth, 0, 1);
        return progress * progress * (3 - 2 * progress);
    }
}
