package com.chambyrinth;

import javafx.geometry.Rectangle2D;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import java.util.HashMap;
import java.util.Map;

final class EnemyArt {
    private final Map<String,Image> sheets=new HashMap<>();
    private final Map<Image,Image> gilded=new HashMap<>();
    void draw(ImageView view, GrassEnemy mob) {
        String action;
        int column;
        switch (mob.action) {
            case WALK -> { action="Walk"; column=(int)(mob.time*11)%6; }
            case WINDUP -> {
                action="Attack";
                int strike=mob.rangedAttack()?4:3;
                column=Math.min(strike-1,(int)(mob.time/mob.kind.attackWindup(mob.rangedAttack())*strike));
            }
            case BETWEEN_SLASHES -> {
                action="Attack";
                // Follow through on the first cut, then raise the blade for the second.
                int beat=Math.min(3,(int)(4*mob.time/GrassEnemy.DOUBLE_SLASH_GAP));
                column=switch (beat) { case 0 -> 3; case 1 -> 4; case 2 -> 1; default -> 2; };
            }
            case RECOVER -> {
                action="Attack";
                int strike=mob.rangedAttack()?4:3, last=mob.rangedAttack()?6:7;
                double recovery=mob.rangedAttack()?.28:.13;
                column=Math.min(last,strike+(int)(mob.time/recovery*(last-strike+1)));
            }
            default -> { action="Idle"; column=(int)(mob.time*5)%4; }
        }
        frame(view,mob,action,column);
    }
    boolean death(ImageView view,GrassEnemy mob,double age) {
        frame(view,mob,"Death",(int)(age*14));
        if ((int)(age*14)<(int)view.getImage().getWidth()/64-1) return false;
        // Tint only after the last source frame has landed; this sprite remains on the ground.
        view.setEffect(CORPSE_TINT);
        view.setOpacity(.78);
        view.setCache(true);
        return true;
    }
    private static final javafx.scene.effect.ColorAdjust CORPSE_TINT =
            new javafx.scene.effect.ColorAdjust(0,-1,-.13,-.08);

    private void frame(ImageView view,GrassEnemy mob,String action,int column) {
        String stem=mob.kind.sheet;
        String file=stem+"_"+(mob.kind.ranged()?action:action.toLowerCase(java.util.Locale.ROOT))+"_with_shadow.png";
        String folder=mob.kind.ranged()?stem:"Orc"+stem.charAt(3);
        String path="/art/enemies/"+folder+"/With_shadow/"+file;
        Image sheet=sheets.computeIfAbsent(path,p->new Image(getClass().getResource(p).toExternalForm()));
        view.setImage(mob.elite ? gilded.computeIfAbsent(sheet,EnemyArt::eliteOutline) : sheet);
        column=Math.min(column,(int)view.getImage().getWidth()/64-1);
        view.setViewport(new Rectangle2D(64*column,64*mob.row(),64,64));
    }

    /** Outline opaque body pixels only. Translucent ground shadows keep their source colors. */
    private static Image eliteOutline(Image sheet) {
        int w=(int)sheet.getWidth(), h=(int)sheet.getHeight();
        var pixels=sheet.getPixelReader();
        var result=new WritableImage(pixels,w,h);
        var out=result.getPixelWriter();
        for(int y=0;y<h;y++) for(int x=0;x<w;x++) {
            if((pixels.getArgb(x,y)>>>24)>=192) continue;
            boolean upper = (y%64!=63 && (pixels.getArgb(x,y+1)>>>24)>=192)
                    || (x%64!=63 && (pixels.getArgb(x+1,y)>>>24)>=192);
            boolean lower = (y%64!=0 && (pixels.getArgb(x,y-1)>>>24)>=192)
                    || (x%64!=0 && (pixels.getArgb(x-1,y)>>>24)>=192);
            if(upper || lower) out.setArgb(x,y,upper ? 0xffffdf85 : 0xffb67841);
        }
        return result;
    }
}
