package com.chambyrinth;

import java.util.*;
import java.util.function.IntConsumer;

import static com.chambyrinth.SlotMachine.*;
import static com.chambyrinth.WeaponMod.Theme;

/** Visit-scoped rules. Only the normal workshop opts in. All draws use the machine's saved cursor. */
final class WorkshopStrategy {
    enum Condition {
        DIAGONAL_ELITE("斜纹淬火", "斜线至少优秀"),
        HALF_PRICE_LOCKS("松榫省铜", "卡榫费用减半"),
        DOUBLE_LINE_REBATE("双线回券", "两线返券 · 限两次"),
        FREE_FIRST_NUDGE("润轴拨轮", "首次拨轮免费"),
        HOT_FURNACE("旺火炉膛", "炉温增速 +50%");
        final String title, effect;
        Condition(String title, String effect) { this.title = title; this.effect = effect; }
    }

    record State(int heat, int lockedCells, Theme dyedTheme, int qualityBoost, Condition condition,
                 boolean nudgeUsedThisSpin, int freeNudgesLeft, int rebatesLeft, boolean overclock,
                 boolean lastOverclock, int lastBoost, List<Prize> rerolled) {
        State {
            if (freeNudgesLeft < 0 || freeNudgesLeft > 2 || heat < 0 || heat > 100 || (lockedCells & ~511) != 0 || Integer.bitCount(lockedCells) > 3
                    || qualityBoost < 0 || qualityBoost > 2 || condition == null || rebatesLeft < 0 || rebatesLeft > 2
                    || lastBoost < 0 || lastBoost > 2) throw new IllegalArgumentException("Invalid forge");
            rerolled = List.copyOf(rerolled);
        }
    }

    private final SlotMachine machine;
    private final int[] cells;
    private final List<Prize> pending;
    private final Random random;
    private PlayerVitals wallet;
    private IntConsumer refund;
    private final List<Prize> rerolled = new ArrayList<>();
    private static final Theme[] THEMES = Theme.values();
    private static final int[] LOCK_COST = {0, 3, 7, 12};
    private int heat, lockedCells, qualityBoost, lastBoost, rebatesLeft = 2;
    private int freeNudgesLeft;
    private boolean nudgeUsedThisSpin, overclock, lastOverclock;
    private Theme dyedTheme;
    private Condition condition;

    WorkshopStrategy(SlotMachine machine, int[] cells, List<Prize> pending, Random random, boolean opening, long seed) {
        this.machine = machine;
        this.cells = cells;
        this.pending = pending;
        this.random = random;
        condition = Condition.values()[new Random(seed).nextInt(Condition.values().length)];
        freeNudgesLeft = (opening ? 1 : 0) + (condition == Condition.FREE_FIRST_NUDGE ? 1 : 0);
    }

    void bind(PlayerVitals wallet, IntConsumer refund) {
        this.wallet = wallet;
        this.refund = refund;
    }

    State save() {
        return new State(heat, lockedCells, dyedTheme, qualityBoost, condition, nudgeUsedThisSpin,
                freeNudgesLeft, rebatesLeft, overclock, lastOverclock, lastBoost, rerolled);
    }

    void restore(State s) {
        heat = s.heat;
        lockedCells = s.lockedCells;
        dyedTheme = s.dyedTheme;
        qualityBoost = s.qualityBoost;
        condition = s.condition;
        nudgeUsedThisSpin = s.nudgeUsedThisSpin;
        freeNudgesLeft = s.freeNudgesLeft;
        rebatesLeft = s.rebatesLeft;
        overclock = s.overclock;
        lastOverclock = s.lastOverclock;
        lastBoost = s.lastBoost;
        rerolled.clear();
        rerolled.addAll(s.rerolled);
    }

    Condition condition() { return condition; }
    int heat() { return heat; }
    int coins() { return wallet == null ? 0 : wallet.coins(); }
    int rebatesLeft() { return rebatesLeft; }
    boolean overclock() { return overclock; }
    boolean toggleOverclock(int tickets) {
        if (!overclock && (tickets < 2 || plans(dyedTheme, true).isEmpty())) return false;
        overclock = !overclock;
        return true;
    }

    int lockCost() { return lockCost(Integer.bitCount(lockedCells)); }
    int nextLockCost() { return lockCost(Math.min(3, Integer.bitCount(lockedCells) + 1)); }

    private int lockCost(int count) {
        int cost = LOCK_COST[count];
        return condition == Condition.HALF_PRICE_LOCKS ? cost / 2 : cost;
    }

    boolean locked(int cell) { return (lockedCells & (1 << cell)) != 0; }
    boolean toggleLock(int cell) {
        if (cell < 0 || cell >= 9 || cells[cell] < 0) return false;
        lockedCells ^= 1 << cell;
        if (Integer.bitCount(lockedCells) <= 3 && !plans(dyedTheme, overclock).isEmpty()) return true;
        lockedCells ^= 1 << cell;
        return false;
    }

    int nudgeCost() { return freeNudgesLeft > 0 ? 0 : 4; }
    boolean canNudge() {
        return machine.spins() > 0 && !machine.isJackpot() && !nudgeUsedThisSpin && lockedCells == 0
                && wallet != null && coins() >= nudgeCost();
    }

    boolean nudge(int col, int direction, WeaponState guns) {
        if (!canNudge() || col < 0 || col > 2 || Math.abs(direction) != 1) return false;
        wallet.addCoins(-nudgeCost());
        if (freeNudgesLeft > 0) freeNudgesLeft--;
        nudgeUsedThisSpin = true;
        int[] before = cells.clone();
        for (int row = 0; row < 3; row++)
            cells[col + 3 * Math.floorMod(row + direction, 3)] = before[col + 3 * row];
        machine.resolveStrategyBoard(false, guns);
        return true;
    }

    String setup() {
        return (dyedTheme == null ? "" : "染池 " + dyedTheme.name + "  ")
                + (qualityBoost == 0 ? "" : qualityBoost == 2 ? "提纯 · 顶级" : "提纯 +1");
    }

    boolean forge(WeaponState guns, List<WeaponMod> parts) {
        if (parts.size() < 2 || parts.size() > 3 || refund == null) return false;
        for (var mod : parts)
            if (guns.reserveCount(mod) < Collections.frequency(parts, mod)) return false;
        var first = parts.getFirst();
        var second = parts.get(1);
        if (parts.size() == 2) {
            if (first.theme == second.theme) {
                if (dyedTheme != null || plans(first.theme, overclock).isEmpty()) return false;
                dyedTheme = first.theme;
            } else {
                if (qualityBoost != 0) return false;
                qualityBoost = first.quality.rank >= 2 && second.quality.rank >= 2 ? 2 : 1;
            }
        }
        parts.forEach(guns::consumeReserve);
        if (parts.size() == 3) refund.accept(1);
        return true;
    }

    boolean canSpin(int tickets) {
        return wallet != null && tickets >= (overclock ? 2 : 1) && coins() >= lockCost();
    }

    boolean spin(WeaponState guns, int tickets, Runnable spend) {
        if (!canSpin(tickets) || !machine.hasAvailablePart(guns) || plans(dyedTheme, overclock).isEmpty()) return false;
        int cost = overclock ? 2 : 1;
        wallet.addCoins(-lockCost());
        for (int i = 0; i < cost; i++) spend.run();
        lastBoost = qualityBoost;
        lastOverclock = overclock;
        nudgeUsedThisSpin = false;
        deal();
        lockedCells = 0;
        dyedTheme = null;
        qualityBoost = 0;
        machine.resolveStrategyBoard(true, guns);
        int gain = switch (machine.winningLines().size()) { case 0 -> 45; case 1 -> 20; default -> 10; };
        heat = Math.min(100, heat + (condition == Condition.HOT_FURNACE ? gain * 3 / 2 : gain));
        if (tickets - cost + spinRefund < 2) overclock = false;
        return true;
    }

    private int spinRefund;

    private void deal() {
        int wild = -1;
        if (heat == 100) {
            heat = 0;
            wild = 4;
            while (locked(wild)) wild = random.nextInt(9);
        }
        for (int i = 0; i < cells.length; i++) {
            if (locked(i)) continue;
            if (i == wild) cells[i] = WILD;
            else if (dyedTheme == null) cells[i] = random.nextInt(THEMES.length);
            else cells[i] = random.nextDouble() < .55 ? dyedTheme.ordinal()
                    : (dyedTheme.ordinal() + 1 + random.nextInt(THEMES.length - 1)) % THEMES.length;
        }
        // Small natural jackpot chance. Never overwrite a locked symbol or an injected core.
        if (dyedTheme == null && lockedCells == 0 && random.nextDouble() < .003) {
            int theme = random.nextInt(THEMES.length);
            for (int i = 0; i < 9; i++) if (i != wild) cells[i] = theme;
            return;
        }
        if (overclock) {
            if (dyedTheme == null && lines(cells).size() >= 2) return;
            var plans = plans(dyedTheme, true);
            var plan = plans.get(random.nextInt(plans.size()));
            int first = plan.firstTheme < 0 ? random.nextInt(THEMES.length) : plan.firstTheme;
            paint(plan.first, first);
            paint(plan.second, plan.shared ? first : plan.secondTheme < 0 ? random.nextInt(THEMES.length) : plan.secondTheme);
        } else if (dyedTheme != null || lines(cells).isEmpty() && (machine.guaranteed() || random.nextDouble() < .5)) {
            var plans = plans(dyedTheme, false);
            var plan = plans.get(random.nextInt(plans.size()));
            paint(plan.first, plan.firstTheme < 0 ? random.nextInt(THEMES.length) : plan.firstTheme);
        }
    }

    private void paint(int line, int target) {
        for (int i : LINES[line]) if (cells[i] != WILD && !locked(i)) cells[i] = target;
    }

    // Solve both paylines together. Three differently locked cells can make a particular
    // diagonal impossible to extend, even though two parallel lines are still feasible.
    private record Plan(int first, int firstTheme, int second, int secondTheme, boolean shared) {}

    private int requiredTheme(int line, int target) {
        for (int i : LINES[line]) {
            if (!locked(i) || cells[i] == WILD) continue;
            if (target >= 0 && cells[i] != target) return -2;
            target = cells[i];
        }
        return target;
    }

    private List<Plan> plans(Theme dye, boolean two) {
        var options = new ArrayList<Plan>();
        int best = -1;
        for (int a = 0; a < LINES.length; a++) {
            int first = requiredTheme(a, dye == null ? -1 : dye.ordinal());
            if (first == -2) continue;
            int open = 0;
            for (int cell : LINES[a]) if (!locked(cell) && cells[cell] != WILD) open++;
            if (!two) {
                // A dye fills a fresh line in preference to repainting already locked cells.
                if (dye != null && open < best) continue;
                if (dye != null && open > best) options.clear();
                best = open;
                options.add(new Plan(a, first, -1, -1, false));
                continue;
            }
            for (int b = 0; b < LINES.length; b++) {
                if (b == a) continue;
                int second = requiredTheme(b, -1);
                if (second == -2) continue;
                boolean shared = false;
                for (int i : LINES[a]) for (int j : LINES[b])
                    if (i == j && !(locked(i) && cells[i] == WILD)) shared = true;
                if (shared && first >= 0 && second >= 0 && first != second) continue;
                options.add(new Plan(a, shared ? Math.max(first, second) : first, b, second, shared));
            }
        }
        return options;
    }

    void award(WeaponState guns, List<Integer> previous) {
        spinRefund = 0;
        var wins = machine.winningLines();
        if (machine.isJackpot()) {
            var theme = THEMES[Arrays.stream(cells).filter(c -> c != WILD).findFirst().orElse(0)];
            for (var slot : WeaponMod.Slot.values()) {
                var kit = pool(guns).stream().filter(m -> m.slot == slot)
                        .max(Comparator.comparingInt((WeaponMod m) -> m.theme == theme ? 1 : 0)
                                .thenComparingInt(m -> m.supports(guns.equipped()) ? 1 : 0)
                                .thenComparingInt(m -> guns.owns(m) ? 0 : 1)
                                .thenComparingInt(m -> m.quality.rank)).orElseThrow();
                pending.add(new Prize(machine.spins(), slot.ordinal(), kit));
            }
            spinRefund = 2;
        } else {
            for (int line : wins) {
                if (previous.contains(line)) continue;
                int symbol = matchingSymbol(cells, LINES[line]);
                Theme theme = THEMES[symbol == WILD ? random.nextInt(THEMES.length) : symbol];
                pending.add(new Prize(machine.spins(), line, draw(guns, theme, line)));
            }
        }
        if (condition == Condition.DOUBLE_LINE_REBATE && previous.size() < 2 && wins.size() >= 2 && rebatesLeft > 0) {
            rebatesLeft--;
            spinRefund++;
        }
        if (spinRefund > 0) refund.accept(spinRefund);
    }

    private List<WeaponMod> pool(WeaponState guns) {
        return Arrays.stream(WeaponMod.values()).filter(m -> m.availableInDemo() && guns.compatibleProfile(m) != null).toList();
    }

    private WeaponMod draw(WeaponState guns, Theme theme, int line) {
        var all = pool(guns);
        var themed = all.stream().filter(m -> m.theme == theme).toList();
        var weighted = new ArrayList<>(themed);
        if (lastOverclock) for (var m : themed) if (m.quality == WeaponMod.Quality.TOP) weighted.add(m);
        var base = weighted.get(random.nextInt(weighted.size()));
        int rank = lastBoost == 2 ? 3 : Math.min(3, base.quality.rank + lastBoost);
        int floor = condition == Condition.DIAGONAL_ELITE && line >= 6 ? Math.max(2, rank) : rank;
        var options = themed.stream().filter(m -> m.quality.rank == floor).toList();
        if (options.isEmpty()) options = themed.stream().filter(m -> m.quality.rank >= floor).toList();
        if (options.isEmpty()) options = all.stream().filter(m -> m.quality.rank >= floor).toList();
        var fresh = options.stream().filter(m -> pending.stream().noneMatch(p -> p.spin() == machine.spins() && p.mod() == m)).toList();
        if (!fresh.isEmpty()) options = fresh;
        return options.get(random.nextInt(options.size()));
    }

    void claimed(Prize prize) { rerolled.remove(prize); }

    private List<WeaponMod> alternatives(Prize prize, WeaponState guns) {
        return pool(guns).stream().filter(m -> m != prize.mod() && !guns.owns(m)
                && m.quality.rank >= prize.mod().quality.rank).toList();
    }

    boolean canReroll(Prize prize, WeaponState guns) {
        return coins() >= 4 && pending.contains(prize) && !rerolled.contains(prize) && !alternatives(prize, guns).isEmpty();
    }

    boolean reroll(Prize prize, WeaponState guns) {
        if (!canReroll(prize, guns)) return false;
        var options = alternatives(prize, guns);
        var same = options.stream().filter(m -> m.theme == prize.mod().theme).toList();
        if (!same.isEmpty()) options = same;
        var next = new Prize(prize.spin(), prize.line(), options.get(random.nextInt(options.size())));
        wallet.addCoins(-4);
        pending.set(pending.indexOf(prize), next);
        rerolled.add(next);
        return true;
    }
}
