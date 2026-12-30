package com.chambyrinth;

import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.image.ImageView;
import java.util.EnumMap;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BoarChargeTest {
    @org.junit.jupiter.api.BeforeAll static void startFx() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) {}
    }

    private static ArenaGrid arena(List<SolidBounds> walls) {
        var room=new RoomNode(0,RoomKind.COMBAT,0,0,
                new RoomTemplate("boar-arena",RoomShape.RECTANGLE,32,24,List.of(),
                        new RoomTemplate.Point(0,0),List.of()),new EnumMap<>(DoorSide.class));
        return new ArenaGrid(room,walls);
    }

    @Test void boarHasTwiceTheFrontlineHealthAndWarnsBeforeCharging() {
        var boar=new GrassEnemy(EnemyKind.BOAR,false,Point2D.ZERO);
        assertEquals(24,boar.hp);
        assertEquals(12,EnemyKind.SCOUT.hp(false));
        assertEquals(2,boar.hp/EnemyKind.SCOUT.hp(false));
        boar.wake(new Point2D(120,0),0);
        var grid=arena(List.of());

        for(int tick=0;tick<60 && boar.action!=GrassEnemy.Action.WINDUP;tick++)
            boar.update(1./60,grid,new Point2D(120,0),Point2D.ZERO,List.of());
        assertEquals(GrassEnemy.Action.WINDUP,boar.action);
        assertFalse(boar.update(.59,grid,new Point2D(120,0),Point2D.ZERO,List.of()));
        assertEquals(GrassEnemy.Action.WINDUP,boar.action);
        boar.update(.02,grid,new Point2D(120,0),Point2D.ZERO,List.of());
        assertEquals(GrassEnemy.Action.CHARGE,boar.action);
        assertEquals(new Point2D(1,0),boar.facing);
    }

    @Test void wallImpactStunsAndExposesTheBoarUntilRecovery() {
        var boar=new GrassEnemy(EnemyKind.BOAR,false,new Point2D(247,0));
        boar.facing=new Point2D(1,0);
        boar.action=GrassEnemy.Action.CHARGE;
        var grid=arena(List.of());

        boar.update(1./60,grid,new Point2D(0,0),Point2D.ZERO,List.of());
        assertEquals(GrassEnemy.Action.STUN,boar.action);
        assertTrue(boar.chargeHitWall());
        assertTrue(boar.isVulnerable());
        assertEquals(2,boar.vulnerabilityMultiplier());
        boar.clearChargeEvents();

        boar.update(1.99,grid,new Point2D(0,0),Point2D.ZERO,List.of());
        assertTrue(boar.isVulnerable());
        boar.update(.02,grid,new Point2D(0,0),Point2D.ZERO,List.of());
        assertFalse(boar.isVulnerable());
        assertNotEquals(GrassEnemy.Action.STUN,boar.action);
    }

    @Test void playerCollisionEndsChargeAndShieldParryCreatesAnOpening() {
        var boar=new GrassEnemy(EnemyKind.BOAR,false,Point2D.ZERO);
        boar.facing=new Point2D(1,0);
        boar.action=GrassEnemy.Action.CHARGE;
        var grid=arena(List.of());
        boar.update(.25,grid,new Point2D(65,0),Point2D.ZERO,List.of());
        assertTrue(boar.chargeHitPlayer());
        assertEquals(GrassEnemy.Action.RECOVER,boar.action);
        boar.resolveChargePlayer(ReflectShield.Interception.PERFECT);
        assertEquals(GrassEnemy.Action.STUN,boar.action);
        assertTrue(boar.isVulnerable());
        assertEquals(2,boar.vulnerabilityMultiplier());
    }

    @Test void rotorBladeInterruptsChargeAndOpensTheSameWeakPoint() {
        var boar=new GrassEnemy(EnemyKind.BOAR,false,Point2D.ZERO);
        boar.facing=new Point2D(1,0);
        boar.action=GrassEnemy.Action.CHARGE;
        boar.pushFromBlade(new Point2D(-1,0),140);
        assertEquals(GrassEnemy.Action.STUN,boar.action);
        assertTrue(boar.chargeHitWall());
        assertTrue(boar.isVulnerable());
        assertEquals(2,boar.vulnerabilityMultiplier());
    }

    @Test void shieldBlockInterruptsWithoutOpeningTheWeakpoint() {
        var boar=new GrassEnemy(EnemyKind.BOAR,false,Point2D.ZERO);
        boar.facing=new Point2D(1,0);
        boar.action=GrassEnemy.Action.CHARGE;
        boar.update(.25,arena(List.of()),new Point2D(65,0),Point2D.ZERO,List.of());
        boar.resolveChargePlayer(ReflectShield.Interception.ABSORBED);
        assertEquals(GrassEnemy.Action.STUN,boar.action);
        assertFalse(boar.isVulnerable());
        boar.update(.46,arena(List.of()),Point2D.ZERO,Point2D.ZERO,List.of());
        assertNotEquals(GrassEnemy.Action.STUN,boar.action);
    }

    @Test void allBoarAnimationSheetsAndChargeTelegraphLoad() {
        var boar=new GrassEnemy(EnemyKind.BOAR,false,Point2D.ZERO);
        var art=new EnemyArt();
        ImageView sprite=art.createSprite(boar);
        assertEquals(256,sprite.getImage().getWidth());
        for(var action:List.of(GrassEnemy.Action.WALK,GrassEnemy.Action.WINDUP,GrassEnemy.Action.CHARGE,
                GrassEnemy.Action.STUN,GrassEnemy.Action.RECOVER,GrassEnemy.Action.WAIT)) {
            boar.action=action;
            art.draw(sprite,boar);
            assertNotNull(sprite.getImage());
            assertEquals(64,sprite.getViewport().getWidth());
            assertEquals(64,sprite.getViewport().getHeight());
        }
        ImageView line=art.createBoarChargeLine();
        assertEquals(32,line.getImage().getWidth());
        assertFalse(line.isVisible());
    }

    @Test void boarAlwaysTargetsLivePlayerAfterStunAndLocksOnlyInFinalWindup() {
        var grid = arena(List.of());
        var boar = new GrassEnemy(EnemyKind.BOAR, false, Point2D.ZERO);
        // Originally woke with player to the right (+X), then hit a wall and got stunned.
        boar.wake(new Point2D(120, 0), 0);
        boar.facing = new Point2D(1, 0);
        boar.action = GrassEnemy.Action.CHARGE;
        boar.interruptCharge(true);
        assertEquals(GrassEnemy.Action.STUN, boar.action);

        // Wait out the full stun while the player repositions straight south (+Y).
        Point2D movedPlayer = new Point2D(0, 120);
        for (int i = 0; i < 160 && boar.action != GrassEnemy.Action.WINDUP; i++)
            boar.update(1. / 60, grid, movedPlayer, Point2D.ZERO, List.of());
        assertEquals(GrassEnemy.Action.WINDUP, boar.action);
        assertEquals(0, boar.facing.getX(), 1e-3, "boar must aim at live player, not stale pre-stun position");
        assertEquals(1, boar.facing.getY(), 1e-3);

        // During early windup (< BOAR_LOCK_TIME), player moves to the left (-X): boar tracks them.
        Point2D dodgedEarly = new Point2D(-120, 0);
        boar.update(.20, grid, dodgedEarly, Point2D.ZERO, List.of());
        assertEquals(GrassEnemy.Action.WINDUP, boar.action);
        assertEquals(-1, boar.facing.getX(), 1e-3, "boar tracks live player during early windup");
        assertEquals(0, boar.facing.getY(), 1e-3);

        // Once past BOAR_LOCK_TIME, direction stays locked even if player sidesteps north (-Y).
        boar.update(.20, grid, dodgedEarly, Point2D.ZERO, List.of());
        Point2D dodgedLate = new Point2D(0, -120);
        boar.update(.25, grid, dodgedLate, Point2D.ZERO, List.of());
        assertEquals(GrassEnemy.Action.CHARGE, boar.action);
        assertEquals(-1, boar.facing.getX(), 1e-3, "boar locks direction for the final dodge window");
        assertEquals(0, boar.facing.getY(), 1e-3);
    }

    @Test void boarNeverSpawnsAsEliteOrCarriesEliteAffixes() {
        for (var type : GrassEnemy.EliteType.values()) {
            var mob = new GrassEnemy(EnemyKind.BOAR, type, Point2D.ZERO, new java.util.Random(1),
                    1.0, GrassEnemy.Affix.MIRROR);
            assertFalse(mob.elite, "boar must remain an ordinary enemy even if requested as " + type);
            assertEquals(GrassEnemy.EliteType.NONE, mob.eliteType);
            assertEquals(GrassEnemy.Affix.NONE, mob.affix);
            assertEquals(24, mob.hp);
        }
    }

    @Test void chargingBoarSmashesReactivePropsTriggersPlatesAndRamsAllies() throws Exception {
        var task = new java.util.concurrent.FutureTask<Void>(() -> {
            var room = new RoomNode(0, RoomKind.COMBAT, 0, 0,
                    new RoomTemplate("boar-bullfight", RoomShape.RECTANGLE, 32, 24, List.of(),
                            new RoomTemplate.Point(0, 0), List.of()), new EnumMap<>(DoorSide.class));
            var solids = new java.util.ArrayList<SolidBounds>();
            // Offset slightly so the boar has clear center line-of-sight yet its 14px body rams the crate!
            var crate = new SolidBounds(32, -14, 16, 12);
            solids.add(crate);
            var mushroom = new SolidBounds(54, -10, 20, 20);
            var shots = new ShotField(solids);
            var smashed = new boolean[]{false};
            var mushroomTriggered = new boolean[]{false};
            var trapKills = new int[]{0};
            shots.onWallHit(crate, () -> {
                solids.remove(crate);
                shots.forgetWall(crate);
                smashed[0] = true;
            });
            shots.onPlateHit(mushroom, () -> {
                shots.forgetPlate(mushroom);
                mushroomTriggered[0] = true;
            });
            var world = new GrassBattle.World() {
                final ReflectShield shield = new ReflectShield();
                public com.almasb.fxgl.entity.Entity place(javafx.scene.Node visual, Point2D position, int depth) {
                    return new com.almasb.fxgl.entity.Entity();
                }
                public void remove(com.almasb.fxgl.entity.Entity entity) {}
                public void hurt(int damage) {}
                public void enemyDefeated(Point2D at, boolean burning, boolean environmental) {
                    if (environmental) trapKills[0]++;
                }
                public ReflectShield reflector() { return shield; }
                public void hazard(FloorHazard.Type type) {}
                public void reward(int coins, int energy) {}
                public void cleared(int roomId, Point2D chest) {}
            };
            var doors = new BattleDoors(solids, world, new javafx.scene.image.WritableImage(48, 160));
            var battle = new GrassBattle(room, solids, shots, world, doors);
            Point2D player = new Point2D(200, 0);
            battle.startTrainingFight(0, EnemyKind.BOAR, List.of(new Point2D(0, 0)), player, 24);
            // 4 HP Red Bud right in the charge lane; 110px from player so it holds ground instead of retreating.
            battle.startTrainingFight(0, EnemyKind.RED_BUD, List.of(new Point2D(90, 0)), player, 4);

            for (int i = 0; i < 120; i++) battle.update(1. / 60, player, 0);

            assertTrue(smashed[0], "charging boar should smash straight through reactive crates/flour/barrels");
            assertTrue(mushroomTriggered[0], "charging boar should trigger shootable plates like poison mushrooms");
            assertEquals(1, trapKills[0], "charging boar should ram allied enemies for 4 trap damage");
            assertEquals(1, battle.enemyFeet().size(), "only the boar should remain after trampling the 4 HP plant");
            return null;
        });
        Platform.runLater(task);
        task.get(10, java.util.concurrent.TimeUnit.SECONDS);
    }
}
