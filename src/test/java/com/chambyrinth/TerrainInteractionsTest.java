package com.chambyrinth;

import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import com.chambyrinth.map.DoorSide;
import javafx.geometry.Point2D;
import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TerrainInteractionsTest {
    @BeforeAll static void startFx() {
        try { Platform.startup(()->{}); } catch (IllegalStateException alreadyStarted) { }
    }

    @Test void seedBoltCanBeDeflectedAwayFromPlayerOnlyOnce() {
        var bolt=new SeedBolt(Point2D.ZERO,new Point2D(1,0),Math.PI,2);
        bolt.reflect(new Point2D(-1,0));
        assertTrue(bolt.reflected);
        assertEquals(Math.PI,Math.abs(bolt.angle),1e-9);
        assertEquals(1.2,bolt.life,1e-9);
        assertEquals(0,bolt.homing,1e-9);
        Point2D step=bolt.step(.1,Point2D.ZERO,false);
        assertTrue(step.getX()<0,"the deflected bolt travels away from the player");
    }

    @Test void ferrySweepChecksTheFullMovementPath() {
        var sweep=new MeadowFerry.Sweep(new Point2D(0,0),new Point2D(20,0));
        assertTrue(sweep.hits(new Point2D(10,MeadowFerry.RAM_RADIUS),MeadowFerry.RAM_RADIUS));
        assertFalse(sweep.hits(new Point2D(10,MeadowFerry.RAM_RADIUS+1),MeadowFerry.RAM_RADIUS));
    }

    @Test void enemyRecoilIntoSolidWallEmitsOneImpactEvent() {
        var template=new RoomTemplate("test",RoomShape.RECTANGLE,20,16,List.of(),
                new RoomTemplate.Point(0,0),List.of());
        var room=new RoomNode(0,RoomKind.COMBAT,0,0,template,new java.util.EnumMap<DoorSide,Integer>(DoorSide.class));
        var grid=new ArenaGrid(room,List.of(new SolidBounds(8,-20,20,40)));
        var enemy=new GrassEnemy(EnemyKind.GUARD,false,Point2D.ZERO);
        enemy.wake(new Point2D(80,0),1);
        enemy.pushFromHit(new Point2D(1,0),false);
        enemy.update(.05,grid,new Point2D(80,0),Point2D.ZERO,List.of());
        assertTrue(enemy.consumeWallImpact());
        assertFalse(enemy.consumeWallImpact(),"one wall contact should emit one event");
    }

    @Test void aProjectileCanIgniteAndRemoveATemporaryFlourSurface() {
        var shots=new ShotField(List.of());
        var flour=new SolidBounds(-50,-50,100,100);
        int[] ignitions={0};
        shots.onTransientShotSurface(flour,()->ignitions[0]++);
        shots.trackPrecise(new Object(),()->new SolidBounds(80,-8,16,16),damage->{});
        shots.fire(ShotSpec.plain(WeaponState.Profile.PISTOL),false,
                new Point2D(-120,0),new Point2D(-120,0),0,null);
        shots.update(.5,null);
        assertEquals(1,ignitions[0]);
        shots.forgetTransientShotSurface(flour);
        assertDoesNotThrow(()->shots.fire(ShotSpec.plain(WeaponState.Profile.PISTOL),false,
                new Point2D(-120,0),new Point2D(-120,0),0,null));
    }
}
