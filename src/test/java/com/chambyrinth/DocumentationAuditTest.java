package com.chambyrinth;

import com.chambyrinth.map.RoomKind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DocumentationAuditTest {
    private static String read(String path) throws IOException {
        return Files.readString(Path.of(path));
    }

    @Test
    void runtimeAndLauncherMatchProjectModel() throws Exception {
        var pom = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(Path.of("pom.xml").toFile());
        var intro = read("README.md").lines().filter(s -> s.contains("FXGL")).findFirst().orElseThrow();
        for (var entry : Map.of("Java", "maven.compiler.release", "JavaFX", "javafx.version",
                "FXGL", "fxgl.version").entrySet()) {
            var version = pom.getElementsByTagName(entry.getValue()).item(0).getTextContent();
            assertTrue(intro.contains(entry.getKey() + " " + version), entry.getKey());
        }
        assertEquals("1.8.0", pom.getElementsByTagName("version").item(0).getTextContent());
        assertEquals(ChambyrinthApp.class.getName(), pom.getElementsByTagName("mainClass").item(0).getTextContent());
    }

    @Test
    void quickStartFilesExist() throws IOException {
        String doc = read("README.md");
        for (String path : List.of("mvnw.cmd", "CONTRIBUTING.md", "play-room-study.cmd",
                "src/main/java", "src/main/resources", "src/test/java")) {
            assertTrue(doc.contains(path) && Files.exists(Path.of(path)), path);
        }
        assertTrue(doc.contains("mvnw.cmd test") && doc.contains("mvnw.cmd exec:java"));
    }

    @Test
    void lateWaveBoundsAndRemainderMatchGuide() throws IOException {
        String doc = read("README.md");
        assertTrue(doc.contains("2 或 3 波") && doc.contains("每波最多 12 只"));
        var random = new Random(16);
        for (int floor = 3; floor <= 5; floor++) {
            var stage = GrassBattle.STAGES.get(floor - 1);
            assertTrue(doc.contains("1-" + floor + (floor == 3 ? " 每房共 " : " 共 ") + stage.min() + "–" + stage.max()));
            for (int roll = 0; roll < 100; roll++) {
                int waves = stage.waves(roll);
                assertTrue(waves == 2 || waves == 3);
                var plan = stage.plan(waves, random);
                int sum = 0;
                for (int i = 1; i <= waves; i++) {
                    assertTrue(plan.size(i) <= 12 && plan.size(i) >= plan.size(1) && plan.size(i) <= plan.size(1) + 1);
                    sum += plan.size(i);
                }
                assertTrue(sum >= stage.min() && sum <= stage.max());
            }
        }
    }

    @Test
    void eliteBonusIsIndependentOfDropRoll() throws IOException {
        String doc = read("README.md");
        assertTrue(doc.contains("18% 的概率掉 2 金币") && doc.contains("固定多掉 3 金币"));
        for (boolean elite : List.of(false, true)) {
            int base = elite ? 3 : 0;
            assertEquals(base, GrassBattle.coins(elite, .18));
            assertEquals(base + 2, GrassBattle.coins(elite, Math.nextDown(.18)));
        }
    }

    @Test
    void shelfPricesAndFirstSaleExample() throws IOException {
        String doc = read("README.md");
        var weapons = new WeaponState();
        var player = new PlayerVitals(weapons);
        var economy = new RunEconomy(16, player, weapons, n -> {});
        for (String claim : List.of("能量药售价 4", "改枪券各 6", "命中配件 8", "弹道配件 10", "枪机配件 10", "每件加 2", "可抵扣 7"))
            assertTrue(doc.contains(claim), claim);
        for (int stage = 1; stage <= 5; stage++) {
            var shop = economy.shop(stage, 1);
            int extra = (stage - 1) * 2;
            assertEquals(List.of(6,4,6,6),shop.goods.stream().limit(4).map(o -> o.price()-extra).toList());
            for (var offer : shop.goods.subList(4,6))
                assertEquals(offer.mod().slot==WeaponMod.Slot.IMPACT ? 8 : 10,offer.price()-extra);
        }
        player.setCoins(3);
        var first = economy.shop(1, 1);
        assertEquals(0, economy.shopCredit(first));
        economy.beginBattle();
        economy.clearBattle();
        assertEquals(7, economy.shopCredit(first));
        int tenGold = first.goods.get(4).price()==10 ? 4 : 5;
        assertTrue(economy.purchase(first, tenGold, true));
        assertEquals(0, player.coins());
        assertEquals(0, economy.shopCredit(economy.shop(1, 1)));
    }

    @Test
    void seed16ShortestRouteMatchesWalkthrough() throws IOException {
        var doc = read("README.md");
        assertTrue(doc.contains("种子 `16`") && doc.contains("林下菌圃") && doc.contains("两种船房"));
        for (int floor = 2; floor <= 4; floor++) {
            var map = MeadowStudyLayout.campaign(16L + floor - 1, floor);
            var queue = new ArrayDeque<Integer>();
            var prev = new HashMap<Integer, Integer>();
            queue.add(map.entranceId());
            prev.put(map.entranceId(), -1);
            while (!queue.isEmpty()) {
                int id = queue.remove();
                for (int next : map.adjacency().get(id))
                    if (prev.putIfAbsent(next, id) == null) queue.add(next);
            }
            var route = new ArrayList<MeadowStudyLayout>();
            for (int id = map.exitId(); id != -1; id = prev.get(id))
                route.add(MeadowStudyLayout.forRoom(map.room(id)));
            Collections.reverse(route);
            if (floor == 2) assertTrue(route.contains(MeadowStudyLayout.MUSHROOM_GARDEN));
            if (floor == 3) assertTrue(route.contains(MeadowStudyLayout.ROTOR_YARD));
            if (floor == 4) assertTrue(route.containsAll(List.of(MeadowStudyLayout.CHANNEL_MEADOW, MeadowStudyLayout.SHUTTLE_YARD)));
        }
    }

    @Test
    void workflowLayoutCountAndMandatoryGates() throws IOException {
        var doc = read("design/room-workflow.md");
        assertTrue(doc.contains(MeadowStudyLayout.values().length + " 种模板"));
        assertTrue(doc.contains("1-3 为五轴场、1-4 为船房"));
        for (String claim : List.of("事件房", "EVENT", "8–10", "7–9", "旧炉祭坛", "试炼钟", "改件熔炉",
                "RoomBounty.forRoom", "37b31c0")) assertTrue(doc.contains(claim), claim);
        for (int floor = 3; floor <= 4; floor++) {
            var map = MeadowStudyLayout.campaign(15 + floor, floor);
            var mandatory = map.rooms().stream().filter(map::mustPass).map(MeadowStudyLayout::forRoom)
                    .filter(Objects::nonNull).toList();
            assertTrue(floor == 3 ? mandatory.contains(MeadowStudyLayout.ROTOR_YARD)
                    : mandatory.stream().anyMatch(MeadowStudyLayout::hasBoat));
        }
    }

    @Test
    void styleViewportFontAndTokenInventory() throws IOException {
        String style = read("UI_STYLE.md");
        String app = read("src/main/java/com/chambyrinth/ChambyrinthApp.java");
        assertTrue(style.contains("1280x720") && app.contains("WINDOW_WIDTH = 1280") && app.contains("WINDOW_HEIGHT = 720"));
        assertTrue(style.contains("Fusion Pixel") && app.contains("/fonts/fusion-pixel-"));
        String css = read("src/main/resources/ui/chambyrinth.css").replaceAll("\\s+", " ").replace(", .94)", ", 0.94)");
        checkRule(style, css, ".game-panel", "-fx-background-color", "rgba(12, 24, 34, 0.94)");
        checkRule(style, css, ".game-card", "-fx-background-color", "#0E1B29");
        checkRule(style, css, ".game-action", "-fx-text-fill", "#E2EEF8");
        checkRule(style, css, ".game-primary", "-fx-border-color", "#D6A03E");
        checkRule(style, css, ".game-action:focused", "-fx-border-color", "#FFE080");
        assertTrue(style.contains("2px border") && rule(css, ".game-action:focused").contains("-fx-border-width: 2;"));
        assertTrue(rule(css, ".pause-mod-library .scroll-bar:vertical").contains("-fx-pref-width: 16;"),
                "mod library vertical scrollbar should remain wide enough to drag");
        assertTrue(rule(css, ".pause-mod-library .scroll-bar:vertical .thumb").contains("-fx-background-insets: 0;"),
                "mod library thumb clears default Modena insets");

        String source = "src/main/java/com/chambyrinth/";
        String vitals = read(source + "CombatVitalsHud.java");
        String loadout = read(source + "CombatLoadoutHud.java");
        checkTokens(style, vitals, "#D83E62", "#5ADEEF", "#259CC0");
        checkTokens(style, loadout, "#70CCE0", "#F6BC50", "#4BE0F6", "#E07C2E", "#FF7B92", "#FFE49A");
        checkTokens(style, read(source + "WorkshopPanel.java"), "#9AB4AE", "#EEF2E8");
        for (String panel : List.of("PauseMenu", "EconomyPanel"))
            checkTokens(style, read(source + panel + ".java"), "#ADC5DA", "#D6A03E");
    }

    private static String rule(String css, String selector) {
        int start = css.indexOf(selector + " {");
        assertTrue(start >= 0, selector);
        return css.substring(start, css.indexOf('}', start));
    }

    private static void checkRule(String style, String css, String selector, String property, String value) {
        assertTrue(rule(css, selector).contains(property + ": " + value + ";"), selector + " " + property);
        assertTrue(style.contains(value), value);
    }

    private static void checkTokens(String style, String source, String... tokens) {
        String colors = source.toUpperCase(Locale.ROOT);
        for (String token : tokens) assertTrue(style.contains(token) && colors.contains(token), token);
    }

    @Test
    void catalogAndEventBaseline() {
        assertEquals(107, WeaponMod.values().length);
        assertEquals(61, Arrays.stream(WeaponMod.values()).filter(WeaponMod::availableInDemo).count());
        assertEquals(22, RunEconomy.Passive.values().length);
        assertEquals(6, WeaponMod.Theme.values().length);
        for (int floor = 1; floor <= 5; floor++)
            assertEquals(floor >= 2 && floor <= 4 ? 1 : 0, MeadowStudyLayout.campaign(15 + floor, floor)
                    .rooms().stream().filter(r -> r.kind() == RoomKind.EVENT).count());
    }

    @Test
    void readmeListsDirectWeaponSelectionAndPotionControls() throws IOException {
        String controls = read("README.md").split("## 操作")[1].split("## ")[0];
        assertAll(() -> assertTrue(controls.matches("(?s).*1\\D*2\\D*3\\D*4.*"), "direct keys 1-4"),
                () -> assertTrue(controls.contains("`F`"), "potion key F"),
                () -> assertTrue(controls.contains("开镜"), "sniper aim"));
    }

    @Test
    void readmeCoversCurrentCoreSystems() throws IOException {
        String doc = read("README.md");
        var missing = List.of("每日挑战", "事件房", "房间悬赏", "拟态箱", "共鸣", "主题改枪机",
                "22 种被动能力", "7 项射击天赋", "三色首领终局", "五阶段草坪光影",
                "逆水磨偶", "二周目", "快切派生技", "战斗老虎机", "图鉴")
                .stream().filter(s -> !doc.contains(s)).toList();
        assertEquals(List.of(), missing);
    }
}
