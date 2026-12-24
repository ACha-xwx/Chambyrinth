package com.chambyrinth;

import com.chambyrinth.map.*;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ImpactFeedbackTest {
    @BeforeAll static void init() {
        try { Platform.startup(()->{}); } catch (IllegalStateException alreadyRunning) { }
    }

    @Test void realPelletPropagatesCriticalAndDirectionAndPrintsActualDamage() throws Exception {
        var test = new FutureTask<Void>(() -> {
            for (boolean critical : List.of(false,true)) {
                var field = new ShotField(List.of(), new Random() {
                    @Override public double nextDouble() { return critical ? 0 : .99; }
                });
                var origin = new Point2D(0,-40);
                int[] hits={0};
                field.trackHit(this,()->new SolidBounds(15,-50,12,20),(amount,direction,crit)->{
                    hits[0]++;
                    assertEquals(critical ? 10 : 5,amount);
                    assertEquals(critical,crit);
                    assertEquals(new Point2D(1,0),direction);
                    return .75;
                });
                field.fire(WeaponState.Profile.PISTOL,true,origin,origin,0,null);
                field.update(.08,null);
                assertEquals(1,hits[0]);
                Canvas number = field.layer.getChildren().stream().filter(Canvas.class::isInstance)
                        .map(Canvas.class::cast).findFirst().orElseThrow();
                assertEquals(17,number.getWidth()); // four glyphs for "0.75"
                assertTrue(number.getTranslateY() < -50);
                var pixels=number.snapshot(null,null).getPixelReader();
                assertEquals(critical ? Color.web("#ff625a") : Color.WHITE,pixels.getColor(1,1));
                var effect=field.layer.getChildren().stream().filter(ImageView.class::isInstance)
                        .map(ImageView.class::cast).findFirst().orElseThrow();
                var strip=PixelFxLayer.strip(critical?"impacts/crit-hit":"impacts/hit-spark");
                assertSame(strip.image(),effect.getImage());
                assertEquals(critical?216:136,effect.getViewport().getWidth());
                assertEquals(critical?136:80,effect.getViewport().getHeight());
                assertFalse(effect.isSmooth());
                field.update(1,null);
                assertTrue(field.layer.getChildren().isEmpty());
            }
            return null;
        });
        Platform.runLater(test);
        test.get(10,TimeUnit.SECONDS);
    }

    @Test void enemyHitFlashTurnsSpriteWhiteAndCanBeCleared() throws Exception {
        var test = new FutureTask<Void>(() -> {
            var image=new WritableImage(2,2);
            image.getPixelWriter().setColor(0,0,Color.web("#32658a"));
            var sprite=new ImageView(image);
            var art=new EnemyArt();
            art.hitFlash(sprite,0);
            var normal=sprite.snapshot(null,null).getPixelReader().getColor(0,0);
            assertEquals(Color.web("#32658a"),normal);
            art.clearHitFlash(sprite);
            art.hitFlash(sprite,1);
            var pixel=sprite.snapshot(null,null).getPixelReader().getColor(0,0);
            assertTrue(pixel.getRed()>.99 && pixel.getGreen()>.99 && pixel.getBlue()>.99,
                    "the hit flash should wash the enemy sprite to white");
            art.clearHitFlash(sprite);
            assertNull(sprite.getEffect());
            return null;
        });
        Platform.runLater(test);
        test.get(10,TimeUnit.SECONDS);
    }

    @Test void numbersRiseFadeRecycleAndCapConcurrentPelletHits() {
        var layer=new Group();
        var numbers=new DamageNumbers(layer);
        numbers.emit(Point2D.ZERO,0,false);
        assertTrue(layer.getChildren().isEmpty());
        for(int i=0;i<240;i++) numbers.emit(Point2D.ZERO,1,false);
        assertEquals(96,layer.getChildren().size());
        var nodes=new HashSet<>(layer.getChildren());
        var first=layer.getChildren().getFirst();
        double initialY=first.getTranslateY();
        numbers.update(.12);
        assertTrue(first.getTranslateY()<initialY);
        double beforeDrop=first.getTranslateY();
        numbers.update(.38);
        assertTrue(first.getTranslateY()>beforeDrop,
                "damage number should complete its arc and fall promptly");
        numbers.update(.05);
        assertTrue(first.getOpacity()<1 && first.getOpacity()>0);
        numbers.update(.3);
        assertTrue(layer.getChildren().isEmpty());
        numbers.emit(Point2D.ZERO,1,true);
        assertTrue(nodes.contains(layer.getChildren().getFirst()));
        assertEquals("4",DamageNumbers.format(4));
        assertEquals("1.5",DamageNumbers.format(1.50000001));
        assertEquals("0.72",DamageNumbers.format(.71999));
    }

    @Test void trapKillRewardUsesGoldPlusTwoFloatText() throws Exception {
        var test=new FutureTask<Void>(() -> {
            var layer=new Group();
            var numbers=new DamageNumbers(layer);
            numbers.emitCoinReward(Point2D.ZERO,2);
            assertEquals(1,layer.getChildren().size());
            var reward=(Canvas)layer.getChildren().getFirst();
            assertEquals(9,reward.getWidth());
            assertEquals(Color.web("#ffd467"),reward.snapshot(null,null).getPixelReader().getColor(2,3));
            numbers.emitCoinReward(Point2D.ZERO,0);
            assertEquals(1,layer.getChildren().size());
            return null;
        });
        Platform.runLater(test);
        test.get(10,TimeUnit.SECONDS);
    }

    @Test void ownerDamageCarriesOnlyTheMostRecentDamageSource() throws Exception {
        var test=new FutureTask<Void>(() -> {
            var field=new ShotField(List.of());
            var owner=new Object();
            field.trackHit(owner,()->new SolidBounds(-8,-8,16,16),(amount,direction,critical)->amount);
            field.damageOwner(owner,1,ShotField.DamageSource.TRAP);
            assertEquals(ShotField.DamageSource.TRAP,field.damageSource(owner));
            field.damageOwner(owner,1);
            assertEquals(ShotField.DamageSource.OTHER,field.damageSource(owner));
            return null;
        });
        Platform.runLater(test);
        test.get(10,TimeUnit.SECONDS);
    }

    @Test void playerDamageUsesSignedNumbersAndSeparatesShieldAndHealth() throws Exception {
        var test=new FutureTask<Void>(() -> {
            var shots=new ShotField(List.of());
            shots.showPlayerDamage(Point2D.ZERO,0,0);
            assertTrue(shots.layer.getChildren().isEmpty());
            shots.showPlayerDamage(Point2D.ZERO,2,0);
            shots.showPlayerDamage(Point2D.ZERO,1,2);
            Canvas shield=(Canvas)shots.layer.getChildren().getFirst();
            Canvas health=(Canvas)shots.layer.getChildren().getLast();
            assertEquals("player-damage",shield.getId());
            assertEquals(9,shield.getWidth());
            assertEquals(9,health.getWidth());
            assertEquals(Color.web("#8be7ff"),shield.snapshot(null,null).getPixelReader().getColor(1,3));
            assertEquals(Color.web("#ff9a77"),health.snapshot(null,null).getPixelReader().getColor(1,3));
            return null;
        });
        Platform.runLater(test);
        test.get(10,TimeUnit.SECONDS);
    }

    @Test void corpseSporeActivatesOnceAndExpiresWhileFixedTrapsKeepCycling() throws Exception {
        var test=new FutureTask<Void>(() -> {
            var spore=new FloorHazard(FloorHazard.Type.SPORE,Point2D.ZERO,false);
            assertFalse(spore.update(.5,Point2D.ZERO));
            assertTrue(spore.update(.5,Point2D.ZERO));
            assertFalse(spore.update(.5,Point2D.ZERO));
            assertFalse(spore.expired());
            assertFalse(spore.update(.5,Point2D.ZERO));
            assertTrue(spore.expired());
            assertFalse(spore.update(4,Point2D.ZERO));

            var trap=new FloorHazard(FloorHazard.Type.FIRE,Point2D.ZERO);
            assertTrue(trap.update(2.4,Point2D.ZERO));
            assertFalse(trap.update(.6,Point2D.ZERO));
            assertFalse(trap.expired());
            assertTrue(trap.update(2.7,Point2D.ZERO));
            return null;
        });
        Platform.runLater(test);
        test.get(10,TimeUnit.SECONDS);
    }

    @Test void allSixEnemiesHaveVisibleGrayFinalFramesInEveryDirection() {
        var art=new EnemyArt();
        for(var kind:EnemyKind.values()) for(Point2D direction:List.of(
                new Point2D(1,0),new Point2D(-1,0),new Point2D(0,1),new Point2D(0,-1))) {
            var mob=new GrassEnemy(kind,false,Point2D.ZERO);
            var sprite=new ImageView();
            mob.facing=direction;
            assertFalse(art.death(sprite,mob,0));
            assertTrue(art.death(sprite,mob,2));
            assertNotNull(sprite.getEffect());
            var image=sprite.getImage();
            var frame=sprite.getViewport();
            assertEquals(image.getWidth()-64,frame.getMinX());
            int opaque=0;
            for(int y=0;y<64;y++) for(int x=0;x<64;x++)
                if((image.getPixelReader().getArgb(x+(int)frame.getMinX(),y+(int)frame.getMinY())>>>24)>180)
                    opaque++;
            assertTrue(opaque>30,kind+" direction="+direction);
        }
    }

    @Test void criticalImpulseMovesEnemyAlongImpactWithoutPushingThroughCover() {
        var room=new RoomNode(0,RoomKind.COMBAT,0,0,new RoomTemplate("cover",RoomShape.RECTANGLE,
                32,24,List.of(),new RoomTemplate.Point(0,0),List.of()),new EnumMap<>(DoorSide.class));
        var arena=new ArenaGrid(room,List.of(new SolidBounds(10,-32,12,64)));
        var mob=new GrassEnemy(EnemyKind.SCOUT,false,Point2D.ZERO);
        mob.arrival=5;
        mob.pushFromHit(new Point2D(1,0),true);
        for(int i=0;i<45;i++) mob.update(1./60,arena,Point2D.ZERO,Point2D.ZERO,List.of());
        assertTrue(mob.feet.getX()>0 && mob.feet.getX()<=3);
        assertEquals(0,mob.feet.getY());
        assertTrue(arena.walkable(mob.feet));
    }

    @Test void coinDropHasGroundPivotPlaysMultipleFramesAndExpires() {
        var shots=new ShotField(List.of());
        shots.coinDrop(new Point2D(12,40));
        var icon=(ImageView)shots.layer.getChildren().getFirst();
        var strip=PixelFxLayer.strip("spawn/coin-drop");
        assertEquals(160,icon.getViewport().getWidth());
        assertEquals(88,icon.getViewport().getHeight());
        assertEquals(-39,icon.getY());
        shots.update(.1,null);
        assertEquals(strip.frames()[3],icon.getViewport());
        shots.update(3.1,null);
        assertTrue(shots.layer.getChildren().isEmpty());
    }
}
