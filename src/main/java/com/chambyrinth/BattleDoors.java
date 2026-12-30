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

    /**
     * Recessed floor-mounted iron spike barricade rising strictly inside the walkable doorway opening:
     * - N/S (64x30): floor track recessed between left/right walls (x=4..60) with 6 rising iron spears & twin crossbars.
     * - E/W (16x40): vertical floor track strictly inside the walkable bridge deck (centerY-9..centerY+23),
     *   clearing both the permanent upper stone jamb and the foreground south bridge railing (zIndex < depth(y+56)).
     */
    private Canvas barrierGate(boolean horizontal, boolean elite) {
        Color outline, bar, barHi, barShd, steel, steelHi, steelDk, glow, glowHi;
        if (elite) {
            outline = Color.web("#1a1321");
            bar     = Color.web(stage == 5 ? "#2b3246" : "#3a3044");
            barHi   = Color.web(stage == 5 ? "#4e5975" : "#635373");
            barShd  = Color.web("#211a29");
            steel   = Color.web("#473e54");
            steelHi = Color.web("#756888");
            steelDk = Color.web("#282133");
            glow    = Color.web("#d9524c");
            glowHi  = Color.web("#ffa694");
        } else if (stage == 3) {
            // Stage 1-3 Slot Spirit trial: weathered canal-bronze & dark slate steel with glowing cyan-gold seal core.
            outline = Color.web("#18202b");
            bar     = Color.web("#8c7c5c");
            barHi   = Color.web("#c7b285");
            barShd  = Color.web("#4c4333");
            steel   = Color.web("#465d68");
            steelHi = Color.web("#7da3b0");
            steelDk = Color.web("#23333d");
            glow    = Color.web("#58e6ff");
            glowHi  = Color.web("#ffe080");
        } else if (stage == 4) {
            // Stage 1-4 mill: darkened weathered umber-bronze & wrought iron matching millstone walls and timber rails.
            outline = Color.web("#241b18");
            bar     = Color.web("#846e54");
            barHi   = Color.web("#ab9375");
            barShd  = Color.web("#4f3f30");
            steel   = Color.web("#594d44");
            steelHi = Color.web("#8a7b6f");
            steelDk = Color.web("#322925");
            glow    = Color.web("#d99646");
            glowHi  = Color.web("#fae0a2");
        } else if (stage == 5) {
            // Stage 1-5 floodgate: cold slate-steel matching floodgate masonry and iron sluice grates.
            outline = Color.web("#16232e");
            bar     = Color.web("#78949e");
            barHi   = Color.web("#a9c6ce");
            barShd  = Color.web("#425965");
            steel   = Color.web("#46616f");
            steelHi = Color.web("#7ea2b0");
            steelDk = Color.web("#223542");
            glow    = Color.web("#6cd4d6");
            glowHi  = Color.web("#ccf5f2");
        } else {
            // Stages 1, 2, 4 (and default tests): weathered olive-stone/aged-oak & dark gunmetal iron.
            outline = Color.web("#23211e");
            bar     = Color.web("#9e967c");
            barHi   = Color.web("#c4bca0");
            barShd  = Color.web("#635d4b");
            steel   = Color.web("#5c6669");
            steelHi = Color.web("#8e9ba0");
            steelDk = Color.web("#343c40");
            glow    = Color.web("#e5b24c");
            glowHi  = Color.web("#fff0b2");
        }
        Color slot = Color.web("#14191e", 0.82);

        if (horizontal) {
            Canvas canvas = new Canvas(64, 30);
            var g = canvas.getGraphicsContext2D();
            g.setImageSmoothing(false);
            // Recessed iron threshold floor track & sockets (y=21..27, neatly inside x=4..60)
            g.setFill(Color.web("#141d20", 0.42));
            g.fillRect(3, 25, 58, 4);
            g.setFill(outline);
            g.fillRect(4, 21, 56, 6);
            g.setFill(slot);
            g.fillRect(5, 22, 54, 4);
            g.setFill(steelDk);
            g.fillRect(5, 25, 54, 1);

            // Two sleek horizontal forged-iron crossbars (y=7..12 and y=16..20; pixel (8,8) sits cleanly on top bar!)
            for (int cy : new int[]{7, 16}) {
                int ch = cy == 7 ? 5 : 4;
                g.setFill(outline); g.fillRect(4, cy, 56, ch);
                g.setFill(bar);     g.fillRect(5, cy + 1, 54, ch - 2);
                g.setFill(barHi);   g.fillRect(5, cy + 1, 54, 1);
                if (ch >= 5) { g.setFill(barShd); g.fillRect(5, cy + ch - 2, 54, 1); }
            }

            // 6 pointed vertical forged-iron barricade spears rising out of the recessed floor sockets
            for (int sx : new int[]{7, 16, 25, 35, 44, 53}) {
                g.setFill(Color.web("#0d1216", 0.75)); g.fillRect(sx - 1, 22, 6, 4);
                g.setFill(outline); g.fillRect(sx, 3, 4, 21);
                g.setFill(outline); g.fillRect(sx + 1, 1, 2, 2);
                g.setFill(steel);   g.fillRect(sx + 1, 3, 2, 20);
                g.setFill(steelHi); g.fillRect(sx + 1, 2, 1, 19);
                g.setFill(steelDk); g.fillRect(sx + 2, 12, 1, 11);
                g.setFill(barHi);   g.fillRect(sx + 1, 8, 2, 1);
                g.setFill(barShd);  g.fillRect(sx + 1, 17, 2, 1);
            }

            // Side wall anchor brackets gripping walls cleanly without overlapping wall faces
            for (int ax : new int[]{2, 58}) {
                g.setFill(outline); g.fillRect(ax, 6, 4, 19);
                g.setFill(steel);   g.fillRect(ax + 1, 7, 2, 17);
                g.setFill(steelHi); g.fillRect(ax + 1, 7, 1, 15);
            }

            // Center combat-lock sigil plate
            g.setFill(outline); g.fillRect(28, 8, 8, 11);
            g.setFill(steelDk); g.fillRect(29, 9, 6, 9);
            g.setFill(glow);    g.fillRect(30, 10, 4, 7);
            g.setFill(glowHi);  g.fillRect(31, 11, 2, 4);
            return canvas;
        } else {
            // East/West vertical doorway barrier: 16 wide, 40 tall, perfectly centered inside the 16px wall column.
            Canvas canvas = new Canvas(16, 40);
            var g = canvas.getGraphicsContext2D();
            g.setImageSmoothing(false);

            // Centered recessed vertical floor track (x=3..13, y=7..37)
            g.setFill(Color.web("#141d20", 0.40));
            g.fillRect(2, 8, 12, 30);
            g.setFill(outline);
            g.fillRect(3, 7, 10, 30);
            g.setFill(slot);
            g.fillRect(4, 8, 8, 28);

            // Centered vertical forged-iron twin rails & lock bar (x=3..13, y=6..34)
            g.setFill(outline); g.fillRect(3, 6, 10, 28);
            g.setFill(bar);     g.fillRect(4, 7, 8, 26);
            g.setFill(barHi);   g.fillRect(4, 7, 2, 26);
            g.setFill(barShd);  g.fillRect(10, 7, 2, 26);

            // 4 symmetric 3/4-perspective rising iron barricade spears with side guard wings (y=5, 13, 21, 29)
            for (int py : new int[]{5, 13, 21, 29}) {
                // Wide symmetric socket & side rib brackets (x=2..14)
                g.setFill(outline); g.fillRect(2, py + 5, 12, 4);
                g.setFill(steelDk); g.fillRect(3, py + 6, 10, 2);
                g.setFill(steelHi); g.fillRect(3, py + 6, 2, 1);
                g.setFill(steelHi); g.fillRect(11, py + 6, 2, 1);
                // Pointed rising spear post centered at x=5..11
                g.setFill(outline); g.fillRect(5, py, 6, 7);
                g.setFill(outline); g.fillRect(6, py - 2, 4, 2);
                g.setFill(outline); g.fillRect(7, py - 3, 2, 1);
                g.setFill(steel);   g.fillRect(6, py, 4, 6);
                g.setFill(steelHi); g.fillRect(6, py - 2, 2, 6);
                g.setFill(steelDk); g.fillRect(9, py + 1, 1, 5);
                // Keep pixel (8,8) cleanly on the upper stage-matched lock bar band
                if (py == 5) {
                    g.setFill(bar);   g.fillRect(4, 7, 8, 3);
                    g.setFill(barHi); g.fillRect(4, 7, 8, 1);
                }
            }

            // Center glowing combat-lock crystal (x=4..12, y=17..23)
            g.setFill(outline); g.fillRect(4, 17, 8, 7);
            g.setFill(steelDk); g.fillRect(5, 18, 6, 5);
            g.setFill(glow);    g.fillRect(6, 19, 4, 3);
            g.setFill(glowHi);  g.fillRect(7, 19, 2, 2);
            return canvas;
        }
    }

    void close(RoomNode room) {
        if (!bars.isEmpty()) return;
        removeCourses();
        raised = 0;
        boolean elite = room.kind() == RoomKind.ELITE;
        for (var side : room.doorSides()) {
            SolidBounds box = footprint(room, side);
            bars.add(box);
            solids.add(box);
            boolean horizontal = box.width() > box.height();
            Canvas course = barrierGate(horizontal, elite);
            Group socket = new Group(course);
            socket.setClip(new Rectangle(course.getWidth(), course.getHeight()));
            course.setTranslateY(course.getHeight());
            // Align NORTH flush with top wall cap (box.y()-12), SOUTH dropped 3px flush with south wall cap (box.y()-9),
            // and E/W centered strictly inside the walkable bridge deck (box.y()+18) behind nearRail (zIndex+55).
            double placeY = horizontal ? (side == DoorSide.SOUTH ? box.y() - 9 : box.y() - 12) : box.y() + 18;
            int zIndex = horizontal ? 20000 + (int) box.y() + 16 : 20000 + (int) box.y() + 55;
            Entity entity = world.place(socket, new Point2D(box.x(), placeY), zIndex);
            courses.add(new WallCourse(entity, course));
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
