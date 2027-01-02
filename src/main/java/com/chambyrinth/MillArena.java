package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

import static com.chambyrinth.MillEncounter.*;

/** World-space pixel layers. All positions share the encounter's local origin. */
final class MillArena {
    private static final double ARENA_RADIUS = 198;
    private static final Color INK = Color.web("#211e30"), BRASS = Color.web("#c98c45"),
            GOLD = Color.web("#ffcd64"), RED = Color.web("#ff674e"), CYAN = Color.web("#66e6ff"),
            FOAM = Color.web("#eefcff"), WATER = Color.web("#2c6680"), DEEP = Color.web("#1a3d52"),
            STONE = Color.web("#827482"), DUST = Color.web("#e6b78a"),
            PLANK = Color.web("#835038"), OAK = Color.web("#a26b44"), GRAIN = Color.web("#c58b58"),
            DANGER = Color.web("#e940463f"), IMPACT = Color.web("#ffd36a99");
    private final Image wheel = image("blade"), sack = image("flour"),
            cloud = image("flour-dust"), spill = image("flour-spill");
    private final GraphicsContext floor, air;
    private final MillEncounter mill;
    private double time;

    MillArena(MillEncounter mill, Canvas floor, Canvas air) {
        this.mill = mill;
        this.floor = prepare(floor);
        this.air = prepare(air);
    }

    private static Image image(String name) { return MeadowStudyRoom.image(name).getImage(); }

    private static GraphicsContext prepare(Canvas layer) {
        var g = layer.getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.translate(layer.getWidth()/2, layer.getHeight()/2);
        return g;
    }

    private static void stamp(GraphicsContext g, double x, double y, double w, double h, Color color) {
        g.setFill(color);
        g.fillRect(Math.rint(x-w/2), Math.rint(y-h/2), w, h);
    }

    private static void disk(GraphicsContext g, Point2D at, int radius, Color color) {
        for (int y=-radius+1; y<radius; y+=2) {
            int width = 2*(int)Math.round(Math.sqrt(radius*radius-y*y));
            stamp(g, at.getX(), at.getY()+y, width, 2, color);
        }
    }

    private static void ring(GraphicsContext g, Point2D at, double radius, int size, Color color) {
        int r = (int)Math.round(radius);
        // Eightfold symmetry keeps the thickness even across the diagonals.
        for (int x=0; x<=r*.7072; x++) {
            int y = (int)Math.round(Math.sqrt(r*r-x*x));
            for (int i=0; i<4; i++) {
                int sx = (i&1)==0 ? 1 : -1, sy = i<2 ? 1 : -1;
                stamp(g, at.getX()+sx*x, at.getY()+sy*y, size, size, color);
                stamp(g, at.getX()+sx*y, at.getY()+sy*x, size, size, color);
            }
        }
    }

    private static void diamond(GraphicsContext g, Point2D at, int reach, double angle, Color color) {
        for (int arm=0; arm<4; arm++) {
            double a = angle + arm*Math.PI/2;
            for (int i=0; i<reach; i+=2) {
                int size = i < reach/2 ? 4 : 2;
                stamp(g, at.getX()+i*Math.cos(a), at.getY()+i*Math.sin(a), size, size, color);
            }
        }
    }

    void draw(double clock, double current, boolean engaged) {
        time = clock;
        floor.clearRect(-256,-256,512,512);
        air.clearRect(-256,-256,512,512);
        deck(current);
        for (int i=0; i<BRAKES.size(); i++) shaft(i);
        disk(floor, Point2D.ZERO, 50, INK);
        ring(floor, Point2D.ZERO, 46, 6, STONE);
        ring(floor, Point2D.ZERO, 42, 2, BRASS);
        if (!engaged) return;
        flour();
        switch (mill.step()) {
            case WIND_UP -> {
                int n = mill.enraged() ? 3 : 2;
                double angle = Math.atan2(mill.aim().getY(),mill.aim().getX());
                for (int i=-n; i<=n; i++) {
                    double a = angle + i*.34;
                    lane(SPOUT, new Point2D(Math.cos(a), Math.sin(a)), 44, 196, i==0 ? FOAM : GOLD);
                }
            }
            case SURGE_WARN, SURGE -> surge();
            case SHOCK_WARN, SHOCKWAVE -> shock();
            case MARK, IMPACT -> mill.marks().forEach(this::crush);
            default -> { }
        }
        for (var k : mill.kernels()) {
            if (k.heavy()) {
                disk(air,k.at(),14,Color.web("#ffc64750"));
                diamond(air,k.at(),20+(int)(3*Math.sin(time*17)),time*3,GOLD);
                diamond(air,k.at(),14,time*3,FOAM);
            }
            int r = k.heavy() ? 9 : 5;
            disk(air,k.at(),r,INK);
            disk(air,k.at(),r-2,GOLD);
            stamp(air,k.at().getX()-1,k.at().getY()-1,k.heavy()?6:3,3,FOAM);
        }
        BossEnergyOrb.draw(floor, air, mill.energyOrb(), time);
    }

    private void deck(double current) {
        for (int side : new int[]{-1,1}) {
            for (int row=-4; row<=4; row++) {
                int length = 118 - Math.abs(row)*9, y = row*16;
                int x = side*(28+length/2);
                stamp(floor,x,y,length+4,18,INK);
                stamp(floor,x,y,length,14,(row&1)==0 ? PLANK : OAK);
                stamp(floor,x,y-6,length,2,GRAIN);
                stamp(floor,x+side*row*3,y+2,22,2,PLANK);
                stamp(floor,side*(length+21),y,4,4,INK);
                stamp(floor,side*(length+21),y-1,2,2,STONE);
            }
            int bank = side*33;
            stamp(floor,bank,0,14,384,INK);
            for (int y=-180; y<=180; y+=24) {
                stamp(floor,bank,y,10,22,STONE);
                stamp(floor,bank,y-9,10,2,DUST);
            }
            // A raised loading platform separates decorative grain from the breakable sacks.
            for (int y=-83; y<=-59; y+=12) {
                stamp(floor,side*157,y,46,13,INK);
                stamp(floor,side*157,y,42,10,PLANK);
                stamp(floor,side*157,y-4,42,2,GRAIN);
            }
            floor.drawImage(sack, side*149-12, -99, 24, 28);
            floor.drawImage(sack, side*166-10, -84, 20, 24);
        }
        stamp(floor,0,0,54,390,DEEP);
        stamp(floor,0,0,42,390,WATER);
        for (int i=0; i<38; i++) {
            double y = Math.floorMod((int)Math.floor(current)+i*73,370)-185;
            int x = i*17%44-22;
            stamp(floor,x,y,2,6+i%4*3,i%5==0 ? CYAN : DEEP);
            if (i%7==0) stamp(floor,x+2,y,2,3,FOAM);
        }
    }

    private void shaft(int index) {
        var p = BRAKES.get(index);
        boolean lit = mill.lit(index);
        for (int size : new int[]{14,10,4}) {
            Color c = size==14 ? INK : size==10 ? STONE : DEEP;
            for (int i=0; i<50; i++) stamp(floor,p.getX()*i/50,p.getY()*i/50,size,size,c);
        }
        for (int i=0; i<6; i++) {
            double f = (i+(lit ? time*3%1 : 0))/6;
            stamp(floor,p.getX()*f,p.getY()*f,5,5,lit ? (i%2==0 ? CYAN : GOLD) : BRASS);
        }
        disk(floor,p,23,INK);
        ring(floor,p,21,2,lit ? CYAN : BRASS);
        floor.save();
        floor.translate(p.getX(),p.getY());
        if (lit) floor.rotate(time*180);
        else floor.setGlobalAlpha(.65);
        floor.drawImage(wheel,-20,-20,40,40);
        floor.restore();
        if (lit) {
            ring(air,p,24+2*Math.sin(time*12),3,CYAN);
            ring(air,p,22,1,FOAM);
            diamond(air,p.add(0,-34+2*Math.sin(time*12)),9,0,GOLD);
        }
    }

    private void flour() {
        for (var p : mill.sacks()) {
            air.drawImage(sack,p.getX()-15,p.getY()-22,30,34);
            diamond(air,p.add(10,-21),6,time,FOAM);
        }
        for (int i=0; i<MillEncounter.SACKS.size(); i++) {
            if (mill.dust(i) <= 0) continue;
            var p = SACKS.get(i);
            floor.drawImage(spill,p.getX()-18,p.getY()-11,36,22);
            air.save();
            air.setGlobalAlpha(.7*Math.min(1,mill.dust(i)*3));
            air.drawImage(cloud,p.getX()-52,p.getY()-52,104,104);
            for (int j=0; j<16; j++) {
                double a = time*1.7+j*Math.PI/8;
                stamp(air,p.getX()+DUST_RADIUS*Math.cos(a),p.getY()+DUST_RADIUS*Math.sin(a),4,3,FOAM);
            }
            air.restore();
        }
    }

    private void lane(Point2D start, Point2D dir, int from, int to, Color color) {
        for (int i=from; i<to; i+=2) {
            if (Math.floorMod(i-(int)(time*28),16) >= 10) continue;
            double x = start.getX()+i*dir.getX(), y = start.getY()+i*dir.getY();
            stamp(floor,x,y,5,5,DEEP);
            stamp(floor,x,y,2,2,color);
        }
    }

    private static void surgeStamp(GraphicsContext g, double x, double y, int size, Color color) {
        // Test the farthest snapped corner so edge pixels stay off the stone wall.
        double half = size / 2.0;
        double dx = Math.abs(Math.rint(x-half)+half) + half;
        double dy = Math.abs(Math.rint(y-half)+half) + half;
        if (Math.hypot(dx, dy) <= ARENA_RADIUS) stamp(g, x, y, size, size, color);
    }

    private void surge() {
        var dir = mill.aim();
        var side = new Point2D(-dir.getY(),dir.getX());
        for (int sign : new int[]{-1,1}) {
            lane(side.multiply(sign*SURGE_HALF_WIDTH),dir,-188,188,CYAN);
            lane(side.multiply(sign*(SURGE_HALF_WIDTH-5)),dir,-188,188,FOAM);
        }
        if (mill.step() == Step.SURGE_WARN) {
            for (int i=-160; i<180; i+=48) {
                var tip = dir.multiply(i+time*55%48);
                for (int j=-10; j<=10; j+=2) {
                    var p = tip.add(side.multiply(j)).subtract(dir.multiply(Math.abs(j)));
                    surgeStamp(floor,p.getX(),p.getY(),4,FOAM);
                }
            }
            return;
        }
        for (int i=-54; i<=54; i+=2) {
            double ripple = 3*Math.sin(time*19+i*.28);
            var p = dir.multiply(mill.crest()+ripple).add(side.multiply(i));
            for (int j=-9; j<=9; j+=3)
                surgeStamp(air,p.getX()+dir.getX()*j,p.getY()+dir.getY()*j,5,j<0 ? WATER : j<6 ? CYAN : FOAM);
            if (i%8==0) surgeStamp(air,p.getX()-dir.getX()*16,p.getY()-dir.getY()*16,4,FOAM);
        }
    }

    private void shock() {
        if (mill.step() == Step.SHOCK_WARN) {
            for (int i=0; i<3; i++) ring(floor,Point2D.ZERO,52+i*18+mill.progress()*16,3,i==0 ? FOAM : GOLD);
            return;
        }
        double radius = mill.shockRadius();
        air.setGlobalAlpha(.32);
        ring(air,Point2D.ZERO,radius,4,DUST);
        air.setGlobalAlpha(1);
        ring(air,Point2D.ZERO,radius-8,3,BRASS);
        ring(air,Point2D.ZERO,radius+7,4,DUST);
        ring(air,Point2D.ZERO,radius+9,2,FOAM);
        for (int i=0; i<36; i++) {
            double a = i*Math.PI/18;
            double r = radius-6+4*Math.sin(i*7+time*15);
            stamp(air,r*Math.cos(a),r*Math.sin(a),5,4,STONE);
        }
    }

    private void crush(Point2D p) {
        boolean landing = mill.step() == Step.IMPACT;
        disk(floor,p,(int)RADIUS,landing ? IMPACT : DANGER);
        ring(floor,p,RADIUS,6,INK);
        ring(floor,p,RADIUS,3,RED);
        ring(floor,p,RADIUS*(landing ? 1 : mill.progress()),2,FOAM);
        for (int sign : new int[]{-1,1}) {
            stamp(air,p.getX()+sign*RADIUS,p.getY(),12,4,GOLD);
            stamp(air,p.getX(),p.getY()+sign*RADIUS,4,12,GOLD);
        }
    }
}
