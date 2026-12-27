package com.chambyrinth;

import com.almasb.fxgl.app.GameApplication;
import com.almasb.fxgl.dsl.FXGL;
import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.RoomKind;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;

import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.*;

import static com.almasb.fxgl.dsl.FXGL.*;

/** Launch on the test classpath. All UI and world access is confined to the FX thread. */
public final class LivePerformanceSamplePlaythrough {
    private static final long START = System.nanoTime();
    private static ChambyrinthApp app;

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(5, TimeUnit.SECONDS);
    }

    private static Object read(String name) throws Exception {
        return GrassPlaythrough.field(app, name);
    }

    private static void set(String name, Object value) throws Exception {
        var field = ChambyrinthApp.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(app, value);
    }

    private static void call(String name, Class<?>[] types, Object... args) throws Exception {
        var method = ChambyrinthApp.class.getDeclaredMethod(name, types);
        method.setAccessible(true);
        method.invoke(app, args);
    }

    private static Parent root() { return getPrimaryStage().getScene().getRoot(); }

    private static int nodes(Node node) {
        int count = 1;
        if (node instanceof Parent parent)
            for (Node child : parent.getChildrenUnmodifiable()) count += nodes(child);
        return count;
    }

    private static void level(int stage, boolean enter) throws Exception {
        set("stageNumber", stage);
        call("startLevel", new Class<?>[]{long.class}, 16L);
        if (!enter) return;
        var map = (GameMap) read("gameMap");
        var room = stage == 5 ? map.room(map.exitId()) : map.adjacency().get(map.entranceId()).stream()
                .map(map::room).filter(r -> r.kind() == RoomKind.COMBAT).findFirst().orElseThrow();
        // Skip walking, but run the actual door, battle, bounty and intro callbacks.
        set("currentRoomId", map.adjacency().get(room.id()).getFirst());
        double x = room.centerX() * 16.0, y = room.centerY() * 16.0;
        GrassPlaythrough.player().translate(x - (double) read("playerX"), y - (double) read("playerY"));
        set("playerX", x);
        set("playerY", y);
        call("checkRoomTransition", new Class<?>[0]);
        if ((int) read("currentRoomId") != room.id()) throw new IllegalStateException("door trigger");
        if (stage == 5) {
            ((SlimeIntroduction) read("bossIntroduction")).finish();
            if (!((SlimeBattle) read("boss")).active()) throw new IllegalStateException("boss inactive");
        } else {
            if (!((GrassBattle) read("battle")).locked()) throw new IllegalStateException("combat inactive");
            getInput().mockButtonPress(MouseButton.PRIMARY);
        }
    }

    private static void aim(int frame) throws Exception {
        if (frame % 10 == 0) getInput().mockButtonPress(MouseButton.SECONDARY);
        if (frame % 10 == 5) getInput().mockButtonRelease(MouseButton.SECONDARY);
        GrassPlaythrough.mouse(MouseEvent.MOUSE_MOVED, (double) read("playerX") + 90 + frame,
                (double) read("playerY") + 55 * Math.sin(frame * .32));
        if ((boolean) read("scoped") != (frame % 10 < 5)) throw new IllegalStateException("scope input");
    }

    private static final class Sample extends AnimationTimer {
        final int phase;
        final String name;
        final long[] nanos = new long[60];
        final CompletableFuture<Void> done = new CompletableFuture<>();
        int count;
        long last;

        Sample(int phase, String name) { this.phase = phase; this.name = name; }

        @Override public void handle(long now) {
            try {
                if (last != 0) nanos[count++] = now - last;
                last = now;
                if (count == 45) {
                    stop();
                    done.complete(null);
                } else if (phase == 3) aim(count);
            } catch (Throwable error) {
                stop();
                done.completeExceptionally(error);
            }
        }

        void finish() throws Exception {
            stop();
            if (done.isCompletedExceptionally()) done.join();
            int pulses = count;
            boolean fallback = pulses < 15;
            if (fallback) {
                if (phase == 3) getInput().mockButtonRelease(MouseButton.SECONDARY);
                var root = root();
                for (count = 0; count < 60; count++) {
                    long start = System.nanoTime();
                    if (phase == 3) aim(count);
                    app.onUpdate(1.0 / 60);
                    getGameScene().getViewport().onUpdate(1.0 / 60);
                    root.applyCss();
                    root.layout();
                    nanos[count] = System.nanoTime() - start;
                }
            }
            if (phase == 2) getInput().mockButtonRelease(MouseButton.PRIMARY);
            if (phase == 3) getInput().mockButtonRelease(MouseButton.SECONDARY);
            if (phase == 4 && !((SlimeBattle) read("boss")).active()) throw new IllegalStateException("boss ended");
            var light = (MeadowLighting) read("meadowLighting");
            var air = (MeadowAtmosphere) read("meadowAtmosphere");
            String size = light == null ? "" : " lighting_image=" + (int) light.view.getImage().getWidth() + "x"
                    + (int) light.view.getImage().getHeight() + " atmosphere_canvas=" + (int) air.view.getWidth()
                    + "x" + (int) air.view.getHeight() + " particles=" + air.particleCount();
            Arrays.sort(nanos, 0, count);
            double mean = Arrays.stream(nanos, 0, count).average().orElseThrow();
            System.gc();
            var rt = Runtime.getRuntime();
            double heap = (rt.totalMemory() - rt.freeMemory()) / 1048576.0;
            System.out.printf(Locale.ROOT,
                    "LIVE_SAMPLE phase=%d name=%s mode=%s n=%d pulses=%d p50_ms=%.3f p95_ms=%.3f p99_ms=%.3f max_ms=%.3f fps=%.1f nodes=%d entities=%d heap_mb=%.2f%s elapsed_s=%.2f%n",
                    phase, name, fallback ? "fx_thread_tick" : "animation_timer", count, pulses,
                    percentile(.50), percentile(.95), percentile(.99), percentile(1), 1e9 / mean,
                    nodes(root()), getGameWorld().getEntities().size(), heap, size, (System.nanoTime() - START) / 1e9);
            System.out.flush();
        }

        double percentile(double q) { return nanos[(int) Math.ceil(count * q) - 1] / 1e6; }
    }

    // A separate waiting thread also handles the zero-pulse case.
    private static void sample(int phase, String name, Callable<Void> setup) throws Exception {
        Sample sample = fx(() -> {
            setup.call();
            var timer = new Sample(phase, name);
            timer.start();
            return timer;
        });
        try { sample.done.get(2500, TimeUnit.MILLISECONDS); }
        catch (TimeoutException throttled) { /* finish selects the appropriate mode */ }
        fx(() -> { sample.finish(); return null; });
    }

    private static void run() throws Exception {
        boolean ready = false;
        for (int i = 0; i < 60 && !ready; i++) {
            Thread.sleep(125);
            try {
                ready = fx(() -> root().lookupAll(".button").stream()
                        .anyMatch(n -> n instanceof Button b && "开始游戏".equals(b.getText())));
            } catch (Exception initializing) { /* stage not installed yet */ }
        }
        if (!ready) throw new IllegalStateException("title button not ready");
        sample(0, "title", () -> {
            app = FXGL.getAppCast();
            GrassPlaythrough.app = app;
            return null;
        });
        sample(1, "home", () -> {
            GrassPlaythrough.button("开始游戏");
            GrassPlaythrough.finishTransfer();
            return null;
        });
        sample(1, "workshop", () -> { call("showWorkshop", new Class<?>[0]); return null; });
        sample(2, "combat_1", () -> { level(1, true); return null; });
        sample(3, "scope", () -> {
            var sniper = WeaponState.Profile.SNIPER;
            ((WeaponState) read("weapons")).unlock(sniper);
            call("equip", new Class<?>[]{WeaponState.Profile.class}, sniper);
            return null;
        });
        sample(4, "boss_5", () -> { level(5, true); return null; });
        for (int stage : new int[]{1, 4, 5})
            sample(5, "rebuild_" + stage, () -> { level(stage, false); return null; });
        Platform.runLater(() -> getGameController().exit());
    }

    public static void main(String[] args) {
        PlaythroughPreferences.isolate();
        Thread.ofPlatform().daemon().name("sample-deadline").start(() -> {
            try { Thread.sleep(34500); } catch (InterruptedException ignored) { return; }
            System.err.println("Live sample exceeded 34.5 seconds");
            System.exit(2);
        });
        Thread.ofPlatform().daemon().name("live-performance-start").start(() -> {
            try { run(); }
            catch (Throwable error) { error.printStackTrace(); System.exit(1); }
        });
        GameApplication.launch(ChambyrinthApp.class, args);
    }
}
