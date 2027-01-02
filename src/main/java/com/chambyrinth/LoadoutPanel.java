package com.chambyrinth;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.control.skin.ButtonSkin;
import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import java.util.function.Function;

final class LoadoutPanel extends PauseSubmenu {
    private static final String PAPER = "#E2EEF8", MUTED = "#8AA6C2", GOLD = "#FFE080";
    private static final int LEFT = 46, RIGHT = 356, RIGHT_WIDTH = 362;
    private final VBox cards = new VBox(12);
    private final VBox details = new VBox(6);
    private final Canvas icon = new Canvas(44, 24);
    private final Canvas dots = new Canvas(48, 16);
    private final Label weaponName;
    private final WeaponState weapons;
    private final boolean editable;
    private final Runnable onChanged;
    private final Function<WeaponState.Profile, Image> iconFor;
    private WeaponState.Profile gun;
    private SlotCard selected;
    private SlotCard displayed;

    LoadoutPanel(WeaponState weapons, String font, Button back) {
        this(weapons, font, back, null, true, () -> {}, new PixelArt()::weaponIcon);
    }

    LoadoutPanel(WeaponState weapons, String font, Button back, Image weaponIcon) {
        this(weapons, font, back, weaponIcon, null);
    }

    LoadoutPanel(WeaponState weapons, String font, Button back, Image weaponIcon, Button codex) {
        this(weapons, font, back, codex, true, () -> {},
                profile -> profile == weapons.equipped() ? weaponIcon : new PixelArt().weaponIcon(profile));
    }

    LoadoutPanel(WeaponState weapons, String font, Button back, Button codex, boolean editable,
                 Runnable onChanged, Function<WeaponState.Profile, Image> iconFor) {
        super(760, 468, 100, "已安装配件", font);
        GameUi.theme(this);
        this.weapons = weapons;
        this.editable = editable;
        this.onChanged = onChanged;
        this.iconFor = iconFor;
        gun = weapons.equipped();
        setId("pause-sub-loadout");
        recess(LEFT, 60, 672, 40);
        icon.setMouseTransparent(true);
        icon.getGraphicsContext2D().setImageSmoothing(false);
        place(icon, 58, 68, 44, 24);
        weaponName = label("", 18, GOLD);
        weaponName.setId("loadout-weapon");
        weaponName.setAlignment(Pos.CENTER_LEFT);
        place(weaponName, 110, 60, 244, 40);
        place(dots, 654, 72, 48, 16);
        verticalRule(334, 118, 382);
        recess(RIGHT, 118, RIGHT_WIDTH, 264);
        place(cards, LEFT, 118, 274, 264);
        details.setPadding(new Insets(10, 12, 10, 12));
        place(details, RIGHT, 118, RIGHT_WIDTH, 264);
        rule(LEFT, 394, 672);
        if (weapons.canSwitchWeapon()) {
            place(action("◀", "prev", () -> cycle(-1)), 494, 66, 54, 28);
            place(action("▶", "next", () -> cycle(1)), 558, 66, 54, 28);
            addEventFilter(KeyEvent.KEY_PRESSED, event -> {
                if (event.getCode() == KeyCode.LEFT || event.getCode() == KeyCode.RIGHT) {
                    cycle(event.getCode() == KeyCode.LEFT ? -1 : 1);
                    event.consume();
                }
            });
        }
        rebuild(null);
        guide(weapons.canSwitchWeapon() ? "↑ ↓ 槽位   ← → 换枪查看" : "↑ ↓ 切换槽位", LEFT, 418, 250);
        if (codex != null) place(codex, 312, 406, 194, 40);
        place(back, 524, 406, 194, 40);
        focusArrows();
    }

    private Button action(String text, String id, Runnable run) {
        var button = new Button(text);
        button.setId("loadout-" + id);
        button.getStyleClass().addAll("game-action", "loadout-action");
        button.setFont(Font.font(font, 13));
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setOnAction(event -> run.run());
        return button;
    }

    private void cycle(int direction) {
        var guns = WeaponState.WEAPONS.stream().filter(weapons::unlocked).toList();
        gun = guns.get(Math.floorMod(guns.indexOf(gun) + direction, guns.size()));
        GameSound.MENU.play();
        rebuild(displayed == null ? null : displayed.slot);
    }

    private boolean compatible(WeaponMod mod, WeaponMod.Slot slot) {
        return mod.slot == slot && mod.supports(gun);
    }

    private void rebuild(WeaponMod.Slot preferred) {
        weaponName.setText(gun.displayName);
        paintWeaponIcon(iconFor.apply(gun));
        var brush = dots.getGraphicsContext2D();
        brush.clearRect(0, 0, 48, 16);
        PauseButton.drawSlots(brush, weapons, gun, 8, 8);
        selected = displayed = null;
        cards.getChildren().clear();
        details.getChildren().clear();
        SlotCard first = null;
        for (var slot : WeaponMod.Slot.values()) {
            var card = new SlotCard(slot, weapons.installed(gun, slot));
            cards.getChildren().add(card);
            if (!card.isDisabled() && (first == null || slot == preferred)) first = card;
        }
        if (first != null) {
            inspect(first);
            if (getScene() != null) first.requestFocus();
        } else {
            if (getScene() != null && weapons.canSwitchWeapon()) lookup("#loadout-next").requestFocus();
            details.setAlignment(Pos.CENTER);
            details.getChildren().addAll(partBadge(null, 56), label("尚未安装配件", 20, PAPER),
                    label("可在工坊改枪机安装", 15, MUTED));
            lockCaption();
        }
    }

    private void lockCaption() {
        if (!editable) details.getChildren().add(label("战斗中无法调整配件，清房后可换装", 14, GOLD));
    }

    private void inspect(SlotCard card) {
        if (selected != null && selected != card) GameSound.MENU.play();
        selected = card;
        preview(card);
    }

    private void edit(SlotCard card, WeaponMod replacement) {
        if (!editable || displayed != card) return;
        boolean changed = replacement == null ? weapons.uninstall(gun, card.slot)
                : weapons.reserveCount(replacement) > 0 && weapons.install(gun, replacement);
        if (!changed) return;
        (replacement == null ? GameSound.INTERACT : GameSound.MOD_INSTALLED).play();
        onChanged.run();
        rebuild(card.slot);
    }

    private void preview(SlotCard card) {
        if (displayed == card) return;
        SlotCard previous = displayed;
        displayed = card;
        if (previous != null) previous.paint();
        card.paint();
        details.setAlignment(Pos.TOP_LEFT);
        details.getChildren().clear();
        var part = weapons.installed(gun, card.slot);
        if (part != null) {
            var remove = action("卸下", "remove", () -> edit(card, null));
            remove.getStyleClass().add("loadout-action-remove");
            remove.setDisable(!editable);
            var tags = new HBox(5,
                    chip(part.quality.label, qualityColor(part.quality)),
                    chip(part.theme.name, part.theme.color),
                    chip(part.slot.name + "槽", "#CFE2F0", "#52739B"),
                    chip(part.supports(gun) ? "已生效" : "休眠中", part.supports(gun) ? "#7DE89A" : "#FF9E80"));
            var title = new VBox(3, label(part.name, 17, PAPER), tags);
            title.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(title, Priority.ALWAYS);
            var head = new HBox(10, partBadge(part, 44), title, remove);
            head.setAlignment(Pos.CENTER_LEFT);
            var effect = label(part.descriptionFor(gun), 14, PAPER);
            effect.setId("loadout-effect");
            effect.setWrapText(true);
            effect.setMinHeight(Label.USE_PREF_SIZE);
            details.getChildren().addAll(head, effect);
        }
        lockCaption();
        var stock = new VBox(5);
        var scroll = new ScrollPane(stock);
        var reserveHint = label("选中背包配件查看效果", 12, MUTED);
        reserveHint.setId("loadout-reserve-hint");
        reserveHint.setWrapText(true);
        reserveHint.setMaxWidth(Double.MAX_VALUE);
        reserveHint.setPadding(new Insets(4, 8, 4, 8));
        reserveHint.setStyle("-fx-background-color: #09131E; -fx-border-color: #243A54; -fx-border-width: 2;"
                + " -fx-effect: dropshadow(one-pass-box, #050a14, 0, 1, 1, 1);");
        var reserveRows = new java.util.LinkedHashMap<Button, Runnable>();
        for (var mod : weapons.reserveMods().stream().sorted().toList()) {
            if (!compatible(mod, card.slot)) continue;
            int count = weapons.reserveCount(mod);
            var name = label(mod.name + (count > 1 ? " ×" + count : ""), 14, PAPER);
            name.setMinWidth(0);
            name.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(name, Priority.ALWAYS);
            var qTag = chip(mod.quality.label, qualityColor(mod.quality));
            qTag.setMinWidth(Region.USE_PREF_SIZE);
            var tTag = chip(mod.theme.name, mod.theme.color);
            tTag.setMinWidth(Region.USE_PREF_SIZE);
            var install = action(part == null ? "安装" : mod == part ? "已装备" : "替换", "install-" + mod.name(), () -> edit(card, mod));
            install.setDisable(!editable || mod == part);
            install.setAccessibleHelp(mod.descriptionFor(gun));
            install.setTooltip(GameUi.tooltip(mod.name + "（" + mod.theme.name + " " + mod.quality.label + "）\n"
                    + mod.descriptionFor(gun), font));
            var row = new HBox(5, partBadge(mod, 36), name, qTag, tTag, install);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(3, 6, 3, 5));
            styleReserveRow(row, false);
            Runnable syncPreview = () -> {
                boolean active = row.isHover() || install.isFocused() || install.isHover()
                        || (install.getScene() != null && install.getScene().getFocusOwner() == install);
                styleReserveRow(row, active);
                if (active) {
                    reserveHint.setTextFill(Color.web("#CFE8F8"));
                    reserveHint.setText(mod.name + "：" + mod.descriptionFor(gun));
                }
            };
            reserveRows.put(install, syncPreview);
            row.hoverProperty().addListener((o, a, b) -> syncPreview.run());
            install.hoverProperty().addListener((o, a, b) -> syncPreview.run());
            install.focusedProperty().addListener((observable, before, focused) -> {
                if (focused) revealRow(scroll, row);
                syncPreview.run();
            });
            stock.getChildren().add(row);
        }
        if (!reserveRows.isEmpty()) {
            javafx.beans.value.ChangeListener<javafx.scene.Node> ownerSync = (o, oldOwner, newOwner) ->
                    reserveRows.values().forEach(Runnable::run);
            scroll.sceneProperty().addListener((o, oldScene, newScene) -> {
                if (oldScene != null) oldScene.focusOwnerProperty().removeListener(ownerSync);
                if (newScene != null) {
                    newScene.focusOwnerProperty().addListener(ownerSync);
                    ownerSync.changed(null, null, newScene.getFocusOwner());
                }
            });
        }
        if (!stock.getChildren().isEmpty()) {
            scroll.setFocusTraversable(false);
            scroll.setFitToWidth(true);
            scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            scroll.getStyleClass().add("codex-detail-scroll");
            VBox.setVgrow(scroll, Priority.ALWAYS);
            var headerLabel = label("背包 " + card.slot.name + "槽（" + stock.getChildren().size() + "）", 13, GOLD);
            VBox.setMargin(headerLabel, new Insets(6, 0, 0, 0));
            VBox.setMargin(reserveHint, new Insets(4, 0, 0, 0));
            details.getChildren().addAll(headerLabel, scroll, reserveHint);
        }
    }

    private void paintWeaponIcon(Image image) {
        var brush = icon.getGraphicsContext2D();
        brush.setImageSmoothing(false);
        brush.clearRect(0, 0, 44, 24);
        if (image == null) return;
        int iw = (int) Math.round(image.getWidth()), ih = (int) Math.round(image.getHeight());
        if (iw <= 0 || ih <= 0) return;
        int minX = 0, minY = 0, maxX = iw - 1, maxY = ih - 1;
        PixelReader reader = image.getPixelReader();
        if (reader != null) {
            minX = iw; minY = ih; maxX = -1; maxY = -1;
            for (int y = 0; y < ih; y++) for (int x = 0; x < iw; x++) {
                if ((reader.getArgb(x, y) >>> 24) > 0) {
                    if (x < minX) minX = x;
                    if (y < minY) minY = y;
                    if (x > maxX) maxX = x;
                    if (y > maxY) maxY = y;
                }
            }
            if (maxX < minX) return;
        }
        int sw = maxX - minX + 1, sh = maxY - minY + 1;
        int dw, dh;
        if (sw > 42 || sh > 22) {
            double down = Math.min(42.0 / sw, 22.0 / sh);
            dw = Math.max(1, (int) Math.round(sw * down));
            dh = Math.max(1, (int) Math.round(sh * down));
        } else {
            int scale = Math.max(1, Math.min(2, Math.min(42 / sw, 22 / sh)));
            dw = sw * scale;
            dh = sh * scale;
        }
        brush.drawImage(image, minX, minY, sw, sh, (44 - dw) / 2, (24 - dh) / 2, dw, dh);
    }

    private static void styleReserveRow(HBox row, boolean active) {
        row.setStyle("-fx-background-color: " + (active ? "#132838" : "#0B1722") + ";"
                + " -fx-border-color: " + (active ? "#58E6FF" : "#22374E") + "; -fx-border-width: 2;");
    }

    private static String qualityColor(WeaponMod.Quality quality) {
        return switch (quality) {
            case TOP -> "#FFE080";
            case RARE -> "#58E6FF";
            case COMMON -> "#ADC5DA";
            case FLAWED -> "#FF869C";
        };
    }

    private static void revealRow(ScrollPane scroll, HBox row) {
        double height = scroll.getViewportBounds().getHeight();
        double overflow = scroll.getContent().getLayoutBounds().getHeight() - height;
        if (overflow <= 0 || height <= 0) return;
        double top = scroll.getVvalue() * overflow;
        var bounds = row.getBoundsInParent();
        if (bounds.getMinY() < top) scroll.setVvalue(bounds.getMinY() / overflow);
        else if (bounds.getMaxY() > top + height) scroll.setVvalue((bounds.getMaxY() - height) / overflow);
    }

    private Label chip(String text, String color) {
        return chip(text, color, color);
    }

    private Label chip(String text, String textColor, String borderColor) {
        var label = label(text, 12, textColor);
        label.setPadding(new Insets(1, 6, 1, 6));
        label.setStyle("-fx-background-color: #111D29; -fx-border-width: 2; -fx-border-color: " + borderColor + ";");
        return label;
    }

    private final class SlotCard extends Button {
        private final Canvas art = new Canvas(274, 80);
        private final boolean empty;
        private final WeaponMod.Slot slot;

        SlotCard(WeaponMod.Slot slot, WeaponMod part) {
            this.slot = slot;
            setMinSize(274, 80);
            setMaxSize(274, 80);
            empty = part == null;
            setId("loadout-" + slot.name());
            setAccessibleText(slot.name + "  " + (empty ? "空槽" : part.name));
            setAlignment(Pos.CENTER_LEFT);
            setStyle("-fx-background-color: transparent; -fx-border-width: 0; -fx-opacity: 1;"
                    + " -fx-focus-color: transparent; -fx-faint-focus-color: transparent; -fx-padding: 0 24 0 14;");
            if (!empty) setAccessibleHelp(part.detailsFor(gun) + (part.supports(gun) ? "，已生效" : "，休眠中"));
            var title = new VBox(4, label(slot.name + "槽", 14, MUTED),
                    label(empty ? "空槽" : part.name, 18, empty ? MUTED : PAPER));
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
            setDisable(empty && weapons.reserveMods().stream().noneMatch(mod -> compatible(mod, slot)));
            if (!isDisabled()) {
                setOnAction(event -> inspect(this));
                addEventHandler(MouseEvent.MOUSE_ENTERED, event -> {
                    requestFocus();
                    preview(this);
                });
                focusedProperty().addListener((observable, wasFocused, focused) -> {
                    if (focused) {
                        if (!isHover()) selected = this;
                        preview(this);
                    }
                    paint();
                });
            }
            paint();
        }

        private void paint() {
            boolean highlighted = displayed == this;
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
