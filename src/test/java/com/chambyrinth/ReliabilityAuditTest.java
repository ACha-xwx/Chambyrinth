package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.MapValidator;
import com.chambyrinth.map.RoomKind;
import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Seed-scale reliability checks for map construction and run-local deterministic state. */
class ReliabilityAuditTest {
    @Test
    @Timeout(value = 120, unit = TimeUnit.SECONDS)
    void fiveThousandCampaignMapsValidateConnectAndKeepFloorLandmarks() {
        long started = System.nanoTime();
        int maps = 0;
        for (long seed = 0; seed < 1_000; seed++) {
            for (int floor = 1; floor <= 5; floor++) {
                GameMap map = MeadowStudyLayout.campaign(seed, floor);
                maps++;
                assertTrue(MapValidator.validate(map).isEmpty(), "invalid map seed=" + seed + " floor=" + floor);
                var reached = reachable(map);
                assertEquals(map.rooms().size(), reached.size(), "disconnected seed=" + seed + " floor=" + floor);
                assertTrue(reached.contains(map.exitId()));
                if (floor == 1) {
                    var yard = map.rooms().stream().filter(room -> room.template().id().equals("meadow-threshing-yard"))
                            .findFirst().orElseThrow(() -> new AssertionError("missing 1-1 threshing yard"));
                    assertTrue(map.mustPass(yard));
                }
                if (floor == 3) {
                    var rotor = map.rooms().stream().filter(room -> room.template().id().equals("meadow-rotor-yard"))
                            .findFirst().orElseThrow(() -> new AssertionError("missing 1-3 rotor yard"));
                    assertTrue(map.mustPass(rotor));
                }
                if (floor == 4) {
                    assertTrue(map.rooms().stream().anyMatch(room -> {
                        var layout = MeadowStudyLayout.forRoom(room);
                        return layout != null && layout.hasBoat() && map.mustPass(room);
                    }), "missing mandatory ferry room seed=" + seed);
                }
                if (floor >= 2 && floor <= 4) {
                    assertEquals(1, map.rooms().stream().filter(room -> room.kind() == RoomKind.EVENT).count());
                }
            }
        }
        double elapsed = (System.nanoTime() - started) / 1_000_000_000.0;
        System.out.printf("RELIABILITY_MAPS maps=%d errors=0 elapsedSeconds=%.3f%n", maps, elapsed);
        assertEquals(5_000, maps);
    }

    @Test
    @Timeout(value = 60, unit = TimeUnit.SECONDS)
    void thousandSampledCombatArenasBuildSafeSpawnsAndRewardSites() {
        int checked = 0;
        for (long seed = 0; seed < 200; seed++) for (int floor = 1; floor <= 5; floor++) {
            var map = MeadowStudyLayout.campaign(seed, floor);
            for (var room : map.rooms()) {
                if (room.kind() != RoomKind.COMBAT && room.kind() != RoomKind.ELITE) continue;
                var grid = new ArenaGrid(room, List.of());
                var spawn = grid.spawnPoints(new Random(seed + room.id()), null, 2);
                assertEquals(2, spawn.size(), room.template().id());
                for (var point : spawn) assertTrue(grid.walkable(point));
                var player = new Point2D(room.centerX() * 16, room.centerY() * 16 - 80);
                var reward = grid.rewardSite(player, player);
                assertTrue(grid.walkable(reward));
                for (var side : room.doorSides()) {
                    assertFalse(Math.abs(reward.getX() - room.centerX() * 16 - side.dx() * room.template().widthTiles() * 8) <= 32
                            && Math.abs(reward.getY() - room.centerY() * 16 - side.dy() * room.template().heightTiles() * 8) <= 48);
                }
                checked++;
            }
        }
        System.out.printf("RELIABILITY_ARENAS checked=%d errors=0%n", checked);
        assertTrue(checked >= 1_000, "expected at least 1,000 combat arenas");
    }

    @Test
    @Timeout(value = 60, unit = TimeUnit.SECONDS)
    void fiftyRunLifecyclesReproduceMapsChestsShopsAndWaveRolls() {
        for (long seed = 0; seed < 50; seed++) {
            for (int floor = 1; floor <= 5; floor++) {
                assertEquals(MeadowStudyLayout.campaign(seed, floor), MeadowStudyLayout.campaign(seed, floor));
            }
            var firstWeapons = new WeaponState();
            var secondWeapons = new WeaponState();
            int[] firstTickets = {0}, secondTickets = {0};
            var first = new RunEconomy(seed, new PlayerVitals(firstWeapons), firstWeapons, n -> firstTickets[0] += n);
            var second = new RunEconomy(seed, new PlayerVitals(secondWeapons), secondWeapons, n -> secondTickets[0] += n);
            var chestA = first.chest(1, 9, RunEconomy.ChestKind.NORMAL);
            var chestB = second.chest(1, 9, RunEconomy.ChestKind.NORMAL);
            assertEquals(chestA.receipts, chestB.receipts);
            assertEquals(chestA.coins, chestB.coins);
            assertEquals(chestA.weapon, chestB.weapon);
            assertEquals(firstTickets[0], secondTickets[0]);
            assertEquals(first.shop(1, 6).goods, second.shop(1, 6).goods);
            for (int stage = 1; stage <= 5; stage++) {
                for (int wave = 0; wave < 3; wave++) {
                    long waveSeed = seed * 10_000 + stage * 100L + wave;
                    assertEquals(GrassRoster.wave(stage, 9, false, new Random(waveSeed)),
                            GrassRoster.wave(stage, 9, false, new Random(waveSeed)));
                }
            }
        }
    }

    @Test
    void dailyChallengeAndOrdinaryRunSeedsRemainSeparatedAndRepeatable() {
        var date = java.time.LocalDate.of(2026, 12, 27);
        long daily = DailyChallenge.seed(date);
        long ordinary = 654184L;
        assertNotEquals(daily, ordinary);
        assertEquals(daily, DailyChallenge.seed(date));
        assertEquals(MeadowStudyLayout.campaign(daily, 3), MeadowStudyLayout.campaign(daily, 3));
        assertNotEquals(MeadowStudyLayout.campaign(daily, 3), MeadowStudyLayout.campaign(ordinary, 3));
    }

    private static Set<Integer> reachable(GameMap map) {
        var seen = new HashSet<Integer>();
        var queue = new ArrayDeque<Integer>();
        seen.add(map.entranceId());
        queue.add(map.entranceId());
        while (!queue.isEmpty()) {
            for (int next : map.adjacency().get(queue.removeFirst())) {
                if (seen.add(next)) queue.addLast(next);
            }
        }
        return seen;
    }
}
