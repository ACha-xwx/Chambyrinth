package com.chambyrinth;

import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Labeled;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class CodexEconomyUiTest {
    @Test void codexV3CssRulesApplyMidnightSurfacesWithoutNativeGray() throws Exception {
        runFx(() -> {
            var list = new ListView<String>();
            list.getStyleClass().add("codex-list");
            list.getItems().addAll("分光片 · 配件", "???? · 能力");
            list.getSelectionModel().selectFirst();
            list.setPrefSize(300, 200);

            var editor = new TextArea("测试说明");
            editor.getStyleClass().add("codex-editor");
            editor.setPrefSize(300, 120);

            var root = new StackPane(list, editor);
            new Scene(root, 800, 600);
            GameUi.theme(root);
            root.applyCss();
            root.layout();

            Color midnight = Color.web("#08111B");
            Color steel = Color.web("#365280");
            assertEquals(midnight, list.getBackground().getFills().getFirst().getFill());
            assertEquals(steel, list.getBorder().getStrokes().getFirst().getTopStroke());
            assertEquals(midnight, editor.getBackground().getFills().getFirst().getFill());
            assertEquals(steel, editor.getBorder().getStrokes().getFirst().getTopStroke());
            var editorContent = (Region) editor.lookup(".content");
            assertNotNull(editorContent);
            assertEquals(midnight, editorContent.getBackground().getFills().getFirst().getFill());
            return null;
        });
    }

    @Test void extremeChestFitsEvenBoundsAndAllPassivesWrapWithoutOrphans() throws Exception {
        runFx(() -> {
            String font = pixelFont();
            var weapons = new WeaponState();
            weapons.unlock(WeaponState.Profile.SMG);
            var run = new RunEconomy(3, new PlayerVitals(weapons), weapons, n -> {});
            run.putInBelt(RunEconomy.Potion.ARMOR);
            var root = new StackPane();
            new Scene(root, 1280, 720);
            GameUi.theme(root);

            for (boolean weaponTaken : new boolean[]{false, true}) {
                var chest = new RunEconomy.Chest(RunEconomy.ChestKind.ELITE);
                chest.opened = true;
                chest.receipts.addAll(List.of("金币 +4", "改枪券 +1"));
                chest.waiting = RunEconomy.Potion.POWER;
                chest.part = WeaponMod.PRECISION;
                chest.weapon = WeaponState.Profile.SHOTGUN;
                chest.weaponTaken = weaponTaken;
                var loot = EconomyPanel.chest(run, chest, () -> {}, () -> {}, font);
                root.getChildren().setAll(loot);
                root.applyCss();
                root.layout();
                var frame = loot.getChildren().getFirst().getLayoutBounds();
                assertEquals(640, frame.getWidth());
                assertTrue(frame.getHeight() >= 216 && frame.getHeight() <= 568,
                        "Chest height out of [216, 568]: " + frame.getHeight());
                assertEquals(0, ((int) frame.getHeight()) % 2);
                assertNoTruncation(loot);
            }

            // Null weapon badge falls back to an empty octagon socket, and adjacent punctuation emits no blank lines.
            assertEquals(40, EconomyPanel.weaponBadge(null, 40).getWidth());
            var effectFont = Font.font(font, 14);
            assertEquals("第一段\n（第二段）", EconomyPanel.formatPassiveEffect("第一段，（第二段）", effectFont));

            // Every passive effect line must fit inside the 194px card copy column without auto-splitting.
            var measure = new Text();
            measure.setFont(effectFont);
            for (var passive : RunEconomy.Passive.values()) {
                String formatted = EconomyPanel.formatPassiveEffect(passive.effect, effectFont);
                String[] lines = formatted.split("\n");
                assertTrue(lines.length <= 3, () -> passive.title + " exceeds 3 lines: " + formatted);
                for (String line : lines) {
                    measure.setText(line);
                    double w = measure.getLayoutBounds().getWidth();
                    assertTrue(w <= 194, () -> passive.title + " line wider than 194px (" + w + "): " + line);
                }
            }
            var passives = EconomyPanel.passives(run, 3, "1-3 能力台", () -> {}, () -> {}, font);
            root.getChildren().setAll(passives);
            root.applyCss();
            root.layout();
            var passiveFrame = passives.getChildren().getFirst().getLayoutBounds();
            assertEquals(740, passiveFrame.getWidth());
            assertEquals(464, passiveFrame.getHeight());
            assertNoTruncation(passives);
            return null;
        });
    }

    @Test void codexLockedSelectionContrastAndDetailScrollStyleApplyCleanly() throws Exception {
        runFx(() -> {
            String font = pixelFont();
            var weapons = new WeaponState();
            var run = new RunEconomy(17, new PlayerVitals(weapons), weapons, n -> {});
            var back = new Button("返回");
            var codex = new CodexPanel(weapons, run, font, back, false, null);
            var root = new StackPane(codex);
            new Scene(root, 1280, 720);
            GameUi.theme(root);
            back.requestFocus();
            root.applyCss();
            root.layout();

            var entries = (ListView<?>) codex.lookup("#codex-entries");
            assertEquals(42, entries.getLayoutX());
            assertEquals(86, entries.getLayoutY());
            assertEquals(300, entries.getWidth());
            assertEquals(434, entries.getHeight());

            var selectedLocked = entries.lookupAll(".list-cell").stream()
                    .map(ListCell.class::cast)
                    .filter(c -> !c.isEmpty() && c.isSelected() && c.getStyleClass().contains("codex-locked"))
                    .findFirst().orElseThrow();
            assertEquals(Color.web("#D8C78A"), selectedLocked.getTextFill());

            var focusedList = new ListView<String>() {
                void setListFocused(boolean active) {
                    pseudoClassStateChanged(PseudoClass.getPseudoClass("focused"), active);
                }
            };
            focusedList.getStyleClass().add("codex-list");
            focusedList.getItems().addAll("????  ·  配件", "????  ·  能力");
            focusedList.setCellFactory(view -> new ListCell<>() {
                @Override protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    getStyleClass().remove("codex-locked");
                    setText(empty ? null : item);
                    if (!empty) getStyleClass().add("codex-locked");
                }
            });
            focusedList.getSelectionModel().selectFirst();
            focusedList.setPrefSize(300, 120);
            root.getChildren().setAll(focusedList);
            root.applyCss();
            root.layout();
            var cells = focusedList.lookupAll(".list-cell").stream()
                    .map(ListCell.class::cast).filter(c -> !c.isEmpty()).toList();
            var sel = cells.stream().filter(ListCell::isSelected).findFirst().orElseThrow();
            var unsel = cells.stream().filter(c -> !c.isSelected()).findFirst().orElseThrow();
            assertEquals(Color.web("#70859A"), unsel.getTextFill());
            assertEquals(Color.web("#D8C78A"), sel.getTextFill());
            focusedList.setListFocused(true);
            root.applyCss();
            root.layout();
            assertEquals(Color.web("#FFE080"), sel.getTextFill());

            root.getChildren().setAll(codex);
            root.applyCss();
            root.layout();
            var detailScroll = (ScrollPane) codex.lookup("#codex-details");
            assertTrue(detailScroll.getStyleClass().contains("codex-detail-scroll"));
            assertTrue(detailScroll.getBackground() == null || detailScroll.getBackground().getFills().isEmpty()
                    || Color.TRANSPARENT.equals(detailScroll.getBackground().getFills().getFirst().getFill()));
            return null;
        });
    }

    private static void assertNoTruncation(Parent parent) {
        for (Node node : parent.lookupAll("*")) {
            if (node instanceof Labeled labeled && labeled.isVisible()) {
                assertFalse(labeled.isTextTruncated(), () -> "Truncated label: " + labeled.getText());
            }
        }
    }

    private static String pixelFont() {
        var loaded = Font.loadFont(CodexEconomyUiTest.class.getResourceAsStream(
                "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf"), 12);
        return loaded == null ? "System" : loaded.getName();
    }

    private static void runFx(Callable<Void> action) throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) { }
        var task = new FutureTask<>(action);
        Platform.runLater(task);
        task.get(30, TimeUnit.SECONDS);
    }
}
