package com.chambyrinth;

import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.image.ImageView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class TreeOcclusionTest {
    @BeforeAll static void startFx() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) { }
    }

    private static void onFx(Runnable action) throws Exception {
        var task = new FutureTask<Void>(action, null);
        Platform.runLater(task);
        task.get(5, TimeUnit.SECONDS);
    }

    @Test void onlyFadesWhenAnEnemyBehindTheTreeIntersectsItsCrown() {
        var crown = new javafx.geometry.Rectangle2D(100, 100, 62, 53);
        assertTrue(TreeOcclusion.obscures(crown, 174, new Point2D(130, 140)));
        assertFalse(TreeOcclusion.obscures(crown, 174, new Point2D(220, 140)));
        assertFalse(TreeOcclusion.obscures(crown, 174, new Point2D(130, 180)));
        assertFalse(TreeOcclusion.obscures(crown, 174, new Point2D(130, 80)));
    }

    @Test void playerBehindTheTreeFadesItAndMovingInFrontRestoresIt() throws Exception {
        var sprite = new ImageView();
        sprite.setFitWidth(62);
        sprite.setFitHeight(74);
        var occlusion = new TreeOcclusion();
        occlusion.track(sprite, 100, 100, 174);

        onFx(() -> occlusion.update(List.of(), new Point2D(130, 140), .6));
        assertEquals(.32, sprite.getOpacity(), .01);
        onFx(() -> occlusion.update(List.of(), new Point2D(130, 180), .6));
        assertTrue(sprite.getOpacity() > .98);
    }

    @Test void treeFadesSmoothlyAndReturnsToFullOpacityAfterEnemyMovesAway() throws Exception {
        var sprite = new ImageView();
        sprite.setFitWidth(62);
        sprite.setFitHeight(74);
        var occlusion = new TreeOcclusion();
        occlusion.track(sprite, 100, 100, 174);

        onFx(() -> occlusion.update(List.of(new Point2D(130, 140)), .1));
        assertTrue(sprite.getOpacity() < 1 && sprite.getOpacity() > .32);

        onFx(() -> occlusion.update(List.of(new Point2D(130, 140)), .6));
        assertEquals(.32, sprite.getOpacity(), .01);

        onFx(() -> occlusion.update(List.of(), .4));
        assertTrue(sprite.getOpacity() > .98);
    }
}
