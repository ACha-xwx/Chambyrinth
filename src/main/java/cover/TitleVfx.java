package cover;

import java.util.concurrent.ThreadLocalRandom;
import javafx.animation.AnimationTimer;
import javafx.beans.value.ObservableValue;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.BlendMode;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.transform.Affine;
import javafx.stage.Stage;

/** Runs all title animation on a single clock and in the 1280 x 720 game viewport. */
public final class TitleVfx {
    private static final int WIDTH = 1280, HEIGHT = 720;
    private static final double BACKGROUND_SCALE = 1.035;
    private static final double GUST_DURATION = 1.8;
    private static final Color STAR_CREAM = Color.web("#FFF6D6");
    private static final Color STAR_ICE = Color.web("#D4FCFF");
    private static final RadialGradient CRYSTAL = new RadialGradient(0, 0, .5, .5, .5, true,
            CycleMethod.NO_CYCLE, new Stop(0, STAR_CREAM), new Stop(.38, STAR_ICE), new Stop(1, Color.TRANSPARENT));

    private final ImageView logo, subtitle, marker;
    private final TitleHeroAnimator hero;
    private final Affine stageToScreen = new Affine(BACKGROUND_SCALE, 0, 0, 0, BACKGROUND_SCALE, 0);
    private final Canvas back = layer(), front = layer();
    private final TitleScenery scenery = new TitleScenery();
    private final TitleDust dust = new TitleDust();
    private final ObservableValue<Boolean> activeWindow = back.sceneProperty()
            .flatMap(Scene::windowProperty)
            .flatMap(w -> w instanceof Stage s
                    ? w.showingProperty().and(w.focusedProperty()).and(s.iconifiedProperty().not())
                    : w.showingProperty().and(w.focusedProperty()))
            .orElse(false);

    private boolean requested, running;
    private long lastFrame;
    private double elapsed, nextGust = gustInterval(), gustStart = -GUST_DURATION;
    private double px, py, targetX, targetY;
    private double density = 1, riseSpeed = 1, pulse = 1, goldRatio = .32;
    private double targetDensity = 1, targetSpeed = 1, targetPulse = 1, targetGold = .32;
    private final AnimationTimer timer = new AnimationTimer() {
        @Override public void handle(long now) {
            double dt = lastFrame == 0 ? 0 : Math.min(.05, (now - lastFrame) * 1e-9);
            lastFrame = now;
            drawFrame(dt);
        }
    };

    TitleVfx(ImageView background, TitleHeroAnimator hero, ImageView shadow, ImageView logo,
             ImageView subtitle, ImageView marker) {
        this.hero = hero;
        this.logo = logo;
        this.subtitle = subtitle;
        this.marker = marker;
        // All three nodes use artwork coordinates, so one transform keeps the boots planted.
        background.getTransforms().add(stageToScreen);
        shadow.getTransforms().add(stageToScreen);
        hero.view().getTransforms().add(stageToScreen);
        drawFrame(0);
        activeWindow.addListener((obs, old, active) -> updateClock());
    }

    private static Canvas layer() {
        Canvas canvas = new Canvas(WIDTH, HEIGHT);
        canvas.setManaged(false);
        canvas.setMouseTransparent(true);
        canvas.getGraphicsContext2D().setImageSmoothing(false);
        // Canvas commands blend within a texture. The node also adds that light to the artwork beneath it.
        canvas.setBlendMode(BlendMode.ADD);
        return canvas;
    }

    public Canvas backLayer() { return back; }
    public Canvas frontLayer() { return front; }

    public void start() {
        requested = true;
        updateClock();
    }

    public void stop() {
        requested = false;
        updateClock();
    }

    private void updateClock() {
        boolean active = requested && activeWindow.getValue();
        if (active == running) return;
        running = active;
        lastFrame = 0;
        if (active) {
            timer.start();
        } else {
            timer.stop();
            aim(0, 0);
        }
    }

    void aim(double x, double y) {
        targetX = Math.clamp(x, -1, 1);
        targetY = Math.clamp(y, -1, 1);
    }

    public void setTargets(double spawnDensityMultiplier, double riseSpeedMultiplier,
                           double portalPulseIntensity, double goldStarDustRatio) {
        targetDensity = Math.max(0, spawnDensityMultiplier);
        targetSpeed = Math.max(0, riseSpeedMultiplier);
        targetPulse = Math.max(0, portalPulseIntensity);
        targetGold = Math.clamp(goldStarDustRatio, 0, 1);
    }

    private static double gustInterval() {
        return ThreadLocalRandom.current().nextDouble(4.5, 6.5);
    }

    private void drawFrame(double dt) {
        elapsed += dt;
        double mix = -Math.expm1(-4 * dt);
        density += (targetDensity - density) * mix;
        riseSpeed += (targetSpeed - riseSpeed) * mix;
        pulse += (targetPulse - pulse) * mix;
        goldRatio += (targetGold - goldRatio) * mix;
        boolean gustStarted = elapsed >= nextGust;
        if (gustStarted) {
            gustStart = elapsed;
            nextGust = elapsed + gustInterval();
        }
        double gustAge = elapsed - gustStart;
        double gust = gustAge < GUST_DURATION
                ? 1 + .375 * (1 - Math.cos(2 * Math.PI * gustAge / GUST_DURATION)) : 1;
        double breath = .5 + .5 * Math.sin(elapsed * 2.4);
        hero.update(dt, elapsed, gust, riseSpeed, breath);

        double damping = -Math.expm1(-7 * dt);
        px += (targetX - px) * damping;
        py += (targetY - py) * damping;
        stageToScreen.setTx((1 - BACKGROUND_SCALE) * WIDTH / 2 - px * 10);
        stageToScreen.setTy((1 - BACKGROUND_SCALE) * HEIGHT / 2 - py * 6);
        back.setTranslateX(-px * 14);
        back.setTranslateY(-py * 8);
        logo.setTranslateX(-px * 5);
        logo.setTranslateY(5.5 * Math.sin(elapsed * 1.85) - py * 3);
        subtitle.setTranslateX(Math.round(logo.getTranslateX()));
        marker.setTranslateX(elapsed % 1.4 < .7 ? 0 : 2);
        front.setTranslateX(-px * 24);
        front.setTranslateY(-py * 13);

        GraphicsContext bg = back.getGraphicsContext2D();
        bg.clearRect(0, 0, WIDTH, HEIGHT);
        bg.save();
        applyStageTransform(bg, back);
        scenery.draw(bg, dt, elapsed, riseSpeed, pulse, breath, gust, gustStarted);
        bg.restore();
        dust.draw(bg, false, dt, elapsed, density, riseSpeed, goldRatio, gust, back.getTranslateX());

        GraphicsContext fg = front.getGraphicsContext2D();
        fg.clearRect(0, 0, WIDTH, HEIGHT);
        dust.draw(fg, true, dt, elapsed, density, riseSpeed, goldRatio, gust, front.getTranslateX());
        fg.save();
        applyStageTransform(fg, front);
        hero.drawLight(fg);
        fg.restore();
        drawCrystal(fg, 664 + logo.getTranslateX() - front.getTranslateX(),
                         logo.getY() + 63 + logo.getTranslateY() - front.getTranslateY());
    }

    private void applyStageTransform(GraphicsContext gc, Canvas layer) {
        gc.translate(-layer.getTranslateX(), -layer.getTranslateY());
        gc.transform(stageToScreen);
    }

    private void drawCrystal(GraphicsContext gc, double x, double y) {
        double phase = (elapsed + .25) % 3.0;
        double flash = phase < .75 ? Math.pow(Math.sin(Math.PI * phase / .75), 2) : 0;
        gc.save();
        gc.setGlobalBlendMode(BlendMode.ADD);
        gc.setGlobalAlpha(.18 + .24 * flash);
        gc.setFill(CRYSTAL);
        gc.fillRect(x - 44, y - 44, 88, 88);
        if (flash > .01) {
            long cx = Math.round(x), cy = Math.round(y);
            long arm = Math.round(3 + 31 * flash);
            gc.setFill(STAR_ICE);
            gc.setGlobalAlpha(.86 * flash);
            gc.fillRect(cx - arm, cy - 1, 2 * arm + 1, 2);
            gc.fillRect(cx - 1, cy - arm, 2, 2 * arm + 1);
            gc.setFill(STAR_CREAM);
            int diagonal = (int) Math.round(7 * flash); // Seven pixels along each axis give a 10px ray.
            for (int d = 2; d <= diagonal; d++) {
                gc.fillRect(cx - d, cy - d, 1, 1);
                gc.fillRect(cx - d, cy + d, 1, 1);
                gc.fillRect(cx + d, cy - d, 1, 1);
                gc.fillRect(cx + d, cy + d, 1, 1);
            }
            gc.fillRect(cx - 3, cy - 3, 6, 6);
            gc.setFill(Color.WHITE);
            gc.setGlobalAlpha(flash);
            gc.fillRect(cx - 1, cy - 1, 2, 2);
        }
        gc.restore();
    }
}
