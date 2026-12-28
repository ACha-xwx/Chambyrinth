package com.chambyrinth;

import com.chambyrinth.WorkshopTraining.Area;
import com.chambyrinth.WorkshopTraining.Step;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.image.PixelReader;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class TrainingHudTest {
    @Test void completingBlockClearsTheOldRaiseAndRestoresCharge() throws Exception {
        onFx(hud -> {
            var room = Area.SHIELD.room;
            var solids = new java.util.ArrayList<SolidBounds>();
            var shield = new ReflectShield();
            var lesson = new WorkshopTraining[1];
            var world = new GrassBattle.World() {
                public void absorbed(Point2D at) { lesson[0].absorbed(); }
                public ReflectShield reflector() { return shield; }
                public void hurt(int damage) {}
                public void hazard(FloorHazard.Type type) {}
                public void reward(int coins, int energy) {}
                public void cleared(int roomId, Point2D at) {}
                public void remove(com.almasb.fxgl.entity.Entity entity) {}
                public com.almasb.fxgl.entity.Entity place(javafx.scene.Node visual, Point2D at, int depth) {
                    return new com.almasb.fxgl.entity.Entity();
                }
            };
            var doors = new BattleDoors(solids, world, new javafx.scene.image.WritableImage(48, 160));
            var battle = new GrassBattle(room, solids, new ShotField(solids), world, doors);
            var training = new WorkshopTraining(Area.SHIELD, new javafx.scene.image.ImageView(), battle);
            var feet = WorkshopTraining.PAD;
            assertTrue(shield.start(new Point2D(1,0), false));
            shield.advance(.3);
            training.update(1, feet, false, shield);
            lesson[0] = training;
            for (int i=0; i<120 && training.step==Step.BLOCK; i++) training.update(.016, feet, false, shield);
            assertEquals(Step.PARRY, training.step);
            assertFalse(shield.raised());
            assertEquals(1, shield.chargeFraction());
            assertTrue(shield.start(Point2D.ZERO, false));
        });
    }

    @Test void enteringWithShieldUpArmsBlockButStillRequiresFreshParry() throws Exception {
        onFx(hud -> {
            var shield = new ReflectShield();
            assertTrue(shield.start(new Point2D(1, 0), false));
            for (var step : List.of(Step.BLOCK, Step.PARRY)) {
                var launcher = new javafx.scene.image.ImageView();
                var training = new WorkshopTraining(Area.SHIELD, launcher, null);
                training.step = step;
                training.update(.02, WorkshopTraining.PAD, false, shield);
                assertEquals(step == Step.BLOCK ? -4 : 0, launcher.getTranslateY());
            }
        });
    }

    @BeforeAll static void startToolkit() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) { }
    }

    private static void onFx(Consumer<TrainingHud> check) throws Exception {
        var task = new FutureTask<Void>(() -> {
            try (var stream = TrainingHudTest.class.getResourceAsStream(
                    "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf")) {
                var font = Font.loadFont(stream, 12);
                var hud = new TrainingHud(font.getName(), 1280, 720);
                var root = new Pane(hud);
                new Scene(root, 1280, 720);
                GameUi.theme(root);
                hud.setPlaying(true);
                check.accept(hud);
            }
            return null;
        });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test void everyLessonFitsThePlateAndUsesTheCorrectStageAndMeter() throws Exception {
        onFx(hud -> {
            var widths = new HashSet<Double>();
            var dash = new DashState();
            var shield = new ReflectShield();
            for (Step step : Step.values()) {
                Area area = switch (step) {
                    case WALK, CRATE, SWITCH_WEAPON -> Area.RANGE;
                    case MACHINE -> Area.MACHINE;
                    case DASH, MELEE_READY, MELEE -> Area.MELEE;
                    case BLOCK, PARRY, RANGED, PASSAGE -> Area.SHIELD;
                    case CHEST, SUPPLY, EXIT -> Area.SUPPLIES;
                };
                var battle = new GrassBattle(area.room, List.of(), null, null, null);
                var training = new WorkshopTraining(area, null, battle);
                if (step == Step.PASSAGE) training.passage("弹反实战通过");
                else training.step = step;
                for (var feet : List.of(WorkshopTraining.PAD, WorkshopTraining.EAST_DOOR)) {
                    hud.update(training, feet, dash, shield);
                    checkLayout(hud);
                    var plate = hud.hint.getParent();
                    var bounds = plate.getBoundsInParent();
                    widths.add(bounds.getWidth());
                    assertEquals(8, bounds.getMinY());
                    assertEquals(66, bounds.getHeight());
                    assertEquals(640, bounds.getCenterX());
                    assertTrue(bounds.getWidth() >= 468 && bounds.getWidth() <= 580);
                    assertEquals(0, bounds.getWidth() % 4);
                    assertEquals(22, hud.hint.getFont().getSize());
                    assertEquals(training.hint(feet), hud.hint.getText());
                    var texts = plate.lookupAll(".label").stream().map(Label.class::cast).map(Label::getText).toList();
                    assertTrue(texts.contains(area.title) && texts.contains((area.ordinal() + 1) + " / 5"));
                    assertEquals(step == Step.DASH || step == Step.MELEE || step == Step.BLOCK || step == Step.PARRY,
                            hud.meterPanel.isVisible(), step.name());
                    if (step == Step.PASSAGE || step == Step.EXIT || step == Step.MELEE_READY)
                        assertEquals(Color.web("#69ED98"), hud.hint.getTextFill());
                }
            }
            assertTrue(widths.size() > 1, "the plate grows for longer instructions");
            assertEquals(3, hud.lookupAll("Canvas").size());
            for (var node : hud.lookupAll("Canvas"))
                assertFalse(((Canvas) node).getGraphicsContext2D().isImageSmoothing());
        });
    }

    @Test void warningAchievementAndModalVisibilityNeverMoveTheInstruction() throws Exception {
        onFx(hud -> {
            var training = new WorkshopTraining(Area.SHIELD, null, null);
            training.step = Step.PARRY;
            var shield = new ReflectShield();
            var dash = new DashState();
            hud.update(training, WorkshopTraining.PAD, dash, shield);
            var plate = hud.hint.getParent();
            var initial = plate.getBoundsInParent();
            var capsule = hud.feedback.getParent();
            assertFalse(hud.feedback.isVisible());
            assertFalse(capsule.isVisible());
            training.absorbed();
            hud.update(training, WorkshopTraining.PAD, dash, shield);
            checkLayout(hud);
            assertEquals(initial, plate.getBoundsInParent());
            assertEquals(78, capsule.getLayoutY());
            assertEquals(26, capsule.getLayoutBounds().getHeight());
            assertEquals(640, capsule.getBoundsInParent().getCenterX());
            assertEquals("按早了，再等一下", hud.feedback.getText());
            assertEquals(Color.web("#D6A03E"), pixels(capsule).getColor(24, 2));

            assertTrue(shield.start(new Point2D(1, 0), false));
            training.reflected(shield.intercept(.10, true));
            hud.update(training, WorkshopTraining.PAD, dash, shield);
            assertEquals("弹反成功", hud.feedback.getText());
            assertEquals(Color.web("#58E6FF"), pixels(capsule).getColor(24, 2));
            hud.setPlaying(false);
            assertFalse(plate.isVisible());
            assertFalse(capsule.isVisible());
            assertTrue(hud.feedback.isVisible());
            shield.advance(1);
            hud.update(training, WorkshopTraining.PAD, dash, shield);
            assertFalse(capsule.isVisible());
            hud.setPlaying(true);
            assertTrue(plate.isVisible() && capsule.isVisible());
            assertEquals("松开右键", hud.feedback.getText());
            assertEquals(Color.web("#FFE080"), hud.feedback.getTextFill());
            assertEquals(initial, plate.getBoundsInParent());
            shield.release();
            assertTrue(shield.start(new Point2D(1, 0), false));
            training.reflected(shield.intercept(.02, true));
            hud.update(training, WorkshopTraining.PAD, dash, shield);
            assertEquals("完美弹反成功", hud.hint.getText());
            assertEquals(Color.web("#69ED98"), hud.hint.getTextFill());
            assertEquals(initial, plate.getBoundsInParent());
            assertFalse(hud.feedback.isVisible() || capsule.isVisible());
            assertTrue(hud.meterPanel.isVisible());
        });
    }

    @Test void dashMeterKeepsItsGeometryAndRestoresCurrentChargeAfterModal() throws Exception {
        onFx(hud -> {
            var training = new WorkshopTraining(Area.MELEE, null, null);
            var dash = new DashState();
            var shield = new ReflectShield();
            hud.update(training, WorkshopTraining.PAD, dash, shield);
            var meter = hud.meterPanel;
            assertTrue(meter.isMouseTransparent());
            assertEquals(476, meter.getLayoutX());
            assertEquals(646, meter.getLayoutY());
            assertEquals(328, meter.getWidth());
            assertEquals(54, meter.getHeight());
            checkMeter(hud, "冲刺就绪", "就绪");
            assertEquals(Color.web("#FFE080"), pixels(meter).getColor(306, 36));
            assertTrue(dash.start(1, 0));
            dash.advance(DashState.COOLDOWN / 2);
            hud.update(training, WorkshopTraining.PAD, dash, shield);
            checkMeter(hud, "冲刺冷却中", "充能中");
            var track = pixels(meter);
            assertEquals(Color.web("#DAFDFF"), track.getColor(80, 32));
            assertEquals(Color.web("#58E6FF"), track.getColor(80, 36));
            assertEquals(Color.web("#1678A8"), track.getColor(80, 40));
            assertEquals(Color.web("#08111B"), track.getColor(270, 36));
            hud.setPlaying(false);
            training.step = Step.MELEE;
            dash.advance(DashState.COOLDOWN / 2);
            hud.update(training, WorkshopTraining.PAD, dash, shield);
            assertFalse(meter.isVisible());
            hud.setPlaying(true);
            checkMeter(hud, "冲刺就绪", "就绪");
        });
    }

    @Test void shieldWarnsBelowQuarterAndShowsCooldownDuringParry() throws Exception {
        onFx(hud -> {
            var training = new WorkshopTraining(Area.SHIELD, null, null);
            var dash = new DashState();
            var shield = new ReflectShield();
            String instruction = "独立盾条 · 耗尽冷却 7 秒";
            hud.update(training, WorkshopTraining.PAD, dash, shield);
            checkMeter(hud, instruction, "就绪");
            assertEquals(Color.web("#F4FCFF"), pixels(hud.meterPanel).getColor(308, 36));
            assertTrue(shield.start(Point2D.ZERO, false));
            shield.advance(1.26);
            hud.update(training, WorkshopTraining.PAD, dash, shield);
            checkMeter(hud, instruction, "举盾中");
            assertEquals(Color.web("#58E6FF"), pixels(hud.meterPanel).getColor(80, 36));
            shield.advance(.01);
            hud.update(training, WorkshopTraining.PAD, dash, shield);
            checkMeter(hud, instruction, "低能量");
            assertEquals(Color.web("#FF869C"), pixels(hud.meterPanel).getColor(80, 36));
            shield.advance(.56);
            hud.update(training, WorkshopTraining.PAD, dash, shield);
            checkMeter(hud, "护盾破损 · 冷却中", "冷却中");
            var track = pixels(hud.meterPanel);
            assertEquals(Color.web("#FF869C"), track.getColor(58, 36));
            assertEquals(Color.web("#08111B"), track.getColor(80, 36));
            shield.advance(3.5);
            training.step = Step.PARRY;
            hud.update(training, WorkshopTraining.PAD, dash, shield);
            checkMeter(hud, "护盾破损 · 冷却中", "冷却中");
            assertEquals(Color.web("#FF869C"), pixels(hud.meterPanel).getColor(80, 36));
            shield.advance(3.5);
            hud.update(training, WorkshopTraining.PAD, dash, shield);
            checkMeter(hud, instruction, "就绪");
        });
    }

    private static PixelReader pixels(Parent panel) {
        return panel.lookup("Canvas").snapshot(null, null).getPixelReader();
    }

    private static void checkMeter(TrainingHud hud, String text, String status) {
        checkLayout(hud);
        assertTrue(hud.meterPanel.isVisible());
        assertEquals(text, hud.meterText.getText());
        var value = hud.meterPanel.lookupAll(".label").stream().map(Label.class::cast)
                .filter(label -> label != hud.meterText).findFirst().orElseThrow();
        assertEquals(status, value.getText());
        assertTrue(hud.meterText.getBoundsInParent().getMaxX() <= value.getBoundsInParent().getMinX());
    }

    private static void checkLayout(TrainingHud hud) {
        var root = hud.getScene().getRoot();
        root.applyCss();
        root.layout();
        for (var node : hud.lookupAll(".label")) {
            var label = (Label) node;
            if (!label.isVisible() || !label.getParent().isVisible()) continue;
            assertTrue(label.getFont().getFamily().contains("Fusion Pixel"), label.getFont().toString());
            assertFalse(label.isTextTruncated(), label.getText());
            assertTrue(root.getLayoutBounds().contains(label.localToScene(label.getLayoutBounds())), label.getText());
        }
    }
}
