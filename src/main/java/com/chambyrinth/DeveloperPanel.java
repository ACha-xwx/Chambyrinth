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

    DeveloperPanel(String font, List<CheckBox> toggles, List<PauseButton> actions,
                   List<PauseButton> destinations, PauseButton back) {
        super(780, 548, 108, "开发者选项", font);
        setId("pause-sub-devtools");
        recess(LEFT, 56, 688, 32);
        var note = label("仅当前运行会话生效 · 传送切换层时保留随身物品与配置", 13, "#BAD2E7");
        note.setAlignment(Pos.CENTER);
        place(note, LEFT + 14, 56, 660, 32);
        section("战斗与调试开关", LEFT, 98, COLUMN, CYAN);
        section("快捷装备与战局", RIGHT, 98, COLUMN, GOLD);
        verticalRule(390, 106, 438);
        for (int i = 0; i < toggles.size(); i++) {
            CheckBox toggle = toggles.get(i);
            PauseToggle.style(toggle, font, COLUMN, 40);
            place(toggle, LEFT, 132 + 48 * i, COLUMN, 40);
        }
        for (int i = 0; i < actions.size(); i++) place(actions.get(i), RIGHT, 132 + 48 * i, COLUMN, 40);
        section("传送到草坪层", RIGHT, 282, COLUMN, CYAN);
        recess(RIGHT, 314, COLUMN, 112);
        for (int i = 0; i < destinations.size(); i++) {
            place(destinations.get(i), RIGHT + 10 + 104 * (i % 3), 326 + 48 * (i / 3), 94, 40);
        }
        rule(LEFT, 466, 688);
        guide("TAB / ↑↓ 切换  ·  SPACE 开关  ·  ESC 返回暂停", LEFT, 490, 460);
        place(back, 540, 478, 194, 42);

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
            best.requestFocus();
            event.consume();
        }
    }

    private static double center(Node node, boolean horizontal) {
        var bounds = node.getBoundsInParent();
        return horizontal ? bounds.getCenterX() : bounds.getCenterY();
    }
}
