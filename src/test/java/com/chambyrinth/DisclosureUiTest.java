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
            var part = action(panel, "购买 · 3 金币 + 抵扣 7");
            assertFalse(part.isDisabled());
            part.fire();
            inspect(root, problems);
            assertTrue(action(panel, "支付 3 金币").getAccessibleHelp().contains("抵扣 7 金币"));
            action(panel, "取消").fire();
            assertEquals(7, run.shopCredit(shelf));
            action(panel, "药水").fire();
            action(panel, "购买 · 全额抵扣 4 金币").fire();
            assertEquals(3, run.vitals.coins());
            assertEquals(3, run.shopCredit(shelf));
            action(panel, "购买 · 3 金币 + 抵扣 3").fire();
            inspect(root, problems);
            action(panel, "支付 3 金币").fire();
            assertEquals(0, run.vitals.coins());
            assertEquals(0, run.shopCredit(shelf));
            assertTrue(action(panel, "金币不足 · 6 金币").isDisabled());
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
            weapons.unlockAll();
            var vitals = new PlayerVitals(weapons);
            vitals.setCoins(100);
            var run = new RunEconomy(1, vitals, weapons, i -> {});
            for (var potion : RunEconomy.Potion.values()) {
                var shop = new RunEconomy.Shop(List.of(new RunEconomy.Offer(potion, null, 26)));
                var panel = EconomyPanel.shop(run, shop, () -> {}, () -> {}, font);
                root.getChildren().setAll(panel);
                inspect(root, problems);
                assertTrue(panel.lookupAll(".button").stream()
                        .anyMatch(b -> ("购买 · 26 金币，" + potion.title).equals(b.getAccessibleText())));
            }
            for (var mod : WeaponMod.values()) {
                if (!mod.availableInDemo()) continue;
                var shop = new RunEconomy.Shop(List.of(new RunEconomy.Offer(null, mod, 30)));
                var panel = EconomyPanel.shop(run, shop, () -> {}, () -> {}, font);
                root.getChildren().setAll(panel);
                action(panel, "枪械配件").fire();
                inspect(root, problems);
                assertEquals("购买 · 30 金币，" + mod.name, action(panel, "购买 · 30 金币").getAccessibleText());
                var offer = action(panel, "购买 · 30 金币");
                assertTrue(offer.getAccessibleHelp().contains(mod.weaponLabel()));
                offer.fire();
                var payment = action(panel, "支付 30 金币");
                var old = weapons.installed(mod.slot);
                var target = weapons.compatibleProfile(mod);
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
