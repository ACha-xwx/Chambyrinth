package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.image.ImageView;
import java.util.HashSet;
import java.util.Set;

import java.util.ArrayList;
import java.util.List;

/** A shot sets the direction of the repeating spore relay for this room visit and later returns. */
final class MushroomChain {
    static final double RADIUS = 34;
    private static final double REST = 2.4;
    private static final double WARNING = .65;
    private static final double RELAY = .40;
    private static final double MIST_SECONDS = .90;
    private static final int WARNING_FRAMES = 12;
    private static final String MIST = "nature/garden-mist";
    private static final int DAMAGE = 6;

    private static final class Cap {
        final Point2D at;
        final SolidBounds target;
        final ImageView sprite = MeadowStudyRoom.image("spore-mushroom");
        final ImageView mist = PixelFxLayer.sprite(MIST);
        final Set<GrassEnemy> exposed = new HashSet<>();
        boolean playerExposed;
        double burstAt;
        boolean spent;

        Cap(Point2D at) {
            this.at=at;
            target=new SolidBounds(at.getX()-13,at.getY()-15,26,23);
            mist.setVisible(false);
        }
    }

    private final int roomId;
    private final List<Cap> caps = new ArrayList<>();
    private final ShotField shots;
    private final GrassBattle.World world;
    private double elapsed;
    private boolean activated;
    private boolean occupied;
    private double period;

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
            world.place(cap.mist,cap.at.subtract(38,38),23000+(int)cap.at.getY());
            shots.onBlastPlateHit(cap.target,() -> start(cap));
        }
    }

    private void start(Cap trigger) {
        if (!occupied || activated) return;
        // Props are ordered along the connecting bed, from west to east.
        int from = caps.indexOf(trigger);
        for (int i=0;i<caps.size();i++) {
            var cap=caps.get(i);
            cap.burstAt=WARNING+Math.abs(i-from)*RELAY;
            shots.forgetPlate(cap.target);
        }
        period=WARNING+Math.max(from,caps.size()-1-from)*RELAY+REST;
        activated=true;
    }

    private void resetCaps() {
        for (var cap : caps) {
            cap.spent=false;
            cap.mist.setVisible(false);
            cap.exposed.clear();
            cap.playerExposed=false;
            cap.sprite.setOpacity(1);
        }
    }

    void update(double dt,Point2D player,GrassBattle battle,List<SolidBounds> walls,boolean inRoom) {
        if (occupied && !inRoom) {
            elapsed=0;
            resetCaps();
        }
        occupied=inRoom;
        if (!occupied || !activated) return;
        elapsed+=dt;
        if (elapsed>=period) {
            elapsed-=period;
            resetCaps();
        }
        for (var cap : caps) {
            double left=cap.burstAt-elapsed;
            if (left>WARNING || left<=-MIST_SECONDS) {
                cap.mist.setVisible(false);
                continue;
            }
            var frames = PixelFxLayer.strip(MIST).frames();
            int frame = left>0 ? (int)((1-left/WARNING)*WARNING_FRAMES)
                    : WARNING_FRAMES+(int)(-left/MIST_SECONDS*(frames.length-WARNING_FRAMES));
            cap.mist.setViewport(frames[Math.min(frame,frames.length-1)]);
            cap.mist.setVisible(true);
            if (left>0) continue;
            if (!cap.spent) {
                world.sound(GameSound.MUSHROOM_BURST);
                cap.spent=true;
                cap.sprite.setOpacity(.75);
            }
            // The last third of the animation is only dispersing wisps.
            if (-left>=MIST_SECONDS*2/3) continue;
            battle.damageNearby(roomId,cap.at,RADIUS,DAMAGE,cap.exposed);
            if (!cap.playerExposed && cap.at.distance(player)<=RADIUS && visible(cap.at,player,walls)) {
                cap.playerExposed=true;
                world.hazard(FloorHazard.Type.SPORE);
            }
        }
    }

    private static boolean visible(Point2D from,Point2D to,List<SolidBounds> walls) {
        Point2D delta=to.subtract(from);
        return walls.stream().noneMatch(wall -> wall.hit(from.getX(),from.getY(),delta.getX(),delta.getY())<=1);
    }
}
