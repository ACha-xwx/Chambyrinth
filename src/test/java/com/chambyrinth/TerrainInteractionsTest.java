package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.MeadowLayout;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class TerrainInteractionsTest {
    @BeforeAll static void startFx() {
        try { Platform.startup(()->{}); } catch (IllegalStateException alreadyStarted) { }
    }

    private static void onFx(Runnable checks) throws Exception {
        var task = new FutureTask<Void>(checks, null);
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    private static RoomNode room(MeadowStudyLayout layout) {
        var template = new RoomTemplate(layout.id, RoomShape.RECTANGLE, layout.width, layout.height,
                List.of(), new RoomTemplate.Point(0,0), List.of());
        return new RoomNode(0, RoomKind.COMBAT, 0, 0, template, Map.of(DoorSide.NORTH,1));
    }

    private static final class World implements GrassBattle.World {
        final List<Node> blades = new ArrayList<>();
        final List<GameSound> sounds = new ArrayList<>();
        int seedsFired, damageTaken, exposures;
        ImageView acid;
        Entity pool;
        boolean removed;

        public Entity place(Node visual, Point2D at, int depth) {
            var entity = new Entity();
            entity.setPosition(at);
            entity.getViewComponent().addChild(visual);
            if (depth == 4 && visual instanceof ImageView image
                    && image.getImage() == PixelFxLayer.strip("nature/crate-acid-pool").image()) {
                acid = image;
                pool = entity;
            }
            if (depth == 6) blades.add(visual);
            if (depth == 39000) seedsFired++;
            return entity;
        }
        public void remove(Entity entity) { if (entity == pool) removed = true; }
        public void sound(GameSound cue) { sounds.add(cue); }
        public void hurt(int damage) { damageTaken += damage; }
        public ReflectShield reflector() { return new ReflectShield(); }
        public void hazard(FloorHazard.Type type) { if (type == FloorHazard.Type.SPORE) exposures++; }
        public void reward(int coins, int energy) {}
        public void cleared(int roomId, Point2D chest) {}
    }

    private static final class Arena {
        final World world = new World();
        final List<SolidBounds> walls = new ArrayList<>();
        final ShotField shots = new ShotField(walls);
        final MeadowStudyRoom study;
        final GrassBattle battle;

        Arena(MeadowStudyLayout layout, SolidBounds... extraWalls) {
            var room = room(layout);
            walls.addAll(List.of(extraWalls));
            study = new MeadowStudyRoom(room, layout, walls, shots, world, at -> {});
            battle = new GrassBattle(room, walls, shots, world,
                    new BattleDoors(walls, world, new WritableImage(48,160)));
        }

        void shootRight(ShotSpec spec, Point2D start) {
            shots.fire(spec, false, start, start, 0, null, true);
            shots.update(.4, null);
        }
    }

    @Test void deflectedSeedStopsHomingAndTravelsAwayFromPlayer() {
        var bolt=new SeedBolt(Point2D.ZERO,new Point2D(1,0),Math.PI,2);
        bolt.reflect(new Point2D(-1,0));
        assertTrue(bolt.reflected);
        assertEquals(Math.PI,Math.abs(bolt.angle),1e-9);
        assertEquals(1.2,bolt.life,1e-9);
        assertEquals(0,bolt.homing,1e-9);
        Point2D step=bolt.step(.1,Point2D.ZERO,false);
        assertTrue(step.getX()<0,"the deflected bolt travels away from the player");
    }

    @Test void everyRoundGivesTheSameSpinAndTheSpinningBladeDeflectsSeeds() throws Exception {
        onFx(() -> {
            var layout = MeadowStudyLayout.ROTOR_YARD;
            var center = layout.propPosition(null, layout.props.getFirst());
            var player = center.add(-60,10);
            for (var shot : List.of(ShotSpec.plain(WeaponState.Profile.PISTOL),
                    new ShotSpec(WeaponState.Profile.PISTOL, WeaponMod.HEAVY, null, 1, 440, false),
                    ShotSpec.plain(WeaponState.Profile.SNIPER))) {
                var arena = new Arena(layout);
                arena.battle.startTrainingFight(0, EnemyKind.GUARD, List.of(), player, 10);
                arena.battle.launchTrainingSeed(center, SeedBolt.SPEED);
                arena.study.update(.1, player, arena.battle, 0);
                assertTrue(Double.isFinite(arena.battle.trainingSeedTimeToShield(player)));
                arena.shootRight(shot, center.add(-60,0));
                assertEquals(List.of(GameSound.ROTOR_SPIN), arena.world.sounds);
                arena.study.update(.1, player, arena.battle, 0);
                assertEquals(360 * 1.15 * .1, arena.world.blades.getFirst().getRotate(), 1e-9);
                assertEquals(Double.POSITIVE_INFINITY, arena.battle.trainingSeedTimeToShield(player));
                assertTrue(arena.battle.updateTrainingSeeds(0, .2, player));
                assertEquals(0, arena.world.damageTaken);
            }
        });
    }

    @Test void wallStopsBladeKnockbackWithoutDealingExtraDamage() throws Exception {
        onFx(() -> {
            var wall = new SolidBounds(18,-20,20,40);
            var arena = new Arena(MeadowStudyLayout.ROTOR_YARD, wall);
            var player = new Point2D(-80,0);
            arena.battle.startTrainingFight(0, EnemyKind.GUARD, List.of(Point2D.ZERO), player, 10);
            arena.battle.update(.31, player, 0);
            var hits = new HashMap<GrassEnemy,Double>();
            arena.battle.bladeStrike(new Point2D(-20,0), 240, hits, 0);
            var enemy = hits.keySet().iterator().next();
            assertEquals(7, enemy.hp);
            arena.battle.update(.05, player, 0);
            var pushed = enemy.feet;
            assertTrue(pushed.getX() > 0);
            // Knockback no longer freezes the guard. It can walk back toward the player.
            for (int i=0; i<4; i++) {
                var box = enemy.collisionbox();
                assertTrue(box.x()+box.width() <= wall.x(), "the guard cannot cross the wall");
                assertEquals(7, enemy.hp, "impact must not add a second damage event");
                arena.battle.update(.05, player, 0);
            }
            assertTrue(enemy.feet.getX()<pushed.getX(), "the guard resumes its pursuit");
        });
    }

    @Test void flourBlocksAimForFiveSecondsButLetsShotsPassThrough() throws Exception {
        onFx(() -> {
            var arena = new Arena(MeadowStudyLayout.FLOUR_YARD);
            var player = new Point2D(-35,43);
            arena.shootRight(ShotSpec.plain(WeaponState.Profile.PISTOL), player);
            arena.study.update(.01, player, arena.battle, 0);
            int[] hits = {0};
            assertEquals(List.of(GameSound.FLOUR_PUFF), arena.world.sounds);
            arena.shots.trackPrecise(new Object(), () -> new SolidBounds(94,38,10,10), damage -> hits[0]++);
            arena.shootRight(new ShotSpec(WeaponState.Profile.PISTOL, WeaponMod.BURNING, null, 1, 440, false), player);
            arena.study.update(4.98, player, arena.battle, 0);
            assertEquals(1, hits[0]);
            assertEquals(0, arena.world.damageTaken);

            arena.battle.startTrainingFight(0, EnemyKind.RED_BUD, List.of(new Point2D(100,43)), player, 10);
            arena.battle.update(.31, player, 0);
            // Hold the room at 4.99 seconds while the plant attempts a full attack.
            arena.battle.update(.56, player, 0);
            arena.battle.update(.56, player, 0);
            assertEquals(0, arena.world.seedsFired);
            arena.study.update(.02, player, arena.battle, 0);
            arena.battle.update(.2, player, 0);
            arena.battle.update(.56, player, 0);
            assertEquals(EnemyKind.RED_BUD.volley(), arena.world.seedsFired);
        });
    }

    @Test void spikesSoundOncePerGroupOnlyInTheCurrentRoom() throws Exception {
        onFx(() -> {
            for (var layout : List.of(MeadowStudyLayout.SPIKE_GATE, MeadowStudyLayout.TWIN_GATES)) {
                var arena = new Arena(layout);
                var player = new Point2D(0,80);
                arena.battle.update(2.3, player, 1);
                arena.battle.update(2.2, player, 0);
                assertTrue(arena.world.sounds.isEmpty());
                for (int i=0; i<10; i++) arena.battle.update(.05, player, 0);
                assertEquals(List.of(GameSound.SPIKE_TRAP), arena.world.sounds);
                for (int i=0; i<30; i++) arena.battle.update(.05, player, 0);
                int groups = layout==MeadowStudyLayout.TWIN_GATES ? 2 : 1;
                assertEquals(groups, arena.world.sounds.size());
                for (int i=0; i<32; i++) arena.battle.update(.05, player, 0);
                assertEquals(groups+1, arena.world.sounds.size());
            }
        });
    }

    @Test void mushroomRelaySoundsOncePerCapAndResetsNextCycle() throws Exception {
        onFx(() -> {
            var arena = new Arena(MeadowStudyLayout.MUSHROOM_GARDEN);
            var player = new Point2D(-120,-26);
            arena.study.update(0, player, arena.battle, 0);
            arena.shootRight(ShotSpec.plain(WeaponState.Profile.PISTOL), player);
            arena.study.update(.60, player, arena.battle, 0);
            assertTrue(arena.world.sounds.isEmpty());
            for (int i=0; i<40; i++) arena.study.update(.05, player, arena.battle, 0);
            assertEquals(List.of(GameSound.MUSHROOM_BURST, GameSound.MUSHROOM_BURST,
                    GameSound.MUSHROOM_BURST), arena.world.sounds);
            for (int i=0; i<40; i++) arena.study.update(.05, player, arena.battle, 0);
            assertEquals(4, arena.world.sounds.size());
        });
    }

    @Test void collectedDropsUseEnergyUnlessTheyContainCoins() throws Exception {
        onFx(() -> {
            var arena = new Arena(MeadowStudyLayout.ROTOR_YARD);
            var player = new Point2D(0,80);
            arena.battle.dropEnergy(player);
            arena.battle.update(.01, player, 0);
            arena.battle.update(.01, player, 0);
            assertEquals(List.of(GameSound.PICKUP_ENERGY), arena.world.sounds);

            // A trap kill guarantees a coin reward, even when energy also drops.
            arena.battle.startTrainingFight(0, EnemyKind.GUARD, List.of(player), player, 1);
            arena.battle.damageNearby(0, player, 12, 2);
            arena.world.sounds.clear();
            arena.battle.update(.01, player, 0);
            assertEquals(List.of(GameSound.PICKUP), arena.world.sounds);
        });
    }

    @Test void bothBoatsStillCarryPassengers() throws Exception {
        onFx(() -> {
            var manual = MeadowStudyLayout.CHANNEL_MEADOW;
            var ferry = new MeadowFerry(room(manual), manual, new World());
            assertTrue(ferry.interact(24,-27));
            assertEquals(new Point2D(0,54), ferry.advance(2,24,-27));
            assertEquals(MeadowFerry.Status.RECALL, ferry.statusAt(24,-60));
            var automatic = MeadowStudyLayout.SHUTTLE_YARD;
            var shuttle = new MeadowFerry(room(automatic), automatic, new World());
            assertEquals(new Point2D(52,0), shuttle.advance(1,-104,0));
        });
    }

    @Test void flourAndBoatsDoNotQualifyForTrapKillBounties() {
        assertFalse(MeadowStudyLayout.FLOUR_YARD.hasEnvironmentalTraps());
        assertFalse(MeadowStudyLayout.THRESHING_YARD.hasEnvironmentalTraps());
        assertFalse(MeadowStudyLayout.CHANNEL_MEADOW.hasEnvironmentalTraps());
        assertFalse(MeadowStudyLayout.SHUTTLE_YARD.hasEnvironmentalTraps());
        assertTrue(MeadowStudyLayout.ROTOR_YARD.hasEnvironmentalTraps());
        assertTrue(MeadowStudyLayout.CHARCOAL_YARD.hasEnvironmentalTraps());
    }

    private ArenaGrid emptyRoom() {
        var template=new RoomTemplate("test",RoomShape.RECTANGLE,20,16,List.of(),
                new RoomTemplate.Point(0,0),List.of());
        return new ArenaGrid(new RoomNode(0,RoomKind.COMBAT,0,0,template,new java.util.EnumMap<>(DoorSide.class)),List.of());
    }

    @Test void bladeKnockbackDoesNotInterruptWindupOrTunnelThroughWalls() {
        var grid=emptyRoom();
        var mob=new GrassEnemy(EnemyKind.GUARD,false,Point2D.ZERO);
        mob.action=GrassEnemy.Action.WINDUP;
        mob.pushFromBlade(new Point2D(1,0),40);
        mob.update(.08,grid,new Point2D(0,8),Point2D.ZERO,List.of());
        assertEquals(30,mob.feet.getX(),.01);
        assertEquals(GrassEnemy.Action.WINDUP,mob.action);
        assertEquals(.08,mob.time,1e-6);
        mob.update(.08,grid,new Point2D(0,8),Point2D.ZERO,List.of(new SolidBounds(39,-20,2,40)));
        assertTrue(mob.feet.getX()<39);
    }

    @Test void bladeTravelIsIndependentOfFrameRate() {
        for (int frames : new int[]{1,10,24}) {
            var push=new BladePush();
            push.start(new Point2D(24,-32));
            var moved=Point2D.ZERO;
            for(int i=0;i<frames;i++) moved=moved.add(push.advance(.20/frames));
            assertEquals(0,moved.distance(24,-32),1e-8);
            assertFalse(push.active());
        }
    }

    @Test void poisonCrateTicksAgainstBothFactionsUntilDryAtSixSeconds() throws Exception {
        onFx(() -> {
            var arena = new Arena(MeadowStudyLayout.CRATE_LANES);
            var at = new Point2D(-104, -64);
            var player = at.add(-38, 0);
            arena.shootRight(ShotSpec.plain(WeaponState.Profile.PISTOL), player);
            arena.battle.startTrainingFight(0, EnemyKind.AXEMAN, List.of(at.add(-15, 0)), player, 4);
            arena.study.update(.01, player, arena.battle, 0);
            assertNotNull(arena.world.acid);
            assertEquals(1, arena.world.exposures);
            assertEquals(1, arena.battle.enemyFeet().size());
            arena.study.update(.64, player, arena.battle, 0);
            assertEquals(1, arena.world.exposures);
            arena.study.update(.01, player, arena.battle, 0);
            assertTrue(arena.battle.enemyFeet().isEmpty());
            for (int i = 0; i < 8; i++) arena.study.update(.65, player, arena.battle, 0);
            assertEquals(10, arena.world.exposures);
            var frames = PixelFxLayer.strip(FloorHazard.POISON_EFFECT).frames();
            arena.study.update(.13, player, arena.battle, 0);
            assertNotEquals(frames[frames.length - 1], arena.world.acid.getViewport());
            arena.study.update(.01, player, arena.battle, 0);
            assertEquals(frames[frames.length - 1], arena.world.acid.getViewport());
            arena.study.update(1, player, arena.battle, 0);
            assertEquals(10, arena.world.exposures);
        });
    }

    @Test void violetBudLeavesPlayerOnlyAcidInAnOrdinaryRoom() throws Exception {
        onFx(() -> {
            var world = new World();
            var walls = new ArrayList<>(List.of(new SolidBounds(-20, -5, 2, 10)));
            var room = new RoomNode(7, RoomKind.COMBAT, 0, 0, new RoomTemplate("plain", RoomShape.RECTANGLE,
                    24, 18, List.of(), new RoomTemplate.Point(0, 0), List.of()), Map.of(DoorSide.NORTH, 8));
            var battle = new GrassBattle(room, walls, new ShotField(walls), world,
                    new BattleDoors(walls, world, new WritableImage(48, 160)));
            var player = new Point2D(38, 0);
            battle.startTrainingFight(7, EnemyKind.VIOLET_BUD, List.of(Point2D.ZERO, new Point2D(12, 0)), player, 1);
            battle.damageNearby(7, Point2D.ZERO, 1, 1);
            var strip = PixelFxLayer.strip("nature/crate-acid-pool");
            assertNotNull(world.acid);
            assertEquals(new Point2D(-strip.originX(), -strip.originY()), world.pool.getPosition());
            battle.update(0, player, 7);
            assertEquals(0, world.exposures);
            battle.update(.01, player, 7);
            assertEquals(1, world.exposures);
            assertEquals(1, battle.enemyFeet().size(), "even a one-HP adjacent enemy survives");
            battle.update(.65, new Point2D(-38, 0), 7);
            battle.update(.65, new Point2D(38.1, 0), 7);
            assertEquals(1, world.exposures);
            battle.update(1.69, player, 7);
            assertEquals(strip.frames()[(strip.frames().length - 1) / 2], world.acid.getViewport());
            battle.update(2.99, player, 7);
            assertEquals(3, world.exposures);
            assertFalse(world.removed);
            battle.update(.01, player, 7);
            assertTrue(world.removed);
            battle.update(1, player, 7);
            assertEquals(3, world.exposures);
        });
    }

    @Test void everyDoorMaskHasWallFreeRewardsWithAllSceneryAndIntactProps() throws Exception {
        onFx(() -> {
            assertEquals(16, MeadowStudyLayout.values().length);
            for (var layout : MeadowStudyLayout.values()) {
                var template = new RoomTemplate(layout.id, RoomShape.RECTANGLE, layout.width, layout.height,
                        layout.scenery, new RoomTemplate.Point(0, 0), List.of());
                var arena = new Arena(layout);
                for (var obstacle : layout.scenery) {
                    var bounds = MeadowLayout.collisionBounds(obstacle, 16);
                    arena.walls.add(new SolidBounds(bounds.x(), bounds.y(), bounds.width(), bounds.height()));
                }
                int x = layout.width * 8, y = layout.height * 8;
                var players = List.of(Point2D.ZERO, new Point2D(x, 0), new Point2D(-x, 0),
                        new Point2D(0, y), new Point2D(0, -y), new Point2D(x-8, y-8),
                        new Point2D(8-x, y-8), new Point2D(x-8, 8-y), new Point2D(8-x, 8-y));
                for (int mask = 0; mask < 16; mask++) {
                    var doors = new java.util.EnumMap<DoorSide, Integer>(DoorSide.class);
                    for (var side : DoorSide.values())
                        if ((mask & (1 << side.ordinal())) != 0) doors.put(side, side.ordinal() + 1);
                    var node = new RoomNode(0, RoomKind.COMBAT, 0, 0, template, doors);
                    var grid = new ArenaGrid(node, arena.walls);
                    for (var player : players) {
                        var site = grid.rewardSite(Point2D.ZERO, player);
                        var box = ArenaGrid.chestFootprint(site.getX(), site.getY());
                        assertTrue(grid.walkable(site), layout.id);
                        assertTrue(arena.walls.stream().noneMatch(box::overlaps), layout.id);
                    }
                }
            }
        });
    }

    @Test void compactPocketsRelaxInOrderAndExhaustedGridsStillReturnASite() {
        var grid = new ArenaGrid(room(MeadowStudyLayout.FLOUR_YARD), List.of());
        var player = new Point2D(-8, -8);
        int origin = grid.width * (grid.height / 2 - 1) + grid.width / 2 - 1;
        assertEquals(player, grid.point(origin));
        // Restrict the available cells to isolate each distance threshold.
        grid.cells.clear();
        grid.cells.addAll(List.of(origin, origin + 1, origin + 2, origin + 3));
        assertEquals(grid.point(origin + 3), grid.rewardSite(player, player));
        grid.cells.removeLast();
        assertEquals(grid.point(origin + 2), grid.rewardSite(player, player));
        grid.cells.removeLast();
        grid.cells.add(origin + grid.width + 1);
        assertEquals(grid.point(origin + grid.width + 1), grid.rewardSite(player, player));
        grid.cells.removeLast();
        assertEquals(grid.point(origin + 1), grid.rewardSite(player, player));
        grid.cells.clear();
        assertEquals(player, grid.rewardSite(player, player));
        assertEquals(Point2D.ZERO, grid.rewardSite(null, player));
    }

    @Test void forcedClearRemovesSporesButNaturalClearLeavesTheLastPoolUntilExpiry() throws Exception {
        onFx(() -> {
            for (boolean forced : List.of(true, false)) {
                var arena = new Arena(MeadowStudyLayout.DEPOT);
                var player = new Point2D(0, 20);
                arena.battle.startTrainingFight(0, EnemyKind.VIOLET_BUD, List.of(Point2D.ZERO), player, 1);
                arena.battle.damageNearby(0, Point2D.ZERO, 1, 1);
                assertNotNull(arena.world.pool);
                if (forced) arena.battle.completeRoom(player);
                arena.battle.update(.1, player, 0);
                assertFalse(arena.battle.locked());
                assertEquals(forced, arena.world.removed);
                assertEquals(forced ? 0 : 1, arena.world.exposures);
                arena.battle.update(5.9, player, 0);
                assertTrue(arena.world.removed);
            }
        });
    }

    @Test void bladePushRejectsNullNonFiniteAndNegativeInputs() {
        var push = new BladePush();
        push.start(null);
        assertFalse(push.active());
        assertEquals(Point2D.ZERO, push.advance(0.05));
        push.start(new Point2D(Double.NaN, 10));
        assertFalse(push.active());

        push.start(new Point2D(16, 0));
        assertTrue(push.active());
        assertEquals(Point2D.ZERO, push.advance(-0.5));
        assertEquals(Point2D.ZERO, push.advance(Double.NaN));
        assertEquals(Point2D.ZERO, push.advance(Double.POSITIVE_INFINITY));
        assertEquals(16, push.advance(0.20).getX(), 1e-8);
        assertFalse(push.active());
    }
}
