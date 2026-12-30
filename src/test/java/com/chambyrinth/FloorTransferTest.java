package com.chambyrinth;

import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.PixelReader;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class FloorTransferTest {
    @Test void sealsBeforeLoadingOnceAndOpensAtTheNewSpawn() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
        var checks = new FutureTask<Void>(() -> {
            var meadow = FloorTransfer.Region.of("草坪 1-2");
            assertEquals("MEADOW  ·  STAGE 1-2", meadow.eyebrow());
            assertEquals(Color.web("#69ED98"), meadow.accent());
            assertEquals(0b000011, meadow.chambers());
            var second = FloorTransfer.Region.of("草坪 " + CampaignLoop.SECOND.label(3));
            assertEquals("MEADOW  ·  STAGE 2-3", second.eyebrow());
            assertEquals(meadow.accent(), second.accent());
            assertEquals(0b000111, second.chambers());
            assertEquals(0b111111, FloorTransfer.Region.of("草坪 1-10").chambers());
            assertEquals("WORKSHOP  ·  工坊", FloorTransfer.Region.of("独立改枪层").eyebrow());
            assertEquals("WORKSHOP  ·  工坊", FloorTransfer.Region.of("安全工坊").eyebrow());
            var canal1 = FloorTransfer.Region.of("运粮河 1-2");
            assertEquals("CANAL  ·  STAGE 1-2", canal1.eyebrow());
            assertEquals(Color.web("#69ED98"), canal1.accent());
            assertEquals(0b000011, canal1.chambers());
            var canal2 = FloorTransfer.Region.of("运粮河 " + CampaignLoop.SECOND.label(4));
            assertEquals("CANAL  ·  STAGE 2-4", canal2.eyebrow());
            assertEquals(Color.web("#D6A03E"), canal2.accent());
            assertEquals(0b001111, canal2.chambers());
            assertEquals(0b111111, FloorTransfer.Region.of("运粮河 1-10").chambers());
            assertEquals("SANDBOX  ·  演武", FloorTransfer.Region.of("进阶战术演武场").eyebrow());
            assertEquals(0b010101, FloorTransfer.Region.of("节奏弹反与空盾救援").chambers());
            assertEquals("SAFEHOUSE  ·  起点", FloorTransfer.Region.of("角色之家").eyebrow());
            assertEquals(0b001001, FloorTransfer.Region.of("配枪坪").chambers());
            assertEquals(0b111111, FloorTransfer.Region.of("草坪结算").chambers());
            assertEquals("CHAMBYRINTH", FloorTransfer.Region.of("其他区域").eyebrow());

            var loads = new AtomicInteger();
            var options = new VisualOptions(new PlaythroughPreferences().userRoot());
            var transfer = new FloorTransfer(new FloorTransfer.Art(1280, 720, "System"), "草坪 1-2",
                    new Point2D(1016, 272), options, loads::incrementAndGet);
            assertFalse(transfer.view.getGraphicsContext2D().isImageSmoothing());
            assertFalse(transfer.advance(10.0 / 60));
            var closing = pixels(transfer);
            assertTrue(closing.getColor(1016, 272).getOpacity() < .5);
            assertEquals(1, closing.getColor(100, 272).getOpacity());
            assertFalse(transfer.advance(.319 - 10.0 / 60));
            assertEquals(0, loads.get());
            assertFalse(transfer.advance(.001));
            assertEquals(1, loads.get());
            transfer.arriveAt(new Point2D(200, 500));
            assertFalse(transfer.advance(.03));
            var locked = pixels(transfer);
            for (int y = 0; y < 720; y += 13)
                for (int x = 0; x < 1280; x += 13) assertEquals(255, locked.getArgb(x, y) >>> 24);
            assertTrue(locked.getColor(640, 240).getBlue() > .3);
            assertFalse(transfer.advance(.21));
            assertEquals(1, pixels(transfer).getColor(640, 360).getOpacity());
            assertFalse(transfer.advance(44.0 / 60 - .56));
            var opening = pixels(transfer);
            assertTrue(opening.getColor(150, 500).getOpacity() < .5);
            assertEquals(1, opening.getColor(1100, 500).getOpacity());
            assertFalse(transfer.advance(.919 - 44.0 / 60));
            assertTrue(transfer.advance(.001));
            assertTrue(transfer.advance(1.0 / 60));
            assertEquals(1, loads.get());

            // Exercise compact (6-char) and long (8+ CJK / mixed ASCII) heading font tiers cleanly.
            var art = new FloorTransfer.Art(1280, 720, "System");
            for (String dest : new String[]{"狙击开镜远靶", "节奏弹反与空盾救援", "CHAMBYRINTH SANDBOX"}) {
                var longTransfer = new FloorTransfer(art, dest, new Point2D(640, 360), options, () -> {});
                assertFalse(longTransfer.advance(.35));
                assertEquals(255, pixels(longTransfer).getArgb(640, 360) >>> 24);
            }
            return null;
        });
        Platform.runLater(checks);
        checks.get(10, TimeUnit.SECONDS);
    }

    private static PixelReader pixels(FloorTransfer transfer) {
        var params = new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        return transfer.view.snapshot(params, null).getPixelReader();
    }
}
