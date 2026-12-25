package com.chambyrinth;

import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import org.junit.jupiter.api.*;
import java.util.*;
import java.util.prefs.Preferences;
import static org.junit.jupiter.api.Assertions.*;

class VisualOptionsTest {
    @BeforeAll static void toolkit() { try{Platform.startup(()->{});} catch(IllegalStateException started){} }
    private Preferences prefs;
    @BeforeEach void open() { prefs=Preferences.userRoot().node("com/chambyrinth/test/"+UUID.randomUUID()); }
    @AfterEach void close() throws Exception { prefs.removeNode(); }
    @Test void cameraFollowsPlayerDuringKickAndReturnsToCentre() {
        var camera=new CameraRecoil();
        var player=new com.almasb.fxgl.entity.Entity();
        player.setPosition(90,60);
        var anchor=camera.follow(player);
        camera.kick(Math.PI,6);
        assertEquals(90,anchor.getX(),1e-6);
        assertEquals(60,anchor.getY(),1e-6);
        player.translateX(10);
        camera.advance(.03);
        assertTrue(anchor.getX()>94 && anchor.getX()<100);
        assertNotEquals(60,anchor.getY(),1e-6);
        camera.advance(.5);
        assertEquals(player.getPosition(),anchor.getPosition());
    }

    @Test void gunfireShakeStartsWithAContinuousSmallImpulse() {
        var camera = new CameraRecoil();
        var player = new com.almasb.fxgl.entity.Entity();
        player.setPosition(90, 60);
        var anchor = camera.follow(player);

        camera.kick(Math.PI, 6);
        assertEquals(player.getPosition(), anchor.getPosition(),
                "firing should not jump the camera directly to peak displacement");
        camera.advance(1.0 / 240);
        double firstStep = anchor.distance(player);
        assertTrue(firstStep > 0 && firstStep < 1,
                "the first high-refresh frame should have a small, continuous displacement");
        camera.advance(1.0 / 30);
        assertTrue(anchor.distance(player) < 4,
                "gunfire recoil should remain softer than the old full-strength snap");
        camera.advance(.4);
        assertEquals(player.getPosition(), anchor.getPosition());
    }

    @Test void repeatedGunfireAddsSoftImpulsesWithoutSnappingTheCamera() {
        var camera = new CameraRecoil();
        var player = new com.almasb.fxgl.entity.Entity();
        var anchor = camera.follow(player);

        camera.kick(0, 6);
        for (int i = 0; i < 6; i++) {
            camera.advance(1.0 / 60);
            camera.kick(0, 2.5);
        }
        assertTrue(anchor.distance(player) < 5,
                "rapid fire should accumulate soft impulses without a viewport-sized snap");
        camera.advance(.5);
        assertEquals(player.getPosition(), anchor.getPosition());
    }

    @Test void landingShakeStacksWithGunfireAndRespectsTheSetting() {
        var camera=new CameraRecoil();
        var player=new com.almasb.fxgl.entity.Entity();
        var anchor=camera.follow(player);
        camera.slam(0);
        assertEquals(player.getPosition(),anchor.getPosition());
        camera.slam(1);
        assertEquals(14,anchor.getY(),1e-8);
        camera.kick(0,6);
        assertEquals(14,anchor.getY(),1e-8);
        assertEquals(0,anchor.getX(),1e-8);
        camera.advance(.05);
        assertTrue(anchor.getY()<0);
        camera.advance(.4);
        assertEquals(player.getPosition(),anchor.getPosition());
    }

    @Test void muzzleCorePrecedesExpandingLightAndGunRecoversOnBothSides() {
        var gun=new HeldWeapon();
        gun.setLighting(new SettingsStore(prefs).visuals());
        double pistolKick=0;
        for(boolean shotgun : List.of(false,true)) {
            var profile = shotgun ? WeaponState.Profile.SHOTGUN : WeaponState.Profile.PISTOL;
            gun.equip(new javafx.scene.image.WritableImage(shotgun?18:11,8),profile,1);
            for(int sign : List.of(-1,1)) {
                gun.pose(0,0,1,new Point2D(36+sign*100,37.5));
                Point2D rest=gun.muzzleInFrame();
                gun.showFlash(shotgun);
                double displacement=(rest.getX()-gun.muzzleInFrame().getX())*sign;
                assertTrue(displacement>0);
                if(shotgun) assertTrue(displacement>pistolKick); else pistolKick=displacement;
                var light=gun.spillLight();
                assertEquals(0,light.getOpacity());
                double firstScale=light.getScaleX();
                gun.recover(1./30);
                assertTrue(light.getOpacity()>0 && light.getScaleX()>firstScale);
                var plume=(javafx.scene.image.ImageView)gun.getChildren().getLast();
                var atlas=PixelFxLayer.strip("projectiles/muzzle-"+(shotgun?"shotgun":"pistol"));
                assertSame(atlas.frames()[1],plume.getViewport());
                var flashCenter=gun.localToParent(plume.getX()+atlas.originX()*.5,
                        plume.getY()+(atlas.originY()-26)*.5);
                assertEquals(gun.muzzleInFrame().getX(),flashCenter.getX(),.001);
                assertEquals(gun.muzzleInFrame().getY(),flashCenter.getY(),.001);
                assertEquals(gun.muzzleInFrame().getX(),light.getTranslateX()+light.getWidth()/2,.001);
                gun.recover(.30);
                assertFalse(light.isVisible());
                assertEquals(rest,gun.muzzleInFrame());
            }
        }
    }
    @Test void sniperRecoilRecoversWithoutTheWarmMuzzleLight() {
        var gun = new HeldWeapon();
        var sniper = WeaponState.Profile.SNIPER;
        gun.equip(new PixelArt().weapon(sniper), sniper, 1);
        gun.pose(0, 0, 1, new Point2D(140, 37.5));
        var rest = gun.muzzleInFrame();

        gun.recoilWithoutFlash();
        assertTrue(gun.muzzleInFrame().getX() < rest.getX());
        assertFalse(gun.getChildren().getLast().isVisible());
        assertFalse(gun.spillLight().isVisible());
        gun.recover(.04);
        assertFalse(gun.spillLight().isVisible());
        gun.recover(.10);
        assertEquals(rest, gun.muzzleInFrame());
    }

    @Test void persistedValuesClampAndControlActiveGlows() {
        var store=new SettingsStore(prefs);var settings=store.visuals();
        Group fixture=new Group();
        settings.lightFixture(fixture,"传送门",32,48);
        for(var ch:VisualOptions.Channel.values()) {
            settings.set(ch,-7);
            assertEquals(0,new SettingsStore(prefs).visuals().get(ch));
            settings.set(ch,9);
            assertEquals(1,new SettingsStore(prefs).visuals().get(ch));
        }
        settings.set(VisualOptions.Channel.LIGHT,.32);
        settings.set(VisualOptions.Channel.DEPTH_OF_FIELD,0);
        assertEquals(0,new SettingsStore(prefs).visuals().get(VisualOptions.Channel.DEPTH_OF_FIELD));
        assertFalse(TiltShiftDepthOfField.depthOfFieldActive(true,
                new SettingsStore(prefs).visuals().get(VisualOptions.Channel.DEPTH_OF_FIELD)));
        assertEquals(.32,fixture.getChildren().getFirst().getOpacity());
        assertFalse(fixture.getChildren().getFirst().isFocusTraversable());
        settings.set(VisualOptions.Channel.FLASH,0);
        HeldWeapon gun=new HeldWeapon();gun.flashOpacityProperty().bind(settings.flashProperty());
        assertEquals(0,gun.flashOpacityProperty().get());
    }

    @Test void smgGripStaysAtThePalmWhenAimingAndFiringOnEitherSide() {
        var profile = WeaponState.Profile.SMG;
        var image = new javafx.scene.image.Image(getClass().getResourceAsStream("/art/gun/6_1.png"));
        var gun = new HeldWeapon();
        double scale = 1.2;
        gun.equip(image, profile, scale);
        var sprite = (javafx.scene.image.ImageView) gun.getChildren().getFirst();
        double spriteScale = sprite.getFitWidth() / image.getWidth();
        assertEquals(scale * .65, spriteScale, 1e-9);
        assertEquals(image.getHeight() * spriteScale, sprite.getFitHeight(), 1e-9);
        double gripX = sprite.getX() + 9.5 * spriteScale;
        double gripY = sprite.getY() + 10.5 * spriteScale;
        for (int direction : List.of(-1, 1)) {
            gun.pose(0, 0, 1.5, new Point2D(54.75 + 100 * direction, 56.25));
            var palm = gun.localToParent(Point2D.ZERO);
            var restMuzzle = gun.muzzleInFrame();
            assertEquals(palm, gun.localToParent(sprite.localToParent(gripX, gripY)));
            assertTrue((restMuzzle.getX() - palm.getX()) * direction > 0);

            gun.showFlash(false);
            var firingGrip = gun.localToParent(sprite.localToParent(gripX, gripY));
            assertTrue(firingGrip.distance(palm) < 1);
            gun.recover(.20);
            assertEquals(restMuzzle, gun.muzzleInFrame());
        }
    }
    @Test void lowAndHighSettingsChangeDecorAndShakeButNotHitOrProjectileCount() {
        var settings=new SettingsStore(prefs).visuals();
        var counts=new int[2];
        for(int mode=0; mode<2; mode++) {
            for(var ch:VisualOptions.Channel.values()) settings.set(ch,mode);
            var shots=new ShotField(List.of(),new Random(93));
            double[] shake={0},damage={0};
            shots.visuals(settings,(angle,strength)->shake[0]=strength);
            shots.trackPrecise(new Object(),()->new SolidBounds(30,-100,3,200),n->damage[0]+=n);
            shots.fire(WeaponState.Profile.SHOTGUN,false,Point2D.ZERO,Point2D.ZERO,0,null);
            assertEquals(5,shots.layer.getChildren().size());
            shots.update(.08,null);
            assertEquals(12,damage[0]); // Five pellets, one critical.
            assertEquals(mode==0?0:6,shake[0]);
            counts[mode]=shots.layer.getChildren().size();
        }
        assertTrue(counts[1]>counts[0]);
    }
}
