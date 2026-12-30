package com.chambyrinth;

import com.almasb.fxgl.input.Input;
import com.almasb.fxgl.input.UserAction;
import javafx.geometry.Point2D;
import javafx.scene.input.KeyCode;

import java.util.EnumMap;
import java.util.List;
import java.util.Set;

import static com.almasb.fxgl.dsl.FXGL.*;

final class InputRouter {
    enum Action {
        MOVE_W(KeyCode.W), MOVE_S(KeyCode.S), MOVE_A(KeyCode.A), MOVE_D(KeyCode.D),
        DASH(KeyCode.SPACE), INTERACT(KeyCode.E), SWITCH_WEAPON(KeyCode.Q),
        DRINK_POTION(KeyCode.F), BATTLE_SLOT(KeyCode.R), STORY_JOURNAL(KeyCode.J), MAP(KeyCode.TAB),
        WEAPON_1(KeyCode.DIGIT1), WEAPON_2(KeyCode.DIGIT2), WEAPON_3(KeyCode.DIGIT3), WEAPON_4(KeyCode.DIGIT4),
        FIRE(null, false), SECONDARY(null, false), PAUSE(KeyCode.ESCAPE, false),
        FULLSCREEN(KeyCode.F11, false), TOGGLE_FPS(KeyCode.F3, false), DEV_COMPLETE_ROOM(KeyCode.Z, false);

        final KeyCode defaultKey;
        final boolean rebindable;

        Action(KeyCode key) { this(key, true); }
        Action(KeyCode key, boolean rebindable) {
            defaultKey = key;
            this.rebindable = rebindable;
        }
    }

    // Keep parking keys free for FXGL swaps, including swaps during resetDefaults().
    private static final List<KeyCode> SPARES = List.of(KeyCode.F24, KeyCode.F23, KeyCode.F22, KeyCode.F21);
    private static final Set<KeyCode> SYSTEM_KEYS = Set.of(KeyCode.WINDOWS, KeyCode.META, KeyCode.ALT_GRAPH,
            KeyCode.CAPS, KeyCode.NUM_LOCK, KeyCode.SCROLL_LOCK, KeyCode.PRINTSCREEN, KeyCode.PAUSE, KeyCode.CONTEXT_MENU);
    private static final Set<KeyCode> STUDY_KEYS = Set.of(
            KeyCode.R, KeyCode.DIGIT3, KeyCode.DIGIT4, KeyCode.DIGIT5, KeyCode.DIGIT6,
            KeyCode.DIGIT7, KeyCode.DIGIT8, KeyCode.DIGIT9, KeyCode.F1, KeyCode.F2,
            KeyCode.F4, KeyCode.F6, KeyCode.F7, KeyCode.F8, KeyCode.F9, KeyCode.F10, KeyCode.F12);
    private final boolean roomStudy;
    private Input input;
    private final EnumMap<Action, KeyCode> keys = new EnumMap<>(Action.class);
    private final EnumMap<Action, UserAction> actions = new EnumMap<>(Action.class);

    KeyCode keyOf(Action action) { return keys.getOrDefault(action, action.defaultKey); }

    void load(SettingsStore store) {
        resetDefaults();
        store.keyBindings().forEach(this::rebind);
    }

    static String label(KeyCode key) {
        return switch (key) {
            case SPACE -> "空格";
            case TAB -> "Tab";
            case DIGIT1 -> "1";
            case DIGIT2 -> "2";
            case DIGIT3 -> "3";
            case DIGIT4 -> "4";
            case UP -> "↑";
            case DOWN -> "↓";
            case LEFT -> "←";
            case RIGHT -> "→";
            case ESCAPE -> "Esc";
            default -> key.getName();
        };
    }

    String keyLabel(Action action) { return label(keyOf(action)); }
    String bracketKey(Action action) { return "[" + keyLabel(action) + "]"; }
    String interactHint() { return "按"+keyLabel(Action.INTERACT)+"交互"; }

    String movementKeys(String separator) {
        return String.join(separator,keyLabel(Action.MOVE_W),keyLabel(Action.MOVE_A),
                keyLabel(Action.MOVE_S),keyLabel(Action.MOVE_D));
    }

    String movementHint() {
        return movementKeys("").equals("WASD") ? "WASD" : "["+movementKeys("][")+"]";
    }

    // Narrative templates use the original key names. Substitute once so swaps cannot cascade.
    private static final java.util.regex.Pattern STORY_KEY = java.util.regex.Pattern.compile("按 (E|Tab) ");
    String storyKeys(String text) {
        return STORY_KEY.matcher(text).replaceAll(m -> java.util.regex.Matcher.quoteReplacement(
                "按 "+keyLabel(m.group(1).equals("E") ? Action.INTERACT : Action.MAP)+" "));
    }

    private void register(UserAction binding, Action action) {
        input.addAction(binding, keyOf(action));
        actions.put(action, binding);
    }

    private boolean editable(Action action) {
        return action.rebindable && !(roomStudy &&
                (action == Action.BATTLE_SLOT || action == Action.WEAPON_3 || action == Action.WEAPON_4));
    }

    boolean rebind(Action action, KeyCode key) {
        if (action == null) return false;
        if (!editable(action) || key == null || key == KeyCode.UNDEFINED || key.isModifierKey()
                || SYSTEM_KEYS.contains(key) || Input.isIllegal(key)) return false;
        if (SPARES.contains(key) || (roomStudy && STUDY_KEYS.contains(key))) return false;
        KeyCode old = keyOf(action);
        if (key == old) {
            clearMovement();
            return true;
        }
        for (Action other : Action.values()) {
            if (keyOf(other) != key) continue;
            if (!editable(other) || (input != null && !swap(action, other, old, key))) return false;
            keys.put(other, old);
            keys.put(action, key);
            clearMovement();
            return true;
        }
        if (input != null && !input.rebind(actions.get(action), key)) return false;
        keys.put(action, key);
        clearMovement();
        return true;
    }

    // FXGL rejects occupied triggers. Park one action before moving the other.
    private boolean swap(Action action, Action other, KeyCode old, KeyCode key) {
        UserAction first = actions.get(action), second = actions.get(other);
        for (KeyCode spare : SPARES) {
            if (spare == KeyCode.UNDEFINED || Input.isIllegal(spare) || !input.rebind(first, spare)) continue;
            if (input.rebind(second, old)) {
                if (input.rebind(first, key)) return true;
                input.rebind(second, key);
            }
            input.rebind(first, old);
            return false;
        }
        return false;
    }

    void resetDefaults() {
        for (Action action : Action.values()) {
            if (editable(action)) rebind(action, action.defaultKey);
        }
    }

    private final ChambyrinthApp app;

    InputRouter(ChambyrinthApp app) { this(app, ChambyrinthApp.ROOM_STUDY); }

    InputRouter(ChambyrinthApp app, boolean roomStudy) {
        this.app = app;
        this.roomStudy = roomStudy;
    }

    private boolean moveNorth;
    private boolean moveSouth;
    private boolean moveWest;
    private boolean moveEast;

    void clearMovement() { moveNorth = moveSouth = moveWest = moveEast = false; }

    boolean moving() { return moveWest || moveEast || moveNorth || moveSouth; }

    void initInput(Input input) {
        this.input = input;
        bindMovement("Move north", Action.MOVE_W, () -> moveNorth = true, () -> moveNorth = false);
        bindMovement("Move south", Action.MOVE_S, () -> moveSouth = true, () -> moveSouth = false);
        bindMovement("Move west", Action.MOVE_A, () -> moveWest = true, () -> moveWest = false,
                () -> app.iceFreeze.pressHorizontal(-1));
        bindMovement("Move east", Action.MOVE_D, () -> moveEast = true, () -> moveEast = false,
                () -> app.iceFreeze.pressHorizontal(1));
        register(new UserAction("冲刺") {
            @Override protected void onActionBegin() { app.startDash(); }
        }, Action.DASH);
        input.addAction(new UserAction("开火") {
            @Override protected void onActionBegin() {
                if (combatInputEnabled() && app.player != null
                        && (app.discoveryHud == null || !app.discoveryHud.isHoveringBadge())
                        && (app.training==null || app.training.step!=WorkshopTraining.Step.RANGED)) {
                    app.triggerHeld = true;
                    app.pressTrigger();
                }
            }
            @Override protected void onActionEnd() { app.triggerHeld = false; app.weapons.combos.stopSpray(); }
        }, javafx.scene.input.MouseButton.PRIMARY);
        input.addAction(new UserAction("右键防御/开镜") {
            @Override protected void onActionBegin() {
                if (!combatInputEnabled() || app.player == null) return;
                app.secondaryScope = app.weapons.equipped() == WeaponState.Profile.SNIPER;
                if (app.secondaryScope) {
                    if (!app.vineBinding.active() && !app.scoped) {
                        app.scoped = true;
                        GameSound.SNIPER_SCOPE.play();
                    }
                    app.updateDepthOfField();
                    return;
                }
                if(!app.vineBinding.active()
                        && app.reflect.start(aimPoint().subtract(app.playerX,app.playerY-10),app.dash.active())) {
                    app.shots.cancelBurst();
                    app.weapons.combos.cancelAutomatic();
                    GameSound.SHIELD.play();
                    app.updateShieldView();
                    app.updateLoadoutHud(0);
                }
            }
            @Override protected void onActionEnd() {
                if (app.secondaryScope) {
                    app.scoped = false;
                    app.secondaryScope = false;
                    app.updateDepthOfField();
                    return;
                }
                app.reflect.release();
                app.updateShieldView();
                app.updateLoadoutHud(0);
            }
        }, javafx.scene.input.MouseButton.SECONDARY);
        bindWeapon("饮用药水",Action.DRINK_POTION,()->{
            var before=app.economy.carried();
            app.noticeText.setText(app.economy.drink());app.noticeTime=2;
            if (before!=null && app.economy.carried()==null) {
                GameSound.POTION.play();
            }
            if (app.training!=null && app.training.step==WorkshopTraining.Step.SUPPLY) {
                if (app.economy.carried()==null) {
                    app.training.potionDrunk();
                    app.showTrainingExit();
                } else app.training.potionStillFull();
            }
            app.updateCombatHud(0);
            app.saves.checkpoint();
        });
        bindWeapon("手枪", Action.WEAPON_1, () -> app.equip(WeaponState.Profile.PISTOL));
        bindWeapon("霰弹枪", Action.WEAPON_2, () -> app.equip(WeaponState.Profile.SHOTGUN));
        if (!roomStudy) bindWeapon("冲锋枪", Action.WEAPON_3, () -> app.equip(WeaponState.Profile.SMG));
        if (!roomStudy) bindWeapon("狙击枪", Action.WEAPON_4, () -> app.equip(WeaponState.Profile.SNIPER));
        bindWeapon("切换武器", Action.SWITCH_WEAPON, () -> app.equip(app.weapons.nextUnlockedWeapon(), true));
        if (roomStudy) {
            bindStudyAction("重试当前样板", KeyCode.R, app.session::startNewGame);
            bindStudyAction("试玩旧哨口", KeyCode.F1, () -> app.stages.restartStudy(MeadowStudyLayout.SPIKE_GATE));
            bindStudyAction("试玩环刺庭", KeyCode.DIGIT3, () -> app.stages.restartStudy(MeadowStudyLayout.SPIKE_COURT));
            bindStudyAction("试玩折径廊", KeyCode.DIGIT4, () -> app.stages.restartStudy(MeadowStudyLayout.SPIKE_PASSAGE));
            bindStudyAction("试玩双闸径", KeyCode.DIGIT5, () -> app.stages.restartStudy(MeadowStudyLayout.TWIN_GATES));
            bindStudyAction("试玩窑墙豁口", KeyCode.DIGIT6, () -> app.stages.restartStudy(MeadowStudyLayout.BLAST_GAP));
            bindStudyAction("试玩五轴场", KeyCode.DIGIT7, () -> app.stages.restartStudy(MeadowStudyLayout.ROTOR_YARD));
            bindStudyAction("试玩十字垣庭", KeyCode.DIGIT8, () -> app.stages.restartStudy(MeadowStudyLayout.CROSS_WALL_COURT));
            bindStudyAction("试玩箱阵货场", KeyCode.DIGIT9, () -> app.stages.restartStudy(MeadowStudyLayout.CRATE_LANES));
            bindStudyAction("试玩林下菌圃", KeyCode.F2, () -> app.stages.restartStudy(MeadowStudyLayout.MUSHROOM_GARDEN));
            bindStudyAction("试玩窑前堆场", KeyCode.F4, () -> app.stages.restartStudy(MeadowStudyLayout.CHARCOAL_YARD));
            bindStudyAction("试玩运粮场", KeyCode.F6, () -> app.stages.restartStudy(MeadowStudyLayout.DEPOT));
            bindStudyAction("试玩晒粉场", KeyCode.F7, () -> app.stages.restartStudy(MeadowStudyLayout.FLOUR_YARD));
            bindStudyAction("试玩断垣庭", KeyCode.F8, () -> app.stages.restartStudy(MeadowStudyLayout.RUINS));
            bindStudyAction("试玩晒谷坪", KeyCode.F9, () -> app.stages.restartStudy(MeadowStudyLayout.THRESHING_YARD));
            bindStudyAction("试玩渠口草场", KeyCode.F10, () -> app.stages.restartStudy(MeadowStudyLayout.CHANNEL_MEADOW));
            bindStudyAction("试玩浅渠货场", KeyCode.F12, () -> app.stages.restartStudy(MeadowStudyLayout.SHUTTLE_YARD));
        } else bindPlayAction("摇绝境老虎机",Action.BATTLE_SLOT,app::startBattleSlot);
        bindWeapon("查看图鉴", Action.STORY_JOURNAL, () -> {
            app.overlays.showBriefing();
            if (app.mode == RunMode.INTERACTION) GameSound.MENU.play();
        });
        bindWeapon("开发者清房", Action.DEV_COMPLETE_ROOM, app::completeCurrentRoom);
        register(new UserAction("Interact") {
            @Override protected void onActionBegin() { app.tryInteract(); }
        }, Action.INTERACT);
        register(new UserAction("Toggle map") {
            @Override protected void onActionBegin() { if (app.mode == RunMode.PLAYING || app.mode == RunMode.MAP) app.overlays.toggleMap(); }
        }, Action.MAP);
        register(new UserAction("Pause") {
            @Override protected void onActionBegin() { app.overlays.handleEscape(); }
        }, Action.PAUSE);
        register(new UserAction("Toggle fullscreen") {
            @Override protected void onActionBegin() { if (!app.overlays.capturingKeybind) app.toggleFullscreen(); }
        }, Action.FULLSCREEN);
        register(new UserAction("Toggle FPS display") {
            @Override protected void onActionBegin() { if (!app.overlays.capturingKeybind) app.setFpsVisible(!app.developer.showFps); }
        }, Action.TOGGLE_FPS);
    }

    private void bindWeapon(String name, Action key, Runnable action) {
        bindPlayAction(name,key,() -> {
            if (!app.vineBinding.active()) action.run();
        });
    }

    private boolean combatInputEnabled() {
        return app.mode == RunMode.PLAYING && app.bossIntroduction == null && !app.weapons.slot.spinning();
    }

    private void bindStudyAction(String name, KeyCode key, Runnable action) {
        input.addAction(playAction(name, action), key);
    }

    private void bindPlayAction(String name, Action key, Runnable action) {
        register(playAction(name, action), key);
    }

    private UserAction playAction(String name, Runnable action) {
        return new UserAction(name) {
            @Override protected void onActionBegin() {
                if (combatInputEnabled()) action.run();
            }
        };
    }

    Point2D screenAimPoint() {
        return input.getMousePositionUI().multiply(getGameScene().getViewport().getZoom());
    }

    private void bindMovement(String name, Action key, Runnable start, Runnable stop) {
        bindMovement(name,key,start,stop,()->{});
    }

    private void bindMovement(String name, Action key, Runnable start, Runnable stop, Runnable tap) {
        register(new UserAction(name) {
            @Override protected void onActionBegin() { start.run(); if (!app.weapons.slot.spinning()) tap.run(); }
            @Override protected void onAction() { start.run(); }
            @Override protected void onActionEnd() { stop.run(); }
        }, key);
    }

    double inputX() { return (moveEast ? 1 : 0) - (moveWest ? 1 : 0); }
    double inputY() { return (moveSouth ? 1 : 0) - (moveNorth ? 1 : 0); }

    Point2D aimPoint() {
        // FXGL stores the local mouse coordinates in zoom-adjusted world units.
        var viewport = getGameScene().getViewport();
        return input.getMousePositionUI().add(viewport.getX(), viewport.getY());
    }
}
