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
        return wallRun(masonry, wall, row, first, end, false);
    }

    static Canvas wallRun(Image masonry, boolean[][] wall, int row, int first, int end, boolean elite) {
        return wallRun(masonry, wall, row, first, end, elite, 0);
    }

    static Canvas wallRun(Image masonry, boolean[][] wall, int row, int first, int end, boolean elite, int stage) {
        Canvas image = new Canvas((end - first) * TILE, TILE + WALL_RISE + 5);
        GraphicsContext g = image.getGraphicsContext2D();
        g.setImageSmoothing(false);
        Color top = Color.web(elite ? "#514753" : "#a8a48a");
        Color alternate = Color.web(elite ? "#493e4c" : "#9e9c84");
        Color bevel = Color.web(elite ? "#877781" : "#d3caae");
        Color seam = Color.web(elite ? "#332b39" : "#817e70");
        Color faceShade = elite ? Color.web("#211827", .76) : Color.web("#342f34", .56);
        Color faceSeam = Color.web(elite ? "#282331" : "#3c3937");
        Color detail = Color.web(elite ? "#9e785f" : "#75845a");
        boolean mill=!elite && stage==4, gate=!elite && stage==5;
        if (mill || gate) {
            top=Color.web(mill?"#877258":"#8caab3");
            alternate=Color.web(mill?"#7b674f":"#7997a7");
            bevel=Color.web(mill?"#aa9477":"#d0efe8");
            seam=Color.web(mill?"#382b24":"#223748");
            faceShade=Color.web(mill?"#231917":"#122e44",mill?.75:.71);
            faceSeam=Color.web(mill?"#1c1415":"#0e1c2a");
            detail=Color.web(mill?"#5e6646":"#487670");
        }
        for (int col = first; col < end; col++) {
            int x = (col - first) * TILE;
            boolean exposed = row + 1 == wall.length || !wall[row + 1][col];
            if (exposed) {
                g.setFill(Color.web("#25342b", 0.38));
                g.fillRect(x, TILE + WALL_RISE, TILE, 4);
                // A shaded course of masonry under an overhanging coping stone.
                g.drawImage(masonry, 16 + 16 * (col & 1), 139, TILE, 15, x, TILE, TILE, WALL_RISE);
                g.setFill(faceShade);
                g.fillRect(x, TILE, TILE, WALL_RISE);
                g.setFill(faceSeam);
                g.fillRect(x, TILE, TILE, 2);
                g.fillRect(x, TILE + WALL_RISE - 1, TILE, 1);
                g.fillRect(x + ((row & 1) * 7), TILE + 2, 1, WALL_RISE - 3);
            }
            g.setFill((col + row) % 3 == 0 ? alternate : top);
            g.fillRect(x, 0, TILE, TILE);
            g.setFill(bevel);
            g.fillRect(x + 1, 1, TILE - 2, 1);
            g.setFill(seam);
            g.fillRect(x, 1, 1, TILE - 1);
            g.fillRect(x + 1, TILE - 1, TILE - 1, 1);
            if (col == end - 1) g.fillRect(x + TILE - 2, 0, 2, TILE);
            if (mill || gate) {
                g.setFill(seam);g.fillRect(x,0,TILE,1);
                g.setFill(bevel);g.fillRect(x+1,2,1,11);
                g.setFill(faceSeam);g.fillRect(x+1,14,15,2);
                if (exposed) {
                    g.setFill(detail);g.fillRect(x+2,TILE+3,5,1);
                    g.fillRect(x+9,TILE+8,6,1);
                }
                if ((col+row*3)%5==0) {
                    g.setFill(seam);g.fillRect(x+10,1,3,2);g.fillRect(x+9,3,2,2);
                    g.setFill(bevel);g.fillRect(x+10,5,3,1);
                }
            }
            if ((col * 3 + row) % 7 == 0) {
                g.setFill(detail);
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
        // Contact shadows stay under the feet, including when a canopy fades.
        // Draw stepped pixel silhouettes on the floor once, in the same coordinates as collision.
        for (var obstacle : obstacles) {
            if (obstacle.kind() == RoomTemplate.ObstacleKind.ROCK) continue; // Its sprite includes the contact shadow.
            var bounds = MeadowLayout.collisionBounds(obstacle, 16);
            int x = width / 2 + (int)Math.floor(bounds.x()) - 2;
            int y = height / 2 + MeadowLayout.footY(obstacle) - 3;
            int span = (int)Math.ceil(bounds.width()) + 4;
            g.setFill(Color.web("#293b36", .62));
            g.fillRect(x, y, span, 3);
            g.fillRect(x + 2, y + 3, span - 4, 2);
        }
        return floor;
    }

    static boolean floorCell(int x,int y,int w,int h,boolean round) {
        return x>=0 && y>=0 && x<w && y<h && (!round
                || Math.hypot((x/16)*16+8-w*.5,(y/16)*16+8-h*.5)<=w*.5);
    }

    private static double hash(int x,int y,int seed) {
        int h=x*0x1f1f1f1f ^ y*0x67c9d193 ^ seed;
        h=(h^(h>>>16))*0x45d9f3b;
        h=(h^(h>>>16))*0x45d9f3b;
        return ((h^(h>>>16)) & 0xffff)/65535.;
    }

    static double noise(double x,double y,int seed) {
        int ix=(int)Math.floor(x), iy=(int)Math.floor(y);
        double u=x-ix,v=y-iy;
        u=u*u*(3-2*u); v=v*v*(3-2*v);
        double top=(1-u)*hash(ix,iy,seed)+u*hash(ix+1,iy,seed);
        double bottom=(1-u)*hash(ix,iy+1,seed)+u*hash(ix+1,iy+1,seed);
        return top*(1-v)+bottom*v;
    }

}
