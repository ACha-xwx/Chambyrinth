package com.chambyrinth;

import javafx.geometry.Insets;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.paint.Color;

/** Sculpted 1x world-pixel [E] brass keycap + prism-cyan downward arrow hovering above chests. */
final class ChestInteractCue extends Canvas {
    static final int WIDTH = 15;
    static final int HEIGHT = 22;

    private static final Color INK = Color.web("#050A14");
    private static final Color SPECULAR = Color.web("#FFF8DC");
    private static final Color GOLD = Color.web("#FFE080");
    private static final Color BRASS = Color.web("#D6A03E");
    private static final Color BEVEL = Color.web("#A26A1C");
    private static final Color ICE = Color.web("#DAFDFF");
    private static final Color CYAN = Color.web("#58E6FF");

    private static final String[] KEYCAP = {
            "..KKKKKKKKKKK..",
            ".KHHHHHHHHHHHK.",
            "KHGGGGGGGGGGGHK",
            "KGGGGKKKKKGGGGK",
            "KGGGGKGGGGGGGGK",
            "KGGGGKGGGGGGGGK",
            "KGGGGKKKKGGGGGK",
            "KGGGGKGGGGGGGGK",
            "KGGGGKGGGGGGGGK",
            "KGGGGKKKKKGGGGK",
            "KBBBBBBBBBBBBBK",
            "KRRRRRRRRRRRRRK",
            ".KKKKKKKKKKKKK.",
    };

    private static final String[] ARROW = {
            "...KKKKKKKKK...",
            "...KIIIIIIIK...",
            "....KCCCCCK....",
            ".....KCCCK.....",
            "......KCK......",
            ".......K.......",
    };

    private String key = "E";
    private int lastKeyBob = Integer.MIN_VALUE;
    private int lastArrowBob = Integer.MIN_VALUE;

    ChestInteractCue() {
        super(WIDTH, HEIGHT);
        setMouseTransparent(true);
        getGraphicsContext2D().setImageSmoothing(false);
        paint(0, 0);
    }

    static Label createPrompt(String accessibleText) {
        var cue = new ChestInteractCue();
        var prompt = new Label(accessibleText, cue);
        prompt.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        prompt.setPadding(Insets.EMPTY);
        prompt.setMouseTransparent(true);
        prompt.setOpacity(0);
        prompt.setVisible(false);
        return prompt;
    }

    static Label createPrompt(InputRouter router) {
        var prompt = createPrompt(router.interactHint());
        refresh(prompt,router);
        return prompt;
    }

    static void refresh(Label prompt,InputRouter router) {
        prompt.setText(router.interactHint());
        if (prompt.getGraphic() instanceof ChestInteractCue cue) {
            cue.key = router.keyLabel(InputRouter.Action.INTERACT);
            cue.paint(cue.lastKeyBob,cue.lastArrowBob);
        }
    }

    static void update(Label prompt, double clock) {
        if (prompt.getGraphic() instanceof ChestInteractCue cue) {
            cue.advance(clock);
        }
    }

    void advance(double clock) {
        double phase = Double.isFinite(clock) ? clock * 4.5 : 0;
        int keyBob = Math.sin(phase) > 0.25 ? -1 : 0;
        int arrowBob = Math.sin(phase - 0.8) > 0.35 ? 1 : 0;
        if (keyBob == lastKeyBob && arrowBob == lastArrowBob) return;
        paint(keyBob, arrowBob);
    }

    private void paint(int keyBob, int arrowBob) {
        lastKeyBob = keyBob;
        lastArrowBob = arrowBob;
        GraphicsContext g = getGraphicsContext2D();
        g.clearRect(0, 0, WIDTH, HEIGHT);
        stamp(g, KEYCAP, 1 + keyBob);
        if (!key.equals("E")) {
            g.setFill(GOLD);
            g.fillRect(3,4+keyBob,9,7);
            g.setFill(INK);
            g.setFont(javafx.scene.text.Font.font(ChambyrinthApp.pixelFontFamily,8));
            g.setTextAlign(javafx.scene.text.TextAlignment.CENTER);
            g.setTextBaseline(javafx.geometry.VPos.CENTER);
            g.fillText(key,7.5,7.5+keyBob,10);
        }
        stamp(g, ARROW, 15 + arrowBob);
    }

    private static void stamp(GraphicsContext g, String[] rows, int oy) {
        for (int dy = 0; dy < rows.length; dy++) {
            String row = rows[dy];
            for (int dx = 0; dx < row.length(); dx++) {
                Color color = palette(row.charAt(dx));
                if (color != null) {
                    g.setFill(color);
                    g.fillRect(dx, oy + dy, 1, 1);
                }
            }
        }
    }

    private static Color palette(char ch) {
        return switch (ch) {
            case 'K' -> INK;
            case 'H' -> SPECULAR;
            case 'G' -> GOLD;
            case 'B' -> BRASS;
            case 'R' -> BEVEL;
            case 'I' -> ICE;
            case 'C' -> CYAN;
            default -> null;
        };
    }
}
