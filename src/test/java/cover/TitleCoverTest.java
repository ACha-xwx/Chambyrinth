package cover;

import javafx.application.Platform;
import javafx.scene.control.Button;
import org.junit.jupiter.api.Test;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javafx.scene.control.Label;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;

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

    private static final class Row extends Button {
        Row(String name) { super(name); }
        void focus(boolean value) { setFocused(value); }
    }

    @Test void campaignLayoutsKeepSettingsAndVersionAligned() throws Exception {
        try { Platform.startup(() -> {}); } catch (IllegalStateException alreadyStarted) {}
        var test = new FutureTask<Void>(() -> {
            for (int count : new int[]{4, 5, 6}) {
                var rows = new ArrayList<Button>();
                if (count == 6) rows.add(new Row("继续冒险"));
                rows.add(new Row("开始游戏"));
                rows.add(new Row("每日挑战"));
                if (count >= 5) rows.add(new Row("总图鉴与战绩"));
                var settings = new Row("设置");
                rows.add(settings);
                rows.add(new Row("退出"));
                var cover = new TitleCover(rows, "测试版", Button::requestFocus);
                var version = (Label)cover.getChildren().stream().filter(n -> n instanceof Label l
                        && l.getText().equals("测试版")).findFirst().orElseThrow();
                int first = count == 4 ? 426 : count == 5 ? 418 : 410;
                int step = count == 4 ? 56 : count == 5 ? 54 : 48;
                int height = count == 4 ? 48 : count == 5 ? 46 : 44;
                for (int i=0; i<count; i++) {
                    var row = (Row)rows.get(i);
                    assertEquals(first + i*step, row.getLayoutY());
                    assertEquals(height, row.getHeight());
                    assertTrue(row.getBoundsInParent().getMaxY() <= 720);
                    assertTrue(row.getBoundsInParent().getMaxX() < version.getLayoutX());
                    row.focus(true);
                    assertEquals(row == settings, version.isVisible());
                    row.focus(false);
                }
                cover.effects().stop();
            }
            return null;
        });
        Platform.runLater(test);
        test.get(10, TimeUnit.SECONDS);
    }
}
