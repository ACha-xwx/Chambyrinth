package com.chambyrinth;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RunSessionTest {
    @Test void snapshotRestoresHostAndSessionTogether() {
        var app = new ChambyrinthApp();
        var session = app.session;
        app.runSeed = 42;
        app.loop = CampaignLoop.SECOND;
        app.stageNumber = 4;
        app.tickets = 7;
        session.runElapsed = 98.6;
        session.trapKills = 3;
        session.themeMachines.put(1, SlotMachine.training(42));
        var saved = session.capture();
        session.themeMachines.clear();
        app.runSeed = app.tickets = app.stageNumber = session.trapKills = 0;
        app.loop = CampaignLoop.FIRST;
        session.runElapsed = 0;
        app.weapons = new WeaponState();
        session.restore(saved);
        assertEquals(42, app.runSeed);
        assertEquals(7, app.tickets);
        assertEquals(4, app.stageNumber);
        assertEquals(CampaignLoop.SECOND, app.loop);
        assertEquals(3, session.trapKills);
        assertEquals(98.6, session.runElapsed);
        assertTrue(session.themeMachines.containsKey(1));
        assertEquals(saved, session.capture());
    }

    @Test void dailyReportRoundsTimeAndSeparatesPerfectParries() {
        var app = new ChambyrinthApp();
        app.economy = new RunEconomy(42, app.vitals, app.weapons, n -> {});
        app.dailyRun = true;
        app.dailyDate = LocalDate.of(2026, 12, 28);
        app.runSeed = 42;
        app.session.runElapsed = 119.6;
        app.session.parryCount = 5;
        app.session.perfectParryCount = 2;
        String report = app.session.buildRunReport(true);
        assertTrue(report.contains("日期：2026-12-28"));
        assertTrue(report.contains("种子：42"));
        assertTrue(report.contains("结果：通关"));
        assertTrue(report.contains("用时：2:00"));
        assertTrue(report.contains("弹反：普通 3 / 完美 2"));
    }
}
