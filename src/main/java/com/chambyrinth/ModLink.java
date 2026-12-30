package com.chambyrinth;

import java.util.*;
import static com.chambyrinth.WeaponMod.*;

/** Pairs can use the holstered gun. A triple must be complete on its source gun. */
enum ModLink {
    FLAME("燃烧蜂群","高温时蜂群弹点燃敌人", AIR_FUEL, SWARM_VOLLEY),
    CARRIER("运爆工蜂","振翅蜂将炸药送往其他目标引爆", HIGH_FREQUENCY, DELAYED_IGNITION),
    STORM("雷暴领域","磁脉冲经过正负极连线时额外放电", ELECTROMAGNETIC, POLARITY),
    FLOWER("磁暴花火","磁核收纳磁针，坍缩后重新射出", FULL_CHARGE, COLLAPSE_CORE),
    KALEIDOSCOPE("万花筒","快切释放的棱镜攻击分为三束", CONSTANT, SPLITTER),
    MIRROR("镜面雷暴","带电弹在反弹处额外召雷", THIRD, RICOCHET),
    HALL("地狱回廊","穿透路径上被击中的敌人依次回燃", HEAT_LOCK, SUPER_PIERCE),
    EGGS("寄生爆弹","冲击波为后方敌人植入蜂卵", POWER, PARASITE),
    TWIN("双星轨道","磁弹在镜光交点分为两枚", MAGNET_NOZZLE, INTERLOCK),
    NEST("镜巢","旋转镜盾反射的弹丸植入蜂卵", SHIELD_RESONANCE, PARASITE),
    QUEEN("熔岩蜂后","高温孵化的蜂命中后爆燃", AIR_FUEL, SWARM_VOLLEY, PARASITE),
    MATRIX("天罚矩阵","快切时每枚悬浮棱镜发射雷束，命中落雷", CONSTANT, SPLITTER, THIRD),
    HOLE("黑洞风暴","磁核吞入最多六枚普通敌弹，坍缩时转为追踪弹", ELECTROMAGNETIC, MAGNET_STORM, COLLAPSE_CORE),
    JUDGE("镜界审判","镜光反弹命中后释放连锁闪电", INTERLOCK, DOUBLE_BOUNCE, ARC_BURST),
    CIRCUIT("焚天回路","回燃经过电离尾迹时一并电击与灼烧", HEAT_LOCK, ION_TRAIL, FOCUS_HEAT),
    GHOST("幽灵蜂巢","残像发射的归巢蜂携带延时炸药", AFTERIMAGE, HOMING_BEE, DELAYED_IGNITION);

    final String title, effect;
    final List<WeaponMod> parts;
    ModLink(String title,String effect,WeaponMod... mods) {
        this.title=title;
        this.effect=effect;
        parts=List.of(mods);
    }
    String recipe() {
        return String.join("＋",parts.stream().map(m -> m.name).toList());
    }
    boolean matches(WeaponState weapons, WeaponState.Profile source) {
        for (var mod:parts) {
            if (weapons.installed(source,mod.slot)==mod) continue;
            if (parts.size()==3 || !weapons.mounted(mod)) return false;
        }
        return true;
    }
    static Set<ModLink> active(WeaponState weapons,WeaponState.Profile source) {
        var set=EnumSet.noneOf(ModLink.class);
        for (var link:values()) if (link.matches(weapons,source)) set.add(link);
        if (set.contains(QUEEN)) set.remove(FLAME);
        if (set.contains(MATRIX)) set.remove(KALEIDOSCOPE);
        return Set.copyOf(set);
    }
}
