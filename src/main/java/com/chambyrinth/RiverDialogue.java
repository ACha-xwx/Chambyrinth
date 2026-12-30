package com.chambyrinth;

import com.chambyrinth.MillStory.DialogueLine;
import com.chambyrinth.MillStory.Speaker;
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

import java.util.List;

/**
 * V3 alternating bottom-anchored dialogue between Lao Mai / Slot Spirit (left) and the Apprentice (right),
 * featuring PR #91's swaying lantern bay, speech folio, RPG typewriter reveal, and E-key line advance.
 */
final class RiverDialogue extends PauseSubmenu {
    private static final int WIDTH = 1024, HEIGHT = 242, TITLE_HALF = 136;
    private static final int BAY_W = 160, BAY_H = 178, BAY_Y = 42;
    private static final int LEFT_BAY_X = 28, RIGHT_BAY_X = WIDTH - 28 - BAY_W;
    private static final double ANIM_STEP_SECONDS = 0.04;
    private static final double CHARS_PER_SECOND = 36.0;

    private static final Color INK = Color.web("#050A14");
    private static final Color DARK_GOLD = Color.web("#845A20");
    private static final Color FLAME_BASE = Color.web("#E87A30");
    private static final Color GOLD_HI = Color.web("#FFE080");
    private static final Color LANTERN_HALO = Color.web("#FFBC5C");
    private static final Color CYAN_HALO = Color.web("#58E6FF");
    private static final Color MOTE_1 = Color.web("#FFE080");
    private static final Color MOTE_2 = Color.web("#FFD078");
    private static final Color MOTE_3 = Color.web("#FFF2C0");
    private static final Color WHITE = Color.web("#FFFFFF");

    private final Label line = label("", 21, "#FFF2CE");
    private final Label progress = label("", 15, "#ADC5DA");
    private final HBox footer = new HBox(14);
    private final PauseButton nextButton;
    private final Canvas lanternOverlay = new Canvas(BAY_W, BAY_H);
    private final Canvas cursorOverlay = new Canvas(20, 20);
    private final Image millerPortrait;
    private final Image apprenticePortrait;
    private final Image spiritPortrait;
    private final List<DialogueLine> script;
    private final Runnable leave;
    private final InputRouter router;
    private final VisualOptions visuals;
    private final AnimationTimer animTimer;

    private int index;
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
        this(font, story.dialogue(stage, page), leave, router, visuals);
    }

    RiverDialogue(String font, List<DialogueLine> script, Runnable leave, InputRouter router) {
        this(font, script, leave, router, null);
    }

    RiverDialogue(String font, List<DialogueLine> script, Runnable leave,
                  InputRouter router, VisualOptions visuals) {
        super(WIDTH, HEIGHT, TITLE_HALF, "老麦", font);
        this.leave = leave;
        this.router = router;
        this.visuals = visuals;
        this.script = script;
        this.millerPortrait = new Image(getClass().getResource("/art/story/miller.png").toExternalForm());
        this.apprenticePortrait = new Image(getClass().getResource("/art/story/apprentice.png").toExternalForm());
        this.spiritPortrait = new Image(getClass().getResource("/art/story/slot-spirit.png").toExternalForm());

        lanternOverlay.setMouseTransparent(true);
        place(lanternOverlay, LEFT_BAY_X, BAY_Y, BAY_W, BAY_H);

        line.setWrapText(true);
        line.setAlignment(Pos.CENTER_LEFT);
        line.setLineSpacing(7);
        place(line, 220, 48, 742, 94);

        cursorOverlay.setMouseTransparent(true);
        place(cursorOverlay, 964, 124, 20, 20);

        progress.setAlignment(Pos.CENTER_LEFT);
        place(progress, 208, 178, 460, 26);

        nextButton = new PauseButton("继续", font, Tier.BRASS, 176, 46, Decoration.NONE, null, this::stepForward);
        footer.setAlignment(Pos.CENTER_RIGHT);
        footer.getChildren().add(nextButton);
        place(footer, 796, 166, 180, 48);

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
        showTurn(0);
        renderAt(0);
    }

    Speaker currentSpeaker() { return script.get(index).speaker(); }
    int currentIndex() { return index; }
    int lineCount() { return script.size(); }
    String currentLine() { return line.getText(); }
    String currentText() { return line.getText(); }
    boolean isTypingComplete() { return typingComplete; }

    void advance() {
        if (!typingComplete && !fullLine.isEmpty()) {
            typingComplete = true;
            line.setText(fullLine);
            paintCursor(clock);
            return;
        }
        nextButton.fire();
    }

    /** Reset typewriter origin for deterministic animation preview captures & tests. */
    void restartTypewriterAt(double seconds) {
        double safe = sanitizeClock(seconds);
        clock = safe;
        lineStartedAt = safe;
        pendingInitialTypewriter = false;
        if (!fullLine.isEmpty()) {
            typingComplete = false;
            line.setText(fullLine.substring(0, 1));
        }
        renderAt(safe);
    }

    private void stepForward() {
        if (!typingComplete && !fullLine.isEmpty()) {
            typingComplete = true;
            line.setText(fullLine);
            paintCursor(clock);
            return;
        }
        if (index + 1 < script.size()) showTurn(index + 1);
        else leave.run();
    }

    private void showTurn(int turn) {
        index = turn;
        DialogueLine entry = script.get(turn);
        Speaker speaker = entry.speaker();
        boolean leftSide = speaker != Speaker.PLAYER;
        boolean spirit = speaker == Speaker.SPIRIT;
        boolean last = turn + 1 >= script.size();
        String key = router.keyLabel(InputRouter.Action.INTERACT);

        // Redraw V3 frame, speaker portrait bay, nameplate, folio paper, and speech notch on active side.
        g.clearRect(0, 0, WIDTH, HEIGHT);
        PauseFramePainter.draw(g, WIDTH, HEIGHT, TITLE_HALF);
        g.setImageSmoothing(false);

        int bayX = leftSide ? LEFT_BAY_X : RIGHT_BAY_X;
        int folioX = leftSide ? 200 : 32;
        Color rim = Color.web(spirit ? "#F2BE52" : leftSide ? "#D6A03E" : "#58E6FF");
        Color glow = Color.web(spirit ? "#58E6FF" : leftSide ? "#D88E3C" : "#38A8D8");

        PauseFramePainter.drawPortraitBay(g, bayX, BAY_Y, BAY_W, BAY_H, rim, glow, false);
        Image portrait = spirit ? spiritPortrait : leftSide ? millerPortrait : apprenticePortrait;
        double scale = Math.min(134 / portrait.getWidth(), (spirit ? 124 : 138) / portrait.getHeight());
        double pw = portrait.getWidth() * scale, ph = portrait.getHeight() * scale;
        double drawX = bayX + BAY_W / 2.0 - pw / 2.0;
        double drawY = spirit ? BAY_Y + 74 - ph / 2.0 : 186 - ph;
        g.drawImage(portrait, drawX, drawY, pw, ph);

        // Inlaid bottom brass/cyan nameplate strip inside the portrait bay.
        String plateText = spirit ? "转机机灵" : leftSide ? "磨坊主 老麦" : "工坊学徒";
        g.setFill(INK);
        g.fillRect(bayX + 4, 186, 152, 2);
        g.setFill(Color.web("#101D2A", .96));
        g.fillRect(bayX + 4, 188, 152, 28);
        g.setFill(rim.deriveColor(0, 1, 1, .72));
        g.fillRect(bayX + 6, 188, 148, 2);
        g.setFont(new Font(font, 13));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.setFill(INK);
        g.fillText(plateText, bayX + BAY_W / 2.0 + 1, 203);
        g.setFill(leftSide ? GOLD_HI : Color.web("#9CEBFF"));
        g.fillText(plateText, bayX + BAY_W / 2.0, 202);

        lanternOverlay.resizeRelocate(bayX, BAY_Y, BAY_W, BAY_H);

        PauseFramePainter.drawFolioPaper(g, folioX, 42, 792, 108, rim, false);
        drawSpeechNotch(leftSide ? 192 : 822, 92, leftSide, rim);
        rule(folioX, 158, 792);

        heading.setText(spirit ? "转机机灵" : leftSide ? "老麦" : "学徒");
        heading.setTextFill(Color.web(spirit ? "#FFE68A" : leftSide ? "#FFE6A8" : "#9CEBFF"));

        fullLine = router.storyKeys(entry.text());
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

        line.resizeRelocate(folioX + 20, 48, 742, 94);
        line.setTextFill(Color.web(leftSide ? "#FFF2CE" : "#EAF6FF"));
        GameUi.reveal(line);

        cursorOverlay.resizeRelocate(folioX + 764, 124, 20, 20);

        progress.resizeRelocate(folioX + 8, 178, 460, 26);
        progress.setTextFill(Color.web(leftSide ? "#C9B996" : "#93C2D8"));
        progress.setText((turn + 1) + " / " + script.size() + "    按 " + key + (last ? " 结束" : " 继续") + "    ESC 跳过");

        footer.resizeRelocate(folioX + 792 - 180, 166, 180, 48);
        nextButton.setText(last ? "走吧 [" + key + "]" : "继续 [" + key + "]");
        GameUi.focusFirst(footer);
        paintCursor(clock);
    }

    private void drawSpeechNotch(int x, int y, boolean pointLeft, Color rim) {
        g.setFill(INK);
        if (pointLeft) {
            g.fillRect(x, y + 4, 10, 8);
            g.fillRect(x + 2, y + 2, 8, 12);
            g.fillRect(x + 4, y, 6, 16);
            g.setFill(rim);
            g.fillRect(x + 2, y + 5, 8, 6);
            g.fillRect(x + 4, y + 3, 6, 10);
            g.setFill(Color.web("#0E1A27"));
            g.fillRect(x + 6, y + 5, 6, 6);
        } else {
            g.fillRect(x, y, 6, 16);
            g.fillRect(x, y + 2, 8, 12);
            g.fillRect(x, y + 4, 10, 8);
            g.setFill(rim);
            g.fillRect(x, y + 3, 6, 10);
            g.fillRect(x, y + 5, 8, 6);
            g.setFill(Color.web("#0E1A27"));
            g.fillRect(x - 2, y + 5, 6, 6);
        }
    }

    /** Deterministic swaying lantern flame, warm/cyan light beam, clipped dust motes & RPG typewriter reveal. */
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

        Speaker speaker = script.get(index).speaker();
        boolean player = speaker == Speaker.PLAYER;
        var lg = lanternOverlay.getGraphicsContext2D();
        lg.setImageSmoothing(false);
        lg.clearRect(0, 0, BAY_W, BAY_H);
        lg.save();
        lg.beginPath();
        lg.rect(6, 6, 148, 138);
        lg.clip();

        int sway = 2 * (int) Math.round(Math.sin(safe * 2.4));
        int lx = (player ? 26 : 124) + sway, ly = 12;
        double light = visualFactor(visuals, VisualOptions.Channel.LIGHT);
        if (light > 0) {
            double breath = 0.72 + 0.28 * (0.65 * Math.sin(safe * 4.2) + 0.35 * Math.sin(safe * 9.3));
            PauseFramePainter.drawPixelLanternHalo(lg, lx + 4, ly + 10, 68, breath * 1.25 * light,
                    player ? CYAN_HALO : LANTERN_HALO);
        }

        if (!player) {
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
        }

        double particles = visualFactor(visuals, VisualOptions.Channel.PARTICLES);
        if (particles > 0) {
            drawLanternMote(lg, safe, 0.0, 28, player ? CYAN_HALO : MOTE_1, particles);
            drawLanternMote(lg, safe, 0.28, 72, MOTE_2, particles);
            drawLanternMote(lg, safe, 0.56, 108, MOTE_3, particles);
            drawLanternMote(lg, safe, 0.82, 134, player ? CYAN_HALO : MOTE_1, particles);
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
}
