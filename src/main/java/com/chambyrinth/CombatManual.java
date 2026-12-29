package com.chambyrinth;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import java.util.Arrays;
import java.util.stream.Collectors;

final class CombatManual {
    private CombatManual() {}

    static String condition(SwitchCombo.Skill skill) {
        return switch (skill) {
            case FOCUS -> "冲刺结束 0.5 秒内命中";
            case RAPID -> "击杀敌人或暴击首领";
            case MARK -> "命中至少 6 格外的目标";
            case BURST -> "2 格内命中";
            case PURSUIT -> "一枪命中两敌或 3 枚命中同一首领";
            case PIERCE -> "一枪 4 枚命中同一目标";
            case FINISHER -> "扫射满 0.8 秒后命中";
            case SHOCK -> "扫射满 1 秒，或开火后能量低于 60 且命中";
            case STEADY -> "持续扫射同一目标 0.6 秒";
            case EXECUTE -> "命中后目标存活且剩余生命不超过 40%";
            case RING -> "4 格内有可见敌人时开火，打空也可";
            case FREE -> "开镜命中至少 8 格外的目标";
            default -> "弹反来袭投射物";
        };
    }

    static String route(SwitchCombo.Skill skill) {
        String start = skill.from == null ? "" : "持" + skill.from.displayName + "，";
        return start + condition(skill) + "，0.6 秒内按 Q 切至" + skill.to.displayName;
    }

    static String technique(SwitchCombo.Skill skill) {
        var normal = new SwitchCombo.Move(skill, false, null, false);
        var perfect = new SwitchCombo.Move(skill, true, null, false);
        String timing = "前 0.15 秒为完美，之后至 0.6 秒为普通。"
                + (skill.from == null ? "\n完美弹反后 0.6 秒内全程为完美。" : "");
        String attachment = switch (skill) {
            case SHOCK, WAVE, RING -> "范围冲击免费，继承枪机增伤、射程和命中特效。\n每种特效最多一次，不生成分裂或反弹弹丸。";
            case BURST, PURSUIT, EXECUTE, COUNTER -> "自动开火免费，切入枪的弹道与增伤逐发有效。\n每种命中特效整套最多一次。";
            default -> normal.sustained() ? "手动开火，照常触发配件。" : "强化保留 2 秒，换枪取消。开火照常触发配件。";
        };
        return route(skill) + "。\n" + timing + "\n此方向独立冷却 2 秒。\n\n普通　" + effect(normal)
                + "\n完美　" + effect(perfect)
                + (skill == SwitchCombo.Skill.SHOCK ? "\n低能量命中后扩大范围，伤害不变。\n普通 112°、5.5 格，完美 160°、7 格。" : "")
                + "\n\n" + attachment
                + (skill.to == WeaponState.Profile.SNIPER ? "\n免开镜、无散布，命中回能 10，每轮一次。" : "");
    }

    private static String effect(SwitchCombo.Move m) {
        String rounds = "自动免费发射 " + m.automaticRounds() + " 发";
        String power = "伤害 ×" + m.damageMultiplier();
        return switch (m.skill()) {
            case FOCUS -> "下一枪" + power + "，散布缩至 " + (m.perfect() ? 25 : 55) + "%。";
            case RAPID -> m.duration() + "s 内射速 ×" + m.rate() + "。";
            case MARK -> "下一枪瞄准触发时命中的目标，" + power + "。";
            case BURST -> rounds + "手枪弹。";
            case PURSUIT -> rounds + "追踪弹。";
            case PIERCE -> "下一枪无限贯穿，穿透不衰减，" + power + "。";
            case FINISHER -> "下一枪" + power + "。";
            case SHOCK, WAVE, RING -> DamageNumbers.format(m.radiusTiles()) + " 格，"
                    + m.angle() + "°，击退并造成 " + (m.perfect() ? 8 : 5) + " 点伤害。";
            case STEADY -> "下一枪暴击率增加 " + Math.round(m.critBonus()*100) + " 个百分点。";
            case EXECUTE -> "对手枪射程内生命 ≤40% 的可见目标" + rounds + "，每发 6 点。";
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
