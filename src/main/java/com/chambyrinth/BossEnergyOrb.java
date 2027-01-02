package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/** Shared half-HP full-energy orb placement, pickup motion, and unmistakable pixel rendering for all bosses. */
final class BossEnergyOrb {
    static final int FULL_ENERGY_REFILL = 340;
    private static final double PICKUP_RADIUS = 18;
    private static final double MAGNET_RADIUS = 34;
    private static final double MAGNET_SPEED = 148;
    private static final double SPAWN_OFFSET = 76;

    private static final Color INK = Color.web("#050A14");
    private static final Color GOLD = Color.web("#FFE080");
    private static final Color GOLD_HI = Color.web("#FFFCE8");
    private static final Color GOLD_MID = Color.web("#F0A830");
    private static final Color GOLD_SHADE = Color.web("#B36B1E");
    private static final Color CYAN_HI = Color.web("#9CF7FF");
    private static final Color CYAN = Color.web("#58E6FF");
    private static final Color CYAN_RIM = Color.web("#25A4D8");
    private static final Color CYAN_SHADE = Color.web("#186B99");
    private static final Color CORE_DEEP = Color.web("#0F314D");
    private static final Color CORE_MID = Color.web("#18527D");
    private static final Color CORE_GLOW = Color.web("#297AA8");

    private static final String[] BOLT_GLYPH = {
            ".....KKKK..",
            "....KWWFK..",
            "...KWWFFK..",
            "..KWWFFKK..",
            ".KWWFFKKKK.",
            "KWWFFFFHMK.",
            "KKKKKFFMK..",
            "....KFFMK..",
            "...KFFMK...",
            "..KMMKK....",
            "...KK......"
    };

    private BossEnergyOrb() {}

    /** Picks a reachable, clearly visible arena spot outside magnet range so players clearly see and grab the orb. */
    static Point2D spawnPoint(Point2D playerLocal, double arenaRadius, double minBossClearance) {
        double maxRadius = Math.max(minBossClearance + 16, arenaRadius - 24);
        if (playerLocal == null || !Double.isFinite(playerLocal.getX()) || !Double.isFinite(playerLocal.getY())) {
            return new Point2D(0, Math.min(maxRadius, Math.max(minBossClearance + 22, 84)));
        }
        double dist = playerLocal.magnitude();
        Point2D candidate;
        if (dist >= minBossClearance + 58) {
            // Pull clearly inward toward center so it lands in front of the player outside MAGNET_RADIUS.
            double targetRadius = Math.max(minBossClearance, dist - SPAWN_OFFSET);
            candidate = playerLocal.normalize().multiply(targetRadius);
        } else if (dist > 1) {
            // Player is close to the boss: offset tangentially so the orb sits cleanly outside MAGNET_RADIUS.
            Point2D unit = playerLocal.normalize();
            Point2D tangent = new Point2D(-unit.getY(), unit.getX());
            candidate = unit.multiply(Math.max(dist, minBossClearance + 16)).add(tangent.multiply(SPAWN_OFFSET));
        } else {
            candidate = new Point2D(0, minBossClearance + 22);
        }
        double cDist = candidate.magnitude();
        if (cDist < minBossClearance) {
            Point2D dir = cDist > 1e-6 ? candidate.normalize() : new Point2D(0, 1);
            candidate = dir.multiply(minBossClearance + 12);
        } else if (cDist > maxRadius) {
            candidate = candidate.normalize().multiply(maxRadius);
        }
        // Final safeguard: if clamping pushed the orb near the player, rotate tangentially along the arena ring.
        if (candidate.distance(playerLocal) < MAGNET_RADIUS + 20 && candidate.magnitude() > 1e-6) {
            double r = Math.min(maxRadius, Math.max(minBossClearance + 8, candidate.magnitude()));
            double ang = Math.atan2(playerLocal.getY(), playerLocal.getX()) + Math.toRadians(55);
            candidate = new Point2D(Math.cos(ang) * r, Math.sin(ang) * r);
        }
        return candidate;
    }

    /** Steps gentle magnetic attraction toward the player; returns null once collected. */
    static Point2D stepPickup(Point2D orb, Point2D playerLocal, double dt) {
        if (orb == null || playerLocal == null) return orb;
        double dist = orb.distance(playerLocal);
        if (dist <= PICKUP_RADIUS) return null;
        if (dist <= MAGNET_RADIUS && Double.isFinite(dt) && dt > 0) {
            double step = Math.min(dist, MAGNET_SPEED * dt);
            Point2D next = orb.add(playerLocal.subtract(orb).normalize().multiply(step));
            return next.distance(playerLocal) <= PICKUP_RADIUS ? null : next;
        }
        return orb;
    }

    /** Draws both floor beacon and floating lightning-core orb on boss canvases whose origin is arena center. */
    static void draw(GraphicsContext floor, GraphicsContext air, Point2D pos, double clock) {
        if (pos == null) return;
        drawFloor(floor, pos, clock);
        drawAir(air, pos, clock);
    }

    static void drawFloor(GraphicsContext floor, Point2D pos, double clock) {
        if (floor == null || pos == null) return;
        double x = Math.rint(pos.getX());
        double y = Math.rint(pos.getY());
        double pulse = (clock * 1.15) % 1.0;

        // Stepped pixel ground shadow beneath the hovering orb (no anti-aliased ovals).
        floor.setFill(Color.web("#050A14", 0.44));
        floor.fillRect(x - 5, y + 4, 11, 1);
        floor.fillRect(x - 7, y + 5, 15, 2);
        floor.fillRect(x - 5, y + 7, 11, 1);

        // Foreshortened ground-plane cyan beacon ellipses so the orb reads clearly on grass, wood, or stone.
        pixelEllipse(floor, x, y + 5, 11, 5, Color.web("#58E6FF", 0.78));
        pixelEllipse(floor, x, y + 5, 8, 3.5, Color.web("#B8FAFF", 0.46));

        // Expanding subtle radar ripple in ground perspective.
        double rippleRx = 11 + pulse * 9;
        double rippleAlpha = (1.0 - pulse) * 0.62;
        if (rippleAlpha > 0.04) {
            pixelEllipse(floor, x, y + 5, rippleRx, rippleRx * 0.46, Color.web("#7CF2FF", rippleAlpha));
        }
    }

    static void drawAir(GraphicsContext air, Point2D pos, double clock) {
        if (air == null || pos == null) return;
        double cx = Math.rint(pos.getX());
        double cy = Math.rint(pos.getY() - 7 + Math.sin(clock * 5.0) * 2.2);

        // Soft pixel-stepped electric cyan halo behind the sphere.
        fillPixelCircle(air, cx, cy, 10, Color.web("#58E6FF", 0.20 + 0.08 * Math.sin(clock * 8.0)));

        // Odd-symmetric pixel energy sphere (19x19 logical px): dark ink outline + electric cyan rim + deep core.
        fillPixelCircle(air, cx, cy, 9, INK);
        fillPixelCircle(air, cx, cy, 8, CYAN_SHADE);
        drawRimArc(air, cx, cy, 8);
        fillPixelCircle(air, cx, cy, 7, CORE_DEEP);
        fillPixelCircle(air, cx, cy, 6, CORE_MID);

        // Pulsing inner core glow and top-left glass specular gleam.
        double glowAlpha = 0.46 + 0.22 * Math.sin(clock * 8.5);
        fillPixelCircle(air, cx, cy, 4, Color.web("#297AA8", glowAlpha));
        air.setFill(CYAN_HI);
        air.fillRect(cx - 4, cy - 5, 2, 1);
        air.fillRect(cx - 5, cy - 4, 1, 2);

        // High-contrast white-gold HUD lightning bolt centered inside the dark-cyan sphere.
        double bx = cx - 5;
        double by = cy - 5;
        for (int row = 0; row < BOLT_GLYPH.length; row++) {
            String line = BOLT_GLYPH[row];
            for (int col = 0; col < line.length(); col++) {
                Color pixel = switch (line.charAt(col)) {
                    case 'K' -> INK;
                    case 'W' -> GOLD_HI;
                    case 'F' -> GOLD;
                    case 'H' -> GOLD_MID;
                    case 'M' -> GOLD_SHADE;
                    default -> null;
                };
                if (pixel != null) {
                    air.setFill(pixel);
                    air.fillRect(bx + col, by + row, 1, 1);
                }
            }
        }

        // Three cleanly detached orbiting electric spark pixels with symmetric 1px dark outlines.
        for (int i = 0; i < 3; i++) {
            double ang = clock * 3.6 + i * (Math.PI * 2.0 / 3.0);
            double sx = Math.rint(cx + Math.cos(ang) * 14.0);
            double sy = Math.rint(cy + Math.sin(ang) * 10.5);
            air.setFill(INK);
            air.fillRect(sx - 1, sy - 1, 3, 3);
            air.setFill(i == 0 ? GOLD_HI : CYAN_HI);
            air.fillRect(sx, sy, 1, 1);
        }
    }

    private static void fillPixelCircle(GraphicsContext g, double cx, double cy, int r, Color color) {
        g.setFill(color);
        int limit = r * r + r / 2;
        for (int dy = -r; dy <= r; dy++) {
            int rem = limit - dy * dy;
            if (rem < 0) continue;
            int half = (int) Math.floor(Math.sqrt(rem));
            g.fillRect(cx - half, cy + dy, half * 2 + 1, 1);
        }
    }

    private static void drawRimArc(GraphicsContext g, double cx, double cy, int r) {
        int outer = r * r + r / 2;
        int inner = (r - 1) * (r - 1) + (r - 1) / 2;
        for (int dy = -r; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                int d2 = dx * dx + dy * dy;
                if (d2 <= outer && d2 > inner) {
                    Color rim = dx + dy <= -5 ? CYAN_HI : dx + dy <= 1 ? CYAN : dx + dy <= 5 ? CYAN_RIM : CYAN_SHADE;
                    g.setFill(rim);
                    g.fillRect(cx + dx, cy + dy, 1, 1);
                }
            }
        }
    }

    private static void pixelEllipse(GraphicsContext g, double cx, double cy, double rx, double ry, Color color) {
        if (rx < 1 || ry < 1) return;
        g.setFill(color);
        int steps = Math.max(24, (int) Math.ceil(2 * Math.PI * Math.max(rx, ry) * 1.4));
        int prevX = Integer.MIN_VALUE, prevY = Integer.MIN_VALUE;
        for (int i = 0; i < steps; i++) {
            double ang = (Math.PI * 2.0 * i) / steps;
            int px = (int) Math.rint(cx + Math.cos(ang) * rx);
            int py = (int) Math.rint(cy + Math.sin(ang) * ry);
            if (px != prevX || py != prevY) {
                g.fillRect(px, py, 1, 1);
                prevX = px;
                prevY = py;
            }
        }
    }
}
