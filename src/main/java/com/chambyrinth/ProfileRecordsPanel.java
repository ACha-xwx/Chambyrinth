package com.chambyrinth;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.EnumMap;
import java.util.Map;

/** Permanent records share the pause frame and keyboard navigation with the run report. */
final class ProfileRecordsPanel {
    private static final int PANEL_WIDTH = 740;
    private static final Map<PlayerProfile.Keepsake, Image> KEEPSAKE_ICONS = new EnumMap<>(PlayerProfile.Keepsake.class);
    private static final Map<PlayerProfile.Keepsake, Image> KEEPSAKE_SILHOUETTES = new EnumMap<>(PlayerProfile.Keepsake.class);

    static OverlayPanel create(PlayerProfile p, String font) {
        return create(p, font, "总图鉴与战绩");
    }

    static OverlayPanel create(PlayerProfile p, String font, String title) {
        var panel = new OverlayPanel(title, font, PANEL_WIDTH);

        // Section 1: Career KPI overview + Daily Challenge best strip (exact 201+8+202+8+201 = 620px).
        var kpis = new HBox(8,
                kpiTile(panel, "冒险次数", p.totalRuns + " 次", "每日 " + p.dailyWins + "胜 / " + p.dailyRuns + "次",
                        "#FFE080", "#BC803B", 201),
                kpiTile(panel, "一周目通关", p.totalWins + " 次", "最快 " + time(p.fastestWinSeconds),
                        "#7DE89A", "#3B7E68", 202),
                kpiTile(panel, "二周目通关", p.loop2Wins + " 次", "最快 " + time(p.fastestLoop2WinSeconds),
                        "#58E6FF", "#326B8A", 201));
        kpis.setId("records-kpi-row");
        kpis.setFillHeight(true);

        var d = p.bestDaily;
        String dailyText = d == null ? "暂无记录" : d.date() + "  " + d.stageLabel()
                + (d.won() ? " 通关" : " 止步") + "  " + time(d.seconds()) + "  清房 " + d.clearedRooms();
        var dailyTag = miniTag(panel, "每日最佳", "#FFE080", "#292112", "#BC803B");
        var dailyValue = panel.leftLabel(dailyText, 13, d == null ? "#88A0B8" : "#B8E6D0");
        dailyValue.setMinWidth(Region.USE_PREF_SIZE);
        var dailyStrip = new HBox(10, dailyTag, dailyValue);
        dailyStrip.setId("records-daily-strip");
        dailyStrip.setAlignment(Pos.CENTER_LEFT);
        dailyStrip.setMinHeight(32);
        dailyStrip.setPrefHeight(32);
        dailyStrip.setMaxHeight(32);
        dailyStrip.setPadding(new Insets(4, 10, 4, 10));
        dailyStrip.setStyle("-fx-background-color: #0D1A26; -fx-background-insets: 2;"
                + " -fx-border-color: #050A14, #2B455D; -fx-border-insets: 0, 2; -fx-border-width: 2;");

        var overview = new VBox(6, kpis, dailyStrip);
        panel.block(overview, 106);
        panel.separator();

        // Section 2: Combat & exploration 2x4 stat grid.
        var statsGrid = fourColumnGrid();
        statsGrid.setId("records-combat-grid");
        String winRate = p.totalRuns == 0 ? "—" : Math.round(p.totalWins * 100.0 / p.totalRuns) + "%";
        statsGrid.add(statCell(panel, "清房", String.valueOf(p.totalClearedRooms), "#E2EEF8"), 0, 0);
        statsGrid.add(statCell(panel, "开箱", String.valueOf(p.totalChestsOpened), "#E2EEF8"), 1, 0);
        statsGrid.add(statCell(panel, "拟态箱", String.valueOf(p.totalMimicsDefeated), "#FFAE80"), 2, 0);
        statsGrid.add(statCell(panel, "转机大奖", String.valueOf(p.jackpotCount), "#FFE080"), 3, 0);
        statsGrid.add(statCell(panel, "弹反", String.valueOf(p.totalParries), "#CFE2F0"), 0, 1);
        statsGrid.add(statCell(panel, "完美弹反", String.valueOf(p.totalPerfectParries), "#58E6FF"), 1, 1);
        statsGrid.add(statCell(panel, "机关击杀", String.valueOf(p.totalTrapKills), "#CFE2F0"), 2, 1);
        statsGrid.add(statCell(panel, "通关率", winRate, "#7DE89A"), 3, 1);

        var combatSection = new VBox(6, sectionHeading(panel, "战斗与探索实绩", "#FFE080", ""), statsGrid);
        panel.block(combatSection, 96);
        panel.separator();

        // Section 3: 6-keepsake showcase strip + 2x4 codex collection progress bars.
        int keepsakeTotal = PlayerProfile.Keepsake.values().length;
        var keepsakeMeta = new VBox(3,
                panel.leftLabel("纪念品陈列", 14, "#FFE080"),
                panel.leftLabel(p.keepsakes.size() + " / " + keepsakeTotal + " 已收集", 12, "#B8E6D0"));
        keepsakeMeta.setAlignment(Pos.CENTER_LEFT);
        keepsakeMeta.setMinWidth(134);
        keepsakeMeta.setPrefWidth(134);

        var sockets = new HBox(10);
        sockets.setId("records-keepsake-strip");
        sockets.setAlignment(Pos.CENTER_LEFT);
        for (var display : HomeKeepsakes.ALL) {
            sockets.getChildren().add(keepsakeSocket(display, p.keepsakes.contains(display.key()), font));
        }
        var keepsakeRow = new HBox(10, keepsakeMeta, sockets);
        keepsakeRow.setAlignment(Pos.CENTER_LEFT);
        keepsakeRow.setMinHeight(54);
        keepsakeRow.setPrefHeight(54);
        keepsakeRow.setPadding(new Insets(3, 10, 3, 10));
        keepsakeRow.setStyle("-fx-background-color: #0D1A26; -fx-background-insets: 2;"
                + " -fx-border-color: #050A14, #2B455D; -fx-border-insets: 0, 2; -fx-border-width: 2;");

        int enemyTotal = EnemyKind.values().length + GrassEnemy.EliteType.values().length + 3;
        int[][] counts = {
                {p.weapons.size(), WeaponState.WEAPONS.size()},
                {p.mods.size(), WeaponMod.values().length},
                {p.passives.size(), RunEconomy.Passive.values().length},
                {p.enemies.size(), enemyTotal},
                {p.rooms.size(), MeadowStudyLayout.values().length},
                {p.papers.size(), MillStory.Paper.values().length},
                {p.switchCombos.size(), SwitchCombo.Skill.values().length},
                {p.resonances.size()+p.modLinks.size(), WeaponMod.Theme.values().length+ModLink.values().length}
        };
        String[] labels = {"枪械", "配件", "能力", "敌人", "房间", "纸条", "切枪连招", "共鸣联动"};
        int collectedSum = 0, totalSum = 0;
        for (int[] pair : counts) {
            collectedSum += Math.min(pair[0], pair[1]);
            totalSum += pair[1];
        }

        var codexGrid = fourColumnGrid();
        codexGrid.setId("records-codex-grid");
        for (int i = 0; i < labels.length; i++) {
            codexGrid.add(progressCell(panel, labels[i], counts[i][0], counts[i][1]), i % 4, i / 4);
        }

        var archiveSection = new VBox(6,
                keepsakeRow,
                sectionHeading(panel, "图鉴收录进度", "#58E6FF", collectedSum + " / " + totalSum),
                codexGrid);
        panel.block(archiveSection, 174);
        return panel;
    }

    private static VBox kpiTile(OverlayPanel panel, String title, String value, String sub,
                                String valueColor, String rim, int width) {
        var head = panel.leftLabel(title, 12, "#9CB4C8");
        var big = panel.leftLabel(value, 18, valueColor);
        var foot = panel.leftLabel(sub, 11, "#C4D8E8");
        head.setMinWidth(Region.USE_PREF_SIZE);
        big.setMinWidth(Region.USE_PREF_SIZE);
        foot.setMinWidth(Region.USE_PREF_SIZE);
        var box = new VBox(2, head, big, foot);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setMinSize(width, 68);
        box.setPrefSize(width, 68);
        box.setMaxSize(width, 68);
        box.setPadding(new Insets(6, 10, 6, 10));
        box.setStyle("-fx-background-color: #0E1C28; -fx-background-insets: 2;"
                + " -fx-border-color: #050A14, " + rim + "; -fx-border-insets: 0, 2; -fx-border-width: 2;");
        return box;
    }

    private static HBox sectionHeading(OverlayPanel panel, String title, String accent, String trailing) {
        var diamond = new Canvas(10, 10);
        diamond.setMouseTransparent(true);
        WorkshopFramePainter.drawDiamond(diamond.getGraphicsContext2D(), 5, 5, Color.web(accent));
        var heading = panel.leftLabel(title, 13, accent);
        heading.setMinWidth(Region.USE_PREF_SIZE);
        var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        var row = new HBox(6, diamond, heading, spacer);
        if (!trailing.isEmpty()) {
            var count = panel.label(trailing, 12, "#B8E6D0");
            count.setMinWidth(Region.USE_PREF_SIZE);
            row.getChildren().add(count);
        }
        row.setAlignment(Pos.CENTER_LEFT);
        row.setMinHeight(18);
        row.setPrefHeight(18);
        return row;
    }

    private static HBox statCell(OverlayPanel panel, String label, String value, String valueColor) {
        var name = panel.leftLabel(label, 12, "#9CB4C8");
        name.setMinWidth(Region.USE_PREF_SIZE);
        var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        var num = panel.label(value, 14, valueColor);
        num.setMinWidth(Region.USE_PREF_SIZE);
        var cell = new HBox(4, name, spacer, num);
        cell.setAlignment(Pos.CENTER_LEFT);
        cell.setMinHeight(32);
        cell.setPrefHeight(32);
        cell.setMaxHeight(32);
        cell.setPadding(new Insets(4, 8, 4, 8));
        cell.setStyle("-fx-background-color: #0D1A26; -fx-background-insets: 2;"
                + " -fx-border-color: #050A14, #263E54; -fx-border-insets: 0, 2; -fx-border-width: 2;");
        return cell;
    }

    private static Canvas keepsakeSocket(HomeKeepsakes.Display display, boolean owned, String font) {
        var socket = new Canvas(44, 44);
        var g = socket.getGraphicsContext2D();
        g.setImageSmoothing(false);
        PauseFramePainter.drawRecessedBox(g, 0, 0, 44, 44, Color.web(owned ? "#D6A03E" : "#26384E"));
        Image sprite = KEEPSAKE_ICONS.computeIfAbsent(display.key(), k -> HomeKeepsakes.image(display));
        if (owned) {
            CodexPanel.drawTrimmedCrisp(g, sprite, 6, 6, 32, 32, 1);
        } else {
            Image sil = KEEPSAKE_SILHOUETTES.computeIfAbsent(display.key(),
                    k -> CodexPanel.silhouette(sprite, 0, 0,
                            (int) Math.round(sprite.getWidth()), (int) Math.round(sprite.getHeight())));
            CodexPanel.drawTrimmedCrisp(g, sil, 6, 6, 32, 32, 1);
            CodexPanel.drawLock(g, 29, 27, false);
        }
        Tooltip.install(socket, GameUi.tooltip(owned
                ? display.title() + "（已收藏）\n" + display.condition()
                : "未收藏纪念品\n获取条件：" + display.condition(), font));
        return socket;
    }

    private static VBox progressCell(OverlayPanel panel, String label, int current, int total) {
        int clamped = Math.min(current, total);
        boolean complete = total > 0 && clamped >= total;
        var name = panel.leftLabel(label, 12, "#CFE2F0");
        name.setMinWidth(Region.USE_PREF_SIZE);
        var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        var ratio = panel.label(clamped + "/" + total, 12, complete ? "#FFE080" : "#B8E6D0");
        ratio.setMinWidth(Region.USE_PREF_SIZE);
        var top = new HBox(4, name, spacer, ratio);
        top.setAlignment(Pos.CENTER_LEFT);

        // 124 + 16 (padding) + 8 (double 2px border) = 148 <= 149px column width.
        var bar = new Canvas(124, 8);
        bar.setMouseTransparent(true);
        var g = bar.getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.setFill(Color.web("#050A14"));
        g.fillRect(0, 0, 124, 8);
        g.setFill(Color.web("#142332"));
        g.fillRect(2, 2, 120, 4);
        int fillW = total <= 0 ? 0 : (int) Math.round(120.0 * clamped / total);
        if (fillW > 0) {
            g.setFill(Color.web(complete ? "#D6A03E" : "#34A882"));
            g.fillRect(2, 2, fillW, 4);
            g.setFill(Color.web(complete ? "#FFF0A8" : "#80F0C2"));
            g.fillRect(2, 2, fillW, 2);
        }

        var cell = new VBox(4, top, bar);
        cell.setAlignment(Pos.CENTER_LEFT);
        cell.setMinHeight(42);
        cell.setPrefHeight(42);
        cell.setMaxHeight(42);
        cell.setPadding(new Insets(5, 8, 5, 8));
        cell.setStyle("-fx-background-color: #0D1A26; -fx-background-insets: 2;"
                + " -fx-border-color: #050A14, " + (complete ? "#BC803B" : "#263E54")
                + "; -fx-border-insets: 0, 2; -fx-border-width: 2;");
        return cell;
    }

    private static GridPane fourColumnGrid() {
        var grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(6);
        // 4 * 149 + 3 * 8 = 620px exact, flush with full-width strips.
        for (int i = 0; i < 4; i++) {
            var col = new ColumnConstraints(149, 149, 149);
            col.setFillWidth(true);
            grid.getColumnConstraints().add(col);
        }
        return grid;
    }

    private static Label miniTag(OverlayPanel panel, String text, String textColor, String bg, String border) {
        var pill = panel.label(text, 11, textColor);
        pill.setMinWidth(Region.USE_PREF_SIZE);
        pill.setPadding(new Insets(1, 6, 1, 6));
        pill.setStyle("-fx-background-color: " + bg + "; -fx-border-color: " + border
                + "; -fx-border-width: 2; -fx-effect: dropshadow(one-pass-box, #050a14, 0, 1, 1, 1);");
        return pill;
    }

    private static String time(Double seconds) {
        return seconds == null ? "—" : RunSession.formatDuration(seconds);
    }
}
