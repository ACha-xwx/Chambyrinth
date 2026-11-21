package cn.zheguang.demo;

import cn.zheguang.demo.map.DoorSide;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

import java.util.Random;
import java.util.Set;

final class RoomLandscape {
    static final int TILE = 16;
    static final int WALL_RISE = 13;

    // Includes a one-cell border outside the floor. Shared wall edges use the same footprint.
    static boolean[][] perimeter(int width, int height, boolean round, Set<DoorSide> doors) {
        boolean[][] wall = new boolean[height + 2][width + 2];
        for (int row = 0; row < wall.length; row++) {
            for (int col = 0; col < wall[row].length; col++) {
                double x = col - (width + 1) / 2.0;
                double y = row - (height + 1) / 2.0;
                boolean inside = round ? Math.hypot(x, y) <= width / 2.0
                        : Math.abs(x) < width / 2.0 && Math.abs(y) < height / 2.0;
                if (inside) continue;
                if (round && Math.hypot(Math.max(0, Math.abs(x) - 1), Math.max(0, Math.abs(y) - 1)) > width / 2.0) continue;
                boolean doorway = Math.abs(y) < 2 && doors.contains(x > 0 ? DoorSide.EAST : DoorSide.WEST)
                        || Math.abs(x) < 2 && doors.contains(y > 0 ? DoorSide.SOUTH : DoorSide.NORTH);
                wall[row][col] = !doorway;
            }
        }
        return wall;
    }

    static Canvas wallRun(Image masonry, boolean[][] wall, int row, int first, int end) {
        Canvas image = new Canvas((end - first) * TILE, TILE + WALL_RISE + 5);
        GraphicsContext g = image.getGraphicsContext2D();
        g.setImageSmoothing(false);
        for (int col = first; col < end; col++) {
            int x = (col - first) * TILE;
            boolean exposed = row + 1 == wall.length || !wall[row + 1][col];
            if (exposed) {
                g.setFill(Color.web("#25342b", 0.38));
                g.fillRect(x, TILE + WALL_RISE, TILE, 4);
                // A shaded course of masonry under an overhanging coping stone.
                g.drawImage(masonry, 16 + 16 * (col & 1), 139, TILE, 15, x, TILE, TILE, WALL_RISE);
                g.setFill(Color.web("#342f34", 0.56));
                g.fillRect(x, TILE, TILE, WALL_RISE);
                g.setFill(Color.web("#3c3937"));
                g.fillRect(x, TILE, TILE, 2);
                g.fillRect(x, TILE + WALL_RISE - 1, TILE, 1);
                g.fillRect(x + ((row & 1) * 7), TILE + 2, 1, WALL_RISE - 3);
            }
            g.setFill(Color.web((col + row) % 3 == 0 ? "#9e9c84" : "#a8a48a"));
            g.fillRect(x, 0, TILE, TILE);
            g.setFill(Color.web("#d3caae"));
            g.fillRect(x + 1, 1, TILE - 2, 1);
            g.setFill(Color.web("#817e70"));
            g.fillRect(x, 1, 1, TILE - 1);
            g.fillRect(x + 1, TILE - 1, TILE - 1, 1);
            if (col == end - 1) g.fillRect(x + TILE - 2, 0, 2, TILE);
            if ((col * 3 + row) % 7 == 0) {
                g.setFill(Color.web("#75845a"));
                g.fillRect(x + 2, 3, 5, 2);
                g.fillRect(x + 4, 5, 2, 2);
            }
        }
        return image;
    }

    static Canvas meadow(int width, int height, boolean round, Set<DoorSide> doors, Image grass, long seed) {
        Canvas floor = new Canvas(width, height);
        var g = floor.getGraphicsContext2D();
        g.setImageSmoothing(false);
        var random = new Random(seed);
        double phase = random.nextDouble() * 6.28;
        // A local ground palette gives connected clearings distinct identities.
        String[][] palettes={
            {"#526c4c","#647d51","#718953","#81935a","#969361","#aaa070"},
            {"#526e5a","#647e61","#738c65","#879771","#8d926d","#9fa17a"},
            {"#646c48","#777d4d","#858950","#96995e","#9d9467","#b1a575"},
            {"#536b51","#637c57","#70875d","#839968","#8e9068","#a19c75"},
            {"#596b54","#697c5c","#758961","#8b996e","#8f906b","#a49d77"},
            {"#536d48","#667f4d","#788c53","#8d995e","#979063","#aa9b6d"}
        };
        String[] palette=palettes[random.nextInt(palettes.length)];
        Color[] greens=new Color[4];
        for(int i=0;i<4;i++) greens[i]=Color.web(palette[i]);
        Color[] trail={Color.web(palette[4]),Color.web(palette[5])};
        // Paint at native pixel scale, with broad patches shared across tile seams.
        for (int y = 0; y < height; y += 4) for (int x = 0; x < width; x += 4) {
            double cx = x + 2 - width / 2.0, cy = y + 2 - height / 2.0;
            if (round && Math.hypot((x / TILE) * TILE + 8 - width / 2.0,
                    (y / TILE) * TILE + 8 - height / 2.0) > width / 2.0) continue;
            double patch = Math.sin(x / 37.0 + phase) + Math.sin(y / 26.0 - phase)
                    + 0.6 * Math.sin((x + y) / 17.0) + random.nextDouble() * 0.28;
            double distance = Double.POSITIVE_INFINITY;
            for (DoorSide door : doors) {
                double along = cx * door.dx() + cy * door.dy();
                double across = cy * door.dx() - cx * door.dy();
                if (along >= 0) distance = Math.min(distance, Math.abs(across - 4 * Math.sin(along / 25.0)));
            }
            distance = Math.min(distance, Math.hypot(cx, cy));
            int tone = patch < -1.25 ? 0 : patch < 0.2 ? 1 : patch < 1.55 ? 2 : 3;
            double edge = 13 + patch * 2 + random.nextDouble() * 3;
            g.setFill(distance < edge ? trail[distance < edge - 5 ? 1 : 0] : greens[tone]);
            g.fillRect(x, y, 4, 4);
            if (distance < edge && random.nextInt(32) == 0) {
                g.setFill(Color.web("#7d805d")); g.fillRect(x, y + 1, 3, 1);
            }
        }
        for (int y = 0; y < height; y += TILE) for (int x = 0; x < width; x += TILE) {
            double cx = x + 8 - width / 2.0, cy = y + 8 - height / 2.0;
            if (round && Math.hypot(cx, cy) > width / 2.0) continue;
            if (Math.min(Math.abs(cx), Math.abs(cy)) < 23 || random.nextInt(6) != 0) continue;
            g.setGlobalAlpha(0.64);
            g.drawImage(grass, random.nextInt(12) * TILE, 144 + random.nextInt(6) * TILE, TILE, TILE, x, y, TILE, TILE);
            g.setGlobalAlpha(1);
            if (random.nextInt(8) == 0) {
                g.setFill(Color.web("#dfcc94")); g.fillRect(x + 5, y + 7, 3, 2); g.fillRect(x + 10, y + 10, 2, 2);
            }
        }
        return floor;
    }
}
