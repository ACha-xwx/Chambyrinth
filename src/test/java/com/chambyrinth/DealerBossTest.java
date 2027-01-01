package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import com.chambyrinth.map.MapGenerator;
import com.chambyrinth.map.RoomShape;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Font;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Random;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static com.chambyrinth.DealerEncounter.*;
import static org.junit.jupiter.api.Assertions.*;

class DealerBossTest {
    private static final Point2D FRONT = new Point2D(0, 125);
    private static String font = "System";

    @BeforeAll
    static void startJavaFx() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
        var load = new FutureTask<String>(() -> {
            try (var stream = DealerBossTest.class.getResourceAsStream(
                    "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf")) {
                if (stream != null) {
                    Font loaded = Font.loadFont(stream, 12);
                    if (loaded != null) return loaded.getName();
                }
            }
            return "System";
        });
        Platform.runLater(load);
        font = load.get(10, TimeUnit.SECONDS);
    }

    private static void onFx(Runnable action) throws Exception {
        var task = new FutureTask<>(action, null);
        Platform.runLater(task);
        task.get(15, TimeUnit.SECONDS);
    }

    private static final class TestWorld implements GrassBattle.World {
        final ReflectShield shield = new ReflectShield();
        int removed, wins, impacts, damage, parries, coins, energy, slotCharge, healed;
        Object attacker;

        @Override public Entity place(Node node, Point2D at, int depth) { return new Entity(); }
        @Override public void remove(Entity e) { removed++; }
        @Override public void hurt(int amount) { damage += amount; }
        @Override public void slamImpact() { impacts++; }
        @Override public void reflected(Point2D at, ReflectShield.ContactResult result) { parries++; attacker = result.attacker(); }
        @Override public ReflectShield reflector() { return shield; }
        @Override public void hazard(FloorHazard.Type type) { damage++; }
        @Override public void reward(int c, int e) { coins += c; energy += e; }
        @Override public void chargeBattleSlot(int amount) { slotCharge += amount; }
        @Override public void healPlayer(int amount) { healed += amount; }
        @Override public void cleared(int roomId, Point2D chest) { wins++; }
    }

    @Test
    void bossProgressionHpAndStage3CircularArenaMatchSpec() {
        assertEquals(600, CampaignLoop.FIRST.dealerBossHealth());
        assertEquals(850, CampaignLoop.SECOND.dealerBossHealth());
        assertEquals(750, CampaignLoop.FIRST.millBossHealth());
        assertEquals(1000, CampaignLoop.SECOND.millBossHealth());
        assertEquals(900, CampaignLoop.FIRST.slimeBossHealth());
        assertEquals(1250, CampaignLoop.SECOND.slimeBossHealth());
        assertEquals("DEALER_FURNACE", ChambyrinthApp.bossKey(3));
        assertEquals("MILL_PUPPET", ChambyrinthApp.bossKey(4));
        assertEquals("SLIME_HEART", ChambyrinthApp.bossKey(5));

        for (long seed = 0; seed < 25; seed++) {
            var map = new MapGenerator(3).generate(seed);
            var exit = map.room(map.exitId()).template();
            assertEquals(RoomShape.CIRCLE, exit.shape());
            assertEquals(26, exit.widthTiles());
            assertTrue(exit.obstacles().isEmpty());
        }
    }

    @Test
    void damageMultipliersAndHalfHealthPhaseShiftClampWorkAcrossBothLoops() {
        for (var loop : CampaignLoop.values()) {
            double max = loop == CampaignLoop.FIRST ? 600 : 850;
            var dealer = new DealerEncounter(loop.dealerBossHealth(), new Random(7));
            assertEquals(max, dealer.hp());
            assertFalse(dealer.phase2());

            // Normal armor multiplier is 0.8x
            assertEquals(80, dealer.damage(100), 1e-8);
            assertEquals(max - 80, dealer.hp(), 1e-8);

            // Burst damage clamps cleanly at 50% HP and enters invulnerable PHASE_SHIFT
            double expectedToHalf = max / 2.0 - 80;
            assertEquals(expectedToHalf, dealer.damage(10_000), 1e-8);
            assertEquals(max / 2.0, dealer.hp(), 1e-8);
            assertTrue(dealer.phase2());
            assertEquals(Step.PHASE_SHIFT, dealer.step());
            assertEquals(0, dealer.damage(10_000), 1e-8);

            // After PHASE_SHIFT finishes, Boss returns to TRANSITION and can take damage again
            dealer.advance(PHASE_SHIFT_SECONDS, FRONT);
            assertEquals(Step.TRANSITION, dealer.step());
            assertEquals(8, dealer.damage(10), 1e-8);
        }
    }

    @Test
    void sequentialReelLockAntiAccidentalCooldownAndTwoThreeJamOverheatRewards() {
        var dealer = new DealerEncounter(MAX_HP, new Random(11));
        assertEquals(Step.TRANSITION, dealer.step());
        dealer.advance(TRANSITION_SECONDS, FRONT);
        assertEquals(Step.SPIN_REELS, dealer.step());
        assertEquals(0, dealer.activeColumn());
        assertTrue(dealer.isPlateLit(0));
        assertFalse(dealer.isPlateLit(1));

        // Locking column 0 starts 0.15s anti-accidental cooldown on column 1
        assertEquals(PlateHitResult.LOCKED, dealer.hitPlate(0, WeaponState.Profile.PISTOL, false));
        assertEquals(1, dealer.activeColumn());
        assertEquals(PlateHitResult.IGNORED, dealer.hitPlate(1, WeaponState.Profile.PISTOL, false));

        dealer.advance(ANTI_ACCIDENTAL_SECONDS + 0.01, FRONT);
        assertEquals(PlateHitResult.LOCKED, dealer.hitPlate(1, WeaponState.Profile.PISTOL, false));
        dealer.advance(ANTI_ACCIDENTAL_SECONDS + 0.01, FRONT);
        assertEquals(PlateHitResult.LOCKED, dealer.hitPlate(2, WeaponState.Profile.PISTOL, false));
        assertEquals(Step.RESULT_HOLD, dealer.step());

        // Force 2-JAM on middle row -> 3.0s Overheat, 2.0x damage, +25 BattleSlot charge
        dealer.setGridForTest(new Symbol[][]{
                {Symbol.ARC, Symbol.FIRE, Symbol.MIRROR},
                {Symbol.JAM, Symbol.FIRE, Symbol.JAM},
                {Symbol.HIVE, Symbol.ARC, Symbol.HIVE}
        });
        dealer.advance(RESULT_HOLD_SECONDS, FRONT);
        assertEquals(Step.OVERHEAT, dealer.step());
        assertEquals(OVERHEAT_TWO_SECONDS, dealer.remaining(), 1e-8);
        var reward2 = dealer.pollOverheatReward();
        assertNotNull(reward2);
        assertEquals(25, reward2.slotCharge());
        assertEquals(0, reward2.healAmount());
        assertFalse(reward2.superJackpot());
        assertEquals(20, dealer.damage(10), 1e-8);

        // Next round after Overheat must deploy a Phase-style Lotus Shield on 1 plate
        dealer.advance(OVERHEAT_TWO_SECONDS, FRONT);
        assertEquals(Step.TRANSITION, dealer.step());
        dealer.advance(TRANSITION_SECONDS, FRONT);
        assertEquals(Step.SPIN_REELS, dealer.step());
        assertTrue(dealer.shieldedColumn() >= 0 && dealer.shieldedColumn() < 3);

        // Test 3-JAM Super Jackpot Overheat (4.5s, +50 BattleSlot, +1 heal)
        var d3 = new DealerEncounter(MAX_HP, new Random(19));
        d3.advance(TRANSITION_SECONDS, FRONT);
        for (int c = 0; c < 3; c++) {
            d3.advance(REEL_WINDOW_SECONDS, FRONT);
        }
        assertEquals(Step.RESULT_HOLD, d3.step());
        d3.setGridForTest(new Symbol[][]{
                {Symbol.ARC, Symbol.FIRE, Symbol.MIRROR},
                {Symbol.JAM, Symbol.JAM, Symbol.JAM},
                {Symbol.HIVE, Symbol.ARC, Symbol.HIVE}
        });
        d3.advance(RESULT_HOLD_SECONDS, FRONT);
        assertEquals(Step.OVERHEAT, d3.step());
        assertEquals(OVERHEAT_THREE_SECONDS, d3.remaining(), 1e-8);
        var reward3 = d3.pollOverheatReward();
        assertNotNull(reward3);
        assertTrue(reward3.superJackpot());
        assertEquals(50, reward3.slotCharge());
        assertEquals(1, reward3.healAmount());
    }

    @Test
    void phase2ActivatesDiagonalPaylinesLotusShieldAndCheatCatchOrMiss() {
        // 1. Diagonal 3-ARC triggers diagonalBonusActive & Tier 3 rotating laser sweep
        var dealer = new DealerEncounter(MAX_HP, new Random(42));
        dealer.damage(10_000);
        dealer.advance(PHASE_SHIFT_SECONDS, FRONT);
        dealer.advance(TRANSITION_SECONDS, FRONT);
        assertEquals(Step.SPIN_REELS, dealer.step());
        int shielded = dealer.shieldedColumn();
        assertTrue(shielded >= 0 && shielded < 3);

        // Test Lotus Shield 2-hit knockback + shotgun debounce on shielded column
        for (int c = 0; c < 3; c++) {
            if (c == shielded) {
                assertEquals(PlateHitResult.SHIELD_HIT, dealer.hitPlate(c, WeaponState.Profile.SHOTGUN, false));
                assertEquals(PlateHitResult.IGNORED, dealer.hitPlate(c, WeaponState.Profile.SHOTGUN, false));
                dealer.advance(SHIELD_DEBOUNCE_SECONDS + 0.01, FRONT);
                assertEquals(PlateHitResult.SHIELD_BROKEN, dealer.hitPlate(c, WeaponState.Profile.SHOTGUN, false));
                assertEquals(PlateHitResult.LOCKED, dealer.hitPlate(c, WeaponState.Profile.SHOTGUN, false));
            } else {
                dealer.advance(ANTI_ACCIDENTAL_SECONDS + 0.01, FRONT);
                assertEquals(PlateHitResult.LOCKED, dealer.hitPlate(c, WeaponState.Profile.PISTOL, false));
            }
            dealer.advance(ANTI_ACCIDENTAL_SECONDS + 0.01, FRONT);
        }
        assertEquals(Step.RESULT_HOLD, dealer.step());
        dealer.setGridForTest(new Symbol[][]{
                {Symbol.ARC, Symbol.FIRE, Symbol.HIVE},
                {Symbol.FIRE, Symbol.ARC, Symbol.MIRROR},
                {Symbol.HIVE, Symbol.MIRROR, Symbol.ARC}
        });
        assertTrue(dealer.diagonalBonusActive());
        assertEquals(3, dealer.activeTier(Symbol.ARC));
        dealer.advance(RESULT_HOLD_SECONDS, FRONT);
        assertEquals(Step.ATTACK, dealer.step());
        assertEquals(4, dealer.lasers().size());
        assertEquals(4, dealer.thunderMarks().size());

        // 2. Sniper / Piercing bypasses Lotus Shield in 1 shot
        var sniperDealer = new DealerEncounter(MAX_HP, new Random(55));
        sniperDealer.damage(10_000);
        sniperDealer.advance(PHASE_SHIFT_SECONDS, FRONT);
        sniperDealer.advance(TRANSITION_SECONDS, FRONT);
        int sCol = sniperDealer.shieldedColumn();
        for (int c = 0; c < sCol; c++) sniperDealer.advance(REEL_WINDOW_SECONDS, FRONT);
        assertEquals(PlateHitResult.PIERCED_LOCK, sniperDealer.hitPlate(sCol, WeaponState.Profile.SNIPER, true));

        // 3. Phase 2 CHEAT_WINDOW: catching adds +1.0s bonus Overheat; missing converts JAM into attack!
        var cheatCatch = new DealerEncounter(MAX_HP, new Random(66));
        cheatCatch.damage(10_000);
        cheatCatch.advance(PHASE_SHIFT_SECONDS, FRONT);
        cheatCatch.advance(TRANSITION_SECONDS, FRONT);
        for (int c = 0; c < 3; c++) cheatCatch.advance(REEL_WINDOW_SECONDS, FRONT);
        cheatCatch.setGridForTest(new Symbol[][]{
                {Symbol.JAM, Symbol.FIRE, Symbol.MIRROR},
                {Symbol.ARC, Symbol.JAM, Symbol.FIRE},
                {Symbol.HIVE, Symbol.MIRROR, Symbol.HIVE}
        });
        cheatCatch.forceNextCheatForTest(true);
        cheatCatch.advance(RESULT_HOLD_SECONDS, FRONT);
        assertEquals(Step.CHEAT_WINDOW, cheatCatch.step());
        int tamperedCol = cheatCatch.cheatColumn();
        assertTrue(tamperedCol >= 0);
        assertEquals(PlateHitResult.CHEAT_CAUGHT, cheatCatch.hitPlate(tamperedCol, WeaponState.Profile.PISTOL, false));
        assertEquals(Step.OVERHEAT, cheatCatch.step());
        assertEquals(OVERHEAT_TWO_SECONDS + CHEAT_BONUS_SECONDS, cheatCatch.remaining(), 1e-8);
        var cheatReward = cheatCatch.pollOverheatReward();
        assertNotNull(cheatReward);
        assertTrue(cheatReward.fromCheat());

        var cheatMiss = new DealerEncounter(MAX_HP, new Random(67));
        cheatMiss.damage(10_000);
        cheatMiss.advance(PHASE_SHIFT_SECONDS, FRONT);
        cheatMiss.advance(TRANSITION_SECONDS, FRONT);
        for (int c = 0; c < 3; c++) cheatMiss.advance(REEL_WINDOW_SECONDS, FRONT);
        cheatMiss.setGridForTest(new Symbol[][]{
                {Symbol.ARC, Symbol.FIRE, Symbol.MIRROR},
                {Symbol.JAM, Symbol.JAM, Symbol.FIRE},
                {Symbol.HIVE, Symbol.MIRROR, Symbol.HIVE}
        });
        cheatMiss.forceNextCheatForTest(true);
        cheatMiss.advance(RESULT_HOLD_SECONDS, FRONT);
        assertEquals(Step.CHEAT_WINDOW, cheatMiss.step());
        cheatMiss.advance(CHEAT_WINDOW_SECONDS, FRONT);
        assertEquals(Step.ATTACK, cheatMiss.step());
    }

    @Test
    void mirrorShieldBlocksGunfireUntilParryShattersItAndHiveSlowZoneApplies() {
        var dealer = new DealerEncounter(MAX_HP, new Random(99));
        dealer.advance(TRANSITION_SECONDS, FRONT);
        for (int c = 0; c < 3; c++) dealer.advance(REEL_WINDOW_SECONDS, FRONT);
        dealer.setGridForTest(new Symbol[][]{
                {Symbol.ARC, Symbol.FIRE, Symbol.HIVE},
                {Symbol.MIRROR, Symbol.MIRROR, Symbol.MIRROR},
                {Symbol.ARC, Symbol.FIRE, Symbol.HIVE}
        });
        dealer.advance(RESULT_HOLD_SECONDS, FRONT);
        assertEquals(Step.ATTACK, dealer.step());
        assertTrue(dealer.mirrorShieldActive() && dealer.mirrorFullShield());
        assertEquals(3, dealer.orbs().size());
        assertEquals(0, dealer.damage(100, FRONT), 1e-8);

        // Perfect parry deals 50 true damage, shatters Mirror Shield, cancels attacks, and staggers!
        assertEquals(PERFECT_PARRY_DAMAGE, dealer.applyOrbCounter(true), 1e-8);
        assertFalse(dealer.mirrorShieldActive());
        assertEquals(Step.OVERHEAT, dealer.step());
        assertTrue(dealer.orbs().isEmpty());

        // Tier 3 HIVE spawns slow zone & shootable bees
        var hiveDealer = new DealerEncounter(MAX_HP, new Random(101));
        hiveDealer.advance(TRANSITION_SECONDS, FRONT);
        for (int c = 0; c < 3; c++) hiveDealer.advance(REEL_WINDOW_SECONDS, FRONT);
        hiveDealer.setGridForTest(new Symbol[][]{
                {Symbol.ARC, Symbol.FIRE, Symbol.MIRROR},
                {Symbol.HIVE, Symbol.HIVE, Symbol.HIVE},
                {Symbol.ARC, Symbol.FIRE, Symbol.MIRROR}
        });
        hiveDealer.advance(RESULT_HOLD_SECONDS, FRONT);
        assertEquals(Step.ATTACK, hiveDealer.step());
        assertEquals(6, hiveDealer.bees().size());
        assertEquals(SLOW_WALK_MULTIPLIER, hiveDealer.walkMultiplier(new Point2D(0, 60)), 1e-8);
        assertEquals(1.0, hiveDealer.walkMultiplier(new Point2D(0, 180)), 1e-8);
        int beeId = hiveDealer.bees().getFirst().id();
        assertTrue(hiveDealer.damageBee(beeId, 20));
        assertEquals(5, hiveDealer.bees().size());
    }

    @Test
    void battleSlotBonusChargeAndEncapsulationAndAdversarialInputsAreSafe() {
        var slot = new BattleSlot(new Random(5));
        slot.addBonusCharge(25);
        assertEquals(25, slot.charge());
        slot.addBonusCharge(-10);
        assertEquals(25, slot.charge());
        slot.addBonusCharge(200);
        assertEquals(BattleSlot.CAPACITY, slot.charge());

        var dealer = new DealerEncounter();
        assertEquals(0, dealer.damage(-50));
        assertEquals(0, dealer.damage(0));
        assertEquals(0, dealer.damage(Double.NaN));
        assertEquals(0, dealer.damage(Double.POSITIVE_INFINITY));
        assertEquals(MAX_HP, dealer.hp());
        double rem = dealer.remaining();
        dealer.advance(Double.NaN, FRONT);
        dealer.advance(-1, FRONT);
        dealer.advance(0, FRONT);
        dealer.advance(0.1, null);
        dealer.advance(0.1, new Point2D(Double.NaN, 0));
        assertEquals(rem, dealer.remaining());
        assertEquals(PlateHitResult.IGNORED, dealer.hitPlate(-1, WeaponState.Profile.PISTOL, false));
        assertEquals(PlateHitResult.IGNORED, dealer.hitPlate(99, WeaponState.Profile.PISTOL, false));

        for (var field : DealerEncounter.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers())) {
                assertTrue(Modifier.isPrivate(field.getModifiers()),
                        "Mutable DealerEncounter state field must be private: " + field.getName());
            }
        }
    }

    @Test
    void liveDealerBattleAssetsPlatesParryHudIntroBestiaryAndVictoryWork() throws Exception {
        onFx(() -> {
            // 1. All 12 shipped sprite & overlay assets load cleanly with expected dimensions
            for (String sheet : List.of(
                    "Sheets/dealer_p1_idle.png", "Sheets/dealer_p1_pull.png", "Sheets/dealer_p1_attack.png",
                    "Sheets/dealer_phase_shift.png", "Sheets/dealer_p2_idle.png", "Sheets/dealer_p2_cheat.png",
                    "Sheets/dealer_p2_attack.png", "Sheets/dealer_overheat.png", "Sheets/dealer_hurt.png",
                    "Sheets/dealer_death.png")) {
                var img = DealerBattle.sheet(sheet);
                assertTrue(img.getWidth() >= DealerBattle.CELL_W * 4, sheet);
                assertEquals(DealerBattle.CELL_H, (int) img.getHeight(), sheet);
            }
            assertEquals(100, (int) DealerBattle.reelIconsSheet().getWidth());
            assertEquals(40, (int) DealerBattle.reelIconsSheet().getHeight());
            assertEquals(216, (int) DealerBattle.targetPlatesSheet().getWidth());
            assertEquals(36, (int) DealerBattle.targetPlatesSheet().getHeight());

            // 2. Live DealerBattle: shot locks lit target plate, parry shatters orb, HUD renders, victory cleans up 3 layers
            var world = new TestWorld();
            var shots = new ShotField(List.of());
            var battle = new DealerBattle(Point2D.ZERO, shots, world, () -> world.cleared(0, Point2D.ZERO));
            var hud = (Canvas) battle.hud(font);
            assertEquals(SlimeBattle.HUD_WIDTH, hud.getWidth(), .01);
            assertEquals(SlimeBossHud.HUD_HEIGHT, hud.getHeight(), .01);
            assertFalse(hud.isVisible());
            assertTrue(battle.activate());
            assertFalse(battle.activate());
            assertTrue(hud.isVisible());

            // Advance into SPIN_REELS and fire a real bullet at plate 0
            battle.update(TRANSITION_SECONDS + 0.02, FRONT);
            assertEquals(Step.SPIN_REELS, battle.model.step());
            assertEquals(0, battle.model.activeColumn());
            Point2D p0 = PLATES.getFirst();
            Point2D from = p0.add(0, 60);
            shots.fire(WeaponState.Profile.PISTOL, false, from, from, -Math.PI / 2, null);
            for (int i = 0; i < 15; i++) {
                shots.update(1.0 / 60.0, null);
                battle.update(1.0 / 60.0, FRONT);
            }
            assertTrue(battle.model.columnLocked(0), "Shooting lit plate 0 must lock reel column 0");

            // Perfect parry a heavy Mirror Orb arriving from outside the 26px shield arc (FRONT.y - 10 - 26 = 89)
            assertTrue(world.shield.start(new Point2D(0, -1), false));
            battle.model.addOrb(new DealerOrb(new Point2D(0, 85), new Point2D(0, 136), true));
            battle.update(0.18, FRONT);
            assertEquals(1, world.parries);
            assertSame(battle.model, world.attacker);
            assertEquals(MAX_HP - PERFECT_PARRY_DAMAGE, battle.model.hp(), 1e-8);

            // Victory cleanup fires once and removes all 3 world layers
            battle.completeRoom(FRONT);
            battle.completeRoom(FRONT);
            assertTrue(battle.finished());
            assertFalse(hud.isVisible());
            assertEquals(1, world.wins);
            assertEquals(3, world.removed);

            // 3. Tier-2 ARC laser telegraph blink + ThunderMark strike must never throw or leak canvas state across rounds
            var arcWorld = new TestWorld();
            var arcBattle = new DealerBattle(Point2D.ZERO, new ShotField(List.of()), arcWorld, () -> {});
            arcBattle.hud(font);
            arcBattle.activate();
            arcBattle.model.damage(10_000);
            arcBattle.update(PHASE_SHIFT_SECONDS, FRONT);
            arcBattle.update(TRANSITION_SECONDS, FRONT);
            for (int c = 0; c < 3; c++) arcBattle.update(REEL_WINDOW_SECONDS, FRONT);
            arcBattle.model.setGridForTest(new Symbol[][]{
                    {Symbol.ARC, Symbol.FIRE, Symbol.HIVE},
                    {Symbol.ARC, Symbol.MIRROR, Symbol.JAM},
                    {Symbol.MIRROR, Symbol.HIVE, Symbol.ARC}
            });
            arcBattle.update(RESULT_HOLD_SECONDS, FRONT);
            assertEquals(Step.ATTACK, arcBattle.model.step());
            assertFalse(arcBattle.model.lasers().isEmpty());
            assertFalse(arcBattle.model.thunderMarks().isEmpty());
            // Tick 360 frames (6.0s) across full laser warning blink, thunder strikes, cooldown, transition, and next spin!
            for (int f = 0; f < 360; f++) {
                assertDoesNotThrow(() -> arcBattle.update(1.0 / 60.0, FRONT));
            }
            assertEquals(Step.SPIN_REELS, arcBattle.model.step());
            assertTrue(arcBattle.model.thunderMarks().isEmpty(), "Thunder marks must clear before next spin");
            assertTrue(arcBattle.model.paylines().isEmpty(), "Previous round paylines must clear on new spin");
            arcBattle.dispose();

            // 4. Stage 3 Boss Intro card, Bestiary portrait/silhouette, and DiscoveryAlertHud
            var done = new AtomicInteger();
            var intro = new SlimeIntroduction(font, 3, "空格", done::incrementAndGet, null);
            assertTrue(intro.view().getAccessibleText().contains(DealerBattle.NAME));
            var root = new StackPane(intro.view());
            new Scene(root, 1280, 720);
            intro.renderAt(0.2);
            intro.renderAt(0.9);
            intro.play();
            intro.finish();
            assertEquals(1, done.get());

            var alert = new DiscoveryAlertHud(font, 1280, 720);
            new Scene(new Pane(alert), 1280, 720);
            alert.enqueueBoss(3);
            assertEquals(1, alert.unreadCount());
            assertEquals(DealerBattle.NAME, alert.unreadCards().getFirst().name());
        });
    }
}
