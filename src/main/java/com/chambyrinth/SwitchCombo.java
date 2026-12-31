package com.chambyrinth;

import com.chambyrinth.WeaponState.Profile;
import static com.chambyrinth.WeaponState.Profile.*;

/** Per-run switch windows use gameplay time, including the pause during hit stop. */
final class SwitchCombo {
    static final double PERFECT = .5, WINDOW = 1, COOLDOWN = 2;
    static final double BURST_TILES = 2;
    private static final double SHOCK_INTERVAL = 1;
    static final double AUTO_INTERVAL = .065;
    private static final double EPS = 1e-9;
    static final double EXECUTE_HEALTH = .40;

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

    static Skill route(Profile from, Profile to) {
        for (var skill : SKILLS) if (skill.from == from && skill.to == to) return skill;
        return null;
    }

    record Move(Skill skill, boolean perfect, Object target, boolean lowEnergy) {
        int angle() {
            if (skill == Skill.RING) return 360;
            if (skill == Skill.WAVE || lowEnergy) return perfect ? 160 : 112;
            return perfect ? 120 : 84;
        }
        double radiusTiles() {
            double radius = switch (skill) {
                case RING -> 4;
                case WAVE -> 7;
                default -> 6;
            };
            return radius * (perfect ? 1 : .75) + (lowEnergy ? 1 : 0);
        }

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
                case FINISHER -> perfect ? 2.25 : 1.75;
                case FURY -> perfect ? 1.35 : 1.15;
                case MARK, RIPOSTE -> perfect ? 1.5 : 1;
                default -> 1;
            };
        }
        double critBonus() { return skill == Skill.STEADY ? (perfect ? .60 : .30) : 0; }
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

    // A round carries its route and firing conditions even if the projectile travels for several frames.
    record Round(SwitchCombo owner, int sequence, Move move, Skill route, double firedAt,
                 double sprayTime, int shotNumber, boolean lowEnergy) {
        boolean current() { return owner != null && owner.sequence == sequence && route != null; }
        void nearbyOnLaunch(Object target) {
            if (current() && route == Skill.RING) owner.offer(route,target,false,owner.now);
        }
        void hit(Hit hit) {
            if (current()) owner.hit(this, hit);
        }
    }

    record Hit(Object target, double tiles, double health, boolean boss, boolean critical,
               boolean scoped, int targets, int pellets) {}

    private static final Skill[] SKILLS = Skill.values();
    private final double[] readyAt = new double[SKILLS.length];
    private double now, opened, expires, nextAuto, feedbackUntil;
    private double dashUntil = -1, sprayStart = -1, focusedSince;
    private double shockAt = Double.POSITIVE_INFINITY;
    private int sequence, rounds, shotNumber, lastFocusedShot = -1;
    private Object focusedTarget;
    private Skill window;
    private boolean heldForLesson;

    boolean holdPracticeBurst() {
        if (heldForLesson || window != Skill.BURST) return false;
        heldForLesson = true;
        return true;
    }

    private double enhancedUntil = -1;
    private Object target;
    private Move active, feedback;

    void advance(double dt) {
        if (!Double.isFinite(dt) || dt <= 0) return;
        now += dt;
        if (window != null && !heldForLesson && now > opened + WINDOW + EPS) closeWindow();
        if (now + EPS >= shockAt) {
            // Keep the cadence tied to the trigger pull, even when a frame spans several ticks.
            double at = shockAt + Math.floor((now + EPS - shockAt) / SHOCK_INTERVAL) * SHOCK_INTERVAL;
            shockAt = at + SHOCK_INTERVAL;
            if (now <= at + WINDOW + EPS) offer(Skill.SHOCK, null, false, at);
        }
        if (now + EPS >= expires) { active = null; rounds = 0; }
        if (now >= feedbackUntil) feedback = null;
    }

    void reset() {
        sequence++;
        closeWindow();
        dashUntil = -1;
        focusedTarget = null;
        stopSpray();
        active = feedback = null;
        rounds = 0;
    }

    void dashEnded() { dashUntil = now + .5; }
    void stopSpray() {
        sprayStart = -1;
        shockAt = Double.POSITIVE_INFINITY;
    }

    private void closeWindow() {
        heldForLesson = false;
        window = null;
        target = null;
        enhancedUntil = -1;
    }

    // Count consecutive trigger pulls on one enemy, never branches or late hits from older shots.
    private boolean focused(Round round, Object victim) {
        if (round.shotNumber <= lastFocusedShot) return false;
        if (focusedTarget != victim || round.shotNumber != lastFocusedShot + 1 || round.sprayTime == 0)
            focusedSince = round.firedAt;
        focusedTarget = victim;
        lastFocusedShot = round.shotNumber;
        return round.firedAt - focusedSince + EPS >= .6 && round.sprayTime + EPS >= .6;
    }

    private void hit(Round round, Hit hit) {
        boolean eligible = switch (round.route) {
            case FOCUS -> now <= dashUntil + EPS;
            case RAPID -> hit.health <= 0 || hit.boss && hit.critical;
            case MARK -> hit.tiles + EPS >= 6;
            case BURST -> hit.tiles <= BURST_TILES + EPS;
            case PURSUIT -> hit.targets >= 2 || hit.boss && hit.pellets >= 3;
            case PIERCE -> hit.pellets >= 4;
            case FINISHER -> round.sprayTime + EPS >= .8;
            case SHOCK -> round.lowEnergy;
            case STEADY -> focused(round,hit.target);
            case EXECUTE -> hit.health > 0 && hit.health <= EXECUTE_HEALTH;
            case FREE -> hit.scoped && hit.tiles + EPS >= 8;
            default -> false;
        };
        if (eligible) offer(round.route,hit.target,round.route == Skill.SHOCK,now);
    }

    private void offer(Skill skill, Object victim, boolean enhanced, double at) {
        if (at + EPS < readyAt[skill.ordinal()]) return;
        // A new spray tick refreshes the grade without erasing or extending a recent low-energy hit.
        if (skill != window) closeWindow();
        if (enhanced) enhancedUntil = at + WINDOW;
        window = skill;
        target = victim;
        opened = at;
    }

    void parry(Profile to, Object attacker, boolean ignoredPerfect) {
        var skill = route(null, to);
        if (skill != null) offer(skill, attacker, false, now);
    }

    Move preview(Profile from, Profile to) {
        if (window == null || from == to || window.to != to || window.from != null && window.from != from)
            return null;
        return new Move(window, now <= opened + PERFECT + EPS, target, now <= enhancedUntil + EPS);
    }
    java.util.function.Consumer<Skill> onActivated = skill -> {};

    void activate(Move move) {
        if (move == null || move.skill == null) return;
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
    Round fire(Profile from, Profile to, boolean lowEnergy) {
        Move move = active;
        if (move != null && !move.sustained()) active = null;
        if (from == SMG && sprayStart < 0) {
            sprayStart = now;
            if (to == SHOTGUN) shockAt = now + SHOCK_INTERVAL;
        }
        return new Round(this,sequence,move,route(from,to),now,
                from == SMG ? now - sprayStart : 0,++shotNumber,lowEnergy);
    }
}
