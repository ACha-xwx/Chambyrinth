package com.chambyrinth;

import javafx.scene.image.WritableImage;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Machine-independent performance and pressure telemetry. Timings are reported, never gated. */
class PerformanceStressAuditTest {
    @BeforeAll
    static void startJavaFxToolkit() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) { }
    }

    @Test
    @Timeout(value = 8, unit = TimeUnit.SECONDS)
    void denseProjectileChainReportsPerFrameLatencyAndCleanup() throws Exception {
        var walls = new ArrayList<SolidBounds>();
        for (int i = 0; i < 20; i++) walls.add(new SolidBounds(68 + (i % 5) * 32, -48 + (i / 5) * 20, 10, 8));
        int[] damageDealt = {0};
        var field = new ShotField(walls, new Random(17));
        for (int i = 0; i < 30; i++) {
            field.target(new SolidBounds(82 + (i % 10) * 28, -37 + (i / 10) * 32, 14, 10), damage -> damageDealt[0] += damage);
        }
        var specs = List.of(WeaponMod.SPLITTER, WeaponMod.SWARM_VOLLEY, WeaponMod.DOUBLE_BOUNCE)
                .stream().map(mod -> new ShotSpec(WeaponState.Profile.SHOTGUN, mod,
                        WeaponMod.SHRAPNEL, 1, 440, false)).toList();
        for (int i = 0; i < 40; i++) barrage(field, specs, i);
        field.clearPellets();
        for (int i = 0; i < 180; i++) field.update(1.0 / 60, null);
        long heapBefore = usedHeapAfterGc();
        for (int i = 0; i < 24; i++) barrage(field, specs, i);
        long[] samples = new long[300];
        damageDealt[0] = 0;
        int peakProjectiles = 0, peakNodes = 0, denseFrames = 0, peakFlashes = 0;
        var flashField = ShotField.class.getDeclaredField("flashes");
        flashField.setAccessible(true);
        var flashes = (java.util.Collection<?>) flashField.get(field);
        for (int i = 0; i < samples.length; i++) {
            long start = System.nanoTime();
            barrage(field, specs, i);
            samples[i] = System.nanoTime() - start;
            int count = privateListSize(field, "pellets");
            if (count >= 200) denseFrames++;
            peakProjectiles = Math.max(peakProjectiles, count);
            peakFlashes = Math.max(peakFlashes, flashes.size());
            peakNodes = Math.max(peakNodes, field.layer.getChildren().size());
        }
        int measuredDamage = damageDealt[0];
        assertTrue(measuredDamage > 0);
        for (int i = 0; i < 240; i++) field.update(1.0 / 60, null);
        assertEquals(0, privateListSize(field, "pellets"));
        assertEquals(0, privateListSize(field, "spawned"));
        assertTrue(field.layer.getChildren().isEmpty());
        report("projectile-chain", samples, heapBefore, usedHeapAfterGc(),
                "peakProjectiles=" + peakProjectiles + " peakNodes=" + peakNodes
                        + " peakFlashes=" + peakFlashes + " denseFrames=" + denseFrames + " targets=30 walls=20 remaining=0 damage=" + measuredDamage);
        assertTrue(peakProjectiles >= 200);
        assertTrue(peakFlashes > 0 && peakFlashes <= 96);
        assertTrue(flashes.isEmpty());
        assertTrue(peakNodes <= 650, "peak layer nodes: " + peakNodes);
    }

    private static void barrage(ShotField field, List<ShotSpec> specs, int frame) {
        // Alternate trajectory slots across volleys, never combine incompatible slots.
        for (int i = 0; i < 3; i++)
            field.fire(specs.get((frame + i) % 3), false, Point2D.ZERO, Point2D.ZERO, 0, null);
        field.update(1.0 / 60, null);
    }

    @Test
    @Timeout(value = 8, unit = TimeUnit.SECONDS)
    void bossEncounterLongRunReportsFrameLatencyAndTransientPeaks() {
        var warm = new SlimeEncounter(0x5eedL);
        var shield = new ReflectShield();
        var events = new SlimeEncounter.Events() {
            public void hurt(int damage) { }
            public void energy() { }
            public ReflectShield reflector() { return shield; }
        };
        var player = new Point2D(0, 105);
        for (int i = 0; i < 300; i++) warm.update(1.0 / 60, player, events);
        var boss = new SlimeEncounter(0x5eedL);
        var seen = EnumSet.noneOf(SlimeEncounter.Formation.class);
        var samples = new long[3_600];
        int peakBolts = 0, peakZones = 0;
        long heapBefore = usedHeapAfterGc();
        for (int i = 0; i < samples.length; i++) {
            long start = System.nanoTime();
            if (i == 600 || i == 1600)
                boss.damage(boss.bodies.stream().filter(SlimeEncounter.Body::alive).findFirst().orElseThrow(), 999);
            boss.update(1.0 / 60, player, events);
            samples[i] = System.nanoTime() - start;
            seen.add(boss.formation);
            if (i == 600 || i == 1600) {
                assertEquals(i == 600 ? 600 : 300, boss.total());
                assertEquals(i == 600 ? 2 : 1, boss.alive);
            }
            peakBolts = Math.max(peakBolts, boss.bolts.size());
            peakZones = Math.max(peakZones, boss.slamZones.size());
        }
        long heapAfter = usedHeapAfterGc();
        report("boss-3600-frames", samples, heapBefore, heapAfter,
                "peakBolts=" + peakBolts + " peakSlamZones=" + peakZones + " formation=" + seen
                        + " finalArena=" + boss.finalArena() + " hp=" + boss.total());
        assertTrue(peakBolts > 0 && peakZones > 0);
        assertTrue(seen.containsAll(List.of(SlimeEncounter.Formation.STACK, SlimeEncounter.Formation.CROSS,
                SlimeEncounter.Formation.GIANT)));
        assertEquals(SlimeEncounter.Formation.GIANT, boss.formation);
        assertNotEquals(SlimeEncounter.FinalArena.NONE, boss.finalArena());
    }

    @Test
    @Timeout(value = 8, unit = TimeUnit.SECONDS)
    void arenaPathAndCrowdQueriesReportLatencyAcrossComplexLayouts() {
        var map = MeadowStudyLayout.campaign(18, 3);
        var layout = MeadowStudyLayout.CRATE_LANES;
        var room = map.rooms().stream().filter(r -> MeadowStudyLayout.forRoom(r) == layout).findFirst().orElseThrow();
        var center = new Point2D(room.centerX() * 16, room.centerY() * 16);
        var solids = new ArrayList<SolidBounds>();
        for (var prop : layout.props) {
            var at = center.add(layout.propPosition(room.template().meadow(), prop));
            solids.addAll(MeadowStudyRoom.propFootprint(prop.kind(), at, 32));
        }
        var grid = new ArenaGrid(room, solids);
        var cells = new ArrayList<>(grid.cells);
        java.util.Collections.shuffle(cells, new Random(16));
        var positions = cells.stream().limit(64).map(grid::point).toList();
        assertEquals(64, positions.size());
        long[] samples = new long[300];
        long checksum = 0;
        long before = usedHeapAfterGc();
        for (int i = 0; i < 360; i++) {
            var player = positions.get(24 + i % 40);
            long start = System.nanoTime();
            grid.seek(player);
            for (int mob = 0; mob < 24; mob++) {
                var from = positions.get(mob);
                checksum += grid.waypoint(from, player).hashCode();
                if (grid.sight(from, player)) checksum++;
            }
            if (i >= 60) samples[i - 60] = System.nanoTime() - start;
        }
        report("arena-24-agent", samples, before, usedHeapAfterGc(),
                "queries=7200 solids=" + solids.size() + " checksum=" + checksum);
    }

    private static volatile MeadowLighting sink;

    @Test
    void floorConstruction() {
        var map = MeadowStudyLayout.campaign(16, 5);
        try {
            measure("lighting-build", 3, 15, () -> sink = new MeadowLighting(map, 16, 5), "includesInitialRender=true");
        } finally {
            sink = null;
        }
    }

    @Test
    void lightingOnly() throws ReflectiveOperationException {
        var lighting = new MeadowLighting(MeadowStudyLayout.campaign(16, 5), 16, 5);
        var field = MeadowLighting.class.getDeclaredField("pixels");
        field.setAccessible(true);
        var pixels = (WritableImage) field.get(lighting);
        assertSame(pixels, lighting.view.getImage());
        assertInstanceOf(javafx.scene.image.ImageView.class, lighting.view);
        assertFalse(lighting.view.isSmooth());
        assertEquals(lighting.worldWidth(), lighting.view.getFitWidth());
        assertEquals(lighting.worldHeight(), lighting.view.getFitHeight());
        long image = 4L * (int) pixels.getWidth() * (int) pixels.getHeight();
        measure("lighting-update", 10, 120, () -> lighting.update(.10),
                "imageBytes=" + image + " viewClass=" + lighting.view.getClass().getSimpleName());
    }

    @Test
    void lightingViewportOnly() {
        var lighting = new MeadowLighting(MeadowStudyLayout.campaign(16, 5), 16, 5);
        double x = lighting.left() + (lighting.worldWidth() - 1280) / 2.0;
        double y = lighting.top() + (lighting.worldHeight() - 720) / 2.0;
        measure("lighting-update-viewport", 10, 120, () -> lighting.update(.10, x, y, x + 1280, y + 720),
                "viewport=1280x720");
    }

    @Test
    void atmosphereOnly() {
        var lighting = new MeadowLighting(MeadowStudyLayout.campaign(16, 5), 16, 5);
        var atmosphere = new MeadowAtmosphere(lighting, 5, 16, new VisualOptions(java.util.prefs.Preferences.userRoot()));
        int w = (int) atmosphere.view.getWidth(), h = (int) atmosphere.view.getHeight();
        assertEquals(34, atmosphere.particleCount());
        assertTrue(w <= 1440 && h <= 900);
        for (int stage : List.of(2, 3)) {
            var empty = new MeadowAtmosphere(lighting, stage, 16, new VisualOptions(java.util.prefs.Preferences.userRoot()));
            empty.update(.08, 0, 0, 1280, 720);
            assertEquals(0, empty.particleCount());
            assertEquals(1, empty.view.getWidth());
            assertEquals(1, empty.view.getHeight());
        }
        measure("atmosphere-update", 10, 120, () -> atmosphere.update(.08),
                "canvas=" + w + "x" + h + " rgbaBytes=" + (4L * w * h));
    }

    private static void measure(String name, int warmup, int n, Runnable action, String extra) {
        for (int i = 0; i < warmup; i++) action.run();
        long before = usedHeapAfterGc();
        long[] samples = new long[n];
        for (int i = 0; i < n; i++) {
            long start = System.nanoTime();
            action.run();
            samples[i] = System.nanoTime() - start;
        }
        report(name, samples, before, usedHeapAfterGc(), extra);
    }

    @Test
    void rebuildsStaySeparateFromRendering() {
        int[] seed = {0};
        measure("rebuild", 3, 50, () -> {
            int run = seed[0]++;
            var guns = new WeaponState();
            var economy = new RunEconomy(run, new PlayerVitals(guns), guns, ignored -> {});
            economy.shop(1, run);
            new SlotMachine(WeaponMod.Theme.values()[run % WeaponMod.Theme.values().length], false, run);
            new SlimeEncounter(run);
            MeadowStudyLayout.campaign(run, 1 + run % 5);
        }, "rebuilds=50");
    }

    private static int privateListSize(Object target, String fieldName) throws ReflectiveOperationException {
        var field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        return ((List<?>) field.get(target)).size();
    }

    private static long usedHeapAfterGc() {
        System.gc();
        try { Thread.sleep(20); } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
        Runtime runtime = Runtime.getRuntime();
        return runtime.totalMemory() - runtime.freeMemory();
    }

    private static void report(String name, long[] nanos, long heapBefore,
                               long heapAfter, String extra) {
        long[] sorted = nanos.clone();
        java.util.Arrays.sort(sorted);
        double seconds = Arrays.stream(nanos).sum() / 1e9;
        System.out.printf(java.util.Locale.ROOT, "PERF_SAMPLE name=%s n=%d p50_us=%.1f p95_us=%.1f p99_us=%.1f max_us=%.1f throughput_per_s=%.1f heap_delta_bytes=%d %s%n",
                name, nanos.length, percentile(sorted, .50) / 1_000.0, percentile(sorted, .95) / 1_000.0,
                percentile(sorted, .99) / 1_000.0, sorted[sorted.length - 1] / 1_000.0,
                nanos.length / seconds, heapAfter - heapBefore, extra);
    }

    private static long percentile(long[] sorted, double quantile) {
        return sorted[Math.max(0, Math.min(sorted.length - 1, (int) Math.ceil(quantile * sorted.length) - 1))];
    }
}
