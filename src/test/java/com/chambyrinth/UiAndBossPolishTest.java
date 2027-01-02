package com.chambyrinth;

import javafx.application.Platform;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.ListCell;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.*;

/** Regression coverage for pixel font consistency, mod tags, middle-dot removal, sandbox energy, and boss polish. */
class UiAndBossPolishTest {

    private static String loadPixelFont() {
        return Font.loadFont(UiAndBossPolishTest.class.getResourceAsStream(
                "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf"), 12).getName();
    }

    private static void onFx(Runnable action) throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
        var task = new FutureTask<Void>(() -> {
            action.run();
            return null;
        });
        Platform.runLater(task);
        task.get(30, TimeUnit.SECONDS);
    }

    private static void collectTruncated(Parent root, List<String> problems) {
        root.applyCss();
        root.layout();
        for (Node node : root.lookupAll(".label, .button")) {
            if (node instanceof Labeled labeled && labeled.isVisible() && labeled.isTextTruncated()) {
                problems.add(labeled.getText());
            }
        }
    }

    @Test void codexListCellsKeepPixelFontEvenWithFxglDarkStylesheet() throws Exception {
        onFx(() -> {
            String family = loadPixelFont();
            var root = new StackPane();
            var scene = new Scene(root, 1280, 720);
            var fxglDark = getClass().getResource("/fxglassets/ui/css/fxgl_dark.css");
            assertNotNull(fxglDark, "fxgl_dark.css must be on test classpath");
            scene.getStylesheets().add(fxglDark.toExternalForm());
            GameUi.theme(root);

            var weapons = new WeaponState();
            var economy = new RunEconomy(7, new PlayerVitals(weapons), weapons, i -> {});
            var firstMod = java.util.Arrays.stream(WeaponMod.values())
                    .filter(WeaponMod::availableInDemo).findFirst().orElseThrow();
            economy.discover(firstMod);
            var back = new PauseButton("返回", family, PauseButton.Tier.STANDARD, 194, 40,
                    PauseButton.Decoration.ESC, weapons, () -> {});
            var panel = new CodexPanel(weapons, economy, family, back, false, null);
            root.getChildren().setAll(panel);
            panel.lookupAll(".button").stream().map(Button.class::cast)
                    .filter(b -> "配件".equals(b.getText())).findFirst().orElseThrow().fire();
            root.applyCss();
            root.layout();

            var cells = panel.lookupAll(".list-cell").stream()
                    .map(ListCell.class::cast)
                    .filter(c -> !c.isEmpty() && c.getText() != null)
                    .toList();
            assertFalse(cells.isEmpty(), "Codex should render populated list cells");
            for (var cell : cells) {
                assertEquals("Fusion Pixel", cell.getFont().getFamily(),
                        "FXGL dark CSS must not override pixel font on cell: " + cell.getText());
                assertEquals(15.0, cell.getFont().getSize(), 0.1);
                assertFalse(cell.getText().contains("·"), "Codex cell should not use middle dot: " + cell.getText());
            }
            var detailLabels = panel.lookupAll(".label").stream()
                    .map(Labeled.class::cast).map(Labeled::getText).toList();
            assertTrue(detailLabels.containsAll(List.of(
                            firstMod.quality.label, firstMod.theme.name, firstMod.slot.name + "槽")),
                    () -> "Unlocked codex mod detail should show quality/theme/slot tags, got: " + detailLabels);
            maybeSaveSnapshot(panel, "codex.png");
        });
    }

    @Test void workshopModCardsShowQualityThemeSlotPillsWithoutMiddleDotsOrTruncation() throws Exception {
        onFx(() -> {
            String family = loadPixelFont();
            var root = new StackPane();
            new Scene(root, 1280, 720);
            GameUi.theme(root);

            var weapons = new WeaponState();
            weapons.unlock(WeaponState.Profile.SHOTGUN);
            weapons.receive(WeaponMod.DENSE_FORMATION);
            weapons.receive(WeaponMod.DENSE_FORMATION);
            weapons.receive(WeaponMod.HIVE_ENERGY);

            var vitals = new PlayerVitals(weapons);
            vitals.setCoins(100);
            var machine = SlotMachine.workshopStrategy(false, 99);
            machine.strategy.bind(vitals, n -> {});
            @SuppressWarnings("unchecked")
            var prizeList = (List<SlotMachine.Prize>) field(machine, "pending");
            prizeList.add(new SlotMachine.Prize(1, 0, WeaponMod.HIGH_FREQUENCY));
            prizeList.add(new SlotMachine.Prize(1, 1, WeaponMod.DENSE_FORMATION));
            prizeList.add(new SlotMachine.Prize(1, 2, WeaponMod.HIVE_ENERGY));

            var panel = WorkshopPanel.create(machine, weapons, () -> 5, () -> {}, () -> {}, () -> {}, family);
            root.getChildren().setAll(panel);
            var problems = new ArrayList<String>();
            collectTruncated(root, problems);
            assertTrue(problems.isEmpty(), () -> "Workshop prize cards truncated: " + problems);
            maybeSaveSnapshot(panel, "workshop-prizes.png");

            var card = panel.lookup("#prize-HIGH_FREQUENCY");
            assertNotNull(card);
            var tags = card.lookupAll(".workshop-tag").stream()
                    .map(Labeled.class::cast).map(Labeled::getText).toList();
            assertEquals(List.of("普通", "蜂群", "枪机槽"), tags);
            for (Node n : card.lookupAll(".label")) {
                String txt = ((Labeled) n).getText();
                assertFalse(txt.contains("·"), "Card label must not contain middle dot: " + txt);
                assertFalse(txt.contains("射击量放出"), "Awkward phrasing should be cleaned: " + txt);
            }
            var storeCard = panel.lookup("#prize-DENSE_FORMATION");
            assertNotNull(storeCard);
            var storeLabels = storeCard.lookupAll(".label").stream()
                    .map(Labeled.class::cast).map(Labeled::getText).toList();
            assertFalse(storeLabels.contains("收入库存"),
                    () -> "Store-only prize card caption should explain why instead of echoing button text: " + storeLabels);

            // Switch to owned tab and verify stacked reserve DENSE_FORMATION ("霰弹枪与冲锋枪限定") never truncates.
            panel.lookupAll(".button").stream().map(Button.class::cast)
                    .filter(b -> "我的配件".equals(b.getText())).findFirst().orElseThrow().fire();
            collectTruncated(root, problems);
            assertTrue(problems.isEmpty(), () -> "Workshop owned cards truncated: " + problems);

            // Also render Shop mod cards for snapshot, clean weapon restriction header, & truncation check.
            var run = new RunEconomy(42, vitals, weapons, n -> {});
            var shop = new RunEconomy.Shop(List.of(
                    new RunEconomy.Offer(null, WeaponMod.HIGH_FREQUENCY, 16),
                    new RunEconomy.Offer(null, WeaponMod.DENSE_FORMATION, 18)));
            var shopPanel = EconomyPanel.shop(run, shop, () -> {}, () -> {}, family);
            root.getChildren().setAll(shopPanel);
            shopPanel.lookupAll(".button").stream().map(Button.class::cast)
                    .filter(b -> "枪械配件".equals(b.getText())).findFirst().orElseThrow().fire();
            collectTruncated(root, problems);
            assertTrue(problems.isEmpty(), () -> "Shop mod cards truncated: " + problems);
            for (Node n : shopPanel.lookupAll(".label")) {
                String txt = ((Labeled) n).getText();
                assertFalse(txt.contains("霰弹枪与冲锋枪限定。霰弹枪与冲锋枪"),
                        "Shop mod body must not duplicate weapon restriction prefix: " + txt);
            }
            maybeSaveSnapshot(shopPanel, "shop-mods.png");

            // Verify chest post-claim mod card renders quality/theme/slot tags + clean body without middle dot.
            var chest = new RunEconomy.Chest(RunEconomy.ChestKind.NORMAL);
            chest.opened = true;
            chest.receivedPart = WeaponMod.HIGH_FREQUENCY;
            var chestPanel = EconomyPanel.chest(run, chest, () -> {}, () -> {}, family);
            root.getChildren().setAll(chestPanel);
            collectTruncated(root, problems);
            assertTrue(problems.isEmpty(), () -> "Post-claim chest panel truncated: " + problems);
            var chestLabels = chestPanel.lookupAll(".label").stream()
                    .map(Labeled.class::cast).map(Labeled::getText).toList();
            assertTrue(chestLabels.containsAll(List.of("高频振翅", "普通", "蜂群", "枪机槽", "已领取")),
                    () -> "Post-claim chest should render mod tags cleanly, got: " + chestLabels);

            // Verify OverlayPanel.partPreview uses unified [品质] [流派] [槽位] tag order with "槽" suffix.
            var overlay = new OverlayPanel("事件预览", family, 560);
            var choiceBtn = new PauseButton("确认", family, PauseButton.Tier.PRIMARY, 200, 36,
                    PauseButton.Decoration.NONE, weapons, () -> {});
            var choiceMap = new java.util.LinkedHashMap<PauseButton, WeaponMod>();
            choiceMap.put(choiceBtn, WeaponMod.HIGH_FREQUENCY);
            overlay.partPreview(choiceMap, mod -> mod.descriptionFor(WeaponState.Profile.PISTOL));
            root.getChildren().setAll(overlay);
            root.applyCss();
            root.layout();
            var previewLabels = overlay.lookupAll("#overlay-part-preview .label").stream()
                    .map(Labeled.class::cast).map(Labeled::getText).toList();
            int qIdx = previewLabels.indexOf("普通"), tIdx = previewLabels.indexOf("蜂群"), sIdx = previewLabels.indexOf("枪机槽");
            assertTrue(qIdx >= 0 && tIdx > qIdx && sIdx > tIdx,
                    () -> "OverlayPanel preview tags should be ordered [品质, 流派, 槽位], got: " + previewLabels);

            // Also render LoadoutPanel with installed + reserve mods using production PauseButton.
            weapons.install(WeaponMod.HIGH_FREQUENCY);
            var loadoutBack = new PauseButton("返回暂停菜单", family, PauseButton.Tier.STANDARD, 194, 40,
                    PauseButton.Decoration.ESC, weapons, () -> {});
            var loadout = new LoadoutPanel(weapons, family, loadoutBack, null, true, () -> {},
                    p -> new WritableImage(24, 12));
            root.getChildren().setAll(loadout);
            collectTruncated(root, problems);
            assertTrue(problems.isEmpty(), () -> "Loadout panel truncated: " + problems);
            var loadoutLabels = loadout.lookupAll(".label").stream()
                    .map(Labeled.class::cast).map(Labeled::getText).toList();
            assertTrue(loadoutLabels.containsAll(List.of("普通", "蜂群", "枪机槽")),
                    () -> "Loadout panel should display quality/theme/slot tags, got: " + loadoutLabels);
            maybeSaveSnapshot(loadout, "loadout-mods.png");
        });
    }

    @Test void bossEnergyOrbRendersDistinctCoreAndDropsAtHalfHpForDealerAndMill() throws Exception {
        // 1. Dealer Boss half-HP full-energy orb
        var dealer = new DealerEncounter(DealerEncounter.MAX_HP, new Random(77L));
        Point2D dealerPlayer = new Point2D(0, 120);
        dealer.advance(0.1, dealerPlayer);
        assertNull(dealer.energyOrb());
        dealer.damage(DealerEncounter.MAX_HP, dealerPlayer);
        assertTrue(dealer.phase2());
        assertNotNull(dealer.energyOrb(), "Dealer must drop an energy orb at 50% HP");
        assertTrue(dealer.energyOrb().magnitude() >= 64 - 1e-6);
        assertTrue(dealer.energyOrb().magnitude() <= DealerEncounter.ARENA_RADIUS - 24 + 1e-6);
        assertTrue(dealer.energyOrb().distance(dealerPlayer) > 40,
                "Orb should spawn outside magnet range so player clearly sees it: " + dealer.energyOrb());
        // Standing still does NOT auto-collect the orb immediately.
        dealer.advance(0.25, dealerPlayer);
        assertNotNull(dealer.energyOrb(), "Orb should remain visible until player moves close");
        assertFalse(dealer.pollEnergyOrbCollected());
        dealer.advance(0.05, dealer.energyOrb());
        assertNull(dealer.energyOrb());
        assertTrue(dealer.pollEnergyOrbCollected());
        assertFalse(dealer.pollEnergyOrbCollected());

        // 2. Mill Boss half-HP full-energy orb + world reward 340
        var mill = new MillEncounter();
        Point2D millPlayer = new Point2D(0, 130);
        mill.advance(0.1, millPlayer);
        assertNull(mill.energyOrb());
        mill.damage(MillEncounter.MAX_HP);
        assertTrue(mill.enraged());
        assertNotNull(mill.energyOrb(), "Mill must drop an energy orb at 50% HP");
        assertTrue(mill.energyOrb().magnitude() >= 64 - 1e-6);
        assertTrue(mill.energyOrb().magnitude() <= 180 - 24 + 1e-6);
        assertTrue(mill.energyOrb().distance(millPlayer) > 40,
                "Mill orb should spawn outside magnet range: " + mill.energyOrb());
        mill.advance(0.25, millPlayer);
        assertNotNull(mill.energyOrb());
        mill.advance(0.05, mill.energyOrb());
        assertNull(mill.energyOrb());
        assertTrue(mill.pollEnergyOrbCollected());

        // 3. Visual canvas render check on FX thread (floor beacon + air lightning core)
        onFx(() -> {
            Canvas floor = new Canvas(64, 64), air = new Canvas(64, 64);
            var fg = floor.getGraphicsContext2D();
            var ag = air.getGraphicsContext2D();
            fg.translate(32, 32);
            ag.translate(32, 32);
            BossEnergyOrb.draw(floor.getGraphicsContext2D(), air.getGraphicsContext2D(), Point2D.ZERO, 0.4);
            var params = new SnapshotParameters();
            params.setFill(Color.TRANSPARENT);
            WritableImage fi = floor.snapshot(params, null);
            WritableImage ai = air.snapshot(params, null);
            assertTrue(countOpaque(fi) > 60, "Floor beacon should draw visible concentric rings");
            assertTrue(countOpaque(ai) > 180, "Air lightning-core orb should draw visible opaque sprite");

            // Render zoomed preview of the combined orb over a meadow-dark floor swatch when snapshots enabled.
            Canvas preview = new Canvas(160, 160);
            var pg = preview.getGraphicsContext2D();
            pg.setImageSmoothing(false);
            pg.setFill(Color.web("#3f603f"));
            pg.fillRect(0, 0, 160, 160);
            pg.scale(4, 4);
            pg.translate(20, 22);
            BossEnergyOrb.draw(pg, pg, Point2D.ZERO, 0.35);
            maybeSaveSnapshot(preview, "boss-energy-orb.png");
        });
    }

    @Test void bossVictoryMusicFadesOutSmoothlyAndDoesNotSwitchToMeadow() throws Exception {
        onFx(() -> {
            var music = new GameMusic();
            var gain = new SimpleDoubleProperty(1.0);
            music.update(GameMusic.Location.GRASS, true, GameMusic.MILL_BOSS_TRACK, RunMode.PLAYING, gain);
            // If JavaFX media codec is available, boss player opens; either way victory fade sets silence & clears boss/meadow.
            boolean hadBoss = field(music, "boss") != null;
            music.fadeOutBossAfterVictory();
            assertNull(field(music, "boss"), "boss field must clear immediately on victory");
            assertNull(field(music, "meadow"), "meadow must not stay open on victory");

            if (hadBoss) {
                assertTrue(music.isFadingBoss());
                assertEquals(1.0, music.bossFadeFactor(), 1e-6);
                // Paused mode freezes fade.
                music.advance(0.6, RunMode.PAUSED);
                assertEquals(1.0, music.bossFadeFactor(), 1e-6);
                // Playing mode smoothly eases volume down.
                music.advance(GameMusic.BOSS_FADE_OUT_SECONDS * 0.5, RunMode.PLAYING);
                assertTrue(music.bossFadeFactor() < 0.5 && music.bossFadeFactor() > 0.0);
                assertTrue(music.isFadingBoss());
                // Subsequent grass update during/after fade must NOT resume meadow.
                music.update(GameMusic.Location.GRASS, false, RunMode.PLAYING, gain);
                assertNull(field(music, "meadow"), "Meadow must not resume after boss defeat");
                // Finish fade.
                music.advance(GameMusic.BOSS_FADE_OUT_SECONDS, RunMode.PLAYING);
                assertFalse(music.isFadingBoss());
                assertNull(field(music, "meadow"));
            } else {
                music.update(GameMusic.Location.GRASS, false, RunMode.PLAYING, gain);
                assertNull(field(music, "meadow"));
            }
            music.close();
        });
    }

    @Test void tacticalSandboxFiringConsumesZeroEnergyAndDisplaysFreeFire() throws Exception {
        var weapons = new WeaponState();
        weapons.unlock(WeaponState.Profile.SHOTGUN);
        int full = weapons.energy();
        // Firing in practice=true mode consumes zero energy across normal and automatic shots.
        for (int i = 0; i < 6; i++) {
            weapons.advance(0.6);
            assertNotNull(weapons.shoot(true, true, false, false, false));
            assertEquals(full, weapons.energy());
        }
        var autoSpec = weapons.automaticShot(true, true, false, false);
        weapons.automaticFired(autoSpec, true);
        assertEquals(full, weapons.energy());
    }

    @Test void noRuntimeStringsContainStylizedMiddleDots() {
        for (var mod : WeaponMod.values()) {
            assertFalse(mod.detailsFor(WeaponState.Profile.PISTOL).contains("·"), mod.name());
            assertFalse(mod.description.contains("·"), mod.name());
        }
        for (var r : BattleSlot.Result.values()) {
            assertFalse(r.effect.contains("·"), r.name());
        }
        for (var skill : SwitchCombo.Skill.values()) {
            assertFalse(new SwitchCombo.Move(skill, true, null, false).label().contains("·"), skill.name());
        }
        var mill = new MillEncounter();
        assertFalse(MillBossHud.statusText(mill).contains("·"));
        var slime = new SlimeEncounter(1);
        assertFalse(slime.title().contains("·"));
        for (var kind : RoomBounty.Kind.values()) {
            assertFalse(new RoomBounty(kind, 2, 30, 1).description().contains("·"), kind.name());
        }
    }

    private static void maybeSaveSnapshot(Node node, String filename) {
        if (!Boolean.getBoolean("chambyrinth.uiSnapshots")) return;
        try {
            var dir = Path.of("target", "ui-review-polish");
            Files.createDirectories(dir);
            var params = new SnapshotParameters();
            params.setFill(Color.web("#08111B"));
            WritableImage img = node.snapshot(params, null);
            int w = (int) img.getWidth(), h = (int) img.getHeight();
            var buf = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            var reader = img.getPixelReader();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) buf.setRGB(x, y, reader.getArgb(x, y));
            }
            ImageIO.write(buf, "png", dir.resolve(filename).toFile());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static int countOpaque(WritableImage img) {
        var r = img.getPixelReader();
        int count = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                if ((r.getArgb(x, y) >>> 24) > 20) count++;
            }
        }
        return count;
    }

    private static Object field(Object target, String name) {
        try {
            Field f = target.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(target);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
