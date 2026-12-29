package com.chambyrinth;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Labeled;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static com.chambyrinth.SlotMachine.*;
import static com.chambyrinth.WeaponMod.*;
import static com.chambyrinth.WorkshopStrategy.Condition.*;
import static org.junit.jupiter.api.Assertions.*;

class WorkshopStrategyTest {
    private final WeaponState guns = new WeaponState();
    private final PlayerVitals wallet = new PlayerVitals(guns);
    private int tickets = 10;

    private SlotMachine bind(SlotMachine m) {
        m.strategy.bind(wallet, amount -> tickets += amount);
        return m;
    }

    private SlotMachine board(long seed, WorkshopStrategy.Condition condition, int heat, int... cells) {
        var m = workshopStrategy(false, seed);
        var state = new WorkshopStrategy.State(heat, 0, null, 0, condition, false,
                condition == FREE_FIRST_NUDGE ? 1 : 0, 2, false, false, 0, List.of());
        return bind(restore(new State(null, false, seed, m.save().cursor(), 0, 1, true,
                Arrays.stream(cells).boxed().toList(), lines(cells), List.of(), state)));
    }

    private boolean pull(SlotMachine m) { return m.spin(guns, tickets, () -> tickets--); }

    @Test void onlyRealWorkshopOptsIn() {
        assertNull(new SlotMachine(null, true, 7).strategy);
        assertNull(training(7).strategy);
        assertNull(chestMachine(7).strategy);
        assertEquals(workshopStrategy(false, 9).strategy.condition(), workshopStrategy(false, 9).strategy.condition());
    }

    @Test void locksChargeOnlyOnSuccessfulPullAndExpire() {
        for (var condition : List.of(HALF_PRICE_LOCKS, HOT_FURNACE)) {
            var m = board(1, condition, 0, 0,1,2,3,4,5,0,1,2);
            var s = m.strategy;
            assertEquals(condition == HALF_PRICE_LOCKS ? 1 : 3, s.nextLockCost());
            wallet.setCoins(0);
            for (int i = 0; i < 3; i++) {
                assertTrue(s.toggleLock(i));
                assertEquals(new int[]{3,7,12}[i] / (condition == HALF_PRICE_LOCKS ? 2 : 1), s.lockCost());
            }
            assertFalse(s.toggleLock(3));
            assertTrue(s.toggleLock(2));
            assertTrue(s.toggleLock(2));
            int before = tickets;
            assertFalse(pull(m));
            assertEquals(before, tickets);
            wallet.setCoins(s.lockCost());
            assertTrue(pull(m));
            assertEquals(0, wallet.coins());
            for (int i = 0; i < 3; i++) assertEquals(i, m.cell(i));
            assertEquals(0, s.lockCost());
        }
    }

    @Test void nudgeWrapsAndOnlyPaysNewLinesOnce() {
        var m = board(3, FREE_FIRST_NUDGE, 0, 0,1,1, 1,2,2, 2,0,0);
        assertTrue(m.strategy.nudge(0,-1,guns));
        assertEquals(List.of(1,1,1,2,2,2,0,0,0), m.save().cells());
        assertEquals(3, m.prizes().size());
        assertFalse(m.strategy.nudge(0,1,guns));
        assertEquals(4, m.strategy.nudgeCost());
        var paid = board(4, HOT_FURNACE, 0, 1,1,1, 1,2,0, 1,0,2);
        wallet.setCoins(4);
        assertTrue(paid.strategy.nudge(0,1,guns));
        assertEquals(0, wallet.coins());
        assertTrue(paid.prizes().isEmpty());
        var opening = bind(workshopStrategy(true, 5));
        assertFalse(opening.strategy.nudge(0,1,guns));
        assertTrue(pull(opening));
        assertTrue(opening.strategy.nudge(1,1,guns));
        assertEquals(0, wallet.coins());
    }

    @Test void heatTracksOutcomeAndCoreRespectsLocks() {
        var observed = new HashSet<Integer>();
        for (int seed = 0; seed < 150; seed++) {
            tickets = 10;
            var m = board(seed * 7919L, HALF_PRICE_LOCKS, 0, 0,1,2,3,4,5,0,1,2);
            assertTrue(pull(m));
            int gain = switch (m.winningLines().size()) { case 0 -> 45; case 1 -> 20; default -> 10; };
            assertEquals(gain, m.strategy.heat());
            observed.add(gain);
        }
        assertEquals(Set.of(10,20,45), observed);
        var m = board(2, HOT_FURNACE, 99, 0,1,2,3,4,5,0,1,2);
        assertTrue(pull(m));
        assertEquals(100, m.strategy.heat());
        assertTrue(pull(m));
        assertEquals(WILD, m.cell(4));
        assertEquals(switch (m.winningLines().size()) { case 0 -> 67; case 1 -> 30; default -> 15; }, m.strategy.heat());
        m = board(2, HOT_FURNACE, 100, 0,1,2,3,4,5,0,1,2);
        wallet.setCoins(3);
        assertTrue(m.strategy.toggleLock(4));
        assertTrue(pull(m));
        assertEquals(4, m.cell(4));
        assertEquals(1, Collections.frequency(m.save().cells(), WILD));
        assertEquals(List.of(1,4), lines(new int[]{2,1,3,0,WILD,0,4,1,5}));
    }

    @Test void forgeConsumesExactCopiesAndRejectsPartialOrRepeatedOrders() {
        var m = bind(workshopStrategy(true, 16));
        var s = m.strategy;
        guns.acquire(POWER);
        assertFalse(s.forge(guns,List.of(POWER,POWER)));
        assertEquals(1, guns.reserveCount(POWER));
        guns.acquire(FUSE);
        assertTrue(s.forge(guns,List.of(POWER,FUSE)));
        guns.acquire(LIGHT);
        guns.acquire(COIL);
        assertTrue(s.forge(guns,List.of(LIGHT,COIL)));
        assertEquals(0, guns.reserveSize());
        assertTrue(pull(m));
        assertTrue(m.winningLines().stream().anyMatch(i -> Arrays.stream(LINES[i]).allMatch(c -> m.cell(c)==0)));
        assertTrue(m.prizes().stream().allMatch(p -> p.mod().quality == Quality.TOP));
        assertEquals("", s.setup());
        for (int i=0; i<3; i++) guns.acquire(POWER);
        int before = tickets;
        assertTrue(s.forge(guns,List.of(POWER,POWER,POWER)));
        assertEquals(before + 1, tickets);
        assertFalse(s.forge(guns,List.of(POWER,POWER,POWER)));
        assertEquals(0, guns.reserveSize());
    }

    @Test void singleTierRefiningUpgradesTheSameSeedAndDoesNotStack() {
        for (int seed=0; seed<60; seed++) {
            var plain = board(seed*7919L, HOT_FURNACE, 0, 0,1,2,3,4,5,0,1,2);
            var boosted = bind(restore(plain.save()));
            guns.acquire(POWER);
            guns.acquire(TRACER);
            assertTrue(boosted.strategy.forge(guns,List.of(POWER,TRACER)));
            guns.acquire(POWER);
            guns.acquire(TRACER);
            assertFalse(boosted.strategy.forge(guns,List.of(POWER,TRACER)));
            assertTrue(guns.consumeReserve(POWER));
            assertTrue(guns.consumeReserve(TRACER));
            tickets = 10;
            assertTrue(pull(plain));
            assertTrue(pull(boosted));
            assertEquals(plain.save().cells(),boosted.save().cells());
            if (!plain.prizes().isEmpty() && !plain.isJackpot()) {
                int initial = plain.prizes().getFirst().mod().quality.rank;
                assertTrue(boosted.prizes().getFirst().mod().quality.rank >= Math.min(3, initial + 1));
            }
        }
    }

    @Test void diagonalFloorAndCappedRebates() {
        var m = board(8, DIAGONAL_ELITE, 0, 4,1,2,3,4,5,0,1,4);
        m.resolveStrategyBoard(true,guns);
        assertTrue(m.prizes().stream().anyMatch(p -> p.line()==6 && p.mod().quality.rank>=2));
        var rebate = board(7, DOUBLE_LINE_REBATE, 0, 1,1,1,2,2,2,3,4,5);
        for (int i=0; i<3; i++) rebate.resolveStrategyBoard(true,guns);
        assertEquals(12, tickets);
        assertEquals(0, rebate.strategy.rebatesLeft());
    }

    @Test void overclockPlansBothLinesBeforeSpendingEvenWithThreeConflictingLocks() {
        for (int a=0; a<7; a++) for (int b=a+1; b<8; b++) for (int c=b+1; c<9; c++) {
            int[] cells = {0,1,2,3,4,5,0,1,2};
            cells[a]=0;
            cells[b]=1;
            cells[c]=2;
            var m = board(37, HOT_FURNACE, 0, cells);
            var s = m.strategy;
            for (int cell : new int[]{a,b,c}) assertTrue(s.toggleLock(cell));
            wallet.setCoins(12);
            tickets=2;
            assertTrue(s.toggleOverclock(tickets));
            assertTrue(pull(m));
            assertTrue(m.winningLines().size() >= 2);
            for (int cell : new int[]{a,b,c}) assertEquals(cells[cell],m.cell(cell));
        }
    }

    @Test void twoTicketGuaranteeAndHigherTopShare() {
        double[] rates = new double[2];
        for (int bet=0; bet<2; bet++) {
            int top=0, total=0;
            for (int i=0; i<500; i++) {
                var m = board(i * 7919L, HALF_PRICE_LOCKS, 0, 0,1,2,3,4,5,0,1,2);
                tickets = 2;
                assertFalse(m.strategy.toggleOverclock(1));
                if (bet==1) assertTrue(m.strategy.toggleOverclock(tickets));
                assertTrue(pull(m));
                if (bet==1) assertTrue(m.winningLines().size()>=2);
                if (!m.isJackpot()) assertEquals(1-bet,tickets);
                if (tickets<2) assertFalse(m.strategy.overclock());
                for (var p : m.prizes()) {
                    total++;
                    if (p.mod().quality==Quality.TOP) top++;
                }
            }
            rates[bet]=(double)top/total;
        }
        assertTrue(rates[1]>rates[0], Arrays.toString(rates));
    }

    @Test void rerollIsPaidOnceAndCannotDowngradeOrGiveOwnedMods() {
        var m = board(24, HOT_FURNACE, 0, 4,4,4,1,2,3,2,1,0);
        m.resolveStrategyBoard(true,guns);
        var old = m.prizes().getFirst();
        guns.acquire(POWER);
        wallet.setCoins(3);
        assertFalse(m.strategy.reroll(old,guns));
        wallet.setCoins(8);
        assertTrue(m.strategy.reroll(old,guns));
        var next = m.prizes().getFirst();
        assertNotEquals(old.mod(),next.mod());
        assertTrue(next.mod().quality.rank>=old.mod().quality.rank);
        assertFalse(guns.owns(next.mod()));
        assertFalse(bind(restore(m.save())).strategy.reroll(next,guns));
        assertEquals(4, wallet.coins());
    }

    @Test void everyThemeIncludingFireAndHivePaysExactlyThreeCompatibleSlotsAndTwoTickets() {
        for (var theme : Theme.values()) {
            int t=theme.ordinal();
            var m=board(123, HOT_FURNACE, 0, t,t,t,t,WILD,t,t,t,t);
            int before=tickets;
            m.resolveStrategyBoard(true,guns);
            assertTrue(m.isJackpot());
            assertEquals(before+2,tickets);
            assertEquals(3,m.prizes().size());
            assertEquals(3,m.prizes().stream().map(p->p.mod().slot).distinct().count());
            for (var p:m.prizes()) {
                assertEquals(theme,p.mod().theme);
                assertTrue(m.install(p,guns));
            }
            assertTrue(guns.hasResonance(theme));
        }
    }

    @Test void fiveHundredSeededChasesVersusRawPulls() {
        var seeds = new Random(20261229);
        int raw=0, chase=0;
        for (int i=0;i<500;i++) {
            long seed=seeds.nextLong();
            tickets=10;
            wallet.setCoins(20);
            var plain=bind(workshopStrategy(false,seed));
            assertTrue(pull(plain));
            if (plain.isJackpot()) raw++;
            var m=board(seed,plain.strategy.condition(),100, 4,4,4, 0,1,2, 3,2,1);
            for (int cell=0;cell<3;cell++) assertTrue(m.strategy.toggleLock(cell));
            guns.acquire(TRACER);
            guns.acquire(AIR_FUEL);
            assertTrue(m.strategy.forge(guns,List.of(TRACER,AIR_FUEL)));
            assertTrue(pull(m));
            if (!m.isJackpot()) assertTrue(m.strategy.nudge(1,-1,guns));
            if (m.isJackpot()) chase++;
        }
        System.out.println("BALANCE raw=" + raw + "/500 chase=" + chase + "/500");
        assertTrue(raw<15);
        assertTrue(chase>=50 && chase<=225);
    }

    @Test void savedVisitPreservesSetupAndNextDrawAndReadsPreStrategySaves(@TempDir Path dir) {
        var store = new SaveStore(dir);
        var app = new ChambyrinthApp(store);
        app.currentRoomId = -1;
        app.economy = new RunEconomy(1, app.vitals, app.weapons, n -> app.tickets += n);
        app.saves.start();
        app.workshop = true;
        app.saves.beginFloor(true,0);
        var m = app.machine = bind(workshopStrategy(true, 17));
        wallet.setCoins(40);
        assertTrue(pull(m));
        assertTrue(m.strategy.nudge(1,1,guns));
        assertTrue(m.strategy.toggleLock(2));
        for (var part:List.of(POWER,FUSE,LIGHT,COIL)) guns.acquire(part);
        assertTrue(m.strategy.forge(guns,List.of(POWER,FUSE)));
        assertTrue(m.strategy.forge(guns,List.of(LIGHT,COIL)));
        app.saves.checkpoint();
        var copy = bind(restore(store.loadRun().orElseThrow().machine()));
        String saved = SaveCodec.encode(RunSaveData.capture(app));
        for (boolean free : List.of(false, true)) {
            String legacy = saved.replaceFirst("\"freeNudgesLeft\":[0-2]", "\"freeNudgeLeft\":" + free);
            assertNotEquals(saved, legacy);
            var migrated = SaveCodec.decode(legacy, RunSaveData.class);
            assertEquals(free ? 1 : 0, migrated.machine().strategy().freeNudgesLeft());
        }
        assertEquals(m.save(),copy.save());
        assertTrue(pull(m));
        assertTrue(pull(copy));
        assertEquals(m.save(),copy.save());
        app.machine = new SlotMachine(null,true,2);
        var old = RunSaveData.capture(app);
        String json = SaveCodec.encode(old).replace(",\"strategy\":null","");
        assertEquals(old,SaveCodec.decode(json,RunSaveData.class));
    }

    @Test void openingAndFloorNudgesStackAndSurviveRestore() {
        var m = java.util.stream.LongStream.range(0,100).mapToObj(seed -> workshopStrategy(true,seed))
                .filter(slot -> slot.strategy.condition() == FREE_FIRST_NUDGE).findFirst().orElseThrow();
        bind(m);
        for (int remaining=2; remaining>0; remaining--) {
            assertEquals(remaining, m.save().strategy().freeNudgesLeft());
            assertTrue(pull(m));
            assertTrue(m.strategy.nudge(0,1,guns));
            assertFalse(m.strategy.nudge(0,1,guns));
            m = bind(restore(m.save()));
        }
        assertEquals(4, m.strategy.nudgeCost());
        assertEquals(0, wallet.coins());
    }

    @Test void wildSuspenseChecksAllKnownCellsAndRejectsEmptyOrConflictingSymbols() {
        int[] board = {2,2,2,2,WILD,2,2,2,2};
        assertEquals(0b11000111, WorkshopSlotView.suspenseMask(board));
        assertTrue(WorkshopSlotView.fullBoardSuspense(board));
        board[0] = WILD;
        board[7] = 3;
        assertFalse(WorkshopSlotView.fullBoardSuspense(board));
        board[7] = 2;
        assertTrue(WorkshopSlotView.fullBoardSuspense(board));
        board[3] = -1;
        assertFalse(WorkshopSlotView.fullBoardSuspense(board));
        assertEquals(0, WorkshopSlotView.suspenseMask(board) & 2);
    }

    private static void onFx(Runnable action) throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyRunning) { }
        var task = new FutureTask<Void>(action, null);
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }

    private StackPane mount(SlotMachine m) {
        var font = javafx.scene.text.Font.loadFont(getClass().getResourceAsStream(
                "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf"), 12).getName();
        var panel = WorkshopPanel.create(m,guns,()->tickets,()->tickets--,()->{},()->{},font);
        var host = new StackPane(panel);
        new Scene(host,1280,720);
        checkLabels(host);
        return host;
    }

    private static void checkLabels(StackPane host) {
        host.applyCss();
        host.layout();
        for (var node : host.lookupAll("*"))
            if (node instanceof Labeled label && label.isVisible()) assertFalse(label.isTextTruncated(),label.getText());
    }

    @Test void restoredSingleTicketClearsBetBeforeEnablingPedal() throws Exception {
        onFx(() -> {
            var m = bind(workshopStrategy(true, 27));
            assertTrue(m.strategy.toggleOverclock(2));
            tickets = 1;
            var restored = bind(restore(m.save()));
            var host = mount(restored);
            assertFalse(restored.strategy.overclock());
            var spin = (Button)host.lookup("#workshop-spin");
            assertFalse(spin.isDisabled());
            spin.fire();
            assertEquals(1, restored.spins());
            host.getChildren().clear();
        });
    }

    @Test void rebateAndHeatStayHiddenUntilReelsSettle() throws Exception {
        onFx(() -> {
            var m = board(37, DOUBLE_LINE_REBATE, 40, 0,1,2,3,4,5,0,1,2);
            assertTrue(m.strategy.toggleOverclock(tickets));
            var host = mount(m);
            var view = (WorkshopSlotView)host.lookup("#workshop-cabinet");
            var count = (Labeled)host.lookup(".workshop-tickets");
            ((Button)host.lookup("#workshop-spin")).fire();
            assertEquals(9, tickets);
            assertEquals("改枪券  8", count.getText());
            assertEquals(40, view.displayedHeat());
            assertEquals(2, view.displayedRebates());
            view.advance(1.2);
            assertEquals("改枪券  9", count.getText());
            assertEquals(50, view.displayedHeat());
            assertEquals(1, view.displayedRebates());
            host.getChildren().clear();
        });
    }

    @Test void strategyPanelRetainsPedalGeometryAndReadableCards() throws Exception {
        onFx(() -> {
            var m=board(17, HOT_FURNACE, 0, 4,4,4,4,WILD,4,4,4,4);
            m.resolveStrategyBoard(true,guns);
            wallet.setCoins(100);
            guns.acquire(TRACER);
            guns.acquire(AIR_FUEL);
            var host = mount(m);
            for (boolean overclock : List.of(false, true)) {
                if (overclock) ((Button)host.lookup("#workshop-overclock")).fire();
                assertEquals(overclock, m.strategy.overclock());
                assertEquals(overclock ? "投入 2 张券" : "投入 1 张券", ((Button)host.lookup("#workshop-spin")).getText());
                for (String tab : List.of("中奖配件","我的配件","熔炉锻造")) {
                    host.lookupAll(".button").stream().map(Button.class::cast)
                            .filter(b->b.getText().startsWith(tab)).findFirst().orElseThrow().fire();
                    checkLabels(host);
                    if (tab.equals("中奖配件")) {
                        var reroll = host.lookupAll(".button").stream().map(Button.class::cast)
                                .filter(b -> b.getText().equals("重摇 4G")).findFirst().orElseThrow();
                        assertTrue(reroll.getStyleClass().contains("workshop-card-secondary"));
                    }
                }
            }
            var frame=host.lookup("#workshop-frame");
            var pedal=host.lookup("#workshop-spin");
            var bet=host.lookup("#workshop-overclock");
            var assembly=host.lookup("#workshop-loadout");
            assertEquals(396,pedal.getLayoutBounds().getWidth());
            assertEquals(44,pedal.getLayoutBounds().getHeight());
            assertEquals(20,pedal.localToScene(pedal.getLayoutBounds()).getMaxY()
                    - assembly.localToScene(assembly.getLayoutBounds()).getMaxY());
            var pedalInFrame=frame.sceneToLocal(pedal.localToScene(pedal.getLayoutBounds()));
            var betInFrame=frame.sceneToLocal(bet.localToScene(bet.getLayoutBounds()));
            assertTrue(betInFrame.getMinX()>=pedalInFrame.getMaxX()+4,
                    "overclock must clear spin pedal: "+betInFrame+" vs "+pedalInFrame);
            assertTrue(betInFrame.getMaxX()<=570,
                    "overclock must clear vertical frame divider at x=574: "+betInFrame);
            assertEquals(44,betInFrame.getHeight(),.01);
            assertEquals(pedalInFrame.getMinY(),betInFrame.getMinY(),.01);
            assertTrue(bet.getStyleClass().contains("workshop-overclock-active"));
            assertEquals(3,host.lookupAll(".workshop-forge-slot").size());
            assertNotNull(host.lookup(".workshop-forge-panel"));
            assertTrue(host.lookupAll(".workshop-forge-item").size()>=2);
            for (String id : List.of("forge-TRACER", "forge-AIR_FUEL", "forge-melt")) {
                ((Button)host.lookup("#"+id)).fire();
                checkLabels(host);
            }
            assertEquals(Theme.FIRE,m.strategy.save().dyedTheme());
            assertSame(host.lookup("#workshop-forge"),host.getScene().getFocusOwner());
            host.getChildren().clear();
        });
    }
}
