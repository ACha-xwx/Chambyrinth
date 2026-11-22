package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.WritableImage;
import java.util.Random;

/** A ring of grass-topped clods launched from just outside the slime's landing footprint. */
final class SlamDebris {
    private static final int SIZE=16, LIMIT=24;
    private final WritableImage[] clods=new WritableImage[3];
    private final Random random=new Random();
    private final Chip[] chips=new Chip[LIMIT];
    private Point2D origin=Point2D.ZERO;
    private double age=1;
    private int count;

    private static final class Chip {
        double dx,dy,radius,speed,lift,flight;
        int kind;
    }

    SlamDebris() {
        for(int i=0;i<LIMIT;i++) chips[i]=new Chip();
        // Light top, brown core, dark underside and a moss tuft. Each stamp is 16x16.
        clods[0]=stamp(2,"  mm "," mttm","tbbbh","hbbb "," hh  ");
        clods[1]=stamp(2,"  tt"," tbt","hbbh"," hh ");
        clods[2]=stamp(1," tt","tbh"," hh");
    }

    private static WritableImage stamp(int scale,String... rows) {
        var image=new WritableImage(SIZE,SIZE);
        int x0=(SIZE-scale*rows[0].length())/2, y0=(SIZE-scale*rows.length)/2;
        for(int y=0;y<rows.length;y++) for(int x=0;x<rows[y].length();x++) {
            int color=switch(rows[y].charAt(x)) {
                case 'm' -> 0xff99ad52;
                case 't' -> 0xffe4b37b;
                case 'b' -> 0xff986547;
                case 'h' -> 0xff533e39;
                default -> 0;
            };
            for(int yy=0;yy<scale;yy++) for(int xx=0;xx<scale;xx++)
                image.getPixelWriter().setArgb(x0+scale*x+xx,y0+scale*y+yy,color);
        }
        return image;
    }

    void land(Point2D feet,double radius,double density) {
        origin=feet;
        age=0;
        count=(int)Math.round(Math.clamp(density,0,1)*LIMIT);
        double phase=random.nextDouble(Math.PI*2);
        for(int i=0;i<count;i++) {
            Chip chip=chips[i];
            double theta=phase+(i+random.nextDouble(.1,.9))*Math.PI*2/count;
            chip.dx=Math.cos(theta);
            chip.dy=Math.sin(theta)*.55;
            chip.radius=radius*random.nextDouble(.54,.72);
            chip.speed=random.nextDouble(48,104);
            chip.lift=random.nextDouble(54,90);
            chip.flight=chip.lift/155;
            chip.kind=i%3;
        }
    }

    void advance(double dt) { age+=dt; }

    void draw(GraphicsContext floor,GraphicsContext air) {
        if(age>.64) return;
        for(int i=0;i<count;i++) {
            Chip chip=chips[i];
            if(age>=chip.flight) continue;
            double distance=chip.radius+age*chip.speed;
            double x=Math.rint(origin.getX()+chip.dx*distance);
            double y=origin.getY()+chip.dy*distance;
            double z=age*(chip.lift-155*age);
            var g=chip.dy<0?floor:air;
            g.setGlobalAlpha(Math.min(1,(chip.flight-age)/.085));
            g.drawImage(clods[chip.kind],x-SIZE/2,Math.rint(y-z)-SIZE/2);
        }
        floor.setGlobalAlpha(1);
        air.setGlobalAlpha(1);
    }
}
