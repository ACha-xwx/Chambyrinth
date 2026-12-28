package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.Node;

/** An arena is built with the floor but stays dormant until its doorway card closes. */
abstract class BossBattle {
    abstract boolean active();
    abstract boolean activate();
    abstract boolean finished();
    abstract Node hud(String family);
    abstract void update(double dt, Point2D feet);
    abstract void completeRoom(Point2D feet);
    abstract void dispose();
    abstract void clearHostileShots();

    void aimEnergyTrailAt(Node gauge) {}
    double walkMultiplier(Point2D feet) { return 1; }
    double dashDistanceMultiplier(Point2D feet) { return 1; }
    Point2D adjustWalkingTravel(Point2D feet, Point2D requested, double dt) { return requested; }
    boolean dashDisabled(Point2D feet) { return false; }
}
