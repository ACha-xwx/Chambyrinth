package com.chambyrinth;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import java.util.ArrayList;

/** Player-facing discovery catalog. The developer variant exposes text overrides. */
final class CodexPanel extends PauseSubmenu {
    private static final String PAPER="#E2EEF8", MUTED="#8AA6C2", GOLD="#FFE080";
    private final WeaponState weapons;
    private final RunEconomy economy;
    private final boolean editor;
    private final ListView<Entry> entries = new ListView<>();
    private final VBox details = new VBox(10);
    private Entry selected;
    private TextArea editorText;

    private record Entry(String key, String category, String name, String description, boolean unlocked,
                         WeaponMod mod, RunEconomy.Passive passive, WeaponState.Profile weapon) {}

    CodexPanel(WeaponState weapons, RunEconomy economy, String font, Button back, boolean editor, Button save) {
        super(920, 608, 100, editor ? "图鉴文案" : "图鉴", font);
        this.weapons=weapons; this.economy=economy; this.editor=editor;
        setId(editor ? "pause-sub-codex-editor" : "pause-sub-codex");
        section(editor ? "编辑条目" : "已发现内容", 42, 60, 300, editor ? "#58E6FF" : GOLD);
        section("条目说明", 366, 60, 512, GOLD);
        entries.setId("codex-entries");
        entries.setItems(FXCollections.observableArrayList(entries()));
        entries.setFixedCellSize(38);
        entries.setCellFactory(view -> new ListCell<>() {
            @Override protected void updateItem(Entry entry, boolean empty) {
                super.updateItem(entry, empty);
                if(empty || entry==null) { setText(null); return; }
                boolean reveal = entry.unlocked || editor;
                setText((reveal ? entry.name : "????") + "  ·  " + entry.category);
                setFont(javafx.scene.text.Font.font(font,15));
                setTextFill(javafx.scene.paint.Color.web(entry.unlocked ? PAPER : MUTED));
                setAccessibleText(reveal ? entry.name : "未发现条目");
            }
        });
        entries.getSelectionModel().selectedItemProperty().addListener((obs,old,next)->show(next));
        entries.getSelectionModel().selectFirst();
        var listScroll=new ScrollPane(entries);
        listScroll.setFitToWidth(true); listScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        listScroll.setStyle("-fx-background: #07111C; -fx-background-color: #07111C;");
        place(listScroll,42,88,300,466);
        details.setPadding(new Insets(18,20,18,20)); details.setAlignment(Pos.TOP_LEFT);
        var detailScroll=new ScrollPane(details);
        detailScroll.setId("codex-details"); detailScroll.setFitToWidth(true);
        detailScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        detailScroll.setStyle("-fx-background: #07111C; -fx-background-color: #07111C;");
        place(detailScroll,366,88,512,466);
        if(save!=null) place(save,470,566,194,40);
        place(back,684,566,194,40);
        guide("↑ ↓ 选择条目",42,566,300);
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
            details.getChildren().addAll(label("尚未发现",24,MUTED),
                    label("在探险中遇到该配件、能力或枪械后解锁。",16,PAPER));
            return;
        }
        boolean reveal = entry.unlocked || editor;
        var head=new HBox(14, entry.mod==null ? partBadge(null,58) : partBadge(entry.mod,58),
                new VBox(6,label(reveal ? entry.name : "????",23,"#FFF8E0"),
                        label(entry.category + "  ·  " + meta(entry),14,entry.mod==null?GOLD:entry.mod.theme.color)));
        head.setAlignment(Pos.CENTER_LEFT); details.getChildren().add(head);
        if(editor) {
            editorText=new TextArea(entry.description);
            editorText.setId("codex-description-editor"); editorText.setWrapText(true);
            editorText.setPrefRowCount(10); editorText.setFont(javafx.scene.text.Font.font(font,16));
            details.getChildren().add(editorText);
        } else {
            var effect=label(entry.description,17,PAPER);
            effect.setWrapText(true); effect.setLineSpacing(4); effect.setMaxWidth(450);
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
