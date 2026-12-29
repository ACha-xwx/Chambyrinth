package com.chambyrinth;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import static com.chambyrinth.WorkshopSlotView.*;
import static com.chambyrinth.StoryArt.box;

/** Strategy fittings in cabinet canvas pixels, independent of the moving reels and lamps. */
final class WorkshopBrass {
    private static final String OUTLINE = "#050A14";
    private static final String BRASS_DARK = "#6C461D", BRASS = "#BC803B", BRASS_LIT = "#D6A03E";
    private static final String GOLD = "#FFE080", GOLD_HOT = "#FFF6C8";
    private static final String PLATE = "#101A28", TUBE = "#09111B", RULE = "#25374D";
    private static final String STEEL_DARK = "#243140", STEEL = "#5E6872", STEEL_LIT = "#94A0AC";
    private static final String PAPER = "#EEF2E8", COOL = "#CFE2F0", CYAN = "#58E6FF";
    private static final String MUTED_BG = "#0E1722", MUTED_BORDER = "#3A4B5E", MUTED_ARROW = "#5A697A";

    static void draw(GraphicsContext g, SlotMachine machine, String font, boolean busy,
                     int heat, int rebatesLeft) {
        draw(g, machine, font, busy, heat, rebatesLeft, -1, -1);
    }

    static void draw(GraphicsContext g, SlotMachine machine, String font, boolean busy,
                     int heat, int rebatesLeft, int hoveredCell, int hoveredNudge) {
        var s = machine.strategy;
        g.save();
        g.setImageSmoothing(false);
        g.setTextAlign(TextAlignment.CENTER);
        drawPlaque(g, s, font, rebatesLeft);
        drawHeatGauge(g, font, heat);
        if (!busy && machine.spins() > 0) {
            drawCellHoverAndLocks(g, s, hoveredCell);
            drawNudges(g, s, hoveredNudge);
        }
        g.restore();
    }

    private static void drawPlaque(GraphicsContext g, WorkshopStrategy s, String font, int rebatesLeft) {
        // Seated cleanly on the cabinet's right crossbeam shoulder (x=366..510, y=26..86):
        // clears modal title banner (y<=23), right rope (x<=360), wheat crown (x<=348), and divider (x=524).
        stanchion(g, 394, 84, 8);
        stanchion(g, 418, 84, 8);

        frame(g, 366, 26, 144, 60, GOLD, BRASS, BRASS_DARK, PLATE);
        box(g, TUBE, 370, 30, 136, 2);
        for (int rx : new int[]{372, 500}) for (int ry : new int[]{32, 76}) rivet(g, rx, ry);

        g.setFont(Font.font(font, 13));
        shadowText(g, s.condition().title + "  " + s.coins() + "G", 438, 41, 122, GOLD);
        box(g, RULE, 376, 46, 124, 2);
        box(g, BRASS, 436, 46, 4, 2);

        g.setFont(Font.font(font, 12));
        String effect = s.condition() == WorkshopStrategy.Condition.DOUBLE_LINE_REBATE
                ? "双线返券 · 剩" + rebatesLeft + "次" : s.condition().effect;
        shadowText(g, effect, 438, 60, 128, PAPER);
        String lock = s.lockCost() == 0 ? "锁" + s.nextLockCost() : "已锁" + s.lockCost();
        shadowText(g, lock + "G · 拨" + s.nudgeCost() + "G", 438, 75, 128, COOL);
    }

    private static void drawHeatGauge(GraphicsContext g, String font, int heat) {
        // Twin iron-brass pipe brackets linking the furnace gauge to the right cabinet wall.
        pipeBracket(g, 152);
        pipeBracket(g, 214);

        boolean full = heat == 100;
        frame(g, 426, 126, 82, 128, full ? GOLD_HOT : GOLD, full ? GOLD : BRASS,
                full ? BRASS_LIT : BRASS_DARK, PLATE);
        if (full) {
            for (int cx : new int[]{428, 502}) for (int cy : new int[]{128, 248}) box(g, GOLD_HOT, cx, cy, 4, 4);
        } else {
            for (int rx : new int[]{432, 500}) for (int ry : new int[]{132, 246}) box(g, BRASS_LIT, rx, ry, 2, 2);
        }

        g.setFont(Font.font(font, 13));
        shadowText(g, "炉温", 467, 144, 66, full ? GOLD_HOT : GOLD);

        // Recessed dark tube housing the 10 furnace segments.
        box(g, RULE, 441, 149, 52, 78);
        box(g, OUTLINE, 443, 151, 48, 74);
        box(g, TUBE, 445, 153, 44, 70);
        box(g, BRASS, 438, 187, 3, 2);
        box(g, BRASS, 493, 187, 3, 2);

        for (int i = 0; i < 10; i++) {
            int sy = 217 - i * 7;
            if (heat >= (i + 1) * 10) {
                boolean topBand = i >= 8 || (full && i >= 6);
                String body = topBand ? "#E8A92C" : i >= 5 ? "#E4782C" : "#D65630";
                String top = topBand ? GOLD : i >= 5 ? "#FFB454" : "#F48A56";
                String glint = topBand ? GOLD_HOT : "#FFE6BA";
                box(g, body, 447, sy, 40, 5);
                box(g, top, 447, sy, 40, 2);
                box(g, glint, 450, sy, 6, 2);
            } else {
                box(g, "#1D2838", 447, sy, 40, 5);
                box(g, "#28374C", 447, sy, 40, 1);
            }
        }

        if (full) {
            box(g, OUTLINE, 431, 228, 72, 20);
            box(g, GOLD, 432, 229, 70, 18);
            box(g, "#4A2E10", 434, 231, 66, 14);
            box(g, "#754A18", 434, 231, 66, 2);
            g.setFont(Font.font(font, 12));
            shadowText(g, "百搭就绪", 467, 242, 62, GOLD_HOT);
        } else {
            g.setFont(Font.font(font, 13));
            shadowText(g, heat + "%", 467, 243, 64, GOLD);
        }
    }

    private static void drawCellHoverAndLocks(GraphicsContext g, WorkshopStrategy s, int hoveredCell) {
        int lockedCount = 0;
        for (int i = 0; i < 9; i++) if (s.locked(i)) lockedCount++;

        if (hoveredCell >= 0 && !s.locked(hoveredCell)) {
            int x = cellCenterX(hoveredCell), y = cellCenterY(hoveredCell);
            boolean lockable = lockedCount < 3;
            String color = lockable ? CYAN : "#6E859E";
            for (int dx : new int[]{-1, 1}) for (int dy : new int[]{-1, 1}) {
                int cx = x + dx * 36, cy = y + dy * 36;
                int hx = dx < 0 ? cx - 2 : cx - 12, hy = dy < 0 ? cy - 2 : cy - 4;
                int vx = dx < 0 ? cx - 2 : cx - 4, vy = dy < 0 ? cy - 2 : cy - 12;
                box(g, OUTLINE, hx, hy, 14, 6);
                box(g, OUTLINE, vx, vy, 6, 14);
                box(g, color, hx + 2, hy + 2, 10, 2);
                box(g, color, vx + 2, vy + 2, 2, 10);
                if (lockable) box(g, GOLD, dx < 0 ? cx : cx - 2, dy < 0 ? cy : cy - 2, 2, 2);
            }
        }

        for (int cell = 0; cell < 9; cell++) {
            if (!s.locked(cell)) continue;
            int x = cellCenterX(cell), y = cellCenterY(cell);
            boolean hot = cell == hoveredCell;
            String hi = hot ? GOLD_HOT : GOLD;
            String mid = hot ? BRASS_LIT : BRASS;
            for (int dx : new int[]{-1, 1}) for (int dy : new int[]{-1, 1}) {
                int cx = x + dx * 38, cy = y + dy * 38;
                int hx = dx < 0 ? cx - 2 : cx - 16, hy = dy < 0 ? cy - 2 : cy - 6;
                int vx = dx < 0 ? cx - 2 : cx - 6, vy = dy < 0 ? cy - 2 : cy - 16;
                box(g, OUTLINE, hx, hy, 18, 8);
                box(g, OUTLINE, vx, vy, 8, 18);
                box(g, mid, hx + 2, hy + 2, 14, 4);
                box(g, mid, vx + 2, vy + 2, 4, 14);
                box(g, hi, hx + 2, hy + 2, 14, 2);
                box(g, hi, vx + 2, vy + 2, 2, 14);
                box(g, BRASS_DARK, hx + 2, hy + 4, 14, 2);
                box(g, hi, dx < 0 ? cx : cx - 4, dy < 0 ? cy : cy - 4, 4, 4);
            }
            // Padlock with crisp 2px ink outline.
            box(g, OUTLINE, x - 7, y - 46, 14, 9);
            box(g, hot ? GOLD_HOT : STEEL_LIT, x - 5, y - 44, 10, 7);
            box(g, OUTLINE, x - 3, y - 42, 6, 5);
            box(g, PLATE, x - 2, y - 41, 4, 4);
            box(g, OUTLINE, x - 10, y - 39, 20, 12);
            box(g, mid, x - 8, y - 37, 16, 8);
            box(g, hi, x - 8, y - 37, 16, 2);
            box(g, BRASS_DARK, x - 8, y - 31, 16, 2);
            box(g, OUTLINE, x - 2, y - 35, 4, 2);
            box(g, OUTLINE, x - 1, y - 33, 2, 3);
        }
    }

    private static void drawNudges(GraphicsContext g, WorkshopStrategy s, int hoveredNudge) {
        boolean enabled = s.canNudge();
        for (int col = 0; col < 3; col++) {
            int x = 92 + col * 84;
            box(g, OUTLINE, x + 2, 462, 76, 36);
            for (int half = 0; half < 2; half++) {
                int bx = half == 0 ? x + 4 : x + 41;
                int by = 464, bw = 35, bh = 32;
                boolean hot = enabled && hoveredNudge == col * 2 + half;
                if (hot) {
                    box(g, GOLD, bx, by, bw, bh);
                    box(g, "#26424E", bx + 2, by + 2, bw - 4, bh - 4);
                    box(g, "#396172", bx + 2, by + 2, bw - 4, 2);
                } else if (enabled) {
                    box(g, BRASS, bx, by, bw, bh);
                    box(g, GOLD, bx, by, bw, 2);
                    box(g, BRASS_LIT, bx, by, 2, bh);
                    box(g, BRASS_DARK, bx, by + bh - 2, bw, 2);
                    box(g, BRASS_DARK, bx + bw - 2, by, 2, bh);
                    box(g, "#152534", bx + 2, by + 2, bw - 4, bh - 4);
                } else {
                    box(g, "#2B3A4C", bx, by, bw, bh);
                    box(g, MUTED_BORDER, bx, by, bw, 2);
                    box(g, "#18222E", bx, by + bh - 2, bw, 2);
                    box(g, MUTED_BG, bx + 2, by + 2, bw - 4, bh - 4);
                }
                int cx = bx + 17;
                String arrow = hot ? GOLD_HOT : enabled ? GOLD : MUTED_ARROW;
                for (int i = 0; i < 6; i++) {
                    int aw = 2 + i * 4;
                    int ay = half == 0 ? 474 + i * 2 : 484 - i * 2;
                    box(g, OUTLINE, cx - aw / 2, ay + 2, aw, 2);
                }
                for (int i = 0; i < 6; i++) {
                    int aw = 2 + i * 4;
                    int ay = half == 0 ? 474 + i * 2 : 484 - i * 2;
                    box(g, arrow, cx - aw / 2, ay, aw, 2);
                }
                if (enabled) {
                    if (half == 0) box(g, GOLD_HOT, cx - 1, 474, 2, 2);
                    else box(g, GOLD_HOT, cx - 11, 474, 22, 2);
                }
            }
        }
    }

    private static void frame(GraphicsContext g, int x, int y, int w, int h,
                              String topShine, String mid, String shade, String face) {
        box(g, OUTLINE, x, y, w, h);
        box(g, mid, x + 2, y + 2, w - 4, h - 4);
        box(g, topShine, x + 2, y + 2, w - 4, 2);
        box(g, topShine, x + 2, y + 2, 2, h - 4);
        box(g, shade, x + 2, y + h - 4, w - 4, 2);
        box(g, shade, x + w - 4, y + 2, 2, h - 4);
        box(g, face, x + 4, y + 4, w - 8, h - 8);
    }

    private static void rivet(GraphicsContext g, int x, int y) {
        box(g, BRASS_DARK, x, y, 4, 4);
        box(g, BRASS, x, y, 2, 4);
        box(g, GOLD, x, y, 2, 2);
    }

    private static void stanchion(GraphicsContext g, int x, int y, int height) {
        box(g, OUTLINE, x, y, 12, height);
        box(g, STEEL, x + 2, y + 2, 8, height - 4);
        box(g, STEEL_LIT, x + 2, y + 2, 2, height - 4);
        box(g, BRASS_LIT, x + 4, y + height - 8, 4, 4);
    }

    private static void pipeBracket(GraphicsContext g, int py) {
        box(g, OUTLINE, 412, py - 2, 8, 14);
        box(g, STEEL, 414, py, 4, 10);
        box(g, STEEL_LIT, 414, py, 4, 2);
        box(g, GOLD, 415, py + 4, 2, 2);
        box(g, OUTLINE, 418, py, 12, 10);
        box(g, STEEL_DARK, 420, py + 2, 10, 6);
        box(g, STEEL_LIT, 420, py + 2, 10, 2);
        box(g, STEEL, 420, py + 4, 10, 2);
        box(g, BRASS_LIT, 424, py + 2, 2, 6);
    }

    private static void shadowText(GraphicsContext g, String text, double x, double y,
                                   double maxWidth, String color) {
        g.setFill(Color.web(OUTLINE));
        g.fillText(text, x + 1, y + 1, maxWidth);
        g.setFill(Color.web(color));
        g.fillText(text, x, y, maxWidth);
    }

    static void wild(GraphicsContext g, int x, int y) {
        for (int i = 0; i < 14; i++) {
            int width = 4 * Math.min(i + 1, 14 - i);
            box(g, "#733623", x + 32 - width, y + 4 + i * 4, width * 2, 4);
            if (width > 4) {
                box(g, GOLD, x + 36 - width, y + 4 + i * 4, width - 4, 4);
                box(g, "#EC9129", x + 32, y + 4 + i * 4, width - 4, 4);
            }
        }
        box(g, "#FFFCE4", x + 30, y + 16, 4, 32);
        box(g, "#FFFCE4", x + 18, y + 30, 28, 4);
        box(g, "#FFFCE4", x + 26, y + 26, 12, 12);
    }
}
