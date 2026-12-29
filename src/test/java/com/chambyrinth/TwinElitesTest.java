package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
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

class TwinElitesTest {
    @BeforeAll static void startFx() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) {}
    }

    private static RoomNode openRoom() {
        return new RoomNode(0, RoomKind.COMBAT, 0, 0,
                new RoomTemplate("twin-arena", RoomShape.RECTANGLE, 32, 24, List.of(),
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

    private static Bounds visibleIdleRows(ImageView sprite) {
        var viewport = sprite.getViewport();
        var pixels = sprite.getImage().getPixelReader();
        int first = 64, last = -1;
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                if ((pixels.getArgb((int) viewport.getMinX() + x, (int) viewport.getMinY() + y) >>> 24) < 192) continue;
                first = Math.min(first, y);
                last = Math.max(last, y);
            }
        }
        assertTrue(last >= first);
        double scale = sprite.getFitHeight() / viewport.getHeight();
        return new javafx.geometry.BoundingBox(0, sprite.getY() + first * scale, 0, (last + 1 - first) * scale);
    }

    @Test void twinElitesAlwaysSpawnInBoundPairsAcrossEliteTrialAndNormalRooms() {
        var rng = new Random(2026);

        // Elite rooms (sizes 4, 5, 6) & Trial rooms (size 3): always 0 or 2 twins (max 1 pair) and at most 1 Lily Acolyte.
        for (int size : new int[]{3, 4, 5, 6}) {
            int pairs = 0;
            int lilies = 0;
            for (int trial = 0; trial < 400; trial++) {
                var kinds = new ArrayList<EnemyKind>();
                for (int i = 0; i < size; i++) kinds.add(i % 2 == 0 ? EnemyKind.SCOUT : EnemyKind.RED_BUD);
                var picked = GrassBattle.selectEliteTypes(true, kinds, rng);
                int twinCount = 0;
                int lilyCount = 0;
                for (var t : picked) {
                    if (t == GrassEnemy.EliteType.TWIN_HEART) twinCount++;
                    if (t == GrassEnemy.EliteType.LILY_ACOLYTE) lilyCount++;
                }
                assertTrue(twinCount == 0 || twinCount == 2, "Elite room size " + size + " had invalid twin count: " + twinCount);
                assertTrue(lilyCount <= 1, "Elite room size " + size + " must spawn at most 1 Lily Acolyte, got " + lilyCount);
                if (twinCount == 2) pairs++;
                if (lilyCount == 1) lilies++;
            }
            assertTrue(pairs > 40, "Twin pair should appear regularly in elite/trial rooms of size " + size);
            assertTrue(lilies > 40, "Lily Acolyte should still appear regularly in elite/trial rooms of size " + size);
        }

        // Normal combat rooms (from stage 1-1 onward): independent 3% pair chance, never solo, never on THORN_CANNON/SCAVENGER.
        int normalPairs = 0;
        for (int trial = 0; trial < 2500; trial++) {
            var kinds = List.of(EnemyKind.SCOUT, EnemyKind.RED_BUD, EnemyKind.THORN_CANNON,
                    EnemyKind.SCAVENGER, EnemyKind.SCOUT, EnemyKind.RED_BUD);
            var picked = GrassBattle.selectEliteTypes(false, kinds, rng);
            assertEquals(GrassEnemy.EliteType.NONE, picked[2], "THORN_CANNON must never become an elite");
            assertEquals(GrassEnemy.EliteType.NONE, picked[3], "SCAVENGER must never become an elite");
            int count = 0;
            for (var t : picked) if (t == GrassEnemy.EliteType.TWIN_HEART) count++;
            assertTrue(count == 0 || count == 2, "Normal combat room had invalid twin count: " + count);
            if (count == 2) normalPairs++;
        }
        assertTrue(normalPairs >= 30 && normalPairs <= 140,
                "Normal combat room twin pair rate should stay near 3% (observed " + normalPairs + "/2500)");
    }

    @Test void twinSpritesMatchOrc5HeightAndRenderAllSixAnimationsForBothVariants() throws Exception {
        var task = new FutureTask<Void>(() -> {
            var art = new EnemyArt();
            var crimson = new GrassEnemy(EnemyKind.SCOUT, GrassEnemy.EliteType.TWIN_HEART, Point2D.ZERO, new Random(1));
            var azure = new GrassEnemy(EnemyKind.SCOUT, GrassEnemy.EliteType.TWIN_HEART, Point2D.ZERO, new Random(1));
            GrassEnemy.bindTwins(crimson, azure);
            var wizard = new GrassEnemy(EnemyKind.SCOUT, GrassEnemy.EliteType.THUNDER_WIZARD, Point2D.ZERO, new Random(1));

            assertEquals(24, crimson.hp, 1e-9);
            assertEquals(24, azure.hp, 1e-9);
            assertEquals(2, crimson.attackDamage());
            assertEquals(2, azure.attackDamage());
            assertFalse(crimson.hasRangedAttack(), "Crimson twin is the melee vanguard");
            assertFalse(crimson.throwsCrescent());
            assertTrue(azure.hasRangedAttack(), "Azure twin is the ranged crescent thrower");
            assertTrue(azure.throwsCrescent());
            assertEquals(EnemyKind.RED_BUD.reach, azure.attackRange(), 1e-9);
            assertFalse(crimson.isTwinAzure());
            assertTrue(azure.isTwinAzure());

            for (var facing : List.of(new Point2D(0, 1), new Point2D(0, -1), new Point2D(-1, 0), new Point2D(1, 0))) {
                crimson.facing = facing;
                azure.facing = facing;
                wizard.facing = facing;
                var wizBounds = visibleIdleRows(art.createSprite(wizard));
                for (var twin : List.of(crimson, azure)) {
                    var sprite = art.createSprite(twin);
                    var twinBounds = visibleIdleRows(sprite);
                    assertEquals(wizBounds.getMinY(), twinBounds.getMinY(), 2, "Crown height for " + facing);
                    assertEquals(wizBounds.getMaxY(), twinBounds.getMaxY(), 2, "Foot placement for " + facing);
                }
            }

            // Exercise all 6 animation sheets (idle, walk, attack, downed, revive, death) for both variants.
            for (var twin : List.of(crimson, azure)) {
                var view = art.createSprite(twin);
                for (var action : List.of(GrassEnemy.Action.WAIT, GrassEnemy.Action.WALK,
                        GrassEnemy.Action.WINDUP, GrassEnemy.Action.RECOVER,
                        GrassEnemy.Action.DOWNED, GrassEnemy.Action.REVIVE)) {
                    twin.action = action;
                    twin.time = .15;
                    art.draw(view, twin);
                    assertNotNull(view.getImage());
                }
                assertFalse(art.death(view, twin, .10));
                assertTrue(art.death(view, twin, .70));
            }
            return null;
        });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test void energyUmbilicalTetherDamagesPlayerWithCooldownAndStopsWhenFar() throws Exception {
        var task = new FutureTask<Void>(() -> {
            var room = openRoom();
            var solids = new ArrayList<SolidBounds>();
            var shots = new ShotField(solids);
            var world = new RecordingWorld();
            var doors = new BattleDoors(solids, world, new WritableImage(48, 160));
            var battle = new GrassBattle(room, solids, shots, world, doors);

            Point2D safePlayer = new Point2D(0, 140);
            battle.startTwinFight(0, new Point2D(-90, 0), new Point2D(90, 0), safePlayer);
            assertEquals(1, battle.activeTetherCount());

            // Clear 0.30s emergence while player stands safely away from the tether.
            for (int i = 0; i < 24; i++) battle.update(1. / 60, safePlayer, 0);
            assertEquals(0, world.damageTaken, "Player away from tether should take no contact damage");

            // Keep twins separated horizontally and place player right across the glowing umbilical midpoint.
            var enemies = battle.activeEnemies();
            enemies.get(0).feet = new Point2D(-90, 0);
            enemies.get(1).feet = new Point2D(90, 0);
            Point2D onTether = new Point2D(0, 0);
            battle.update(1. / 60, onTether, 0);
            assertEquals(1, world.damageTaken, "Touching the glowing umbilical tether must deal 1 damage");
            assertTrue(world.sounds.contains(GameSound.TWIN_TETHER));
            assertEquals("TWIN_HEART", world.hurtSources.getLast());

            // Inside 0.60s contact cooldown: staying on the tether must NOT deal rapid per-frame damage.
            for (int i = 0; i < 20; i++) {
                enemies.get(0).feet = new Point2D(-90, 0);
                enemies.get(1).feet = new Point2D(90, 0);
                battle.update(1. / 60, onTether, 0);
            }
            assertEquals(1, world.damageTaken, "0.60s contact cooldown must prevent multi-tick tether spam");

            // After 0.60s expires, touching the tether again deals the next 1 damage tick.
            for (int i = 0; i < 25; i++) {
                enemies.get(0).feet = new Point2D(-90, 0);
                enemies.get(1).feet = new Point2D(90, 0);
                battle.update(1. / 60, onTether, 0);
            }
            assertEquals(2, world.damageTaken, "Tether should damage again once 0.60s cooldown elapses");
            return null;
        });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test void killingOneTwinEnters4SecondDownedStasisAndRevivesAtHalfHpIfPartnerSurvives() throws Exception {
        var task = new FutureTask<Void>(() -> {
            var room = openRoom();
            var solids = new ArrayList<SolidBounds>();
            var shots = new ShotField(solids);
            var world = new RecordingWorld();
            var doors = new BattleDoors(solids, world, new WritableImage(48, 160));
            var battle = new GrassBattle(room, solids, shots, world, doors);

            Point2D player = new Point2D(0, 140);
            battle.startTwinFight(0, new Point2D(-80, 0), new Point2D(80, 0), player);
            for (int i = 0; i < 24; i++) battle.update(1. / 60, player, 0);

            var crimson = battle.activeEnemies().get(0);
            var azure = battle.activeEnemies().get(1);

            // Reduce Crimson to 0 HP while Azure is still alive.
            shots.damageOwner(crimson, 24, ShotField.DamageSource.WEAPON);
            assertTrue(crimson.isTwinDowned(), "First killed twin must enter DOWNED crystal stasis");
            assertEquals(0, crimson.hp, 1e-9);
            assertEquals(4.0, crimson.twinReviveRemaining(), 1e-9);
            assertEquals(0, world.defeats, "Downed twin must not count as defeated yet");
            assertEquals(2, battle.activeEnemies().size(), "Both twins remain in the room during countdown");
            assertEquals(1, battle.activeTetherCount(), "Revival tether stays linked during 4s countdown");
            assertTrue(world.sounds.contains(GameSound.TWIN_DOWNED));

            // Advance 3.5 seconds: still downed, untargetable by shots, room not cleared.
            for (int i = 0; i < 210; i++) {
                azure.feet = new Point2D(80, 0);
                battle.update(1. / 60, player, 0);
            }
            assertTrue(crimson.isTwinDowned());
            assertTrue(crimson.twinReviveRemaining() > .4 && crimson.twinReviveRemaining() < .6);
            shots.damageOwner(crimson, 10, ShotField.DamageSource.WEAPON);
            assertEquals(0, crimson.hp, 1e-9);

            // Advance past 4.0s total: Azure pulls Crimson back up at 50% HP (12 HP)!
            for (int i = 0; i < 36; i++) {
                azure.feet = new Point2D(80, 0);
                battle.update(1. / 60, player, 0);
            }
            assertFalse(crimson.isTwinDowned(), "Crimson must revive once 4s countdown expires");
            assertEquals(12, crimson.hp, 1e-9, "Revived twin must return at exactly 50% max HP (12 HP)");
            assertTrue(world.sounds.contains(GameSound.TWIN_REVIVE));
            assertEquals(0, world.clearedRooms);

            // Revived twin is re-tracked by ShotField and immediately takes damage again.
            shots.damageOwner(crimson, 5, ShotField.DamageSource.WEAPON);
            assertEquals(7, crimson.hp, 1e-9, "Revived twin must be damageable again");
            return null;
        });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test void killingSurvivingTwinWithin4SecondsTriggersSynchronizedDoubleKillAndClearsRoom() throws Exception {
        var task = new FutureTask<Void>(() -> {
            var room = openRoom();
            var solids = new ArrayList<SolidBounds>();
            var shots = new ShotField(solids);
            var world = new RecordingWorld();
            var doors = new BattleDoors(solids, world, new WritableImage(48, 160));
            var battle = new GrassBattle(room, solids, shots, world, doors);

            Point2D player = new Point2D(0, 140);
            battle.startTwinFight(0, new Point2D(-80, 0), new Point2D(80, 0), player);
            for (int i = 0; i < 24; i++) battle.update(1. / 60, player, 0);

            var crimson = battle.activeEnemies().get(0);
            var azure = battle.activeEnemies().get(1);

            // Knock Crimson into 4s downed stasis, wait 2.0s, then finish Azure.
            shots.damageOwner(crimson, 24, ShotField.DamageSource.WEAPON);
            assertTrue(crimson.isTwinDowned());
            for (int i = 0; i < 120; i++) {
                azure.feet = new Point2D(80, 0);
                battle.update(1. / 60, player, 0);
            }
            assertTrue(crimson.isTwinDowned());

            shots.damageOwner(azure, 24, ShotField.DamageSource.WEAPON);
            assertTrue(battle.activeEnemies().isEmpty(), "Killing surviving partner must simultaneously kill downed twin");
            assertEquals(0, battle.activeTetherCount(), "Tether must vanish immediately on synchronized double-kill");
            assertEquals(2, world.defeats, "Both twins must settle defeat on forced double-kill");
            assertTrue(world.sounds.contains(GameSound.TWIN_SHATTER));

            battle.update(1. / 60, player, 0);
            assertEquals(1, world.clearedRooms, "Room must clear once both twins are dead");
            return null;
        });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test void simultaneousAoEKillDefeatsBothTwinsImmediatelyWithoutStasis() throws Exception {
        var task = new FutureTask<Void>(() -> {
            var room = openRoom();
            var solids = new ArrayList<SolidBounds>();
            var shots = new ShotField(solids);
            var world = new RecordingWorld();
            var doors = new BattleDoors(solids, world, new WritableImage(48, 160));
            var battle = new GrassBattle(room, solids, shots, world, doors);

            Point2D player = new Point2D(0, 140);
            battle.startTwinFight(0, new Point2D(-18, 0), new Point2D(18, 0), player);
            for (int i = 0; i < 24; i++) battle.update(1. / 60, player, 0);

            // Single AoE blast kills both twins in the same call.
            battle.damageNearby(0, Point2D.ZERO, 60, 30);
            assertTrue(battle.activeEnemies().isEmpty(), "Simultaneous AoE lethal hit must kill both twins cleanly");
            assertEquals(0, battle.activeTetherCount());
            assertEquals(2, world.defeats);

            battle.update(1. / 60, player, 0);
            assertEquals(1, world.clearedRooms);
            return null;
        });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test void azureTwinThrowsRangedCrescentBladeDealingMeleeDamageAndCanBeReflected() throws Exception {
        var task = new FutureTask<Void>(() -> {
            var room = openRoom();
            var solids = new ArrayList<SolidBounds>();
            var shots = new ShotField(solids);
            var world = new RecordingWorld();
            var doors = new BattleDoors(solids, world, new WritableImage(48, 160));
            var battle = new GrassBattle(room, solids, shots, world, doors);

            Point2D player = new Point2D(0, 0);
            battle.startTwinFight(0, new Point2D(-220, -140), new Point2D(120, 0), player);
            var crimson = battle.activeEnemies().get(0);
            var azure = battle.activeEnemies().get(1);

            // Keep Crimson out of play so only Azure's ranged crescent throw can hit the player.
            for (int i = 0; i < 150 && world.damageTaken == 0; i++) {
                crimson.feet = new Point2D(-220, -140);
                crimson.cooldown = 10;
                battle.update(1. / 60, player, 0);
            }
            assertEquals(2, world.damageTaken, "Thrown crescent blade must deal the same 2 damage as melee");
            assertEquals("TWIN_HEART", world.hurtSources.getLast());
            assertTrue(world.sounds.contains(GameSound.AXE_THROW));

            // Now test reflecting Azure's next thrown crescent blade back into Azure.
            int damageBefore = world.damageTaken;
            double azureHpBefore = azure.hp;
            boolean launched = false;
            boolean raised = false;
            Point2D chest = player.add(0, -10);
            for (int i = 0; i < 180; i++) {
                crimson.feet = new Point2D(-220, -140);
                crimson.cooldown = 10;
                azure.feet = new Point2D(110, 0);
                Point2D pos = battle.firstCrescentPosition();
                if (!launched && pos != null) launched = true;
                if (launched && !raised && pos != null && pos.distance(chest) <= ReflectShield.RADIUS + 22) {
                    assertTrue(world.shield.start(new Point2D(1, 0), false));
                    raised = true;
                }
                world.shield.advance(1. / 60);
                battle.update(1. / 60, player, 0);
                if (launched && azure.hp < azureHpBefore) break;
            }
            assertTrue(launched, "Azure twin should throw a second crescent blade after cooldown");
            assertTrue(raised, "Shield should raise right before crescent impact to parry/reflect");
            assertEquals(damageBefore, world.damageTaken, "Reflected crescent blade must not hurt player");
            assertTrue(azure.hp < azureHpBefore, "Reflected crescent blade must fly back and damage enemy");
            return null;
        });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test void bestiaryAndMillStoryRenderTwinHeartPortraitAndEntry() throws Exception {
        var entry = MillStory.eliteEntry(GrassEnemy.EliteType.TWIN_HEART);
        assertEquals("连心双子", entry.name());
        assertTrue(entry.advice().contains("4"));
        assertTrue(entry.advice().contains("脐带"));

        var task = new FutureTask<Void>(() -> {
            var art = new EnemyArt();
            var canvas = new Canvas(88, 88);
            BestiaryPanel.drawEnemy(canvas.getGraphicsContext2D(), art, EnemyKind.RED_BUD,
                    GrassEnemy.EliteType.TWIN_HEART, 0, 0, 88);
            var snap = canvas.snapshot(null, null);
            var reader = snap.getPixelReader();
            int nonEmpty = 0;
            for (int y = 0; y < 88; y++) {
                for (int x = 0; x < 88; x++) {
                    if ((reader.getArgb(x, y) >>> 24) > 20) nonEmpty++;
                }
            }
            assertTrue(nonEmpty > 1200, "Bestiary twin portrait should render both sprites and mini tether");
            return null;
        });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }
}
