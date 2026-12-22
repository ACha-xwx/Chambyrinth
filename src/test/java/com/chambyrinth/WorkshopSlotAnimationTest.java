package com.chambyrinth;

import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.*;

class WorkshopSlotAnimationTest {
    private static final int LEVER_X = WorkshopSlotView.artX(116);
    private static final int LEVER_Y = WorkshopSlotView.artY(73);
    private static final int BELOW_DETENT = (int) (41 * WorkshopSlotView.SCALE * .45);
    private static final int ABOVE_DETENT = BELOW_DETENT + 1;
    private static final int[] EMPTY = {-1,-1,-1,-1,-1,-1,-1,-1,-1};
    private static final int[] ORDINARY = {0,1,2,2,3,4,4,5,0};
    private static final int[] TWO = {0,0,1,1,2,3,3,4,5};
    private static final int[] SIX = {2,2,1,2,2,3,2,2,2};
    private static final int[] JACKPOT = {2,2,2,2,2,2,2,2,2};
    private static final int[] PARALLEL = {2,2,2,0,3,4,1,1,1};
    private static final int[] CROSSED = {2,2,2,3,2,4,5,2,3};

    @BeforeAll static void loadJavaFx() {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
    }

    private static void onFx(Callable<Void> action) throws Exception {
        var task = new FutureTask<>(action);
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    @Test void jackpotRequiresNineMatchingNonnegativeCells() {
        assertTrue(SlotMachine.isJackpot(JACKPOT));
        assertFalse(SlotMachine.isJackpot(SIX));
        assertFalse(SlotMachine.isJackpot(EMPTY));
        assertFalse(SlotMachine.isJackpot(new int[]{2,2,2}));
        assertFalse(new SlotMachine(null, true, 42).isJackpot());
    }

    @Test void threePacesSettleBeforeThePlaythroughDeadline() throws Exception {
        assertEquals(0, WorkshopSlotView.suspenseMask(ORDINARY));
        assertEquals(1, WorkshopSlotView.suspenseMask(TWO));
        assertTrue(WorkshopSlotView.fullBoardSuspense(SIX));
        assertFalse(WorkshopSlotView.fullBoardSuspense(TWO));
        onFx(() -> {
            verifyDeadline(ORDINARY, .93);
            verifyDeadline(TWO, 1.05);
            verifyDeadline(SIX, 1.08);
            verifyDeadline(JACKPOT, 1.08);
            return null;
        });
    }

    private static void verifyDeadline(int[] result, double deadline) {
        var view = new WorkshopSlotView(new SlotMachine(null, true, 42), null, "System");
        int[] settlements = {0};
        view.startReveal(EMPTY, result, SlotMachine.lines(result), () -> settlements[0]++);
        view.advance(deadline - .01);
        assertTrue(view.isSpinning());
        assertEquals(0, settlements[0]);
        view.advance(.01);
        assertFalse(view.isSpinning());
        assertEquals(1, settlements[0]);
        view.advance(2.5);
        assertEquals(1, settlements[0]);
        view.stop();
    }

    @Test void cabinetLampsFollowChaseWarningsAndWinningRows() throws Exception {
        onFx(() -> {
            var view = new WorkshopSlotView(new SlotMachine(null, true, 42), null, "System");
            Color idle = Color.web("#62BCD6"), chase = Color.web("#EEB026");
            Color electric = Color.web("#58E6FF"), gold = Color.web("#FFE262");
            Color brightGold = gold.interpolate(Color.web("#FFFCD6"), VisualOptions.Channel.FLASH.initial);
            try {
                assertLamps(view, idle, idle, idle);

                view.startReveal(EMPTY, TWO, SlotMachine.lines(TWO), () -> {});
                view.advance(.02);
                assertLamps(view, chase, idle, idle);
                view.advance(.40);
                assertLamps(view, idle, chase, idle);
                view.advance(.31);
                assertLamps(view, gold, idle, idle);
                view.advance(.03);
                assertLamps(view, brightGold, idle, idle);
                view.advance(1.08);

                view.startReveal(EMPTY, SIX, SlotMachine.lines(SIX), () -> {});
                view.advance(.73);
                assertLamps(view, gold, gold, gold);
                view.advance(1.08);

                view.startReveal(EMPTY, PARALLEL, SlotMachine.lines(PARALLEL), () -> {});
                view.advance(1.08);
                assertLamps(view, electric, idle, idle);
                view.advance(.35);
                assertLamps(view, electric, idle, electric);

                view.startReveal(EMPTY, JACKPOT, SlotMachine.lines(JACKPOT), () -> {});
                view.advance(1.08);
                view.advance(.15);
                assertLamps(view, gold, gold, gold);
            } finally {
                view.stop();
            }
            return null;
        });
    }

    private static void assertLamps(WorkshopSlotView view, Color... rows) {
        var pixels = snapshot(view).getPixelReader();
        for (int row = 0; row < rows.length; row++) {
            int y = WorkshopSlotView.cellCenterY(row * 3) + 2;
            for (int x : new int[]{16, 97}) {
                Color actual = pixels.getColor(WorkshopSlotView.artX(x) + 2, y);
                assertEquals(rows[row].getRed(), actual.getRed(), .01, "Lamp red at row " + row);
                assertEquals(rows[row].getGreen(), actual.getGreen(), .01, "Lamp green at row " + row);
                assertEquals(rows[row].getBlue(), actual.getBlue(), .01, "Lamp blue at row " + row);
            }
        }
    }

    @Test void pedalStaysAlignedWithTheCabinetAndFooterClearsTheFrame() throws Exception {
        onFx(() -> {
            var panel = new SpinPanel(1, 0);
            try {
                var pedalBounds = panel.pedal.localToScene(panel.pedal.getLayoutBounds());
                var cabinetBounds = panel.view.localToScene(panel.view.getLayoutBounds());
                var assembly = panel.host.lookup("#workshop-loadout");
                var assemblyBounds = assembly.localToScene(assembly.getLayoutBounds());
                var close = (Button) panel.host.lookup(".workshop-close");
                var closeBounds = panel.host.sceneToLocal(close.localToScene(close.getLayoutBounds()));
                assertEquals(512, panel.view.getWidth(), .01);
                assertEquals(552, panel.view.getHeight(), .01);
                double woodLeft = panel.view.localToScene(WorkshopSlotView.artX(5), 0).getX();
                double woodRight = panel.view.localToScene(WorkshopSlotView.artX(104), 0).getX();
                assertEquals(woodLeft, pedalBounds.getMinX(), .01);
                assertEquals(woodRight, pedalBounds.getMaxX(), .01);
                assertEquals(396, pedalBounds.getWidth(), .01);
                assertEquals(44, pedalBounds.getHeight(), .01);
                assertEquals(cabinetBounds.getMaxY() + 6, pedalBounds.getMinY(), .01);
                assertEquals(20, pedalBounds.getMaxY() - assemblyBounds.getMaxY(), .01);
                assertEquals(36, closeBounds.getHeight(), .01);
                assertTrue(closeBounds.getMaxX() <= 1082 && closeBounds.getMaxY() <= 666);
                assertFalse(close.isTextTruncated());
            } finally {
                panel.close();
            }
            return null;
        });
    }

    @Test void mixedInputsCannotAccelerateARevealOrSpendMoreThanOneTicket() throws Exception {
        onFx(() -> {
            var panel = new SpinPanel(3, 0);
            panel.clickLever();
            var reference = new SlotMachine(null, true, 42);
            assertTrue(reference.spin(new WeaponState(), 3, () -> {}));
            panel.view.advance(.20);
            for (int i = 0; i < 12; i++) {
                panel.clickLever();
                panel.pedal.fire();
                panel.key(KeyEvent.KEY_PRESSED, KeyCode.SPACE);
                panel.key(KeyEvent.KEY_RELEASED, KeyCode.SPACE);
            }
            panel.view.advance(.15);
            assertTrue(panel.view.isSpinning(), "Rapid inputs must not cut the reveal short");
            assertTrue(panel.pedal.isDisabled());
            assertEquals(0, panel.settlements);
            assertEquals(1, panel.machine.spins());
            assertEquals(2, panel.tickets);
            assertEquals(reference.prizes(), panel.machine.prizes());
            for (int cell = 0; cell < 9; cell++) assertEquals(reference.cell(cell), panel.machine.cell(cell));

            panel.mouse(MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY, LEVER_Y, true);
            panel.key(KeyEvent.KEY_PRESSED, KeyCode.ENTER);
            panel.view.advance(.73);
            assertFalse(panel.view.isSpinning());
            assertFalse(panel.pedal.isDisabled());
            assertEquals(1, panel.settlements);
            panel.mouse(MouseEvent.MOUSE_DRAGGED, MouseButton.PRIMARY, LEVER_Y + ABOVE_DETENT, true);
            panel.mouse(MouseEvent.MOUSE_RELEASED, MouseButton.PRIMARY, LEVER_Y + ABOVE_DETENT, false);
            key(panel.pedal, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
            key(panel.pedal, KeyEvent.KEY_RELEASED, KeyCode.ENTER);
            assertEquals(1, panel.machine.spins(), "Gestures held through settlement cannot start again");
            assertEquals(2, panel.tickets);

            key(panel.pedal, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
            key(panel.pedal, KeyEvent.KEY_RELEASED, KeyCode.ENTER);
            assertEquals(2, panel.machine.spins());
            assertEquals(1, panel.tickets);
            panel.close();
            return null;
        });
    }

    @Test void onlyAPrimaryClickOrADragPastTheDetentCanStartAFreeSpin() throws Exception {
        onFx(() -> {
            var panel = new SpinPanel(0, 1);
            panel.mouse(MouseEvent.MOUSE_PRESSED, MouseButton.SECONDARY, LEVER_Y, false);
            panel.mouse(MouseEvent.MOUSE_RELEASED, MouseButton.SECONDARY, LEVER_Y, false);
            panel.mouse(MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY, LEVER_Y, true);
            panel.mouse(MouseEvent.MOUSE_RELEASED, MouseButton.SECONDARY, LEVER_Y, true);
            assertEquals(0, panel.machine.spins(), "Secondary release cannot finish a primary gesture");
            panel.mouse(MouseEvent.MOUSE_DRAGGED, MouseButton.PRIMARY, LEVER_Y + BELOW_DETENT, true);
            panel.mouse(MouseEvent.MOUSE_RELEASED, MouseButton.PRIMARY, LEVER_Y + BELOW_DETENT, false);
            assertEquals(0, panel.machine.spins(), "Drag just below the 45% detent must rebound");

            panel.mouse(MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY, LEVER_Y, true);
            panel.mouse(MouseEvent.MOUSE_DRAGGED, MouseButton.PRIMARY, LEVER_Y + ABOVE_DETENT, true);
            assertEquals(1, panel.machine.spins(), "Drag just past the detent starts immediately");
            assertEquals(panel.machine.spinLabel(), panel.pedal.getText(), "The last free spin updates the pedal immediately");
            panel.view.advance(1.08);
            panel.mouse(MouseEvent.MOUSE_RELEASED, MouseButton.PRIMARY, LEVER_Y + ABOVE_DETENT, false);
            panel.clickLever();
            panel.pedal.fire();
            assertEquals(1, panel.machine.spins());
            assertEquals(0, panel.machine.freeSpinsLeft());
            assertEquals(0, panel.tickets);
            assertEquals(1, panel.settlements);
            assertTrue(panel.pedal.isDisabled());
            panel.close();
            return null;
        });
    }

    @Test void draggingTheLeverSidewaysAndReleasingOutsideDoesNotSpendATicket() throws Exception {
        onFx(() -> {
            var panel = new SpinPanel(2, 0);
            try {
                int outside = WorkshopSlotView.artX(62);
                panel.mouse(MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY, LEVER_Y, true);
                panel.mouse(MouseEvent.MOUSE_DRAGGED, MouseButton.PRIMARY, outside, LEVER_Y, true);
                panel.mouse(MouseEvent.MOUSE_RELEASED, MouseButton.PRIMARY, outside, LEVER_Y, false);
                assertEquals(0, panel.machine.spins());
                assertEquals(2, panel.tickets);
                panel.clickLever();
                assertEquals(1, panel.machine.spins());
                assertEquals(1, panel.tickets);
            } finally {
                panel.close();
            }
            return null;
        });
    }

    @Test void aSpinKeyReleasedOutsideThePanelCanStartAnotherSpinAfterSettlement() throws Exception {
        onFx(() -> {
            var panel = new SpinPanel(2, 0);
            try {
                var other = new Button("Outside the workshop");
                panel.host.getChildren().add(other);
                panel.key(KeyEvent.KEY_PRESSED, KeyCode.SPACE);
                key(other, KeyEvent.KEY_RELEASED, KeyCode.SPACE);
                panel.view.advance(1.08);
                panel.key(KeyEvent.KEY_PRESSED, KeyCode.SPACE);
                assertEquals(2, panel.machine.spins());
                assertEquals(0, panel.tickets);
                panel.key(KeyEvent.KEY_RELEASED, KeyCode.SPACE);
            } finally {
                panel.close();
            }
            return null;
        });
    }

    @Test void prizeActionsAreVisibleBeforeKeyboardActivation() throws Exception {
        onFx(() -> {
            var machine = new SlotMachine(null, true, 42);
            var weapons = new WeaponState();
            for (int spin = 0; spin < 20 && machine.prizes().size() < 9; spin++) {
                assertTrue(machine.spin(weapons, 20, () -> {}));
            }
            assertTrue(machine.prizes().size() >= 9);
            var panel = WorkshopPanel.create(machine, weapons, () -> 10, () -> {}, () -> {}, () -> {}, "System");
            var host = new StackPane(panel);
            var scene = new Scene(host, 1280, 720);
            GameUi.navigation(host, false);
            host.applyCss();
            host.layout();
            try {
                var list = (ScrollPane) panel.lookup("#workshop-list");
                var viewport = list.lookup(".viewport");
                var visible = viewport.localToScene(viewport.getLayoutBounds());
                var cabinet = panel.lookup("#workshop-cabinet");
                cabinet.requestFocus();
                Event.fireEvent(cabinet, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.TAB,
                        true, false, false, false));
                assertSame(panel.lookup(".workshop-close"), scene.getFocusOwner(),
                        "Reverse Tab wraps from the focusable cabinet to the last control");
                panel.lookup("#workshop-spin").requestFocus();
                for (int i = 0; i < 24; i++) {
                    key(scene.getFocusOwner(), KeyEvent.KEY_PRESSED, KeyCode.TAB);
                    host.layout();
                    var focused = scene.getFocusOwner();
                    if (focused instanceof Button button && ("永久放弃".equals(button.getText())
                            || (button.getId() != null && button.getId().startsWith("install-")))) {
                        assertTrue(visible.contains(focused.localToScene(focused.getLayoutBounds())),
                                "Focused prize action must be visible before Enter can activate it");
                    }
                }
                assertTrue(list.getVvalue() > list.getVmin(), "Tab crosses into the initially hidden cards");

                var firstCard = ((Pane) list.getContent()).getChildren().getFirst();
                var discard = firstCard.lookupAll(".button").stream().map(Button.class::cast)
                        .filter(button -> button.getText().equals("永久放弃")).findFirst().orElseThrow();
                discard.requestFocus();
                for (KeyCode activation : List.of(KeyCode.ENTER, KeyCode.SPACE)) {
                    list.setVvalue(list.getVmax());
                    host.layout();
                    assertFalse(visible.intersects(discard.localToScene(discard.getLayoutBounds())));
                    int before = machine.prizes().size();
                    key(discard, KeyEvent.KEY_PRESSED, activation);
                    key(discard, KeyEvent.KEY_PRESSED, activation);
                    key(discard, KeyEvent.KEY_RELEASED, activation);
                    assertEquals(before, machine.prizes().size(), "A scrolled-off button cannot discard a prize");
                    host.layout();
                    assertTrue(visible.contains(discard.localToScene(discard.getLayoutBounds())));
                }
                int before = machine.prizes().size();
                key(discard, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
                key(discard, KeyEvent.KEY_RELEASED, KeyCode.ENTER);
                assertEquals(before - 1, machine.prizes().size(), "The visible discard action still works");
            } finally {
                host.getChildren().clear();
            }
            return null;
        });
    }

    @Test void spaceHeldThroughSettlementCannotStartAnotherSpinAfterFocusChanges() throws Exception {
        onFx(() -> {
            var panel = new SpinPanel(2, 0);
            panel.key(KeyEvent.KEY_PRESSED, KeyCode.SPACE);
            assertEquals(1, panel.machine.spins());
            panel.view.advance(1.08);
            for (int i = 0; i < 8; i++) key(panel.pedal, KeyEvent.KEY_PRESSED, KeyCode.SPACE);
            key(panel.pedal, KeyEvent.KEY_RELEASED, KeyCode.SPACE);
            assertEquals(1, panel.machine.spins());
            assertEquals(1, panel.tickets);
            panel.key(KeyEvent.KEY_PRESSED, KeyCode.SPACE);
            panel.key(KeyEvent.KEY_RELEASED, KeyCode.SPACE);
            assertEquals(2, panel.machine.spins());
            panel.close();
            assertEquals(2, panel.settlements, "Closing publishes the already-paid result exactly once");
            panel.view.advance(2);
            assertEquals(2, panel.settlements);
            return null;
        });
    }

    @Test void previewAndPaidRevealsCannotInterruptEachOther() throws Exception {
        onFx(() -> {
            String previous = System.setProperty("chambyrinth.demoJackpot", "true");
            var panel = new SpinPanel(2, 0);
            try {
                panel.pedal.arm();
                panel.key(KeyEvent.KEY_PRESSED, KeyCode.F9);
                assertTrue(panel.view.isSpinning());
                assertTrue(panel.pedal.isDisabled());
                assertFalse(panel.pedal.isArmed());
                panel.pedal.fire();
                panel.clickLever();
                panel.key(KeyEvent.KEY_PRESSED, KeyCode.SPACE);
                panel.view.advance(1.08);
                panel.key(KeyEvent.KEY_PRESSED, KeyCode.F9);
                panel.key(KeyEvent.KEY_RELEASED, KeyCode.F9);
                panel.key(KeyEvent.KEY_RELEASED, KeyCode.SPACE);
                assertFalse(panel.view.isSpinning());
                assertFalse(panel.pedal.isDisabled());
                assertEquals(0, panel.machine.spins());
                assertEquals(0, panel.settlements);
                assertEquals(2, panel.tickets);
                assertTrue(panel.machine.prizes().isEmpty());

                panel.pedal.fire();
                panel.key(KeyEvent.KEY_PRESSED, KeyCode.F9);
                panel.view.advance(1.08);
                panel.key(KeyEvent.KEY_PRESSED, KeyCode.F9);
                panel.key(KeyEvent.KEY_RELEASED, KeyCode.F9);
                assertFalse(panel.view.isSpinning());
                assertEquals(1, panel.settlements);
                assertEquals(1, panel.machine.spins());
                assertEquals(1, panel.tickets);
            } finally {
                panel.close();
                if (previous == null) System.clearProperty("chambyrinth.demoJackpot");
                else System.setProperty("chambyrinth.demoJackpot", previous);
            }
            return null;
        });
    }

    private static void key(Node target, EventType<KeyEvent> type, KeyCode key) {
        Event.fireEvent(target, new KeyEvent(type, "", "", key, false, false, false, false));
    }

    private static final class SpinPanel {
        final SlotMachine machine;
        final Pane host = new Pane();
        final WorkshopSlotView view;
        final Button pedal;
        int tickets, settlements;

        SpinPanel(int tickets, int freeSpins) {
            this.tickets = tickets;
            machine = new SlotMachine(null, true, 42, freeSpins);
            var panel = WorkshopPanel.create(machine, new WeaponState(), () -> this.tickets,
                    () -> this.tickets--, () -> settlements++, this::close, "System");
            host.getChildren().add(panel);
            new Scene(host, 1280, 720);
            host.applyCss();
            host.layout();
            view = (WorkshopSlotView) panel.lookup("#workshop-cabinet");
            pedal = (Button) panel.lookup("#workshop-spin");
        }

        void clickLever() {
            mouse(MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY, LEVER_Y, true);
            mouse(MouseEvent.MOUSE_RELEASED, MouseButton.PRIMARY, LEVER_Y, false);
        }

        void mouse(EventType<MouseEvent> type, MouseButton button, double y, boolean primaryDown) {
            mouse(type, button, LEVER_X, y, primaryDown);
        }

        void mouse(EventType<MouseEvent> type, MouseButton button, double x, double y, boolean primaryDown) {
            var point = view.localToScene(x, y);
            Event.fireEvent(view, new MouseEvent(type, point.getX(), point.getY(), point.getX(), point.getY(),
                    button, 1, false, false, false, false, primaryDown, false,
                    button == MouseButton.SECONDARY && type == MouseEvent.MOUSE_PRESSED,
                    false, false, false, new PickResult(view, point.getX(), point.getY())));
        }

        void key(EventType<KeyEvent> type, KeyCode key) {
            WorkshopSlotAnimationTest.key(view, type, key);
        }

        void close() {
            host.getChildren().clear();
        }
    }

    @Test void parallelElectricArcsStartOnTheSecondBeatAboveTheReels() throws Exception {
        onFx(() -> {
            var view = revealForEffects(PARALLEL);
            view.advance(.23);
            var firstBeat = snapshot(view);
            view.advance(.03);
            var secondBeat = snapshot(view);
            int scale = WorkshopSlotView.SCALE;
            int y = WorkshopSlotView.cellCenterY(3) - 4 * scale;
            for (int cell = 3; cell <= 5; cell++) {
                int x = WorkshopSlotView.cellCenterX(cell) - 4 * scale;
                int before = cyanPixels(firstBeat, x, y, 8 * scale + 1, 9 * scale);
                int after = cyanPixels(secondBeat, x, y, 8 * scale + 1, 9 * scale);
                assertTrue(after > before + 12,
                        "The two winning rows should connect across the middle cell " + cell);
            }
            view.stop();
            return null;
        });
    }

    @Test void intersectingLinesLightTheOverlappingCellAfterBeatTwo() throws Exception {
        onFx(() -> {
            var view = revealForEffects(CROSSED);
            view.advance(.23);
            var firstBeat = snapshot(view);
            view.advance(.03);
            var secondBeat = snapshot(view);
            int scale = WorkshopSlotView.SCALE;
            int x = WorkshopSlotView.cellCenterX(1) - 9 * scale;
            int y = WorkshopSlotView.cellCenterY(1) + 7 * scale;
            assertTrue(cyanPixels(secondBeat, x, y, 19 * scale, 8 * scale)
                            > cyanPixels(firstBeat, x, y, 19 * scale, 8 * scale) + 24,
                    "The shared cell of the winning row and column should get a blue ring");
            view.stop();
            return null;
        });
    }

    @Test void electricDetailsRespectTheLightIntensitySetting() throws Exception {
        Preferences prefs = Preferences.userRoot().node("chambyrinth-electric-light-" + java.util.UUID.randomUUID());
        try {
            var options = new VisualOptions(prefs);
            options.set(VisualOptions.Channel.LIGHT, 0);
            onFx(() -> {
                var bright = revealForEffects(PARALLEL, null);
                bright.advance(.24);
                var fullLight = snapshot(bright);

                var dimmed = revealForEffects(PARALLEL, options);
                dimmed.advance(.24);
                var noLight = snapshot(dimmed);

                int scale = WorkshopSlotView.SCALE;
                int x = WorkshopSlotView.cellCenterX(3) - 4 * scale;
                int y = WorkshopSlotView.cellCenterY(3) - 10 * scale;
                int fullArc = cyanPixels(fullLight, x, y, 50 * scale, 20 * scale);
                int dimArc = cyanPixels(noLight, x, y, 50 * scale, 20 * scale);
                assertTrue(fullArc > dimArc + 24, "setting LIGHT to zero should dim the electric arcs");
                bright.stop();
                dimmed.stop();
                return null;
            });
        } finally {
            prefs.removeNode();
        }
    }

    @Test void prizeBeamsFollowTheirWinningCardsAfterTheFirstCardIsRemoved() throws Exception {
        onFx(() -> {
            var machine = new SlotMachine(null, true, 42);
            var weapons = new WeaponState();
            assertTrue(machine.spin(weapons, 1, () -> {}));
            assertTrue(machine.spin(weapons, 1, () -> {}));
            var view = new WorkshopSlotView(machine, null, "System");
            var overlay = new Canvas(900, 600);
            var beam = new Canvas(900, 600);
            var upper = prizeCard(15, 15, new SlotMachine.Prize(2, 0, WeaponMod.SPLITTER));
            var lower = prizeCard(190, 150, new SlotMachine.Prize(2, 2, WeaponMod.POWER));
            var older = prizeCard(275, 245, new SlotMachine.Prize(1, 2, WeaponMod.FUSE));
            var status = new Label();
            var prizes = new Pane(older, lower, upper);
            prizes.resizeRelocate(420, 80, 410, 360);
            prizes.setManaged(false);
            var root = new Pane(view, prizes, overlay, beam, status);
            new Scene(root, 900, 600);
            root.applyCss();
            root.layout();
            view.bindOverlay(overlay, prizes, beam, status);
            view.startReveal(EMPTY, PARALLEL, SlotMachine.lines(PARALLEL), () -> {});
            view.advance(1.08);
            view.advance(.10);
            var winning = PseudoClass.getPseudoClass("winning-beat");
            var first = snapshot(beam).getPixelReader();
            assertTrue(first.getColor(495, 130).getOpacity() > .3, "The first beam targets the upper card");
            assertEquals(0, first.getColor(670, 270).getOpacity(), .01);
            assertTrue(upper.getPseudoClassStates().contains(winning));
            assertFalse(lower.getPseudoClassStates().contains(winning));
            assertTrue(status.getPseudoClassStates().contains(winning));
            prizes.getChildren().remove(upper);
            view.advance(.42);
            var second = snapshot(beam).getPixelReader();
            assertEquals(0, second.getColor(495, 130).getOpacity(), .01);
            assertTrue(second.getColor(670, 270).getOpacity() > .3, "The second beam stays with the second prize");
            assertEquals(0, second.getColor(755, 365).getOpacity(), .01, "An older prize cannot take its place");
            assertFalse(upper.getPseudoClassStates().contains(winning));
            assertTrue(lower.getPseudoClassStates().contains(winning));
            assertFalse(older.getPseudoClassStates().contains(winning));

            var jackpot = PseudoClass.getPseudoClass("jackpot-beat");
            view.startReveal(EMPTY, JACKPOT, SlotMachine.lines(JACKPOT), () -> {});
            view.advance(1.08);
            view.advance(.47);
            assertTrue(lower.getPseudoClassStates().contains(jackpot));
            assertTrue(status.getPseudoClassStates().contains(jackpot));
            prizes.getChildren().remove(lower);
            view.advance(.03);
            assertFalse(status.getPseudoClassStates().contains(jackpot));
            var noPrize = snapshot(beam).getPixelReader();
            assertEquals(0, noPrize.getColor(625, 130).getOpacity(), .01, "A paid jackpot needs a visible prize target");

            overlay.setScaleX(0);
            assertDoesNotThrow(() -> view.advance(.03), "A closing window can temporarily lose overlay coordinates");
            view.stop();
            return null;
        });
    }

    private static WorkshopSlotView revealForEffects(int[] result) {
        return revealForEffects(result,null);
    }

    private static WorkshopSlotView revealForEffects(int[] result, VisualOptions options) {
        var view = new WorkshopSlotView(new SlotMachine(null, true, 42), options, "System");
        view.startReveal(EMPTY, result, SlotMachine.lines(result), () -> {});
        view.advance(1.08);
        return view;
    }

    private static Region prizeCard(int x, int y, SlotMachine.Prize prize) {
        var card = new Region();
        card.getStyleClass().add("workshop-prize-card");
        card.setUserData(prize);
        card.resizeRelocate(x, y, 120, 90);
        card.setManaged(false);
        return card;
    }

    private static WritableImage snapshot(Canvas canvas) {
        var params = new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        return canvas.snapshot(params, null);
    }

    private static int cyanPixels(WritableImage image, int x, int y, int width, int height) {
        int count = 0;
        var reader = image.getPixelReader();
        for (int dy = y; dy < y + height; dy++) {
            for (int dx = x; dx < x + width; dx++) {
                var color = reader.getColor(dx, dy);
                if (color.getBlue() - color.getRed() > .18 && color.getGreen() > .77 && color.getBlue() > .86) count++;
            }
        }
        return count;
    }

    @Test void zeroEffectsStillSettlesAndCanPlayVisualJackpot() throws Exception {
        Preferences prefs = Preferences.userRoot().node("chambyrinth-slot-test-" + java.util.UUID.randomUUID());
        try {
            var options = new VisualOptions(prefs);
            for (var channel : VisualOptions.Channel.values()) options.set(channel, 0);
            onFx(() -> {
                var machine = new SlotMachine(WeaponMod.Theme.ARC, true, 42);
                var view = new WorkshopSlotView(machine, options, "System");
                view.previewJackpotForTest();
                view.advance(1.08);
                assertFalse(view.isSpinning());
                for (int i = 0; i < 42; i++) view.advance(.06);
                assertEquals(0, machine.spins());
                assertFalse(machine.isJackpot());
                assertTrue(machine.prizes().isEmpty());
                view.stop();
                return null;
            });
        } finally {
            prefs.removeNode();
        }
    }
}
