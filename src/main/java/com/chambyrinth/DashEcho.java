package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import java.util.WeakHashMap;

import static com.chambyrinth.WeaponState.Profile;

/** A fixed projector using the same hand anchors and muzzle as the player. */
final class DashEcho extends Group {
    private static final WeakHashMap<Image,Image> holograms = new WeakHashMap<>();
    private final ImageView body = new ImageView();
    private final HeldWeapon gun = new HeldWeapon();
    private final Rectangle scan = new Rectangle(20,1,Color.web("#b1ffff"));
    final Point2D feet;
    // The projector stays at the dash origin even when the player crosses the practice boundary.
    final boolean practice;
    private final Point2D origin;
    private Profile equipped;
    private double age;

    DashEcho(Point2D feet, Image idle, boolean practice) {
        this.feet = feet;
        this.practice = practice;
        origin = feet.subtract(32,40);
        setTranslateX(origin.getX());
        setTranslateY(origin.getY());
        body.setSmooth(false);
        if (idle != null) body.setImage(hologram(idle));
        var base = new Rectangle(24,2,Color.web("#48eada",.6));
        base.setX(20);
        base.setY(40);
        scan.setX(22);
        getChildren().addAll(base,body,gun,scan);
        setMouseTransparent(true);
    }

    private static Image hologram(Image source) {
        return holograms.computeIfAbsent(source, image -> {
            var result = new WritableImage((int)image.getWidth(),(int)image.getHeight());
            for (int y=0;y<image.getHeight();y++) for (int x=0;x<image.getWidth();x++) {
                Color c = image.getPixelReader().getColor(x,y);
                if (c.getOpacity() < .2) continue;
                double b = c.getBrightness();
                result.getPixelWriter().setColor(x,y,Color.color(.06+.73*b,.53+.46*b,.72+.28*b,
                        c.getOpacity()*(y%3==0 ? .48 : 1)));
            }
            return result;
        });
    }

    void pose(Point2D aim, Profile profile) {
        if (equipped != profile) {
            equipped = profile;
            gun.equip(hologram(PixelArt.weaponSprite(profile)),profile,1.2);
        }
        Point2D d = aim.subtract(feet.add(0,-10));
        int row = Math.abs(d.getX()) > Math.abs(d.getY()) ? (d.getX()<0 ? 1 : 2) : (d.getY()<0 ? 3 : 0);
        body.setViewport(new Rectangle2D(((int)(age*6)%12)*64,row*64,64,64));
        gun.pose(row,0,1,aim.subtract(origin));
        gun.setViewOrder(row==3 ? 1 : -1);
    }

    boolean advance(double dt) {
        age += dt;
        gun.recover(dt);
        scan.setY(19+Math.floor(age*48%22));
        setOpacity(Math.clamp((2-age)*4,0,.82));
        return age < 2-1e-9;
    }

    Point2D muzzle() { return gun.muzzleInFrame().add(origin); }
    double angle() { return gun.angleRadians(); }
    double shotAngle(Point2D cursor) { return gun.shotAngle(muzzle(),cursor); }
    void flash() { gun.showFlash(equipped == Profile.SHOTGUN); }
}
