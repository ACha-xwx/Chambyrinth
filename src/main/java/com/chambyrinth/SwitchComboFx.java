package com.chambyrinth;

import javafx.geometry.Point2D;

/** One cue per action, independent of pellet count and damage rolls. */
record SwitchComboFx(String id, double width, double seconds, double opacity) {
    static SwitchComboFx cue(SwitchCombo.Skill skill) {
        return switch (skill) {
            case FOCUS -> new SwitchComboFx("impacts/blunt-hit",56,.26,.82);
            case SHOCK -> new SwitchComboFx("melee/heavy-cleave",92,.32,.82);
            case RING -> new SwitchComboFx("melee/spin-slash",112,.32,.88);
            case WAVE -> new SwitchComboFx("melee/spin-slash",104,.32,.82);
            case MARK, STEADY -> new SwitchComboFx("explosions/implosion",54,.28,.75);
            case PIERCE -> new SwitchComboFx("explosions/plasma-explosion",64,.28,.80);
            case RIPOSTE -> new SwitchComboFx("lightning/lightning-strike",84,.35,.85);
            case BURST -> new SwitchComboFx("impacts/hit-spark",48,.22,.80);
            case COUNTER -> new SwitchComboFx("impacts/parry",48,.22,.80);
            case FINISHER -> new SwitchComboFx("impacts/blunt-hit",64,.28,.85);
            case EXECUTE -> new SwitchComboFx("impacts/crit-hit",72,.28,.88);
            case RAPID, FREE -> new SwitchComboFx("pickups/collect-burst",52,.25,.75);
            case PURSUIT -> new SwitchComboFx("explosions/plasma-explosion",52,.26,.75);
            case FURY -> new SwitchComboFx("impacts/parry",60,.28,.82);
        };
    }

    static void play(PixelFxLayer layer, SwitchCombo.Move move, Point2D at, double angle) {
        var cue = cue(move.skill());
        double alpha = move.perfect() ? Math.min(.90, cue.opacity + .07) : cue.opacity;
        boolean flip = Math.cos(angle) < 0;
        double scale = cue.width / PixelFxLayer.strip(cue.id).frames()[0].getWidth();
        // Impact strips are authored above a floor pivot. Put the contact pixel
        // directly on the barrel or struck body, leaving floor cues at the feet.
        int rise = switch (move.skill()) {
            case FOCUS, FINISHER -> 22;
            case BURST -> 20;
            case COUNTER -> 30;
            case EXECUTE -> 26;
            default -> 0;
        };
        layer.playAtOrigin(cue.id,at.getX(),at.getY()+rise*scale,scale,cue.seconds,alpha,flip);
        switch (move.skill()) {
            case WAVE -> layer.anchored("impacts/parry",at,52,.24,alpha);
            case FURY -> layer.anchored("lightning/zap-hit",at,60,.28,alpha);
            default -> { }
        }
    }
}
