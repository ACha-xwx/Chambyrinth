package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import static com.chambyrinth.WorkshopFramePainter.*;

/** Bottom-right mentor card where the workshop master coaches the apprentice step by step. */
final class TrainingMentorPanel extends Pane {
    static final int WIDTH = 456, HEIGHT = 180;

    private static final Color INK = Color.web("#050A14");
    private static final Color LINING = Color.web("#0A141F", .94);
    private static final Color STEEL = Color.web("#365280");
    private static final Color SILVER = Color.web("#BADAF8");
    private static final Color BRASS = Color.web("#D6A03E");
    private static final Color GOLD = Color.web("#FFE080");
    private static final Color CYAN = Color.web("#58E6FF");
    private static final Color HEARTH = Color.web("#2B1F19");
    private static final Color EMBER = Color.web("#E69C4C");
    private static final Color RULE = Color.web("#263E52");
    private static final Color CHIP_BG = Color.web("#0F2434");

    private final Canvas frameArt = new Canvas(WIDTH, HEIGHT);
    private final ImageView portrait = new ImageView();
    private final Label speaker, topic, speech;
    private String lastText = "";
    private String lastTopic = "";
    private boolean playing;

    TrainingMentorPanel(String fontName, Image masterSheet, int screenWidth, int screenHeight) {
        setId("training-mentor");
        setManaged(false);
        setMouseTransparent(true);
        resizeRelocate(screenWidth - WIDTH - 16, screenHeight - HEIGHT - 16, WIDTH, HEIGHT);

        frameArt.setMouseTransparent(true);
        frameArt.getGraphicsContext2D().setImageSmoothing(false);
        drawChrome(frameArt.getGraphicsContext2D());

        if (masterSheet != null) {
            portrait.setImage(masterSheet);
            // Tight bust crop of the workshop master's head & shoulders (excludes the workbench on x=5..32).
            portrait.setViewport(new Rectangle2D(33, 23, 24, 24));
        }
        portrait.setFitWidth(72);
        portrait.setFitHeight(72);
        portrait.setSmooth(false);
        portrait.relocate(19, 50);

        speaker = new Label("工坊师父");
        speaker.setFont(new Font(fontName, 18));
        speaker.setTextFill(GOLD);
        speaker.setPrefSize(112, 26);
        speaker.setMaxWidth(112);
        speaker.relocate(110, 12);

        topic = new Label("");
        topic.setFont(new Font(fontName, 14));
        topic.setTextFill(CYAN);
        topic.setAlignment(Pos.CENTER);
        topic.setPrefSize(134, 24);
        topic.setMaxWidth(134);
        topic.relocate(WIDTH - 148, 12);

        speech = new Label("");
        speech.setFont(new Font(fontName, 18));
        speech.setTextFill(Color.web("#EEF6FD"));
        speech.setWrapText(true);
        speech.setLineSpacing(3.0);
        speech.setAlignment(Pos.TOP_LEFT);
        speech.setMinWidth(332);
        speech.setPrefSize(332, 124);
        speech.setMaxSize(332, 124);
        speech.relocate(110, 46);

        getChildren().addAll(frameArt, portrait, speaker, topic, speech);
        setVisible(false);
    }

    void update(WorkshopTraining training, Point2D feet, ReflectShield shield, boolean visible) {
        playing = visible && training != null;
        setVisible(playing);
        if (!playing) return;
        String nextTopic = training.mentorTopic(feet, shield);
        String nextLine = training.mentorLine(feet, shield);
        if (!nextTopic.equals(lastTopic)) {
            lastTopic = nextTopic;
            topic.setText(nextTopic);
        }
        if (!nextLine.equals(lastText)) {
            lastText = nextLine;
            speech.setText(nextLine);
            GameUi.reveal(speech);
        }
    }

    String currentText() { return speech.getText(); }
    String currentTopic() { return lastTopic; }

    private void drawChrome(GraphicsContext g) {
        g.clearRect(0, 0, WIDTH, HEIGHT);
        // Outer octagonal pixel frame matching TrainingHud & WorkshopPanel
        fillOctagon(g, 0, 0, WIDTH, HEIGHT, 8, INK);
        fillOctagon(g, 2, 2, WIDTH - 2, HEIGHT - 2, 6, BRASS);
        fillOctagon(g, 4, 4, WIDTH - 4, HEIGHT - 4, 6, LINING);
        // Corner brass pins
        for (int x : new int[]{12, WIDTH - 28}) {
            g.setFill(GOLD);
            g.fillRect(x, 2, 16, 2);
            g.setFill(BRASS);
            g.fillRect(x, HEIGHT - 4, 16, 2);
        }
        // Portrait recess on left (12..98, 20..160) with warm forge-hearth glow
        fillOctagon(g, 12, 20, 98, HEIGHT - 20, 6, INK);
        fillOctagon(g, 14, 22, 96, HEIGHT - 22, 4, STEEL);
        fillOctagon(g, 16, 24, 94, HEIGHT - 24, 4, HEARTH);
        // Warm forge hearth backdrop behind master portrait
        g.setFill(Color.web("#4D2F20", .65));
        g.fillRect(18, 26, 74, HEIGHT - 52);
        g.setFill(EMBER);
        g.setGlobalAlpha(.22);
        g.fillOval(22, 44, 66, 74);
        g.setGlobalAlpha(1);
        g.setFill(GOLD);
        g.fillRect(18, HEIGHT - 28, 74, 2);
        // Header divider rule on right
        g.setFill(RULE);
        g.fillRect(110, 42, WIDTH - 124, 2);
        g.setFill(BRASS);
        g.fillRect(110, 42, 42, 2);
        // Tailored topic pill on top-right matching topic label bounds (WIDTH-150..WIDTH-12)
        fillOctagon(g, WIDTH - 150, 10, WIDTH - 12, 37, 4, STEEL);
        fillOctagon(g, WIDTH - 148, 12, WIDTH - 14, 35, 3, CHIP_BG);
    }
}
