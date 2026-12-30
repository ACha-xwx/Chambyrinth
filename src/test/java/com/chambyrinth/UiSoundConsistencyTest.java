package com.chambyrinth;

import cover.TitleCover;
import javafx.application.Platform;
import javafx.event.EventType;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class UiSoundConsistencyTest {
    private static final String FONT = "System";
    private static final Runnable NOOP = () -> {};
    private int ticks;

    @BeforeAll static void startFx() {
        try { Platform.startup(NOOP); } catch (IllegalStateException alreadyStarted) { }
    }

    private void onFx(Runnable checks) throws Exception {
        var task = new FutureTask<Void>(() -> {
            GameSound.resetCooldownsForTest();
            GameSound.observeForTest(cue -> {
                if (cue == GameSound.MENU) ticks++;
                // A duplicate filter must fail the test even inside the 45 ms cooldown.
                GameSound.resetCooldownsForTest();
            });
            try {
                checks.run();
                assertTicks(0);
            } finally {
                GameSound.observeForTest(null);
                GameSound.resetCooldownsForTest();
            }
        }, null);
        Platform.runLater(task);
        task.get(15, TimeUnit.SECONDS);
    }

    private void assertTicks(int expected) {
        assertEquals(expected, ticks);
        ticks = 0;
    }

    private static PauseButton button() {
        return new PauseButton("Back", FONT, PauseButton.Tier.STANDARD, 182, 42,
                PauseButton.Decoration.NONE, null, NOOP);
    }

    private static void key(Node node, KeyCode code) {
        node.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }

    private static void mouse(Node node, EventType<MouseEvent> type) {
        node.fireEvent(new MouseEvent(type, 1, 1, 1, 1, MouseButton.PRIMARY, 1,
                false, false, false, false, false, false, false, false, false, false, null));
    }

    @Test void actionSurvivesHandlerReplacementAndRespectsDisabledAndTransferGuards() throws Exception {
        onFx(() -> {
            var b = button();
            assertEquals(45_000_000L, GameSound.MENU.spacing);
            b.fire();
            assertTicks(1);
            b.setOnAction(e -> b.setText("Next"));
            b.fire();
            assertTicks(1);
            assertEquals("Next", b.getText());
            b.setDisable(true);
            b.fire();
            assertTicks(0);
            var tab = new Button();
            for (int i = 0; i < 8; i++) GameUi.button(tab, i % 2 == 0);
            tab.fire();
            assertTicks(1);
            GameUi.bindActionSound(tab, () -> false);
            tab.fire();
            assertTicks(0);
            GameUi.bindActionSound(tab);
            tab.fire();
            assertTicks(1);
        });
    }

    @Test void toggleAndSliderOnlySoundOnUserActions() throws Exception {
        onFx(() -> {
            var check = new CheckBox();
            var slider = new Slider(0, 1, .5);
            slider.setAccessibleText("Volume");
            new SettingsPanel(FONT, List.of(slider), List.of(), check, button());
            check.setSelected(true);
            slider.setValue(.7);
            mouse(slider, MouseEvent.MOUSE_ENTERED);
            assertTicks(0);
            check.fire();
            assertTicks(1);
            mouse(slider, MouseEvent.MOUSE_RELEASED);
            assertTicks(1);
            for (var code : List.of(KeyCode.RIGHT, KeyCode.LEFT, KeyCode.HOME, KeyCode.END)) {
                key(slider, code);
                assertTicks(1);
            }
            slider.setDisable(true);
            key(slider, KeyCode.RIGHT);
            mouse(slider, MouseEvent.MOUSE_RELEASED);
        });
    }

    @Test void loadoutAndCodexStartSilentlyAndTickOnSelectionChanges() throws Exception {
        onFx(() -> {
            var weapons = new WeaponState();
            assertTrue(weapons.install(WeaponMod.RICOCHET));
            assertTrue(weapons.install(WeaponMod.POWER));
            var panel = new LoadoutPanel(weapons, FONT, button(), new WritableImage(32, 32));
            var first = (Button) panel.lookup("#loadout-TRAJECTORY");
            var second = (Button) panel.lookup("#loadout-ACTION");
            assertTicks(0);
            second.fire();
            assertTicks(1);
            second.fire();
            assertTicks(0);
            new Scene(panel);
            mouse(first, MouseEvent.MOUSE_ENTERED);
            assertTicks(0);
            first.fire();
            assertTicks(1);
            first.fire();
            assertTicks(0);
            key(first, KeyCode.DOWN);
            assertTicks(1);

            var run = new RunEconomy(3, new PlayerVitals(weapons), weapons, n -> {});
            var codex = new CodexPanel(weapons, run, FONT, button(), true, button());
            var list = (ListView<?>) codex.lookup("#codex-entries");
            assertTicks(0);
            list.getSelectionModel().select(1);
            assertTicks(1);
            list.getSelectionModel().select(1);
            codex.saveDescription();
        });
    }

    @Test void shopTabUsesItsOwnCategoryNavigationOnce() throws Exception {
        onFx(() -> {
            var weapons = new WeaponState();
            var run = new RunEconomy(3, new PlayerVitals(weapons), weapons, n -> {});
            var shop = EconomyPanel.shop(run, run.shop(1, 1), NOOP, NOOP, FONT);
            new Scene(shop);
            assertTicks(0);
            key(shop, KeyCode.TAB);
            assertTicks(1);
        });
    }

    private void activate(Parent panel) {
        assertTicks(0);
        var control = panel.lookupAll("#pause-action").stream()
                .filter(node -> !node.isDisabled()).findFirst().orElseThrow();
        ((PauseButton) control).fire();
        assertTicks(1);
    }

    @Test void directPanelButtonsIncludeStoryOverridesAndGuideTabs() throws Exception {
        onFx(() -> {
            var story = new MillStory();
            var page = MillStory.page(1, null);
            var scene = StoryScene.crossing(FONT, 1, story.crossing(1), "Mill", NOOP, NOOP, null);
            scene.lookupAll("#pause-action").stream().map(PauseButton.class::cast)
                    .filter(b -> b.getText().equals("确认传送")).findFirst().orElseThrow().fire();
            assertTicks(1);
            activate(new StoryPanel(FONT, 1, new WritableImage(32, 32), page, "?", "!", NOOP, NOOP, 1, NOOP, NOOP));
            activate(new RiverDialogue(FONT, story, page, 1, NOOP));
            activate(new BestiaryPanel(FONT, 1, NOOP, NOOP));
            new EpiloguePanel(FONT, story, NOOP).back.fire();
            assertTicks(1);
            var weapons = new WeaponState();
            assertTrue(weapons.install(WeaponMod.POWER));
            activate(new ModTestPanel(weapons, FONT, NOOP, new Button(), new Button(), Cursor.HAND));
        });
    }

    private void move(Node from, KeyCode code, Node to) {
        from.requestFocus();
        assertSame(from, from.getScene().getFocusOwner());
        key(from, code);
        assertSame(to, from.getScene().getFocusOwner());
        assertTicks(from == to ? 0 : 1);
    }

    @Test void tabAndArrowsTickOnlyForRealMovesAndHoverIsSilent() throws Exception {
        onFx(() -> {
            var single = button();
            var root = new VBox(single);
            new Scene(root);
            GameUi.navigation(root);
            move(single, KeyCode.TAB, single);
            var other = button();
            root.getChildren().add(other);
            move(single, KeyCode.TAB, other);
            mouse(single, MouseEvent.MOUSE_ENTERED);
            mouse(single, MouseEvent.MOUSE_MOVED);
            assertTicks(0);
            key(single, KeyCode.ENTER);
            assertTicks(1);

            var a = button();
            var b = button();
            new Scene(new PauseMenu(1280, 720, FONT, PauseMenu.Kind.CONFIRM, "", List.of(), List.of(a, b)));
            move(a, KeyCode.LEFT, a);
            move(a, KeyCode.DOWN, b);

            var grid = new OverlayPanel("Grid", FONT);
            var left = button();
            var right = button();
            grid.buttonRow(List.of(left, right));
            grid.finish();
            new Scene(grid);
            move(left, KeyCode.RIGHT, right);
            move(right, KeyCode.DOWN, right);

            var check = new CheckBox();
            var action = button();
            var dev = new DeveloperPanel(FONT, 1, List.of(check), List.of(action), List.of(), button());
            new Scene(dev);
            dev.layout();
            move(check, KeyCode.LEFT, check);
            move(check, KeyCode.RIGHT, action);
        });
    }

    @Test void titleArrowFilterMovesFocusAndHoverDoesNotTick() throws Exception {
        onFx(() -> {
            var start = new Button();
            var daily = new Button();
            var title = new TitleCover(start, daily, new Button(), new Button(), "test", GameUi::focusFromKeyboard);
            new Scene(title);
            try {
                move(start, KeyCode.DOWN, daily);
                mouse(start, MouseEvent.MOUSE_ENTERED);
            } finally {
                start.fire();
            }
        });
    }

    @Test void loadoutEditsOnlyTheViewedWeaponAndLocksAllEditsInCombat() throws Exception {
        onFx(() -> {
            var guns = new WeaponState();
            var shotgun = WeaponState.Profile.SHOTGUN;
            assertTrue(guns.unlock(shotgun));
            assertTrue(guns.acquire(WeaponMod.POWER));
            assertTrue(guns.acquire(WeaponMod.POWER));
            assertTrue(guns.acquire(WeaponMod.LIGHT));
            int[] changes = {0};
            for (boolean editable : new boolean[]{true, false}) {
                var panel = new LoadoutPanel(guns, FONT, button(), null, editable,
                        () -> changes[0]++, gun -> new WritableImage(32, 32));
                new Scene(panel);
                panel.applyCss();
                panel.layout();
                assertTicks(0);
                assertTrue(panel.lookup("#loadout-TRAJECTORY").isDisabled());
                assertFalse(panel.lookup("#loadout-ACTION").isDisabled());
                var install = (Button) panel.lookup("#loadout-install-POWER");
                assertEquals("安装", install.getText());
                assertEquals(!editable, install.isDisabled());
                if (!editable) install.fire();
                key(panel, KeyCode.RIGHT);
                assertTicks(1);
                assertEquals(shotgun.displayName, ((javafx.scene.control.Label) panel.lookup("#loadout-weapon")).getText());
                panel.applyCss();
                if (editable) {
                    ((Button) panel.lookup("#loadout-install-POWER")).fire();
                    assertSame(WeaponMod.POWER, guns.installed(shotgun, WeaponMod.Slot.ACTION));
                    assertEquals(1, guns.reserveCount(WeaponMod.POWER));
                    panel.applyCss();
                    var replace = (Button) panel.lookup("#loadout-install-LIGHT");
                    assertEquals("替换", replace.getText());
                    replace.fire();
                    assertEquals(2, guns.reserveCount(WeaponMod.POWER));
                    ((Button) panel.lookup("#loadout-remove")).fire();
                    assertNull(guns.installed(shotgun, WeaponMod.Slot.ACTION));
                    panel.applyCss();
                    ((Button) panel.lookup("#loadout-install-LIGHT")).fire();
                } else {
                    for (var id : java.util.List.of("#loadout-remove", "#loadout-install-POWER")) {
                        var action = (Button) panel.lookup(id);
                        assertTrue(action.isDisabled());
                        action.fire();
                    }
                    assertTrue(panel.lookupAll(".label").stream().anyMatch(node ->
                            ((javafx.scene.control.Label) node).getText().contains("战斗中无法调整配件")));
                }
                assertEquals(4, changes[0]);
                assertSame(WeaponMod.LIGHT, guns.installed(shotgun, WeaponMod.Slot.ACTION));
                assertSame(WeaponState.Profile.PISTOL, guns.equipped());
                assertNull(guns.installed(WeaponMod.Slot.ACTION));
                ((Button) panel.lookup("#loadout-prev")).fire();
                assertTicks(1);
                assertEquals(guns.equipped().displayName, ((javafx.scene.control.Label) panel.lookup("#loadout-weapon")).getText());
            }
        });
    }

    @Test void largeBackpackUsesPixelActionsAndKeepsEveryRowReachableDuringCombat() throws Exception {
        onFx(() -> {
            var font = Font.loadFont(getClass().getResourceAsStream(
                    "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf"), 13);
            assertNotNull(font);
            var guns = new WeaponState();
            assertTrue(guns.unlock(WeaponState.Profile.SHOTGUN));
            assertTrue(guns.install(WeaponMod.POWER));
            for (var mod : List.of(WeaponMod.LIGHT, WeaponMod.CONSTANT, WeaponMod.INTERLOCK, WeaponMod.MOBILE,
                    WeaponMod.SHIELD_RESONANCE, WeaponMod.ECONOMY, WeaponMod.LOW_ENERGY, WeaponMod.ELECTROMAGNETIC))
                assertTrue(guns.acquire(mod));
            for (boolean editable : List.of(false, true)) {
                var panel = new LoadoutPanel(guns, font.getFamily(), button(), null, editable,
                        () -> fail("inspection must not edit"), gun -> new WritableImage(32, 32));
                new Scene(panel);
                panel.applyCss();
                panel.layout();
                var scroll = (ScrollPane) panel.lookup(".codex-detail-scroll");
                assertFalse(scroll.isFocusTraversable());
                assertEquals(Priority.ALWAYS, VBox.getVgrow(scroll));
                var stock = (VBox) scroll.getContent();
                assertEquals(8, stock.getChildren().size());
                double height = scroll.getViewportBounds().getHeight();
                assertTrue(height >= stock.getChildren().getFirst().getLayoutBounds().getHeight());
                assertTrue(stock.getHeight() > height);
                assertTrue(scroll.getBoundsInParent().getMaxY() <= scroll.getParent().getLayoutBounds().getHeight());
                var actions = panel.lookupAll(".game-action");
                assertEquals(11, actions.size());
                for (var node : actions) {
                    var action = (Button) node;
                    assertEquals(font.getFamily(), action.getFont().getFamily());
                    assertEquals(13, action.getFont().getSize());
                    boolean switchGun = List.of("loadout-prev", "loadout-next").contains(action.getId());
                    assertEquals(!editable && !switchGun, action.isDisabled());
                }
                scroll.setVvalue(1);
                panel.layout();
                var last = stock.getChildren().getLast();
                var bounds = scroll.sceneToLocal(last.localToScene(last.getLayoutBounds()));
                assertTrue(bounds.getMinY() >= 0 && bounds.getMaxY() <= scroll.getHeight() + 1, bounds.toString());
                assertTicks(0);
            }
        });
    }

    @Test void recordsOpenSilentlyWithUnclippedTextAndAlignedActions() throws Exception {
        onFx(() -> {
            var app = new ChambyrinthApp();
            app.art = new PixelArt();
            var profile = app.saves.profile;
            profile.totalRuns = 1234;
            profile.fastestWinSeconds = 183.5;
            profile.bestDaily = new PlayerProfile.Daily(java.time.LocalDate.of(2026,12,29), true, "2-5", 3683, 48);
            var panel = app.overlays.recordsPanel();
            panel.finish();
            var root = new javafx.scene.layout.StackPane(panel);
            new Scene(root, 1280, 720);
            root.resize(1280, 720);
            root.applyCss();
            root.layout();
            assertTrue(panel.getHeight() > 0 && panel.getHeight() <= 720);
            for (var node : panel.lookupAll("*")) {
                if (node instanceof javafx.scene.control.Labeled label && label.isVisible())
                    assertFalse(label.isTextTruncated(), label.getText());
            }
            var buttons = panel.lookupAll(".button").stream().map(Button.class::cast).toList();
            assertEquals(2, buttons.size());
            for (var button : buttons) assertEquals(44, button.getHeight());
            assertEquals(buttons.getFirst().getLayoutY(), buttons.getLast().getLayoutY());
            assertNotNull(panel.lookup("#records-kpi-row"));
            assertNotNull(panel.lookup("#records-combat-grid"));
            var keepsakes = (javafx.scene.layout.HBox) panel.lookup("#records-keepsake-strip");
            assertNotNull(keepsakes);
            assertEquals(HomeKeepsakes.ALL.size(), keepsakes.getChildren().size());
            assertNotNull(panel.lookup("#records-codex-grid"));
            assertTicks(0);
        });
    }

    @Test void homeWeaponRackAndKeepsakeMemoryRenderCrisplyWithoutTruncation() throws Exception {
        onFx(() -> {
            var app = new ChambyrinthApp();
            app.art = new PixelArt();
            app.weapons = new WeaponState();
            app.vitals = new PlayerVitals(app.weapons);
            app.economy = new RunEconomy(42, app.vitals, app.weapons, ignored -> {});
            var profile = app.saves.profile;
            profile.weapons.add(WeaponState.Profile.PISTOL);
            profile.weapons.add(WeaponState.Profile.SHOTGUN);

            var rack = app.overlays.weaponRackPanel();
            rack.finish();
            var rackRoot = new javafx.scene.layout.StackPane(rack);
            new Scene(rackRoot, 1280, 720);
            rackRoot.resize(1280, 720);
            rackRoot.applyCss();
            rackRoot.layout();
            assertTrue(rack.getHeight() > 0 && rack.getHeight() <= 720, "rack height=" + rack.getHeight());
            for (var gun : WeaponState.WEAPONS) assertNotNull(rack.lookup("#weapon-rack-" + gun.name()));
            assertNotNull(rack.lookup("#weapon-rack-status"));
            for (var node : rack.lookupAll("*")) {
                if (node instanceof javafx.scene.control.Labeled label && label.isVisible())
                    assertFalse(label.isTextTruncated(), label.getText());
            }

            var display = HomeKeepsakes.ALL.getFirst();
            var memory = app.overlays.memoryPanel(display);
            memory.finish();
            var memRoot = new javafx.scene.layout.StackPane(memory);
            new Scene(memRoot, 1280, 720);
            memRoot.resize(1280, 720);
            memRoot.applyCss();
            memRoot.layout();
            assertTrue(memory.getHeight() > 0 && memory.getHeight() <= 720, "memory height=" + memory.getHeight());
            var pedestal = (javafx.scene.canvas.Canvas) memory.lookup("#memory-keepsake-pedestal");
            assertNotNull(pedestal);
            assertNotNull(memory.lookup("#memory-condition-plaque"));
            var snap = pedestal.snapshot(null, null).getPixelReader();
            int painted = 0;
            for (int y = 16; y < 60; y++) for (int x = 16; x < 72; x++) {
                var c = snap.getColor(x, y);
                if (c.getBrightness() > 0.25) painted++;
            }
            assertTrue(painted > 40, "expected keepsake art painted on pedestal, painted=" + painted);
            for (var node : memory.lookupAll("*")) {
                if (node instanceof javafx.scene.control.Labeled label && label.isVisible())
                    assertFalse(label.isTextTruncated(), label.getText());
            }
            assertTicks(0);
        });
    }

    @Test void sharedControlsDeveloperPanelAndModTestFiltersBehaveCleanly() throws Exception {
        onFx(() -> {
            var pixelFont = Font.loadFont(getClass().getResourceAsStream(
                    "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf"), 14);
            assertNotNull(pixelFont);
            String family = pixelFont.getFamily();

            // 1. PauseToggle keeps constant left padding on focus/unfocus and handles disabled; compact PauseButtons don't truncate.
            var check = new CheckBox("无敌模式");
            PauseToggle.style(check, family, 322, 40);
            var compactUninstall = new PauseButton("卸下", family, PauseButton.Tier.STANDARD, 64, 32,
                    PauseButton.Decoration.NONE, null, NOOP);
            compactUninstall.setFont(Font.font(family, 14));
            var compactEsc = new PauseButton("返回已安装配件", family, PauseButton.Tier.PRIMARY, 194, 42,
                    PauseButton.Decoration.ESC, null, NOOP);
            compactEsc.setFont(Font.font(family, 14));
            var box = new VBox(check, compactUninstall, compactEsc);
            new Scene(box);
            box.applyCss();
            box.layout();
            double unfocusedLeft = check.getPadding().getLeft();
            check.requestFocus();
            box.applyCss();
            assertEquals(unfocusedLeft, check.getPadding().getLeft(), .01);
            check.setDisable(true);
            compactUninstall.requestFocus();
            compactEsc.arm();
            box.applyCss();
            assertFalse(compactUninstall.isTextTruncated());
            assertFalse(compactEsc.isTextTruncated());

            // 2. PauseMenu passive chips are 22px tall V3 badges and Kind.NORMAL height scales 418 -> 458 with long stage unclipped.
            var chips = PauseMenu.passiveChips(List.of("快枪手", "蓄势待发"), Font.font(family, 12));
            assertEquals(2, chips.getChildren().size());
            assertEquals(22, ((javafx.scene.control.Label) chips.getChildren().getFirst()).getPrefHeight(), .01);
            java.util.function.Supplier<List<PauseButton>> makeButtons = () -> List.of(
                    new PauseButton("继续游戏", family, PauseButton.Tier.PRIMARY, PauseMenu.CONTENT_WIDTH, 46, PauseButton.Decoration.ESC, null, NOOP),
                    new PauseButton("已安装配件", family, PauseButton.Tier.STANDARD, PauseMenu.CONTENT_WIDTH, 44, PauseButton.Decoration.NONE, null, NOOP),
                    new PauseButton("设置", family, PauseButton.Tier.STANDARD, PauseMenu.CONTENT_WIDTH, 44, PauseButton.Decoration.NONE, null, NOOP),
                    new PauseButton("开发者选项", family, PauseButton.Tier.DEV, PauseMenu.CONTENT_WIDTH, 40, PauseButton.Decoration.DEV, null, NOOP),
                    new PauseButton("返回标题", family, PauseButton.Tier.DANGER, PauseMenu.HALF_WIDTH, 44, PauseButton.Decoration.NONE, null, NOOP),
                    new PauseButton("退出游戏", family, PauseButton.Tier.DANGER, PauseMenu.HALF_WIDTH, 44, PauseButton.Decoration.NONE, null, NOOP));
            var plainPause = new PauseMenu(1280, 720, family, PauseMenu.Kind.NORMAL, "运粮河 2-5 · 失形之心", List.of(), makeButtons.get());
            new Scene(plainPause, 1280, 720);
            plainPause.applyCss();
            plainPause.layout();
            assertEquals(418, plainPause.lookup("#pause-menu-panel").getLayoutBounds().getHeight(), .01);
            var passivePause = new PauseMenu(1280, 720, family, PauseMenu.Kind.NORMAL, "运粮河 2-5 · 失形之心", List.of("快枪手"), makeButtons.get());
            new Scene(passivePause, 1280, 720);
            passivePause.applyCss();
            passivePause.layout();
            assertEquals(458, passivePause.lookup("#pause-menu-panel").getLayoutBounds().getHeight(), .01);
            for (var node : passivePause.lookupAll(".label")) {
                var lbl = (javafx.scene.control.Label) node;
                assertFalse(lbl.isTextTruncated(), lbl.getText());
            }

            // 3. DeveloperPanel fits Long.MIN_VALUE seed without truncation and clears teleport recess (y>=500).
            var back = new PauseButton("返回暂停菜单", family, PauseButton.Tier.STANDARD, 194, 42,
                    PauseButton.Decoration.ESC, null, NOOP);
            back.setFont(Font.font(family, 14));
            var dev = new DeveloperPanel(family, Long.MIN_VALUE, List.of(new CheckBox("调试A")), List.of(button()),
                    List.of(new PauseButton("1-1", family, PauseButton.Tier.DEV, 94, 40,
                            PauseButton.Decoration.NONE, null, NOOP)), back);
            new Scene(dev);
            dev.applyCss();
            dev.layout();
            var seedLbl = (javafx.scene.control.Label) dev.lookup("#devtools-seed");
            assertTrue(seedLbl.getLayoutY() >= 498);
            assertFalse(seedLbl.isTextTruncated(), seedLbl.getText());
            assertTrue(back.getLayoutY() >= 498);
            var devHint = (javafx.scene.control.Label) dev.lookup("#keyboard-hint");
            assertFalse(devHint.isVisible());
            dev.fireEvent(new KeyEvent(KeyEvent.KEY_RELEASED, "", "", KeyCode.DOWN, false, false, false, false));
            dev.applyCss();
            dev.layout();
            assertTrue(devHint.isVisible());
            assertFalse(devHint.isTextTruncated(), devHint.getText());

            // 4. ModTestPanel slot filters partition demo mods, ignore redundant active clicks, recover focus on install,
            //    and mark secondary-weapon installed exclusive mods as "已安装" (never "武器未获得").
            var weapons = new WeaponState();
            assertTrue(weapons.unlock(WeaponState.Profile.SHOTGUN));
            assertTrue(weapons.install(WeaponState.Profile.SHOTGUN, WeaponMod.FOCUS));
            assertTrue(weapons.install(WeaponState.Profile.PISTOL, WeaponMod.POWER));
            assertSame(WeaponState.Profile.PISTOL, weapons.equipped());
            var modPanel = new ModTestPanel(weapons, family, NOOP, new Button("返回"), new Button("继续"), Cursor.HAND);
            var modScene = new Scene(modPanel);
            modPanel.applyCss();
            modPanel.layout();
            var modHint = (javafx.scene.control.Label) modPanel.lookup("#keyboard-hint");
            assertFalse(modHint.isVisible());
            modPanel.fireEvent(new KeyEvent(KeyEvent.KEY_RELEASED, "", "", KeyCode.DOWN, false, false, false, false));
            modPanel.applyCss();
            modPanel.layout();
            assertTrue(modHint.isVisible());
            assertFalse(modHint.isTextTruncated(), modHint.getText());

            var focusBtn = modPanel.lookupAll("#pause-action").stream().map(Button.class::cast)
                    .filter(b -> b.getAccessibleText() != null && b.getAccessibleText().endsWith(WeaponMod.FOCUS.name))
                    .findFirst().orElseThrow();
            assertEquals("已安装", focusBtn.getText());
            assertTrue(focusBtn.isDisabled());
            assertFalse(focusBtn.isTextTruncated());

            var scroll = (ScrollPane) modPanel.lookup(".pause-mod-library");
            int allCount = ((VBox) scroll.getContent()).getChildren().size();
            ((Button) modPanel.lookup("#modtest-filter-ALL")).fire();
            assertTicks(0);
            int slotSum = 0;
            for (var slot : WeaponMod.Slot.values()) {
                var tab = (Button) modPanel.lookup("#modtest-filter-" + slot.name());
                tab.fire();
                assertTicks(1);
                tab.fire();
                assertTicks(0);
                int count = ((VBox) scroll.getContent()).getChildren().size();
                assertTrue(count > 0 && count < allCount);
                slotSum += count;
            }
            assertEquals(allCount, slotSum);
            ((Button) modPanel.lookup("#modtest-filter-ALL")).fire();
            assertTicks(1);
            assertEquals(allCount, ((VBox) scroll.getContent()).getChildren().size());

            // Live install on single-gun compatible mod transitions button to disabled "已安装" and moves focus safely.
            var singleGun = new WeaponState();
            var livePanel = new ModTestPanel(singleGun, family, NOOP, new Button("返回"), new Button("继续"), Cursor.HAND);
            var liveScene = new Scene(livePanel);
            livePanel.applyCss();
            livePanel.layout();
            var splitterBtn = livePanel.lookupAll("#pause-action").stream().map(Button.class::cast)
                    .filter(b -> "安装".equals(b.getText()) && !b.isDisabled())
                    .findFirst().orElseThrow();
            splitterBtn.requestFocus();
            splitterBtn.fire();
            assertTicks(1);
            assertEquals("已安装", splitterBtn.getText());
            assertTrue(splitterBtn.isDisabled());
            assertNotNull(liveScene.getFocusOwner());
            assertFalse(liveScene.getFocusOwner().isDisabled());
            var uninstallBtn = livePanel.lookupAll("#pause-action").stream().map(Button.class::cast)
                    .filter(b -> "卸下".equals(b.getText()) && !b.isDisabled())
                    .findFirst().orElseThrow();
            uninstallBtn.fire();
            assertTicks(1);
            assertEquals("安装", splitterBtn.getText());
            assertFalse(splitterBtn.isDisabled());
        });
    }
}
