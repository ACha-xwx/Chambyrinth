package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Random;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ThornCannonTest {
    @BeforeAll static void startFx() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) {}
    }

    private static RoomNode openRoom() {
        return new RoomNode(0, RoomKind.COMBAT, 0, 0,
                new RoomTemplate("cannon-arena", RoomShape.RECTANGLE, 32, 24, List.of(),
                        new RoomTemplate.Point(0, 0), List.of()), new EnumMap<>(DoorSide.class));
    }

    private static final class RecordingWorld implements GrassBattle.World {
        final ReflectShield shield = new ReflectShield();
        final List<GameSound> sounds = new ArrayList<>();
        final List<ReflectShield.ContactResult> reflections = new ArrayList<>();
        int damageTaken;
        int slams;
        int absorbs;

        @Override public Entity place(Node node, Point2D at, int depth) {
            Entity e = new Entity();
            e.setPosition(at);
            e.getViewComponent().addChild(node);
            return e;
        }
        @Override public void remove(Entity e) {}
        @Override public void hurt(int damage) { damageTaken += damage; }
        @Override public void sound(GameSound cue) { sounds.add(cue); }
        @Override public void absorbed(Point2D at) { absorbs++; }
        @Override public void reflected(Point2D at, ReflectShield.ContactResult result) { reflections.add(result); }
        @Override public void slamImpact() { slams++; }
        @Override public ReflectShield reflector() { return shield; }
        @Override public void hazard(FloorHazard.Type type) {}
        @Override public void reward(int coins, int energy) {}
        @Override public void cleared(int roomId, Point2D chest) {}
    }

    @Test void thornCannonCharges070sGlintsAt014sLocksAimAndFiresStraight() {
        var grid = new ArenaGrid(openRoom(), List.of());
        var flower = new GrassEnemy(EnemyKind.THORN_CANNON, false, Point2D.ZERO);
        Point2D player = new Point2D(160, 0);
        flower.wake(player, 0);

        for (int i = 0; i < 60 && flower.action != GrassEnemy.Action.WINDUP; i++)
            flower.update(1. / 60, grid, player, Point2D.ZERO, List.of());
        assertEquals(GrassEnemy.Action.WINDUP, flower.action);
        assertTrue(flower.rangedAttack());
        assertEquals(.70, flower.attackWindup(true), 1e-9);
        assertFalse(flower.cannonGlintActive());

        // Tracks live player during early windup (< 0.48s), then locks aim before the 0.14s glint.
        Point2D shifted = new Point2D(0, 160);
        flower.update(.30, grid, shifted, Point2D.ZERO, List.of());
        assertEquals(0, flower.facing.getX(), 1e-3);
        assertEquals(1, flower.facing.getY(), 1e-3);
        assertFalse(flower.cannonGlintActive());

        // Advance past lock time (0.48s) and into the final 0.14s glint window (0.56s).
        flower.update(.27, grid, new Point2D(-160, 0), Point2D.ZERO, List.of());
        assertEquals(GrassEnemy.Action.WINDUP, flower.action);
        assertEquals(0, flower.facing.getX(), 1e-3, "aim stays locked during final dodge/parry window");
        assertEquals(1, flower.facing.getY(), 1e-3);
        assertTrue(flower.cannonGlintActive());
        assertTrue(flower.consumeCannonGlint());
        assertFalse(flower.consumeCannonGlint(), "glint chime fires only once per windup");

        // Completing the remaining windup fires the heavy orb.
        assertTrue(flower.update(.14, grid, new Point2D(-160, 0), Point2D.ZERO, List.of()));
        assertEquals(GrassEnemy.Action.RECOVER, flower.action);
        assertFalse(flower.cannonGlintActive());
    }

    @Test void perfectParryInstakillsThornCannonAndShockwavesNearbyMobs() throws Exception {
        var task = new FutureTask<Void>(() -> {
            var room = openRoom();
            var solids = new ArrayList<SolidBounds>();
            var shots = new ShotField(solids);
            var world = new RecordingWorld();
            var doors = new BattleDoors(solids, world, new WritableImage(48, 160));
            var battle = new GrassBattle(room, solids, shots, world, doors);

            Point2D player = new Point2D(150, 0);
            Point2D flowerSite = new Point2D(0, 0);
            // RED_BUD holds ground within 158px of the player, keeping exact shockwave distances stable.
            Point2D nearMobSite = new Point2D(10, 50);  // ~51px from flower (inside 72px small shockwave)
            Point2D farMobSite = new Point2D(-120, 0);  // 120px from flower (outside 72px small shockwave)

            battle.startTrainingFight(0, EnemyKind.THORN_CANNON, List.of(flowerSite), player, 12);
            battle.startTrainingFight(0, EnemyKind.RED_BUD, List.of(nearMobSite, farMobSite), player, 6);

            // Step until the Thorn Cannon launches its Heavy Core Orb.
            for (int i = 0; i < 120 && battle.cannonOrbCount() == 0; i++) {
                battle.update(1. / 60, player, 0);
            }
            assertEquals(1, battle.cannonOrbCount(), "Thorn Cannon should launch one Heavy Core Orb");
            assertEquals(CannonOrb.Stage.INITIAL, battle.firstCannonOrbStage());
            assertTrue(world.sounds.contains(GameSound.CANNON_GLINT), "0.14s glint chime should play before launch");

            // Raise shield when the orb is ~18px outside the shield arc (~0.05s travel -> 0.07s PERFECT parry!).
            boolean shieldRaised = false;
            boolean sawOverload = false;
            Point2D chest = player.add(0, -10);
            for (int i = 0; i < 120; i++) {
                Point2D orbPos = battle.firstCannonOrbPosition();
                if (!shieldRaised && orbPos != null && orbPos.distance(chest) <= ReflectShield.RADIUS + 18) {
                    assertTrue(world.shield.start(new Point2D(-1, 0), false));
                    shieldRaised = true;
                }
                world.shield.advance(1. / 60);
                battle.update(1. / 60, player, 0);
                if (battle.firstCannonOrbStage() == CannonOrb.Stage.OVERLOAD) sawOverload = true;
                if (sawOverload && battle.cannonOrbCount() == 0) break;
            }

            assertTrue(sawOverload, "perfect parry must immediately upgrade the orb to OVERLOAD");
            assertEquals(1, world.reflections.size());
            assertTrue(world.reflections.getFirst().perfect(), "shield raise timing should trigger PERFECT parry");
            assertEquals(1, battle.enemyFeet().size(),
                    "perfect parry must instakill the Thorn Cannon and kill the 6 HP mob inside the 72px shockwave, leaving only the far mob");
            assertTrue(world.sounds.contains(GameSound.EXPLOSION));
            assertTrue(world.slams >= 1);
            return null;
        });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test void normalParryStartsTennisRallyAndSecondPerfectParryDetonatesWithEnergyBeans() throws Exception {
        var task = new FutureTask<Void>(() -> {
            var room = openRoom();
            var solids = new ArrayList<SolidBounds>();
            var shots = new ShotField(solids);
            var world = new RecordingWorld();
            var doors = new BattleDoors(solids, world, new WritableImage(48, 160));
            var battle = new GrassBattle(room, solids, shots, world, doors);

            Point2D player = new Point2D(150, 0);
            Point2D flowerSite = new Point2D(0, 0);
            // Place a full-HP RED_BUD ~98px from flower (outside 72px small blast, inside 136px super blast)
            // and 157px from player so it holds ground during the tennis rally.
            Point2D wideSplashMob = new Point2D(25, 95);

            battle.startTrainingFight(0, EnemyKind.THORN_CANNON, List.of(flowerSite), player, 12);
            battle.startTrainingFight(0, EnemyKind.RED_BUD, List.of(wideSplashMob), player, 12);

            for (int i = 0; i < 120 && battle.cannonOrbCount() == 0; i++) {
                battle.update(1. / 60, player, 0);
            }
            assertEquals(CannonOrb.Stage.INITIAL, battle.firstCannonOrbStage());

            Point2D chest = player.add(0, -10);
            boolean firstShieldRaised = false;
            boolean secondShieldRaised = false;
            boolean sawNormalReturn = false;
            boolean sawSmashedBack = false;
            boolean sawSuperOverload = false;
            for (int i = 0; i < 240; i++) {
                Point2D orbPos = battle.firstCannonOrbPosition();
                // Rally #1: raise shield ~38px outside shield radius (~0.105s -> NORMAL parry window 0.07..0.15s).
                if (!firstShieldRaised && orbPos != null && battle.firstCannonOrbStage() == CannonOrb.Stage.INITIAL
                        && orbPos.distance(chest) <= ReflectShield.RADIUS + 38) {
                    assertTrue(world.shield.start(new Point2D(-1, 0), false));
                    firstShieldRaised = true;
                }
                if (sawNormalReturn && !sawSmashedBack && world.shield.raised()) {
                    world.shield.release();
                }
                // Rally #2: raise shield ~24px outside shield radius (~0.046s at 520 px/s -> 0.07s PERFECT parry!).
                if (sawSmashedBack && !secondShieldRaised && orbPos != null
                        && orbPos.distance(chest) <= ReflectShield.RADIUS + 24) {
                    assertTrue(world.shield.start(new Point2D(-1, 0), false));
                    secondShieldRaised = true;
                }
                world.shield.advance(1. / 60);
                battle.update(1. / 60, player, 0);

                var stage = battle.firstCannonOrbStage();
                if (stage == CannonOrb.Stage.PARRIED_NORMAL) sawNormalReturn = true;
                if (stage == CannonOrb.Stage.SMASHED_BACK) sawSmashedBack = true;
                if (stage == CannonOrb.Stage.OVERLOAD) sawSuperOverload = true;
                if (sawSuperOverload && battle.cannonOrbCount() == 0) break;
            }

            assertTrue(sawNormalReturn, "first normal parry should turn orb into PARRIED_NORMAL");
            assertTrue(sawSmashedBack, "Thorn Cannon should catch and smash the normal-parried orb back as red SMASHED_BACK");
            assertTrue(world.sounds.contains(GameSound.CANNON_RETURN), "tennis smash-back should play CANNON_RETURN");
            assertTrue(sawSuperOverload, "second PERFECT parry on the red orb should trigger OVERLOAD");
            var cannonParries = world.reflections.stream()
                    .filter(r -> r.attacker() instanceof GrassEnemy g && g.isThornCannon()).toList();
            assertEquals(2, cannonParries.size(), "two Thorn Cannon parries should be recorded");
            assertFalse(cannonParries.get(0).perfect(), "first parry should be a normal (non-perfect) parry");
            assertTrue(cannonParries.get(1).perfect(), "second parry finishing the red orb must be PERFECT");
            assertEquals(0, battle.enemyFeet().size(),
                    "second-parry super overload must instakill the Thorn Cannon and wipe the 12 HP mob inside the 136px blast");

            int totalDroppedEnergy = battle.pickups().stream().mapToInt(GrassBattle.Pickup::energy).sum();
            long energyPickups = battle.pickups().stream().filter(p -> p.energy() > 0).count();
            assertTrue(energyPickups >= CannonOrb.SUPER_ENERGY_DROPS,
                    "super overload must burst out multiple energy beans, got " + energyPickups);
            assertTrue(totalDroppedEnergy >= CannonOrb.SUPER_ENERGY_DROPS * CannonOrb.SUPER_ENERGY_PER_DROP,
                    "super overload must yield abundant energy beans, got " + totalDroppedEnergy);
            return null;
        });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test void cannonOrbStateSpeedsAndTwoBaseDamageHold() {
        var orb = new CannonOrb(Point2D.ZERO, new Point2D(1, 0), CannonOrb.BASE_DAMAGE);
        assertEquals(CannonOrb.INITIAL_SPEED, orb.speed());
        assertEquals(2, orb.playerDamage());
        assertTrue(orb.hostileToPlayer());
        assertTrue(orb.canReflect(false));
        assertTrue(orb.canReflect(true));

        orb.parry(false, new Point2D(-1, 0), new Point2D(-120, 0));
        assertEquals(CannonOrb.Stage.PARRIED_NORMAL, orb.stage);
        assertTrue(orb.speed() > CannonOrb.INITIAL_SPEED);
        assertTrue(orb.friendlyToPlayer());

        orb.catchForSmashBack(new Point2D(-120, 0), Point2D.ZERO);
        assertEquals(CannonOrb.Stage.SMASHED_BACK, orb.stage);
        assertTrue(orb.waitingAtFlower());
        assertTrue(orb.speed() > CannonOrb.PARRIED_NORMAL_SPEED);
        assertEquals(3, orb.playerDamage(), "red smashed-back orb escalates above the 2-damage baseline");
        assertFalse(orb.canReflect(false), "red smashed-back orb cannot be reflected by normal parry or block");
        assertTrue(orb.canReflect(true), "red smashed-back orb can only be reflected by PERFECT parry");
        assertFalse(orb.advanceReturnHold(.05, new Point2D(-120, 0), Point2D.ZERO));
        assertTrue(orb.advanceReturnHold(.08, new Point2D(-120, 0), Point2D.ZERO));
        assertFalse(orb.waitingAtFlower());

        orb.parry(true, new Point2D(-1, 0), new Point2D(-120, 0));
        assertEquals(CannonOrb.Stage.OVERLOAD, orb.stage);
        assertTrue(orb.superOverload);
        assertTrue(orb.speed() > CannonOrb.SMASHED_BACK_SPEED);
        assertEquals(CannonOrb.SUPER_BLAST_RADIUS, orb.blastRadius());
    }

    @Test void unguardedHeavyOrbDealsTwoDamageAndSecondOrbAbsorbsNormalParryOrBlock() throws Exception {
        var task = new FutureTask<Void>(() -> {
            Point2D player = new Point2D(150, 0);
            Point2D chest = player.add(0, -10);

            // 1. Verify unguarded initial Heavy Core Orb deals 2 damage.
            var solids1 = new ArrayList<SolidBounds>();
            var world1 = new RecordingWorld();
            var battle1 = new GrassBattle(openRoom(), solids1, new ShotField(solids1), world1,
                    new BattleDoors(solids1, world1, new WritableImage(48, 160)));
            battle1.startTrainingFight(0, EnemyKind.THORN_CANNON, List.of(Point2D.ZERO), player, 12);
            for (int i = 0; i < 160 && world1.damageTaken == 0; i++) battle1.update(1. / 60, player, 0);
            assertEquals(2, world1.damageTaken, "initial Heavy Core Orb base damage must be 2");

            // 2. Normal block (ABSORBED) on Rally #1 bounces back, then normal block on Rally #2 ABSORBS the red orb!
            var solids2 = new ArrayList<SolidBounds>();
            var world2 = new RecordingWorld();
            var battle2 = new GrassBattle(openRoom(), solids2, new ShotField(solids2), world2,
                    new BattleDoors(solids2, world2, new WritableImage(48, 160)));
            battle2.startTrainingFight(0, EnemyKind.THORN_CANNON, List.of(Point2D.ZERO), player, 12);
            for (int i = 0; i < 120 && battle2.cannonOrbCount() == 0; i++) battle2.update(1. / 60, player, 0);
            assertTrue(world2.shield.start(new Point2D(-1, 0), false));
            boolean sawNormalBounce2 = false, sawSmashed2 = false, sawOverload2 = false;
            for (int i = 0; i < 200; i++) {
                world2.shield.advance(1. / 60);
                battle2.update(1. / 60, player, 0);
                var stage = battle2.firstCannonOrbStage();
                if (stage == CannonOrb.Stage.PARRIED_NORMAL) sawNormalBounce2 = true;
                if (stage == CannonOrb.Stage.SMASHED_BACK) sawSmashed2 = true;
                if (stage == CannonOrb.Stage.OVERLOAD) sawOverload2 = true;
                if (sawSmashed2 && battle2.cannonOrbCount() == 0) break;
            }
            assertTrue(sawNormalBounce2, "normal shield block on Rally #1 must bounce the orb back");
            assertTrue(sawSmashed2, "Thorn Cannon should smash the orb back as red SMASHED_BACK");
            assertFalse(sawOverload2, "normal shield block on the red orb must absorb it instead of triggering OVERLOAD");
            assertEquals(0, battle2.cannonOrbCount(), "absorbed red orb must be removed");
            assertEquals(0, world2.damageTaken, "absorbed red orb must deal zero damage");
            assertEquals(1, battle2.enemyFeet().size(), "Thorn Cannon must survive when red orb is absorbed");
            assertTrue(world2.absorbs >= 2);

            // 3. Normal parry (PARRIED, 0.07s..0.15s) on Rally #2 ALSO absorbs the red orb instead of reflecting!
            var solids3 = new ArrayList<SolidBounds>();
            var world3 = new RecordingWorld();
            var battle3 = new GrassBattle(openRoom(), solids3, new ShotField(solids3), world3,
                    new BattleDoors(solids3, world3, new WritableImage(48, 160)));
            battle3.startTrainingFight(0, EnemyKind.THORN_CANNON, List.of(Point2D.ZERO), player, 12);
            for (int i = 0; i < 120 && battle3.cannonOrbCount() == 0; i++) battle3.update(1. / 60, player, 0);
            boolean raised1 = false, raised2 = false;
            boolean sawNormal3 = false, sawSmashed3 = false, sawOverload3 = false;
            for (int i = 0; i < 200; i++) {
                Point2D orbPos = battle3.firstCannonOrbPosition();
                if (!raised1 && orbPos != null && battle3.firstCannonOrbStage() == CannonOrb.Stage.INITIAL
                        && orbPos.distance(chest) <= ReflectShield.RADIUS + 38) {
                    assertTrue(world3.shield.start(new Point2D(-1, 0), false));
                    raised1 = true;
                }
                if (sawNormal3 && !sawSmashed3 && world3.shield.raised()) world3.shield.release();
                // ~56px at 520 px/s -> ~0.108s (NORMAL parry window 0.07..0.15s, NOT perfect!)
                if (sawSmashed3 && !raised2 && orbPos != null
                        && orbPos.distance(chest) <= ReflectShield.RADIUS + 56) {
                    assertTrue(world3.shield.start(new Point2D(-1, 0), false));
                    raised2 = true;
                }
                world3.shield.advance(1. / 60);
                battle3.update(1. / 60, player, 0);
                var stage = battle3.firstCannonOrbStage();
                if (stage == CannonOrb.Stage.PARRIED_NORMAL) sawNormal3 = true;
                if (stage == CannonOrb.Stage.SMASHED_BACK) sawSmashed3 = true;
                if (stage == CannonOrb.Stage.OVERLOAD) sawOverload3 = true;
                if (sawSmashed3 && battle3.cannonOrbCount() == 0) break;
            }
            assertTrue(sawNormal3 && sawSmashed3);
            assertFalse(sawOverload3, "normal parry on red orb must absorb it, not reflect to OVERLOAD");
            assertEquals(0, battle3.cannonOrbCount(), "red orb absorbed by normal parry must disappear");
            assertEquals(0, world3.damageTaken);
            assertEquals(1, battle3.enemyFeet().size(), "Thorn Cannon survives when red orb is only normal-parried");
            assertEquals(1, world3.absorbs, "normal parry on red orb should trigger absorb feedback");
            assertEquals(1, world3.reflections.size(), "only Rally #1 normal parry triggers reflect callback");
            return null;
        });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test void thornCannonNeverSpawnsAsEliteAndUnlocksOnStageFour() {
        for (var type : GrassEnemy.EliteType.values()) {
            var mob = new GrassEnemy(EnemyKind.THORN_CANNON, type, Point2D.ZERO, new Random(1),
                    1.0, GrassEnemy.Affix.EXPLOSIVE);
            assertFalse(mob.elite, "Thorn Cannon should stay an ordinary specialist even if requested as " + type);
            assertEquals(GrassEnemy.EliteType.NONE, mob.eliteType);
            assertEquals(GrassEnemy.Affix.NONE, mob.affix);
            assertEquals(12, mob.hp);
        }
        for (int stage = 1; stage <= 3; stage++) {
            assertFalse(GrassRoster.available(stage).contains(EnemyKind.THORN_CANNON));
        }
        assertTrue(GrassRoster.introduced(4).contains(EnemyKind.THORN_CANNON));
        assertTrue(GrassRoster.available(5).contains(EnemyKind.THORN_CANNON));
        assertFalse(MillStory.entry(EnemyKind.THORN_CANNON).advice().isBlank());
        for (int stage = 4; stage <= 5; stage++) {
            for (int seed = 0; seed < 80; seed++) {
                var eliteWave = GrassRoster.wave(stage, GrassBattle.eliteGroupSize(stage), true, new Random(seed));
                assertEquals(0, eliteWave.stream().filter(k -> k == EnemyKind.THORN_CANNON).count(),
                        "elite rooms must not spawn Thorn Cannon as elite slots");
            }
        }
    }

    @Test void allPlant6AnimationSheetsAndOverlaysLoadCleanly() {
        var mob = new GrassEnemy(EnemyKind.THORN_CANNON, false, Point2D.ZERO);
        var art = new EnemyArt();
        ImageView sprite = art.createSprite(mob);
        assertEquals(256, sprite.getImage().getWidth());
        for (var action : List.of(GrassEnemy.Action.WAIT, GrassEnemy.Action.WALK, GrassEnemy.Action.WINDUP,
                GrassEnemy.Action.RECOVER, GrassEnemy.Action.RETURN)) {
            mob.action = action;
            mob.time = .15;
            art.draw(sprite, mob);
            assertNotNull(sprite.getImage());
            assertEquals(64, sprite.getViewport().getWidth());
            assertEquals(64, sprite.getViewport().getHeight());
        }
        ImageView glint = art.createCannonGlint();
        assertEquals(24, glint.getImage().getWidth());
        assertEquals(24, glint.getImage().getHeight());
        assertFalse(glint.isVisible());

        for (var stage : CannonOrb.Stage.values()) {
            ImageView orb = art.createCannonOrbSprite(stage);
            assertEquals(88, orb.getImage().getWidth());
            assertEquals(22, orb.getImage().getHeight());
            assertEquals(22 * stage.ordinal(), orb.getViewport().getMinX());
        }
    }
}
