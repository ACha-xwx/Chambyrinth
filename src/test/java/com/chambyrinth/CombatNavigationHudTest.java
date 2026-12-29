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
            guns.advance(.3);
            prompt.update(guns);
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
}
