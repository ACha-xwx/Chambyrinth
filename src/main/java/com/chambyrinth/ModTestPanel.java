package com.chambyrinth;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import java.util.EnumMap;

import static com.chambyrinth.PauseButton.Decoration.NONE;
import static com.chambyrinth.PauseButton.Tier.INSTALL;
import static com.chambyrinth.PauseButton.Tier.STANDARD;

/** Developer-only inventory for trying every declared weapon modification. */
final class ModTestPanel extends PauseSubmenu {
    private static final int CONTENT_X = 46, CONTENT_WIDTH = 828;
    private static final int CARD_WIDTH = 268, CARD_HEIGHT = 64, ROW_HEIGHT = 84;
    private static final String PAPER = "#E2EEF8", MUTED = "#A6BDD4", GOLD = "#FFE080";

    private final WeaponState weapons;
    private final Runnable changed;
    private final Cursor hand;
    private final HBox slots = new HBox(12);
    private final VBox parts = new VBox(6);
    private final EnumMap<WeaponMod,Label> descriptions = new EnumMap<>(WeaponMod.class);
    private final EnumMap<WeaponMod,PauseButton> installers = new EnumMap<>(WeaponMod.class);
    private final Label status;

    ModTestPanel(WeaponState weapons, String font, Runnable refresh, Button back, Button resume, Cursor hand) {
        super(920, 608, 100, "配件测试", font);
        this.weapons = weapons;
        this.changed = refresh;
        this.hand = hand;
        setId("pause-sub-modtest");

        recess(CONTENT_X, 58, CONTENT_WIDTH, 32);
        status = label("", 14, "#BAD2E7");
        status.setAlignment(Pos.CENTER);
        place(status, CONTENT_X + 16, 58, CONTENT_WIDTH - 32, 32);
        place(slots, CONTENT_X, 106, CONTENT_WIDTH, CARD_HEIGHT);
        section("配件库", CONTENT_X, 180, CONTENT_WIDTH, GOLD);

        place(buildParts(), CONTENT_X, 210, CONTENT_WIDTH, 304);
        place(back, CONTENT_X, 540, 182, 40);
        place(resume, 708, 540, 166, 40);

        refreshPanel();
        focusArrows();
    }

    private ScrollPane buildParts() {
        for (WeaponMod mod : WeaponMod.values()) {
            if (!mod.availableInDemo()) continue;
            var name = label(mod.name, 16, PAPER);
            var effect = label("", 13, MUTED);
            descriptions.put(mod, effect);
            effect.setWrapText(true);
            var text = new VBox(3, name, effect);
            text.setMinWidth(0);
            HBox.setHgrow(text, Priority.ALWAYS);

            boolean locked = weapons.compatibleProfile(mod) == null;
            var install = action(locked ? "武器未获得" : "安装", locked ? 110 : 80, 34, INSTALL, () -> install(mod));
            install.setDisable(locked);
            install.setAccessibleText(install.getText() + " " + mod.name);
            installers.put(mod, install);
            var row = new HBox(12, partBadge(mod, 44), text, install);
            row.setPadding(new Insets(6, 12, 6, 10));
            row.setAlignment(Pos.CENTER_LEFT);
            parts.getChildren().add(card(row, install, ROW_HEIGHT, false));
        }
        parts.setPadding(new Insets(8, 4, 8, 8));
        var scroll = new ScrollPane(parts);
        scroll.getStyleClass().add("pause-mod-library");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setFocusTraversable(false);
        GameUi.theme(this);
        return scroll;
    }

    private void refreshPanel() {
        descriptions.forEach((part, label) -> {
            var target = weapons.compatibleProfile(part);
            label.setText(part.detailsFor(target));
            var install = installers.get(part);
            install.setAccessibleHelp(label.getText());
            install.setDisable(target == null || weapons.installed(target, part.slot) == part);
        });
        int index = 0;
        for (WeaponMod.Slot slot : WeaponMod.Slot.values()) {
            WeaponMod mod = weapons.installed(slot);
            var titles = new VBox(2, label(slot.name + "槽", 12, MUTED),
                    label(mod == null ? "空槽" : mod.name, 15, mod == null ? "#8196AD" : PAPER));
            titles.setMinWidth(titles.prefWidth(-1));
            HBox.setHgrow(titles, Priority.ALWAYS);

            var remove = action("卸下", 64, 32, STANDARD, () -> {
                if (weapons.uninstall(slot)) {
                    changed.run();
                    refreshPanel();
                    GameUi.focusFirst(this);
                }
            });
            if (mod != null) {
                remove.setAccessibleText("卸下 " + mod.name);
                remove.setAccessibleHelp(mod.detailsFor(weapons.equipped()));
            }
            remove.setDisable(mod == null);
            var row = new HBox(8, partBadge(mod, 44), titles, remove);
            row.setPadding(new Insets(6, 10, 6, 10));
            row.setAlignment(Pos.CENTER_LEFT);
            var card = card(row, remove, CARD_HEIGHT, mod == null);
            card.setMinWidth(CARD_WIDTH);
            card.setPrefWidth(CARD_WIDTH);
            card.setMaxWidth(CARD_WIDTH);
            if (index == slots.getChildren().size()) slots.getChildren().add(card);
            else slots.getChildren().set(index, card);
            index++;
        }
        status.setText("当前武器  " + weapons.equipped().displayName + "    ·    免费安装，立即生效");
    }

    private void install(WeaponMod mod) {
        var target = weapons.compatibleProfile(mod);
        if (target!=null && weapons.installed(target,mod.slot) != mod && weapons.receive(mod)) {
            changed.run();
            refreshPanel();
        }
    }

    private PauseButton action(String text, int width, int height, PauseButton.Tier tier, Runnable action) {
        var button = new PauseButton(text, font, tier, width, height, NONE, weapons, action);
        button.setFont(Font.font(font, 14));
        button.setCursor(hand);
        return button;
    }

    private static StackPane card(HBox content, Button button, int height, boolean empty) {
        var art = new Canvas(0, height);
        art.setManaged(false);
        art.setMouseTransparent(true);
        art.getGraphicsContext2D().setImageSmoothing(false);
        var card = new StackPane(art, content);
        card.setMinHeight(height);
        card.setPrefHeight(height);
        card.setMaxHeight(height);
        Runnable paint = () -> {
            int width = (int) card.getWidth() & ~1;
            if (width < 16) return;
            art.setWidth(width);
            var g = art.getGraphicsContext2D();
            g.clearRect(0, 0, width, height);
            boolean focused = button.isFocused();
            String rim = focused ? GOLD : empty ? "#24354A" : "#365277";
            String face = focused ? "#162B3F" : empty ? "#0D1722" : "#101E2C";
            WorkshopFramePainter.fillOctagon(g, 0, 0, width, height, 6, Color.web("#050A14"));
            WorkshopFramePainter.fillOctagon(g, 2, 2, width - 2, height - 2, 4, Color.web(rim));
            WorkshopFramePainter.fillOctagon(g, 4, 4, width - 4, height - 4, 2, Color.web(face));
        };
        card.widthProperty().addListener(observable -> paint.run());
        button.focusedProperty().addListener(observable -> paint.run());
        return card;
    }
}
