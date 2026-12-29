package com.chambyrinth;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import java.util.Arrays;
import java.util.stream.Collectors;

final class CombatManual {
    private CombatManual() {}

    static String route(SwitchCombo.Skill skill) {
        String start = skill.from == null ? "弹反来袭投射物" :
                "持" + skill.from.displayName + "连续命中 " + SwitchCombo.requiredHits(skill.from) + " 次";
        return start + "后，趁窗口切至" + skill.to.displayName;
    }

    static String technique(SwitchCombo.Skill skill) {
        var normal = new SwitchCombo.Move(skill, false, null, 5);
        var perfect = new SwitchCombo.Move(skill, true, null, 5);
        return route(skill) + "。\n0.15s 完美 / 0.35s 普通 / 2s 独立冷却\n\n普通　" + effect(normal)
                + "\n完美　" + effect(perfect)
                + (skill.to == WeaponState.Profile.SNIPER ? "\n\n狙击枪按住右键开镜，消除腰射散布。命中回能 10，每轮一次。" : "")
                + (skill.from == null ? "\n\n右键举盾后 0.07s 内完美弹反，0.15s 内普通弹反。盾条不足仍可抢救弹反，破盾后恢复需 7s。" : "");
    }

    private static String effect(SwitchCombo.Move m) {
        String rounds = "自动免费发射 " + m.automaticRounds() + " 发";
        String power = "伤害 ×" + m.damageMultiplier();
        return switch (m.skill()) {
            case FOCUS -> "下一枪" + power + "，散布缩至 " + (m.perfect() ? 25 : 55) + "%。";
            case RAPID -> m.duration() + "s 内射速 ×" + m.rate() + "。";
            case MARK -> "下一枪瞄准最后命中目标，" + power + "。";
            case BURST -> rounds + "手枪弹。";
            case PURSUIT -> rounds + "追踪弹。";
            case PIERCE -> "下一枪无限贯穿，穿透不衰减，" + power + "。";
            case FINISHER -> "前 5 次命中每次增伤 " + (m.perfect() ? 25 : 15) + "%，下一枪" + power + "。";
            case SHOCK, WAVE, RING -> {
                boolean ring = m.skill() == SwitchCombo.Skill.RING;
                boolean wave = m.skill() == SwitchCombo.Skill.WAVE;
                int radius = ring ? 64 : wave ? 112 : 96;
                int angle = ring ? 360 : wave ? 160 : 120;
                yield "击退 " + (m.perfect() ? radius : radius*3/4) + "px 内 "
                        + (ring || m.perfect() ? angle : angle*7/10) + "° 范围目标，造成 " + (m.perfect() ? 8 : 5) + " 点伤害。";
            }
            case STEADY -> "前 5 次命中每次增加 " + (m.perfect() ? 12 : 6) + "% 暴击率，下一枪共 +" + Math.round(m.critBonus()*100) + "%。";
            case EXECUTE -> "对手枪射程内生命 ≤" + (m.perfect() ? 40 : 25) + "% 的可见目标" + rounds + "，每发 6 点。";
            case FREE -> m.duration() + "s 内开火不耗能。";
            case COUNTER -> rounds + "手枪弹，优先瞄准攻击者。";
            case FURY -> m.duration() + "s 内射速 ×" + m.rate() + "，" + power + "。";
            case RIPOSTE -> "下一枪穿墙直击攻击者，" + power + "。";
        };
    }

    static String resonance(WeaponMod.Theme theme) {
        var mods = Arrays.stream(WeaponMod.values()).filter(m -> m.theme == theme && m.availableInDemo()).toList();
        return "单把武器集齐 3 件同流派配件即可激活。\n\n" + theme.resonanceEffect
                + "\n\n可用配件 · " + mods.size() + " 件\n" + mods.stream().map(m -> m.name).collect(Collectors.joining("、"));
    }

    static String turnaround() { return turnaround("[R]"); }

    static String turnaround(String slotKey) {
        var text = new StringBuilder("1 血 0 盾击杀 +20，其他 ≤2 血击杀 +5。完美弹反 +10（每房最多 2 次），5 秒内机关连杀 +10。"
                + "\n满 100 后战斗中按 "+slotKey+" 发动，受击降至 1 血时自动触发。\n");
        for (var result : BattleSlot.Result.values()) {
            text.append("\n").append(result.title).append(result.seconds == 0 ? "保底" : " " + (int)result.seconds + "s")
                    .append("　").append(result.effect);
        }
        return text.toString();
    }

    static Canvas badge(SwitchCombo.Skill skill, WeaponMod.Theme theme) {
        var badge = WorkshopFramePainter.partBadge(null, 60);
        var g = badge.getGraphicsContext2D();
        g.setImageSmoothing(false);
        WorkshopFramePainter.fillOctagon(g,6,6,54,54,4,Color.web("#101e33"));
        if (skill != null) {
            if (skill.from == null) shield(g,Color.web("#58e6ff"));
            else gun(g,skill.from,10,9);
            gun(g,skill.to,17,31);
        } else if (theme != null) g.drawImage(ModArt.themeIcon(theme),10,10,40,40);
        else {
            for (int x=12; x<=36; x+=12) {
                g.setFill(Color.web("#ffe080")); g.fillRect(x,19,10,22);
                g.setFill(Color.web("#82364b")); g.fillRect(x+2,25,6,10);
            }
        }
        return badge;
    }

    private static void gun(GraphicsContext g, WeaponState.Profile gun, int x, int y) {
        var image = PixelArt.weaponSprite(gun);
        double scale = Math.min(34 / image.getWidth(), 19 / image.getHeight());
        g.drawImage(image,x,y,Math.round(image.getWidth()*scale),Math.round(image.getHeight()*scale));
    }

    static void shield(GraphicsContext g, Color color) {
        g.setFill(color);
        g.fillRect(10,10,14,3);
        for (int i=0; i<4; i++) g.fillRect(10+i*2,13+i*2,14-i*4,2);
    }
}
