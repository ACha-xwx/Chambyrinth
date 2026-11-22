package com.chambyrinth;

import javafx.geometry.Rectangle2D;
import javafx.scene.image.ImageView;

/** A native-pixel loop sampled from the gameplay clock. No independent JavaFX timer. */
final class MeadowFx {
    final ImageView view;
    private final Rectangle2D[] frames;

    MeadowFx(String id,int size) {
        view=PixelFxLayer.sprite(id);
        view.setFitWidth(size);
        view.setPreserveRatio(true);
        frames=PixelFxLayer.strip(id).frames();
    }

    void sample(double phase) {
        view.setViewport(frames[(int)(frames.length*(phase-Math.floor(phase)))]);
    }
}
