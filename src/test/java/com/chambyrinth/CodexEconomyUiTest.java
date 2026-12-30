package com.chambyrinth;

import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Labeled;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class CodexEconomyUiTest {
    @Test void codexOpensWithKeyboardFocusOnEntriesBeforeTabs() throws Exception {
        var scene = new java.util.concurrent.atomic.AtomicReference<Scene>();
        runFx(() -> {
            var guns = new WeaponState();
            var economy = new RunEconomy(7,new PlayerVitals(guns),guns,n->{});
            var panel = new CodexPanel(guns,economy,pixelFont(),new Button("返回"),false,null);
            scene.set(new Scene(new StackPane(panel),1280,720));
            scene.get().getRoot().applyCss();
            scene.get().getRoot().layout();
            GameUi.focusFirst(panel);
            return null;
        });
        // focusFirst posts its request to the next FX turn.
        runFx(() -> {
            assertSame(scene.get().lookup("#codex-entries"),scene.get().getFocusOwner());
            assertEquals(8,scene.get().getRoot().lookupAll(".codex-tab").size());
            assertEquals("全部",((Button)scene.get().lookup(".codex-tab-active")).getText());
            return null;
        });
    }

    @Test void combatManualFiltersPreservePrefixAndRevealOnlyDiscoveredEffects() throws Exception {
        runFx(() -> {
            var guns = new WeaponState();
            var economy = new RunEconomy(7,new PlayerVitals(guns),guns,n->{});
            var profile = new PlayerProfile();
            int mods = (int) java.util.Arrays.stream(WeaponMod.values()).filter(WeaponMod::availableInDemo).count(), passives = RunEconomy.Passive.values().length;
            int prefix = mods+passives+4;
            int manualEntries = SwitchCombo.Skill.values().length + WeaponMod.Theme.values().length
                    + ModLink.values().length + 1;
            var root = new StackPane();
            new Scene(root,1280,720);
            GameUi.theme(root);
            for (boolean known : new boolean[]{false,true}) {
                if (known) {
                    profile.modLinks.addAll(List.of(ModLink.values()));
                    profile.switchCombos.addAll(List.of(SwitchCombo.Skill.values()));
                    profile.resonances.addAll(List.of(WeaponMod.Theme.values()));
                }
                var panel = new CodexPanel(guns,economy,pixelFont(),new Button("返回"),false,null,profile);
                root.getChildren().setAll(panel);
                root.applyCss();
                root.layout();
                var list = (ListView<?>)panel.lookup("#codex-entries");
                var all = List.copyOf(list.getItems());
                assertEquals(prefix + manualEntries, all.size());
                int offset = 0;
                for (var category : List.of("配件","能力","枪械","快切战技","流派共鸣","联动","绝境转机","全部")) {
                    var tab = panel.lookupAll(".button").stream().filter(Button.class::isInstance)
                            .map(Button.class::cast).filter(b->category.equals(b.getText())).findFirst().orElseThrow();
                    tab.fire();
                    int count = switch (category) {
                        case "配件" -> mods;
                        case "能力" -> passives;
                        case "枪械" -> 4;
                        case "快切战技","联动" -> 16;
                        case "流派共鸣" -> 6;
                        case "绝境转机" -> 1;
                        default -> all.size();
                    };
                    if (category.equals("全部")) offset = 0;
                    assertEquals(all.subList(offset,offset+count),list.getItems());
                    assertTrue(((Labeled)panel.lookup("#codex-count")).getText().endsWith("/"+count));
                    if (offset >= prefix) for (int i=0;i<count;i++) {
                        list.getSelectionModel().select(i);
                        root.applyCss();
                        root.layout();
                        assertNoTruncation(panel);
                        var labels = panel.lookup("#codex-details").lookupAll(".label").stream()
                                .map(Labeled.class::cast).map(Labeled::getText).toList();
                        if (count == 1) {
                            assertTrue(labels.contains("绝境转机指南"));
                            for (var result : BattleSlot.Result.values())
                                assertTrue(labels.stream().anyMatch(t->t.contains(result.effect)));
                            continue;
                        }
                        if (category.equals("联动")) {
                            var link=ModLink.values()[i];
                            assertEquals(known,labels.contains(link.title));
                            assertEquals(known,labels.stream().anyMatch(t->t.contains(link.effect) && t.contains(link.recipe())));
                            assertEquals(!known,panel.lookup("#codex-unlock-clue")!=null);
                            continue;
                        }
                        var skill = count == 16 ? SwitchCombo.Skill.values()[i] : null;
                        var theme = skill == null ? WeaponMod.Theme.values()[i] : null;
                        String title = skill == null ? theme.name : skill.title;
                        String effect = skill == null ? theme.resonanceEffect : "前 0.15 秒为完美，之后至 0.6 秒为普通";
                        assertEquals(known,labels.contains(title));
                        if (known && skill != null) {
                            var description = CombatManual.technique(skill);
                            assertTrue(labels.contains(CombatManual.route(skill) + "。"));
                            assertTrue(labels.contains(CombatManual.effectText(skill,false)));
                            assertTrue(labels.contains(CombatManual.effectText(skill,true)));
                            assertTrue(labels.contains(CombatManual.attachment(skill)));
                            assertTrue(labels.stream().anyMatch(t -> t.contains(CombatManual.timing(skill)) && t.contains("独立冷却 2 秒")));
                            assertFalse(description.contains("\\n"));
                            assertTrue(description.contains("\n普通　"));
                            assertTrue(description.contains("\n完美　"));
                        }
                        assertEquals(known,labels.stream().anyMatch(t->t.contains(effect)));
                        if (!known) {
                            var badge = (Canvas)panel.lookup("#codex-locked-badge");
                            assertSilhouetteContrast(badge.snapshot(null,null),title);
                            assertNotNull(panel.lookup("#codex-unlock-clue"));
                            if (skill != null) {
                                assertTrue(labels.contains(CombatManual.route(skill)+"即可解锁。"));
                                assertFalse(labels.stream().anyMatch(t->t.contains(title)));
                            } else assertTrue(labels.stream().anyMatch(t->t.contains("3 件「"+title+"」")));
                        } else assertNull(panel.lookup("#codex-locked-badge"));
                    }
                    offset += count;
                }
            }
            var editor = new CodexPanel(guns,economy,pixelFont(),new Button(),true,new Button(),profile);
            int editorPrefix = WeaponMod.values().length + passives + 4;
            assertEquals(editorPrefix + manualEntries, ((ListView<?>)editor.lookup("#codex-entries")).getItems().size());
            return null;
        });
    }

    @Test void developerTabsAllowEditingUndiscoveredEntriesWithoutUnlockingThem() throws Exception {
        runFx(() -> {
            var guns = new WeaponState();
            var economy = new RunEconomy(7,new PlayerVitals(guns),guns,n->{});
            var profile = new PlayerProfile();
            var root = new StackPane();
            new Scene(root,1280,720);
            GameUi.theme(root);
            var editor = new CodexPanel(guns,economy,pixelFont(),new Button(),true,new Button(),profile);
            root.getChildren().setAll(editor);
            root.applyCss();
            root.layout();
            var list = (ListView<?>)editor.lookup("#codex-entries");
            var skill = SwitchCombo.Skill.SHOCK;
            selectCategory(editor,"快切战技");
            assertEquals(16,list.getItems().size());
            list.getSelectionModel().select(skill.ordinal());
            var text = (TextArea)editor.lookup("#codex-description-editor");
            assertEquals(CombatManual.technique(skill),text.getText());
            text.setText("震荡测试");
            editor.saveDescription();
            assertEquals(skill.ordinal(),list.getSelectionModel().getSelectedIndex());
            selectCategory(editor,"流派共鸣");
            assertEquals(6,list.getItems().size());
            selectCategory(editor,"绝境转机");
            assertEquals(1,list.getItems().size());
            selectCategory(editor,"快切战技");
            assertEquals(CombatManual.technique(SwitchCombo.Skill.FOCUS),
                    ((TextArea)editor.lookup("#codex-description-editor")).getText());
            list.getSelectionModel().select(skill.ordinal());
            assertEquals("震荡测试",((TextArea)editor.lookup("#codex-description-editor")).getText());
            assertTrue(profile.switchCombos.isEmpty());
            profile.switchCombos.add(skill);
            var player = new CodexPanel(guns,economy,pixelFont(),new Button(),false,null,profile);
            root.getChildren().setAll(player);
            root.applyCss();
            root.layout();
            selectCategory(player,"快切战技");
            assertNotNull(player.lookup("#codex-locked-badge"));
            ((ListView<?>)player.lookup("#codex-entries")).getSelectionModel().select(skill.ordinal());
            assertTrue(player.lookup("#codex-details").lookupAll(".label").stream()
                    .map(Labeled.class::cast).anyMatch(label -> "震荡测试".equals(label.getText())));
            return null;
        });
    }

    @Test void developerEquipLeavesTheDraftAndDiscoveryRecordsUntouched() throws Exception {
        runFx(() -> {
            var guns=new WeaponState();
            var economy=new RunEconomy(7,new PlayerVitals(guns),guns,n->{});
            var profile=new PlayerProfile();
            var editor=new CodexPanel(guns,economy,pixelFont(),new Button(),true,new Button(),profile);
            var root=new StackPane(editor);
            new Scene(root,1280,720);
            root.applyCss();
            root.layout();
            int[] refreshes={0};
            editor.onLoadoutChanged(()->refreshes[0]++);
            var button=(Button)editor.lookup("#codex-equip");
            assertFalse(button.isVisible());
            selectCategory(editor,"联动");
            assertTrue(button.isVisible());
            var draft=(TextArea)editor.lookup("#codex-description-editor");
            draft.setText("未保存的测试文案");
            button.fire();
            assertEquals("未保存的测试文案",draft.getText());
            assertTrue(ModLink.FLAME.matches(guns,guns.equipped()));
            assertTrue(((Labeled)editor.lookup("#codex-loadout-preview")).getText().startsWith("已装配"));
            assertTrue(profile.modLinks.isEmpty());
            selectCategory(editor,"快切战技");
            ((ListView<?>)editor.lookup("#codex-entries")).getSelectionModel().select(SwitchCombo.Skill.SHOCK.ordinal());
            button.fire();
            assertEquals(WeaponState.Profile.SMG,guns.equipped());
            assertEquals(WeaponState.Profile.SHOTGUN,guns.nextUnlockedWeapon());
            assertTrue(profile.switchCombos.isEmpty());
            assertEquals(2,refreshes[0]);
            root.applyCss();
            root.layout();
            assertNoTruncation(editor);
            selectCategory(editor,"配件");
            assertFalse(button.isVisible());
            var normal=new CodexPanel(guns,economy,pixelFont(),new Button(),false,null,profile);
            selectCategory(normal,"联动");
            assertNull(normal.lookup("#codex-equip"));
            return null;
        });
    }

    private static void selectCategory(CodexPanel panel, String category) {
        panel.lookupAll(".codex-tab").stream().map(Button.class::cast)
                .filter(b -> category.equals(b.getText())).findFirst().orElseThrow().fire();
    }

    @Test void codexV3CssRulesApplyMidnightSurfacesWithoutNativeGray() throws Exception {
        runFx(() -> {
            var list = new ListView<String>();
            list.getStyleClass().add("codex-list");
            list.getItems().addAll("分光片 · 配件", "???? · 能力");
            list.getSelectionModel().selectFirst();
            list.setPrefSize(300, 200);

            var editor = new TextArea("测试说明");
            editor.getStyleClass().add("codex-editor");
            editor.setPrefSize(300, 120);

            var root = new StackPane(list, editor);
            new Scene(root, 800, 600);
            GameUi.theme(root);
            root.applyCss();
            root.layout();

            Color midnight = Color.web("#08111B");
            Color steel = Color.web("#365280");
            assertEquals(midnight, list.getBackground().getFills().getFirst().getFill());
            assertEquals(steel, list.getBorder().getStrokes().getFirst().getTopStroke());
            assertEquals(midnight, editor.getBackground().getFills().getFirst().getFill());
            assertEquals(steel, editor.getBorder().getStrokes().getFirst().getTopStroke());
            var editorContent = (Region) editor.lookup(".content");
            assertNotNull(editorContent);
            assertEquals(midnight, editorContent.getBackground().getFills().getFirst().getFill());
            return null;
        });
    }

    @Test void extremeChestFitsEvenBoundsAndAllPassivesWrapWithoutOrphans() throws Exception {
        runFx(() -> {
            String font = pixelFont();
            var weapons = new WeaponState();
            weapons.unlock(WeaponState.Profile.SMG);
            var run = new RunEconomy(3, new PlayerVitals(weapons), weapons, n -> {});
            run.putInBelt(RunEconomy.Potion.ARMOR);
            var root = new StackPane();
            new Scene(root, 1280, 720);
            GameUi.theme(root);

            for (boolean weaponTaken : new boolean[]{false, true}) {
                var chest = new RunEconomy.Chest(RunEconomy.ChestKind.ELITE);
                chest.opened = true;
                chest.receipts.addAll(List.of("金币 +4", "改枪券 +1"));
                chest.waiting = RunEconomy.Potion.POWER;
                chest.part = WeaponMod.PRECISION;
                chest.weapon = WeaponState.Profile.SHOTGUN;
                chest.weaponTaken = weaponTaken;
                var loot = EconomyPanel.chest(run, chest, () -> {}, () -> {}, font);
                root.getChildren().setAll(loot);
                root.applyCss();
                root.layout();
                var frame = loot.getChildren().getFirst().getLayoutBounds();
                assertEquals(640, frame.getWidth());
                assertTrue(frame.getHeight() >= 216 && frame.getHeight() <= 568,
                        "Chest height out of [216, 568]: " + frame.getHeight());
                assertEquals(0, ((int) frame.getHeight()) % 2);
                assertNoTruncation(loot);
            }

            // Null weapon badge falls back to an empty octagon socket, and adjacent punctuation emits no blank lines.
            assertEquals(40, EconomyPanel.weaponBadge(null, 40).getWidth());
            var effectFont = Font.font(font, 14);
            assertEquals("第一段\n（第二段）", EconomyPanel.formatPassiveEffect("第一段，（第二段）", effectFont));

            // Every passive effect line must fit inside the 194px card copy column without auto-splitting.
            var measure = new Text();
            measure.setFont(effectFont);
            for (var passive : RunEconomy.Passive.values()) {
                String formatted = EconomyPanel.formatPassiveEffect(passive.effect, effectFont);
                String[] lines = formatted.split("\n");
                assertTrue(lines.length <= 3, () -> passive.title + " exceeds 3 lines: " + formatted);
                for (String line : lines) {
                    measure.setText(line);
                    double w = measure.getLayoutBounds().getWidth();
                    assertTrue(w <= 194, () -> passive.title + " line wider than 194px (" + w + "): " + line);
                }
            }
            var passives = EconomyPanel.passives(run, 3, "1-3 能力台", () -> {}, () -> {}, font);
            root.getChildren().setAll(passives);
            root.applyCss();
            root.layout();
            var passiveFrame = passives.getChildren().getFirst().getLayoutBounds();
            assertEquals(740, passiveFrame.getWidth());
            assertEquals(464, passiveFrame.getHeight());
            assertNoTruncation(passives);
            return null;
        });
    }

    @Test void codexLockedSelectionContrastAndDetailScrollStyleApplyCleanly() throws Exception {
        runFx(() -> {
            String font = pixelFont();
            var weapons = new WeaponState();
            var run = new RunEconomy(17, new PlayerVitals(weapons), weapons, n -> {});
            var back = new Button("返回");
            var codex = new CodexPanel(weapons, run, font, back, false, null);
            var root = new StackPane(codex);
            new Scene(root, 1280, 720);
            GameUi.theme(root);
            back.requestFocus();
            root.applyCss();
            root.layout();

            var entries = (ListView<?>) codex.lookup("#codex-entries");
            assertEquals(42, entries.getLayoutX());
            assertEquals(86, entries.getLayoutY());
            assertEquals(300, entries.getWidth());
            assertEquals(434, entries.getHeight());

            var selectedLocked = entries.lookupAll(".list-cell").stream()
                    .map(ListCell.class::cast)
                    .filter(c -> !c.isEmpty() && c.isSelected() && c.getStyleClass().contains("codex-locked"))
                    .findFirst().orElseThrow();
            assertEquals(Color.web("#D8C78A"), selectedLocked.getTextFill());

            var focusedList = new ListView<String>() {
                void setListFocused(boolean active) {
                    pseudoClassStateChanged(PseudoClass.getPseudoClass("focused"), active);
                }
            };
            focusedList.getStyleClass().add("codex-list");
            focusedList.getItems().addAll("????  ·  配件", "????  ·  能力");
            focusedList.setCellFactory(view -> new ListCell<>() {
                @Override protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    getStyleClass().remove("codex-locked");
                    setText(empty ? null : item);
                    if (!empty) getStyleClass().add("codex-locked");
                }
            });
            focusedList.getSelectionModel().selectFirst();
            focusedList.setPrefSize(300, 120);
            root.getChildren().setAll(focusedList);
            root.applyCss();
            root.layout();
            var cells = focusedList.lookupAll(".list-cell").stream()
                    .map(ListCell.class::cast).filter(c -> !c.isEmpty()).toList();
            var sel = cells.stream().filter(ListCell::isSelected).findFirst().orElseThrow();
            var unsel = cells.stream().filter(c -> !c.isSelected()).findFirst().orElseThrow();
            assertEquals(Color.web("#70859A"), unsel.getTextFill());
            assertEquals(Color.web("#D8C78A"), sel.getTextFill());
            focusedList.setListFocused(true);
            root.applyCss();
            root.layout();
            assertEquals(Color.web("#FFE080"), sel.getTextFill());

            root.getChildren().setAll(codex);
            root.applyCss();
            root.layout();
            var detailScroll = (ScrollPane) codex.lookup("#codex-details");
            assertTrue(detailScroll.getStyleClass().contains("codex-detail-scroll"));
            assertTrue(detailScroll.getBackground() == null || detailScroll.getBackground().getFills().isEmpty()
                    || Color.TRANSPARENT.equals(detailScroll.getBackground().getFills().getFirst().getFill()));
            return null;
        });
    }

    @Test void lockedCodexEntriesRenderDistinctSilhouettesWithoutSpoilersAndPreserveEditorMode() throws Exception {
        runFx(() -> {
            String font = pixelFont();
            var weapons = new WeaponState();
            var run = new RunEconomy(17, new PlayerVitals(weapons), weapons, n -> {});
            var codex = new CodexPanel(weapons, run, font, new Button("返回"), false, null);
            var root = new StackPane(codex);
            new Scene(root, 1280, 720);
            GameUi.theme(root);
            root.applyCss();
            root.layout();

            var entries = (ListView<?>) codex.lookup("#codex-entries");
            int modCount = (int) java.util.Arrays.stream(WeaponMod.values()).filter(WeaponMod::availableInDemo).count();
            int passiveCount = RunEconomy.Passive.values().length;
            record Sample(int index, String realName, String realDesc, String clue) {}
            var lockedSamples = List.of(
                    new Sample(0, WeaponMod.SPLITTER.name, run.codexDescription(WeaponMod.SPLITTER),
                            "在工坊改枪机、宝箱或事件房中遭遇后解锁"),
                    new Sample(modCount + RunEconomy.Passive.STRIDE.ordinal(), RunEconomy.Passive.STRIDE.title,
                            run.codexDescription(RunEconomy.Passive.STRIDE), "在能力台出现后解锁"),
                    new Sample(modCount + RunEconomy.Passive.ARC.ordinal(), RunEconomy.Passive.ARC.title,
                            run.codexDescription(RunEconomy.Passive.ARC), "在能力台出现后解锁"),
                    new Sample(modCount + RunEconomy.Passive.QUICK_SHOOTER.ordinal(), RunEconomy.Passive.QUICK_SHOOTER.title,
                            run.codexDescription(RunEconomy.Passive.QUICK_SHOOTER), "在能力台出现后解锁"),
                    new Sample(modCount + RunEconomy.Passive.ANTIDOTE.ordinal(), RunEconomy.Passive.ANTIDOTE.title,
                            run.codexDescription(RunEconomy.Passive.ANTIDOTE), "在能力台出现后解锁"),
                    new Sample(modCount + RunEconomy.Passive.SHIELD.ordinal(), RunEconomy.Passive.SHIELD.title,
                            run.codexDescription(RunEconomy.Passive.SHIELD), "在能力台出现后解锁"),
                    new Sample(modCount + passiveCount + WeaponState.WEAPONS.indexOf(WeaponState.Profile.SHOTGUN),
                            WeaponState.Profile.SHOTGUN.displayName, run.codexDescription(WeaponState.Profile.SHOTGUN),
                            "开箱发现该武器后解锁"),
                    new Sample(modCount + passiveCount + WeaponState.WEAPONS.indexOf(WeaponState.Profile.SNIPER),
                            WeaponState.Profile.SNIPER.displayName, run.codexDescription(WeaponState.Profile.SNIPER),
                            "开箱发现该武器后解锁"));

            var params = new SnapshotParameters();
            params.setFill(Color.TRANSPARENT);
            for (var sample : lockedSamples) {
                entries.getSelectionModel().select(sample.index);
                root.applyCss();
                root.layout();

                assertNoTruncation(codex);
                assertNearestNeighborImages(codex);

                var badge = (Canvas) codex.lookup("#codex-locked-badge");
                assertNotNull(badge, () -> "Missing silhouette badge for " + sample.realName);
                assertEquals(60, badge.getWidth());
                assertEquals(60, badge.getHeight());
                assertSilhouetteContrast(badge.snapshot(params, null), sample.realName);

                var detailTexts = codex.lookup("#codex-details").lookupAll(".label").stream()
                        .map(Labeled.class::cast).map(Labeled::getText).toList();
                assertTrue(detailTexts.contains("未发现"), () -> "Missing locked heading for " + sample.realName);
                assertTrue(detailTexts.contains("尚未收录"), () -> "Missing locked status for " + sample.realName);
                assertTrue(detailTexts.contains(sample.clue), () -> "Missing unlock clue for " + sample.realName);
                for (String text : detailTexts) {
                    assertFalse(text.contains(sample.realName), () -> "Leaked name in locked view: " + text);
                    assertFalse(text.contains(sample.realDesc), () -> "Leaked description in locked view: " + text);
                }
            }

            // Cover every distinct Passive.icon and every non-starting WeaponState.WEAPONS silhouette.
            var seenIcons = new HashSet<Integer>();
            for (var passive : RunEconomy.Passive.values()) {
                if (!seenIcons.add(passive.icon)) continue;
                entries.getSelectionModel().select(modCount + passive.ordinal());
                root.applyCss();
                root.layout();
                var badge = (Canvas) codex.lookup("#codex-locked-badge");
                assertNotNull(badge);
                assertSilhouetteContrast(badge.snapshot(params, null), passive.title);
            }
            for (int w = 1; w < WeaponState.WEAPONS.size(); w++) {
                entries.getSelectionModel().select(modCount + passiveCount + w);
                root.applyCss();
                root.layout();
                var badge = (Canvas) codex.lookup("#codex-locked-badge");
                assertNotNull(badge);
                assertSilhouetteContrast(badge.snapshot(params, null), WeaponState.WEAPONS.get(w).displayName);
            }
            // Null / out-of-bounds crop fallback returns a safe 1x1 transparent image without throwing.
            assertEquals(1, CodexPanel.silhouette(null, 0, 0, 16, 16).getWidth());
            assertEquals(1, CodexPanel.silhouette(EconomyPanel.icon(0, 24).getImage(), 9999, 0, 24, 24).getWidth());

            // Locked list cells keep the "????" contract, accessibleText, and a 10x12 pixel lock graphic.
            entries.scrollTo(0);
            root.applyCss();
            root.layout();
            var lockedCell = entries.lookupAll(".list-cell").stream()
                    .map(ListCell.class::cast)
                    .filter(c -> !c.isEmpty() && c.getStyleClass().contains("codex-locked"))
                    .findFirst().orElseThrow();
            assertTrue(lockedCell.getText().startsWith("????"));
            assertEquals("未发现条目", lockedCell.getAccessibleText());
            assertInstanceOf(Canvas.class, lockedCell.getGraphic());

            // Developer mode still reveals real names, shows the description editor, and emits no "????".
            var editor = new CodexPanel(weapons, run, font, new Button("返回"), true, new Button("保存"));
            root.getChildren().setAll(editor);
            root.applyCss();
            root.layout();
            var editorEntries = (ListView<?>) editor.lookup("#codex-entries");
            editorEntries.getSelectionModel().select(WeaponMod.values().length + RunEconomy.Passive.QUICK_SHOOTER.ordinal());
            root.applyCss();
            root.layout();
            assertNoTruncation(editor);
            assertNearestNeighborImages(editor);
            assertNull(editor.lookup("#codex-locked-badge"));
            assertFalse(editor.lookupAll(".list-cell").stream()
                    .anyMatch(node -> ((Labeled) node).getText().startsWith("????")));
            assertFalse(editor.lookupAll(".label").stream()
                    .anyMatch(node -> ((Labeled) node).getText().contains("????")));
            assertTrue(editor.lookup("#codex-details").lookupAll(".label").stream()
                    .map(Labeled.class::cast).anyMatch(l -> RunEconomy.Passive.QUICK_SHOOTER.title.equals(l.getText())));
            var textEditor = (TextArea) editor.lookup("#codex-description-editor");
            assertNotNull(textEditor);
            assertEquals(run.codexDescription(RunEconomy.Passive.QUICK_SHOOTER), textEditor.getText());
            return null;
        });
    }

    private static void assertSilhouetteContrast(WritableImage snap, String label) {
        PixelReader reader = snap.getPixelReader();
        assertNotNull(reader);
        var distinct = new HashSet<Integer>();
        int wellPixels = 0, fgPixels = 0;
        // Sample inner silhouette well [10..41] x [10..39], avoiding octagon rim and bottom-right corner lock.
        for (int y = 10; y < 40; y++) {
            for (int x = 10; x < 42; x++) {
                int argb = reader.getArgb(x, y);
                int r = (argb >>> 16) & 0xFF, g = (argb >>> 8) & 0xFF, b = argb & 0xFF;
                distinct.add(argb & 0x00FFFFFF);
                assertTrue(r <= g + 2 && g <= b + 2,
                        () -> label + " leaked non-monochrome tint rgb=(" + r + "," + g + "," + b + ")");
                if (Math.abs(r - 9) <= 2 && Math.abs(g - 19) <= 2 && Math.abs(b - 31) <= 2) wellPixels++;
                else fgPixels++;
            }
        }
        int well = wellPixels, fg = fgPixels;
        assertTrue(distinct.size() >= 3, () -> label + " silhouette collapsed to too few colors: " + distinct.size());
        assertTrue(well >= 100, () -> label + " silhouette degraded to solid block, wellPixels=" + well);
        assertTrue(fg >= 100, () -> label + " silhouette missing foreground outline, fgPixels=" + fg);
    }

    private static void assertNearestNeighborImages(Parent parent) {
        for (Node node : parent.lookupAll("*")) {
            if (node instanceof ImageView iv && iv.isVisible()) {
                assertFalse(iv.isSmooth(), "Visible ImageView must use nearest-neighbor rendering");
            }
        }
    }

    private static void assertNoTruncation(Parent parent) {
        for (Node node : parent.lookupAll("*")) {
            if (node instanceof Labeled labeled && labeled.isVisible()) {
                assertFalse(labeled.isTextTruncated(), () -> "Truncated label: " + labeled.getText());
            }
        }
    }

    @Test void loadoutReservePreviewBadgeRimAndSandboxMenuStayCrisp() throws Exception {
        runFx(() -> {
            String font = pixelFont();
            ChambyrinthApp.pixelFontFamily = font;

            // 36px reserve badge must keep its 2px theme rim clean at (18, 2) without icon bleed.
            var smallBadge = (Canvas) PauseSubmenu.partBadge(WeaponMod.POWER, 36);
            var snap = smallBadge.snapshot(null, null).getPixelReader();
            assertEquals(Color.web(WeaponMod.POWER.theme.color), snap.getColor(18, 2));

            // CombatManual badges use theme / brass / cyan rims instead of neutral empty-slot grey.
            var themeBadge = CombatManual.badge(null, WeaponMod.Theme.ARC).snapshot(null, null).getPixelReader();
            assertEquals(Color.web(WeaponMod.Theme.ARC.color), themeBadge.getColor(30, 2));
            var parryBadge = CombatManual.badge(SwitchCombo.Skill.COUNTER, null).snapshot(null, null).getPixelReader();
            assertEquals(Color.web("#58E6FF"), parryBadge.getColor(30, 2));
            var slotBadge = CombatManual.badge(null, null).snapshot(null, null).getPixelReader();
            assertEquals(Color.web("#D6A03E"), slotBadge.getColor(30, 2));

            // LoadoutPanel reserve preview strip updates on keyboard focus.
            var guns = new WeaponState();
            guns.install(WeaponMod.POWER);
            guns.acquire(WeaponMod.LIGHT);
            var loadout = new LoadoutPanel(guns, font, new Button("返回"), null, true, () -> {}, PixelArt::weaponSprite);
            var root = new StackPane(loadout);
            new Scene(root, 1280, 720);
            GameUi.theme(root);
            root.applyCss();
            root.layout();
            var hint = (javafx.scene.control.Label) loadout.lookup("#loadout-reserve-hint");
            assertNotNull(hint);
            var lightBtn = (Button) loadout.lookup("#loadout-install-LIGHT");
            lightBtn.requestFocus();
            assertTrue(hint.getText().contains(WeaponMod.LIGHT.name), hint.getText());
            assertTrue(lightBtn.getTooltip() != null && lightBtn.getTooltip().getText().contains(WeaponMod.LIGHT.name));

            // Sandbox menu panel dynamically previews each drill without truncation.
            var app = new ChambyrinthApp();
            app.art = new PixelArt();
            app.sandbox = new TacticalSandbox(app, TacticalSandbox.Drill.SWITCH_COMBO);
            var menu = app.overlays.sandboxMenuPanel();
            menu.finish();
            root.getChildren().setAll(menu);
            root.resize(1280, 720);
            root.applyCss();
            root.layout();
            assertNoTruncation(menu);
            var parryBtn = menu.lookupAll(".button").stream().map(Button.class::cast)
                    .filter(b -> b.getText().equals(TacticalSandbox.Drill.PARRY_RESCUE.title)).findFirst().orElseThrow();
            parryBtn.requestFocus();
            root.applyCss();
            root.layout();
            assertTrue(((Labeled) menu.lookup("#sandbox-menu-preview-title")).getText().contains(TacticalSandbox.Drill.PARRY_RESCUE.title));
            assertTrue(((Labeled) menu.lookup("#sandbox-menu-preview-pad")).getText().contains(TacticalSandbox.Drill.PARRY_RESCUE.pad));
            assertNoTruncation(menu);
            return null;
        });
    }

    private static String pixelFont() {
        var loaded = Font.loadFont(CodexEconomyUiTest.class.getResourceAsStream(
                "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf"), 12);
        return loaded == null ? "System" : loaded.getName();
    }

    private static void runFx(Callable<Void> action) throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) { }
        var task = new FutureTask<>(action);
        Platform.runLater(task);
        task.get(30, TimeUnit.SECONDS);
    }
}
