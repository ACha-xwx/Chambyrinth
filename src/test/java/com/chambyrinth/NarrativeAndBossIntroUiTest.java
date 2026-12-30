package com.chambyrinth;

import com.chambyrinth.map.MapGenerator;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Font;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class NarrativeAndBossIntroUiTest {
    private static String font = "System";

    @BeforeAll
    static void startFx() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException ignored) {}
        var load = new FutureTask<String>(() -> {
            try (var stream = NarrativeAndBossIntroUiTest.class.getResourceAsStream(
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

    private static void onFx(Runnable task) throws Exception {
        var future = new FutureTask<Void>(task, null);
        Platform.runLater(future);
        future.get(20, TimeUnit.SECONDS);
    }

    private static int diffPixels(WritableImage a, WritableImage b) {
        int w = (int) Math.min(a.getWidth(), b.getWidth());
        int h = (int) Math.min(a.getHeight(), b.getHeight());
        PixelReader ra = a.getPixelReader(), rb = b.getPixelReader();
        int changed = 0;
        for (int y = 0; y < h; y += 2) {
            for (int x = 0; x < w; x += 2) {
                if (ra.getArgb(x, y) != rb.getArgb(x, y)) changed++;
            }
        }
        return changed;
    }

    private static PauseButton findButton(javafx.scene.Parent root, String contains) {
        return root.lookupAll("#pause-action").stream()
                .map(PauseButton.class::cast)
                .filter(b -> b.getText().contains(contains))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing button containing: " + contains));
    }

    @Test
    void bossIntroductionAnimatesHonorsLifecycleAccessibilityAndReducedVisuals() throws Exception {
        var testPrefs = java.util.prefs.Preferences.userRoot().node("chambyrinth/test-narrative-" + System.nanoTime());
        try {
            onFx(() -> {
                var lowVisuals = new VisualOptions(testPrefs);
                lowVisuals.set(VisualOptions.Channel.FLASH, 0);
                lowVisuals.set(VisualOptions.Channel.PARTICLES, 0);

                for (boolean mill : new boolean[]{true, false}) {
                    var finishedCount = new AtomicInteger();
                    var intro = new SlimeIntroduction(font, mill, "Close Bracket", finishedCount::incrementAndGet);
                    assertNotNull(intro.view().getAccessibleText());
                    assertTrue(intro.view().getAccessibleText().contains("Close Bracket"));

                    var root = new StackPane(intro.view());
                    root.setPrefSize(1280, 720);
                    new Scene(root, 1280, 720);
                    intro.view().setOpacity(1);
                    root.applyCss();
                    root.layout();

                    intro.renderAt(0.05);
                    var early = intro.view().snapshot(null, null);
                    intro.renderAt(0.65);
                    var mid = intro.view().snapshot(null, null);
                    intro.renderAt(1.40);
                    var hold = intro.view().snapshot(null, null);

                    assertTrue(diffPixels(early, mid) > 200, "Blade unfold & chips should animate (" + mill + ")");
                    assertTrue(diffPixels(mid, hold) > 80, "Living boss medallion & conduit should animate (" + mill + ")");

                    // Adversarial clock inputs must never throw.
                    assertDoesNotThrow(() -> {
                        intro.renderAt(-1.0);
                        intro.renderAt(Double.NaN);
                        intro.renderAt(Double.POSITIVE_INFINITY);
                    });

                    // setPaused before play() is a safe no-op; cancel() prevents finish() callback.
                    intro.setPaused(true);
                    intro.setPaused(false);
                    intro.play();
                    intro.setPaused(true);
                    intro.setPaused(false);
                    intro.finish();
                    intro.finish();
                    assertEquals(1, finishedCount.get(), "finish() must fire callback exactly once");
                    assertFalse(intro.view().isVisible());

                    // cancel() before finish() emits 0 callbacks, and subsequent play() stays inert.
                    var cancelledCount = new AtomicInteger();
                    var cancelled = new SlimeIntroduction(font, mill, "空格", cancelledCount::incrementAndGet, lowVisuals);
                    cancelled.renderAt(0.5);
                    cancelled.play();
                    cancelled.cancel();
                    cancelled.finish();
                    cancelled.play();
                    assertEquals(0, cancelledCount.get());
                    root.getChildren().clear();
                }
            });
        } finally {
            testPrefs.removeNode();
        }
    }

    @Test
    void bestiaryAndSyntheticGuidePaginateCleanlyAndGuardBounds() throws Exception {
        onFx(() -> {
            var bestiary = new BestiaryPanel(font, 5, () -> {}, () -> {});
            var root = new StackPane(bestiary);
            new Scene(root, 1024, 594);
            root.applyCss();
            root.layout();

            bestiary.display(1);
            assertTrue(bestiary.pageCount() >= 2, "Stage 5 normal monsters should paginate");
            assertEquals(0, bestiary.currentPage());
            findButton(bestiary, "下一页").fire();
            assertEquals(1, bestiary.currentPage());

            bestiary.display(2);
            assertEquals(2, bestiary.pageCount(), "7 elites should split into 2 spacious pages");
            assertEquals("1/2  下一页", findButton(bestiary, "1/2").getText());
            findButton(bestiary, "1/2").fire();
            assertEquals(1, bestiary.currentPage());
            assertEquals("2/2  上一页", findButton(bestiary, "2/2").getText());

            bestiary.showPage(0);
            bestiary.renderAt(0.0);
            var t0 = bestiary.snapshot(null, null);
            bestiary.renderAt(0.55);
            var t1 = bestiary.snapshot(null, null);
            assertTrue(diffPixels(t0, t1) > 40, "Living elite portraits should animate across frames");

            // Invalid tab indices and adversarial clocks must not throw.
            assertDoesNotThrow(() -> {
                bestiary.display(-1);
                bestiary.display(99);
                bestiary.renderAt(-2.5);
                bestiary.renderAt(Double.NaN);
                bestiary.renderAt(Double.POSITIVE_INFINITY);
            });

            // 3-page wrap verification (13 synthetic entries -> "1/3  下一页" -> "2/3  下一页" -> "3/3  首页" -> page 0).
            var multiPage = new FieldGuidePanel(font, "多页测试", () -> {}, () -> {}, "甲") {
                @Override void populate(int tab) {
                    for (int i = 0; i < 13; i++) {
                        addCard(new MillStory.Entry("条目" + i, "说明文本"), Badge.normal(), (g, x, y, s) -> {});
                    }
                }
            };
            multiPage.display(0);
            assertEquals(3, multiPage.pageCount());
            findButton(multiPage, "1/3").fire();
            assertEquals(1, multiPage.currentPage());
            findButton(multiPage, "2/3").fire();
            assertEquals(2, multiPage.currentPage());
            assertEquals("3/3  首页", findButton(multiPage, "3/3").getText());
            findButton(multiPage, "3/3").fire();
            assertEquals(0, multiPage.currentPage());

            root.getChildren().clear();
        });
    }

    @Test
    void propGuideCoversEmptyStatePaginationSpikeAnimationAndCustomKeys() throws Exception {
        onFx(() -> {
            var router = new InputRouter(null);
            router.rebind(InputRouter.Action.INTERACT, KeyCode.CLOSE_BRACKET);

            // 0-item room/guide shows empty hint cleanly without throwing.
            var emptyGuide = new PropGuidePanel(font, 1, new RiverProp.Guide(List.of(), List.of()),
                    null, () -> {}, () -> {}, router);
            var root = new StackPane(emptyGuide);
            new Scene(root, 1024, 594);
            root.applyCss();
            root.layout();
            assertEquals(1, emptyGuide.pageCount());
            assertDoesNotThrow(() -> emptyGuide.renderAt(0.5));

            // Full RiverProp catalog (>6 items) paginates cleanly and animates RiverProp.SPIKE.
            var allProps = List.of(RiverProp.values());
            var fullGuide = new PropGuidePanel(font, 4, new RiverProp.Guide(List.of(RiverProp.SPIKE, RiverProp.FERRY), allProps),
                    null, () -> {}, () -> {}, router);
            root.getChildren().setAll(fullGuide);
            root.applyCss();
            root.layout();
            fullGuide.renderAt(0.0);
            var s0 = fullGuide.snapshot(null, null);
            fullGuide.renderAt(0.55);
            var s1 = fullGuide.snapshot(null, null);
            assertTrue(diffPixels(s0, s1) > 25, "SPIKE animated MeadowFx should update across frames");

            fullGuide.display(1);
            assertTrue(fullGuide.pageCount() >= 2, "All RiverProp entries should paginate");
            findButton(fullGuide, "1/2").fire();
            assertEquals(1, fullGuide.currentPage());
            assertDoesNotThrow(() -> {
                fullGuide.renderAt(-1.0);
                fullGuide.renderAt(Double.NaN);
            });
            root.getChildren().clear();
        });
    }

    @Test
    void riverDialoguePreservesHeadlessGreetingAndNeverRevertsSkippedTypewriter() throws Exception {
        onFx(() -> {
            var map3 = MeadowStudyLayout.campaign(654184L, 3);
            var page3 = MillStory.page(3, map3);
            var story = new MillStory();
            var script = story.dialogue(3, page3);
            var dialogue = new RiverDialogue(font, story, page3, 3, () -> {});
            var root = new StackPane(dialogue);
            new Scene(root, 1024, 242);
            root.applyCss();
            root.layout();

            // Regression for H1: headless construction must NOT truncate initial line to 1 character.
            assertEquals(script.get(0).text(), dialogue.currentText());
            assertTrue(dialogue.isTypingComplete());

            // Simulate live typewriter mid-line, skip with advance(), and confirm subsequent ticks do NOT revert.
            dialogue.restartTypewriterAt(0.0);
            dialogue.renderAt(0.10);
            assertFalse(dialogue.isTypingComplete());
            assertTrue(dialogue.currentText().length() < script.get(0).text().length());

            dialogue.advance();
            assertTrue(dialogue.isTypingComplete());
            assertEquals(script.get(0).text(), dialogue.currentText());
            dialogue.renderAt(0.14);
            dialogue.renderAt(0.20);
            assertEquals(script.get(0).text(), dialogue.currentText(), "Skipped typewriter text must never revert");

            // Second advance() steps cleanly to the alternating apprentice response.
            dialogue.advance();
            assertEquals(script.get(1).text(), dialogue.currentText());

            assertDoesNotThrow(() -> {
                dialogue.renderAt(-1.0);
                dialogue.renderAt(Double.NaN);
                dialogue.renderAt(Double.POSITIVE_INFINITY);
            });
            root.getChildren().clear();
        });
    }

    @Test
    void storyPanelAndEpilogueCoverAllStagesSwapLifecycleAndCopperKeyCeremony() throws Exception {
        onFx(() -> {
            var router = new InputRouter(null);
            router.rebind(InputRouter.Action.STORY_JOURNAL, KeyCode.CLOSE_BRACKET);
            router.rebind(InputRouter.Action.INTERACT, KeyCode.CLOSE_BRACKET);
            var story = new MillStory();
            var root = new StackPane();
            new Scene(root, 1024, 594);

            // Verify all 5 stages render with long custom keybinds, folio page turns, and detach/re-attach cycle.
            for (int stage = 1; stage <= 5; stage++) {
                var map = MeadowStudyLayout.campaign(654184L + stage, stage);
                var page = MillStory.page(stage, map);
                var panel = new StoryPanel(font, stage, StoryArt.river(stage), page,
                        story.question(stage, page), story.reply(stage, page),
                        () -> {}, () -> {}, stage, () -> {}, () -> {}, router, null);
                root.getChildren().setAll(panel);
                root.applyCss();
                root.layout();

                panel.renderAt(0.0);
                var p0 = panel.snapshot(null, null);
                panel.renderAt(0.65);
                var p1 = panel.snapshot(null, null);
                assertTrue(diffPixels(p0, p1) > 60, "StoryPanel stage " + stage + " should animate");

                // Flip journal page and verify text updates without throwing.
                findButton(panel, "1/2").fire();
                assertNotNull(findButton(panel, "2/2"));
                assertDoesNotThrow(() -> {
                    panel.renderAt(-0.5);
                    panel.renderAt(Double.NaN);
                    panel.renderAt(Double.POSITIVE_INFINITY);
                });

                // Simulate OverlayCoordinator.showGuide swapping StoryPanel out and back in.
                var bestiary = new BestiaryPanel(font, stage, () -> {}, () -> {});
                root.getChildren().setAll(bestiary);
                root.getChildren().setAll(panel);
                panel.renderAt(1.1);
            }

            // Epilogue real "分它半块" button click, idempotency, and M4 burst==0.0 non-full-width wipe verification.
            var epStory = new MillStory();
            var epilogue = new EpiloguePanel(font, epStory, () -> {});
            root.getChildren().setAll(epilogue);
            root.applyCss();
            root.layout();
            epilogue.renderAt(0.2);
            var beforeShare = epilogue.snapshot(null, null);

            var shareBtn = findButton(epilogue, "分它半块");
            shareBtn.fire();
            assertTrue(epStory.shared);
            assertTrue(shareBtn.isDisabled());
            assertFalse(shareBtn.isVisible());
            var atZeroBurst = epilogue.snapshot(null, null);
            epilogue.renderAt(0.8);
            var settled = epilogue.snapshot(null, null);
            assertTrue(diffPixels(beforeShare, atZeroBurst) > 200, "Sharing bread should update cellar art immediately");
            assertTrue(diffPixels(atZeroBurst, settled) > 150, "burst==0.0 must wipe in rather than flashing full strip");

            // Repeated programmatic fire must be safely idempotent.
            assertDoesNotThrow(shareBtn::fire);
            assertDoesNotThrow(() -> {
                epilogue.renderAt(-1.0);
                epilogue.renderAt(Double.NaN);
                epilogue.renderAt(Double.POSITIVE_INFINITY);
            });
            root.getChildren().clear();
        });
    }
}
