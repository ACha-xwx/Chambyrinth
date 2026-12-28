package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.almasb.fxgl.entity.Entity;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class BattleDoors {
    private record WallCourse(Entity entity, Canvas stones) {}

    final List<SolidBounds> bars = new ArrayList<>();
    private final List<WallCourse> courses = new ArrayList<>();
    private final GrassBattle.World world;
    private final List<SolidBounds> solids;
    private final Image masonry;
    private final int stage;
    private double raised;

    BattleDoors(List<SolidBounds> solids, GrassBattle.World world, Image masonry) {
        this(solids,world,masonry,0);
    }

    BattleDoors(List<SolidBounds> solids, GrassBattle.World world, Image masonry, int stage) {
        this.stage = stage;
        this.solids = solids;
        this.world = world;
        this.masonry = masonry;
    }

    static SolidBounds footprint(RoomNode room, DoorSide side) {
        int x = room.centerX()*16 + side.dx()*room.template().widthTiles()*8;
        int y = room.centerY()*16 + side.dy()*room.template().heightTiles()*8;
        // Same exterior tile course as RoomLandscape.perimeter, spanning the four door tiles.
        return switch (side) {
            case NORTH -> new SolidBounds(x-32,y-16,64,16);
            case SOUTH -> new SolidBounds(x-32,y,64,16);
            case WEST -> new SolidBounds(x-16,y-32,16,64);
            case EAST -> new SolidBounds(x,y-32,16,64);
        };
    }

    void markEliteEntrances(RoomNode room) {
        if (room.kind() != RoomKind.ELITE) return;
        for (var side : room.doorSides()) {
            SolidBounds box = footprint(room,side);
            boolean horizontal = box.width()>box.height();
            // Keep the ground plate clear of the bridge rails and at the exact
            // position from which the wall rises.
            Canvas socket = horizontal ? new Canvas(48,12) : new Canvas(12,48);
            double x = box.x()+(box.width()-socket.getWidth())*.5;
            double y = box.y()+(box.height()-socket.getHeight())*.5;
            var g = socket.getGraphicsContext2D();
            double width = socket.getWidth(), height = socket.getHeight();
            g.setFill(Color.web("#9a7971"));
            g.fillRect(0,0,width,height);
            g.setFill(Color.web("#4d414e"));
            g.fillRect(1,1,width-2,height-2);
            g.setFill(Color.web("#2d2733"));
            g.fillRect(3,3,width-6,height-6);
            g.setFill(Color.web("#c49d6d"));
            for (int i=6; i<48; i+=12) {
                if (horizontal) g.fillRect(i,4,3,4);
                else g.fillRect(4,i,4,3);
            }
            world.place(socket,new Point2D(x,y),1);
        }
    }

    void close(RoomNode room) {
        if (!bars.isEmpty()) return;
        removeCourses();
        raised = 0;
        for (var side : room.doorSides()) {
            SolidBounds box = footprint(room,side);
            bars.add(box);
            solids.add(box);
            int rows = (int)box.height()/16, cols = (int)box.width()/16;
            boolean[][] stones = new boolean[rows][cols];
            for (var row : stones) Arrays.fill(row,true);
            for (int row=0; row<rows; row++) {
                Canvas course = RoomLandscape.wallRun(masonry,stones,row,0,cols,room.kind()==RoomKind.ELITE,stage);
                double baseY = box.y()+row*16;
                Group socket = new Group(course);
                socket.setClip(new Rectangle(course.getWidth(),course.getHeight()));
                course.setTranslateY(course.getHeight());
                Entity entity = world.place(socket,new Point2D(box.x(),baseY-RoomLandscape.WALL_RISE),
                        20000+(int)baseY+16);
                courses.add(new WallCourse(entity,course));
            }
        }
    }

    void open() {
        solids.removeAll(bars);
        bars.clear();
    }

    void update(double dt) {
        if (courses.isEmpty()) return;
        double next = Math.clamp(raised + (bars.isEmpty() ? -dt : dt)/.24,0,1);
        if (next != raised) {
            raised = next;
            for (var course : courses)
                course.stones.setTranslateY(Math.round((1-raised)*course.stones.getHeight()));
        }
        if (bars.isEmpty() && raised==0) removeCourses();
    }

    private void removeCourses() {
        for (var course : courses) world.remove(course.entity);
        courses.clear();
    }
}
