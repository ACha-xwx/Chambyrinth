package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.util.ArrayList;
import java.util.List;

/** One volley of spore bursts, traveling away from the first mushroom hit. */
final class MushroomChain {
    private static final double RADIUS = 34;
    private static final double WARNING = .65;
    private static final double RELAY = .40;
    private static final int DAMAGE = 6;

    private static final class Cap {
        final Point2D at;
        final SolidBounds target;
        final ImageView sprite = MeadowStudyRoom.image("spore-mushroom");
        final Circle warning = new Circle(RADIUS,RADIUS,RADIUS);
        double burstAt;
        boolean spent;

        Cap(Point2D at) {
            this.at=at;
            target=new SolidBounds(at.getX()-13,at.getY()-15,26,23);
            warning.setVisible(false);
            warning.getStrokeDashArray().addAll(4.0,4.0);
            warning.setStroke(Color.web("#e1bfea"));
        }
    }

    private final int roomId;
    private final List<Cap> caps = new ArrayList<>();
    private final ShotField shots;
    private final GrassBattle.World world;
    private double elapsed;
    private boolean running;
    private boolean used;

    MushroomChain(int roomId,Point2D origin,List<MeadowStudyLayout.Prop> props,ShotField shots,GrassBattle.World world) {
        this.roomId=roomId;
        this.shots=shots;
        this.world=world;
        for (var prop : props) {
            if (prop.kind()!=MeadowStudyLayout.Kind.MUSHROOM) continue;
            var cap = new Cap(origin.add(prop.x(),prop.y()));
            caps.add(cap);
            world.place(cap.sprite,cap.at.add(-cap.sprite.getImage().getWidth()/2,7-cap.sprite.getImage().getHeight()),
                    20007+(int)cap.at.getY());
            world.place(cap.warning,cap.at.subtract(RADIUS,RADIUS),4);
            shots.onPlateHit(cap.target,() -> start(cap));
        }
    }

    private void start(Cap trigger) {
        if (used) return;
        // Props are ordered along the connecting bed, from west to east.
        int from = caps.indexOf(trigger);
        for (int i=0;i<caps.size();i++) caps.get(i).burstAt=WARNING+Math.abs(i-from)*RELAY;
        running=true;
        used=true;
    }

    void update(double dt,Point2D player,GrassBattle battle,List<SolidBounds> walls) {
        if (!running) return;
        if (!battle.fightingIn(roomId)) {
            for (var cap : caps) cap.warning.setVisible(false);
            running=false;
            used=caps.stream().anyMatch(cap -> cap.spent);
            elapsed=0;
            return;
        }
        elapsed+=dt;
        for (var cap : caps) {
            if (cap.spent) continue;
            double left=cap.burstAt-elapsed;
            if (left>0) {
                if (left<=WARNING) {
                    cap.warning.setVisible(true);
                    cap.warning.setFill(Color.web("#c396db",.10+.22*(1-left/WARNING)));
                }
                continue;
            }
            cap.spent=true;
            shots.forgetPlate(cap.target);
            cap.warning.setVisible(false);
            cap.sprite.setOpacity(.45);
            shots.effects.play("nature/spore-burst",cap.at.getX(),cap.at.getY(),88,.55);
            battle.damageNearby(roomId,cap.at,RADIUS,DAMAGE);
            if (cap.at.distance(player)<=RADIUS && visible(cap.at,player,walls)) world.hazard(FloorHazard.Type.SPORE);
        }
        running=caps.stream().anyMatch(cap -> !cap.spent);
    }

    private static boolean visible(Point2D from,Point2D to,List<SolidBounds> walls) {
        Point2D delta=to.subtract(from);
        return walls.stream().noneMatch(wall -> wall.hit(from.getX(),from.getY(),delta.getX(),delta.getY())<=1);
    }
}
