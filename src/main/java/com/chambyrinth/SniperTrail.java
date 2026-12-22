package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;

import java.util.ArrayDeque;
import java.util.Deque;

/** A short-lived light streak drawn along the projectile's swept path. */
final class SniperTrail extends Canvas {
    private static final double LIFETIME = .075;
    private static final Color VIOLET = Color.web("#8060e8");
    private static final Color BLUE = Color.web("#49b4ed");
    private static final Color CORE = Color.web("#edfaff");

    private record Segment(Point2D from, Point2D to, double start, double end) {}

    private final Deque<Segment> segments = new ArrayDeque<>();
    private final double halfSize;

    SniperTrail(double speed) {
        halfSize = Math.ceil(speed * LIFETIME) + 4;
        setWidth(2 * halfSize);
        setHeight(2 * halfSize);
        setMouseTransparent(true);
        setViewOrder(1);
    }

    void record(Point2D from, Point2D to, double start, double end) {
        segments.addLast(new Segment(from, to, start, end));
    }

    boolean redraw(double now) {
        double cutoff = now - LIFETIME;
        while (!segments.isEmpty() && segments.getFirst().end() <= cutoff) segments.removeFirst();
        if (segments.isEmpty()) return false;

        Point2D point = segments.getLast().to();
        setTranslateX(Math.rint(point.getX()) - halfSize);
        setTranslateY(Math.rint(point.getY()) - halfSize);
        GraphicsContext g = getGraphicsContext2D();
        g.clearRect(0, 0, getWidth(), getHeight());
        drawLayer(g, cutoff, VIOLET, 4.2, .32);
        drawLayer(g, cutoff, BLUE, 2.5, .64);
        drawLayer(g, cutoff, CORE, 1.15, .96);
        drawGlint(g, point, cutoff);
        return true;
    }

    private void drawGlint(GraphicsContext g, Point2D point, double cutoff) {
        Segment newest = segments.getLast();
        Point2D direction = newest.to().subtract(newest.from());
        double freshness = Math.clamp((newest.end() - cutoff) / LIFETIME, 0, 1);
        Segment oldest = segments.getFirst();
        double kept = (Math.max(cutoff, oldest.start()) - oldest.start()) / (oldest.end() - oldest.start());
        double length = Math.min(9, point.distance(oldest.from().interpolate(oldest.to(), kept)));
        if (length < 2 || direction.magnitude() < 1e-6) return;

        g.save();
        g.translate(point.getX() - getTranslateX(), point.getY() - getTranslateY());
        g.rotate(Math.toDegrees(Math.atan2(direction.getY(), direction.getX())));
        g.scale(length / 9, freshness);
        // Draw the small highlights behind the tip with an asymmetrical taper.
        g.setFill(fade(VIOLET, .90, freshness));
        g.fillPolygon(new double[]{-9, -5, -1, -4.5}, new double[]{-2.65, -2.25, -.45, -1.25}, 4);
        g.setFill(fade(BLUE, .95, freshness));
        g.fillPolygon(new double[]{-7, -3.5, -.5, -4}, new double[]{1.8, 1.85, .35, .95}, 4);
        g.setFill(fade(CORE, .90, freshness));
        g.fillPolygon(new double[]{-5.5, -2.7, 0, -2.9}, new double[]{0, -.75, 0, .65}, 4);
        g.restore();
    }

    private void drawLayer(GraphicsContext g, double cutoff, Color color, double width, double opacity) {
        for (Segment segment : segments) {
            double start = Math.max(cutoff, segment.start());
            double fraction = (start - segment.start()) / (segment.end() - segment.start());
            Point2D from = segment.from().interpolate(segment.to(), fraction);
            double x1 = from.getX() - getTranslateX(), y1 = from.getY() - getTranslateY();
            double x2 = segment.to().getX() - getTranslateX(), y2 = segment.to().getY() - getTranslateY();
            double fadeStart = Math.clamp((start - cutoff) / LIFETIME, 0, 1);
            double fadeEnd = Math.clamp((segment.end() - cutoff) / LIFETIME, 0, 1);
            double length = Math.hypot(x2 - x1, y2 - y1);
            if (length < 1e-6) continue;
            double nx = (y1 - y2) * width / (2 * length);
            double ny = (x2 - x1) * width / (2 * length);
            g.setFill(new LinearGradient(x1, y1, x2, y2, false, CycleMethod.NO_CYCLE,
                    new Stop(0, fade(color, opacity, fadeStart)),
                    new Stop(.5, fade(color, opacity, (fadeStart + fadeEnd) * .5)),
                    new Stop(1, fade(color, opacity, fadeEnd))));
            g.fillPolygon(new double[]{x1 + nx * fadeStart, x2 + nx * fadeEnd,
                            x2 - nx * fadeEnd, x1 - nx * fadeStart},
                    new double[]{y1 + ny * fadeStart, y2 + ny * fadeEnd,
                            y2 - ny * fadeEnd, y1 - ny * fadeStart}, 4);
        }
    }

    private static Color fade(Color color, double opacity, double freshness) {
        return color.deriveColor(0, 1, 1, opacity * freshness * freshness);
    }
}
