package com.chambyrinth;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import javafx.scene.paint.Color;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

final class CombatManual {
    private CombatManual() {}

    static final String SWITCH_SECONDS = DamageNumbers.format(SwitchCombo.WINDOW);
    static final String PERFECT_SECONDS = DamageNumbers.format(SwitchCombo.PERFECT);
    static final String SWITCH_COOLDOWN = "出招后独立冷却 " + DamageNumbers.format(SwitchCombo.COOLDOWN) + " 秒。";

    static String condition(SwitchCombo.Skill skill) {
        return switch (skill) {
            case FOCUS -> "冲刺结束 0.5 秒内命中";
            case RAPID -> "击杀敌人或暴击首领";
            case MARK -> "命中至少 6 格外的目标";
            case BURST -> "2 格内命中";
            case PURSUIT -> "一枪命中两敌或 3 枚命中同一首领";
            case PIERCE -> "一枪 4 枚命中同一目标";
            case FINISHER -> "扫射满 0.8 秒后命中";
            case SHOCK -> "连续扫射每满 1 秒，或开火后能量低于 60 且命中";
            case STEADY -> "持续扫射同一目标 0.6 秒";
            case EXECUTE -> "命中后目标存活且剩余生命不超过 40%";
            case RING -> "4 格内有可见敌人时开火，打空也可";
            case FREE -> "开镜命中至少 8 格外的目标";
            default -> "弹反来袭投射物";
        };
    }

    static String route(SwitchCombo.Skill skill) { return route(skill, "Q"); }

    static String route(SwitchCombo.Skill skill, String key) {
        String start = skill.from == null ? "" : "持" + skill.from.displayName + "，";
        return start + condition(skill) + "，" + SWITCH_SECONDS + " 秒内按 " + key + " 切至" + skill.to.displayName;
    }

    static String technique(SwitchCombo.Skill skill) { return technique(skill, "Q"); }

    static String technique(SwitchCombo.Skill skill, String key) {
        return route(skill, key) + "。\n" + timing(skill) + "\n" + SWITCH_COOLDOWN + "\n\n普通　" + effectText(skill,false)
                + "\n完美　" + effectText(skill,true) + "\n\n" + attachment(skill);
    }

    static String timing(SwitchCombo.Skill skill) {
        return "前 " + PERFECT_SECONDS + " 秒为完美，之后至 " + SWITCH_SECONDS + " 秒为普通。"
                + (skill.from == null ? "完美弹反也按切枪时机判定。" : "")
                + "\n以最近一次达成的条件为准。";
    }

    static String attachment(SwitchCombo.Skill skill) {
        String attachment = switch (skill) {
            case SHOCK, WAVE, RING -> "范围冲击免费，继承枪机增伤、射程和命中特效。\n每种特效最多一次，不生成分裂或反弹弹丸。";
            case BURST, PURSUIT, EXECUTE, COUNTER -> "自动开火免费，切入枪的弹道与增伤逐发有效。\n每种命中特效整套最多一次。";
            default -> new SwitchCombo.Move(skill,false,null,false).sustained() ? "手动开火，照常触发配件。" : "强化保留 2 秒，换枪取消。开火照常触发配件。";
        };
        return (skill == SwitchCombo.Skill.SHOCK ? "低能量命中后扩大范围，伤害不变。\n普通 112°、5.5 格，完美 160°、7 格。\n" : "")
                + attachment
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

    static String effectText(SwitchCombo.Skill skill, boolean perfect) {
        return effect(new SwitchCombo.Move(skill, perfect, null, false));
    }

    static List<WeaponMod> resonanceMods(WeaponMod.Theme theme) {
        return Arrays.stream(WeaponMod.values()).filter(m -> m.theme == theme && m.availableInDemo()).toList();
    }

    static String resonance(WeaponMod.Theme theme) {
        var mods = resonanceMods(theme);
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
        Color rim = theme != null ? Color.web(theme.color)
                : skill != null && skill.from == null ? Color.web("#58E6FF") : Color.web("#D6A03E");
        var badge = WorkshopFramePainter.partBadge(rim, 60);
        var g = badge.getGraphicsContext2D();
        g.setImageSmoothing(false);
        WorkshopFramePainter.fillOctagon(g, 6, 6, 54, 54, 4, Color.web("#0A1524"));
        g.setFill(Color.web("#050B13"));
        g.fillRect(10, 6, 40, 2);
        if (skill != null) {
            if (skill.from == null) shield(g, Color.web("#58E6FF"));
            else gun(g, skill.from, 8, 9, 28, 17);
            // Diagonal brass switch chevron linking source to target weapon.
            g.setFill(Color.web("#050A14"));
            g.fillRect(26, 25, 10, 10);
            g.setFill(Color.web("#FFE080"));
            g.fillRect(28, 27, 2, 2);
            g.fillRect(30, 29, 2, 2);
            g.fillRect(32, 29, 2, 4);
            g.fillRect(28, 31, 4, 2);
            gun(g, skill.to, 21, 33, 30, 17);
        } else if (theme != null) {
            // Native ModArt theme icons are 16x16; draw at exact 2x (32x32) for razor-sharp pixels.
            g.drawImage(ModArt.themeIcon(theme), 14, 14, 32, 32);
        } else {
            // Crisp 3-reel brass turnaround cabinet emblem.
            g.setFill(Color.web("#050A14"));
            g.fillRect(8, 14, 44, 32);
            g.setFill(Color.web("#D6A03E"));
            g.fillRect(10, 16, 40, 28);
            g.setFill(Color.web("#FFE080"));
            g.fillRect(10, 16, 40, 2);
            g.setFill(Color.web("#845A20"));
            g.fillRect(10, 42, 40, 2);
            String[] colors = {"#58E6FF", "#FFE080", "#FF7A5A"};
            for (int i = 0; i < 3; i++) {
                int rx = 12 + i * 12;
                g.setFill(Color.web("#050A14"));
                g.fillRect(rx, 20, 11, 20);
                g.setFill(Color.web("#0B1624"));
                g.fillRect(rx + 1, 21, 9, 18);
                g.setFill(Color.web(colors[i]));
                g.fillRect(rx + 3, 27, 5, 6);
                g.setFill(Color.web("#FFF8E0"));
                g.fillRect(rx + 4, 28, 2, 2);
            }
            g.setFill(Color.web("#FFE080"));
            g.fillRect(8, 29, 3, 2);
            g.fillRect(49, 29, 3, 2);
        }
        return badge;
    }

    private static void gun(GraphicsContext g, WeaponState.Profile gun, int boxX, int boxY, int boxW, int boxH) {
        Image image = PixelArt.weaponSprite(gun);
        PixelReader reader = image.getPixelReader();
        int iw = (int) Math.round(image.getWidth()), ih = (int) Math.round(image.getHeight());
        int minX = 0, minY = 0, maxX = iw - 1, maxY = ih - 1;
        if (reader != null) {
            minX = iw; minY = ih; maxX = -1; maxY = -1;
            for (int y = 0; y < ih; y++) for (int x = 0; x < iw; x++) {
                if ((reader.getArgb(x, y) >>> 24) > 0) {
                    if (x < minX) minX = x;
                    if (y < minY) minY = y;
                    if (x > maxX) maxX = x;
                    if (y > maxY) maxY = y;
                }
            }
            if (maxX < minX) return;
        }
        int sw = maxX - minX + 1, sh = maxY - minY + 1;
        int dw, dh;
        if (sw > boxW || sh > boxH) {
            double down = Math.min((double) boxW / sw, (double) boxH / sh);
            dw = Math.max(1, (int) Math.round(sw * down));
            dh = Math.max(1, (int) Math.round(sh * down));
        } else {
            int scale = Math.max(1, Math.min(2, Math.min(boxW / sw, boxH / sh)));
            dw = sw * scale;
            dh = sh * scale;
        }
        g.drawImage(image, minX, minY, sw, sh, boxX + (boxW - dw) / 2, boxY + (boxH - dh) / 2, dw, dh);
    }

    static void shield(GraphicsContext g, Color color) {
        g.setFill(Color.web("#050A14"));
        g.fillRect(9, 9, 18, 13);
        g.fillRect(11, 22, 14, 2);
        g.fillRect(13, 24, 10, 2);
        g.setFill(color);
        g.fillRect(11, 11, 14, 4);
        for (int i = 0; i < 4; i++) g.fillRect(11 + i * 2, 15 + i * 2, 14 - i * 4, 2);
        g.setFill(Color.web("#E2FAFF"));
        g.fillRect(13, 12, 10, 2);
    }
}
