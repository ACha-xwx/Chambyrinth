package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import java.util.Objects;

final class SlimeFireRingView {
    private static final Image FLAMES = new Image(Objects.requireNonNull(
            SlimeFireRingView.class.getResource("/art/pixelfx/fire/slime-ring-flames.png")).toExternalForm());
    private static final Color GLOW = Color.web("#fa5723", .20), COALS = Color.web("#a3361c", .85),
            GOLD = Color.web("#ffc44b"), ASH = Color.web("#ff8734");
    private static final int SITES = 128, FRAMES = 12, WIDTH = 20, HEIGHT = 26;

    static void draw(GraphicsContext floor, GraphicsContext air, Point2D origin, double active, double particles) {
        double radius = SlimeSpecials.ringRadius(active);
        double charge = Math.clamp(1 + active / SlimeSpecials.WARNING, 0, 1);
        double heat = active < 0 ? .12 + .36 * charge * charge : 1 - .40 * Math.clamp((active - 1) / .08, 0, 1);
        clipToArena(floor);
        clipToArena(air);
        double left = origin.getX() - radius, top = origin.getY() - radius;
        floor.setStroke(GLOW);
        floor.setLineWidth(active < 0 ? 4 : 9);
        floor.strokeOval(left, top, 2 * radius, 2 * radius);
        floor.setStroke(COALS);
        floor.setLineWidth(active < 0 ? 2 : 4);
        floor.strokeOval(left, top, 2 * radius, 2 * radius);
        floor.setStroke(GOLD);
        floor.setLineWidth(1);
        floor.strokeOval(left, top, 2 * radius, 2 * radius);

        int tick = (int)Math.floor((active + SlimeSpecials.WARNING) * 24);
        for (int i = 0; i < SITES; i++) {
            // Interleave additional flames as the perimeter opens, without sliding existing roots.
            int stride = Integer.lowestOneBit(i | SITES);
            double spacing = (2 * Math.PI) * radius * stride / SITES;
            double growth = Math.clamp((spacing - 4) / 5, 0, 1);
            if (growth == 0) continue;
            double angle = (2 * Math.PI) * (i + .16 * Math.sin(i * 2.3)) / SITES;
            double yDir = Math.sin(angle);
            double rootRadius = radius + 2 * Math.sin(i * 4.15) * heat;
            double x = Math.rint(origin.getX() + rootRadius * Math.cos(angle));
            double y = Math.rint(origin.getY() + rootRadius * yDir);
            if (x*x + y*y > SlimeEncounter.EDGE * SlimeEncounter.EDGE) continue;
            var g = yDir < 0 ? floor : air;
            int frame = (tick + i * 7 + i / 3) % FRAMES;
            int variant = (i + i / 7) % 4;
            double scale = (1.12 + .35 * Math.sin(i * 1.83) + .12 * yDir) * heat * growth;
            int w = Math.max(2, (int)Math.round(WIDTH * scale));
            int h = Math.max(2, (int)Math.round(HEIGHT * scale));
            g.drawImage(FLAMES, frame * WIDTH, variant * HEIGHT, WIDTH, HEIGHT,
                    x - Math.round(w * .5), y - Math.round(h * 22.0 / HEIGHT), w, h);
            if (active >= 0 && i % 3 == 0 && (i * 37 % SITES) < SITES * particles) {
                double rise = ((tick + i * 7 + i / 4) % 17) / 17.0;
                g.setFill(rise < .45 ? GOLD : ASH);
                g.fillRect(x + Math.rint(Math.sin(angle + rise * 3) * 4),
                        y - Math.rint(h * (.50 + rise * .65)), rise < .55 ? 2 : 1, 2);
            }
        }
        air.restore();
        floor.restore();
    }

    private static void clipToArena(GraphicsContext g) {
        double edge = SlimeEncounter.EDGE;
        g.save();
        g.beginPath();
        g.arc(0, 0, edge, edge, 0, 360);
        g.closePath();
        g.clip();
        g.beginPath();
    }
}
