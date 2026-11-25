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

## 操作

- `WASD` 移动，鼠标瞄准与射击
- `Space` 冲刺，`Q` 切枪，按住右键举盾格挡，举盾瞬间可弹反
- `E` 交互，`Tab` 查看地图，`Esc` 暂停
- `F11` 切换全屏

## 项目结构

- `src/main/java` 游戏与规则实现
- `src/main/resources` 游戏资源及像素音效
- `src/test/java` 规则、生成器与战斗测试

