package cn.zheguang.demo;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import java.util.Random;

/** Native-resolution title vignette, painted once and displayed at integer scale. */
final class TitleLandscape {
    static Canvas paint(PixelArt art, Image player) {
        Canvas canvas = new Canvas(1280,720);
        var g=canvas.getGraphicsContext2D();
        g.scale(2,2);g.setImageSmoothing(false);
        Random rng=new Random(654184);
        for(int y=0;y<200;y+=4){
            double t=Math.min(1,y/175.);
            Color sky=Color.web("#263d4d").interpolate(Color.web("#e7b886"),t);
            g.setFill(sky);g.fillRect(0,y,640,4);
        }
        for(int i=0;i<80;i++){
            int x=280+rng.nextInt(360),y=8+rng.nextInt(48);
            g.setFill(Color.web("#fff2b4",.45));g.fillRect(x,y,1,1);
        }
        for(int y=-24;y<=24;y+=2){
            int dx=(int)Math.sqrt(24*24-y*y);
            g.setFill(Color.web(y<8?"#ffe1a9":"#f6c18b"));
            g.fillRect(465-dx,81+y,dx*2,2);
        }
        ridge(g,104,"#7c8685",.6,630);
        ridge(g,126,"#536f70",1.4,120);
        ridge(g,148,"#374f55",.9,840);
        for(int i=0;i<105;i++){
            int x=rng.nextInt(645),y=152+rng.nextInt(12),h=5+rng.nextInt(13);
            g.setFill(Color.web("#324c49"));g.fillRect(x-1,y-h,2,h);
            for(int k=0;k<h;k+=3)g.fillRect(x-k/4,y-h+k,Math.max(2,k/2),3);
        }
        g.setFill(Color.web("#42665d"));g.fillRect(0,160,640,200);
        for(int i=0;i<650;i++) {
            int x=rng.nextInt(640),y=160+rng.nextInt(200);
            g.setFill(Color.web(i%3==0?"#5c7862":"#395c54"));g.fillRect(x,y,2+rng.nextInt(7),1);
        }
        for(int y=160;y<360;y++){
            int stream=(int)(435+Math.sin(y/33.)*(y-132)*.62);
            int width=4+(y-160)/3;
            g.setFill(Color.web("#809276"));g.fillRect(stream-3,y,width+6,1);
            g.setFill(Color.web("#506f73"));g.fillRect(stream,y,width,1);
            if(y%4==0){g.setFill(Color.web("#90ac96"));g.fillRect(stream+width/3,y,width/2,1);}
        }
        for(int i=0;i<16;i++){
            int x=245+rng.nextInt(395),y=171+rng.nextInt(12);
            sprite(g,art.fixture("tree"),x,y, .32+(y-170)*.015);
        }
        for(int x=368;x<464;x+=32) art.drawBridgeSection(g,x,202);
        sprite(g,art.fixture("tree"),548,221,1.25);
        sprite(g,art.fixture("bush"),488,221,.8);
        g.drawImage(player,128,0,64,64,426,183,54,54);
        sprite(g,art.fixture("tree"),311,250,1.12);
        sprite(g,art.fixture("bush"),604,261,1.1);
        sprite(g,art.fixture("tree"),616,375,2.55);
        sprite(g,art.fixture("tree"),318,390,1.9);
        for(int x=0;x<405;x+=4){
            double fade=1-Math.pow(x/405.,2.5);
            g.setFill(Color.web("#132825",.92*fade));g.fillRect(x,0,4,360);
        }
        return canvas;
    }
    private static void ridge(GraphicsContext g,int floor,String color,double frequency,int offset) {
        g.setFill(Color.web(color));
        for(int x=0;x<640;x+=2){
            int y=(int)(floor+12*Math.sin((x+offset)*frequency/34)+9*Math.sin((x-offset)/57.));
            g.fillRect(x,y,2,163-y);
        }
    }
    private static void sprite(GraphicsContext g,ImageView v,double x,double bottom,double scale) {
        var f=v.getViewport();
        double w=f.getWidth()*scale,h=f.getHeight()*scale;
        g.drawImage(v.getImage(),f.getMinX(),f.getMinY(),f.getWidth(),f.getHeight(),x-w/2,bottom-h,w,h);
    }
}
