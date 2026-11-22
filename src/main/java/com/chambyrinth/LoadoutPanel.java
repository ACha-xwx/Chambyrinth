package com.chambyrinth;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

final class LoadoutPanel extends VBox {
    private static final String GOLD = "#edce83", PAPER = "#e9ebd7", MUTED = "#a9baad";
    private final String font;
    private final VBox details = new VBox(12);
    private final WeaponState.Profile gun;
    private Button selected;

    LoadoutPanel(WeaponState weapons, String font, Button back) {
        super(16);
        this.font = font;
        this.gun = weapons.equipped();
        setPrefWidth(700);
        setPadding(new Insets(24));
        setStyle("-fx-background-color: #172626; -fx-border-color: #a28755, #46564a;"
                + "-fx-border-insets: 0,4; -fx-border-width: 3,1;");
        String gunName = gun == WeaponState.Profile.SHOTGUN ? "霰弹枪" : "手枪";
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox header = new HBox(12, label("已安装配件", 26, GOLD), gap, label("当前持枪  " + gunName, 15, MUTED));
        header.setAlignment(Pos.CENTER_LEFT);

        VBox slots = new VBox(6);
        slots.setPrefWidth(235);
        details.setPrefWidth(365);
        details.setPadding(new Insets(8, 0, 8, 18));
        details.setStyle("-fx-border-color: #526558; -fx-border-width: 0 0 0 2;");
        details.setAlignment(Pos.CENTER_LEFT);
        for (var slot : WeaponMod.Slot.values()) {
            var part = weapons.installed(slot);
            Button row = slotRow(slot, part);
            slots.getChildren().add(row);
            if (part != null && selected == null) inspect(row, part);
        }
        if (selected == null) {
            details.getChildren().addAll(label("尚未安装配件", 21, PAPER),
                    label("在改枪机获得配件后即可安装。", 15, MUTED));
        }
        HBox body = new HBox(16, slots, details);
        HBox footer = new HBox(back);
        footer.setAlignment(Pos.CENTER_RIGHT);
        getChildren().addAll(header, body, footer);
    }

    private Button slotRow(WeaponMod.Slot slot, WeaponMod part) {
        var row = new Button();
        row.setId("loadout-" + slot.name());
        row.setPrefSize(235, 64);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setStyle(rowStyle(false));
        var titles = new VBox(2, label(slot.name, 12, MUTED),
                label(part == null ? "空槽" : part.name, 18, part == null ? MUTED : PAPER));
        HBox content = new HBox(10);
        content.setAlignment(Pos.CENTER_LEFT);
        if (part != null) {
            content.getChildren().add(icon(part, 40));
            row.setOnMouseEntered(event -> inspect(row, part));
            row.setOnAction(event -> inspect(row, part));
            row.focusedProperty().addListener((o, old, focus) -> { if (focus) inspect(row, part); });
        } else {
            row.setDisable(true);
        }
        content.getChildren().add(titles);
        row.setGraphic(content);
        row.setAccessibleText(slot.name + "  " + (part == null ? "空槽" : part.name));
        return row;
    }

    private void inspect(Button row, WeaponMod part) {
        if (selected == row) return;
        if (selected != null) selected.setStyle(rowStyle(false));
        selected = row;
        row.setStyle(rowStyle(true));
        var title = label(part.name, 24, PAPER);
        var kind = label(part.theme.name + "  ·  " + part.quality.label + "  ·  " + part.slot.name, 14, part.theme.color);
        var head = new HBox(12, icon(part, 48), new VBox(3, title, kind));
        head.setAlignment(Pos.CENTER_LEFT);
        var effect = label(part.description, 17, PAPER);
        effect.setWrapText(true);
        effect.setId("loadout-effect");
        var compatible = part.weaponLabel().isEmpty() ? "手枪与霰弹枪通用" : part.weaponLabel();
        var state = label(compatible + "  ·  " + (part.supports(gun) ? "已生效" : "休眠中"), 14,
                part.supports(gun) ? "#91e7cc" : GOLD);
        details.getChildren().setAll(head, effect, state);
    }

    private static String rowStyle(boolean selected) {
        return "-fx-background-radius: 0; -fx-background-color: " + (selected ? "#344b43" : "#233630")
                + "; -fx-border-color: " + (selected ? GOLD : "#45594e") + "; -fx-border-width: 0 0 0 3;"
                + "-fx-padding: 4 12; -fx-opacity: 1;";
    }

    private Label label(String text, int size, String color) {
        var label = new Label(text);
        label.setFont(Font.font(font, size));
        label.setTextFill(Color.web(color));
        return label;
    }

    private static ImageView icon(WeaponMod part, int size) {
        var view = new ImageView(ModArt.icon(part));
        view.setFitWidth(size);
        view.setFitHeight(size);
        view.setSmooth(false);
        return view;
    }
}
