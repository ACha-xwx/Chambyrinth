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
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class ShieldOrcTest {
    @BeforeAll static void init() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
    }

    private static RoomNode room(int id) {
        return new RoomNode(id, RoomKind.COMBAT, 0, 0,
                new RoomTemplate("shield-arena", RoomShape.RECTANGLE, 32, 24, List.of(),
                        new RoomTemplate.Point(0, 0), List.of()),
                new EnumMap<>(DoorSide.class));
    }

    private static ArenaGrid arena(List<SolidBounds> walls) {
        return new ArenaGrid(room(0), walls);
    }

    private record Harness(GrassBattle battle, ShotField shots, List<GameSound> sounds,
                           int[] playerHits, List<SolidBounds> walls) {}

    private static Harness harness(List<SolidBounds> walls) {
        var mutableWalls = new ArrayList<>(walls);
        var shots = new ShotField(mutableWalls, new Random(7));
        var sounds = new ArrayList<GameSound>();
        int[] playerHits = {0};
        var world = new GrassBattle.World() {
            @Override public Entity place(Node node, Point2D at, int depth) {
                var e = new Entity();
                e.getViewComponent().addChild(node);
                e.setPosition(at);
                return e;
            }
            @Override public void remove(Entity e) {}
            @Override public void hurt(int damage) { playerHits[0] += damage; }
            @Override public void sound(GameSound cue) { sounds.add(cue); }
            @Override public ReflectShield reflector() { return new ReflectShield(); }
            @Override public void hazard(FloorHazard.Type type) {}
            @Override public void reward(int coins, int energy) {}
            @Override public void cleared(int roomId, Point2D chest) {}
        };
        var doors = new BattleDoors(mutableWalls, world, null);
        var battle = new GrassBattle(room(0), mutableWalls, shots, world, doors);
        return new Harness(battle, shots, sounds, playerHits, mutableWalls);
    }

    @Test void shieldedOrcHas16HpNeverSpawnsEliteCannotAttackAndTurnsSlowly() {
        for (var type : GrassEnemy.EliteType.values()) {
            var mob = new GrassEnemy(EnemyKind.SHIELD_ORC, type, Point2D.ZERO, new Random(1),
                    1, GrassEnemy.Affix.MIRROR);
            assertFalse(mob.elite, "shield orc must remain an ordinary frontline enemy");
            assertEquals(GrassEnemy.EliteType.NONE, mob.eliteType);
            assertEquals(GrassEnemy.Affix.NONE, mob.affix);
            assertEquals(16, mob.hp, 1e-9);
            assertTrue(mob.shieldIntact());
        }

        var grid = arena(List.of());
        var mob = new GrassEnemy(EnemyKind.SHIELD_ORC, false, Point2D.ZERO);
        mob.wake(new Point2D(40, 0), 0);
        assertEquals(1, mob.facing.getX(), 1e-3);
        assertEquals(0, mob.attackRange(), 1e-9);
        assertEquals(0, mob.meleeAttackRange(), 1e-9);
        assertEquals(62, mob.movementSpeed(), 1e-9);

        // Even standing right in front of the player for 2 seconds, shielded form never attacks!
        boolean struck = false;
        for (int i = 0; i < 120; i++) {
            struck |= mob.update(1. / 60, grid, new Point2D(20, 0), Point2D.ZERO, List.of());
            assertNotEquals(GrassEnemy.Action.WINDUP, mob.action);
        }
        assertFalse(struck, "shielded orc cannot attack while holding its wooden door");

        // Player dashes behind (-X): facing rotates slowly rather than snapping 180 degrees.
        mob.update(.25, grid, new Point2D(-40, 0), Point2D.ZERO, List.of());
        assertTrue(mob.facing.getX() > .7, "shielded orc turns slowly so player can backstab, facing=" + mob.facing);
        assertTrue(mob.isBackstabHit(new Point2D(1, 0)), "shot from behind hits exposed back");
        assertTrue(mob.blocksFrontHit(new Point2D(-1, 0)), "shot from front still hits wooden door");
    }

    @Test void reflectedNestSeedMustReachTheOrcBeforePlanting() {
        for (boolean front : new boolean[]{true, false}) {
            var h = harness(List.of());
            var guns = new WeaponState();
            assertTrue(guns.install(WeaponMod.SHIELD_RESONANCE));
            assertTrue(guns.install(WeaponMod.PARASITE));
            guns.shieldFull(true);
            h.shots.mods.weapons = guns;
            var links = new ArrayList<ModLink>();
            h.shots.mods.discovered = links::add;
            var orc = new GrassEnemy(EnemyKind.SHIELD_ORC, false, new Point2D(60, 0));
            h.battle.spawnTestEnemy(0, orc, front ? Point2D.ZERO : new Point2D(100, 0));
            double before = orc.hp;
            h.battle.launchTrainingSeed(new Point2D(28, -10), 200);
            assertTrue(h.battle.updateTrainingSeeds(0, .05, Point2D.ZERO));
            assertFalse(h.battle.updateTrainingSeeds(0, .24, Point2D.ZERO));
            assertEquals(front, h.sounds.contains(GameSound.SHIELD_BLOCK));
            assertEquals(!front, orc.hp < before);
            assertEquals(front ? List.of() : List.of(ModLink.NEST), links);
            assertEquals(0, h.playerHits[0]);
        }
    }

    @Test void frontOrdinaryShotsDeflectWithSparksWhileBackstabAndRicochetDealDoubleDamage() {
        var h = harness(List.of(new SolidBounds(95, -80, 16, 160)));
        Point2D orcPos = new Point2D(40, 0);
        Point2D playerInFront = new Point2D(-40, 0);
        h.battle.startTrainingFight(0, EnemyKind.SHIELD_ORC, List.of(orcPos), playerInFront, 16);
        // Settle emergence
        for (int i = 0; i < 25; i++) h.battle.update(1. / 60, playerInFront, 0);

        // Ordinary pistol shot into the front wooden door -> deflected with SHIELD_BLOCK, 0 damage!
        h.sounds.clear();
        h.shots.fire(ShotSpec.plain(WeaponState.Profile.PISTOL), false,
                playerInFront, playerInFront.add(10, -10), 0, null);
        for (int i = 0; i < 30; i++) h.shots.update(1. / 60, null);
        assertTrue(h.sounds.contains(GameSound.SHIELD_BLOCK), "front bullet should clang off the wooden door");
        assertFalse(h.sounds.contains(GameSound.ORC_HURT), "blocked front bullet must deal 0 damage");

        // Unscoped sniper also deflects off the front!
        h.sounds.clear();
        h.shots.fire(ShotSpec.plain(WeaponState.Profile.SNIPER), false,
                playerInFront, playerInFront.add(10, -10), 0, null, false);
        for (int i = 0; i < 30; i++) h.shots.update(1. / 60, null);
        assertTrue(h.sounds.contains(GameSound.SHIELD_BLOCK), "unscoped sniper should be blocked by the shield");
        assertFalse(h.sounds.contains(GameSound.ORC_HURT));

        // Direct flank shot from behind (-X direction into orc facing -X -> wait: orc faces -X toward playerInFront!)
        // Shooting from +X toward -X travels along (-1, 0), same direction as orc.facing (-1, 0) -> 2x backstab!
        Point2D behind = new Point2D(82, 0);
        h.sounds.clear();
        // Pistol damage = 4 + 1 character = 5; 2x backstab = 10 damage, so 2 backstab shots kill a 16 HP shield orc!
        for (int shot = 0; shot < 2; shot++) {
            h.shots.fire(ShotSpec.plain(WeaponState.Profile.PISTOL), false,
                    behind, behind.add(-6, -10), Math.PI, null);
            for (int i = 0; i < 30; i++) h.shots.update(1. / 60, null);
        }
        assertTrue(h.battle.enemyFeet().isEmpty(), "two 2x backstab pistol shots (20 dmg) should defeat 16 HP shield orc");

        // Verify wall-bounced RICOCHET shot wraps around to hit the shield orc's back for 2x damage!
        var h2 = harness(List.of(new SolidBounds(95, -80, 16, 160)));
        h2.battle.startTrainingFight(0, EnemyKind.SHIELD_ORC, List.of(orcPos), playerInFront, 16);
        for (int i = 0; i < 25; i++) h2.battle.update(1. / 60, playerInFront, 0);
        h2.sounds.clear();
        // Fire RICOCHET above the orc toward the back wall at x=95 (total dx~157, dy~24 -> 8.7 deg) so it bounces into its back.
        var ricochetSpec = new ShotSpec(WeaponState.Profile.PISTOL, WeaponMod.RICOCHET, null, 1, 440, false);
        h2.shots.fire(ricochetSpec, false, new Point2D(-10, -35), new Point2D(0, -35), Math.toRadians(8.7), null);
        for (int i = 0; i < 45; i++) h2.shots.update(1. / 60, null);
        assertFalse(h2.sounds.contains(GameSound.SHIELD_BLOCK), "bounced rear shot must bypass the front shield");
        assertTrue(h2.sounds.contains(GameSound.ORC_HURT), "wall-bounced ricochet shot should hit shield orc from behind");
    }

    @Test void scopedSniperPierceExplosionAndRotorBreakShieldIntoScoutClubForm() {
        // 1. Scoped sniper breaks wooden door in one shot and deals damage
        var h1 = harness(List.of());
        Point2D orcPos = new Point2D(60, 0);
        Point2D playerPos = new Point2D(-40, 0);
        h1.battle.startTrainingFight(0, EnemyKind.SHIELD_ORC, List.of(orcPos), playerPos, 16);
        for (int i = 0; i < 25; i++) h1.battle.update(1. / 60, playerPos, 0);
        h1.sounds.clear();
        h1.shots.fire(ShotSpec.plain(WeaponState.Profile.SNIPER), false,
                playerPos, playerPos.add(10, -10), 0, null, true);
        for (int i = 0; i < 30; i++) h1.shots.update(1. / 60, null);
        assertTrue(h1.sounds.contains(GameSound.SHIELD_BREAK), "scoped sniper must break wooden shield");
        assertTrue(h1.sounds.contains(GameSound.ORC_HURT), "scoped sniper must damage through the broken shield");

        // 2. Piercing mod breaks wooden door in one shot
        var h2 = harness(List.of());
        h2.battle.startTrainingFight(0, EnemyKind.SHIELD_ORC, List.of(orcPos), playerPos, 16);
        for (int i = 0; i < 25; i++) h2.battle.update(1. / 60, playerPos, 0);
        h2.sounds.clear();
        var pierceSpec = new ShotSpec(WeaponState.Profile.PISTOL, WeaponMod.PIERCE, null, 1, 440, false);
        h2.shots.fire(pierceSpec, false, playerPos, playerPos.add(10, -10), 0, null);
        for (int i = 0; i < 30; i++) h2.shots.update(1. / 60, null);
        assertTrue(h2.sounds.contains(GameSound.SHIELD_BREAK), "piercing shot must shatter wooden shield");

        // 3. Fire-barrel / blast explosion knocks off shield
        var h3 = harness(List.of());
        h3.battle.startTrainingFight(0, EnemyKind.SHIELD_ORC, List.of(orcPos), playerPos, 16);
        for (int i = 0; i < 25; i++) h3.battle.update(1. / 60, playerPos, 0);
        h3.sounds.clear();
        h3.battle.explodeNearby(0, orcPos.add(-12, 0), MeadowStudyRoom.BLAST_RADIUS, 6);
        assertTrue(h3.sounds.contains(GameSound.SHIELD_BREAK), "explosion must blow off wooden shield");

        // 4. Rotor blade knocks off shield
        var h4 = harness(List.of());
        h4.battle.startTrainingFight(0, EnemyKind.SHIELD_ORC, List.of(orcPos), playerPos, 16);
        for (int i = 0; i < 25; i++) h4.battle.update(1. / 60, playerPos, 0);
        h4.sounds.clear();
        h4.battle.bladeStrike(orcPos.add(-10, 0), 36, new HashMap<>(), 1.0);
        assertTrue(h4.sounds.contains(GameSound.SHIELD_BREAK), "rotor blade must shatter wooden shield");
    }

    @Test void unshieldedClubFormMatchesScoutStatsAndAttackBehaviorExactly() {
        var grid = arena(List.of());
        var mob = new GrassEnemy(EnemyKind.SHIELD_ORC, false, Point2D.ZERO);
        var scout = new GrassEnemy(EnemyKind.SCOUT, false, Point2D.ZERO);
        mob.wake(new Point2D(30, 0), 0);

        assertTrue(mob.breakShield());
        assertFalse(mob.shieldIntact());
        assertEquals(GrassEnemy.Action.SHIELD_BREAK, mob.action);
        // Once unshielded, all combat stats match SCOUT (Orc1) identically!
        assertEquals(scout.movementSpeed(), mob.movementSpeed(), 1e-9);
        assertEquals(scout.attackRange(), mob.attackRange(), 1e-9);
        assertEquals(scout.meleeAttackRange(), mob.meleeAttackRange(), 1e-9);
        assertEquals(scout.attackWindup(false), mob.attackWindup(false), 1e-9);
        assertEquals(scout.attackDamage(), mob.attackDamage());
        assertFalse(mob.blocksFrontHit(new Point2D(-1, 0)));
        assertFalse(mob.isBackstabHit(new Point2D(1, 0)));

        // Advance through shield-break stagger, then verify club melee swing connects like Orc1!
        boolean struck = false;
        for (int i = 0; i < 90 && !struck; i++) {
            struck = mob.update(1. / 60, grid, new Point2D(28, 0), Point2D.ZERO, List.of());
        }
        assertTrue(struck, "unshielded shield orc should swing its wooden club and strike");
        assertTrue(mob.meleeConnects(grid, new Point2D(28, 0)));
        assertEquals(EnemyKind.SCOUT.recovery, mob.cooldown, 1e-9);
    }

    @Test void allElevenShieldOrcAnimationSheetsLoadAcrossBothFormsAndFourDirections() {
        var art = new EnemyArt();
        var mob = new GrassEnemy(EnemyKind.SHIELD_ORC, false, Point2D.ZERO);
        ImageView sprite = art.createSprite(mob);
        var dirs = List.of(new Point2D(0, 1), new Point2D(0, -1), new Point2D(-1, 0), new Point2D(1, 0));

        // Shielded form animations: idle, walk, block, hurt, death
        for (var dir : dirs) {
            mob.facing = dir;
            for (var action : List.of(GrassEnemy.Action.WAIT, GrassEnemy.Action.WALK, GrassEnemy.Action.BLOCK)) {
                mob.action = action;
                mob.time = .10;
                art.draw(sprite, mob);
                assertNotNull(sprite.getImage());
                assertEquals(256, sprite.getImage().getHeight());
            }
            mob.action = GrassEnemy.Action.WAIT;
            mob.triggerHurtVisual();
            art.draw(sprite, mob);
            assertEquals(256, sprite.getImage().getWidth());

            var corpse = new ImageView();
            assertFalse(art.death(corpse, mob, 0));
            assertTrue(art.death(corpse, mob, 2));
            assertEquals(512, corpse.getImage().getWidth());
        }

        // Break shield -> shield_break + club_idle, club_walk, club_attack, club_hurt, club_death
        assertTrue(mob.breakShield());
        for (var dir : dirs) {
            mob.facing = dir;
            mob.action = GrassEnemy.Action.SHIELD_BREAK;
            mob.time = .15;
            art.draw(sprite, mob);
            assertEquals(384, sprite.getImage().getWidth());

            for (var action : List.of(GrassEnemy.Action.WAIT, GrassEnemy.Action.WALK,
                    GrassEnemy.Action.WINDUP, GrassEnemy.Action.RECOVER)) {
                mob.action = action;
                mob.time = .10;
                art.draw(sprite, mob);
                assertNotNull(sprite.getImage());
                if (action == GrassEnemy.Action.WINDUP || action == GrassEnemy.Action.RECOVER) {
                    assertEquals(512, sprite.getImage().getWidth(), "club_attack must be 8-frame 512x256 sheet");
                }
            }
            mob.action = GrassEnemy.Action.WAIT;
            mob.triggerHurtVisual();
            art.draw(sprite, mob);
            assertEquals(256, sprite.getImage().getWidth());

            var clubCorpse = new ImageView();
            assertFalse(art.death(clubCorpse, mob, 0));
            assertTrue(art.death(clubCorpse, mob, 2));
            assertEquals(512, clubCorpse.getImage().getWidth());
        }
    }

    @Test void normalRoomsRollFivePercentShieldOrcAndLilyAcolyteCoSpawn() {
        int trials = 4000;
        for (int stage = 2; stage <= 5; stage++) {
            int paired = 0;
            for (int seed = 0; seed < trials; seed++) {
                var roll = GrassBattle.rollWave(stage, 8, false, new Random(seed * 31L + stage));
                boolean hasShield = roll.kinds().contains(EnemyKind.SHIELD_ORC);
                boolean hasLily = false;
                for (int i = 0; i < roll.elites().length; i++) {
                    if (roll.elites()[i] == GrassEnemy.EliteType.LILY_ACOLYTE) {
                        hasLily = true;
                        assertNotEquals(EnemyKind.SHIELD_ORC, roll.kinds().get(i),
                                "shield orc itself must never become a Lily Acolyte elite");
                    }
                }
                if (hasShield && hasLily) paired++;
            }
            double rate = paired / (double) trials;
            assertTrue(rate >= .04 && rate <= .06,
                    "stage " + stage + " normal-room co-spawn rate should stay near 5%, got " + rate);
        }
        // Stage 1 and elite rooms never co-spawn Shield Orc + Lily Acolyte.
        for (int seed = 0; seed < 500; seed++) {
            var stage1 = GrassBattle.rollWave(1, 6, false, new Random(seed));
            assertFalse(stage1.kinds().contains(EnemyKind.SHIELD_ORC));
            var elite = GrassBattle.rollWave(3, 4, true, new Random(seed));
            assertFalse(elite.kinds().contains(EnemyKind.SHIELD_ORC));
        }
    }

    @Test void shieldOrcBodyguardsLilyAcolyteBlocksFrontalFireAndExposesFlank() {
        var h = harness(List.of());
        var lily = new GrassEnemy(EnemyKind.RED_BUD, GrassEnemy.EliteType.LILY_ACOLYTE,
                new Point2D(60, 0), new Random(1));
        var shield = new GrassEnemy(EnemyKind.SHIELD_ORC, false, new Point2D(60, 48));
        Point2D playerFront = new Point2D(-60, 0);
        h.battle.addTrainingEnemy(0, lily, playerFront);
        h.battle.addTrainingEnemy(0, shield, playerFront);

        // Let the shield orc walk into guard position between Lily Acolyte and the player.
        for (int i = 0; i < 150; i++) h.battle.update(1. / 60, playerFront, 0);

        assertTrue(shield.feet.getX() < lily.feet.getX() - 18,
                "shield orc must position itself between player and Lily Acolyte, shield=" + shield.feet + " lily=" + lily.feet);
        assertEquals(lily.feet.getY(), shield.feet.getY(), 8,
                "shield orc should align directly in front of Lily Acolyte along the player's line of fire");
        assertTrue(shield.facing.getX() < -.9, "shield orc should face the player while guarding");
        assertTrue(shield.feet.distance(lily.feet) <= 38, "shield orc should stay close to guard the Lily Acolyte");

        // Player fires straight at Lily Acolyte from the front -> Shield Orc intercepts & blocks with 0 damage to both!
        double lilyHpBefore = lily.hp;
        double shieldHpBefore = shield.hp;
        h.sounds.clear();
        h.shots.fire(ShotSpec.plain(WeaponState.Profile.PISTOL), false,
                playerFront, playerFront.add(10, -10), 0, null);
        for (int i = 0; i < 40; i++) h.shots.update(1. / 60, null);
        assertTrue(h.sounds.contains(GameSound.SHIELD_BLOCK), "bodyguard shield orc must block shots aimed at Lily");
        assertEquals(lilyHpBefore, lily.hp, 1e-9, "Lily Acolyte must take 0 damage behind the wooden door");
        assertEquals(shieldHpBefore, shield.hp, 1e-9, "Shield Orc must take 0 damage from blocked frontal shot");

        // Player flanks behind Lily Acolyte (+X): Shield Orc takes time to orbit & turn, leaving Lily open to direct fire!
        Point2D playerBehind = new Point2D(130, 0);
        for (int i = 0; i < 12; i++) h.battle.update(1. / 60, playerBehind, 0);
        assertTrue(shield.feet.getX() < lily.feet.getX(), "shield orc should not instantly teleport behind Lily");
        h.sounds.clear();
        h.shots.fire(ShotSpec.plain(WeaponState.Profile.PISTOL), false,
                playerBehind, playerBehind.add(-10, -10), Math.PI, null);
        for (int i = 0; i < 40; i++) h.shots.update(1. / 60, null);
        assertTrue(lily.hp < lilyHpBefore, "flanking behind the Lily Acolyte must bypass the shield orc");

        // Once the shield breaks, the orc abandons bodyguarding and rushes the player with its club!
        assertTrue(shield.breakShield());
        double distBefore = shield.feet.distance(playerBehind);
        for (int i = 0; i < 60; i++) h.battle.update(1. / 60, playerBehind, 0);
        assertTrue(shield.feet.distance(playerBehind) < distBefore - 20,
                "unshielded orc should leave bodyguard duty and rush the player; distBefore=" + distBefore
                        + " distAfter=" + shield.feet.distance(playerBehind)
                        + " shield=" + shield.feet + " lily=" + lily.feet
                        + " action=" + shield.action + " time=" + shield.time);
    }
}
