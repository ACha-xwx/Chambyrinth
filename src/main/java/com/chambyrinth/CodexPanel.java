package com.chambyrinth;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import java.util.ArrayList;

/** Player-facing discovery catalog. The developer variant exposes text overrides. */
final class CodexPanel extends PauseSubmenu {
    private static final String PAPER="#E2EEF8", MUTED="#8AA6C2", GOLD="#FFE080";
    private final WeaponState weapons;
    private final RunEconomy economy;
    private final boolean editor;
    private final ListView<Entry> entries = new ListView<>();
    private final VBox details = new VBox(12);
    private Entry selected;
    private TextArea editorText;

    private record Entry(String key, String category, String name, String description, boolean unlocked,
                         WeaponMod mod, RunEconomy.Passive passive, WeaponState.Profile weapon) {}

    CodexPanel(WeaponState weapons, RunEconomy economy, String font, Button back, boolean editor, Button save) {
        super(920, 608, 100, editor ? "图鉴文案" : "图鉴", font);
        GameUi.theme(this);
        this.weapons=weapons; this.economy=economy; this.editor=editor;
        setId(editor ? "pause-sub-codex-editor" : "pause-sub-codex");
        var items = entries();
        long unlocked = items.stream().filter(Entry::unlocked).count();
        section((editor ? "编辑条目" : "图鉴") + " · " + unlocked + "/" + items.size(), 42, 58, 300, editor ? "#58E6FF" : GOLD);
        section("条目说明", 366, 58, 512, GOLD);
        recess(366, 86, 512, 434);
        entries.setId("codex-entries");
        entries.getStyleClass().add("codex-list");
        entries.setItems(FXCollections.observableArrayList(items));
        entries.setFixedCellSize(38);
        entries.setCellFactory(view -> new ListCell<>() {
            @Override protected void updateItem(Entry entry, boolean empty) {
                super.updateItem(entry, empty);
                getStyleClass().remove("codex-locked");
                if(empty || entry==null) {
                    setText(null);
                    setAccessibleText(null);
                    return;
                }
                boolean reveal = entry.unlocked || editor;
                if(!entry.unlocked) getStyleClass().add("codex-locked");
                setText((reveal ? entry.name : "????") + "  ·  " + entry.category);
                setFont(Font.font(font,15));
                setAccessibleText(reveal ? entry.name : "未发现条目");
            }
        });
        entries.getSelectionModel().selectedItemProperty().addListener((obs,old,next)->show(next));
        entries.getSelectionModel().selectFirst();
        place(entries, 42, 86, 300, 434);
        details.setPadding(new Insets(18,20,18,20));
        details.setAlignment(Pos.TOP_LEFT);
        var detailScroll=new ScrollPane(details);
        detailScroll.setId("codex-details");
        detailScroll.getStyleClass().add("codex-detail-scroll");
        detailScroll.setFitToWidth(true);
        detailScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        detailScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        detailScroll.setFocusTraversable(false);
        place(detailScroll, 372, 92, 500, 422);
        rule(42, 528, 836);
        if(save!=null) place(save, 470, 540, 194, 40);
        place(back, 684, 540, 194, 40);
        guide("↑ ↓ 选择条目", 42, 550, 300);
        // Let the list and the multiline editor handle their own arrow keys.
    }

    private ArrayList<Entry> entries() {
        var all=new ArrayList<Entry>();
        for(var mod:WeaponMod.values()) all.add(new Entry("mod:"+mod.name(),"配件",mod.name,
                economy.codexDescription(mod),economy.codexUnlocked(mod),mod,null,null));
        for(var passive:RunEconomy.Passive.values()) all.add(new Entry("passive:"+passive.name(),"能力",passive.title,
                economy.codexDescription(passive),economy.codexUnlocked(passive),null,passive,null));
        for(var weapon:WeaponState.WEAPONS) all.add(new Entry("weapon:"+weapon.name(),"枪械",weapon.displayName,
                economy.codexDescription(weapon),economy.codexUnlocked(weapon),null,null,weapon));
        return all;
    }

    private void show(Entry entry) {
        selected=entry;
        editorText=null;
        details.getChildren().clear();
        if(entry==null) return;
        if(!entry.unlocked && !editor) {
            var head = new HBox(14, partBadge(null, 60),
                    new VBox(6, label("未发现", 23, MUTED),
                            label(entry.category + "  ·  待解锁", 14, MUTED)));
            head.setAlignment(Pos.CENTER_LEFT);
            details.getChildren().add(head);
            return;
        }
        Node badge = entry.mod != null ? partBadge(entry.mod, 60)
                : entry.passive != null ? EconomyPanel.passiveBadge(entry.passive, 60)
                : EconomyPanel.weaponBadge(entry.weapon, 60);
        String accent = entry.mod != null ? entry.mod.theme.color
                : entry.passive != null ? EconomyPanel.passiveColor(entry.passive)
                : GOLD;
        var head = new HBox(14, badge,
                new VBox(6, label(entry.name, 23, "#FFF8E0"),
                        label(entry.category + "  ·  " + meta(entry), 14, accent)));
        head.setAlignment(Pos.CENTER_LEFT);
        var divider = new Canvas(448, 2);
        divider.getGraphicsContext2D().setImageSmoothing(false);
        PauseFramePainter.drawRule(divider.getGraphicsContext2D(), 0, 0, 448);
        details.getChildren().addAll(head, divider);
        if(editor) {
            editorText=new TextArea(entry.description);
            editorText.setId("codex-description-editor");
            editorText.getStyleClass().add("codex-editor");
            editorText.setWrapText(true);
            editorText.setPrefRowCount(9);
            editorText.setPrefHeight(236);
            editorText.setMaxWidth(448);
            editorText.setFont(Font.font(font,16));
            details.getChildren().add(editorText);
        } else {
            var effect=label(entry.description,17,PAPER);
            effect.setWrapText(true);
            effect.setLineSpacing(4);
            effect.setMaxWidth(448);
            effect.setMinHeight(Label.USE_PREF_SIZE);
            details.getChildren().add(effect);
        }
        details.getChildren().add(label(entry.unlocked ? "已解锁" : "开发者预览",14,entry.unlocked?"#B0F8E0":GOLD));
    }

    private String meta(Entry entry) {
        if(entry.mod!=null) return entry.mod.quality.label + "  ·  " + entry.mod.slot.name;
        if(entry.passive!=null) return "角色被动";
        return "可装备枪械";
    }

    void saveDescription() {
        if(!editor || selected==null || editorText==null) return;
        if(selected.mod!=null) economy.setCodexDescription(selected.mod,editorText.getText());
        else if(selected.passive!=null) economy.setCodexDescription(selected.passive,editorText.getText());
        else economy.setCodexDescription(selected.weapon,editorText.getText());
        int index = entries.getSelectionModel().getSelectedIndex();
        if (index < 0) return;
        entries.getItems().set(index, entries().get(index));
        entries.getSelectionModel().select(index);
    }
}
