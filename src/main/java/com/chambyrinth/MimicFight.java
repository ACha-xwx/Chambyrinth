package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

final class MimicFight {
    private final ShotField shots;
    private final GrassBattle.World world;
    private final ArenaGrid grid;
    private final Entity entity;
    private final ImageView sprite;
    private final Rectangle teeth=new Rectangle(20,3,Color.web("#ffdab0"));
    private final Rectangle healthTrack=new Rectangle(-13,-31,26,3);
    final Rectangle healthFill=new Rectangle(-12,-30,24,1);
    private final Runnable victory;
    private Point2D feet, jumpDirection=Point2D.ZERO;
    private double timer=.8;
    private boolean jumping,spent;
    private double hp;
    MimicFight(Point2D start,int stage,ImageView sprite,ArenaGrid grid,ShotField shots,GrassBattle.World world,Runnable victory) {
        this.grid=grid;this.shots=shots;this.world=world;this.victory=victory;this.feet=start;this.sprite=sprite;
        hp=18+stage*8;
        sprite.setX(-sprite.getFitWidth()/2);
        sprite.setY(-sprite.getFitHeight()+5);
        teeth.setX(-10);teeth.setY(-12);
        healthTrack.setFill(Color.web("#342c35"));
        healthFill.setFill(Color.web("#e66a5e"));
        healthTrack.setArcWidth(0);healthTrack.setArcHeight(0);
        healthFill.setArcWidth(0);healthFill.setArcHeight(0);
        entity=world.place(new Group(sprite,teeth,healthTrack,healthFill),start,20000+(int)start.getY());
        shots.trackHit(this,()->new SolidBounds(feet.getX()-13,feet.getY()-23,26,24),()->hp>=18+stage*8,(amount,direction,critical)->{
            double lost=Math.min(amount,hp);
            hp-=lost;
            healthFill.setWidth(24*Math.max(0,hp)/(18+stage*8));
            Point2D step=direction.multiply(critical?3:2);
            Point2D next=feet.add(step);
            if(lost>0 && grid.walkable(next) && grid.sight(feet,next)) {
                feet=next;
                entity.setPosition(feet);
                entity.setZIndex(20000+(int)feet.getY());
            }
            if(hp<=0) shots.untrack(this);
            return lost;
        });
    }
    Point2D feet() {return feet;}
    void update(double dt,Point2D player) {
        if(hp<=0) {completeRoom();return;}
        timer-=dt;
        if(!jumping && timer<=0) {
            jumping=true;spent=false;timer=.36;
            jumpDirection=(grid.sight(feet,player)?player:grid.waypoint(feet,player)).subtract(feet).normalize();
        }
        if(jumping) {
            Point2D next=feet.add(jumpDirection.multiply(175*dt));
            if(grid.walkable(next))feet=next;
            entity.setPosition(feet);entity.setZIndex(20000+(int)feet.getY());
            sprite.setTranslateY(-9*Math.sin(Math.PI*Math.clamp(timer/.36,0,1)));
            if(!spent && feet.distance(player)<24 && grid.sight(feet,player)){spent=true;world.hurt(2);}
            if(timer<=0){jumping=false;timer=.8;sprite.setTranslateY(0);}
        }
        teeth.setVisible(!jumping);
        teeth.setScaleY(!jumping?1+Math.max(0,.8-timer)*1.5:1);
    }

    void completeRoom() {
        shots.untrack(this);
        world.remove(entity);
        victory.run();
    }
}
