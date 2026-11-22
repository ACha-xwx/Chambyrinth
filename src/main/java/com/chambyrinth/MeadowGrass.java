package com.chambyrinth;

import com.chambyrinth.map.MeadowLayout;
import javafx.scene.Group;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;

import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/** Narrow transparent blades leave faces, chest lids, and enemy silhouettes legible. */
final class MeadowGrass {
    private static final int WIDTH=18, HEIGHT=16;
    private static final Image[] TUFTS=new Image[12];
    private static final int[][] RAMPS={
            {0xff375b3a,0xff567642,0xff8a9b4e,0xffb5b666},
            {0xff365a43,0xff527652,0xff87a469,0xffb0be7a},
            {0xff495e36,0xff738344,0xff9fa45a,0xffc8b773}
    };
    private MeadowGrass() {}

    static Map<Integer,Group> rows(MeadowLayout meadow) {
        var rows=new TreeMap<Integer,Group>();
        for(var cluster:meadow.clusters()) for(var plant:cluster.plants()) {
            var tuft=new ImageView(texture(plant.variant()));
            tuft.setSmooth(false);
            tuft.setX(plant.x()-WIDTH/2);tuft.setY(-HEIGHT);
            rows.computeIfAbsent(plant.y(),ignored->new Group()).getChildren().add(tuft);
        }
        return rows;
    }

    private static Image texture(int variant) {
        if(TUFTS[variant]!=null) return TUFTS[variant];
        var image=new WritableImage(WIDTH,HEIGHT);
        var out=image.getPixelWriter();
        var random=new Random(9137L + variant*401L);
        var colors=RAMPS[variant%3];
        for(int i=0;i<8;i++) {
            int root=3+random.nextInt(12), length=random.nextInt(5,15), lean=random.nextInt(-5,6);
            int base=14-random.nextInt(3);
            length=Math.min(length,base+1);
            for(int h=0;h<length;h++) {
                double t=h/(double)length;
                int x=Math.clamp(root+(int)Math.round(lean*t*t),0,WIDTH-2);
                out.setArgb(x,base-h,colors[h<3?0:h<length*.72?1:2]);
                if(h<length-2) out.setArgb(x+1,base-h,colors[h<4?1:2]);
                if(h==length-1 && (i&1)==0) out.setArgb(x,base-h,colors[3]);
            }
        }
        TUFTS[variant]=image;
        return image;
    }
}
