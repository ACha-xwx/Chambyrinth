# Chambyrinth

转机的俯视角像素肉鸽游戏 Demo，使用 Java 25、FXGL 25 与 JavaFX 25.0.1 制作。

## 启动

需要安装 Java 25。Windows 下运行：

```powershell
.\mvnw.cmd test
.\mvnw.cmd exec:java
```

启动固定地图种子：

```powershell
.\mvnw.cmd "-Ddemo.seed=654184" exec:java
```

Maven Wrapper 会自动获取 Maven。FXGL 依赖首次构建时需要网络连接。项目已包含游戏实际使用的像素资源子集；工作区旁边若有完整 `Assets/`，Maven 会优先从该目录加载对应资源。

## 草坪大关战斗房

正常开局经角色之家、工坊进入草坪。草坪大关的五层（`1-1` 至 `1-5`）都会在门位相容的普通战斗房中选入最多两间手工房。手工房沿用所在楼层的怪物和波次难度，同一地图种子的房间选择相同。

```powershell
.\mvnw.cmd "-Ddemo.seed=10" compile exec:java
```

种子 `10` 从草坪入口向西进入晒谷坪。清房、按 `E` 打开战斗奖励后，从北门进入下一房。种子 `0` 向北进入林下菌圃，`342` 向北进入渠口草场，`273` 向南进入浅渠货场。渠口草场可在岸边按 `E` 叫船，上船后按 `E` 开船。浅渠货场要等横移船经过再走上甲板。

[独立灰盒入口](play-room-study.cmd)可用快捷键重试单间房。

## 操作

- `WASD` 移动，鼠标瞄准与射击
- `Space` 冲刺，`Q` 切枪，右键弹反
- `E` 交互，`Tab` 查看地图，`Esc` 暂停
- `F11` 切换全屏

## 项目结构

- `src/main/java` 游戏与规则实现
- `src/main/resources` 游戏资源及像素音效
- `src/test/java` 规则、生成器与战斗测试

