package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import javafx.geometry.Point2D;
import javafx.scene.image.ImageView;

import java.util.function.BiPredicate;

/** Shared pool animation and player exposure. Only crates apply area damage on a tick. */
final class AcidPool {
    static final int RADIUS = 38;
    private static final double TICK_SECONDS = .65;
    final Point2D at;
    final Entity entity;
    private final ImageView view;
    private double remaining = MeadowStudyRoom.POISON_SECONDS;
    private double untilTick;

    AcidPool(Point2D at, GrassBattle.World world) {
        this.at = at;
        var strip = PixelFxLayer.strip(FloorHazard.POISON_EFFECT);
        view = PixelFxLayer.sprite(FloorHazard.POISON_EFFECT);
        entity = world.place(view, at.subtract(strip.originX(), strip.originY()), 4);
    }

    boolean advance(double dt) {
        if (expired() || !Double.isFinite(dt) || dt <= 0) return false;
        remaining = Math.max(0, remaining - dt);
        if (remaining < 1e-9) remaining = 0;
        var frames = PixelFxLayer.strip(FloorHazard.POISON_EFFECT).frames();
        int frame = (int) ((1 - remaining / MeadowStudyRoom.POISON_SECONDS) * (frames.length - 1));
        view.setViewport(frames[frame]);
        untilTick -= dt;
        if (untilTick > 1e-9 || expired()) return false;
        untilTick = TICK_SECONDS;
        return true;
    }

    boolean reaches(Point2D player, BiPredicate<Point2D, Point2D> visible) {
        return player.distance(at) <= RADIUS && visible.test(at, player);
    }

    boolean expired() { return remaining == 0; }
}
