package com.chambyrinth;

import cover.OpeningIntro;
import cover.TitleCover;
import com.chambyrinth.PauseButton.Decoration;
import com.chambyrinth.PauseButton.Tier;
import javafx.application.Platform;
import javafx.event.EventHandler;
import javafx.geometry.Point2D;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;

import static com.almasb.fxgl.dsl.FXGL.*;

final class OverlayCoordinator {
    private final ChambyrinthApp app;

    OverlayCoordinator(ChambyrinthApp app) { this.app = app; }

    private RunMode arrivalMode;
    private CodexPanel codexEditor;
    double chestPanelDelay;
    boolean settingsFromPause;
    private Label interactionBody;
    private PauseButton interactionClose;
    CheckBox fullscreenToggle;
    private OpeningIntro openingIntro;
    private TitleCover pendingTitleCover;
    private Scene introFilterScene;
    private EventHandler<KeyEvent> introKeyFilter;
    private javafx.beans.value.ChangeListener<Scene> introSceneListener;

    void setMode(RunMode next) {
        if (next != RunMode.INTRO && next != RunMode.TITLE) disposeOpeningIntro();
        app.triggerHeld = false;
        app.scoped = false;
        app.secondaryScope = false;
        // Releasing an empty shield synchronously calls shieldBroken().
        app.mode = next;
        app.reflect.release();
        app.parryFeedback.clear();
        app.updateShieldView();
        if (next != RunMode.PLAYING) {
            app.router.clearMovement();
            app.stages.clearTrainingRoomSweep();
            if (app.switchPrompt != null) app.switchPrompt.setVisible(false);
            app.shootingCamera.reset();
            app.resetWalkMotion();
        }
        app.syncTrainingHud();
        if (app.noticeText != null) app.noticeText.setVisible(next == RunMode.PLAYING && app.noticeTime > 0);
        app.syncTrainingGuides();
        if (next != RunMode.PLAYING) app.updateInteractionHints(1);
        if (app.bossIntroduction != null) app.bossIntroduction.setPaused(next != RunMode.PLAYING);
        app.updateDepthOfField();
        app.updateMusic();
    }

    void refreshStats() {
        app.equip(app.weapons.equipped());
        app.updateCombatHud(0);
        app.saves.checkpoint();
    }

    void delayChestPanel() {
        chestPanelDelay = .35;
        app.modalOverlay.setVisible(false);
    }

    void advanceChestPanel(double elapsed) {
        if (chestPanelDelay <= 0) return;
        chestPanelDelay = Math.max(0, chestPanelDelay - elapsed);
        if (chestPanelDelay == 0) {
            app.modalOverlay.setVisible(true);
            GameUi.reveal(app.modalOverlay.getChildren().getFirst());
            GameUi.focusFirst(app.modalOverlay);
        }
    }

    void advanceTransfer(double tpf) {
        if (app.floorTransfer.advance(Math.min(tpf, .05))) {
            app.transferLayer.getChildren().clear();
            app.floorTransfer = null;
            app.mode = arrivalMode;
            app.syncTrainingHud();
            app.updateMusic();
            app.syncTrainingGuides();
            if (continuing) { continuing = false; return; }
            if (app.mode == RunMode.PLAYING && app.page != null) {
                if (app.settingsStore.skipAutoBriefing(app.stageNumber)) {
                    app.noticeText.setText(app.router.bracketKey(InputRouter.Action.STORY_JOURNAL)+" 查看图鉴");
                    app.noticeTime = 2.5;
                } else showBriefing();
            }
        }
    }

    private boolean continuing, recordsCodex;

    private void continueAdventure(RunSaveData data) {
        continuing = true;
        String destination = switch (data.location()) {
            case HOME -> "角色之家";
            case WORKSHOP -> "安全工坊";
            case STAGE -> "运粮河 " + data.loop().label(data.stageNumber());
        };
        transferTo(destination, () -> app.saves.resume(data));
    }

    void showWeaponRack() {
        var panel = weaponRackPanel();
        setMode(RunMode.INTERACTION);
        showOverlay(panel);
    }

    OverlayPanel weaponRackPanel() {
        var panel = new OverlayPanel("武器架", ChambyrinthApp.pixelFontFamily, 720);
        var profile = app.saves.profile;
        var equipped = app.weapons.equipped();
        var choices = new ArrayList<PauseButton>();
        boolean starterBlocked = false;
        var rackList = new VBox(6);
        rackList.setFillWidth(true);
        var starterCards = new LinkedHashMap<PauseButton, HBox>();
        for (var gun : WeaponState.WEAPONS) {
            boolean known = profile.weapons.contains(gun);
            boolean current = gun == equipped;
            var card = weaponRackCard(panel, gun, known, current);
            rackList.getChildren().add(card);
            if (known && !app.dailyRun && !current) {
                if (!app.weapons.canSelectStarter(gun, profile, app.dailyRun)) {
                    starterBlocked = true;
                    continue;
                }
                var pick = overlayButton("选用" + gun.displayName, Tier.PRIMARY, 166, 42, Decoration.NONE, () -> {
                    if (app.mode == RunMode.INTERACTION && app.gameMap == null && !app.workshop
                            && app.weapons.selectStarter(gun, profile, app.dailyRun)) {
                        app.session.resetRunCodex(gun);
                        app.equip(gun);
                        app.updateCombatHud(0);
                        closeInteraction();
                    }
                });
                starterCards.put(pick, card);
                Runnable syncHighlight = () -> styleWeaponRackCard(card, true, false,
                        pick.isFocused() || pick.isHover()
                                || (pick.getScene() != null && pick.getScene().getFocusOwner() == pick));
                pick.focusedProperty().addListener((o, a, b) -> syncHighlight.run());
                pick.hoverProperty().addListener((o, a, b) -> syncHighlight.run());
                choices.add(pick);
            }
        }
        if (!starterCards.isEmpty()) {
            javafx.beans.value.ChangeListener<javafx.scene.Node> ownerSync = (o, oldOwner, newOwner) ->
                    starterCards.forEach((btn, card) -> styleWeaponRackCard(card, true, false,
                            btn == newOwner || btn.isFocused() || btn.isHover()));
            panel.sceneProperty().addListener((o, oldScene, newScene) -> {
                if (oldScene != null) oldScene.focusOwnerProperty().removeListener(ownerSync);
                if (newScene != null) {
                    newScene.focusOwnerProperty().addListener(ownerSync);
                    ownerSync.changed(null, null, newScene.getFocusOwner());
                }
            });
        }
        panel.block(rackList, WeaponState.WEAPONS.size() * 78 + (WeaponState.WEAPONS.size() - 1) * 6);
        panel.separator();
        panel.block(weaponRackStatus(panel, equipped, starterBlocked), 36);
        panel.buttonRow(choices);
        panel.button(overlayButton("返回", Tier.STANDARD, 200, Decoration.ESC, this::closeInteraction));
        return panel;
    }

    private HBox weaponRackCard(OverlayPanel panel, WeaponState.Profile gun, boolean known, boolean current) {
        var bay = new Canvas(76, 56);
        bay.setMouseTransparent(true);
        var g = bay.getGraphicsContext2D();
        g.setImageSmoothing(false);
        Color bayRim = current ? Color.web("#D6A03E") : known ? Color.web("#365280") : Color.web("#243448");
        PauseFramePainter.drawRecessedBox(g, 0, 0, 76, 56, bayRim);
        Image sprite = PixelArt.weaponSprite(gun);
        if (known) {
            CodexPanel.drawTrimmedCrisp(g, sprite, 8, 8, 60, 40, 3);
        } else {
            Image sil = CodexPanel.silhouette(sprite, 0, 0,
                    (int) Math.round(sprite.getWidth()), (int) Math.round(sprite.getHeight()));
            CodexPanel.drawTrimmedCrisp(g, sil, 8, 8, 60, 40, 3);
            CodexPanel.drawLock(g, 60, 38, false);
        }

        var name = panel.leftLabel(known ? gun.displayName : "？？？", 16,
                current ? "#FFE080" : known ? "#EFF6FC" : "#7F98B2");
        name.setMinWidth(Region.USE_PREF_SIZE);
        var stateTag = rackPill(panel,
                current ? "当前开局" : known ? "已收录" : "未解锁",
                current ? "#FFE080" : known ? "#7DE89A" : "#7F98B2",
                current ? "#292112" : known ? "#112824" : "#0D1722",
                current ? "#D6A03E" : known ? "#3C8870" : "#2D4258");
        var head = new HBox(8, name, stateTag);
        head.setAlignment(Pos.CENTER_LEFT);

        HBox statsRow = new HBox(6);
        statsRow.setAlignment(Pos.CENTER_LEFT);
        if (known) {
            String cost = DamageNumbers.format(gun.costQuarters / 4.0);
            statsRow.getChildren().addAll(
                    rackPill(panel, "伤害 " + gun.damage, "#FFE080", "#0C1824", "#324C64"),
                    rackPill(panel, "弹丸 " + gun.pellets, "#E2EEF8", "#0C1824", "#324C64"),
                    rackPill(panel, "能量 " + cost, "#58E6FF", "#0C1824", "#324C64"),
                    rackPill(panel, "射程 " + gun.range, "#CFE2F0", "#0C1824", "#324C64"),
                    rackPill(panel, "暴击 " + Math.round(gun.critChance * 100) + "%", "#FFAE80", "#0C1824", "#324C64"));
        } else {
            var hint = panel.leftLabel("在宝箱中发现该武器后永久收录", 13, "#96B0C8");
            hint.setMinWidth(Region.USE_PREF_SIZE);
            statsRow.getChildren().add(hint);
        }

        var desc = panel.leftLabel(known ? app.economy.codexDescription(gun) : "解锁后可于武器架直接切换开局武器",
                12, known ? "#C8DCEE" : "#6D87A0");
        desc.setMaxWidth(Double.MAX_VALUE);

        var info = new VBox(3, head, statsRow, desc);
        info.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(info, Priority.ALWAYS);

        var card = new HBox(12, bay, info);
        card.setId("weapon-rack-" + gun.name());
        card.setAlignment(Pos.CENTER_LEFT);
        card.setMinHeight(78);
        card.setPrefHeight(78);
        card.setMaxHeight(78);
        card.setPadding(new Insets(8, 10, 8, 10));
        styleWeaponRackCard(card, known, current, false);
        return card;
    }

    private static void styleWeaponRackCard(HBox card, boolean known, boolean current, boolean targeted) {
        String face = current ? "#152630" : targeted ? "#122B36" : known ? "#0E1B27" : "#0A131D";
        String rim = current ? "#D6A03E" : targeted ? "#58E6FF" : known ? "#2C4560" : "#1E2E40";
        card.setStyle("-fx-background-color: " + face + "; -fx-background-insets: 2;"
                + " -fx-border-color: #050A14, " + rim + "; -fx-border-insets: 0, 2; -fx-border-width: 2;");
    }

    private HBox weaponRackStatus(OverlayPanel panel, WeaponState.Profile equipped, boolean starterBlocked) {
        var bar = new HBox(10);
        bar.setId("weapon-rack-status");
        bar.setAlignment(Pos.CENTER);
        bar.setMinHeight(36);
        bar.setPrefHeight(36);
        bar.setMaxHeight(36);
        bar.setPadding(new Insets(4, 10, 4, 10));
        if (app.dailyRun) {
            bar.getChildren().addAll(
                    rackPill(panel, "每日挑战", "#FFE080", "#292112", "#D6A03E"),
                    panel.leftLabel("固定以手枪开局，保证同种子公平", 14, "#FFE6B2"));
        } else {
            bar.getChildren().addAll(
                    rackPill(panel, "当前开局武器", "#B8E6D0", "#112824", "#3C8870"),
                    panel.leftLabel(equipped.displayName, 15, "#FFE080"));
            if (starterBlocked) {
                bar.getChildren().add(panel.leftLabel("已有副枪或改件，当前不可切换初始枪", 13, "#FFCA7A"));
            }
        }
        bar.setStyle("-fx-background-color: #0D1A26; -fx-background-insets: 2;"
                + " -fx-border-color: #050A14, #2B455D; -fx-border-insets: 0, 2; -fx-border-width: 2;");
        return bar;
    }

    private static Label rackPill(OverlayPanel panel, String text, String textColor, String bg, String border) {
        var pill = panel.label(text, 11, textColor);
        pill.setMinWidth(Region.USE_PREF_SIZE);
        pill.setPadding(new Insets(1, 6, 1, 6));
        pill.setStyle("-fx-background-color: " + bg + "; -fx-border-color: " + border
                + "; -fx-border-width: 2; -fx-effect: dropshadow(one-pass-box, #050a14, 0, 1, 1, 1);");
        return pill;
    }

    void showMemory(HomeKeepsakes.Display display) {
        var panel = memoryPanel(display);
        setMode(RunMode.INTERACTION);
        showOverlay(panel);
    }

    OverlayPanel memoryPanel(HomeKeepsakes.Display display) {
        var panel = new OverlayPanel(display.title(), ChambyrinthApp.pixelFontFamily, 560);
        var pedestal = new Canvas(88, 88);
        pedestal.setId("memory-keepsake-pedestal");
        pedestal.setMouseTransparent(true);
        var g = pedestal.getGraphicsContext2D();
        g.setImageSmoothing(false);
        PauseFramePainter.drawRecessedBox(g, 0, 0, 88, 88, Color.web("#D6A03E"));
        g.setFill(Color.web("#2B2316"));
        g.fillRect(10, 68, 68, 10);
        g.setFill(Color.web("#845A20"));
        g.fillRect(12, 66, 64, 2);
        g.setFill(Color.web("#FFE080", .25));
        g.fillRect(14, 8, 60, 2);
        Image relic = HomeKeepsakes.image(display);
        CodexPanel.drawTrimmedCrisp(g, relic, 10, 10, 68, 56, 2);

        var story = panel.leftLabel(display.memory(), 16, "#FFE6B2");
        story.setWrapText(true);
        story.setLineSpacing(6);
        story.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(story, Priority.ALWAYS);

        var showcase = new HBox(16, pedestal, story);
        showcase.setAlignment(Pos.CENTER_LEFT);
        panel.block(showcase, 96);
        panel.separator();

        var condTag = rackPill(panel, "纪念条件", "#FFE080", "#292112", "#D6A03E");
        var condText = panel.leftLabel(display.condition(), 14, "#EEF2E8");
        condText.setMinWidth(Region.USE_PREF_SIZE);
        var plaque = new HBox(10, condTag, condText);
        plaque.setId("memory-condition-plaque");
        plaque.setAlignment(Pos.CENTER);
        plaque.setMinHeight(38);
        plaque.setPrefHeight(38);
        plaque.setMaxHeight(38);
        plaque.setPadding(new Insets(4, 12, 4, 12));
        plaque.setStyle("-fx-background-color: #161E29; -fx-background-insets: 2;"
                + " -fx-border-color: #050A14, #BC803B; -fx-border-insets: 0, 2; -fx-border-width: 2;");
        panel.block(plaque, 38);

        panel.button(overlayButton("收好", Tier.STANDARD, 200, Decoration.ESC, this::closeInteraction));
        return panel;
    }

    void showHomeRecords() {
        var panel = recordsPanel(true);
        setMode(RunMode.INTERACTION);
        showOverlay(panel);
    }

    private void showRecords() {
        settingsFromPause = recordsCodex = false;
        var panel = recordsPanel(false);
        setMode(RunMode.SETTINGS);
        showOverlay(panel);
    }

    OverlayPanel recordsPanel() {
        return recordsPanel(app.mode == RunMode.INTERACTION);
    }

    OverlayPanel recordsPanel(boolean home) {
        var panel = ProfileRecordsPanel.create(app.saves.profile, ChambyrinthApp.pixelFontFamily,
                home ? "总图鉴与战绩簿" : "总图鉴与战绩");
        panel.buttonRow(List.of(
                overlayButton("查看总图鉴", Tier.PRIMARY, panel.halfButtonWidth(), 44, Decoration.NONE, this::showTotalCodex),
                overlayButton(home ? "返回家中" : "返回标题", Tier.STANDARD, panel.halfButtonWidth(), 44,
                        Decoration.ESC, home ? this::closeInteraction : this::showTitle)));
        return panel;
    }

    private void showTotalCodex() {
        boolean home = app.mode == RunMode.INTERACTION;
        recordsCodex = !home;
        var guns = new WeaponState();
        var catalog = new RunEconomy(0, new PlayerVitals(guns), guns, ignored -> {});
        app.saves.profile.seed(catalog);
        var back = submenuButton("返回战绩", Tier.STANDARD, 194, 40, Decoration.ESC, home ? this::showHomeRecords : this::showRecords);
        showPauseSubmenu(new CodexPanel(guns, catalog, ChambyrinthApp.pixelFontFamily, back, false, null, app.saves.profile, app.router));
        if (home) app.modalOverlay = app.menuOverlay;
    }

    void showOpeningIntro() {
        disposeOpeningIntro();
        app.saves.suspend();
        continuing = recordsCodex = false;
        setMode(RunMode.INTRO);
        app.stages.clearFloor();
        app.uiLayer.getChildren().clear();
        app.modalOverlay = null;
        app.menuOverlay = null;

        // Pre-build TitleCover behind the intro so hero resampling, badge snapshot, and CSS settle before 19.20s.
        TitleCover cover = buildTitleCover();
        cover.effects().stop();
        cover.setVisible(false);
        cover.setDisable(true);
        pendingTitleCover = cover;

        openingIntro = new OpeningIntro();
        openingIntro.setFocusTraversable(true);
        app.uiLayer.getChildren().addAll(cover, openingIntro);
        attachIntroSkipFilters(openingIntro);
    }

    void advanceOpeningIntro(double dt) {
        if (openingIntro == null) return;
        double prewarm = 0.45 * GameSound.prewarmProgress()
                + 0.55 * PixelFxLayer.cachedStripCount() / Math.max(1.0, PixelFxLayer.totalStripCount());
        boolean dropped = openingIntro.advance(dt, app.music.titlePlaybackSeconds(),
                app.music.hasTitleTrack(), prewarm);
        if (dropped && app.mode == RunMode.INTRO) {
            finishOpeningIntro(false);
        } else if (openingIntro != null && openingIntro.isVeilFinished()) {
            app.uiLayer.getChildren().remove(openingIntro);
            openingIntro = null;
        }
    }

    void finishOpeningIntro(boolean skipped) {
        if (openingIntro == null || app.mode != RunMode.INTRO) return;
        detachIntroSkipFilters();
        TitleCover cover = pendingTitleCover;
        pendingTitleCover = null;
        if (cover != null) {
            cover.setVisible(true);
            cover.setDisable(false);
            cover.effects().start();
        }
        setMode(RunMode.TITLE);
        if (cover != null) GameUi.navigation(cover);
        if (openingIntro != null) openingIntro.beginReveal(skipped);
    }

    private void attachIntroSkipFilters(OpeningIntro intro) {
        introKeyFilter = event -> {
            if (app.mode != RunMode.INTRO || openingIntro != intro) return;
            if (!isIntroSkipKey(event.getCode())) return;
            event.consume();
            finishOpeningIntro(true);
        };
        Runnable bind = () -> {
            if (app.mode != RunMode.INTRO || openingIntro != intro) return;
            Scene scene = intro.getScene();
            if (scene == null && app.uiLayer != null) scene = app.uiLayer.getScene();
            if (scene != null) {
                bindIntroScene(intro, scene);
            } else {
                introSceneListener = (obs, oldScene, newScene) -> {
                    if (newScene != null && app.mode == RunMode.INTRO && openingIntro == intro) {
                        bindIntroScene(intro, newScene);
                    }
                };
                intro.sceneProperty().addListener(introSceneListener);
            }
        };
        if (Platform.isFxApplicationThread()) {
            if (intro.getScene() != null) bind.run();
            else Platform.runLater(bind);
        } else {
            Platform.runLater(bind);
        }
    }

    private void bindIntroScene(OpeningIntro intro, Scene scene) {
        if (introSceneListener != null) {
            intro.sceneProperty().removeListener(introSceneListener);
            introSceneListener = null;
        }
        if (introFilterScene == scene) return;
        introFilterScene = scene;
        if (introKeyFilter != null) scene.addEventFilter(KeyEvent.KEY_PRESSED, introKeyFilter);
        intro.requestFocus();
    }

    private void detachIntroSkipFilters() {
        OpeningIntro intro = openingIntro;
        javafx.beans.value.ChangeListener<Scene> sceneListener = introSceneListener;
        Scene scene = introFilterScene;
        EventHandler<KeyEvent> keyFilter = introKeyFilter;
        introSceneListener = null;
        introFilterScene = null;
        introKeyFilter = null;
        Runnable unbind = () -> {
            if (intro != null && sceneListener != null) intro.sceneProperty().removeListener(sceneListener);
            if (scene != null && keyFilter != null) {
                scene.removeEventFilter(KeyEvent.KEY_PRESSED, keyFilter);
            }
        };
        if (Platform.isFxApplicationThread()) unbind.run();
        else Platform.runLater(unbind);
    }

    private void disposeOpeningIntro() {
        detachIntroSkipFilters();
        if (openingIntro != null) {
            app.uiLayer.getChildren().remove(openingIntro);
            openingIntro = null;
        }
        if (pendingTitleCover != null) {
            pendingTitleCover.effects().stop();
            app.uiLayer.getChildren().remove(pendingTitleCover);
            pendingTitleCover = null;
        }
    }

    static boolean isIntroSkipKey(KeyCode code) {
        return code == KeyCode.ESCAPE || code == KeyCode.SPACE || code == KeyCode.ENTER;
    }

    void showTitle() {
        disposeOpeningIntro();
        app.saves.suspend();
        continuing = recordsCodex = false;
        setMode(RunMode.TITLE);
        app.stages.clearFloor();
        app.uiLayer.getChildren().clear();
        app.modalOverlay = null;
        app.menuOverlay = null;
        TitleCover backdrop = buildTitleCover();
        app.uiLayer.getChildren().add(backdrop);
        GameUi.navigation(backdrop);
    }

    private TitleCover buildTitleCover() {
        String packagedVersion = System.getProperty("jpackage.app-version");
        var rows = new ArrayList<Button>();
        if (!ChambyrinthApp.ROOM_STUDY) app.saves.store.loadRun().ifPresent(data ->
                rows.add(button("继续冒险", () -> continueAdventure(data), true)));
        rows.add(button("开始游戏", () -> app.stages.restartStudy(MeadowStudyLayout.THRESHING_YARD), rows.isEmpty()));
        rows.add(button("每日挑战", app.session::startDailyChallenge, false));
        rows.add(button("总图鉴与战绩", this::showRecords, false));
        rows.add(button("设置", () -> showSettings(false), false));
        rows.add(button("退出", app::exitGame, false));
        return new TitleCover(rows,
                packagedVersion == null ? "\u5f00\u53d1\u7248" : "V" + packagedVersion,
                target -> {
                    if (app.mode == RunMode.TITLE) GameUi.focusFromKeyboard(target);
                });
    }

    void trainingMenu() {
        setMode(RunMode.INTERACTION);
        var route = new OverlayPanel("前往草坪 1-1", ChambyrinthApp.pixelFontFamily);
        route.line("看背景故事并练移动射击、改枪、拉扯与弹反，或直接进入 1-1", 16, "#E2EEF8");
        route.line("背景讲解  →  1 移动射击  →  2 改枪  →  3 机动拉扯  →  4 弹反  →  5 补给", 12, "#829EB8");
        showOverlay(route, List.of(
                overlayButton(ChambyrinthApp.BEGIN_TRAINING, Tier.PRIMARY, Decoration.NONE, this::showTrainingIntro),
                sandboxButton(),
                overlayButton(ChambyrinthApp.SKIP_TRAINING, Tier.STANDARD, Decoration.NONE, ()->{
                    app.settingsStore.markTrainingSeen();
                    closeInteraction();
                    requestWorkshopDeparture();
                })));
    }

    void showTrainingIntro() {
        closeInteraction();
        app.story.introduced = true;
        showStoryScene(StoryScene.trainingIntro(ChambyrinthApp.pixelFontFamily, app.art, app.idleSheet,
                () -> transferTo("移动射击场", app.session::enterTraining), this::closeInteraction, app.router));
    }

    private PauseButton sandboxButton() {
        return overlayButton(ChambyrinthApp.ENTER_SANDBOX, Tier.BRASS, Decoration.NONE,
                () -> transferTo(ChambyrinthApp.ENTER_SANDBOX, app.session::enterSandbox));
    }

    void practiceRange() {
        setMode(RunMode.INTERACTION);
        showOverlay("试射位", "工坊内左键免费试射，DPS 为最近一秒伤害。也可进入演武场练习战术。", List.of(
                overlayButton("关闭", Tier.PRIMARY, Decoration.ESC, this::closeInteraction), sandboxButton()));
    }

    void sandboxMenu() {
        setMode(RunMode.INTERACTION);
        showOverlay(sandboxMenuPanel());
    }

    OverlayPanel sandboxMenuPanel() {
        var panel = new OverlayPanel("切换演练项目", ChambyrinthApp.pixelFontFamily, 560);
        panel.line("不消耗工坊装备与进度。", 14, "#ADC5DA");
        panel.separator();
        var activeDrill = app.sandbox == null ? TacticalSandbox.Drill.SWITCH_COMBO : app.sandbox.drill;
        var previewTitle = panel.line(activeDrill.title, 15, "#FFE080");
        previewTitle.setId("sandbox-menu-preview-title");
        // Seed with the longest drill tip so OverlayPanel reserves full wrapped height upfront.
        var longestTip = java.util.Arrays.stream(TacticalSandbox.Drill.values())
                .map(this::sandboxDrillTip)
                .max(java.util.Comparator.comparingInt(String::length))
                .orElse("");
        var previewTip = panel.line(longestTip, 14, "#E2EEF8");
        previewTip.setId("sandbox-menu-preview-tip");
        var previewPad = panel.line("演练踏板：" + (activeDrill.pad == null ? "无需踏板，直接开镜试射远靶" : activeDrill.pad),
                13, "#7DE89A");
        previewPad.setId("sandbox-menu-preview-pad");

        Consumer<TacticalSandbox.Drill> showDrill = drill -> {
            previewTitle.setText(drill.title + (drill == activeDrill ? "（当前）" : ""));
            previewTip.setText(sandboxDrillTip(drill));
            previewPad.setText("演练踏板：" + (drill.pad == null ? "无需踏板，直接开镜试射远靶" : drill.pad));
        };
        showDrill.accept(activeDrill);

        var drillButtons = new LinkedHashMap<PauseButton, TacticalSandbox.Drill>();
        for (var drill : TacticalSandbox.Drill.values()) {
            boolean current = drill == activeDrill;
            var btn = overlayButton(drill.title, current ? Tier.BRASS : Tier.STANDARD,
                    panel.buttonWidth(), 42, Decoration.NONE,
                    () -> transferTo(drill.title, () -> app.session.loadDrill(drill)));
            drillButtons.put(btn, drill);
            btn.focusedProperty().addListener((o, a, focused) -> { if (focused) showDrill.accept(drill); });
            btn.hoverProperty().addListener((o, a, hovered) -> { if (hovered) showDrill.accept(drill); });
            panel.button(btn);
        }
        panel.button(overlayButton("继续演练", Tier.PRIMARY, panel.buttonWidth(), 44, Decoration.ESC, this::closeInteraction));

        javafx.beans.value.ChangeListener<javafx.scene.Node> ownerSync = (o, oldOwner, newOwner) -> {
            if (newOwner instanceof PauseButton btn && drillButtons.containsKey(btn)) {
                showDrill.accept(drillButtons.get(btn));
            }
        };
        panel.sceneProperty().addListener((o, oldScene, newScene) -> {
            if (oldScene != null) oldScene.focusOwnerProperty().removeListener(ownerSync);
            if (newScene != null) {
                newScene.focusOwnerProperty().addListener(ownerSync);
                ownerSync.changed(null, null, newScene.getFocusOwner());
            }
        });
        return panel;
    }

    private String sandboxDrillTip(TacticalSandbox.Drill drill) {
        return switch (drill) {
            case BATTLE_SLOT -> drill.tip.formatted(app.router.keyLabel(InputRouter.Action.BATTLE_SLOT));
            case SWITCH_COMBO, PARRY_RESCUE -> drill.tip.formatted(app.router.keyLabel(InputRouter.Action.SWITCH_WEAPON));
            case SNIPER_SCOPE -> drill.tip;
        };
    }

    void showTrainingFightBriefing() {
        boolean melee=app.training.area==WorkshopTraining.Area.MELEE;
        String instructions=melee ? """
                工坊师父：「冲刺顺手了，放一批近战和远程怪进来练拉扯。」
                护盾打空就会掉血，血空一样会倒。
                遇弹幕、围堵或地刺毒雾陷阱，按 %s 借冲刺无敌直接穿过去。""".formatted(app.router.keyLabel(InputRouter.Action.DASH))
                : """
                工坊师父：「举盾顺手了，放株吐籽花练练真家伙。」
                鼠标指着飞来的种弹，贴近时轻点右键完美弹反；
                弹反后 %s 秒内按 %s 接快切反击，前 %s 秒算完美切枪。""".formatted(
                        CombatManual.SWITCH_SECONDS, app.router.keyLabel(InputRouter.Action.SWITCH_WEAPON), CombatManual.PERFECT_SECONDS);
        setMode(RunMode.INTERACTION);
        showOverlay(melee ? "机动拉扯实战" : "弹反实战",instructions,
                List.of(overlayButton("知道了", Tier.PRIMARY, Decoration.NONE, () -> {
                    // Retire the E prompt before the dialog restores the playing layer.
                    app.trainingMarker.setVisible(false);
                    closeInteraction();
                    app.shots.clearPellets();
                    app.reflect.release();
                    app.battleDoors.close(app.training.area.room);
                    app.training.startFight(new Point2D(app.playerX,app.playerY));
                    app.syncTrainingHud();
                })));
    }

    void readPaper(MillStory.Paper paper) {
        GameSound.INTERACT.play();
        app.story.keep(paper);
        app.saves.checkpoint();
        if (paper == MillStory.Paper.FERRY && !app.story.answeredKnock) {
            showOar(false);
            return;
        }
        boolean original = paper == MillStory.Paper.PACKING || paper == MillStory.Paper.ORDER;
        showInteraction(paper.title, paper.text, "#FFE6A8", original ? "关闭" : "收好");
    }

    private void showOar(boolean again) {
        setMode(RunMode.INTERACTION);
        var oar = MillStory.Paper.FERRY;
        var panel = new OverlayPanel(oar.title,ChambyrinthApp.pixelFontFamily);
        panel.line(oar.text,16,"#FFE6A8");
        if (again) panel.line("笃、笃、笃。对岸的灯亮了。",16,"#8EE9F6");
        showOverlay(panel,List.of(
                overlayButton(again ? "再敲三下" : "敲三下",Tier.BRASS,Decoration.NONE,() -> {
                    GameSound.REEL_LATCH.play();
                    if (!again) { showOar(true); return; }
                    app.story.answeredKnock = true;
                    showInteraction("水下的回音", "老麦在岸上喊：「听见啦！」\n你刚要放下桨，船底下也响了三声。", "#FFE6A8", "收好");
                }), overlayButton("收好",Tier.STANDARD,Decoration.ESC,this::closeInteraction)));
    }

    void showStoryScene(StoryScene scene) {
        setMode(RunMode.INTERACTION);
        app.modalOverlay = centeredOverlay(scene);
        app.uiLayer.getChildren().add(app.modalOverlay);
        GameUi.navigation(app.modalOverlay);
    }

    void showWorkshopStory() {
        app.story.introduced = true;
        int visit = app.stageNumber >= 5 ? 5 : app.stageNumber >= 4 ? 4 : 1;
        showStoryScene(StoryScene.workshop(ChambyrinthApp.pixelFontFamily, app.art, app.idleSheet, visit,
                app.economy.passives(app.stageNumber), () -> { closeInteraction(); showPassives(); }, this::closeInteraction,app.router));
    }

    void startDialogue() {
        openDialogue(new RiverDialogue(ChambyrinthApp.pixelFontFamily,app.story,app.page,app.stageNumber,this::closeInteraction,app.router,app.settingsStore.visuals()));
    }

    void startSpiritDialogue(List<MillStory.DialogueLine> script) {
        GameSound.REEL_LATCH.play();
        openDialogue(new RiverDialogue(ChambyrinthApp.pixelFontFamily,script,this::closeInteraction,app.router,app.settingsStore.visuals()));
    }

    private void openDialogue(RiverDialogue dialogue) {
        setMode(RunMode.INTERACTION);
        app.modalOverlay = centeredOverlay(dialogue);
        app.modalOverlay.setBackground(Background.fill(Color.rgb(5,10,20,.27)));
        StackPane.setAlignment(dialogue,Pos.BOTTOM_CENTER);
        StackPane.setMargin(dialogue,new Insets(0,0,34,0));
        app.uiLayer.getChildren().add(app.modalOverlay);
        GameUi.navigation(app.modalOverlay);
    }

    void showDiscoveryDetail(DiscoveryAlertHud.Card card) {
        if (card == null) return;
        int remaining = app.discoveryHud == null ? 0 : app.discoveryHud.unreadCount();
        var panel = DiscoveryAlertHud.detailPanel(card, ChambyrinthApp.pixelFontFamily, remaining,
                () -> {
                    var next = app.discoveryHud == null ? null : app.discoveryHud.pollNext();
                    if (next != null) showDiscoveryDetail(next);
                    else closeInteraction();
                },
                this::closeInteraction,
                (text, isClose) -> {
                    int w = remaining > 0 ? 210 : 220;
                    if (isClose) return overlayButton(text, Tier.PRIMARY, w, 44, Decoration.ESC, this::closeInteraction);
                    return overlayButton(text, Tier.BRASS, w, 44, Decoration.NONE, () -> {
                        var next = app.discoveryHud == null ? null : app.discoveryHud.pollNext();
                        if (next != null) showDiscoveryDetail(next);
                        else closeInteraction();
                    });
                });
        setMode(RunMode.INTERACTION);
        showOverlay(panel);
    }

    void showBriefing() {
        if (app.floorTransfer != null || app.inBattle() || app.mode != RunMode.PLAYING) return;
        if (app.workshop) { showWorkshopStory(); return; }
        if (app.page == null) return;
        app.settingsStore.markBriefingSeen(app.stageNumber);
        setMode(RunMode.INTERACTION);
        var panel = new StoryPanel(ChambyrinthApp.pixelFontFamily, app.stageNumber, app.stages.river, app.page,
                app.story.question(app.stageNumber,app.page),app.story.reply(app.stageNumber,app.page),
                this::closeInteraction, () -> showPaper(0), app.story.papers().size(),
                () -> showGuide(GuideKind.WEAPONS), () -> showGuide(GuideKind.ENEMIES), () -> showGuide(GuideKind.PROPS),
                app.router, app.settingsStore.visuals());
        app.modalOverlay = centeredOverlay(panel);
        app.uiLayer.getChildren().add(app.modalOverlay);
        GameUi.navigation(app.modalOverlay);
    }

    private enum GuideKind { WEAPONS, ENEMIES, PROPS }

    private void showGuide(GuideKind kind) {
        var journal = app.modalOverlay;
        app.uiLayer.getChildren().remove(journal);
        Runnable back = () -> {
            app.uiLayer.getChildren().remove(app.modalOverlay);
            app.modalOverlay = journal;
            app.uiLayer.getChildren().add(journal);
            GameUi.focusFirst(journal);
        };
        FieldGuidePanel guide = switch (kind) {
            case WEAPONS -> new WeaponGuidePanel(ChambyrinthApp.pixelFontFamily, app.stageNumber, app.weapons, app.session.runWeapons, back, this::closeInteraction);
            case ENEMIES -> new BestiaryPanel(ChambyrinthApp.pixelFontFamily, app.stageNumber, app.session.runEnemies, back, this::closeInteraction);
            case PROPS -> new PropGuidePanel(ChambyrinthApp.pixelFontFamily, app.stageNumber, app.story.props,
                    MeadowStudyLayout.forRoom(app.gameMap.room(app.currentRoomId)), app.session.runProps, back, this::closeInteraction, app.router);
        };
        app.modalOverlay = centeredOverlay(guide);
        app.uiLayer.getChildren().add(app.modalOverlay);
        GameUi.navigation(app.modalOverlay);
    }

    private void showPaper(int index) {
        app.uiLayer.getChildren().remove(app.modalOverlay);
        var papers = app.story.papers();
        var paper = papers.get(index);
        var panel = new OverlayPanel(paper.title, ChambyrinthApp.pixelFontFamily);
        panel.line("图鉴纸条   " + (index+1) + " / " + papers.size(),14,"#8EE9F6");
        panel.line(paper.text,16,"#FFE6A8");
        var actions = new ArrayList<PauseButton>();
        if (papers.size()>1) actions.add(overlayButton("下一张",Tier.BRASS,Decoration.NONE,
                () -> showPaper((index+1)%papers.size())));
        actions.add(overlayButton("回到图鉴",Tier.PRIMARY,Decoration.NONE, () -> {
            closeInteraction();
            showBriefing();
        }));
        showOverlay(panel,actions);
    }

    private void showEpilogue() {
        app.menuOverlay.setVisible(false);
        app.story.keep(MillStory.Paper.LAST);
        var panel = new EpiloguePanel(ChambyrinthApp.pixelFontFamily, app.story, () -> {
            app.uiLayer.getChildren().remove(app.modalOverlay);
            app.modalOverlay = null;
            app.menuOverlay.setVisible(true);
            GameUi.focusFirst(app.menuOverlay);
        }, app.settingsStore.visuals());
        app.modalOverlay = centeredOverlay(panel);
        app.uiLayer.getChildren().add(app.modalOverlay);
        GameUi.navigation(app.modalOverlay);
    }

    void toggleMap() {
        if (app.combatHud == null || app.gameMap == null || app.inBattle()) return;
        GameSound.MENU.play();
        app.mapExpanded = !app.mapExpanded;
        setMode(app.mapExpanded ? RunMode.MAP : RunMode.PLAYING);
        app.combatHud.expandMap(app.mapExpanded);
        if (app.shots != null) app.shots.feedback.setVisible(!app.mapExpanded);
        app.drawRoomMap();
    }

    void panel(VBox content) {
        setMode(RunMode.INTERACTION);
        app.modalOverlay=centeredOverlay(content);
        app.uiLayer.getChildren().add(app.modalOverlay);
        if (EconomyPanel.SHOP_ID.equals(content.getId())) GameUi.focusFirst(app.modalOverlay);
        else if (!WorkshopPanel.ID.equals(content.getId())) GameUi.navigation(app.modalOverlay);
    }
    private void claimCue(String id) {
        if (app.shots == null) return;
        var player = new javafx.geometry.Point2D(app.playerX,app.playerY);
        app.interactables.stream().filter(f -> id.equals(f.id()))
                .min(java.util.Comparator.comparingDouble(f -> player.distance(f.x(),f.y())))
                .ifPresent(f -> app.shots.bodyCues.playAtOrigin("holy/blessing",f.x(),f.y(),72.0/80,1.1,.68,false));
    }

    void showPassives() {
        panel(EconomyPanel.passives(app.economy,app.stageNumber,app.loop.label(app.stageNumber),()->{
            refreshStats();
            if (app.tutorialCue!=null) {
                app.uiLayer.getChildren().remove(app.tutorialCue);
                app.tutorialCue=null;
            }
            claimCue("能力选择");
            for (var f:app.interactables) if (f.id().equals("能力选择")) f.sprite().setOpacity(.5);
        },this::closeInteraction,ChambyrinthApp.pixelFontFamily));
    }
    void showExitPortal() {
        boolean finalStage = app.stageNumber == CampaignLoop.LAST_STAGE;
        if (app.session.bossFloor() && !app.bossDefeated) return;
        if (app.loop == CampaignLoop.FIRST) {
            String next = CampaignLoop.workshopBefore(app.stageNumber+1) ? "安全工坊" : "运粮河 " + app.loop.label(app.stageNumber+1);
            showStoryScene(StoryScene.crossing(ChambyrinthApp.pixelFontFamily,app.stageNumber,app.story.crossing(app.stageNumber),next,
                    () -> transferTo(next,app.session::advanceStage),this::closeInteraction,null));
            return;
        }
        setMode(RunMode.INTERACTION);
        String next = app.loop.destinationAfter(app.stageNumber);
        var portal = new OverlayPanel(finalStage ? "草坪通关" : "出口传送门", ChambyrinthApp.pixelFontFamily);
        portal.line(finalStage ? "凯旋回家，查看本局战报" : "前往 " + next, 20, "#E2EEF8");
        var actions = new ArrayList<PauseButton>();
        actions.add(overlayButton(finalStage ? "凯旋回家" : "确认传送", Tier.PRIMARY, Decoration.NONE,
                () -> transferTo(next, app.session::advanceStage)));
        portal.line("传送奖励：改枪券 +1", 16, "#58E6FF");
        actions.add(overlayButton("继续探索", Tier.STANDARD, Decoration.ESC, this::closeInteraction));
        showOverlay(portal, actions);
    }

    void requestWorkshopDeparture() {
        if (!app.economy.passivePending(app.stageNumber)) {
            leaveWorkshop();
            return;
        }
        setMode(RunMode.INTERACTION);
        var departure = new OverlayPanel("离开工坊", ChambyrinthApp.pixelFontFamily);
        departure.line("能力老虎机还亮着。现在离开，就错过这次选择了。", 18, "#FFE080");
        showOverlay(departure, List.of(
                overlayButton("选择能力", Tier.PRIMARY, Decoration.NONE, ()->{closeInteraction();showPassives();}),
                overlayButton("直接离开", Tier.STANDARD, Decoration.NONE, this::leaveWorkshop),
                overlayButton("留下", Tier.STANDARD, Decoration.ESC, this::closeInteraction)));
    }

    private void leaveWorkshop() {
        transferTo("运粮河 " + app.loop.label(app.stageNumber), app.stages::startCampaignStage);
    }

    void transferTo(String destination, Runnable loadFloor) {
        if (app.floorTransfer != null) return;
        Point2D departure = transferAnchor(true);
        if (app.mode == RunMode.INTERACTION) app.uiLayer.getChildren().remove(app.modalOverlay);
        setMode(RunMode.TRANSFER);
        GameSound.TELEPORT.play();
        app.floorTransfer = new FloorTransfer(app.transferArt, destination, departure, app.settingsStore.visuals(), () -> {
            GameSound.prewarmAll();
            PixelFxLayer.prewarmAll();
            loadFloor.run();
            app.floorTransfer.arriveAt(transferAnchor(false));
            arrivalMode = app.mode;
            app.mode = RunMode.TRANSFER;
        });
        app.transferLayer.getChildren().add(app.floorTransfer.view);
        app.floorTransfer.view.requestFocus();
    }

    private Point2D transferAnchor(boolean departing) {
        if (app.player == null || app.mode == RunMode.TITLE || app.mode == RunMode.DEFEAT)
            return new Point2D(getAppWidth() / 2.0, getAppHeight() / 2.0);

        double x = app.playerX, y = app.playerY;
        if (departing && (app.mode == RunMode.PLAYING || app.mode == RunMode.INTERACTION)) {
            // By the time the player confirms, the modal has disabled interactionTarget().
            for (ChambyrinthApp.Fixture fixture : app.interactables) {
                boolean portal = switch (fixture.id()) {
                    case "homeExit", "workshopExit", "trainingExit", "传送门" -> true;
                    default -> false;
                };
                if (portal && Math.hypot(fixture.x() - app.playerX, fixture.y() - app.playerY) < 84) {
                    x = fixture.x();
                    y = fixture.entity().getY() + fixture.sprite().getFitHeight() / 2;
                    break;
                }
            }
        }
        var viewport = getGameScene().getViewport();
        return new Point2D((x - viewport.getX()) * viewport.getZoom(),
                           (y - viewport.getY()) * viewport.getZoom());
    }

    void result(boolean won) {
        if (!won && app.training != null) {
            showTrainingDefeat();
            return;
        }
        boolean epilogue = won && !app.dailyRun && app.loop == CampaignLoop.FIRST
                && app.stageNumber == CampaignLoop.LAST_STAGE;
        if (epilogue) app.story.keep(MillStory.Paper.LAST);
        app.saves.settle(won);
        (won ? GameSound.VICTORY : GameSound.DEFEAT).play();
        setMode(RunMode.DEFEAT);
        var summary = new OverlayPanel(app.loop.settlementTitle(won), ChambyrinthApp.pixelFontFamily, 520);
        int half = summary.halfButtonWidth();
        app.lastReportText = app.session.buildRunReport(won);
        if (app.dailyRun) summary.line(DailyChallenge.label(app.dailyDate) + "    种子 " + app.runSeed, 15, "#FFE080");
        summary.line(app.loop.label(app.stageNumber) + "    用时 " + RunSession.formatDuration(app.session.runElapsed)
                + "    清房 " + app.clearedRooms, 16, "#E2EEF8");
        summary.line("弹反 " + app.session.parryCount + "（完美 " + app.session.perfectParryCount
                + "）    机关击杀 " + app.session.trapKills, 15, "#B8E6D0");
        summary.line("开箱 " + app.chestsTaken + "    金币 " + app.vitals.coins(), 16, "#FFE080");
        String equipment = app.weapons.loadoutText();
        if (!equipment.isEmpty()) {
            summary.separator();
            summary.line(equipment, 14, "#BADAF8");
        }
        summary.passives(app.economy.passiveNames());
        if (won) {
            summary.separator();
            summary.line("阿禾还在铁门后面。地窖里的铁盖响了三声。", 16, "#FFE080");
            summary.button(overlayButton("展开饼纸", Tier.BRASS, summary.buttonWidth(), Decoration.NONE, this::showEpilogue));
        }
        var copy = overlayButton("\u590d\u5236\u6218\u62a5", Tier.STANDARD, half, 44, Decoration.NONE, app.session::copyRunReport);
        var export = overlayButton("\u5bfc\u51fa\u6218\u62a5", Tier.STANDARD, half, 44, Decoration.NONE, app.session::exportRunReport);
        var retry = overlayButton("\u91cd\u8bd5", Tier.PRIMARY, half, 44, Decoration.NONE, app.session::restartCurrentRun);
        var title = overlayButton("\u8fd4\u56de\u6807\u9898", Tier.STANDARD, half, 44, Decoration.ESC, this::showTitle);
        summary.buttonRow(List.of(copy, export));
        summary.buttonRow(List.of(retry, title));
        summary.finish();
        showOverlay(summary);
        if (epilogue) showEpilogue();
    }

    private void showTrainingDefeat() {
        GameSound.DEFEAT.play();
        setMode(RunMode.DEFEAT);
        var area = app.training.area;
        var panel = new OverlayPanel("练习失败", ChambyrinthApp.pixelFontFamily, 480);
        panel.line("在「" + area.title + "」倒下了。", 18, "#FF9CA8");
        panel.line("护盾打空就会扣血。被围或遇弹幕时，按 " + app.router.keyLabel(InputRouter.Action.DASH)
                + " 借冲刺无敌穿过去，或绕石掩体边退边打。", 15, "#E2EEF8");
        int half = panel.halfButtonWidth();
        var retry = overlayButton("重练本站", Tier.PRIMARY, half, 44, Decoration.NONE, app.session::retryTrainingArea);
        var leave = overlayButton("返回工坊", Tier.STANDARD, half, 44, Decoration.ESC,
                () -> app.session.leaveTraining(false));
        panel.buttonRow(List.of(retry, leave));
        panel.finish();
        showOverlay(panel);
    }

    void showInteraction(String title, String body) { showInteraction(title, body, "#E2EEF8", "关闭", 14); }

    void showInteraction(String title, String body, String accent, String closeText) {
        showInteraction(title, body, accent, closeText, 18);
    }

    void showInteraction(String title, String body, String accent, String closeText, int size) {
        setMode(RunMode.INTERACTION);
        var panel = new OverlayPanel(title, ChambyrinthApp.pixelFontFamily);
        app.interactionTitle = panel.heading;
        interactionBody = panel.line(body, size, accent);
        interactionClose = pauseButton(closeText, Tier.PRIMARY, 216, 42, Decoration.ESC, this::closeInteraction);
        showOverlay(panel, List.of(interactionClose));
    }

    void openEventRoom(EventRoom.Type type) {
        EventRoom event=app.session.eventRooms.get(app.currentRoomId);
        if(event==null || event.type!=type) {
            showInteraction(type.title,"这个事件房当前不可用。","#E2EEF8","关闭");
            return;
        }
        if(event.used()) {
            showInteraction(type.title,"这里已经完成了事件。","#A9B7C6","关闭");
            return;
        }
        if (type == EventRoom.Type.FORGE) {
            showEventForge(event, null, 0);
            return;
        }
        setMode(RunMode.INTERACTION);
        var panel = new OverlayPanel(type.title, ChambyrinthApp.pixelFontFamily, 520);
        int full = panel.buttonWidth();
        switch (type) {
            case ALTAR -> {
                var offers = event.altarOffers(app.weapons);
                panel.line("最大生命 -1，顶级改件优先装入空槽，否则放入背包", 14, "#FF7B92");
                if (app.vitals.maxHealth() <= 1) {
                    panel.line("最大生命仅剩 1 点，无法献祭", 14, "#A9B7C6");
                } else if (offers.isEmpty()) {
                    panel.line("当前无可选顶级改件", 14, "#A9B7C6");
                } else {
                    var preview = new LinkedHashMap<PauseButton, WeaponMod>();
                    for (var mod : offers) {
                        var choice = overlayButton(mod.name + "（" + mod.theme.name + "流派）",
                                Tier.PRIMARY, full, Decoration.NONE, () -> claimAltar(event, mod));
                        choice.setAccessibleText("献祭最大生命 1 点，换取" + mod.name);
                        choice.setAccessibleHelp(mod.name + "\n" + app.economy.partDetails(mod));
                        preview.put(choice, mod);
                        panel.button(choice);
                    }
                    panel.partPreview(preview, mod -> mod.descriptionFor(app.weapons.compatibleProfile(mod)));
                }
            }
            case TRIAL -> {
                panel.line("%d 秒内击败 %d 只精英  →  改枪券 +%d".formatted(
                        EventRoom.TRIAL_SECONDS, EventRoom.TRIAL_ELITES, EventRoom.TRIAL_TICKETS), 16, "#FFE080");
                panel.line("敲钟后封锁房间，超时仍需清场才能离开", 14, "#FF7B92");
                var start = overlayButton("敲钟开始试炼", Tier.PRIMARY, full, Decoration.NONE, () -> startEventTrial(event));
                start.setAccessibleText("敲钟开始精英试炼");
                start.setAccessibleHelp("%d 秒内击败 %d 只精英可获 %d 张改枪券，超时仍需清场。".formatted(
                        EventRoom.TRIAL_SECONDS, EventRoom.TRIAL_ELITES, EventRoom.TRIAL_TICKETS));
                panel.button(start);
            }
            case FORGE -> throw new IllegalStateException("Opened through the forge picker");
        }
        var leave = overlayButton("离开", Tier.STANDARD, full, Decoration.ESC, this::closeInteraction);
        leave.setAccessibleText("离开" + type.title);
        panel.button(leave);
        panel.finish();
        showOverlay(panel);
    }

    private void claimAltar(EventRoom event,WeaponMod mod) {
        if (!event.claimAltar(app.weapons, app.vitals, mod)) { closeInteraction(); return; }
        GameSound.EVENT_ALTAR.play();
        var altar = app.interactables.stream().filter(f -> "event-altar".equals(f.id()))
                .min(java.util.Comparator.comparingDouble(f -> Math.hypot(f.x() - app.playerX, f.y() - app.playerY)))
                .orElse(null);
        Runnable extinguish = () -> {
            if (altar != null && altar.sprite() != null) {
                EventAltarArt.setSpent(altar.sprite());
                if (altar.sprite().getParent() instanceof javafx.scene.Group group) {
                    var light = group.lookup("#fixture-light");
                    if (light != null) {
                        light.opacityProperty().unbind();
                        group.getChildren().remove(light);
                    }
                }
            }
        };
        if (app.shots != null && altar != null) {
            app.shots.playAltarAscension(
                    new Point2D(app.playerX, app.playerY - 12),
                    () -> new Point2D(app.playerX, app.playerY - 12),
                    new Point2D(altar.x(), altar.y() - 24),
                    mod, app.settingsStore.visuals(), extinguish);
        } else {
            extinguish.run();
        }
        closeInteraction();
        app.noticeText.setText(ChambyrinthApp.altarNotice(mod, event.altarTarget()));
        app.noticeTime = 5;
        app.refreshLoadout();
    }

    private void startEventTrial(EventRoom event) {
        if (!event.used() && app.battle != null) app.saves.beforeCombat();
        if (!event.used() && app.battle != null
                && app.battle.startEventTrial(app.currentRoomId, new Point2D(app.playerX,app.playerY))) {
            app.economy.beginBattle();
            var bell = app.interactables.stream().filter(f -> "event-trial".equals(f.id()))
                    .min(java.util.Comparator.comparingDouble(f -> Math.hypot(f.x() - app.playerX, f.y() - app.playerY)))
                    .orElse(null);
            if (app.shots != null && bell != null) {
                var visuals = app.settingsStore.visuals();
                javafx.scene.Group fixtureGroup = bell.sprite() != null
                        && bell.sprite().getParent() instanceof javafx.scene.Group g ? g : null;
                app.shots.playTrialBellToll(
                        new Point2D(bell.x(), bell.y()),
                        fixtureGroup,
                        visuals,
                        () -> {
                            GameSound.EVENT_TRIAL_BELL.play();
                            double shake = visuals.get(VisualOptions.Channel.SHAKE);
                            if (shake > 1e-4) app.shootingCamera.slam(0.55 * shake);
                        },
                        () -> {
                            if (bell.sprite() != null) bell.sprite().setImage(EventTrialBellArt.image(event.used()));
                        },
                        active -> {
                            if (bell.sprite() != null) {
                                bell.sprite().setImage(active
                                        ? EventTrialBellArt.imageFrameOnly()
                                        : EventTrialBellArt.image(event.used()));
                            }
                        });
            } else {
                GameSound.EVENT_TRIAL_BELL.play();
            }
        }
        closeInteraction();
    }

    private void showEventForge(EventRoom event, WeaponMod first, int page) {
        setMode(RunMode.INTERACTION);
        var choices = event.forgeMaterials(app.weapons, first);
        var panel = new OverlayPanel(event.type.title, ChambyrinthApp.pixelFontFamily, 520);
        int full = panel.buttonWidth();
        int half = panel.halfButtonWidth();
        int pageSize = 4;
        int pages = Math.max(1, (choices.size() + pageSize - 1) / pageSize);
        String stepLine = first == null ? "选择第 1 件库存改件（不耗已装备）" : "已选 " + first.name + "，选择第 2 件";
        if (pages > 1) stepLine += "（%d/%d）".formatted(page + 1, pages);
        panel.line(stepLine, 14, "#91E7CC");
        if (choices.isEmpty()) panel.line("库存中无可重铸为更高品质的组合", 14, "#A9B7C6");
        var preview = new LinkedHashMap<PauseButton, WeaponMod>();
        for (var mod : choices.stream().skip((long) page * pageSize).limit(pageSize).toList()) {
            int count = app.weapons.reserveCount(mod) - (first == mod ? 1 : 0);
            var choice = overlayButton(mod.name + " ×" + count + "（" + mod.quality.label + "）",
                    Tier.STANDARD, full, Decoration.NONE, () -> {
                        if (first == null) showEventForge(event, mod, 0);
                        else confirmEventForge(event, event.forgeOffer(app.weapons, first, mod), page);
                    });
            choice.setAccessibleText((first == null ? "选择第 1 件材料 " : "选择第 2 件材料 ")
                    + mod.name + "，可用 " + count + " 件，" + mod.quality.label);
            choice.setAccessibleHelp(mod.name + "\n" + app.economy.partDetails(mod));
            preview.put(choice, mod);
            panel.button(choice);
        }
        if (!preview.isEmpty()) {
            panel.partPreview(preview, mod -> mod.descriptionFor(app.weapons.compatibleProfile(mod)));
        }
        if (pages > 1) {
            var prev = overlayButton("上一页", Tier.STANDARD, half, 44, Decoration.NONE,
                    () -> showEventForge(event, first, page - 1));
            prev.setAccessibleText("上一页材料列表");
            if (page == 0) {
                prev.setDisable(true);
                prev.setAccessibleHelp("已在第一页");
            }
            var next = overlayButton("下一页", Tier.STANDARD, half, 44, Decoration.NONE,
                    () -> showEventForge(event, first, page + 1));
            next.setAccessibleText("下一页材料列表");
            if (page + 1 >= pages) {
                next.setDisable(true);
                next.setAccessibleHelp("已在最后一页");
            }
            panel.buttonRow(List.of(prev, next));
        }
        if (first != null) {
            var reselect = overlayButton("重选第一件", Tier.STANDARD, half, 44, Decoration.NONE,
                    () -> showEventForge(event, null, 0));
            reselect.setAccessibleText("返回重选第一件材料");
            var leave = overlayButton("离开", Tier.STANDARD, half, 44, Decoration.ESC, this::closeInteraction);
            leave.setAccessibleText("离开" + event.type.title);
            panel.buttonRow(List.of(reselect, leave));
        } else {
            var leave = overlayButton("离开", Tier.STANDARD, full, 44, Decoration.ESC, this::closeInteraction);
            leave.setAccessibleText("离开" + event.type.title);
            panel.button(leave);
        }
        panel.finish();
        showOverlay(panel);
    }

    private void confirmEventForge(EventRoom event, EventRoom.ForgeOffer offer, int page) {
        if (offer == null) { showEventForge(event, null, 0); return; }
        var panel = new OverlayPanel(event.type.title, ChambyrinthApp.pixelFontFamily, 520);
        int full = panel.buttonWidth();
        int half = panel.halfButtonWidth();
        panel.line("消耗库存：" + offer.first().name + " + " + offer.second().name, 14, "#FF7B92");
        panel.line("重铸获得  →  " + offer.result().name + "（入库）", 15, "#91E7CC");
        var confirm = overlayButton("确认重铸", Tier.PRIMARY, full, Decoration.NONE, () -> forgeEvent(event, offer));
        confirm.setAccessibleText("确认消耗 " + offer.first().name + " 与 " + offer.second().name
                + "，重铸获得 " + offer.result().name);
        confirm.setAccessibleHelp(offer.result().name + "\n" + app.economy.partDetails(offer.result()));
        var preview = new LinkedHashMap<PauseButton, WeaponMod>();
        preview.put(confirm, offer.result());
        panel.partPreview(preview, mod -> mod.descriptionFor(app.weapons.compatibleProfile(mod)));
        panel.button(confirm);
        var reselect = overlayButton("重选第二件", Tier.STANDARD, half, 44, Decoration.NONE,
                () -> showEventForge(event, offer.first(), page));
        reselect.setAccessibleText("返回重选第二件材料");
        var leave = overlayButton("离开", Tier.STANDARD, half, 44, Decoration.ESC, this::closeInteraction);
        leave.setAccessibleText("取消重铸并离开" + event.type.title);
        panel.buttonRow(List.of(reselect, leave));
        panel.finish();
        showOverlay(panel);
    }

    private void forgeEvent(EventRoom event,EventRoom.ForgeOffer offer) {
        if (!event.claimForge(app.weapons, offer)) {
            closeInteraction();
            return;
        }
        GameSound.EVENT_FORGE.play();
        var forge = app.interactables.stream().filter(f -> "event-forge".equals(f.id()))
                .min(java.util.Comparator.comparingDouble(f -> Math.hypot(f.x() - app.playerX, f.y() - app.playerY)))
                .orElse(null);
        Runnable extinguish = () -> {
            if (forge != null && forge.sprite() != null) {
                EventForgeArt.setSpent(forge.sprite());
                if (forge.sprite().getParent() instanceof javafx.scene.Group group) {
                    var light = group.lookup("#fixture-light");
                    if (light != null) {
                        light.opacityProperty().unbind();
                        group.getChildren().remove(light);
                    }
                }
            }
        };
        if (app.shots != null && forge != null) {
            var visuals = app.settingsStore.visuals();
            app.shots.playForgeAnvil(
                    new Point2D(app.playerX, app.playerY - 12),
                    () -> new Point2D(app.playerX, app.playerY - 12),
                    new Point2D(forge.x(), forge.y()),
                    offer.first(), offer.second(), offer.result(), visuals,
                    power -> {
                        double shake = visuals.get(VisualOptions.Channel.SHAKE);
                        if (shake > 1e-4) app.shootingCamera.slam(power * shake);
                    },
                    extinguish,
                    active -> {
                        if (forge.sprite() != null) {
                            forge.sprite().setImage(active
                                    ? EventForgeArt.imageFrameOnly()
                                    : EventForgeArt.image(false));
                        }
                    });
        } else {
            extinguish.run();
        }
        closeInteraction();
        app.noticeText.setText("改件熔炉："+offer.result().name+" 已入库\n"+app.economy.partDetails(offer.result()));
        app.noticeTime=5;
        app.updateCombatHud(0);
    }

    void closeInteraction() {
        app.saves.checkpoint();
        chestPanelDelay=0;
        if (app.modalOverlay != null) {
            app.uiLayer.getChildren().remove(app.modalOverlay);
            if (app.menuOverlay == app.modalOverlay) app.menuOverlay = null;
            app.modalOverlay = null;
        }
        setMode(RunMode.PLAYING);
    }

    boolean capturingKeybind;
    private KeybindPanel keybindPanel;

    void handleEscape() {
        if (capturingKeybind) {
            keybindPanel.cancelCapture();
            return;
        }
        if (keybindPanel != null) {
            GameSound.MENU.play();
            showSettings(settingsFromPause);
            return;
        }
        // Delegated actions own their tick. Blocked modes stay silent.
        switch (app.mode) {
            case INTRO -> { finishOpeningIntro(true); return; }
            case MAP -> { toggleMap(); return; }
            case DEFEAT -> {
                if (app.training != null) {
                    app.session.leaveTraining(false);
                    return;
                }
                if (app.modalOverlay != null && app.uiLayer.getChildren().contains(app.modalOverlay)
                        && app.modalOverlay.getChildren().getFirst() instanceof EpiloguePanel end) {
                    end.back.fire();
                    return;
                }
                showTitle();
            }
            case LOADOUT, PLAYING -> showPause();
            case MOD_TEST -> resume();
            case SETTINGS -> closeSettings();
            case INTERACTION -> {
                var content = app.modalOverlay != null && !app.modalOverlay.getChildren().isEmpty()
                        ? app.modalOverlay.getChildren().getFirst() : null;
                if (app.modalOverlay instanceof PauseMenu) showPause();
                else if (content instanceof CodexPanel) showHomeRecords();
                else if (content instanceof FieldGuidePanel guide) {
                    guide.back.fire();
                    return;
                } else closeInteraction();
            }
            case PAUSED -> {
                if (app.menuOverlay != null && "weapon-picker".equals(app.menuOverlay.getId())) {
                    showDeveloperOptions();
                } else if (app.menuOverlay != null && app.menuOverlay.getChildren().getFirst() instanceof DeveloperPanel) {
                    showPause();
                } else {
                    resume();
                }
            }
            default -> { return; }
        }
        GameSound.MENU.play();
    }

    private StackPane centeredOverlay(Region panel) {
        panel.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane overlay = new StackPane(panel);
        GameUi.reveal(panel);
        overlay.setPrefSize(getAppWidth(), getAppHeight());
        overlay.setBackground(Background.fill(Color.rgb(5, 10, 20, .74)));
        return overlay;
    }

    private void showPause() {
        setMode(RunMode.PAUSED);
        if (app.sandbox != null) {
            showPauseMenu(PauseMenu.Kind.TRAINING, app.sandbox.drill.title, List.of(), List.of(
                    pauseButton("继续演练", Tier.PRIMARY, PauseMenu.CONTENT_WIDTH, 46, Decoration.ESC, this::resume),
                    pauseButton("切换演练项目", Tier.BRASS, PauseMenu.CONTENT_WIDTH, 44, Decoration.NONE, this::sandboxMenu),
                    pauseButton("返回工坊", Tier.DANGER, PauseMenu.CONTENT_WIDTH, 42, Decoration.NONE, app.session::leaveSandbox)));
            return;
        }
        if (app.training != null) {
            showPauseMenu(PauseMenu.Kind.TRAINING, "返回工坊将结束本次练习", List.of(), List.of(
                    pauseButton("继续练习", Tier.PRIMARY, PauseMenu.CONTENT_WIDTH, 46, Decoration.ESC, this::resume),
                    pauseButton("返回工坊", Tier.DANGER, PauseMenu.CONTENT_WIDTH, 42, Decoration.NONE,
                            () -> app.session.leaveTraining(false))));
            return;
        }
        showPauseMenu(PauseMenu.Kind.NORMAL, app.session.floorCaption(), app.economy.passiveNames(), List.of(
                pauseButton("继续游戏", Tier.PRIMARY, PauseMenu.CONTENT_WIDTH, 46, Decoration.ESC, this::resume),
                pauseButton("已安装配件", Tier.STANDARD, PauseMenu.CONTENT_WIDTH, 44, Decoration.MODS, this::showLoadout),
                pauseButton("设置", Tier.STANDARD, PauseMenu.CONTENT_WIDTH, 44, Decoration.NONE, () -> showSettings(true)),
                pauseButton("开发者选项", Tier.DEV, PauseMenu.CONTENT_WIDTH, 40, Decoration.DEV, this::showDeveloperOptions),
                pauseButton("返回标题", Tier.DANGER, PauseMenu.HALF_WIDTH, 44, Decoration.NONE, () -> confirmLeave(false)),
                pauseButton("退出游戏", Tier.DANGER, PauseMenu.HALF_WIDTH, 44, Decoration.NONE, () -> confirmLeave(true))));
    }

    private PauseButton pauseButton(String text, Tier tier, int width, int height, Decoration decoration, Runnable action) {
        var button = new PauseButton(text, ChambyrinthApp.pixelFontFamily, tier, width, height, decoration, app.weapons, action);
        button.setCursor(app.art.hand);
        return button;
    }

    private void showPauseMenu(PauseMenu.Kind kind, String context, List<String> passives, List<PauseButton> buttons) {
        if (app.modalOverlay == app.menuOverlay) app.modalOverlay = null;
        app.uiLayer.getChildren().remove(app.menuOverlay);
        app.menuOverlay = new PauseMenu(getAppWidth(), getAppHeight(), ChambyrinthApp.pixelFontFamily, kind, context, passives, buttons);
        app.uiLayer.getChildren().add(app.menuOverlay);
    }

    private void showLoadout() {
        setMode(RunMode.LOADOUT);
        var back = submenuButton("返回暂停菜单", Tier.STANDARD, 194, 40, Decoration.ESC, this::showPause);
        var codex = submenuButton("图鉴", Tier.DEV, 194, 40, Decoration.NONE, this::showCodex);
        var panel = new LoadoutPanel(app.weapons, ChambyrinthApp.pixelFontFamily, back, codex,
                !app.inBattle(), app::refreshLoadout, app.art::weaponIcon);
        panel.place(submenuButton("绝境转机", Tier.BRASS, 116, 28, Decoration.NONE,
                () -> showCodex(true)), 362, 66, 116, 28);
        showPauseSubmenu(panel);
    }

    private void showCodex() { showCodex(false); }

    private void showCodex(boolean turnaround) {
        setMode(RunMode.LOADOUT);
        var back = submenuButton("返回已安装配件", Tier.STANDARD, 194, 40, Decoration.ESC, this::showLoadout);
        var catalog = new CodexPanel(app.weapons, app.economy, ChambyrinthApp.pixelFontFamily, back, false, null, app.saves.profile, app.router);
        if (turnaround) catalog.showTurnaround();
        showPauseSubmenu(catalog);
    }

    private void showCodexEditor() {
        setMode(RunMode.LOADOUT);
        var back = submenuButton("返回开发者选项", Tier.STANDARD, 194, 40, Decoration.ESC, this::showDeveloperOptions);
        var save = submenuButton("保存文案", Tier.PRIMARY, 194, 40, Decoration.NONE, () -> {
            if (codexEditor != null) codexEditor.saveDescription();
        });
        codexEditor = new CodexPanel(app.weapons, app.economy, ChambyrinthApp.pixelFontFamily, back, true, save, app.saves.profile, app.router);
        codexEditor.onLoadoutChanged(() -> {
            if (app.shots!=null) app.shots.cancelBurst();
            app.refreshLoadout();
        });
        showPauseSubmenu(codexEditor);
    }

    private void showDeveloperOptions() {
        setMode(RunMode.PAUSED);
        var floors = new ArrayList<PauseButton>();
        for (int stage = 1; stage <= CampaignLoop.LAST_STAGE; stage++) {
            final int destination = stage;
            floors.add(submenuButton(app.loop.label(stage), Tier.STANDARD, 94, 40, Decoration.NONE, () -> {
                app.stageNumber = destination;
                GameSound.TELEPORT.play();
                app.stages.startCampaignStage();
            }));
        }
        floors.add(submenuButton("改枪房", Tier.BRASS, 94, 40, Decoration.NONE, () -> {
            GameSound.TELEPORT.play();
            app.showWorkshop();
        }));
        var complete = submenuButton("完成当前房间", Tier.STANDARD, 322, 40, Decoration.NONE, () -> {
            app.completeCurrentRoom();
            resume();
        });
        complete.setDisable(!app.inBattle() && app.dormantMimicInRoom() == null);
        var unlockWeapons = submenuButton("选择武器", Tier.STANDARD, 322, 40, Decoration.NONE,
                () -> showWeaponPicker(null));
        var toggles = List.of(
                developerToggle("无限能量",app.developer.infiniteEnergy,value->app.developer.infiniteEnergy=value),
                developerToggle("无限生命",app.developer.infiniteHealth,value->app.developer.infiniteHealth=value),
                developerToggle("无视伤害判定",app.developer.ignoreDamage,value->app.developer.ignoreDamage=value),
                developerToggle("一击必杀",app.developer.oneHitKill,value->{
                    app.developer.oneHitKill=value;
                    if(app.shots!=null) app.shots.setOneHitKill(value);
                }),
                developerToggle("显示全图所有房间", app.developer.showFullMap, value -> {
                    app.developer.showFullMap = value;
                    app.drawRoomMap();
                }),
                developerToggle("显示实时 FPS (F3)", app.developer.showFps, app::setFpsVisible));
        var lab = submenuButton("配件测试", Tier.DEV, 322, 40, Decoration.LAB, this::showModTest);
        var codex = submenuButton("图鉴编辑", Tier.DEV, 322, 40, Decoration.NONE, this::showCodexEditor);
        var back = submenuButton("返回暂停菜单", Tier.PRIMARY, 194, 42, Decoration.ESC, this::showPause);
        showPauseSubmenu(new DeveloperPanel(ChambyrinthApp.pixelFontFamily, app.runSeed, toggles,
                List.of(unlockWeapons, lab, complete, codex), floors, back));
    }

    private void showWeaponPicker(WeaponState.Profile incoming) {
        var choices = new ArrayList<PauseButton>();
        for (var gun : WeaponState.WEAPONS) {
            if (incoming == null && !app.weapons.unlocked(gun)) {
                choices.add(overlayButton("获取" + gun.displayName, Tier.STANDARD, Decoration.NONE, () -> {
                    if (app.weapons.unlock(gun)) {
                        app.refreshLoadout();
                        showDeveloperOptions();
                    } else showWeaponPicker(gun);
                }));
            } else if (incoming != null && app.weapons.unlocked(gun)) {
                choices.add(overlayButton("换下" + gun.displayName, Tier.STANDARD, Decoration.NONE, () -> {
                    app.weapons.replaceForTesting(gun, incoming);
                    app.refreshLoadout();
                    showDeveloperOptions();
                }));
            }
        }
        choices.add(overlayButton(incoming == null ? "返回开发者选项" : "放弃新枪", Tier.PRIMARY,
                Decoration.ESC, this::showDeveloperOptions));
        showOverlay(incoming == null ? "选择武器" : "获取" + incoming.displayName,
                incoming == null ? "最多同时携带两把武器" : "已携带两把武器，选择要换下的枪", choices);
        app.menuOverlay.setId("weapon-picker");
    }

    private void showModTest() {
        setMode(RunMode.MOD_TEST);
        var back = submenuButton("返回开发者选项", Tier.STANDARD, 182, 40, Decoration.NONE, this::showDeveloperOptions);
        var resume = submenuButton("继续游戏", Tier.PRIMARY, 166, 40, Decoration.ESC, this::resume);
        showPauseSubmenu(new ModTestPanel(app.weapons, ChambyrinthApp.pixelFontFamily, app::refreshLoadout, back, resume, app.art.hand));
    }

    private PauseButton submenuButton(String text, Tier tier, int width, int height,
                                      Decoration decoration, Runnable action) {
        var button = pauseButton(text, tier, width, height, decoration, action);
        button.setFont(Font.font(ChambyrinthApp.pixelFontFamily, 14));
        return button;
    }

    private void showPauseSubmenu(PauseSubmenu content) {
        app.uiLayer.getChildren().remove(app.menuOverlay);
        app.menuOverlay = centeredOverlay(content);
        app.uiLayer.getChildren().add(app.menuOverlay);
        if (content instanceof KeybindPanel panel)
            app.menuOverlay.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED,panel::capture);
        GameUi.navigation(app.menuOverlay);
    }

    private CheckBox developerToggle(String text,boolean selected,Consumer<Boolean> changed) {
        CheckBox check=new CheckBox(text);
        check.setCursor(app.art.hand);
        check.setFont(Font.font(ChambyrinthApp.pixelFontFamily,16));
        check.setSelected(selected);
        check.setTextFill(Color.web("#e8e7d5"));
        check.selectedProperty().addListener((observable,previous,value)->changed.accept(value));
        return check;
    }

    private void confirmLeave(boolean exit) {
        setMode(RunMode.INTERACTION);
        showPauseMenu(PauseMenu.Kind.CONFIRM, "自动保存进度，战斗中离开将从入场前继续", List.of(), List.of(
                pauseButton("继续游戏", Tier.PRIMARY, PauseMenu.CONTENT_WIDTH, 46, Decoration.ESC, this::resume),
                pauseButton(exit ? "确认退出" : "确认返回标题", Tier.DANGER, PauseMenu.CONTENT_WIDTH, 44,
                        Decoration.NONE, exit ? app::exitGame : this::showTitle)));
        app.modalOverlay = app.menuOverlay;
    }

    private void resume() {
        if (app.modalOverlay == app.menuOverlay) app.modalOverlay = null;
        app.uiLayer.getChildren().remove(app.menuOverlay);
        setMode(RunMode.PLAYING);
    }

    void setVolume(double value) {
        app.settingsStore.setVolume(value);
        getSettings().setGlobalMusicVolume(value);
        getSettings().setGlobalSoundVolume(value);
    }

    private Slider settingsSlider(String title, double initial, DoubleConsumer update, String id) {
        Slider slider=new Slider(0,1,initial);
        slider.setCursor(app.art.adjust);
        slider.setBlockIncrement(.05);
        slider.setAccessibleText(title);
        slider.setId(id);
        slider.valueProperty().addListener((o,a,b)->update.accept(b.doubleValue()));
        return slider;
    }

    private void closeSettings() {
        if (recordsCodex) showRecords();
        else if (settingsFromPause) showPause();
        else showTitle();
    }

    private void showSettings(boolean fromPause) {
        keybindPanel = null;
        capturingKeybind = false;
        settingsFromPause = fromPause;
        setMode(RunMode.SETTINGS);
        fullscreenToggle = new CheckBox("无边框全屏");
        fullscreenToggle.setCursor(app.art.hand);
        fullscreenToggle.setSelected(app.fullscreen);
        fullscreenToggle.selectedProperty().addListener((obs, oldValue, selected) -> app.applyWindowMode(selected));
        var audio = List.of(
                settingsSlider("总音量", app.settingsStore.volume(), this::setVolume, "audio-master"),
                settingsSlider("动作音效", app.settingsStore.actionVolume(), app.settingsStore::setActionVolume, "audio-actions"),
                settingsSlider("界面音效", app.settingsStore.uiVolume(), app.settingsStore::setUiVolume, "audio-ui"),
                settingsSlider("背景音乐", app.settingsStore.musicVolume(), app.settingsStore::setMusicVolume, "audio-music"));
        var visuals = new ArrayList<Slider>();
        for (var channel:VisualOptions.Channel.values()) {
            visuals.add(settingsSlider(channel.label, app.settingsStore.visuals().get(channel),
                    value -> app.settingsStore.visuals().set(channel, value), channel.key));
        }
        var back = submenuButton("返回", Tier.PRIMARY, 158, 42, Decoration.ESC, this::closeSettings);
        var briefing = new CheckBox("关卡图鉴仅首次自动弹出");
        briefing.setCursor(app.art.hand);
        briefing.setSelected(app.settingsStore.briefingFirstTimeOnly());
        briefing.setOnAction(e -> app.settingsStore.setBriefingFirstTimeOnly(briefing.isSelected()));
        var bindings = submenuButton("键位设置",Tier.BRASS,154,42,Decoration.NONE,this::showKeybinds);
        showPauseSubmenu(new SettingsPanel(ChambyrinthApp.pixelFontFamily,audio,visuals,fullscreenToggle,back,briefing,bindings));
    }

    private void showKeybinds() {
        keybindPanel = new KeybindPanel(ChambyrinthApp.pixelFontFamily,app.router,app.settingsStore,
                value -> capturingKeybind = value,app::refreshKeybindHints,() -> showSettings(settingsFromPause),app.art.hand);
        showPauseSubmenu(keybindPanel);
    }

    private PauseButton overlayButton(String text, Tier tier, Decoration decoration, Runnable action) {
        return overlayButton(text, tier, PauseMenu.CONTENT_WIDTH, tier == Tier.PRIMARY ? 46 : 44, decoration, action);
    }

    private PauseButton overlayButton(String text, Tier tier, int width, Decoration decoration, Runnable action) {
        return overlayButton(text, tier, width, tier == Tier.PRIMARY ? 46 : 44, decoration, action);
    }

    private PauseButton overlayButton(String text, Tier tier, int width, int height, Decoration decoration, Runnable action) {
        var button = pauseButton(text, tier, width, height, decoration, () -> {
            if (app.mode != RunMode.TRANSFER) action.run();
        });
        GameUi.bindActionSound(button, () -> app.mode != RunMode.TRANSFER);
        return button;
    }

    private void showOverlay(String titleText, String subtitleText, List<PauseButton> buttons) {
        var panel = new OverlayPanel(titleText, ChambyrinthApp.pixelFontFamily);
        panel.line(subtitleText, 16, "#E2EEF8");
        showOverlay(panel, buttons);
    }

    private void showOverlay(OverlayPanel panel) {
        showOverlay(panel, List.of());
    }

    private void showOverlay(OverlayPanel panel, List<PauseButton> buttons) {
        panel.finish(buttons);
        app.uiLayer.getChildren().remove(app.menuOverlay);
        app.menuOverlay = centeredOverlay(panel);
        if (app.mode == RunMode.INTERACTION) app.modalOverlay = app.menuOverlay;
        app.uiLayer.getChildren().add(app.menuOverlay);
        GameUi.navigation(app.menuOverlay);
    }

    private Button button(String text, Runnable action, boolean primary) {
        Button button = new Button(text);
        button.setCursor(app.art.hand);
        button.setFont(new Font(ChambyrinthApp.pixelFontFamily, 18));
        button.setTextFill(Color.web(primary ? "#19241e" : "#e8eadc"));
        button.setPrefHeight(44);
        button.setMaxWidth(Double.MAX_VALUE);
        GameUi.button(button,primary);
        GameUi.bindActionSound(button, () -> app.mode != RunMode.TRANSFER);
        button.setOnAction(event -> {
            if (app.mode != RunMode.TRANSFER) action.run();
        });
        return button;
    }

    Label label(String text, double size, String color, boolean bold) {
        Label label = new Label(text);
        label.setFont(new Font(ChambyrinthApp.pixelFontFamily, size));
        label.setMinWidth(Label.USE_PREF_SIZE);
        label.setTextFill(Color.web(color));
        return label;
    }
}
