package com.chambyrinth;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.SnapshotParameters;
import javafx.scene.paint.Color;

import java.util.List;

import static com.chambyrinth.MillStory.Picture;

/** Storybook plates at 512 x 288. Reuse the actual villagers, reel art and ability icons. */
final class StoryArt {
    private StoryArt() {}

    static Image river(int stage) { return image("/art/story/river-" + stage + ".png"); }

    static Image image(String path) {
        return new Image(StoryArt.class.getResource(path).toExternalForm());
    }

    static void box(GraphicsContext g, String color, int x, int y, int w, int h) {
        g.setFill(Color.web(color));
        g.fillRect(x,y,w,h);
    }

    private static void boards(GraphicsContext g, int top) {
        box(g,"#221A20",0,top,512,288-top);
        for (int y=top+4; y<288; y+=22) {
            box(g,"#784830",0,y,512,18);
            box(g,"#BB8050",0,y,512,2);
            for (int i=0;i<11;i++) {
                int x=(i*83+y*17)%512;
                box(g,"#593129",x,y+4+i%3*4,12+i*2,2);
            }
        }
    }

    /** The meadow remains outside the walls; never part of the walkable floor. */
    static Canvas outside(int stage) {
        var backdrop=new Canvas(1280,720);
        backdrop.setMouseTransparent(true);
        var g=backdrop.getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.drawImage(river(stage),0,0,1280,720);
        box(g,"#08132482",0,0,1280,720);
        return backdrop;
    }

    static ImageView abilityMachine(List<RunEconomy.Passive> choices) {
        var cabinet=new Canvas(60,48);
        drawAbilityMachine(cabinet.getGraphicsContext2D(),choices);
        var params=new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        var view=new ImageView(cabinet.snapshot(params,null));
        view.setFitWidth(60);
        view.setFitHeight(48);
        view.setSmooth(false);
        return view;
    }

    private static void drawAbilityMachine(GraphicsContext g,List<RunEconomy.Passive> choices) {
        g.setImageSmoothing(false);
        box(g,"#291F25",4,14,48,32);
        box(g,"#B77442",6,16,44,26);
        box(g,"#FFDF8D",8,17,40,2);
        box(g,"#122334",7,20,42,16);
        box(g,"#3D2B30",2,42,52,5);
        box(g,"#BD8653",3,43,50,2);
        box(g,"#B5C7D0",54,21,2,14);
        box(g,"#71666C",52,33,4,2);
        box(g,"#B63839",52,17,6,6);
        box(g,"#FFAB77",53,18,2,2);
        seal(g,19,0,1,Color.web("#88FCDF"));
        for (int i=0;i<choices.size();i++) EconomyPanel.abilityIcon(g,choices.get(i),7+i*14,21,14);
    }

    static Canvas letter() {
        var note=new Canvas(24,16);
        var g=note.getGraphicsContext2D();
        box(g,"#422925",0,0,24,16);
        box(g,"#C78B54",1,1,22,14);
        box(g,"#FFE1A4",2,1,20,12);
        box(g,"#906142",5,4,12,1);
        box(g,"#906142",5,7,8,1);
        box(g,"#AB3423",15,8,5,5);
        box(g,"#F87839",16,9,2,2);
        return note;
    }

    static void lesson(GraphicsContext g, PixelArt art, Image player, Picture picture, String font,
                       List<RunEconomy.Passive> choices, int stage) {
        g.setImageSmoothing(false);
        if (picture == Picture.FAMILY) {
            g.drawImage(river(1),0,0,512,288);
            boards(g,208);
            g.drawImage(image("/art/story/miller.png"),74,80,128,160);
            g.drawImage(image("/art/story/apprentice.png"),191,80,128,160);
            g.drawImage(image("/art/story/boatwoman.png"),308,80,128,160);
            return;
        }
        for (int i=0;i<8;i++) for (int j=0;j<4;j++)
            g.drawImage(art.paving,240,144+16*((i+j)%2),16,16,64*i,64*j,64,64);
        box(g,"#0D1625BB",0,0,512,288);
        box(g,"#482B23",14,12,228,152);
        box(g,"#C58A50",18,16,220,144);
        g.drawImage(river(stage),22,20,212,136);
        box(g,"#412C28",124,20,6,136);
        box(g,"#412C28",22,84,212,6);
        boards(g,222);
        g.drawImage(art.masterIdle,0,18,64,62,2,20,256,248);
        g.save();
        g.translate(250,0);
        if (picture==Picture.ABILITY) {
            g.translate(4,70);
            g.scale(4,4);
            drawAbilityMachine(g,choices);
        } else WorkshopSlotView.drawLesson(g,font,picture);
        g.restore();
        if (picture == Picture.SEAL || picture == Picture.ABILITY) {
            trialSeal(g,76,195,4,stage >= 4);
        } else {
            var themes=WeaponMod.Theme.values();
            for (int i=0; i<themes.length; i++) {
                int x=12+40*i;
                var theme = picture == Picture.HIVE ? WeaponMod.Theme.HIVE : themes[i];
                box(g,theme.color,x,236,36,36);
                box(g,"#192637",x+2,238,32,32);
                g.drawImage(picture == Picture.HIVE ? ModArt.themeSymbolIcon(theme,i) : ModArt.themeIcon(theme),x+2,238,32,32);
            }
        }
    }

    // A single brass stamp recurs on the master's bench, field projections and return journeys.
    static void seal(GraphicsContext g, int x, int y, int unit, Color accent) {
        seal(g,x,y,unit,accent,Color.web("#FFEEA4"),accent.darker());
    }

    static final Color TRIAL_BLUE = Color.web("#58E6FF"), TRIAL_GOLD = Color.web("#FFE080");

    static void trialSeal(GraphicsContext g, int x, int y, int unit, boolean claimed) {
        seal(g,x,y,unit,Color.web("#D6A03E"),claimed ? TRIAL_GOLD : TRIAL_BLUE,
                claimed ? TRIAL_GOLD : Color.web("#395265"));
    }

    private static void seal(GraphicsContext g,int x,int y,int unit,Color accent,Color middle,Color other) {
        g.save();
        g.translate(x,y);
        g.scale(unit,unit);
        box(g,"#091729",0,0,18,18);
        g.setFill(accent);
        g.fillRect(1,1,16,16);
        box(g,"#1E3544",2,2,14,14);
        for (int i=0;i<9;i++) {
            g.setFill(i/3==1 ? middle : other);
            g.fillRect(4+i%3*4,4+i/3*4,2,2);
        }
        g.restore();
    }

    static void crossing(GraphicsContext g, int stage) {
        g.setImageSmoothing(false);
        if (stage==5) {
            // Frame only the clear stretch of river, not the three pre-battle reflections.
            g.drawImage(river(5),0,0,408,230,0,0,512,288);
            lamp(g,158,119,1);
        } else {
            Image view=river(stage+1);
            if (stage==1) g.drawImage(view,292,50,320,180,0,0,512,288);
            else g.drawImage(view,0,0,512,288);
            if (stage==3) {
                trialSeal(g,28,206,3,true);
                g.drawImage(image("/art/story/slot-spirit.png"),88,194,64,64);
            }
            if (stage==4) {
                g.drawImage(image("/art/story/brake.png"),24,210,64,56);
                seal(g,96,208,3,Color.web("#83DFD6"));
            }
        }
    }

    /** Recessed stairwell: near lip at the bottom, steps receding into the dark. */
    static ImageView cellarEntrance() {
        var slab=new Canvas(76,58);
        var g=slab.getGraphicsContext2D();
        box(g,"#07121dc0",2,5,72,52);
        box(g,"#111d29",1,1,72,52);
        box(g,"#050b15",9,7,56,41);
        for (int i=0;i<5;i++) {
            int x=2+i*14;
            box(g,"#405566",x,2,13,8);
            box(g,"#8fa8a4",x,2,13,2);
            box(g,"#263944",x,9,13,3);
        }
        for(int side:new int[]{0,1}) {
            int x=side==0?2:64;
            for(int i=0;i<4;i++) {
                int y=11+i*10;
                box(g,"#263947",x,y,8,10);
                box(g,i%2==0?"#607777":"#526976",x,y,8,8);
                box(g,"#9bb2a5",x,y,8,1);
                box(g,"#344451",side==0?10:61,y+1,3,9);
            }
            // Rusted hinge plates from the old grate.
            for(int y:new int[]{10,38}) {
                box(g,"#30272b",x-1,y,10,5);
                box(g,"#a76d42",x,y+1,8,2);
                box(g,"#f4ca85",x+3,y+1,2,2);
            }
        }
        String[] stone={"#182737","#223748","#304959","#436072","#597789","#779396","#9caca0"};
        for(int i=0;i<stone.length;i++) {
            int x=21-i*2, y=15+i*5, w=74-x*2;
            box(g,"#101b2a",x,y,w,5);
            box(g,stone[i],x,y+2,w,3);
            box(g,"#0e233080",x+w/2+(i%2==0?6:-6),y+2,1,3);
            box(g,"#d1f4f533",x+1,y+4,w-2,1);
        }
        box(g,"#192a34",8,50,58,4);
        for(int i=0;i<4;i++) {
            box(g,"#697f80",9+14*i,50,13,3);
            box(g,"#b5c4aa",9+14*i,50,13,1);
        }
        var params=new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        var entrance=new ImageView(slab.snapshot(params,null));
        entrance.setFitWidth(76);
        entrance.setFitHeight(58);
        entrance.setSmooth(false);
        return entrance;
    }

    static Canvas lampAtGate() {
        var view=new Canvas(42,42);
        lamp(view.getGraphicsContext2D(),14,11,.6);
        view.setMouseTransparent(true);
        return view;
    }

    private static void lamp(GraphicsContext g, int x, int y, double scale) {
        g.save();
        g.translate(x,y);
        g.scale(scale,scale);
        for (int i=3;i<=18;i+=3) {
            g.setFill(Color.web("#FFAC34",.07));
            g.fillOval(12-i,15-i,2*i,2*i);
        }
        box(g,"#2A1C24",8,0,8,3);
        box(g,"#33212B",6,2,12,7);
        box(g,"#9C653A",8,3,8,4);
        box(g,"#2E1C1F",2,7,20,23);
        box(g,"#B46B30",4,9,16,18);
        box(g,"#F5BD4E",6,11,12,14);
        box(g,"#FFF0A6",9,13,6,9);
        // Fine iron lantern mullions.
        box(g,"#3B2323",11,10,2,16);
        box(g,"#3B2323",4,17,16,2);
        box(g,"#5C2F22",0,28,24,4);
        box(g,"#DCA34E",2,28,20,1);
        g.restore();
    }
}
