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
        var locked = mill.aim();
        mill.advance(.36,BANK.multiply(-1));
        assertEquals(locked,mill.aim());
        assertEquals(Step.VOLLEY, mill.step());
        assertEquals(6,mill.kernels().size());
        assertEquals(1, mill.kernels().stream().filter(Kernel::heavy).count());
        assertEquals(locked.multiply(130), mill.kernels().getLast().velocity());
        for (var k : mill.kernels()) assertEquals(k.heavy() ? 130 : 155, k.velocity().magnitude(), 1e-8);
        mill.advance(.5,BANK);
        mill.advance(1,BANK);
        assertEquals(List.of(BANK),mill.marks());
        mill.advance(.5,Point2D.ZERO);
        assertEquals(List.of(BANK),mill.marks());
        assertFalse(mill.stop(1));
        assertTrue(mill.stop(0));
        assertTrue(mill.marks().isEmpty() && mill.kernels().isEmpty());
        assertEquals(20,mill.damage(10));
        mill.advance(2.4,BANK);
        assertEquals(1,mill.brake());
        assertEquals(10,mill.damage(10));
        assertEquals(Step.WIND_UP,mill.step());
    }

    @Test void bothLoopsClampBurstDamageAndEitherAxleInterruptsTheHalfHealthWindow() {
        for (var loop : CampaignLoop.values()) {
            double max = loop == CampaignLoop.FIRST ? 750 : 1000;
            assertEquals(max, loop.millBossHealth());
            for (int axle=0; axle<2; axle++) {
                var mill = new MillEncounter(loop.millBossHealth());
                assertEquals(max, mill.hp());
                mill.advance(1.25, BANK);
                assertFalse(mill.kernels().isEmpty());
                assertEquals(max/2, mill.damage(1_000_000));
                assertTrue(mill.kernels().isEmpty());
                assertTrue(mill.halfPhaseTriggered() && mill.dualBrake());
                assertEquals(Step.MARK, mill.step());
                assertEquals(1.45, mill.remaining());
                assertEquals(3, mill.marks().size());
                assertEquals(SACKS, mill.sacks());
                assertEquals(0, mill.damage(1_000_000));
                assertEquals(max/2, mill.hp());
                assertTrue(mill.stop(axle));
                assertEquals(Step.STALLED, mill.step());
                assertEquals(2.35, mill.remaining());
                assertEquals(20, mill.damage(10));
                assertEquals(max/2-20, mill.damage(1_000_000));
                assertEquals(Step.CLEARED, mill.step());
                assertTrue(mill.sacks().isEmpty());
            }
        }
    }

    @Test void ignoredGateReleasesOnImpactAndEnragedCycleRepeatsDualMark() {
        var mill = new MillEncounter();
        mill.damage(MAX_HP/2);
        mill.advance(1.45,BANK);
        assertEquals(Step.IMPACT,mill.step());
        assertEquals(1,mill.damage(1));
        mill.advance(.32,BANK);
        for (int i=0; i<3; i++) mill.advance(mill.remaining(),BANK);
        assertEquals(22,mill.kernels().size());
        for (int i=0; i<5; i++) mill.advance(mill.remaining(),BANK);
        assertEquals(Step.MARK,mill.step());
        assertTrue(mill.lit(0) && mill.lit(1));
        assertEquals(3,mill.marks().size());
        assertEquals(SACKS, mill.sacks());
        assertEquals(MAX_HP / 2 - 1, mill.damage(999));
    }

    @Test void openingTeachesCrushThenSurgeAndShockSweepOnceEach() {
        var mill = new MillEncounter();
        for (var step : List.of(Step.VOLLEY, Step.VOLLEY, Step.MARK, Step.IMPACT, Step.WIND_UP,
                Step.VOLLEY, Step.VOLLEY, Step.SURGE_WARN)) {
            mill.advance(mill.remaining(), BANK);
            assertEquals(step, mill.step());
        }
        assertEquals(.95,mill.duration());
        var side = new Point2D(90,110);
        mill.advance(.95,side);
        assertEquals(Step.SURGE,mill.step());
        assertEquals(-196,mill.crest());
        assertFalse(mill.waveHits(side, mill.duration()));
        assertTrue(mill.waveHits(BANK, mill.duration()));
        assertFalse(mill.waveHits(BANK, mill.duration()));
        mill.advance(mill.duration(),BANK);
        assertEquals(Step.SHOCK_WARN,mill.step());
        assertEquals(.85,mill.duration());
        mill.advance(.85,BANK);
        assertEquals(Step.SHOCKWAVE,mill.step());
        assertEquals(42,mill.shockRadius());
        assertFalse(mill.waveHits(BANK,.1));
        assertTrue(mill.waveHits(BANK,mill.duration()));
        assertFalse(mill.waveHits(BANK,mill.duration()));
        mill.advance(mill.duration(),BANK);
        assertEquals(Step.MARK,mill.step());
        assertFalse(mill.dualBrake());
    }

    @Test void optionalMusicSlotFallsBackWithoutOpeningAMediaPlayer() {
        var resource = GameMusic.class.getResource("/assets/music/mill-boss.mp3");
        assertEquals(resource == null ? GameMusic.SLIME_BOSS_TRACK : GameMusic.MILL_BOSS_TRACK,
                GameMusic.resolveBossTrack(GameMusic.MILL_BOSS_TRACK));
        assertEquals(GameMusic.SLIME_BOSS_TRACK, GameMusic.resolveBossTrack(null));
        assertEquals(GameMusic.SLIME_BOSS_TRACK, GameMusic.resolveBossTrack("unknown.mp3"));
        assertEquals("Meadow.mp3", GameMusic.resolveBossTrack("Meadow.mp3"));
    }

    @BeforeAll static void startJavaFx() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
    }
    private static final class World implements GrassBattle.World {
        final ReflectShield shield = new ReflectShield();
        int removed, wins, impacts, damage, parries;
        Point2D push;
        Object attacker;
        public void millSurge(Point2D displacement) { push = displacement; hurt(1); }
        public Entity place(Node node,Point2D at,int depth) { return new Entity(); }
        public void remove(Entity e) { removed++; }
        public void hurt(int amount) { damage+=amount; }
        public void slamImpact() { impacts++; }
        public void reflected(Point2D at,ReflectShield.ContactResult result) { parries++; attacker = result.attacker(); }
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

    @Test void activeSurgePushesOnceAndShockwaveDealsOneMoreHit() throws Exception {
        onFx(() -> {
            var world = new World();
            var fight = new MillBattle(Point2D.ZERO,new ShotField(List.of()),world,() -> fail("early victory"));
            fight.activate();
            for (int i=0; i<8; i++) fight.model.advance(fight.model.remaining(), BANK);
            fight.clearHostileShots();
            fight.update(.95,BANK);
            assertEquals(Step.SURGE, fight.model.step());
            assertEquals(0, world.damage);
            for (int i=0; i<110; i++) fight.update(.01,BANK);
            assertEquals(1,world.damage);
            assertEquals(new Point2D(0,22),world.push);
            fight.update(.85,BANK);
            assertEquals(Step.SHOCKWAVE,fight.model.step());
            for (int i=0; i<92; i++) fight.update(.01,BANK);
            assertEquals(2,world.damage);
            assertEquals(Step.MARK,fight.model.step());
            fight.dispose();
        });
    }

    @Test void devSkipBypassesGateAndDisposesOnlyThreeLayers() throws Exception {
        onFx(() -> {
            var world = new World();
            var fight = new MillBattle(Point2D.ZERO,new ShotField(List.of()),world,() -> world.wins++,CampaignLoop.SECOND);
            fight.activate();
            assertEquals(1000, fight.model.hp());
            fight.completeRoom(BANK);
            assertFalse(fight.model.halfPhaseTriggered());
            assertTrue(fight.finished());
            assertEquals(3, world.removed);
            assertEquals(1, world.wins);
        });
    }

    @Test void mirrorCountersOnlyOrdinaryKernelsAndRemovesEachOnce() throws Exception {
        onFx(() -> {
            var world = new World();
            var shots = new ShotField(List.of());
            var guns = new WeaponState();
            assertTrue(guns.install(WeaponMod.SHIELD_RESONANCE));
            guns.shieldFull(true);
            shots.mods.weapons = guns;
            var fight = new MillBattle(Point2D.ZERO, shots, world, () -> fail("early victory"));
            fight.activate();
            var start = BANK.add(28, -10);
            var velocity = new Point2D(-150, 0);
            fight.model.addKernel(new Kernel(start, velocity, true));
            fight.model.addKernel(new Kernel(start, velocity));
            fight.update(.16, BANK);
            assertTrue(fight.model.kernels().isEmpty());
            assertEquals(1, guns.mirrors());
            assertEquals(MAX_HP - 12, fight.model.hp());
            assertEquals(2, world.damage);
            assertEquals(0, world.parries);
            fight.dispose();
        });
    }

    @Test void heavyKernelRewardsNormalAndPerfectParriesAndHitsForTwoUnblocked() throws Exception {
        onFx(() -> {
            for (double age : new double[]{0, .08, -1}) {
                var world = new World();
                var fight = new MillBattle(Point2D.ZERO,new ShotField(List.of()),world,() -> fail("early victory"));
                fight.activate();
                if (age >= 0) {
                    assertTrue(world.shield.start(new Point2D(0,-1),false));
                    world.shield.advance(age);
                }
                fight.model.addKernel(new Kernel(new Point2D(0,72),new Point2D(0,130),true));
                fight.update(.15,BANK);
                assertTrue(fight.model.kernels().isEmpty());
                assertEquals(age < 0 ? 2 : 0, world.damage);
                assertEquals(age < 0 ? 0 : 1, world.parries);
                assertEquals(world.parries, world.impacts);
                if (age >= 0) assertSame(fight.model, world.attacker);
                assertEquals(age < 0 ? 0 : age == 0 ? 45 : 28, MAX_HP-fight.model.hp());
                fight.dispose();
            }
        });
    }

    @Test void flourStillInterceptsWhenShieldExpiresBeforeContact() throws Exception {
        onFx(() -> {
            var world = new World();
            var fight = new MillBattle(Point2D.ZERO, new ShotField(List.of()), world, () -> fail("early victory"));
            fight.activate();
            fight.model.damage(MAX_HP / 2);
            assertTrue(fight.model.burstSack(0));
            var feet = SACKS.getFirst().add(24, 10);
            var from = SACKS.getFirst().add(64, 0);
            var velocity = new Point2D(-155, 0);
            assertTrue(world.shield.start(new Point2D(1, 0), false));
            world.shield.advance(world.shield.holdRemaining() - .01);
            // The kernel crosses the shield at 14 px, flour at 20 px and the player at 30 px.
            double dt = .24;
            var delta = velocity.multiply(dt);
            double hit = world.shield.contact(from.subtract(feet.add(0,-10)), delta);
            assertTrue(hit * dt > world.shield.holdRemaining());
            assertTrue(hit < fight.model.dustContact(from, delta, dt));
            fight.model.addKernel(new Kernel(from, velocity));
            fight.update(dt, feet);
            assertTrue(fight.model.kernels().isEmpty());
            assertEquals(0, world.damage);
            assertEquals(0, world.parries);
            fight.dispose();
        });
    }

    @Test void liveSacksBlockKernelsAndEitherAxleCanBeShotImmediately() throws Exception {
        onFx(() -> {
            for (int index=0; index<2; index++) {
                var world = new World();
                var shots = new ShotField(List.of());
                var fight = new MillBattle(Point2D.ZERO,shots,world,() -> fail("early victory"));
                fight.activate();
                fight.update(.01,BANK);
                shots.damageOwner(fight.model,999);
                var bag = SACKS.get(index);
                var from = bag.add(0,60);
                shots.fire(WeaponState.Profile.PISTOL,false,from,from,-Math.PI/2,null);
                shots.update(.2,null);
                assertEquals(1,fight.model.sacks().size());
                assertEquals(4.5,fight.model.dust(index));
                fight.model.addKernel(new Kernel(bag.add(0,-50),new Point2D(0,155)));
                fight.update(.1,BANK);
                assertTrue(fight.model.kernels().isEmpty());
                from = BRAKES.get(index).add(0,60);
                shots.fire(WeaponState.Profile.PISTOL,false,from,from,-Math.PI/2,null);
                shots.update(.2,null);
                assertEquals(Step.STALLED, fight.model.step());
                assertEquals(20, fight.model.damage(10));
                fight.model.advance(4.5,BANK);
                assertEquals(0,fight.model.dust(index));
                fight.dispose();
                assertEquals(3, world.removed);
            }
        });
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
            int before = world.damage, impacts = world.impacts;
            for (int i=0;i<30;i++) battle.update(1./60,BANK);
            assertEquals(impacts+1,world.impacts);
            assertEquals(before+2,world.damage);
            battle.dispose();
        });
    }

    @Test void millBossHudMatchesSlimeBossDimensionsAndShowsPhaseAndSackBadge() throws Exception {
        onFx(() -> {
            var world = new World();
            var victories = new java.util.concurrent.atomic.AtomicInteger();
            var battle = new MillBattle(Point2D.ZERO, new ShotField(List.of()), world,
                    victories::incrementAndGet, CampaignLoop.SECOND);
            var hud = (javafx.scene.canvas.Canvas) battle.hud("System");
            assertEquals(SlimeBattle.HUD_WIDTH, hud.getWidth(), .01);
            assertEquals(SlimeBossHud.HUD_HEIGHT, hud.getHeight(), .01);
            assertTrue(hud.isMouseTransparent());
            battle.activate();
            var params = new javafx.scene.SnapshotParameters();
            params.setFill(javafx.scene.paint.Color.TRANSPARENT);
            // Full HP before half-phase: medallion opaque, hanging sack badge area remains transparent.
            var full = hud.snapshot(params, null).getPixelReader();
            assertTrue(full.getColor(44, 38).getOpacity() > .9);
            assertEquals(0, full.getColor(333, 80).getOpacity(), .01);

            // Half-phase enraged + live flour sacks: hanging badge appears and lag bar follows damage.
            battle.model.damage(battle.model.maxHp() / 2 + 10);
            battle.update(.01, BANK);
            assertFalse(battle.model.sacks().isEmpty());
            var enraged = hud.snapshot(params, null).getPixelReader();
            assertTrue(enraged.getColor(333, 80).getOpacity() > .9);

            // Stalled state switches HP fill to cyan.
            for (int i = 0; i < 4; i++) if (battle.model.lit(i)) { battle.model.stop(i); break; }
            battle.update(.01, BANK);
            assertEquals(Step.STALLED, battle.model.step());
            var stalled = hud.snapshot(params, null).getPixelReader();
            assertTrue(stalled.getColor(100, 44).getBlue() > .8, "expected cyan HP bar when stalled");

            // Lethal damage now clears the encounter and retires the HUD before the next frame.
            assertEquals(0, victories.get());
            battle.model.damage(battle.model.maxHp());
            assertEquals(0, battle.model.hp());
            assertTrue(battle.finished());
            battle.update(.01, BANK);
            battle.update(.01, BANK);
            assertEquals(1, victories.get());
            assertFalse(battle.active());
        });
    }

    @Test void invalidInputsAreIgnoredAndStateFieldsRemainPrivate() {
        var mill = new MillEncounter();
        assertEquals(0, mill.damage(-50));
        assertEquals(0, mill.damage(0));
        assertEquals(0, mill.damage(Double.NaN));
        assertEquals(0, mill.damage(Double.POSITIVE_INFINITY));
        assertEquals(MAX_HP, mill.hp());

        double beforeRemaining = mill.remaining();
        mill.advance(Double.NaN, BANK);
        mill.advance(-1, BANK);
        mill.advance(0, BANK);
        mill.advance(0.1, null);
        mill.advance(0.1, new Point2D(Double.NaN, 0));
        assertEquals(beforeRemaining, mill.remaining());
        assertEquals(Step.WIND_UP, mill.step());

        for (var field : MillEncounter.class.getDeclaredFields()) {
            if (!java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                assertTrue(java.lang.reflect.Modifier.isPrivate(field.getModifiers()),
                        "Mutable state field must be private: " + field.getName());
            }
        }
    }
}
