package com.chambyrinth;

import com.chambyrinth.InputRouter.Action;
import com.chambyrinth.PauseButton.Decoration;
import com.chambyrinth.PauseButton.Tier;
import javafx.scene.Cursor;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.text.Font;

import java.util.EnumMap;
import java.util.function.Consumer;

import static com.chambyrinth.InputRouter.Action.*;

final class KeybindPanel extends PauseSubmenu {
    private final EnumMap<Action,PauseButton> rows = new EnumMap<>(Action.class);
    private final Label message = label("",14,"#FFE080");
    private final InputRouter router;
    private final SettingsStore store;
    private final Consumer<Boolean> captureChanged;
    private final Runnable refresh;
    private Action pending;

    KeybindPanel(String font, InputRouter router, SettingsStore store, Consumer<Boolean> captureChanged,
                 Runnable refresh, Runnable back) {
        this(font,router,store,captureChanged,refresh,back,Cursor.HAND);
    }

    KeybindPanel(String font, InputRouter router, SettingsStore store, Consumer<Boolean> captureChanged,
                 Runnable refresh, Runnable back, Cursor hand) {
        super(860,548,128,"键位设置",font);
        this.router = router;
        this.store = store;
        this.captureChanged = captureChanged;
        this.refresh = refresh;
        setId("pause-sub-keybinds");
        section("战斗与交互",44,56,356,"#4BE0F6");
        section("移动与武器",458,56,356,"#FFE080");
        verticalRule(430,62,448);
        row(DASH,"冲刺",44,0);
        row(INTERACT,"交互 / 继续",44,1);
        row(SWITCH_WEAPON,"快切武器",44,2);
        row(DRINK_POTION,"饮用药水",44,3);
        row(BATTLE_SLOT,"绝境转机",44,4);
        row(STORY_JOURNAL,"运粮河手记",44,5);
        row(MAP,"地图",44,6);
        row(MOVE_W,"向上移动",458,0);
        row(MOVE_A,"向左移动",458,1);
        row(MOVE_S,"向下移动",458,2);
        row(MOVE_D,"向右移动",458,3);
        row(WEAPON_1,"手枪",458,4);
        row(WEAPON_2,"霰弹枪",458,5);
        row(WEAPON_3,"冲锋枪",458,6);
        row(WEAPON_4,"狙击枪",458,7);
        place(message,44,406,366,36);
        rule(44,458,770);
        place(new PauseButton("恢复默认键位",font,Tier.BRASS,196,42,Decoration.NONE,null,()->{
            router.resetDefaults();
            store.clearKeyBindings();
            cancelCapture();
            refresh.run();
        }),44,476,196,42);
        place(new PauseButton("返回设置",font,Tier.PRIMARY,186,42,Decoration.ESC,null,()->{
            cancelCapture();
            back.run();
        }),628,476,186,42);
        var buttonFont = Font.font(font,14);
        for (var node : getChildren()) {
            if (node instanceof PauseButton button) {
                button.setFont(buttonFont);
                button.setCursor(hand);
            }
        }
        refreshRows();
        addEventFilter(KeyEvent.KEY_PRESSED,this::capture);
        focusArrows();
    }

    private void row(Action action,String caption,int x,int index) {
        int y = 88+index*46;
        place(label(caption,16,"#E2EEF8"),x,y,140,36);
        var button = new PauseButton("",font,Tier.STANDARD,216,36,Decoration.NONE,null,()->{
            pending = action;
            captureChanged.accept(true);
            refreshRows();
        });
        button.setId("keybind-"+action.name());
        rows.put(action,button);
        place(button,x+140,y,216,36);
    }

    private void refreshRows() {
        rows.forEach((action,button)->{
            button.setText(action == pending ? "请按键… (Esc 取消)" : router.keyLabel(action));
            button.setEffect(action == pending ? new javafx.scene.effect.DropShadow(8,javafx.scene.paint.Color.GOLD) : null);
        });
        message.setText(pending == null ? "选择键位修改，重复按键将自动交换" : "按 Esc 取消此次修改");
    }

    void cancelCapture() {
        pending = null;
        captureChanged.accept(false);
        refreshRows();
    }

    void capture(KeyEvent event) {
        if (pending == null || event.isConsumed()) return;
        event.consume();
        if (event.getCode() == KeyCode.ESCAPE) {
            cancelCapture();
        } else if (router.rebind(pending,event.getCode())) {
            store.saveKeyBindings(router);
            cancelCapture();
            GameSound.MENU.play();
            refresh.run();
        } else {
            message.setText("该按键不可绑定");
        }
    }
}
