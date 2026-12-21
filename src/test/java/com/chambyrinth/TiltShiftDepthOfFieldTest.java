package com.chambyrinth;

import com.almasb.fxgl.app.scene.GameScene;
import com.almasb.fxgl.app.scene.GameView;
import com.almasb.fxgl.entity.GameWorld;
import com.almasb.fxgl.physics.PhysicsWorld;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.SnapshotParameters;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import org.junit.jupiter.api.Test;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class TiltShiftDepthOfFieldTest {
    @Test void disablingDepthOfFieldAlsoDisablesItsCustomViewportClip() {
        assertTrue(TiltShiftDepthOfField.depthOfFieldActive(true, .01));
        assertFalse(TiltShiftDepthOfField.depthOfFieldActive(true, 0));
        assertFalse(TiltShiftDepthOfField.depthOfFieldActive(false, .58));
    }

    @Test void focusBandIsUntouchedAndBothScreenEdgesReachFullBlur() {
        assertEquals(0, TiltShiftDepthOfField.blurWeight(.5, .36), 1e-9);
        assertEquals(0, TiltShiftDepthOfField.blurWeight(.5, .56), 1e-9);
        assertTrue(TiltShiftDepthOfField.blurWeight(.5, 0) > .99);
        assertTrue(TiltShiftDepthOfField.blurWeight(.5, 1) > .99);
        assertTrue(TiltShiftDepthOfField.blurWeight(.5, .26) > .4);
    }

    @Test void focusFallsOffTowardHorizontalEdgesAndCorners() {
        assertEquals(0, TiltShiftDepthOfField.blurWeight(.5, .46), 1e-9);
        assertTrue(TiltShiftDepthOfField.blurWeight(0, .46) > .99);
        assertTrue(TiltShiftDepthOfField.blurWeight(1, .46) > .99);
        assertTrue(TiltShiftDepthOfField.blurWeight(.05, .30) > .95);
    }
    @Test void savedZeroStrengthKeepsWorldVisibleOnStartupAndResize() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
        var test = new FutureTask<Void>(() -> {
            var prefs = new PlaythroughPreferences().userRoot().node("depth-of-field");
            prefs.putDouble(VisualOptions.Channel.DEPTH_OF_FIELD.key, 0);
            var options = new SettingsStore(prefs).visuals();
            var scene = new GameScene(160, 90, new GameWorld(), new PhysicsWorld(90, 50));
            var effect = new TiltShiftDepthOfField(scene, options);
            effect.setEnabled(false);
            scene.addGameView(new GameView(new Rectangle(240, 135, Color.RED), 0));
            effect.setEnabled(true);

            var world = scene.getContentRoot().getChildren().getFirst();
            var snapshot = new SnapshotParameters();
            snapshot.setViewport(new Rectangle2D(0, 0, 240, 135));
            assertEquals(Color.RED, world.snapshot(snapshot, null).getPixelReader().getColor(80, 45));

            scene.getViewport().setWidth(240);
            scene.getViewport().setHeight(135);
            assertEquals(Color.RED, world.snapshot(snapshot, null).getPixelReader().getColor(200, 110));
            return null;
        });
        Platform.runLater(test);
        test.get(10, TimeUnit.SECONDS);
    }

    @Test void scopeMovesTheClearAreaAndFrameEvenWhenDepthOfFieldIsOff() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
        var test = new FutureTask<Void>(() -> {
            var prefs = new PlaythroughPreferences().userRoot().node("sniper-scope");
            prefs.putDouble(VisualOptions.Channel.DEPTH_OF_FIELD.key, 0);
            var scene = new GameScene(640, 360, new GameWorld(), new PhysicsWorld(90, 50));
            var effect = new TiltShiftDepthOfField(scene, new SettingsStore(prefs).visuals());
            scene.addGameView(new GameView(new Rectangle(640, 360, Color.BLACK), 0));
            for (int x : new int[]{115, 435}) {
                var stripe = new Rectangle(1, 360, Color.WHITE);
                stripe.setX(x);
                scene.addGameView(new GameView(stripe, 1));
            }
            var world = scene.getContentRoot().getChildren().getFirst();
            var snapshot = new SnapshotParameters();
            snapshot.setViewport(new Rectangle2D(0, 0, 640, 360));

            effect.setScopeCenter(new Point2D(100, 140));
            var frame = scene.getContentRoot().lookup("#sniper-scope");
            assertTrue(frame.isVisible());
            assertEquals(100, frame.getTranslateX());
            var pixels = world.snapshot(snapshot, null).getPixelReader();
            assertEquals(Color.WHITE, pixels.getColor(115, 140));
            assertTrue(pixels.getColor(435, 140).getBrightness() < .5);

            effect.setScopeCenter(new Point2D(420, 140));
            assertEquals(420, frame.getTranslateX());
            pixels = world.snapshot(snapshot, null).getPixelReader();
            assertEquals(Color.WHITE, pixels.getColor(435, 140));
            assertTrue(pixels.getColor(115, 140).getBrightness() < .5);

            effect.setScopeCenter(null);
            assertFalse(frame.isVisible());
            assertEquals(Color.WHITE, world.snapshot(snapshot, null).getPixelReader().getColor(115, 140));
            return null;
        });
        Platform.runLater(test);
        test.get(10, TimeUnit.SECONDS);
    }
}
