package com.chambyrinth;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.layout.Pane;
import javafx.scene.text.Font;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class StageSwapDialogueTest {
    private static String font;

    @BeforeAll static void startFx() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) { }
        try (var stream = StageSwapDialogueTest.class.getResourceAsStream(
                "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf")) {
            font = Font.loadFont(stream, 12).getName();
        }
    }

    private static void onFx(Runnable checks) throws Exception {
        var task = new FutureTask<Void>(() -> { checks.run(); return null; });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test void trialMovesFromOneBlueRowToNineGoldLights() throws Exception {
        onFx(() -> {
            var before = RiverLandscape.entranceTrialSeal(false).snapshot(null,null).getPixelReader();
            var after = RiverLandscape.entranceTrialSeal(true).snapshot(null,null).getPixelReader();
            for (int row = 0; row < 3; row++) for (int col = 0; col < 3; col++) {
                int x = 23 + col * 10, y = 23 + row * 10;
                assertEquals(row == 1, before.getColor(x, y).equals(StoryArt.TRIAL_BLUE));
                assertEquals(StoryArt.TRIAL_GOLD, after.getColor(x, y));
            }
            for (boolean grand : new boolean[]{true,false}) {
                var cold = RiverLandscape.trialPillarView(grand,false).getImage();
                var gold = RiverLandscape.trialPillarView(grand,true).getImage();
                int x = (int) cold.getWidth()/2, y = grand ? 19 : 17;
                assertEquals(StoryArt.TRIAL_BLUE,cold.getPixelReader().getColor(x,y));
                assertEquals(StoryArt.TRIAL_GOLD,gold.getPixelReader().getColor(x,y));
            }
        });
    }

    @Test void riverDialogueAlternatesBetweenLaoMaiApprenticeAndSlotSpirit() throws Exception {
        onFx(() -> {
            var millerImg = new Image(StageSwapDialogueTest.class.getResource("/art/story/miller.png").toExternalForm());
            var boatImg = new Image(StageSwapDialogueTest.class.getResource("/art/story/boatwoman.png").toExternalForm());
            var apprenticeImg = new Image(StageSwapDialogueTest.class.getResource("/art/story/apprentice.png").toExternalForm());
            var spiritImg = new Image(StageSwapDialogueTest.class.getResource("/art/story/slot-spirit.png").toExternalForm());
            assertEquals(millerImg.getWidth(), apprenticeImg.getWidth());
            assertEquals(millerImg.getHeight(), apprenticeImg.getHeight());
            assertEquals(boatImg.getWidth(), apprenticeImg.getWidth());
            assertEquals(64, (int) spiritImg.getWidth());
            assertEquals(64, (int) spiritImg.getHeight());

            var story = new MillStory();
            var page = MillStory.page(1, null);
            var closed = new AtomicInteger();
            var dialogue = new RiverDialogue(font, story, page, 1, closed::incrementAndGet, new InputRouter(null));
            new Scene(new Pane(dialogue), 1280, 720);

            int total = dialogue.lineCount();
            assertTrue(total >= 6 && total % 2 == 0, "Dialogue should have alternating pairs");
            for (int i = 0; i < total; i++) {
                var expected = (i % 2 == 0) ? MillStory.Speaker.MILLER : MillStory.Speaker.PLAYER;
                assertEquals(expected, dialogue.currentSpeaker(), "Turn " + i + " must alternate speaker");
                assertEquals(expected == MillStory.Speaker.MILLER ? "老麦" : "你", dialogue.heading.getText());
                assertEquals(0, closed.get());
                dialogue.advance();
            }
            assertEquals(1, closed.get(), "Final E advance should close dialogue");

            var withPapers = new MillStory();
            withPapers.keep(MillStory.Paper.PACKING);
            withPapers.keep(MillStory.Paper.TAG);
            withPapers.keep(MillStory.Paper.ORDER);
            withPapers.keep(MillStory.Paper.FERRY);
            for (int stage = 2; stage <= 5; stage++) {
                var baseLines = story.dialogue(stage, null);
                var paperLines = withPapers.dialogue(stage, null);
                assertNotEquals(baseLines, paperLines, "Stage " + stage + " dialogue should reflect collected paper");
                for (int i = 0; i < paperLines.size(); i++) {
                    assertEquals(i % 2 == 0 ? MillStory.Speaker.MILLER : MillStory.Speaker.PLAYER,
                            paperLines.get(i).speaker());
                }
            }

            var spiritScript = story.slotSpiritDialogue();
            assertTrue(spiritScript.size() >= 6 && spiritScript.size() % 2 == 0);
            var spiritClosed = new AtomicInteger();
            var spiritDialogue = new RiverDialogue(font, spiritScript, spiritClosed::incrementAndGet, new InputRouter(null));
            new Scene(new Pane(spiritDialogue), 1280, 720);
            for (int i = 0; i < spiritScript.size(); i++) {
                var expected = (i % 2 == 0) ? MillStory.Speaker.SPIRIT : MillStory.Speaker.PLAYER;
                assertEquals(expected, spiritDialogue.currentSpeaker());
                assertEquals(expected == MillStory.Speaker.SPIRIT ? "转机机灵" : "你", spiritDialogue.heading.getText());
                spiritDialogue.advance();
            }
            assertEquals(1, spiritClosed.get());
        });
    }
}
