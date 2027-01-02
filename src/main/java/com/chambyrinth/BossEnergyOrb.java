package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/** Shared half-HP full-energy orb placement, pickup motion, and unmistakable pixel rendering for all bosses. */
final class BossEnergyOrb {
    static final int FULL_ENERGY_REFILL = 340;
    private static final double PICKUP_RADIUS = 18;
    private static final double MAGNET_RADIUS = 52;
    private static final double MAGNET_SPEED = 148;

    private static final Color INK = Color.web("#050A14");
    private static final Color GOLD = Color.web("#FFE080");
    private static final Color GOLD_HI = Color.web("#FFFCE4");
    private static final Color GOLD_MID = Color.web("#E6A43C");
    private static final Color GOLD_SHADE = Color.web("#8E521C");
    private static final Color CYAN = Color.web("#58E6FF");
    private static final Color CYAN_DEEP = Color.web("#143954");
    private static final Color CYAN_CORE = Color.web("#2589B8");

    private static final String[] BOLT_GLYPH = {
            "....KKKK..",
            "...KWHFK..",
            "..KWHFFK..",
            ".KWHFFKKKK",
            "KWHFFFFMDK",
            "KKKKFFMDK.",
            "...KFFDK..",
            "..KFFDK...",
            ".KMDKK....",
            "..KK......"
    };

    private BossEnergyOrb() {}

    /** Picks a reachable, clearly visible arena spot between the player and center, clear of the boss body. */
    static Point2D spawnPoint(Point2D playerLocal, double arenaRadius, double minBossClearance) {
        double maxRadius = Math.max(minBossClearance + 16, arenaRadius - 24);
        if (playerLocal == null || !Double.isFinite(playerLocal.getX()) || !Double.isFinite(playerLocal.getY())) {
            return new Point2D(0, Math.min(maxRadius, Math.max(minBossClearance + 22, 84)));
        }
        double dist = playerLocal.magnitude();
        Point2D candidate;
        if (dist >= minBossClearance + 46) {
            // 40px toward the arena center from the player so it sits directly in view.
            candidate = playerLocal.subtract(playerLocal.normalize().multiply(40));
        } else if (dist > 1) {
            // Player is right next to the boss: offset tangentially to a safe reachable spot.
            Point2D unit = playerLocal.normalize();
            Point2D tangent = new Point2D(-unit.getY(), unit.getX());
            candidate = unit.multiply(Math.max(dist, minBossClearance + 14)).add(tangent.multiply(44));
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

        // Crisp dark ground shadow beneath floating orb.
        floor.setFill(Color.web("#050A14", 0.48));
        floor.fillOval(x - 10, y + 3, 20, 7);

        // Steady inner cyan-gold floor ring so the pickup stands out on grass, planks, or stone.
        pixelRing(floor, x, y + 2, 11, 2, Color.web("#FFE080", 0.85));
        pixelRing(floor, x, y + 2, 8, 1, Color.web("#58E6FF", 0.72));

        // Expanding subtle radar pulse ring for instant peripheral recognition.
        double rippleR = 11 + pulse * 10;
        double rippleAlpha = (1.0 - pulse) * 0.65;
        if (rippleAlpha > 0.04) {
            pixelRing(floor, x, y + 2, rippleR, 1, Color.web("#58E6FF", rippleAlpha));
        }
    }

    static void drawAir(GraphicsContext air, Point2D pos, double clock) {
        if (air == null || pos == null) return;
        double cx = Math.rint(pos.getX());
        double cy = Math.rint(pos.getY() - 6 + Math.sin(clock * 5.2) * 2.5);

        // Soft outer aura behind the orb.
        air.setFill(Color.web("#58E6FF", 0.24 + 0.10 * Math.sin(clock * 8.0)));
        air.fillRect(cx - 10, cy - 8, 20, 16);
        air.fillRect(cx - 8, cy - 10, 16, 20);

        // Octagonal dark-ink outline (18x18 world px = 36x36 screen px at 2x zoom).
        fillOctagon(air, cx, cy, 9, INK);
        // Beveled warm-brass gold frame.
        fillOctagon(air, cx, cy, 8, GOLD_SHADE);
        air.setFill(GOLD);
        air.fillRect(cx - 5, cy - 8, 10, 2);
        air.fillRect(cx - 8, cy - 5, 2, 10);
        air.fillRect(cx - 7, cy - 7, 2, 2);
        air.fillRect(cx + 5, cy - 7, 2, 2);
        air.setFill(GOLD_MID);
        air.fillRect(cx + 6, cy - 5, 2, 10);
        air.fillRect(cx - 5, cy + 6, 10, 2);

        // Radiant cyan energy core inside the casing.
        fillOctagon(air, cx, cy, 6, CYAN_DEEP);
        fillOctagon(air, cx, cy, 5, CYAN_CORE);
        air.setFill(Color.web("#7CF2FF", 0.48 + 0.22 * Math.sin(clock * 9.0)));
        air.fillRect(cx - 3, cy - 4, 6, 8);

        // Canonical HUD lightning bolt icon centered on the core.
        double bx = cx - 5;
        double by = cy - 5;
        for (int row = 0; row < BOLT_GLYPH.length; row++) {
            String line = BOLT_GLYPH[row];
            for (int col = 0; col < line.length(); col++) {
                Color pixel = switch (line.charAt(col)) {
                    case 'K' -> INK;
                    case 'W' -> GOLD_HI;
                    case 'H' -> GOLD;
                    case 'F' -> GOLD_MID;
                    case 'M' -> Color.web("#CC802C");
                    case 'D' -> GOLD_SHADE;
                    default -> null;
                };
                if (pixel != null) {
                    air.setFill(pixel);
                    air.fillRect(bx + col, by + row, 1, 1);
                }
            }
        }

        // Three crisp orbiting electric spark pixels.
        for (int i = 0; i < 3; i++) {
            double ang = clock * 3.8 + i * (Math.PI * 2.0 / 3.0);
            double sx = Math.rint(cx + Math.cos(ang) * 12);
            double sy = Math.rint(cy + Math.sin(ang) * 9);
            air.setFill(INK);
            air.fillRect(sx - 1, sy - 1, 3, 3);
            air.setFill(i == 0 ? GOLD_HI : CYAN);
            air.fillRect(sx, sy, 2, 2);
        }
    }

    private static void fillOctagon(GraphicsContext g, double cx, double cy, int r, Color color) {
        g.setFill(color);
        int cut = Math.max(1, r / 3);
        for (int dy = -r; dy < r; dy++) {
            int inset = Math.max(0, Math.abs(dy) - (r - cut));
            int w = 2 * (r - inset);
            if (w > 0) g.fillRect(cx - (r - inset), cy + dy, w, 1);
        }
    }

    private static void pixelRing(GraphicsContext g, double cx, double cy, double radius, int size, Color color) {
        int r = (int) Math.round(radius);
        g.setFill(color);
        for (int x = 0; x <= r * 0.7072; x++) {
            int y = (int) Math.round(Math.sqrt(Math.max(0, r * r - x * x)));
            for (int i = 0; i < 4; i++) {
                int sx = (i & 1) == 0 ? 1 : -1;
                int sy = i < 2 ? 1 : -1;
                g.fillRect(Math.rint(cx + sx * x), Math.rint(cy + sy * y), size, size);
                g.fillRect(Math.rint(cx + sx * y), Math.rint(cy + sy * x), size, size);
            }
        }
    }
}
