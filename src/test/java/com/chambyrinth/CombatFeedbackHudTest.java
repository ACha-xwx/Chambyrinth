package com.chambyrinth;

import javafx.application.Platform;
import javafx.scene.Group;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.text.Text;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class CombatFeedbackHudTest {
    @BeforeAll static void init() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
    }

    private static void onFx(Runnable checks) throws Exception {
        var task = new FutureTask<Void>(checks, null);
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    private static Text number(Group banner) {
        return (Text)((Group)banner.getChildren().get(1)).getChildren().getFirst();
    }

    @Test void countsEachConfirmedHitWithoutRestartingTheBurstForEveryPellet() throws Exception {
        onFx(() -> {
            var ui = new Pane();
            var hud = new CombatFeedbackHud(ui);
            hud.hit(2, false);
            assertEquals("×1", number((Group)ui.lookup("#combat-combo")).getText());
            for (int i = 0; i < 4; i++) hud.hit(.75, i == 2);
            var combo = (Group)ui.lookup("#combat-combo");
            var crit = (Group)ui.lookup("#combat-crit");
            assertEquals("×5", number(combo).getText());
            assertEquals("×1", number(crit).getText());
            assertTrue(crit.getLayoutY() >= combo.getLayoutY() + 80);
            assertEquals(2, ui.getChildren().size());
            hud.update(.22);
            var sprite = (ImageView)combo.getChildren().getFirst();
            var frame = sprite.getViewport();
            hud.hit(900, true);
            assertEquals("×2", number(crit).getText());
            assertEquals("×6", number(combo).getText());
            assertSame(frame, sprite.getViewport());
            assertSame(combo, ui.lookup("#combat-combo"));
            assertEquals(2, ui.getChildren().size());
        });
    }

    @Test void idleClockExpiresBothBannersAndResetsTheNextChain() throws Exception {
        onFx(() -> {
            var ui = new Pane();
            var hud = new CombatFeedbackHud(ui);
            hud.hit(2, true);
            hud.hit(2, false);
            hud.update(2.5);
            var crit = (Group)ui.lookup("#combat-crit");
            var combo = (Group)ui.lookup("#combat-combo");
            assertEquals(1, crit.getOpacity());
            assertEquals(1, combo.getOpacity());
            // Source frames still carry the CRIT seal and the timer bar at 2.5s.
            assertEquals(PixelFxLayer.strip("ui/crit-number").frames()[22], ((ImageView)crit.getChildren().getFirst()).getViewport());
            assertEquals(PixelFxLayer.strip("ui/combo-counter").frames()[28], ((ImageView)combo.getChildren().getFirst()).getViewport());
            hud.hit(0, true);
            hud.hit(Double.NaN, true);
            hud.hit(3, false);
            assertEquals("×3", number(combo).getText());
            hud.update(.6);
            assertEquals(.5, crit.getOpacity(), .001);
            assertEquals(1, combo.getOpacity());
            hud.update(.2);
            assertNull(ui.lookup("#combat-crit"));
            hud.update(2.5);
            assertTrue(ui.getChildren().isEmpty());
            hud.hit(1, false);
            assertEquals("×1", number((Group)ui.lookup("#combat-combo")).getText());
            assertNull(ui.lookup("#combat-crit"));
        });
    }

    @Test void sustainedFireKeepsOnlyTwoBannersAndFinalDigitsFitInsideTheFrame() throws Exception {
        onFx(() -> {
            var ui = new Pane();
            var hud = new CombatFeedbackHud(ui);
            for (int i = 0; i < 120; i++) {
                hud.hit(123456.75, true);
                hud.update(.025);
            }
            assertEquals(2, ui.getChildren().size());
            var crit = (Group)ui.lookup("#combat-crit");
            assertEquals("×120", number(crit).getText());
            var words = crit.getChildren().get(1).getBoundsInParent();
            var viewport = ((ImageView)crit.getChildren().getFirst()).getViewport();
            assertTrue(words.getMinX() >= 0 && words.getMaxX() <= viewport.getWidth());
            assertEquals("×120", number((Group)ui.lookup("#combat-combo")).getText());
        });
    }

    @Test void closelySpacedPelletsShareOneShakeButSeparatedHitsStartAnother() throws Exception {
        onFx(() -> {
            var ui = new Pane();
            var hud = new CombatFeedbackHud(ui);
            hud.hit(2,true);
            hud.update(.4);
            hud.hit(2,true);
            hud.update(.035);
            var combo = (Group)ui.lookup("#combat-combo");
            var crit = (Group)ui.lookup("#combat-crit");
            double x = combo.getChildren().get(1).getTranslateX();
            double critX = crit.getChildren().get(1).getTranslateX();
            hud.hit(1,true);
            assertEquals(x, combo.getChildren().get(1).getTranslateX());
            assertEquals(critX, crit.getChildren().get(1).getTranslateX());
            hud.update(.2);
            assertNotEquals(x, combo.getChildren().get(1).getTranslateX());
            hud.hit(1,true);
            hud.update(.035);
            assertEquals(x, combo.getChildren().get(1).getTranslateX());
        });
    }
}
