package com.chambyrinth;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.skin.ButtonSkin;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

final class LoadoutPanel extends PauseSubmenu {
    private static final String PAPER = "#E2EEF8", MUTED = "#8AA6C2", GOLD = "#FFE080";
    private static final int LEFT = 46, RIGHT = 356, RIGHT_WIDTH = 362;
    private final VBox details = new VBox(10);
    private final WeaponState.Profile gun;
    private SlotCard selected;

    LoadoutPanel(WeaponState weapons, String font, Button back) {
        this(weapons, font, back, new PixelArt().weaponIcon(weapons.equipped()));
    }

    LoadoutPanel(WeaponState weapons, String font, Button back, Image weaponIcon) {
        super(760, 468, 100, "已安装配件", font);
        gun = weapons.equipped();
        setId("pause-sub-loadout");

        recess(LEFT, 60, 672, 40);
        var icon = new ImageView(weaponIcon);
        icon.setPreserveRatio(true);
        icon.setFitWidth(30);
        icon.setFitHeight(22);
        icon.setSmooth(false);
        place(icon, 62, 70, 30, 22);
        place(label("当前持枪", 13, MUTED), 102, 60, 62, 40);
        place(label(gun.displayName, 16, GOLD), 166, 60, 250, 40);

        int used = 0;
        for (var slot : WeaponMod.Slot.values()) {
            if (weapons.installed(slot) != null) used++;
        }
        place(label("已装配  " + used + " / 3 槽", 13, "#BAD2E7"), 526, 60, 124, 40);
        PauseButton.drawSlots(g, weapons, 662, 80);

        verticalRule(334, 118, 382);
        recess(RIGHT, 118, RIGHT_WIDTH, 264);
        details.setPadding(new Insets(16, 18, 16, 18));
        place(details, RIGHT, 118, RIGHT_WIDTH, 264);
        int y = 118;
        for (var slot : WeaponMod.Slot.values()) {
            WeaponMod part = weapons.installed(slot);
            var card = new SlotCard(slot, part);
            place(card, LEFT, y, 274, 80);
            if (selected == null && part != null) inspect(card, part);
            y += 92;
        }
        if (selected == null) {
            details.setAlignment(Pos.CENTER);
            details.getChildren().addAll(partBadge(null, 56), label("尚未安装配件", 20, PAPER),
                    label("在改枪机获得配件后即可安装。", 14, MUTED));
        }
        guide("↑↓ 切换槽位  ·  ESC 返回暂停", LEFT, 418, 360);
        place(back, 524, 406, 194, 40);
        focusArrows();
    }

    private void inspect(SlotCard card, WeaponMod part) {
        if (selected == card) return;
        SlotCard previous = selected;
        selected = card;
        if (previous != null) previous.paint();
        card.paint();

        var theme = chip(part.theme.name, part.theme.color);
        var quality = chip(part.quality.label, GOLD);
        var slot = chip(part.slot.name + "槽", "#9CBCD9");
        var head = new HBox(14, partBadge(part, 56),
                new VBox(6, label(part.name, 22, "#FFF8E0"), new HBox(8, theme, quality, slot)));
        head.setAlignment(Pos.CENTER_LEFT);

        var line = new Canvas(326, 2);
        line.getGraphicsContext2D().setImageSmoothing(false);
        PauseFramePainter.drawRule(line.getGraphicsContext2D(), 0, 0, 326);
        VBox.setMargin(line, new Insets(6, 0, 0, 0));
        var effect = label(part.descriptionFor(gun), 16, PAPER);
        effect.setId("loadout-effect");
        effect.setWrapText(true);
        effect.setLineSpacing(3);
        effect.setMinHeight(Label.USE_PREF_SIZE);

        boolean active = part.supports(gun);
        String weapon = part.weaponLabel().isEmpty() ? "通用配件" : part.weaponLabel();
        var state = label("✦ " + weapon + "  ·  " + (active ? "已生效" : "休眠中"), 14, active ? "#B0F8E0" : GOLD);
        state.setPadding(new Insets(2, 10, 2, 10));
        state.setMaxWidth(Double.MAX_VALUE);
        state.setStyle("-fx-background-color: " + (active ? "#102E28" : "#2A2114")
                + "; -fx-border-width: 2; -fx-border-color: " + (active ? "#4ABA9A" : "#D6A03E") + ";");
        var gap = new javafx.scene.layout.Region();
        VBox.setVgrow(gap, Priority.ALWAYS);
        details.getChildren().setAll(head, line, effect, gap, state);
    }

    private Label chip(String text, String color) {
        var label = label(text, 12, color);
        label.setPadding(new Insets(0, 4, 0, 4));
        label.setStyle("-fx-background-color: #111D29; -fx-border-width: 2; -fx-border-color: " + color + ";");
        return label;
    }

    private final class SlotCard extends Button {
        private final Canvas art = new Canvas(274, 80);
        private final boolean empty;

        SlotCard(WeaponMod.Slot slot, WeaponMod part) {
            empty = part == null;
            setId("loadout-" + slot.name());
            setAccessibleText(slot.name + "  " + (empty ? "空槽" : part.name));
            setAlignment(Pos.CENTER_LEFT);
            setStyle("-fx-background-color: transparent; -fx-border-width: 0; -fx-opacity: 1;"
                    + " -fx-focus-color: transparent; -fx-faint-focus-color: transparent; -fx-padding: 0 24 0 14;");
            var title = new VBox(1, label(slot.name + "槽", 12, MUTED),
                    label(empty ? "空槽" : part.name, 18, empty ? MUTED : PAPER),
                    label(empty ? "未安装配件" : part.theme.name + "  ·  " + part.quality.label, 12,
                            empty ? "#8196AD" : part.theme.color));
            title.setAlignment(Pos.CENTER_LEFT);
            var row = new HBox(10, partBadge(part, 44), title);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setMouseTransparent(true);
            setGraphic(row);
            art.setManaged(false);
            art.setMouseTransparent(true);
            art.getGraphicsContext2D().setImageSmoothing(false);
            setSkin(new ButtonSkin(this) {
                @Override protected void updateChildren() {
                    super.updateChildren();
                    getChildren().addFirst(art);
                }
            });
            setDisable(empty);
            if (!empty) {
                setOnAction(event -> inspect(this, part));
                addEventHandler(MouseEvent.MOUSE_ENTERED, event -> {
                    requestFocus();
                    inspect(this, part);
                });
                focusedProperty().addListener((observable, wasFocused, focused) -> {
                    if (focused) inspect(this, part);
                    paint();
                });
            }
            paint();
        }

        private void paint() {
            boolean highlighted = selected == this;
            var brush = art.getGraphicsContext2D();
            brush.clearRect(0, 0, 274, 80);
            WorkshopFramePainter.fillOctagon(brush, 0, 0, 274, 80, 6, Color.web("#050A14"));
            WorkshopFramePainter.fillOctagon(brush, 2, 2, 272, 78, 4,
                    Color.web(highlighted ? GOLD : empty ? "#263C55" : "#365280"));
            WorkshopFramePainter.fillOctagon(brush, 4, 4, 270, 76, 2,
                    Color.web(highlighted ? "#172C41" : empty ? "#0D1823" : "#112131"));
            if (highlighted) {
                brush.setFill(Color.web("#D6A03E"));
                brush.fillRect(8, 4, 258, 2);
            }
            if (isFocused()) PauseButton.drawCursor(brush, 252, 32, Color.web(GOLD), Color.web("#D6A03E"));
        }
    }
}
