package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import com.chambyrinth.map.RoomNode;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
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
    private final boolean quarterTurn;
    private final boolean automatic;
    private final int shuttleWest, shuttleEast;
    private final Entity hull;
    private final java.util.List<ImageView> levers = new java.util.ArrayList<>(2);
    private double leverFrame;
    private double offset = -DOCK_Y;
    private int destination = -DOCK_Y;
    private boolean passenger;
    private double shuttleX;
    private double shuttleTravel;

    MeadowFerry(RoomNode room, MeadowStudyLayout layout, GrassBattle.World world) {
        riverX = room.centerX()*16;
        riverY = room.centerY()*16;
        var placement = room.template().meadow();
        quarterTurn = placement!=null && placement.quarterTurn();
        x = placement==null ? 24 : placement.dockX();
        automatic = layout==MeadowStudyLayout.SHUTTLE_YARD;
        boolean shortRoute = automatic && placement!=null && placement.alternateProps();
        shuttleWest = shortRoute ? -72 : SHUTTLE_WEST;
        shuttleEast = shortRoute ? 42 : SHUTTLE_EAST;
        shuttleX = shuttleWest;
        var view = MeadowStudyRoom.image(automatic ? "shuttle" : "ferry");
        if (quarterTurn) view.setRotate(90);
        Point2D at = worldVector(automatic ? shuttleX : x,automatic ? 0 : offset).add(riverX,riverY);
        hull = world.place(view,at.subtract(view.getImage().getWidth()/2,view.getImage().getHeight()/2),14900);
        if (!automatic) {
            for (int across : new int[]{-43,42}) {
                var lever = MeadowStudyRoom.image("ferry-lever");
                lever.setViewport(new Rectangle2D(0,0,24,16));
                if (quarterTurn) lever.setRotate(90);
                var pivot = worldVector(x+53,across).add(riverX,riverY);
                world.place(lever,pivot.subtract(12,8),5);
                levers.add(lever);
            }
        }
    }

    Point2D worldVector(double along,double across) {
        return quarterTurn ? new Point2D(-across,along) : new Point2D(along,across);
    }

    Point2D local(double px,double py) {
        return quarterTurn ? new Point2D(py-riverY,riverX-px) : new Point2D(px-riverX,py-riverY);
    }

    private boolean sailing() { return offset != destination; }

    private boolean fitsDeck(double px, double py) {
        return Math.abs(px-x)<=DECK_HALF_WIDTH+1e-6
                && Math.abs(py-offset)<=DECK_HALF_LENGTH+1e-6;
    }

    boolean onDeck(double px, double py) {
        Point2D at = local(px,py);
        if (automatic) return onShuttle(at.getX(),at.getY());
        return (passenger || !sailing()) && fitsDeck(at.getX(),at.getY());
    }

    boolean blocks(double px, double py) {
        Point2D at = local(px,py);
        px = at.getX();
        py = at.getY();
        if (passenger) return !fitsDeck(px,py);
        double north = Math.max(py-PLAYER_HALF,-WATER_HALF);
        double south = Math.min(py+PLAYER_HALF,WATER_HALF);
        if (north>=south) return false;
        if (automatic) return !fitsShuttle(px);
        return sailing() || !fitsDeck(px,py);
    }

    private boolean fitsShuttle(double px) {
        return Math.abs(px-shuttleX)+PLAYER_HALF<=SHUTTLE_HALF_WIDTH+1e-6;
    }

    private boolean onShuttle(double px, double py) {
        return fitsShuttle(px) && Math.abs(py)<WATER_HALF+PLAYER_HALF;
    }

    Point2D advance(double dt, double px, double py) {
        if (!automatic) return worldVector(0,advanceFerry(dt));
        Point2D at = local(px,py);
        boolean ridingShuttle = onShuttle(at.getX(),at.getY());
        double distance = shuttleEast-shuttleWest;
        shuttleTravel = (shuttleTravel+SHUTTLE_SPEED*dt)%(2*distance);
        double next = shuttleWest+Math.min(shuttleTravel,2*distance-shuttleTravel);
        double slide = next-shuttleX;
        shuttleX = next;
        hull.translate(worldVector(slide,0));
        return worldVector(ridingShuttle ? slide : 0,0);
    }

    private double advanceFerry(double dt) {
        if (!sailing()) return 0;
        double targetFrame = destination>0 ? 4 : 0;
        double nextFrame = leverFrame+Math.clamp(targetFrame-leverFrame,-24*dt,24*dt);
        if (Math.round(nextFrame)!=Math.round(leverFrame)) {
            var frame = new Rectangle2D(Math.round(nextFrame)*24,0,24,16);
            for (var lever : levers) lever.setViewport(frame);
        }
        leverFrame=nextFrame;
        double previous = offset;
        double remaining = destination-offset;
        offset = Math.abs(remaining)<=SPEED*dt ? destination : offset+Math.copySign(SPEED*dt,remaining);
        double step = offset-previous;
        double carry = passenger ? step : 0;
        hull.translate(worldVector(0,step));
        if (!sailing()) passenger = false;
        return carry;
    }

    private int callingDock(double px, double py) {
        if (Math.abs(px-x)>72) return 0;
        double shore = py;
        if (Math.abs(shore)<WATER_HALF || Math.abs(shore)>94) return 0;
        return shore<0 ? -DOCK_Y : DOCK_Y;
    }

    enum Status {
        NONE(""), DEPART("开船"), RECALL("拉杆叫船"), BOARD("走上甲板后可开船"),
        SAILING("渡船航行中 · 可走动、射击"), ARRIVING("渡船驶来"),
        ON_SHUTTLE("横移船 · 可走动、射击"), BOARD_SHUTTLE("沿甲板直接上船"),
        WAIT_SHUTTLE("横移船经过时可登船");

        final String caption;
        Status(String caption) { this.caption = caption; }
        boolean actionable() { return this == DEPART || this == RECALL; }
    }

    Status statusAt(double px, double py) {
        Point2D at = local(px,py);
        px = at.getX();
        py = at.getY();
        if (automatic) {
            if (onShuttle(px,py)) return Status.ON_SHUTTLE;
            double along = px;
            if (along<shuttleWest-SHUTTLE_HALF_WIDTH || along>shuttleEast+SHUTTLE_HALF_WIDTH
                    || Math.abs(py)>=74) return Status.NONE;
            return fitsShuttle(px) ? Status.BOARD_SHUTTLE : Status.WAIT_SHUTTLE;
        }
        if (passenger) return Status.SAILING;
        int dock = callingDock(px,py);
        if (sailing()) return dock!=0 && dock==destination ? Status.ARRIVING : Status.NONE;
        if (fitsDeck(px,py)) return Status.DEPART;
        if (dock==0) return Status.NONE;
        return offset==dock ? Status.BOARD : Status.RECALL;
    }

    boolean interact(double px, double py) {
        Status status = statusAt(px,py);
        if (!status.actionable()) return false;
        passenger = status == Status.DEPART;
        destination = -destination;
        return true;
    }

    record State(double offset, int destination, double leverFrame, boolean passenger,
                 double shuttleX, double shuttleTravel) {}

    State save() { return new State(offset, destination, leverFrame, passenger, shuttleX, shuttleTravel); }

    void restore(State state) {
        hull.translate(automatic ? worldVector(state.shuttleX - shuttleX, 0) : worldVector(0, state.offset - offset));
        offset = state.offset;
        destination = state.destination;
        leverFrame = state.leverFrame;
        passenger = state.passenger;
        shuttleX = state.shuttleX;
        shuttleTravel = state.shuttleTravel;
        var frame = new Rectangle2D(Math.round(leverFrame)*24, 0, 24, 16);
        for (var lever : levers) lever.setViewport(frame);
    }
}
