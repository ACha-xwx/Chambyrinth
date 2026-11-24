package com.chambyrinth;

import javafx.geometry.Point2D;

final class ReflectShield {
    static final double DURATION=1.4, COOLDOWN=5.0;
    Point2D direction = new Point2D(1,0);
    double active, cooldown, halfAngle=60;
    private boolean caughtProjectile;
    static final double RADIUS = 26;
    static double returnedDamage(double incoming) { return incoming * .5; }
    boolean start(Point2D aim, boolean dashing) {
        if (dashing || cooldown>0) return false;
        if (aim.magnitude()>.001) direction=aim.normalize();
        active=DURATION; cooldown=COOLDOWN;
        caughtProjectile=false;
        return true;
    }

    /** A volley can reflect in full but can recharge at most one shield pip per activation. */
    boolean firstCatch() {
        if(active<=0 || caughtProjectile) return false;
        caughtProjectile=true;
        return true;
    }
    void advance(double dt) { active=Math.max(0,active-dt); cooldown=Math.max(0,cooldown-dt); }
    /** First contact along a frame's displacement with the filled shield sector. */
    double contact(Point2D fromCenter, Point2D step) {
        if (active<=0) return Double.POSITIVE_INFINITY;
        double near=0, far=1;
        double a=step.dotProduct(step);
        double b=fromCenter.dotProduct(step);
        double c=fromCenter.dotProduct(fromCenter)-RADIUS*RADIUS;
        if(a>1e-10) {
            double discriminant=b*b-a*c;
            if(discriminant<0) return Double.POSITIVE_INFINITY;
            double root=Math.sqrt(discriminant);
            near=Math.max(near,(-b-root)/a);
            far=Math.min(far,(-b+root)/a);
        } else if(c>0) return Double.POSITIVE_INFINITY;

        // Clip the interval inside the disk against the sector's two straight sides.
        double angle=Math.toRadians(halfAngle);
        Point2D forward=direction.multiply(Math.sin(angle));
        Point2D perpendicular=new Point2D(-direction.getY(),direction.getX()).multiply(Math.cos(angle));
        for(Point2D normal: new Point2D[]{forward.add(perpendicular),forward.subtract(perpendicular)}) {
            double start=normal.dotProduct(fromCenter), delta=normal.dotProduct(step);
            if(Math.abs(delta)<1e-9) {
                if(start < -1e-9) return Double.POSITIVE_INFINITY;
            } else if(delta>0) near=Math.max(near,-start/delta);
            else far=Math.min(far,-start/delta);
        }
        return near<=far ? near : Double.POSITIVE_INFINITY;
    }
}
