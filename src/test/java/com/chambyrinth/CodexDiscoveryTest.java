package com.chambyrinth;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.text.Font;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class CodexDiscoveryTest {
    private static String font;

    @BeforeAll static void startFx() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) { }
        try (var stream = CodexDiscoveryTest.class.getResourceAsStream(
                "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf")) {
            font = Font.loadFont(stream, 12).getName();
        }
    }

    private static void onFx(Runnable checks) throws Exception {
        var task = new FutureTask<Void>(() -> { checks.run(); return null; });
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test void stageCodexIncludesWeaponGuideAndKingdomRushDiscoveryAlerts() throws Exception {
        onFx(() -> {
            var weapons = new WeaponState();
            weapons.unlock(WeaponState.Profile.SHOTGUN);
            var page = MillStory.page(1, null);
            var opened = new AtomicInteger();
            var panel = new StoryPanel(font, 1, new WritableImage(32, 32), page, "?", "!",
                    () -> {}, () -> {}, 0, opened::incrementAndGet, () -> {}, () -> {}, new InputRouter(null), null);
            new Scene(new Pane(panel), 1280, 720);
            assertEquals("运粮河图鉴   1-1", panel.heading.getText());
            for (String btn : java.util.List.of("枪械图鉴", "怪物图鉴", "道具图鉴")) {
                assertTrue(panel.lookupAll("#pause-action").stream().map(PauseButton.class::cast)
                        .anyMatch(b -> btn.equals(b.getText())), "Missing codex button: " + btn);
            }
            panel.lookupAll("#pause-action").stream().map(PauseButton.class::cast)
                    .filter(b -> "枪械图鉴".equals(b.getText())).findFirst().orElseThrow().fire();
            assertEquals(1, opened.get());

            var wGuide = new WeaponGuidePanel(font, 1, weapons, () -> {}, () -> {});
            new Scene(new Pane(wGuide), 1280, 720);
            assertEquals("枪械图鉴   1-1", wGuide.heading.getText());

            var openedCards = new java.util.ArrayList<DiscoveryAlertHud.Card>();
            var alert = new DiscoveryAlertHud(font, 1280, 720, openedCards::add);
            new Scene(new Pane(alert), 1280, 720);
            assertTrue(alert.getLayoutY() >= 16 + CombatNavigationHud.MAP_HEIGHT + 10,
                    "Discovery badge dock must sit cleanly below top-right minimap");
            alert.enqueueEnemy(EnemyKind.RED_BUD);
            alert.enqueueWeapon(WeaponState.Profile.SHOTGUN);
            alert.enqueueProp(RiverProp.MUSHROOM);
            alert.update(0.3, true);
            assertTrue(alert.isVisible());
            assertEquals(3, alert.unreadCount());
            assertTrue(alert.openBadge(0));
            assertEquals(1, openedCards.size());
            assertEquals("红芽", openedCards.getFirst().name());
            assertEquals(2, alert.unreadCount());
            var next = alert.pollNext();
            assertNotNull(next);
            assertEquals("霰弹枪", next.name());
            assertEquals(1, alert.unreadCount());
            var detail = DiscoveryAlertHud.detailPanel(next, font, alert.unreadCount(), () -> {}, () -> {},
                    (t, c) -> new PauseButton(t, font, c ? PauseButton.Tier.PRIMARY : PauseButton.Tier.BRASS, 210, 44,
                            c ? PauseButton.Decoration.ESC : PauseButton.Decoration.NONE, null, () -> {}));
            detail.finish();
            assertNotNull(detail.lookup("#discovery-detail-portrait"));
            assertNotNull(detail.lookup("#discovery-detail-stats"));
        });
    }

    @Test void stageCodexHidesUnseenEntriesBehindSilhouettesAndPersistsUnlocks() throws Exception {
        onFx(() -> {
            var profile = new PlayerProfile();
            profile.weapons.add(WeaponState.Profile.SHOTGUN);
            profile.enemies.add(EnemyKind.SCOUT.name());
            profile.enemies.add(GrassEnemy.EliteType.ARMORED_GOBLIN.name());
            profile.props.add(RiverProp.FLOUR);

            String json = SaveCodec.encode(profile.save());
            assertTrue(json.contains("\"props\""), "Saved profile.json must persist unlocked props");
            var reloaded = new PlayerProfile(SaveCodec.decode(json, PlayerProfile.State.class));
            assertTrue(reloaded.weapons.contains(WeaponState.Profile.SHOTGUN));
            assertTrue(reloaded.enemies.contains(EnemyKind.SCOUT.name()));
            assertTrue(reloaded.props.contains(RiverProp.FLOUR));

            String legacy = json.replace(",\"props\":[\"FLOUR\"]", "");
            var fromLegacy = new PlayerProfile(SaveCodec.decode(legacy, PlayerProfile.State.class));
            assertTrue(fromLegacy.props.isEmpty(), "Legacy profile without props must decode cleanly");

            var weapons = new WeaponState();
            var wGuide = new WeaponGuidePanel(font, 1, weapons, reloaded, () -> {}, () -> {});
            wGuide.display(1);
            new Scene(new Pane(wGuide), 1280, 720);
            var wTexts = wGuide.lookupAll(".label").stream().map(javafx.scene.control.Label.class::cast)
                    .map(javafx.scene.control.Label::getText).toList();
            assertTrue(wTexts.contains("手枪") && wTexts.contains("霰弹枪"));
            assertFalse(wTexts.contains("冲锋枪") || wTexts.contains("狙击枪"));
            assertEquals(2, wTexts.stream().filter("？？？"::equals).count());

            var bGuide = new BestiaryPanel(font, 1, reloaded, () -> {}, () -> {});
            new Scene(new Pane(bGuide), 1280, 720);
            var bTexts = bGuide.lookupAll(".label").stream().map(javafx.scene.control.Label.class::cast)
                    .map(javafx.scene.control.Label::getText).toList();
            assertTrue(bTexts.contains("绿皮斥候"));
            assertTrue(bTexts.contains("？？？"));

            var props = new RiverProp.Guide(java.util.List.of(RiverProp.FLOUR, RiverProp.MUSHROOM),
                    java.util.List.of(RiverProp.FLOUR, RiverProp.MUSHROOM, RiverProp.FIRE));
            var pGuide = new PropGuidePanel(font, 1, props, MeadowStudyLayout.FLOUR_YARD, reloaded, () -> {}, () -> {}, new InputRouter(null));
            new Scene(new Pane(pGuide), 1280, 720);
            var pTexts = pGuide.lookupAll(".label").stream().map(javafx.scene.control.Label.class::cast)
                    .map(javafx.scene.control.Label::getText).toList();
            assertTrue(pTexts.contains("面粉袋"));
            assertTrue(pTexts.contains("？？？"));
            var tabTexts = pGuide.lookupAll(".button").stream().map(Button.class::cast).map(Button::getText).toList();
            assertTrue(tabTexts.contains("全部道具"), "PropGuidePanel must expose 全部道具 tab: " + tabTexts);
            assertFalse(tabTexts.contains("本关全部"), "PropGuidePanel must not show 本关全部 tab");
        });
    }

    @Test void bossCardsFollowTheSwappedStagesAndUnlockIndependently() throws Exception {
        onFx(() -> {
            var profile = new PlayerProfile();
            profile.enemies.addAll(java.util.List.of("MILL_PUPPET", "SLIME_HEART"));
            var trial = bossTabLabels(3, profile);
            assertFalse(trial.contains(MillBattle.NAME) || trial.contains(SlimeIntroduction.NAME));
            assertFalse(trial.contains(DealerBattle.NAME));

            profile.enemies.add(ChambyrinthApp.bossKey(3));
            assertTrue(bossTabLabels(3, profile).contains(DealerBattle.NAME));

            profile.enemies.clear();
            profile.enemies.add(ChambyrinthApp.bossKey(4));
            assertTrue(bossTabLabels(4, profile).contains(MillBattle.NAME));
            assertFalse(bossTabLabels(5, profile).contains(SlimeIntroduction.NAME));
            profile.enemies.add(ChambyrinthApp.bossKey(5));
            assertTrue(bossTabLabels(5, profile).contains(SlimeIntroduction.NAME));
        });
    }

    private static java.util.List<String> bossTabLabels(int stage, PlayerProfile profile) {
        var guide = new BestiaryPanel(font, stage, profile, () -> {}, () -> {});
        new Scene(new Pane(guide), 1280, 720);
        return guide.lookupAll(".label").stream().map(javafx.scene.control.Label.class::cast)
                .map(javafx.scene.control.Label::getText).toList();
    }

    @Test void perRunCodexRefreshesForNewGame() {
        var session = new RunSession(null);
        session.resetRunCodex(WeaponState.Profile.PISTOL);
        assertTrue(session.runWeapons.contains(WeaponState.Profile.PISTOL));
        assertFalse(session.runWeapons.contains(WeaponState.Profile.SMG));
        assertTrue(session.runWeapons.add(WeaponState.Profile.SMG), "SMG must trigger new codex alert on first unlock in a run");
        assertFalse(session.runWeapons.add(WeaponState.Profile.SMG), "Duplicate SMG in same run should not repeat alert");
        session.resetRunCodex(WeaponState.Profile.PISTOL);
        assertTrue(session.runWeapons.add(WeaponState.Profile.SMG), "Fresh game must refresh SMG codex unlock and alert");
    }
}
