package com.chambyrinth;

import com.chambyrinth.GrassEnemy.EliteType;
import javafx.geometry.Point2D;
import javafx.scene.canvas.GraphicsContext;
import java.util.Random;
import java.util.Arrays;

final class BestiaryPanel extends FieldGuidePanel {
    private final EnemyArt art = new EnemyArt();
    private final int stage;

    BestiaryPanel(String font, int stage, Runnable journal, Runnable depart) {
        super(font,"怪物手记   1-" + stage,journal,depart,"本关新怪物","普通怪物","精英怪物");
        this.stage = stage;
        display(0);
    }

    @Override void populate(int tab) {
        if (tab==2) {
            var elites = Arrays.stream(EliteType.values()).filter(t -> t!=EliteType.NONE).toList();
            for (var type : elites) card(elites.size(),MillStory.eliteEntry(type),EnemyKind.RED_BUD,type);
            return;
        }
        var kinds = tab==0 ? GrassRoster.introduced(stage) : GrassRoster.available(stage);
        boolean boss = tab==0 && (stage==3 || stage==5);
        int total = kinds.size() + (boss ? 1 : 0);
        for (var kind : kinds) card(total,MillStory.entry(kind),kind,EliteType.NONE);
        if (boss) card(total,stage==3 ? new MillStory.Entry(MillBattle.NAME,"躲开红圈，打中发亮的轮轴就能打断重碾。") :
                new MillStory.Entry("失形之心","青色结冰，紫色带毒，金色起火。"),null,EliteType.NONE);
    }

    private void card(int total, MillStory.Entry entry, EnemyKind kind, EliteType type) {
        card(total,entry,(brush,x,y,size) -> {
            if (kind==null) drawBoss(brush,stage,x,y,size);
            else drawEnemy(brush,art,kind,type,x,y,size);
        });
    }

    static void drawEnemy(GraphicsContext g, EnemyArt art, EnemyKind kind, EliteType type, int x,int y,int size) {
        var mob = new GrassEnemy(kind,type,Point2D.ZERO,new Random(0));
        var sprite = art.createSprite(mob);
        var clip = sprite.getViewport();
        if (mob.isScavenger()) {
            g.drawImage(sprite.getImage(), clip.getMinX() + 16, clip.getMinY() + 13, 32, 32, x, y, size, size);
            return;
        }
        int crop = mob.vineElite || mob.supportElite || mob.vortexElite ? 64 : mob.elite ? 48 : 40;
        g.drawImage(sprite.getImage(),clip.getMinX()+(64-crop)/2,clip.getMinY()+(crop==40 ? 6 : 0),crop,crop,x,y,size,size);
    }

    static void drawBoss(GraphicsContext g,int stage,int x,int y,int size) {
        g.save();
        g.translate(x,y);
        g.scale(size/120.,size/120.);
        if (stage==3) MillBattle.drawModel(g,0,false,false);
        else for (int i : new int[]{0,2,1})
            g.drawImage(SlimeBattle.sheet(i,"Idle"),14,8,36,40,34*i-8,i==1 ? 46 : 0,68,76);
        g.restore();
    }
}
