package com.chambyrinth;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import java.util.function.Consumer;

/** Developer-only inventory for trying every declared weapon modification. */
final class ModTestPanel extends VBox {
    private static final String PAPER = "#eef0de";
    private static final String MUTED = "#b7c8bc";
    private static final String BRASS = "#edce83";
    private final WeaponState weapons;
    private final String font;
    private final Consumer<WeaponState> changed;
    private final VBox slots = new VBox(6);
    private final VBox parts = new VBox(6);
    private final Label status;

    ModTestPanel(WeaponState weapons, String font, Runnable refresh, Button back, Button resume) {
        this.weapons = weapons;
        this.font = font;
        this.changed = ignored -> refresh.run();
        setSpacing(12);
        setPadding(new Insets(24));
        setPrefWidth(940);
        setMaxWidth(940);
        GameUi.panel(this);

        Label title = label("配件测试", 28, PAPER);
        status = label("免费安装，不受奖池和改枪券限制", 14, MUTED);
        HBox footer = new HBox(10, back, spacer(), resume);
        footer.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(title, status, slots, label("已实装配件", 20, BRASS), buildParts(), footer);
        refreshPanel();
    }

    private ScrollPane buildParts() {
        for (WeaponMod mod : WeaponMod.values()) {
            if (!mod.availableInDemo()) continue;
            Label name = label(mod.name + "  ·  " + mod.slot.name + "  ·  " + weaponLabel(mod), 16, PAPER);
            Label effect = label(mod.description, 13, MUTED);
            effect.setWrapText(true);
            VBox text = new VBox(3, name, effect);
            Button install = button("安装", () -> install(mod), false);
            install.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(text, Priority.ALWAYS);
            HBox row = new HBox(10, text, install);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(7, 8, 7, 8));
            row.setStyle("-fx-background-color: #243a34; -fx-border-color: #45594e;");
            install.setTooltip(new javafx.scene.control.Tooltip(mod.description));
            parts.getChildren().add(row);
        }
        ScrollPane scroll = new ScrollPane(parts);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(330);
        scroll.setMinViewportHeight(180);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background: #172626; -fx-background-color: transparent; -fx-border-color: #45594e;");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        return scroll;
    }

    private void refreshPanel() {
        slots.getChildren().clear();
        for (WeaponMod.Slot slot : WeaponMod.Slot.values()) {
            WeaponMod installed = weapons.installed(slot);
            String current = installed == null ? "空槽" : installed.name;
            Button remove = button("卸下", () -> {
                if (weapons.uninstall(slot)) {
                    changed.accept(weapons);
                    refreshPanel();
                }
            }, false);
            remove.setDisable(installed == null);
            HBox row = new HBox(10, label(slot.name + "槽", 16, MUTED), label(current, 17, PAPER), spacer(), remove);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(4, 8, 4, 8));
            row.setStyle("-fx-background-color: #243a34; -fx-border-color: #45594e;");
            slots.getChildren().add(row);
        }
        status.setText("当前武器  " + profileName(weapons.equipped()) + "    " + weapons.loadoutText());
    }

    private void install(WeaponMod mod) {
        WeaponMod previous = weapons.installed(mod.slot);
        if (previous == mod) return;
        if (weapons.installCompatible(mod)) {
            changed.accept(weapons);
            refreshPanel();
        }
    }

    private Button button(String text, Runnable action, boolean primary) {
        Button button = new Button(text);
        button.setFont(Font.font(font, 15));
        GameUi.button(button, primary);
        button.setOnAction(event -> action.run());
        return button;
    }

    private Label label(String text, int size, String color) {
        Label label = new Label(text);
        label.setFont(Font.font(font, size));
        label.setTextFill(Color.web(color));
        return label;
    }

    private static Region spacer() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    private static String profileName(WeaponState.Profile profile) {
        return profile == WeaponState.Profile.SHOTGUN ? "霰弹枪" : "手枪";
    }

    private static String weaponLabel(WeaponMod mod) {
        return mod.weaponLabel().isEmpty() ? "通用" : mod.weaponLabel();
    }
}
