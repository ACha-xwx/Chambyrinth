package com.chambyrinth;

/** Permanent records share the pause frame and keyboard navigation with the run report. */
final class ProfileRecordsPanel {
    static OverlayPanel create(PlayerProfile p, String font) {
        return create(p, font, "总图鉴与战绩");
    }

    static OverlayPanel create(PlayerProfile p, String font, String title) {
        var panel = new OverlayPanel(title, font, 692);
        String gold = "#FFE080", paper = "#E2EEF8", mint = "#B8E6D0";
        panel.line("冒险 " + p.totalRuns + " 次    通关 " + p.totalWins + " 次    二周目通关 " + p.loop2Wins + " 次", 20, gold);
        panel.line("最快通关  " + time(p.fastestWinSeconds) + "      二周目最快  " + time(p.fastestLoop2WinSeconds), 16, paper);
        panel.line("每日挑战  " + p.dailyWins + " 胜 / " + p.dailyRuns + " 次", 16, paper);
        var d = p.bestDaily;
        panel.line(d == null ? "每日最佳    暂无记录" : "每日最佳    " + d.date() + "    " + d.stageLabel()
                + (d.won() ? " 通关" : " 止步") + "    " + time(d.seconds()) + "    清房 " + d.clearedRooms(), 16, mint);
        panel.separator();
        panel.line("清房 " + p.totalClearedRooms + "    开箱 " + p.totalChestsOpened + "    击败拟态箱 "
                + p.totalMimicsDefeated + "    大奖 " + p.jackpotCount, 16, paper);
        panel.line("弹反 " + p.totalParries + "    完美弹反 " + p.totalPerfectParries + "    机关击杀 " + p.totalTrapKills, 16, paper);
        panel.separator();
        panel.line("纪念品  " + p.keepsakes.size() + "/" + PlayerProfile.Keepsake.values().length, 19, gold);
        panel.line("枪械 " + p.weapons.size() + "/" + WeaponState.WEAPONS.size()
                + "    配件 " + p.mods.size() + "/" + WeaponMod.values().length
                + "    能力 " + p.passives.size() + "/" + RunEconomy.Passive.values().length
                + "    敌人 " + p.enemies.size() + "/" + (EnemyKind.values().length + GrassEnemy.EliteType.values().length + 2), 16, mint);
        panel.line("房间 " + p.rooms.size() + "/" + MeadowStudyLayout.values().length
                + "    纸条 " + p.papers.size() + "/" + MillStory.Paper.values().length
                + "    切枪连招 " + p.switchCombos.size() + "/" + SwitchCombo.Skill.values().length
                + "    共鸣 " + p.resonances.size() + "/" + WeaponMod.Theme.values().length, 16, mint);
        return panel;
    }

    private static String time(Double seconds) {
        return seconds == null ? "—" : RunSession.formatDuration(seconds);
    }
}
