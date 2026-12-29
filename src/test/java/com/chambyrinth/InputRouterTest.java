package com.chambyrinth;

import com.almasb.fxgl.input.Input;
import com.almasb.fxgl.input.UserAction;
import javafx.scene.input.KeyCode;
import org.junit.jupiter.api.Test;

import static com.chambyrinth.InputRouter.Action.*;
import static javafx.scene.input.KeyCode.*;
import static org.junit.jupiter.api.Assertions.*;

class InputRouterTest {
    @Test void keycapsFollowTheLiveMapping() {
        var router = new InputRouter(null,false);
        assertEquals("[空格]",router.bracketKey(DASH));
        assertEquals("Tab",router.keyLabel(MAP));
        assertEquals("Esc",router.keyLabel(InputRouter.Action.PAUSE));
        assertEquals("1234",router.keyLabel(WEAPON_1)+router.keyLabel(WEAPON_2)
                +router.keyLabel(WEAPON_3)+router.keyLabel(WEAPON_4));
        assertEquals("↑↓←→",InputRouter.label(UP)+InputRouter.label(DOWN)+InputRouter.label(LEFT)+InputRouter.label(RIGHT));
        assertTrue(router.rebind(DASH,E));
        assertEquals("[E]",router.bracketKey(DASH));
        assertEquals("按空格交互",router.interactHint());
        assertTrue(router.rebind(INTERACT,TAB));
        assertEquals("按 Tab 开船，按 空格 看地图",router.storyKeys("按 E 开船，按 Tab 看地图"));
    }

    @Test void defaultsAndHeadlessSwap() {
        var router = new InputRouter(null);
        assertEquals(W, router.keyOf(MOVE_W));
        assertEquals(SPACE, router.keyOf(DASH));
        assertEquals(DIGIT4, router.keyOf(WEAPON_4));
        assertTrue(router.rebind(DASH, G));
        assertTrue(router.rebind(MOVE_W, G));
        assertEquals(W, router.keyOf(DASH));
        assertEquals(G, router.keyOf(MOVE_W));
        router.resetDefaults();
        for (var action : InputRouter.Action.values()) assertEquals(action.defaultKey, router.keyOf(action));
    }

    @Test void systemKeysAndModifiersCannotDisplaceAnExistingBinding() {
        var router = new InputRouter(null,false);
        assertTrue(router.rebind(DASH,G));
        for (var key : KeyCode.values()) {
            if (key.isModifierKey()) assertFalse(router.rebind(DASH,key),key.name());
        }
        for (var key : new KeyCode[]{WINDOWS,META,ALT_GRAPH,CAPS,NUM_LOCK,SCROLL_LOCK,
                PRINTSCREEN,KeyCode.PAUSE,CONTEXT_MENU}) {
            assertFalse(router.rebind(DASH,key),key.name());
        }
        assertEquals(G,router.keyOf(DASH));
    }

    @Test void fixedAndIllegalKeysAreRejected() {
        var router = new InputRouter(null);
        for (KeyCode key : new KeyCode[]{CONTROL, SHIFT, ALT, ESCAPE, F11, F3, Z, UNDEFINED, F21, F22, F23, F24})
            assertFalse(router.rebind(DASH, key));
        assertFalse(router.rebind(InputRouter.Action.PAUSE, G));
        assertFalse(router.rebind(FIRE, G));
        assertFalse(router.rebind(null, G));
        assertEquals(SPACE, router.keyOf(DASH));
    }

    @Test void fxglSwapSkipsOccupiedParkingKeyAndResets() {
        var router = new ChambyrinthApp().router;
        var input = new Input();
        input.addAction(new UserAction("reserved") {}, F24);
        router.initInput(input);
        assertFalse(router.rebind(MOVE_W, F24));
        assertTrue(router.rebind(MOVE_W, S));
        assertEquals("S", input.getTriggerName("Move north"));
        assertEquals("W", input.getTriggerName("Move south"));
        router.resetDefaults();
        assertEquals("W", input.getTriggerName("Move north"));
        assertEquals("S", input.getTriggerName("Move south"));
    }

    @Test void studyShortcutsAreReservedEvenBeforeInputRegistration() {
        var router = new InputRouter(null, true);
        for (KeyCode key : new KeyCode[]{R, DIGIT3, DIGIT4, DIGIT5, DIGIT6, DIGIT7, DIGIT8, DIGIT9,
                F1, F2, F4, F6, F7, F8, F9, F10, F12})
            assertFalse(router.rebind(MOVE_W, key), key.name());
        assertFalse(router.rebind(BATTLE_SLOT, G));
        assertEquals(W, router.keyOf(MOVE_W));
        assertTrue(new InputRouter(null, false).rebind(MOVE_W, F1));
    }

    @Test void activeMovementClearsOnResetAndRebinding() {
        var router = new ChambyrinthApp().router;
        var input = new Input();
        router.initInput(input);
        input.mockKeyPress(W);
        input.mockKeyPress(D);
        assertEquals(1, router.inputX());
        assertEquals(-1, router.inputY());
        router.clearMovement();
        assertEquals(0, router.inputX());
        assertEquals(0, router.inputY());
        input.mockKeyRelease(W);
        input.mockKeyRelease(D);
        input.mockKeyPress(A);
        assertTrue(router.moving());
        assertTrue(router.rebind(MOVE_A, G));
        assertFalse(router.moving());
        input.mockKeyPress(S);
        assertTrue(router.moving());
        assertTrue(router.rebind(MOVE_S, W));
        assertFalse(router.moving());
        router.resetDefaults();
        assertEquals("A", input.getTriggerName("Move west"));
        assertEquals("S", input.getTriggerName("Move south"));
        assertEquals("W", input.getTriggerName("Move north"));
    }
}
