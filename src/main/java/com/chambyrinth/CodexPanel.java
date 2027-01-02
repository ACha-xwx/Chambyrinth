package com.chambyrinth;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.BorderStrokeStyle;
import javafx.scene.layout.BorderWidths;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Player-facing discovery catalog. The developer variant exposes text overrides. */
final class CodexPanel extends PauseSubmenu {
    private static final String PAPER="#E2EEF8", GOLD="#FFE080";
    private static final String SEAL_TITLE="#9BB4CC", SEAL_SUB="#6F8CA8", SEAL_COPY="#C2D8EC", SEAL_TAG="#70859A";
    private static final Color WELL_BG = Color.web("#09131F");
    private static final Color WELL_SHADOW = Color.web("#050B13");
    private static final Color SIL_CORE = Color.web("#0D1C2E");
    private static final Color SIL_INNER = Color.web("#162B44");
    private static final Color SIL_RIM = Color.web("#26415E");
    private static final Color SOLID_MID = Color.web("#1D3550");
    private static final Color SOLID_HI = Color.web("#2B4B6E");
    private static final Image STOCK = EconomyPanel.icon(0, 24).getImage();
    private static final Map<String, WritableImage> SILHOUETTES = new HashMap<>();
    private final WeaponState weapons;
    private final RunEconomy economy;
    private final boolean editor;
    private final PlayerProfile profile;
    private final InputRouter router;
    private final List<Entry> allItems;
    private final Label counter = label("", 14, GOLD);
    private final ArrayList<Button> filters = new ArrayList<>();
    private final ScrollPane detailScroll = new ScrollPane();
    private final ListView<Entry> entries = new ListView<>();
    private final VBox details = new VBox(12);
    private Entry selected;
    private TextArea editorText;
    private PauseButton equip;
    private DeveloperLoadout preset;
    private final Label preview=label("",15,"#8FEAF4");
    private Runnable loadoutChanged=()->{};

    void onLoadoutChanged(Runnable action) { loadoutChanged=action; }

    private void equipPreset() {
        if (!editor || preset==null) return;
        preset.apply(weapons);
        loadoutChanged.run();
        preview.setText("已装配  "+preset.preview());
        preview.setTextFill(Color.web("#B0F8E0"));
    }

    private record Entry(String key, String category, String name, String description, boolean unlocked,
                         WeaponMod mod, RunEconomy.Passive passive, WeaponState.Profile weapon, SwitchCombo.Skill skill, WeaponMod.Theme theme) {
        Entry(String key, String category, String name, String description, boolean unlocked,
              WeaponMod mod, RunEconomy.Passive passive, WeaponState.Profile weapon) {
            this(key,category,name,description,unlocked,mod,passive,weapon,null,null);
        }

        Entry withDescription(String text) {
            return new Entry(key,category,name,text,unlocked,mod,passive,weapon,skill,theme);
        }
    }

    CodexPanel(WeaponState weapons, RunEconomy economy, String font, Button back, boolean editor, Button save) {
        this(weapons,economy,font,back,editor,save,null);
    }

    CodexPanel(WeaponState weapons, RunEconomy economy, String font, Button back, boolean editor, Button save,
               PlayerProfile profile) {
        this(weapons,economy,font,back,editor,save,profile,new InputRouter(null));
    }

    CodexPanel(WeaponState weapons, RunEconomy economy, String font, Button back, boolean editor, Button save,
               PlayerProfile profile, InputRouter router) {
        super(920, 608, 100, editor ? "开发者图鉴" : "图鉴", font);
        GameUi.theme(this);
        this.profile=profile;
        this.router=router;
        this.weapons=weapons; this.economy=economy; this.editor=editor;
        setId(editor ? "pause-sub-codex-editor" : "pause-sub-codex");
        allItems = entries();
        place(entries, 42, 86, 300, 434);
        counter.setId("codex-count");
        place(counter,42,55,132,26);
        int x = 182;
        for (String category : new String[]{"全部","配件","能力","枪械","快切战技","流派共鸣","联动","绝境转机"}) {
            var button = new Button(category);
            button.setFont(Font.font(font,14));
            GameUi.bindActionSound(button);
            button.getStyleClass().add("codex-tab");
            button.setOnAction(event -> filter(category));
            filters.add(button);
            int width = category.length()==2 ? 68 : 98;
            place(button,x,53,width,28);
            x += width+8;
        }
        recess(366, 86, 512, 434);
        entries.setId("codex-entries");
        entries.getStyleClass().add("codex-list");
        entries.setFixedCellSize(38);
        entries.setCellFactory(view -> new ListCell<>() {
            private final Canvas icon = new Canvas(10, 12);
            {
                icon.setMouseTransparent(true);
                setGraphicTextGap(8);
            }
            @Override protected void updateItem(Entry entry, boolean empty) {
                super.updateItem(entry, empty);
                getStyleClass().remove("codex-locked");
                if(empty || entry==null) {
                    setText(null);
                    setGraphic(null);
                    setAccessibleText(null);
                    return;
                }
                boolean reveal = entry.unlocked || editor;
                if(!entry.unlocked) getStyleClass().add("codex-locked");
                GraphicsContext g = icon.getGraphicsContext2D();
                g.setImageSmoothing(false);
                g.clearRect(0, 0, 10, 12);
                if (entry.unlocked) drawDiamondIcon(g, Color.web(accent(entry)));
                else drawLock(g, 0, 0, false);
                setGraphic(icon);
                setText((reveal ? entry.name : "????") + "  " + entry.category);
                setFont(Font.font(font,15));
                setAccessibleText(reveal ? entry.name : "未发现条目");
            }
        });
        entries.getSelectionModel().selectedItemProperty().addListener((obs, old, next) -> {
            // Saving a description replaces the entry without changing the selected row.
            if (old != null && next != null && !old.key().equals(next.key())) GameSound.MENU.play();
            show(next);
        });
        if (editor) {
            equip=new PauseButton("一键装配",font,PauseButton.Tier.DEV,194,40,
                    PauseButton.Decoration.NONE,weapons,this::equipPreset);
            equip.setId("codex-equip");
            equip.setFont(Font.font(font,14));
            place(equip,256,540,194,40);
            preview.setId("codex-loadout-preview");
        }
        filter("全部");
        details.setPadding(new Insets(18,20,18,20));
        details.setAlignment(Pos.TOP_LEFT);
        detailScroll.setContent(details);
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
        guide("↑ ↓ 选择条目", 42, 550, 200);
        // Let the list and the multiline editor handle their own arrow keys.
    }

    void showTurnaround() { filter("绝境转机"); }

    private void filter(String category) {
        var rows = allItems.stream().filter(e -> category.equals("全部") || category.equals(e.category)).toList();
        counter.setText(editor ? "可编辑 " + rows.size() + " 项"
                : "已收录 " + rows.stream().filter(Entry::unlocked).count() + "/" + rows.size());
        for (var button : filters) {
            button.getStyleClass().remove("codex-tab-active");
            if (category.equals(button.getText())) button.getStyleClass().add("codex-tab-active");
        }
        entries.getSelectionModel().clearSelection();
        entries.getItems().setAll(rows);
        entries.getSelectionModel().selectFirst();
        entries.scrollTo(0);
    }

    private ArrayList<Entry> entries() {
        var all=new ArrayList<Entry>();
        for(var mod:WeaponMod.values()) if (editor || mod.availableInDemo()) all.add(new Entry("mod:"+mod.name(),"配件",mod.name,
                economy.codexDescription(mod),economy.codexUnlocked(mod),mod,null,null));
        for(var passive:RunEconomy.Passive.values()) all.add(new Entry("passive:"+passive.name(),"能力",passive.title,
                economy.codexDescription(passive),economy.codexUnlocked(passive),null,passive,null));
        for(var weapon:WeaponState.WEAPONS) all.add(new Entry("weapon:"+weapon.name(),"枪械",weapon.displayName,
                economy.codexDescription(weapon),economy.codexUnlocked(weapon),null,null,weapon));
        for (var skill : SwitchCombo.Skill.values()) {
            String key = "combo:"+skill.name();
            all.add(new Entry(key,"快切战技",skill.title,economy.manualDescription(key,CombatManual.technique(skill,router.keyLabel(InputRouter.Action.SWITCH_WEAPON))),
                    profile != null && profile.switchCombos.contains(skill),null,null,null,skill,null));
        }
        for (var theme : WeaponMod.Theme.values()) {
            String key = "theme:"+theme.name();
            all.add(new Entry(key,"流派共鸣",theme.name,economy.manualDescription(key,CombatManual.resonance(theme)),
                    economy.resonance(theme) || profile != null && profile.resonances.contains(theme),null,null,null,null,theme));
        }
        for (var link:ModLink.values()) {
            String key="link:"+link.name();
            String text=(link.parts.size()==3?"同枪三件":"双件可跨枪")+"："+link.recipe()+"\n\n"+link.effect;
            all.add(new Entry(key,"联动",link.title,economy.manualDescription(key,text),
                    profile!=null && profile.modLinks.contains(link),null,null,null));
        }
        all.add(new Entry("turnaround","绝境转机","绝境转机指南",
                economy.manualDescription("turnaround",CombatManual.turnaround(router.bracketKey(InputRouter.Action.BATTLE_SLOT))),true,null,null,null));
        return all;
    }

    private void show(Entry entry) {
        detailScroll.setVvalue(0);
        selected=entry;
        editorText=null;
        details.getChildren().clear();
        preset=null;
        if (editor) {
            if (entry!=null && entry.skill!=null) preset=DeveloperLoadout.technique(weapons,entry.skill);
            else if (entry!=null && entry.key.startsWith("link:"))
                preset=DeveloperLoadout.recipe(weapons,ModLink.valueOf(entry.key.substring(5)));
            equip.setVisible(preset!=null);
        }
        if(entry==null) return;
        if(!entry.unlocked && !editor) {
            var badge = lockedBadge(entry, 60);
            badge.setId("codex-locked-badge");
            var head = new HBox(14, badge,
                    new VBox(6, label("未发现", 23, SEAL_TITLE),
                            label(entry.category + "  待解锁", 14, SEAL_SUB)));
            head.setAlignment(Pos.CENTER_LEFT);
            details.getChildren().addAll(head, divider(), unlockClueCard(entry), label("尚未收录", 14, SEAL_TAG));
            return;
        }
        Node badge = entry.key.startsWith("link:") ? partBadge(ModLink.valueOf(entry.key.substring(5)).parts.getFirst(),60)
                : entry.mod != null ? partBadge(entry.mod, 60)
                : entry.passive != null ? EconomyPanel.passiveBadge(entry.passive, 60)
                : entry.weapon != null ? EconomyPanel.weaponBadge(entry.weapon, 60)
                : CombatManual.badge(entry.skill,entry.theme);
        String accent = accent(entry);
        Node subHead;
        if (entry.mod != null) {
            String qColor = switch (entry.mod.quality) {
                case TOP -> "#FFE080";
                case RARE -> "#58E6FF";
                case COMMON -> "#ADC5DA";
                case FLAWED -> "#FF869C";
            };
            var tags = new HBox(6,
                    statusPill(entry.mod.quality.label, qColor, "#0D1A25", qColor),
                    statusPill(entry.mod.theme.name, entry.mod.theme.color, "#0D1A25", entry.mod.theme.color),
                    statusPill(entry.mod.slot.name + "槽", "#CFE2F0", "#0F202C", "#52739B"));
            if (!entry.mod.weaponLabel().isEmpty()) {
                tags.getChildren().add(statusPill(entry.mod.weaponLabel(), GOLD, "#0D1A25", "#845A20"));
            }
            tags.setAlignment(Pos.CENTER_LEFT);
            subHead = tags;
        } else {
            subHead = label(entry.category + "  " + meta(entry), 14, accent);
        }
        var head = new HBox(14, badge,
                new VBox(6, label(entry.name, 23, "#FFF8E0"), subHead));
        head.setAlignment(Pos.CENTER_LEFT);
        details.getChildren().addAll(head, divider());
        if(editor) {
            if (preset!=null) {
                preview.setText(preset.preview());
                preview.setTextFill(Color.web("#8FEAF4"));
                equip.setAccessibleHelp(preset.preview());
                var info=new VBox(4,preview,label(preset.note(),13,SEAL_COPY));
                details.getChildren().add(info);
            }
            editorText=new TextArea(entry.description);
            editorText.setId("codex-description-editor");
            editorText.getStyleClass().add("codex-editor");
            editorText.setWrapText(true);
            editorText.setPrefRowCount(9);
            editorText.setPrefHeight(preset==null ? 236 : 176);
            editorText.setMaxWidth(448);
            editorText.setFont(Font.font(font,16));
            details.getChildren().add(editorText);
        } else if (economy.manualDescription(entry.key, null) != null) {
            details.getChildren().add(manualCard(entry.category, GOLD, "#D6A03E", entry.description, null, null));
        } else if (entry.skill != null) {
            addSwitchComboCards(entry.skill);
        } else if (entry.theme != null) {
            addResonanceCards(entry.theme);
        } else if ("turnaround".equals(entry.key)) {
            addTurnaroundCards();
        } else {
            var effect=label(entry.description,17,PAPER);
            effect.setWrapText(true);
            effect.setLineSpacing(4);
            effect.setMaxWidth(448);
            effect.setMinHeight(Label.USE_PREF_SIZE);
            details.getChildren().add(effect);
        }
        details.getChildren().add(statusPill(entry.unlocked ? "已解锁" : "开发者预览",
                entry.unlocked ? "#B0F8E0" : GOLD,
                entry.unlocked ? "#102822" : "#292112",
                entry.unlocked ? "#3C8870" : "#D6A03E"));
    }

    private void addSwitchComboCards(SwitchCombo.Skill skill) {
        var triggerCard = manualCard("触发窗口", "#58E6FF", "#284A66",
                CombatManual.route(skill,router.keyLabel(InputRouter.Action.SWITCH_WEAPON)) + "。", CombatManual.timing(skill) + CombatManual.SWITCH_COOLDOWN, "#B8E6D0");
        var normalCard = manualCard("普通派生", "#ADC5DA", "#365280",
                CombatManual.effectText(skill, false), null, null);
        var perfectCard = manualCard("完美派生", GOLD, "#D6A03E",
                CombatManual.effectText(skill, true), null, null);
        details.getChildren().addAll(triggerCard, normalCard, perfectCard);
        details.getChildren().add(manualCard("配件联动", "#58E6FF", "#284A66",
                CombatManual.attachment(skill), null, null));
        if (skill.from == null) {
            details.getChildren().add(manualCard("弹反时机提示", "#58E6FF", "#284A66",
                    "右键举盾后 0.07s 内完美弹反，0.15s 内普通弹反。盾条不足仍可抢救弹反，破盾后恢复需 7s。", null, null));
        }
    }

    private void addResonanceCards(WeaponMod.Theme theme) {
        var mods = CombatManual.resonanceMods(theme);
        details.getChildren().addAll(
                manualCard("激活条件", GOLD, "#845A20", "单把武器集齐 3 件同流派配件即可激活。", null, null),
                manualCard("共鸣效果", theme.color, theme.color, theme.resonanceEffect, null, null));
        var chips = new FlowPane(6, 6);
        chips.setPrefWrapLength(416);
        for (var mod : mods) {
            var chip = label(mod.name, 13, PAPER);
            chip.setMinWidth(Region.USE_PREF_SIZE);
            chip.setPadding(new Insets(2, 7, 2, 7));
            chip.setStyle("-fx-background-color: #0E1B28; -fx-border-color: " + theme.color + "; -fx-border-width: 2;"
                    + " -fx-effect: dropshadow(one-pass-box, #050a14, 0, 1, 1, 1);");
            chips.getChildren().add(chip);
        }
        var poolHead = label("可用配件（" + mods.size() + " 件）", 13, theme.color);
        var poolCard = new VBox(8, poolHead, chips);
        poolCard.setPadding(new Insets(10, 12, 10, 12));
        poolCard.setMaxWidth(448);
        poolCard.setPrefWidth(448);
        poolCard.setStyle("-fx-background-color: #0A1522; -fx-border-color: #243A56; -fx-border-width: 2;");
        details.getChildren().add(poolCard);
    }

    private void addTurnaroundCards() {
        String slotKey = router.bracketKey(InputRouter.Action.BATTLE_SLOT);
        details.getChildren().add(manualCard("充能与发动", GOLD, "#D6A03E",
                "1 血 0 盾击杀 +20，其他 ≤2 血击杀 +5。完美弹反 +10（每房最多 2 次），5 秒内机关连杀 +10。",
                "满 100 后战斗中按 " + slotKey + " 发动，受击降至 1 血时自动触发。", "#FFE6B2"));
        var resultsBox = new VBox(6);
        resultsBox.setMaxWidth(448);
        resultsBox.setPrefWidth(448);
        for (var result : BattleSlot.Result.values()) {
            String color = result == BattleSlot.Result.MIXED ? "#ADC5DA" : result.theme.color;
            var title = label(result.title, 14, color);
            title.setMinWidth(Region.USE_PREF_SIZE);
            var dur = statusPill(result.seconds == 0 ? "保底" : (int) result.seconds + "s",
                    color, "#0D1A25", color);
            var head = new HBox(8, title, dur);
            head.setAlignment(Pos.CENTER_LEFT);
            var body = label(result.effect, 14, PAPER);
            body.setWrapText(true);
            body.setLineSpacing(2);
            body.setMaxWidth(416);
            body.setMinHeight(Label.USE_PREF_SIZE);
            var row = new VBox(4, head, body);
            row.setPadding(new Insets(7, 10, 7, 12));
            row.setMaxWidth(448);
            row.setPrefWidth(448);
            row.setStyle("-fx-background-color: #0B1624; -fx-border-color: #243A56 #243A56 #243A56 " + color
                    + "; -fx-border-width: 2 2 2 4;");
            resultsBox.getChildren().add(row);
        }
        details.getChildren().add(resultsBox);
    }

    private VBox manualCard(String heading, String titleColor, String leftAccent,
                            String body, String subline, String subColor) {
        var tag = label(heading, 12, titleColor);
        tag.setMinWidth(Region.USE_PREF_SIZE);
        var copy = label(body, 15, PAPER);
        copy.setWrapText(true);
        copy.setLineSpacing(3);
        copy.setMaxWidth(416);
        copy.setMinHeight(Label.USE_PREF_SIZE);
        var card = new VBox(5, tag, copy);
        if (subline != null) {
            var sub = label(subline, 13, subColor);
            sub.setWrapText(true);
            sub.setMaxWidth(416);
            sub.setMinHeight(Label.USE_PREF_SIZE);
            card.getChildren().add(sub);
        }
        card.setPadding(new Insets(9, 12, 9, 12));
        card.setMaxWidth(448);
        card.setPrefWidth(448);
        card.setStyle("-fx-background-color: #0A1522; -fx-border-color: #243A56 #243A56 #243A56 " + leftAccent
                + "; -fx-border-width: 2 2 2 4;");
        return card;
    }

    private Label statusPill(String text, String textColor, String bg, String border) {
        var pill = label(text, 12, textColor);
        pill.setMinWidth(Region.USE_PREF_SIZE);
        pill.setPadding(new Insets(1, 7, 1, 7));
        pill.setStyle("-fx-background-color: " + bg + "; -fx-border-color: " + border + "; -fx-border-width: 2;"
                + " -fx-effect: dropshadow(one-pass-box, #050a14, 0, 1, 1, 1);");
        return pill;
    }

    private String meta(Entry entry) {
        if(entry.mod!=null) return entry.mod.quality.label + "  " + entry.mod.slot.name + "槽";
        if(entry.passive!=null) return "角色被动";
        if (entry.skill != null) return entry.skill.from == null ? "弹反派生" : "切枪派生";
        if (entry.theme != null) return "三件套";
        return entry.weapon != null ? "可装备枪械" : "战斗手册";
    }

    private static String accent(Entry entry) {
        return entry.mod != null ? entry.mod.theme.color
                : entry.passive != null ? EconomyPanel.passiveColor(entry.passive)
                : entry.theme != null ? entry.theme.color : GOLD;
    }

    private static Canvas divider() {
        var divider = new Canvas(448, 2);
        divider.getGraphicsContext2D().setImageSmoothing(false);
        PauseFramePainter.drawRule(divider.getGraphicsContext2D(), 0, 0, 448);
        return divider;
    }

    private VBox unlockClueCard(Entry entry) {
        var tag = label("解锁途径", 12, SEAL_SUB);
        var clue = label(unlockClue(entry), 16, SEAL_COPY);
        clue.setWrapText(true);
        clue.setLineSpacing(4);
        clue.setMaxWidth(416);
        clue.setMinHeight(Label.USE_PREF_SIZE);
        var card = new VBox(6, tag, clue);
        card.setId("codex-unlock-clue");
        card.setPadding(new Insets(12, 14, 12, 14));
        card.setMaxWidth(448);
        card.setPrefWidth(448);
        card.setBackground(new Background(new BackgroundFill(Color.web("#0A1522"), CornerRadii.EMPTY, Insets.EMPTY)));
        card.setBorder(new Border(new BorderStroke(
                Color.web("#243A56"), Color.web("#243A56"), Color.web("#243A56"), Color.web("#587BA3"),
                BorderStrokeStyle.SOLID, BorderStrokeStyle.SOLID, BorderStrokeStyle.SOLID, BorderStrokeStyle.SOLID,
                CornerRadii.EMPTY, new BorderWidths(2), Insets.EMPTY)));
        return card;
    }

    private String unlockClue(Entry entry) {
        if (entry.key.startsWith("link:")) return "搭配不同配件，在战斗中触发隐藏效果后解锁。";
        if (entry.mod != null) return "在工坊改枪机、宝箱或事件房中遭遇后解锁";
        if (entry.passive != null) return "在能力台出现后解锁";
        if (entry.skill != null) return CombatManual.route(entry.skill,router.keyLabel(InputRouter.Action.SWITCH_WEAPON))+"即可解锁。";
        if (entry.theme != null) return "单把武器集齐 3 件「"+entry.theme.name+"」流派配件激活共鸣后解锁";
        return "开箱发现该武器后解锁";
    }

    private static Canvas lockedBadge(Entry entry, int size) {
        Canvas badge = WorkshopFramePainter.partBadge(null, size);
        GraphicsContext g = badge.getGraphicsContext2D();
        g.setImageSmoothing(false);
        // Replace the generic placeholder diamond with a deep sealed recess for the silhouette.
        WorkshopFramePainter.fillOctagon(g, 6, 6, size - 6, size - 6, 4, WELL_BG);
        g.setFill(WELL_SHADOW);
        g.fillRect(10, 6, size - 20, 2);

        WritableImage sil = entrySilhouette(entry);
        int sw = (int) Math.round(sil.getWidth()), sh = (int) Math.round(sil.getHeight());
        if (sw > 1 || sh > 1) {
            int max = size - 12;
            int maxScale = entry.weapon != null || entry.skill != null ? 4 : 2;
            int w, h;
            if (sw > max || sh > max) {
                double down = Math.min((double) max / sw, (double) max / sh);
                w = Math.max(1, (int) Math.round(sw * down));
                h = Math.max(1, (int) Math.round(sh * down));
            } else {
                int scale = Math.max(1, Math.min(maxScale, Math.min(max / sw, max / sh)));
                w = sw * scale;
                h = sh * scale;
            }
            g.drawImage(sil, (size - w) / 2, (size - h) / 2, w, h);
        }
        if (entry.skill != null && entry.skill.from == null) CombatManual.shield(g, SIL_RIM);
        drawLock(g, size - 16, size - 18, true);
        return badge;
    }

    private static WritableImage entrySilhouette(Entry entry) {
        if (entry.mod != null) {
            return SILHOUETTES.computeIfAbsent("mod:" + entry.mod.ordinal(), k -> {
                Image icon = ModArt.icon(entry.mod);
                return silhouette(icon, 0, 0, (int) Math.round(icon.getWidth()), (int) Math.round(icon.getHeight()));
            });
        }
        if (entry.passive != null) {
            return SILHOUETTES.computeIfAbsent("passive:" + entry.passive.icon,
                    k -> silhouette(STOCK, entry.passive.icon * 24, 0, 24, 24));
        }
        if (entry.key.startsWith("link:")) return silhouette(AttachmentIcons.PRISM,0,0,7,7);
        return SILHOUETTES.computeIfAbsent(entry.key, k -> {
            Image sprite = entry.theme != null ? ModArt.themeIcon(entry.theme)
                    : PixelArt.weaponSprite(entry.skill == null ? entry.weapon : entry.skill.to);
            return silhouette(sprite, 0, 0, (int) Math.round(sprite.getWidth()), (int) Math.round(sprite.getHeight()));
        });
    }

    static WritableImage silhouette(Image source, int sx, int sy, int sw, int sh) {
        PixelReader reader = source == null ? null : source.getPixelReader();
        if (reader == null || sw <= 0 || sh <= 0) return new WritableImage(1, 1);
        int iw = (int) Math.round(source.getWidth()), ih = (int) Math.round(source.getHeight());
        int x0 = Math.max(0, sx), y0 = Math.max(0, sy);
        int w = Math.min(sw, iw - x0), h = Math.min(sh, ih - y0);
        if (w <= 0 || h <= 0) return new WritableImage(1, 1);

        int minX = w, minY = h, maxX = -1, maxY = -1, opaque = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if ((reader.getArgb(x0 + x, y0 + y) >>> 24) > 0) {
                    opaque++;
                    if (x < minX) minX = x;
                    if (y < minY) minY = y;
                    if (x > maxX) maxX = x;
                    if (y > maxY) maxY = y;
                }
            }
        }
        if (maxX < minX) return new WritableImage(1, 1);

        int bx = x0 + minX, by = y0 + minY;
        int bw = maxX - minX + 1, bh = maxY - minY + 1;
        // Solid-backdrop skill tiles (such as stock.png tiles 7/8/9) fill >=90% of their opaque box.
        boolean solidBg = opaque * 10 >= bw * bh * 9 && bw >= 16 && bh >= 16;
        return solidBg
                ? solidSilhouette(reader, bx, by, bw, bh)
                : transparentSilhouette(reader, bx, by, bw, bh);
    }

    private static WritableImage solidSilhouette(PixelReader reader, int bx, int by, int bw, int bh) {
        int[] rs = new int[bw * bh], gs = new int[bw * bh], bs = new int[bw * bh];
        int n = 0;
        for (int y = 0; y < bh; y++) {
            for (int x = 0; x < bw; x++) {
                if (x >= 2 && x < bw - 2 && y >= 2 && y < bh - 2) continue;
                int argb = reader.getArgb(bx + x, by + y);
                if ((argb >>> 24) == 0) continue;
                rs[n] = (argb >>> 16) & 0xFF;
                gs[n] = (argb >>> 8) & 0xFF;
                bs[n] = argb & 0xFF;
                n++;
            }
        }
        Arrays.sort(rs, 0, n);
        Arrays.sort(gs, 0, n);
        Arrays.sort(bs, 0, n);
        int bgR = n == 0 ? 0 : rs[n / 2];
        int bgG = n == 0 ? 0 : gs[n / 2];
        int bgB = n == 0 ? 0 : bs[n / 2];

        var out = new WritableImage(bw, bh);
        PixelWriter writer = out.getPixelWriter();
        for (int y = 0; y < bh; y++) {
            for (int x = 0; x < bw; x++) {
                int argb = reader.getArgb(bx + x, by + y);
                if ((argb >>> 24) == 0) continue;
                int dr = ((argb >>> 16) & 0xFF) - bgR;
                int dg = ((argb >>> 8) & 0xFF) - bgG;
                int db = (argb & 0xFF) - bgB;
                int distSq = dr * dr + dg * dg + db * db;
                if (distSq >= 160 * 160) writer.setColor(x, y, SOLID_HI);
                else if (distSq >= 100 * 100) writer.setColor(x, y, SOLID_MID);
            }
        }
        return out;
    }

    private static WritableImage transparentSilhouette(PixelReader reader, int bx, int by, int bw, int bh) {
        boolean[][] mask = new boolean[bh][bw];
        int[] lums = new int[bw * bh];
        int count = 0;
        for (int y = 0; y < bh; y++) {
            for (int x = 0; x < bw; x++) {
                int argb = reader.getArgb(bx + x, by + y);
                if ((argb >>> 24) == 0) continue;
                mask[y][x] = true;
                int r = (argb >>> 16) & 0xFF, g = (argb >>> 8) & 0xFF, b = argb & 0xFF;
                lums[count++] = 299 * r + 587 * g + 114 * b;
            }
        }
        Arrays.sort(lums, 0, count);
        int minLum = count == 0 ? 0 : lums[0];
        int hiLum = count == 0 ? 0 : lums[(int) (count * 0.72)];

        int pw = bw + 2, ph = bh + 2;
        var out = new WritableImage(pw, ph);
        PixelWriter writer = out.getPixelWriter();
        for (int py = 0; py < ph; py++) {
            for (int px = 0; px < pw; px++) {
                int sx = px - 1, sy = py - 1;
                if (opaqueAt(mask, sx, sy)) {
                    int argb = reader.getArgb(bx + sx, by + sy);
                    int r = (argb >>> 16) & 0xFF, g = (argb >>> 8) & 0xFF, b = argb & 0xFF;
                    int lum = 299 * r + 587 * g + 114 * b;
                    writer.setColor(px, py, lum >= hiLum && hiLum > minLum ? SIL_INNER : SIL_CORE);
                } else if (opaqueAt(mask, sx - 1, sy) || opaqueAt(mask, sx + 1, sy)
                        || opaqueAt(mask, sx, sy - 1) || opaqueAt(mask, sx, sy + 1)) {
                    writer.setColor(px, py, SIL_RIM);
                }
            }
        }
        return out;
    }

    private static boolean opaqueAt(boolean[][] mask, int x, int y) {
        return y >= 0 && y < mask.length && x >= 0 && x < mask[0].length && mask[y][x];
    }

    static void drawLock(GraphicsContext g, int x, int y, boolean brass) {
        Color shackleHi = Color.web(brass ? "#9CB4CE" : "#8AA4C0");
        Color shackleLo = Color.web(brass ? "#647E9C" : "#5F7996");
        Color bodyTop = Color.web(brass ? "#E6BE68" : "#7894B2");
        Color bodyMid = Color.web(brass ? "#C48F3A" : "#5B7694");
        Color bodyDark = Color.web(brass ? "#7D541E" : "#3A516C");
        Color ink = Color.web("#050A14");
        if (brass) {
            g.setFill(ink);
            g.fillRect(x + 2, y - 2, 6, 2);
            g.fillRect(x, y, 10, 4);
            g.fillRect(x - 2, y + 4, 14, 8);
            g.fillRect(x, y + 12, 10, 2);
        }
        g.setFill(shackleHi);
        g.fillRect(x + 2, y, 6, 2);
        g.setFill(shackleLo);
        g.fillRect(x + 2, y + 2, 2, 2);
        g.fillRect(x + 6, y + 2, 2, 2);
        g.setFill(bodyTop);
        g.fillRect(x, y + 4, 8, 2);
        g.setFill(bodyMid);
        g.fillRect(x + 8, y + 4, 2, 2);
        g.fillRect(x, y + 6, 8, 4);
        g.setFill(bodyDark);
        g.fillRect(x + 8, y + 6, 2, 4);
        g.fillRect(x, y + 10, 10, 2);
        g.setFill(ink);
        g.fillRect(x + 4, y + 6, 2, 4);
    }

    static void drawTrimmedCrisp(GraphicsContext g, Image image, int boxX, int boxY, int boxW, int boxH, int maxScale) {
        if (image == null || boxW <= 0 || boxH <= 0) return;
        PixelReader reader = image.getPixelReader();
        int iw = (int) Math.round(image.getWidth()), ih = (int) Math.round(image.getHeight());
        if (iw <= 0 || ih <= 0) return;
        int minX = 0, minY = 0, maxX = iw - 1, maxY = ih - 1;
        if (reader != null) {
            minX = iw; minY = ih; maxX = -1; maxY = -1;
            for (int y = 0; y < ih; y++) {
                for (int x = 0; x < iw; x++) {
                    if ((reader.getArgb(x, y) >>> 24) > 0) {
                        if (x < minX) minX = x;
                        if (y < minY) minY = y;
                        if (x > maxX) maxX = x;
                        if (y > maxY) maxY = y;
                    }
                }
            }
            if (maxX < minX) return;
        }
        int sw = maxX - minX + 1, sh = maxY - minY + 1;
        int dw, dh;
        if (sw > boxW || sh > boxH) {
            double down = Math.min((double) boxW / sw, (double) boxH / sh);
            dw = Math.max(1, (int) Math.round(sw * down));
            dh = Math.max(1, (int) Math.round(sh * down));
        } else {
            int scale = Math.max(1, Math.min(maxScale, Math.min(boxW / sw, boxH / sh)));
            dw = sw * scale;
            dh = sh * scale;
        }
        g.setImageSmoothing(false);
        g.drawImage(image, minX, minY, sw, sh, boxX + (boxW - dw) / 2, boxY + (boxH - dh) / 2, dw, dh);
    }

    private static void drawDiamondIcon(GraphicsContext g, Color accent) {
        g.setFill(accent);
        g.fillRect(4, 2, 2, 8);
        g.fillRect(2, 4, 6, 4);
        g.fillRect(1, 5, 8, 2);
        g.setFill(Color.web("#F4FCFF", .75));
        g.fillRect(4, 5, 2, 2);
    }

    void saveDescription() {
        if(!editor || selected==null || editorText==null) return;
        int index = entries.getSelectionModel().getSelectedIndex();
        if (index < 0) return;
        String text = editorText.getText();
        if (selected.mod != null) economy.setCodexDescription(selected.mod,text);
        else if (selected.passive != null) economy.setCodexDescription(selected.passive,text);
        else if (selected.weapon != null) economy.setCodexDescription(selected.weapon,text);
        else economy.setManualDescription(selected.key,text);

        // A category tab has its own row numbers. Keep the master list in sync when saving.
        var updated = selected.withDescription(text);
        allItems.set(allItems.indexOf(selected),updated);
        entries.getItems().set(index,updated);
        entries.getSelectionModel().select(index);
    }
}
