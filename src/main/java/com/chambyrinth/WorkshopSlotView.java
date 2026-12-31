package com.chambyrinth;

import javafx.animation.AnimationTimer;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;

import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleConsumer;

/** Stage-one meadow cabinet and its presentation clock. The machine owns all outcomes. */
final class WorkshopSlotView extends Canvas {
    static final int SCALE = 4;
    private static final int ART_WIDTH = 128, ART_HEIGHT = 138;
    static final int WIDTH = ART_WIDTH * SCALE, HEIGHT = ART_HEIGHT * SCALE;
    private static final int WOOD_X = 5, WOOD_Y = 31, WOOD_HEIGHT = 105;
    static final int WOOD_WIDTH = 99;
    static final double WOOD_CENTER_X = (WOOD_X + WOOD_WIDTH / 2.0) * SCALE;
    private static final int CABINET_CENTER_X = 54, MILL_Y = 17;
    private static final int BOARD_X = 23, BOARD_Y = 47, BOARD_W = 62, BOARD_H = 66;
    private static final int LEVER_WALL_X = 104, LEVER_PIVOT_Y = 99;
    private static final int COL = 20 * SCALE, STEP = 21 * SCALE, ICON = 16 * SCALE;
    private static final int WINDOW_X = BOARD_X * SCALE, WINDOW_Y = BOARD_Y * SCALE, WINDOW_H = BOARD_H * SCALE;
    private static final int STRIP_SIZE = 16;
    private static final int[] STOPS = {4, 6, 9};
    private static final int[] INITIAL_SYMBOLS = {0,1,3,2,0,4,4,5,1};
    private static final int[] AIM_LINES = {0,1,2,6,7};
    private static final int ALL_ROWS = 0b111;
    private static final double[] LAUNCH = {.06,.10,.14};
    private static final double[] ARRIVE = {.42,.62};
    private static final double[] LATCH = {.51,.71};
    private static final double ANTICIPATION = .05;
    private static final double SETTLEMENT_PULSE_MARGIN = .046;
    private static final double DRAG_TRAVEL = 41 * SCALE, DRAG_THRESHOLD = .45;
    private static final double CLICK_SLOP = 3;
    private static final PseudoClass WINNING_BEAT = PseudoClass.getPseudoClass("winning-beat");
    private static final PseudoClass JACKPOT_BEAT = PseudoClass.getPseudoClass("jackpot-beat");
    private static final Color[] LIP_SHADOWS = {
            Color.web("#24170e", .59), Color.web("#36271e", .37),
            Color.web("#3e2f23", .22), Color.web("#4b3926", .096)
    };
    private static final Color PAPER = Color.web("#e4dac6");
    private static final Color PAPER_EDGE = Color.web("#d4c8b2");
    private static final Color PAPER_SEAM = Color.web("#a89a84");
    private static final Color RIVER = Color.web("#62bcd6");
    private static final Color[] SYMBOL_COLORS = java.util.Arrays.stream(WeaponMod.Theme.values())
            .map(theme -> Color.web(theme.color)).toArray(Color[]::new);

    private final SlotMachine machine;
    private final VisualOptions options;
    private final Color accent;
    private final Cabinet cabinet;
    private final SlotEffects effects;
    private final GraphicsContext brush = getGraphicsContext2D();
    private final Tooltip rules = new Tooltip();
    private final Image[] icons;
    private final int[][] strips = new int[3][STRIP_SIZE];
    private final int[] showing = new int[9];
    private final int[] result = new int[9];
    private final AnimationTimer timer = new AnimationTimer() {
        @Override public void handle(long now) {
            long current = System.nanoTime();
            long previous = lastPulse;
            lastPulse = current;
            if (previous == 0) return;
            double elapsed = (current - previous) / 1e9;
            // Reserve a pulse for publishing the final reel positions and the enabled prize controls.
            if (spinning && spinAge + elapsed + SETTLEMENT_PULSE_MARGIN >= limit) {
                elapsed = Math.max(elapsed, limit - spinAge);
            }
            advance(elapsed);
        }
    };
    private Runnable spinAction = () -> {};
    private DoubleConsumer revealProgress = age -> {};
    private Runnable settled;
    private Canvas overlay, beamOverlay;
    private Node prizeArea, prizeStatus;
    private List<Node> highlightedPrizes = List.of();
    private boolean highlightedJackpot;
    private List<Integer> winning = List.of();
    private long lastPulse;
    private boolean running, spinning, visualDemo, jackpot;
    private boolean canSpin, hovering, pressing, dragged;
    private int displayedHeat, displayedRebates;
    private int hoveredCell = -1, hoveredNudge = -1;
    private int tickets, locked, aimMask, suspense, dropY;
    private double pressX, pressY, dragLever, leverStart, rebound, reboundStart;
    private double spinAge, limit, rightArrival, celebration = -1;
    private double wheelAngle, wheelSpeed;

    WorkshopSlotView(SlotMachine machine, VisualOptions options, String fontFamily) {
        super(WIDTH, HEIGHT);
        this.machine = machine;
        this.options = options;
        accent = machine.theme == null ? RIVER : Color.web(machine.theme.color);
        cabinet = new Cabinet(fontFamily);
        effects = new SlotEffects(options);
        icons = new Image[machine.theme == null ? WeaponMod.Theme.values().length : 4];
        for (int i = 0; i < icons.length; i++) {
            icons[i] = machine.theme == null ? ModArt.themeIcon(machine.symbolTheme(i))
                    : ModArt.themeSymbolIcon(machine.theme, i);
        }
        setId("workshop-cabinet");
        setFocusTraversable(true);
        setAccessibleText(machine.title());
        brush.setImageSmoothing(false);
        rules.setFont(new Font(fontFamily, 14));
        rules.setStyle("-fx-background-color: rgba(12,24,34,.94); -fx-text-fill: #E2EEF8; "
                + "-fx-border-color: #365280; -fx-border-width: 2; -fx-background-radius: 0; "
                + "-fx-effect: dropshadow(one-pass-box, #050A14, 0, 1, 2, 2);");
        rules.setAutoHide(true);
        sceneProperty().addListener((o, old, next) -> {
            if (next == null) stop();
        });
        setOnMouseMoved(this::mouseMoved);
        setOnMouseExited(event -> {
            hovering = false;
            hoveredCell = -1;
            hoveredNudge = -1;
            updateCursor(false);
            rules.hide();
            draw();
        });
        setOnMousePressed(this::mousePressed);
        setOnMouseDragged(this::mouseDragged);
        setOnMouseReleased(this::mouseReleased);
        refresh(0, false);
    }

    void setSpinAction(Runnable action) { spinAction = action; }

    void setRevealProgress(DoubleConsumer progress) { revealProgress = progress; }

    void bindOverlay(Canvas canvas, Node prizes, Canvas beamCanvas) {
        bindOverlay(canvas, prizes, beamCanvas, null);
    }

    void bindOverlay(Canvas canvas, Node prizes, Canvas beamCanvas, Node status) {
        overlay = canvas;
        beamOverlay = beamCanvas;
        beamOverlay.getGraphicsContext2D().setImageSmoothing(false);
        overlay.setMouseTransparent(true);
        overlay.getGraphicsContext2D().setImageSmoothing(false);
        prizeArea = prizes;
        prizeStatus = status;
    }

    void refresh(int tickets, boolean canSpin) {
        this.tickets = tickets;
        if (!spinning && machine.strategy != null) {
            displayedHeat = machine.strategy.heat();
            displayedRebates = machine.strategy.rebatesLeft();
        }
        this.canSpin = canSpin;
        if (!spinning && !visualDemo) readMachine(showing);
        draw();
    }

    private void readMachine(int[] cells) {
        for (int i = 0; i < cells.length; i++) cells[i] = machine.cell(i);
    }

    void startSpin(int[] before, Runnable onSettled) {
        int[] after = new int[9];
        readMachine(after);
        startReveal(before, after, machine.winningLines(), onSettled);
    }

    void startReveal(int[] before, int[] after, List<Integer> lines, Runnable onSettled) {
        if (spinning) return;
        visualDemo = false;
        beginReveal(before, after, lines, onSettled);
    }

    private void beginReveal(int[] before, int[] after, List<Integer> lines, Runnable onSettled) {
        clearCelebration();
        rules.hide();
        leverStart = dragLever;
        dragLever = 0;
        System.arraycopy(before, 0, showing, 0, showing.length);
        System.arraycopy(after, 0, result, 0, result.length);
        for (int col = 0; col < 3; col++) {
            int[] strip = strips[col];
            int stride = 1 + col;
            for (int i = 0; i < strip.length; i++) {
                strip[i] = (i * stride + col * 2 + i / 3 + machine.spins()) % icons.length;
            }
            for (int row = 0; row < 3; row++) {
                int cell = col + row * 3;
                strip[row] = before[cell];
                strip[Math.floorMod(row - STOPS[col], STRIP_SIZE)] = after[cell];
            }
        }
        winning = List.copyOf(lines);
        jackpot = SlotMachine.isJackpot(after);
        locked = 0;
        aimMask = suspenseMask(after);
        suspense = fullBoardSuspense(after) ? 6 : aimMask == 0 ? 0 : 2;
        rightArrival = suspense == 6 ? .98 : suspense == 2 ? .95 : .84;
        limit = suspense == 6 ? 1.08 : suspense == 2 ? 1.05 : .93;
        spinAge = 0;
        hovering = pressing = false;
        hoveredCell = -1;
        hoveredNudge = -1;
        rebound = 0;
        settled = onSettled;
        spinning = true;
        updateCursor(false);
        wheelSpeed = 12;
        GameSound.WORKSHOP_FEED.play();
        if (running) lastPulse = System.nanoTime();
        runTimer();
        draw();
    }

    static int suspenseMask(int[] cells) {
        int mask = 0;
        for (int line : AIM_LINES) {
            int[] row = SlotMachine.LINES[line];
            int a = row[0], b = row[1];
            if (a % 3 == 2) a = row[2];
            if (SlotMachine.matchingSymbol(cells, a, b) >= 0) mask |= 1 << line;
        }
        return mask;
    }

    static boolean fullBoardSuspense(int[] cells) {
        return SlotMachine.matchingSymbol(cells, 0, 1, 3, 4, 6, 7) >= 0;
    }

    int displayedHeat() { return displayedHeat; }
    int displayedRebates() { return displayedRebates; }

    boolean isSpinning() { return spinning; }

    void previewJackpotForTest() {
        previewJackpotForTest(() -> {});
    }

    void previewJackpotForTest(Runnable onSettled) {
        if (spinning) return;
        int[] board = new int[9];
        java.util.Arrays.fill(board, machine.theme == null ? WeaponMod.Theme.ARC.ordinal() : 0);
        visualDemo = true;
        beginReveal(showing, board, SlotMachine.lines(board), onSettled);
    }

    void dismissCelebration() {
        if (celebration >= 0) {
            effects.stopSpotlight();
            draw();
        }
    }

    void stop() {
        timer.stop();
        running = spinning = visualDemo = pressing = false;
        hoveredCell = -1;
        hoveredNudge = -1;
        lastPulse = 0;
        settled = null;
        rules.hide();
        clearCelebration();
        readMachine(showing);
        dropY = 0;
        rebound = 0;
        draw();
    }

    private void clearCelebration() {
        celebration = -1;
        effects.reset();
        clear(overlay);
        clear(beamOverlay);
        updatePrizeHighlights(List.of(), false);
    }

    private static void clear(Canvas canvas) {
        if (canvas != null) canvas.getGraphicsContext2D().clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
    }

    private void runTimer() {
        if (!running && getScene() != null) {
            running = true;
            lastPulse = System.nanoTime();
            timer.start();
        }
    }

    void advance(double dt) {
        boolean wasSpinning = spinning;
        if (spinning) {
            spinAge = Math.min(limit, spinAge + dt);
            revealProgress.accept(spinAge);
            int next = (spinAge + 1e-9 >= LATCH[0] ? 1 : 0)
                    + (spinAge + 1e-9 >= LATCH[1] ? 1 : 0)
                    + (spinAge + 1e-9 >= limit ? 1 : 0);
            if (next > locked) {
                locked = next;
                GameSound.REEL_LATCH.play();
            }
            if (locked == 3) settle();
        }
        if (celebration >= 0 && !wasSpinning) {
            celebration += dt;
            if (!jackpot && celebration > effects.fadeStart() + 1.05) clearCelebration();
        }
        rebound = Math.max(0, rebound - dt);
        if (spinning || celebration >= 0) {
            double target = spinning ? (spinAge >= LATCH[1] && suspense == 6 ? 27 : 13)
                    : jackpot ? (celebration < 2.4 ? 28 : 10)
                    : winning.size() >= 2 ? 16 : 9;
            wheelSpeed += (target - wheelSpeed) * Math.min(1, dt * 10);
        } else {
            wheelSpeed *= Math.exp(-5 * dt);
        }
        wheelAngle += wheelSpeed * dt;
        if (celebration >= 0) effects.advance(celebration);
        draw();
        if (!spinning && celebration < 0 && rebound == 0 && wheelSpeed < .14) {
            timer.stop();
            running = false;
            lastPulse = 0;
        }
    }

    private void settle() {
        spinning = false;
        System.arraycopy(result, 0, showing, 0, showing.length);
        if (!winning.isEmpty()) {
            effects.begin(winning, jackpot);
            celebration = 0;
        }
        Runnable callback = settled;
        settled = null;
        if (callback != null) callback.run();
    }

    private double lever() {
        if (pressing) return dragLever;
        if (rebound > 0) return reboundStart * Math.pow(rebound / .16, 2);
        if (!spinning) return 0;
        double t = spinAge;
        if (t < .06) return leverStart + (.5 - leverStart) * t / .06;
        if (t < .14) return .5 + .5 * (t - .06) / .08;
        if (t < .24) return 1 - .5 * (t - .14) / .10;
        return .5 * Math.max(0, 1 - (t - .24) / .10);
    }

    static int artX(int x) { return x * SCALE; }
    static int artY(int y) { return y * SCALE; }
    static int cellCenterX(int cell) { return artX(SlotEffects.cellX(cell)); }
    static int cellCenterY(int cell) { return artY(SlotEffects.cellY(cell)); }

    private static boolean book(double x, double y) {
        return x >= artX(71) && x < artX(85) && y >= artY(35) && y < artY(45);
    }

    private static boolean leverArea(double x, double y) {
        return x >= artX(LEVER_WALL_X - 1) && x < WIDTH && y >= artY(66) && y < artY(132);
    }

    private void mouseMoved(MouseEvent event) {
        boolean book = !spinning && book(event.getX(), event.getY());
        hovering = leverArea(event.getX(), event.getY()) && canSpin && !spinning;
        int target = strategyTarget(event.getX(), event.getY());
        hoveredCell = target >= 0 && target < 9 ? target : -1;
        hoveredNudge = target >= 9 ? target - 9 : -1;
        boolean strategyHover = hoveredCell >= 0
                || (hoveredNudge >= 0 && machine.strategy != null && machine.strategy.canNudge());
        updateCursor(book || strategyHover);
        if (book && !rules.isShowing()) showRules(event);
        if (!book) rules.hide();
        draw();
    }

    private void updateCursor(boolean book) {
        setCursor(hovering || book ? Cursor.HAND : Cursor.DEFAULT);
    }

    private void showRules(MouseEvent event) {
        rules.setText(rulesText());
        rules.show(this, event.getScreenX() + 12, event.getScreenY() + 14);
    }

    String rulesText() {
        if (machine.guidedWorkshop()) return "练习配装  ·  " + machine.lessonRecipe().title
                + "\n" + machine.lessonRecipe().recipe()
                + "\n三枚相同图案连成一线，获得一件配件。"
                + "\n未装完的配件会保留，按 E 重开练习机可继续安装。"
                + "\n正式工坊还能锁格、拨轮和锻造。";
        return "奖池  " + machine.pool() + "\n横、竖或斜向连成三个相同符号，每条线出一件配件。"
                + "\n已转 " + machine.spins() + " 次，可抽 " + poolSize + " 种配件，可重复获得"
                + "\n每把枪独立配装，卸下的配件可装到另一把枪。"
                + (machine.strategy == null ? "" : "\n点击格子锁定，最多三格。下转扣 3 / 7 / 12 金，随后解锁。"
                    + "\n先拨后锁：每转可上下循环一列，新增连线即时发奖。"
                    + "\n炉温满后下转出现百搭晶芯。过载花两券，保底两线，顶级权重翻倍。"
                    + "\n九宫同系改发三槽套装并返两券。每件奖品可花 4 金重摇一次。")
                + (machine.guaranteed() ? "\n下一转保底三连" : "")
                + (machine.freeMachine() ? "\n免费剩余 " + machine.freeSpinsLeft() + " 次" : "");
    }

    private int poolSize;
    private java.util.function.IntConsumer lockAction;
    private java.util.function.BiConsumer<Integer, Integer> nudgeAction;

    void strategyActions(java.util.function.IntConsumer lock, java.util.function.BiConsumer<Integer,Integer> nudge) {
        lockAction = lock;
        nudgeAction = nudge;
    }

    private int strategyTarget(double x, double y) {
        if (machine.strategy == null || machine.guidedWorkshop() || spinning || visualDemo || machine.spins() == 0) return -1;
        for (int col = 0; col < 3; col++) {
            double dx = x - WINDOW_X - col * STEP;
            if (dx < 0 || dx >= COL) continue;
            if (y >= 460 && y < 500) return 9 + 2 * col + (dx < 40 ? 0 : 1);
            for (int row = 0; row < 3; row++) {
                int cell = row * 3 + col;
                if (Math.abs(y - cellCenterY(cell)) < 40) return cell;
            }
        }
        return -1;
    }

    void showNudge(List<Integer> newLines) {
        clearCelebration();
        readMachine(showing);
        winning = newLines;
        jackpot = machine.isJackpot();
        if (!winning.isEmpty()) {
            effects.begin(winning, jackpot);
            celebration = 0;
            runTimer();
        }
        draw();
    }


    void setPoolSize(int count) { poolSize = count; }

    private void mousePressed(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) return;
        if (spinning) {
            event.consume();
            return;
        }
        if (book(event.getX(), event.getY())) {
            if (!rules.isShowing()) showRules(event);
            event.consume();
            return;
        }
        int target = strategyTarget(event.getX(), event.getY());
        if (target >= 0 && lockAction != null) {
            if (target < 9) lockAction.accept(target);
            else nudgeAction.accept((target - 9) / 2, (target - 9) % 2 == 0 ? -1 : 1);
            event.consume();
            return;
        }
        if (!leverArea(event.getX(), event.getY()) || !canSpin) {
            dismissCelebration();
            return;
        }
        requestFocus();
        pressing = true;
        dragged = false;
        pressX = event.getX();
        pressY = event.getY();
        dragLever = 0;
        event.consume();
    }

    private void mouseDragged(MouseEvent event) {
        if (!pressing || !event.isPrimaryButtonDown()) return;
        double delta = event.getY() - pressY;
        dragged |= movedBeyondClick(event);
        dragLever = Math.clamp(delta / DRAG_TRAVEL, 0, 1);
        if (dragLever > DRAG_THRESHOLD) {
            dragLever = DRAG_THRESHOLD;
            pressing = false;
            spinAction.run();
        }
        draw();
        event.consume();
    }

    private void mouseReleased(MouseEvent event) {
        if (!pressing || event.getButton() != MouseButton.PRIMARY) return;
        pressing = false;
        if (!dragged && !movedBeyondClick(event) && leverArea(event.getX(), event.getY())) {
            spinAction.run();
        } else {
            reboundStart = dragLever;
            dragLever = 0;
            rebound = .16;
            runTimer();
            draw();
        }
        event.consume();
    }

    private boolean movedBeyondClick(MouseEvent event) {
        return Math.abs(event.getX() - pressX) > CLICK_SLOP || Math.abs(event.getY() - pressY) > CLICK_SLOP;
    }

    private double intensity(VisualOptions.Channel channel) {
        return options == null ? channel.initial : options.get(channel);
    }

    private void draw() {
        brush.clearRect(0, 0, WIDTH, HEIGHT);
        boolean celebrated = celebration >= 0;
        int warning = spinning && locked == 2 ? suspense : 0;
        double lever = lever();
        dropY = lever >= .72 ? 2 : lever >= .45 ? 1 : 0;
        double shake = intensity(VisualOptions.Channel.SHAKE);
        int jackpotShake = celebrated && jackpot && celebration < .14
                ? (int) Math.round(2 * shake * Math.sin(celebration * 175)) : 0;
        double electricShake = celebrated && !jackpot ? effects.electricShake(celebration, shake) : 0;
        int aimRows = warning == 6 ? ALL_ROWS : warning == 2 ? aimMask & ALL_ROWS : 0;

        effects.drawBehind(brush, celebration, jackpot, warning);
        brush.save();
        brush.scale(SCALE, SCALE);
        cabinet.overclock = machine.strategy != null && machine.strategy.overclock();
        cabinet.draw(brush, jackpotShake + electricShake, dropY, wheelAngle, lever, hovering,
                machine.theme == null ? null : accent,
                celebrated ? 3 : locked, warning, celebrated ? celebration : spinAge,
                celebrated && jackpot, celebrated, tickets, machine.freeMachine(),
                machine.freeSpinsLeft(), machine.guaranteed(), intensity(VisualOptions.Channel.FLASH),
                aimRows, effects.winningRows(celebration, jackpot), spinning ? spinAge : -1,
                intensity(VisualOptions.Channel.LIGHT));
        brush.restore();

        brush.save();
        brush.translate((jackpotShake + electricShake) * SCALE, dropY * SCALE);
        drawReels(false);
        effects.drawBoard(brush, celebration, spinAge, jackpot, warning, aimMask, accent);
        if (celebrated) drawReels(true);
        if (celebrated && !jackpot) effects.drawElectric(brush, celebration,
                machine.theme == null ? null : accent, intensity(VisualOptions.Channel.LIGHT));
        effects.drawFront(brush, celebration, jackpot, warning == 6, wheelAngle, wheelSpeed, accent);
        brush.restore();
        if (machine.strategy != null && !machine.guidedWorkshop()) WorkshopBrass.draw(brush, machine, rules.getFont().getFamily(),
                spinning || visualDemo, displayedHeat, displayedRebates, hoveredCell, hoveredNudge);
        if (celebrated) drawPrizeCues(brush);
        drawOverlay();
    }

    // Sample the settlement clock directly so closing the panel leaves no running nodes.
    void drawPrizeCues(GraphicsContext brush) {
        if (jackpot) {
            drawCue(brush,"ui/confetti",WOOD_CENTER_X,84,220,1.3,.85);
        } else if (winning.size() >= 3) {
            drawCue(brush,"pickups/collect-burst",48,150,82,.42,.80);
            drawCue(brush,"pickups/collect-burst",388,150,82,.42,.80);
        } else if (winning.size() == 2) {
            drawCue(brush,"impacts/parry",WOOD_CENTER_X,84,84,.32,.75);
        }
    }

    private void drawCue(GraphicsContext brush,String id,double x,double y,double width,double duration,double opacity) {
        double alpha = opacity * intensity(VisualOptions.Channel.PARTICLES);
        if (celebration < 0 || celebration >= duration || alpha <= 0) return;
        var strip = PixelFxLayer.strip(id);
        int index = (int)(celebration / duration * strip.frames().length);
        var frame = strip.frames()[Math.clamp(index,0,strip.frames().length-1)];
        double height = width * frame.getHeight() / frame.getWidth();
        brush.save();
        brush.setGlobalAlpha(alpha);
        brush.drawImage(strip.image(),frame.getMinX(),frame.getMinY(),frame.getWidth(),frame.getHeight(),
                x-width/2,y-height/2,width,height);
        brush.restore();
    }

    private void drawReels(boolean iconsOnly) {
        for (int col = 0; col < 3; col++) {
            int x = WINDOW_X + col * STEP;
            double offset = spinning ? reelOffset(col) : 0;
            int aligned = SCALE * (int) Math.round(offset / SCALE);
            int whole = Math.floorDiv(aligned, STEP);
            int yShift = Math.floorMod(aligned, STEP);
            boolean moving = spinning && col >= locked && spinAge >= LAUNCH[col] + ANTICIPATION
                    && spinAge < (col == 2 ? rightArrival : ARRIVE[col]);
            brush.save();
            brush.beginPath();
            brush.rect(x, WINDOW_Y, COL, WINDOW_H);
            brush.clip();
            if (!iconsOnly) {
                brush.setFill(PAPER);
                brush.fillRect(x, WINDOW_Y, COL, WINDOW_H);
                brush.setFill(PAPER_EDGE);
                brush.fillRect(x, WINDOW_Y, SCALE, WINDOW_H);
                brush.fillRect(x + COL - SCALE, WINDOW_Y, SCALE, WINDOW_H);
            }
            for (int row = -1; row < 4; row++) {
                int y = WINDOW_Y + SCALE + row * STEP + yShift;
                int cell = row * 3 + col;
                if (!iconsOnly) {
                    brush.setFill(PAPER_SEAM);
                    brush.fillRect(x, y + STEP - SCALE, COL, SCALE);
                }
                if ((!spinning && (row < 0 || row > 2)) || (celebration >= 0 && !iconsOnly)) continue;
                int symbol = spinning ? strips[col][Math.floorMod(row - whole, STRIP_SIZE)] : showing[cell];
                if (symbol < 0) symbol = INITIAL_SYMBOLS[(Math.floorMod(row, 3) * 3 + col)] % icons.length;
                int lift = iconsOnly ? effects.iconLift(cell, celebration, jackpot) : 0;
                if (moving) {
                    brush.setFill(accentForSymbol(symbol));
                    brush.setGlobalAlpha(.28);
                    brush.fillRect(x + 3 * SCALE, y - 4 * SCALE, SCALE, 13 * SCALE);
                    brush.fillRect(x + 14 * SCALE, y + SCALE, SCALE, 17 * SCALE);
                    brush.setGlobalAlpha(1);
                }
                if (symbol == SlotMachine.WILD) WorkshopBrass.wild(brush, x + 8, y + 8 - lift);
                else brush.drawImage(icons[symbol], x + 2 * SCALE, y + 2 * SCALE - lift, ICON, ICON);
            }
            if (!iconsOnly) {
                for (int i = 0; i < LIP_SHADOWS.length; i++) {
                    brush.setFill(LIP_SHADOWS[i]);
                    brush.fillRect(x, WINDOW_Y + i * 2 * SCALE, COL, 2 * SCALE);
                    brush.fillRect(x, WINDOW_Y + WINDOW_H - (i + 1) * 2 * SCALE, COL, 2 * SCALE);
                }
                if (spinning && col < locked) {
                    double end = col == 2 ? limit : LATCH[col];
                    double flash = 1 - (spinAge - end) / .06;
                    if (flash > 0) {
                        brush.setGlobalAlpha(flash * intensity(VisualOptions.Channel.FLASH) * .63);
                        brush.setFill(accent);
                        brush.fillRect(x, WINDOW_Y, COL, WINDOW_H);
                        brush.setGlobalAlpha(1);
                    }
                }
            }
            brush.restore();
        }
    }

    private Color accentForSymbol(int symbol) { return symbol == SlotMachine.WILD ? Color.GOLD : machine.theme == null ? SYMBOL_COLORS[symbol] : accent; }

    private double reelOffset(int col) {
        double t = spinAge - LAUNCH[col];
        if (t <= 0) return 0;
        if (t < ANTICIPATION) return -3 * SCALE * Math.sin(Math.PI * t / ANTICIPATION);
        int distance = STOPS[col] * STEP;
        double arrival = col == 2 ? rightArrival : ARRIVE[col];
        if (spinAge < arrival) {
            double travel = (spinAge - LAUNCH[col] - ANTICIPATION) / (arrival - LAUNCH[col] - ANTICIPATION);
            boolean warning = col == 2 && suspense > 0;
            double slowStart = warning ? (.71 - LAUNCH[col] - ANTICIPATION)
                    / (arrival - LAUNCH[col] - ANTICIPATION) : .76;
            int slowDistance = warning ? STEP * 2 : STEP;
            return travel <= slowStart ? travel / slowStart * (distance - slowDistance)
                    : distance - slowDistance * Math.pow((1 - travel) / (1 - slowStart), 1.6);
        }
        double end = col == 2 ? limit : LATCH[col];
        double settle = Math.clamp((spinAge - arrival) / (end - arrival), 0, 1);
        return distance + 3 * SCALE * Math.sin(settle * Math.PI) * (1 - .16 * settle);
    }

    private void drawOverlay() {
        if (celebration < 0 || overlay == null || overlay.getScene() == null || prizeArea == null) return;
        Point2D origin = localToScene(0, 0);
        Point2D slot = origin == null ? null : overlay.sceneToLocal(origin);
        clear(beamOverlay);
        // A resize or window close can temporarily make the scene transform non-invertible.
        if (slot == null) {
            clear(overlay);
            updatePrizeHighlights(List.of(), false);
            return;
        }
        effects.drawOverlay(overlay.getGraphicsContext2D(), overlay.getWidth(), overlay.getHeight(),
                slot.getX(), slot.getY(), celebration, jackpot);

        if (!effects.hasBeam(celebration, jackpot) || !prizeArea.isVisible()
                || intensity(VisualOptions.Channel.LIGHT) == 0) {
            updatePrizeHighlights(List.of(), false);
            return;
        }
        Node viewport = prizeArea instanceof ScrollPane ? prizeArea.lookup(".viewport") : prizeArea;
        if (viewport == null) viewport = prizeArea;
        Bounds visible = viewport.localToScene(viewport.getLayoutBounds());
        if (visible == null || visible.isEmpty() || visible.getHeight() <= 0) {
            updatePrizeHighlights(List.of(), false);
            return;
        }
        List<Node> cards = prizeArea.lookupAll(".workshop-prize-card").stream()
                .filter(Node::isVisible)
                .filter(card -> card.getUserData() instanceof SlotMachine.Prize prize
                        && prize.spin() == machine.spins())
                .sorted(Comparator.comparingDouble(card -> card.localToScene(card.getLayoutBounds()).getMinY()))
                .toList();
        Color theme = machine.theme == null ? null : accent;
        GraphicsContext beam = beamOverlay.getGraphicsContext2D();
        var active = new java.util.ArrayList<Node>();
        if (jackpot && visualDemo) {
            Point2D target = beamOverlay.sceneToLocal(visible.getCenterX(), visible.getMinY() + 75);
            if (target == null) {
                updatePrizeHighlights(List.of(), false);
                return;
            }
            effects.drawJackpotBeam(beam, target, celebration, theme);
        } else if (jackpot) {
            for (Node card : cards) {
                Point2D target = prizeTarget(card, visible);
                if (target == null) continue;
                effects.drawJackpotBeam(beam, target, celebration, theme);
                active.add(card);
                break;
            }
        } else {
            for (Node card : cards) {
                var prize = (SlotMachine.Prize) card.getUserData();
                int beat = winning.indexOf(prize.line());
                if (beat < 0 || !effects.beamAt(celebration, beat)) continue;
                Point2D target = prizeTarget(card, visible);
                if (target == null) continue;
                effects.drawPrizeBeam(beam, target, celebration, beat, theme);
                active.add(card);
            }
        }
        if (prizeStatus != null && (!active.isEmpty() || visualDemo)) active.add(prizeStatus);
        updatePrizeHighlights(active, jackpot);
    }

    private void updatePrizeHighlights(List<Node> active, boolean jackpot) {
        var previous = highlightedJackpot ? JACKPOT_BEAT : WINNING_BEAT;
        var next = jackpot ? JACKPOT_BEAT : WINNING_BEAT;
        for (Node node : highlightedPrizes) {
            if (previous != next || !active.contains(node)) node.pseudoClassStateChanged(previous, false);
        }
        for (Node node : active) {
            if (previous != next || !highlightedPrizes.contains(node)) node.pseudoClassStateChanged(next, true);
        }
        highlightedPrizes = active;
        highlightedJackpot = jackpot;
    }

    private Point2D prizeTarget(Node node, Bounds viewport) {
        Bounds card = node.localToScene(node.getLayoutBounds());
        if (card == null) return null;
        double top = Math.max(card.getMinY(), viewport.getMinY());
        double bottom = Math.min(card.getMaxY(), viewport.getMaxY());
        return top < bottom ? beamOverlay.sceneToLocal(card.getCenterX(), (top + bottom) / 2) : null;
    }

    /** An illustration, not a spin: no live SlotMachine, counters or payout RNG. */
    static void drawLesson(GraphicsContext g, String font, MillStory.Picture picture) {
        boolean hive = picture == MillStory.Picture.HIVE;
        boolean match = picture == MillStory.Picture.LINE;
        g.save();
        g.scale(2, 2);
        new Cabinet(font).draw(g, 0, 0, match ? .5 : 0, match ? .85 : 0, false,
                hive ? Color.web(WeaponMod.Theme.HIVE.color) : null, 3, 0, 0, false, match,
                match ? 2 : 3, hive, hive ? 3 : 0, false, 0, 0, match ? 2 : 0, -1, 0);
        g.restore();
        drawLessonReels(g, picture, match ? 0 : 12);
    }

    static void drawLessonReels(GraphicsContext g, MillStory.Picture picture, int tick) {
        var themes = WeaponMod.Theme.values();
        g.save();
        g.scale(2, 2);
        for (int i = 0; i < 9; i++) {
            int col = i % 3, row = i / 3;
            int x = BOARD_X + col * 21, y = BOARD_Y + 1 + row * 21;
            boolean rolling = tick < 6 + col * 3;
            boolean aligned = !rolling && picture == MillStory.Picture.LINE && row == 1;
            g.setFill(aligned ? Color.web("#FFE080") : PAPER);
            g.fillRect(x, y, 20, 20);
            int symbol = (INITIAL_SYMBOLS[i] + (rolling ? tick : 0)) % themes.length;
            var theme = aligned ? WeaponMod.Theme.HIVE : themes[symbol];
            var icon = picture == MillStory.Picture.HIVE ? ModArt.themeSymbolIcon(WeaponMod.Theme.HIVE, symbol)
                    : ModArt.themeIcon(theme);
            g.drawImage(icon, x + 2, y + 2, 16, 16);
        }
        g.restore();
    }

    /** The meadow machine is laid out in whole art pixels, then drawn at an integer scale. */
    private static final class Cabinet {
        private static final Color OUT = Color.web("#1E1410");
        private static final Color WD0 = Color.web("#342218");
        private static final Color WD1 = Color.web("#4C3323");
        private static final Color WD2 = Color.web("#6A4931");
        private static final Color WD3 = Color.web("#8A6242");
        private static final Color WD4 = Color.web("#A87E56");
        private static final Color GRS0 = Color.web("#2E542A");
        private static final Color GRS1 = Color.web("#52863A");
        private static final Color GRS2 = Color.web("#84B652");
        private static final Color RIV0 = Color.web("#367690");
        private static final Color RIV1 = Color.web("#62BCD6");
        private static final Color RIV2 = Color.web("#CCF8FF");
        private static final Color IRN0 = Color.web("#343A40");
        private static final Color IRN1 = Color.web("#5E6872");
        private static final Color IRN2 = Color.web("#94A0AC");
        private static final Color IRN3 = Color.web("#D4E0EA");
        private static final Color ROPE0 = Color.web("#7C623E");
        private static final Color ROPE1 = Color.web("#BA9A66");
        private static final Color ROPE2 = Color.web("#DABE86");
        private static final Color WHT0 = Color.web("#B0802A");
        private static final Color WHT1 = Color.web("#E4B64A");
        private static final Color WHT2 = Color.web("#FCE07E");
        private static final Color PIPE0 = Color.web("#383E44");
        private static final Color PIPE1 = Color.web("#78808A");
        private static final Color PIPE2 = Color.web("#BCC4CE");
        private static final Color PIPE3 = Color.web("#F0F6FA");
        private static final Color RUB0 = Color.web("#3A0E12");
        private static final Color RUB1 = Color.web("#6C181C");
        private static final Color RUB2 = Color.web("#A2282A");
        private static final Color RUB3 = Color.web("#D24A44");
        private static final Color RUB4 = Color.web("#F68A7C");
        private static final Color PPR0 = Color.web("#A89A84");
        private static final Color PPR1 = Color.web("#D4C8B2");
        private static final Color PPR2 = Color.web("#E4DAC6");
        private static final Color GLD0 = Color.web("#A25C12");
        private static final Color GLD1 = Color.web("#EEB026");
        private static final Color GLD2 = Color.web("#FFE262");
        private static final Color GLD3 = Color.web("#FFFCD6");
        private static final Color ELECTRIC = Color.web("#58E6FF");
        private static final Color BOOK = Color.web("#FAF8EE");
        private static final Color SOCKET = Color.web("#100E0D");
        private static final Color[] ROPE = {ROPE2, ROPE0, ROPE1, ROPE1};
        private static final Color[] FOIL = {
                RIV2, Color.web("#94F9B8"), GLD2, Color.web("#FFA7D0"), Color.web("#BC9FFF")
        };
        private static final Color[] BALL = {RUB0, RUB1, RUB2, RUB3, RUB4};
        private static final int[] BALL_EDGE = {5, 3, 2, 1, 1, 0, 0, 0, 0, 1, 1, 2, 3, 5};

        private boolean overclock;
        private final javafx.scene.text.Font type;
        private final int[][] wheelPixels = new int[32][];

        Cabinet(String fontFamily) {
            type = javafx.scene.text.Font.font(fontFamily, 7);
            for (int i = 0; i < wheelPixels.length; i++) {
                wheelPixels[i] = wheelMask(i * Math.TAU / wheelPixels.length);
            }
        }

        void draw(GraphicsContext g, double shakeX, int dropY, double wheelAngle, double lever,
                  boolean hover, Color accent, int locked, int suspense, double age, boolean jackpot,
                  boolean win, int tickets, boolean free, int freeLeft, boolean guaranteed, double flash,
                  int aimRows, int winningRows, double spinAge, double light) {
            Color themed = accent == null ? RIV1 : accent;
            int beat = (int) (age * 15);
            drawRope(g, 19, shakeX, dropY);
            drawRope(g, 88, shakeX, dropY);
            g.save();
            g.translate(shakeX, dropY);
            Color axle = accent != null ? themed : jackpot ? GLD2
                    : win ? FOIL[Math.floorMod(beat / 2, FOIL.length)] : suspense > 0 ? WHT2 : RIV1;
            drawWheel(g, wheelAngle, axle, jackpot, win, suspense > 0);
            drawWood(g, jackpot, beat, dropY);
            drawTopControls(g, axle, themed, beat, suspense, jackpot, win, tickets, free, freeLeft, guaranteed);
            drawRowLamps(g, aimRows, winningRows, spinAge, jackpot, suspense > 0, flash, light);
            drawLatches(g, locked, accent, suspense, beat, jackpot, win);
            drawLever(g, lever, hover, jackpot, flash);
            g.restore();
        }

        private static void drawRope(GraphicsContext g, int x, double shake, int drop) {
            int bottom = 23 + drop;
            for (int y = 0; y <= bottom; y++) {
                int at = x + (int) Math.round(shake * y / bottom);
                px(g, at, y, 2, 1, ROPE[y % ROPE.length]);
                if (y % 6 == 4) px(g, at + 1, y, 1, 1, ROPE0);
            }
        }

        private static int[] wheelMask(double angle) {
            int width = 33;
            int[] mask = new int[width * width];
            double cos = Math.cos(angle), sin = Math.sin(angle);
            for (int y = -16; y <= 16; y++) {
                for (int x = -16; x <= 16; x++) {
                    double rx = x * cos + y * sin;
                    double ry = y * cos - x * sin;
                    double radius = Math.hypot(rx, ry);
                    int value = 0;
                    if (radius <= 14 && radius >= 8) {
                        value = radius >= 13 || radius <= 9 ? 1 : y < 1 ? 3 : 2;
                    }
                    if (radius < 10 && Math.min(Math.abs(rx), Math.abs(ry)) <= 1.25) value = 2;
                    // Each paddle is a short plank across the wheel's rim.
                    double spoke = Math.atan2(ry, rx) / (Math.PI / 4);
                    double tangent = radius * Math.sin((spoke - Math.rint(spoke)) * Math.PI / 4);
                    if (radius >= 11 && radius <= 16 && Math.abs(tangent) <= 2) {
                        value = radius >= 15.3 || Math.abs(tangent) > 1.45 ? 1 : radius >= 14 ? 4 : 3;
                    }
                    mask[(y + 16) * width + x + 16] = value;
                }
            }
            return mask;
        }

        private void drawWheel(GraphicsContext g, double angle, Color axle, boolean jackpot,
                               boolean win, boolean alert) {
            int step = Math.floorMod((int) Math.round(angle * wheelPixels.length / Math.TAU), wheelPixels.length);
            int[] mask = wheelPixels[step];
            Color[] tones = jackpot ? new Color[]{null, WD0, GLD0, GLD1, GLD2}
                    : new Color[]{null, OUT, WD2, WD3, WD4};
            for (int y = 0; y < 33; y++) {
                for (int x = 0; x < 33;) {
                    int index = mask[y * 33 + x];
                    int end = x + 1;
                    while (end < 33 && mask[y * 33 + end] == index) end++;
                    if (index != 0) px(g, CABINET_CENTER_X - 16 + x, MILL_Y - 16 + y, end - x, 1, tones[index]);
                    x = end;
                }
            }
            for (int direction = -1; direction <= 1; direction += 2) {
                Color wheat = alert || jackpot ? GLD2 : WHT1;
                for (int stalk = 0; stalk < 3; stalk++) {
                    int base = CABINET_CENTER_X + direction * (15 + 6 * stalk);
                    for (int grain = 0; grain < 8; grain++) {
                        int x = base + direction * (grain * 3 / 4);
                        int y = MILL_Y + 5 - grain + stalk;
                        px(g, x, y, 1, 2, WHT0);
                        if (grain % 2 == 0) {
                            px(g, Math.min(x, x + direction), y - 1, 2, 2, wheat);
                            px(g, x + direction, y - 1, 1, 1, WHT2);
                        } else {
                            px(g, x - direction, y, 1, 1, WHT1);
                        }
                    }
                }
            }
            px(g, CABINET_CENTER_X - 6, MILL_Y - 5, 12, 13, OUT);
            px(g, CABINET_CENTER_X - 5, MILL_Y - 4, 10, 11, jackpot ? GLD0 : IRN0);
            px(g, CABINET_CENTER_X - 4, MILL_Y - 4, 8, 1, jackpot ? GLD2 : IRN2);
            px(g, CABINET_CENTER_X - 3, MILL_Y - 2, 7, 7, jackpot ? GLD1 : RIV0);
            px(g, CABINET_CENTER_X - 2, MILL_Y - 2, 5, 6, axle);
            px(g, CABINET_CENTER_X - 2, MILL_Y - 1, 3, 2, jackpot ? GLD3 : RIV2);
            px(g, CABINET_CENTER_X + 2, MILL_Y + 1, 1, 3, axle.deriveColor(0, 1, .78, 1));
            if (win) {
                int length = jackpot ? 9 : 5;
                px(g, CABINET_CENTER_X - length, MILL_Y, 2 * length + 1, 1, GLD3);
                px(g, CABINET_CENTER_X, MILL_Y - length, 1, 2 * length + 1, GLD3);
                px(g, CABINET_CENTER_X - 1, MILL_Y - 1, 3, 3, Color.WHITE);
                if (jackpot) {
                    for (int i = -4; i <= 4; i++) {
                        px(g, CABINET_CENTER_X + i, MILL_Y + i, 1, 1, GLD2);
                        px(g, CABINET_CENTER_X + i, MILL_Y - i, 1, 1, GLD2);
                    }
                }
            }
        }

        private static void drawWood(GraphicsContext g, boolean jackpot, int beat, int drop) {
            int innerWidth = WOOD_WIDTH - 2;
            int innerHeight = WOOD_HEIGHT - 2 - drop;
            int baseY = WOOD_Y + innerHeight;
            px(g, WOOD_X, WOOD_Y, WOOD_WIDTH, WOOD_HEIGHT - drop, OUT);
            px(g, WOOD_X + 1, WOOD_Y + 1, innerWidth, innerHeight, WD1);
            px(g, 8, 33, 93, 12, WD2);
            px(g, 8, 33, 93, 1, WD3);
            px(g, 8, 126, 93, 3, WD2);
            px(g, 9, 131, 16, 1, WD0);
            px(g, 79, baseY - 2, 20, 1, WD0);
            drawWing(g, 8, 20, false, jackpot);
            drawWing(g, 89, 87, true, jackpot);

            px(g, BOARD_X - 1, BOARD_Y - 1, BOARD_W + 2, BOARD_H + 2, OUT);
            for (int col = 0; col < 3; col++) {
                int x = BOARD_X + 21 * col;
                px(g, x, BOARD_Y, 20, BOARD_H, PPR1);
                px(g, x + 2, BOARD_Y, 16, BOARD_H, PPR2);
                for (int row = 1; row <= 2; row++) px(g, x, BOARD_Y + 1 + row * 21, 20, 1, PPR0);
            }

            if (jackpot) {
                int left = WOOD_X + 1, right = WOOD_X + WOOD_WIDTH - 2;
                px(g, left, WOOD_Y + 1, innerWidth, 1, GLD2);
                px(g, left, baseY, innerWidth, 1, GLD2);
                px(g, left, WOOD_Y + 1, 1, innerHeight, GLD1);
                px(g, right, WOOD_Y + 1, 1, innerHeight, GLD1);
                for (int i = 0; i < 5; i++) {
                    int offset = Math.floorMod(beat + 19 * i, innerWidth - 1);
                    px(g, left + offset, WOOD_Y + 1, 2, 1, GLD3);
                    px(g, right - offset, baseY, 1, 1, GLD3);
                }
            }

            px(g, 3, 21, 103, 10, OUT);
            px(g, 5, 22, 99, 8, WD2);
            px(g, 6, 22, 97, 1, jackpot ? GLD2 : WD4);
            px(g, 6, 23, 97, 1, WD3);
            px(g, 11, 25, 28, 1, WD1);
            px(g, 42, 26, 23, 1, WD1);
            px(g, 70, 25, 23, 1, WD1);
            px(g, 14, 28, 27, 1, WD1);
            px(g, 73, 28, 18, 1, WD1);
            px(g, 6, 29, 97, 1, WD0);
            ironCap(g, 1, 22, jackpot);
            ironCap(g, 98, 22, jackpot);
            vine(g, 19, 22, 1);
            vine(g, 36, 22, 1);
            vine(g, 73, 22, -1);
            vine(g, 89, 22, -1);
        }

        private static void drawWing(GraphicsContext g, int sideX, int pillarX, boolean right, boolean jackpot) {
            px(g, sideX, 46, 12, 80, WD0);
            px(g, sideX + 1, 47, 10, 77, WD1);
            px(g, sideX + 1, 47, 1, 77, WD2);
            px(g, sideX + 10, 48, 1, 75, OUT);
            px(g, pillarX - 1, 44, 4, 85, WD0);
            px(g, pillarX, 45, 2, 83, WD2);
            px(g, pillarX + (right ? 1 : 0), 46, 1, 81, WD3);
            int bandX = right ? 89 : 8;
            for (int y = 46; y <= 124; y += 78) {
                px(g, bandX - 1, y, 14, 4, OUT);
                px(g, bandX, y + 1, 12, 2, jackpot ? GLD0 : IRN1);
                px(g, bandX + 1, y + 1, 10, 1, jackpot ? WHT2 : IRN2);
                px(g, bandX + 2, y + 1, 1, 1, jackpot ? GLD3 : IRN3);
                px(g, bandX + 10, y + 1, 1, 1, jackpot ? GLD3 : IRN3);
            }
            int ropeX = right ? 105 : 3;
            sideTie(g, ropeX, 42, right);
            sideTie(g, ropeX, 57, right);
            sideTie(g, ropeX, 108, right);
            int mossX = right ? 97 : 9;
            px(g, mossX, 125, 2, 2, GRS0);
            px(g, mossX + 1, 125, 2, 1, GRS2);
            px(g, mossX + 2, 126, 2, 1, GRS1);
        }

        private static void sideTie(GraphicsContext g, int x, int y, boolean flip) {
            int dir = flip ? -1 : 1;
            for (int step = 0; step < 5; step++) {
                int dx = x + step * dir;
                px(g, dx, y + step / 2, 1, 2, ROPE0);
                px(g, dx, y + step / 2, 1, 1, step == 2 ? ROPE2 : ROPE1);
            }
        }

        private static void ironCap(GraphicsContext g, int x, int y, boolean gold) {
            px(g, x + 1, y, 8, 9, OUT);
            px(g, x, y + 1, 10, 7, OUT);
            px(g, x + 1, y + 1, 8, 7, gold ? GLD0 : IRN0);
            px(g, x + 2, y + 1, 6, 1, gold ? GLD2 : IRN3);
            px(g, x + 1, y + 2, 2, 5, gold ? GLD1 : IRN1);
            px(g, x + 2, y + 2, 2, 1, gold ? GLD2 : IRN2);
            px(g, x + 2, y + 3, 1, 1, gold ? GLD3 : IRN3);
            px(g, x + 6, y + 5, 2, 1, gold ? GLD2 : IRN2);
            px(g, x + 6, y + 6, 1, 1, gold ? GLD3 : IRN3);
        }

        private static void vine(GraphicsContext g, int x, int y, int dir) {
            for (int i = 0; i < 8; i++) {
                int at = x + dir * (i / 3);
                px(g, at, y + i, 1, 1, GRS0);
                if (i % 3 == 1) px(g, at - dir, y + i, 1, 1, GRS1);
                if (i % 3 == 2) px(g, at, y + i, 1, 1, GRS2);
            }
        }

        private static void drawRowLamps(GraphicsContext g, int aimRows, int winningRows, double spinAge,
                                         boolean jackpot, boolean warning, double flash, double light) {
            int chase = spinAge < 0 ? -1 : (int) (spinAge * 10) % 3;
            double glow = Math.clamp(light / VisualOptions.Channel.LIGHT.initial, 0, 1);
            for (int row = 0; row < 3; row++) {
                int bit = 1 << row;
                Color core = RIV1, shine = RIV2;
                if ((winningRows & bit) != 0) {
                    core = jackpot ? GLD2 : ELECTRIC;
                    shine = jackpot ? GLD3 : Color.WHITE;
                } else if ((aimRows & bit) != 0) {
                    boolean bright = ((int) (spinAge * 24) & 1) == 0;
                    core = GLD2.interpolate(GLD3, bright ? Math.clamp(flash, 0, 1) : 0);
                    shine = GLD3;
                } else if (row == chase && !warning) {
                    core = GLD1;
                    shine = GLD2;
                }
                int y = 53 + 21 * row;
                Color litCore = RIV1.interpolate(core, glow);
                Color litShine = RIV2.interpolate(shine, glow);
                drawRowLamp(g, 11, y, litCore, litShine);
                drawRowLamp(g, 92, y, litCore, litShine);
            }
        }

        private static void drawRowLamp(GraphicsContext g, int x, int y, Color core, Color shine) {
            px(g, x + 1, y, 7, 11, OUT);
            px(g, x, y + 1, 9, 9, OUT);
            px(g, x + 1, y + 1, 7, 9, IRN0);
            px(g, x + 1, y + 1, 7, 1, IRN2);
            px(g, x + 2, y + 2, 1, 7, IRN1);
            px(g, x + 3, y + 2, 3, 7, RIV0);
            px(g, x + 3, y + 3, 3, 5, core);
            px(g, x + 3, y + 3, 2, 2, shine);
            px(g, x + 5, y + 6, 1, 3, core.deriveColor(0, 1, .8, 1));
            px(g, x + 4, y + 1, 1, 1, WHT2);
            px(g, x + 4, y + 9, 1, 1, WHT0);
        }

        private void drawTopControls(GraphicsContext g, Color axle, Color accent, int beat,
                                     int suspense, boolean jackpot, boolean win, int tickets,
                                     boolean free, int freeLeft, boolean guaranteed) {
            topRivet(g, 12, 36);
            topRivet(g, 92, 36);
            px(g, 23, 35, 17, 10, OUT);
            px(g, 24, 36, 15, 8, WD0);
            px(g, 26, 38, 5, 4, WHT1);
            px(g, 27, 39, 3, 2, WHT0);
            int count = free ? freeLeft : Math.clamp(tickets, 0, 999);
            String number = Integer.toString(count);
            text(g, number, number.length() > 2 ? 32 : 33, 43.2, BOOK, 6.5);

            px(g, 44, 36, 19, 10, OUT);
            px(g, 45, 37, 17, 8, SOCKET);
            if (jackpot || win || suspense > 0) {
                Color light = jackpot ? GLD2 : win ? axle : accent == RIV1 ? WHT1 : accent;
                px(g, 47, 38, 13, 5, light);
                boolean hot = jackpot || suspense > 0 && (beat & 1) == 0;
                px(g, 49, 39, 9, 3, hot ? GLD3 : RIV2);
                if (jackpot) px(g, 49 + Math.floorMod(beat, 8), 39, 2, 2, Color.WHITE);
            } else {
                text(g, free ? "免×" + freeLeft : overclock ? "2券" : "1券", free ? 45.5 : 48,
                        43.5, guaranteed ? GLD2 : WHT2, free ? 16 : 11);
            }

            px(g, 71, 35, 14, 10, OUT);
            px(g, 72, 36, 5, 8, BOOK);
            px(g, 78, 36, 5, 8, BOOK);
            px(g, 72, 43, 5, 1, GRS1);
            px(g, 78, 43, 5, 1, GRS1);
            for (int y = 38; y <= 40; y += 2) {
                px(g, 73, y, 3, 1, WD1);
                px(g, 79, y, 3, 1, WD1);
            }
        }

        private static void topRivet(GraphicsContext g, int x, int y) {
            px(g, x, y, 7, 7, OUT);
            px(g, x + 1, y + 1, 5, 5, IRN0);
            px(g, x + 1, y + 1, 5, 1, IRN2);
            px(g, x + 2, y + 2, 3, 3, WHT1);
            px(g, x + 2, y + 2, 2, 1, WHT2);
        }

        private void text(GraphicsContext g, String value, double x, double y, Color color, double maxWidth) {
            g.save();
            g.setFont(type);
            g.setTextAlign(javafx.scene.text.TextAlignment.LEFT);
            g.setTextBaseline(javafx.geometry.VPos.BASELINE);
            g.setFill(color);
            g.fillText(value, x, y, maxWidth);
            g.restore();
        }

        private static void drawLatches(GraphicsContext g, int locked, Color accent, int suspense,
                                        int beat, boolean jackpot, boolean win) {
            int latchY = BOARD_Y + BOARD_H + 2;
            for (int col = 0; col < 3; col++) {
                int x = BOARD_X + col * 21;
                px(g, x, latchY, 20, 10, OUT);
                px(g, x + 1, latchY + 1, 18, 8, jackpot ? GLD0 : WD1);
                px(g, x + 1, latchY + 1, 18, 1, jackpot ? WHT1 : WD2);
                Color mark = WD0;
                if (jackpot) {
                    Color base = accent == null ? WHT2 : accent;
                    mark = Math.floorMod(beat / 2, 3) == col ? base.interpolate(GLD3, .58) : base;
                } else if (win) mark = accent == null ? WHT2 : accent;
                else if (col < locked) {
                    Color base = accent == null ? RIV1 : accent;
                    mark = suspense >= 2 && (beat & 1) == 0 ? base.interpolate(GLD3, .64) : base;
                }
                for (int y = 0; y < 4; y++) px(g, x + 6 + y, latchY + 3 + y, 8 - y * 2, 1, mark);
            }
            for (int x = 9; x <= 99; x++) {
                for (int y = 0; y < 2; y++) {
                    Color wool = (x + y) % 2 == 0 ? WD0 : ROPE1;
                    if (jackpot) wool = Math.floorMod(x + y + beat, 5) < 2 ? GLD3 : GLD1;
                    px(g, x, 129 + y, 1, 1, wool);
                }
            }
        }

        private static void drawLever(GraphicsContext g, double progress, boolean hover, boolean jackpot, double flash) {
            double p = Math.clamp(progress, 0, 1);
            int y = LEVER_PIVOT_Y + (int) Math.round(p < .5 ? -25 + 26 * p : -12 + 56 * (p - .5));
            int x = LEVER_WALL_X + 10 - (int) Math.round(2 * Math.sin(Math.PI * p));
            int bx = x - 4, by = y - 7;
            int tubeY = Math.min(y, LEVER_PIVOT_Y - 1);
            int tubeH = Math.max(y, LEVER_PIVOT_Y + 3) - tubeY + 1;
            int elbowX = LEVER_WALL_X + 3;
            int elbowWidth = x + 4 - elbowX;
            final Color rim = hover ? Color.WHITE : OUT;
            px(g, LEVER_WALL_X - 1, LEVER_PIVOT_Y - 4, 5, 12, OUT);
            px(g, LEVER_WALL_X, LEVER_PIVOT_Y - 3, 3, 10, PIPE0);
            px(g, LEVER_WALL_X, LEVER_PIVOT_Y - 2, 1, 8, IRN2);
            // Paint the outside silhouette first so the white hover outline never crosses the joint.
            px(g, elbowX - 1, LEVER_PIVOT_Y - 2, elbowWidth + 1, 7, rim);
            px(g, x - 1, tubeY - 1, 7, tubeH + 2, rim);
            for (int row = 0; row < BALL_EDGE.length; row++) {
                int edge = BALL_EDGE[row];
                px(g, bx + edge - 1, by + row - 1, 16 - 2 * edge, 3, rim);
            }
            px(g, elbowX, LEVER_PIVOT_Y - 1, elbowWidth, 5, PIPE0);
            px(g, elbowX, LEVER_PIVOT_Y - 1, elbowWidth - 1, 2, PIPE3);
            px(g, elbowX, LEVER_PIVOT_Y + 1, elbowWidth, 1, PIPE2);
            px(g, elbowX, LEVER_PIVOT_Y + 2, elbowWidth, 1, PIPE1);
            px(g, x, tubeY, 5, tubeH, PIPE0);
            px(g, x + 1, tubeY, 3, tubeH - 1, PIPE2);
            px(g, x + 1, tubeY, 1, tubeH - 1, PIPE3);
            px(g, x + 3, tubeY, 1, tubeH - 1, PIPE1);
            for (int row = 0; row < BALL_EDGE.length; row++) {
                int edge = BALL_EDGE[row];
                for (int col = edge; col < BALL_EDGE.length - edge; col++) {
                    int light = 1;
                    if (col == edge || col == 13 - edge || row == 0 || row == 13) light = 0;
                    else if (row < 10 && col < 12) {
                        light = 2;
                        double d = Math.hypot(col - 5.0, row - 4.0);
                        if (d < 5.2) light = d < 2.8 ? 4 : 3;
                    }
                    px(g, bx + col, by + row, 1, 1, BALL[light]);
                }
            }
            if (jackpot && flash > 0) {
                g.setGlobalAlpha(.3 + .7 * flash);
                px(g, bx + 2, by + 3, 8, 1, GLD2);
                px(g, bx + 5, by, 1, 8, GLD3);
                g.setGlobalAlpha(1);
            }
        }

        private static void px(GraphicsContext g, int x, int y, int w, int h, Color color) {
            g.setFill(color);
            g.fillRect(x, y, w, h);
        }
    }

    private static final class SlotEffects {
        private static final double LINE_BEAT = .24, PILLAR_TIME = .45;
        private static final double ELECTRIC_SHAKE_TIME = .10;
        private static final double[] JACKPOT_BEATS = {.14, .26, .38};
        private static final Color ELECTRIC = Color.web("#58E6FF");
        private static final Color GOLD = Color.web("#FFE262");
        private static final Color WHITE = Color.web("#FFFCD6");
        private static final Color SILVER = Color.web("#CCF8FF");
        private static final Color GOLD_SHADOW = Color.web("#A25C12");
        private static final Color GOLD_MID = Color.web("#EEB026");
        private static final Color[] FOIL = {
                Color.web("#62D8F7"), Color.web("#82F396"), Color.web("#FFE275"),
                Color.web("#FFA7C5"), Color.web("#CC91FF")
        };
        private static final Color[] CONFETTI = {
                Color.web("#FF435B"), Color.web("#FF9F22"), Color.web("#FFEB4D"), Color.web("#62F867"),
                Color.web("#47E5F9"), Color.web("#5166F9"), Color.web("#A35DFF"), Color.web("#FF60D3")
        };
        private static final Color[] PILLAR = {
                Color.web("#3F78CC"), Color.web("#55D6E8"), Color.web("#9AFFC6"), Color.web("#E5FF9A"),
                Color.web("#FFAAF0"), Color.web("#EE72DB"), Color.web("#AC6DFF")
        };
        // Seven-row pixel capitals for the arcade marquee.
        private static final int[][] JACKPOT_LETTERS = {
                {7, 2, 2, 2, 18, 18, 12}, {14, 17, 17, 31, 17, 17, 17},
                {15, 16, 16, 16, 16, 16, 15}, {17, 18, 20, 24, 20, 18, 17},
                {30, 17, 17, 30, 16, 16, 16}, {14, 17, 17, 17, 17, 17, 14},
                {31, 4, 4, 4, 4, 4, 4}
        };

        private final VisualOptions options;
        private final Random effectsRandom = new Random();
        private final java.util.ArrayList<Confetti> particles = new java.util.ArrayList<>(180);
        private List<Integer> lines = List.of();
        private boolean jackpotShow;
        private int emitted;
        private double spotlightOff = -1, now;
        private double fadeStart;

        private enum Kind { STRIP, COIN, WATER, SPARK }

        private record Confetti(double x, double y, double vx, double vy, double time, double life,
                                double phase, Color hue, Kind kind) {}

        SlotEffects(VisualOptions options) {
            this.options = options;
        }

        void begin(List<Integer> winningLines, boolean jackpot) {
            reset();
            this.lines = List.copyOf(winningLines);
            this.jackpotShow = jackpot;
            fadeStart = Math.min(1.55, .72 + Math.max(0, lines.size() - 1) * .24);
            if (jackpot) {
                GameSound.CHEST.play();
                GameSound.SLOT_JACKPOT.play();
            }
            advance(0);
        }

        void reset() {
            particles.clear();
            lines = List.of();
            jackpotShow = false;
            emitted = 0;
            now = 0;
            spotlightOff = -1;
            fadeStart = 0;
        }

        double fadeStart() { return fadeStart; }

        double electricShake(double age, double strength) {
            if (lines.size() < 2 || age < LINE_BEAT || age >= LINE_BEAT + ELECTRIC_SHAKE_TIME || strength <= 0) {
                return 0;
            }
            double progress = (age - LINE_BEAT) / ELECTRIC_SHAKE_TIME;
            return Math.round(Math.sin(progress * Math.PI * 4) * strength * SCALE) / (double) SCALE;
        }

        void stopSpotlight() {
            if (jackpotShow && spotlightOff < 0) spotlightOff = now;
        }

        private double strength(VisualOptions.Channel channel) {
            return options == null ? channel.initial : options.get(channel);
        }

        void advance(double age) {
            if (age < 0) return;
            now = age;
            particles.removeIf(p -> age - p.time() >= p.life());
            if (!jackpotShow) {
                while (emitted < lines.size() && age >= emitted * LINE_BEAT) {
                    double beat = emitted * LINE_BEAT;
                    makeLineConfetti(lines.get(emitted), beat);
                    if (emitted > 0) GameSound.REEL_LATCH.play();
                    GameSound.CHEST.play();
                    if (emitted == 2) GameSound.ABILITY.play();
                    if (emitted == 1 && lines.size() >= 2) {
                        double density = strength(VisualOptions.Channel.PARTICLES);
                        int burst = density == 0 ? 0 : 10 + (int) Math.round(4 * density);
                        fountain(beat, burst / 2, Kind.COIN);
                        fountain(beat, burst - burst / 2, Kind.WATER);
                    }
                    emitted++;
                }
                return;
            }
            double density = strength(VisualOptions.Channel.PARTICLES);
            while (emitted < JACKPOT_BEATS.length && age >= JACKPOT_BEATS[emitted]) {
                double beat = JACKPOT_BEATS[emitted];
                int count = Math.round((float) (58 * density));
                for (int i = 0; i < count; i++) {
                    int cell = i % 9;
                    emit(cellX(cell), cellY(cell), beat, Kind.STRIP, false);
                }
                GameSound.REEL_LATCH.play();
                if (emitted == 2) {
                    GameSound.ABILITY.play();
                    int coins = density == 0 ? 8 : Math.max(8, (int) Math.round(42 * density));
                    int extra = density == 0 ? 8 : Math.max(8, (int) Math.round(28 * density));
                    fountain(beat, coins, Kind.COIN);
                    fountain(beat, extra, density == 0 ? Kind.SPARK : Kind.WATER);
                }
                emitted++;
            }
            if (age >= 2.4 && density > 0 && spotlightOff < 0) {
                int due = 4 + (int) ((age - 2.4) / .72);
                if (emitted < due) {
                    fountain(age, (int) Math.ceil(12 * density), Kind.COIN);
                    fountain(age, (int) Math.ceil(9 * density), Kind.SPARK);
                    emitted = due;
                }
            }
        }

        private void makeLineConfetti(int line, double at) {
            int[] cells = SlotMachine.LINES[line];
            int count = (int) Math.round(72 * strength(VisualOptions.Channel.PARTICLES));
            for (int i = 0; i < count; i++) {
                int cell = cells[i % cells.length];
                emit(cellX(cell), cellY(cell), at, Kind.STRIP, false);
            }
        }

        private void fountain(double at, int count, Kind kind) {
            for (int i = 0; i < count; i++) {
                boolean fromMill = i % 2 == 0;
                int x = fromMill ? CABINET_CENTER_X : i % 4 == 1 ? WOOD_X + 7 : WOOD_X + WOOD_WIDTH - 7;
                int y = fromMill ? MILL_Y : WOOD_Y + WOOD_HEIGHT - 12;
                emit(x, y, at + .22 * i / Math.max(1, count - 1), kind, !fromMill);
            }
        }

        private void emit(int x, int y, double at, Kind kind, boolean fountain) {
            double spread = kind == Kind.COIN ? 68 : 112;
            double vx = effectsRandom.nextDouble(-spread, spread);
            if (fountain) vx += x < CABINET_CENTER_X ? -24 : 30;
            double upward = fountain ? 155 : 116;
            particles.add(new Confetti(x, y, vx, -effectsRandom.nextDouble(44, upward),
                    at, effectsRandom.nextDouble(.82, 1.62), effectsRandom.nextDouble(Math.TAU),
                    CONFETTI[effectsRandom.nextInt(CONFETTI.length)], kind));
        }

        int iconLift(int cell, double age, boolean jackpot) {
            if (age < 0) return 0;
            if (jackpot) {
                double t = age - .38 - (cell % 3 + cell / 3) * .065;
                return t < 0 ? 0 : SCALE * (int) Math.round(2 * Math.pow(Math.max(0, Math.sin(t * 8)), 2));
            }
            for (int i = 0; i < lines.size(); i++) {
                double t = age - i * LINE_BEAT;
                if (t < 0 || t > .18) continue;
                for (int lineCell : SlotMachine.LINES[lines.get(i)]) {
                    if (lineCell == cell && Math.sin(Math.PI * t / .18) > .45)
                        return Math.max(SCALE, crosspointLift(cell, age));
                }
            }
            return crosspointLift(cell, age);
        }

        private int crosspointLift(int cell, double age) {
            int beat = crosspointBeat(cell, litLineCount(age));
            if (beat < 0) return 0;
            double pulse = age - beat * LINE_BEAT;
            return pulse < LINE_BEAT
                    ? SCALE * (3 + (int) Math.round(Math.sin(Math.PI * pulse / LINE_BEAT))) : 0;
        }

        private int litLineCount(double age) {
            return Math.min(lines.size(), 1 + (int) (age / LINE_BEAT));
        }

        int winningRows(double age, boolean jackpot) {
            if (age < 0) return 0;
            if (jackpot) return age >= JACKPOT_BEATS[0] ? ALL_ROWS : 0;
            int rows = 0;
            int lit = litLineCount(age);
            for (int i = 0; i < lit; i++) {
                int line = lines.get(i);
                if (line < 3) rows |= 1 << line;
            }
            return rows;
        }

        private int crosspointBeat(int cell, int lit) {
            int hits = 0;
            for (int i = 0; i < lit; i++) {
                for (int lineCell : SlotMachine.LINES[lines.get(i)]) {
                    if (lineCell == cell) {
                        if (++hits == 2) return i;
                        break;
                    }
                }
            }
            return -1;
        }

        void drawElectric(GraphicsContext g, double age, Color theme, double light) {
            int lit = litLineCount(age);
            if (lit < 2 || light <= 0) return;
            double fade = light * (1 - Math.clamp((age - fadeStart) / 1.05, 0, 1));
            if (fade <= 0) return;
            Color outer = theme == null ? ELECTRIC : ELECTRIC.interpolate(theme, .18);

            for (int a = 0; a < lit; a++) {
                for (int b = a + 1; b < lit; b++) {
                    int first = lines.get(a), second = lines.get(b);
                    if (first >= 6 || second >= 6 || first / 3 != second / 3) continue;
                    for (int index = 0; index < 3; index++) {
                        int from = SlotMachine.LINES[first][index];
                        int to = SlotMachine.LINES[second][index];
                        drawArc(g, from, to, (int) (age * 16), outer, fade);
                    }
                }
            }

            for (int cell = 0; cell < 9; cell++) {
                int beat = crosspointBeat(cell, lit);
                if (beat < 0) continue;
                int x = cellX(cell), y = cellY(cell);
                double pulse = age - beat * LINE_BEAT;
                int radius = 11 + (int) Math.round(4 * (pulse * 3 % 1));
                ring(g, x, y, radius, opacity(ELECTRIC, fade * .92));
                ring(g, x, y, radius - 4, opacity(GOLD, fade * .84));
                ring(g, x, y, radius - 7, opacity(Color.WHITE, fade));
                star(g, x, y, 5, opacity(Color.WHITE, fade * .88));
            }
        }

        private static void drawArc(GraphicsContext g, int from, int to, int frame, Color outer, double fade) {
            int x1 = cellX(from), y1 = cellY(from), x2 = cellX(to), y2 = cellY(to);
            int dx = x2 - x1, dy = y2 - y1;
            boolean horizontal = dy == 0;
            Random random = new Random(43L * frame + from * 113 + to * 29);
            int steps = 6;
            int[] xs = new int[steps + 1], ys = new int[steps + 1];
            xs[0] = x1; ys[0] = y1; xs[steps] = x2; ys[steps] = y2;
            for (int step = 1; step < steps; step++) {
                double progress = (double) step / steps;
                int jump = random.nextInt(-3, 4);
                xs[step] = x1 + (int) Math.round(dx * progress) + (horizontal ? 0 : jump);
                ys[step] = y1 + (int) Math.round(dy * progress) + (horizontal ? jump : 0);
            }
            Color halo = opacity(outer, fade), core = opacity(Color.WHITE, fade);
            for (int step = 1; step <= steps; step++) {
                segment(g, xs[step - 1], ys[step - 1], xs[step], ys[step], 3, 0, halo);
            }
            for (int step = 1; step <= steps; step++) {
                segment(g, xs[step - 1], ys[step - 1], xs[step], ys[step], 1, 0, core);
            }
            star(g, x1, y1, 3, halo);
            star(g, x2, y2, 3, halo);
            star(g, x1, y1, 1, core);
            star(g, x2, y2, 1, core);
        }

        void drawBehind(GraphicsContext g, double age, boolean jackpot, int suspense) {
            double light = strength(VisualOptions.Channel.LIGHT);
            boolean rays = (jackpot && age >= .38) || suspense == 6;
            if (!rays || light <= 0) return;
            double theta = age >= 0 ? age * Math.PI / 4 : 0;
            for (int i = 0; i < 12; i++, theta += Math.TAU / 12) {
                Color hue = i % 3 == 0 ? FOIL[i % FOIL.length] : GOLD;
                double opacity = (suspense == 6 ? .10 : .24) * light * (i % 2 == 0 ? 1 : .58);
                if (age >= 2.4) opacity *= .52;
                if (spotlightOff >= 0) opacity *= .38 + .62 * spotlight(age);
                wedge(g, cellX(4), cellY(4), theta, 100, .10, opacity(hue, opacity));
                wedge(g, cellX(4), cellY(4), theta, 65, .10, opacity(hue, opacity * .58));
            }
        }

        // Rasterize each ray in row spans so rotating edges stay on the art grid.
        private static void wedge(GraphicsContext g, int cx, int cy, double a, int range,
                                  double spread, Color hue) {
            double x1 = cx + Math.cos(a - spread) * range, y1 = cy + Math.sin(a - spread) * range;
            double x2 = cx + Math.cos(a + spread) * range, y2 = cy + Math.sin(a + spread) * range;
            int first = Math.max(0, (int) Math.ceil(Math.min(cy, Math.min(y1, y2))));
            int last = Math.min(ART_HEIGHT, (int) Math.ceil(Math.max(cy, Math.max(y1, y2))));
            g.setFill(hue);
            for (int y = first; y < last; y++) {
                double row = y + .5;
                double firstEdge = intersection(cx, cy, x1, y1, row);
                double secondEdge = intersection(cx, cy, x2, y2, row);
                double thirdEdge = intersection(x1, y1, x2, y2, row);
                if (Double.isNaN(firstEdge)) firstEdge = thirdEdge;
                if (Double.isNaN(secondEdge)) secondEdge = thirdEdge;
                if (Double.isNaN(firstEdge) || Double.isNaN(secondEdge)) continue;
                int lo = Math.clamp((int) Math.round(Math.min(firstEdge, secondEdge)), 0, ART_WIDTH);
                int hi = Math.clamp((int) Math.round(Math.max(firstEdge, secondEdge)), 0, ART_WIDTH);
                if (hi > lo) g.fillRect(lo * SCALE, y * SCALE, (hi - lo) * SCALE, SCALE);
            }
        }

        private static double intersection(double x1, double y1, double x2, double y2, double y) {
            if (y1 == y2 || y < Math.min(y1, y2) || y >= Math.max(y1, y2)) return Double.NaN;
            return x1 + (y - y1) * (x2 - x1) / (y2 - y1);
        }

        void drawBoard(GraphicsContext g, double age, double spinAge, boolean jackpot, int suspense, int targetMask, Color accent) {
            if (suspense != 0) drawTargets(g, spinAge, suspense, targetMask, accent);
            if (age < 0 || lines.isEmpty()) return;
            double light = strength(VisualOptions.Channel.LIGHT);
            double fade = jackpot ? 1 - .57 * Math.clamp((age - 2.15) / .25, 0, 1)
                    : 1 - Math.clamp((age - fadeStart) / 1.05, 0, 1);
            if (fade <= 0) return;
            g.save();
            g.beginPath();
            g.rect(BOARD_X * SCALE, BOARD_Y * SCALE, BOARD_W * SCALE, BOARD_H * SCALE);
            g.clip();
            drawFoil(g, age, fade * (.36 + .64 * light), jackpot);
            int energized = 0;
            for (int i = 0; i < lines.size(); i++) {
                int line = lines.get(i);
                double beat = jackpot ? JACKPOT_BEATS[line < 3 ? 0 : line < 6 ? 1 : 2] : i * LINE_BEAT;
                if (age < beat) continue;
                for (int cell : SlotMachine.LINES[line]) energized |= 1 << cell;
                int[] cells = SlotMachine.LINES[line];
                int first = cells[0], last = cells[cells.length - 1];
                Color halo = jackpot && line >= 3 && line <= 5 ? SILVER : accent.interpolate(GOLD, .30);
                segment(g, cellX(first), cellY(first), cellX(last), cellY(last), 3, 0,
                        opacity(halo, fade * (.46 + .42 * light)));
                segment(g, cellX(first), cellY(first), cellX(last), cellY(last), 1, 0, opacity(WHITE, fade));
            }
            for (int cell = 0; cell < 9; cell++) {
                if ((energized & (1 << cell)) == 0) continue;
                int x = cellX(cell), y = cellY(cell);
                double pulse = .73 + .27 * Math.sin(age * 19 + cell * .4);
                box(g, x - 9, y - 9, 19, 19, opacity(GOLD, fade * pulse));
                star(g, x, y, 8, opacity(GOLD, fade * light * .77));
                star(g, x - 7, y - 7, 2, opacity(WHITE, fade * pulse));
            }
            if (jackpot && age >= .38) star(g, cellX(4), cellY(4), 7, opacity(WHITE, fade));
            g.restore();
        }

        private static void drawFoil(GraphicsContext g, double age, double alpha, boolean jackpot) {
            int shift = (int) (age * (jackpot ? 84 : 38));
            double opacity = alpha * (jackpot ? .49 : .31);
            for (int band = 0; band < FOIL.length; band++) {
                g.setFill(opacity(FOIL[band], opacity));
                g.beginPath();
                for (int y = 0; y < BOARD_H; y++) {
                    int start = Math.floorMod(shift - y + band * 14, 70) - 14;
                    for (int x = start; x < BOARD_W; x += 70) {
                        int lo = Math.max(0, x), hi = Math.min(BOARD_W, x + 14);
                        if (hi > lo) g.rect((BOARD_X + lo) * SCALE, (BOARD_Y + y) * SCALE, (hi - lo) * SCALE, SCALE);
                    }
                }
                g.fill();
            }
        }

        private static void drawTargets(GraphicsContext g, double age, int suspense, int mask, Color accent) {
            double pulse = .55 + .45 * Math.pow(Math.sin((age - .71) * (suspense == 6 ? 41 : 23)), 2);
            Color warm = suspense == 6 ? WHITE : GOLD;
            box(g, BOARD_X + 42, BOARD_Y, 20, BOARD_H, opacity(accent.interpolate(warm, pulse * .5), pulse));
            for (int line : AIM_LINES) {
                if (suspense != 6 && (mask & 1 << line) == 0) continue;
                int[] cells = SlotMachine.LINES[line];
                int first = cells[0], last = cells[2];
                if (cellX(first) > cellX(last)) {
                    int swap = first; first = last; last = swap;
                }
                segment(g, cellX(first), cellY(first), cellX(last), cellY(last), 1, 5, opacity(warm, pulse));
            }
        }

        void drawFront(GraphicsContext g, double age, boolean jackpot, boolean fullWarning, double wheelAngle,
                       double wheelSpeed, Color accent) {
            double fixture = strength(VisualOptions.Channel.PARTICLES);
            if (Math.abs(wheelSpeed) > 1 && fixture > 0) {
                millSpray(g, wheelAngle, wheelSpeed, Math.max(1, (int) Math.round((fullWarning ? 24 : 13) * fixture)),
                        accent, jackpot || fullWarning);
            }
            if (age < 0 || lines.isEmpty()) return;
            double flash = strength(VisualOptions.Channel.FLASH);
            double light = strength(VisualOptions.Channel.LIGHT);
            if (jackpot) {
                if (age < .14) {
                    double t = age / .14;
                    double peak = 1 - t;
                    int radius = 4 + (int) (39 * t);
                    ring(g, cellX(4), cellY(4), radius + 5, opacity(GOLD, (.30 + .70 * flash) * peak));
                    ring(g, cellX(4), cellY(4), radius, opacity(SILVER, (.28 + .72 * flash) * peak));
                }
                if (age >= .31) {
                    marquee(g, age);
                    star(g, CABINET_CENTER_X, MILL_Y, 7 + (int) (2 * (.5 + .5 * Math.sin(age * 17))),
                            opacity(WHITE, .42 + .58 * light));
                    box(g, WOOD_X, WOOD_Y, WOOD_WIDTH, WOOD_HEIGHT, opacity(GOLD, .72 + .28 * Math.sin(age * 8)));
                    if (fixture > 0) {
                        star(g, LEVER_WALL_X + 12, LEVER_PIVOT_Y - 29,
                                2 + (int) (2 * (.5 + .5 * Math.sin(age * 18))), GOLD);
                    }
                }
            } else if (age < 1) {
                double t = age % LINE_BEAT;
                star(g, CABINET_CENTER_X, MILL_Y, 2 + (int) (4 * (1 - t / LINE_BEAT) * (1 - age)), WHITE);
            }
        }

        private static void millSpray(GraphicsContext g, double angle, double speed,
                                      int count, Color accent, boolean jackpot) {
            for (int i = 0; i < count; i++) {
                double a = (angle / Math.TAU + i * .381966) % 1;
                if (a < 0) a++;
                double t = a * .36;
                double launch = angle - speed * t + i * Math.PI / 4;
                double dx = Math.cos(launch), dy = Math.sin(launch);
                double power = Math.clamp(speed, -45, 45) * 2.1;
                int x = CABINET_CENTER_X + (int) Math.round(dx * 12 - dy * power * t);
                int y = MILL_Y + (int) Math.round(dy * 12 + dx * power * t + 108 * t * t);
                if (y > WOOD_Y + 1) continue;
                Color base = jackpot && i % 3 == 0 ? GOLD : i % 2 == 0 ? SILVER : accent;
                rect(g, x, y, i % 4 == 0 ? 2 : 1, 1, opacity(base, .83 * (1 - a)));
            }
        }

        private static void marquee(GraphicsContext g, double age) {
            int x = CABINET_CENTER_X, y = 2;
            rect(g, x - 53, y + 6, 106, 7, Color.web("#791E20"));
            rect(g, x - 51, y + 7, 102, 5, Color.web("#A8302C"));
            rect(g, x - 49, y, 98, 19, Color.web("#351714"));
            rect(g, x - 47, y + 1, 94, 17, GOLD_SHADOW);
            rect(g, x - 47, y + 1, 94, 2, GOLD);
            rect(g, x - 47, y + 16, 94, 2, GOLD_MID);
            rect(g, x - 45, y + 4, 90, 11, Color.web("#711721"));
            rect(g, x - 45, y + 4, 90, 1, Color.web("#CA332A"));
            int chase = (int) (age * 20);
            for (int i = 0; i < 23; i++) {
                Color lamp = Math.floorMod(i - chase, 4) < 2 ? WHITE : GOLD_MID;
                rect(g, x - 44 + i * 4, y + 2, 1, 1, lamp);
                rect(g, x - 44 + i * 4, y + 16, 1, 1, lamp);
            }
            Color title = ((int) (age * 7) & 1) == 0 ? WHITE : GOLD;
            star(g, x - 28, y + 9, 3, title);
            star(g, x + 28, y + 9, 3, title);
            for (int i = 0; i < JACKPOT_LETTERS.length; i++) {
                int letterX = x - 21 + 6 * i;
                int[] glyph = JACKPOT_LETTERS[i];
                for (int row = 0; row < 7; row++) {
                    for (int col = 0; col < 5; col++) {
                        if ((glyph[row] & 1 << (4 - col)) != 0) {
                            rect(g, letterX + col, y + 6 + row, 1, 1, title);
                        }
                    }
                }
            }
        }

        void drawOverlay(GraphicsContext g, double width, double height, double slotX, double slotY,
                         double age, boolean jackpot) {
            g.clearRect(0, 0, width, height);
            if (age < 0 || lines.isEmpty()) return;
            if (jackpot) {
                double spot = spotlight(age) * (1 - .72 * Math.clamp((age - 2.12) / .28, 0, 1));
                double flash = strength(VisualOptions.Channel.FLASH);
                double dim = spot * (.14 + .44 * flash);
                dim *= strength(VisualOptions.Channel.LIGHT);
                Color vignette = Color.color(.024, .055, .047, dim);
                g.setFill(new RadialGradient(0, 0, slotX + cellCenterX(4), slotY + cellCenterY(4),
                        Math.max(width, height) * .74, false, CycleMethod.NO_CYCLE,
                        new Stop(0, Color.TRANSPARENT),
                        new Stop(.50, opacity(vignette, .34)),
                        new Stop(1, vignette)));
                g.fillRect(0, 0, width, height);
                if (age < .12 && flash > 0) {
                    g.setFill(opacity(WHITE, .67 * flash * (1 - age / .12)));
                    g.fillRect(0, 0, width, height);
                }
            }
            for (Confetti p : particles) drawParticle(g, p, slotX / SCALE, slotY / SCALE, age);
        }

        private double spotlight(double age) {
            return spotlightOff < 0 ? 1 : 1 - Math.clamp((age - spotlightOff) / .30, 0, 1);
        }

        private boolean beamAt(double age, int index) {
            double beamAge = age - index * LINE_BEAT;
            return beamAge >= 0 && beamAge < PILLAR_TIME;
        }

        boolean hasBeam(double age, boolean jackpot) {
            if (lines.isEmpty() || age < 0) return false;
            if (jackpot) return age >= .38 && age - .38 < PILLAR_TIME;
            for (int i = 0; i < lines.size(); i++) if (beamAt(age, i)) return true;
            return false;
        }

        private void drawJackpotBeam(GraphicsContext g, Point2D target, double age, Color theme) {
            pillar(g, target.getX(), target.getY(), age - .38, 78,
                    strength(VisualOptions.Channel.LIGHT) * spotlight(age), theme);
        }

        private void drawPrizeBeam(GraphicsContext g, Point2D target, double age, int index, Color theme) {
            double width = index == 0 ? 42 : index == 1 ? 52 : 60;
            pillar(g, target.getX(), target.getY(), age - index * LINE_BEAT, width,
                    strength(VisualOptions.Channel.LIGHT), theme);
        }

        private void pillar(GraphicsContext g, double x, double y, double age,
                            double width, double light, Color theme) {
            if (age < 0 || age >= PILLAR_TIME || y <= 0 || light <= 0) return;
            double burst = Math.min(1, age / .08);
            double decay = Math.max(0, (age - .08) / (PILLAR_TIME - .08));
            double spread = width * (.50 + .80 * burst - 1.10 * decay);
            double strength = light * (.48 + .52 * burst) * Math.pow(1 - decay, 1.35);
            g.save();
            g.setGlobalBlendMode(javafx.scene.effect.BlendMode.ADD);
            // Leading alpha at the sides, a widening spectral axis, and a narrow hot core.
            for (int top = 0; top < y; top += 9) {
                double t = Math.min(1, (top + 4.5) / y);
                double taper = .62 + .38 * t;
                double alpha = strength * Math.min(1, t * 3) * (.42 + .58 * t);
                double height = Math.min(9, y - top);
                spectralBand(g, x, top, height, spread * taper * 1.80, alpha * .33, 3.4, theme, false);
                spectralBand(g, x, top, height, spread * taper, alpha * .84, 3.4, theme, false);
                spectralBand(g, x, top, height, spread * taper * .74, alpha * .85, 16, theme, true);
            }
            double flare = strength * (1 - decay);
            double radiusX = width * (.35 + .35 * burst) * (1 + decay * .24);
            double radiusY = Math.max(8, radiusX * .36);
            Color base = theme == null ? WHITE : WHITE.interpolate(theme, .25);
            g.setFill(new RadialGradient(0, 0, .5, .5, .5, true, CycleMethod.NO_CYCLE,
                    new Stop(0, opacity(WHITE, flare * .45)),
                    new Stop(.36, opacity(base, flare * .23)),
                    new Stop(1, Color.TRANSPARENT)));
            g.fillOval(x - radiusX, y - radiusY, radiusX * 2, radiusY * 2);
            int artX = (int) Math.round(x / SCALE), artY = (int) Math.round(y / SCALE);
            star(g, artX, artY, Math.clamp((int) Math.round(spread / 10), 2, 6), opacity(WHITE, flare));
            star(g, artX - 4, artY - 2, 2, opacity(base, flare * .56));
            star(g, artX + 4, artY + 1, 1, opacity(base, flare * .68));
            int streaks = (int) Math.round(24 * strength(VisualOptions.Channel.PARTICLES));
            for (int i = 0; i < streaks; i++) {
                double mix = (i * .618034) % 1;
                int px = artX + (int) Math.round((mix - .5) * (spread + 18) / 2);
                double rise = age * (55 + (i * 17 % 60)) + (i * 11 % 38);
                int py = artY - (int) Math.round(rise / SCALE);
                Color hue = PILLAR[i % PILLAR.length];
                rect(g, px, py, 1, 1 + i % 4, opacity(hue, strength * (.38 + .33 * mix)));
            }
            g.restore();
        }

        private static void spectralBand(GraphicsContext g, double x, int y, double height, double width,
                                         double alpha, double falloff, Color theme, boolean core) {
            Stop[] stops = new Stop[PILLAR.length];
            double edge = Math.exp(-falloff);
            for (int i = 0; i < stops.length; i++) {
                double t = (double) i / (stops.length - 1);
                double u = t * 2 - 1;
                double feather = (Math.exp(-falloff * u * u) - edge) / (1 - edge);
                Color hue = core ? WHITE : theme == null ? PILLAR[i] : PILLAR[i].interpolate(theme, .48);
                stops[i] = new Stop(t, opacity(hue, alpha * feather));
            }
            g.setFill(new LinearGradient(0, 0, 1, 0, true, CycleMethod.NO_CYCLE, stops));
            g.fillRect(x - width / 2, y, width, height);
        }

        private static void drawParticle(GraphicsContext g, Confetti particle, double slotX, double slotY, double age) {
            double t = age - particle.time();
            if (t < 0 || t >= particle.life()) return;
            double growth = (1 - Math.exp(-t * 1.15)) / 1.15;
            double sway = Math.sin(t * 8 + particle.phase()) * t * 7;
            int x = (int) Math.round(slotX + particle.x() + particle.vx() * growth + sway);
            int y = (int) Math.round(slotY + particle.y() + particle.vy() * t + 80 * t * t);
            double alpha = Math.min(1, (particle.life() - t) * 3.8);
            int rotation = ((int) ((t * 17) + particle.phase())) & 3;
            switch (particle.kind()) {
                case COIN -> drawCoin(g, x, y, rotation, alpha);
                case WATER -> {
                    rect(g, x, y, 2, 1, opacity(Color.web("#62BCD6"), alpha));
                    rect(g, x + 1, y - 1, 1, 1, opacity(SILVER, alpha));
                }
                case SPARK -> star(g, x, y, 2, opacity(GOLD, alpha));
                case STRIP -> drawStrip(g, x, y, rotation, opacity(particle.hue(), alpha));
            }
        }

        private static void drawStrip(GraphicsContext g, int x, int y, int rotation, Color hue) {
            switch (rotation) {
                case 0 -> rect(g, x, y, 3, 2, hue);
                case 1 -> {
                    rect(g, x, y, 2, 1, hue);
                    rect(g, x + 1, y + 1, 2, 1, hue);
                    rect(g, x + 2, y + 2, 1, 1, hue);
                }
                case 2 -> rect(g, x, y, 3, 1, hue);
                case 3 -> {
                    rect(g, x + 1, y, 2, 1, hue);
                    rect(g, x, y + 1, 2, 1, hue);
                    rect(g, x - 1, y + 2, 1, 1, hue);
                }
                default -> throw new AssertionError(rotation);
            }
        }

        private static void drawCoin(GraphicsContext g, int x, int y, int rotation, double alpha) {
            int half = rotation == 0 ? 2 : rotation == 2 ? 0 : 1;
            rect(g, x - half, y - 1, half * 2 + 1, 3, opacity(GOLD_SHADOW, alpha));
            rect(g, x - Math.max(0, half - 1), y - 2, Math.max(1, half * 2 - 1), 5, opacity(GOLD_MID, alpha));
            rect(g, x, y - 1, 1, 3, opacity(GOLD, alpha));
            rect(g, x - (rotation == 3 ? 1 : 0), y - 1, 1, 1, opacity(WHITE, alpha));
        }

        private static void star(GraphicsContext g, int x, int y, int radius, Color color) {
            g.setFill(color);
            g.beginPath();
            g.rect((x - radius) * SCALE, y * SCALE, (2 * radius + 1) * SCALE, SCALE);
            g.rect(x * SCALE, (y - radius) * SCALE, SCALE, (2 * radius + 1) * SCALE);
            for (int i = 1; i <= radius / 2; i++) {
                g.rect((x - i) * SCALE, (y - i) * SCALE, SCALE, SCALE);
                g.rect((x + i) * SCALE, (y - i) * SCALE, SCALE, SCALE);
                g.rect((x - i) * SCALE, (y + i) * SCALE, SCALE, SCALE);
                g.rect((x + i) * SCALE, (y + i) * SCALE, SCALE, SCALE);
            }
            g.fill();
        }

        private static void ring(GraphicsContext g, int x, int y, int radius, Color color) {
            int dx = radius, dy = 0, error = 1 - radius;
            while (dy <= dx) {
                rect(g, x + dx, y + dy, 1, 1, color); rect(g, x - dx, y + dy, 1, 1, color);
                rect(g, x + dx, y - dy, 1, 1, color); rect(g, x - dx, y - dy, 1, 1, color);
                rect(g, x + dy, y + dx, 1, 1, color); rect(g, x - dy, y + dx, 1, 1, color);
                rect(g, x + dy, y - dx, 1, 1, color); rect(g, x - dy, y - dx, 1, 1, color);
                dy++;
                if (error < 0) error += 2 * dy + 1;
                else { dx--; error += 2 * (dy - dx) + 1; }
            }
        }

        private static void segment(GraphicsContext g, int x, int y, int x1, int y1,
                                    int width, int dash, Color color) {
            int distance = Math.max(Math.abs(x1 - x), Math.abs(y1 - y));
            int inset = width / 2;
            g.setFill(color);
            g.beginPath();
            for (int i = 0; i <= distance; i++) {
                if (dash > 0 && i % dash >= 3) continue;
                double t = distance == 0 ? 0 : (double) i / distance;
                int px = x + (int) Math.round((x1 - x) * t) - inset;
                int py = y + (int) Math.round((y1 - y) * t) - inset;
                g.rect(px * SCALE, py * SCALE, width * SCALE, width * SCALE);
            }
            g.fill();
        }

        private static void box(GraphicsContext g, int x, int y, int w, int h, Color color) {
            rect(g, x, y, w, 1, color);
            rect(g, x, y + h - 1, w, 1, color);
            rect(g, x, y + 1, 1, h - 2, color);
            rect(g, x + w - 1, y + 1, 1, h - 2, color);
        }

        private static int cellX(int cell) { return BOARD_X + COL / (2 * SCALE) + cell % 3 * (STEP / SCALE); }
        private static int cellY(int cell) { return BOARD_Y + 11 + cell / 3 * (STEP / SCALE); }

        private static Color opacity(Color color, double amount) {
            return Color.color(color.getRed(), color.getGreen(), color.getBlue(), Math.clamp(amount, 0, 1));
        }

        private static void rect(GraphicsContext g, int x, int y, int w, int h, Color color) {
            g.setFill(color);
            g.fillRect(x * SCALE, y * SCALE, w * SCALE, h * SCALE);
        }
    }
}
