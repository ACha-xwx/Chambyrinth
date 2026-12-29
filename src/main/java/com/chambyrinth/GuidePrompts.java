package com.chambyrinth;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.regex.Pattern;

import static com.chambyrinth.WorkshopFramePainter.*;

/** Native-size keycaps shared by the world marker, first-visit cues and combat receipts. */
final class GuidePrompts {
    static final Color INK = Color.web("#050A14"), STEEL = Color.web("#365280"), SILVER = Color.web("#BADAF8");
    static final Color GOLD = Color.web("#FFE080"), BRASS = Color.web("#D6A03E"), PAPER = Color.web("#E2EEF8");
    static final Color CYAN = Color.web("#58E6FF"), ICE = Color.web("#DAFDFF"), GREEN = Color.web("#69ED98");
    static final Color SPARK = Color.web("#F4FCFF");
    static final Color LINING = Color.web("#0C1822", .95);
    private static final Color FACE = Color.web("#EEF5FC"), BEVEL = Color.web("#6E94C6");
    private static final Color NOTICE = Color.web("#0B1622", .93), RULE = Color.web("#263E52");
    private static final Pattern KEYS = Pattern.compile("WASD|\\[([^\\]]+)]|Tab");
    private static final int HEIGHT = 34, LINE_STEP = 20, MAX_NOTICE_WIDTH = 780;

    private GuidePrompts() {}

    static Label tutorialCue(String text, String font, int screenWidth) {
        return tutorialCue(text,font,screenWidth,new InputRouter(null));
    }

    static Label tutorialCue(String text,String font,int screenWidth,InputRouter router) {
        String title = text.startsWith("WASD") ? "角色之家指引" : "工坊指引";
        var cue = strip(text, title, font,router);
        cue.relocate((screenWidth - cue.getGraphic().getLayoutBounds().getWidth()) / 2, 14);
        return cue;
    }

    static Label notice(String font) {
        var notice = strip("", null, font,null);
        notice.setVisible(false);
        notice.managedProperty().bind(notice.visibleProperty());
        return notice;
    }

    private static Label strip(String text, String title, String font,InputRouter router) {
        var art = new Canvas(0, HEIGHT);
        var body = new Font(font, 14);
        var keyFont = new Font(font, 12);
        var g = art.getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.setTextBaseline(VPos.CENTER);
        // Keep the original Label text for accessibility, input hints and playthroughs.
        var label = new Label("", art);
        label.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        label.setMouseTransparent(true);
        label.setFont(body);
        label.setMinSize(Label.USE_PREF_SIZE, Label.USE_PREF_SIZE);
        label.setMaxSize(Label.USE_PREF_SIZE, Label.USE_PREF_SIZE);
        label.textProperty().addListener((property, before, after) -> paintStrip(art, title, after, body, keyFont,router));
        label.setText(text);
        return label;
    }

    private record Part(String text, int width, boolean key) {}

    private static void paintStrip(Canvas art, String title, String text, Font body, Font keyFont,InputRouter router) {
        if (title == null) {
            var lines = wrapNoticeLines(text, body, MAX_NOTICE_WIDTH - 36);
            if (lines.size() > 1) {
                paintMultiLineNotice(art, lines, body);
                return;
            }
        }
        var parts = new ArrayList<Part>();
        var keys = KEYS.matcher(text);
        int start = 0;
        while (keys.find()) {
            String words = text.substring(start, keys.start()).strip();
            if (!words.isEmpty()) parts.add(new Part(words, measure(body, words), false));
            if (keys.group().equals("WASD")) {
                for (String key : new String[]{"W", "A", "S", "D"}) parts.add(new Part(key, 22, true));
            } else {
                String key = keys.group(1) == null ? "Tab" : keys.group(1);
                parts.add(new Part(key, key.equals("Tab") ? 34 : Math.max(24,measure(keyFont,key)+10), true));
            }
            start = keys.end();
        }
        String tail = text.substring(start).strip();
        if (!tail.isEmpty()) parts.add(new Part(tail, measure(body, tail), false));

        int x = title == null ? 18 : 46 + measure(body, title);
        int width = x + 8;
        for (var part : parts) width += part.width + 6;
        width = (width + 3) & ~3;
        art.setWidth(width);
        art.setHeight(HEIGHT);
        var g = art.getGraphicsContext2D();
        g.clearRect(0, 0, width, HEIGHT);
        frame(g, width, HEIGHT, STEEL, SILVER, title == null ? NOTICE : LINING);
        if (title == null) {
            g.setFill(BRASS);
            g.fillRect(8, 8, 2, 18);
            g.setFill(GOLD);
            g.fillRect(8, 8, 2, 8);
        } else {
            drawDiamond(g, 15, 17, GREEN);
            words(g, title, body, 24, 16, CYAN);
            g.setFill(RULE);
            g.fillRect(x - 12, 8, 2, 18);
            g.setFill(GOLD);
            g.fillRect(10, 2, 20, 2);
            g.fillRect(width - 30, 2, 20, 2);
        }
        Color color = PAPER;
        for (var part : parts) {
            if (part.key) {
                keycap(g, keyFont, part.text, x, 6, part.width, title == null || part.text.equals(router.keyLabel(InputRouter.Action.INTERACT)));
                if (title == null) color = GOLD;
            } else {
                words(g, part.text, body, x, 16, color);
            }
            x += part.width + 6;
        }
    }

    private static ArrayList<String> wrapNoticeLines(String text, Font body, int maxLineWidth) {
        var lines = new ArrayList<String>();
        for (String raw : text.split("\n", -1)) {
            if (raw.isEmpty() || measure(body, raw) <= maxLineWidth) {
                lines.add(raw);
                continue;
            }
            var current = new StringBuilder();
            for (int i = 0; i < raw.length(); i++) {
                char c = raw.charAt(i);
                if (!current.isEmpty() && measure(body, current.toString() + c) > maxLineWidth) {
                    lines.add(current.toString());
                    current.setLength(0);
                }
                current.append(c);
            }
            if (!current.isEmpty()) lines.add(current.toString());
        }
        return lines;
    }

    private static void paintMultiLineNotice(Canvas art, ArrayList<String> lines, Font body) {
        int widest = 0;
        for (String line : lines) widest = Math.max(widest, measure(body, line));
        int width = Math.min(MAX_NOTICE_WIDTH, (18 + widest + 16 + 3) & ~3);
        int height = 14 + lines.size() * LINE_STEP;
        art.setWidth(width);
        art.setHeight(height);
        var g = art.getGraphicsContext2D();
        g.clearRect(0, 0, width, height);
        frame(g, width, height, STEEL, SILVER, NOTICE);
        g.setFill(BRASS);
        g.fillRect(8, 8, 2, height - 16);
        g.setFill(GOLD);
        g.fillRect(8, 8, 2, 8);
        for (int i = 0; i < lines.size(); i++) {
            words(g, lines.get(i), body, 18, 16 + i * LINE_STEP, i == 0 ? GOLD : PAPER);
        }
    }

    static int measure(Font font, String text) {
        var metric = new Text(text);
        metric.setFont(font);
        return 2 * (int) Math.ceil(metric.getLayoutBounds().getWidth() / 2);
    }

    static void frame(GraphicsContext g, int w, int h, Color edge, Color highlight, Color inside) {
        fillOctagon(g, 0, 0, w, h, 8, INK);
        fillOctagon(g, 2, 2, w - 2, h - 2, 6, edge);
        clearOctagon(g, 4, 4, w - 4, h - 4, 4);
        fillOctagon(g, 4, 4, w - 4, h - 4, 4, inside);
        g.setFill(highlight);
        g.fillRect(10, 2, w - 20, 2);
    }

    static void keycap(GraphicsContext g, Font font, String key, int x, int y, int width, boolean primary) {
        fillOctagon(g, x, y, x + width, y + 22, 2, INK);
        g.setFill(primary ? BRASS : BEVEL);
        g.fillRect(x + 2, y + 2, width - 4, 18);
        g.setFill(primary ? GOLD : FACE);
        g.fillRect(x + 2, y + 2, width - 4, 16);
        g.setFill(SPARK);
        g.fillRect(x + 4, y + 2, width - 8, 2);
        g.setFont(font);
        g.setTextAlign(TextAlignment.CENTER);
        g.setFill(INK);
        g.fillText(key, x + width / 2, y + 10);
        g.setTextAlign(TextAlignment.LEFT);
    }

    static void words(GraphicsContext g, String text, Font font, int x, int y, Color color) {
        g.setFont(font);
        g.setFill(INK);
        g.fillText(text, x + 2, y + 2);
        g.setFill(color);
        g.fillText(text, x, y);
    }
}
