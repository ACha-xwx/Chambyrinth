package com.chambyrinth;

import javafx.application.Platform;
import javafx.scene.image.Image;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class AppIconTest {

    @Test
    void multiResolutionWindowIconsLoadAtExactSizes() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) {}
        var task = new FutureTask<Void>(() -> {
            List<Image> icons = ChambyrinthApp.loadAppIcons();
            int[] expected = {16, 32, 48, 64, 128, 256};
            assertEquals(expected.length, icons.size());
            for (int i = 0; i < expected.length; i++) {
                Image icon = icons.get(i);
                assertFalse(icon.isError(), "Icon failed to load for size " + expected[i]);
                assertEquals(expected[i], (int) icon.getWidth());
                assertEquals(expected[i], (int) icon.getHeight());
            }
            return null;
        });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test
    void windowsIcoContainsAllSixExpectedResolutions() throws Exception {
        try (InputStream in = AppIconTest.class.getResourceAsStream("/assets/ui/icons/chambyrinth.ico")) {
            assertNotNull(in, "chambyrinth.ico must exist under /assets/ui/icons/");
            byte[] bytes = in.readAllBytes();
            assertTrue(bytes.length > 1024);
            ByteBuffer buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
            assertEquals(0, buf.getShort());      // reserved
            assertEquals(1, buf.getShort());      // type = ICO
            int count = Short.toUnsignedInt(buf.getShort());
            assertEquals(6, count);
            int[] expected = {16, 32, 48, 64, 128, 256};
            for (int size : expected) {
                int w = Byte.toUnsignedInt(buf.get());
                int h = Byte.toUnsignedInt(buf.get());
                assertEquals(size == 256 ? 0 : size, w);
                assertEquals(size == 256 ? 0 : size, h);
                buf.position(buf.position() + 14); // skip remaining ICONDIRENTRY fields
            }
        }
    }
}
