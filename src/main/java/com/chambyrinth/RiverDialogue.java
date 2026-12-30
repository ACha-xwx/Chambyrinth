package com.chambyrinth;

import com.chambyrinth.PauseButton.Decoration;
import com.chambyrinth.PauseButton.Tier;
import javafx.animation.AnimationTimer;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

/** V3 dialogue panel anchored below the characters, with swaying mill-lantern bay, speech folio & RPG typewriter. */
final class RiverDialogue extends PauseSubmenu {
    private static final double ANIM_STEP_SECONDS = 0.04;
    private static final double CHARS_PER_SECOND = 36.0;
    private static final Color INK = Color.web("#050A14");
    private static final Color DARK_GOLD = Color.web("#845A20");
    private static final Color FLAME_BASE = Color.web("#E87A30");
    private static final Color GOLD_HI = Color.web("#FFE080");
    private static final Color LANTERN_HALO = Color.web("#FFBC5C");
    private static final Color MOTE_1 = Color.web("#FFE080");
    private static final Color MOTE_2 = Color.web("#FFD078");
    private static final Color MOTE_3 = Color.web("#FFF2C0");
    private static final Color WHITE = Color.web("#FFFFFF");

    private final Label line = label("", 21, "#FFF2CE");
    private final HBox choices = new HBox(14);
    private final Canvas lanternOverlay = new Canvas(160, 178);
    private final Canvas cursorOverlay = new Canvas(20, 20);
    private final Runnable leave;
    private final InputRouter router;
    private final VisualOptions visuals;
    private final java.util.List<MillStory.Topic> topics = new java.util.ArrayList<>();
    private final AnimationTimer animTimer;
    private long lastNanos = -1;
    private double clock;
    private double lastPaintedClock = -1;
    private String fullLine = "";
    private double lineStartedAt;
    private boolean typingComplete = true;
    private boolean pendingInitialTypewriter = true;

    RiverDialogue(String font, MillStory story, MillStory.Page page, int stage, Runnable leave) {
        this(font, story, page, stage, leave, new InputRouter(null), null);
    }

    RiverDialogue(String font, MillStory story, MillStory.Page page, int stage, Runnable leave, InputRouter router) {
        this(font, story, page, stage, leave, router, null);
    }

    RiverDialogue(String font, MillStory story, MillStory.Page page, int stage, Runnable leave,
                  InputRouter router, VisualOptions visuals) {
        super(1024, 242, 136, "老麦", font);
        this.leave = leave;
        this.router = router;
        this.visuals = visuals;

        g.setImageSmoothing(false);
        PauseFramePainter.drawPortraitBay(g, 28, 42, 160, 178,
                Color.web("#D6A03E"), Color.web("#D88E3C"), false);
        var portrait = new Image(getClass().getResource("/art/story/miller.png").toExternalForm());
        double scale = Math.min(136 / portrait.getWidth(), 138 / portrait.getHeight());
        double w = portrait.getWidth() * scale, h = portrait.getHeight() * scale;
        g.drawImage(portrait, 108 - w / 2, 186 - h, w, h);

        // Inlaid bottom brass nameplate strip.
        g.setFill(INK);
        g.fillRect(32, 186, 152, 2);
        g.setFill(Color.web("#101D2A", .96));
        g.fillRect(32, 188, 152, 28);
        g.setFill(Color.web("#D6A03E", .72));
        g.fillRect(34, 188, 148, 2);
        g.setFont(Font.font(font, 13));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.setFill(INK);
        g.fillText("磨坊主 · 老麦", 109, 203);
        g.setFill(GOLD_HI);
        g.fillText("磨坊主 · 老麦", 108, 202);

        lanternOverlay.setMouseTransparent(true);
        place(lanternOverlay, 28, 42, 160, 178);

        PauseFramePainter.drawFolioPaper(g, 200, 42, 792, 108, Color.web("#D6A03E"), false);
        drawSpeechNotch(192, 92);

        line.setWrapText(true);
        line.setAlignment(Pos.CENTER_LEFT);
        line.setLineSpacing(7);
        place(line, 220, 48, 742, 94);

        cursorOverlay.setMouseTransparent(true);
        place(cursorOverlay, 964, 124, 20, 20);

        rule(200, 158, 792);
        choices.setAlignment(Pos.CENTER_RIGHT);
        place(choices, 200, 166, 792, 48);

        animTimer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (lastNanos < 0) {
                    lastNanos = now;
                    return;
                }
                double dt = Math.min((now - lastNanos) / 1e9, 0.05);
                lastNanos = now;
                clock += dt;
                if (clock - lastPaintedClock >= ANIM_STEP_SECONDS) {
                    renderAt(clock);
                }
            }
        };
        bindAnimation(this, animTimer, () -> true, () -> {
            lastNanos = -1;
            if (pendingInitialTypewriter && !fullLine.isEmpty()) {
                pendingInitialTypewriter = false;
                typingComplete = false;
                lineStartedAt = clock;
                line.setText(fullLine.substring(0, 1));
                renderAt(clock);
            }
        }, null);

        focusArrows(true);
        topics.add(new MillStory.Topic(story.question(stage, page), story.reply(stage, page)));
        topics.add(story.localTip(stage));
        topics.add(new MillStory.Topic("有什么危险？", story.warning(stage)));
        converse(story.greeting(stage));
        renderAt(0);
    }

    private void drawSpeechNotch(int x, int y) {
        g.setFill(INK);
        g.fillRect(x, y + 4, 10, 8);
        g.fillRect(x + 2, y + 2, 8, 12);
        g.fillRect(x + 4, y, 6, 16);
        g.setFill(Color.web("#D6A03E"));
        g.fillRect(x + 2, y + 5, 8, 6);
        g.fillRect(x + 4, y + 3, 6, 10);
        g.setFill(Color.web("#0E1A27"));
        g.fillRect(x + 6, y + 5, 6, 6);
    }

    /** Deterministic swaying mill-lantern flame, warm light beam, clipped dust motes & RPG typewriter reveal. */
    void renderAt(double seconds) {
        double safe = sanitizeClock(seconds);
        clock = safe;
        lastPaintedClock = safe;

        if (!typingComplete && !fullLine.isEmpty()) {
            double elapsed = Math.max(0.0, safe - lineStartedAt);
            int visible = Math.min(fullLine.length(), Math.max(1, (int) Math.floor(elapsed * CHARS_PER_SECOND) + 1));
            String shown = fullLine.substring(0, visible);
            if (!shown.equals(line.getText())) line.setText(shown);
            if (visible >= fullLine.length()) typingComplete = true;
        }

        var lg = lanternOverlay.getGraphicsContext2D();
        lg.setImageSmoothing(false);
        lg.clearRect(0, 0, 160, 178);
        lg.save();
        lg.beginPath();
        lg.rect(6, 6, 148, 138);
        lg.clip();

        int sway = 2 * (int) Math.round(Math.sin(safe * 2.4));
        int lx = 124 + sway, ly = 12;
        double light = visualFactor(visuals, VisualOptions.Channel.LIGHT);
        if (light > 0) {
            double breath = 0.72 + 0.28 * (0.65 * Math.sin(safe * 4.2) + 0.35 * Math.sin(safe * 9.3));
            PauseFramePainter.drawPixelLanternHalo(lg, lx + 4, ly + 10, 68, breath * 1.25 * light, LANTERN_HALO);
        }

        // Swaying hanging mill-lantern sconce with 3-state dancing pixel flame.
        lg.setFill(INK);
        lg.fillRect(126, 4, 4, 8);
        lg.fillRect(lx - 2, ly + 2, 14, 16);
        lg.setFill(DARK_GOLD);
        lg.fillRect(lx, ly + 2, 10, 2);
        lg.fillRect(lx, ly + 14, 10, 2);
        lg.fillRect(lx, ly + 4, 2, 10);
        lg.fillRect(lx + 8, ly + 4, 2, 10);
        int flameTick = Math.floorMod((int) Math.floor(safe * 7.0), 3);
        lg.setFill(FLAME_BASE);
        lg.fillRect(lx + 2, ly + 4, 6, 10);
        lg.setFill(GOLD_HI);
        lg.fillRect(lx + 2, ly + (flameTick == 1 ? 4 : 6), 6, flameTick == 1 ? 8 : 6);
        lg.setFill(WHITE);
        lg.fillRect(lx + (flameTick == 2 ? 4 : 2), ly + 6, 2, 4);

        double particles = visualFactor(visuals, VisualOptions.Channel.PARTICLES);
        if (particles > 0) {
            drawLanternMote(lg, safe, 0.0, 28, MOTE_1, particles);
            drawLanternMote(lg, safe, 0.28, 72, MOTE_2, particles);
            drawLanternMote(lg, safe, 0.56, 108, MOTE_3, particles);
            drawLanternMote(lg, safe, 0.82, 134, MOTE_1, particles);
        }
        lg.restore();

        paintCursor(safe);
    }

    private void paintCursor(double seconds) {
        var cg = cursorOverlay.getGraphicsContext2D();
        cg.setImageSmoothing(false);
        cg.clearRect(0, 0, 20, 20);
        if (typingComplete) {
            int bob = Math.floorMod((int) Math.floor(seconds * 4.5), 2) == 0 ? 0 : 4;
            int y = 4 + bob;
            cg.setFill(INK);
            cg.fillRect(2, y, 16, 4);
            cg.fillRect(4, y + 4, 12, 2);
            cg.fillRect(6, y + 6, 8, 2);
            cg.fillRect(8, y + 8, 4, 2);
            cg.setFill(GOLD_HI);
            cg.fillRect(4, y + 2, 12, 2);
            cg.fillRect(6, y + 4, 8, 2);
            cg.fillRect(8, y + 6, 4, 2);
            cg.setFill(WHITE);
            cg.fillRect(8, y + 2, 4, 2);
        }
    }

    private void drawLanternMote(javafx.scene.canvas.GraphicsContext lg, double seconds, double phase,
                                 int baseX, Color c, double particles) {
        double cycle = (seconds * 0.42 + phase) % 1.0;
        int mx = baseX + 2 * (int) Math.round(Math.sin(seconds * 2.2 + phase * 6.28) * 3.0);
        int my = 136 - 2 * (int) Math.round(cycle * 116 / 2.0);
        double alpha = Math.sin(cycle * Math.PI) * 0.88 * particles;
        if (alpha < 0.12) return;
        lg.setFill(Color.color(c.getRed(), c.getGreen(), c.getBlue(), alpha));
        lg.fillRect(mx, my, 2, 2);
    }

    void advance() {
        if (!typingComplete && !fullLine.isEmpty()) {
            typingComplete = true;
            line.setText(fullLine);
            paintCursor(clock);
            return;
        }
        if (choices.getChildren().isEmpty()) return;
        for (var node : choices.getChildren()) {
            if (node.isFocused()) { ((PauseButton) node).fire(); return; }
        }
        ((PauseButton) choices.getChildren().getFirst()).fire();
    }

    private void converse(String words) {
        fullLine = router.storyKeys(words);
        lineStartedAt = clock;
        boolean liveWindow = getScene() != null && getScene().getWindow() != null && getScene().getWindow().isShowing();
        if (liveWindow && !fullLine.isEmpty()) {
            pendingInitialTypewriter = false;
            typingComplete = false;
            line.setText(fullLine.substring(0, 1));
        } else {
            typingComplete = true;
            line.setText(fullLine);
        }
        GameUi.reveal(line);
        choices.getChildren().clear();
        for (var topic : topics) {
            int width = Math.max(164, topic.question().length() * 18 + 54);
            option(topic.question(), width, topic == topics.getFirst() ? Tier.BRASS : Tier.STANDARD, () -> {
                topics.remove(topic);
                converse(topic.answer());
            });
        }
        option("告辞", 124, topics.isEmpty() ? Tier.PRIMARY : Tier.STANDARD, leave);
        GameUi.focusFirst(choices);
    }

    /** Reset typewriter origin for deterministic animation preview captures & tests. */
    void restartTypewriterAt(double seconds) {
        pendingInitialTypewriter = false;
        typingComplete = false;
        lineStartedAt = sanitizeClock(seconds);
        renderAt(lineStartedAt);
    }

    String currentText() { return line.getText(); }

    boolean isTypingComplete() { return typingComplete; }

    private void option(String text, int width, Tier tier, Runnable action) {
        choices.getChildren().add(new PauseButton(text, font, tier, width, 46, Decoration.NONE, null, action));
    }
}
