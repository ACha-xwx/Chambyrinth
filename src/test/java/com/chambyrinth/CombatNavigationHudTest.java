package com.chambyrinth;

import com.chambyrinth.map.ExplorationState;
import com.chambyrinth.map.MapGenerator;
import javafx.application.Platform;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Labeled;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class CombatNavigationHudTest {
    @BeforeAll static void init() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
    }

    private static void onFx(Runnable checks) throws Exception {
        var task = new FutureTask<Void>(checks, null);
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    private static javafx.scene.image.PixelReader pixels(Canvas canvas) {
        var options = new SnapshotParameters();
        options.setFill(Color.TRANSPARENT);
        return canvas.snapshot(options, null).getPixelReader();
    }

    @Test void switchPromptStaysBetweenAttachmentsAndPotionForBothGradesAndActiveEffects() throws Exception {
        onFx(() -> {
            var guns = new WeaponState();
            guns.unlock(WeaponState.Profile.SNIPER);
            guns.combos.parry(WeaponState.Profile.SNIPER,this,false);
            var prompt = new SwitchPrompt("System");
            prompt.update(guns);
            assertTrue(prompt.isVisible());
            var bounds = prompt.getBoundsInParent();
            assertTrue(bounds.getMinX() >= 58 && bounds.getMaxX() <= CombatLoadoutHud.WIDTH);
            assertTrue(bounds.getMinY() >= 282 && bounds.getMaxY() <= 320);
            guns.advance(.8);
            prompt.update(guns);
            assertTrue(prompt.getAccessibleText().contains("普通快切"));
            assertEquals(bounds,prompt.getBoundsInParent());
            guns.switchTo(WeaponState.Profile.SNIPER);
            prompt.update(guns);
            assertEquals(bounds,prompt.getBoundsInParent());
            assertTrue(prompt.getAccessibleText().contains("下一枪"));
        });
    }

    @Test void cutCornerRadarPreservesFogInBothSizes() throws Exception {
        onFx(() -> {
            var map = new MapGenerator().generate(654184L);
            var exploration = new ExplorationState(map);
            int current = map.entranceId();
            exploration.enter(current);
            var hidden = map.rooms().stream().filter(room -> !exploration.isRevealed(room.id())).findFirst().orElseThrow();
            var hud = new CombatNavigationHud("System");
            assertEquals(224, hud.map().getWidth());
            assertEquals(154, hud.map().getHeight());
            assertFalse(hud.map().getGraphicsContext2D().isImageSmoothing());
            for (boolean expanded : new boolean[]{false, true}) {
                if (expanded) {
                    hud.map().setWidth(736);
                    hud.map().setHeight(492);
                }
                var grid = CombatNavigationHud.mapGrid(map, hud.map(), expanded);
                int x = grid.x(hidden), y = grid.y(hidden);
                hud.drawMap("1-1 · 安全入口", map, exploration, current, false, expanded, false, 0, 0);
                var fog = pixels(hud.map());
                assertEquals(0, fog.getColor(0, 0).getOpacity());
                assertEquals(.90, fog.getColor(expanded ? 25 : 48, 40).getOpacity(), .01);
                var currentRoom = map.room(current);
                assertTrue(fog.getColor(grid.x(currentRoom), grid.y(currentRoom)).getRed() > .9);
                hud.drawMap("1-1 · 安全入口", map, exploration, current, true, expanded, false, 0, 0);
                var revealed = pixels(hud.map());
                assertNotEquals(fog.getArgb(x, y), revealed.getArgb(x, y));
                assertFalse(exploration.isRevealed(hidden.id()));
            }
        });
    }

    @Test void miniRadarGivesRoomsClearEdgesAndLeavesCorridorsOnSevenCellMaps() throws Exception {
        onFx(() -> {
            var hud = new CombatNavigationHud("System");
            var generator = new MapGenerator();
            var meadow = generator.generate(654184L);
            var markerGrid = CombatNavigationHud.mapGrid(meadow, hud.map(), false);
            var entrance = meadow.room(meadow.entranceId());
            hud.drawMap("1-1", meadow, new ExplorationState(meadow), entrance.id(), true, false, false, 0, 0);
            var marker = pixels(hud.map());
            var gold = Color.web("#FFBC54");
            assertEquals(gold, marker.getColor(markerGrid.x(entrance) - 6, markerGrid.y(entrance)));
            assertEquals(gold, marker.getColor(markerGrid.x(entrance), markerGrid.y(entrance) - 5));

            // These seeds reach the seven-column and seven-row bounds of the generator.
            for (long seed : new long[]{196L, 1182L}) {
                var map = generator.generate(seed);
                var grid = CombatNavigationHud.mapGrid(map, hud.map(), false);
                hud.drawMap("1-1", map, new ExplorationState(map), map.entranceId(),
                        true, false, false, 0, 0);
                var radar = pixels(hud.map());
                for (var room : map.rooms()) {
                    for (int neighborId : map.adjacency().get(room.id())) {
                        var neighbor = map.room(neighborId);
                        int x = (grid.x(room) + grid.x(neighbor)) / 2;
                        int y = (grid.y(room) + grid.y(neighbor)) / 2;
                        assertEquals(CombatNavigationHud.ROUTE, radar.getColor(x, y),
                                "seed " + seed + ", corridor " + room.id() + " to " + neighborId);
                    }
                }
            }
        });
    }

    @Test void walletLeavesTheSceneVisibleAndFlightLandsInsideTheViewport() throws Exception {
        onFx(() -> {
            var hud = new CombatNavigationHud("System");
            hud.drawWallet(Integer.MAX_VALUE, Integer.MAX_VALUE);
            var anchor = hud.coinAnchor();
            var wallet = pixels(hud.wallet());
            assertEquals(0, wallet.getColor(0, 0).getOpacity());
            assertTrue(wallet.getColor((int) anchor.getX(), (int) anchor.getY()).getRed() > .8);
            assertFalse(hud.wallet().getGraphicsContext2D().isImageSmoothing());

            hud.pulseCoins();
            hud.pulseTickets();
            // Flash=0 disables bright rim pulse even while timers are active.
            hud.drawWallet(99999, 999, 0);
            var noFlash = pixels(hud.wallet());
            // Mid-pulse with full flash highlights both badge rims cleanly.
            hud.drawWallet(99999, 999, 1);
            var pulsing = pixels(hud.wallet());
            assertNotEquals(noFlash.getArgb(4, 2), pulsing.getArgb(4, 2), "Coin rim should pulse when flash=1");
            assertNotEquals(noFlash.getArgb(120, 2), pulsing.getArgb(120, 2), "Ticket rim should pulse when flash=1");
            // 8px gap between coin and ticket badges stays transparent even on large counters.
            assertEquals(0, pulsing.getColor(111, 18).getOpacity());
            // Right ticket badge renders opaque pixels on the new ticket sprite.
            assertTrue(pulsing.getColor(136, 18).getOpacity() > .9);

            // Idempotent edge dt values and decay back to rest.
            hud.tickWallet(0);
            hud.tickWallet(-1);
            hud.tickWallet(Double.NaN);
            hud.tickWallet(.5);
            var settled = pixels(hud.wallet());
            assertEquals(0, settled.getColor(0, 0).getOpacity());
            assertTrue(settled.getColor((int) anchor.getX(), (int) anchor.getY()).getRed() > .8);

            double targetX = 16 + anchor.getX(), targetY = 114 + anchor.getY();
            var ui = new Pane();
            var effects = new PixelFxLayer(new Group(), ui);
            effects.collectCoins(targetX, targetY, 0);
            effects.collectCoins(0, targetY, 1);
            effects.collectCoins(targetX, -5, 1);
            assertTrue(ui.getChildren().isEmpty());
            effects.collectCoins(targetX, targetY, .4);
            effects.collectCoins(targetX, targetY, .9);
            assertEquals(1, ui.getChildren().size());
            var view = (ImageView) ui.getChildren().getFirst();
            assertEquals(.4, view.getOpacity());
            var impact = view.localToParent(122, 25);
            assertEquals(targetX, impact.getX(), .01);
            assertEquals(targetY, impact.getY(), .01);
            assertTrue(view.localToParent(42, 104).getY() > impact.getY());
            var bounds = view.getBoundsInParent();
            assertTrue(bounds.getMinX() >= 0 && bounds.getMaxX() <= 1280);
            assertTrue(bounds.getMinY() >= 0 && bounds.getMaxY() <= 720);
            effects.update(2.45);
            assertTrue(ui.getChildren().isEmpty());

            // Paid workshop header fits dual-weapon switch + 2-digit ticket count + 1:1 ticket icon with zero truncation.
            var weapons = new WeaponState();
            weapons.unlock(WeaponState.Profile.SHOTGUN);
            weapons.unlock(WeaponState.Profile.SNIPER);
            var workshop = WorkshopPanel.create(new SlotMachine(null, false, 1L), weapons, () -> 99, () -> {}, () -> {}, () -> {}, "System");
            var host = new StackPane(workshop);
            new Scene(host, 1280, 720);
            host.applyCss();
            host.layout();
            for (var node : workshop.lookupAll("*")) {
                if (node instanceof Labeled labeled && labeled.isVisible()) {
                    assertFalse(labeled.isTextTruncated(), () -> "Workshop header truncated: " + labeled.getText());
                }
            }

            // CombatFeedbackHud hides cleanly when Tab map expands and re-shows on collapse.
            var fbUi = new Pane();
            var fb = new CombatFeedbackHud(fbUi);
            fb.hit(12, true);
            assertTrue(fbUi.lookup("#combat-combo").isVisible());
            assertTrue(fbUi.lookup("#combat-crit").isVisible());
            fb.setVisible(false);
            assertFalse(fbUi.lookup("#combat-combo").isVisible());
            assertFalse(fbUi.lookup("#combat-crit").isVisible());
            fb.setVisible(true);
            assertTrue(fbUi.lookup("#combat-combo").isVisible());
            assertTrue(fbUi.lookup("#combat-crit").isVisible());
        });
    }

    @Test void expandedMapShowsBackdropBossSkullAndMinimapLockRim() throws Exception {
        onFx(() -> {
            var hud = new CombatNavigationHud("System");
            var slot = new Pane();
            var notices = new Pane();
            var layout = new CombatHudLayout(1280, 720, new Pane(), new Pane(), hud.map(),
                    hud.wallet(), new Pane(), notices, slot);
            var backdrop = layout.lookup("#hud-map-backdrop");
            assertNotNull(backdrop);
            assertTrue(backdrop.isMouseTransparent());
            assertFalse(backdrop.isVisible());
            // Z-order: notices < mapBackdrop < map < slot (BattleSlotHud dims everything including minimap).
            var children = layout.getChildren();
            assertTrue(children.indexOf(notices) < children.indexOf(backdrop));
            assertTrue(children.indexOf(backdrop) < children.indexOf(hud.map()));
            assertTrue(children.indexOf(hud.map()) < children.indexOf(slot));
            layout.expandMap(true);
            assertTrue(backdrop.isVisible());
            layout.expandMap(false);
            assertFalse(backdrop.isVisible());

            // Stage 3 & 4 exits are boss rooms; stage 1 & 2 exits are regular portals; null is safe.
            assertFalse(CombatNavigationHud.isBossRoom(null));
            var normalMap = new MapGenerator(1).generate(654184L);
            var stage2Map = new MapGenerator(2).generate(654184L);
            var stage3Map = new MapGenerator(3).generate(654184L);
            var bossMap = new MapGenerator(4).generate(654184L);
            assertFalse(CombatNavigationHud.isBossRoom(normalMap.room(normalMap.exitId())));
            assertFalse(CombatNavigationHud.isBossRoom(stage2Map.room(stage2Map.exitId())));
            assertTrue(CombatNavigationHud.isBossRoom(stage3Map.room(stage3Map.exitId())));
            assertTrue(CombatNavigationHud.isBossRoom(bossMap.room(bossMap.exitId())));

            // Minimap switches rim accent & animates outer smoke across all 32 phases without disappearing at peak or breaching (0,0)/(48,40).
            var exp = new ExplorationState(bossMap);
            exp.enter(bossMap.entranceId());
            hud.drawMap("运粮河 1-3", bossMap, exp, bossMap.entranceId(), false, false, false, 0, 1);
            var calm = pixels(hud.map());
            hud.drawMap("运粮河 1-3", bossMap, exp, bossMap.entranceId(), false, false, true, 0, 1);
            var locked0 = pixels(hud.map());
            assertNotEquals(calm.getArgb(56, 14), locked0.getArgb(56, 14), "battle lock should shift minimap rim to crimson");
            for (int phase = 0; phase < 32; phase++) {
                double clock = (phase + .1) / 16.0;
                hud.drawMap("运粮河 1-3", bossMap, exp, bossMap.entranceId(), false, false, true, clock, 1);
                var frame = pixels(hud.map());
                assertEquals(0, frame.getColor(0, 0).getOpacity(), "corner transparency at phase " + phase);
                assertEquals(.90, frame.getColor(48, 40).getOpacity(), .01, "glass opacity at phase " + phase);
                // Top primary plume (x around 38..62, y=2..10) must stay visible through peak phases 5..9.
                if (phase >= 5 && phase <= 9) {
                    int peakSmoke = 0;
                    for (int y = 2; y <= 10; y += 2) for (int x = 36; x <= 68; x += 2) {
                        var c = frame.getColor(x, y);
                        if (c.getOpacity() > .2 && c.getRed() > c.getBlue()) peakSmoke++;
                    }
                    assertTrue(peakSmoke >= 4, "top primary smoke plume vanished at peak phase " + phase);
                }
            }
            hud.drawMap("运粮河 1-3", bossMap, exp, bossMap.entranceId(), false, false, true, .42, 1);
            var lockedLater = pixels(hud.map());
            int smokeDiff = 0;
            for (int x = 16; x < 208; x += 2) {
                for (int y : new int[]{4, 6, 8, 10, 148, 150}) {
                    if (locked0.getArgb(x, y) != lockedLater.getArgb(x, y)) smokeDiff++;
                }
            }
            assertTrue(smokeDiff >= 15, "battle lock should animate perimeter crimson smoke waves, diff=" + smokeDiff);

            // Reduced-light mode (light=0) and non-finite/extreme inputs never throw or corrupt corners.
            hud.drawMap("运粮河 1-3", bossMap, exp, bossMap.entranceId(), false, false, true, 0, 0);
            var staticA = pixels(hud.map());
            hud.drawMap("运粮河 1-3", bossMap, exp, bossMap.entranceId(), false, false, true, .42, 0);
            var staticB = pixels(hud.map());
            assertEquals(staticA.getArgb(114, 4), staticB.getArgb(114, 4));
            for (double badClock : new double[]{Double.NaN, Double.POSITIVE_INFINITY, -5.0, 1e9}) {
                for (double badLight : new double[]{Double.NaN, -1.0, 2.5}) {
                    hud.drawMap("运粮河 2-5 · 失形之心", bossMap, exp, bossMap.exitId(), false, false, true, badClock, badLight, "Close Bracket");
                    assertEquals(0, pixels(hud.map()).getColor(0, 0).getOpacity());
                }
            }

            // Stage 3 dense 7-row boss map keeps every corridor midpoint exact ROUTE color.
            var denseBoss = new MapGenerator(3).generate(1182L);
            hud.drawMap("1-3", denseBoss, new ExplorationState(denseBoss), denseBoss.entranceId(), true, false, false, 0, 1);
            var densePixels = pixels(hud.map());
            var denseGrid = CombatNavigationHud.mapGrid(denseBoss, hud.map(), false);
            for (var room : denseBoss.rooms()) {
                for (int neighborId : denseBoss.adjacency().get(room.id())) {
                    var neighbor = denseBoss.room(neighborId);
                    int mx = (denseGrid.x(room) + denseGrid.x(neighbor)) / 2;
                    int my = (denseGrid.y(room) + denseGrid.y(neighbor)) / 2;
                    assertEquals(CombatNavigationHud.ROUTE, densePixels.getColor(mx, my),
                            "dense boss minimap corridor " + room.id() + "-" + neighborId);
                }
            }

            // Expanded map preserves exact ROUTE midpoint on unvisited frontier corridors (GrassPlaythrough contract),
            // renders boss skull emblem, handles long title + custom long key, and supports currentRoom on special rooms.
            hud.map().setWidth(736);
            hud.map().setHeight(492);
            hud.drawMap("运粮河 2-5 · 失形之心", bossMap, exp, bossMap.entranceId(), false, true, false, 0, 1, "Close Bracket");
            var frontier = pixels(hud.map());
            assertEquals(.90, frontier.getColor(25, 40).getOpacity(), .01);
            var grid = CombatNavigationHud.mapGrid(bossMap, hud.map(), true);
            var entrance = bossMap.room(bossMap.entranceId());
            int neighborId = bossMap.adjacency().get(entrance.id()).getFirst();
            var neighbor = bossMap.room(neighborId);
            assertFalse(exp.isVisited(neighborId));
            assertEquals(CombatNavigationHud.ROUTE,
                    frontier.getColor((grid.x(entrance) + grid.x(neighbor)) / 2, (grid.y(entrance) + grid.y(neighbor)) / 2));

            hud.drawMap("运粮河 1-3 · 旧哨口", bossMap, exp, bossMap.entranceId(), true, true, false, 0, 1);
            var expanded = pixels(hud.map());
            var bossRoom = bossMap.room(bossMap.exitId());
            int bx = grid.x(bossRoom), by = grid.y(bossRoom);
            int brightSkull = 0;
            for (int dy = -10; dy <= 10; dy++) for (int dx = -10; dx <= 10; dx++) {
                var c = expanded.getColor(bx + dx, by + dy);
                if (c.getRed() > .9 && c.getGreen() > .85 && c.getBlue() > .8) brightSkull++;
            }
            assertTrue(brightSkull >= 12, "boss room should display high-contrast skull emblem, found=" + brightSkull);
            // Current room on a boss exit still renders bright centered beacon at (bx, by).
            hud.drawMap("运粮河 1-3 · 旧哨口", bossMap, exp, bossMap.exitId(), true, true, false, 0, 1);
            assertTrue(pixels(hud.map()).getColor(bx, by).getRed() > .9);

            // 21-room study map invalidates long explorationHash cleanly on every single room visit.
            var studyMap = MeadowStudyLayout.apply(new MapGenerator(1).generate(654184L));
            var studyExp = new ExplorationState(studyMap);
            assertTrue(studyMap.rooms().size() >= 19, "expected large study map");
            studyExp.enter(studyMap.entranceId());
            hud.drawMap("研究图", studyMap, studyExp, studyMap.entranceId(), false, true, false, 0, 1);
            int lastRoomId = studyMap.rooms().getLast().id();
            var lastNode = studyMap.room(lastRoomId);
            var studyGrid = CombatNavigationHud.mapGrid(studyMap, hud.map(), true);
            int beforeLast = pixels(hud.map()).getArgb(studyGrid.x(lastNode), studyGrid.y(lastNode));
            studyExp.enter(lastRoomId);
            hud.drawMap("研究图", studyMap, studyExp, studyMap.entranceId(), false, true, false, 0, 1);
            int afterLast = pixels(hud.map()).getArgb(studyGrid.x(lastNode), studyGrid.y(lastNode));
            assertNotEquals(beforeLast, afterLast, "21-room map must not collide in 64-bit explorationHash");
        });
    }
}
