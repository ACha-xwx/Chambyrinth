package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.util.Comparator;

/** A 2.5-second gravity vortex cast by Vortex Flower elites that pulls the player, nearby mobs and projectiles inward. */
final class GravityVortex {
    static final double DURATION = 2.5;
    static final double RADIUS = 96.0;
    static final double PLAYER_PULL_SPEED = 84.0;
    static final double ENEMY_PULL_SPEED = 92.0;
    static final double ELITE_PULL_SPEED = 50.0;
    static final double BULLET_TURN_RATE = 9.5;
    private static final int FRAME_SIZE = 96;
    private static final int FRAME_COUNT = 6;
    private static final double FPS = 12.0;
    private static final double POP_IN_SECONDS = .22;
    private static final double FADE_OUT_SECONDS = .30;

    final GrassEnemy owner;
    final Point2D center;
    final double radius;
    final Entity entity;
    final ImageView view;
    double elapsed;

    GravityVortex(GrassEnemy owner, Point2D center, Image overlaySheet, GrassBattle.World world) {
        this.owner = owner;
        this.center = center;
        this.radius = RADIUS;
        this.view = new ImageView(overlaySheet);
        view.setSmooth(false);
        view.setMouseTransparent(true);
        view.setFitWidth(radius * 2);
        view.setFitHeight(radius * 2);
        view.setX(-radius);
        view.setY(-radius);
        syncVisual();
        this.entity = world.place(view, center, 6);
    }

    static Point2D chooseCenter(Point2D caster, Point2D target, ArenaGrid grid) {
        if (grid.walkable(target)) return target;
        return grid.cells.stream()
                .map(grid::point)
                .min(Comparator.comparingDouble(point -> point.distance(target)))
                .orElse(caster);
    }

    static double falloff(double distance, double radius) {
        if (distance <= 1e-6 || distance >= radius) return 0;
        double inner = Math.min(1.0, distance / 12.0);
        double outer = 0.45 + 0.55 * (1.0 - distance / radius);
        return inner * outer;
    }

    static Point2D pullVector(Point2D center, double radius, Point2D target, double maxSpeed, double dt) {
        if (dt <= 0) return Point2D.ZERO;
        Point2D toCenter = center.subtract(target);
        double distance = toCenter.magnitude();
        double strength = falloff(distance, radius);
        if (strength <= 0) return Point2D.ZERO;
        double step = Math.min(distance, maxSpeed * strength * dt);
        return toCenter.normalize().multiply(step);
    }

    static double curveAngle(Point2D center, double radius, Point2D position, double angle, double turnRate, double dt) {
        if (dt <= 0) return angle;
        Point2D toCenter = center.subtract(position);
        double distance = toCenter.magnitude();
        if (distance <= 6.0 || distance >= radius) return angle;
        double strength = falloff(distance, radius);
        double desired = Math.atan2(toCenter.getY(), toCenter.getX());
        double delta = desired - angle;
        double wrapped = Math.atan2(Math.sin(delta), Math.cos(delta));
        double maxTurn = turnRate * strength * dt;
        return angle + Math.clamp(wrapped, -maxTurn, maxTurn);
    }

    static Point2D curveDirection(Point2D center, double radius, Point2D position, Point2D direction,
                                  double turnRate, double dt) {
        if (dt <= 0 || direction.magnitude() <= 1e-6) return direction;
        double angle = Math.atan2(direction.getY(), direction.getX());
        double next = curveAngle(center, radius, position, angle, turnRate, dt);
        if (Math.abs(next - angle) <= 1e-9) return direction;
        return new Point2D(Math.cos(next), Math.sin(next));
    }

    Point2D playerPull(Point2D player, double dt) {
        return pullVector(center, radius, player, PLAYER_PULL_SPEED, dt);
    }

    Point2D enemyPull(Point2D feet, boolean elite, double dt) {
        return pullVector(center, radius, feet, elite ? ELITE_PULL_SPEED : ENEMY_PULL_SPEED, dt);
    }

    void curveSeed(SeedBolt bolt, double dt) {
        bolt.angle = curveAngle(center, radius, bolt.position, bolt.angle, BULLET_TURN_RATE, dt);
    }

    boolean advance(double dt) {
        elapsed += dt;
        syncVisual();
        return elapsed + 1e-9 >= DURATION;
    }

    private void syncVisual() {
        int frame = Math.floorMod((int) (elapsed * FPS), FRAME_COUNT);
        view.setViewport(new Rectangle2D(frame * FRAME_SIZE, 0, FRAME_SIZE, FRAME_SIZE));
        double alpha;
        double scale;
        if (elapsed < POP_IN_SECONDS) {
            double t = elapsed / POP_IN_SECONDS;
            alpha = 0.92 * t;
            scale = 0.35 + 0.65 * t;
        } else if (elapsed > DURATION - FADE_OUT_SECONDS) {
            double t = Math.max(0, (DURATION - elapsed) / FADE_OUT_SECONDS);
            alpha = 0.92 * t;
            scale = 0.45 + 0.55 * t;
        } else {
            alpha = 0.92;
            scale = 1.0 + 0.03 * Math.sin(elapsed * 9.0);
        }
        view.setOpacity(alpha);
        view.setScaleX(scale);
        view.setScaleY(scale);
    }
}
