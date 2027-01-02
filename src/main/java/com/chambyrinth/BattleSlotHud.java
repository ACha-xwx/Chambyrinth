package com.chambyrinth;

import javafx.geometry.VPos;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

/** Single payline. Spinning symbols are decorative, the stopped faces come from the actual roll. */
final class BattleSlotHud extends Group {
    static final int WIDTH = 364, HEIGHT = 232;
    static final int PLAQUE_X = 28, PLAQUE_Y = 152, PLAQUE_W = 308, PLAQUE_H = 56;

    private static final int PIXEL = 2;
    private static final int CENTER_X = WIDTH / 2;
    private static final int TITLE_HALF_WIDTH = 92;
    private static final int REEL_X = 46, REEL_Y = 54, REEL_W = 84, REEL_H = 90, REEL_GAP = 10;
    private static final int REEL_STRIDE = REEL_W + REEL_GAP;
    private static final int REEL_CENTER_Y = REEL_Y + REEL_H / 2;
    private static final int SYMBOL_STRIDE = 82;
    private static final int MEDALLION_SIZE = 44, ICON_SIZE = 32;

    private static final Color INK = Color.web("#050A14");
    private static final Color WELL = Color.web("#09111B");
    private static final Color DRUM_SHADOW = Color.web("#050A14", .48);
    private static final Color STEEL = Color.web("#365280");
    private static final Color DARK_STEEL = Color.web("#263E52");
    private static final Color DARK_BRASS = Color.web("#845A20");
    private static final Color BRASS = Color.web("#D6A03E");
    private static final Color GOLD = Color.web("#FFD27C");
    private static final Color FORGED_GOLD = Color.web("#FFE080");
    private static final Color GLINT = Color.web("#FFF6D0");
    private static final Color ICE_WHITE = Color.web("#E2EEF8");
    private static final Color WHITE = Color.web("#EEF2E8");

    private static final String[] PAYLINE_ARROW = {
            "G...",
            "YG..",
            "WYG.",
            "WYYG",
            "GGg.",
            "Gg..",
            "g..."
    };

    private final Canvas reels = new Canvas(WIDTH, HEIGHT);
    private final Rectangle shade;
    private final Font small, medium, heading;
    private int stopped;

    BattleSlotHud(String font, double width, double height) {
        setManaged(false);
        setMouseTransparent(true);
        small = Font.font(font, 14);
        medium = Font.font(font, 16);
        heading = Font.font(font, 22);
        shade = new Rectangle(width, height, Color.web("#030917", .57));
        reels.relocate((width - reels.getWidth()) / 2, (height - reels.getHeight()) / 2);
        reels.setId("battle-slot-reels");
        getChildren().addAll(shade, reels);
        var g = reels.getGraphicsContext2D();
        g.setTextBaseline(VPos.CENTER);
        g.setImageSmoothing(false);
        shade.setVisible(false);
        reels.setVisible(false);
    }

    void render(BattleSlot slot) {
        boolean rolling = slot.spinning();
        shade.setVisible(rolling);
        reels.setVisible(rolling);
        if (rolling) drawReels(slot);
        else stopped = 0;
    }

    private void drawReels(BattleSlot slot) {
        double elapsed = slot.spinElapsed();
        var roll = slot.roll();
        var prize = roll.prize();
        double[] progress = new double[3];
        for (int i = 0; i < 3; i++) {
            double stop = BattleSlot.STOP_FIRST + i * BattleSlot.STOP_GAP;
            progress[i] = Math.clamp(elapsed / stop, 0, 1);
            if (progress[i] >= 1 && stopped <= i) {
                stopped = i + 1;
                GameSound.REEL_LATCH.play();
            }
        }
        boolean settled = stopped == 3;
        boolean tripleMatch = settled && prize != BattleSlot.Result.MIXED;
        String caption = settled ? prize.title + (prize == BattleSlot.Result.MIXED ? "保底" : "三连") : "摇奖中";

        var g = reels.getGraphicsContext2D();
        PauseFramePainter.draw(g, WIDTH, HEIGHT, TITLE_HALF_WIDTH);
        g.setTextAlign(TextAlignment.CENTER);
        g.setFont(heading);
        drawShadowText(g, "绝境老虎机", CENTER_X, PauseFramePainter.TITLE_CENTER_Y, 2,
                tripleMatch ? FORGED_GOLD : GOLD, TITLE_HALF_WIDTH * 2 - 60);

        drawPaylineGuides(g, tripleMatch);

        for (int i = 0; i < 3; i++) {
            int x = REEL_X + i * REEL_STRIDE;
            double t = progress[i];
            boolean latched = t >= 1;
            var face = roll.reel(i);
            var color = Color.web(face.theme.color);
            PauseFramePainter.drawRecessedBox(g, x, REEL_Y, REEL_W, REEL_H, latched ? color : STEEL);

            g.save();
            g.beginPath();
            g.rect(x + 4, REEL_Y + 4, REEL_W - 8, REEL_H - 8);
            g.clip();
            double pos = (6 + 2 * i) * Math.pow(1 - t, 1.5);
            int whole = (int) pos;
            for (int j = 0; j < 2; j++) {
                int cy = REEL_CENTER_Y + (int) Math.round((j - pos + whole) * SYMBOL_STRIDE);
                var symbol = BattleSlot.SYMBOLS.get(Math.floorMod(face.ordinal() + whole - j, 4));
                drawSymbol(g, x + REEL_W / 2, cy, symbol);
            }
            drawDrumShadows(g, x);
            g.restore();

            if (latched) drawLatchedTrim(g, x, color, tripleMatch);
        }

        if (tripleMatch) drawCornerSparkles(g);
        drawResultPlaque(g, elapsed, prize, caption, settled, tripleMatch);

        reels.setAccessibleText(settled
                ? roll.left().title + " / " + roll.center().title + " / " + roll.right().title + "  " + caption + "  " + prize.effect
                : "绝境老虎机摇奖中");
    }

    private void drawSymbol(GraphicsContext g, int cx, int cy, BattleSlot.Result symbol) {
        var themeColor = Color.web(symbol.theme.color);
        int mx = cx - MEDALLION_SIZE / 2;
        int my = cy - 31;
        WorkshopFramePainter.fillOctagon(g, mx, my, mx + MEDALLION_SIZE, my + MEDALLION_SIZE, 6, INK);
        WorkshopFramePainter.fillOctagon(g, mx + 2, my + 2, mx + MEDALLION_SIZE - 2, my + MEDALLION_SIZE - 2, 4, themeColor);
        WorkshopFramePainter.fillOctagon(g, mx + 4, my + 4, mx + MEDALLION_SIZE - 4, my + MEDALLION_SIZE - 4, 2, WELL);
        g.setFill(themeColor.interpolate(WHITE, .4));
        g.fillRect(mx + 6, my + 2, MEDALLION_SIZE - 12, PIXEL);
        // ModArt theme icons are native 16x16; render at exact 2x inside the framed medallion.
        g.drawImage(ModArt.themeIcon(symbol.theme), mx + 6, my + 6, ICON_SIZE, ICON_SIZE);
        g.setFont(small);
        drawShadowText(g, symbol.title, cx, cy + 24, 1, themeColor, 0);
    }

    private static void drawDrumShadows(GraphicsContext g, int x) {
        g.setFill(DRUM_SHADOW);
        g.fillRect(x + 6, REEL_Y + 4, REEL_W - 12, PIXEL);
        g.fillRect(x + 4, REEL_Y + 6, REEL_W - 8, 6);
        g.fillRect(x + 4, REEL_Y + REEL_H - 12, REEL_W - 8, 6);
        g.fillRect(x + 6, REEL_Y + REEL_H - 6, REEL_W - 12, PIXEL);
    }

    private static void drawLatchedTrim(GraphicsContext g, int x, Color color, boolean tripleMatch) {
        int right = x + REEL_W, bottom = REEL_Y + REEL_H;
        g.setFill(tripleMatch ? FORGED_GOLD : color.interpolate(WHITE, .35));
        g.fillRect(x + 6, REEL_Y + 6, 4, PIXEL);
        g.fillRect(x + 6, REEL_Y + 8, PIXEL, PIXEL);
        g.fillRect(right - 10, REEL_Y + 6, 4, PIXEL);
        g.fillRect(right - 8, REEL_Y + 8, PIXEL, PIXEL);
        g.fillRect(x + 6, bottom - 8, 4, PIXEL);
        g.fillRect(x + 6, bottom - 10, PIXEL, PIXEL);
        g.fillRect(right - 10, bottom - 8, 4, PIXEL);
        g.fillRect(right - 8, bottom - 10, PIXEL, PIXEL);
        if (tripleMatch) {
            g.setFill(FORGED_GOLD);
            g.fillRect(x + 8, REEL_Y + 2, REEL_W - 16, PIXEL);
            g.fillRect(x + 2, REEL_CENTER_Y - 3, PIXEL, 6);
            g.fillRect(right - 4, REEL_CENTER_Y - 3, PIXEL, 6);
        }
    }

    private static void drawPaylineGuides(GraphicsContext g, boolean lit) {
        int barY = REEL_CENTER_Y - 1;
        if (lit) {
            int[] starts = {42, REEL_X + REEL_W, REEL_X + REEL_STRIDE + REEL_W, REEL_X + 2 * REEL_STRIDE + REEL_W};
            int[] widths = {4, REEL_GAP, REEL_GAP, 4};
            for (int i = 0; i < starts.length; i++) {
                g.setFill(INK);
                g.fillRect(starts[i], barY + PIXEL, widths[i], PIXEL);
                g.setFill(FORGED_GOLD);
                g.fillRect(starts[i], barY, widths[i], PIXEL);
            }
        } else {
            for (int gapX : new int[]{REEL_X + REEL_W, REEL_X + REEL_STRIDE + REEL_W}) {
                g.setFill(DARK_STEEL);
                g.fillRect(gapX + 2, barY, REEL_GAP - 4, PIXEL);
                g.setFill(BRASS);
                g.fillRect(gapX + 4, barY, PIXEL, PIXEL);
            }
        }
        drawPaylineArrow(g, 34, REEL_CENTER_Y - 7, false, lit);
        drawPaylineArrow(g, 322, REEL_CENTER_Y - 7, true, lit);
    }

    private static void drawPaylineArrow(GraphicsContext g, int x, int y, boolean mirrorX, boolean lit) {
        int cols = PAYLINE_ARROW[0].length();
        for (int row = 0; row < PAYLINE_ARROW.length; row++) {
            for (int col = 0; col < cols; col++) {
                if (PAYLINE_ARROW[row].charAt(col) == '.') continue;
                int px = x + (mirrorX ? cols - 1 - col : col) * PIXEL;
                g.setFill(INK);
                g.fillRect(px, y + row * PIXEL + PIXEL, PIXEL, PIXEL);
            }
        }
        for (int row = 0; row < PAYLINE_ARROW.length; row++) {
            for (int col = 0; col < cols; col++) {
                char cell = PAYLINE_ARROW[row].charAt(col);
                if (cell == '.') continue;
                int px = x + (mirrorX ? cols - 1 - col : col) * PIXEL;
                g.setFill(arrowColor(cell, lit));
                g.fillRect(px, y + row * PIXEL, PIXEL, PIXEL);
            }
        }
    }

    private static Color arrowColor(char cell, boolean lit) {
        return switch (cell) {
            case 'W' -> lit ? WHITE : GLINT;
            case 'Y' -> lit ? GLINT : FORGED_GOLD;
            case 'G' -> lit ? FORGED_GOLD : BRASS;
            default -> lit ? BRASS : DARK_BRASS;
        };
    }

    private static void drawCornerSparkles(GraphicsContext g) {
        for (int sx : new int[]{36, WIDTH - 36}) {
            for (int sy : new int[]{56, 142}) {
                WorkshopFramePainter.drawDiamond(g, sx, sy, BRASS);
                g.setFill(FORGED_GOLD);
                g.fillRect(sx - 1, sy - 1, PIXEL, PIXEL);
            }
        }
    }

    private void drawResultPlaque(GraphicsContext g, double elapsed, BattleSlot.Result prize,
                                  String caption, boolean settled, boolean tripleMatch) {
        PauseFramePainter.drawRecessedBox(g, PLAQUE_X, PLAQUE_Y, PLAQUE_W, PLAQUE_H,
                tripleMatch ? FORGED_GOLD : STEEL);
        if (!settled) {
            g.setFont(medium);
            drawShadowText(g, caption, CENTER_X, 170, 1, ICE_WHITE, 0);
            int pulse = ((int) (elapsed * 10)) & 1;
            for (int i = 0; i < 3; i++) {
                int px = CENTER_X + (i - 1) * 16;
                Color pip = i < stopped ? FORGED_GOLD : i == stopped && pulse == 0 ? BRASS : DARK_STEEL;
                WorkshopFramePainter.drawDiamond(g, px, 190, INK);
                WorkshopFramePainter.drawDiamond(g, px, 188, pip);
                if (i < stopped) {
                    g.setFill(GLINT);
                    g.fillRect(px - 1, 187, PIXEL, PIXEL);
                }
            }
            return;
        }
        g.setFont(medium);
        drawShadowText(g, caption, CENTER_X, 169, 1, tripleMatch ? FORGED_GOLD : ICE_WHITE, 0);
        g.setFont(small);
        drawShadowText(g, prize.effect, CENTER_X, 192, 1, WHITE, 284);
    }

    private static void drawShadowText(GraphicsContext g, String text, double x, double y,
                                       int shadow, Color fill, double maxWidth) {
        g.setFill(INK);
        if (maxWidth > 0) g.fillText(text, x + shadow, y + shadow, maxWidth);
        else g.fillText(text, x + shadow, y + shadow);
        g.setFill(fill);
        if (maxWidth > 0) g.fillText(text, x, y, maxWidth);
        else g.fillText(text, x, y);
    }
}
