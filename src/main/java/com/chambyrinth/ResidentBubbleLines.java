package com.chambyrinth;

import static com.chambyrinth.PlayerProfile.Outcome.*;

/** Context only. Showing a line never consumes gameplay randomness. */
final class ResidentBubbleLines {
    enum Role { AHE_HOME, MASTER_WORKSHOP }

    static String pick(Role role, PlayerProfile profile, int stageNumber, CampaignLoop loop, WeaponState weapons) {
        var last = profile.lastRun;
        if (role == Role.AHE_HOME) {
            return switch (last.outcome()) {
                case WIN_LOOP2 -> "天亮了，这一回的烤饼最香。";
                case WIN_LOOP1 -> "灯还亮着呢，今晚真能吃上烤饼了。";
                case DEFEAT -> switch (last.causeOfDeath()) {
                    case MIMIC -> "箱盖要是会喘气，先开一枪准没错。";
                    case BOSS -> "别硬扛，看准亮轴和落点再出手。";
                    case POISON, TRAP, FIRE -> "河边蘑菇和地刺毒得很，留神脚下。";
                    default -> last.stage() == 3 ? "河风大，别在岸边硬拼，先叫船。" : "回来就好，歇一口气再出发。";
                };
                default -> "老麦在村口工坊等你呢。";
            };
        }
        if (last.jackpotHit()) return "好手气！九格齐鸣可不多见。";
        if (stageNumber == 5) return "前面就是失形之心，把趁手的件装好。";
        if (stageNumber == 4) return "转机认主了！磨坊响得厉害，备足改件。";
        if (stageNumber == 3) return "前头渠口有转机试炼，稳住手脚。";
        for (var theme : WeaponMod.Theme.values())
            if (weapons.hasResonance(theme)) return "三槽共鸣亮了，这把枪算成了！";
        return last.outcome() == DEFEAT ? "别灰心，再摇一把转机试试手气。" : "拉动摇杆，让三格连成一线。";
    }
}
