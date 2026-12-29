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

import static org.junit.jupiter.api.Assertions.*;

class ScavengerSlimeTest {
    @BeforeAll static void startFx() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) {}
    }

    private static RoomNode combatRoom() {
        return new RoomNode(0, RoomKind.COMBAT, 0, 0,
                new RoomTemplate("scavenger-arena", RoomShape.RECTANGLE, 32, 24, List.of(),
                        new RoomTemplate.Point(0, 0), List.of()), new EnumMap<>(DoorSide.class));
    }

    private static ArenaGrid arena() {
        return new ArenaGrid(combatRoom(), List.of());
    }

    private static final class StubWorld implements GrassBattle.World {
        final List<Entity> entities = new ArrayList<>();
        final List<GameSound> sounds = new ArrayList<>();
        final ReflectShield shield = new ReflectShield();
        int clearedRoom = -1;
        int defeats;

        @Override public Entity place(Node node, Point2D at, int depth) {
            Entity e = new Entity();
            e.getViewComponent().addChild(node);
            e.setPosition(at);
            e.setZIndex(depth);
            entities.add(e);
            return e;
        }
        @Override public void remove(Entity e) { entities.remove(e); }
        @Override public void hurt(int damage) { fail("Scavenger slime must never hurt the player"); }
        @Override public void sound(GameSound cue) { sounds.add(cue); }
        @Override public void enemyDefeated() { defeats++; }
        @Override public ReflectShield reflector() { return shield; }
        @Override public void hazard(FloorHazard.Type type) {}
        @Override public void reward(int coins, int energy) {}
        @Override public void cleared(int roomId, Point2D chest) { clearedRoom = roomId; }
    }

    @Test void rosterIntroducesScavengerInStageTwoAndOnlySpawnsFromWaveTwoOnward() {
        assertFalse(GrassRoster.available(1).contains(EnemyKind.SCAVENGER));
        assertTrue(GrassRoster.introduced(2).contains(EnemyKind.SCAVENGER));
        for (int stage = 2; stage <= 5; stage++) {
            assertTrue(GrassRoster.available(stage).contains(EnemyKind.SCAVENGER));
            for (int seed = 0; seed < 80; seed++) {
                var wave1 = GrassRoster.wave(stage, 8, false, 1, new Random(seed));
                assertFalse(wave1.contains(EnemyKind.SCAVENGER), "Wave 1 must not spawn scavenger");
                var eliteWave = GrassRoster.wave(stage, GrassBattle.eliteGroupSize(stage), true, 2, new Random(seed));
                assertFalse(eliteWave.contains(EnemyKind.SCAVENGER), "Elite rooms must not spawn scavenger");
            }
            boolean sawScavenger = false;
            for (int seed = 0; seed < 80; seed++) {
                var wave2 = GrassRoster.wave(stage, 8, false, 2, new Random(seed));
                long count = wave2.stream().filter(k -> k == EnemyKind.SCAVENGER).count();
                assertTrue(count <= 1, "At most one scavenger per wave");
                if (count == 1) sawScavenger = true;
            }
            assertTrue(sawScavenger, "Stage " + stage + " wave 2+ should spawn scavenger slimes");
        }
    }

    @Test void scavengerNeverSpawnsAsEliteOrCarriesAffixes() {
        var mob = new GrassEnemy(EnemyKind.SCAVENGER, GrassEnemy.EliteType.ARMORED_GOBLIN,
                Point2D.ZERO, new Random(1), 1.0, GrassEnemy.Affix.MIRROR);
        assertEquals(6, mob.hp);
        assertFalse(mob.elite);
        assertEquals(GrassEnemy.EliteType.NONE, mob.eliteType);
        assertEquals(GrassEnemy.Affix.NONE, mob.affix);
        assertFalse(mob.consumeMirrorShield());
        assertEquals(0, mob.attackDamage());
    }

    @Test void eatingLootPlumpsScavengerStartsEscapeTimerAndDoublesReward() {
        var mob = new GrassEnemy(EnemyKind.SCAVENGER, false, Point2D.ZERO);
        assertFalse(mob.isScavengerStuffed());
        assertEquals(GrassEnemy.SCAVENGER_BASE_COINS, mob.scavengerRewardCoins());
        assertEquals(GrassEnemy.SCAVENGER_BASE_ENERGY, mob.scavengerRewardEnergy());
        assertEquals(1.0, mob.scavengerScale(), 1e-9);

        mob.consumeLoot(2, 4);
        assertTrue(mob.isScavengerStuffed());
        assertEquals(GrassEnemy.Action.EAT, mob.action);
        assertEquals(GrassEnemy.SCAVENGER_ESCAPE_SECONDS, mob.scavengerEscapeRemaining(), 1e-9);
        assertEquals(GrassEnemy.SCAVENGER_BASE_COINS + 4, mob.scavengerRewardCoins());
        assertEquals(GrassEnemy.SCAVENGER_BASE_ENERGY + 8, mob.scavengerRewardEnergy());

        mob.consumeLoot(3, 6);
        assertEquals(2, mob.scavengerEatenCount());
        assertTrue(mob.scavengerScale() > 1.0);
        assertEquals(GrassEnemy.SCAVENGER_BASE_COINS + 10, mob.scavengerRewardCoins());
        assertEquals(GrassEnemy.SCAVENGER_BASE_ENERGY + 20, mob.scavengerRewardEnergy());
    }

    @Test void burrowIsNotInterruptedByHitsAndCompletesCleanly() {
        var grid = arena();
        var mob = new GrassEnemy(EnemyKind.SCAVENGER, false, Point2D.ZERO);
        mob.consumeLoot(2, 4);
        // Advance past eat and 5s escape countdown
        for (int i = 0; i < 320 && mob.action != GrassEnemy.Action.BURROW; i++) {
            assertFalse(mob.updateScavenger(1. / 60, grid, new Point2D(-160, 0), null, false, Point2D.ZERO, List.of()));
        }
        assertEquals(GrassEnemy.Action.BURROW, mob.action);
        // Taking a non-lethal hit during burrow must NOT reset or cancel burrowing.
        mob.updateScavenger(.40, grid, new Point2D(-160, 0), null, false, Point2D.ZERO, List.of());
        double before = mob.scavengerBurrowProgress();
        mob.hp -= 2;
        mob.triggerScavengerHurt();
        assertEquals(GrassEnemy.Action.BURROW, mob.action);
        assertFalse(mob.isScavengerHurtAnim());
        assertEquals(before, mob.scavengerBurrowProgress(), 1e-9);

        // Remaining 0.61s finishes the burrow escape.
        assertTrue(mob.updateScavenger(.61, grid, new Point2D(-160, 0), null, false, Point2D.ZERO, List.of()));
        assertTrue(mob.hasEscaped());
    }

    @Test void battleStealsDropBurrowsWithoutLockingRoomAndDropsDoublePinataOnKill() {
        var room = combatRoom();
        var world = new StubWorld();
        var shots = new ShotField(List.of());
        var doors = new BattleDoors(new ArrayList<>(), world, new WritableImage(1, 1));
        var battle = new GrassBattle(room, List.of(), shots, world, doors);

        Point2D player = new Point2D(-180, 0);
        Point2D slimeStart = new Point2D(40, 0);
        Point2D lootAt = new Point2D(80, 0);
        battle.startTrainingFight(room.id(), EnemyKind.SCAVENGER, List.of(slimeStart), player, 6);
        battle.dropLoot(lootAt, 2, 4);
        assertEquals(1, battle.pickups().size());

        // Let the scavenger emerge, sprint to the drop, and eat it!
        for (int i = 0; i < 120 && !battle.pickups().isEmpty(); i++) {
            battle.update(1. / 60, player, room.id());
        }
        assertTrue(battle.pickups().isEmpty(), "Scavenger slime should sprint over and swallow the ground drop");
        assertTrue(world.sounds.contains(GameSound.BOSS_PULSE));

        // Kill the stuffed scavenger before it finishes escaping -> should burst doubled pinata loot!
        var mobFeet = battle.enemyFeet().getFirst();
        battle.damageNearby(room.id(), mobFeet, 30, 10);
        int totalCoins = battle.pickups().stream().mapToInt(GrassBattle.Pickup::coins).sum();
        int totalEnergy = battle.pickups().stream().mapToInt(GrassBattle.Pickup::energy).sum();
        assertEquals(GrassEnemy.SCAVENGER_BASE_COINS + 4 + 2, totalCoins); // +2 from trap damage source
        assertEquals(GrassEnemy.SCAVENGER_BASE_ENERGY + 8, totalEnergy);
        assertTrue(battle.pickups().size() >= 3, "Pinata pop should scatter loot across multiple piles");

        // Next test: a lone scavenger that escapes via burrow must still clear the room cleanly!
        var world2 = new StubWorld();
        var battle2 = new GrassBattle(room, List.of(), new ShotField(List.of()), world2,
                new BattleDoors(new ArrayList<>(), world2, new WritableImage(1, 1)));
        battle2.startTrainingFight(room.id(), EnemyKind.SCAVENGER, List.of(Point2D.ZERO), player, 6);
        for (int i = 0; i < 300 && world2.clearedRoom < 0; i++) {
            battle2.update(1. / 60, player, room.id());
        }
        assertEquals(room.id(), world2.clearedRoom, "Room must still clear cleanly after a scavenger burrows away");
        assertEquals(0, world2.defeats, "Escaping via burrow does not count as a defeat");
        assertTrue(battle2.pickups().isEmpty(), "Escaped scavenger takes its stash underground");
    }

    @Test void allScavengerAnimationSheetsLoadAcrossStatesAndDirections() {
        var mob = new GrassEnemy(EnemyKind.SCAVENGER, false, Point2D.ZERO);
        var art = new EnemyArt();
        ImageView sprite = art.createSprite(mob);
        for (boolean stuffed : new boolean[]{false, true}) {
            if (stuffed) mob.consumeLoot(2, 4);
            for (var action : List.of(GrassEnemy.Action.WAIT, GrassEnemy.Action.WALK,
                    GrassEnemy.Action.RUN, GrassEnemy.Action.EAT, GrassEnemy.Action.BURROW)) {
                mob.action = action;
                mob.time = .25;
                for (Point2D dir : List.of(new Point2D(0, 1), new Point2D(0, -1),
                        new Point2D(-1, 0), new Point2D(1, 0))) {
                    mob.facing = dir;
                    art.draw(sprite, mob);
                    assertNotNull(sprite.getImage());
                    assertEquals(64, sprite.getViewport().getWidth());
                    assertEquals(64, sprite.getViewport().getHeight());
                }
            }
        }
        assertFalse(art.death(sprite, mob, 0));
        assertTrue(art.death(sprite, mob, 2));
    }
}
