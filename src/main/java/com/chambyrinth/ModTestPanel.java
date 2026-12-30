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
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

import static com.chambyrinth.PauseButton.Decoration.NONE;
import static com.chambyrinth.PauseButton.Tier.INSTALL;
import static com.chambyrinth.PauseButton.Tier.STANDARD;

/** Developer-only inventory for trying every declared weapon modification. */
final class ModTestPanel extends PauseSubmenu {
    private static final int CONTENT_X = 46, CONTENT_WIDTH = 828;
    private static final int CARD_WIDTH = 268, CARD_HEIGHT = 64, ROW_HEIGHT = 70;
    private static final String PAPER = "#E2EEF8", MUTED = "#A6BDD4", GOLD = "#FFE080";
    private static final Color CARD_INK = Color.web("#050A14");
    private static final Color CARD_GOLD = Color.web(GOLD);
    private static final Color CARD_ACTIVE_RIM = Color.web("#3C8870");
    private static final Color CARD_EMPTY_RIM = Color.web("#24354A");
    private static final Color CARD_RIM = Color.web("#365277");
    private static final Color CARD_FOCUS_FACE = Color.web("#162B3F");
    private static final Color CARD_ACTIVE_FACE = Color.web("#102428");
    private static final Color CARD_EMPTY_FACE = Color.web("#0D1722");
    private static final Color CARD_FACE = Color.web("#101E2C");

    private record FilterTab(Button button, WeaponMod.Slot slot) {}

    private final WeaponState weapons;
    private final Runnable changed;
    private final Cursor hand;
    private final HBox slots = new HBox(12);
    private final VBox parts = new VBox(6);
    private final ScrollPane scroll;
    private final EnumMap<WeaponMod, Label> descriptions = new EnumMap<>(WeaponMod.class);
    private final EnumMap<WeaponMod, PauseButton> installers = new EnumMap<>(WeaponMod.class);
    private final EnumMap<WeaponMod, StackPane> cards = new EnumMap<>(WeaponMod.class);
    private final EnumMap<WeaponMod, Runnable> repainters = new EnumMap<>(WeaponMod.class);
    private final List<FilterTab> filterTabs = new ArrayList<>();
    private final Label status;
    private WeaponMod.Slot slotFilter;
    private boolean filterInitialized;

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
        section("配件库", CONTENT_X, 178, 480, GOLD);
        placeFilterTabs();

        scroll = buildParts();
        place(scroll, CONTENT_X, 206, CONTENT_WIDTH, 312);
        rule(CONTENT_X, 528, CONTENT_WIDTH);
        place(back, CONTENT_X, 540, 182, 40);
        guide("↑↓ 选择 · Enter 安装/卸下 · Esc 返回", 240, 550, 456).setAlignment(Pos.CENTER);
        place(resume, 708, 540, 166, 40);

        refreshPanel();
        applyFilter(null);
        focusArrows();
    }

    private void placeFilterTabs() {
        var targets = new ArrayList<WeaponMod.Slot>();
        targets.add(null);
        targets.addAll(List.of(WeaponMod.Slot.values()));
        int x = CONTENT_X + CONTENT_WIDTH - (targets.size() * 78 + (targets.size() - 1) * 8);
        for (WeaponMod.Slot target : targets) {
            var tab = new Button(target == null ? "全部" : target.name);
            tab.setId("modtest-filter-" + (target == null ? "ALL" : target.name()));
            tab.setFont(Font.font(font, 13));
            tab.getStyleClass().add("codex-tab");
            GameUi.bindActionSound(tab, () -> !filterInitialized || slotFilter != target);
            tab.setOnAction(e -> applyFilter(target));
            filterTabs.add(new FilterTab(tab, target));
            place(tab, x, 174, 78, 26);
            x += 86;
        }
    }

    private void applyFilter(WeaponMod.Slot filter) {
        if (filterInitialized && filter == slotFilter) return;
        filterInitialized = true;
        slotFilter = filter;
        for (var entry : filterTabs) {
            entry.button().getStyleClass().remove("codex-tab-active");
            if (entry.slot() == filter) entry.button().getStyleClass().add("codex-tab-active");
        }
        parts.getChildren().clear();
        for (var entry : cards.entrySet()) {
            if (filter == null || entry.getKey().slot == filter) {
                parts.getChildren().add(entry.getValue());
            }
        }
        scroll.setVvalue(0);
    }

    private ScrollPane buildParts() {
        for (WeaponMod mod : WeaponMod.values()) {
            if (!mod.availableInDemo()) continue;
            var name = label(mod.name, 15, PAPER);
            name.setMinWidth(Region.USE_PREF_SIZE);
            var titleRow = new HBox(6,
                    name,
                    metaChip(mod.theme.name, mod.theme.color),
                    metaChip(mod.quality.label, qualityColor(mod.quality)),
                    metaChip(mod.slot.name + "槽", "#ADC5DA"));
            if (!mod.weaponLabel().isEmpty()) {
                titleRow.getChildren().add(metaChip(mod.weaponLabel(), GOLD));
            }
            titleRow.setAlignment(Pos.CENTER_LEFT);

            var effect = label("", 13, MUTED);
            descriptions.put(mod, effect);
            effect.setWrapText(true);
            effect.setMaxWidth(Double.MAX_VALUE);
            var text = new VBox(3, titleRow, effect);
            text.setAlignment(Pos.CENTER_LEFT);
            text.setMinWidth(0);
            HBox.setHgrow(text, Priority.ALWAYS);

            boolean locked = displayProfile(mod) == null;
            var install = action(locked ? "武器未获得" : "安装", locked ? 110 : 84, 34, INSTALL, () -> install(mod));
            install.setDisable(locked);
            install.setAccessibleText(install.getText() + " " + mod.name);
            installers.put(mod, install);
            var row = new HBox(12, partBadge(mod, 44), text, install);
            row.setPadding(new Insets(4, 12, 4, 10));
            row.setAlignment(Pos.CENTER_LEFT);
            var card = card(row, install, ROW_HEIGHT, false, () -> isInstalled(mod), repainters, mod);
            cards.put(mod, card);
        }
        parts.setPadding(new Insets(6, 4, 6, 8));
        var library = new ScrollPane(parts);
        library.getStyleClass().add("pause-mod-library");
        library.setFitToWidth(true);
        library.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        library.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        library.setFocusTraversable(false);
        GameUi.theme(this);
        return library;
    }

    private WeaponState.Profile displayProfile(WeaponMod mod) {
        var target = weapons.compatibleProfile(mod);
        if (target != null) return target;
        for (var profile : WeaponState.WEAPONS) {
            if (weapons.unlocked(profile) && mod.supports(profile)) return profile;
        }
        return null;
    }

    private boolean isInstalled(WeaponMod mod) {
        if (displayProfile(mod) == null) return false;
        var target = weapons.compatibleProfile(mod);
        return target == null || weapons.installed(target, mod.slot) == mod;
    }

    private void refreshPanel() {
        descriptions.forEach((part, label) -> {
            var profile = displayProfile(part);
            var target = weapons.compatibleProfile(part);
            label.setText(part.descriptionFor(profile));
            var install = installers.get(part);
            boolean installed = profile != null && (target == null || weapons.installed(target, part.slot) == part);
            install.setText(profile == null ? "武器未获得" : installed ? "已安装" : "安装");
            install.setAccessibleText(install.getText() + " " + part.name);
            install.setAccessibleHelp(part.detailsFor(profile));
            install.setDisable(profile == null || installed);
            var repaint = repainters.get(part);
            if (repaint != null) repaint.run();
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
            var card = card(row, remove, CARD_HEIGHT, mod == null, () -> false, null, null);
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
        if (target != null && weapons.installed(target, mod.slot) != mod && weapons.receive(mod)) {
            changed.run();
            refreshPanel();
            var button = installers.get(mod);
            if (button != null && button.isDisabled()) focusNextAvailable(mod);
        }
    }

    private void focusNextAvailable(WeaponMod installedMod) {
        var visible = parts.getChildren();
        int from = visible.indexOf(cards.get(installedMod));
        if (from >= 0) {
            for (int step = 1; step < visible.size(); step++) {
                var next = visible.get((from + step) % visible.size()).lookup("#pause-action");
                if (next instanceof Button button && !button.isDisabled()) {
                    button.requestFocus();
                    return;
                }
            }
        }
        GameUi.focusFirst(this);
    }

    private PauseButton action(String text, int width, int height, PauseButton.Tier tier, Runnable action) {
        var button = new PauseButton(text, font, tier, width, height, NONE, weapons, action);
        button.setFont(Font.font(font, 14));
        button.setCursor(hand);
        return button;
    }

    private Label metaChip(String text, String color) {
        var chip = label(text, 11, color);
        chip.setMinWidth(Region.USE_PREF_SIZE);
        chip.setPadding(new Insets(1, 5, 1, 5));
        chip.setStyle("-fx-background-color: #0B1622; -fx-border-color: " + color + "; -fx-border-width: 2;");
        return chip;
    }

    private static String qualityColor(WeaponMod.Quality quality) {
        return switch (quality) {
            case TOP -> "#FFE080";
            case RARE -> "#58E6FF";
            case COMMON -> "#ADC5DA";
            case FLAWED -> "#FF869C";
        };
    }

    private static StackPane card(HBox content, Button button, int height, boolean empty,
                                  java.util.function.BooleanSupplier installed,
                                  EnumMap<WeaponMod, Runnable> repainters, WeaponMod key) {
        var art = new Canvas(0, height);
        art.setManaged(false);
        art.setMouseTransparent(true);
        art.getGraphicsContext2D().setImageSmoothing(false);
        var card = new StackPane(art, content);
        card.setMinHeight(height);
        card.setPrefHeight(height);
        card.setMaxHeight(height);
        int[] last = {-1, -1, -1};
        Runnable paint = () -> {
            int width = (int) card.getWidth() & ~1;
            if (width < 16) return;
            boolean focused = !button.isDisabled() && button.isFocused();
            boolean active = installed.getAsBoolean();
            int f = focused ? 1 : 0, a = active ? 1 : 0;
            if (width == last[0] && f == last[1] && a == last[2]) return;
            last[0] = width;
            last[1] = f;
            last[2] = a;
            art.setWidth(width);
            var g = art.getGraphicsContext2D();
            g.clearRect(0, 0, width, height);
            Color rim = focused ? CARD_GOLD : active ? CARD_ACTIVE_RIM : empty ? CARD_EMPTY_RIM : CARD_RIM;
            Color face = focused ? CARD_FOCUS_FACE : active ? CARD_ACTIVE_FACE : empty ? CARD_EMPTY_FACE : CARD_FACE;
            WorkshopFramePainter.fillOctagon(g, 0, 0, width, height, 6, CARD_INK);
            WorkshopFramePainter.fillOctagon(g, 2, 2, width - 2, height - 2, 4, rim);
            WorkshopFramePainter.fillOctagon(g, 4, 4, width - 4, height - 4, 2, face);
        };
        if (repainters != null && key != null) repainters.put(key, paint);
        card.widthProperty().addListener(observable -> paint.run());
        button.focusedProperty().addListener(observable -> paint.run());
        button.disabledProperty().addListener(observable -> paint.run());
        return card;
    }
}
