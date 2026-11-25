package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import com.chambyrinth.map.RoomNode;
import javafx.geometry.Point2D;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

/** One crossing per room. Rider input follows the deck's displacement. */
final class MeadowFerry {
    static final int WATER_HALF = 32;
    private static final int PLAYER_HALF = 12;
    private static final int DECK_HALF_WIDTH = 42, DECK_HALF_LENGTH = 25;
    private static final int DOCK_Y = 27;
    private static final double SPEED = 46;
    private static final int SHUTTLE_WEST = -104, SHUTTLE_EAST = 74;
    private static final int SHUTTLE_HALF_WIDTH = 35;
    private static final double SHUTTLE_SPEED = 52;

    private final double x, riverX, riverY;
    private final boolean automatic;
    private final Entity hull;
    private double offset = -DOCK_Y;
    private int destination = -DOCK_Y;
    private boolean passenger;
    private double shuttleX = SHUTTLE_WEST;
    private double shuttleTravel;

    MeadowFerry(RoomNode room, MeadowStudyLayout layout, GrassBattle.World world) {
        riverX = room.centerX()*16;
        x = riverX + 24;
        riverY = room.centerY()*16;
        automatic = layout==MeadowStudyLayout.SHUTTLE_YARD;
        hull = automatic ? placeBoat(world,"shuttle",riverX+shuttleX,riverY)
                : placeBoat(world,"ferry",x,riverY+offset);
    }

    private static Entity placeBoat(GrassBattle.World world, String name, double x, double y) {
        var image = new Image(MeadowFerry.class.getResource("/art/room-study/"+name+".png").toExternalForm());
        var view = new ImageView(image);
        view.setSmooth(false);
        return world.place(view, new Point2D(x-image.getWidth()/2,y-image.getHeight()/2),14900);
    }

    private boolean sailing() { return offset != destination; }

    private boolean fitsDeck(double px, double py) {
        return Math.abs(px-x)+PLAYER_HALF<=DECK_HALF_WIDTH
                && Math.abs(py-riverY-offset)+PLAYER_HALF<=DECK_HALF_LENGTH;
    }

    boolean onDeck(double px, double py) {
        if (automatic) return onShuttle(px,py);
        return (passenger || !sailing()) && fitsDeck(px,py);
    }

    boolean blocks(double px, double py) {
        if (passenger) return !fitsDeck(px,py);
        double north = Math.max(py-riverY-PLAYER_HALF,-WATER_HALF);
        double south = Math.min(py-riverY+PLAYER_HALF,WATER_HALF);
        if (north>=south) return false;
        if (automatic) return !fitsShuttle(px);
        return sailing() || Math.abs(px-x)+PLAYER_HALF>DECK_HALF_WIDTH
                || north<offset-DECK_HALF_LENGTH || south>offset+DECK_HALF_LENGTH;
    }

    private boolean fitsShuttle(double px) {
        return Math.abs(px-riverX-shuttleX)+PLAYER_HALF<=SHUTTLE_HALF_WIDTH+1e-6;
    }

    private boolean onShuttle(double px, double py) {
        return fitsShuttle(px) && Math.abs(py-riverY)<WATER_HALF+PLAYER_HALF;
    }

    Point2D advance(double dt, double px, double py) {
        if (!automatic) return new Point2D(0,advanceFerry(dt));
        boolean ridingShuttle = onShuttle(px,py);
        double distance = SHUTTLE_EAST-SHUTTLE_WEST;
        shuttleTravel = (shuttleTravel+SHUTTLE_SPEED*dt)%(2*distance);
        double next = SHUTTLE_WEST+Math.min(shuttleTravel,2*distance-shuttleTravel);
        double slide = next-shuttleX;
        shuttleX = next;
        hull.translateX(slide);
        return new Point2D(ridingShuttle ? slide : 0,0);
    }

    private double advanceFerry(double dt) {
        if (!sailing()) return 0;
        double previous = offset;
        double remaining = destination-offset;
        offset = Math.abs(remaining)<=SPEED*dt ? destination : offset+Math.copySign(SPEED*dt,remaining);
        double step = offset-previous;
        double carry = passenger ? step : 0;
        hull.translateY(step);
        if (!sailing()) passenger = false;
        return carry;
    }

    private int callingDock(double px, double py) {
        if (Math.abs(px-x)>62) return 0;
        double shore = py-riverY;
        if (Math.abs(shore)<WATER_HALF+PLAYER_HALF || Math.abs(shore)>94) return 0;
        return shore<0 ? -DOCK_Y : DOCK_Y;
    }

    String hint(double px, double py) {
        if (automatic) {
            if (onShuttle(px,py)) return "横移船 · 可走动、射击";
            double along = px-riverX;
            if (along<SHUTTLE_WEST-SHUTTLE_HALF_WIDTH || along>SHUTTLE_EAST+SHUTTLE_HALF_WIDTH
                    || Math.abs(py-riverY)>=74) return "";
            return fitsShuttle(px) ? "沿甲板直接上船" : "横移船经过时可登船";
        }
        if (passenger) return "渡船航行中 · 可走动、射击";
        int dock = callingDock(px,py);
        if (sailing()) return dock!=0 && dock==destination ? "渡船驶来" : "";
        if (fitsDeck(px,py)) return "E 开船";
        if (dock==0) return "";
        return offset==dock ? "走上甲板 · E 开船" : "E 拉杆叫船";
    }

    boolean interact(double px, double py) {
        if (automatic) return false;
        if (sailing()) return passenger || callingDock(px,py)==destination;
        if (fitsDeck(px,py)) {
            passenger = true;
            destination = -destination;
            return true;
        }
        int dock = callingDock(px,py);
        if (dock==0) return false;
        destination = dock;
        return true;
    }
}
