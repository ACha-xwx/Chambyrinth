package com.chambyrinth;

import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Font;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class OverlayPanelTest {
    @Test void customWidthAndDualButtonRowLayoutStayEvenAndNonOverlapping() throws Exception {
        runFx(() -> {
            String font = pixelFont();
            var panel = new OverlayPanel("草坪通关", font, 520);
            assertEquals(400, panel.buttonWidth());
            assertEquals(194, panel.halfButtonWidth());

            panel.line("用时 04:12  ·  清房 12", 16, "#E2EEF8");
            int half = panel.halfButtonWidth();
            var copy = button("复制战报", font, half, 44);
            var export = button("导出战报", font, half, 44);
            var retry = button("重试", font, half, 46);
            var title = button("返回标题", font, half, 44);
            panel.buttonRow(List.of(copy, export));
            panel.buttonRow(List.of(retry, title));
            panel.finish();

            var root = new StackPane(panel);
            new Scene(root, 1280, 720);
            GameUi.theme(root);
            root.applyCss();
            root.layout();

            assertEquals(520, panel.getPrefWidth());
            assertEquals(0, ((int) panel.getPrefHeight()) % 2);
            assertEquals(0, ((int) copy.getLayoutX()) % 2);
            assertEquals(0, ((int) export.getLayoutX()) % 2);
            assertEquals(copy.getLayoutY(), export.getLayoutY());
            assertEquals(12, export.getLayoutX() - (copy.getLayoutX() + copy.getWidth()),
                    "Dual row buttons should keep a 12px gap without overlapping");
            assertEquals(copy.getLayoutX(), 520 - (export.getLayoutX() + export.getWidth()),
                    "Dual row should be horizontally centered");
            assertTrue(retry.getLayoutY() >= copy.getLayoutY() + copy.getHeight() + 10);
            assertEquals(0, ((int) title.getLayoutY()) % 2, "Mixed-height row stays on the 2px grid");

            // Calling mutators or finish(List) after finish() must be an idempotent no-op.
            var late = button("晚到按钮", font, half, 44);
            panel.button(late);
            panel.buttonRow(List.of(late));
            panel.finish(List.of(late));

            // Row-major child order guarantees GameUi.focusFirst picks the first button.
            var buttonsInOrder = panel.getChildren().stream().filter(PauseButton.class::isInstance).toList();
            assertEquals(List.of(copy, export, retry, title), buttonsInOrder);
            assertNoTruncation(panel);
            return null;
        });
    }

    @Test void directionalNavigationSupportsGridSingleRowAndDisabledSkipping() throws Exception {
        runFx(() -> {
            String font = pixelFont();
            var panel = new OverlayPanel("改件熔炉", font, 520);
            int half = panel.halfButtonWidth();
            var a = button("甲", font, half, 44);
            var b = button("乙", font, half, 44);
            var mid = button("中栏按钮", font, panel.buttonWidth(), 44);
            var c = button("丙", font, half, 44);
            var d = button("丁", font, half, 44);
            panel.buttonRow(List.of(a, b));
            panel.button(mid);
            panel.buttonRow(List.of(c, d));
            panel.finish();

            var root = new StackPane(panel);
            var scene = new Scene(root, 1280, 720);
            root.applyCss();
            root.layout();

            a.requestFocus();
            assertSame(a, scene.getFocusOwner());

            press(panel, KeyCode.RIGHT);
            assertSame(b, scene.getFocusOwner());
            press(panel, KeyCode.LEFT);
            assertSame(a, scene.getFocusOwner());
            press(panel, KeyCode.RIGHT);
            assertSame(b, scene.getFocusOwner());

            // Moving down from right column -> single middle row -> preserves right column on row 2.
            press(panel, KeyCode.DOWN);
            assertSame(mid, scene.getFocusOwner());
            press(panel, KeyCode.DOWN);
            assertSame(d, scene.getFocusOwner());

            // Disabling right column on row 2 falls back to left column on vertical navigation.
            d.setDisable(true);
            b.requestFocus();
            press(panel, KeyCode.DOWN);
            assertSame(mid, scene.getFocusOwner());
            press(panel, KeyCode.DOWN);
            assertSame(c, scene.getFocusOwner());

            // Disabled right sibling is skipped when pressing RIGHT on row 2.
            press(panel, KeyCode.RIGHT);
            assertSame(c, scene.getFocusOwner());

            // Wrapping from bottom row back to top row.
            press(panel, KeyCode.DOWN);
            assertSame(a, scene.getFocusOwner());

            // Entire disabled middle row is skipped vertically.
            mid.setDisable(true);
            press(panel, KeyCode.DOWN);
            assertSame(c, scene.getFocusOwner());
            press(panel, KeyCode.UP);
            assertSame(a, scene.getFocusOwner());

            // Legacy single-column finish(List) wraps up/down cleanly.
            var legacy = new OverlayPanel("传统单列", font);
            var l1 = button("一", font, legacy.buttonWidth(), 44);
            var l2 = button("二", font, legacy.buttonWidth(), 44);
            var l3 = button("三", font, legacy.buttonWidth(), 44);
            l2.setDisable(true);
            legacy.finish(List.of(l1, l2, l3));
            root.getChildren().setAll(legacy);
            root.applyCss();
            root.layout();
            l1.requestFocus();
            press(legacy, KeyCode.DOWN);
            assertSame(l3, scene.getFocusOwner());
            press(legacy, KeyCode.UP);
            assertSame(l1, scene.getFocusOwner());

            // Focus outside the panel buttons (curRow < 0) lands on first/last focusable button safely.
            var outside = new Button("外部控件");
            root.getChildren().setAll(outside, legacy);
            root.applyCss();
            root.layout();
            outside.requestFocus();
            press(legacy, KeyCode.DOWN);
            assertSame(l1, scene.getFocusOwner());
            outside.requestFocus();
            press(legacy, KeyCode.UP);
            assertSame(l3, scene.getFocusOwner());

            // All buttons disabled -> arrow keys do not crash or steal focus.
            l1.setDisable(true);
            l3.setDisable(true);
            outside.requestFocus();
            press(legacy, KeyCode.DOWN);
            press(legacy, KeyCode.RIGHT);
            assertSame(outside, scene.getFocusOwner());
            return null;
        });
    }

    @Test void richPartPreviewSwitchesOnFocusWithoutLayoutShiftOrTruncation() throws Exception {
        runFx(() -> {
            String font = pixelFont();
            var panel = new OverlayPanel("旧炉祭坛", font, 520);
            panel.line("献出 1 点最大生命，选择一件顶级改件。", 14, "#FF7B92");

            var shortBtn = button(WeaponMod.ELECTROMAGNETIC.name, font, panel.buttonWidth(), 44);
            var longBtn = button(WeaponMod.PRECISION.name, font, panel.buttonWidth(), 44);
            var denseBtn = button(WeaponMod.DENSE_FORMATION.name, font, panel.buttonWidth(), 44);

            var choices = new LinkedHashMap<PauseButton, WeaponMod>();
            choices.put(shortBtn, WeaponMod.ELECTROMAGNETIC);
            choices.put(longBtn, WeaponMod.PRECISION);
            choices.put(denseBtn, WeaponMod.DENSE_FORMATION);
            panel.partPreview(choices);
            panel.button(shortBtn);
            panel.button(longBtn);
            panel.button(denseBtn);
            panel.finish();

            var root = new StackPane(panel);
            new Scene(root, 1280, 720);
            GameUi.theme(root);
            root.applyCss();
            root.layout();

            var preview = panel.lookup("#overlay-part-preview");
            var name = (Label) panel.lookup("#overlay-part-name");
            var effect = (Label) panel.lookup("#overlay-part-effect");
            var badgeSlot = (StackPane) panel.lookup("#overlay-part-badge");
            assertNotNull(preview);
            assertEquals(WeaponMod.ELECTROMAGNETIC.name, name.getText());
            assertEquals(WeaponMod.ELECTROMAGNETIC.description, effect.getText());

            var initialBadge = (Canvas) badgeSlot.getChildren().getFirst();
            assertEquals(48, initialBadge.getWidth());
            assertEquals(48, initialBadge.getHeight());
            assertFalse(initialBadge.getGraphicsContext2D().isImageSmoothing(),
                    "partBadge must keep nearest-neighbor rendering");

            double initialPreviewHeight = preview.getLayoutBounds().getHeight();
            double initialBtnY = shortBtn.getLayoutY();
            double initialPanelHeight = panel.getPrefHeight();

            longBtn.requestFocus();
            root.applyCss();
            root.layout();
            assertEquals(WeaponMod.PRECISION.name, name.getText());
            assertEquals(WeaponMod.PRECISION.description, effect.getText());
            assertEquals(initialPreviewHeight, preview.getLayoutBounds().getHeight(), 0.01);
            assertEquals(initialBtnY, shortBtn.getLayoutY(), 0.01);
            assertEquals(initialPanelHeight, panel.getPrefHeight(), 0.01);
            assertNoTruncation(panel);

            denseBtn.requestFocus();
            root.applyCss();
            root.layout();
            assertEquals(WeaponMod.DENSE_FORMATION.name, name.getText());
            assertEquals(WeaponMod.DENSE_FORMATION.description, effect.getText());
            assertEquals(initialPreviewHeight, preview.getLayoutBounds().getHeight(), 0.01);
            assertEquals(initialBtnY, shortBtn.getLayoutY(), 0.01);
            assertNoTruncation(panel);

            // Detaching from Scene removes focusOwnerListener so later focus changes cannot mutate preview.
            root.getChildren().setAll(shortBtn);
            shortBtn.requestFocus();
            assertEquals(WeaponMod.DENSE_FORMATION.name, name.getText());

            // Sniper-specialized mod description must reflect the active weapon profile.
            var sniperPanel = new OverlayPanel("旧炉祭坛", font, 520);
            var swarmBtn = button(WeaponMod.SWARM_VOLLEY.name, font, sniperPanel.buttonWidth(), 44);
            var sniperChoices = new LinkedHashMap<PauseButton, WeaponMod>();
            sniperChoices.put(swarmBtn, WeaponMod.SWARM_VOLLEY);
            sniperPanel.partPreview(sniperChoices, mod -> mod.descriptionFor(WeaponState.Profile.SNIPER));
            sniperPanel.button(swarmBtn);
            sniperPanel.finish();
            root.getChildren().setAll(sniperPanel);
            root.applyCss();
            root.layout();
            var sniperEffect = (Label) sniperPanel.lookup("#overlay-part-effect");
            assertEquals(WeaponMod.SWARM_VOLLEY.descriptionFor(WeaponState.Profile.SNIPER), sniperEffect.getText());
            assertNotEquals(WeaponMod.SWARM_VOLLEY.description, sniperEffect.getText());
            assertNoTruncation(sniperPanel);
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

    private static PauseButton button(String text, String font, int width, int height) {
        return new PauseButton(text, font, PauseButton.Tier.STANDARD, width, height,
                PauseButton.Decoration.NONE, null, () -> {});
    }

    private static void press(Node target, KeyCode code) {
        Event.fireEvent(target, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }

    private static String pixelFont() {
        var loaded = Font.loadFont(OverlayPanelTest.class.getResourceAsStream(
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
