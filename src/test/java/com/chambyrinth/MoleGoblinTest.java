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

class MoleGoblinTest {
    @BeforeAll static void startFx() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) {}
    }

    private static RoomNode openRoom() {
        return new RoomNode(0, RoomKind.COMBAT, 0, 0,
                new RoomTemplate("mole-arena", RoomShape.RECTANGLE, 32, 24, List.of(),
                        new RoomTemplate.Point(0, 0), List.of()), new EnumMap<>(DoorSide.class));
    }

    private static final class RecordingWorld implements GrassBattle.World {
        final ReflectShield shield = new ReflectShield();
        final List<GameSound> sounds = new ArrayList<>();
        final List<String> hurtSources = new ArrayList<>();
        int damageTaken;
        int defeats;
        int clearedRooms;

        @Override public Entity place(Node node, Point2D at, int depth) {
            Entity e = new Entity();
            e.setPosition(at);
            e.getViewComponent().addChild(node);
            return e;
        }
        @Override public void remove(Entity e) {}
        @Override public void hurt(int damage) { damageTaken += damage; }
        @Override public void hurt(int damage, String source) {
            damageTaken += damage;
            hurtSources.add(source);
        }
        @Override public void sound(GameSound cue) { sounds.add(cue); }
        @Override public void enemyDefeated() { defeats++; }
        @Override public ReflectShield reflector() { return shield; }
        @Override public void hazard(FloorHazard.Type type) {}
        @Override public void reward(int coins, int energy) {}
        @Override public void cleared(int roomId, Point2D chest) { clearedRooms++; }
    }

    @Test void moleGoblinOnlyAppearsInNormalCombatWavesFromStageOneAndNeverElitesOrStudyOpening() {
        assertTrue(GrassRoster.introduced(1).contains(EnemyKind.MOLE_GOBLIN));
        for (int seed = 0; seed < 80; seed++) {
            var study = GrassRoster.studyOpening(6, new Random(seed));
            assertFalse(study.contains(EnemyKind.MOLE_GOBLIN), "1-1 study opening must remain untouched");
        }
        for (int stage = 1; stage <= 5; stage++) {
            assertTrue(GrassRoster.available(stage).contains(EnemyKind.MOLE_GOBLIN));
            int wavesWithMole = 0;
            for (int seed = 0; seed < 120; seed++) {
                var normal = GrassRoster.wave(stage, 8, false, 1, new Random(seed));
                long moles = normal.stream().filter(k -> k == EnemyKind.MOLE_GOBLIN).count();
                assertTrue(moles <= 2, "At most 2 mole goblins per normal combat wave");
                if (moles > 0) wavesWithMole++;

                if (stage >= 3) {
                    var elite = GrassRoster.wave(stage, GrassBattle.eliteGroupSize(stage), true, 1, new Random(seed));
                    assertFalse(elite.contains(EnemyKind.MOLE_GOBLIN), "Elite waves must never spawn mole goblins");
                }
            }
            assertTrue(wavesWithMole > 25, "Mole goblin should appear regularly in normal combat waves on stage " + stage);
        }
        for (var type : GrassEnemy.EliteType.values()) {
            var mob = new GrassEnemy(EnemyKind.MOLE_GOBLIN, type, Point2D.ZERO, new Random(1));
            assertEquals(GrassEnemy.EliteType.NONE, mob.eliteType);
            assertFalse(mob.elite);
            assertEquals(8, mob.hp, 1e-9);
            assertEquals(1, mob.attackDamage());
        }
    }

    @Test void moleGoblinStateMachineUsesExact030sWarnAndResumesCombatDirectlyAfterPop() {
        var grid = new ArenaGrid(openRoom(), List.of());
        var mole = new GrassEnemy(EnemyKind.MOLE_GOBLIN, false, new Point2D(-120, 0));
        Point2D player = Point2D.ZERO;
        mole.wake(player, 0);
        mole.readyMoleBurrowForTest();

        // Sees player at 120px -> enters MOLE_DIVE immediately.
        assertFalse(mole.update(1. / 60, grid, player, Point2D.ZERO, List.of()));
        assertEquals(GrassEnemy.Action.MOLE_DIVE, mole.action);
        assertFalse(mole.isMoleUnderground(), "Still on surface during brief dive");

        // Completes 0.28s dive -> enters MOLE_TUNNEL underground.
        for (int i = 0; i < 20 && mole.action == GrassEnemy.Action.MOLE_DIVE; i++)
            mole.update(1. / 60, grid, player, Point2D.ZERO, List.of());
        assertEquals(GrassEnemy.Action.MOLE_TUNNEL, mole.action);
        assertTrue(mole.isMoleUnderground());

        // Tunnels all the way beneath the player's feet and transitions to MOLE_WARN right under them!
        for (int i = 0; i < 90 && mole.action == GrassEnemy.Action.MOLE_TUNNEL; i++)
            mole.update(1. / 60, grid, player, Point2D.ZERO, List.of());
        assertEquals(GrassEnemy.Action.MOLE_WARN, mole.action);
        assertTrue(mole.isMoleUnderground());
        assertTrue(mole.feet.distance(player) <= GrassEnemy.MOLE_TUNNEL_ARRIVE_DIST,
                "Mole must tunnel directly beneath the player's feet before warning, dist=" + mole.feet.distance(player));

        // MOLE_WARN stays locked at the player's feet for exact 0.30s even if the player moves away!
        Point2D warnSpot = mole.feet;
        assertFalse(mole.update(.29, grid, new Point2D(80, 0), Point2D.ZERO, List.of()));
        assertEquals(GrassEnemy.Action.MOLE_WARN, mole.action);
        assertEquals(warnSpot, mole.feet, "Warning mound must stay locked at pop site during 0.30s telegraph");
        assertFalse(mole.update(.02, grid, new Point2D(80, 0), Point2D.ZERO, List.of()));
        assertEquals(GrassEnemy.Action.MOLE_POP, mole.action);
        assertEquals(warnSpot, mole.feet, "Mole must pop out right from the locked spot under player's feet");
        assertFalse(mole.isMoleUnderground());

        // Strikes once during MOLE_POP, then resumes surface combat directly (no post-pop stun).
        boolean struck = false;
        for (int i = 0; i < 30 && mole.action == GrassEnemy.Action.MOLE_POP; i++) {
            if (mole.update(1. / 60, grid, player, Point2D.ZERO, List.of())) struck = true;
        }
        assertTrue(struck, "Pop-up ambush must fire shovel strike");
        assertEquals(GrassEnemy.Action.WAIT, mole.action);
    }

    @Test void twoMolesCanSeparateAfterAmbushingTheSameSpot() {
        var grid = new ArenaGrid(openRoom(), List.of());
        var left = new GrassEnemy(EnemyKind.MOLE_GOBLIN, false, new Point2D(-120, 0));
        var right = new GrassEnemy(EnemyKind.MOLE_GOBLIN, false, new Point2D(120, 0));
        for (var mob : List.of(left,right)) {
            mob.wake(Point2D.ZERO, 0);
            mob.readyMoleBurrowForTest();
            for (int i = 0; i < 100 && !mob.isMoleWarning(); i++)
                mob.update(1. / 60, grid, Point2D.ZERO, Point2D.ZERO, List.of());
            assertTrue(mob.isMoleWarning());
        }
        var retreat = new Point2D(0, 90);
        for (var mob : List.of(left,right)) {
            var site = mob.feet;
            mob.update(.30,grid,retreat,Point2D.ZERO,List.of());
            assertEquals(GrassEnemy.Action.MOLE_POP, mob.action);
            assertEquals(site,mob.feet);
        }
        assertTrue(left.collisionbox().overlaps(right.collisionbox()));
        for (int frame = 0; frame < 45; frame++) {
            for (var mob : List.of(left,right)) {
                var other = mob == left ? right : left;
                var delta = mob.feet.subtract(other.feet);
                var push = delta.normalize().multiply(Math.max(0, 1-delta.magnitude()/19));
                mob.update(1. / 60,grid,retreat,push,List.of(other.collisionbox()));
            }
        }
        assertFalse(left.collisionbox().overlaps(right.collisionbox()));
        assertTrue(left.feet.getY() > 0 && right.feet.getY() > 0);
    }

    @Test void undergroundMoleIsUntargetablePopsUpToHitAndCanBePunishedDuringDaze() throws Exception {
        var task = new FutureTask<Void>(() -> {
            var room = openRoom();
            var solids = new ArrayList<SolidBounds>();
            var shots = new ShotField(solids);
            var world = new RecordingWorld();
            var doors = new BattleDoors(solids, world, new WritableImage(48, 160));
            var battle = new GrassBattle(room, solids, shots, world, doors);

            Point2D player = Point2D.ZERO;
            battle.startTrainingFight(0, EnemyKind.MOLE_GOBLIN, List.of(new Point2D(-110, 0)), player, 8);

            // Let emergence finish + burrow start + tunnel + warn + pop strike!
            boolean sawUndergroundImmune = false;
            int digTick = -1;
            for (int i = 0; i < 240; i++) {
                battle.update(1. / 60, player, 0);
                if (digTick < 0 && world.sounds.contains(GameSound.MOLE_DIG)) digTick = i;
                // ~20 frames (~0.33s) after MOLE_DIVE starts, mole is strictly underground in MOLE_TUNNEL / MOLE_WARN.
                if (digTick >= 0 && i == digTick + 20 && !world.sounds.contains(GameSound.MOLE_POP)
                        && !sawUndergroundImmune) {
                    battle.damageNearby(0, player, 300, 100);
                    assertEquals(1, battle.enemyFeet().size(), "Underground mole must be immune to surface AoE");
                    sawUndergroundImmune = true;
                }
                if (world.damageTaken > 0) break;
            }
            assertTrue(sawUndergroundImmune, "Test must exercise underground immunity window");
            assertTrue(world.sounds.contains(GameSound.MOLE_DIG));
            assertTrue(world.sounds.contains(GameSound.MOLE_POP));
            assertEquals(1, world.damageTaken, "Pop-up shovel ambush must deal 1 damage when player stays put");
            assertEquals("MOLE_GOBLIN", world.hurtSources.getLast());

            // Punish resurfaced mole with 8 damage -> kills cleanly and clears room!
            for (int i = 0; i < 15; i++) battle.update(1. / 60, player, 0);
            battle.damageNearby(0, player, 100, 8);
            assertTrue(battle.enemyFeet().isEmpty(), "Resurfaced 8 HP mole must die cleanly on punish");
            battle.update(1. / 60, player, 0);
            assertEquals(1, world.clearedRooms);
            return null;
        });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test void dodgingOutOfPopReachDuring030sWarningAvoidsDamage() throws Exception {
        var task = new FutureTask<Void>(() -> {
            var room = openRoom();
            var solids = new ArrayList<SolidBounds>();
            var shots = new ShotField(solids);
            var world = new RecordingWorld();
            var doors = new BattleDoors(solids, world, new WritableImage(48, 160));
            var battle = new GrassBattle(room, solids, shots, world, doors);

            Point2D startPlayer = Point2D.ZERO;
            Point2D dodgedPlayer = new Point2D(0, 90);
            battle.startTrainingFight(0, EnemyKind.MOLE_GOBLIN, List.of(new Point2D(-100, 0)), startPlayer, 8);

            Point2D pos = startPlayer;
            int digCount = 0;
            for (int i = 0; i < 240; i++) {
                battle.update(1. / 60, pos, 0);
                // Second MOLE_DIG cue plays on MOLE_WARN start -> player sidesteps during 0.30s telegraph!
                long digs = world.sounds.stream().filter(s -> s == GameSound.MOLE_DIG).count();
                if (digs >= 2 && digCount < 2) {
                    digCount = 2;
                    pos = dodgedPlayer;
                }
                if (world.sounds.contains(GameSound.MOLE_POP)) {
                    for (int k = 0; k < 20; k++) battle.update(1. / 60, pos, 0);
                    break;
                }
            }
            assertTrue(world.sounds.contains(GameSound.MOLE_POP));
            assertEquals(0, world.damageTaken, "Sidestepping during 0.30s warning must cleanly avoid pop-up damage");
            return null;
        });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test void allEightMoleAnimationSheetsLoadAcrossAllDirections() throws Exception {
        var task = new FutureTask<Void>(() -> {
            var art = new EnemyArt();
            var mole = new GrassEnemy(EnemyKind.MOLE_GOBLIN, false, Point2D.ZERO);
            var view = art.createSprite(mole);
            for (var facing : List.of(new Point2D(0, 1), new Point2D(0, -1), new Point2D(-1, 0), new Point2D(1, 0))) {
                mole.facing = facing;
                for (var action : List.of(GrassEnemy.Action.WAIT, GrassEnemy.Action.WALK,
                        GrassEnemy.Action.WINDUP, GrassEnemy.Action.RECOVER,
                        GrassEnemy.Action.MOLE_DIVE, GrassEnemy.Action.MOLE_TUNNEL,
                        GrassEnemy.Action.MOLE_WARN, GrassEnemy.Action.MOLE_POP)) {
                    mole.action = action;
                    mole.time = .12;
                    art.draw(view, mole);
                    assertNotNull(view.getImage(), "Sheet missing for " + action);
                }
                assertFalse(art.death(view, mole, .10));
                assertTrue(art.death(view, mole, .80));
            }
            return null;
        });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }
}
