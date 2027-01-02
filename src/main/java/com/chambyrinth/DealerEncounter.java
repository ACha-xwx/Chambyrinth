package com.chambyrinth;

import javafx.geometry.Point2D;

import java.util.*;

/**
 * Pure simulation model for Stage 1-3 Boss: 「暴走改枪炉 · 千手庄家」.
 * Drives a true 3x3 nine-grid slot machine with sequential shoot-to-lock timing windows,
 * Phase 2 diagonal paylines, lotus-shielded target plates, cheat-claw tampering,
 * Overheat vulnerability/jackpots, and a 4+1 modular attack system.
 */
final class DealerEncounter {
    enum Step {
        TRANSITION, SPIN_REELS, RESULT_HOLD, CHEAT_WINDOW,
        ATTACK, OVERHEAT, COOLDOWN, PHASE_SHIFT, CLEARED
    }

    enum Symbol {
        ARC("电弧"), FIRE("燃点"), MIRROR("镜面"), HIVE("蜂巢"), JAM("故障");
        final String label;
        Symbol(String label) { this.label = label; }
        boolean isAttack() { return this != JAM; }
    }

    enum PlateHitResult {
        IGNORED, LOCKED, PIERCED_LOCK, SHIELD_HIT, SHIELD_BROKEN, CHEAT_CAUGHT
    }

    record Payline(int index, Symbol a, Symbol b, Symbol c, Symbol winningSymbol, int maxCount, int jamCount) {
        boolean diagonal() { return index > 0; }
        boolean triggersOverheat() { return jamCount >= 2; }
        boolean triggersAttackCombo() { return winningSymbol != null && winningSymbol.isAttack() && maxCount >= 2; }
    }

    record OverheatReward(int coins, int energy, int slotCharge, int healAmount, boolean superJackpot, boolean fromCheat) {}

    record LaserBeam(Point2D origin, double angle, double warnRemaining, double warnDuration,
                     double activeRemaining, double activeDuration, double angularSpeed, double halfWidth) {
        boolean active() { return warnRemaining <= 0 && activeRemaining > 0; }
        double warnProgress() { return warnDuration <= 0 ? 1 : 1 - Math.clamp(warnRemaining / warnDuration, 0, 1); }
    }

    record ThunderMark(Point2D at, double radius, double remaining, double duration) {
        double progress() { return duration <= 0 ? 1 : 1 - Math.clamp(remaining / duration, 0, 1); }
    }

    record FireBomb(Point2D start, Point2D target, double elapsed, double flightTime, double blastRadius) {
        double progress() { return flightTime <= 0 ? 1 : Math.clamp(elapsed / flightTime, 0, 1); }
        Point2D position() { return start.interpolate(target, progress()); }
    }

    record FirePool(Point2D at, double radius, double remaining, double duration) {}

    record FireRing(double radius, double maxRadius, double speed, boolean hitPlayer) {}

    record DealerOrb(Point2D at, Point2D velocity, boolean heavy) {
        int counterDamage(boolean perfect) { return perfect ? PERFECT_PARRY_DAMAGE : NORMAL_PARRY_DAMAGE; }
    }

    record DealerBolt(Point2D at, Point2D velocity) {}

    record HomingBee(int id, Point2D at, Point2D velocity, double remaining, double hp) {}

    static final double MAX_HP = 600, LOOP2_MAX_HP = 850;
    static final double NORMAL_DAMAGE_MULT = 0.8, OVERHEAT_DAMAGE_MULT = 2.0;
    static final int PERFECT_PARRY_DAMAGE = 50, NORMAL_PARRY_DAMAGE = 28;
    static final double TRANSITION_SECONDS = 1.2;
    static final double REEL_WINDOW_SECONDS = 1.0;
    static final double STEP_TICK_P1 = 0.26, STEP_TICK_P2 = 0.21;
    static final double ANTI_ACCIDENTAL_SECONDS = 0.15;
    static final double SHIELD_DEBOUNCE_SECONDS = 0.08;
    static final double SHIELD_KNOCK_SECONDS = 0.8;
    static final double RESULT_HOLD_SECONDS = 0.45;
    static final double CHEAT_WINDOW_SECONDS = 0.60;
    static final double CHEAT_TRIGGER_CHANCE = 0.40;
    static final double OVERHEAT_TWO_SECONDS = 3.0, OVERHEAT_THREE_SECONDS = 4.5;
    static final double CHEAT_BONUS_SECONDS = 1.0, CHEAT_SINGLE_OVERHEAT_SECONDS = 2.5;
    static final double PARRY_STAGGER_SECONDS = 1.2;
    static final double PHASE_SHIFT_SECONDS = 1.0;
    static final double COOLDOWN_SECONDS = 1.0;
    static final double ARENA_RADIUS = 196;
    static final double SLOW_ZONE_RADIUS = 135;
    static final double SLOW_WALK_MULTIPLIER = 0.65;
    static final Point2D MUZZLE = new Point2D(0, -10);
    static final List<Point2D> PLATES = List.of(
            new Point2D(-84, 78),
            new Point2D(0, 92),
            new Point2D(84, 78)
    );

    private static final Symbol[] ATTACK_SYMBOLS = {Symbol.ARC, Symbol.FIRE, Symbol.MIRROR, Symbol.HIVE};

    private final double maxHp;
    private final Random rng;
    private final Symbol[][] loops = new Symbol[3][6];
    private final int[] wheelIndex = new int[3];
    private final boolean[] locked = new boolean[3];
    private final Symbol[][] overrideCell = new Symbol[3][3];
    private final int[] activeTiers = new int[Symbol.values().length];

    private final List<Payline> paylines = new ArrayList<>();
    private final List<LaserBeam> lasers = new ArrayList<>();
    private final List<ThunderMark> thunderMarks = new ArrayList<>();
    private final List<FireBomb> fireBombs = new ArrayList<>();
    private final List<FirePool> firePools = new ArrayList<>();
    private final List<FireRing> fireRings = new ArrayList<>();
    private final List<DealerOrb> orbs = new ArrayList<>();
    private final List<DealerBolt> bolts = new ArrayList<>();
    private final List<HomingBee> bees = new ArrayList<>();

    private final List<Point2D> struckThunders = new ArrayList<>();
    private final List<Point2D> detonatedBombs = new ArrayList<>();

    private double hp;
    private Step step = Step.TRANSITION;
    private double remaining = TRANSITION_SECONDS, duration = TRANSITION_SECONDS;
    private boolean phase2, shieldNextRound, cheatAttemptedThisRound;
    private boolean forceNextCheat;
    private Point2D energyOrb;
    private boolean energyOrbSpawned, energyOrbCollected;
    private int activeColumn = -1;
    private double columnRemaining, scrollTimer, lockCooldown, shieldHitDebounce;
    private int shieldedColumn = -1, shieldHitsRemaining;
    private double shieldOpenRemaining;
    private int cheatRow = -1, cheatColumn = -1;
    private Symbol cheatReplacement;
    private int lastJamCount;
    private boolean diagonalBonusActive;
    private double mirrorShieldRemaining;
    private boolean mirrorFullShield;
    private double slowZoneRemaining;
    private double laserHitCooldown, firePoolCooldown, hiveWave2Delay;
    private boolean hiveWave2Pending;
    private int nextBeeId = 1;
    private Point2D player = new Point2D(0, 120);
    private OverheatReward pendingOverheatReward;
    private int pendingPlayerDamage;
    private int pendingFireDamage;
    private int roundNumber;

    DealerEncounter() { this(MAX_HP, new Random(103)); }
    DealerEncounter(double maxHp) { this(maxHp, new Random(103)); }
    DealerEncounter(double maxHp, Random rng) {
        this.maxHp = Double.isFinite(maxHp) && maxHp > 0 ? maxHp : MAX_HP;
        this.hp = this.maxHp;
        this.rng = rng == null ? new Random(103) : rng;
        prepareReels(false);
    }

    // --- Public read-only accessors ---

    double hp() { return hp; }
    double maxHp() { return maxHp; }
    Step step() { return step; }
    double remaining() { return remaining; }
    double duration() { return duration; }
    double progress() { return duration <= 0 ? 1 : 1 - Math.clamp(remaining / duration, 0, 1); }
    boolean phase2() { return phase2; }
    int activeColumn() { return activeColumn; }
    double columnRemaining() { return columnRemaining; }
    double stepTick() { return phase2 ? STEP_TICK_P2 : STEP_TICK_P1; }
    double scrollProgress() { return Math.clamp(scrollTimer / stepTick(), 0, 1); }
    boolean columnLocked(int col) { return col >= 0 && col < 3 && locked[col]; }
    int shieldedColumn() { return shieldedColumn; }
    int shieldHitsRemaining() { return shieldHitsRemaining; }
    double shieldOpenRemaining() { return shieldOpenRemaining; }
    boolean isColumnShielded(int col) {
        return col >= 0 && col == shieldedColumn && shieldHitsRemaining > 0 && shieldOpenRemaining <= 0;
    }
    int cheatColumn() { return step == Step.CHEAT_WINDOW ? cheatColumn : -1; }
    int cheatRow() { return step == Step.CHEAT_WINDOW ? cheatRow : -1; }
    Symbol cheatReplacement() { return cheatReplacement; }
    int lastJamCount() { return lastJamCount; }
    boolean diagonalBonusActive() { return diagonalBonusActive; }
    boolean mirrorShieldActive() { return mirrorShieldRemaining > 0; }
    boolean mirrorFullShield() { return mirrorShieldRemaining > 0 && mirrorFullShield; }
    double mirrorShieldRemaining() { return mirrorShieldRemaining; }
    double slowZoneRemaining() { return slowZoneRemaining; }
    int activeTier(Symbol symbol) { return symbol == null ? 0 : activeTiers[symbol.ordinal()]; }
    int roundNumber() { return roundNumber; }

    Symbol symbolAt(int row, int col) {
        if (row < 0 || row >= 3 || col < 0 || col >= 3) return Symbol.ARC;
        if (overrideCell[row][col] != null) return overrideCell[row][col];
        int idx = Math.floorMod(wheelIndex[col] + (row - 1), 6);
        return loops[col][idx];
    }

    boolean isPlateLit(int col) {
        if (col < 0 || col >= 3) return false;
        if (step == Step.SPIN_REELS) return col == activeColumn && !locked[col];
        if (step == Step.CHEAT_WINDOW) return col == cheatColumn;
        return false;
    }

    List<Payline> paylines() { return Collections.unmodifiableList(paylines); }
    List<LaserBeam> lasers() { return Collections.unmodifiableList(lasers); }
    List<ThunderMark> thunderMarks() { return Collections.unmodifiableList(thunderMarks); }
    List<FireBomb> fireBombs() { return Collections.unmodifiableList(fireBombs); }
    List<FirePool> firePools() { return Collections.unmodifiableList(firePools); }
    List<FireRing> fireRings() { return Collections.unmodifiableList(fireRings); }
    List<DealerOrb> orbs() { return Collections.unmodifiableList(orbs); }
    List<DealerBolt> bolts() { return Collections.unmodifiableList(bolts); }
    List<HomingBee> bees() { return Collections.unmodifiableList(bees); }

    double walkMultiplier(Point2D localFeet) {
        if (slowZoneRemaining <= 0 || localFeet == null) return 1.0;
        return localFeet.magnitude() <= SLOW_ZONE_RADIUS ? SLOW_WALK_MULTIPLIER : 1.0;
    }

    OverheatReward pollOverheatReward() {
        var r = pendingOverheatReward;
        pendingOverheatReward = null;
        return r;
    }

    int pollPlayerDamage() {
        int d = pendingPlayerDamage;
        pendingPlayerDamage = 0;
        return d;
    }

    int pollFireDamage() {
        int d = pendingFireDamage;
        pendingFireDamage = 0;
        return d;
    }

    List<Point2D> pollStruckThunders() {
        if (struckThunders.isEmpty()) return List.of();
        var copy = List.copyOf(struckThunders);
        struckThunders.clear();
        return copy;
    }

    List<Point2D> pollDetonatedBombs() {
        if (detonatedBombs.isEmpty()) return List.of();
        var copy = List.copyOf(detonatedBombs);
        detonatedBombs.clear();
        return copy;
    }

    // --- Test / adapter helpers ---

    void forceNextCheatForTest(boolean force) { this.forceNextCheat = force; }

    void setGridForTest(Symbol[][] grid3x3) {
        if (grid3x3 == null || grid3x3.length != 3) return;
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                overrideCell[r][c] = grid3x3[r][c];
            }
        }
        evaluatePaylines();
    }

    void clearHostileProjectiles() {
        orbs.clear();
        bolts.clear();
        bees.clear();
        fireBombs.clear();
        thunderMarks.clear();
        lasers.clear();
        fireRings.clear();
    }

    void removeOrb(int index) {
        if (index >= 0 && index < orbs.size()) orbs.remove(index);
    }

    void updateOrb(int index, DealerOrb orb) {
        if (index >= 0 && index < orbs.size() && orb != null) orbs.set(index, orb);
    }

    void addOrb(DealerOrb orb) {
        if (orb != null) orbs.add(orb);
    }

    void removeBolt(int index) {
        if (index >= 0 && index < bolts.size()) bolts.remove(index);
    }

    void updateBolt(int index, DealerBolt bolt) {
        if (index >= 0 && index < bolts.size() && bolt != null) bolts.set(index, bolt);
    }

    boolean damageBee(int beeId, double amount) {
        if (!Double.isFinite(amount) || amount <= 0) return false;
        for (int i = 0; i < bees.size(); i++) {
            var b = bees.get(i);
            if (b.id() == beeId) {
                double nextHp = b.hp() - amount;
                if (nextHp <= 0) {
                    bees.remove(i);
                    return true;
                }
                bees.set(i, new HomingBee(b.id(), b.at(), b.velocity(), b.remaining(), nextHp));
                return false;
            }
        }
        return false;
    }

    // --- Damage & Counters ---

    double damage(double amount) {
        return damage(amount, null);
    }

    /**
     * Applies gunfire/ability damage to the Boss.
     * @param fromLocal optional attacker position in Boss-local coordinates (for directional front Mirror Shield).
     */
    double damage(double amount, Point2D fromLocal) {
        if (!Double.isFinite(amount) || !(amount > 0) || hp <= 0 || step == Step.CLEARED || step == Step.PHASE_SHIFT) {
            return 0;
        }
        if (fromLocal != null && Double.isFinite(fromLocal.getX()) && Double.isFinite(fromLocal.getY())) {
            player = fromLocal;
        }
        if (mirrorShieldRemaining > 0) {
            boolean blocked = mirrorFullShield || fromLocal == null || fromLocal.getY() >= -12;
            if (blocked) return 0;
        }
        double mult = step == Step.OVERHEAT ? OVERHEAT_DAMAGE_MULT : NORMAL_DAMAGE_MULT;
        return applyRawDamage(amount * mult);
    }

    /**
     * Applies true counter damage when the player reflects a heavy Mirror Orb back into the Boss.
     * Bypasses 0.8x plating and shatters any active Mirror Shield; perfect parry deals 50 HP and staggers!
     */
    double applyOrbCounter(boolean perfect) {
        if (hp <= 0 || step == Step.CLEARED || step == Step.PHASE_SHIFT) return 0;
        mirrorShieldRemaining = 0;
        mirrorFullShield = false;
        double dealt = applyRawDamage(perfect ? PERFECT_PARRY_DAMAGE : NORMAL_PARRY_DAMAGE);
        if (perfect && step != Step.CLEARED && step != Step.PHASE_SHIFT) {
            clearHostileProjectiles();
            firePools.clear();
            slowZoneRemaining = 0;
            hiveWave2Pending = false;
            begin(Step.OVERHEAT, PARRY_STAGGER_SECONDS);
        }
        return dealt;
    }

    private double applyRawDamage(double scaled) {
        if (!Double.isFinite(scaled) || scaled <= 0 || hp <= 0) return 0;
        double before = hp;
        hp = Math.max(0, hp - scaled);
        if (!phase2 && hp <= maxHp / 2.0) {
            hp = maxHp / 2.0;
            enterPhaseShift();
        } else if (hp == 0) {
            defeat();
        }
        return before - hp;
    }

    private void enterPhaseShift() {
        phase2 = true;
        shieldNextRound = true;
        if (!energyOrbSpawned) {
            energyOrbSpawned = true;
            energyOrb = BossEnergyOrb.spawnPoint(player, ARENA_RADIUS, 64);
        }
        mirrorShieldRemaining = 0;
        mirrorFullShield = false;
        slowZoneRemaining = 0;
        hiveWave2Pending = false;
        clearHostileProjectiles();
        firePools.clear();
        activeColumn = -1;
        shieldedColumn = -1;
        cheatColumn = -1;
        cheatRow = -1;
        begin(Step.PHASE_SHIFT, PHASE_SHIFT_SECONDS);
    }

    void defeat() {
        hp = 0;
        energyOrb = null;
        mirrorShieldRemaining = 0;
        mirrorFullShield = false;
        slowZoneRemaining = 0;
        hiveWave2Pending = false;
        clearHostileProjectiles();
        firePools.clear();
        activeColumn = -1;
        shieldedColumn = -1;
        cheatColumn = -1;
        cheatRow = -1;
        step = Step.CLEARED;
        remaining = 0;
        duration = 1;
    }

    Point2D energyOrb() { return energyOrb; }

    boolean pollEnergyOrbCollected() {
        boolean collected = energyOrbCollected;
        energyOrbCollected = false;
        return collected;
    }

    // --- Target Plate Interaction ---

    PlateHitResult hitPlate(int col, WeaponState.Profile weapon, boolean piercing) {
        if (col < 0 || col >= 3 || step == Step.CLEARED) return PlateHitResult.IGNORED;

        if (step == Step.CHEAT_WINDOW) {
            if (col != cheatColumn) return PlateHitResult.IGNORED;
            // Caught the Dealer cheating! Keep JAM intact and trigger bonus Overheat!
            cheatColumn = -1;
            cheatRow = -1;
            cheatReplacement = null;
            int jams = Math.max(1, lastJamCount);
            double dur = jams >= 3 ? OVERHEAT_THREE_SECONDS + CHEAT_BONUS_SECONDS
                    : jams == 2 ? OVERHEAT_TWO_SECONDS + CHEAT_BONUS_SECONDS
                    : CHEAT_SINGLE_OVERHEAT_SECONDS;
            enterOverheat(jams, dur, true);
            return PlateHitResult.CHEAT_CAUGHT;
        }

        if (step != Step.SPIN_REELS || col != activeColumn || locked[col]) {
            return PlateHitResult.IGNORED;
        }

        if (isColumnShielded(col)) {
            boolean bypass = weapon == WeaponState.Profile.SNIPER || piercing;
            if (bypass) {
                shieldOpenRemaining = SHIELD_KNOCK_SECONDS;
                lockActiveColumn();
                return PlateHitResult.PIERCED_LOCK;
            }
            if (shieldHitDebounce > 0) return PlateHitResult.IGNORED;
            shieldHitDebounce = SHIELD_DEBOUNCE_SECONDS;
            shieldHitsRemaining = Math.max(0, shieldHitsRemaining - 1);
            if (shieldHitsRemaining == 0) {
                shieldOpenRemaining = SHIELD_KNOCK_SECONDS;
                return PlateHitResult.SHIELD_BROKEN;
            }
            return PlateHitResult.SHIELD_HIT;
        }

        if (lockCooldown > 0) return PlateHitResult.IGNORED;
        lockActiveColumn();
        return PlateHitResult.LOCKED;
    }

    private void lockActiveColumn() {
        if (activeColumn < 0 || activeColumn >= 3) return;
        locked[activeColumn] = true;
        activeColumn++;
        columnRemaining = REEL_WINDOW_SECONDS;
        lockCooldown = ANTI_ACCIDENTAL_SECONDS;
        if (activeColumn >= 3) {
            activeColumn = -1;
            evaluatePaylines();
            begin(Step.RESULT_HOLD, RESULT_HOLD_SECONDS);
        }
    }

    // --- Reel Generation & 3x3 Payline Evaluation ---

    private void prepareReels(boolean assignShield) {
        roundNumber++;
        cheatAttemptedThisRound = false;
        cheatColumn = -1;
        cheatRow = -1;
        cheatReplacement = null;
        diagonalBonusActive = false;
        lastJamCount = 0;
        paylines.clear();
        Arrays.fill(activeTiers, 0);
        for (int r = 0; r < 3; r++) Arrays.fill(overrideCell[r], null);
        Arrays.fill(locked, false);

        Symbol bias = ATTACK_SYMBOLS[rng.nextInt(ATTACK_SYMBOLS.length)];
        for (int c = 0; c < 3; c++) {
            List<Symbol> wheel = new ArrayList<>(List.of(
                    Symbol.ARC, Symbol.FIRE, Symbol.MIRROR, Symbol.HIVE, bias, Symbol.JAM));
            Collections.shuffle(wheel, rng);
            for (int i = 0; i < 6; i++) loops[c][i] = wheel.get(i);
            wheelIndex[c] = rng.nextInt(6);
        }
        scrollTimer = 0;
        lockCooldown = 0;
        shieldHitDebounce = 0;
        shieldOpenRemaining = 0;

        if (assignShield && (phase2 || shieldNextRound)) {
            shieldedColumn = rng.nextInt(3);
            shieldHitsRemaining = 2;
            shieldNextRound = false;
        } else {
            shieldedColumn = -1;
            shieldHitsRemaining = 0;
        }
    }

    private void evaluatePaylines() {
        paylines.clear();
        Arrays.fill(activeTiers, 0);
        diagonalBonusActive = false;

        int[][] lines = phase2
                ? new int[][]{{1, 0, 1, 1, 1, 2}, {0, 0, 1, 1, 2, 2}, {2, 0, 1, 1, 0, 2}}
                : new int[][]{{1, 0, 1, 1, 1, 2}};

        int bestJam = 0;
        for (int lineIdx = 0; lineIdx < lines.length; lineIdx++) {
            int[] coords = lines[lineIdx];
            Symbol a = symbolAt(coords[0], coords[1]);
            Symbol b = symbolAt(coords[2], coords[3]);
            Symbol c = symbolAt(coords[4], coords[5]);
            int[] counts = new int[Symbol.values().length];
            counts[a.ordinal()]++;
            counts[b.ordinal()]++;
            counts[c.ordinal()]++;

            int jams = counts[Symbol.JAM.ordinal()];
            bestJam = Math.max(bestJam, jams);

            Symbol top = null;
            int topCount = 0;
            for (Symbol s : ATTACK_SYMBOLS) {
                int cnt = counts[s.ordinal()];
                if (cnt > topCount) {
                    topCount = cnt;
                    top = s;
                }
            }
            paylines.add(new Payline(lineIdx, a, b, c, top, topCount, jams));

            if (lineIdx == 0) {
                for (Symbol s : ATTACK_SYMBOLS) {
                    activeTiers[s.ordinal()] = Math.max(activeTiers[s.ordinal()], counts[s.ordinal()]);
                }
            } else {
                // Phase 2 diagonals upgrade attacks when 2 or 3 matching symbols align diagonally!
                for (Symbol s : ATTACK_SYMBOLS) {
                    int cnt = counts[s.ordinal()];
                    if (cnt >= 2 && cnt > activeTiers[s.ordinal()]) {
                        activeTiers[s.ordinal()] = cnt;
                        diagonalBonusActive = true;
                    }
                }
            }
        }
        lastJamCount = bestJam;
    }

    private boolean tryStartCheatWindow() {
        if (!phase2 || cheatAttemptedThisRound) return false;
        if (lastJamCount < 1 || lastJamCount > 2) return false;
        cheatAttemptedThisRound = true;
        if (!forceNextCheat && rng.nextDouble() >= CHEAT_TRIGGER_CHANCE) return false;
        forceNextCheat = false;

        // Locate a JAM cell on an active payline (preferring a line that already has >=2 JAMs).
        int[][] lines = {{1, 0, 1, 1, 1, 2}, {0, 0, 1, 1, 2, 2}, {2, 0, 1, 1, 0, 2}};
        int bestLine = -1, bestLineJams = -1;
        for (var pl : paylines) {
            if (pl.jamCount() > bestLineJams && pl.jamCount() > 0) {
                bestLineJams = pl.jamCount();
                bestLine = pl.index();
            }
        }
        if (bestLine < 0) return false;
        int[] coords = lines[bestLine];
        for (int k = 0; k < 3; k++) {
            int r = coords[k * 2], c = coords[k * 2 + 1];
            if (symbolAt(r, c) == Symbol.JAM) {
                cheatRow = r;
                cheatColumn = c;
                break;
            }
        }
        if (cheatColumn < 0) return false;
        Symbol preferred = paylines.get(bestLine).winningSymbol();
        cheatReplacement = preferred != null && preferred.isAttack()
                ? preferred
                : ATTACK_SYMBOLS[rng.nextInt(ATTACK_SYMBOLS.length)];
        begin(Step.CHEAT_WINDOW, CHEAT_WINDOW_SECONDS);
        return true;
    }

    private void resolveAfterHold() {
        evaluatePaylines();
        if (lastJamCount >= 2) {
            double dur = lastJamCount >= 3 ? OVERHEAT_THREE_SECONDS : OVERHEAT_TWO_SECONDS;
            enterOverheat(lastJamCount, dur, false);
        } else {
            launchAttacks();
        }
    }

    private void enterOverheat(int jamCount, double seconds, boolean fromCheat) {
        clearHostileProjectiles();
        firePools.clear();
        mirrorShieldRemaining = 0;
        mirrorFullShield = false;
        slowZoneRemaining = 0;
        hiveWave2Pending = false;
        shieldNextRound = true;
        boolean superJackpot = jamCount >= 3;
        pendingOverheatReward = new OverheatReward(
                superJackpot ? 12 : 6,
                superJackpot ? 40 : 20,
                superJackpot ? 50 : 25,
                superJackpot ? 1 : 0,
                superJackpot,
                fromCheat
        );
        begin(Step.OVERHEAT, seconds);
    }

    // --- 4+1 Modular Attack Spawners ---

    private void launchAttacks() {
        int arc = activeTier(Symbol.ARC);
        int fire = activeTier(Symbol.FIRE);
        int mirror = activeTier(Symbol.MIRROR);
        int hive = activeTier(Symbol.HIVE);

        // If any symbol hit a Tier-3 Jackpot, keep the arena readable by prioritizing the Jackpot
        // and capping incidental secondary skills to Tier 1.
        boolean hasJackpot = arc >= 3 || fire >= 3 || mirror >= 3 || hive >= 3;
        if (hasJackpot) {
            if (arc < 3) arc = Math.min(arc, 1);
            if (fire < 3) fire = Math.min(fire, 1);
            if (mirror < 3) mirror = Math.min(mirror, 1);
            if (hive < 3) hive = Math.min(hive, 1);
        }

        double aimAngle = Math.atan2(player.getY() - MUZZLE.getY(), player.getX() - MUZZLE.getX());
        double attackDuration = 3.0;

        // 1. ARC
        if (arc == 1) {
            lasers.add(new LaserBeam(MUZZLE, aimAngle, 0.60, 0.60, 0.55, 0.55, 0.0, 9));
        } else if (arc == 2) {
            lasers.add(new LaserBeam(MUZZLE, aimAngle - Math.PI / 4, 0.65, 0.65, 0.65, 0.65, 0.0, 9));
            lasers.add(new LaserBeam(MUZZLE, aimAngle + Math.PI / 4, 0.65, 0.65, 0.65, 0.65, 0.0, 9));
            thunderMarks.add(new ThunderMark(clampInArena(player), 34, 0.85, 0.85));
            Point2D perp = new Point2D(-Math.sin(aimAngle), Math.cos(aimAngle)).multiply(72);
            thunderMarks.add(new ThunderMark(clampInArena(player.add(perp)), 34, 1.15, 1.15));
            attackDuration = Math.max(attackDuration, 3.3);
        } else if (arc >= 3) {
            for (int i = 0; i < 4; i++) {
                lasers.add(new LaserBeam(MUZZLE, aimAngle + i * (Math.PI / 2),
                        0.75, 0.75, 2.6, 2.6, phase2 ? 0.72 : 0.58, 10));
            }
            for (int i = 0; i < 4; i++) {
                double a = aimAngle + Math.PI / 4 + i * (Math.PI / 2);
                Point2D pt = new Point2D(Math.cos(a), Math.sin(a)).multiply(126);
                thunderMarks.add(new ThunderMark(pt, 34, 1.0 + i * 0.35, 1.0 + i * 0.35));
            }
            attackDuration = Math.max(attackDuration, 3.9);
        }

        // 2. FIRE
        if (fire == 1) {
            fireBombs.add(new FireBomb(MUZZLE, clampInArena(player), 0, 0.75, 42));
            Point2D side = new Point2D(-Math.sin(aimAngle), Math.cos(aimAngle)).multiply(66);
            fireBombs.add(new FireBomb(MUZZLE, clampInArena(player.add(side)), 0, 0.95, 42));
        } else if (fire == 2) {
            for (int i = -1; i <= 1; i++) {
                Point2D side = new Point2D(-Math.sin(aimAngle), Math.cos(aimAngle)).multiply(i * 64);
                fireBombs.add(new FireBomb(MUZZLE, clampInArena(player.add(side)), 0, 0.72 + (i + 1) * 0.22, 42));
            }
            for (int i = -2; i <= 2; i++) {
                double a = aimAngle + i * 0.26;
                bolts.add(new DealerBolt(MUZZLE, new Point2D(Math.cos(a), Math.sin(a)).multiply(148)));
            }
            attackDuration = Math.max(attackDuration, 3.4);
        } else if (fire >= 3) {
            fireRings.add(new FireRing(36, 192, 112, false));
            for (int i = 0; i < 4; i++) {
                double a = aimAngle + i * (Math.PI / 2) + 0.35;
                fireBombs.add(new FireBomb(MUZZLE, new Point2D(Math.cos(a), Math.sin(a)).multiply(112),
                        0, 0.80 + i * 0.16, 44));
            }
            attackDuration = Math.max(attackDuration, 3.8);
        }

        // 3. MIRROR
        if (mirror == 1) {
            spawnMirrorOrb(aimAngle, 136);
        } else if (mirror == 2) {
            mirrorShieldRemaining = 3.0;
            mirrorFullShield = false;
            spawnMirrorOrb(aimAngle - 0.18, 136);
            spawnMirrorOrb(aimAngle + 0.18, 126);
            attackDuration = Math.max(attackDuration, 3.3);
        } else if (mirror >= 3) {
            mirrorShieldRemaining = 3.5;
            mirrorFullShield = true;
            for (int i = -1; i <= 1; i++) {
                spawnMirrorOrb(aimAngle + i * 0.28, 138 - Math.abs(i) * 10);
            }
            attackDuration = Math.max(attackDuration, 3.8);
        }

        // 4. HIVE
        if (hive == 1) {
            spawnBeeRing(4, aimAngle, 56);
        } else if (hive == 2) {
            spawnBeeRing(8, aimAngle, 64);
            attackDuration = Math.max(attackDuration, 3.4);
        } else if (hive >= 3) {
            spawnBeeRing(6, aimAngle, 62);
            hiveWave2Pending = true;
            hiveWave2Delay = 1.25;
            slowZoneRemaining = 3.2;
            attackDuration = Math.max(attackDuration, 4.0);
        }

        begin(Step.ATTACK, attackDuration);
    }

    private void spawnMirrorOrb(double angle, double speed) {
        Point2D dir = new Point2D(Math.cos(angle), Math.sin(angle));
        orbs.add(new DealerOrb(MUZZLE.add(dir.multiply(28)), dir.multiply(speed), true));
    }

    private void spawnBeeRing(int count, double baseAngle, double startRadius) {
        for (int i = 0; i < count; i++) {
            double a = baseAngle + (Math.PI * 2 * i) / count;
            Point2D pos = new Point2D(Math.cos(a) * startRadius, Math.sin(a) * startRadius);
            Point2D vel = new Point2D(Math.cos(a), Math.sin(a)).multiply(74);
            bees.add(new HomingBee(nextBeeId++, pos, vel, 4.2, 12));
        }
    }

    private static Point2D clampInArena(Point2D p) {
        double mag = p.magnitude();
        if (mag <= ARENA_RADIUS - 28) return p;
        return p.multiply((ARENA_RADIUS - 28) / mag);
    }

    // --- Frame Update ---

    void advance(double dt, Point2D localFeet) {
        if (step == Step.CLEARED || !Double.isFinite(dt) || dt <= 0
                || localFeet == null || !Double.isFinite(localFeet.getX()) || !Double.isFinite(localFeet.getY())) {
            return;
        }
        player = localFeet;
        if (energyOrb != null) {
            energyOrb = BossEnergyOrb.stepPickup(energyOrb, localFeet, dt);
            if (energyOrb == null) energyOrbCollected = true;
        }
        lockCooldown = Math.max(0, lockCooldown - dt);
        shieldHitDebounce = Math.max(0, shieldHitDebounce - dt);
        shieldOpenRemaining = Math.max(0, shieldOpenRemaining - dt);
        mirrorShieldRemaining = Math.max(0, mirrorShieldRemaining - dt);
        if (mirrorShieldRemaining <= 0) mirrorFullShield = false;
        slowZoneRemaining = Math.max(0, slowZoneRemaining - dt);
        laserHitCooldown = Math.max(0, laserHitCooldown - dt);
        firePoolCooldown = Math.max(0, firePoolCooldown - dt);

        updateAttacks(dt, localFeet);

        if (step == Step.SPIN_REELS) {
            advanceSpinning(dt);
            return;
        }

        remaining -= dt;
        if (remaining > 1e-9) return;

        switch (step) {
            case TRANSITION -> {
                prepareReels(true);
                activeColumn = 0;
                columnRemaining = REEL_WINDOW_SECONDS;
                begin(Step.SPIN_REELS, REEL_WINDOW_SECONDS * 3);
            }
            case RESULT_HOLD -> {
                if (!tryStartCheatWindow()) resolveAfterHold();
            }
            case CHEAT_WINDOW -> {
                if (cheatRow >= 0 && cheatColumn >= 0 && cheatReplacement != null) {
                    overrideCell[cheatRow][cheatColumn] = cheatReplacement;
                }
                cheatRow = -1;
                cheatColumn = -1;
                cheatReplacement = null;
                resolveAfterHold();
            }
            case ATTACK -> {
                lasers.clear();
                thunderMarks.clear();
                fireRings.clear();
                mirrorShieldRemaining = 0;
                mirrorFullShield = false;
                hiveWave2Pending = false;
                begin(Step.COOLDOWN, COOLDOWN_SECONDS);
            }
            case OVERHEAT, COOLDOWN, PHASE_SHIFT -> begin(Step.TRANSITION, TRANSITION_SECONDS);
            default -> { }
        }
    }

    private void advanceSpinning(double dt) {
        double tick = stepTick();
        scrollTimer += dt;
        while (scrollTimer >= tick) {
            scrollTimer -= tick;
            for (int c = Math.max(0, activeColumn); c < 3; c++) {
                if (!locked[c]) wheelIndex[c] = (wheelIndex[c] + 1) % 6;
            }
        }
        columnRemaining -= dt;
        remaining = Math.max(0, remaining - dt);
        if (columnRemaining <= 1e-9) {
            lockActiveColumn();
        }
    }

    private void updateAttacks(double dt, Point2D localFeet) {
        if (hiveWave2Pending && step == Step.ATTACK) {
            hiveWave2Delay -= dt;
            if (hiveWave2Delay <= 0) {
                hiveWave2Pending = false;
                double aim = Math.atan2(localFeet.getY(), localFeet.getX());
                spawnBeeRing(6, aim + Math.PI / 6, 68);
            }
        }

        // Lasers
        for (int i = lasers.size() - 1; i >= 0; i--) {
            var b = lasers.get(i);
            if (b.warnRemaining() > 0) {
                double nextWarn = Math.max(0, b.warnRemaining() - dt);
                lasers.set(i, new LaserBeam(b.origin(), b.angle(), nextWarn, b.warnDuration(),
                        b.activeRemaining(), b.activeDuration(), b.angularSpeed(), b.halfWidth()));
            } else {
                double nextActive = b.activeRemaining() - dt;
                double nextAngle = b.angle() + b.angularSpeed() * dt;
                if (nextActive <= 0) {
                    lasers.remove(i);
                } else {
                    var updated = new LaserBeam(b.origin(), nextAngle, 0, b.warnDuration(),
                            nextActive, b.activeDuration(), b.angularSpeed(), b.halfWidth());
                    lasers.set(i, updated);
                    if (laserHitCooldown <= 0 && laserHitsPoint(updated, localFeet)) {
                        pendingPlayerDamage += 1;
                        laserHitCooldown = 0.55;
                    }
                }
            }
        }

        // Thunder marks
        for (int i = thunderMarks.size() - 1; i >= 0; i--) {
            var m = thunderMarks.get(i);
            double next = m.remaining() - dt;
            if (next <= 0) {
                thunderMarks.remove(i);
                struckThunders.add(m.at());
                if (localFeet.distance(m.at()) <= m.radius()) pendingPlayerDamage += 1;
            } else {
                thunderMarks.set(i, new ThunderMark(m.at(), m.radius(), next, m.duration()));
            }
        }

        // Fire bombs
        for (int i = fireBombs.size() - 1; i >= 0; i--) {
            var fb = fireBombs.get(i);
            double nextElapsed = fb.elapsed() + dt;
            if (nextElapsed >= fb.flightTime()) {
                fireBombs.remove(i);
                detonatedBombs.add(fb.target());
                if (localFeet.distance(fb.target()) <= fb.blastRadius()) pendingFireDamage += 1;
                firePools.add(new FirePool(fb.target(), 34, 1.5, 1.5));
            } else {
                fireBombs.set(i, new FireBomb(fb.start(), fb.target(), nextElapsed, fb.flightTime(), fb.blastRadius()));
            }
        }

        // Fire pools
        for (int i = firePools.size() - 1; i >= 0; i--) {
            var fp = firePools.get(i);
            double next = fp.remaining() - dt;
            if (next <= 0) {
                firePools.remove(i);
            } else {
                firePools.set(i, new FirePool(fp.at(), fp.radius(), next, fp.duration()));
                if (firePoolCooldown <= 0 && localFeet.distance(fp.at()) <= fp.radius()) {
                    pendingFireDamage += 1;
                    firePoolCooldown = 0.65;
                }
            }
        }

        // Fire rings
        for (int i = fireRings.size() - 1; i >= 0; i--) {
            var fr = fireRings.get(i);
            double nextR = fr.radius() + fr.speed() * dt;
            boolean hit = fr.hitPlayer();
            if (!hit) {
                double dist = localFeet.magnitude();
                if (dist >= fr.radius() - 9 && dist <= nextR + 9) {
                    hit = true;
                    pendingFireDamage += 1;
                }
            }
            if (nextR >= fr.maxRadius()) fireRings.remove(i);
            else fireRings.set(i, new FireRing(nextR, fr.maxRadius(), fr.speed(), hit));
        }

        // Homing bees
        for (int i = bees.size() - 1; i >= 0; i--) {
            var bee = bees.get(i);
            double nextRem = bee.remaining() - dt;
            if (nextRem <= 0) {
                bees.remove(i);
                continue;
            }
            Point2D toPlayer = localFeet.subtract(bee.at());
            double curAngle = Math.atan2(bee.velocity().getY(), bee.velocity().getX());
            double targetAngle = Math.atan2(toPlayer.getY(), toPlayer.getX());
            double diff = Math.atan2(Math.sin(targetAngle - curAngle), Math.cos(targetAngle - curAngle));
            double maxTurn = 2.0 * dt;
            double newAngle = curAngle + Math.clamp(diff, -maxTurn, maxTurn);
            double speed = bee.velocity().magnitude();
            Point2D newVel = new Point2D(Math.cos(newAngle), Math.sin(newAngle)).multiply(speed);
            Point2D nextPos = bee.at().add(newVel.multiply(dt));
            if (nextPos.distance(localFeet) <= 13) {
                bees.remove(i);
                pendingPlayerDamage += 1;
            } else if (nextPos.magnitude() > ARENA_RADIUS + 24) {
                bees.remove(i);
            } else {
                bees.set(i, new HomingBee(bee.id(), nextPos, newVel, nextRem, bee.hp()));
            }
        }
    }

    private static boolean laserHitsPoint(LaserBeam b, Point2D pt) {
        double dx = Math.cos(b.angle()), dy = Math.sin(b.angle());
        double rx = pt.getX() - b.origin().getX(), ry = pt.getY() - b.origin().getY();
        double along = rx * dx + ry * dy;
        if (along < 12 || along > ARENA_RADIUS + 24) return false;
        double across = Math.abs(rx * dy - ry * dx);
        return across <= b.halfWidth() + 7;
    }

    private void begin(Step next, double seconds) {
        step = next;
        duration = remaining = Math.max(0.01, seconds);
    }
}
