package com.chambyrinth;

import com.chambyrinth.map.RoomKind;
import com.chambyrinth.map.RoomNode;

/** A small optional objective attached to one combat room. */
final class RoomBounty {
    enum Kind { PERFECT_PARRY, TRAP_KILL, SPEED_CLEAR, NO_HEALTH_LOSS }

    private final Kind kind;
    private final int target;
    private final double timeLimit;
    private final int rewardTickets;
    private int progress;
    private double elapsed;
    private boolean started, failed, resolved;

    RoomBounty(Kind kind, int target, double timeLimit, int rewardTickets) {
        this.kind = kind;
        this.target = Math.max(1, target);
        this.timeLimit = Math.max(0, timeLimit);
        this.rewardTickets = Math.max(0, rewardTickets);
    }

    static RoomBounty forRoom(long seed, int stage, RoomNode room) {
        var layout = MeadowStudyLayout.forRoom(room);
        return forRoom(seed, stage, room.id(), room.kind(), layout != null && layout.hasEnvironmentalTraps());
    }

    /** Legacy roll for callers without layout data. Assumes all objectives are available. */
    static RoomBounty forRoom(long seed, int stage, int roomId, RoomKind roomKind) {
        return forRoom(seed, stage, roomId, roomKind, true);
    }

    private static RoomBounty forRoom(long seed, int stage, int roomId, RoomKind roomKind, boolean hasTraps) {
        if (roomKind != RoomKind.COMBAT && roomKind != RoomKind.ELITE) return null;
        long mixed = seed ^ ((long) stage * 0x9e3779b97f4a7c15L)
                ^ ((long) roomId * 0xc2b2ae3d27d4eb4fL);
        long roll = mixed ^ (mixed >>> 32);
        int index = Math.floorMod(roll, hasTraps ? 4 : 3);
        if (!hasTraps && index >= 1) index++; // Skip TRAP_KILL.
        return switch (index) {
            case 0 -> new RoomBounty(Kind.PERFECT_PARRY, 2, 0, 1);
            case 1 -> new RoomBounty(Kind.TRAP_KILL, 3, 0, 1);
            case 2 -> new RoomBounty(Kind.SPEED_CLEAR, 1, 30, 1);
            default -> new RoomBounty(Kind.NO_HEALTH_LOSS, 1, 0, 1);
        };
    }

    void start() {
        if (started || resolved) return;
        started = true;
        elapsed = 0;
        progress = 0;
        failed = false;
    }

    void advance(double dt) {
        if (!started || resolved || failed || !Double.isFinite(dt) || dt <= 0) return;
        elapsed += dt;
        if (kind == Kind.SPEED_CLEAR && elapsed > timeLimit + 1e-9) failed = true;
    }

    void perfectParry() { if (counts(Kind.PERFECT_PARRY)) progress = Math.min(target, progress + 1); }
    void trapKill() { if (counts(Kind.TRAP_KILL)) progress = Math.min(target, progress + 1); }
    void healthLost() { if (kind == Kind.NO_HEALTH_LOSS && started && !resolved) failed = true; }

    boolean completeOnClear() {
        if (!started || resolved) return false;
        resolved = true;
        return !failed && objectiveComplete();
    }

    boolean failed() { return failed; }
    boolean resolved() { return resolved; }
    int rewardTickets() { return rewardTickets; }
    Kind kind() { return kind; }
    int progress() { return progress; }
    int target() { return target; }
    double elapsed() { return elapsed; }
    double timeLimit() { return timeLimit; }

    String title() { return "房间悬赏"; }

    String description() {
        return switch (kind) {
            case PERFECT_PARRY -> "精准转机 · 完美弹反 2 次";
            case TRAP_KILL -> "借力打力 · 机关击倒 3 名敌人";
            case SPEED_CLEAR -> "疾风清场 · 30 秒内清空房间";
            case NO_HEALTH_LOSS -> "滴血不沾 · 不损失生命值通关";
        };
    }

    String status() {
        if (failed) return "悬赏失败 · " + description();
        if (objectiveComplete()) return "悬赏完成 · " + description();
        return switch (kind) {
            case PERFECT_PARRY -> "悬赏 " + progress + "/" + target + " 完美弹反";
            case TRAP_KILL -> "悬赏 " + progress + "/" + target + " 机关击杀";
            case SPEED_CLEAR -> "悬赏 " + Math.max(0, (int) Math.ceil(timeLimit - elapsed)) + " 秒内清房";
            case NO_HEALTH_LOSS -> "悬赏 · 生命值保持满";
        };
    }

    private boolean counts(Kind expected) { return started && !resolved && !failed && kind == expected; }

    private boolean objectiveComplete() {
        return switch (kind) {
            case PERFECT_PARRY, TRAP_KILL -> progress >= target;
            case SPEED_CLEAR, NO_HEALTH_LOSS -> true;
        };
    }

    record State(Kind kind, int target, double timeLimit, int rewardTickets, int progress, double elapsed,
                boolean started, boolean failed, boolean resolved) {}

    State save() {
        return new State(kind, target, timeLimit, rewardTickets, progress, elapsed, started, failed, resolved);
    }

    static RoomBounty restore(State s) {
        var result = new RoomBounty(s.kind, s.target, s.timeLimit, s.rewardTickets);
        result.progress = s.progress;
        result.elapsed = s.elapsed;
        result.started = s.started;
        result.failed = s.failed;
        result.resolved = s.resolved;
        return result;
    }
}
