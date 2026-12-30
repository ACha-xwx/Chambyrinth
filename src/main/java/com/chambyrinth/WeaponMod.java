package com.chambyrinth;

enum WeaponMod {
    SPLITTER(Theme.PRISM, Slot.TRAJECTORY, Quality.RARE, "分光片", "每枚主弹分成三束，伤害按 50%、25%、25% 分配", Weapon.PISTOL_AND_SHOTGUN),
    FOCUS(Theme.PRISM, Slot.TRAJECTORY, Quality.COMMON, "收束管", "霰弹枪射程 +50%，散布 −25%，弹速 −10%", Weapon.SHOTGUN),
    PRISM_MATRIX(Theme.PRISM, Slot.TRAJECTORY, Quality.TOP, "光棱矩阵", "每枚主弹分成三束，每束造成 70% 伤害，与分光片不叠加", Weapon.PISTOL_AND_SHOTGUN),
    TWIN_LENS(Theme.PRISM, Slot.TRAJECTORY, Quality.RARE, "双子透镜", "每次开火额外发射一枚平行副弹，造成 60% 伤害，耗能 +40%", Weapon.PISTOL_AND_SHOTGUN),
    LONG_BARREL(Theme.PRISM, Slot.TRAJECTORY, Quality.COMMON, "长焦膛", "子弹可穿透敌人，每次穿透后伤害减半", Weapon.PISTOL_AND_SHOTGUN),
    SHRAPNEL(Theme.PRISM, Slot.IMPACT, Quality.COMMON, "破片芯", "首个有效命中向随机方向发射 4 枚破片，各造成 15% 基值伤害。破片继承适用的配件效果，弹速和射程减半", Weapon.PISTOL_AND_SHOTGUN),
    FUSE(Theme.PRISM, Slot.IMPACT, Quality.COMMON, "近爆引信", "命中 3 格内目标时造成一次爆炸，伤害为 10% 基值", Weapon.PISTOL_AND_SHOTGUN),
    PRISM_RESONANCE(Theme.PRISM, Slot.IMPACT, Quality.RARE, "棱镜共鸣", "0.5 秒内至少两枚分光束命中同一目标时追加 20% 基值", Weapon.PISTOL_AND_SHOTGUN),
    REFRACT(Theme.PRISM, Slot.IMPACT, Quality.COMMON, "跳射折射", "首击向两侧各发出一枚 15% 基值折射束，飞行 2 格", Weapon.PISTOL_AND_SHOTGUN),
    SCATTER_COMBO(Theme.PRISM, Slot.IMPACT, Quality.COMMON, "连击棱纹", "同次霰弹开火命中同一目标时，从第二枚弹丸起各追加 10% 基值", Weapon.SHOTGUN),
    POWER(Theme.PRISM, Slot.ACTION, Quality.COMMON, "强装药", "武器伤害 +10%，首击向目标身后 2 格释放 25% 晶体冲击波", Weapon.PISTOL_AND_SHOTGUN),
    LIGHT(Theme.PRISM, Slot.ACTION, Quality.RARE, "轻量枪机", "射速 +10%，移动开火积蓄动能，冲刺后首枪射出两束各 25% 的侧翼光", Weapon.PISTOL_AND_SHOTGUN),
    CONSTANT(Theme.PRISM, Slot.ACTION, Quality.TOP, "恒压枪机", "武器伤害 +10%，射速 +5%。持续开火每秒储存一枚棱镜，最多 3 枚，快切时各复制一次 25% 攻击", Weapon.PISTOL_AND_SHOTGUN),
    OVERLOAD(Theme.PRISM, Slot.ACTION, Quality.RARE, "过载装药", "开火伤害 +25%，每次开火耗能 +15%", Weapon.PISTOL_AND_SHOTGUN),
    CHARGE(Theme.PRISM, Slot.ACTION, Quality.COMMON, "蓄压枪机", "按住开火蓄力最多 0.8 秒，伤害最高 +50%", Weapon.PISTOL_AND_SHOTGUN),
    EQUALIZE(Theme.PRISM, Slot.ACTION, Quality.FLAWED, "均压枪机", "开火伤害 +25%，每次开火耗能 +25%", Weapon.PISTOL_AND_SHOTGUN),

    RICOCHET(Theme.MIRROR, Slot.TRAJECTORY, Quality.RARE, "折返镜", "每枚主弹首次撞实墙或命中怪物时反弹，反弹后伤害 ×0.70", Weapon.PISTOL_AND_SHOTGUN),
    HEAVY(Theme.MIRROR, Slot.TRAJECTORY, Quality.COMMON, "重弹套筒", "弹丸直径 +25%，首击震荡 1.5 格，造成 15% 基值伤害并击退普通敌人", Weapon.PISTOL_AND_SHOTGUN),
    DOUBLE_BOUNCE(Theme.MIRROR, Slot.TRAJECTORY, Quality.RARE, "复返镜组", "每枚主弹撞实墙或命中怪物时最多反弹两次，每次反弹后伤害 ×0.50", Weapon.PISTOL_AND_SHOTGUN),
    MIRROR_BULLET(Theme.MIRROR, Slot.TRAJECTORY, Quality.RARE, "镜像弹", "主弹首次撞墙，从墙面射向6格内最近可见敌人，造成原弹60%武器伤害", Weapon.PISTOL_AND_SHOTGUN),
    LEAD_CORE(Theme.MIRROR, Slot.TRAJECTORY, Quality.COMMON, "铅芯重弹", "子弹碰撞直径 +20%，击退 +30%，速度 −10%", Weapon.PISTOL_AND_SHOTGUN),
    PRECISION(Theme.MIRROR, Slot.IMPACT, Quality.COMMON, "精准镜组", "手枪弹丸碰撞直径 +50%，在基础射程 20% 内伤害 −40%；首次命中超过基础射程 60% 的目标时追加 30% 基值", Weapon.PISTOL),
    WALL_CATALYST(Theme.MIRROR, Slot.IMPACT, Quality.COMMON, "裂墙触媒", "反弹弹首次命中后分成两枚可反弹子弹，各继承当前伤害的一半和适用的配件效果", Weapon.PISTOL_AND_SHOTGUN),
    PERFECT_REFLECT(Theme.MIRROR, Slot.IMPACT, Quality.TOP, "完美反射", "反弹弹不再衰减，首次命中追加 30% 基值", Weapon.PISTOL_AND_SHOTGUN),
    MIRROR_HIT(Theme.MIRROR, Slot.IMPACT, Quality.RARE, "镜像命中", "反弹弹命中时，1.5 格内其他无遮挡敌人各受 15% 基值", Weapon.PISTOL_AND_SHOTGUN),
    BACKSTAB(Theme.MIRROR, Slot.IMPACT, Quality.COMMON, "背袭镜纹", "命中背向玩家的目标时追加 15% 基值", Weapon.PISTOL_AND_SHOTGUN),
    INTERLOCK(Theme.MIRROR, Slot.ACTION, Quality.COMMON, "护盾联锁", "每枪从侧面射出一道 15% 镜光，与主弹在准星交叉，满盾时左右各一道", Weapon.PISTOL_AND_SHOTGUN),
    MOBILE(Theme.MIRROR, Slot.ACTION, Quality.COMMON, "机动扳机", "射速 +10%，擦过敌弹再加 25%，持续 1.5 秒，可刷新", Weapon.PISTOL_AND_SHOTGUN),
    SHIELD_RESONANCE(Theme.MIRROR, Slot.ACTION, Quality.TOP, "护盾共鸣", "满盾时展开两面旋转镜盾，各反射一枚普通敌弹，每 5 秒恢复一面，完美弹反补满", Weapon.PISTOL_AND_SHOTGUN),
    DASH_RELOAD(Theme.MIRROR, Slot.ACTION, Quality.RARE, "冲刺装填", "冲刺结束后 1 秒内射速 +25%", Weapon.PISTOL_AND_SHOTGUN),
    LIGHT_MIRROR(Theme.MIRROR, Slot.ACTION, Quality.COMMON, "轻镜枪机", "射速 +10%，子弹碰撞直径 +10%", Weapon.PISTOL_AND_SHOTGUN),
    RECOIL(Theme.MIRROR, Slot.ACTION, Quality.FLAWED, "高后座枪机", "开火伤害 +20%，每次开火向后推移 0.25 格", Weapon.PISTOL_AND_SHOTGUN),

    PIERCE(Theme.ARC, Slot.TRAJECTORY, Quality.RARE, "穿透芯", "每枚主弹首次命中后继续飞行，下一个不同目标受 50% 原伤害", Weapon.PISTOL_AND_SHOTGUN),
    SEEK(Theme.ARC, Slot.TRAJECTORY, Quality.COMMON, "牵引弹", "出膛时向弹丸周围 2 格内最近的可见目标偏转最多 20°，弹速 −30%", Weapon.PISTOL_AND_SHOTGUN),
    SUPER_PIERCE(Theme.ARC, Slot.TRAJECTORY, Quality.TOP, "超导穿芯", "子弹可穿透所有敌人，每个敌人只受一次伤害", Weapon.PISTOL_AND_SHOTGUN),
    FOLLOWER(Theme.ARC, Slot.TRAJECTORY, Quality.RARE, "从属弹", "主弹出膛 0.4 秒后沿相同路径跟随一枚 30% 伤害弹", Weapon.PISTOL_AND_SHOTGUN),
    ION_TRAIL(Theme.ARC, Slot.TRAJECTORY, Quality.RARE, "电离尾迹", "弹道留电0.8秒，接触造成15%基值伤害，同一敌人每0.3秒至多一次", Weapon.PISTOL_AND_SHOTGUN),
    VOLTAGE_SPLIT(Theme.ARC, Slot.TRAJECTORY, Quality.COMMON, "分压弹头", "主弹伤害 −10%，碰撞直径 +30%", Weapon.PISTOL_AND_SHOTGUN),
    COIL(Theme.ARC, Slot.IMPACT, Quality.RARE, "电弧线圈", "首击传导到 3 格内最近的无遮挡目标，追加 25% 基值", Weapon.PISTOL_AND_SHOTGUN),
    THIRD(Theme.ARC, Slot.IMPACT, Quality.COMMON, "三拍点火", "每第三次耗能射击首击后 0.15 秒落雷，1.5 格内造成 35% 基值伤害", Weapon.PISTOL_AND_SHOTGUN),
    ARC_BURST(Theme.ARC, Slot.IMPACT, Quality.TOP, "过载放电", "首击向 3 格内最多 2 名无遮挡敌人各传导 50% 基值，每名再向另一名敌人传导 20% 基值", Weapon.PISTOL_AND_SHOTGUN),
    DOUBLE_CHAIN(Theme.ARC, Slot.IMPACT, Quality.RARE, "双链电容", "首击连锁两次，分别追加 15%、10% 基值", Weapon.PISTOL_AND_SHOTGUN),
    SHOCK_MARK(Theme.ARC, Slot.IMPACT, Quality.COMMON, "感电标记", "首次命中使目标感电 2 秒，期间开火伤害 +10%", Weapon.PISTOL_AND_SHOTGUN),
    ECONOMY(Theme.ARC, Slot.ACTION, Quality.RARE, "节能阀", "每 3 次耗能射击恢复 1 点能量", Weapon.PISTOL_AND_SHOTGUN),
    LOW_ENERGY(Theme.ARC, Slot.ACTION, Quality.COMMON, "低能稳压器", "开火前能量低于 60 时伤害 +100%", Weapon.PISTOL_AND_SHOTGUN),
    VOLTAGE_FEEDBACK(Theme.ARC, Slot.ACTION, Quality.COMMON, "电压反馈", "本次开火命中后返还其耗能的 10%", Weapon.PISTOL_AND_SHOTGUN),
    CAPACITOR(Theme.ARC, Slot.ACTION, Quality.COMMON, "增容电池", "能量上限 +25", Weapon.PISTOL_AND_SHOTGUN),
    AGED_CAPACITOR(Theme.ARC, Slot.ACTION, Quality.FLAWED, "老化电容", "每次开火能耗 −25%，伤害 −20%", Weapon.PISTOL_AND_SHOTGUN),

    RAIL(Theme.MAGNET, Slot.TRAJECTORY, Quality.COMMON, "磁轨加速", "弹速与射程各 +30%", Weapon.PISTOL_AND_SHOTGUN),
    DEFLECTION_FIELD(Theme.MAGNET, Slot.TRAJECTORY, Quality.RARE, "偏转场", "主弹出膛 0.3 秒后开始向准星弯曲，最多偏转 15°", Weapon.PISTOL_AND_SHOTGUN),
    MAGNETIC_DRAG(Theme.MAGNET, Slot.TRAJECTORY, Quality.RARE, "磁曳弹", "命中或掠过敌人时将其沿弹道拖拽 0.5 格", Weapon.PISTOL_AND_SHOTGUN),
    FERRO_CORE(Theme.MAGNET, Slot.TRAJECTORY, Quality.COMMON, "铁磁弹芯", "主弹命中实墙后吸附 1 秒，脉冲造成 10% 基值", Weapon.PISTOL_AND_SHOTGUN),
    MAGNET_STORM(Theme.MAGNET, Slot.TRAJECTORY, Quality.TOP, "磁暴弹头", "子弹追踪周围 2 格内且在剩余射程内的可见敌人，无目标时直行。射程 +30%，伤害 −10%", Weapon.PISTOL_AND_SHOTGUN),
    MAGNET_NOZZLE(Theme.MAGNET, Slot.TRAJECTORY, Quality.COMMON, "导磁装喉", "每枪附带一枚 25% 磁弹，绕主弹飞行，主弹命中后沿原方向飞出", Weapon.PISTOL_AND_SHOTGUN),
    MAGNET_PULL(Theme.MAGNET, Slot.IMPACT, Quality.COMMON, "磁吸弹着", "命中时将非头目目标拉近 0.3 格", Weapon.PISTOL_AND_SHOTGUN),
    MAGNET_KNOCKBACK(Theme.MAGNET, Slot.IMPACT, Quality.COMMON, "磁极反冲", "命中时将非头目目标击退 0.6 格", Weapon.PISTOL_AND_SHOTGUN),
    RESONANCE(Theme.MAGNET, Slot.IMPACT, Quality.RARE, "谐振磁核", "射程 +20%，首击留下 2 秒磁锚，牵引 2 格内的后续子弹", Weapon.PISTOL_AND_SHOTGUN),
    MAGNET_LOCK(Theme.MAGNET, Slot.IMPACT, Quality.TOP, "磁场过载", "角色周围 3 格环绕磁场每秒推开普通敌人 2 格", Weapon.PISTOL_AND_SHOTGUN),
    PROXIMITY_FUSE(Theme.MAGNET, Slot.IMPACT, Quality.COMMON, "感应引信", "主弹靠近敌人时提前引爆，溅射范围 1.2 格", Weapon.PISTOL_AND_SHOTGUN),
    ELECTROMAGNETIC(Theme.MAGNET, Slot.ACTION, Quality.COMMON, "电磁线圈", "射速 +6%，每约 1.5 秒射击量释放磁脉冲，偏转 3 格内普通敌弹", Weapon.PISTOL_AND_SHOTGUN),
    SUPERCONDUCTOR(Theme.MAGNET, Slot.ACTION, Quality.COMMON, "超导回路", "每次开火能耗 −10%", Weapon.PISTOL_AND_SHOTGUN),
    MAGNET_RESIST(Theme.MAGNET, Slot.ACTION, Quality.RARE, "磁阻枪机", "停火 1 秒后蓄势 3 秒，期间射速 +25%", Weapon.PISTOL_AND_SHOTGUN),
    FULL_CHARGE(Theme.MAGNET, Slot.ACTION, Quality.RARE, "满充击发", "能量高于 80% 时，每约 1.5 秒射击量使首击散出 8 枚各 15% 的短程磁针", Weapon.PISTOL_AND_SHOTGUN),
    ALTERNATOR(Theme.MAGNET, Slot.ACTION, Quality.FLAWED, "交变枪机", "奇数枪武器伤害 +100%，偶数枪武器伤害 −80%", Weapon.PISTOL_AND_SHOTGUN),

    BURNING(Theme.FIRE, Slot.TRAJECTORY, Quality.COMMON, "燃烧弹头", "命中点燃 3 秒，每 0.5 秒造成 2% 基值灼烧", Weapon.PISTOL_AND_SHOTGUN),
    FIRE_BURST(Theme.FIRE, Slot.TRAJECTORY, Quality.TOP, "燃爆装药", "命中爆炸，2 格内所有敌人各受 20% 基值", Weapon.PISTOL_AND_SHOTGUN),
    PRESSURIZED(Theme.FIRE, Slot.TRAJECTORY, Quality.RARE, "加压燃室", "弹速 −15%，命中处火圈持续 1.5 秒并周期灼烧", Weapon.PISTOL_AND_SHOTGUN),
    QUENCH(Theme.FIRE, Slot.TRAJECTORY, Quality.COMMON, "淬火弹头", "命中留下 1 秒火焰，进入敌人受到灼烧", Weapon.PISTOL_AND_SHOTGUN),
    TRACER(Theme.FIRE, Slot.TRAJECTORY, Quality.COMMON, "曳光燃剂", "弹速 +15%，射程 +10%，命中后 1 秒内造成 10% 基值灼烧伤害，不可叠加", Weapon.PISTOL_AND_SHOTGUN),
    SCORCH_HARVEST(Theme.FIRE, Slot.IMPACT, Quality.TOP, "燃尽收割", "对灼烧目标伤害 +20%，击杀返还本次 50% 耗能", Weapon.PISTOL_AND_SHOTGUN),
    OVERHEAT_STRIKE(Theme.FIRE, Slot.IMPACT, Quality.RARE, "过热打击", "连续对同一敌人造成 7 次伤害后，该敌人本场战斗受到的枪械伤害 +20%", Weapon.PISTOL_AND_SHOTGUN),
    EXPLOSIVE_DEATH(Theme.FIRE, Slot.IMPACT, Quality.RARE, "爆燃芯", "击杀时尸体爆燃，1.5 格内敌人受 20% 基值", Weapon.PISTOL_AND_SHOTGUN),
    SPREAD_FIRE(Theme.FIRE, Slot.IMPACT, Quality.RARE, "蔓延火种", "灼烧结束时将余火传给附近无遮挡目标", Weapon.PISTOL_AND_SHOTGUN),
    RAPID_BURN(Theme.FIRE, Slot.IMPACT, Quality.COMMON, "迅燃引信", "灼烧每跳伤害提升至 3% 基值", Weapon.PISTOL_AND_SHOTGUN),
    FOCUS_HEAT(Theme.FIRE, Slot.IMPACT, Quality.COMMON, "热聚焦", "目标 2 格内无其他敌人时附带 15% 灼烧，吸收附近余火再造成 30%", Weapon.PISTOL_AND_SHOTGUN),
    THERMAL(Theme.FIRE, Slot.ACTION, Quality.RARE, "热熔击发", "开火伤害 +15%，命中附加短灼烧", Weapon.PISTOL_AND_SHOTGUN),
    AIR_FUEL(Theme.FIRE, Slot.ACTION, Quality.COMMON, "空燃比", "射速 +5%，持续射击约 1.5 秒后附带 15% 灼烧，停火逐渐冷却", Weapon.PISTOL_AND_SHOTGUN),
    HEAT_CYCLE(Theme.FIRE, Slot.ACTION, Quality.COMMON, "热循环枪机", "开火后 0.5 秒内再次开火时耗能 −10%", Weapon.PISTOL_AND_SHOTGUN),
    FURNACE(Theme.FIRE, Slot.ACTION, Quality.COMMON, "炉心增压", "能量上限 +25", Weapon.PISTOL_AND_SHOTGUN),
    HEAT_LOCK(Theme.FIRE, Slot.ACTION, Quality.FLAWED, "回燃枪机", "武器伤害 +25%，首击后 0.35 秒沿弹道反向燃爆，造成 40% 基值伤害", Weapon.PISTOL_AND_SHOTGUN),

    ORBITAL_BEES(Theme.HIVE, Slot.TRAJECTORY, Quality.RARE, "环绕蜂", "获得两枚环绕蜂，各造成 15% 基值并自动撞击近处敌人", Weapon.PISTOL_AND_SHOTGUN),
    SWARM_VOLLEY(Theme.HIVE, Slot.TRAJECTORY, Quality.TOP, "蜂群齐射", "每次开火额外发射三枚各造成 30% 基值的蜂群弹", Weapon.PISTOL_AND_SHOTGUN),
    HOMING_BEE(Theme.HIVE, Slot.TRAJECTORY, Quality.RARE, "归巢蜂", "每第三次开火额外发射一枚造成 50% 基值伤害的蜂弹，追踪蜂弹周围 2 格内且在剩余射程内的可见敌人", Weapon.PISTOL_AND_SHOTGUN),
    HIVE_PROTOCOL(Theme.HIVE, Slot.TRAJECTORY, Quality.COMMON, "分巢协议", "每第四次开火额外发射一枚 25% 基值蜂弹", Weapon.PISTOL_AND_SHOTGUN),
    DENSE_FORMATION(Theme.HIVE, Slot.TRAJECTORY, Quality.COMMON, "密集编队", "霰弹枪与冲锋枪主弹偏移 −20%，蜂弹偏移 −20%", Weapon.SHOTGUN_AND_SMG),
    BEE_VENOM(Theme.HIVE, Slot.IMPACT, Quality.COMMON, "蜂毒", "蜂弹命中使目标 2 秒内受到开火伤害 +8%，最多两层", Weapon.PISTOL_AND_SHOTGUN),
    PACK_HUNT(Theme.HIVE, Slot.IMPACT, Quality.RARE, "群体围猎", "主弹与蜂弹在 0.5 秒内命中同一目标时追加 15% 基值", Weapon.PISTOL_AND_SHOTGUN),
    QUEEN_MARK(Theme.HIVE, Slot.IMPACT, Quality.TOP, "蜂后标记", "主弹命中后 1 秒内，蜂弹追踪周围 2 格内且在剩余射程内可见的被标记目标", Weapon.PISTOL_AND_SHOTGUN),
    PREDATORY(Theme.HIVE, Slot.IMPACT, Quality.COMMON, "掠食本能", "首击后目标生命低于 35% 时放出两只各 25% 的追猎蜂，优先残血，冷却 1.5 秒", Weapon.PISTOL_AND_SHOTGUN),
    SWARM_RAGE(Theme.HIVE, Slot.IMPACT, Quality.COMMON, "蜂群激怒", "击杀使环绕蜂伤害 +2%，本场战斗累积", Weapon.PISTOL_AND_SHOTGUN),
    HIVE_SCHEDULER(Theme.HIVE, Slot.ACTION, Quality.RARE, "蜂群调度", "每第四次开火额外发射与主弹数量相同的 25% 基值蜂弹", Weapon.PISTOL_AND_SHOTGUN),
    HIGH_FREQUENCY(Theme.HIVE, Slot.ACTION, Quality.COMMON, "高频振翅", "射速 +10%，每约 1.2 秒射击量放出两只各 20% 的追踪蜂", Weapon.PISTOL_AND_SHOTGUN),
    HIVE_ENERGY(Theme.HIVE, Slot.ACTION, Quality.COMMON, "蜂群能量学", "每枚环绕蜂使开火能耗 −5%，最多 −15%", Weapon.PISTOL_AND_SHOTGUN),
    HIVE_COMMAND(Theme.HIVE, Slot.ACTION, Quality.FLAWED, "蜂王指令", "环绕蜂数量 +1，环绕蜂伤害 −30%", Weapon.PISTOL_AND_SHOTGUN),
    HIVE_CELL(Theme.HIVE, Slot.ACTION, Quality.COMMON, "巢穴供能", "蓝盾上限 +1，被击破时释放四只各 30% 的自爆蜂，回满后重新就绪", Weapon.PISTOL_AND_SHOTGUN),
    SWARM_CHARGE(Theme.HIVE, Slot.ACTION, Quality.TOP, "群体冲锋", "冲刺放出5只蜂，飞行6格或碰墙折返，去回每只各造成25%基值伤害", Weapon.PISTOL_AND_SHOTGUN),

    SHORT_BURST(Theme.PRISM, Slot.ACTION, Quality.RARE, "短连发枪机", "手枪每次扣扳机连射三发，只扣一次耗能，每发造成 45% 武器基值伤害", Weapon.PISTOL),
    DELAYED_SPLIT(Theme.PRISM, Slot.TRAJECTORY, Quality.RARE, "延迟分裂芯", "子弹飞行 4 格后分裂成两发，平分当前伤害并继承剩余射程与适用效果", Weapon.PISTOL_AND_SHOTGUN),
    RETURN_PRISM(Theme.PRISM, Slot.TRAJECTORY, Quality.RARE, "回旋棱镜", "去程80%，穿透最多3名敌人。撞墙、射程耗尽或命中第3人后飞回，回程60%，每程每敌限一次", Weapon.PISTOL_AND_SHOTGUN),
    AFTERIMAGE(Theme.PRISM, Slot.ACTION, Quality.TOP, "残像枪机", "冲刺起点留下1个全息残像，持续2秒。同步换枪、射击和连携，造成40%武器伤害", Weapon.PISTOL_AND_SHOTGUN),
    REVERSAL(Theme.MIRROR, Slot.ACTION, Quality.TOP, "逆转枪机", "弹反储存1枚追踪弹，完美弹反存3枚，最多6枚，本枪下次开火全放出，每枚40%基值", Weapon.PISTOL_AND_SHOTGUN),
    POLARITY(Theme.ARC, Slot.IMPACT, Quality.TOP, "正负极", "先后命中两敌，连线2秒，沿线每0.5秒电击15%基值，最多3条。连击首领可接地", Weapon.PISTOL_AND_SHOTGUN),
    GRAVITY_ROUND(Theme.MAGNET, Slot.TRAJECTORY, Quality.RARE, "引力弹头", "将弹道两侧1.5格内的普通敌人向弹道拉近最多0.5格，每枪每敌限一次", Weapon.PISTOL_AND_SHOTGUN),
    COLLAPSE_CORE(Theme.MAGNET, Slot.IMPACT, Quality.TOP, "坍缩磁核", "命中吸引3格内普通敌人，1秒后爆炸造成50%基值伤害，冷却3秒", Weapon.PISTOL_AND_SHOTGUN),
    DELAYED_IGNITION(Theme.FIRE, Slot.IMPACT, Quality.RARE, "延时爆燃", "埋药后1.5秒或敌人死亡时引爆，半径2格。伤害为40%基值，每枪再加20%，最多强化3次", Weapon.PISTOL_AND_SHOTGUN),
    LAST_CHAMBER(Theme.FIRE, Slot.ACTION, Quality.TOP, "绝境燃室", "缺能重按消耗1盾，无盾耗1血，保留1血。本枪3秒免费、伤害+50%，1秒后灼烧20%基值", Weapon.PISTOL_AND_SHOTGUN),
    PARASITE(Theme.HIVE, Slot.IMPACT, Quality.RARE, "寄生蜂卵", "命中植入1枚蜂卵，最多3枚，死亡时孵化追踪蜂，每只30%基值，首领满3枚立即孵化", Weapon.PISTOL_AND_SHOTGUN);

    static final Slot IMPACT = Slot.IMPACT;

    enum Theme {
        PRISM("棱镜", "#91e7cc", "同次开火的分光束或破片再次命中同一目标时暴击。"),
        MIRROR("镜面", "#9fc9ef", "满盾开火时，每发子弹可向 2 格内的可见目标自动折射一次。"),
        ARC("电弧", "#ddafe9", "弹反成功时，闪电在 3 格内连击最多两名可见敌人，依次造成 2、1 点伤害。"),
        MAGNET("磁枢", "#f0cf72", "冲刺将路径 1 格内可移动的敌人拉向路径并向前击退，命中时每次冲刺恢复 1 点能量。"),
        FIRE("燃点", "#ef9773", "灼烧目标死亡时引爆 2 格火环，造成 2 点伤害并传播灼烧，可连锁引爆。"),
        HIVE("蜂群", "#b7df78", "击杀孵化一只自爆蜂，追踪周围 2 格内的可见敌人，命中时对 2 格内敌人造成 2 点伤害。");
        final String name, color, resonanceEffect;
        Theme(String name, String color, String resonanceEffect) {
            this.name=name;
            this.color=color;
            this.resonanceEffect=resonanceEffect;
        }
    }
    enum Slot {
        TRAJECTORY("弹道"), IMPACT("命中"), ACTION("枪机");
        final String name;
        Slot(String name) { this.name=name; }
    }
    enum Quality {
        COMMON("普通", 1), RARE("优秀", 2), TOP("顶级", 3), FLAWED("差", 0);
        final String label;
        final int rank;
        Quality(String label, int rank) { this.label=label; this.rank=rank; }
    }
    private enum Weapon { PISTOL, SHOTGUN, SHOTGUN_AND_SMG, PISTOL_AND_SHOTGUN }
    final Theme theme;
    final Slot slot;
    final Quality quality;
    final String name, description;
    private final Weapon weapon;

    WeaponMod(Theme theme, Slot slot, Quality quality, String name, String description, Weapon weapon) {
        this.theme=theme; this.slot=slot; this.quality=quality; this.name=name; this.description=description; this.weapon=weapon;
    }
    boolean supports(WeaponState.Profile profile) {
        return switch (weapon) {
            case PISTOL_AND_SHOTGUN -> profile != WeaponState.Profile.EMERGENCY;
            case PISTOL -> profile == WeaponState.Profile.PISTOL;
            case SHOTGUN -> profile == WeaponState.Profile.SHOTGUN;
            case SHOTGUN_AND_SMG -> profile == WeaponState.Profile.SHOTGUN || profile == WeaponState.Profile.SMG;
        };
    }
    int sniperDamageBonus() {
        return switch (this) {
            case SPLITTER, DELAYED_SPLIT -> 30;
            case SWARM_VOLLEY -> 35;
            case HOMING_BEE, WALL_CATALYST -> 25;
            case SHRAPNEL, HIVE_SCHEDULER -> 20;
            default -> 0;
        };
    }
    String descriptionFor(WeaponState.Profile profile) {
        if (profile != WeaponState.Profile.SNIPER || sniperDamageBonus() == 0) return description;
        String trigger = switch (this) {
            case HOMING_BEE -> "每第三次开火";
            case HIVE_SCHEDULER -> "每第四次开火";
            case SHRAPNEL -> "首次有效命中";
            case WALL_CATALYST -> "反弹后首次有效命中";
            default -> "每次开火";
        };
        return "狙击枪保持单发，" + trigger + "伤害 +" + sniperDamageBonus() + "%";
    }
    String detailsFor(WeaponState.Profile profile) {
        return theme.name+"流派 · "+quality.label+" · "+slot.name+"槽 · "
                +(weaponLabel().isEmpty() ? "通用" : weaponLabel())+"\n"+descriptionFor(profile);
    }
    String weaponLabel() {
        return switch (weapon) {
            case PISTOL -> "手枪限定";
            case SHOTGUN -> "霰弹枪限定";
            case SHOTGUN_AND_SMG -> "霰弹枪与冲锋枪限定";
            case PISTOL_AND_SHOTGUN -> "";
        };
    }
    boolean availableInDemo() {
        return switch (this) {
            case SPLITTER, FOCUS, SHRAPNEL, FUSE, POWER, LIGHT, DELAYED_SPLIT, SHORT_BURST,
                    RICOCHET, HEAVY, PRECISION, WALL_CATALYST, INTERLOCK, MOBILE,
                    PIERCE, SEEK, COIL, THIRD, ECONOMY, LOW_ENERGY,
                    DOUBLE_BOUNCE, SUPER_PIERCE, SCATTER_COMBO, ARC_BURST, FIRE_BURST, SWARM_VOLLEY,
                    LONG_BARREL, RAIL, MAGNET_NOZZLE, CONSTANT, SHIELD_RESONANCE,
                    FULL_CHARGE, ALTERNATOR, HEAT_LOCK, HIVE_CELL, MAGNET_STORM, RESONANCE, MAGNET_LOCK,
                    ELECTROMAGNETIC, TRACER, OVERHEAT_STRIKE, FOCUS_HEAT, AIR_FUEL, HOMING_BEE,
                    DENSE_FORMATION, QUEEN_MARK, PREDATORY, HIVE_SCHEDULER, HIGH_FREQUENCY,
                    RETURN_PRISM, AFTERIMAGE, MIRROR_BULLET, REVERSAL,
                    ION_TRAIL, POLARITY, GRAVITY_ROUND, COLLAPSE_CORE,
                    DELAYED_IGNITION, LAST_CHAMBER, PARASITE, SWARM_CHARGE -> true;
            default -> false;
        };
    }
}
