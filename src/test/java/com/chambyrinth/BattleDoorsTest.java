package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import com.chambyrinth.map.DoorSide;
import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import com.chambyrinth.map.RoomTemplate;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.WritableImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BattleDoorsTest {
    private record Placement(Entity entity, Node visual, Point2D position, int depth) {}

    private static final class World implements GrassBattle.World {
        final List<Placement> layers = new ArrayList<>();
        int clears, expired, finished, tickets;
        BattleDoors gates;
        GrassBattle battle;
        boolean trialWon;
        final EventRoom trialEvent = new EventRoom(EventRoom.Type.TRIAL, 13);

        public Entity place(Node visual, Point2D position, int depth) {
            var entity = new Entity();
            layers.add(new Placement(entity, visual, position, depth));
            return entity;
        }
        public void remove(Entity entity) { layers.removeIf(layer -> layer.entity() == entity); }
        public void hurt(int damage) {}
        final ReflectShield shield = new ReflectShield();
        final List<Point2D> blocks = new ArrayList<>();
        public ReflectShield reflector() { return shield; }
        public void absorbed(Point2D at) { blocks.add(at); }
        public void hazard(FloorHazard.Type type) {}
        public void reward(int coins, int energy) {}
        public void cleared(int roomId, Point2D chest) {
            assertEquals(0, roomId);
            assertFalse(battle.locked());
            if (gates != null) assertFalse(gates.bars.isEmpty(), "place the reward before reopening doors");
            clears++;
        }
        public void trialExpired() { expired++; }
        public void trialFinished(int roomId, boolean success) {
            assertEquals(0, roomId);
            assertFalse(battle.locked());
            finished++;
            trialWon = success;
            tickets += trialEvent.finishTrial(success);
        }
    }

    @Test void seedAndThrownAxeReportShieldContactInWorldCoordinates() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) {}
        var check = new FutureTask<Void>(() -> {
            var room = WorkshopTraining.Area.SHIELD.room;
            var world = new World();
            var solids = new ArrayList<SolidBounds>();
            var doors = new BattleDoors(solids, world, new WritableImage(48, 160));
            var battle = new GrassBattle(room, solids, new ShotField(solids), world, doors);
            Point2D feet = new Point2D(-40, 10);
            Point2D chest = feet.add(0, -10);
            assertTrue(world.shield.start(new Point2D(1, 0), false));
            world.shield.advance(.2);
            battle.launchTrainingSeed(chest.add(32, 0), 200);
            assertFalse(battle.updateTrainingSeeds(room.id(), .05, feet));
            assertEquals(1, world.blocks.size());
            battle.startTrainingFight(room.id(), EnemyKind.AXEMAN, List.of(feet.add(90, 0)), feet, 20);
            for (int i=0; i<360 && world.blocks.size()==1; i++) battle.update(1./60, feet, room.id());
            assertEquals(2, world.blocks.size());
            for (var at : world.blocks) assertEquals(26, at.distance(chest), 1e-8);
            assertEquals(.49, world.shield.chargeFraction(), 1e-8);
            return null;
        });
        Platform.runLater(check);
        check.get(10, TimeUnit.SECONDS);
    }

    @Test void lastFloorDoorsStayShutUntilTheLastPlannedWave() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) {}
        var check = new FutureTask<Void>(() -> {
            checkWaves(RoomKind.COMBAT,11,11,11);
            checkWaves(RoomKind.COMBAT,7,8,9,9);
            checkWaves(RoomKind.ELITE,7,6,6);
            return null;
        });
        Platform.runLater(check);
        check.get(10, TimeUnit.SECONDS);
    }

    private static void checkWaves(RoomKind kind, long seed, int... sizes) {
        var template = new RoomTemplate("arena", RoomShape.RECTANGLE, 32, 24, List.of(),
                new RoomTemplate.Point(0, 0), List.of());
        var room = new RoomNode(0,kind,0,0,template,Map.of(DoorSide.NORTH,1));
        var map = new GameMap(seed,List.of(room),0,0,Map.of());
        var world = new World();
        var solids = new ArrayList<SolidBounds>();
        var doors = new BattleDoors(solids,world,new WritableImage(48,160));
        world.gates = doors;
        var battle = new GrassBattle(map,solids,new ShotField(solids),world,5,doors);
        world.battle = battle;
        battle.enter(room.id(),Point2D.ZERO);
        for (int wave = 0; wave < sizes.length; wave++) {
            assertFalse(doors.bars.isEmpty());
            assertEquals(0,world.clears);
            if (wave > 0) {
                battle.update(3,Point2D.ZERO,room.id()); // reinforcement delay
                battle.update(.31,Point2D.ZERO,room.id()); // enemies surface
            }
            assertEquals(sizes[wave],battle.enemyFeet().size());
            battle.damageNearby(room.id(),Point2D.ZERO,500,999);
            battle.update(.01,Point2D.ZERO,1); // player reported at the neighboring doorway
        }
        assertTrue(doors.bars.isEmpty());
        assertFalse(battle.locked());
        battle.enter(room.id(),Point2D.ZERO);
        assertFalse(battle.locked());
        assertEquals(1,world.clears);
    }

    @Test void eliteThresholdsAreVisibleAndWalkableBeforeRaisedWallsAppear() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) {}
        var check = new FutureTask<Void>(() -> {
            var template = new RoomTemplate("arena", RoomShape.RECTANGLE, 32, 24, List.of(),
                    new RoomTemplate.Point(0, 0), List.of());
            var connections = Map.of(DoorSide.NORTH, 1, DoorSide.SOUTH, 2, DoorSide.EAST, 3, DoorSide.WEST, 4);
            var elite = new RoomNode(5, RoomKind.ELITE, 0, 0, template, connections);
            var normal = new RoomNode(6, RoomKind.COMBAT, 0, 0, template, connections);
            var world = new World();
            var solids = new ArrayList<SolidBounds>();
            var doors = new BattleDoors(solids, world, new WritableImage(48, 160));

            doors.markEliteEntrances(normal);
            assertTrue(world.layers.isEmpty());
            doors.markEliteEntrances(elite);
            assertTrue(solids.isEmpty());
            assertEquals(4, world.layers.size());
            for (var side : elite.doorSides()) {
                var bounds = BattleDoors.footprint(elite, side);
                var plate = world.layers.stream()
                        .filter(layer -> bounds.contains(layer.position().getX(), layer.position().getY()))
                        .findFirst().orElseThrow();
                var width = plate.visual().getBoundsInLocal().getWidth();
                var height = plate.visual().getBoundsInLocal().getHeight();
                assertEquals(bounds.x() + bounds.width()/2, plate.position().getX() + width/2);
                assertEquals(bounds.y() + bounds.height()/2, plate.position().getY() + height/2);
                assertEquals(1, plate.depth());
            }

            doors.close(elite);
            doors.update(.24);
            assertEquals(4, solids.size());
            double eliteBrightness = firstWallBrightness(world);
            doors.open();
            doors.update(.24);
            assertTrue(solids.isEmpty());
            assertEquals(4, world.layers.size());

            doors.close(normal);
            doors.update(.24);
            assertTrue(firstWallBrightness(world) > eliteBrightness + .2,
                    "the raised elite wall should read visibly darker");
            return null;
        });
        Platform.runLater(check);
        check.get(10, TimeUnit.SECONDS);
    }

    @Test void trialIsOptionalAndAwardsTicketsOnlyWhenClearedBeforeTimeout() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) {}
        var check = new FutureTask<Void>(() -> {
            checkTrial(false);
            checkTrial(true);
            return null;
        });
        Platform.runLater(check);
        check.get(10, TimeUnit.SECONDS);
    }

    private static void checkTrial(boolean timeOut) {
        var fixture = new RoomTemplate.InteractionPoint(EventRoom.Type.TRIAL.fixtureId, "Trial",
                new RoomTemplate.Point(0, 0));
        var template = new RoomTemplate("trial", RoomShape.RECTANGLE, 32, 24, List.of(),
                new RoomTemplate.Point(0, 0), List.of(fixture));
        var room = new RoomNode(0, RoomKind.EVENT, 0, 0, template, Map.of(DoorSide.NORTH, 1));
        var map = new GameMap(13, List.of(room), 0, 0, Map.of());
        var world = new World();
        var solids = new ArrayList<SolidBounds>();
        var doors = new BattleDoors(solids, world, new WritableImage(48, 160));
        var battle = new GrassBattle(map, solids, new ShotField(solids), world, 3, doors);
        world.battle = battle;
        var player = Point2D.ZERO;
        battle.enter(0, player);
        battle.update(1, player, 0);
        assertFalse(battle.locked());
        assertTrue(battle.enemyFeet().isEmpty());
        assertNull(battle.eventTrialProgress());

        assertTrue(battle.startEventTrial(0, player));
        assertFalse(battle.startEventTrial(0, player));
        assertTrue(battle.locked());
        assertFalse(doors.bars.isEmpty());
        assertEquals(3, battle.enemyFeet().size());
        assertEquals(new GrassBattle.TrialProgress(0, 3, 25), battle.eventTrialProgress());
        battle.update(.5, player, 0);
        if (timeOut) {
            for (int i = 0; i < 24; i++) battle.update(1, player, 0);
            assertEquals(.5, battle.eventTrialProgress().remaining(), 1e-9);
            battle.update(.5, player, 0);
            battle.update(.01, player, 0);
            assertEquals(1, world.expired);
            assertTrue(battle.locked());
            assertFalse(doors.bars.isEmpty());
            assertNull(battle.eventTrialProgress());
            assertEquals(0, world.finished);
        }

        battle.damageNearby(0, player, 500, 999);
        battle.update(.01, player, 0);
        battle.update(.01, player, 0);
        assertFalse(battle.locked());
        assertTrue(doors.bars.isEmpty());
        assertFalse(battle.startEventTrial(0, player));
        assertEquals(timeOut ? 1 : 0, world.expired);
        assertEquals(1, world.finished);
        assertEquals(!timeOut, world.trialWon);
        assertEquals(timeOut ? 0 : 3, world.tickets);
        assertEquals(0, world.clears);
    }

    private static double firstWallBrightness(World world) {
        var wall = (Group)world.layers.stream()
                .filter(layer -> layer.visual() instanceof Group).findFirst().orElseThrow().visual();
        var canvas = (Canvas)wall.getChildren().getFirst();
        return canvas.snapshot(null, null).getPixelReader().getColor(8, 8).getBrightness();
    }
}
