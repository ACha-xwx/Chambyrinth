package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static com.chambyrinth.MillEncounter.*;
import static org.junit.jupiter.api.Assertions.*;

class MillEncounterTest {
    private static final Point2D BANK = new Point2D(0,110);

    @Test void attackLocksBeforeImpactAndCanBeInterruptedOnlyByTheLitAxle() {
        var mill = new MillEncounter();
        assertFalse(mill.stop(0));
        mill.advance(.9,BANK);
        var locked = mill.aim;
        mill.advance(.36,BANK.multiply(-1));
        assertEquals(locked,mill.aim);
        assertEquals(5,mill.kernels.size());
        mill.advance(.5,BANK);
        mill.advance(1,BANK);
        assertEquals(List.of(BANK),mill.marks);
        mill.advance(.5,Point2D.ZERO);
        assertEquals(List.of(BANK),mill.marks);
        assertFalse(mill.stop(1));
        assertTrue(mill.stop(0));
        assertTrue(mill.marks.isEmpty() && mill.kernels.isEmpty());
        assertEquals(20,mill.damage(10));
        mill.advance(2.4,BANK);
        assertEquals(1,mill.brake);
        assertEquals(10,mill.damage(10));
        assertEquals(Step.WIND_UP,mill.step);
    }

    @Test void halfHealthAddsThirdBurstAndSideStrikesButDoesNotRequireBrakes() {
        var mill = new MillEncounter();
        mill.damage(MAX_HP / 2);
        for (int i=0; i<3; i++) mill.advance(mill.remaining,BANK);
        assertEquals(21,mill.kernels.size());
        mill.advance(mill.remaining,BANK);
        assertEquals(3,mill.marks.size());
        mill.advance(mill.remaining,BANK);
        assertEquals(Step.IMPACT,mill.step);
        assertEquals(MAX_HP/2,mill.damage(1_000_000));
        mill.advance(60,BANK);
        assertEquals(Step.CLEARED,mill.step);
        assertTrue(mill.marks.isEmpty() && mill.kernels.isEmpty());
    }

    @BeforeAll static void startJavaFx() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
    }
    private static final class World implements GrassBattle.World {
        final ReflectShield shield = new ReflectShield();
        int removed, wins, impacts, damage, parries;
        public Entity place(Node node,Point2D at,int depth) { return new Entity(); }
        public void remove(Entity e) { removed++; }
        public void hurt(int amount) { damage+=amount; }
        public void slamImpact() { impacts++; }
        public void reflected(Point2D at,ReflectShield.ContactResult result) { parries++; }
        public ReflectShield reflector() { return shield; }
        public void hazard(FloorHazard.Type type) { }
        public void reward(int coins,int energy) { }
        public void cleared(int roomId, Point2D at) { wins++; }
    }
    private static void onFx(Runnable action) throws Exception {
        var task = new FutureTask<>(action,null);
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test void liveShotInterruptsSlamAndVictoryCleansUpOnce() throws Exception {
        onFx(() -> {
            var world = new World();
            var shots = new ShotField(List.of());
            var fight = new MillBattle(Point2D.ZERO,shots,world,() -> world.cleared(0, Point2D.ZERO));
            Node hud = fight.hud("System");
            fight.update(9,BANK);
            fight.completeRoom(BANK);
            assertFalse(hud.isVisible());
            assertFalse(fight.finished());
            assertTrue(fight.activate());
            assertFalse(fight.activate());
            for (int i=0;i<174;i++) fight.update(1./60,BANK);
            var from = BRAKES.getFirst().add(0,60);
            shots.fire(WeaponState.Profile.PISTOL,false,from,from,-Math.PI/2,null);
            for (int i=0;i<90;i++) { shots.update(1./60,null); fight.update(1./60,BANK); }
            assertEquals(0,world.impacts);
            assertTrue(hud.isVisible());
            shots.setOneHitKill(true);
            shots.fire(WeaponState.Profile.PISTOL,false,BANK,BANK,-Math.PI/2,null);
            for (int i=0;i<60;i++) { shots.update(1./60,null); fight.update(1./60,BANK); }
            fight.dispose();
            fight.completeRoom(BANK);
            assertFalse(hud.isVisible());
            assertTrue(fight.finished());
            assertEquals(1,world.wins);
            assertEquals(3,world.removed);
        });
    }

    @Test void shieldReflectsAndUninterruptedSlamOnlyLandsOnce() throws Exception {
        onFx(() -> {
            var world = new World();
            var battle = new MillBattle(Point2D.ZERO,new ShotField(List.of()),world,() -> fail("early victory"));
            battle.hud("System");
            battle.activate();
            for (int i=0;i<106;i++) battle.update(1./60,BANK);
            assertTrue(world.shield.start(new Point2D(0,-1),false));
            for (int i=0;i<129;i++) { battle.update(1./60,BANK); world.shield.advance(1./60); }
            assertTrue(world.parries>0);
            int before = world.damage;
            for (int i=0;i<30;i++) battle.update(1./60,BANK);
            assertEquals(1,world.impacts);
            assertEquals(before+2,world.damage);
            battle.dispose();
        });
    }
}
