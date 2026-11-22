package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

import com.chambyrinth.map.MeadowLayout;
import com.chambyrinth.map.RoomTemplate;
import javafx.scene.image.WritableImage;
import java.util.List;
import java.util.Random;
import java.util.Set;

final class RoomLandscape {
    static final int TILE = 16;
    static final int WALL_RISE = 13;

    // Includes a one-cell border outside the floor. Shared wall edges use the same footprint.
    static boolean[][] perimeter(int width, int height, boolean round, Set<DoorSide> doors) {
        boolean[][] wall = new boolean[height + 2][width + 2];
        for (int row = 0; row < wall.length; row++) {
            for (int col = 0; col < wall[row].length; col++) {
                double x = col - (width + 1) / 2.0;
                double y = row - (height + 1) / 2.0;
                boolean inside = round ? Math.hypot(x, y) <= width / 2.0
                        : Math.abs(x) < width / 2.0 && Math.abs(y) < height / 2.0;
                if (inside) continue;
                if (round && Math.hypot(Math.max(0, Math.abs(x) - 1), Math.max(0, Math.abs(y) - 1)) > width / 2.0) continue;
                boolean doorway = Math.abs(y) < 2 && doors.contains(x > 0 ? DoorSide.EAST : DoorSide.WEST)
                        || Math.abs(x) < 2 && doors.contains(y > 0 ? DoorSide.SOUTH : DoorSide.NORTH);
                wall[row][col] = !doorway;
            }
        }
        return wall;
    }

    static Canvas wallRun(Image masonry, boolean[][] wall, int row, int first, int end) {
        Canvas image = new Canvas((end - first) * TILE, TILE + WALL_RISE + 5);
        GraphicsContext g = image.getGraphicsContext2D();
        g.setImageSmoothing(false);
        for (int col = first; col < end; col++) {
            int x = (col - first) * TILE;
            boolean exposed = row + 1 == wall.length || !wall[row + 1][col];
            if (exposed) {
                g.setFill(Color.web("#25342b", 0.38));
                g.fillRect(x, TILE + WALL_RISE, TILE, 4);
                // A shaded course of masonry under an overhanging coping stone.
                g.drawImage(masonry, 16 + 16 * (col & 1), 139, TILE, 15, x, TILE, TILE, WALL_RISE);
                g.setFill(Color.web("#342f34", 0.56));
                g.fillRect(x, TILE, TILE, WALL_RISE);
                g.setFill(Color.web("#3c3937"));
                g.fillRect(x, TILE, TILE, 2);
                g.fillRect(x, TILE + WALL_RISE - 1, TILE, 1);
                g.fillRect(x + ((row & 1) * 7), TILE + 2, 1, WALL_RISE - 3);
            }
            g.setFill(Color.web((col + row) % 3 == 0 ? "#9e9c84" : "#a8a48a"));
            g.fillRect(x, 0, TILE, TILE);
            g.setFill(Color.web("#d3caae"));
            g.fillRect(x + 1, 1, TILE - 2, 1);
            g.setFill(Color.web("#817e70"));
            g.fillRect(x, 1, 1, TILE - 1);
            g.fillRect(x + 1, TILE - 1, TILE - 1, 1);
            if (col == end - 1) g.fillRect(x + TILE - 2, 0, 2, TILE);
            if ((col * 3 + row) % 7 == 0) {
                g.setFill(Color.web("#75845a"));
                g.fillRect(x + 2, 3, 5, 2);
                g.fillRect(x + 4, 5, 2, 2);
            }
        }
        return image;
    }

    static Canvas meadow(int width, int height, boolean round, Set<DoorSide> doors, Image grass,
            long seed, List<RoomTemplate.Obstacle> obstacles) {
        Canvas floor = new Canvas(width, height);
        var g = floor.getGraphicsContext2D();
        g.setImageSmoothing(false);
        int key = (int)(seed ^ (seed >>> 32));
        Color dark = Color.web("#345544"), light = Color.web("#91a35e");
        Color soil = Color.web("#ae9e70"), shade = Color.web("#6c7155");
        Color[] grassRamp = new Color[32], trailRamp = new Color[32];
        for(int i=0;i<32;i++) {
            grassRamp[i]=dark.interpolate(light,i/31.0);
            trailRamp[i]=shade.interpolate(soil,i/31.0);
        }
        var pixels=new WritableImage(width/2,height/2);
        var writer=pixels.getPixelWriter();
        var random=new Random(seed);
        for (int y=1;y<height;y+=2) for(int x=1;x<width;x+=2) {
            if (!floorCell(x,y,width,height,round)) continue;
            double cx=x-width*.5, cy=y-height*.5;
            double patch=.64*noise(x/51.,y/38.,key)+.36*noise(x/18.,y/15.,key+41);
            double grain=(random.nextDouble()-.5)*.14;
            double path=Math.hypot(cx,cy);
            for (DoorSide d:doors) {
                double along=cx*d.dx()+cy*d.dy(), across=cx*d.dy()-cy*d.dx();
                if (along>=0) path=Math.min(path,Math.abs(across-4*Math.sin(along/36)));
            }
            double wear=Math.clamp((16+(patch-.5)*13-path)/8,0,1);
            int tone=(int)Math.clamp((patch+grain)*31,0,31);
            // A broken transition of moss and sandy soil along the walked edges.
            writer.setColor(x/2,y/2,random.nextDouble()<wear ? trailRamp[tone]:grassRamp[tone]);
        }
        g.drawImage(pixels,0,0,width,height);
        // Small silhouettes give the ground a scale between individual pixels and the tall tufts.
        Color shortGrass=Color.web("#465e3d",.58), grassTip=Color.web("#adc374",.65);
        Color pathGrit=Color.web("#c9b98b",.58), gritShadow=Color.web("#686449",.45);
        for(int i=0;i<width*height/95;i++) {
            int x=random.nextInt(5,width-5), y=random.nextInt(5,height-5);
            if (!floorCell(x-4,y-4,width,height,round) || !floorCell(x+4,y+3,width,height,round)) continue;
            double cx=x-width*.5, cy=y-height*.5;
            boolean trail=Math.hypot(cx,cy)<12;
            for(var d:doors) {
                double along=cx*d.dx()+cy*d.dy(), across=cx*d.dy()-cy*d.dx();
                if(along>=0 && Math.abs(across-4*Math.sin(along/36))<12) trail=true;
            }
            if(trail) {
                if((i&1)==0) continue;
                g.setFill(gritShadow);g.fillRect(x,y+1,3,1);
                g.setFill(pathGrit);g.fillRect(x,y,2,1);
            } else {
                g.setFill(shortGrass);
                g.fillRect(x,y,3,1);g.fillRect(x-1,y-1,2,1);g.fillRect(x+2,y-2,1,2);
                g.setFill(grassTip);g.fillRect(x+3,y-3,1,1);
            }
        }
        // Small leaf and short-grass litter belongs to the ground beneath each canopy.
        for(var o:obstacles) if(o.kind()==RoomTemplate.ObstacleKind.TREE) {
            int x=width/2+MeadowLayout.footX(o), y=height/2+MeadowLayout.footY(o);
            Random scatter=new Random(seed ^ (x*73856093L) ^ (y*19349663L));
            for(int i=0;i<22;i++) {
                double a=scatter.nextDouble()*Math.PI*2, r=Math.sqrt(scatter.nextDouble())*32;
                int lx=x+(int)(Math.cos(a)*r), ly=y+(int)(Math.sin(a)*r*.82);
                if (!floorCell(lx,ly,width,height,round)) continue;
                if(i%5==0) {
                    g.setGlobalAlpha(.65);
                    g.drawImage(grass,0,256,16,16,lx-4,ly-5,8,8);
                    g.setGlobalAlpha(1);
                } else {
                    g.setFill(i%3==0?Color.web("#b8a05b"):Color.web("#779052"));
                    g.fillRect(lx,ly,3,1);g.fillRect(lx+1,ly-1,2,1);
                }
            }
        }
        return floor;
    }

    private static boolean floorCell(int x,int y,int w,int h,boolean round) {
        return x>=0 && y>=0 && x<w && y<h && (!round
                || Math.hypot((x/16)*16+8-w*.5,(y/16)*16+8-h*.5)<=w*.5);
    }

    private static double hash(int x,int y,int seed) {
        int h=x*0x1f1f1f1f ^ y*0x67c9d193 ^ seed;
        h=(h^(h>>>16))*0x45d9f3b;
        h=(h^(h>>>16))*0x45d9f3b;
        return ((h^(h>>>16)) & 0xffff)/65535.;
    }

    private static double noise(double x,double y,int seed) {
        int ix=(int)Math.floor(x), iy=(int)Math.floor(y);
        double u=x-ix,v=y-iy;
        u=u*u*(3-2*u); v=v*v*(3-2*v);
        double top=(1-u)*hash(ix,iy,seed)+u*hash(ix+1,iy,seed);
        double bottom=(1-u)*hash(ix,iy+1,seed)+u*hash(ix+1,iy+1,seed);
        return top*(1-v)+bottom*v;
    }

    /** A room-fixed shaft of warm light crossing cool skylight, cut by gaps in the canopy. */
    static Canvas sunlight(int w,int h,boolean round,long seed,List<RoomTemplate.Obstacle> obstacles) {
        var canvas=new Canvas(w,h);
        var g=canvas.getGraphicsContext2D();
        g.setImageSmoothing(true);
        var pixels=new WritableImage(w/2,h/2);
        var writer=pixels.getPixelWriter();
        int key=(int)(seed^(seed>>>32));
        double phase=hash(0,0,key)*1.4;
        for(int y=1;y<h;y+=2) for(int x=1;x<w;x+=2) {
            if(!floorCell(x,y,w,h,round)) continue;
            double stripe=x*.018+y*.011+phase;
            double sky=noise(x/95.,y/77.,key+21);
            double sunlight=.55*Math.cos(stripe)+.22*Math.cos(2.7*stripe+sky)
                    +.55*(sky-.5)+.18*noise(x/26.,y/18.,key+33);
            double shadow=0;
            for(var o:obstacles) {
                int fx=w/2+MeadowLayout.footX(o), fy=h/2+MeadowLayout.footY(o);
                boolean tree=o.kind()==RoomTemplate.ObstacleKind.TREE;
                double dx=x-fx, dy=y-fy;
                // Project the foliage away from the upper-right key light.
                double along=(-dx+dy)*.707, across=(dx+dy)*.707;
                double dist=Math.hypot((along-(tree?22:6))/(tree?40:14),across/(tree?28:10));
                if(dist<1.25) {
                    double holes=noise(x/9.,y/7.,key+fx);
                    shadow=Math.max(shadow,Math.clamp((1.15-dist)*1.8,0,1)*(.32+.68*holes)*(tree?1:.72));
                }
            }
            // Narrow shafts inside the broader light break up the edge like gaps between leaves.
            double shaft=Math.max(0,Math.cos(stripe*5+sky*.9));
            double energy=sunlight+.32*shaft*shaft*Math.clamp(sunlight*3,0,1)-shadow*1.55;
            int alpha=(int)Math.clamp(Math.abs(energy)*(energy<0?118:99),0,145);
            writer.setArgb(x/2,y/2,(alpha<<24)|(energy<0?0x19384a:0xffdc90));
        }
        g.drawImage(pixels,0,0,w,h);
        canvas.setMouseTransparent(true);
        return canvas;
    }
}
