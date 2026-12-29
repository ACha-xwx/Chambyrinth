package com.chambyrinth;

import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static com.chambyrinth.TacticalSandbox.Drill.*;
import static com.chambyrinth.WeaponState.Profile.*;
import static org.junit.jupiter.api.Assertions.*;

class TacticalSandboxTest {
    @TempDir Path dir;

    @Test void oneClosedRoomLeavesTheTutorialIntact() {
        assertEquals(5, WorkshopTraining.Area.values().length);
        assertEquals(14, WorkshopTraining.Step.values().length);
        assertEquals(4, TacticalSandbox.Drill.values().length);
        var room = TacticalSandbox.ROOM;
        assertTrue(room.doorSides().isEmpty());
        assertEquals(34,room.template().widthTiles());
        assertEquals(18,room.template().heightTiles());
    }

    @Test void switchingDrillsResetsTheKitAndComboTargets() {
        var app = new ChambyrinthApp(new SaveStore(dir));
        for (var drill : TacticalSandbox.Drill.values()) {
            var prior = app.weapons;
            app.sandbox = new TacticalSandbox(app,drill);
            assertNotSame(prior,app.weapons);
            assertNull(app.weapons.combos.preview(app.weapons.equipped(),app.weapons.nextUnlockedWeapon()));
            assertEquals(app.weapons.capacity(),app.weapons.energy());
            assertEquals(drill == BATTLE_SLOT,app.allowsBattleSlot());
            assertEquals(drill == BATTLE_SLOT,app.weapons.slot.full());
            assertEquals(drill == SNIPER_SCOPE ? SNIPER : PISTOL,app.weapons.equipped());
            assertEquals(drill == PARRY_RESCUE ? SNIPER : drill == SNIPER_SCOPE ? PISTOL : SHOTGUN,
                    app.weapons.nextUnlockedWeapon());
            if (drill == SWITCH_COMBO) {
                for (var pair : new WeaponState.Profile[][]{{SMG,SNIPER},{PISTOL,SNIPER},{SHOTGUN,SMG},{PISTOL,SMG},{SHOTGUN,SNIPER},{PISTOL,SHOTGUN}}) {
                    app.sandbox.cyclePair();
                    assertEquals(pair[0],app.weapons.equipped());
                    assertEquals(pair[1],app.weapons.nextUnlockedWeapon());
                }
            }
            if (drill == PARRY_RESCUE) {
                app.sandbox.usePad();
                assertTrue(app.reflect.chargeFraction() < .18);
            }
            app.weapons.combos.parry(app.weapons.nextUnlockedWeapon(),this,false);
            assertNotNull(app.weapons.combos.preview(app.weapons.equipped(),app.weapons.nextUnlockedWeapon()));
            app.weapons.spendEnergy(10);
        }
    }

    @Test void arcChainsFromTheWestFaceToTheOtherSandboxDummy() {
        var app = new ChambyrinthApp(new SaveStore(dir));
        app.sandbox = new TacticalSandbox(app,BATTLE_SLOT);
        var slot = app.weapons.slot;
        app.shots = new ShotField(java.util.List.of(),new java.util.Random(42));
        app.shots.useBattleSlot(slot);
        app.sandbox.attachTargets();
        assertTrue(slot.start());
        assertEquals(BattleSlot.Result.ARC,slot.spin(BattleSlot.SPIN_SECONDS));
        slot.spin(BattleSlot.RESULT_HOLD_SECONDS);
        assertTrue(slot.active(BattleSlot.Result.ARC));
        assertEquals(0,app.sandbox.flashingTargets());
        app.shots.fire(PISTOL,false,new Point2D(-156,-9),new Point2D(-132,-19),0,null);
        for (int i=0;i<30;i++) app.shots.update(1.0/60,null);
        // Only a positive damage callback flashes a dummy. The horizontal shot misses the lower one.
        assertEquals(2,app.sandbox.flashingTargets());
        assertTrue(app.sandbox.telemetry(Point2D.ZERO).contains("电弧 8.0s"));
        slot.advance(8);
        assertTrue(app.sandbox.telemetry(Point2D.ZERO).endsWith("效果结束　踩垫再次满充"));
    }

    @Test void refillsRepeatEveryPrizeWithoutStackingEffects() {
        var app = new ChambyrinthApp(new SaveStore(dir));
        app.sandbox = new TacticalSandbox(app,BATTLE_SLOT);
        var slot = app.weapons.slot;
        for (int cycle=0;cycle<2;cycle++) for (var prize : BattleSlot.Result.values()) {
            slot.fillForPractice();
            assertEquals(100,slot.charge());
            assertTrue(app.sandbox.telemetry(Point2D.ZERO).endsWith("按 R 发动"));
            for (var previous : BattleSlot.Result.values()) assertFalse(slot.active(previous));
            assertTrue(slot.start());
            assertEquals(prize,slot.spin(BattleSlot.SPIN_SECONDS));
            slot.spin(BattleSlot.RESULT_HOLD_SECONDS);
            if (prize == BattleSlot.Result.MIXED)
                assertTrue(app.sandbox.telemetry(Point2D.ZERO).endsWith("混搭 保底　"+prize.effect));
        }
    }

    @Test void sandboxCannotBankProgressOrReplaceWorkshopCheckpoint() throws Exception {
        var app = new ChambyrinthApp(new SaveStore(dir));
        app.economy = new RunEconomy(42,app.vitals,app.weapons,n->app.tickets+=n);
        app.currentRoomId = -1;
        app.tickets = 7;
        app.saves.start();
        var original = app.weapons;
        var economy = app.economy;
        var shield = app.reflect;
        var vitals = app.vitals;
        app.session.storeWorkshopKit();
        var lastRun = app.saves.profile.lastRun;
        var profile = Files.readString(dir.resolve("profile.json"));
        var run = Files.readString(dir.resolve("active_run.json"));
        app.sandbox = new TacticalSandbox(app,SWITCH_COMBO);
        assertTrue(app.inPracticeMode());
        app.weapons.combos.dashEnded();
        app.weapons.shoot(false,false,false,false,false).round().hit(
                new SwitchCombo.Hit(this,1,1,false,false,false,1,1));
        assertNotNull(app.weapons.switchTo(SHOTGUN));
        app.saves.visit(MeadowStudyLayout.THRESHING_YARD);
        app.saves.beforeCombat();
        app.saves.cleared(42);
        app.saves.checkpoint();
        app.saves.suspend();
        app.saves.settle(false);
        assertTrue(app.saves.profile.switchCombos.isEmpty());
        assertTrue(app.saves.profile.rooms.isEmpty());
        assertEquals(lastRun,app.saves.profile.lastRun);
        assertEquals(profile,Files.readString(dir.resolve("profile.json")));
        assertEquals(run,Files.readString(dir.resolve("active_run.json")));
        app.session.restoreTrainingKit();
        app.sandbox = null;
        assertFalse(app.inPracticeMode());
        assertSame(original,app.weapons);
        assertSame(economy,app.economy);
        assertSame(shield,app.reflect);
        assertSame(vitals,app.vitals);
        assertEquals(7,app.tickets);
    }
}
