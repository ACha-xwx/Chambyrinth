package com.chambyrinth;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** One meter per run. Only the reels advance during the one-second freeze. */
final class BattleSlot {
    static final int CAPACITY = 100;
    static final double SPIN_SECONDS = 1;
    static final double RESULT_HOLD_SECONDS = 1.2;
    // Keep the workshop cabinet's staggered stop cadence while showing one payline.
    static final double STOP_FIRST = .51, STOP_GAP = .20;
    private static final double EPS = 1e-9;
    enum Result {
        ARC(WeaponMod.Theme.ARC, "电弧", "开火免费 · 命中连锁闪电", 8),
        MIRROR(WeaponMod.Theme.MIRROR, "镜面", "全向自动完美弹反", 6),
        FIRE(WeaponMod.Theme.FIRE, "燃点", "加速留火 · 冲刺爆破", 8),
        HIVE(WeaponMod.Theme.HIVE, "蜂巢", "每四枪放出追踪蜂", 8),
        MIXED(null, "混搭", "清除弹幕 · 满盾 · 冲刺就绪", 0);

        final WeaponMod.Theme theme;
        final String title, effect;
        final double seconds;
        Result(WeaponMod.Theme theme, String title, String effect, double seconds) {
            this.theme = theme;
            this.title = title;
            this.effect = effect;
            this.seconds = seconds;
        }
    }

    record Roll(Result left, Result center, Result right) {
        Result prize() { return left == center && left == right ? left : Result.MIXED; }
        Result reel(int index) {
            return switch (index) {
                case 0 -> left;
                case 1 -> center;
                case 2 -> right;
                default -> throw new IndexOutOfBoundsException("Reel index: " + index);
            };
        }
    }

    static final java.util.List<Result> SYMBOLS = java.util.List.of(Result.ARC,Result.MIRROR,Result.FIRE,Result.HIVE);
    private final Random random;
    private final Map<RunEconomy.RoomKey,Integer> parries = new HashMap<>();
    private RunEconomy.RoomKey room = new RunEconomy.RoomKey(0,-1);
    private int charge, hiveShots;
    private double trapWindow, spinRemaining, resultHoldRemaining, resultRemaining;
    private final double[] remaining = new double[Result.values().length];
    private Roll roll;

    BattleSlot(Random random) { this.random = java.util.Objects.requireNonNull(random, "random"); }

    Roll draw() {
        if (random.nextInt(16) < 4) {
            Result triple = SYMBOLS.get(random.nextInt(SYMBOLS.size()));
            return new Roll(triple,triple,triple);
        }
        Roll mixed;
        do {
            mixed = new Roll(SYMBOLS.get(random.nextInt(SYMBOLS.size())),
                    SYMBOLS.get(random.nextInt(SYMBOLS.size())),
                    SYMBOLS.get(random.nextInt(SYMBOLS.size())));
        } while (mixed.prize() != Result.MIXED);
        return mixed;
    }
    private int practiceIndex = -1;

    void fillForPractice() {
        if (spinning()) return;
        charge = CAPACITY;
        if (practiceIndex < 0) practiceIndex = 0;
        java.util.Arrays.fill(remaining, 0);
        resultRemaining = 0;
    }

    // Demonstrate all outcomes in order, without advancing the campaign RNG.
    private Roll practiceRoll() {
        Result[] outcomes = Result.values();
        var prize = outcomes[practiceIndex];
        practiceIndex = (practiceIndex + 1) % outcomes.length;
        return prize == Result.MIXED ? new Roll(Result.ARC, Result.FIRE, Result.HIVE) : new Roll(prize,prize,prize);
    }

    int charge() { return charge; }
    boolean full() { return charge == CAPACITY; }
    boolean spinning() { return spinRemaining > 0 || resultHoldRemaining > 0; }
    double spinElapsed() { return SPIN_SECONDS - spinRemaining; }
    Roll roll() { return roll; }
    boolean showingResult() { return resultRemaining > 0; }
    boolean active(Result prize) { return prize != null && remaining[prize.ordinal()] > 0; }
    double remaining(Result prize) { return prize == null ? 0 : remaining[prize.ordinal()]; }

    void enterRoom(int floor, int id) {
        room = new RunEconomy.RoomKey(floor,id);
        trapWindow = 0;
    }
    void perfectParry() {
        if (spinning() || full() || active(Result.MIRROR) || parries.getOrDefault(room,0) >= 2) return;
        parries.merge(room,1,Integer::sum);
        charge = Math.min(CAPACITY,charge + 10);
    }
    void addBonusCharge(int amount) {
        if (amount <= 0 || spinning() || full()) return;
        charge = Math.min(CAPACITY, charge + amount);
    }
    void kill(int health, int shield, boolean trap) {
        if (health <= 0 || spinning() || full()) return;
        if (health == 1 && shield == 0) charge += 20;
        else if (health <= 2) charge += 5;
        if (trap) {
            if (trapWindow > 0) {
                charge += 10;
                trapWindow = 0;
            } else trapWindow = 5;
        }
        charge = Math.min(CAPACITY,charge);
    }
    boolean start() {
        if (!full() || spinning()) return false;
        charge = 0;
        resultRemaining = 0;
        resultHoldRemaining = 0;
        roll = practiceIndex < 0 ? draw() : practiceRoll();
        spinRemaining = SPIN_SECONDS;
        return true;
    }
    Result spin(double dt) {
        if (!Double.isFinite(dt) || dt <= 0) return null;
        if (spinRemaining <= 0) {
            if (resultHoldRemaining > 0) resultHoldRemaining = Math.max(0,resultHoldRemaining-dt);
            return null;
        }
        spinRemaining -= dt;
        if (spinRemaining > EPS) return null;
        spinRemaining = 0;
        Result result = roll.prize();
        remaining[result.ordinal()] = result.seconds;
        if (result == Result.HIVE) hiveShots = 0;
        resultRemaining = 1.2;
        resultHoldRemaining = RESULT_HOLD_SECONDS;
        return result;
    }
    void advance(double dt) {
        if (spinning() || !Double.isFinite(dt) || dt <= 0) return;
        trapWindow = Math.max(0,trapWindow - dt);
        resultRemaining = Math.max(0,resultRemaining - dt);
        for (int i=0;i<remaining.length;i++)
            remaining[i] = remaining[i] <= dt+EPS ? 0 : remaining[i]-dt;
    }
    boolean launchBee() { return active(Result.HIVE) && ++hiveShots % 4 == 0; }

    record Parry(RunEconomy.RoomKey key, int count) {}
    record State(int charge, RunEconomy.RoomKey room, java.util.List<Parry> parries, int hiveShots,
                 double trapWindow, java.util.List<Double> remaining) {}

    State save() {
        return new State(charge, room, parries.entrySet().stream()
                .map(e -> new Parry(e.getKey(), e.getValue())).toList(), hiveShots, trapWindow,
                java.util.Arrays.stream(remaining).boxed().toList());
    }

    void restore(State state) {
        charge = state.charge;
        room = state.room;
        parries.clear();
        state.parries.forEach(p -> parries.put(p.key, p.count));
        hiveShots = state.hiveShots;
        trapWindow = state.trapWindow;
        for (int i=0; i<remaining.length; i++) remaining[i] = state.remaining.get(i);
    }
}
