package com.chambyrinth;

import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Labeled;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Font;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class DisclosureUiTest {
    @Test void developerCodexRevealsLockedNamesInsteadOfQuestionMarks() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) { }
        var task = new FutureTask<Void>(() -> {
            var font = Font.loadFont(getClass().getResourceAsStream(
                    "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf"), 12).getName();
            var root = new StackPane();
            new Scene(root, 1280, 720);
            GameUi.theme(root);
            var weapons = new WeaponState();
            var economy = new RunEconomy(17, new PlayerVitals(weapons), weapons, n -> {});
            var back = new Button("返回");

            var player = new CodexPanel(weapons, economy, font, back, false, null);
            root.getChildren().setAll(player);
            root.applyCss(); root.layout();
            assertTrue(player.lookupAll(".list-cell").stream().anyMatch(node ->
                    ((Labeled) node).getText().startsWith("????")));
            var playerEntries = (javafx.scene.control.ListView<?>) player.lookup("#codex-entries");
            assertEquals(1, player.lookupAll(".scroll-pane").size(), "ListView should not be wrapped in a nested ScrollPane");
            long demoMods = java.util.Arrays.stream(WeaponMod.values()).filter(WeaponMod::availableInDemo).count();
            int manualEntries = SwitchCombo.Skill.values().length + WeaponMod.Theme.values().length
                    + ModLink.values().length + 1;
            assertEquals(demoMods + RunEconomy.Passive.values().length + WeaponState.WEAPONS.size() + manualEntries,
                    playerEntries.getItems().size(), "player codex lists only demo-available mods");

            var editor = new CodexPanel(weapons, economy, font, new Button("返回"), true, new Button("保存"));
            root.getChildren().setAll(editor);
            root.applyCss(); root.layout();
            assertFalse(editor.lookupAll(".list-cell").stream().anyMatch(node ->
                    ((Labeled) node).getText().startsWith("????")));
            assertFalse(editor.lookupAll(".label").stream().anyMatch(node ->
                    ((Labeled) node).getText().contains("????")));
            var entries = (javafx.scene.control.ListView<?>) editor.lookup("#codex-entries");
            assertEquals(WeaponMod.values().length + RunEconomy.Passive.values().length + WeaponState.WEAPONS.size() + manualEntries,
                    entries.getItems().size(), "developer editor retains full catalog");
            entries.getSelectionModel().select(2);
            ((javafx.scene.control.TextArea) editor.lookup("#codex-description-editor")).setText("更新说明");
            editor.saveDescription();
            assertEquals(2, entries.getSelectionModel().getSelectedIndex());
            entries.getSelectionModel().clearSelection();
            editor.saveDescription();
            entries.getSelectionModel().select(2);
            assertEquals("更新说明", ((javafx.scene.control.TextArea) editor.lookup("#codex-description-editor")).getText());
            return null;
        });
        Platform.runLater(task);
        task.get(30, TimeUnit.SECONDS);
    }

    @Test void swapAndWorkshopControlsMoveOnlyTheChosenCopies() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) { }
        var task = new FutureTask<Void>(() -> {
            var font = Font.loadFont(getClass().getResourceAsStream(
                    "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf"), 12).getName();
            var root = new StackPane();
            new Scene(root,1280,720);
            GameUi.theme(root);
            var problems = new ArrayList<String>();
            var weapons = new WeaponState();
            var run = new RunEconomy(3,new PlayerVitals(weapons),weapons,n->{});
            weapons.unlock(WeaponState.Profile.SMG);
            weapons.receive(WeaponMod.SPLITTER);
            var chest = run.chest(5,1,RunEconomy.ChestKind.BOSS);
            var loot = EconomyPanel.chest(run,chest,()->{},()->{},font);
            root.getChildren().setAll(loot);
            inspect(root,problems);
            assertFalse(action(loot,"换下冲锋枪").isDisabled());
            action(loot,"换下手枪").fire();
            inspect(root,problems);
            assertSame(chest.weapon,weapons.equipped());
            assertEquals(1,weapons.reserveCount(WeaponMod.SPLITTER));
            assertFalse(weapons.unlocked(WeaponState.Profile.PISTOL));
            var workshop = WorkshopPanel.create(new SlotMachine(null,true,7),weapons,
                    ()->0,()->{},()->{},()->{},font);
            root.getChildren().setAll(workshop);
            action(workshop,"我的配件").fire();
            inspect(root,problems);
            action(workshop,"重新安装").fire();
            inspect(root,problems);
            action(workshop,"卸下").fire();
            ((Button) workshop.lookup("#workshop-switch-weapon")).fire();
            action(workshop,"重新安装").fire();
            inspect(root,problems);
            assertNull(weapons.installed(chest.weapon,WeaponMod.Slot.TRAJECTORY));
            assertSame(WeaponMod.SPLITTER,weapons.installed(WeaponState.Profile.SMG,WeaponMod.Slot.TRAJECTORY));
            assertEquals(0,weapons.reserveSize());
            var duplicate = new RunEconomy.Chest(RunEconomy.ChestKind.NORMAL);
            duplicate.part = WeaponMod.SPLITTER;
            loot = EconomyPanel.chest(run,duplicate,()->{},()->{},font);
            root.getChildren().setAll(loot);
            inspect(root,problems);
            action(loot,"确认安装").fire();
            inspect(root,problems);
            assertEquals(0,weapons.reserveSize());
            assertTrue(loot.lookupAll(".label").stream().anyMatch(node ->
                    run.partDescription(WeaponMod.SPLITTER).equals(((Labeled)node).getText())));
            assertTrue(loot.lookupAll(".label").stream().anyMatch(node ->
                    WeaponMod.SPLITTER.name.equals(((Labeled)node).getText())));
            root.getChildren().setAll(workshop);
            var beforeSwitch = weapons.equipped();
            var currentWeapon = (Button) workshop.lookup("#workshop-current-weapon");
            assertNotNull(currentWeapon);
            assertFalse(currentWeapon.isDisabled());
            currentWeapon.fire();
            assertNotEquals(beforeSwitch, weapons.equipped());
            assertTrue(problems.isEmpty(), () -> "Truncated labels " + problems);
            return null;
        });
        Platform.runLater(task);
        task.get(30,TimeUnit.SECONDS);
    }

    @Test void fullWeaponSlotsOfferBothReplacementChoicesAndDecline() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) { }
        var task=new FutureTask<Void>(() -> {
            var root=new StackPane();
            new Scene(root,1280,720);
            GameUi.theme(root);
            var problems=new ArrayList<String>();
            for (String choice : List.of("换下手枪","换下霰弹枪","放弃新枪")) {
                var guns=new WeaponState();
                guns.unlock(WeaponState.Profile.SHOTGUN);
                var run=new RunEconomy(77,new PlayerVitals(guns),guns,n->{});
                var chest=run.chest(5,8,RunEconomy.ChestKind.BOSS);
                var found=chest.weapon;
                var panel=EconomyPanel.chest(run,chest,()->{},()->{},"System");
                root.getChildren().setAll(panel);
                inspect(root,problems);
                action(panel,choice).fire();
                inspect(root,problems);
                assertEquals(2,guns.unlockedWeapons().size());
                assertEquals(!choice.equals("放弃新枪"),guns.unlocked(found));
                assertEquals(!choice.equals("换下手枪"),guns.unlocked(WeaponState.Profile.PISTOL));
                assertEquals(!choice.equals("换下霰弹枪"),guns.unlocked(WeaponState.Profile.SHOTGUN));
                assertTrue(chest.weaponTaken || chest.weapon == null);
            }
            assertTrue(problems.isEmpty(),problems.toString());
            return null;
        });
        Platform.runLater(task);
        task.get(30,TimeUnit.SECONDS);
    }

    @Test void shopOffersAndConfirmationsChargeTheSameDiscountedAmount() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) { }
        var task = new FutureTask<Void>(() -> {
            var font = Font.loadFont(getClass().getResourceAsStream(
                    "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf"), 12).getName();
            var root = new StackPane();
            new Scene(root, 1280, 720);
            GameUi.theme(root);
            var problems = new ArrayList<String>();
            var weapons = new WeaponState();
            var run = new RunEconomy(134, new PlayerVitals(weapons), weapons, i -> {});
            run.enterFreshFloor(1);
            var shelf = run.shop(1, 9);
            run.beginBattle();
            run.clearBattle();
            run.vitals.setCoins(3);
            var panel = EconomyPanel.shop(run, shelf, () -> {}, () -> {}, font);
            root.getChildren().setAll(panel);
            inspect(root, problems);
            action(panel, "枪械配件").fire();
            var part = action(panel, "购买 3 金币 + 抵扣 7");
            assertFalse(part.isDisabled());
            part.fire();
            inspect(root, problems);
            assertTrue(action(panel, "支付 3 金币").getAccessibleHelp().contains("抵扣 7 金币"));
            action(panel, "取消").fire();
            assertEquals(7, run.shopCredit(shelf));
            action(panel, "药水").fire();
            action(panel, "购买 全额抵扣 4 金币").fire();
            assertEquals(3, run.vitals.coins());
            assertEquals(3, run.shopCredit(shelf));
            action(panel, "购买 3 金币 + 抵扣 3").fire();
            inspect(root, problems);
            action(panel, "支付 3 金币").fire();
            assertEquals(0, run.vitals.coins());
            assertEquals(0, run.shopCredit(shelf));
            assertTrue(action(panel, "金币不足 6 金币").isDisabled());
            action(panel, "交换随身药").fire();
            assertEquals(RunEconomy.Potion.ENERGY_SMALL, run.carried());
            assertTrue(problems.isEmpty(), () -> "Truncated labels " + problems);
            return null;
        });
        Platform.runLater(task);
        task.get(30, TimeUnit.SECONDS);
    }

    @Test void catalogFitsAndActionsIdentifyTheirItems() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) { }
        var task = new FutureTask<Void>(() -> {
            var font = Font.loadFont(getClass().getResourceAsStream(
                    "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf"), 12).getName();
            var root = new StackPane();
            new Scene(root, 1280, 720);
            GameUi.theme(root);
            var problems = new ArrayList<String>();
            var weapons = new WeaponState();
            weapons.unlock(WeaponState.Profile.SHOTGUN);
            var vitals = new PlayerVitals(weapons);
            vitals.setCoins(100);
            var run = new RunEconomy(1, vitals, weapons, i -> {});
            for (var potion : RunEconomy.Potion.values()) {
                var shop = new RunEconomy.Shop(List.of(new RunEconomy.Offer(potion, null, 26)));
                var panel = EconomyPanel.shop(run, shop, () -> {}, () -> {}, font);
                root.getChildren().setAll(panel);
                inspect(root, problems);
                assertTrue(panel.lookupAll(".button").stream()
                        .anyMatch(b -> ("购买 26 金币，" + potion.title).equals(b.getAccessibleText())));
            }
            for (var mod : WeaponMod.values()) {
                if (!mod.availableInDemo()) continue;
                var shop = new RunEconomy.Shop(List.of(new RunEconomy.Offer(null, mod, 30)));
                var panel = EconomyPanel.shop(run, shop, () -> {}, () -> {}, font);
                root.getChildren().setAll(panel);
                action(panel, "枪械配件").fire();
                inspect(root, problems);
                assertEquals("购买 30 金币，" + mod.name, action(panel, "购买 30 金币").getAccessibleText());
                var offer = action(panel, "购买 30 金币");
                assertTrue(offer.getAccessibleHelp().contains(mod.weaponLabel()));
                offer.fire();
                var payment = action(panel, "支付 30 金币");
                var target = weapons.compatibleProfile(mod);
                var old = weapons.installed(target,mod.slot);
                assertTrue(offer.getAccessibleHelp().contains(mod.detailsFor(target)));
                assertTrue(payment.getAccessibleHelp().contains(mod.detailsFor(target)));
                if (target != weapons.equipped())
                    assertTrue(payment.getAccessibleHelp().contains("切至" + target.displayName));
                if (old != null) assertTrue(payment.getAccessibleHelp().contains("收纳" + old.name));
                assertTrue(payment.getAccessibleHelp().contains(mod.name));
                inspect(root, problems);
                action(panel, "取消").fire();
                assertEquals(100, vitals.coins());
                var chest = new RunEconomy.Chest(RunEconomy.ChestKind.NORMAL);
                chest.part = mod;
                var loot = EconomyPanel.chest(run, chest, () -> {}, () -> {}, font);
                root.getChildren().setAll(loot);
                inspect(root, problems);
                assertTrue(action(loot, "确认安装").getAccessibleHelp().startsWith(payment.getAccessibleHelp()));
                assertTrue(weapons.installCompatible(mod));
            }
            var machine = new SlotMachine(null, true, 42);
            var workshop = WorkshopPanel.create(machine, weapons, () -> 1, () -> {}, () -> {}, () -> {}, font);
            root.getChildren().setAll(workshop);
            action(workshop, "我的配件").fire();
            inspect(root, problems);
            assertTrue(workshop.lookup("#workshop-help").getAccessibleHelp().contains(machine.pool()));
            root.getChildren().clear();
            assertTrue(problems.isEmpty(), () -> "Truncated labels " + problems);
            return null;
        });
        Platform.runLater(task);
        task.get(30, TimeUnit.SECONDS);
    }

    private static Button action(Parent panel, String caption) {
        return panel.lookupAll(".button").stream().map(Button.class::cast)
                .filter(b -> caption.equals(b.getText())).findFirst().orElseThrow();
    }

    private static void inspect(Parent root, List<String> problems) {
        root.applyCss();
        root.layout();
        for (var node : root.lookupAll("*")) {
            if (node instanceof Labeled label && label.isVisible() && label.isTextTruncated())
                problems.add(label.getText());
        }
    }
}
