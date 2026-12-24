package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomTemplate;
import com.chambyrinth.MeadowStudyLayout.Kind;
import com.chambyrinth.MeadowStudyLayout.Prop;
import javafx.geometry.Point2D;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Opt-in room layout and props. All coordinates are relative to the centre, in native pixels. */
final class MeadowStudyRoom {
    static final long SEED = 654184L;
    static final double FLOUR_RADIUS = 49;
    static final double BLADE_RADIUS = 38;
    static final int BLAST_RADIUS = 5 * RoomLandscape.TILE;
    private static final int POISON_RADIUS = 38;
    private static final int POISON_DAMAGE = 2;
    private static final int FLOUR_BLAST_RADIUS = 68;
    private static final double POISON_SECONDS = 3.2;
    private static final String POISON_EFFECT = FloorHazard.POISON_EFFECT;

    private record Broken(Kind kind,Point2D at) {}
    private static final class Rotor {
        final Point2D at;
        final ImageView blade;
        final Circle reach = new Circle(BLADE_RADIUS,BLADE_RADIUS,BLADE_RADIUS,Color.TRANSPARENT);
        final Map<GrassEnemy,Double> damageReadyAt = new HashMap<>();
        double speed, angle, time, pushTimer;

        Rotor(Point2D at,ImageView blade) {
            this.at=at;
            this.blade=blade;
            reach.setStroke(Color.web("#e7b96c",.58));
            reach.getStrokeDashArray().addAll(3.0,5.0);
            reach.setVisible(false);
        }

        void spinUp() { speed=Math.min(3.5,speed+1.15); }
    }

    private final ArrayDeque<Broken> broken = new ArrayDeque<>();
    private final List<SolidBounds> walls;
    private final List<Rotor> rotors = new ArrayList<>();
    private final MushroomChain mushrooms;
    private final java.util.function.Consumer<Point2D> revealNote;
    private boolean noteRevealed;
    private final ShotField shots;
    private final GrassBattle.World world;
    private final Point2D origin;
    private final int roomId;
    private final RoomTemplate.MeadowPlacement placement;
    private static final class AcidPool {
        final Point2D at;
        final ImageView view;
        double remaining = POISON_SECONDS;
        double untilTick;

        AcidPool(Point2D at, ImageView view) {
            this.at = at;
            this.view = view;
        }
    }
    private static final class Dust {
        final Entity view;
        final Point2D at;
        final SolidBounds shotSurface;
        double time = 3.0;
        Dust(Entity view, Point2D at) {
            this.view=view;
            this.at=at;
            shotSurface=new SolidBounds(at.getX()-FLOUR_RADIUS,at.getY()-FLOUR_RADIUS,
                    FLOUR_RADIUS*2,FLOUR_RADIUS*2);
        }
    }
    private final List<Dust> dustClouds = new ArrayList<>();
    private final List<AcidPool> acidPools = new ArrayList<>();

    MeadowStudyRoom(RoomNode room, MeadowStudyLayout layout, List<SolidBounds> walls, ShotField shots, GrassBattle.World world,
                    java.util.function.Consumer<Point2D> revealNote) {
        this.revealNote=revealNote;
        this.walls=walls;
        this.shots=shots;
        this.world=world;
        this.roomId=room.id();
        this.placement=room.template().meadow();
        this.origin=new Point2D(room.centerX()*16,room.centerY()*16);
        String floor = layout==MeadowStudyLayout.CHANNEL_MEADOW && placement!=null && placement.dockX()==0
                ? "channel-floor-centered" : layout.floor;
        if (layout==MeadowStudyLayout.SHUTTLE_YARD && placement!=null && placement.alternateProps())
            floor = "shuttle-floor-short";
        var ground = image(floor);
        if (placement!=null) {
            if (placement.quarterTurn()) ground.setRotate(90);
            if (placement.mirrored()) ground.setScaleX(-1);
        }
        world.place(ground, origin.add(-layout.width*8,-layout.height*8), 2);
        mushrooms = layout==MeadowStudyLayout.MUSHROOM_GARDEN
                ? new MushroomChain(roomId,origin,layout.props,shots,world) : null;
        for (Prop prop : layout.props) {
            if (prop.kind()!=Kind.SPIKE && prop.kind()!=Kind.MUSHROOM) place(prop,origin.add(layout.propPosition(placement,prop)));
        }
    }

    static ImageView image(String file) {
        var view=new ImageView(new Image(MeadowStudyRoom.class.getResource("/art/room-study/"+file+".png").toExternalForm()));
        view.setSmooth(false);
        return view;
    }

    private void place(Prop prop, Point2D at) {
        if (prop.kind()==Kind.BLADE) {
            var rotor=new Rotor(at,image("blade"));
            rotors.add(rotor);
            var base=new Circle(17,17,16,Color.web("#485448"));
            base.setStroke(Color.web("#d8bf7f"));
            world.place(base,at.add(-17,-17),5);
            world.place(rotor.reach,at.subtract(BLADE_RADIUS,BLADE_RADIUS),4);
            world.place(rotor.blade,at.add(-20,-20),6);
            shots.onPlateHit(new SolidBounds(at.getX()-17,at.getY()-17,34,34),rotor::spinUp);
            return;
        }
        ImageView view=image(prop.kind().name().toLowerCase(java.util.Locale.ROOT));
        double w=view.getImage().getWidth(), h=view.getImage().getHeight();
        var footprint = propFootprint(prop.kind(), at, w);
        walls.addAll(footprint);
        // Art includes upright faces and cast shadows. Sort at the centre of the solid base.
        double back=footprint.stream().mapToDouble(SolidBounds::y).min().orElseThrow();
        double front=footprint.stream().mapToDouble(b -> b.y()+b.height()).max().orElseThrow();
        double base = switch (prop.kind()) {
            case TEMPLE_WALL, BLUE_WALL, WEATHERED_WALL -> 10;
            case BLUE_WALL_SIDE -> 26;
            case CRATE, FIRE, POISON -> 8;
            default -> h / 2;
        };
        Entity entity = world.place(view, at.add(-w / 2, base - h), 20000 + (int)Math.round((back+front)/2));
        switch (prop.kind()) {
            case CRATE, FIRE, POISON, FLOUR -> { }
            default -> { return; }
        }
        var wall = footprint.getFirst();
        Runnable breakProp = () -> {
            if (!walls.remove(wall)) return;
            shots.forgetWall(wall);
            world.remove(entity);
            broken.add(new Broken(prop.kind(),at));
        };
        if (prop.kind()==Kind.CRATE) shots.onCrateHit(wall,breakProp);
        else shots.onWallHit(wall,breakProp);
    }

    static List<SolidBounds> propFootprint(Kind kind, Point2D at, double width) {
        return switch (kind) {
            // Match the ground projection of the millstone in horizontal pixel bands.
            // Every band touches the next, so the mask can also block swept projectiles.
            case STONE -> List.of(
                    footprint(at,-10,-8,20,2), footprint(at,-14,-6,28,3),
                    footprint(at,-17,-3,34,14),
                    footprint(at,-16,11,32,3), footprint(at,-12,14,24,3), footprint(at,-8,17,16,2));
            case ICE -> List.of(
                    footprint(at,-13,-12,28,4), footprint(at,-15,-8,30,18),
                    footprint(at,-14,10,28,4), footprint(at,-11,14,22,3), footprint(at,-8,17,17,1));
            case FLOUR -> List.of(footprint(at,-8,-3,14,11));
            case WALL -> List.of(footprint(at,-40,-4,80,15));
            case WEATHERED_WALL -> List.of(footprint(at,-42,-8,84,10));
            case TEMPLE_WALL -> List.of(footprint(at,-41,-8,82,12));
            case BLUE_WALL -> List.of(footprint(at,-50,-8,98,13));
            case BLUE_WALL_SIDE -> List.of(footprint(at,-11,-24,22,46));
            case CRATE, FIRE, POISON -> List.of(footprint(at,1-width/2,-6,width-2,12));
            default -> throw new IllegalArgumentException("No solid prop footprint for " + kind);
        };
    }

    private static SolidBounds footprint(Point2D at, double x, double y, double width, double height) {
        return new SolidBounds(at.getX() + x, at.getY() + y, width, height);
    }

    void update(double dt,Point2D player,GrassBattle battle,int currentRoomId) {
        if (!broken.isEmpty()) {
            battle.refreshRoomWalls(roomId,walls);
            while (!broken.isEmpty()) {
                Broken prop=broken.remove();
                switch (prop.kind()) {
                    case CRATE -> {
                        shots.effects.play("impacts/wood-crate-break",prop.at().getX(),prop.at().getY()-5,56,.48);
                        if (ThreadLocalRandom.current().nextDouble()<.12) battle.dropEnergy(prop.at());
                    }
                    case FLOUR -> spillFlour(prop.at(),battle);
                    case FIRE -> explode(prop.at(),player,battle);
                    case POISON -> startPoison(prop.at());
                    default -> throw new IllegalStateException("Unexpected broken prop");
                }
            }
        }
        if (!noteRevealed && currentRoomId==roomId && rotors.size()==5 && rotors.stream().allMatch(r -> r.speed>0)) {
            noteRevealed=true;
            var at=origin.add(-32,-96);
            shots.effects.play("pickups/collect-burst",at.getX(),at.getY(),40,.6);
            revealNote.accept(at);
        }
        for (var rotor : rotors) updateRotor(rotor,dt,player,battle);
        if (mushrooms!=null) mushrooms.update(dt,player,battle,walls,roomId==currentRoomId);
        for (var it = dustClouds.iterator(); it.hasNext();) {
            var dust = it.next();
            dust.time-=dt;
            dust.view.getViewComponent().setOpacity(Math.clamp(dust.time/.45,0,1));
            if (dust.time<=0) {
                world.remove(dust.view);
                shots.forgetTransientShotSurface(dust.shotSurface);
                battle.flourScreen(roomId,dust.at,false);
                it.remove();
            }
        }
        for (var it = acidPools.iterator(); it.hasNext();) {
            var pool = it.next();
            pool.remaining=Math.max(0,pool.remaining-dt);
            pool.untilTick-=dt;
            if (pool.untilTick<=0) {
                battle.damageNearby(roomId,pool.at,POISON_RADIUS,POISON_DAMAGE);
                if (player.distance(pool.at)<=POISON_RADIUS && visible(pool.at,player))
                    world.hazard(FloorHazard.Type.SPORE);
                pool.untilTick=.65;
            }
            var frames = PixelFxLayer.strip(POISON_EFFECT).frames();
            int dryFrame = frames.length - 1;
            int frame = (int)((1-pool.remaining/POISON_SECONDS)*dryFrame);
            pool.view.setViewport(frames[frame]);
            // Keep the last frame on the floor until the current room is unloaded.
            if (pool.remaining==0) it.remove();
        }
    }

    private void updateRotor(Rotor rotor,double dt,Point2D player,GrassBattle battle) {
        rotor.time+=dt;
        if (rotor.speed<=0) return;
        rotor.angle=(rotor.angle+360*rotor.speed*dt)%360;
        rotor.blade.setRotate(rotor.angle);
        rotor.speed=Math.max(0,rotor.speed-.70*dt);
        rotor.pushTimer-=dt;
        boolean armed=rotor.speed>.10 && battle.fightingIn(roomId);
        rotor.reach.setVisible(armed);
        if (armed && rotor.pushTimer<=0) {
            rotor.damageReadyAt.values().removeIf(ready -> ready<=rotor.time);
            battle.bladeStrike(rotor.at,120+rotor.speed*68,rotor.damageReadyAt,rotor.time);
            battle.deflectEnemySeeds(roomId,rotor.at,player);
            rotor.pushTimer=.18;
        }
    }

    private void spillFlour(Point2D at,GrassBattle battle) {
        var cloud=world.place(image("flour-dust"),at.add(-52,-52),24000+(int)at.getY());
        var dust=new Dust(cloud,at);
        dustClouds.add(dust);
        shots.onTransientShotSurface(dust.shotSurface,()->igniteFlour(dust,battle));
        battle.flourScreen(roomId,at,true);
        world.place(image("flour-spill"),at.add(-18,-11),4);
    }

    private void igniteFlour(Dust dust,GrassBattle battle) {
        if(!dustClouds.remove(dust)) return;
        world.remove(dust.view);
        shots.forgetTransientShotSurface(dust.shotSurface);
        battle.flourScreen(roomId,dust.at,false);
        shots.effects.play("fire/crate-burst",dust.at.getX(),dust.at.getY(),FLOUR_BLAST_RADIUS*2,.58);
        battle.damageNearby(roomId,dust.at,FLOUR_BLAST_RADIUS,8);
    }

    private boolean visible(Point2D from,Point2D to) {
        Point2D delta=to.subtract(from);
        return walls.stream().noneMatch(w -> w.hit(from.getX(),from.getY(),delta.getX(),delta.getY())<=1);
    }
    private void explode(Point2D at,Point2D player,GrassBattle battle) {
        var scorch = image("crate-scorch");
        world.place(scorch, at.subtract(scorch.getImage().getWidth()/2, scorch.getImage().getHeight()/2), 3);
        shots.effects.play("fire/crate-burst",at.getX(),at.getY(),BLAST_RADIUS*2,.9);
        battle.damageNearby(roomId,at,BLAST_RADIUS,6);
        for(var dust:List.copyOf(dustClouds))
            if(dust.at.distance(at)<=BLAST_RADIUS) igniteFlour(dust,battle);
        if (player.distance(at)<=BLAST_RADIUS && visible(at,player)) world.hurt(2);
    }
    private void startPoison(Point2D at) {
        var strip = PixelFxLayer.strip(POISON_EFFECT);
        var view = PixelFxLayer.sprite(POISON_EFFECT);
        world.place(view,at.subtract(strip.originX(),strip.originY()),4);
        acidPools.add(new AcidPool(at,view));
    }
}
