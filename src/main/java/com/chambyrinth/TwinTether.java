package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

/**
 * Glowing braided energy umbilical tether linking a Crimson/Azure Twin-Heart Elite pair,
 * plus the overhead 4-second revival countdown gauge shown while one twin is downed.
 */
final class TwinTether {
    static final double CONTACT_RADIUS = 11.0;
    private static final int SEGMENTS = 18;
    private static final int BEAD_COUNT = 3;

    final GrassEnemy crimson;
    final GrassEnemy azure;
    final Group view = new Group();
    private final Line auraLine = new Line();
    private final Polyline crimsonStrand = new Polyline();
    private final Polyline azureStrand = new Polyline();
    private final Line coreLine = new Line();
    private final Circle crimsonFlare = new Circle(5.5, Color.web("#ff5284", .72));
    private final Circle azureFlare = new Circle(5.5, Color.web("#38deff", .72));
    private final Circle crimsonCore = new Circle(2.8, Color.web("#fff8f0", .95));
    private final Circle azureCore = new Circle(2.8, Color.web("#f0ffff", .95));
    private final Circle[] beads = new Circle[BEAD_COUNT];
    double cooldown;
    private double phase;

    TwinTether(GrassEnemy crimson, GrassEnemy azure) {
        this.crimson = crimson;
        this.azure = azure;
        view.setMouseTransparent(true);

        auraLine.setStroke(Color.web("#ff7ab8", .28));
        auraLine.setStrokeWidth(11);
        auraLine.setStrokeLineCap(StrokeLineCap.ROUND);

        crimsonStrand.setStroke(Color.web("#ff5284", .92));
        crimsonStrand.setStrokeWidth(2.3);
        crimsonStrand.setStrokeLineCap(StrokeLineCap.ROUND);
        crimsonStrand.setStrokeLineJoin(StrokeLineJoin.ROUND);

        azureStrand.setStroke(Color.web("#38deff", .92));
        azureStrand.setStrokeWidth(2.3);
        azureStrand.setStrokeLineCap(StrokeLineCap.ROUND);
        azureStrand.setStrokeLineJoin(StrokeLineJoin.ROUND);

        coreLine.setStroke(Color.web("#fffcf2", .90));
        coreLine.setStrokeWidth(1.5);
        coreLine.setStrokeLineCap(StrokeLineCap.ROUND);

        view.getChildren().addAll(auraLine, crimsonStrand, azureStrand, coreLine,
                crimsonFlare, azureFlare, crimsonCore, azureCore);
        for (int i = 0; i < BEAD_COUNT; i++) {
            beads[i] = new Circle(2.6, Color.web("#fffdf4", .95));
            beads[i].setStroke(Color.web("#ffe072", .85));
            beads[i].setStrokeWidth(1.0);
            view.getChildren().add(beads[i]);
        }
        updateVisual(0, crimson.heartAnchor(), azure.heartAnchor(), false, false, 0);
    }

    /**
     * Updates the braided beam visual.
     * channelDir: 0 = balanced active pair, +1 = crimson channeling into downed azure,
     *            -1 = azure channeling into downed crimson.
     */
    void updateVisual(double dt, Point2D a, Point2D b, boolean active, boolean urgent, int channelDir) {
        view.setVisible(active);
        if (!active) return;
        phase += dt * (urgent ? 12.0 : 6.0);
        double dx = b.getX() - a.getX();
        double dy = b.getY() - a.getY();
        double dist = Math.hypot(dx, dy);
        double nx = dist > 1e-4 ? -dy / dist : 0;
        double ny = dist > 1e-4 ? dx / dist : 1;

        auraLine.setStartX(a.getX());
        auraLine.setStartY(a.getY());
        auraLine.setEndX(b.getX());
        auraLine.setEndY(b.getY());
        double pulse = .5 + .5 * Math.sin(phase * 1.4);
        auraLine.setStroke(urgent
                ? Color.web("#ff5e78", .30 + .22 * pulse)
                : Color.web("#c68eff", .22 + .12 * pulse));
        auraLine.setStrokeWidth(urgent ? 13 + 3 * pulse : 10 + 2 * pulse);

        coreLine.setStartX(a.getX());
        coreLine.setStartY(a.getY());
        coreLine.setEndX(b.getX());
        coreLine.setEndY(b.getY());
        coreLine.setStrokeWidth(urgent ? 2.2 : 1.5);

        var cPts = crimsonStrand.getPoints();
        var aPts = azureStrand.getPoints();
        cPts.clear();
        aPts.clear();
        double maxAmp = Math.min(urgent ? 7.5 : 5.5, dist * .14);
        double turns = Math.max(1.5, Math.min(4.0, dist / 55.0));
        for (int i = 0; i <= SEGMENTS; i++) {
            double t = (double) i / SEGMENTS;
            double bx = a.getX() + dx * t;
            double by = a.getY() + dy * t;
            double env = Math.sin(t * Math.PI);
            double wave = Math.sin(t * Math.PI * 2 * turns - phase * (channelDir == 0 ? 1 : channelDir)) * maxAmp * env;
            cPts.add(bx + nx * wave);
            cPts.add(by + ny * wave);
            aPts.add(bx - nx * wave);
            aPts.add(by - ny * wave);
        }

        double flareScale = (urgent ? 1.15 : .95) + .22 * pulse;
        crimsonFlare.setCenterX(a.getX());
        crimsonFlare.setCenterY(a.getY());
        crimsonFlare.setRadius(5.2 * flareScale);
        crimsonCore.setCenterX(a.getX());
        crimsonCore.setCenterY(a.getY());

        azureFlare.setCenterX(b.getX());
        azureFlare.setCenterY(b.getY());
        azureFlare.setRadius(5.2 * flareScale);
        azureCore.setCenterX(b.getX());
        azureCore.setCenterY(b.getY());

        for (int i = 0; i < BEAD_COUNT; i++) {
            double raw = (phase * (urgent ? .28 : .14) + (double) i / BEAD_COUNT) % 1.0;
            if (raw < 0) raw += 1.0;
            double t = channelDir < 0 ? 1.0 - raw : raw;
            beads[i].setCenterX(a.getX() + dx * t);
            beads[i].setCenterY(a.getY() + dy * t);
            beads[i].setRadius(urgent ? 3.2 : 2.3);
            beads[i].setFill(urgent ? Color.web("#fff6c4") : Color.web("#fffdf4", .92));
        }
    }

    /** True when the player's torso intersects the glowing umbilical segment. */
    static boolean touchesPlayer(Point2D playerFeet, Point2D anchorA, Point2D anchorB) {
        if (playerFeet == null || anchorA == null || anchorB == null) return false;
        Point2D playerCenter = playerFeet.add(0, -14);
        return distanceToSegment(playerCenter, anchorA, anchorB) <= CONTACT_RADIUS;
    }

    static double distanceToSegment(Point2D p, Point2D a, Point2D b) {
        double dx = b.getX() - a.getX();
        double dy = b.getY() - a.getY();
        double lenSq = dx * dx + dy * dy;
        if (lenSq <= 1e-9) return p.distance(a);
        double t = Math.clamp(((p.getX() - a.getX()) * dx + (p.getY() - a.getY()) * dy) / lenSq, 0, 1);
        double projX = a.getX() + dx * t;
        double projY = a.getY() + dy * t;
        return Math.hypot(p.getX() - projX, p.getY() - projY);
    }

    /** Overhead 4-second countdown dial displayed above a downed Twin-Heart Elite. */
    static final class ReviveGauge extends Group {
        private final Circle backing = new Circle(0, 0, 11.5, Color.web("#101c2a", .88));
        private final Circle rim = new Circle(0, 0, 11.5, Color.TRANSPARENT);
        private final Arc progress = new Arc(0, 0, 11.5, 11.5, 90, -360);
        private final Text numeral = new Text();
        private final Color accent;

        ReviveGauge(boolean azure) {
            accent = Color.web(azure ? "#38deff" : "#ff5284");
            setTranslateY(-66);
            setMouseTransparent(true);
            setVisible(false);

            rim.setStroke(accent.deriveColor(0, 1, 1, .45));
            rim.setStrokeWidth(2.0);

            progress.setType(ArcType.OPEN);
            progress.setFill(Color.TRANSPARENT);
            progress.setStroke(Color.web("#ffe072"));
            progress.setStrokeWidth(2.6);
            progress.setStrokeLineCap(StrokeLineCap.ROUND);

            numeral.setFont(Font.font(ChambyrinthApp.pixelFontFamily, 12));
            numeral.setFill(Color.web("#fff7cc"));
            numeral.setTextAlignment(TextAlignment.CENTER);
            numeral.setX(-4);
            numeral.setY(4.5);

            getChildren().addAll(backing, rim, progress, numeral);
        }

        void update(GrassEnemy mob) {
            boolean downed = mob.isTwinDowned();
            setVisible(downed);
            if (!downed) return;
            double remaining = mob.twinReviveRemaining();
            double frac = mob.twinReviveFraction();
            progress.setLength(-360.0 * frac);
            boolean urgent = remaining <= 1.5;
            double pulse = urgent ? (.5 + .5 * Math.sin(mob.time * 18.0)) : 0;
            progress.setStroke(urgent
                    ? (pulse > .5 ? Color.web("#ff5268") : Color.web("#ffe072"))
                    : Color.web("#ffe072"));
            rim.setStroke(urgent ? Color.web("#ff687c", .8) : accent);
            int secs = Math.max(1, (int) Math.ceil(remaining));
            numeral.setText(Integer.toString(secs));
            double scale = urgent ? 1.0 + .12 * pulse : 1.0;
            setScaleX(scale);
            setScaleY(scale);
        }
    }
}
