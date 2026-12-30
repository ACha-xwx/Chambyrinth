package com.chambyrinth;

import com.almasb.fxgl.app.scene.Viewport;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.image.PixelReader;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static com.chambyrinth.WorkshopTraining.*;
import static org.junit.jupiter.api.Assertions.*;

class TrainingGuideOverlayTest {
    private static String font;

    @BeforeAll static void toolkit() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
        try (var stream = TrainingGuideOverlayTest.class.getResourceAsStream(
                "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf")) {
            font = Font.loadFont(stream, 12).getName();
        }
    }

    private static void onFx(Callable<Void> checks) throws Exception {
        var task = new FutureTask<>(checks);
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    private static PixelReader pixels(Canvas art) {
        var parameters = new SnapshotParameters();
        parameters.setFill(Color.TRANSPARENT);
        return art.snapshot(parameters, null).getPixelReader();
    }

    private static Viewport camera() {
        var viewport = new Viewport(1280, 720);
        viewport.setZoom(2);
        viewport.setX(-300);
        viewport.setY(-170);
        return viewport;
    }

    @Test void sixBadgeKindsPaintDistinctKeycapsAtNativeScale() throws Exception {
        onFx(() -> {
            var marker = new Label();
            marker.relocate(20, 10);
            var overlay = new TrainingGuideOverlay(marker, camera(), font);
            assertTrue(overlay.isMouseTransparent());
            assertFalse(overlay.isFocusTraversable());
            assertFalse(overlay.getGraphicsContext2D().isImageSmoothing());
            assertEquals(1280, overlay.getWidth());
            assertEquals(720, overlay.getHeight());

            record Sample(String text, int x, int y, String color) {}
            for (var sample : new Sample[]{
                    new Sample("W ＋ 空格   1/3", 578, 354, "#EEF5FC"),
                    new Sample("D ＋ 空格   2/3", 668, 358, "#58E6FF"),
                    new Sample("S ＋ 空格   3/3", 622, 368, "#6E94C6"),
                    new Sample("按 Q 换枪", 614, 358, "#EEF5FC"),
                    new Sample("左键射击", 616, 366, "#FFE080"),
                    new Sample("按 E 继续", 614, 366, "#FFE080"),
                    new Sample("前往补给站 →", 640, 348, "#69ED98"),
                    new Sample("木箱", 640, 356, "#BADAF8")}) {
                marker.setText(sample.text);
                overlay.update(true, 0);
                assertEquals(sample.text, overlay.getAccessibleText());
                assertEquals(Color.web(sample.color), pixels(overlay).getColor(sample.x, sample.y), sample.text);
            }
            marker.setVisible(false);
            overlay.update(true, 0);
            assertFalse(overlay.isVisible());
            overlay.dispose();
            return null;
        });
    }

    @Test void projectionFollowsCameraClampsAndReleasesListeners() throws Exception {
        onFx(() -> {
            var marker = new Label("W ＋ 空格   1/3");
            marker.relocate(20, 10);
            var viewport = camera();
            var overlay = new TrainingGuideOverlay(marker, viewport, font);
            overlay.update(true, 0);
            assertEquals(GuidePrompts.SILVER, pixels(overlay).getColor(640, 344));
            overlay.update(true, Math.PI / 8);
            assertEquals(GuidePrompts.SILVER, pixels(overlay).getColor(640, 346));
            viewport.setX(-200);
            viewport.setY(-120);
            var moved = pixels(overlay);
            assertEquals(0, moved.getArgb(640, 346));
            assertEquals(GuidePrompts.SILVER, moved.getColor(440, 246));
            viewport.setZoom(1);
            var zoomed = pixels(overlay);
            assertEquals(GuidePrompts.INK, zoomed.getColor(142, 146));
            assertEquals(GuidePrompts.INK, zoomed.getColor(297, 146));

            marker.relocate(-2000, -2000);
            overlay.update(true, 0);
            var first = pixels(overlay);
            assertEquals(0, first.getArgb(11, 146));
            assertEquals(GuidePrompts.INK, first.getColor(12, 146));
            assertEquals(GuidePrompts.INK, first.getColor(90, 128));
            marker.relocate(2000, 2000);
            overlay.update(true, 0);
            var last = pixels(overlay);
            assertEquals(GuidePrompts.INK, last.getColor(1267, 602));
            assertEquals(0, last.getArgb(1268, 602));
            assertEquals(GuidePrompts.INK, last.getColor(1190, 584));
            overlay.dispose();
            viewport.setX(1800);
            assertEquals(GuidePrompts.INK, pixels(overlay).getColor(1267, 602));
            return null;
        });
    }

    @Test void walkAndDashKeepWorldAnchorsAndAnimateTheNextArrow() throws Exception {
        onFx(() -> {
            var marker = new Label();
            var dash = new DashState();
            var range = new WorkshopTraining(Area.RANGE, null, null);
            range.drawGuide(PAD, dash, marker);
            assertEquals("靶位线", marker.getText());
            assertEquals(RANGE_STANCE.getX(), marker.getLayoutX());
            assertEquals(RANGE_STANCE.getY() - 30, marker.getLayoutY());
            assertEquals(Color.web("#F4FCFF"), pixels(range.guides).getColor(76, 148));
            range.step = Step.SWITCH_WEAPON;
            range.drawGuide(PAD, dash, marker);
            assertEquals("按 Q 换枪", marker.getText());
            assertEquals(PAD.getX(), marker.getLayoutX());
            assertEquals(0, pixels(range.guides).getArgb(76, 148));

            var yard = new WorkshopTraining(Area.MELEE, null, null);
            assertFalse(yard.guides.getGraphicsContext2D().isImageSmoothing());
            yard.drawGuide(MELEE_START, dash, marker);
            assertEquals("W ＋ 空格   1/3", marker.getText());
            assertEquals(-68, marker.getLayoutY());
            var ready = pixels(yard.guides);
            assertEquals(GuidePrompts.CYAN, ready.getColor(176, 90));
            assertEquals(GuidePrompts.INK, ready.getColor(176, 92));
            assertEquals(Color.web("#F4FCFF"), ready.getColor(188, 141));
            var shield = new ReflectShield();
            yard.update(.25, MELEE_START, false, shield);
            yard.drawGuide(MELEE_START, dash, marker);
            var wave = pixels(yard.guides);
            assertNotEquals(ready.getArgb(188, 141), wave.getArgb(188, 141));
            assertEquals(Color.web("#F4FCFF"), wave.getColor(188, 131));
            assertTrue(dash.start(0, -1));
            yard.drawGuide(MELEE_START, dash, marker);
            assertEquals(Color.web("#6E94C6"), pixels(yard.guides).getColor(176, 90));
            var north = new Point2D(-36, -42);
            yard.dashStarted(MELEE_START);
            yard.update(.1, north, true, shield);
            yard.drawGuide(north, dash, marker);
            assertEquals("D ＋ 空格   2/3", marker.getText());
            yard.dashStarted(north);
            yard.update(.1, new Point2D(40, -42), true, shield);
            yard.drawGuide(new Point2D(40, -42), dash, marker);
            assertEquals("S ＋ 空格   3/3", marker.getText());
            assertEquals(40, marker.getLayoutX());
            assertEquals(6, marker.getLayoutY());
            return null;
        });
    }

    @Test void parryCaliperTracksContactAndClearsOnLeavingThePad() throws Exception {
        onFx(() -> {
            var room = new WorkshopTraining(Area.SHIELD, null, null);
            var dash = new DashState();
            var marker = new Label();
            room.drawGuide(PAD, dash, marker);
            assertFalse(marker.isVisible());
            assertEquals(0, pixels(room.guides).getArgb(186, 96));
            room.step = Step.PARRY;
            room.drawGuide(PAD, dash, marker);
            var window = pixels(room.guides);
            assertEquals(GuidePrompts.GOLD, window.getColor(180, 96));
            assertEquals(GuidePrompts.GOLD, window.getColor(180, 115));
            assertEquals(GuidePrompts.BRASS, window.getColor(176, 106));
            assertEquals(GuidePrompts.ICE, window.getColor(186, 96));
            assertEquals(.22, window.getColor(186, 106).getOpacity(), .01);
            room.drawGuide(PAD.add(8, 0), dash, marker);
            assertEquals(GuidePrompts.ICE, pixels(room.guides).getColor(194, 96));
            var shield = new ReflectShield();
            assertTrue(shield.start(new Point2D(1, 0), false));
            room.reflected(shield.intercept(.1, true));
            var feet = PAD.add(-50, 0);
            room.drawGuide(feet, dash, marker);
            assertEquals(0, pixels(room.guides).getArgb(194, 96));
            assertTrue(marker.isVisible());
            assertEquals("按 E 继续", marker.getText());
            assertEquals(feet.getX(), marker.getLayoutX());
            assertEquals(feet.getY() - 52, marker.getLayoutY());
            room.step = Step.PASSAGE;
            room.drawGuide(feet, dash, marker);
            assertEquals("前往补给站 →", marker.getText());
            assertEquals(Color.web("#F4FCFF"), pixels(room.guides).getColor(268, 134));
            room.step = Step.RANGED;
            room.drawGuide(feet, dash, marker);
            assertFalse(marker.isVisible());
            assertEquals(0, pixels(room.guides).getArgb(268, 134));
            return null;
        });
    }

    @Test void preHintsAndNoticesPreserveRawTextAndFitTheActualFont() throws Exception {
        onFx(() -> {
            var root = new Pane();
            new Scene(root, 1280, 720);
            GameUi.theme(root);
            for (String text : new String[]{"WASD 移动    右侧传送门 [E]", "右侧出口 [E]    练习或出发"}) {
                var cue = GuidePrompts.tutorialCue(text, font, 1280);
                root.getChildren().setAll(cue);
                root.applyCss();
                root.layout();
                assertEquals(text, cue.getText());
                assertEquals(14, cue.getLayoutY());
                assertEquals(34, cue.getHeight());
                assertEquals(640, cue.getLayoutX() + cue.getWidth() / 2);
                assertFalse(cue.isTextTruncated());
                assertFalse(((Canvas) cue.getGraphic()).getGraphicsContext2D().isImageSmoothing());
            }
            var notice = GuidePrompts.notice(font);
            root.getChildren().setAll(notice);
            notice.setVisible(true);
            for (String text : new String[]{"[F] 饮用随身药水", "[Tab] 地图", "按 Tab 查看地图", "护盾 +1"}) {
                notice.setText(text);
                root.applyCss();
                root.layout();
                assertEquals(text, notice.getText());
                assertFalse(notice.isTextTruncated());
                var art = (Canvas) notice.getGraphic();
                assertEquals(art.getWidth(), notice.getWidth());
                assertFalse(art.getGraphicsContext2D().isImageSmoothing());
                var image = pixels(art);
                assertEquals(GuidePrompts.GOLD, image.getColor(8, 10));
                boolean keycap = false;
                for (int x = 18; x < art.getWidth(); x++)
                    if (image.getColor(x, 11).equals(GuidePrompts.GOLD)) keycap = true;
                assertEquals(!text.equals("护盾 +1"), keycap, text);
            }
            notice.setText("旧炉祭坛  ·  棱镜弹幕 已入库  ·  最大生命 -1\n" + "伤害提高并附带穿透效果，".repeat(6));
            root.applyCss();
            root.layout();
            var multiArt = (Canvas) notice.getGraphic();
            assertTrue(multiArt.getWidth() <= 780 && multiArt.getHeight() > 34);
            return null;
        });
    }

    @Test void modeChangesRestoreOnlyActiveHints() throws Exception {
        onFx(() -> {
            var app = new ChambyrinthApp();
            var overlay = new TrainingGuideOverlay(new Label("按 E 继续"), camera(), font);
            var cue = GuidePrompts.tutorialCue("右侧出口 [E]    练习或出发", font, 1280);
            var notice = GuidePrompts.notice(font);
            notice.setText("护盾 +1");
            set(app, "trainingGuide", overlay);
            set(app, "tutorialCue", cue);
            set(app, "noticeText", notice);
            set(app, "noticeTime", 1.0);
            var setMode = ChambyrinthApp.class.getDeclaredMethod("setMode", RunMode.class);
            setMode.setAccessible(true);
            for (var mode : new RunMode[]{RunMode.PLAYING, RunMode.INTERACTION, RunMode.PLAYING, RunMode.PAUSED}) {
                setMode.invoke(app, mode);
                assertEquals(mode == RunMode.PLAYING, overlay.isVisible());
                assertEquals(mode == RunMode.PLAYING, cue.isVisible());
                assertEquals(mode == RunMode.PLAYING, notice.isVisible());
            }
            set(app, "noticeTime", 0.0);
            setMode.invoke(app, RunMode.PLAYING);
            assertFalse(notice.isVisible());
            assertTrue(overlay.isVisible() && cue.isVisible());
            overlay.dispose();
            return null;
        });
    }

    private static void set(ChambyrinthApp app, String name, Object value) throws Exception {
        var field = ChambyrinthApp.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(app, value);
    }
}
