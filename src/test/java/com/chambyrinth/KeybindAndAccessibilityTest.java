package com.chambyrinth;

import com.chambyrinth.map.ExplorationState;
import com.chambyrinth.map.MapGenerator;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.geometry.Point2D;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Slider;
import javafx.scene.text.Font;
import javafx.scene.control.Labeled;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.prefs.Preferences;

import static com.chambyrinth.InputRouter.Action.*;
import static org.junit.jupiter.api.Assertions.*;

class KeybindAndAccessibilityTest {
    private final Preferences prefs = Preferences.userRoot().node("com/chambyrinth/test/"+UUID.randomUUID());

    @BeforeAll static void init() {
        try { Platform.startup(()->{}); } catch (IllegalStateException alreadyRunning) { }
    }

    @AfterEach void cleanup() throws Exception { prefs.removeNode(); }

    private static void onFx(Runnable checks) throws Exception {
        var task = new FutureTask<Void>(checks,null);
        Platform.runLater(task);
        task.get(15,TimeUnit.SECONDS);
    }

    private static void press(Button target,KeyCode key) {
        Event.fireEvent(target,new KeyEvent(KeyEvent.KEY_PRESSED,"","",key,false,false,false,false));
    }

    private static String pixelFont() {
        var font = Font.loadFont(KeybindAndAccessibilityTest.class.getResourceAsStream(
                "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf"),12);
        assertNotNull(font);
        return font.getName();
    }

    private static void assertFits(StackPane root) {
        root.applyCss();
        root.layout();
        for (var node : root.lookupAll("*")) {
            assertFalse(node instanceof ScrollPane);
            if (node instanceof Labeled label && node.isVisible())
                assertFalse(label.isTextTruncated(),label::getText);
        }
    }

    private static Slider slider(String title) {
        var slider = new Slider(0,1,.5);
        slider.setAccessibleText(title);
        return slider;
    }

    @Test void settingsFitAndOnlyPreviouslyOpenedBriefingsCanBeSkipped() throws Exception {
        onFx(()->{
            var font = pixelFont();
            var store = new SettingsStore(prefs);
            var briefing = new CheckBox("关卡手记仅首次自动弹出");
            briefing.setOnAction(e->store.setBriefingFirstTimeOnly(briefing.isSelected()));
            var audio = java.util.stream.Stream.of("总音量","动作音效","界面音效","背景音乐")
                    .map(KeybindAndAccessibilityTest::slider).toList();
            var visuals = java.util.Arrays.stream(VisualOptions.Channel.values()).map(c->slider(c.label)).toList();
            var back = new PauseButton("返回",font,PauseButton.Tier.PRIMARY,158,42,PauseButton.Decoration.ESC,null,()->{});
            var keys = new PauseButton("键位设置",font,PauseButton.Tier.BRASS,154,42,PauseButton.Decoration.NONE,null,()->{});
            back.setFont(Font.font(font,14));
            keys.setFont(Font.font(font,14));
            var panel = new SettingsPanel(font,audio,visuals,new CheckBox("无边框全屏"),back,briefing,keys);
            var root = new StackPane(panel);
            new Scene(root,1280,720);
            GameUi.theme(root);
            assertFits(root);
            store.markBriefingSeen(1);
            assertFalse(store.skipAutoBriefing(1));
            briefing.fire();
            assertTrue(store.skipAutoBriefing(1));
            assertFalse(store.skipAutoBriefing(2));
            store.markBriefingSeen(2);
            assertTrue(new SettingsStore(prefs).skipAutoBriefing(2));
            briefing.fire();
            assertFalse(store.skipAutoBriefing(2));
        });
    }

    @Test void consumedCaptureDoesNotActivateOrNavigateTheFocusedButton() throws Exception {
        onFx(()->{
            var keys = new InputRouter(null,false);
            var capture = new AtomicBoolean();
            var closed = new AtomicBoolean();
            var sounds = new AtomicInteger();
            var panel = new KeybindPanel(pixelFont(),keys,new SettingsStore(prefs),capture::set,()->{},()->closed.set(true));
            var root = new StackPane(panel);
            var scene = new Scene(root,1280,720);
            root.addEventFilter(KeyEvent.KEY_PRESSED,panel::capture);
            GameUi.navigation(root);
            assertFits(root);
            var dash = (Button)panel.lookup("#keybind-DASH");
            dash.requestFocus();
            GameSound.observeForTest(cue->{
                if (cue == GameSound.MENU) sounds.incrementAndGet();
                GameSound.resetCooldownsForTest();
            });
            try {
                for (var key : new KeyCode[]{KeyCode.ENTER,KeyCode.TAB,KeyCode.UP,KeyCode.DOWN}) {
                    dash.fire();
                    assertTrue(capture.get());
                    int before = sounds.get();
                    press(dash,key);
                    assertEquals(key,keys.keyOf(DASH));
                    assertFalse(capture.get());
                    assertFalse(closed.get());
                    assertSame(dash,scene.getFocusOwner());
                    assertEquals(before+1,sounds.get());
                    assertFits(root);
                }
            } finally {
                GameSound.observeForTest(null);
                GameSound.resetCooldownsForTest();
            }
        });
    }

    @Test void capturesSwapCancelRejectAndResetWithoutScrolling() throws Exception {
        onFx(()->{
            var router = new InputRouter(null,false);
            var store = new SettingsStore(prefs);
            var capture = new AtomicBoolean();
            var closed = new AtomicBoolean();
            var refreshed = new AtomicInteger();
            var sounds = new AtomicInteger();
            GameSound.resetCooldownsForTest();
            GameSound.observeForTest(cue->{ sounds.incrementAndGet(); GameSound.resetCooldownsForTest(); });
            try {
                var panel = new KeybindPanel(pixelFont(),router,store,capture::set,refreshed::incrementAndGet,()->closed.set(true));
                var root = new StackPane(panel);
                new Scene(root,1280,720);
                GameUi.theme(root);
                assertFits(root);
                assertEquals(0,sounds.get());
                assertFalse(panel.lookupAll("*").stream().anyMatch(ScrollPane.class::isInstance));
                assertEquals(17,panel.lookupAll(".button").size());
                for (var action : InputRouter.Action.values()) if (action.rebindable)
                    assertEquals(router.keyLabel(action),((Button)panel.lookup("#keybind-"+action.name())).getText());
                var dash = (Button)panel.lookup("#keybind-DASH");
                dash.fire();
                assertTrue(capture.get());
                assertTrue(dash.getText().contains("Esc"));
                assertFits(root);
                press(dash,KeyCode.ESCAPE);
                assertFalse(capture.get());
                assertFalse(closed.get());
                dash.fire();
                for (var key : new KeyCode[]{KeyCode.SHIFT,KeyCode.CONTROL,KeyCode.ALT,KeyCode.F3,KeyCode.F11,KeyCode.Z,KeyCode.CAPS,KeyCode.META}) {
                    press(dash,key);
                    assertTrue(capture.get());
                    assertEquals("空格",router.keyLabel(DASH));
                    assertTrue(panel.lookupAll(".label").stream().anyMatch(n->"该按键不可绑定".equals(((Labeled)n).getText())));
                }
                int before = sounds.get();
                press(dash,KeyCode.Q);
                assertEquals(before+1,sounds.get());
                assertEquals("Q",dash.getText());
                assertEquals("空格",((Button)panel.lookup("#keybind-SWITCH_WEAPON")).getText());
                assertEquals(KeyCode.Q,store.keyBindings().get(DASH));
                panel.lookupAll(".button").stream().map(Button.class::cast)
                        .filter(b->b.getText().equals("恢复默认键位")).findFirst().orElseThrow().fire();
                assertEquals("空格",dash.getText());
                assertTrue(store.keyBindings().isEmpty());
                assertEquals(2,refreshed.get());
            } finally {
                GameSound.observeForTest(null);
                GameSound.resetCooldownsForTest();
            }
        });
    }

    @Test void wideSwitchHintsFitTheChestRewardRow() throws Exception {
        onFx(()->{
            var keys = new InputRouter(null,false);
            var guns = new WeaponState();
            guns.unlock(WeaponState.Profile.SMG);
            var run = new RunEconomy(42,new PlayerVitals(guns),guns,n->{});
            var chest = new RunEconomy.Chest(RunEconomy.ChestKind.NORMAL);
            chest.opened = chest.weaponTaken = true;
            chest.weapon = WeaponState.Profile.SMG;
            var root = new StackPane();
            new Scene(root,1280,720);
            GameUi.theme(root);
            var font = pixelFont();
            for (var key : new KeyCode[]{KeyCode.ENTER,KeyCode.BACK_SPACE,KeyCode.NUMPAD0,KeyCode.PAGE_UP}) {
                assertTrue(keys.rebind(SWITCH_WEAPON,key));
                root.getChildren().setAll(EconomyPanel.chest(run,chest,()->{},()->{},font,keys));
                assertFits(root);
                var text = keys.bracketKey(SWITCH_WEAPON)+" 切换武器";
                assertTrue(root.lookupAll(".label").stream().anyMatch(n->text.equals(((Labeled)n).getText())));
            }
        });
    }

    @Test void liveHudAndMapCacheReflectRebinding() throws Exception {
        onFx(()->{
            var keys = new InputRouter(null,false);
            var hud = new CombatLoadoutHud("System",new PixelArt(),keys);
            var weapons = new WeaponState();
            weapons.unlock(WeaponState.Profile.SHOTGUN);
            weapons.slot.fillForPractice();
            var vitals = new PlayerVitals(weapons);
            var economy = new RunEconomy(42,vitals,weapons,n->{});
            economy.putInBelt(RunEconomy.Potion.ENERGY_SMALL);
            keys.rebind(DASH,KeyCode.G);
            keys.rebind(SWITCH_WEAPON,KeyCode.X);
            keys.rebind(BATTLE_SLOT,KeyCode.B);
            keys.rebind(DRINK_POTION,KeyCode.H);
            hud.update(0,weapons,new ReflectShield(weapons),new DashState(),economy,vitals,false,false,new VisualOptions(prefs),true);
            for (String hint : new String[]{"G 冲刺","X 换枪","[B] 摇转机","H 小瓶"})
                assertTrue(hud.getAccessibleText().contains(hint),hud.getAccessibleText());
            var prompt = new SwitchPrompt("System");
            weapons.combos.parry(weapons.nextUnlockedWeapon(),this,false);
            prompt.update(weapons,keys.keyLabel(SWITCH_WEAPON));
            assertTrue(prompt.getAccessibleText().startsWith("[X]"));
            var map = new MapGenerator().generate(654184L);
            var exploration = new ExplorationState(map);
            var nav = new CombatNavigationHud("System");
            nav.drawMap("1-1",map,exploration,map.entranceId(),true,false,false,0,0);
            assertTrue(nav.map().getAccessibleText().contains("[Tab] 地图"));
            keys.rebind(MAP,KeyCode.M);
            nav.drawMap("1-1",map,exploration,map.entranceId(),true,false,false,0,0,keys.keyLabel(MAP));
            assertTrue(nav.map().getAccessibleText().contains("[M] 地图"));
            nav.drawMap("1-1",map,exploration,map.entranceId(),true,true,false,0,0,keys.keyLabel(MAP));
            assertTrue(nav.map().getAccessibleText().contains("[M] 收起"));
        });
    }

    private static String mask(Canvas canvas) {
        var pixels = canvas.snapshot(null,null).getPixelReader();
        var pattern = new StringBuilder();
        for (int y=0;y<32;y++) for (int x=0;x<32;x++)
            pattern.append(pixels.getColor(x,y).getBrightness()<.5 ? '#' : '.');
        assertTrue(pattern.indexOf("#") >= 0);
        return pattern.toString();
    }

    @Test void monochromeSilhouettesRemainDistinct() throws Exception {
        onFx(()->{
            var shapes = new HashSet<String>();
            for (int element=0;element<3;element++) {
                var canvas = new Canvas(32,32);
                SlimeBattle.drawElementMotif(canvas.getGraphicsContext2D(),element,16,16,14,Color.BLACK);
                assertTrue(shapes.add(mask(canvas)));
            }
            shapes.clear();
            for (var theme : WeaponMod.Theme.values()) {
                var canvas = new Canvas(32,32);
                ModArt.drawThemeMotif(canvas.getGraphicsContext2D(),theme,16,16,7,Color.BLACK);
                assertTrue(shapes.add(mask(canvas)),theme.name());
            }
            assertEquals(6,shapes.size());
        });
    }

    @Test void keybindPanelUsesCrispPixelCaptureFrameAndSupportsTwoColumnArrowNavigation() throws Exception {
        onFx(() -> {
            var router = new InputRouter(null, false);
            var store = new SettingsStore(prefs);
            var capture = new AtomicBoolean();
            var panel = new KeybindPanel(pixelFont(), router, store, capture::set, () -> {}, () -> {});
            var root = new StackPane(panel);
            var scene = new Scene(root, 1280, 720);
            GameUi.theme(root);
            assertFits(root);

            var dash = (Button) panel.lookup("#keybind-DASH");
            var moveW = (Button) panel.lookup("#keybind-MOVE_W");
            var captureFrame = panel.lookup("#keybind-capture-frame");
            assertNotNull(captureFrame);
            assertFalse(captureFrame.isVisible());

            dash.requestFocus();
            press(dash, KeyCode.RIGHT);
            assertSame(moveW, scene.getFocusOwner());
            press(moveW, KeyCode.LEFT);
            assertSame(dash, scene.getFocusOwner());

            dash.fire();
            assertTrue(capture.get());
            assertNull(dash.getEffect());
            assertTrue(captureFrame.isVisible());
            assertEquals(dash.getLayoutX() - 4, captureFrame.getLayoutX(), .01);
            assertEquals(dash.getLayoutY() - 4, captureFrame.getLayoutY(), .01);

            // While capturing, LEFT is bound to the action instead of navigating columns.
            press(dash, KeyCode.LEFT);
            assertFalse(capture.get());
            assertFalse(captureFrame.isVisible());
            assertEquals(KeyCode.LEFT, router.keyOf(DASH));
            assertSame(dash, scene.getFocusOwner());
            assertFits(root);
        });
    }
}
