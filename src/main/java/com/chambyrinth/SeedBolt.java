package com.chambyrinth;

import javafx.geometry.Point2D;

final class SeedBolt {
    static final double SPEED=380;
    final double turn;
    final double speed;
    final int damage;
    final boolean freezes;
    Point2D position;
    boolean reflected, grazed;
    long pulse;
    WeaponState.Profile nest;
    double angle, life=2.6, homing=2;
    SeedBolt(Point2D start, Point2D facing, double turn, int damage) {
        this(start, facing, turn, damage, false);
    }
    SeedBolt(Point2D start, Point2D facing, double turn, int damage, boolean freezes) {
        this(start,facing,turn,damage,freezes,SPEED);
    }
    SeedBolt(Point2D start, Point2D facing, double turn, int damage, boolean freezes, double speed) {
        position=start;
        this.speed=speed;
        angle=Math.atan2(facing.getY(),facing.getX());
        this.turn=turn;
        this.damage=damage;
        this.freezes=freezes;
    }
    Point2D step(double dt, Point2D target, boolean visible) {
        if (visible && homing>0) {
            double desired=Math.atan2(target.getY()-position.getY(),target.getX()-position.getX());
            double delta=desired-angle;
            angle+=Math.clamp(Math.atan2(Math.sin(delta),Math.cos(delta)),-turn*dt,turn*dt);
        }
        homing=Math.max(0,homing-dt);
        life-=dt;
        return new Point2D(Math.cos(angle)*dt*speed,Math.sin(angle)*dt*speed);
    }

    void reflect(Point2D direction) {
        if(direction.magnitude()<1e-9) return;
        reflected=true;
        angle=Math.atan2(direction.getY(),direction.getX());
        life=Math.min(life,1.2);
        homing=0;
    }
}
