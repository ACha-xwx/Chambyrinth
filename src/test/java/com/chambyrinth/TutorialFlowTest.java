package com.chambyrinth;

import com.chambyrinth.WorkshopTraining.Area;
import com.chambyrinth.WorkshopTraining.Step;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.text.Font;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class TutorialFlowTest {
    private static String font;

    @BeforeAll static void startFx() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) { }
        try (var stream = TutorialFlowTest.class.getResourceAsStream(
                "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf")) {
            font = Font.loadFont(stream, 12).getName();
        }
    }

    private static void onFx(Runnable checks) throws Exception {
        var task = new FutureTask<Void>(() -> { checks.run(); return null; });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test void trainingIntroWalksThroughBackgroundAndCanSkipOrReturn() throws Exception {
        onFx(() -> {
            var art = new PixelArt();
            var player = new WritableImage(64, 64);
            var started = new AtomicInteger();
            var backed = new AtomicInteger();
            var intro = StoryScene.trainingIntro(font, art, player,
                    started::incrementAndGet, backed::incrementAndGet, new InputRouter(null));
            new Scene(new Pane(intro), 1280, 720);

            var beats = MillStory.workshop(1, false);
            for (int i = 0; i < beats.size() - 1; i++) {
                String action = beats.get(i).action();
                Button next = intro.lookupAll(".button").stream().map(Button.class::cast)
                        .filter(b -> action.equals(b.getText())).findFirst().orElseThrow();
                next.fire();
                assertEquals(0, started.get());
            }
            Button begin = intro.lookupAll(".button").stream().map(Button.class::cast)
                    .filter(b -> "开始教程".equals(b.getText())).findFirst().orElseThrow();
            begin.fire();
            assertEquals(1, started.get());

            Button skip = intro.lookupAll(".button").stream().map(Button.class::cast)
                    .filter(b -> "跳过背景".equals(b.getText())).findFirst().orElseThrow();
            skip.fire();
            assertEquals(2, started.get());

            Button back = intro.lookupAll(".button").stream().map(Button.class::cast)
                    .filter(b -> "返回工坊".equals(b.getText())).findFirst().orElseThrow();
            back.fire();
            assertEquals(1, backed.get());

            var millerImg = new Image(TutorialFlowTest.class.getResource("/art/story/miller.png").toExternalForm());
            var boatImg = new Image(TutorialFlowTest.class.getResource("/art/story/boatwoman.png").toExternalForm());
            var apprenticeImg = new Image(TutorialFlowTest.class.getResource("/art/story/apprentice.png").toExternalForm());
            assertEquals(millerImg.getWidth(), apprenticeImg.getWidth());
            assertEquals(millerImg.getHeight(), apprenticeImg.getHeight());
            assertEquals(boatImg.getWidth(), apprenticeImg.getWidth());
        });
    }

    @Test void masterMentorCoversAllMechanicsWithoutOverlappingTrainingHud() throws Exception {
        onFx(() -> {
            var art = new PixelArt();
            var hud = new TrainingHud(font, 1280, 720);
            var mentor = new TrainingMentorPanel(font, art.masterIdle, 1280, 720);
            var root = new Pane(hud, mentor);
            new Scene(root, 1280, 720);
            hud.setPlaying(true);

            var shield = new ReflectShield();
            var dash = new DashState();
            for (Area area : Area.values()) {
                var ground = new Canvas(352, 224);
                assertDoesNotThrow(() -> WorkshopTraining.decorateGround(area, ground));
            }

            // Verify Battle Slot mentoring and live activation in Room 5 (SUPPLIES)
            var battle = new GrassBattle(Area.SUPPLIES.room, java.util.List.of(), null, null, null);
            var supplies = new WorkshopTraining(Area.SUPPLIES, null, battle);
            assertFalse(supplies.allowsBattleSlot());
            supplies.step = Step.SUPPLY;
            supplies.potionDrunk();
            assertEquals(Step.EXIT, supplies.step);
            assertTrue(supplies.allowsBattleSlot());
            assertFalse(supplies.battleSlotTested());
            mentor.update(supplies, WorkshopTraining.PAD, shield, true);
            assertTrue(mentor.currentText().contains("转机槽"), "Should introduce Turnaround meter");
            assertTrue(mentor.currentText().contains("完美弹反") && mentor.currentText().contains("机关连杀")
                    && mentor.currentText().contains("2血以下"), "Should explain all Turnaround meter charging methods");
            assertTrue(mentor.currentText().contains("战斗老虎机"), "Should explain Battle Slot");
            supplies.battleSlotTried();
            assertTrue(supplies.battleSlotTested());
            mentor.update(supplies, WorkshopTraining.PAD, shield, true);
            assertTrue(mentor.currentText().contains("阿禾"), "Post-slot mentor line sends apprentice to 1-1");

            // Verify mentor panel never overlaps TrainingHud meterPanel on 1280x720
            var melee = new WorkshopTraining(Area.MELEE, null, null);
            hud.update(melee, WorkshopTraining.PAD, dash, shield);
            mentor.update(melee, WorkshopTraining.PAD, shield, true);
            assertTrue(mentor.isVisible());
            assertTrue(mentor.getBoundsInParent().getMinX() > hud.meterPanel.getBoundsInParent().getMaxX(),
                    "Mentor card must sit cleanly right of TrainingHud meterPanel");
            assertTrue(mentor.currentText().contains("无敌"), "Dash mentor line should teach invulnerability frames");
            assertTrue(mentor.currentText().contains("陷阱"), "Dash mentor line should emphasize dodging trap damage");
            var labels = mentor.getChildren().stream().filter(Label.class::isInstance).map(Label.class::cast).toList();
            assertTrue(labels.stream().anyMatch(l -> l.getText().contains("无敌") && l.getFont().getSize() >= 18.0),
                    "Mentor speech font should be enlarged to >=18px for legibility");

            // Verify enlarged Room 1 (28x16) movement + 3-crate pistol crosshair progression & Room 3 (28x18)
            assertEquals(28, Area.RANGE.room.template().widthTiles());
            assertEquals(16, Area.RANGE.room.template().heightTiles());
            assertEquals(28, Area.MELEE.room.template().widthTiles());
            assertEquals(18, Area.MELEE.room.template().heightTiles());
            var rangeBattle = new GrassBattle(Area.RANGE.room, java.util.List.of(), null, null, null);
            var range = new WorkshopTraining(Area.RANGE, null, rangeBattle);
            assertEquals(Step.WALK, range.step);
            range.update(.05, WorkshopTraining.RANGE_STANCE, false, shield);
            assertEquals(Step.CRATE, range.step);
            assertFalse(range.rangeCrateBroken(0));
            assertFalse(range.rangeCrateBroken(1));
            assertTrue(range.rangeCrateBroken(2), "Third pistol crate should unlock shotgun step");
            assertEquals(Step.SWITCH_WEAPON, range.step);
        });
    }

    @Test void trainingSlotMachineUsesUnifiedWorkshopStrategyUi() throws Exception {
        onFx(() -> {
            var weapons = new WeaponState();
            var wallet = new PlayerVitals(weapons);
            var tickets = new AtomicInteger(1);
            var machine = SlotMachine.trainingWorkshop(16L);
            assertNotNull(machine.strategy, "Tutorial machine must include WorkshopStrategy for unified UI");
            assertTrue(machine.guaranteed(), "Tutorial machine must still guarantee a winning line");
            machine.strategy.bind(wallet, tickets::addAndGet);
            var panel = WorkshopPanel.create(machine, weapons, tickets::get, tickets::decrementAndGet, () -> {}, () -> {}, font);
            new Scene(panel, 1280, 720);
            assertNotNull(panel.lookup("#workshop-forge"), "Unified UI must show the forge tab");
            assertNotNull(panel.lookup("#workshop-overclock"), "Unified UI must show the overclock button");
            assertTrue(machine.spin(weapons, tickets.get(), tickets::decrementAndGet));
            assertFalse(machine.winningLines().isEmpty(), "Tutorial spin must still produce at least one winning line");
        });
    }

    @Test void guidedRecipesOnlyReplaceMissingPartsAndLeaveTheCampaignMachineAlone() {
        for (long seed : new long[]{1, 16, 968}) {
            var machine = SlotMachine.trainingWorkshop(seed);
            var guns = new WeaponState();
            guns.unlock(WeaponState.Profile.SHOTGUN);
            var spent = new AtomicInteger();
            assertFalse(machine.spin(guns, 0, spent::incrementAndGet));
            for (var recipe : java.util.List.of(ModLink.FLAME, ModLink.KALEIDOSCOPE)) {
                assertEquals(recipe, machine.lessonRecipe());
                assertTrue(machine.spin(guns, 1, spent::incrementAndGet));
                assertEquals(java.util.List.of(0, 2), machine.winningLines());
                assertEquals(recipe.parts, machine.prizes().stream().map(SlotMachine.Prize::mod).toList());
                assertFalse(machine.spin(guns, 1, spent::incrementAndGet));
                for (var prize : machine.prizes()) {
                    for (int cell : SlotMachine.LINES[prize.line()]) assertEquals(prize.mod().theme.ordinal(), machine.cell(cell));
                }
                var first = machine.prizes().getFirst();
                var second = machine.prizes().getLast();
                assertTrue(machine.install(second, guns));
                assertFalse(machine.install(second, guns));
                assertTrue(machine.discard(first));
                assertTrue(machine.spin(guns, 1, spent::incrementAndGet));
                assertEquals(java.util.List.of(first.line()), machine.winningLines());
                assertEquals(1, machine.prizes().size());
                assertEquals(first.mod(), machine.prizes().getFirst().mod());
                assertTrue(machine.install(machine.prizes().getFirst(), guns));
                assertTrue(AttachmentLesson.assembled(guns, recipe));
                assertFalse(machine.spin(guns, 1, spent::incrementAndGet));
                if (recipe == ModLink.FLAME) assertTrue(machine.nextLesson(recipe));
                assertFalse(machine.nextLesson(recipe));
            }
            assertEquals(4, spent.get());
            assertEquals(1, guns.reserveCount(WeaponMod.SWARM_VOLLEY));
            var campaign = SlotMachine.workshopStrategy(true, seed);
            assertFalse(campaign.guidedWorkshop());
            assertFalse(campaign.nextLesson(ModLink.FLAME));
            assertFalse(SlotMachine.training(seed).guidedWorkshop());
        }
    }

    @Test void attachmentLessonChecksTheShotAndSwitchWindowAndUsesReboundKeys() throws Exception {
        onFx(() -> {
            var machine = SlotMachine.trainingWorkshop(16);
            var guns = new WeaponState();
            var pistol = WeaponState.Profile.PISTOL;
            var shotgun = WeaponState.Profile.SHOTGUN;
            guns.unlock(shotgun);
            var router = new InputRouter(null);
            assertTrue(router.rebind(InputRouter.Action.SWITCH_WEAPON, javafx.scene.input.KeyCode.T));
            var room = new GrassBattle(Area.MACHINE.room, java.util.List.of(), new ShotField(java.util.List.of()), null, null);
            var lesson = new WorkshopTraining(Area.MACHINE, null, room, router);
            var feet = AttachmentLesson.STANCE;
            var shield = new ReflectShield();
            assertFalse(lesson.allowsBattleSlot());
            assertTrue(machine.spin(guns, 1, () -> {}));
            assertTrue(machine.install(machine.prizes().getFirst(), guns));
            assertFalse(lesson.startAttachmentPractice(guns, machine));
            assertTrue(machine.install(machine.prizes().getFirst(), guns));
            assertTrue(lesson.startAttachmentPractice(guns, machine));
            assertFalse(lesson.startAttachmentPractice(guns, machine));
            assertEquals(WorkshopTraining.Focus.FLAME_LINK, lesson.activeFocus(feet, shield, guns));
            assertFalse(lesson.linkActivated(ModLink.MIRROR));
            assertTrue(lesson.linkActivated(ModLink.FLAME));
            assertFalse(lesson.linkActivated(ModLink.FLAME));
            assertTrue(lesson.hint(feet).contains("改枪机"));
            assertTrue(machine.spin(guns, 1, () -> {}));
            for (var prize : machine.prizes()) assertTrue(machine.install(prize, guns));
            assertEquals(shotgun, guns.equipped());
            guns.select(pistol);
            assertEquals(WorkshopTraining.Focus.SWITCH_COMBO, lesson.activeFocus(feet, shield, guns));
            assertTrue(lesson.hint(feet).contains("T"));
            guns.select(shotgun);
            assertTrue(lesson.hint(Point2D.ZERO).contains("靠近"));
            guns.advance(.55);
            var hit = new SwitchCombo.Hit(this, 1.5, 1, false, false, false, 1, 1);
            guns.shoot(true, true, false, false, false).round().hit(hit);
            assertFalse(lesson.hint(feet).contains("现在"), "a single shot does not store a prism");
            var early = guns.switchTo(pistol);
            lesson.automaticFired(early, guns.automaticShot(true, true, false, false));
            assertEquals(Step.MACHINE, lesson.step);
            assertTrue(lesson.feedbackText(shield).contains("切早"));
            guns.select(shotgun);
            guns.advance(SwitchCombo.COOLDOWN + .1);
            for (int i=0; i<2; i++) {
                guns.advance(.50, true);
                guns.shoot(true, true, false, false, false).round().hit(hit);
            }
            assertTrue(lesson.hint(feet).contains("现在按 T"));
            lesson.update(.016, feet, false, shield);
            guns.advance(5);
            assertTrue(lesson.hint(feet).contains("现在按 T"));
            assertEquals(Step.MACHINE, lesson.step);
            var burst = guns.switchTo(pistol);
            lesson.automaticFired(burst, guns.automaticShot(true, true, false, false));
            assertEquals(Step.PASSAGE, lesson.step);
            assertFalse(lesson.allowsBattleSlot());
        });
    }

    @Test void homeKeepsakesRenderOnCpuAndCodexDeskRecoversCleanly() throws Exception {
        onFx(() -> {
            for (var display : HomeKeepsakes.ALL) {
                var img = HomeKeepsakes.image(display);
                assertEquals(display.width(), (int) Math.round(img.getWidth()));
                assertEquals(display.height(), (int) Math.round(img.getHeight()));
                var reader = img.getPixelReader();
                assertNotNull(reader);
                int opaque = 0;
                for (int y = 0; y < display.height(); y++) {
                    for (int x = 0; x < display.width(); x++) {
                        if ((reader.getArgb(x, y) >>> 24) > 0) opaque++;
                    }
                }
                assertTrue(opaque > 24, "Keepsake " + display.key() + " should have visible pixels");
            }
            // Stale INTERACTION mode without an attached modal overlay must self-heal on interact instead of soft-locking.
            var app = new ChambyrinthApp();
            app.art = new PixelArt();
            app.mode = RunMode.INTERACTION;
            app.modalOverlay = null;
            app.tryInteract();
            assertEquals(RunMode.PLAYING, app.mode);

            // 2-button training pause menu (after removing 跳过本站) must construct without IndexOutOfBoundsException.
            var trainingPause = new PauseMenu(1280, 720, font, PauseMenu.Kind.TRAINING, "返回工坊将结束本次练习",
                    java.util.List.of(), java.util.List.of(
                    new PauseButton("继续练习", font, PauseButton.Tier.PRIMARY, PauseMenu.CONTENT_WIDTH, 46, PauseButton.Decoration.ESC, null, () -> {}),
                    new PauseButton("返回工坊", font, PauseButton.Tier.DANGER, PauseMenu.CONTENT_WIDTH, 42, PauseButton.Decoration.NONE, null, () -> {})));
            assertNotNull(trainingPause.lookup("#pause-menu-panel"));
        });
    }

    @Test void trainingSpotlightHighlightsTargetsWithoutOverlapAndDismissesCleanly() throws Exception {
        onFx(() -> {
            var art = new PixelArt();
            var hud = new TrainingHud(font, 1280, 720);
            var mentor = new TrainingMentorPanel(font, art.masterIdle, 1280, 720);
            var spotlight = new TrainingSpotlightOverlay(font, 1280, 720);
            var root = new Pane(hud, mentor, spotlight);
            new Scene(root, 1280, 720);
            hud.setPlaying(true);

            var router = new InputRouter(null);
            var shield = new ReflectShield();
            var weapons = new WeaponState();

            var melee = new WorkshopTraining(Area.MELEE, null, new GrassBattle(Area.MELEE.room, java.util.List.of(), null, null, null), router);
            spotlight.update(0.2, melee, WorkshopTraining.MELEE_START, shield, weapons, router, null, true);
            assertEquals(WorkshopTraining.Focus.DASH_INVINCIBLE, spotlight.activeFocus());
            assertTrue(spotlight.isVisible());
            assertTrue(spotlight.calloutTitle().contains("无敌"));
            var card = spotlight.lookup("#training-spotlight-card");
            assertNotNull(card);
            assertFalse(card.getBoundsInParent().intersects(mentor.getBoundsInParent()),
                    "Spotlight card must never overlap mentor card");
            assertFalse(card.getBoundsInParent().intersects(hud.meterPanel.getBoundsInParent()),
                    "Spotlight card must never overlap bottom dash meter");
            melee.dashStarted(WorkshopTraining.MELEE_START);
            assertEquals(WorkshopTraining.Focus.NONE, melee.activeFocus(WorkshopTraining.MELEE_START, shield, weapons));

            melee.step = Step.MELEE;
            melee.dashStarted(WorkshopTraining.MELEE_START);
            melee.dashEvaded();
            assertEquals("冲刺无敌闪避！", melee.feedbackText(shield));
            assertTrue(melee.hint(WorkshopTraining.MELEE_START).contains("冲刺无敌"));

            var shieldYard = new WorkshopTraining(Area.SHIELD, null, new GrassBattle(Area.SHIELD.room, java.util.List.of(), null, null, null), router);
            spotlight.update(0.2, shieldYard, new Point2D(-95, 4), shield, weapons, router, null, true);
            assertEquals(WorkshopTraining.Focus.REFLECT_SHIELD, spotlight.activeFocus());
            assertTrue(spotlight.calloutTitle().contains("独立弹反盾条"));
            assertFalse(card.getBoundsInParent().intersects(mentor.getBoundsInParent()));
            assertFalse(card.getBoundsInParent().intersects(hud.meterPanel.getBoundsInParent()));
            assertEquals(WorkshopTraining.Focus.NONE, shieldYard.activeFocus(WorkshopTraining.PAD, shield, weapons));

            shieldYard.step = Step.PARRY;
            assertTrue(shield.start(new Point2D(1, 0), false));
            shieldYard.reflected(shield.intercept(0.02, true));
            spotlight.update(0.2, shieldYard, WorkshopTraining.PAD, shield, weapons, router, null, true);
            assertEquals(WorkshopTraining.Focus.PARRY_TURNAROUND, spotlight.activeFocus());
            assertTrue(spotlight.calloutTitle().contains("转机槽 +10"));

            var supplies = new WorkshopTraining(Area.SUPPLIES, null, new GrassBattle(Area.SUPPLIES.room, java.util.List.of(), null, null, null), router);
            supplies.step = Step.SUPPLY;
            supplies.potionDrunk();
            spotlight.update(0.2, supplies, WorkshopTraining.CHEST, shield, weapons, router, null, true);
            assertEquals(WorkshopTraining.Focus.TURNAROUND_SLOT, spotlight.activeFocus());
            assertTrue(spotlight.calloutTitle().contains("绝境转机槽"));
            assertFalse(card.getBoundsInParent().intersects(mentor.getBoundsInParent()));
            for (var node : spotlight.lookupAll(".label")) {
                var lbl = (Label) node;
                assertTrue(lbl.getFont().getFamily().contains("Fusion Pixel"),
                        "Spotlight label must use Fusion Pixel: " + lbl.getFont());
            }
            supplies.battleSlotTried();
            assertEquals(WorkshopTraining.Focus.NONE, supplies.activeFocus(WorkshopTraining.CHEST, shield, weapons));
        });
    }

    @Test void trainingDamageIsFiniteAndGracePeriodSoftensCadence() {
        var vitals = new PlayerVitals(new WeaponState());
        assertEquals(6, vitals.shield());
        assertEquals(6, vitals.health());
        assertTrue(vitals.hit(1));
        assertEquals(5, vitals.shield());
        vitals.extendInvulnerability(1.0);
        vitals.update(0.6, false);
        assertTrue(vitals.recentlyHit(), "Extended 1.0s training grace should still protect at 0.6s");
        assertFalse(vitals.hit(1));
        vitals.update(0.5, false);
        assertFalse(vitals.recentlyHit());
        for (int i = 0; i < 11; i++) {
            assertTrue(vitals.hit(1));
            vitals.update(0.6, false);
        }
        assertEquals(0, vitals.shield());
        assertEquals(0, vitals.health(), "Continued hits must deplete shield and health to zero (never infinite)");
    }
}
