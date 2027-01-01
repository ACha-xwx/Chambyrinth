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
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

/** The room radar and arcade wallet share the combat HUD's hard-edged pixel palette. */
final class CombatNavigationHud {
    static final int MAP_WIDTH = 224, MAP_HEIGHT = 154;
    static final int WALLET_WIDTH = 224, WALLET_HEIGHT = 38;
    static final Color ROUTE = Color.web("#557B98");
    private static final int RADAR_LEFT = 14, RADAR_TOP = 12, RADAR_RIGHT = 14, RADAR_BOTTOM = 8;
    private static final int BADGE_WIDTH = 108, BADGE_HEIGHT = 38, BADGE_GAP = 8;
    private static final int COIN_SRC_X = 56 + 16, COIN_SRC_Y = 19, COIN_SRC_SIZE = 24;
    private static final double WALLET_PULSE_SECONDS = .35;
    private static final int WALLET_PULSE_STEPS = 12;

    private static final Color INK = Color.web("#050A14");
    private static final Color RAIL = Color.web("#355271");
    private static final Color METAL = Color.web("#92ABC6");
    private static final Color GLASS = Color.web("#101D2A", .90);
    private static final Color CHART_RING = Color.web("#1A3046");
    private static final Color CHART_AXIS = Color.web("#16283B");
    private static final Color CHART_TICK = Color.web("#2B4863");
    private static final Color RADAR_MARK = Color.web("#263F57");
    private static final Color BRASS = Color.web("#D6A03E");
    private static final Color GOLD_SHINE = Color.web("#FFE080");
    private static final Color NAVY_RIM = Color.web("#18274C");
    private static final Color INNER_RULE = Color.web("#263E52");
    private static final Color HEADER_PLATE = Color.web("#0A1522");
    private static final Color SHEEN = Color.web("#BADAF8");
    private static final Color ICE = Color.web("#DAFDFF");
    private static final Color PALE = Color.web("#D7E8F6");
    private static final Color DIM = Color.web("#849CB9");
    private static final Color GOLD = Color.web("#FFBC54");
    private static final Color GOLD_WHITE = Color.web("#FFF4CF");
    private static final Color CYAN = Color.web("#61D7F2");
    private static final Color CYAN_DARK = Color.web("#206384");
    private static final Color FOG = Color.web("#1B2B40");
    private static final Color FOG_EDGE = Color.web("#4D698A");
    private static final Color FOG_GLYPH = Color.web("#6584A6");
    private static final Color ROUTE_GLOW = Color.web("#8BC3E4");
    private static final Color ROUTE_FRONTIER = Color.web("#3D5B78");
    private static final Color LOCKED = Color.web("#FF8E9F");
    private static final Color LOCKED_SOFT = Color.web("#FFB8C8");
    private static final Color LOCKED_TEXT = Color.web("#FFE8EF");
    private static final Color LOCKED_BRIGHT = Color.web("#FF5072");
    private static final Color LOCKED_RIM = Color.web("#A82E4C");
    private static final Color LOCKED_PLATE = Color.web("#38101F");
    private static final Color LOCKED_AXIS = Color.web("#2B1622");
    private static final Color LOCKED_RING = Color.web("#4D1E30");
    private static final Color LOCKED_DOT = Color.web("#3D1B2A");
    private static final int SMOKE_STEPS = 32;
    private static final Color SMOKE_SILHOUETTE = Color.web("#3A0A1B", .86);
    private static final Color SMOKE_DARK = Color.web("#66122B", .88);
    private static final Color SMOKE_MID = Color.web("#AC1E42", .90);
    private static final Color SMOKE_CREST = Color.web("#E83E64", .92);
    private static final Color SMOKE_WISP = Color.web("#521024", .68);
    private static final Color SMOKE_EMBER = Color.web("#FFAAC0", .92);
    private static final Color INNER_MIST_EDGE = Color.web("#8C1838", .26);
    private static final Color INNER_MIST_SOFT = Color.web("#5C0F26", .14);
    private static final Color BOSS_FILL = Color.web("#8A203C");
    private static final Color BOSS_EDGE = Color.web("#FF637E");
    private static final Color BOSS_GLOW = Color.web("#FF3D5E");
    private static final Color ELITE_FILL = Color.web("#9A3D58");
    private static final Color ELITE_EDGE = Color.web("#F395AA");
    private static final Color CHEST_FILL = Color.web("#9C7032");
    private static final Color CHEST_EDGE = Color.web("#F2CA78");
    private static final Color CHEST_WOOD = Color.web("#6E441E");
    private static final Color SHOP_FILL = Color.web("#2E7D78");
    private static final Color SHOP_EDGE = Color.web("#7EE4D6");
    private static final Color SHOP_DARK = Color.web("#18444A");
    private static final Color SHOP_STRIPE = Color.web("#1D6C65");
    private static final Color SHOP_CREAM = Color.web("#FFF8E8");
    private static final Color EVENT_FILL = Color.web("#6F4D96");
    private static final Color EVENT_EDGE = Color.web("#D4B0FF");
    private static final Color EVENT_BRIGHT = Color.web("#EFE0FF");
    private static final Color EXIT_FILL = Color.web("#21769A");
    private static final Color EXIT_EDGE = Color.web("#78EAFF");
    private static final Color ENTRANCE_FILL = Color.web("#3E6E80");
    private static final Color ENTRANCE_EDGE = Color.web("#93C8D8");
    private static final Color COMBAT_FILL = Color.web("#385470");
    private static final Color COMBAT_EDGE = Color.web("#7698B8");
    private static final Color SKULL_BONE = Color.web("#FFF8E8");
    private static final Color SKULL_MID = Color.web("#D3DDEA");
    private static final Color SKULL_SHADE = Color.web("#9BB0C8");
    private static final Color WALLET_PLATE = Color.web("#0B1220");
    private static final Color WALLET_LINER = Color.web("#131A2C");
    private static final Color WALLET_RIM = Color.web("#3A4668");
    private static final Color WALLET_SHEEN = Color.web("#6D7FA8");
    private static final Color WALLET_SHADOW = Color.web("#050A14", .86);
    private static final Color GOLD_TOP = Color.web("#FFFCE4");
    private static final Color GOLD_LOW = Color.web("#E89B2E");
    private static final Color TICKET_TOP = Color.web("#F4FCFF");
    private static final Color TICKET_MID = Color.web("#7EEBFF");
    private static final Color TICKET_LOW = Color.web("#3AAFD6");
    private static final Color TICKET_PULSE = Color.web("#58E6FF");
    private static final Point2D COIN_ANCHOR = new Point2D(20, 18);
    private static final int TICKET_CENTER_X = BADGE_WIDTH + BADGE_GAP + 20;

    // Hand-crafted 2px-grid pixel emblems matching CombatVitalsHud's ink-outlined multi-tone style.
    private static final String[] BOSS_SKULL = {
            ".KK.KKK.KK.",
            "KGGKGWGKGGK",
            ".KGGGRGGGK.",
            ".KWWWWWWWK.",
            "KWWWHHHWWWK",
            "KWKRKHKRKWK",
            "KWKKKHKKKWK",
            ".KWHMKMHWK.",
            "..KMMMMMK..",
            "..KMKMKMK..",
            "...KKKKK..."
    };
    private static final String[] ELITE_SKULL = {
            "..KKKKK..",
            ".KWWWWWK.",
            "KWWWHWWWK",
            "KWKKHKKWK",
            "KWKKHKKWK",
            ".KWHKHWK.",
            "..KMMMK..",
            "..KMKMK..",
            "...KKK..."
    };
    private static final String[] CHEST_ICON = {
            ".KKKKKKKKK.",
            "KGGGGGGGGGK",
            "KGWWHHHWWGK",
            "KGGDDDDDGGK",
            "KKKKKWKKKKK",
            "KGGDKGKDGGK",
            "KGGDDDDDGGK",
            "KGGGGGGGGGK",
            ".KKKKKKKKK."
    };
    private static final String[] SHOP_ICON = {
            "..KKKKKKK..",
            ".KWTWTWTWK.",
            "KWWTWTWTWWK",
            "KWHKHKHKHWK",
            ".KKKKKKKKK.",
            "..KDDGDDK..",
            "..KDGWGDK..",
            "..KDDGDDK..",
            "..KHHHHHK..",
            "..KKKKKKK.."
    };
    private static final String[] EVENT_ICON = {
            "..KKKKK..",
            ".KWWWWWK.",
            "KWWHHHWWK",
            "KWK..KHHK",
            ".KK.KHHK.",
            "...KHHK..",
            "...KMK...",
            "...KKK...",
            "...KWK...",
            "...KKK..."
    };
    private static final String[] PORTAL_ICON = {
            "...KKKKK...",
            ".KKGGGGGKK.",
            "KGGHHHHHGGK",
            "KGHWMMMWGHK",
            "KGHMWWWMGHK",
            "KGHWWWWWGHK",
            "KGHMWWWMGHK",
            "KGHWMMMWGHK",
            "KGGHHHHHGGK",
            ".KKGGGGGKK.",
            "...KKKKK..."
    };
    private static final String[] ENTRANCE_ICON = {
            "....K....",
            "...KWK...",
            "..KWHWK..",
            ".KWMMMWK.",
            "KWHMWMHWK",
            ".KWMMMWK.",
            "..KWHWK..",
            "...KWK...",
            "....K...."
    };
    private static final String[] FOG_ICON = {
            ".KKKKK.",
            "KMMMMMK",
            "KM..KMK",
            ".K.KMK.",
            "..KMK..",
            "..KKK..",
            "..KMK..",
            "..KKK.."
    };
    private static final String[] PLAYER_BEACON = {
            "...K...",
            "..KWK..",
            ".KWGWK.",
            "KWWGWWK",
            ".KWGWK.",
            "..KWK..",
            "...K..."
    };
    private static final String BOSS_KEYS = "KWHMRG";
    private static final Color[] BOSS_PALETTE = {INK, SKULL_BONE, SKULL_MID, SKULL_SHADE, BOSS_GLOW, GOLD_SHINE};
    private static final String SKULL_KEYS = "KWHM";
    private static final Color[] SKULL_PALETTE = {INK, SKULL_BONE, SKULL_MID, SKULL_SHADE};
    private static final String CHEST_KEYS = "KWGHD";
    private static final Color[] CHEST_PALETTE = {INK, GOLD_WHITE, GOLD_SHINE, BRASS, CHEST_WOOD};
    private static final String SHOP_KEYS = "KWTGHDC";
    private static final Color[] SHOP_PALETTE = {INK, SHOP_CREAM, SHOP_STRIPE, GOLD_SHINE, SHOP_EDGE, SHOP_DARK, SHOP_FILL};
    private static final String EVENT_KEYS = "KWHM";
    private static final Color[] EVENT_PALETTE = {INK, EVENT_BRIGHT, EVENT_EDGE, EVENT_FILL};
    private static final String PORTAL_KEYS = "KWGHM";
    private static final Color[] PORTAL_PALETTE = {INK, ICE, GOLD_SHINE, EXIT_EDGE, CYAN_DARK};
    private static final String ENTRANCE_KEYS = "KWHM";
    private static final Color[] ENTRANCE_PALETTE = {INK, ICE, ENTRANCE_EDGE, ENTRANCE_FILL};
    private static final String FOG_KEYS = "KM";
    private static final Color[] FOG_PALETTE = {INK, FOG_GLYPH};
    private static final String PLAYER_KEYS = "KWG";
    private static final Color[] PLAYER_PALETTE = {INK, GOLD_TOP, GOLD_SHINE};

    // Asymmetric compound smoke plume anchors around the locked minimap perimeter:
    // {side (0=top,1=bottom,2=left,3=right), fraction 0..1, scale, phaseBias}
    private static final double[][] SMOKE_PLUMES = {
            {0, .18, 1.30, 0.0},
            {0, .54, 0.90, 1.2},
            {0, .85, 1.12, 2.3},
            {2, .26, .95, 0.6},
            {2, .72, .80, 1.8},
            {3, .22, .95, 1.4},
            {3, .68, .85, 2.6},
            {1, .28, .65, 0.9},
            {1, .74, .60, 2.1}
    };
    private static final int[] MINI_RING_X = ringOffsets(32, 34, true);
    private static final int[] MINI_RING_Y = ringOffsets(32, 34, false);
    private static final int[] ASTRO_INNER_X = ringOffsets(48, 96, true);
    private static final int[] ASTRO_INNER_Y = ringOffsets(48, 96, false);
    private static final int[] ASTRO_OUTER_X = ringOffsets(80, 168, true);
    private static final int[] ASTRO_OUTER_Y = ringOffsets(80, 168, false);

    private record LegendEntry(String label, Color fill, Color rim, String[] glyph,
                               String keys, Color[] palette, boolean dashed) {}

    private static final LegendEntry[] LEGEND_NORMAL = {
            new LegendEntry("当前", GOLD, GOLD_SHINE, PLAYER_BEACON, PLAYER_KEYS, PLAYER_PALETTE, false),
            new LegendEntry("入口", ENTRANCE_FILL, ENTRANCE_EDGE, ENTRANCE_ICON, ENTRANCE_KEYS, ENTRANCE_PALETTE, false),
            new LegendEntry("战斗", COMBAT_FILL, COMBAT_EDGE, null, null, null, false),
            new LegendEntry("精英", ELITE_FILL, ELITE_EDGE, ELITE_SKULL, SKULL_KEYS, SKULL_PALETTE, false),
            new LegendEntry("宝箱", CHEST_FILL, CHEST_EDGE, CHEST_ICON, CHEST_KEYS, CHEST_PALETTE, false),
            new LegendEntry("商店", SHOP_FILL, SHOP_EDGE, SHOP_ICON, SHOP_KEYS, SHOP_PALETTE, false),
            new LegendEntry("事件", EVENT_FILL, EVENT_EDGE, EVENT_ICON, EVENT_KEYS, EVENT_PALETTE, false),
            new LegendEntry("出口", EXIT_FILL, EXIT_EDGE, PORTAL_ICON, PORTAL_KEYS, PORTAL_PALETTE, false),
            new LegendEntry("未踏入", FOG, FOG_EDGE, FOG_ICON, FOG_KEYS, FOG_PALETTE, true)
    };
    private static final LegendEntry[] LEGEND_BOSS = {
            LEGEND_NORMAL[0], LEGEND_NORMAL[1], LEGEND_NORMAL[2], LEGEND_NORMAL[3],
            LEGEND_NORMAL[4], LEGEND_NORMAL[5], LEGEND_NORMAL[6],
            new LegendEntry("首领", BOSS_FILL, BOSS_EDGE, BOSS_SKULL, BOSS_KEYS, BOSS_PALETTE, false),
            LEGEND_NORMAL[8]
    };

    private static int[] ringOffsets(int steps, int radius, boolean cosine) {
        int[] out = new int[steps];
        for (int i = 0; i < steps; i++) {
            double a = i * (Math.PI * 2 / steps);
            out[i] = (int) Math.round(((cosine ? Math.cos(a) : Math.sin(a)) * radius) / 2) * 2;
        }
        return out;
    }

    private static Image coinSprite;

    private final Canvas map = canvas(MAP_WIDTH, MAP_HEIGHT, "hud-navigation");
    private final Canvas wallet = canvas(WALLET_WIDTH, WALLET_HEIGHT, "hud-wallet");
    private final Font caption, microFont, coinsFont, mapTitle;
    private final Text measure = new Text();
    private final double[] plumeSway = new double[SMOKE_PLUMES.length];
    private final int[] legendWidths = new int[LEGEND_NORMAL.length];
    private int shownCoins = -1, shownTickets = -1;
    private double coinPulse, ticketPulse;
    private int drawnCoinPulse = -1, drawnTicketPulse = -1;

    // Scalar cache fields avoid allocating a RadarState record 60 times/sec on cache hits.
    private boolean hasRadar;
    private String lastFloor, lastMapKey, lastAccessible;
    private GameMap lastMap;
    private ExplorationState lastExploration;
    private int lastRoom, lastWidth, lastHeight, lastHighlight, lastSmokePhase;
    private long lastExplorationHash;
    private boolean lastRevealAll, lastExpanded, lastBattleLocked;

    CombatNavigationHud(String fontName) {
        caption = new Font(fontName, 12);
        microFont = new Font(fontName, 10);
        coinsFont = new Font(fontName, 16);
        mapTitle = new Font(fontName, 18);
    }

    Canvas map() { return map; }
    Canvas wallet() { return wallet; }
    Point2D coinAnchor() { return COIN_ANCHOR; }

    void drawMap(String floor, GameMap gameMap, ExplorationState exploration, int currentRoom,
                 boolean revealAll, boolean expanded, boolean battleLocked, double clock, double light) {
        drawMap(floor, gameMap, exploration, currentRoom, revealAll, expanded, battleLocked, clock, light, "Tab");
    }

    void drawMap(String floor, GameMap gameMap, ExplorationState exploration, int currentRoom,
                 boolean revealAll, boolean expanded, boolean battleLocked, double clock, double light, String mapKey) {
        GraphicsContext g = map.getGraphicsContext2D();
        int width = (int) map.getWidth(), height = (int) map.getHeight();
        long explorationHash = 0;
        int visitedCount = 0;
        if (gameMap != null && exploration != null) {
            var rooms = gameMap.rooms();
            for (int i = 0; i < rooms.size(); i++) {
                int id = rooms.get(i).id();
                boolean visited = exploration.isVisited(id);
                if (visited) visitedCount++;
                explorationHash = 3L * explorationHash + (visited ? 2 : exploration.isRevealed(id) ? 1 : 0);
            }
        }
        double safeLight = Double.isFinite(light) ? Math.clamp(light, 0, 1) : 0;
        double safeClock = Double.isFinite(clock) ? clock : 0;
        int highlight = (int) Math.round(8 * safeLight * (.5 + .5 * Math.cos(safeClock * 7)));
        int smokePhase = battleLocked && !expanded && safeLight > 0 && Double.isFinite(clock)
                ? (int) Math.floorMod((long) Math.floor(safeClock * 16), SMOKE_STEPS) : -1;
        if (hasRadar
                && java.util.Objects.equals(floor, lastFloor)
                && gameMap == lastMap
                && exploration == lastExploration
                && currentRoom == lastRoom
                && explorationHash == lastExplorationHash
                && width == lastWidth && height == lastHeight
                && revealAll == lastRevealAll
                && expanded == lastExpanded
                && battleLocked == lastBattleLocked
                && highlight == lastHighlight
                && smokePhase == lastSmokePhase
                && java.util.Objects.equals(mapKey, lastMapKey)) {
            return;
        }
        hasRadar = true;
        lastFloor = floor;
        lastMap = gameMap;
        lastExploration = exploration;
        lastRoom = currentRoom;
        lastExplorationHash = explorationHash;
        lastWidth = width;
        lastHeight = height;
        lastRevealAll = revealAll;
        lastExpanded = expanded;
        lastBattleLocked = battleLocked;
        lastHighlight = highlight;
        lastSmokePhase = smokePhase;
        lastMapKey = mapKey;

        String safeFloor = floor == null ? "" : floor;
        String safeKey = mapKey == null || mapKey.isEmpty() ? "Tab" : mapKey;
        String accessible = gameMap == null ? safeFloor
                : safeFloor + " " + (battleLocked && !expanded ? "战斗封锁" : "[" + safeKey + "] " + (expanded ? "收起" : "地图"));
        if (!accessible.equals(lastAccessible)) {
            lastAccessible = accessible;
            map.setAccessibleText(accessible);
        }
        g.clearRect(0, 0, width, height);
        int left = expanded ? 0 : RADAR_LEFT;
        int top = expanded ? 0 : RADAR_TOP;
        int right = width - (expanded ? 0 : RADAR_RIGHT);
        int bottom = height - (expanded ? 0 : RADAR_BOTTOM);
        if (gameMap == null || exploration == null || gameMap.rooms().isEmpty()) {
            rightText(g, safeFloor, right - 10, top + 8, caption, PALE, right - left - 20);
            return;
        }

        boolean bossFloor = hasBossRoom(gameMap);
        int totalRooms = gameMap.rooms().size();
        int visitedRooms = revealAll ? totalRooms : visitedCount;
        int shakeX = 0, shakeY = 0;
        if (battleLocked && !expanded && smokePhase >= 0) {
            int burst = smokePhase % (SMOKE_STEPS / 2);
            if (burst == 0) { shakeX = 2; shakeY = 0; }
            else if (burst == 1) { shakeX = -2; shakeY = -2; }
            else if (burst == 2) { shakeX = 2; shakeY = -2; }
            else if (burst == 3) { shakeX = -2; shakeY = 0; }
        }
        int frameLeft = left + shakeX;
        int frameTop = top + shakeY;
        int frameRight = right + shakeX;
        int frameBottom = bottom + shakeY;

        radar(g, frameLeft, frameTop, frameRight, frameBottom, expanded, battleLocked, highlight / 8.0, smokePhase, width, height);
        if (expanded) {
            drawExpandedHeader(g, safeFloor, frameLeft, frameRight, visitedRooms, totalRooms, bossFloor, safeKey);
        } else {
            if (battleLocked) {
                int lockShake = smokePhase >= 0 && (smokePhase % (SMOKE_STEPS / 2)) < 4
                        ? ((smokePhase & 1) == 0 ? 2 : -2) : 0;
                int lockX = frameRight - 20 + lockShake;
                int floorMaxW = Math.max(40, (frameRight - 24) - (frameLeft + 10) - 6);
                text(g, safeFloor, frameLeft + 10, frameTop + 7, caption, LOCKED_TEXT, floorMaxW);
                lock(g, lockX, frameTop + 5);
            } else {
                String prog = visitedRooms + "/" + totalRooms;
                int pw = Math.max(30, (textWidth(prog, microFont) + 10 + 1) & ~1);
                int badgeX = frameRight - 10 - pw;
                int floorMaxW = Math.max(40, badgeX - (frameLeft + 10) - 6);
                text(g, safeFloor, frameLeft + 10, frameTop + 7, caption, PALE, floorMaxW);
                cutTile(g, badgeX, frameTop + 5, pw, 14, 2, INK);
                rect(g, badgeX + 2, frameTop + 7, pw - 4, 10, HEADER_PLATE);
                int tw = textWidth(prog, microFont);
                text(g, prog, badgeX + (pw - tw) / 2, frameTop + 7, microFont, CYAN, pw - 4);
            }
        }

        drawRoutes(g, gameMap, exploration, currentRoom, revealAll, expanded, highlight / 8.0, shakeX, shakeY);

        if (expanded) {
            legend(g, width, frameBottom - 34, bossFloor);
        } else if (battleLocked) {
            int pillX = frameRight - 76;
            int maxKeyW = Math.max(26, pillX - 6 - (frameLeft + 10) - 29);
            drawLockedKeyHint(g, frameLeft + 10, frameBottom - 19, safeKey, maxKeyW);
            drawLockPill(g, pillX, frameBottom - 19, 66, 16);
        } else {
            String tag = bossFloor ? "首领层" : "探索中";
            int tagW = Math.min(46, textWidth(tag, microFont));
            int maxKeyW = Math.max(26, (frameRight - 10 - tagW) - 8 - (frameLeft + 10) - 32);
            drawKeyHint(g, frameLeft + 10, frameBottom - 19, safeKey, "地图", true, maxKeyW);
            rightText(g, tag, frameRight - 10, frameBottom - 16, microFont, bossFloor ? LOCKED : DIM, 46);
        }
    }

    private int keyCapWidth(String key, boolean compact, int maxWidth) {
        int raw = Math.max(compact ? 26 : 30, (textWidth(key, microFont) + 10 + 1) & ~1);
        return Math.min(maxWidth & ~1, raw);
    }

    private void drawExpandedHeader(GraphicsContext g, String floor, int left, int right,
                                    int visited, int total, boolean bossFloor, String mapKey) {
        int titleX = left + 26;
        String progress = "已探 " + visited + "/" + total;
        int progW = Math.max(76, (textWidth(progress, caption) + 22 + 1) & ~1);
        int bossW = bossFloor ? 68 : 0;
        int keyW = keyCapWidth(mapKey, false, 110);
        int actionW = textWidth("收起", caption);
        int hintX = (right - 26 - keyW - 6 - actionW) & ~1;
        int badgesSpan = progW + (bossFloor ? 8 + bossW : 0);
        int maxTitleW = Math.max(80, hintX - titleX - 14 - badgesSpan - 12);
        text(g, floor, titleX, 16, mapTitle, GOLD_TOP, maxTitleW);
        int badgeX = (titleX + Math.min(maxTitleW, textWidth(floor, mapTitle)) + 14 + 1) & ~1;
        drawHeaderChip(g, badgeX, 16, progW, 20, CYAN, HEADER_PLATE, RAIL, progress, PALE);
        if (bossFloor) {
            drawHeaderChip(g, badgeX + progW + 8, 16, bossW, 20, BOSS_GLOW, LOCKED_PLATE, LOCKED_RIM, "首领层", LOCKED);
        }
        drawKeyHint(g, hintX, 17, mapKey, "收起", false, 110);
    }

    private void drawHeaderChip(GraphicsContext g, int x, int y, int w, int h,
                                Color diamond, Color face, Color rim, String label, Color ink) {
        cutTile(g, x, y, w, h, 4, INK);
        cutTile(g, x + 2, y + 2, w - 4, h - 4, 2, rim);
        rect(g, x + 4, y + 4, w - 8, h - 8, face);
        WorkshopFramePainter.drawDiamond(g, x + 10, y + h / 2, diamond);
        text(g, label, x + 16, y + 2, caption, ink, w - 20);
    }

    private void drawKeyHint(GraphicsContext g, int x, int y, String key, String action, boolean compact, int maxKeyW) {
        int keyW = keyCapWidth(key, compact, maxKeyW);
        int h = compact ? 16 : 18;
        cutTile(g, x, y, keyW, h, 2, INK);
        rect(g, x + 2, y + 2, keyW - 4, h - 4, compact ? RAIL : BRASS);
        rect(g, x + 2, y + 2, keyW - 4, 2, compact ? METAL : GOLD_SHINE);
        rect(g, x + 4, y + 4, keyW - 8, h - 8, HEADER_PLATE);
        int kw = Math.min(keyW - 6, textWidth(key, microFont));
        text(g, key, x + (keyW - kw) / 2, y + (compact ? 2 : 3), microFont, compact ? GOLD_SHINE : GOLD_TOP, keyW - 6);
        text(g, action, x + keyW + 6, y + (compact ? 1 : 2), caption, compact ? PALE : DIM, 48);
    }

    private void drawLockedKeyHint(GraphicsContext g, int x, int y, String key, int maxKeyW) {
        int keyW = keyCapWidth(key, true, maxKeyW);
        cutTile(g, x, y, keyW, 16, 2, INK);
        rect(g, x + 2, y + 2, keyW - 4, 12, LOCKED_RIM);
        rect(g, x + 4, y + 4, keyW - 8, 8, LOCKED_PLATE);
        int kw = Math.min(keyW - 6, textWidth(key, microFont));
        text(g, key, x + (keyW - kw) / 2, y + 2, microFont, LOCKED_SOFT, keyW - 6);
        text(g, "锁定", x + keyW + 5, y + 2, microFont, LOCKED_SOFT, 24);
    }

    private void drawLockPill(GraphicsContext g, int x, int y, int w, int h) {
        cutTile(g, x, y, w, h, 2, LOCKED_BRIGHT);
        rect(g, x + 4, y, w - 8, 2, LOCKED_SOFT);
        rect(g, x + 2, y + 2, w - 4, h - 4, LOCKED_PLATE);
        int tw = textWidth("战斗封锁", microFont);
        text(g, "战斗封锁", x + (w - tw) / 2, y + 2, microFont, LOCKED_TEXT, w - 8);
    }

    void pulseCoins() {
        coinPulse = WALLET_PULSE_SECONDS;
    }

    void pulseTickets() {
        ticketPulse = WALLET_PULSE_SECONDS;
    }

    void tickWallet(double dt) {
        tickWallet(dt, 1);
    }

    void tickWallet(double dt, double flash) {
        if ((coinPulse <= 0 && ticketPulse <= 0) || !(dt > 0) || !Double.isFinite(dt)) return;
        coinPulse = Math.max(0, coinPulse - dt);
        ticketPulse = Math.max(0, ticketPulse - dt);
        if (shownCoins >= 0) drawWallet(shownCoins, shownTickets, flash);
    }

    private static int pulseStep(double remaining, double flash) {
        double intensity = Double.isFinite(flash) ? Math.clamp(flash, 0, 1) : 1;
        if (remaining <= 0 || intensity <= 0) return 0;
        return Math.clamp((int) Math.ceil(remaining / WALLET_PULSE_SECONDS * intensity * WALLET_PULSE_STEPS),
                0, WALLET_PULSE_STEPS);
    }

    void drawWallet(int coins, int tickets) {
        drawWallet(coins, tickets, 1);
    }

    void drawWallet(int coins, int tickets, double flash) {
        int coinStep = pulseStep(coinPulse, flash), ticketStep = pulseStep(ticketPulse, flash);
        if (coins == shownCoins && tickets == shownTickets
                && coinStep == drawnCoinPulse && ticketStep == drawnTicketPulse) return;
        shownCoins = coins;
        shownTickets = tickets;
        drawnCoinPulse = coinStep;
        drawnTicketPulse = ticketStep;
        var g = wallet.getGraphicsContext2D();
        g.clearRect(0, 0, WALLET_WIDTH, WALLET_HEIGHT);
        double cp = coinStep / (double) WALLET_PULSE_STEPS;
        double tp = ticketStep / (double) WALLET_PULSE_STEPS;
        walletBadge(g, 0, 0, BADGE_WIDTH, BADGE_HEIGHT, cp, GOLD_SHINE);
        coin(g, (int) COIN_ANCHOR.getX(), (int) COIN_ANCHOR.getY());
        counterText(g, "×" + coins, 34, 10, 66, GOLD_TOP, GOLD_SHINE, GOLD_LOW);
        int rightX = BADGE_WIDTH + BADGE_GAP;
        walletBadge(g, rightX, 0, BADGE_WIDTH, BADGE_HEIGHT, tp, TICKET_PULSE);
        ticket(g, TICKET_CENTER_X, (int) COIN_ANCHOR.getY());
        counterText(g, "×" + tickets, rightX + 36, 10, 62, TICKET_TOP, TICKET_MID, TICKET_LOW);
    }

    private static void walletBadge(GraphicsContext g, int x, int y, int w, int h, double pulse, Color pulseColor) {
        int bw = w - 2, bh = h - 2;
        cutTile(g, x + 2, y + 2, bw, bh, 4, WALLET_SHADOW);
        cutTile(g, x, y, bw, bh, 4, INK);
        cutTile(g, x + 2, y + 2, bw - 4, bh - 4, 2, WALLET_RIM.interpolate(pulseColor, pulse));
        cutTile(g, x + 4, y + 4, bw - 8, bh - 8, 2, WALLET_PLATE.interpolate(pulseColor, .18 * pulse));
        rect(g, x + 6, y + 6, bw - 12, 14, WALLET_LINER.interpolate(pulseColor, .24 * pulse));
        rect(g, x + 6, y + 2, bw - 12, 2, WALLET_SHEEN.interpolate(Color.WHITE, pulse));
        Color rivet = pulse > 0 ? pulseColor : WALLET_SHEEN;
        rect(g, x + 4, y + 4, 2, 2, rivet);
        rect(g, x + bw - 6, y + 4, 2, 2, rivet);
        if (pulse > 0) rect(g, x + 6, y + bh - 4, bw - 12, 2, pulseColor.deriveColor(0, 1, 1, .85 * pulse));
    }

    private void counterText(GraphicsContext g, String value, int x, int y, int maxWidth,
                             Color top, Color mid, Color low) {
        g.setFont(coinsFont);
        g.setFill(INK);
        g.fillText(value, x - 2, y, maxWidth);
        g.fillText(value, x + 2, y, maxWidth);
        g.fillText(value, x, y - 2, maxWidth);
        g.fillText(value, x, y + 2, maxWidth);
        g.fillText(value, x + 2, y + 2, maxWidth);
        g.setFill(new LinearGradient(0, y, 0, y + 16, false, CycleMethod.NO_CYCLE,
                new Stop(0, top), new Stop(.31, top),
                new Stop(.32, mid), new Stop(.68, mid),
                new Stop(.69, low), new Stop(1, low)));
        g.fillText(value, x, y, maxWidth);
    }

    private void drawRoutes(GraphicsContext g, GameMap map, ExplorationState exploration, int currentRoom,
                            boolean revealAll, boolean expanded, double pulse, int ox, int oy) {
        MapGrid grid = mapGrid(map, this.map, expanded);
        for (RoomNode room : map.rooms()) {
            int roomId = room.id();
            if (!revealAll && !exploration.isRevealed(roomId)) continue;
            for (int neighborId : map.adjacency().get(roomId)) {
                if (roomId >= neighborId || !revealAll && (!exploration.isRevealed(neighborId)
                        || !exploration.isVisited(roomId) && !exploration.isVisited(neighborId))) continue;
                RoomNode next = map.room(neighborId);
                boolean bothVisited = revealAll || (exploration.isVisited(roomId) && exploration.isVisited(neighborId));
                route(g, grid.x(room) + ox, grid.y(room) + oy, grid.x(next) + ox, grid.y(next) + oy, expanded, bothVisited);
            }
        }
        int baseSize = expanded ? Math.clamp((int) (grid.unit() * .58) / 2 * 2, 12, 44)
                : Math.clamp(((int) grid.unit() - 6) / 2 * 2, 6, 12);
        for (RoomNode room : map.rooms()) {
            if (!revealAll && !exploration.isRevealed(room.id())) continue;
            int x = grid.x(room) + ox, y = grid.y(room) + oy;
            boolean known = revealAll || exploration.isVisited(room.id());
            boolean current = room.id() == currentRoom;
            boolean boss = isBossRoom(room);
            boolean round = room.template().shape() == RoomShape.CIRCLE;
            int size = expanded && boss ? Math.min(48, baseSize + 4) : baseSize;
            int half = size / 2;
            int roomHeight = round ? size : Math.max(6, size - (expanded ? 6 : 2));
            int top = y - roomHeight / 2;
            int cut = round && size >= 8 ? (expanded ? 6 : 4) : 2;
            if (!expanded) {
                drawMiniRoom(g, room, x, y, size, half, roomHeight, top, cut, known, current, boss, pulse);
            } else {
                drawExpandedRoom(g, room, x, y, size, half, roomHeight, top, cut, known, current, boss, pulse);
            }
        }
    }

    private static void drawMiniRoom(GraphicsContext g, RoomNode room, int x, int y,
                                     int size, int half, int roomHeight, int top, int cut,
                                     boolean known, boolean current, boolean boss, double pulse) {
        // Keep boss halo strictly on spacious maps so 7-row corridor midpoints stay exact ROUTE color.
        if (known && boss && size >= 10) {
            cutTile(g, x - half - 4, top - 4, size + 8, roomHeight + 8, cut + 2,
                    BOSS_GLOW.deriveColor(0, 1, 1, .36 + .22 * pulse));
        }
        cutTile(g, x - half - 2, top - 2, size + 4, roomHeight + 4, cut, INK);
        Color edge = current ? GOLD.interpolate(GOLD_WHITE, pulse)
                : known ? roomEdge(room.kind(), boss) : FOG_EDGE;
        Color fill = current ? GOLD : known ? roomColor(room.kind(), boss) : FOG;
        cutTile(g, x - half, top, size, roomHeight, cut, edge);
        rect(g, x - half + 2, top + 2, size - 4, roomHeight - 4, fill);
        if (known && size >= 10) {
            rect(g, x - half + 2, top + 2, size - 4, 2, edge.interpolate(Color.WHITE, .28));
        }
        if (current) {
            rect(g, x - 2, y - 2, 4, 4, GOLD_WHITE);
            if (pulse > 0) {
                Color tick = GOLD.interpolate(GOLD_WHITE, pulse);
                rect(g, x - half - 4, top - 4, 4, 2, tick);
                rect(g, x + half, top - 4, 4, 2, tick);
                rect(g, x - half - 4, top + roomHeight + 2, 4, 2, tick);
                rect(g, x + half, top + roomHeight + 2, 4, 2, tick);
            }
        } else if (known && boss) {
            rect(g, x - 2, y - 2, 4, 4, SKULL_BONE);
            rect(g, x - 2, y, 2, 2, BOSS_GLOW);
        } else if (known && room.kind() == RoomKind.ELITE) {
            rect(g, x - 2, y - 2, 4, 4, SKULL_BONE);
        } else if (known && room.kind() == RoomKind.CHEST) {
            rect(g, x - 2, y - 1, 4, 2, GOLD_WHITE);
        } else if (known && room.kind() == RoomKind.SHOP) {
            rect(g, x - 2, y - 2, 4, 2, SHOP_CREAM);
            rect(g, x - 1, y, 2, 2, GOLD_SHINE);
        } else if (known && room.kind() == RoomKind.EVENT) {
            rect(g, x - 1, y - 2, 2, 4, EVENT_BRIGHT);
        } else if (known && room.kind() == RoomKind.EXIT) {
            rect(g, x - 2, y - 2, 4, 4, ICE);
        }
    }

    private static void drawExpandedRoom(GraphicsContext g, RoomNode room, int x, int y,
                                         int size, int half, int roomHeight, int top, int cut,
                                         boolean known, boolean current, boolean boss, double pulse) {
        int left = x - half;
        // Soft pixel drop shadow beneath each room plate.
        cutTile(g, left, top + 2, size + 2, roomHeight + 2, cut, WALLET_SHADOW);
        // Boss danger pulse halo behind boss room.
        if (known && boss) {
            Color halo = BOSS_GLOW.deriveColor(0, 1, 1, .28 + .24 * pulse);
            cutTile(g, left - 4, top - 4, size + 8, roomHeight + 8, cut + 2, halo);
        }
        cutTile(g, left - 2, top - 2, size + 4, roomHeight + 4, cut, INK);

        Color fill = known ? roomColor(room.kind(), boss) : FOG;
        Color rim = current ? GOLD.interpolate(GOLD_WHITE, pulse)
                : known ? roomEdge(room.kind(), boss) : FOG_EDGE;
        cutTile(g, left, top, size, roomHeight, cut, rim);

        if (!known) {
            // Unvisited frontier room: recessed iron plate with dashed corner notches and subtle '?'.
            cutTile(g, left + 2, top + 2, size - 4, roomHeight - 4, Math.max(2, cut - 2), FOG);
            rect(g, left + 4, top, Math.max(2, size - 8), 2, INK);
            rect(g, left + 4, top + roomHeight - 2, Math.max(2, size - 8), 2, INK);
            rect(g, left + 6, top, 4, 2, FOG_EDGE);
            rect(g, left + size - 10, top, 4, 2, FOG_EDGE);
            rect(g, left + 6, top + roomHeight - 2, 4, 2, FOG_EDGE);
            rect(g, left + size - 10, top + roomHeight - 2, 4, 2, FOG_EDGE);
            if (size >= 22) stamp(g, FOG_ICON, FOG_KEYS, FOG_PALETTE, x, y, size >= 34 ? 2 : 1);
            return;
        }

        // Visited/revealed V3 beveled room plate with top specular strip & bottom depth shade.
        Color innerFill = current ? fill.interpolate(GOLD, .24) : fill;
        cutTile(g, left + 2, top + 2, size - 4, roomHeight - 4, Math.max(2, cut - 2), innerFill);
        int sheenInset = cut + 2;
        if (size > sheenInset * 2) {
            rect(g, left + sheenInset, top + 2, size - sheenInset * 2, 2, rim.interpolate(Color.WHITE, .35));
            rect(g, left + sheenInset, top + roomHeight - 4, size - sheenInset * 2, 2, fill.interpolate(INK, .48));
        }

        int emblemScale = size >= 34 ? 2 : 1;
        if (current) {
            // Pulsing forged-gold targeting reticle outside the current room + bright center beacon.
            int expand = pulse > .55 ? 2 : 0;
            Color reticle = GOLD.interpolate(GOLD_WHITE, pulse);
            drawReticle(g, left - 4 - expand, top - 4 - expand, size + 8 + 2 * expand, roomHeight + 8 + 2 * expand, reticle);
            // PLAYER_BEACON's center pixel is GOLD_SHINE (#FFE080, red=1.0), keeping symmetry and center visibility.
            if (room.kind() != RoomKind.COMBAT && room.kind() != RoomKind.ENTRANCE) {
                roomEmblem(g, room.kind(), boss, x, y, emblemScale);
                stamp(g, PLAYER_BEACON, PLAYER_KEYS, PLAYER_PALETTE, x, y, 1);
            } else {
                stamp(g, PLAYER_BEACON, PLAYER_KEYS, PLAYER_PALETTE, x, y, emblemScale);
            }
        } else {
            roomEmblem(g, room.kind(), boss, x, y, emblemScale);
        }
    }

    private static void drawReticle(GraphicsContext g, int x, int y, int w, int h, Color color) {
        int arm = 8;
        int r = x + w, b = y + h;
        // 4 L-shaped pixel corner brackets with ink shadow.
        rect(g, x, y, arm, 2, color);
        rect(g, x, y, 2, arm, color);
        rect(g, r - arm, y, arm, 2, color);
        rect(g, r - 2, y, 2, arm, color);
        rect(g, x, b - 2, arm, 2, color);
        rect(g, x, b - arm, 2, arm, color);
        rect(g, r - arm, b - 2, arm, 2, color);
        rect(g, r - 2, b - arm, 2, arm, color);
    }

    static MapGrid mapGrid(GameMap gameMap, Canvas canvas, boolean expanded) {
        var rooms = gameMap.rooms();
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        for (int i = 0; i < rooms.size(); i++) {
            RoomNode r = rooms.get(i);
            int gx = r.gridX(), gy = r.gridY();
            if (gx < minX) minX = gx;
            if (gx > maxX) maxX = gx;
            if (gy < minY) minY = gy;
            if (gy > maxY) maxY = gy;
        }
        int columns = maxX - minX + 1, rows = maxY - minY + 1;
        int left = expanded ? 48 : 26, top = expanded ? 62 : 35;
        double width = canvas.getWidth() - left - (expanded ? 48 : 26);
        double height = canvas.getHeight() - top - (expanded ? 58 : 29);
        double unit = Math.min(width / columns, height / rows);
        if (!expanded) unit = Math.min(unit, 34);
        return new MapGrid(minX, minY, unit,
                left + (width - columns * unit) / 2, top + (height - rows * unit) / 2);
    }

    record MapGrid(int minX, int minY, double unit, double left, double top) {
        int x(RoomNode room) { return even(left + (room.gridX() - minX + .5) * unit); }
        int y(RoomNode room) { return even(top + (room.gridY() - minY + .5) * unit); }
        private static int even(double value) { return (int) Math.round(value / 2) * 2; }
    }

    private static void route(GraphicsContext g, int x, int y, int nextX, int nextY,
                              boolean expanded, boolean bothVisited) {
        int weight = expanded ? 6 : 2;
        int half = weight / 2;
        if (!expanded) {
            if (x == nextX) {
                int top = Math.min(y, nextY), length = Math.abs(y - nextY);
                rect(g, x - half - 1, top, weight + 2, length, INK);
                rect(g, x - half, top, weight, length, ROUTE);
            } else {
                int left = Math.min(x, nextX), length = Math.abs(x - nextX);
                rect(g, left, y - half - 1, length, weight + 2, INK);
                rect(g, left, y - half, length, weight, ROUTE);
            }
            return;
        }
        if (x == nextX) {
            int top = Math.min(y, nextY), length = Math.abs(y - nextY);
            if (bothVisited) {
                rect(g, x - 4, top, 8, length, INK);
                rect(g, x - 2, top, 4, length, ROUTE);
                rect(g, x - 2, top, 2, length, ROUTE_GLOW);
            } else {
                // Keep a continuous 2px ROUTE centerline for midpoint checks while flanking dashed notches show frontier state.
                rect(g, x - 2, top, 4, length, INK);
                for (int cy = top; cy < top + length; cy += 8) {
                    int seg = Math.min(4, top + length - cy);
                    rect(g, x - 4, cy, 8, seg, INK);
                    rect(g, x - 2, cy, 4, seg, ROUTE_FRONTIER);
                }
                rect(g, x - 1, top, 2, length, ROUTE);
            }
        } else {
            int left = Math.min(x, nextX), length = Math.abs(x - nextX);
            if (bothVisited) {
                rect(g, left, y - 4, length, 8, INK);
                rect(g, left, y - 2, length, 4, ROUTE);
                rect(g, left, y - 2, length, 2, ROUTE_GLOW);
            } else {
                rect(g, left, y - 2, length, 4, INK);
                for (int cx = left; cx < left + length; cx += 8) {
                    int seg = Math.min(4, left + length - cx);
                    rect(g, cx, y - 4, seg, 8, INK);
                    rect(g, cx, y - 2, seg, 4, ROUTE_FRONTIER);
                }
                rect(g, left, y - 1, length, 2, ROUTE);
            }
        }
    }

    private void radar(GraphicsContext g, int left, int top, int right, int bottom, boolean expanded,
                       boolean battleLocked, double pulse, int smokePhase, int canvasW, int canvasH) {
        int width = right - left;
        if (expanded) {
            WorkshopFramePainter.fillOctagon(g, left, 0, right, bottom, 16, INK);
            WorkshopFramePainter.fillOctagon(g, left + 2, 2, right - 2, bottom - 2, 14, BRASS);
            WorkshopFramePainter.fillOctagon(g, left + 4, 4, right - 4, bottom - 4, 12, RAIL);
            WorkshopFramePainter.fillOctagon(g, left + 6, 6, right - 6, bottom - 6, 10, NAVY_RIM);
            WorkshopFramePainter.fillOctagon(g, left + 8, 8, right - 8, bottom - 8, 8, INNER_RULE);
            WorkshopFramePainter.clearOctagon(g, left + 10, 10, right - 10, bottom - 10, 6);
            WorkshopFramePainter.fillOctagon(g, left + 10, 10, right - 10, bottom - 10, 6, GLASS);

            // Subtle tactical astrolabe chart backdrop strictly inside y=48..bottom-46 (clear of (25, 40)).
            drawAstrolabeBackdrop(g, left, right, bottom);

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
            PauseFramePainter.drawRule(g, left + 20, bottom - 44, width - 40);
            WorkshopFramePainter.drawDiamond(g, left + 20, bottom - 43, BRASS);
            WorkshopFramePainter.drawDiamond(g, right - 20, bottom - 43, BRASS);
            return;
        }
        int frameH = bottom - top;
        // 1. Outer billowing crimson smoke waves & mist wisps AROUND the battle-locked minimap perimeter.
        if (battleLocked) {
            drawPerimeterSmokeAura(g, left, top, right, bottom, smokePhase, canvasW, canvasH);
        }

        // 2. V3 forged-brass / crimson-alert tactical minimap body (keeps (0, 0) transparent & (48, 40) at GLASS .90).
        Color outerRim = battleLocked ? LOCKED_RIM.interpolate(LOCKED_BRIGHT, .55 + .45 * pulse) : BRASS;
        Color midRim = battleLocked ? LOCKED_RIM : RAIL;
        Color accent = battleLocked ? LOCKED_TEXT : GOLD_SHINE;
        Color ruleColor = battleLocked ? LOCKED_RIM : INNER_RULE;
        cutTile(g, left, top, width, frameH, 10, INK);
        cutTile(g, left + 2, top + 2, width - 4, frameH - 4, 8, outerRim);
        cutTile(g, left + 4, top + 4, width - 8, frameH - 8, 6, midRim);
        cutTile(g, left + 6, top + 6, width - 12, frameH - 12, 4, null);
        cutTile(g, left + 6, top + 6, width - 12, frameH - 12, 4, GLASS);

        // 3. Soft crimson edge-mist hugging only the outer rim of the radar glass (clear of center & (48, 40)).
        int headerRuleY = top + 20;
        int footerRuleY = bottom - 20;
        if (battleLocked) {
            drawInnerSmokeVignette(g, left + 6, headerRuleY + 2, right - 6, footerRuleY, pulse);
        }

        // 4. Clean subtle miniature radar compass ring & hairline crosshairs (clear of (48, 40)).
        int cx = (left + right) / 2 & ~1;
        int cy = (headerRuleY + 2 + footerRuleY) / 2 & ~1;
        rect(g, left + 14, cy, width - 28, 2, battleLocked ? LOCKED_AXIS : CHART_AXIS);
        rect(g, cx, headerRuleY + 4, 2, footerRuleY - headerRuleY - 8, battleLocked ? LOCKED_AXIS : CHART_AXIS);
        for (int i = 0; i < MINI_RING_X.length; i++) {
            int px = cx + MINI_RING_X[i];
            int py = cy + MINI_RING_Y[i];
            if (py >= headerRuleY + 4 && py <= footerRuleY - 4 && !(px == 48 && py == 40)) {
                rect(g, px, py, 2, 2, battleLocked ? LOCKED_RING : (i % 4 == 0 ? CHART_TICK : CHART_RING));
            }
        }
        for (int y = headerRuleY + 10; y < footerRuleY - 6; y += 22) {
            for (int x = left + 20; x < right - 16; x += 26) {
                if (x == 48 && y == 40) continue;
                rect(g, x, y, 2, 2, battleLocked ? LOCKED_DOT : RADAR_MARK);
            }
        }

        // 5. Top & bottom specular sheen + compact V3 crown plate (strictly top..top+4 so header text at top+7 never clips it).
        rect(g, left + 18, top + 2, width - 36, 2, battleLocked ? LOCKED_SOFT : accent);
        rect(g, left + 18, bottom - 4, width - 36, 2, outerRim);
        rect(g, cx - 22, top, 44, 4, INK);
        rect(g, cx - 20, top + 2, 40, 2, outerRim);
        rect(g, cx - 12, top + 2, 24, 2, battleLocked ? LOCKED_SOFT : accent);
        rect(g, cx - 2, top + 2, 4, 2, battleLocked ? LOCKED_BRIGHT.interpolate(LOCKED_TEXT, pulse) : CYAN);
        rect(g, left + 8, top + 6, 2, 2, accent);
        rect(g, right - 10, top + 6, 2, 2, accent);
        rect(g, left + 8, bottom - 8, 2, 2, accent);
        rect(g, right - 10, bottom - 8, 2, 2, accent);
        rect(g, left + 12, top + 6, 4, 2, outerRim);
        rect(g, right - 16, top + 6, 4, 2, outerRim);
        rect(g, left + 12, bottom - 8, 4, 2, outerRim);
        rect(g, right - 16, bottom - 8, 4, 2, outerRim);
        if (battleLocked) {
            int shift = smokePhase >= 0 ? (smokePhase % 4) * 2 : 0;
            for (int hx = left + 22 + shift; hx < cx - 26; hx += 10) rect(g, hx, top + 4, 4, 2, LOCKED_BRIGHT);
            for (int hx = cx + 26 + ((10 - shift) % 10); hx < right - 26; hx += 10) rect(g, hx, top + 4, 4, 2, LOCKED_BRIGHT);
        }
        // Header and footer inner rules with flanking brass/crimson diamonds (strictly clear of (48, 40)).
        rect(g, left + 12, headerRuleY, width - 24, 2, ruleColor);
        WorkshopFramePainter.drawDiamond(g, left + 12, headerRuleY + 1, outerRim);
        WorkshopFramePainter.drawDiamond(g, right - 12, headerRuleY + 1, outerRim);
        rect(g, left + 12, footerRuleY, width - 24, 2, ruleColor);
        WorkshopFramePainter.drawDiamond(g, left + 12, footerRuleY + 1, outerRim);
        WorkshopFramePainter.drawDiamond(g, right - 12, footerRuleY + 1, outerRim);
    }

    private void drawPerimeterSmokeAura(GraphicsContext g, int left, int top, int right, int bottom,
                                        int phase, int canvasW, int canvasH) {
        int halfCycle = SMOKE_STEPS / 2;
        double waveP = phase >= 0 ? (phase % halfCycle) / (double) halfCycle : .35;
        double flow = phase >= 0 ? (phase / (double) SMOKE_STEPS) * Math.PI * 2 : 0;
        int w = right - left, h = bottom - top;

        // Subtle tight crimson energy seam only during ignition/recoil (even cut=12 avoids 1px alpha double-blending).
        if (phase < 0 || waveP < .30) {
            Color seam = waveP < .10 ? SMOKE_CREST : SMOKE_MID;
            cutTile(g, left - 2, top - 2, w + 4, h + 4, 12, seam);
        }

        // Smooth organic growth curve: 0.00s compact ignition (0.26) -> 0.13s swell -> 0.44s peak (1.0) -> 0.75s wisps.
        double billow;
        if (waveP < .45) {
            double u = waveP / .45;
            billow = .26 + .74 * Math.sin(u * Math.PI * .5);
        } else {
            double u = (waveP - .45) / .55;
            billow = Math.max(.0, Math.cos(u * Math.PI * .5));
        }
        boolean igniting = phase >= 0 && waveP < .12;
        boolean breaking = phase >= 0 && waveP > .62;

        for (int i = 0; i < SMOKE_PLUMES.length; i++) {
            plumeSway[i] = Math.sin(flow + SMOKE_PLUMES[i][3]) * 3.0;
        }

        // Pass 1 (darkest silhouette) -> Pass 2 (mid-dark body) -> Pass 3 (glowing inner core/crest)
        for (int layer = 0; layer < 3; layer++) {
            double layerReach = layer == 0 ? 1.0 : layer == 1 ? .70 : .40;
            double layerR = layer == 0 ? 5.6 : layer == 1 ? 4.2 : 3.0;
            for (int i = 0; i < SMOKE_PLUMES.length; i++) {
                if (breaking && (i & 1) == 1) continue;
                int side = (int) SMOKE_PLUMES[i][0];
                double frac = SMOKE_PLUMES[i][1];
                double scale = SMOKE_PLUMES[i][2];
                double sway = plumeSway[i];
                double reachBase = (side == 0 ? 5.2 : side == 1 ? 3.2 : 5.8) * scale;
                double reach = igniting ? 2.0 : (2.0 + billow * reachBase);
                int lift = (side == 2 || side == 3) ? -(int) Math.round(billow * 4.0) : 0;

                int bx, by;
                if (side == 0) {
                    bx = left + (int) Math.round(frac * w + sway);
                    by = top - (int) Math.round(reach * layerReach);
                } else if (side == 1) {
                    bx = left + (int) Math.round(frac * w - sway * .7);
                    by = bottom + (int) Math.round(reach * (layer == 0 ? .90 : layer == 1 ? .62 : .35));
                } else if (side == 2) {
                    bx = left - (int) Math.round(reach * layerReach);
                    by = top + (int) Math.round(frac * h + sway * .6) + lift;
                } else {
                    bx = right + (int) Math.round(reach * layerReach);
                    by = top + (int) Math.round(frac * h - sway * .6) + lift;
                }
                // Keep cloud centers strictly >= 6px inside canvas so peak billows never vanish or flat-clip.
                bx = Math.clamp(bx, 6, canvasW - 6);
                by = Math.clamp(by, 6, canvasH - 6);

                int mainR = (int) Math.round(layerR * scale * (.45 + .55 * billow));
                if (igniting && layer == 2) mainR = Math.max(3, mainR);
                if (breaking && layer == 2) continue;
                Color tone = layer == 0 ? (breaking ? SMOKE_WISP : SMOKE_SILHOUETTE)
                        : layer == 1 ? SMOKE_DARK
                        : (igniting || (side == 0 && billow > .85)) ? SMOKE_CREST : SMOKE_MID;

                fillBoundedCloud(g, bx, by, mainR, tone, canvasW, canvasH);
                if (mainR >= 4 && !igniting) {
                    int sideR = Math.max(3, mainR - 2);
                    if (side == 0 || side == 1) {
                        fillBoundedCloud(g, bx - 6, by + (side == 0 ? 2 : -2), sideR, tone, canvasW, canvasH);
                        fillBoundedCloud(g, bx + 6, by + (side == 0 ? 2 : -2), Math.max(2, sideR - 1), tone, canvasW, canvasH);
                    } else {
                        fillBoundedCloud(g, bx + (side == 2 ? 2 : -2), by - 5, sideR, tone, canvasW, canvasH);
                        fillBoundedCloud(g, bx + (side == 2 ? 2 : -2), by + 5, Math.max(2, sideR - 1), tone, canvasW, canvasH);
                    }
                }
            }
        }

        if (phase < 0) return;

        // Pass 4: Rising sparks & floating embers peaking during dissipation along top & upper corners.
        int emberCount = breaking ? 9 : billow > .6 ? 5 : 2;
        int span = Math.max(20, w - 28);
        for (int i = 0; i < emberCount; i++) {
            double eLife = ((waveP + i * .13) % 1.0);
            int ex, ey;
            if (i < 6) {
                int raw = i * 37 + (int) Math.round(Math.sin(flow + i) * 6);
                ex = left + 14 + Math.floorMod(raw, span);
                ey = top - 2 - (int) Math.round(eLife * 8.0);
            } else if (i == 6 || i == 7) {
                ex = left - 4 - (int) Math.round(eLife * 6.0);
                ey = top + 12 + (i - 6) * 26 - (int) Math.round(eLife * 10.0);
            } else {
                ex = right + 2 + (int) Math.round(eLife * 6.0);
                ey = top + 16 - (int) Math.round(eLife * 10.0);
            }
            ex &= ~1;
            ey &= ~1;
            if (!validAuraPixel(ex, ey, canvasW, canvasH)) continue;
            if (breaking && i % 3 == 0 && ex >= 4 && ex + 4 <= canvasW - 2 && ey >= 4 && ey + 4 <= canvasH - 2) {
                rect(g, ex - 2, ey, 6, 2, SMOKE_CREST);
                rect(g, ex, ey - 2, 2, 6, SMOKE_CREST);
                rect(g, ex, ey, 2, 2, LOCKED_TEXT);
            } else {
                rect(g, ex, ey, 2, 2, (i & 1) == 0 ? SMOKE_EMBER : SMOKE_CREST);
            }
        }
    }

    /**
     * Draws a symmetric 2px-grid pixel cloud puff whose radius automatically shrinks if needed
     * so it NEVER hits and shears flat against the canvas edge.
     */
    private static void fillBoundedCloud(GraphicsContext g, int cx, int cy, int requestedRadius,
                                         Color color, int maxW, int maxH) {
        int x = cx & ~1, y = cy & ~1;
        int clearance = Math.min(Math.min(x - 2, maxW - 2 - x), Math.min(y - 2, maxH - 2 - y));
        int r = Math.min(requestedRadius, clearance);
        if (r < 2) return;
        if (r >= 6) {
            safeRect(g, x - 6, y - 2, 12, 4, color, maxW, maxH);
            safeRect(g, x - 4, y - 4, 8, 8, color, maxW, maxH);
            safeRect(g, x - 2, y - 6, 4, 12, color, maxW, maxH);
        } else if (r >= 4) {
            safeRect(g, x - 4, y - 2, 8, 4, color, maxW, maxH);
            safeRect(g, x - 2, y - 4, 4, 8, color, maxW, maxH);
        } else {
            safeRect(g, x - 2, y - 2, 4, 4, color, maxW, maxH);
        }
    }

    private static void safeRect(GraphicsContext g, int x, int y, int w, int h, Color c, int maxW, int maxH) {
        int x0 = Math.max(2, x), y0 = Math.max(2, y);
        int x1 = Math.min(maxW - 2, x + w), y1 = Math.min(maxH - 2, y + h);
        if (x1 <= x0 || y1 <= y0) return;
        // Never touch top-left (0..3, 0..3) so the corner transparency contract stays strictly 0.
        if (x0 < 4 && y0 < 4) {
            if (x1 <= 4 && y1 <= 4) return;
            x0 = 4;
            if (x1 <= x0) return;
        }
        g.setFill(c);
        g.fillRect(x0, y0, x1 - x0, y1 - y0);
    }

    private static boolean validAuraPixel(int x, int y, int maxW, int maxH) {
        return x >= 2 && y >= 2 && x + 2 <= maxW - 2 && y + 2 <= maxH - 2 && !(x < 4 && y < 4);
    }

    private static void drawInnerSmokeVignette(GraphicsContext g, int x0, int y0, int x1, int y1, double pulse) {
        Color edge = pulse > .5 ? INNER_MIST_EDGE : INNER_MIST_SOFT;
        int w = x1 - x0, h = y1 - y0;
        // Thin 4px crimson mist along inner walls (stays completely clear of (48, 40) and center rooms).
        rect(g, x0, y0, w, 2, edge);
        rect(g, x0, y1 - 2, w, 2, edge);
        rect(g, x0, y0 + 2, 4, h - 4, edge);
        rect(g, x1 - 4, y0 + 2, 4, h - 4, edge);
        // Corner smoky dither clusters
        rect(g, x0 + 4, y0 + 2, 6, 4, INNER_MIST_SOFT);
        rect(g, x1 - 10, y0 + 2, 6, 4, INNER_MIST_SOFT);
        rect(g, x0 + 4, y1 - 6, 6, 4, INNER_MIST_SOFT);
        rect(g, x1 - 10, y1 - 6, 6, 4, INNER_MIST_SOFT);
    }

    private static void drawAstrolabeBackdrop(GraphicsContext g, int left, int right, int bottom) {
        int topBound = 50, bottomBound = bottom - 48;
        int cx = (left + right) / 2 & ~1;
        int cy = (topBound + bottomBound) / 2 & ~1;
        rect(g, left + 24, cy, right - left - 48, 2, CHART_AXIS);
        rect(g, cx, topBound + 4, 2, bottomBound - topBound - 8, CHART_AXIS);
        drawRingPoints(g, cx, cy, ASTRO_INNER_X, ASTRO_INNER_Y, left + 18, right - 20, topBound, bottomBound - 2);
        drawRingPoints(g, cx, cy, ASTRO_OUTER_X, ASTRO_OUTER_Y, left + 18, right - 20, topBound, bottomBound - 2);
        for (int y = 60; y < bottomBound; y += 36) {
            for (int x = left + 36; x < right - 28; x += 36) {
                rect(g, x, y, 2, 2, RADAR_MARK);
            }
        }
        for (int y = 72; y < bottomBound - 8; y += 28) {
            rect(g, left + 16, y, 4, 2, CHART_TICK);
            rect(g, right - 20, y, 4, 2, CHART_TICK);
        }
    }

    private static void drawRingPoints(GraphicsContext g, int cx, int cy, int[] xs, int[] ys,
                                       int minX, int maxX, int minY, int maxY) {
        for (int i = 0; i < xs.length; i++) {
            int px = cx + xs[i], py = cy + ys[i];
            if (py >= minY && py <= maxY && px >= minX && px <= maxX) {
                rect(g, px, py, 2, 2, (i & 3) == 0 ? CHART_TICK : CHART_RING);
            }
        }
    }

    private static void lock(GraphicsContext g, int x, int y) {
        rect(g, x - 2, y - 2, 12, 14, INK);
        rect(g, x + 2, y, 4, 2, LOCKED_TEXT);
        rect(g, x, y + 2, 2, 4, LOCKED_SOFT);
        rect(g, x + 6, y + 2, 2, 4, LOCKED_SOFT);
        rect(g, x, y + 6, 8, 6, LOCKED_BRIGHT);
        rect(g, x + 2, y + 6, 4, 2, LOCKED_SOFT);
        rect(g, x + 4, y + 8, 2, 2, INK);
    }

    private void legend(GraphicsContext g, int width, int y, boolean bossFloor) {
        LegendEntry[] items = bossFloor ? LEGEND_BOSS : LEGEND_NORMAL;
        int gap = 14;
        int total = 0;
        for (int i = 0; i < items.length; i++) {
            legendWidths[i] = 18 + 6 + textWidth(items[i].label(), caption);
            total += legendWidths[i];
        }
        total += gap * (items.length - 1);
        int x = ((width - total) / 2) & ~1;
        int by = y & ~1;
        for (int i = 0; i < items.length; i++) {
            LegendEntry item = items[i];
            cutTile(g, x, by, 18, 18, 2, INK);
            cutTile(g, x + 2, by + 2, 14, 14, 2, item.rim());
            rect(g, x + 4, by + 4, 10, 10, item.fill());
            if (item.dashed()) {
                rect(g, x + 6, by + 2, 6, 2, INK);
                rect(g, x + 6, by + 14, 6, 2, INK);
            }
            if (item.glyph() != null) {
                stamp(g, item.glyph(), item.keys(), item.palette(), x + 9, by + 9, 1);
            }
            text(g, item.label(), x + 24, by + 2, caption, item.dashed() ? DIM : PALE, 54);
            x += legendWidths[i] + gap;
        }
    }

    private static void roomEmblem(GraphicsContext g, RoomKind kind, boolean boss, int x, int y, int scale) {
        if (boss) {
            stamp(g, BOSS_SKULL, BOSS_KEYS, BOSS_PALETTE, x, y, scale);
            return;
        }
        switch (kind) {
            case ELITE -> stamp(g, ELITE_SKULL, SKULL_KEYS, SKULL_PALETTE, x, y, scale);
            case CHEST -> stamp(g, CHEST_ICON, CHEST_KEYS, CHEST_PALETTE, x, y, scale);
            case SHOP -> stamp(g, SHOP_ICON, SHOP_KEYS, SHOP_PALETTE, x, y, scale);
            case EVENT -> stamp(g, EVENT_ICON, EVENT_KEYS, EVENT_PALETTE, x, y, scale);
            case EXIT -> stamp(g, PORTAL_ICON, PORTAL_KEYS, PORTAL_PALETTE, x, y, scale);
            case ENTRANCE -> stamp(g, ENTRANCE_ICON, ENTRANCE_KEYS, ENTRANCE_PALETTE, x, y, scale);
            default -> { }
        }
    }

    private static void stamp(GraphicsContext g, String[] pattern, String keys, Color[] palette,
                              int centerX, int centerY, int scale) {
        int rows = pattern.length, cols = pattern[0].length();
        int left = centerX - (cols * scale) / 2;
        int top = centerY - (rows * scale) / 2;
        for (int r = 0; r < rows; r++) {
            String row = pattern[r];
            for (int c = 0; c < cols; c++) {
                int idx = keys.indexOf(row.charAt(c));
                if (idx < 0) continue;
                g.setFill(palette[idx]);
                g.fillRect(left + c * scale, top + r * scale, scale, scale);
            }
        }
    }

    private static boolean hasBossRoom(GameMap map) {
        for (RoomNode room : map.rooms()) {
            if (isBossRoom(room)) return true;
        }
        return false;
    }

    /** Matches MapGenerator's boss exit contract (circle arena width >= 26 on stages 3, 4 and 5). */
    static boolean isBossRoom(RoomNode room) {
        return room != null && room.template() != null
                && room.kind() == RoomKind.EXIT
                && room.template().shape() == RoomShape.CIRCLE
                && room.template().widthTiles() >= 26;
    }

    private static Color roomColor(RoomKind kind, boolean boss) {
        if (boss) return BOSS_FILL;
        return switch (kind) {
            case ENTRANCE -> ENTRANCE_FILL;
            case COMBAT -> COMBAT_FILL;
            case CHEST -> CHEST_FILL;
            case SHOP -> SHOP_FILL;
            case ELITE -> ELITE_FILL;
            case EVENT -> EVENT_FILL;
            case EXIT -> EXIT_FILL;
        };
    }

    private static Color roomEdge(RoomKind kind, boolean boss) {
        if (boss) return BOSS_EDGE;
        return switch (kind) {
            case ENTRANCE -> ENTRANCE_EDGE;
            case COMBAT -> COMBAT_EDGE;
            case CHEST -> CHEST_EDGE;
            case SHOP -> SHOP_EDGE;
            case ELITE -> ELITE_EDGE;
            case EVENT -> EVENT_EDGE;
            case EXIT -> EXIT_EDGE;
        };
    }

    private static Image coinSprite() {
        if (coinSprite == null) coinSprite = PixelFxLayer.strip("pickups/coin-spin").image();
        return coinSprite;
    }

    static void coin(GraphicsContext g, int x, int y) {
        g.setImageSmoothing(false);
        g.drawImage(coinSprite(), COIN_SRC_X, COIN_SRC_Y, COIN_SRC_SIZE, COIN_SRC_SIZE,
                x - COIN_SRC_SIZE / 2, y - COIN_SRC_SIZE / 2, COIN_SRC_SIZE, COIN_SRC_SIZE);
    }

    private static void ticket(GraphicsContext g, int x, int y) {
        g.setImageSmoothing(false);
        g.drawImage(EconomyPanel.ticketSprite(), x - 12, y - 12, 24, 24);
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
