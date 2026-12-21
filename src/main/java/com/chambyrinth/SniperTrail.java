package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;

import java.util.ArrayDeque;
import java.util.Deque;

/** A short-lived light streak drawn along the projectile's swept path. */
final class SniperTrail extends Canvas {
    private static final double LIFETIME = .18;
    private static final Color HALO = Color.web("#f47a30");
    private static final Color AMBER = Color.web("#ffba57");
    private static final Color CORE = Color.web("#fff3cf");

    private record Segment(Point2D from, Point2D to, double start, double end) {}

    private final Deque<Segment> segments = new ArrayDeque<>();
    private final double halfSize;

    SniperTrail(double speed) {
        halfSize = Math.ceil(speed * LIFETIME) + 6;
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
        g.setLineCap(StrokeLineCap.BUTT);
        drawLayer(g, cutoff, HALO, 6, .20);
        drawLayer(g, cutoff, AMBER, 2.8, .72);
        drawLayer(g, cutoff, CORE, 1.15, .98);
        return true;
    }

    private void drawLayer(GraphicsContext g, double cutoff, Color color, double width, double opacity) {
        g.setLineWidth(width);
        for (Segment segment : segments) {
            double start = Math.max(cutoff, segment.start());
            double fraction = (start - segment.start()) / (segment.end() - segment.start());
            Point2D from = segment.from().interpolate(segment.to(), fraction);
            double x1 = from.getX() - getTranslateX(), y1 = from.getY() - getTranslateY();
            double x2 = segment.to().getX() - getTranslateX(), y2 = segment.to().getY() - getTranslateY();
            double fadeStart = (start - cutoff) / LIFETIME;
            double fadeEnd = (segment.end() - cutoff) / LIFETIME;
            g.setStroke(new LinearGradient(x1, y1, x2, y2, false, CycleMethod.NO_CYCLE,
                    new Stop(0, fade(color, opacity, fadeStart)),
                    new Stop(.5, fade(color, opacity, (fadeStart + fadeEnd) * .5)),
                    new Stop(1, fade(color, opacity, fadeEnd))));
            g.strokeLine(x1, y1, x2, y2);
        }
    }

    private static Color fade(Color color, double opacity, double freshness) {
        double t = Math.clamp(freshness, 0, 1);
        return color.deriveColor(0, 1, 1, opacity * t * t);
    }
}
