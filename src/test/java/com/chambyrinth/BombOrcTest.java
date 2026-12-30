package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import com.chambyrinth.GrassEnemy.Affix;
import com.chambyrinth.GrassEnemy.EliteType;
import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class BombOrcTest {
    @BeforeAll static void startFx() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) {}
    }

    private static RoomNode arenaRoom() {
        return new RoomNode(0, RoomKind.COMBAT, 0, 0,
                new RoomTemplate("bomb-orc-arena", RoomShape.RECTANGLE, 32, 24, List.of(),
                        new RoomTemplate.Point(0, 0), List.of()), new EnumMap<>(DoorSide.class));
    }

    private static final class StubWorld implements GrassBattle.World {
        final List<Entity> entities = new ArrayList<>();
        final List<GameSound> sounds = new ArrayList<>();
        final List<String> hurtSources = new ArrayList<>();
        final ReflectShield shield = new ReflectShield();
        int playerDamage;
        int slamCount;
        int reflectedCount;
        int absorbedCount;
        int defeats;
        int environmentalDefeats;

        @Override public Entity place(Node node, Point2D at, int depth) {
            Entity e = new Entity();
            e.getViewComponent().addChild(node);
            e.setPosition(at);
            e.setZIndex(depth);
            entities.add(e);
            return e;
        }
        @Override public void remove(Entity e) { entities.remove(e); }
        @Override public void hurt(int damage) { playerDamage += damage; }
        @Override public void hurt(int damage, String source) {
            playerDamage += damage;
            hurtSources.add(source);
        }
        @Override public void sound(GameSound cue) { sounds.add(cue); }
        @Override public void slamImpact() { slamCount++; }
        @Override public void absorbed(Point2D at) { absorbedCount++; }
        @Override public void reflected(Point2D at, ReflectShield.ContactResult result) { reflectedCount++; }
        @Override public void enemyDefeated() { defeats++; }
        @Override public void enemyDefeated(Point2D at, boolean burning, boolean environmental) {
            defeats++;
            if (environmental) environmentalDefeats++;
        }
        @Override public ReflectShield reflector() { return shield; }
        @Override public void hazard(FloorHazard.Type type) {}
        @Override public void reward(int coins, int energy) {}
        @Override public void cleared(int roomId, Point2D chest) {}
    }

    @Test void bombOrcStatsAndLoop2AffixExcludesExplosive() {
        var mob = new GrassEnemy(EnemyKind.SCOUT, EliteType.BOMB_ORC, Point2D.ZERO, new Random(1));
        assertTrue(mob.elite);
        assertTrue(mob.isBombElite());
        assertTrue(mob.hasRangedAttack());
        assertTrue(mob.throwsBomb());
        assertFalse(mob.throwsAxe());
        assertFalse(mob.isFuseLit());
        assertEquals(24, mob.maxHp(), 1e-9);
        assertEquals(GrassEnemy.BOMB_ORC_SPEED, mob.movementSpeed(), 1e-9);
        assertEquals(GrassEnemy.BOMB_ORC_THROW_RANGE, mob.attackRange(), 1e-9);
        assertEquals(0, mob.meleeAttackRange(), 1e-9);

        var loop2Mob = new GrassEnemy(EnemyKind.RED_BUD, EliteType.BOMB_ORC, Point2D.ZERO, new Random(2),
                CampaignLoop.SECOND.enemyHealthMultiplier(), Affix.SWIFT);
        assertEquals(34, loop2Mob.maxHp(), 1e-9);
        assertEquals(GrassEnemy.BOMB_ORC_SPEED * 1.25, loop2Mob.movementSpeed(), 1e-9);

        var seen = EnumSet.noneOf(Affix.class);
        var rng = new Random(7);
        for (int i = 0; i < 200; i++) {
            Affix rolled = Affix.roll(CampaignLoop.SECOND, EliteType.BOMB_ORC, rng);
            assertNotEquals(Affix.EXPLOSIVE, rolled, "Bomb Orc must never roll EXPLOSIVE affix");
            assertNotEquals(Affix.NONE, rolled);
            seen.add(rolled);
        }
        assertEquals(EnumSet.of(Affix.SWIFT, Affix.MIRROR, Affix.FRENZIED), seen);
        assertEquals(Affix.NONE, Affix.roll(CampaignLoop.FIRST, EliteType.BOMB_ORC, rng));
    }

    @Test void thrownBombBypassesShieldHurtsOnlyPlayerAndTriggersCratesAndMushrooms() {
        var world = new StubWorld();
        var walls = new ArrayList<SolidBounds>();
        var shots = new ShotField(walls);
        var doors = new BattleDoors(walls, world, new WritableImage(48, 160));
        var battle = new GrassBattle(arenaRoom(), walls, shots, world, doors);

        Point2D player = new Point2D(120, 0);
        var bombOrc = new GrassEnemy(EnemyKind.SCOUT, EliteType.BOMB_ORC, Point2D.ZERO, new Random(3));
        var ally = new GrassEnemy(EnemyKind.GUARD, false, player.add(10, 0), new Random(4));
        ally.cooldown = 30;
        double allyInitialHp = ally.hp;

        var crate = new SolidBounds(player.getX() + 12, player.getY() - 8, 16, 16);
        walls.add(crate);
        var crateBroken = new AtomicBoolean();
        shots.onCrateHit(crate, () -> {
            walls.remove(crate);
            shots.forgetWall(crate);
            crateBroken.set(true);
        });

        var mushroom = new SolidBounds(player.getX() - 18, player.getY() - 10, 20, 20);
        var mushroomTriggered = new AtomicBoolean();
        shots.onBlastPlateHit(mushroom, () -> {
            shots.forgetPlate(mushroom);
            mushroomTriggered.set(true);
        });

        battle.addTrainingEnemy(0, bombOrc, player);
        battle.addTrainingEnemy(0, ally, player);
        bombOrc.arrival = 0;
        bombOrc.cooldown = 0;
        ally.arrival = 0;
        ally.cooldown = 30;

        // Advance until Bomb Orc finishes windup and throws a bomb.
        boolean launched = false;
        for (int i = 0; i < 60 && !launched; i++) {
            battle.update(1. / 60, player, 0);
            if (battle.bombMissileCount() > 0) launched = true;
        }
        assertTrue(launched, "Bomb Orc should throw a lobbed bomb");

        // Raise reflect shield continuously while the bomb lands — thrown bombs cannot be parried/blocked.
        assertTrue(world.shield.start(new Point2D(-1, 0), false));
        for (int i = 0; i < 60 && battle.bombMissileCount() > 0; i++) {
            world.shield.advance(1. / 60);
            battle.update(1. / 60, player, 0);
        }
        assertEquals(0, battle.bombMissileCount());
        assertEquals(0, world.reflectedCount, "Lobbed bombs must not be reflected");
        assertEquals(0, world.absorbedCount, "Lobbed bombs must not be absorbed by shield");
        assertEquals(1, world.playerDamage, "Thrown bomb deals 1 damage to player");
        assertEquals(List.of("BOMB_ORC"), world.hurtSources);
        assertEquals(allyInitialHp, ally.hp, 1e-9, "Thrown bomb must deal 0 damage to other monsters");
        assertTrue(crateBroken.get(), "Thrown bomb must break wooden crates");
        assertTrue(mushroomTriggered.get(), "Thrown bomb must trigger poison mushrooms");
    }

    @Test void lowHpIgnitesThreeSecondFuseSpeedsUpAndDetonatesDealingThreeToPlayerAndTenToMobs() {
        var world = new StubWorld();
        var walls = new ArrayList<SolidBounds>();
        var shots = new ShotField(walls);
        var doors = new BattleDoors(walls, world, new WritableImage(48, 160));
        var battle = new GrassBattle(arenaRoom(), walls, shots, world, doors);

        Point2D player = new Point2D(120, 0);
        var bombOrc = new GrassEnemy(EnemyKind.SCOUT, EliteType.BOMB_ORC, Point2D.ZERO, new Random(5));
        var sturdyAlly = new GrassEnemy(EnemyKind.GUARD, false, new Point2D(105, 16), new Random(6));
        var fragileAlly = new GrassEnemy(EnemyKind.SCOUT, false, new Point2D(105, -16), new Random(7));
        sturdyAlly.cooldown = 30;
        fragileAlly.cooldown = 30;
        sturdyAlly.hp = 14;
        fragileAlly.hp = 8;

        battle.addTrainingEnemy(0, bombOrc, player);
        battle.addTrainingEnemy(0, sturdyAlly, player);
        battle.addTrainingEnemy(0, fragileAlly, player);
        bombOrc.arrival = 0;
        sturdyAlly.arrival = 0;
        sturdyAlly.cooldown = 30;
        fragileAlly.arrival = 0;
        fragileAlly.cooldown = 30;

        // Drop Bomb Orc from 24 HP to 8 HP (<= 35%) to ignite the 3s fuse.
        shots.damageOwner(bombOrc, 16);
        assertEquals(8, bombOrc.hp, 1e-9);
        assertTrue(bombOrc.isFuseLit());
        assertFalse(bombOrc.throwsBomb());
        assertFalse(bombOrc.hasRangedAttack());
        assertEquals(GrassEnemy.BOMB_ORC_FUSE_SPEED, bombOrc.movementSpeed(), 1e-9);
        assertEquals(GrassEnemy.BOMB_ORC_FUSE_SECONDS, bombOrc.fuseRemaining(), 1e-9);
        assertTrue(world.sounds.contains(GameSound.WARNING));

        // Add destructible crate & mushroom near the player where the chasing Bomb Orc will detonate.
        var crate = new SolidBounds(player.getX() - 10, player.getY() + 24, 16, 16);
        walls.add(crate);
        var crateBroken = new AtomicBoolean();
        shots.onCrateHit(crate, () -> {
            walls.remove(crate);
            shots.forgetWall(crate);
            crateBroken.set(true);
        });
        var mushroom = new SolidBounds(player.getX() - 12, player.getY() - 32, 20, 20);
        var mushroomTriggered = new AtomicBoolean();
        shots.onBlastPlateHit(mushroom, () -> {
            shots.forgetPlate(mushroom);
            mushroomTriggered.set(true);
        });

        // Advance 2.5s: Bomb Orc rushes toward player, throws no bombs, has not exploded yet.
        for (int i = 0; i < 150; i++) battle.update(1. / 60, player, 0);
        assertTrue(bombOrc.feet.getX() > 80, "Fused Bomb Orc should rush rapidly toward player");
        assertEquals(0, battle.bombMissileCount(), "Fused Bomb Orc must stop throwing bombs");
        assertEquals(0, world.playerDamage);

        // Advance remaining 0.55s: fuse hits 0 and detonates.
        for (int i = 0; i < 35; i++) battle.update(1. / 60, player, 0);
        assertEquals(0, bombOrc.hp, 1e-9);
        assertTrue(world.sounds.contains(GameSound.EXPLOSION));
        assertTrue(world.slamCount >= 1);
        assertEquals(3, world.playerDamage, "Self-destruct deals 3 damage to player");
        assertEquals(4, sturdyAlly.hp, 1e-9, "Self-destruct deals 10 HP damage to other monsters");
        assertEquals(0, fragileAlly.hp, 1e-9, "10 HP self-destruct kills 8 HP monster");
        assertEquals(1, world.environmentalDefeats, "Monster killed by Bomb Orc blast counts as trap kill");
        assertTrue(crateBroken.get());
        assertTrue(mushroomTriggered.get());
    }

    @Test void optionBKillingDuringFuseDetonatesImmediatelyWhileHighHpOneShotDoesNot() {
        // Case A: Fuse already lit -> killing early triggers immediate detonation on the spot.
        var worldA = new StubWorld();
        var wallsA = new ArrayList<SolidBounds>();
        var shotsA = new ShotField(wallsA);
        var doorsA = new BattleDoors(wallsA, worldA, new WritableImage(48, 160));
        var battleA = new GrassBattle(arenaRoom(), wallsA, shotsA, worldA, doorsA);

        Point2D player = new Point2D(40, 0);
        var bombOrcA = new GrassEnemy(EnemyKind.SCOUT, EliteType.BOMB_ORC, Point2D.ZERO, new Random(8));
        var allyA = new GrassEnemy(EnemyKind.GUARD, false, new Point2D(25, 0), new Random(9));
        allyA.cooldown = 30;
        allyA.hp = 12;
        battleA.addTrainingEnemy(0, bombOrcA, player);
        battleA.addTrainingEnemy(0, allyA, player);
        allyA.cooldown = 30;

        shotsA.damageOwner(bombOrcA, 16); // 24 -> 8 HP, ignites 3s fuse
        assertTrue(bombOrcA.isFuseLit());
        battleA.update(.2, player, 0);
        assertEquals(0, worldA.playerDamage);

        // Shoot him dead with ~2.8s remaining on fuse -> immediate detonation!
        shotsA.damageOwner(bombOrcA, 8);
        assertEquals(0, bombOrcA.hp, 1e-9);
        assertTrue(worldA.sounds.contains(GameSound.EXPLOSION));
        assertEquals(3, worldA.playerDamage);
        assertEquals(2, allyA.hp, 1e-9);

        // Case B: One-shot killed from >35% HP before fuse ignites -> dies cleanly without self-destructing.
        var worldB = new StubWorld();
        var wallsB = new ArrayList<SolidBounds>();
        var shotsB = new ShotField(wallsB);
        var doorsB = new BattleDoors(wallsB, worldB, new WritableImage(48, 160));
        var battleB = new GrassBattle(arenaRoom(), wallsB, shotsB, worldB, doorsB);

        var bombOrcB = new GrassEnemy(EnemyKind.SCOUT, EliteType.BOMB_ORC, Point2D.ZERO, new Random(10));
        var allyB = new GrassEnemy(EnemyKind.GUARD, false, new Point2D(25, 0), new Random(11));
        allyB.cooldown = 30;
        allyB.hp = 12;
        battleB.addTrainingEnemy(0, bombOrcB, player);
        battleB.addTrainingEnemy(0, allyB, player);
        allyB.cooldown = 30;

        shotsB.damageOwner(bombOrcB, 30); // Instant kill from full HP
        assertEquals(0, bombOrcB.hp, 1e-9);
        assertFalse(bombOrcB.isFuseLit());
        assertFalse(worldB.sounds.contains(GameSound.EXPLOSION));
        assertEquals(0, worldB.playerDamage);
        assertEquals(12, allyB.hp, 1e-9);
    }

    @Test void chainDetonationBetweenTwoFusedBombOrcsResolvesCleanlyOnceEach() {
        var world = new StubWorld();
        var walls = new ArrayList<SolidBounds>();
        var shots = new ShotField(walls);
        var doors = new BattleDoors(walls, world, new WritableImage(48, 160));
        var battle = new GrassBattle(arenaRoom(), walls, shots, world, doors);

        Point2D safePlayer = new Point2D(200, 0);
        var orcA = new GrassEnemy(EnemyKind.SCOUT, EliteType.BOMB_ORC, Point2D.ZERO, new Random(12));
        var orcB = new GrassEnemy(EnemyKind.SCOUT, EliteType.BOMB_ORC, new Point2D(40, 0), new Random(13));
        var tank = new GrassEnemy(EnemyKind.GUARD, EliteType.ARMORED_GOBLIN, new Point2D(20, 20), new Random(14));
        tank.cooldown = 30;

        battle.addTrainingEnemy(0, orcA, safePlayer);
        battle.addTrainingEnemy(0, orcB, safePlayer);
        battle.addTrainingEnemy(0, tank, safePlayer);
        tank.cooldown = 30;

        shots.damageOwner(orcA, 18); // 24 -> 6 HP (fuse lit)
        shots.damageOwner(orcB, 18); // 24 -> 6 HP (fuse lit)
        assertTrue(orcA.isFuseLit());
        assertTrue(orcB.isFuseLit());

        // Killing orcA triggers 10 HP blast -> kills orcB -> orcB chain-detonates for another 10 HP!
        shots.damageOwner(orcA, 6);
        assertEquals(0, orcA.hp, 1e-9);
        assertEquals(0, orcB.hp, 1e-9);
        assertEquals(4, tank.hp, 1e-9, "Tank (24 HP) should take 10 + 10 = 20 damage from chain blast");
        assertEquals(0, world.playerDamage, "Player outside 80px blast radius takes 0 damage");
        long explosions = world.sounds.stream().filter(s -> s == GameSound.EXPLOSION).count();
        assertEquals(2, explosions, "Each fused Bomb Orc detonates exactly once");
    }

    @Test void bombOrcArtAndBestiaryLoadCleanlyInAllStatesAndDirections() {
        var art = new EnemyArt();
        var mob = new GrassEnemy(EnemyKind.SCOUT, EliteType.BOMB_ORC, Point2D.ZERO, new Random(15));
        ImageView sprite = art.createSprite(mob);
        assertEquals(96, sprite.getFitWidth(), 1e-9);
        assertEquals(96, sprite.getFitHeight(), 1e-9);

        var directions = List.of(new Point2D(0, 1), new Point2D(0, -1), new Point2D(-1, 0), new Point2D(1, 0));
        for (int row = 0; row < directions.size(); row++) {
            mob.facing = directions.get(row);
            for (var action : List.of(GrassEnemy.Action.WAIT, GrassEnemy.Action.WALK,
                    GrassEnemy.Action.WINDUP, GrassEnemy.Action.RECOVER)) {
                mob.action = action;
                mob.time = .25;
                art.draw(sprite, mob);
                assertNotNull(sprite.getImage());
                assertEquals(64 * row, sprite.getViewport().getMinY(), 1e-9);
            }
        }

        // Fuse run sheet (512x256, 8 frames)
        mob.hp = 6;
        assertTrue(mob.igniteBombFuseIfLow());
        for (int row = 0; row < directions.size(); row++) {
            mob.facing = directions.get(row);
            mob.time = .35;
            art.draw(sprite, mob);
            assertEquals(512, sprite.getImage().getWidth(), 1e-9);
            assertEquals(256, sprite.getImage().getHeight(), 1e-9);
            assertEquals(64 * row, sprite.getViewport().getMinY(), 1e-9);
        }

        // Death sheet (512x256, 8 frames)
        assertFalse(art.death(sprite, mob, .1));
        assertTrue(art.death(sprite, mob, .6));
        assertEquals(.78, sprite.getOpacity(), 1e-9);

        // Thrown bomb sprite sheet (64x16, 4 frames)
        ImageView bombView = art.createThrownBombSprite();
        assertEquals(64, bombView.getImage().getWidth(), 1e-9);
        assertEquals(16, bombView.getImage().getHeight(), 1e-9);
        for (int f = 0; f < 4; f++) {
            art.setThrownBombFrame(bombView, f);
            assertEquals(16 * f, bombView.getViewport().getMinX(), 1e-9);
        }

        // Bestiary entry & portrait render
        var entry = MillStory.eliteEntry(EliteType.BOMB_ORC);
        assertEquals("炸药背包兽人", entry.name());
        assertFalse(entry.advice().isBlank());
        var canvas = new Canvas(88, 88);
        BestiaryPanel.drawEnemy(canvas.getGraphicsContext2D(), art, EnemyKind.RED_BUD, EliteType.BOMB_ORC, 0, 0, 88);
    }
}
