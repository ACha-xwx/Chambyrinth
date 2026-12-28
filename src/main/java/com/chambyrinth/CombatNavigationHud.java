package com.chambyrinth;

import com.chambyrinth.map.ExplorationState;
import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;
import com.chambyrinth.map.RoomShape;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

/** The room radar and arcade wallet share the combat HUD's hard-edged pixel palette. */
final class CombatNavigationHud {
    static final int MAP_WIDTH = 224, MAP_HEIGHT = 154;
    static final int WALLET_WIDTH = 200, WALLET_HEIGHT = 40;
    static final Color ROUTE = Color.web("#557B98");
    private static final int RADAR_LEFT = 34, RADAR_RIGHT = 2, RADAR_BOTTOM = 4;
    private static final Color INK = Color.web("#050A14");
    private static final Color RAIL = Color.web("#355271");
    private static final Color METAL = Color.web("#92ABC6");
    private static final Color GLASS = Color.web("#101D2A", .90);
    private static final Color RADAR_MARK = Color.web("#263F57");
    private static final Color BRASS = Color.web("#D6A03E");
    private static final Color GOLD_SHINE = Color.web("#FFE080");
    private static final Color NAVY_RIM = Color.web("#18274C");
    private static final Color INNER_RULE = Color.web("#263E52");
    private static final Color SHEEN = Color.web("#BADAF8");
    private static final Color ICE = Color.web("#DAFDFF");
    private static final Color PALE = Color.web("#D7E8F6");
    private static final Color DIM = Color.web("#849CB9");
    private static final Color GOLD = Color.web("#FFBC54");
    private static final Color GOLD_WHITE = Color.web("#FFF4CF");
    private static final Color CYAN = Color.web("#61D7F2");
    private static final Color FOG = Color.web("#273B55");
    private static final Color FOG_EDGE = Color.web("#516D8D");
    private static final Color LOCKED = Color.web("#FF8E9F");
    private static final Point2D COIN_ANCHOR = new Point2D(20, 20);

    private final Canvas map = canvas(MAP_WIDTH, MAP_HEIGHT, "hud-navigation");
    private final Canvas wallet = canvas(WALLET_WIDTH, WALLET_HEIGHT, "hud-wallet");
    private final Font caption, coinsFont, mapTitle;
    private final Text measure = new Text();
    private int shownCoins = -1, shownTickets = -1;
    private RadarState shownRadar;

    private record RadarState(String floor, GameMap map, ExplorationState exploration,
                              int room, int explorationHash, int width, int height,
                              boolean revealAll, boolean expanded, boolean battleLocked, int highlight) {}

    CombatNavigationHud(String fontName) {
        caption = new Font(fontName, 12);
        coinsFont = new Font(fontName, 14);
        mapTitle = new Font(fontName, 18);
    }

    Canvas map() { return map; }
    Canvas wallet() { return wallet; }
    Point2D coinAnchor() { return COIN_ANCHOR; }

    void drawMap(String floor, GameMap gameMap, ExplorationState exploration, int currentRoom,
                 boolean revealAll, boolean expanded, boolean battleLocked, double clock, double light) {
        GraphicsContext g = map.getGraphicsContext2D();
        int width = (int) map.getWidth(), height = (int) map.getHeight();
        int explorationHash = 0;
        if (gameMap != null && exploration != null) {
            for (RoomNode room : gameMap.rooms()) {
                explorationHash = 3 * explorationHash + (exploration.isVisited(room.id()) ? 2
                        : exploration.isRevealed(room.id()) ? 1 : 0);
            }
        }
        int highlight = (int) Math.round(8 * light * (.5 + .5 * Math.cos(clock * 7)));
        var state = new RadarState(floor, gameMap, exploration, currentRoom, explorationHash, width, height,
                revealAll, expanded, battleLocked, highlight);
        if (state.equals(shownRadar)) return;
        shownRadar = state;
        g.clearRect(0, 0, width, height);
        int left = expanded ? 0 : RADAR_LEFT;
        int right = width - (expanded ? 0 : RADAR_RIGHT);
        int bottom = height - (expanded ? 0 : RADAR_BOTTOM);
        if (gameMap == null || exploration == null || gameMap.rooms().isEmpty()) {
            rightText(g, floor, right - 10, 8, caption, PALE, right - left - 20);
            return;
        }

        radar(g, left, right, bottom, expanded);
        text(g, floor, left + (expanded ? 24 : 12), expanded ? 16 : 8,
                expanded ? mapTitle : caption, PALE, right - left - (expanded ? 122 : 44));
        if (battleLocked) lock(g, right - 20, 10);
        drawRoutes(g, gameMap, exploration, currentRoom, revealAll, expanded, highlight / 8.0);
        if (expanded) {
            rightText(g, "[Tab] 收起", right - 24, 20, caption, DIM, 96);
            legend(g, width, bottom - 32);
        } else if (battleLocked) {
            rightText(g, "战斗封锁", right - 16, bottom - 22, caption, LOCKED, 72);
        } else {
            text(g, "[Tab] 地图", left + 12, bottom - 22, caption, DIM, 76);
        }
    }

    void drawWallet(int coins, int tickets) {
        if (coins == shownCoins && tickets == shownTickets) return;
        shownCoins = coins;
        shownTickets = tickets;
        var g = wallet.getGraphicsContext2D();
        g.clearRect(0, 0, WALLET_WIDTH, WALLET_HEIGHT);
        coin(g, (int) COIN_ANCHOR.getX(), (int) COIN_ANCHOR.getY());
        String amount = Integer.toString(coins);
        String zeros = "0".repeat(Math.max(0, 5 - amount.length()));
        text(g, zeros, 34, 12, coinsFont, DIM, 92);
        text(g, amount, 34 + textWidth(zeros, coinsFont), 12, coinsFont, GOLD_WHITE, 94);
        ticket(g, 136, 20);
        String coupons = tickets < 10 ? "×0" + tickets : "×" + tickets;
        text(g, coupons, 148, 11, caption, PALE, 48);
    }

    private void drawRoutes(GraphicsContext g, GameMap map, ExplorationState exploration, int currentRoom,
                            boolean revealAll, boolean expanded, double pulse) {
        MapGrid grid = mapGrid(map, this.map, expanded);
        for (RoomNode room : map.rooms()) {
            int roomId = room.id();
            if (!revealAll && !exploration.isRevealed(roomId)) continue;
            for (int neighborId : map.adjacency().get(roomId)) {
                if (roomId >= neighborId || !revealAll && (!exploration.isRevealed(neighborId)
                        || !exploration.isVisited(roomId) && !exploration.isVisited(neighborId))) continue;
                RoomNode next = map.room(neighborId);
                route(g, grid.x(room), grid.y(room), grid.x(next), grid.y(next), expanded ? 4 : 2);
            }
        }
        int size = expanded ? Math.clamp((int) (grid.unit() * .54) / 2 * 2, 6, 32)
                : Math.clamp(((int) grid.unit() - 6) / 2 * 2, 6, 12);
        int half = size / 2;
        for (RoomNode room : map.rooms()) {
            if (!revealAll && !exploration.isRevealed(room.id())) continue;
            int x = grid.x(room), y = grid.y(room);
            boolean known = revealAll || exploration.isVisited(room.id());
            boolean current = room.id() == currentRoom;
            boolean round = room.template().shape() == RoomShape.CIRCLE;
            int roomHeight = round ? size : Math.max(6, size - (expanded ? 4 : 2));
            int top = y - roomHeight / 2;
            int cut = round && size >= 8 ? 4 : 2;
            cutTile(g, x - half - 2, top - 2, size + 4, roomHeight + 4, cut, INK);
            Color fill = known ? roomColor(room.kind()) : FOG;
            cutTile(g, x - half, top, size, roomHeight, cut, current ? GOLD.interpolate(GOLD_WHITE, pulse) : FOG_EDGE);
            rect(g, x - half + 2, top + 2, size - 4, roomHeight - 4, current ? GOLD : fill);
            if (current) rect(g, x - 2, y - 2, 4, 4, GOLD_WHITE);
            else if (known && expanded) roomEmblem(g, room.kind(), x, y);
        }
    }

    static MapGrid mapGrid(GameMap gameMap, Canvas canvas, boolean expanded) {
        var xs = gameMap.rooms().stream().mapToInt(RoomNode::gridX).summaryStatistics();
        var ys = gameMap.rooms().stream().mapToInt(RoomNode::gridY).summaryStatistics();
        int columns = xs.getMax() - xs.getMin() + 1, rows = ys.getMax() - ys.getMin() + 1;
        int left = expanded ? 38 : 50, top = expanded ? 58 : 32;
        double width = canvas.getWidth() - left - (expanded ? 38 : 18);
        double height = canvas.getHeight() - top - (expanded ? 54 : 28);
        double unit = Math.min(width / columns, height / rows);
        if (!expanded) unit = Math.min(unit, 34);
        return new MapGrid(xs.getMin(), ys.getMin(), unit,
                left + (width - columns * unit) / 2, top + (height - rows * unit) / 2);
    }

    record MapGrid(int minX, int minY, double unit, double left, double top) {
        int x(RoomNode room) { return even(left + (room.gridX() - minX + .5) * unit); }
        int y(RoomNode room) { return even(top + (room.gridY() - minY + .5) * unit); }
        private static int even(double value) { return (int) Math.round(value / 2) * 2; }
    }

    private static void route(GraphicsContext g, int x, int y, int nextX, int nextY, int weight) {
        int half = weight / 2;
        if (x == nextX) {
            int top = Math.min(y, nextY), length = Math.abs(y - nextY);
            rect(g, x - half - 1, top, weight + 2, length, INK);
            rect(g, x - half, top, weight, length, ROUTE);
        } else {
            int left = Math.min(x, nextX), length = Math.abs(x - nextX);
            rect(g, left, y - half - 1, length, weight + 2, INK);
            rect(g, left, y - half, length, weight, ROUTE);
        }
    }

    private static void radar(GraphicsContext g, int left, int right, int bottom, boolean expanded) {
        int width = right - left;
        if (expanded) {
            WorkshopFramePainter.fillOctagon(g, left, 0, right, bottom, 16, INK);
            WorkshopFramePainter.fillOctagon(g, left + 2, 2, right - 2, bottom - 2, 14, BRASS);
            WorkshopFramePainter.fillOctagon(g, left + 4, 4, right - 4, bottom - 4, 12, RAIL);
            WorkshopFramePainter.fillOctagon(g, left + 6, 6, right - 6, bottom - 6, 10, NAVY_RIM);
            WorkshopFramePainter.fillOctagon(g, left + 8, 8, right - 8, bottom - 8, 8, INNER_RULE);
            WorkshopFramePainter.clearOctagon(g, left + 10, 10, right - 10, bottom - 10, 6);
            WorkshopFramePainter.fillOctagon(g, left + 10, 10, right - 10, bottom - 10, 6, GLASS);
            rect(g, left + 32, 2, width - 64, 2, GOLD_SHINE);
            rect(g, left + 32, 4, width - 64, 2, SHEEN);
            int center = left + (width / 2 & ~1);
            rect(g, center - 72, 0, 144, 10, INK);
            rect(g, center - 70, 2, 140, 6, BRASS);
            rect(g, center - 68, 2, 136, 2, GOLD_SHINE);
            rect(g, center - 66, 4, 132, 2, NAVY_RIM);
            WorkshopFramePainter.drawDiamond(g, center, 5, CYAN);
            rect(g, center - 1, 3, 2, 2, ICE);
            WorkshopFramePainter.drawDiamond(g, center - 54, 5, GOLD_SHINE);
            WorkshopFramePainter.drawDiamond(g, center + 54, 5, GOLD_SHINE);
            rect(g, left + 32, bottom - 4, width - 64, 2, BRASS);
            WorkshopFramePainter.drawMatrix(g, WorkshopFramePainter.CORNER_FILIGREE, left, 0, false, false);
            WorkshopFramePainter.drawMatrix(g, WorkshopFramePainter.CORNER_FILIGREE, right - 32, 0, true, false);
            WorkshopFramePainter.drawMatrix(g, WorkshopFramePainter.CORNER_FILIGREE, left, bottom - 32, false, true);
            WorkshopFramePainter.drawMatrix(g, WorkshopFramePainter.CORNER_FILIGREE, right - 32, bottom - 32, true, true);
            WorkshopFramePainter.drawSideClasps(g, left, right - 16, (bottom / 2 & ~1) - 8);
            // Keep both horizontal dividers clear of (25, 40) and corner filigree.
            PauseFramePainter.drawRule(g, left + 20, 44, width - 40);
            WorkshopFramePainter.drawDiamond(g, left + 20, 45, BRASS);
            WorkshopFramePainter.drawDiamond(g, right - 20, 45, BRASS);
            PauseFramePainter.drawRule(g, left + 20, bottom - 42, width - 40);
            WorkshopFramePainter.drawDiamond(g, left + 20, bottom - 41, BRASS);
            WorkshopFramePainter.drawDiamond(g, right - 20, bottom - 41, BRASS);
            for (int y = 56; y < bottom - 48; y += 32) {
                for (int x = left + 32; x < right - 24; x += 32) {
                    rect(g, x, y, 2, 2, RADAR_MARK);
                }
            }
            return;
        }
        cutTile(g, left, 0, width, bottom, 10, INK);
        cutTile(g, left + 2, 2, width - 4, bottom - 4, 8, RAIL);
        cutTile(g, left + 4, 4, width - 8, bottom - 8, 6, null);
        cutTile(g, left + 4, 4, width - 8, bottom - 8, 6, GLASS);
        rect(g, left + 14, 2, width - 28, 2, METAL);
        rect(g, left + 12, 4, 4, 2, GOLD);
        rect(g, right - 16, 4, 4, 2, GOLD);
        rect(g, left + 12, bottom - 6, 4, 2, METAL);
        rect(g, right - 16, bottom - 6, 4, 2, METAL);
        for (int y = 32; y < bottom - 24; y += 24) {
            for (int x = left + 22; x < right - 16; x += 24) {
                rect(g, x, y, 2, 2, RADAR_MARK);
            }
        }
    }

    private static void lock(GraphicsContext g, int x, int y) {
        rect(g, x - 2, y - 2, 12, 16, INK);
        rect(g, x + 2, y, 4, 2, GOLD_WHITE);
        rect(g, x, y + 2, 2, 4, GOLD);
        rect(g, x + 6, y + 2, 2, 4, GOLD);
        rect(g, x, y + 6, 8, 6, LOCKED);
        rect(g, x + 4, y + 8, 2, 2, INK);
    }

    private void legend(GraphicsContext g, int width, int y) {
        RoomKind[] kinds = {RoomKind.COMBAT, RoomKind.ELITE, RoomKind.CHEST, RoomKind.SHOP, RoomKind.EVENT, RoomKind.EXIT};
        int step = 92;
        int total = kinds.length * step + 50;
        int x = ((width - total) / 2) & ~1;
        for (RoomKind kind : kinds) {
            cutTile(g, x - 2, y, 12, 12, 2, INK);
            cutTile(g, x, y + 2, 8, 8, 2, roomColor(kind));
            String label = switch (kind) {
                case COMBAT -> "战斗";
                case ELITE -> "精英";
                case CHEST -> "宝箱";
                case SHOP -> "商店";
                case EVENT -> "事件";
                case EXIT -> "出口";
                default -> "";
            };
            text(g, label, x + 14, y, caption, PALE, 42);
            x += step;
        }
        cutTile(g, x - 2, y, 12, 12, 2, INK);
        cutTile(g, x, y + 2, 8, 8, 2, FOG_EDGE);
        text(g, "未踏入", x + 14, y, caption, DIM, 54);
    }

    private static void roomEmblem(GraphicsContext g, RoomKind kind, int x, int y) {
        switch (kind) {
            case CHEST -> {
                rect(g, x - 5, y - 3, 10, 6, GOLD_WHITE);
                rect(g, x - 5, y - 1, 10, 2, INK);
                rect(g, x - 1, y - 1, 2, 2, GOLD);
            }
            case ELITE -> {
                rect(g, x - 4, y + 2, 8, 2, GOLD_WHITE);
                rect(g, x - 2, y - 2, 4, 4, GOLD_WHITE);
                rect(g, x - 1, y - 4, 2, 2, GOLD_WHITE);
            }
            case SHOP -> {
                rect(g, x - 5, y - 3, 10, 4, PALE);
                rect(g, x - 3, y + 1, 6, 2, INK);
            }
            case EVENT -> {
                rect(g, x - 3, y - 5, 6, 2, GOLD_WHITE);
                rect(g, x + 1, y - 3, 2, 2, GOLD_WHITE);
                rect(g, x - 1, y - 1, 4, 2, GOLD_WHITE);
                rect(g, x - 1, y + 3, 2, 2, GOLD_WHITE);
            }
            case EXIT -> {
                rect(g, x - 1, y - 5, 2, 10, PALE);
                rect(g, x - 5, y - 1, 10, 2, PALE);
            }
            default -> { }
        }
    }

    private static Color roomColor(RoomKind kind) {
        return switch (kind) {
            case ENTRANCE -> Color.web("#739AA9");
            case COMBAT -> Color.web("#597891");
            case CHEST -> Color.web("#BB9559");
            case SHOP -> Color.web("#62B3A5");
            case ELITE -> Color.web("#BA7584");
            case EVENT -> Color.web("#AD8BC4");
            case EXIT -> CYAN;
        };
    }

    static void coin(GraphicsContext g, int x, int y) {
        cutTile(g, x - 10, y - 10, 20, 20, 6, INK);
        cutTile(g, x - 8, y - 8, 16, 16, 4, Color.web("#AD712D"));
        cutTile(g, x - 6, y - 8, 12, 14, 4, GOLD);
        rect(g, x - 4, y - 6, 2, 4, GOLD_WHITE);
        rect(g, x - 2, y - 4, 2, 8, Color.web("#9B6125"));
        rect(g, x, y - 4, 2, 8, GOLD_WHITE);
        rect(g, x + 4, y + 2, 2, 4, Color.web("#D68B34"));
    }

    private static void ticket(GraphicsContext g, int x, int y) {
        rect(g, x - 10, y - 8, 20, 16, INK);
        rect(g, x - 8, y - 6, 16, 12, Color.web("#4387AF"));
        rect(g, x - 6, y - 4, 12, 8, CYAN);
        rect(g, x - 8, y - 2, 2, 4, INK);
        rect(g, x + 6, y - 2, 2, 4, INK);
        rect(g, x - 2, y - 2, 4, 4, Color.web("#0A3454"));
        rect(g, x - 6, y - 4, 4, 2, PALE);
    }

    /** The corners use two-pixel stairs even when a room cell is smaller than a frame corner. */
    private static void cutTile(GraphicsContext g, int x, int y, int w, int h, int cut, Color fill) {
        band(g, x, y + cut, w, h - 2 * cut, fill);
        for (int offset = 0; offset < cut; offset += 2) {
            int inset = cut - offset;
            band(g, x + inset, y + offset, w - 2 * inset, 2, fill);
            band(g, x + inset, y + h - offset - 2, w - 2 * inset, 2, fill);
        }
    }

    private static void band(GraphicsContext g, int x, int y, int w, int h, Color fill) {
        if (fill == null) g.clearRect(x, y, w, h);
        else rect(g, x, y, w, h, fill);
    }

    private int textWidth(String value, Font font) {
        measure.setFont(font);
        measure.setText(value);
        return (int) Math.ceil(measure.getLayoutBounds().getWidth());
    }

    private void rightText(GraphicsContext g, String value, int right, int y, Font font, Color color, int maxWidth) {
        text(g, value, right - Math.min(maxWidth, textWidth(value, font)), y, font, color, maxWidth);
    }

    private static void text(GraphicsContext g, String value, int x, int y, Font font, Color color, int maxWidth) {
        g.setFont(font);
        g.setFill(INK);
        g.fillText(value, x - 2, y, maxWidth);
        g.fillText(value, x + 2, y, maxWidth);
        g.fillText(value, x, y - 2, maxWidth);
        g.fillText(value, x, y + 2, maxWidth);
        g.setFill(color);
        g.fillText(value, x, y, maxWidth);
    }

    private static void rect(GraphicsContext g, int x, int y, int width, int height, Color color) {
        g.setFill(color);
        g.fillRect(x, y, width, height);
    }

    private static Canvas canvas(int width, int height, String id) {
        Canvas canvas = new Canvas(width, height);
        canvas.setId(id);
        canvas.setMouseTransparent(true);
        var g = canvas.getGraphicsContext2D();
        g.setTextBaseline(VPos.TOP);
        g.setImageSmoothing(false);
        return canvas;
    }
}
