package cover;

import javafx.application.Platform;
import javafx.scene.control.Button;
import org.junit.jupiter.api.Test;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertSame;

class TitleCoverTest {
    @Test void titleMenuLoadsFromClasspath() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) { }
        var build = new FutureTask<Void>(() -> {
            var start = new Button("开始游戏");
            var cover = new TitleCover(start, new Button("设置"), new Button("退出"), "开发版");
            assertSame(cover, start.getParent());
            return null;
        });
        Platform.runLater(build);
        build.get(10, TimeUnit.SECONDS);
    }
}
