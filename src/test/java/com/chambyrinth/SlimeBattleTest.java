package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.SnapshotParameters;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class SlimeBattleTest {
    @BeforeAll static void startJavaFx() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
    }

    private static <T> T onFx(java.util.concurrent.Callable<T> action) throws Exception {
        var task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(10, TimeUnit.SECONDS);
    }

    private static SlimeEncounter model(SlimeBattle battle) throws Exception {
        Field field=SlimeBattle.class.getDeclaredField("model");
        field.setAccessible(true);
        return (SlimeEncounter)field.get(battle);
    }

    private static List<?> finalCrystals(SlimeBattle battle) throws Exception {
        Field field=SlimeBattle.class.getDeclaredField("finalCrystals");
        field.setAccessible(true);
        return (List<?>)field.get(battle);
    }

    private static SlimeEncounter activateFinalArena(SlimeBattle battle,int survivorIndex) throws Exception {
        assertTrue(battle.activate());
        var model=model(battle);
        for(var body:model.bodies) body.retired=body.index!=survivorIndex;
        model.alive=1;
        model.formation=SlimeEncounter.Formation.GIANT;
        model.settling=0;
        battle.update(1./60,new Point2D(0,150));
        return model;
    }

    private static final class World implements GrassBattle.World {
        public Entity place(Node node,Point2D at,int depth) {
            Entity entity=new Entity();
            entity.setPosition(at);
            return entity;
        }
        public void remove(Entity entity) { }
        public void hurt(int damage) { fail("waiting boss must not hurt the player"); }
        public ReflectShield reflector() { return new ReflectShield(); }
        public void hazard(FloorHazard.Type type) { }
        public void reward(int coins,int energy) { }
        public void cleared(int roomId, Point2D chest) { }
    }

    @Test void bossWaitsVisibleAndHarmlessUntilTheSameBodiesAreActivated() throws Exception {
        onFx(() -> {
            var shots=new ShotField(List.of());
            var battle=new SlimeBattle(new Point2D(900,900),shots,new World(),()->{});
            var model=model(battle);
            assertFalse(battle.active());
            assertEquals(3,model.bodies.size());
            assertEquals(SlimeEncounter.Formation.STACK,model.formation);
            assertTrue(model.bodies.stream().allMatch(body->body.stacked));
            assertNotEquals(model.bodies.get(0).feet,model.bodies.get(1).feet);
            assertNotEquals(model.bodies.get(1).feet,model.bodies.get(2).feet);
            var before=model.bodies.stream().map(body->body.feet).toList();
            battle.update(8,new Point2D(900,1000));
            assertEquals(SlimeEncounter.Move.NONE,model.move);
            assertTrue(model.bolts.isEmpty());
            assertEquals(900,model.total());
            assertEquals(before,model.bodies.stream().map(body->body.feet).toList());

            Object body=model.bodies.getFirst();
            shots.damageOwner(body,1);
            assertEquals(900,model.total(),"waiting boss should not accept damage");
            assertTrue(battle.activate());
            assertFalse(battle.activate(),"activation must be one-shot");
            assertTrue(battle.active());
            shots.damageOwner(body,1);
            assertEquals(899,model.total(),"activation should arm the existing target bodies");
            battle.dispose();
            return null;
        });
    }

    @Test void attackAnimationUsesItsFullLoopForUnequalSpriteSheetLengths() {
        for(int columns:new int[]{9,10,11}) {
            assertEquals(0,SlimeBattle.attackFrame(columns,0));
            assertEquals(columns-1,SlimeBattle.attackFrame(columns,(columns-1)/12.0));
            assertEquals(0,SlimeBattle.attackFrame(columns,columns/12.0));
        }
    }

    @Test void sharedDamageChipCrossesTheFrameInFrontAndTheEdgeFlashesOnce() throws Exception {
        onFx(() -> {
            var shots = new ShotField(List.of());
            var battle = new SlimeBattle(Point2D.ZERO, shots, new World(), () -> {});
            var hud = (SlimeBossHud) battle.hud("System");
            var canvas = (Canvas) hud.getChildren().getFirst();
            var params = new SnapshotParameters();
            params.setFill(Color.TRANSPARENT);
            var player = new Point2D(0, 160);
            try {
                battle.activate();
                var model = model(battle);
                var body = model.bodies.getFirst();
                var volley = new VolleyBudget(ShotSpec.plain(WeaponState.Profile.SHOTGUN), 200);
                model.damage(body, 120, volley);
                battle.update(.03, player);
                model.damage(body, 80, volley);
                battle.update(.03, player);

                // 700 HP ends at x=494. The white chip starts there and covers the full lost span.
                var impact = canvas.snapshot(params, null).getPixelReader();
                assertEquals(0xfffff6f8, impact.getArgb(493, 32), "edge flash sits above the top rail");
                assertEquals(0xfffff8e8, impact.getArgb(575, 40), "the earlier hit has not begun falling");
                int rail = impact.getArgb(530, 56);

                battle.update(SlimeMeterMotion.HOLD + .25, player);
                var falling = canvas.snapshot(params, null).getPixelReader();
                assertNotEquals(0xfffff6f8, falling.getArgb(493, 32), "edge goes dark at the end of the burst");
                assertNotEquals(rail, falling.getArgb(530, 56), "the falling chip covers the bottom rail");
                assertEquals(falling.getArgb(530, 56), falling.getArgb(575, 56),
                        "both hits fall by the same distance in one span");
            } finally {
                battle.dispose();
            }
            return null;
        });
    }

    @Test void developerOneHitKillBypassesSweepImmunity() throws Exception {
        onFx(() -> {
            var shots=new ShotField(List.of());
            var battle=new SlimeBattle(Point2D.ZERO,shots,new World(),()->{});
            try {
                battle.activate();
                var model=model(battle);
                var body=model.bodies.getFirst();
                model.attacker=body;
                model.move=SlimeEncounter.Move.SWEEP;
                model.shield=12;

                shots.damageOwner(body,50);
                assertEquals(12,model.shield);
                assertEquals(SlimeEncounter.MAX_TOTAL_HEALTH,model.total());

                shots.setOneHitKill(true);
                shots.damageOwner(body,50);
                assertEquals(0,model.shield);
                assertEquals(0,model.total());
            } finally {
                battle.dispose();
            }
            return null;
        });
    }

    @Test void poisonArenaCrystalsAreShootableDealBossDamageAndAreRemovedAtVictory() throws Exception {
        onFx(() -> {
            var shots=new ShotField(List.of());
            var battle=new SlimeBattle(Point2D.ZERO,shots,new World(),()->{});
            try {
                var model=activateFinalArena(battle,1);
                var crystals=finalCrystals(battle);
                assertEquals(3,crystals.size());
                double before=model.total();
                shots.damageOwner(crystals.getFirst(),12);
                assertEquals(before-90,model.total());

                Object remainingCrystal=crystals.get(1);
                battle.completeRoom(Point2D.ZERO);
                assertTrue(battle.finished());
                assertEquals(1,battle.dashDistanceMultiplier(Point2D.ZERO));
                shots.damageOwner(remainingCrystal,12);
                assertEquals(0,model.total(),"the victory transition must unregister arena targets");
            } finally {
                battle.dispose();
            }
            return null;
        });
    }

    @Test void iceArenaAddsInertiaAndExtendsDashOnlyInsideTheArena() throws Exception {
        onFx(() -> {
            var battle=new SlimeBattle(Point2D.ZERO,new ShotField(List.of()),new World(),()->{});
            try {
                activateFinalArena(battle,0);
                var player=Point2D.ZERO;
                assertEquals(1.30,battle.dashDistanceMultiplier(player),1e-9);
                var pushed=battle.adjustWalkingTravel(player,new Point2D(10,0),.1);
                assertTrue(pushed.getX()>10,"ice should carry a moving player slightly farther");
                var coast=battle.adjustWalkingTravel(player,Point2D.ZERO,.1);
                assertTrue(coast.getX()>0,"ice should preserve a little momentum after input release");
                assertEquals(1,battle.dashDistanceMultiplier(new Point2D(SlimeEncounter.EDGE+20,0)));
            } finally {
                battle.dispose();
            }
            return null;
        });
    }
}
