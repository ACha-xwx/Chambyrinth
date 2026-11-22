package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

/** The arena marker is baked at two world pixels per texel, once per locked direction. */
final class SlimeSweepView {
    private static final int RADIUS=(int)SlimeEncounter.EDGE;
    private static final int TEXELS=RADIUS+1;
    private static final double SAFE=SlimeEncounter.SWEEP_SAFE_RADIUS;
    private static final Color BEAM_EDGE=Color.web("#7e3448"), BEAM=Color.web("#ff9a54"), CORE=Color.web("#fff0ae");
    private final WritableImage marking=new WritableImage(TEXELS,TEXELS);
    private final int[] colors=new int[TEXELS*TEXELS];
    private Point2D direction;

    void draw(GraphicsContext g,Point2D axis,double elapsed,double windup) {
        if(!axis.equals(direction)) {
            direction=axis;
            paintArea(axis);
        }
        // Keep a readable marker throughout windup, then let the moving front take priority.
        double pulse=.92+.08*Math.sin(Math.max(0,elapsed+windup)*Math.PI*5);
        g.setGlobalAlpha(elapsed<0 ? pulse : .68);
        g.setImageSmoothing(false);
        g.drawImage(marking,-RADIUS-1,-RADIUS-1,TEXELS*2,TEXELS*2);
        g.setGlobalAlpha(1);
        if(elapsed>=0 && elapsed<=SlimeEncounter.SWEEP_DURATION) drawBeam(g,axis,elapsed);
    }

    private void paintArea(Point2D axis) {
        for(int row=0;row<TEXELS;row++) for(int col=0;col<TEXELS;col++) {
            int x=col*2-RADIUS,y=row*2-RADIUS;
            double r=Math.hypot(x,y);
            int color=0;
            if(r>=SAFE-2 && r<SAFE+1) color=0xffffefb0;
            else if(SlimeEncounter.inSweepArea(x,y,axis)) {
                double ahead=x*axis.getX()+y*axis.getY(), across=y*axis.getX()-x*axis.getY();
                int u=Math.floorMod((int)Math.round(ahead)+20,40)-20;
                int v=Math.floorMod((int)Math.round(across)+18,36)-18;
                int chevron=Math.abs(u-(4-Math.abs(v)));
                if(ahead<2) color=0xffffba78;
                else if(r<SAFE+2 || r>RADIUS-2) color=0xf6a64d58;
                else if(r<SAFE+4 || r>RADIUS-4) color=0xeeffc47f;
                else if(Math.abs(v)<=6 && chevron<=1) color=0xefffbe7d;
                else if(Math.abs(v)<=7 && chevron<=3) color=0xd16e3640;
                else color=Math.floorMod(u+v,16)<3 ? 0x9bbb6259 : 0x82a34351;
            }
            colors[row*TEXELS+col]=color;
        }
        marking.getPixelWriter().setPixels(0,0,TEXELS,TEXELS,PixelFormat.getIntArgbInstance(),colors,0,TEXELS);
    }

    private void drawBeam(GraphicsContext g,Point2D axis,double elapsed) {
        double front=SlimeEncounter.sweepPosition(elapsed);
        int span=(int)Math.sqrt(Math.max(0,RADIUS*RADIUS-front*front));
        for(int pass=0;pass<3;pass++) {
            int radius=4-pass;
            g.setFill(pass==0?BEAM_EDGE:pass==1?BEAM:CORE);
            for(int across=-span;across<=span;across+=2) {
                double x=axis.getX()*front-axis.getY()*across, y=axis.getY()*front+axis.getX()*across;
                if(Math.hypot(x,y)<SAFE+radius) continue;
                g.fillRect(Math.rint(x)-radius,Math.rint(y)-radius,2*radius,2*radius);
            }
        }
    }
}
