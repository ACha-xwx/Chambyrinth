package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** World-anchored scenery for the five river stages. Never contributes to navigation or collision. */
final class RiverLandscape {
    private static final int CELL = 40 * RoomLandscape.TILE;
    private record Cell(int x, int y) {}

    enum Surface { ROAD, CROSSING, TIMBER }

    static Surface surface(int stage, RoomNode a, RoomNode b) {
        boolean exit = a.kind()==RoomKind.EXIT || b.kind()==RoomKind.EXIT;
        return switch (stage) {
            case 1, 3 -> exit ? Surface.CROSSING : Surface.ROAD;
            case 2 -> exit || (Math.min(a.id(), b.id()) & 1)==1 ? Surface.CROSSING : Surface.ROAD;
            case 4 -> Surface.TIMBER;
            case 5 -> Surface.ROAD;
            default -> throw new IllegalArgumentException("Unknown river stage: " + stage);
        };
    }

    static void shadeFloor(Canvas ground, boolean round, int stage) {
        Color shade = switch(stage) {
            case 2 -> Color.rgb(12,66,62,.16);
            case 3 -> Color.rgb(115,62,32,.19);
            case 4 -> Color.rgb(30,82,99,.21);
            case 5 -> Color.rgb(26,47,77,.36);
            default -> Color.TRANSPARENT;
        };
        var g=ground.getGraphicsContext2D();
        int w=(int)ground.getWidth(), h=(int)ground.getHeight();
        g.setFill(shade);
        for (int y=0;y<h;y+=16) for(int x=0;x<w;x+=16)
            if (RoomLandscape.floorCell(x,y,w,h,round)) g.fillRect(x,y,16,16);
    }

    static Group fields(GameMap map, PixelArt art, int stage) {
        // Reuse three painted patches rather than allocating a giant canvas for sparse maps.
        var base = stage < 4 ? RoomLandscape.meadow(CELL, CELL, false, Set.of(), art.grass,
                map.seed(), List.of()).snapshot(null,null) : null;
        Image[] patches = new Image[3];
        for (int i=0;i<patches.length;i++)
            patches[i] = patch(art, stage, base, new Random(map.seed()+i*7919L), i);
        var world = new Group();
        world.setMouseTransparent(true);
        var cells = new HashSet<Cell>();
        for (var room : map.rooms()) {
            for (int j=-1;j<=1;j++) for (int i=-1;i<=1;i++) {
                int x=room.gridX()+i, y=room.gridY()+j;
                if (!cells.add(new Cell(x,y))) continue;
                var field = new ImageView(patches[Math.floorMod(31*x+17*y+x*y,patches.length)]);
                field.setSmooth(false);
                field.relocate(x*CELL-CELL/2,y*CELL-CELL/2);
                world.getChildren().add(field);
            }
        }
        for (var room : map.rooms()) {
            var bank = foundation(room, stage);
            bank.relocate(room.centerX()*RoomLandscape.TILE-bank.getWidth()/2,
                    room.centerY()*RoomLandscape.TILE-bank.getHeight()/2);
            world.getChildren().add(bank);
        }
        return world;
    }

    private static Image patch(PixelArt art, int stage, Image base, Random random, int variant) {
        var tile = new Canvas(CELL,CELL);
        var g = tile.getGraphicsContext2D();
        g.setImageSmoothing(false);
        if (stage >= 4) {
            openWater(g,random,stage,variant);
            return tile.snapshot(null,null);
        }
        g.drawImage(base,0,0);
        for(int i=0;i<24;i++) {
            g.setFill(Color.rgb(95,123,79,(24-i)/24.0));
            g.fillRect(i,0,1,CELL);g.fillRect(CELL-1-i,0,1,CELL);
            g.fillRect(0,i,CELL,1);g.fillRect(0,CELL-1-i,CELL,1);
        }
        if (stage==1) {
            wheat(g,random,10,12,186+random.nextInt(53),162+random.nextInt(43));
            wheat(g,random,393,449,237,180);
            if (variant==0) wheat(g,random,8,415,116,214);
        } else if (stage==2) {
            marsh(g,random,115,165+variant*17);
            marsh(g,random,520,432+variant*22);

        }
        var tree = art.fixture("tree");
        var bush = art.fixture("bush");
        for (int y=0; y<572; y+=34) {
            for (int x=0; x<578; x+=38) {
                int dx=Math.abs(x+31-320), dy=Math.abs(y+37-320);
                if (stage!=1 && (x<232 && y<260 || x>382 && y>318)) continue;
                if (dx<62 || dy<74 || Math.max(dx,dy)<166) continue;
                if (stage==1 && (x<238 && y<210 || x>345 && y>400 || variant==0 && x<118 && y>364)) continue;
                boolean grove = x>355 && y<235 || x<250 && y>360 && x>106;
                if (random.nextDouble() > (grove ? .54 : .16)) continue;
                var plant = grove && random.nextBoolean() ? tree :
                        stage==1 ? bush : art.meadowShrub(random.nextInt(2));
                var clip = plant.getViewport();
                int px=x+random.nextInt(8), py=y+random.nextInt(8);
                g.setFill(Color.rgb(23,43,35,.42));
                g.fillOval(px,py+clip.getHeight()-12,clip.getWidth(),15);
                g.drawImage(plant.getImage(),clip.getMinX(),clip.getMinY(),clip.getWidth(),clip.getHeight(),
                        px,py,clip.getWidth(),clip.getHeight());
            }
        }
        g.setFill(switch(stage) {
            case 2 -> Color.rgb(17,45,53,.47);
            case 3 -> Color.rgb(24,38,39,.53);
            default -> Color.rgb(15,36,33,.39);
        });
        g.fillRect(0,0,CELL,CELL);
        return tile.snapshot(null,null);
    }


    private static void wheat(GraphicsContext g, Random random, int x, int y, int w, int h) {
        var straw=Color.web("#b39a51");
        var tips=Color.web("#d4bb6b");
        var earth=Color.web("#79713c");
        for(int row=y+14;row<y+h;row+=8) {
            int inset=random.nextInt(6)+(int)(10*Math.pow((row-y)*2.0/h-1,2)+5*(1+Math.sin(row/25.)));
            g.setFill(earth);
            g.fillRect(x+inset,row-7,w-2*inset,8);
            for(int col=x+inset+random.nextInt(3);col<x+w-inset;col+=4) {
                int top=row-8-random.nextInt(6);
                g.setFill(straw);
                g.fillRect(col,top,2,row-top);
                g.fillRect(col+2,top+2,1,3);
                g.setFill(tips);
                g.fillRect(col+1,top,2,random.nextInt(2,5));
            }
        }
    }

    // Work in distance along the connection and distance across it for both orientations.
    private static GraphicsContext along(Canvas canvas, boolean horizontal) {
        var g=canvas.getGraphicsContext2D();
        if (!horizontal) g.transform(0,1,1,0,0,0);
        return g;
    }

    static Canvas track(int length, boolean horizontal, int stage) {
        var canvas=new Canvas(horizontal ? length : 64,horizontal ? 64 : length);
        var g=along(canvas,horizontal);
        var random=new Random(length);
        int lo=horizontal ? PixelArt.HORIZONTAL_BRIDGE_DECK_TOP : 8, hi=horizontal ? 56 : 48;
        var soil=Color.web(stage==2 ? "#776e54" : "#92805a");
        var rut=Color.web("#806f4d");
        var pebble=Color.web("#b4a075");
        if (stage==3 || stage==5) {
            paving(g,random,length,lo,hi,stage);
            return canvas;
        }
        for(int x=0;x<length;x+=2) {
            int edge=lo-random.nextInt(4);
            g.setFill(soil);
            g.fillRect(x,edge,2,hi-edge+random.nextInt(4));
            g.setFill(rut);
            int drift=(int)(2*Math.sin(x/36.));
            g.fillRect(x,lo+8+drift,2,3);
            g.fillRect(x,hi-9+drift,2,3);
            if(random.nextBoolean()) {
                g.setFill(pebble);
                g.fillRect(x,random.nextInt(lo,hi),2,1);
            }
        }
        for(int edge : new int[]{lo-6,hi+3}) {
            g.setFill(Color.web("#392f26"));
            g.fillRect(0,edge,length,4);
            g.setFill(Color.web("#856646"));
            g.fillRect(0,edge,length,2);
            for(int x=4;x<length-4;x+=30) {
                g.setFill(Color.web("#49382c"));g.fillRect(x,edge-3,6,10);
                g.setFill(Color.web("#b09262"));g.fillRect(x+1,edge-3,4,3);
            }
        }
        return canvas;
    }

    static Canvas channel(int length, boolean horizontal, int stage) {
        int span=CELL;
        var canvas=new Canvas(horizontal ? length : span,horizontal ? span : length);
        var g=along(canvas,horizontal);
        var random=new Random(length);
        Color[] bands={Color.web("#677144"),Color.web("#574e36"),Color.web("#416c58"),Color.web("#2a594f"),Color.web("#214b47")};
        if (stage==2) bands[4]=Color.web("#263e47");
        if (stage==3) bands=new Color[]{Color.web("#485439"),Color.web("#443d31"),Color.web("#294a41"),Color.web("#235457"),Color.web("#153f48")};
        int[] inset={0,6,10,18,32};
        for(int y=0;y<span;y+=2) {
            double t=(y-span/2.)/(span/2.);
            int radius=(int)((length/2.-18)*Math.sqrt(1-t*t));
            int mid=length/2+(int)(Math.sin(y/41.)*radius*.12);
            int width=(int)(radius*(.85+.06*Math.sin(y/19.)))-random.nextInt(3);
            for(int i=0;i<bands.length;i++) {
                int r=width-inset[i];
                if (r<=0) break;
                g.setFill(bands[i]);g.fillRect(mid-r,y,2*r,2);
            }
            if(width>12 && random.nextInt(5)==0) {
                int x=mid+(random.nextBoolean()?1:-1)*(width-4);
                g.setFill(Color.web("#89904e"));
                g.fillRect(x,y,horizontal?2:7,horizontal?7:2);
                g.fillRect(x+3,y+3,2,3);
            }
        }
        // Paint on top of the completed water so the ripples always run horizontally.
        g.setTransform(1,0,0,1,0,0);
        for(int i=0;i<135;i++) {
            int along=length/2+random.nextInt(-length/5,length/5);
            int across=random.nextInt(84,span-84);
            if(Math.abs(across-span/2)<43) continue;
            int x=horizontal ? along : across, y=horizontal ? across : along;
            g.setFill(Color.rgb(134,180,137,.24));
            g.fillRect(x-4,y+4,random.nextInt(5,16),1);
            if(i%9!=0) continue;
            g.setFill(Color.web("#153f39"));g.fillOval(x,y+2,9,6);
            g.setFill(Color.web("#537849"));g.fillOval(x,y,9,6);
            g.setFill(Color.web("#749052"));g.fillRect(x+2,y,4,2);
        }
        if (!horizontal) g.transform(0,1,1,0,0,0);
        g.setFill(Color.rgb(8,30,28,.42));
        g.fillRect(16,span/2-25,length-32,59);
        return canvas;
    }

    // Paint underneath the walls: grass verge, wet mud, mill footing, quay or floodgate.
    private static Canvas foundation(RoomNode room,int stage) {
        int w=room.template().widthTiles()*16, h=room.template().heightTiles()*16;
        boolean round=room.template().shape()==RoomShape.CIRCLE;
        var canvas=new Canvas(w+160,h+160);
        var g=canvas.getGraphicsContext2D();
        var rng=new Random(room.id()*37L+stage);
        Color[] edges=switch(stage) {
            case 1 -> new Color[]{Color.web("#536c40",.6),Color.web("#697940",.46),Color.web("#263826",.55)};
            case 2 -> new Color[]{Color.web("#375a45"),Color.web("#5c6445"),Color.web("#243c34")};
            case 3 -> new Color[]{Color.web("#384333"),Color.web("#64533c"),Color.web("#2f2928")};
            case 4 -> new Color[]{Color.web("#366963"),Color.web("#544735"),Color.web("#937650")};
            default -> new Color[]{Color.web("#284651"),Color.web("#202e3a"),Color.web("#49545a")};
        };
        g.translate(80+w/2.,80+h/2.);
        Color rush=Color.web("#8b9959"), grass=Color.web("#52694a"), slate=Color.web("#344f59");
        for(int y=-h/2-76;y<h/2+76;y+=4) {
            for(int x=-w/2-76;x<w/2+76;x+=4) {
                double dx=Math.abs(x+2)-w/2., dy=Math.abs(y+2)-h/2.;
                double d=round ? Math.hypot(x+2,y+2)-w/2. : Math.max(dx,dy);
                if(d<0 || d>74) continue;
                double fringe=42+7*Math.sin(y*.09+x*.08);
                if(stage>=4) {
                    if (!round && dx>0 && dy>0) d=Math.hypot(dx,dy);
                    fringe=52+10*Math.sin(x*.057+y*.036+room.id())+6*Math.cos(y*.12-x*.07);
                }
                if(d>fringe+rng.nextInt(5)) continue;
                g.setFill(edges[d<22 ? 2 : d<30 ? 1 : 0]);
                if (stage==4 && d>28 && d<fringe-9) g.setFill(grass);
                if (stage==5 && d>30 && d<fringe-12) g.setFill(slate);
                g.fillRect(x,y,4,4);
                if (stage==4 && d>32 && d<fringe-9 && rng.nextInt(15)==0) {
                    g.setFill(rush);g.fillRect(x,y-5,2,8);g.fillRect(x+3,y-3,1,5);
                }
                if (rng.nextInt(9)==0) {
                    g.setFill(Color.rgb(190,191,134,.22));g.fillRect(x,y,3,1);
                }
            }
        }
        return canvas;
    }

    private static void marsh(GraphicsContext g,Random rng,int cx,int cy) {
        Color[] mud={Color.web("#495c39"),Color.web("#537361"),Color.web("#325558")};
        for(int y=-78;y<=78;y+=2) {
            int half=(int)(Math.sqrt(78*78-y*y)*1.15+6*Math.sin(y/9.)+rng.nextInt(5));
            int center=cx+(int)(12*Math.sin(y/22.));
            for(int i=0;i<3 && half>i*8;i++) {
                g.setFill(mud[i]);g.fillRect(center-half+i*8,cy+y,2*half-16*i,2);
            }
        }
        for(int i=0;i<45;i++) {
            double a=rng.nextDouble()*Math.PI*2;
            int x=cx+(int)(Math.cos(a)*94), y=cy+(int)(Math.sin(a)*76);
            g.setFill(Color.web("#93a159"));g.fillRect(x,y-9,2,10);g.fillRect(x+3,y-6,2,6);
            if(i%4!=0) continue;
            g.setFill(Color.web("#c3abbd"));g.fillRect(x,y-5,3,6);
            g.setFill(Color.web("#82518b"));g.fillRect(x-4,y-8,12,4);g.fillRect(x-2,y-11,8,4);
            g.setFill(Color.web("#ca8ac5"));g.fillRect(x-1,y-10,4,2);
        }
    }

    static Canvas mill(int length) {
        // Keep the wheel on the verge of a real connection, clear of room foundations.
        int width=Math.min(144,length-48);
        var wheel=new Canvas(width,Math.ceil(width*124./184));
        var g=wheel.getGraphicsContext2D();
        g.save();
        g.scale(width/184.,width/184.);
        var rng=new Random(length);
        // Open flume between two timber supports, foam at the downstream lip.
        g.setFill(Color.web("#102c33",.68));g.fillOval(18,15,151,104);
        for(int i=0;i<68;i++) {
            int x=rng.nextInt(28,149),y=rng.nextInt(20,117);
            g.setFill(Color.web(i%4==0?"#92c7ad":"#468e85",.74));
            g.fillRect(x,y,rng.nextInt(2,14),2);
        }
        for(int x:new int[]{12,148}) {
            g.setFill(Color.web("#221f22"));g.fillRect(x,4,21,114);
            for(int i=0;i<3;i++) {
                g.setFill(Color.web(i==1?"#70402a":"#955d35"));g.fillRect(x+2,5+i*36,16,35);
                g.setFill(Color.web("#c08e53"));g.fillRect(x+2,5+i*36,3,31);
                g.setFill(Color.web("#433332"));g.fillRect(x+9,11+i*36,2,15);
            }
        }
        for(int y:new int[]{17,85}) {
            g.setFill(Color.web("#231b1a"));g.fillRect(5,y,171,15);
            g.setFill(Color.web("#855336"));g.fillRect(7,y+2,167,8);
            g.setFill(Color.web("#ca9050"));g.fillRect(7,y+2,167,2);
            for(int x:new int[]{16,152}) {
                g.setFill(Color.web("#313338"));g.fillRect(x,y-2,12,16);
                g.setFill(Color.web("#ce9858"));g.fillRect(x+4,y+3,4,4);
            }
        }
        g.translate(90,56);
        for(int i=0;i<12;i++) {
            g.rotate(30);
            g.setFill(Color.web("#2e2020"));g.fillRect(-4,0,8,48);g.fillRect(-12,43,24,11);
            g.setFill(Color.web("#bb7a43"));g.fillRect(-2,0,4,46);g.fillRect(-11,44,22,6);
            g.setFill(Color.web("#efb96c"));g.fillRect(-11,44,20,2);g.fillRect(-2,10,1,26);
        }
        g.setStroke(Color.web("#302321"));g.setLineWidth(6);g.strokeOval(-38,-38,76,76);
        g.setStroke(Color.web("#cc904c"));g.setLineWidth(2);g.strokeOval(-39,-40,78,78);
        g.setFill(Color.web("#373939"));g.fillOval(-12,-12,24,24);
        g.setFill(Color.web("#b08654"));g.fillRect(-5,-5,10,10);
        g.restore();
        return wheel;
    }

    private static void openWater(GraphicsContext g,Random rng,int stage,int variant) {
        boolean deep=stage==5;
        g.setFill(Color.web(deep?"#142938":"#1c4949"));g.fillRect(0,0,CELL,CELL);
        for(int i=0;i<1050;i++) {
            int x=rng.nextInt(12,CELL-36),y=rng.nextInt(6,CELL-8);
            g.setFill(i%3==0 ? Color.rgb(116,170,172,.14) : Color.rgb(8,24,36,.16));
            g.fillRect(x,y,rng.nextInt(5,29),rng.nextInt(1,4));
        }
        for(int i=0;i<4;i++) {
            int x=(i%2==0?24:412)+rng.nextInt(66),y=(i<2?42:405)+rng.nextInt(114);
            if(deep && i!=variant) {
                // No stair-like paths in the water: only the opened cellar is walkable.
                for(int k=0;k<14;k++) {
                    int px=x+rng.nextInt(86),py=y+rng.nextInt(36);
                    g.setFill(Color.rgb(95,158,173,.18));g.fillRect(px,py,rng.nextInt(4,20),1);
                }
                continue;
            }
            if(deep) {
                // Broken courses of submerged stone and the bars of the old sluice.
                g.setFill(Color.web("#0e202e"));g.fillRect(x,y,88,65);
                for(int k=0;k<7;k++) {
                    g.setFill(Color.web("#263d47"));g.fillRect(x+6+12*k,y,4,63);
                    g.setFill(Color.web("#344b50"));g.fillRect(x+6+12*k,y,1,59);
                }
                for(int j=0;j<2;j++) for(int k=0;k<5;k++) {
                    if(rng.nextInt(5)==0) continue;
                    g.setFill(Color.web("#314855"));g.fillRect(x-6+k*20,y-6+j*62,18,12);
                    g.setFill(Color.web("#46606a"));g.fillRect(x-6+k*20,y-6+j*62,18,2);
                }
            } else {
                for(int k=0;k<16;k++) {
                    int px=x+rng.nextInt(93),py=y+rng.nextInt(57);
                    g.setFill(Color.web("#143c3e"));g.fillOval(px,py+2,11,7);
                    g.setFill(Color.web("#507951"));g.fillOval(px,py,11,7);
                    g.setFill(Color.web("#70935c"));g.fillRect(px+2,py,5,2);
                }
                if(i==variant) for(int k=0;k<4;k++) {
                    int px=x+25*k,py=y+76;
                    g.setFill(Color.web("#15393c"));g.fillOval(px-4,py+11,20,7);
                    g.setFill(Color.web("#523d30"));g.fillRect(px,py-10,10,24);
                    g.setFill(Color.web("#a48257"));g.fillRect(px,py-10,10,5);
                    g.setFill(Color.web("#856a4c"));g.fillRect(px,py,10,3);
                }
            }
        }
    }

    private static void paving(GraphicsContext g,Random rng,int length,int lo,int hi,int stage) {
        boolean gate=stage==5;
        Color seam=Color.web(gate?"#172633":"#3d3029");
        Color light=Color.web(gate?"#a7bec0":"#d6b480"), dark=Color.web(gate?"#526d80":"#89674a");
        Color rim=Color.web(gate?"#d4eee5":"#ffe0a0"), post=Color.web(gate?"#172533":"#332625");
        Color metal=Color.web(gate?"#61acae":"#d88b43");
        g.setFill(seam);g.fillRect(0,lo-8,length,hi-lo+16);
        for(int row=0;row<3;row++) {
            int top=lo+row*(hi-lo)/3, height=lo+(row+1)*(hi-lo)/3-top;
            for(int x=row%2==0?0:-12;x<length;x+=24) {
                g.setFill(dark.interpolate(light,rng.nextDouble(.38,.86)));g.fillRect(x,top,23,height-1);
                g.setFill(light);g.fillRect(x+1,top,21,1);g.fillRect(x,top+1,1,height-3);
                g.setFill(dark);g.fillRect(x+1,top+height-2,22,1);
                if(rng.nextBoolean()) g.fillRect(x+rng.nextInt(3,17),top+3,3,1);
                if(rng.nextInt(4)==0) {g.fillRect(x+18,top,3,2);g.fillRect(x+17,top+2,2,1);}
            }
        }
        for(int edge:new int[]{lo-8,hi}) {
            g.setFill(post);g.fillRect(0,edge,length,8);
            for(int x=0;x<length;x+=16) {
                g.setFill(dark);g.fillRect(x,edge+1,15,5);
                g.setFill(light);g.fillRect(x,edge+1,15,3);
                g.setFill(rim);g.fillRect(x+1,edge+1,13,1);
                if(x%48!=0) continue;
                g.setFill(post);g.fillRect(x,edge,9,8);
                g.setFill(metal);g.fillRect(x+2,edge+1,5,5);
                g.setFill(rim);g.fillRect(x+2,edge+1,4,1);
                g.setFill(seam);g.fillRect(x+4,edge+3,1,2);
            }
        }
    }
}
