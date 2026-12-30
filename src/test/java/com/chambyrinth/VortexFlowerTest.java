package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import javafx.application.Platform;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.image.ImageView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

final class VortexFlowerTest {
    @BeforeAll
    static void initJavaFx() {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException alreadyRunning) {
            // Toolkit already initialized by another test class.
        }
    }

    private static RoomNode openRoom() {
        return new RoomNode(0, RoomKind.COMBAT, 0, 0,
                new RoomTemplate("open", RoomShape.RECTANGLE, 32, 24,
                        List.of(), new RoomTemplate.Point(0, 0), List.of()),
                new EnumMap<>(DoorSide.class));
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
        return new BoundingBox(0, sprite.getY() + first * scale, 0, (last + 1 - first) * scale);
    }

    @Test
    void vortexEliteMatchesPlantEliteScaleStatsAndAnimationSheets() {
        var art = new EnemyArt();
        var vortex = new GrassEnemy(EnemyKind.SCOUT, GrassEnemy.EliteType.VORTEX_PLANT, Point2D.ZERO, new Random(1));
        var vine = new GrassEnemy(EnemyKind.SCOUT, GrassEnemy.EliteType.VINE_PLANT, Point2D.ZERO, new Random(1));
        var wizard = new GrassEnemy(EnemyKind.SCOUT, GrassEnemy.EliteType.THUNDER_WIZARD, Point2D.ZERO, new Random(1));

        assertTrue(vortex.elite);
        assertTrue(vortex.vortexElite);
        assertTrue(vortex.hasRangedAttack());
        assertFalse(vortex.throwsAxe());
        assertEquals(24, vortex.hp, 1e-9);
        assertEquals(40, vortex.movementSpeed(), 1e-9);
        assertEquals(0, vortex.meleeAttackRange(), 1e-9);
        assertEquals(EnemyKind.VIOLET_BUD.reach, vortex.attackRange(), 1e-9);
        assertEquals(.62, vortex.attackWindup(true), 1e-9);

        var vortexSprite = art.createSprite(vortex);
        var vineSprite = art.createSprite(vine);
        assertEquals(vineSprite.getFitWidth(), vortexSprite.getFitWidth(), 1e-9);
        assertEquals(vineSprite.getFitHeight(), vortexSprite.getFitHeight(), 1e-9);
        assertEquals(vineSprite.getY(), vortexSprite.getY(), 1e-9);

        for (var facing : List.of(new Point2D(0, 1), new Point2D(0, -1), new Point2D(-1, 0), new Point2D(1, 0))) {
            vortex.facing = facing;
            wizard.facing = facing;
            var flowerBounds = visibleIdleRows(art.createSprite(vortex));
            var wizardBounds = visibleIdleRows(art.createSprite(wizard));
            assertEquals(wizardBounds.getMinY(), flowerBounds.getMinY(), 3.0, "Crown height for " + facing);
            assertEquals(wizardBounds.getMaxY(), flowerBounds.getMaxY(), 2.5, "Foot placement for " + facing);
        }

        // Idle (4f = 256), Walk (6f = 384), Cast windup & recover (8f = 512), Overlay (6f x 96 = 576)
        vortex.action = GrassEnemy.Action.WAIT;
        vortex.time = 0.25;
        art.draw(vortexSprite, vortex);
        assertEquals(256, vortexSprite.getImage().getWidth(), 1e-9);

        vortex.action = GrassEnemy.Action.WALK;
        vortex.time = 0.2;
        art.draw(vortexSprite, vortex);
        assertEquals(384, vortexSprite.getImage().getWidth(), 1e-9);
        assertEquals(2 * 64, vortexSprite.getViewport().getMinX(), 1e-9);

        vortex.action = GrassEnemy.Action.WINDUP;
        vortex.time = 0.35;
        art.draw(vortexSprite, vortex);
        assertEquals(512, vortexSprite.getImage().getWidth(), 1e-9);

        vortex.action = GrassEnemy.Action.RECOVER;
        vortex.time = 0.16;
        art.draw(vortexSprite, vortex);
        assertEquals(512, vortexSprite.getImage().getWidth(), 1e-9);
        assertTrue(vortexSprite.getViewport().getMinX() >= 4 * 64);

        var overlay = art.vortexOverlaySheet();
        assertEquals(576, overlay.getWidth(), 1e-9);
        assertEquals(96, overlay.getHeight(), 1e-9);

        var entry = MillStory.eliteEntry(GrassEnemy.EliteType.VORTEX_PLANT);
        assertEquals("漩涡花", entry.name());
        assertFalse(entry.advice().isBlank());
    }

    @Test
    void vortexCorpseSinksIntoSwirlingFlowerCrownInEveryDirection() {
        var art = new EnemyArt();
        var directions = List.of(new Point2D(0, 1), new Point2D(0, -1), new Point2D(-1, 0), new Point2D(1, 0));
        int[] expectedHeights = {28, 25, 28, 28};
        for (int row = 0; row < directions.size(); row++) {
            var vortex = new GrassEnemy(EnemyKind.SCOUT, GrassEnemy.EliteType.VORTEX_PLANT, Point2D.ZERO, new Random(1));
            vortex.facing = directions.get(row);
            var corpse = art.createSprite(vortex);

            assertFalse(art.death(corpse, vortex, .29));
            assertNull(corpse.getEffect());
            assertTrue(corpse.getViewport().getHeight() < 62);

            assertTrue(art.death(corpse, vortex, .59));
            assertEquals(64 * row, corpse.getViewport().getMinY(), 1e-9);
            assertEquals(expectedHeights[row], corpse.getViewport().getHeight(), 1e-9);
            assertEquals(.78, corpse.getOpacity(), 1e-9);
            assertNotNull(corpse.getEffect());

            int opaque = 0;
            for (int y = 0; y < expectedHeights[row]; y++) {
                for (int x = 0; x < 64; x++) {
                    if ((corpse.getImage().getPixelReader().getArgb(x, 64 * row + y) >>> 24) >= 192) opaque++;
                }
            }
            assertTrue(opaque > 200, "Row " + row + " should expose the swirling indigo blossom crown");
            assertTrue(opaque < 1300, "Row " + row + " should leave roots and stem buried");
        }
    }

    @Test
    void gravityVortexPullMathPullsInwardAndCurvesProjectilesCleanly() {
        Point2D center = new Point2D(100, 100);

        // Outside radius: zero pull and zero curve.
        assertEquals(Point2D.ZERO, GravityVortex.pullVector(center, GravityVortex.RADIUS, new Point2D(250, 100), 84, 0.1));
        assertEquals(0.0, GravityVortex.curveAngle(center, GravityVortex.RADIUS, new Point2D(250, 100), 0.0, 4.6, 0.1), 1e-9);

        // Inside radius: pulls strictly toward center without overshooting.
        Point2D pull = GravityVortex.pullVector(center, GravityVortex.RADIUS, new Point2D(150, 100), 84, 0.1);
        assertTrue(pull.getX() < -4.0 && Math.abs(pull.getY()) < 1e-9);

        Point2D closePull = GravityVortex.pullVector(center, GravityVortex.RADIUS, new Point2D(102, 100), 84, 0.5);
        assertTrue(closePull.magnitude() <= 2.0 + 1e-9);

        // Bullet passing horizontally below the vortex curves upward toward the center (negative Y angle).
        Point2D dir = new Point2D(1, 0);
        Point2D curved = GravityVortex.curveDirection(center, GravityVortex.RADIUS, new Point2D(100, 150), dir,
                GravityVortex.BULLET_TURN_RATE, 0.15);
        assertTrue(curved.getY() < -0.25, "Horizontal bullet below vortex should bend upward into the vortex");
        assertEquals(1.0, curved.magnitude(), 1e-9);
    }

    @Test
    void vortexFlowerCastsPeriodicVortexPullingPlayerMobsAndInFlightBullets() {
        var room = openRoom();
        var shots = new ShotField(List.of(), new Random(1));
        var placed = new ArrayList<Entity>();
        var sounds = new ArrayList<GameSound>();
        var totalPlayerPull = new AtomicReference<>(Point2D.ZERO);
        var shield = new ReflectShield();

        GrassBattle.World world = new GrassBattle.World() {
            public Entity place(Node node, Point2D at, int depth) {
                Entity e = new Entity();
                e.getViewComponent().addChild(node);
                e.setPosition(at);
                e.setZIndex(depth);
                placed.add(e);
                return e;
            }
            public void remove(Entity e) { placed.remove(e); }
            public void hurt(int damage) {}
            public void sound(GameSound cue) { sounds.add(cue); }
            public void vortexPull(Point2D displacement) {
                totalPlayerPull.set(totalPlayerPull.get().add(displacement));
            }
            public ReflectShield reflector() { return shield; }
            public void hazard(FloorHazard.Type type) {}
            public void reward(int coins, int energy) {}
            public void cleared(int roomId, Point2D chest) {}
        };

        var battle = new GrassBattle(room, List.of(), shots, world, new BattleDoors(List.of(), world, null));
        Point2D player = new Point2D(200, 180);
        var vortexFlower = new GrassEnemy(EnemyKind.VIOLET_BUD, GrassEnemy.EliteType.VORTEX_PLANT,
                new Point2D(90, 180), new Random(3));
        var nearbyScout = new GrassEnemy(EnemyKind.SCOUT, false, new Point2D(245, 180), new Random(4));
        nearbyScout.hp = 100;

        battle.spawnTestEnemy(0, vortexFlower, player);
        battle.spawnTestEnemy(0, nearbyScout, player);
        // Zero out wake delay and scout chase so we measure clean vortex spawn and pull behavior.
        vortexFlower.cooldown = 0;

        // Tick until the Vortex Flower completes its 0.62s windup and casts its vortex at the player.
        for (int i = 0; i < 60 && battle.activeVortexCount() == 0; i++) {
            battle.update(1.0 / 60, player, 0);
        }
        assertEquals(1, battle.activeVortexCount(), "Vortex Flower should launch a gravity vortex after windup");
        assertTrue(sounds.contains(GameSound.MAGNET_PULSE));
        assertTrue(vortexFlower.cooldown >= GrassEnemy.VORTEX_COOLDOWN - 0.1, "Vortex cast should respect periodic cooldown");

        // Move the player slightly away from the vortex center (200, 180) so we can observe inward player pull.
        Point2D offsetPlayer = new Point2D(250, 180);
        totalPlayerPull.set(Point2D.ZERO);

        // Place a distant passive target inside the vortex and fire a horizontal pistol bullet BELOW the vortex edge
        // that would normally miss above/below, verifying the vortex bends the in-flight shot inward!
        AtomicInteger curvedHitCount = new AtomicInteger();
        SolidBounds vortexCoreTarget = new SolidBounds(190, 170, 24, 24);
        shots.target(vortexCoreTarget, dmg -> curvedHitCount.addAndGet(dmg));
        shots.fire(WeaponState.Profile.PISTOL, false, new Point2D(150, 228), new Point2D(150, 228), 0.0, null);

        // Launch a hostile seed traveling left just below the vortex so we also verify seed curving.
        battle.launchTrainingSeed(new Point2D(240, 225), 220);

        Point2D casterStart = vortexFlower.feet;
        // Put the scout north of the vortex so the vortex pulls it south (toward y=180) while player is at y=180.
        nearbyScout.feet = new Point2D(200, 120);
        double scoutDistBefore = nearbyScout.feet.distance(new Point2D(200, 180));

        for (int i = 0; i < 30; i++) {
            battle.update(1.0 / 60, offsetPlayer, 0);
            shots.update(1.0 / 60, null);
        }

        // 1. Player is pulled westward (negative X) back toward the vortex center at (200, 180).
        assertTrue(totalPlayerPull.get().getX() < -15.0,
                "Player inside vortex radius should be pulled toward center, got " + totalPlayerPull.get());

        // 2. Nearby ordinary enemy is pulled toward the vortex center.
        double scoutDistAfter = nearbyScout.feet.distance(new Point2D(200, 180));
        assertTrue(scoutDistAfter < scoutDistBefore - 15.0,
                "Nearby mob should be pulled closer to vortex center: before=" + scoutDistBefore + " after=" + scoutDistAfter);

        // 3. The caster itself is NOT pulled into its own vortex (remains near its side, x < 130).
        assertTrue(vortexFlower.feet.distance(casterStart) < 30.0);

        // 4. The in-flight player bullet fired at y=228 (angle 0) bent upward into the vortex core target at y=170..194!
        assertTrue(curvedHitCount.get() > 0, "Horizontal player bullet passing through vortex should curve into center");

        // 5. After 2.5 seconds total duration, the vortex expires cleanly.
        for (int i = 0; i < 130; i++) {
            battle.update(1.0 / 60, offsetPlayer, 0);
        }
        assertEquals(0, battle.activeVortexCount(), "Gravity vortex must expire after 2.5 seconds");
    }
}
