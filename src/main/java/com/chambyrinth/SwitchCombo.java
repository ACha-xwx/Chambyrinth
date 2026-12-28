package com.chambyrinth;

import com.chambyrinth.WeaponState.Profile;
import static com.chambyrinth.WeaponState.Profile.*;

/** Per-run switch windows use gameplay time, including the pause during hit stop. */
final class SwitchCombo {
    static final double PERFECT = .15, WINDOW = .35, COOLDOWN = 2;
    static final double AUTO_INTERVAL = .065;
    static final double IDLE_LIMIT = 2;
    private static final double EPS = 1e-9;

    // Count the first hit, then roughly one second of fire at the weapon's base rate.
    static int requiredHits(Profile profile) {
        return 1 + (int) Math.round(1.0 / profile.interval);
    }

    enum Skill {
        FOCUS(PISTOL, SHOTGUN, "收束爆发"),
        RAPID(PISTOL, SMG, "急速倾泻"),
        MARK(PISTOL, SNIPER, "标记狙击"),
        BURST(SHOTGUN, PISTOL, "极速点射"),
        PURSUIT(SHOTGUN, SMG, "追击扫射"),
        PIERCE(SHOTGUN, SNIPER, "贯穿重击"),
        FINISHER(SMG, PISTOL, "余热重弹"),
        SHOCK(SMG, SHOTGUN, "震荡霰弹"),
        STEADY(SMG, SNIPER, "稳定狙击"),
        EXECUTE(SNIPER, PISTOL, "残血补枪"),
        RING(SNIPER, SHOTGUN, "环形击退"),
        FREE(SNIPER, SMG, "免耗扫射"),
        COUNTER(null, PISTOL, "反击点射"),
        WAVE(null, SHOTGUN, "反震冲击"),
        FURY(null, SMG, "反击火力"),
        RIPOSTE(null, SNIPER, "穿墙反狙");

        final Profile from, to;
        final String title;
        Skill(Profile from, Profile to, String title) {
            this.from = from;
            this.to = to;
            this.title = title;
        }
    }

    record Move(Skill skill, boolean perfect, Object target, int hits) {
        double duration() {
            return switch (skill) {
                case RAPID, FREE, FURY -> perfect ? 1.2 : .7;
                default -> 2;
            };
        }
        boolean sustained() { return skill == Skill.RAPID || skill == Skill.FREE || skill == Skill.FURY; }
        double rate() {
            return switch (skill) {
                case RAPID -> perfect ? 1.8 : 1.4;
                case FURY -> perfect ? 1.4 : 1.2;
                default -> 1;
            };
        }
        double damageMultiplier() {
            return switch (skill) {
                case FOCUS, PIERCE -> perfect ? 1.5 : 1.25;
                case FINISHER -> 1 + hits * (perfect ? .25 : .15);
                case FURY -> perfect ? 1.35 : 1.15;
                case MARK, RIPOSTE -> perfect ? 1.5 : 1;
                default -> 1;
            };
        }
        double critBonus() { return skill == Skill.STEADY ? hits * (perfect ? .12 : .06) : 0; }
        int automaticRounds() {
            return switch (skill) {
                case BURST, COUNTER -> perfect ? 3 : 2;
                case PURSUIT -> perfect ? 5 : 3;
                case EXECUTE -> perfect ? 2 : 1;
                case SHOCK, WAVE, RING -> 1;
                default -> 0;
            };
        }
        String grade() { return perfect ? "完美切枪" : "普通快切"; }
        String label() { return grade() + " · " + skill.title; }
    }

    // Discard late impacts from a previously equipped weapon, even after switching back.
    record Round(SwitchCombo owner, int sequence, Move move) {
        void hit(Profile profile, Object target) {
            if (owner != null && owner.sequence == sequence) owner.hit(profile, target);
        }
        void miss(Profile profile) {
            if (owner != null && owner.sequence == sequence && profile != EMERGENCY) owner.breakStreak();
        }
    }

    private static final Skill[] SKILLS = Skill.values();
    private final double[] readyAt = new double[SKILLS.length];
    private double now, opened, expires, nextAuto, feedbackUntil, idleAt;
    private int sequence, hits, rounds;
    private boolean window, parried;
    private Object target;
    private Move active, feedback;

    void advance(double dt) {
        now += dt;
        if (window && now > opened + WINDOW + EPS) {
            if (!parried) hits = 0;
            closeWindow();
        }
        if (hits > 0 && now + EPS >= idleAt) breakStreak();
        if (now + EPS >= expires) { active = null; rounds = 0; }
        if (now >= feedbackUntil) feedback = null;
    }

    void reset() {
        sequence++;
        closeWindow();
        active = feedback = null;
        rounds = hits = 0;
    }

    int hits() { return hits; }
    private void closeWindow() {
        window = parried = false;
        target = null;
    }
    private void breakStreak() {
        hits = 0;
        if (!parried) closeWindow();
    }
    private void hit(Profile profile, Object victim) {
        // Further hits cannot extend an open window or change its target.
        if (profile == EMERGENCY || window) return;
        if (++hits == requiredHits(profile)) open(false, victim);
    }
    void parry(Object attacker) {
        if (window && !parried) hits = 0;
        open(true, attacker);
    }
    private void open(boolean defense, Object victim) {
        parried = defense;
        target = victim;
        opened = now;
        window = true;
    }

    Move preview(Profile from, Profile to) {
        if (!window || from == to) return null;
        for (var skill : SKILLS) {
            if (skill.to == to && skill.from == (parried ? null : from) && now + EPS >= readyAt[skill.ordinal()])
                return new Move(skill, now <= opened + PERFECT + EPS, target,
                        skill.from == SMG ? Math.min(5, hits) : 0);
        }
        return null;
    }
    java.util.function.Consumer<Skill> onActivated = skill -> {};

    void activate(Move move) {
        onActivated.accept(move.skill());
        readyAt[move.skill.ordinal()] = now + COOLDOWN;
        feedback = active = move;
        feedbackUntil = now + .65;
        expires = now + move.duration();
        rounds = move.automaticRounds();
        nextAuto = now;
    }
    Move takeAutomatic() {
        if (rounds == 0 || now + EPS < nextAuto) return null;
        Move move = active;
        nextAuto += AUTO_INTERVAL;
        if (--rounds == 0) active = null;
        return move;
    }
    void cancelAutomatic() {
        if (rounds != 0) { rounds = 0; active = null; }
    }
    Move active() { return active; }
    Move feedback() { return feedback; }
    Round fire() {
        idleAt = now + IDLE_LIMIT;
        Move move = active;
        if (move != null && !move.sustained()) active = null;
        return new Round(this, sequence, move);
    }
}
