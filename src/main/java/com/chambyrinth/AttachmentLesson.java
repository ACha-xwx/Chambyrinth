package com.chambyrinth;

import javafx.geometry.Point2D;

import static com.chambyrinth.WeaponMod.CONSTANT;
import static com.chambyrinth.WeaponMod.SPLITTER;
import static com.chambyrinth.WeaponState.Profile.PISTOL;
import static com.chambyrinth.WeaponState.Profile.SHOTGUN;

/** The cabinet and the range teach two real recipes. The practice range holds a charged quick switch until the player is ready. */
final class AttachmentLesson {
    static final Point2D TARGET = new Point2D(92, -36);
    static final Point2D STANCE = TARGET.add(-24, 10);
    static final SolidBounds HITBOX = new SolidBounds(TARGET.getX() - 14, TARGET.getY() - 14, 28, 28);

    static WeaponState.Profile gunFor(WeaponMod part) {
        return switch (part) {
            case CONSTANT -> SHOTGUN;
            case AIR_FUEL, SWARM_VOLLEY, SPLITTER -> PISTOL;
            default -> throw new IllegalArgumentException("Not a lesson part: " + part);
        };
    }

    static boolean fitted(WeaponState guns, WeaponMod part) {
        return guns.installed(gunFor(part), part.slot) == part;
    }

    static boolean assembled(WeaponState guns, ModLink recipe) {
        for (var part : recipe.parts) if (!fitted(guns, part)) return false;
        return true;
    }

    static String effect(WeaponMod part) {
        return switch (part) {
            case AIR_FUEL -> "连续开火，让枪管升温。";
            case SWARM_VOLLEY -> "每次开火，多飞出三枚蜂群弹。";
            case CONSTANT -> "连续开火，攒下棱镜。";
            case SPLITTER -> "一颗子弹分成三束。";
            default -> throw new IllegalArgumentException("Not a lesson part: " + part);
        };
    }

    enum Phase { EQUIP_PISTOL, HEAT, REFIT, SHOTGUN, CLOSE_IN, CHARGE, SWITCH }
    private final WeaponState guns;
    private final SlotMachine machine;

    AttachmentLesson(WeaponState guns, SlotMachine machine) {
        this.guns = guns;
        this.machine = machine;
    }

    boolean activated(ModLink link) {
        return assembled(guns, machine.lessonRecipe()) && machine.nextLesson(link);
    }

    boolean holdChargedBurst() {
        return machine.lessonRecipe() == ModLink.KALEIDOSCOPE && guns.prisms() > 0
                && assembled(guns, ModLink.KALEIDOSCOPE) && guns.combos.holdPracticeBurst();
    }

    boolean completed(SwitchCombo.Move move, ShotSpec shot) {
        return move.skill() == SwitchCombo.Skill.BURST && shot.extras().prisms() > 0
                && shot.extras().prismLink() == ModLink.KALEIDOSCOPE;
    }

    Phase phase(Point2D feet) {
        if (machine.lessonRecipe() == ModLink.FLAME) return guns.equipped() == PISTOL ? Phase.HEAT : Phase.EQUIP_PISTOL;
        if (!assembled(guns, machine.lessonRecipe())) return Phase.REFIT;
        if (guns.equipped() != SHOTGUN) return Phase.SHOTGUN;
        if (guns.prisms() > 0 && guns.combos.preview(SHOTGUN, PISTOL) != null) return Phase.SWITCH;
        if (feet.distance(TARGET.getX(), TARGET.getY() + 10) > SwitchCombo.BURST_TILES * RoomLandscape.TILE) return Phase.CLOSE_IN;
        return Phase.CHARGE;
    }

    String hint(Point2D feet, String key) {
        return switch (phase(feet)) {
            case EQUIP_PISTOL -> "按 " + key + " 换回手枪";
            case HEAT -> "瞄准红心，按住左键";
            case REFIT -> "回改枪机，给两把枪装配件";
            case SHOTGUN -> "按 " + key + " 换霰弹枪";
            case CLOSE_IN -> "靠近靶子，走进蓝框";
            case CHARGE -> "瞄准红心，按住左键直到靶圈变绿";
            case SWITCH -> "现在按 " + key + " 切回手枪！";
        };
    }

    String topic(Point2D feet) {
        return switch (phase(feet)) {
            case EQUIP_PISTOL, HEAT -> "1/2  燃烧蜂群";
            case REFIT, SHOTGUN, CLOSE_IN, CHARGE, SWITCH -> "2/2  双枪联动";
        };
    }

    String line(Point2D feet, String key) {
        return switch (phase(feet)) {
            case EQUIP_PISTOL -> "配件装在手枪上，按 " + key + " 换回来试试。";
            case HEAT -> "按住左键别松。枪管一热，飞出去的小蜂就能点着靶子。";
            case REFIT -> "着了！这就是两件配件一起用的效果。再投一张券，试试两把枪怎么配合。";
            case SHOTGUN -> "先用霰弹枪打靶。等靶圈变绿，再切回手枪。";
            case CLOSE_IN -> "霰弹枪得贴近了打。先走到靶子旁边的蓝框里。";
            case CHARGE -> "按住左键，霰弹枪就能攒下棱镜。等靶圈变绿再松手。";
            case SWITCH -> "棱镜攒好了！松开左键，按 " + key + " 切回手枪。练习时不用抢时间。";
        };
    }
}
