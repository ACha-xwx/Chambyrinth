package com.chambyrinth;

import javafx.beans.value.ChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/** A title, a content-sized archive and one or more actions on the pause frame. */
final class OverlayPanel extends VBox {
    static final int DEFAULT_WIDTH = 464;
    private static final int MIN_WIDTH = 240;
    private static final int ARCHIVE_TOP = 60, INSET = 44;
    private static final int BUTTON_GAP = 12, ROW_GAP = 10, BADGE_SIZE = 48;

    private final int panelWidth, textWidth;
    private final String font;
    private final List<Integer> rules = new ArrayList<>();
    private final List<List<PauseButton>> buttonRows = new ArrayList<>();
    private final Map<PauseButton, Runnable> previewFocus = new HashMap<>();
    private final ChangeListener<Node> focusOwnerListener = (obs, oldOwner, newOwner) -> handleFocusOwner(newOwner);
    final Label heading;
    private int y = ARCHIVE_TOP + 10;
    private int preferredCol;
    private boolean finished;

    OverlayPanel(String title, String font) {
        this(title, font, DEFAULT_WIDTH);
    }

    OverlayPanel(String title, String font, int width) {
        this.panelWidth = Math.max(MIN_WIDTH, evenCeil(width));
        this.textWidth = panelWidth - 2 * (INSET + 16);
        this.font = font;
        heading = label(title, 24, "#E2EEF8");
        place(heading, PauseFramePainter.TITLE_CENTER_Y - 16, textWidth, 32);
        addEventFilter(KeyEvent.KEY_PRESSED, this::navigateArrows);
        sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (oldScene != null) oldScene.focusOwnerProperty().removeListener(focusOwnerListener);
            if (newScene != null) {
                newScene.focusOwnerProperty().addListener(focusOwnerListener);
                handleFocusOwner(newScene.getFocusOwner());
            }
        });
    }

    int buttonWidth() {
        return textWidth;
    }

    int halfButtonWidth() {
        return ((textWidth - BUTTON_GAP) / 2) & ~1;
    }

    void block(Region node, int height) {
        int h = evenCeil(height);
        place(node, y, textWidth, h);
        y += h;
    }

    Label line(String text, int size, String color) {
        var row = label(text, size, color);
        row.setWrapText(true);
        row.setLineSpacing(6);
        addRow(row, textHeight(row, text, textWidth));
        return row;
    }

    // Reserve the maximum wrapped effect height up front so badge/text swaps stay rock-steady.
    void partPreview(Map<PauseButton, WeaponMod> choices) {
        partPreview(choices, mod -> mod.description);
    }

    void partPreview(Map<PauseButton, WeaponMod> choices, Function<WeaponMod, String> descriptionOf) {
        if (choices == null || choices.isEmpty()) return;
        Function<WeaponMod, String> describe = descriptionOf == null ? mod -> mod.description : descriptionOf;
        if (y > ARCHIVE_TOP + 10 && (rules.isEmpty() || rules.getLast() != y - 10)) separator();

        var badges = new HashMap<WeaponMod, Node>();
        for (WeaponMod mod : choices.values()) {
            if (mod != null) badges.computeIfAbsent(mod, m -> PauseSubmenu.partBadge(m, BADGE_SIZE));
        }
        Node[] emptyBadge = new Node[1];

        var badgeSlot = new StackPane();
        badgeSlot.setId("overlay-part-badge");
        badgeSlot.setMinSize(BADGE_SIZE, BADGE_SIZE);
        badgeSlot.setPrefSize(BADGE_SIZE, BADGE_SIZE);
        badgeSlot.setMaxSize(BADGE_SIZE, BADGE_SIZE);
        badgeSlot.setMouseTransparent(true);

        var nameLabel = leftLabel("", 18, "#FFF8E0");
        nameLabel.setId("overlay-part-name");
        nameLabel.setMinWidth(Region.USE_PREF_SIZE);

        var themeChip = chip("", "#E2EEF8");
        var qualityChip = chip("", "#FFE080");
        var slotChip = chip("", "#ADC5DA");
        var weaponChip = chip("", "#FFE080");
        var tags = new HBox(6, themeChip, qualityChip, slotChip);
        tags.setAlignment(Pos.CENTER_LEFT);
        tags.setMouseTransparent(true);

        var meta = new VBox(4, nameLabel, tags);
        meta.setAlignment(Pos.CENTER_LEFT);
        meta.setMouseTransparent(true);

        var header = new HBox(12, badgeSlot, meta);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setMinHeight(BADGE_SIZE);
        header.setPrefHeight(BADGE_SIZE);
        header.setMaxHeight(BADGE_SIZE);
        header.setMouseTransparent(true);

        var effect = leftLabel("", 14, "#E2EEF8");
        effect.setId("overlay-part-effect");
        effect.setWrapText(true);
        effect.setLineSpacing(3);
        effect.setPrefWidth(textWidth);
        effect.setMaxWidth(textWidth);

        int maxEffectHeight = 0;
        for (WeaponMod mod : choices.values()) {
            String desc = mod == null ? "" : describe.apply(mod);
            maxEffectHeight = Math.max(maxEffectHeight, textHeight(effect, desc == null ? "" : desc, textWidth));
        }
        effect.setMinHeight(maxEffectHeight);
        effect.setPrefHeight(maxEffectHeight);
        effect.setMaxHeight(maxEffectHeight);

        boolean[] initialized = {false};
        WeaponMod[] current = {null};
        Consumer<WeaponMod> show = mod -> {
            if (initialized[0] && current[0] == mod) return;
            initialized[0] = true;
            current[0] = mod;
            Node badge = mod != null ? badges.get(mod)
                    : (emptyBadge[0] != null ? emptyBadge[0] : (emptyBadge[0] = PauseSubmenu.partBadge(null, BADGE_SIZE)));
            badgeSlot.getChildren().setAll(badge);
            if (mod == null) {
                nameLabel.setText("");
                tags.getChildren().clear();
                effect.setText("");
                return;
            }
            nameLabel.setText(mod.name);
            styleChip(qualityChip, mod.quality.label, qualityColor(mod.quality));
            styleChip(themeChip, mod.theme.name, mod.theme.color);
            styleChip(slotChip, mod.slot.name + "槽", "#CFE2F0", "#52739B");
            if (mod.weaponLabel().isEmpty()) {
                tags.getChildren().setAll(qualityChip, themeChip, slotChip);
            } else {
                styleChip(weaponChip, mod.weaponLabel(), "#FFE080", "#845A20");
                tags.getChildren().setAll(qualityChip, themeChip, slotChip, weaponChip);
            }
            String desc = describe.apply(mod);
            effect.setText(desc == null ? "" : desc);
        };

        WeaponMod initial = choices.values().iterator().next();
        show.accept(initial);

        for (var entry : choices.entrySet()) {
            PauseButton button = entry.getKey();
            if (button == null) continue;
            WeaponMod mod = entry.getValue();
            Runnable activate = () -> show.accept(mod);
            previewFocus.put(button, activate);
            button.focusedProperty().addListener((o, old, focused) -> {
                if (focused) activate.run();
            });
            button.hoverProperty().addListener((o, old, hovered) -> {
                if (hovered) activate.run();
            });
        }

        int totalHeight = BADGE_SIZE + 8 + maxEffectHeight;
        var previewBox = new VBox(8, header, effect);
        previewBox.setId("overlay-part-preview");
        previewBox.setAlignment(Pos.TOP_LEFT);
        previewBox.setMouseTransparent(true);
        place(previewBox, y, textWidth, totalHeight);
        y += totalHeight;
    }

    private int textHeight(Label row, String text, int width) {
        var measure = new Text(text);
        measure.setFont(row.getFont());
        measure.setLineSpacing(row.getLineSpacing());
        measure.setWrappingWidth(width - 4);
        return evenCeil(measure.getLayoutBounds().getHeight()) + 6;
    }

    private void addRow(Label row, int height) {
        place(row, y, textWidth, height);
        y += height;
    }

    void separator() {
        rules.add(y + 8);
        y += 18;
    }

    void passives(List<String> names) {
        if (names.isEmpty()) return;
        separator();
        var chips = PauseMenu.passiveChips(names, Font.font(font, 12));
        chips.setPrefWrapLength(textWidth);
        int height = evenCeil(chips.prefHeight(textWidth));
        place(chips, y + 6, textWidth, height);
        y += height + 12;
    }

    void button(PauseButton button) {
        if (finished || button == null) return;
        buttonRows.add(List.of(button));
    }

    void buttonRow(List<PauseButton> buttons) {
        if (finished || buttons == null || buttons.isEmpty()) return;
        var row = new ArrayList<PauseButton>(buttons.size());
        for (var button : buttons) {
            if (button != null) row.add(button);
        }
        if (!row.isEmpty()) buttonRows.add(List.copyOf(row));
    }

    void finish(List<PauseButton> buttons) {
        if (finished) return;
        if (buttons != null) {
            for (var button : buttons) button(button);
        }
        finish();
    }

    void finish() {
        if (finished) return;
        finished = true;
        int archiveBottom = y + 10;
        y = archiveBottom + 18;
        for (var row : buttonRows) placeButtonRow(row);
        int height = ((buttonRows.isEmpty() ? archiveBottom + 24 : y + 32) + 3) & ~3;
        setPrefSize(panelWidth, height);
        setMinSize(USE_PREF_SIZE, USE_PREF_SIZE);
        setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);

        var frame = new Canvas(panelWidth, height);
        frame.setManaged(false);
        frame.setMouseTransparent(true);
        frame.setViewOrder(1);
        var g = frame.getGraphicsContext2D();
        int maxTitleHalf = Math.max(106, (panelWidth / 2 - 36) & ~1);
        int titleHalfWidth = Math.min(maxTitleHalf, Math.max(106, 12 * heading.getText().length() + 40));
        PauseFramePainter.draw(g, panelWidth, height, titleHalfWidth);
        PauseFramePainter.drawRecessedBox(g, INSET, ARCHIVE_TOP, panelWidth - 2 * INSET, archiveBottom - ARCHIVE_TOP);
        for (int ruleY : rules) PauseFramePainter.drawRule(g, INSET + 16, ruleY, textWidth);
        getChildren().add(frame);
    }

    private void placeButtonRow(List<PauseButton> row) {
        int rowHeight = 0;
        int totalWidth = BUTTON_GAP * (row.size() - 1);
        for (var button : row) {
            totalWidth += (int) Math.round(button.getPrefWidth());
            rowHeight = Math.max(rowHeight, (int) Math.round(button.getPrefHeight()));
        }
        int x = ((panelWidth - totalWidth) / 2) & ~1;
        for (int col = 0; col < row.size(); col++) {
            var button = row.get(col);
            int bw = (int) Math.round(button.getPrefWidth());
            int bh = (int) Math.round(button.getPrefHeight());
            int top = y + (((rowHeight - bh) / 2) & ~1);
            button.setManaged(false);
            button.resizeRelocate(x, top, bw, bh);
            getChildren().add(button);
            x += bw + BUTTON_GAP;
        }
        y += evenCeil(rowHeight) + ROW_GAP;
    }

    private void handleFocusOwner(Node owner) {
        if (!(owner instanceof PauseButton button)) return;
        for (var row : buttonRows) {
            if (row.size() > 1) {
                int col = row.indexOf(button);
                if (col >= 0) {
                    preferredCol = col;
                    break;
                }
            }
        }
        Runnable preview = previewFocus.get(button);
        if (preview != null) preview.run();
    }

    private void navigateArrows(KeyEvent event) {
        if (event.isAltDown() || event.isControlDown() || event.isMetaDown()) return;
        KeyCode key = event.getCode();
        if (key != KeyCode.UP && key != KeyCode.DOWN && key != KeyCode.LEFT && key != KeyCode.RIGHT) return;
        if (buttonRows.isEmpty()) {
            if ((key == KeyCode.UP || key == KeyCode.DOWN)
                    && GameUi.moveFocus(this, key == KeyCode.UP)) event.consume();
            return;
        }
        if (getScene() == null) return;
        Node owner = getScene().getFocusOwner();
        int curRow = -1, curCol = -1;
        for (int r = 0; r < buttonRows.size(); r++) {
            int c = buttonRows.get(r).indexOf(owner);
            if (c >= 0) {
                curRow = r;
                curCol = c;
                break;
            }
        }
        PauseButton target;
        if (curRow < 0) {
            target = firstFocusable(key == KeyCode.UP || key == KeyCode.LEFT);
        } else if (key == KeyCode.LEFT || key == KeyCode.RIGHT) {
            target = horizontalTarget(curRow, curCol, key == KeyCode.RIGHT ? 1 : -1);
        } else {
            int desiredCol = buttonRows.get(curRow).size() > 1 ? curCol : preferredCol;
            target = verticalTarget(curRow, desiredCol, key == KeyCode.DOWN ? 1 : -1);
        }
        if (target != null) {
            GameUi.focusFromKeyboard(target);
            event.consume();
        }
    }

    private PauseButton firstFocusable(boolean fromEnd) {
        int rows = buttonRows.size();
        for (int step = 0; step < rows; step++) {
            List<PauseButton> row = buttonRows.get(fromEnd ? rows - 1 - step : step);
            int cols = row.size();
            for (int c = 0; c < cols; c++) {
                PauseButton candidate = row.get(fromEnd ? cols - 1 - c : c);
                if (canFocus(candidate)) return candidate;
            }
        }
        return null;
    }

    private PauseButton horizontalTarget(int rowIdx, int curCol, int step) {
        List<PauseButton> row = buttonRows.get(rowIdx);
        int size = row.size();
        for (int offset = 1; offset < size; offset++) {
            int col = Math.floorMod(curCol + offset * step, size);
            PauseButton candidate = row.get(col);
            if (canFocus(candidate)) return candidate;
        }
        PauseButton current = row.get(curCol);
        return canFocus(current) ? current : null;
    }

    private PauseButton verticalTarget(int curRow, int desiredCol, int step) {
        int rowCount = buttonRows.size();
        for (int offset = 1; offset <= rowCount; offset++) {
            int rowIdx = Math.floorMod(curRow + offset * step, rowCount);
            PauseButton candidate = pickInRow(buttonRows.get(rowIdx), desiredCol);
            if (candidate != null) return candidate;
        }
        return null;
    }

    private static PauseButton pickInRow(List<PauseButton> row, int desiredCol) {
        int size = row.size();
        if (size == 0) return null;
        int start = Math.clamp(desiredCol, 0, size - 1);
        if (canFocus(row.get(start))) return row.get(start);
        for (int delta = 1; delta < size; delta++) {
            if (start - delta >= 0 && canFocus(row.get(start - delta))) return row.get(start - delta);
            if (start + delta < size && canFocus(row.get(start + delta))) return row.get(start + delta);
        }
        return null;
    }

    private static boolean canFocus(PauseButton button) {
        return button.isVisible() && !button.isDisabled() && button.isFocusTraversable();
    }

    private static String qualityColor(WeaponMod.Quality quality) {
        return switch (quality) {
            case TOP -> "#FFE080";
            case RARE -> "#58E6FF";
            case COMMON -> "#ADC5DA";
            case FLAWED -> "#FF869C";
        };
    }

    private Label chip(String text, String color) {
        var chip = leftLabel(text, 12, color);
        chip.setMinWidth(Region.USE_PREF_SIZE);
        chip.setPadding(new Insets(1, 6, 1, 6));
        styleChip(chip, text, color);
        return chip;
    }

    private static void styleChip(Label chip, String text, String color) {
        styleChip(chip, text, color, color);
    }

    private static void styleChip(Label chip, String text, String textColor, String borderColor) {
        chip.setText(text);
        chip.setTextFill(Color.web(textColor));
        chip.setStyle("-fx-background-color: #111D29; -fx-border-width: 2; -fx-border-color: " + borderColor + ";");
    }

    Label label(String text, int size, String color) {
        var label = new Label(text);
        label.setFont(new Font(font, size));
        label.setTextFill(Color.web(color));
        label.setAlignment(Pos.CENTER);
        label.setTextAlignment(TextAlignment.CENTER);
        label.setMouseTransparent(true);
        label.setStyle("-fx-effect: dropshadow(one-pass-box, #050a14, 0, 1, 2, 2);");
        return label;
    }

    Label leftLabel(String text, int size, String color) {
        var label = label(text, size, color);
        label.setAlignment(Pos.CENTER_LEFT);
        label.setTextAlignment(TextAlignment.LEFT);
        return label;
    }

    private void place(Region node, int top, int width, int height) {
        node.setManaged(false);
        node.resizeRelocate(((panelWidth - width) / 2) & ~1, top & ~1, width, height);
        getChildren().add(node);
    }

    private static int evenCeil(double value) {
        return 2 * (int) Math.ceil(value / 2);
    }
}
