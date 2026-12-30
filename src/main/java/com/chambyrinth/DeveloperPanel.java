package com.chambyrinth;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Control;
import javafx.scene.input.KeyEvent;

import java.util.ArrayList;
import java.util.List;

final class DeveloperPanel extends PauseSubmenu {
    private static final int LEFT = 46, RIGHT = 412, COLUMN = 322;
    private static final String CYAN = "#58E6FF", GOLD = "#FFE080";

    DeveloperPanel(String font, long seed, List<CheckBox> toggles, List<PauseButton> actions,
                   List<PauseButton> destinations, PauseButton back) {
        super(780, 596, 108, "开发者选项", font);
        setId("pause-sub-devtools");
        recess(LEFT, 56, 688, 32);
        var note = label("仅本次运行生效   ·   传送保留随身物品", 15, "#BAD2E7");
        note.setAlignment(Pos.CENTER);
        place(note, LEFT + 14, 56, 660, 32);
        section("调试开关", LEFT, 98, COLUMN, CYAN);
        section("快捷操作", RIGHT, 98, COLUMN, GOLD);
        verticalRule(390, 106, 472);
        for (int i = 0; i < toggles.size(); i++) {
            CheckBox toggle = toggles.get(i);
            PauseToggle.style(toggle, font, COLUMN, 40);
            place(toggle, LEFT, 132 + 48 * i, COLUMN, 40);
        }
        for (int i = 0; i < actions.size(); i++) place(actions.get(i), RIGHT, 132 + 48 * i, COLUMN, 40);
        // Keep the teleport block below every quick action and clear of the footer rule (y=486).
        int teleportTop = 328;
        section("传送", RIGHT, teleportTop, COLUMN, CYAN);
        recess(RIGHT, teleportTop + 30, COLUMN, 114);
        for (int i = 0; i < destinations.size(); i++) {
            place(destinations.get(i), RIGHT + 10 + 104 * (i % 3), teleportTop + 42 + 48 * (i / 3), 94, 40);
        }
        rule(LEFT, 486, 688);
        recess(LEFT, 500, 260, 42);
        var seedLabel = label("地图种子  " + seed, 14, "#FFE080");
        seedLabel.setId("devtools-seed");
        seedLabel.setAlignment(Pos.CENTER);
        place(seedLabel, LEFT + 10, 500, 240, 42);
        guide("↑↓←→ 导航 · Space 开关", 310, 511, 226).setAlignment(Pos.CENTER);
        place(back, 540, 500, 194, 42);

        var controls = new ArrayList<Control>();
        controls.addAll(toggles);
        controls.addAll(actions);
        controls.addAll(destinations);
        controls.add(back);
        addEventFilter(KeyEvent.KEY_PRESSED, event -> navigate(event, controls));
    }

    private void navigate(KeyEvent event, List<Control> controls) {
        if (!event.getCode().isArrowKey() || event.isControlDown() || event.isAltDown() || event.isMetaDown()) return;
        if (!(getScene().getFocusOwner() instanceof Control focused) || !controls.contains(focused)) return;
        Control best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        boolean horizontal = switch (event.getCode()) {
            case LEFT, RIGHT -> true;
            default -> false;
        };
        for (Control candidate : controls) {
            if (candidate.isDisabled() || candidate == focused) continue;
            double dx = center(candidate, true) - center(focused, true);
            double dy = center(candidate, false) - center(focused, false);
            double forward = switch (event.getCode()) {
                case LEFT -> -dx;
                case RIGHT -> dx;
                case UP -> -dy;
                case DOWN -> dy;
                default -> 0;
            };
            if (forward <= 0) continue;
            double score = forward + 2.5 * Math.abs(horizontal ? dy : dx);
            if (score < bestScore) {
                best = candidate;
                bestScore = score;
            }
        }
        if (best != null) {
            GameUi.focusFromKeyboard(best);
            event.consume();
        }
    }

    private static double center(Node node, boolean horizontal) {
        var bounds = node.getBoundsInParent();
        return horizontal ? bounds.getCenterX() : bounds.getCenterY();
    }
}
