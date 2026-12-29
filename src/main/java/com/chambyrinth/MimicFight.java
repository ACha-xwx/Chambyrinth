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
    private final Object hitOwner;
    private final MimicRevealState reveal;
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
    private final double maxHp;
    MimicFight(Point2D start,int stage,ImageView sprite,ArenaGrid grid,ShotField shots,
               GrassBattle.World world,Object hitOwner,MimicRevealState reveal,
               double openingDamage,Runnable victory) {
        this.grid=grid;this.shots=shots;this.world=world;this.hitOwner=hitOwner;this.reveal=reveal;
        this.victory=victory;this.feet=start;this.sprite=sprite;
        maxHp=healthForStage(stage);
        hp=Math.max(0,maxHp-Math.max(0,openingDamage));
        sprite.setX(-sprite.getFitWidth()/2);
        sprite.setY(-sprite.getFitHeight()+5);
        teeth.setX(-10);teeth.setY(-12);
        healthTrack.setFill(Color.web("#342c35"));
        healthFill.setFill(Color.web("#e66a5e"));
        healthTrack.setArcWidth(0);healthTrack.setArcHeight(0);
        healthFill.setArcWidth(0);healthFill.setArcHeight(0);
        healthFill.setWidth(24*Math.max(0,hp)/maxHp);
        entity=world.place(new Group(sprite,teeth,healthTrack,healthFill),start,20000+(int)start.getY());
        shots.trackHit(hitOwner,()->new SolidBounds(feet.getX()-13,feet.getY()-23,26,24),()->hp>=maxHp,(amount,direction,critical)->{
            double lost=Math.min(amount*reveal.damageMultiplier(),hp);
            hp-=lost;
            healthFill.setWidth(24*Math.max(0,hp)/maxHp);
            Point2D step=direction.multiply(critical?3:2);
            Point2D next=feet.add(step);
            if(lost>0 && grid.walkable(next) && grid.sight(feet,next)) {
                feet=next;
                entity.setPosition(feet);
                entity.setZIndex(20000+(int)feet.getY());
            }
            if(hp<=0) shots.untrack(hitOwner);
            return lost;
        });
        shots.healthFraction(hitOwner, () -> hp / maxHp);
    }
    static double healthForStage(int stage) { return 18+stage*8; }
    Point2D feet() {return feet;}
    boolean stunned() {return reveal.stunned();}
    int rewardCoins() {return reveal.rewardCoins(8);}
    void update(double dt,Point2D player) {
        reveal.advance(dt);
        if(hp<=0) {completeRoom();return;}
        shots.bodyCues.follow("status/stunned",reveal.stunned(),feet.getX(),feet.getY()-8,44,.90);
        if(reveal.stunned()) {
            jumping=false;
            teeth.setVisible(false);
            sprite.setTranslateY(0);
            return;
        }
        timer-=dt;
        if(!jumping && timer<=0) {
            jumping=true;spent=false;timer=.36;
            world.sound(GameSound.MIMIC_REVEAL);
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
        shots.bodyCues.follow("status/stunned",false,0,0,44,.90);
        shots.untrack(hitOwner);
        world.remove(entity);
        victory.run();
    }
}
