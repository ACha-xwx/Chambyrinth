package cn.zheguang.demo;

/** World-space rectangle shared by movement and swept projectile collisions. */
record SolidBounds(double x, double y, double width, double height) {
    boolean overlaps(SolidBounds other) {
        return x < other.x + other.width && x + width > other.x
                && y < other.y + other.height && y + height > other.y;
    }

    boolean contains(double px, double py) {
        return px >= x && px <= x + width && py >= y && py <= y + height;
    }

    // Fraction of a displacement at first contact. A miss is positive infinity.
    double hit(double px, double py, double dx, double dy) {
        double near = 0, far = 1;
        if (dx == 0) {
            if (px < x || px > x + width) return Double.POSITIVE_INFINITY;
        } else {
            double a = (x - px) / dx, b = (x + width - px) / dx;
            near = Math.max(near, Math.min(a, b));
            far = Math.min(far, Math.max(a, b));
        }
        if (dy == 0) {
            if (py < y || py > y + height) return Double.POSITIVE_INFINITY;
        } else {
            double a = (y - py) / dy, b = (y + height - py) / dy;
            near = Math.max(near, Math.min(a, b));
            far = Math.min(far, Math.max(a, b));
        }
        return near <= far ? near : Double.POSITIVE_INFINITY;
    }

    double exit(double px, double py, double dx, double dy) {
        if (!contains(px, py)) return 0;
        double tx = dx == 0 ? Double.POSITIVE_INFINITY : ((dx > 0 ? x + width : x) - px) / dx;
        double ty = dy == 0 ? Double.POSITIVE_INFINITY : ((dy > 0 ? y + height : y) - py) / dy;
        double first = Math.min(tx, ty);
        return first <= 1 ? first : Double.POSITIVE_INFINITY;
    }
}
