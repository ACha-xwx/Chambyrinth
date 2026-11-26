package com.chambyrinth;

import javafx.animation.AnimationTimer;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

import java.util.List;
import java.util.Random;
import java.util.function.DoubleConsumer;

/** A miniature firing range driven by the same swept collisions, tracers and hit effects as the real gun. */
final class WorkshopPreview extends Pane {
    private static final int WIDTH=184,HEIGHT=60;
    private final Point2D muzzle=new Point2D(12,48);
    private final ShotField field;
    private WeaponState demo;
    private long last;
    private double untilShot;
    private double hitTotal;
    private final AnimationTimer animation=new AnimationTimer() {
        @Override public void handle(long now) {
            double dt=last==0?0:Math.min(.05,(now-last)*1e-9);
            last=now;
            if(demo==null)return;
            demo.advance(dt);
            if((untilShot-=dt)<=0) {
                var shot=demo.shoot(true,true,false,false,false);
                if(shot!=null) {
                    hitTotal=0;
                    field.fire(shot,false,muzzle,muzzle,shot.bounces()>0?-.5:-.26,null);
                    untilShot=.85;
                }
            }
            field.update(dt,null);
        }
    };

    WorkshopPreview(DoubleConsumer hits) {
        Canvas surface=new Canvas(WIDTH,HEIGHT);
        var g=surface.getGraphicsContext2D();
        g.setFill(Color.web("#162927"));g.fillRect(0,0,WIDTH,HEIGHT);
        g.setFill(Color.web("#345044"));
        for(int x=12;x<WIDTH;x+=16)for(int y=8;y<HEIGHT;y+=16)g.fillRect(x,y,1,1);
        var wall=new SolidBounds(24,18,148,3);
        g.setFill(Color.web("#7f907d"));g.fillRect(wall.x(),wall.y(),wall.width(),wall.height());
        g.setFill(Color.web("#8be5cb"));g.fillRect(4,48,7,3);
        g.fillRect(6,45,9,3);
        field=new ShotField(List.of(wall),new Random(239));
        // Direct fire hits the first plate. Piercing reaches its neighbour, and a ricochet can hit the rear row.
        for(var target:List.of(new SolidBounds(72,31,5,7),new SolidBounds(93,24,5,7),
                new SolidBounds(150,23,5,9))) {
            g.setFill(Color.web("#bc965f"));g.fillRect(target.x()-2,target.y()-1,target.width()+4,target.height()+2);
            g.setFill(Color.web("#634941"));g.fillRect(target.x(),target.y(),target.width(),target.height());
            field.trackPracticeHit(target,()->target,(amount,direction,critical)->{
                hitTotal+=amount;
                hits.accept(hitTotal);
                return amount;
            });
        }
        var world=new Group(surface,field.layer);
        setClip(new Rectangle(WIDTH,HEIGHT));
        setMinSize(WIDTH,HEIGHT);
        setMaxSize(WIDTH,HEIGHT);
        getChildren().add(world);
        sceneProperty().addListener((o,old,next)->{
            if(next==null) animation.stop();
            else {last=0;animation.start();}
        });
    }

    void equip(WeaponState weapons) {
        demo=new WeaponState();
        demo.unlock(weapons.equipped());
        demo.select(weapons.equipped());
        for(var slot:WeaponMod.Slot.values()) {
            var mod=weapons.installed(slot);
            if(mod!=null)demo.install(mod);
        }
        demo.advance(1);
        field.clearPellets();
        untilShot=0;
    }
}
