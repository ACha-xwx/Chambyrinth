package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
            case 1, 4 -> exit ? Surface.CROSSING : Surface.ROAD;
            case 2 -> exit || (Math.min(a.id(), b.id()) & 1)==1 ? Surface.CROSSING : Surface.ROAD;
            case 3 -> Surface.TIMBER;
            case 5 -> Surface.ROAD;
            default -> throw new IllegalArgumentException("Unknown river stage: " + stage);
        };
    }

    static void shadeFloor(Canvas ground, boolean round, int stage) {
        Color shade = switch(stage) {
            case 2 -> Color.rgb(12,66,62,.16);
            case 3 -> Color.rgb(26,78,94,.19);
            case 4 -> Color.rgb(115,62,32,.19);
            case 5 -> Color.rgb(26,47,77,.36);
            default -> Color.TRANSPARENT;
        };
        var g=ground.getGraphicsContext2D();
        int w=(int)ground.getWidth(), h=(int)ground.getHeight();
        g.setFill(shade);
        for (int y=0;y<h;y+=16) for(int x=0;x<w;x+=16)
            if (RoomLandscape.floorCell(x,y,w,h,round)) g.fillRect(x,y,16,16);
    }

    static double stagePollution(int stage, double progress) {
        double t = Math.clamp(progress, 0.0, 1.0);
        return switch (stage) {
            case 1 -> 0.04 + 0.10 * t;
            case 2 -> 0.22 + 0.24 * t;
            case 3 -> 0.28 + 0.26 * t;
            case 4 -> 0.18 + 0.82 * t;
            case 5 -> 0.65 + 0.35 * t;
            default -> 0.0;
        };
    }

    static double bridgePollution(GameMap map, int stage, RoomNode a, RoomNode b) {
        if (map == null) return stagePollution(stage, 0.5);
        var progress = roomProgress(map);
        double pa = progress.getOrDefault(a.id(), 0.5);
        double pb = progress.getOrDefault(b.id(), 0.5);
        double t = 0.5 * (pa + pb);
        if (a.kind() == RoomKind.EXIT || b.kind() == RoomKind.EXIT) t = Math.max(t, 0.92);
        return stagePollution(stage, t);
    }

    private static Map<Integer, Double> roomProgress(GameMap map) {
        var fromStart = bfsDistances(map, map.entranceId());
        var fromExit = bfsDistances(map, map.exitId());
        int span = Math.max(1, fromStart.getOrDefault(map.exitId(), 1));
        var progress = new HashMap<Integer, Double>();
        for (var room : map.rooms()) {
            int ds = fromStart.getOrDefault(room.id(), 0);
            int de = fromExit.getOrDefault(room.id(), span);
            double t = Math.clamp(0.65 * (1.0 - (double) de / span) + 0.35 * ((double) ds / span), 0.0, 1.0);
            if (room.id() == map.entranceId()) t = 0.0;
            if (room.id() == map.exitId()) t = 1.0;
            progress.put(room.id(), t);
        }
        return progress;
    }

    private static Map<Integer, Integer> bfsDistances(GameMap map, int origin) {
        var dist = new HashMap<Integer, Integer>();
        var queue = new ArrayDeque<Integer>();
        dist.put(origin, 0);
        queue.add(origin);
        while (!queue.isEmpty()) {
            int id = queue.remove();
            int nextDist = dist.get(id) + 1;
            for (int neighbor : map.adjacency().getOrDefault(id, List.of())) {
                if (dist.putIfAbsent(neighbor, nextDist) == null) queue.add(neighbor);
            }
        }
        return dist;
    }

    static Group fields(GameMap map, PixelArt art, int stage) {
        return fields(map, art, stage, null);
    }

    static Group fields(GameMap map, PixelArt art, int stage, List<Node> dirtyWaterLayers) {
        // Reuse three painted patches rather than allocating a giant canvas for sparse maps.
        boolean openRiver = stage == 3 || stage == 5;
        var base = !openRiver ? RoomLandscape.meadow(CELL, CELL, false, Set.of(), art.grass,
                map.seed(), List.of()).snapshot(null,null) : null;
        var world = new Group();
        world.setMouseTransparent(true);
        var cells = new HashSet<Cell>();
        if (openRiver) {
            var progress = roomProgress(map);
            double[] tiers = stage == 5 ? new double[]{0.66, 0.84, 1.00} : new double[]{0.28, 0.42, 0.54};
            Image[] cleanPatches = stage == 5 ? new Image[3] : null;
            if (cleanPatches != null) {
                for (int i = 0; i < 3; i++)
                    cleanPatches[i] = openWaterPatch(new Random(map.seed() + i * 7919L), stage, i, 0.0);
            }
            Image[][] dirtyPatches = new Image[tiers.length][3];
            for (int t = 0; t < tiers.length; t++) {
                for (int i = 0; i < 3; i++)
                    dirtyPatches[t][i] = openWaterPatch(new Random(map.seed() + i * 7919L), stage, i, tiers[t]);
            }
            var dirtyGroup = stage == 5 ? new Group() : null;
            for (var room : map.rooms()) {
                for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
                    int x = room.gridX() + i, y = room.gridY() + j;
                    if (!cells.add(new Cell(x, y))) continue;
                    int variant = Math.floorMod(31 * x + 17 * y + x * y, 3);
                    double cellProg = nearestRoomProgress(map, progress, x, y);
                    int tier = cellProg < 0.35 ? 0 : (cellProg < 0.72 ? 1 : 2);
                    if (cleanPatches != null) {
                        var cleanView = new ImageView(cleanPatches[variant]);
                        cleanView.setSmooth(false);
                        cleanView.relocate(x * CELL - CELL / 2, y * CELL - CELL / 2);
                        world.getChildren().add(cleanView);
                    }
                    var dirtyView = new ImageView(dirtyPatches[tier][variant]);
                    dirtyView.setSmooth(false);
                    dirtyView.relocate(x * CELL - CELL / 2, y * CELL - CELL / 2);
                    if (dirtyGroup != null) dirtyGroup.getChildren().add(dirtyView);
                    else world.getChildren().add(dirtyView);
                }
            }
            if (dirtyGroup != null) {
                world.getChildren().add(dirtyGroup);
                if (dirtyWaterLayers != null) dirtyWaterLayers.add(dirtyGroup);
            }
        } else {
            Image[] patches = new Image[3];
            for (int i=0;i<patches.length;i++)
                patches[i] = patch(art, stage, base, new Random(map.seed()+i*7919L), i);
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
        }
        for (var room : map.rooms()) {
            var bankCanvas = foundation(room, stage, art);
            var bank = new ImageView(transparentSnapshot(bankCanvas));
            bank.setSmooth(false);
            bank.relocate(room.centerX()*RoomLandscape.TILE-bankCanvas.getWidth()/2,
                    room.centerY()*RoomLandscape.TILE-bankCanvas.getHeight()/2);
            world.getChildren().add(bank);
        }
        return world;
    }

    static Image transparentSnapshot(Canvas canvas) {
        var params = new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        return canvas.snapshot(params, null);
    }

    private static double nearestRoomProgress(GameMap map, Map<Integer, Double> progress, int gx, int gy) {
        double bestDist = Double.POSITIVE_INFINITY;
        double bestProg = 0.5;
        for (var room : map.rooms()) {
            double d = Math.hypot(room.gridX() - gx, room.gridY() - gy);
            if (d < bestDist) {
                bestDist = d;
                bestProg = progress.getOrDefault(room.id(), 0.5);
            }
        }
        return bestProg;
    }

    private static Image openWaterPatch(Random random, int stage, int variant, double pollution) {
        var tile = new Canvas(CELL, CELL);
        var g = tile.getGraphicsContext2D();
        g.setImageSmoothing(false);
        openWater(g, random, stage, variant, pollution);
        return tile.snapshot(null, null);
    }

    private static Image patch(PixelArt art, int stage, Image base, Random random, int variant) {
        var tile = new Canvas(CELL,CELL);
        var g = tile.getGraphicsContext2D();
        g.setImageSmoothing(false);
        if (stage == 3 || stage == 5) {
            openWater(g, random, stage, variant, stagePollution(stage, 0.5));
            return tile.snapshot(null, null);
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
            case 4 -> Color.rgb(24,38,39,.53);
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
        return track(length, horizontal, stage, null);
    }

    static Canvas track(int length, boolean horizontal, int stage, PixelArt art) {
        var canvas=new Canvas(horizontal ? length : 64,horizontal ? 64 : length);
        var g=along(canvas,horizontal);
        g.setImageSmoothing(false);
        var random=new Random(length);
        int lo=horizontal ? PixelArt.HORIZONTAL_BRIDGE_DECK_TOP : 8, hi=56;
        if (stage==5) {
            paving(g,random,length,lo,hi,stage);
            return canvas;
        }
        if (stage==4) {
            millPaving(g,random,length,lo,hi);
            g.setTransform(1,0,0,1,0,0);
            drawMillRails(g,length,horizontal,lo,hi,art);
            return canvas;
        }
        var soilDark=Color.web(stage==2 ? "#5e5742" : "#766647");
        var soil=Color.web(stage==2 ? "#736a50" : "#8d7b57");
        var soilLight=Color.web(stage==2 ? "#877c5f" : "#a38f67");
        var rut=Color.web(stage==2 ? "#59503b" : "#6f5e3f");
        var pebble=Color.web("#b4a075");
        var grassTuft=Color.web(stage==2 ? "#4a5f42" : "#5e7544");
        for(int x=0;x<length;x+=2) {
            int topEdge=lo-1-random.nextInt(3);
            int botEdge=hi+1+random.nextInt(3);
            g.setFill(soilDark);
            g.fillRect(x,topEdge,2,botEdge-topEdge);
            g.setFill(soil);
            g.fillRect(x,topEdge+2,2,Math.max(2,botEdge-topEdge-4));
            // Subtle worn center crown and wheel ruts.
            int drift=(int)(1.8*Math.sin(x/34.));
            g.setFill(soilLight);
            g.fillRect(x,(lo+hi)/2-3+drift,2,6);
            g.setFill(rut);
            g.fillRect(x,lo+7+drift,2,3);
            g.fillRect(x,hi-10+drift,2,3);
            if(random.nextInt(3)==0) {
                g.setFill(pebble);
                g.fillRect(x,random.nextInt(lo+1,hi-1),2,1);
            }
            if(random.nextInt(4)==0) {
                g.setFill(soilDark);
                g.fillRect(x,random.nextInt(lo+2,hi-2),2,1);
            }
            if(random.nextInt(5)==0) {
                g.setFill(grassTuft);
                g.fillRect(x,topEdge-1,2,2);
                g.fillRect(x,botEdge-1,2,2);
            }
        }
        g.setTransform(1,0,0,1,0,0);
        drawFieldFences(g,length,horizontal,lo,hi,art);
        return canvas;
    }

    /** Foreground south railing drawn at depth(y+56) so the player walks cleanly behind it. */
    static Canvas trackNearRail(int length, int stage, PixelArt art) {
        if (stage == 5 || art == null) return null;
        var canvas = new Canvas(length, 64);
        var g = canvas.getGraphicsContext2D();
        g.setImageSmoothing(false);
        if (stage == 4) {
            drawMillHorizontalRail(g, length, 50, art);
        } else {
            drawFieldHorizontalFence(g, length, 48, art);
        }
        return canvas;
    }

    private static void drawFieldFences(GraphicsContext g, int length, boolean horizontal, int lo, int hi, PixelArt art) {
        if (art == null) return;
        if (horizontal) {
            drawFieldHorizontalFence(g, length, lo - 15, art);
        } else {
            // Flush left (x=0..8) and right (x=56..64) vertical field fences spanning full doorway-to-doorway length
            // so room walls overlap their ends with zero gap on left, right, top, or bottom.
            g.setFill(Color.web("#233227", 0.34));
            g.fillRect(0, 0, 8, length);
            g.fillRect(56, 0, 8, length);
            for (int y = 0; y < length; y += 16) {
                int h = Math.min(16, length - y);
                boolean post = (y / 16) % 2 == 0;
                if (post) {
                    g.drawImage(art.exterior, 208, 0, 8, h, 0, y, 8, h);
                    g.drawImage(art.exterior, 233, 0, 7, h, 57, y, 7, h);
                } else {
                    g.drawImage(art.exterior, 192, 32, 8, h, 0, y, 8, h);
                    g.drawImage(art.exterior, 192, 32, 8, h, 56, y, 8, h);
                }
            }
        }
    }

    private static void drawFieldHorizontalFence(GraphicsContext g, int length, int y, PixelArt art) {
        // Tuck 3px behind doorway wall jambs (x=0..16, length-16..length) to eliminate transparent edge margins.
        int start = 13, end = length - 13;
        if (end <= start) return;
        g.setFill(Color.web("#233227", 0.32));
        g.fillRect(start, y + 13, end - start, 3);
        for (int x = start; x < end; x += 32) {
            int w = Math.min(32, end - x);
            g.drawImage(art.exterior, 208, 16, w, 16, x, y, w, 16);
        }
    }

    private static void millPaving(GraphicsContext g, Random rng, int length, int lo, int hi) {
        // Darkened weathered millstone deck harmonizing with the dim mill walls and dark canal.
        Color seam = Color.web("#29201c");
        Color light = Color.web("#87745a"), dark = Color.web("#554638");
        Color moss = Color.web("#546144");
        g.setFill(seam);
        g.fillRect(0, lo - 2, length, hi - lo + 4);
        for (int row = 0; row < 3; row++) {
            int top = lo + row * (hi - lo) / 3;
            int height = lo + (row + 1) * (hi - lo) / 3 - top;
            for (int x = row % 2 == 0 ? 0 : -12; x < length; x += 24) {
                g.setFill(dark.interpolate(light, rng.nextDouble(.32, .78)));
                g.fillRect(x, top, 23, height - 1);
                g.setFill(light.interpolate(Color.web("#a28d70"), .35));
                g.fillRect(x + 1, top, 21, 1);
                g.fillRect(x, top + 1, 1, height - 3);
                g.setFill(dark);
                g.fillRect(x + 1, top + height - 2, 22, 1);
                if (rng.nextInt(3) == 0) g.fillRect(x + rng.nextInt(3, 17), top + 3, 3, 1);
                if (rng.nextInt(5) == 0) {
                    g.setFill(moss);
                    g.fillRect(x + 17, top + 1, 3, 2);
                    g.fillRect(x + 16, top + 3, 2, 1);
                }
            }
        }
    }

    private static void drawMillRails(GraphicsContext g, int length, boolean horizontal, int lo, int hi, PixelArt art) {
        if (art == null) return;
        if (horizontal) {
            drawMillHorizontalRail(g, length, lo - 14, art);
        } else {
            // Reused weathered timber bridge railings flush at x=0..8 and x=56..64 spanning full length.
            g.setFill(Color.web("#1d1614", 0.36));
            g.fillRect(0, 0, 9, length);
            g.fillRect(55, 0, 9, length);
            for (int y = 0; y < length; y += 32) {
                int h = Math.min(32, length - y);
                g.drawImage(art.bridge, 225, 366, 7, h, 0, y, 8, h);
                g.drawImage(art.bridge, 247, 366, 7, h, 56, y, 8, h);
            }
        }
    }

    private static void drawMillHorizontalRail(GraphicsContext g, int length, int y, PixelArt art) {
        int start = 14, end = length - 14;
        if (end <= start) return;
        g.setFill(Color.web("#1c1513", 0.38));
        g.fillRect(start, y + 12, end - start, 3);
        int span = end - start;
        int leftCap = Math.min(16, span / 2);
        int rightCap = Math.min(16, span - leftCap);
        if (leftCap > 0) g.drawImage(art.bridge, 272, 441, leftCap, 15, start, y, leftCap, 15);
        int midStart = start + leftCap;
        int midEnd = end - rightCap;
        for (int x = midStart; x < midEnd; x += 32) {
            int w = Math.min(32, midEnd - x);
            g.drawImage(art.bridge, 292, 441, w, 15, x, y, w, 15);
        }
        if (rightCap > 0) g.drawImage(art.bridge, 416 - rightCap, 441, rightCap, 15, midEnd, y, rightCap, 15);
    }

    static Canvas channel(int length, boolean horizontal, int stage) {
        return channel(length, horizontal, stage, stagePollution(stage, 0.5));
    }

    /** River channel beneath bridges; pollution [0=crystal clear .. 1=blackish murky mill sludge]. */
    static Canvas channel(int length, boolean horizontal, int stage, double pollution) {
        double p = Math.clamp(pollution, 0.0, 1.0);
        int span=CELL;
        var canvas=new Canvas(horizontal ? length : span,horizontal ? span : length);
        var g=along(canvas,horizontal);
        var random=new Random(length);
        Color[] cleanBands = stage == 4
                ? new Color[]{Color.web("#4d5d3f"), Color.web("#484234"), Color.web("#316c63"), Color.web("#25656b"), Color.web("#1c535e")}
                : new Color[]{Color.web("#677144"), Color.web("#574e36"), Color.web("#457a69"), Color.web("#2c685e"), Color.web("#215754")};
        Color[] dirtyBands = {Color.web("#31362a"), Color.web("#292520"), Color.web("#1b2421"), Color.web("#101719"), Color.web("#080e11")};
        Color[] bands = new Color[5];
        for (int i = 0; i < 5; i++) bands[i] = cleanBands[i].interpolate(dirtyBands[i], p);
        Color reedColor = Color.web("#89904e").interpolate(Color.web("#4f523a"), p);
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
                g.setFill(reedColor);
                g.fillRect(x,y,horizontal?2:7,horizontal?7:2);
                g.fillRect(x+3,y+3,2,3);
            }
        }
        // Paint on top of the completed water so the ripples always run horizontally.
        g.setTransform(1,0,0,1,0,0);
        Color rippleColor = Color.rgb(164, 224, 214, .34).interpolate(Color.rgb(66, 78, 70, .20), p);
        Color padShadow = Color.web("#153f39").interpolate(Color.web("#091112"), p);
        Color padBody = Color.web("#58824c").interpolate(Color.web("#2c3c2d"), p);
        Color padRim = Color.web("#7ba058").interpolate(Color.web("#41523d"), p);
        for(int i=0;i<135;i++) {
            int along=length/2+random.nextInt(-length/5,length/5);
            int across=random.nextInt(84,span-84);
            if(Math.abs(across-span/2)<43) continue;
            int x=horizontal ? along : across, y=horizontal ? across : along;
            g.setFill(rippleColor);
            g.fillRect(x-4,y+4,random.nextInt(5,16),1);
            if (p > 0.35 && i % 5 == 0) {
                // Murky dark oil-silt plumes & dingy scum specks drifting in polluted stretches.
                g.setFill(Color.rgb(12, 17, 15, .30 * p));
                g.fillOval(x - 6, y, random.nextInt(10, 22), random.nextInt(4, 8));
                if (i % 10 == 0) {
                    g.setFill(Color.rgb(88, 94, 74, .24 * p));
                    g.fillRect(x - 2, y + 2, random.nextInt(4, 9), 1);
                }
            }
            if(i%9!=0) continue;
            g.setFill(padShadow);g.fillOval(x,y+2,9,6);
            g.setFill(padBody);g.fillOval(x,y,9,6);
            g.setFill(padRim);g.fillRect(x+2,y,4,2);
        }
        if (!horizontal) g.transform(0,1,1,0,0,0);
        g.setFill(Color.rgb(8,30,28,.42).interpolate(Color.rgb(4,8,10,.58), p));
        g.fillRect(16,span/2-25,length-32,59);
        return canvas;
    }

    // Paint underneath the walls: fine 2px pixel-art grass verge, wet mud, mill stonework, timber quay or floodgate apron.
    private static Canvas foundation(RoomNode room, int stage, PixelArt art) {
        int w = room.template().widthTiles() * 16, h = room.template().heightTiles() * 16;
        boolean round = room.template().shape() == RoomShape.CIRCLE;
        int cw = w + 160, ch = h + 160;
        var canvas = new Canvas(cw, ch);
        var g = canvas.getGraphicsContext2D();
        g.setImageSmoothing(false);
        var rng = new Random(room.id() * 37L + stage);
        int seed = room.id() * 7919 + stage * 131;

        // Render organic ground/shoreline base at crisp 2px pixel-art resolution (matching RoomLandscape.meadow).
        var baseImg = new javafx.scene.image.WritableImage(cw / 2, ch / 2);
        var writer = baseImg.getPixelWriter();
        Color innerA, innerB, midA, midB, outerA, outerB, shoreRim;
        switch (stage) {
            case 1 -> {
                innerA = Color.web("#253726", .62); innerB = Color.web("#31442c", .58);
                midA = Color.web("#596b3d", .54); midB = Color.web("#6f7f47", .48);
                outerA = Color.web("#476039", .55); outerB = Color.web("#5a7343", .42);
                shoreRim = Color.web("#6c824c", .32);
            }
            case 2 -> {
                innerA = Color.web("#213831"); innerB = Color.web("#2b453a");
                midA = Color.web("#4e5a3e"); midB = Color.web("#626b49");
                outerA = Color.web("#325342"); outerB = Color.web("#3f634c");
                shoreRim = Color.web("#2c4a40");
            }
            case 3 -> {
                innerA = Color.web("#594734"); innerB = Color.web("#6e573e");
                midA = Color.web("#435c43"); midB = Color.web("#5c734c");
                outerA = Color.web("#4a4335"); outerB = Color.web("#5a513e");
                shoreRim = Color.web("#31655e");
            }
            case 4 -> {
                innerA = Color.web("#2d2624"); innerB = Color.web("#3c332d");
                midA = Color.web("#544637"); midB = Color.web("#645441");
                outerA = Color.web("#354132"); outerB = Color.web("#43513a");
                shoreRim = Color.web("#2b382c");
            }
            default -> {
                innerA = Color.web("#39454c"); innerB = Color.web("#4a575e");
                midA = Color.web("#263945"); midB = Color.web("#344e59");
                outerA = Color.web("#1d323e"); outerB = Color.web("#27434e");
                shoreRim = Color.web("#3c646d");
            }
        }
        boolean islandBank = stage == 3 || stage == 5;
        int cx0 = cw / 2, cy0 = ch / 2;
        for (int py = 0; py < ch / 2; py++) {
            int y = py * 2 - cy0 + 1;
            for (int px = 0; px < cw / 2; px++) {
                int x = px * 2 - cx0 + 1;
                double dx = Math.abs(x) - w / 2., dy = Math.abs(y) - h / 2.;
                double d = round ? Math.hypot(x, y) - w / 2. : Math.max(dx, dy);
                if (d < -1 || d > 76) continue;
                double n1 = RoomLandscape.noise(x / 22., y / 22., seed);
                double n2 = RoomLandscape.noise(x / 7.5, y / 7.5, seed + 53);
                double n = 0.65 * n1 + 0.35 * n2;
                double fringe = 42 + 7 * Math.sin(y * .09 + x * .08) + (n1 - 0.5) * 6;
                if (islandBank) {
                    if (!round && dx > 0 && dy > 0) d = Math.hypot(dx, dy);
                    fringe = 52 + 10 * Math.sin(x * .057 + y * .036 + room.id()) + 6 * Math.cos(y * .12 - x * .07) + (n1 - 0.5) * 7;
                }
                if (d > fringe + (n2 - 0.5) * 4) continue;
                Color c;
                if (stage == 3) {
                    if (d < 24) c = innerA.interpolate(innerB, n);
                    else if (d < fringe - 9) c = midA.interpolate(midB, n);
                    else if (d < fringe - 4) c = outerA.interpolate(outerB, n);
                    else c = shoreRim.interpolate(Color.web("#4c857b"), n2 * 0.65);
                } else if (stage == 5) {
                    if (d < 24) c = innerA.interpolate(innerB, n);
                    else if (d < fringe - 11) c = midA.interpolate(midB, n);
                    else if (d < fringe - 4) c = outerA.interpolate(outerB, n);
                    else c = shoreRim.interpolate(Color.web("#58868f"), n2 * 0.5);
                } else {
                    if (d < 20) c = innerA.interpolate(innerB, n);
                    else if (d < 30) c = midA.interpolate(midB, n);
                    else if (d < fringe - 4) c = outerA.interpolate(outerB, n);
                    else c = shoreRim;
                }
                writer.setColor(px, py, c);
            }
        }
        g.drawImage(baseImg, 0, 0, cw, ch);

        g.save();
        g.translate(cx0, cy0);

        // Stage 3: Detailed timber quay / wooden wharf apron reusing workshop plank tiles + pilings + fine shoreline.
        if (stage == 3) {
            drawTimberQuay(g, w, h, round, room.id(), art);
        } else if (stage == 4 || stage == 5) {
            drawStoneApron(g, w, h, round, stage, rng);
        }

        // Fine 1px pixel-art ground/shoreline details (reeds, pebbles, grass blades, foam).
        Color rushDark = Color.web("#667a44"), rush = Color.web("#8f9e5a"), rushTip = Color.web("#b5bf73");
        Color pebbleDark = Color.web("#3a352c"), pebbleLight = Color.web("#8b806b");
        for (int y = -h / 2 - 70; y < h / 2 + 70; y += 6) {
            for (int x = -w / 2 - 70; x < w / 2 + 70; x += 6) {
                int jx = x + rng.nextInt(5) - 2, jy = y + rng.nextInt(5) - 2;
                double dx = Math.abs(jx) - w / 2., dy = Math.abs(jy) - h / 2.;
                double d = round ? Math.hypot(jx, jy) - w / 2. : Math.max(dx, dy);
                if (islandBank && !round && dx > 0 && dy > 0) d = Math.hypot(dx, dy);
                double fringe = islandBank
                        ? 52 + 10 * Math.sin(jx * .057 + jy * .036 + room.id()) + 6 * Math.cos(jy * .12 - jx * .07)
                        : 42 + 7 * Math.sin(jy * .09 + jx * .08);
                if (d < 25 || d > fringe - 2) continue;
                if (stage == 3) {
                    if (d < fringe - 10 && rng.nextInt(5) == 0) {
                        // Fine grass tuft or native grass detail sprite.
                        if (art != null && rng.nextInt(4) == 0) {
                            g.setGlobalAlpha(0.7);
                            g.drawImage(art.grass, 0, 256, 16, 16, jx - 4, jy - 4, 8, 8);
                            g.setGlobalAlpha(1);
                        } else {
                            g.setFill(Color.web("#334c38", 0.72));
                            g.fillRect(jx, jy, 3, 1); g.fillRect(jx + 1, jy - 1, 2, 1);
                            g.setFill(Color.web("#8ca360", 0.75));
                            g.fillRect(jx + 2, jy - 2, 1, 2);
                        }
                    } else if (d > 30 && d < fringe - 10 && rng.nextInt(14) == 0) {
                        // Layered multi-blade river reed cluster with contact shadow.
                        g.setFill(Color.web("#21352c", 0.55));
                        g.fillRect(jx - 1, jy + 1, 6, 2);
                        g.setFill(rushDark);
                        g.fillRect(jx, jy - 5, 1, 7); g.fillRect(jx + 2, jy - 7, 1, 9); g.fillRect(jx + 4, jy - 4, 1, 6);
                        g.setFill(rush);
                        g.fillRect(jx + 1, jy - 4, 1, 5); g.fillRect(jx + 3, jy - 6, 1, 7);
                        g.setFill(rushTip);
                        g.fillRect(jx + 2, jy - 8, 1, 2); g.fillRect(jx + 4, jy - 5, 1, 1);
                    } else if (d >= fringe - 10 && d < fringe - 3 && rng.nextInt(4) == 0) {
                        g.setFill(pebbleDark); g.fillRect(jx, jy + 1, 2, 1);
                        g.setFill(pebbleLight); g.fillRect(jx, jy, 2, 1);
                    }
                } else if (stage == 5) {
                    if (d > fringe - 9 && rng.nextInt(5) == 0) {
                        g.setFill(Color.rgb(142, 196, 204, .32));
                        g.fillRect(jx, jy, rng.nextInt(3, 8), 1);
                    } else if (d > 26 && d < fringe - 10 && rng.nextInt(7) == 0) {
                        g.setFill(Color.web("#1c2b35", 0.6)); g.fillRect(jx, jy + 1, 3, 1);
                        g.setFill(Color.web("#516d79", 0.55)); g.fillRect(jx, jy, 2, 1);
                    }
                } else if (rng.nextInt(6) == 0) {
                    g.setFill(Color.web("#2b3f2f", 0.45)); g.fillRect(jx, jy + 1, 2, 1);
                    g.setFill(Color.rgb(176, 186, 122, .38)); g.fillRect(jx, jy, 2, 1);
                }
            }
        }
        g.restore();
        return canvas;
    }

    /** Timber wharf/quay decking hugging stage 4 room walls, reusing workshop wood planks + pilings. */
    private static void drawTimberQuay(GraphicsContext g, int w, int h, boolean round, int roomId, PixelArt art) {
        int hw = w / 2, hh = h / 2, apron = 22;
        if (!round) {
            // Tile reused native wood plank textures on top, bottom, left, right quay strips.
            if (art != null) {
                g.save();
                g.beginPath();
                g.rect(-hw - apron, -hh - apron, w + apron * 2, h + apron * 2);
                g.clip();
                for (int ty = -hh - apron; ty < hh + apron; ty += 16) {
                    for (int tx = -hw - apron; tx < hw + apron; tx += 16) {
                        if (tx + 16 > -hw && tx < hw && ty + 16 > -hh && ty < hh) continue;
                        int v = Math.floorMod(tx / 16 + ty / 16 + roomId, 4);
                        g.drawImage(art.paving, 144, v * 16, 16, 16, tx, ty, 16, 16);
                    }
                }
                // Damp weathered river-wood tint to blend naturally with stage 4 atmosphere.
                g.setFill(Color.web("#2d241a", 0.34));
                g.fillRect(-hw - apron, -hh - apron, w + apron * 2, h + apron * 2);
                g.restore();
            }
            // Crisp weathered horizontal plank seams & subtle highlights along left/right & top/bottom decks.
            var rng = new Random(roomId * 919L + 4);
            g.setFill(Color.web("#2b2119", 0.45));
            for (int y = -hh - apron + 4; y < hh + apron; y += 6) {
                g.fillRect(-hw - apron + 2, y, apron - 3, 1);
                g.fillRect(hw + 1, y, apron - 3, 1);
            }
            for (int x = -hw - apron + 4; x < hw + apron; x += 6) {
                g.fillRect(x, -hh - apron + 2, 1, apron - 3);
                g.fillRect(x, hh + 1, 1, apron - 3);
            }
            // Subtle pale wood grain ticks.
            for (int i = 0; i < (w + h) / 6; i++) {
                boolean side = rng.nextBoolean();
                int gx = side ? (rng.nextBoolean() ? -hw - rng.nextInt(4, apron - 3) : hw + rng.nextInt(3, apron - 4))
                        : rng.nextInt(-hw - apron + 4, hw + apron - 6);
                int gy = side ? rng.nextInt(-hh - apron + 4, hh + apron - 4)
                        : (rng.nextBoolean() ? -hh - rng.nextInt(4, apron - 3) : hh + rng.nextInt(3, apron - 4));
                g.setFill(Color.web("#b99d73", 0.28));
                g.fillRect(gx, gy, 3, 1);
            }
            // Drop shadow cast by the timber quay onto the outer grassy riverbank.
            g.setFill(Color.web("#192924", 0.42));
            g.fillRect(-hw - apron - 3, -hh - apron - 2, w + apron * 2 + 6, 3);
            g.fillRect(-hw - apron - 3, hh + apron + 1, w + apron * 2 + 6, 4);
            g.fillRect(-hw - apron - 3, -hh - apron, 3, h + apron * 2 + 2);
            g.fillRect(hw + apron + 1, -hh - apron, 4, h + apron * 2 + 2);
            // Outer heavy timber fender beam framing the quay perimeter.
            g.setStroke(Color.web("#2a2018")); g.setLineWidth(4);
            g.strokeRect(-hw - apron, -hh - apron, w + apron * 2, h + apron * 2);
            g.setStroke(Color.web("#745a40")); g.setLineWidth(2);
            g.strokeRect(-hw - apron, -hh - apron, w + apron * 2, h + apron * 2);
            g.setStroke(Color.web("#a78862", 0.65)); g.setLineWidth(1);
            g.strokeRect(-hw - apron + 1, -hh - apron + 1, w + apron * 2 - 2, h + apron * 2 - 2);
            // Ambient occlusion shadow hugging the stone room wall foot.
            g.setFill(Color.web("#1a1715", 0.48));
            g.fillRect(-hw - 3, -hh - 3, w + 6, 4);
            g.fillRect(-hw - 3, hh - 1, w + 6, 4);
            g.fillRect(-hw - 3, -hh, 4, h);
            g.fillRect(hw - 1, -hh, 4, h);
            // Timber mooring pilings spaced cleanly along the quay outer edge (skip doorway openings).
            for (int y = -hh - apron + 2; y <= hh + apron - 6; y += 24) {
                if (Math.abs(y + 3) < 38) continue;
                drawQuayPiling(g, -hw - apron - 2, y);
                drawQuayPiling(g, hw + apron - 3, y);
            }
            for (int x = -hw - apron + 2; x <= hw + apron - 6; x += 24) {
                if (Math.abs(x + 3) < 38) continue;
                drawQuayPiling(g, x, -hh - apron - 2);
                drawQuayPiling(g, x, hh + apron - 3);
            }
        } else {
            // Circular island timber rim.
            double r = hw + apron;
            g.setStroke(Color.web("#192924", 0.38)); g.setLineWidth(5);
            g.strokeOval(-r - 1, -r - 1, r * 2 + 2, r * 2 + 2);
            g.setStroke(Color.web("#2b2119")); g.setLineWidth(4);
            g.strokeOval(-r, -r, r * 2, r * 2);
            g.setStroke(Color.web("#785e43")); g.setLineWidth(2);
            g.strokeOval(-r, -r, r * 2, r * 2);
        }
    }

    private static void drawQuayPiling(GraphicsContext g, int x, int y) {
        g.setFill(Color.web("#182520", 0.5)); g.fillRect(x + 1, y + 2, 6, 6);
        g.setFill(Color.web("#2a1f18")); g.fillRect(x, y, 6, 6);
        g.setFill(Color.web("#8a6d4d")); g.fillRect(x + 1, y + 1, 4, 4);
        g.setFill(Color.web("#bfa278")); g.fillRect(x + 1, y + 1, 4, 1);
        g.setFill(Color.web("#4b4f52")); g.fillRect(x + 2, y + 3, 2, 1);
    }

    /** Subtle stone curb joints and wall-foot shadow on stage 3 mill footing and stage 5 floodgate apron. */
    private static void drawStoneApron(GraphicsContext g, int w, int h, boolean round, int stage, Random rng) {
        if (round) return;
        int hw = w / 2, hh = h / 2, apron = stage == 5 ? 22 : 18;
        Color seam = Color.web(stage == 5 ? "#1b2934" : "#241e1c", 0.55);
        Color hi = Color.web(stage == 5 ? "#637c86" : "#786650", 0.35);
        g.setFill(seam);
        for (int y = -hh - apron; y <= hh + apron; y += 12) {
            g.fillRect(-hw - apron, y, apron, 1);
            g.fillRect(hw, y, apron, 1);
        }
        for (int x = -hw - apron; x <= hw + apron; x += 12) {
            g.fillRect(x, -hh - apron, 1, apron);
            g.fillRect(x, hh, 1, apron);
        }
        g.setFill(hi);
        for (int y = -hh - apron + 1; y < hh + apron; y += 12) {
            if (rng.nextBoolean()) g.fillRect(-hw - apron + 2, y, apron - 4, 1);
            if (rng.nextBoolean()) g.fillRect(hw + 2, y, apron - 4, 1);
        }
        // Wall-base AO shadow.
        g.setFill(Color.web("#131a1e", 0.45));
        g.fillRect(-hw - 3, -hh - 3, w + 6, 3);
        g.fillRect(-hw - 3, hh, w + 6, 3);
        g.fillRect(-hw - 3, -hh, 3, h);
        g.fillRect(hw, -hh, 3, h);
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

    private static final String[] MILL_WHEEL_PATHS = {
            "/art/story/mill-wheel.png",       // 0: 3/4 oblique right-gearbox
            "/art/story/mill-wheel-left.png",  // 1: 3/4 oblique left-gearbox (relit)
            "/art/story/mill-wheel-front.png", // 2: top-down front-on paddle barrel
            "/art/story/mill-wheel-side.png"   // 3: 3/4 oblique broadside + overhead flume
    };
    private static final Image[] MILL_WHEEL_SPRITES = new Image[MILL_WHEEL_PATHS.length];

    /** Stage 1-3 Slot Spirit Trial Pillar standing in the canal with a glowing 9-grid bronze seal and crystal core. */
    static ImageView trialPillarView(boolean grand, boolean claimed) {
        int w = grand ? 56 : 44;
        int h = grand ? 82 : 66;
        var canvas = new Canvas(w, h);
        var g = canvas.getGraphicsContext2D();
        g.setImageSmoothing(false);
        int cx = w / 2;
        int waterY = h - 18;

        // Soft glowing reflection strips shimmering on the canal water underneath the pillar
        Color glowCol = claimed ? StoryArt.TRIAL_GOLD : StoryArt.TRIAL_BLUE;
        for (int i = 0; i < 4; i++) {
            int rw = (grand ? 22 : 16) - i * 3;
            g.setFill(glowCol.deriveColor(0, 1, 1, 0.24 - i * 0.05));
            g.fillRect(cx - rw / 2, waterY + 6 + i * 3, rw, 2);
        }
        // Dark water ripple ring around the stone plinth
        g.setFill(Color.web("#0B2028", 0.56));
        g.fillOval(cx - (grand ? 20 : 15), waterY - 4, grand ? 40 : 30, 12);
        g.setFill(Color.web("#64B8C4", 0.34));
        g.fillRect(cx - (grand ? 16 : 12), waterY + 2, grand ? 32 : 24, 1);

        // Soft upper radial aura behind the suspended crystal core
        int crystalY = grand ? 17 : 15;
        for (int r = grand ? 20 : 16; r >= 6; r -= 4) {
            g.setFill(glowCol.deriveColor(0, 1, 1, 0.08));
            g.fillOval(cx - r, crystalY - r, r * 2, r * 2);
        }

        // Weathered stepped stone plinth rising out of the river
        int pw = grand ? 28 : 22;
        g.setFill(Color.web("#161D28")); g.fillRect(cx - pw / 2, waterY - 8, pw, 12);
        g.setFill(Color.web("#485A64")); g.fillRect(cx - pw / 2 + 1, waterY - 7, pw - 2, 9);
        g.setFill(Color.web("#7B949A")); g.fillRect(cx - pw / 2 + 2, waterY - 7, pw - 4, 2);
        g.setFill(Color.web("#2B3842")); g.fillRect(cx - pw / 2 + 1, waterY, pw - 2, 3);

        // Bronze-obsidian fluted column shaft
        int sw = grand ? 20 : 16;
        int sh = grand ? 36 : 28;
        int sy = waterY - 8 - sh;
        g.setFill(Color.web("#161822")); g.fillRect(cx - sw / 2, sy, sw, sh);
        g.setFill(Color.web("#323B49")); g.fillRect(cx - sw / 2 + 1, sy + 1, sw - 2, sh - 2);
        g.setFill(Color.web("#556676")); g.fillRect(cx - sw / 2 + 2, sy + 1, 3, sh - 2);
        g.setFill(Color.web("#202632")); g.fillRect(cx + sw / 2 - 4, sy + 1, 3, sh - 2);
        // Brass collar bands top & bottom
        for (int by : new int[]{sy, sy + sh - 5}) {
            g.setFill(Color.web("#1A151B")); g.fillRect(cx - sw / 2 - 2, by, sw + 4, 5);
            g.setFill(Color.web("#B98438")); g.fillRect(cx - sw / 2 - 1, by + 1, sw + 2, 3);
            g.setFill(Color.web("#FFE080")); g.fillRect(cx - sw / 2 - 1, by + 1, sw + 2, 1);
        }

        // Inlaid glowing 9-grid brass seal plaque on the front of the pillar
        if (grand) {
            StoryArt.trialSeal(g, cx - 9, sy + 9, 1, claimed);
        } else {
            g.setFill(Color.web("#121B28")); g.fillRect(cx - 5, sy + 7, 10, 10);
            g.setFill(Color.web("#D6A03E")); g.fillRect(cx - 4, sy + 8, 8, 8);
            g.setFill(Color.web("#182A3B")); g.fillRect(cx - 3, sy + 9, 6, 6);
            for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) {
                g.setFill(claimed || r == 1 ? glowCol : Color.web("#395265"));
                g.fillRect(cx - 3 + c * 2, sy + 9 + r * 2, 1, 1);
            }
        }

        // Twin brass crown prongs cradling the floating trial crystal
        int prongX = grand ? 10 : 8;
        for (int dir : new int[]{-1, 1}) {
            int px = dir < 0 ? cx - prongX : cx + prongX - 4;
            g.setFill(Color.web("#1A151B")); g.fillRect(px, sy - 11, 4, 12);
            g.setFill(Color.web("#C7923E")); g.fillRect(px + 1, sy - 10, 2, 10);
            g.setFill(Color.web("#FFE080")); g.fillRect(px + 1, sy - 10, 1, 6);
        }

        // Floating radiant diamond crystal core
        int cr = grand ? 6 : 5;
        g.setFill(Color.web("#101A28"));
        g.fillPolygon(new double[]{cx, cx + cr + 1, cx, cx - cr - 1},
                new double[]{crystalY - cr - 2, crystalY, crystalY + cr + 2, crystalY}, 4);
        g.setFill(glowCol);
        g.fillPolygon(new double[]{cx, cx + cr - 1, cx, cx - cr + 1},
                new double[]{crystalY - cr, crystalY, crystalY + cr, crystalY}, 4);
        g.setFill(Color.web("#FFF8DC"));
        g.fillRect(cx - 1, crystalY - cr / 2, 2, cr / 2 + 1);

        var view = new ImageView(transparentSnapshot(canvas));
        view.setFitWidth(w);
        view.setFitHeight(h);
        view.setSmooth(false);
        view.setMouseTransparent(true);
        return view;
    }

    /** Crisp brass 9-grid floor pedestal inlaid on Stage 1-3 entrance & trial altar as a visual cue of the Slot Spirit trial. */
    static Canvas entranceTrialSeal(boolean claimed) {
        var canvas = new Canvas(64, 64);
        var g = canvas.getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.setFill(Color.web("#0C1824", 0.54));
        g.fillOval(2, 2, 60, 60);
        g.setStroke(Color.web("#D6A03E", 0.78));
        g.setLineWidth(2);
        g.strokeOval(4, 4, 56, 56);
        g.setStroke(claimed ? StoryArt.TRIAL_GOLD : Color.web("#58E6FF", 0.56));
        g.setLineWidth(1);
        g.strokeOval(10, 10, 44, 44);
        // Clear 3x3 brass grid motif in center
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                int rx = 18 + c * 10;
                int ry = 18 + r * 10;
                g.setFill(Color.web("#142230", 0.82));
                g.fillRect(rx, ry, 8, 8);
                g.setFill(claimed ? StoryArt.TRIAL_GOLD : r == 1 ? StoryArt.TRIAL_BLUE : Color.web("#395265"));
                g.fillRect(rx + 1, ry + 1, 6, 6);
                if (claimed || r == 1) {
                    g.setFill(Color.web("#FFF8DC", 0.75));
                    g.fillRect(rx + 2, ry + 2, 2, 2);
                }
            }
        }
        canvas.setMouseTransparent(true);
        return canvas;
    }

    static Canvas mill(int length) {
        return mill(length, 0, 0.0);
    }

    static Canvas mill(int length, int angle, double pollution) {
        int width = millWidth(length);
        int height = millHeight(width);
        var wheel = new Canvas(width, height);
        var g = wheel.getGraphicsContext2D();
        g.setImageSmoothing(false);
        Image sprite = millSprite(angle, pollution);
        if (sprite != null) g.drawImage(sprite, 0, 0, width, height);
        return wheel;
    }

    static ImageView millView(int length, int angle, double pollution) {
        int width = millWidth(length);
        int height = millHeight(width);
        var view = new ImageView(millSprite(angle, pollution));
        view.setFitWidth(width);
        view.setFitHeight(height);
        view.setSmooth(false);
        return view;
    }

    static int millWidth(int length) { return Math.min(156, Math.max(88, length - 40)); }
    static int millHeight(int width) { return (int) Math.ceil(width * 72.0 / 100.0); }

    private static Image millSprite(int angle, double pollution) {
        int idx = Math.floorMod(angle, MILL_WHEEL_PATHS.length);
        if (MILL_WHEEL_SPRITES[idx] == null) {
            var url = RiverLandscape.class.getResource(MILL_WHEEL_PATHS[idx]);
            if (url != null) MILL_WHEEL_SPRITES[idx] = new Image(url.toExternalForm());
        }
        Image base = MILL_WHEEL_SPRITES[idx];
        if (base == null || pollution <= 0.05) return base;
        return polluteWheelWater(base, Math.clamp(pollution, 0.0, 1.0));
    }

    /** Tints only the water cascade, spray foam, and ripples of a wheel sprite to match polluted canal water. */
    private static Image polluteWheelWater(Image src, double p) {
        int w = (int) src.getWidth(), h = (int) src.getHeight();
        var reader = src.getPixelReader();
        var out = new WritableImage(w, h);
        var writer = out.getPixelWriter();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = reader.getArgb(x, y);
                int a = (argb >>> 24) & 0xff;
                if (a == 0) { writer.setArgb(x, y, 0); continue; }
                int r = (argb >>> 16) & 0xff;
                int g = (argb >>> 8) & 0xff;
                int b = argb & 0xff;
                boolean translucentWater = a < 245 && b >= r - 4;
                boolean blueCyanWater = b > r + 16 && g > r + 8;
                boolean brightFoam = y >= h - 22 && r >= 135 && g >= 165 && b >= 165 && b >= r;
                if (translucentWater || blueCyanWater || brightFoam) {
                    int nr, ng, nb;
                    if (brightFoam || (r > 150 && g > 190 && b > 190)) {
                        // Sparkling white-cyan foam -> murky greyish-olive mill froth
                        nr = (int) Math.round(r * (1 - p) + 102 * p);
                        ng = (int) Math.round(g * (1 - p) + 114 * p);
                        nb = (int) Math.round(b * (1 - p) + 98 * p);
                    } else {
                        // Clear aqua cascade/ripples -> dark murky olive-charcoal river water
                        nr = (int) Math.round(r * (1 - p) + 22 * p);
                        ng = (int) Math.round(g * (1 - p) + 34 * p);
                        nb = (int) Math.round(b * (1 - p) + 32 * p);
                    }
                    int na = Math.min(255, (int) Math.round(a * (1.0 + 0.14 * p)));
                    writer.setArgb(x, y, (na << 24) | (Math.clamp(nr, 0, 255) << 16)
                            | (Math.clamp(ng, 0, 255) << 8) | Math.clamp(nb, 0, 255));
                } else {
                    writer.setArgb(x, y, argb);
                }
            }
        }
        return out;
    }

    private static void openWater(GraphicsContext g, Random rng, int stage, int variant, double pollution) {
        double p = Math.clamp(pollution, 0.0, 1.0);
        boolean deep = stage == 5;
        Color cleanBase = Color.web(deep ? "#1e5c64" : "#225f5c");
        Color dirtyBase = Color.web(deep ? "#081118" : "#0e2226");
        g.setFill(cleanBase.interpolate(dirtyBase, p));
        g.fillRect(0, 0, CELL, CELL);
        Color hiRipple = Color.rgb(154, 224, 226, .24).interpolate(Color.rgb(54, 72, 74, .14), p);
        Color loRipple = Color.rgb(14, 52, 62, .16).interpolate(Color.rgb(4, 9, 13, .26), p);
        for (int i = 0; i < 1050; i++) {
            int x = rng.nextInt(12, CELL - 36), y = rng.nextInt(6, CELL - 8);
            g.setFill(i % 3 == 0 ? hiRipple : loRipple);
            g.fillRect(x, y, rng.nextInt(5, 29), rng.nextInt(1, 4));
        }
        if (p > 0.45) {
            // Subtle dark murky sludge swirls & faint oil scum streaks in polluted open river water.
            for (int i = 0; i < 38; i++) {
                int sx = rng.nextInt(16, CELL - 48), sy = rng.nextInt(16, CELL - 24);
                g.setFill(Color.rgb(7, 13, 15, .26 * p));
                g.fillOval(sx, sy, rng.nextInt(18, 46), rng.nextInt(6, 15));
                if (i % 3 == 0) {
                    g.setFill(Color.rgb(78, 86, 70, .14 * p));
                    g.fillRect(sx + 4, sy + 3, rng.nextInt(6, 18), 1);
                }
            }
        }
        for (int i = 0; i < 4; i++) {
            int x = (i % 2 == 0 ? 24 : 412) + rng.nextInt(66), y = (i < 2 ? 42 : 405) + rng.nextInt(114);
            if (deep && i != variant) {
                // No stair-like paths in the water: only the opened cellar is walkable.
                Color streak = Color.rgb(138, 206, 214, .24).interpolate(Color.rgb(48, 72, 82, .14), p);
                for (int k = 0; k < 14; k++) {
                    int px = x + rng.nextInt(86), py = y + rng.nextInt(36);
                    g.setFill(streak); g.fillRect(px, py, rng.nextInt(4, 20), 1);
                }
                continue;
            }
            if(deep) {
                // Old sluice grate: full upper and lower stone lintels symmetrically enclosing all 7 bars.
                g.setFill(Color.web("#0b1a26"));g.fillRect(x-4,y-4,96,74);
                g.setFill(Color.web("#0e202e"));g.fillRect(x,y,88,64);
                // Subtle horizontal cross-brace behind bars.
                g.setFill(Color.web("#1c313d"));g.fillRect(x,y+28,88,5);
                g.setFill(Color.web("#2c4654"));g.fillRect(x,y+28,88,1);
                for(int k=0;k<7;k++) {
                    int bx=x+6+12*k;
                    g.setFill(Color.web("#14232e"));g.fillRect(bx-1,y,6,64);
                    g.setFill(Color.web("#29414d"));g.fillRect(bx,y,4,64);
                    g.setFill(Color.web("#466470"));g.fillRect(bx,y,1,62);
                    g.setFill(Color.web("#192a35"));g.fillRect(bx+3,y,1,64);
                    // Rivet where vertical bar meets horizontal cross-brace.
                    g.setFill(Color.web("#587582"));g.fillRect(bx+1,y+29,2,2);
                }
                // Full-width upper and lower coping courses completely wrapping all 7 vertical bars.
                for(int j=0;j<2;j++) {
                    int ly=y-6+j*62;
                    g.setFill(Color.web("#13222e"));g.fillRect(x-5,ly-1,98,15);
                    for(int k=0;k<4;k++) {
                        int sx=x-4+k*24;
                        int sw=(k==3) ? 24 : 23;
                        g.setFill(Color.web("#324a58"));g.fillRect(sx,ly,sw,12);
                        g.setFill(Color.web("#4c6874"));g.fillRect(sx,ly,sw,2);
                        g.setFill(Color.web("#64828d"));g.fillRect(sx+1,ly,sw-2,1);
                        g.setFill(Color.web("#213441"));g.fillRect(sx,ly+10,sw,2);
                        g.setFill(Color.web("#1a2b36"));g.fillRect(sx+sw-1,ly+1,1,11);
                        // Subtle masonry weathering dots.
                        g.setFill(Color.web("#263c49"));g.fillRect(sx+4+(k*3)%7,ly+5,3,2);
                    }
                    // Socket shadows where bars anchor into the stone sill.
                    for(int k=0;k<7;k++) {
                        int bx=x+6+12*k;
                        g.setFill(Color.web("#0f1e29"));
                        g.fillRect(bx-1, j==0 ? ly+11 : ly-1, 6, 2);
                    }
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
