package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.MapGenerator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MeadowLightingTest {
    @Test void lightingCoversRoomsAndConnectingBridgeAndChangesOverTime() {
        GameMap map = new MapGenerator().generate(654184L);
        MeadowLighting lighting = new MeadowLighting(map, map.seed());
        var room = map.rooms().getFirst();
        assertTrue(lighting.covers(room.centerX() * 16.0, room.centerY() * 16.0));

        var neighbor = map.room(map.adjacency().get(room.id()).getFirst());
        double cx = room.centerX() * 16.0, cy = room.centerY() * 16.0;
        double nx = neighbor.centerX() * 16.0, ny = neighbor.centerY() * 16.0;
        double x, y;
        if (room.gridX() != neighbor.gridX()) {
            double a = cx + Math.signum(nx - cx) * room.template().widthTiles() * 8.0;
            double b = nx - Math.signum(nx - cx) * neighbor.template().widthTiles() * 8.0;
            x = (a + b) / 2;
            y = cy;
        } else {
            double a = cy + Math.signum(ny - cy) * room.template().heightTiles() * 8.0;
            double b = ny - Math.signum(ny - cy) * neighbor.template().heightTiles() * 8.0;
            x = cx;
            y = (a + b) / 2;
        }
        assertTrue(lighting.covers(x, y), "bridge center is outside the light field");

        int[] before = pixels(lighting);
        lighting.update(1.0);
        int[] after = pixels(lighting);
        assertFalse(java.util.Arrays.equals(before, after), "light field should animate");
    }

    @Test void bridgeLightingFeathersPastItsRectangularBounds() {
        assertEquals(1, MeadowLighting.bridgeFeatherWeight(0), 1e-9);
        assertTrue(MeadowLighting.bridgeFeatherWeight(10) > 0
                && MeadowLighting.bridgeFeatherWeight(10) < 1);
        assertEquals(0, MeadowLighting.bridgeFeatherWeight(20), 1e-9);
    }

    @Test void fiveFloorsUseDistinctNamedLightPalettes() {
        var names=java.util.stream.IntStream.rangeClosed(1,5)
                .mapToObj(stage->MeadowLighting.paletteFor(stage).name()).toList();
        assertEquals(java.util.List.of("清晨微光","午后暖阳","林荫斜照","琥珀黄昏","幽暗青暮"),names);
        assertEquals(5,names.stream().distinct().count());
        assertTrue(MeadowLighting.paletteFor(5).baseAlpha()>MeadowLighting.paletteFor(1).baseAlpha());
        assertNotEquals(MeadowLighting.paletteFor(1).lightRgb(),MeadowLighting.paletteFor(5).lightRgb());
        assertThrows(IllegalArgumentException.class,()->MeadowLighting.paletteFor(0));
    }

    private static int[] pixels(MeadowLighting lighting) {
        int count = lighting.worldWidth() / 4 * (lighting.worldHeight() / 4);
        int width = (int) Math.ceil(lighting.worldWidth() / 4.0);
        int height = count / width;
        int[] result = new int[width * height];
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++)
            result[y * width + x] = lighting.pixelArgb(x, y);
        return result;
    }
}
