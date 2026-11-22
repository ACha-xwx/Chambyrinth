
### Boss 九百总血量和招式窗口

- Boss 共用 900 HP，600/300 转场；每次转场独立随机退场，不会依据被击中的目标决定颜色。64 个固定种子逐一验证集中与混合命中都会产生六种完整退场顺序。两阶段回血/加盾受各自 600/300 当前上限限制。半血掉落能量。
- 定向测试 27 项通过，覆盖 SlimeEncounterTest、SlimeSupportTest、SlamImpactTest、SlimeSweepTest 与新增 SlimeSpecialsTest。六个颜色绑定签名技能都只由幸存者施放，预警保持完整，命中形状、冻结与弹丸数均有断言。
- 实窗种子 654188 分别保留青、蓝、橙史莱姆后截图扫射警示前、后半圆及扫射过程中。每色均通过，血条显示 300/900，巨型扫射的 1.10 秒预警与随机朝向覆盖得到确认。截图在 game-demo/target/slime-sweep-survivor-<0|1|2>-{warning|active}-{front|back}.png。自动实窗通过反射固定 retirement RNG 选颜色，游戏默认随机流保持独立。
- 测试入口与运行日志位于 game-demo/target/SlimeSweepSmoke.java 和 boss-window-survivor-*.log；未触碰生产招式代码。
