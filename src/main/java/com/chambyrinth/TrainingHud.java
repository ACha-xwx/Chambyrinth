package com.chambyrinth;

import com.chambyrinth.WorkshopTraining.Area;
import com.chambyrinth.WorkshopTraining.Step;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;

import static com.chambyrinth.WorkshopFramePainter.*;

/** Three independent, screen-space instruments. None of them participates in input or world layout. */
final class TrainingHud extends Pane {
    private static final int STAGES = Area.values().length;
    private static final int PLATE_H = 66, CHIP_H = 26, METER_W = 328, METER_H = 54;
    private static final int TRACK_X = 58, TRACK_Y = 30, TRACK_W = 254, INNER_W = TRACK_W - 4;
    private static final Color INK = Color.web("#050A14"), RECESS = Color.web("#08111B");
    private static final Color LINING = Color.web("#0A141F", .95), NAVY = Color.web("#18274C");
    private static final Color STEEL = Color.web("#365280"), SILVER = Color.web("#BADAF8");
    private static final Color RULE = Color.web("#263E52"), LINK = Color.web("#1C2E46");
    private static final Color PAPER = Color.web("#E2EEF8"), WHITE = Color.web("#F4FCFF");
    private static final Color BRASS = Color.web("#D6A03E"), GOLD = Color.web("#FFE080");
    private static final Color CYAN = Color.web("#58E6FF"), ICE = Color.web("#DAFDFF");
    private static final Color DEEP_CYAN = Color.web("#1678A8"), GREEN = Color.web("#69ED98");
    private static final Color JADE = Color.web("#266153"), DARK_JADE = Color.web("#15362F");
    private static final Color ROSE = Color.web("#FF869C"), ALERT = Color.web("#26181A");
    private static final Color SUCCESS = Color.web("#0B2228");

    private enum Meter {
        DASH_READY("就绪", GREEN), CHARGING("充能中", CYAN),
        SHIELD_READY("就绪", GREEN), RAISED("举盾中", CYAN), LOW("低能量", ROSE), HOT("过热", ROSE);

        final String caption;
        final Color color;

        Meter(String caption, Color color) {
            this.caption = caption;
            this.color = color;
        }
    }

    final Label hint, feedback, meterText;
    final VBox meterPanel = new VBox();
    private final Label number, areaName, status;
    private final Pane plate = new Pane(), capsule = new Pane();
    private final Canvas plateArt = canvas(0, PLATE_H), capsuleArt = canvas(0, CHIP_H);
    private final Canvas meterArt = canvas(METER_W, METER_H);
    private final Text measure = new Text();
    private Area area;
    private Step step;
    private boolean playing, achieved;
    private Meter meter;
    private int filled = -1;

    TrainingHud(String fontName, int width, int height) {
        setId("training-hud");
        setManaged(false);
        setMouseTransparent(true);
        resize(width, height);
        var small = new Font(fontName, 13);
        number = label(small, CYAN, Pos.CENTER);
        areaName = label(small, PAPER, Pos.CENTER);
        hint = label(Font.font(small.getFamily(), FontWeight.BOLD, 22), GOLD, Pos.CENTER);
        feedback = label(new Font(fontName, 14), ICE, Pos.CENTER);
        meterText = label(Font.font(small.getFamily(), FontWeight.BOLD, 13), PAPER, Pos.CENTER_LEFT);
        status = label(small, GREEN, Pos.CENTER_RIGHT);

        plate.setManaged(false);
        capsule.setManaged(false);
        meterPanel.setManaged(false);
        meterPanel.setMouseTransparent(true);
        plate.getChildren().addAll(plateArt, number, areaName, hint);
        capsule.getChildren().addAll(capsuleArt, feedback);
        meterPanel.getChildren().addAll(meterArt, meterText, status);
        getChildren().addAll(plate, capsule, meterPanel);
        meterPanel.resizeRelocate((width - METER_W) / 2, height - 74, METER_W, METER_H);
        meterText.resizeRelocate(TRACK_X, 8, 184, 20);
        status.resizeRelocate(TRACK_X + 186, 8, TRACK_W - 186, 20);
        feedback.setVisible(false);
        setPlaying(false);
    }

    void setPlaying(boolean playing) {
        this.playing = playing;
        plate.setVisible(playing);
        capsule.setVisible(playing && feedback.isVisible());
        meterPanel.setVisible(playing && meter != null);
    }

    void update(WorkshopTraining training, Point2D feet, DashState dash, ReflectShield reflect) {
        String instruction = training.hint(feet);
        if (area != training.area || step != training.step || !instruction.equals(hint.getText())) {
            area = training.area;
            step = training.step;
            drawPlate(instruction);
        }
        String message = training.feedbackText(reflect);
        // An overheat correction temporarily takes precedence over an earlier successful block.
        boolean success = training.showAchievement() && !(step == Step.PARRY && reflect.overheated());
        if (success != achieved || !message.equals(feedback.getText())) {
            achieved = success;
            drawFeedback(message);
        }
        updateMeter(dash, reflect);
    }

    private void drawPlate(String text) {
        boolean done = step == Step.PASSAGE || step == Step.EXIT || step == Step.MELEE_READY
                || text.equals("完美弹反成功");
        hint.setText(text);
        hint.setTextFill(done ? GREEN : GOLD);
        int textWidth = widthOf(hint);
        int w = Math.clamp(textWidth + 256, 468, 580);
        plate.resizeRelocate((getWidth() - w) / 2, 8, w, PLATE_H);
        plateArt.setWidth(w);
        var g = plateArt.getGraphicsContext2D();
        frame(g, 4, w, PLATE_H, done);
        for (int x : new int[]{16, w - 36}) {
            rect(g, x, 2, 20, 2, GOLD);
            rect(g, x, PLATE_H - 4, 20, 2, BRASS);
        }
        drawSideClasps(g, 0, w - 16, 24);
        drawStage(g, w);
        rect(g, 26, 28, w - 52, 2, RULE);
        rect(g, w / 2 - 2, 28, 4, 2, BRASS);

        hint.resizeRelocate(28, 32, w - 56, 28);
        int gap = textWidth / 2 + 12;
        for (int i = 0; i < 3; i++) {
            g.setFill(i == 2 ? (done ? ICE : GOLD) : (done ? GREEN : BRASS));
            g.fillRect(w / 2 - gap - 6 + i * 2, 42 + i * 2, 2, 10 - i * 4);
            g.fillRect(w / 2 + gap + 4 - i * 2, 42 + i * 2, 2, 10 - i * 4);
        }
    }

    private void drawStage(GraphicsContext g, int w) {
        number.setText((area.ordinal() + 1) + " / " + STAGES);
        areaName.setText(area.title);
        int nameWidth = widthOf(areaName) + 4;
        int left = (w - 144 - nameWidth) / 2;
        number.resizeRelocate(left + 92, 8, 40, 18);
        areaName.resizeRelocate(left + 144, 8, nameWidth, 18);
        for (int i = 0; i < STAGES; i++) {
            int x = left + 5 + 18 * i;
            if (i < STAGES - 1) rect(g, x + 5, 16, 8, 2, i < area.ordinal() ? GREEN : LINK);
            if (i == area.ordinal()) {
                diamond(g, x, 17, 5, GOLD);
                rect(g, x - 1, 16, 2, 2, WHITE);
            } else {
                drawDiamond(g, x, 17, i < area.ordinal() ? GREEN : RULE);
                if (i > area.ordinal()) rect(g, x - 1, 16, 2, 2, RECESS);
            }
        }
    }

    private void drawFeedback(String text) {
        feedback.setText(text);
        feedback.setVisible(!text.isEmpty());
        capsule.setVisible(playing && feedback.isVisible());
        if (text.isEmpty()) return;
        feedback.setTextFill(achieved ? ICE : GOLD);
        int w = Math.max(132, widthOf(feedback) + 44);
        capsule.resizeRelocate((getWidth() - w) / 2, 78, w, CHIP_H);
        capsuleArt.setWidth(w);
        var g = capsuleArt.getGraphicsContext2D();
        g.clearRect(0, 0, w, CHIP_H);
        fillOctagon(g, 0, 0, w, CHIP_H, 6, INK);
        fillOctagon(g, 2, 2, w - 2, CHIP_H - 2, 4, achieved ? CYAN : BRASS);
        fillOctagon(g, 4, 4, w - 4, CHIP_H - 4, 4, achieved ? SUCCESS : ALERT);
        drawDiamond(g, 13, 13, achieved ? GREEN : ROSE);
        feedback.resizeRelocate(20, 2, w - 32, 22);
    }

    private void updateMeter(DashState dash, ReflectShield reflect) {
        if (step == Step.BLOCK) {
            if (reflect.overheated()) {
                drawMeter(Meter.HOT, 0);
            } else if (reflect.raised()) {
                double progress = reflect.holdRemaining() / ReflectShield.MAX_HOLD;
                // At 60 Hz the 39th frame can land a fraction below the exact 35% boundary.
                drawMeter(progress < .35 - 1e-9 ? Meter.LOW : Meter.RAISED, progress);
            } else {
                drawMeter(Meter.SHIELD_READY, 1);
            }
        } else if (step == Step.DASH || step == Step.MELEE) {
            double progress = dash.cooldownProgress();
            drawMeter(progress == 1 ? Meter.DASH_READY : Meter.CHARGING, progress);
        } else if (meter != null) {
            meter = null;
            meterPanel.setVisible(false);
        }
    }

    private void drawMeter(Meter next, double progress) {
        int pixels = 2 * (int) Math.round(progress * (INNER_W / 2));
        if (next == meter && pixels == filled) return;
        var g = meterArt.getGraphicsContext2D();
        if (next != meter) {
            meter = next;
            meterPanel.setVisible(playing);
            status.setText(next.caption);
            status.setTextFill(next.color);
            meterText.setText(switch (next) {
                case DASH_READY -> "冲刺就绪";
                case CHARGING -> "冲刺冷却中";
                default -> "举盾 1 秒 · 松开复位";
            });
            drawInstrument(g);
        }
        filled = pixels;
        drawTrack(g);
    }

    private void drawInstrument(GraphicsContext g) {
        frame(g, 0, METER_W, METER_H, false);
        for (int x : new int[]{10, METER_W - 12}) {
            rect(g, x, 8, 2, 2, GOLD);
            rect(g, x, METER_H - 10, 2, 2, BRASS);
        }
        fillOctagon(g, 14, 10, 48, 44, 6, INK);
        fillOctagon(g, 16, 12, 46, 42, 6, STEEL);
        fillOctagon(g, 18, 14, 44, 40, 4, RECESS);
        if (meter == Meter.DASH_READY || meter == Meter.CHARGING) {
            diamond(g, 31, 27, 11, meter == Meter.DASH_READY ? GOLD : CYAN);
            diamond(g, 31, 27, 9, DEEP_CYAN);
            CombatLoadoutHud.drawDashChevrons(g, 32, 28, meter == Meter.DASH_READY ? WHITE : ICE);
        } else {
            boolean warning = meter == Meter.HOT || meter == Meter.LOW;
            CombatLoadoutHud.drawShieldBadge(g, 22, 18, warning, warning ? ROSE : ICE);
        }
    }

    private void drawTrack(GraphicsContext g) {
        int x = TRACK_X + 2, y = TRACK_Y + 2;
        rect(g, TRACK_X, TRACK_Y, TRACK_W, 14, meter == Meter.HOT ? ROSE : RULE);
        rect(g, x, y, INNER_W, 10, RECESS);
        if (filled > 0) {
            boolean low = meter == Meter.LOW;
            rect(g, x, y, filled, 2, low ? WHITE : ICE);
            rect(g, x, y + 2, filled, 6, low ? ROSE : CYAN);
            rect(g, x, y + 8, filled, 2, low ? ALERT : DEEP_CYAN);
            if (meter == Meter.DASH_READY) rect(g, x + filled - 6, y, 4, 10, GOLD);
        }
        for (int i = 1; i <= 3; i++) {
            int at = 2 * Math.round(i * INNER_W / 8f);
            rect(g, x + at, y + 2, 2, 6, at < filled ? (meter == Meter.LOW ? ALERT : DEEP_CYAN) : RULE);
        }
        if (filled > 0) rect(g, x + filled - 2, y, 2, 10, WHITE);
    }

    private static void frame(GraphicsContext g, int inset, int w, int h, boolean done) {
        int right = w - inset;
        g.clearRect(0, 0, w, h);
        fillOctagon(g, inset, 0, right, h, 10, INK);
        fillOctagon(g, inset + 2, 2, right - 2, h - 2, 8, done ? JADE : STEEL);
        fillOctagon(g, inset + 4, 4, right - 4, h - 4, 6, done ? DARK_JADE : NAVY);
        clearOctagon(g, inset + 6, 6, right - 6, h - 6, 4);
        fillOctagon(g, inset + 6, 6, right - 6, h - 6, 4, LINING);
        rect(g, inset + 12, 2, w - 2 * inset - 24, 2, done ? GREEN : SILVER);
        if (done) rect(g, w / 2 - 18, 2, 36, 2, ICE);
    }

    private static void diamond(GraphicsContext g, int cx, int cy, int radius, Color color) {
        g.setFill(color);
        for (int dy = 1 - radius; dy < radius; dy += 2) {
            int span = radius - Math.abs(dy);
            g.fillRect(cx - span, cy + dy - 1, span * 2, 2);
        }
    }

    private static void rect(GraphicsContext g, int x, int y, int w, int h, Color color) {
        g.setFill(color);
        g.fillRect(x, y, w, h);
    }

    private int widthOf(Label label) {
        measure.setFont(label.getFont());
        measure.setText(label.getText());
        return 4 * (int) Math.ceil(measure.getLayoutBounds().getWidth() / 4);
    }

    private static Canvas canvas(int w, int h) {
        var canvas = new Canvas(w, h);
        canvas.setManaged(false);
        canvas.getGraphicsContext2D().setImageSmoothing(false);
        return canvas;
    }

    private static Label label(Font font, Color color, Pos alignment) {
        var label = new Label();
        label.setManaged(false);
        label.setFont(font);
        label.setTextFill(color);
        label.setAlignment(alignment);
        label.setEffect(new DropShadow(BlurType.ONE_PASS_BOX, INK, 0, 1, 2, 2));
        return label;
    }
}
