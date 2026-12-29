package com.chambyrinth;

import com.chambyrinth.InputRouter.Action;
import com.chambyrinth.PauseButton.Decoration;
import com.chambyrinth.PauseButton.Tier;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import java.util.EnumMap;
import java.util.List;
import java.util.function.Consumer;

import static com.chambyrinth.InputRouter.Action.*;

final class KeybindPanel extends PauseSubmenu {
    private static final List<Action> LEFT_COLUMN = List.of(
            DASH, INTERACT, SWITCH_WEAPON, DRINK_POTION, BATTLE_SLOT, STORY_JOURNAL, MAP);
    private static final List<Action> RIGHT_COLUMN = List.of(
            MOVE_W, MOVE_A, MOVE_S, MOVE_D, WEAPON_1, WEAPON_2, WEAPON_3, WEAPON_4);

    private static final Color IDLE_RIM = Color.web("#2B455D");
    private static final Color CAPTURE_RIM = Color.web("#D6A03E");
    private static final Color ERROR_RIM = Color.web("#C84C64");
    private static final Color INK = Color.web("#050A14");
    private static final Color GOLD = Color.web("#FFE080");
    private static final Color GLINT = Color.web("#FFF6C8");

    private final EnumMap<Action, PauseButton> rows = new EnumMap<>(Action.class);
    private final Canvas captureFrame = new Canvas(224, 44);
    private final Canvas statusPlate = new Canvas(356, 38);
    private final Label message = label("", 14, "#B8CEE0");
    private final PauseButton resetButton, backButton;
    private final InputRouter router;
    private final SettingsStore store;
    private final Consumer<Boolean> captureChanged;
    private final Runnable refresh;
    private Action pending;
    private boolean rejected;

    KeybindPanel(String font, InputRouter router, SettingsStore store, Consumer<Boolean> captureChanged,
                 Runnable refresh, Runnable back) {
        this(font, router, store, captureChanged, refresh, back, Cursor.HAND);
    }

    KeybindPanel(String font, InputRouter router, SettingsStore store, Consumer<Boolean> captureChanged,
                 Runnable refresh, Runnable back, Cursor hand) {
        super(860, 548, 128, "键位设置", font);
        this.router = router;
        this.store = store;
        this.captureChanged = captureChanged;
        this.refresh = refresh;
        setId("pause-sub-keybinds");

        section("战斗与交互", 44, 56, 356, "#4BE0F6");
        section("移动与武器", 458, 56, 356, "#FFE080");
        verticalRule(428, 62, 446);

        drawCaptureFrame();
        captureFrame.setId("keybind-capture-frame");
        captureFrame.setMouseTransparent(true);
        captureFrame.setVisible(false);
        place(captureFrame, 0, 0, 224, 44);

        row(DASH, "冲刺", 44, 0);
        row(INTERACT, "交互 / 继续", 44, 1);
        row(SWITCH_WEAPON, "快切武器", 44, 2);
        row(DRINK_POTION, "饮用药水", 44, 3);
        row(BATTLE_SLOT, "绝境转机", 44, 4);
        row(STORY_JOURNAL, "运粮河手记", 44, 5);
        row(MAP, "地图", 44, 6);
        row(MOVE_W, "向上移动", 458, 0);
        row(MOVE_A, "向左移动", 458, 1);
        row(MOVE_S, "向下移动", 458, 2);
        row(MOVE_D, "向右移动", 458, 3);
        row(WEAPON_1, "手枪", 458, 4);
        row(WEAPON_2, "霰弹枪", 458, 5);
        row(WEAPON_3, "冲锋枪", 458, 6);
        row(WEAPON_4, "狙击枪", 458, 7);

        statusPlate.setId("keybind-status-plate");
        statusPlate.setMouseTransparent(true);
        place(statusPlate, 44, 408, 356, 38);
        message.setId("keybind-status-message");
        message.setAlignment(Pos.CENTER);
        place(message, 54, 414, 336, 26);

        rule(44, 458, 770);
        resetButton = new PauseButton("恢复默认键位", font, Tier.BRASS, 196, 42, Decoration.NONE, null, () -> {
            router.resetDefaults();
            store.clearKeyBindings();
            cancelCapture();
            refresh.run();
        });
        backButton = new PauseButton("返回设置", font, Tier.PRIMARY, 186, 42, Decoration.ESC, null, () -> {
            cancelCapture();
            back.run();
        });
        place(resetButton, 44, 476, 196, 42);
        var keysGuide = label("↑↓←→ 选键 · Enter 改键 · Esc 返回", 14, "#ADC5DA");
        keysGuide.setAlignment(Pos.CENTER);
        place(keysGuide, 252, 487, 364, 20);
        GameUi.keyboardHint(this, keysGuide);
        place(backButton, 628, 476, 186, 42);

        var buttonFont = Font.font(font, 14);
        for (var node : getChildren()) {
            if (node instanceof PauseButton button) {
                button.setFont(buttonFont);
                button.setCursor(hand);
            }
        }
        refreshRows();
        addEventFilter(KeyEvent.KEY_PRESSED, this::capture);
        addEventFilter(KeyEvent.KEY_PRESSED, this::navigateGrid);
    }

    private void row(Action action, String caption, int x, int index) {
        int y = 88 + index * 46;
        var label = label(caption, 16, "#E2EEF8");
        label.setAlignment(Pos.CENTER_LEFT);
        place(label, x, y, 140, 36);
        var button = new PauseButton("", font, Tier.STANDARD, 216, 36, Decoration.NONE, null, () -> {
            pending = action;
            rejected = false;
            captureChanged.accept(true);
            refreshRows();
        });
        button.setId("keybind-" + action.name());
        rows.put(action, button);
        place(button, x + 140, y, 216, 36);
    }

    private void drawCaptureFrame() {
        var cg = captureFrame.getGraphicsContext2D();
        cg.setImageSmoothing(false);
        cg.clearRect(0, 0, 224, 44);
        // Stepped crisp V3 forged-gold highlight collar around the active 216x36 button.
        cg.setFill(INK);
        cg.fillRect(4, 0, 216, 44);
        cg.fillRect(0, 4, 224, 36);
        cg.setFill(GOLD);
        cg.fillRect(4, 2, 216, 40);
        cg.fillRect(2, 4, 220, 36);
        cg.clearRect(6, 4, 212, 36);
        cg.setFill(GLINT);
        cg.fillRect(6, 2, 16, 2);
        cg.fillRect(202, 2, 16, 2);
        cg.fillRect(6, 40, 16, 2);
        cg.fillRect(202, 40, 16, 2);
    }

    private void paintStatusPlate(Color rim) {
        var sg = statusPlate.getGraphicsContext2D();
        sg.setImageSmoothing(false);
        sg.clearRect(0, 0, 356, 38);
        PauseFramePainter.drawRecessedBox(sg, 0, 0, 356, 38, rim);
    }

    private void refreshRows() {
        rows.forEach((action, button) -> {
            button.setText(action == pending ? "请按键… (Esc 取消)" : router.keyLabel(action));
            button.setEffect(null);
        });
        if (pending == null) {
            captureFrame.setVisible(false);
            paintStatusPlate(IDLE_RIM);
            message.setTextFill(Color.web("#B8CEE0"));
            message.setText("选择键位修改，重复按键将自动交换");
        } else {
            var active = rows.get(pending);
            captureFrame.relocate(active.getLayoutX() - 4, active.getLayoutY() - 4);
            captureFrame.setVisible(true);
            paintStatusPlate(rejected ? ERROR_RIM : CAPTURE_RIM);
            message.setTextFill(Color.web(rejected ? "#FF9EB0" : "#FFE080"));
            message.setText(rejected ? "该按键不可绑定" : "按任意可用键完成修改 · Esc 取消");
        }
    }

    void cancelCapture() {
        pending = null;
        rejected = false;
        captureChanged.accept(false);
        refreshRows();
    }

    void capture(KeyEvent event) {
        if (pending == null || event.isConsumed()) return;
        event.consume();
        if (event.getCode() == KeyCode.ESCAPE) {
            cancelCapture();
        } else if (router.rebind(pending, event.getCode())) {
            store.saveKeyBindings(router);
            cancelCapture();
            GameSound.MENU.play();
            refresh.run();
        } else {
            rejected = true;
            refreshRows();
        }
    }

    private void navigateGrid(KeyEvent event) {
        if (pending != null || event.isConsumed() || event.isAltDown() || event.isControlDown() || event.isMetaDown()) {
            return;
        }
        KeyCode key = event.getCode();
        if (key != KeyCode.UP && key != KeyCode.DOWN && key != KeyCode.LEFT && key != KeyCode.RIGHT) return;
        if (getScene() == null) return;
        var owner = getScene().getFocusOwner();
        PauseButton target = nextTarget(owner, key);
        if (target != null) {
            GameUi.focusFromKeyboard(target);
            event.consume();
        }
    }

    private PauseButton nextTarget(javafx.scene.Node owner, KeyCode key) {
        if (owner == resetButton) {
            return switch (key) {
                case LEFT, RIGHT -> backButton;
                case UP -> rows.get(LEFT_COLUMN.getLast());
                case DOWN -> rows.get(LEFT_COLUMN.getFirst());
                default -> null;
            };
        }
        if (owner == backButton) {
            return switch (key) {
                case LEFT, RIGHT -> resetButton;
                case UP -> rows.get(RIGHT_COLUMN.getLast());
                case DOWN -> rows.get(RIGHT_COLUMN.getFirst());
                default -> null;
            };
        }
        int leftIdx = indexOfButton(LEFT_COLUMN, owner);
        if (leftIdx >= 0) {
            return switch (key) {
                case UP -> leftIdx == 0 ? resetButton : rows.get(LEFT_COLUMN.get(leftIdx - 1));
                case DOWN -> leftIdx == LEFT_COLUMN.size() - 1 ? resetButton : rows.get(LEFT_COLUMN.get(leftIdx + 1));
                case LEFT, RIGHT -> rows.get(RIGHT_COLUMN.get(leftIdx));
                default -> null;
            };
        }
        int rightIdx = indexOfButton(RIGHT_COLUMN, owner);
        if (rightIdx >= 0) {
            return switch (key) {
                case UP -> rightIdx == 0 ? backButton : rows.get(RIGHT_COLUMN.get(rightIdx - 1));
                case DOWN -> rightIdx == RIGHT_COLUMN.size() - 1 ? backButton : rows.get(RIGHT_COLUMN.get(rightIdx + 1));
                case LEFT, RIGHT -> rows.get(LEFT_COLUMN.get(Math.min(rightIdx, LEFT_COLUMN.size() - 1)));
                default -> null;
            };
        }
        return rows.get(key == KeyCode.UP ? RIGHT_COLUMN.getLast() : LEFT_COLUMN.getFirst());
    }

    private int indexOfButton(List<Action> column, javafx.scene.Node owner) {
        for (int i = 0; i < column.size(); i++) {
            if (rows.get(column.get(i)) == owner) return i;
        }
        return -1;
    }
}
