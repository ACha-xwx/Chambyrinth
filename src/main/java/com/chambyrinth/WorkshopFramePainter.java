package com.chambyrinth;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.Paint;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

/** Draws the workshop's Boss-V3-inspired pixel frame beneath its controls. */
final class WorkshopFramePainter {
    static final int PART_BADGE_SIZE = 44;

    private static final int PIXEL = 2;
    private static final Color K = Color.web("#050A14");
    private static final Color D = Color.web("#0C161E");
    private static final Color V0 = Color.web("#0F1E22", .97);
    private static final Color INNER_RULE = Color.web("#263E42");
    private static final Color DARK_GOLD = Color.web("#845A20");
    private static final Color G = Color.web("#D6A03E");
    private static final Color Y = Color.web("#FFE080");
    private static final Color JACKPOT_GOLD = Color.web("#FFDA5C");
    private static final Color N = Color.web("#18274C");
    private static final Color S = Color.web("#365280");
    private static final Color M = Color.web("#6E94C6");
    private static final Color L = Color.web("#BADAF8");
    private static final Color W = Color.web("#F4FCFF");
    private static final Color DARK_CRYSTAL = Color.web("#1678A8");
    private static final Color C = Color.web("#58E6FF");
    private static final Color I = Color.web("#DAFDFF");
    private static final Color PAPER = Color.web("#EEF2E8");
    private static final int STAGE_X = 286;
    private static final int STAGE_Y = 318;
    private static final int SHADOW_X = 266;
    private static final int OUTER_RADIUS = 270;
    private static final int INNER_RADIUS = 185;
    private static final RadialGradient STAGE_GLOW = new RadialGradient(
            0, 0, STAGE_X, STAGE_Y, OUTER_RADIUS, false, CycleMethod.NO_CYCLE,
            new Stop(0, Color.web("#3B777B", .66)),
            new Stop(.58, Color.web("#275659", .37)),
            new Stop(1, Color.TRANSPARENT));
    private static final RadialGradient STAGE_WARMTH = new RadialGradient(
            0, 0, STAGE_X, STAGE_Y, INNER_RADIUS, false, CycleMethod.NO_CYCLE,
            new Stop(0, Color.web("#B98039", .29)),
            new Stop(.52, Color.web("#886137", .17)),
            new Stop(1, Color.TRANSPARENT));
    private static final RadialGradient CABINET_SHADOW = new RadialGradient(
            0, 0, .5, .5, .5, true, CycleMethod.NO_CYCLE,
            new Stop(0, Color.web("#040B11", .67)),
            new Stop(.55, Color.web("#040B11", .36)),
            new Stop(1, Color.TRANSPARENT));

    private static final String[] CORNER_FILIGREE = {
            "........KKKKKKKK",
            "......KKYYGGGYWK",
            "....KKYGGggGLLSK",
            "...KYGgKKK.KMSNK",
            "..KYgKKICcK.KSK.",
            ".KYgK.KICCK..KK.",
            ".KGgK.KCCcK.....",
            ".KGGK..KKK......",
            "KYGKK...........",
            "KYGK............",
            "KGGK............",
            "KGLK............",
            "KLMK............",
            "KSMK............",
            "KNSK............",
            "KKKK............"
    };

    private static final String[] WING_SCROLL = {
            "........KKKKKK",
            ".....KKKWWLLSK",
            "...KKWLLMMSSNK",
            "..KWLMKKSSNDK.",
            ".KKMK..KKKKK..",
            "..KK.........."
    };

    private static final String[] MINI_CROWN = {
            "....KK....",
            "...KIK....",
            "..KICcK...",
            "KGYCCcYGK.",
            "KKKKKKKKK."
    };

    private static final String[] CLASP_H = {
            "..KKKKKK..",
            ".KYYGGYYK.",
            "KGKKICcKGK",
            "KGKICCccGK",
            ".KKKccKKK.",
            "...KKKK..."
    };

    private static final String[] CLASP_V = {
            "..KKKK..",
            ".KYYGGK.",
            "KGKKICK.",
            "KGKCCcK.",
            "KGKccCK.",
            "KGKKCKK.",
            ".KGGGGK.",
            "..KKKK.."
    };

    private WorkshopFramePainter() {}

    static void draw(GraphicsContext g, double width, double height, String title, String fontFamily,
                     boolean spinning, boolean jackpot) {
        g.setImageSmoothing(false);
        g.clearRect(0, 0, width, height);
        if (width < 300 || height < 170) return;

        g.save();
        int right = gridFloor(width) - PIXEL;
        int bottom = gridFloor(height) - 4;
        drawFrame(g, right, bottom, jackpot, INNER_RULE, V0);
        drawStage(g, spinning);
        drawDivider(g, 574, 40, bottom - 38);
        drawOrnaments(g, right, bottom);
        drawTitle(g, gridFloor(width / 2), title, fontFamily, jackpot);
        g.restore();
    }

    static Canvas partBadge(Color accent) {
        return partBadge(accent, PART_BADGE_SIZE);
    }

    static Canvas partBadge(Color accent, int size) {
        int center = size / 2;
        Canvas badge = new Canvas(size, size);
        badge.setMouseTransparent(true);
        GraphicsContext g = badge.getGraphicsContext2D();
        g.setImageSmoothing(false);
        fillOctagon(g, 0, 0, size, size, 8, K);
        fillOctagon(g, 2, 2, size - 2, size - 2, 6, accent == null ? S : G);
        fillOctagon(g, 4, 4, size - 4, size - 4, 6, N);
        fillOctagon(g, 6, 6, size - 6, size - 6, 4, D);
        if (accent == null) {
            drawDiamond(g, center, center, S);
            return badge;
        }
        drawDiamond(g, center, 4, accent);
        drawDiamond(g, center, size - 4, accent);
        drawDiamond(g, 4, center, accent);
        drawDiamond(g, size - 4, center, accent);
        return badge;
    }

    static void drawFrame(GraphicsContext g, int right, int bottom, boolean jackpot,
                          Color innerRule, Color lining) {
        fillOctagon(g, 2, 18, right, bottom, 16, K);
        fillOctagon(g, 4, 20, right - 2, bottom - 2, 14, jackpot ? JACKPOT_GOLD : G);
        fillOctagon(g, 6, 22, right - 4, bottom - 4, 12, S);
        fillOctagon(g, 8, 24, right - 6, bottom - 6, 10, N);
        fillOctagon(g, 10, 26, right - 8, bottom - 8, 8, D);
        fillOctagon(g, 12, 28, right - 10, bottom - 10, 6, innerRule);
        // Clear the underlying opaque border colors so the velvet retains its specified alpha.
        clearOctagon(g, 14, 30, right - 12, bottom - 12, 6);
        fillOctagon(g, 14, 30, right - 12, bottom - 12, 6, lining);

        g.setFill(jackpot ? JACKPOT_GOLD : Y);
        g.fillRect(34, 20, right - 66, PIXEL);
        g.setFill(jackpot ? Y : L);
        g.fillRect(34, 22, right - 66, PIXEL);
    }

    private static void drawStage(GraphicsContext g, boolean spinning) {
        g.save();
        g.setGlobalAlpha(spinning ? 1 : .72);
        g.setFill(STAGE_GLOW);
        g.fillRect(STAGE_X - OUTER_RADIUS, STAGE_Y - OUTER_RADIUS, 2 * OUTER_RADIUS, 2 * OUTER_RADIUS);
        g.setFill(STAGE_WARMTH);
        g.fillRect(STAGE_X - INNER_RADIUS, STAGE_Y - INNER_RADIUS, 2 * INNER_RADIUS, 2 * INNER_RADIUS);
        g.restore();
        g.setFill(CABINET_SHADOW);
        int shadowWidth = WorkshopSlotView.WOOD_WIDTH * WorkshopSlotView.SCALE;
        g.fillOval(SHADOW_X - shadowWidth / 2.0, 548, shadowWidth, 42);
    }

    static void fillOctagon(
            GraphicsContext g, int left, int top, int right, int bottom, int cut, Paint paint) {
        g.setFill(paint);
        drawOctagonSpans(g, left, top, right, bottom, cut, false);
    }

    static void clearOctagon(GraphicsContext g, int left, int top, int right, int bottom, int cut) {
        drawOctagonSpans(g, left, top, right, bottom, cut, true);
    }

    private static void drawOctagonSpans(
            GraphicsContext g, int left, int top, int right, int bottom, int cut, boolean clear) {
        for (int offset = 0; offset < cut; offset += PIXEL) {
            int inset = cut - offset;
            octagonSpan(g, left + inset, top + offset, right - left - 2 * inset, PIXEL, clear);
            octagonSpan(g, left + inset, bottom - offset - PIXEL, right - left - 2 * inset, PIXEL, clear);
        }
        octagonSpan(g, left, top + cut, right - left, bottom - top - 2 * cut, clear);
    }

    private static void octagonSpan(GraphicsContext g, int x, int y, int width, int height, boolean clear) {
        if (clear) g.clearRect(x, y, width, height);
        else g.fillRect(x, y, width, height);
    }

    private static void drawDivider(GraphicsContext g, int x, int top, int bottom) {
        g.setFill(INNER_RULE);
        g.fillRect(x - 1, top, PIXEL, bottom - top);
        drawDiamond(g, x, top, G);
        drawDiamond(g, x, bottom, G);
    }

    static void drawOrnaments(GraphicsContext g, int right, int bottom) {
        drawCorners(g, right, bottom);
        drawClasps(g, right, bottom);
    }

    private static void drawCorners(GraphicsContext g, int right, int bottom) {
        drawMatrix(g, CORNER_FILIGREE, 2, 18, false, false);
        drawMatrix(g, CORNER_FILIGREE, right - 32, 18, true, false);
        drawMatrix(g, CORNER_FILIGREE, 2, bottom - 32, false, true);
        drawMatrix(g, CORNER_FILIGREE, right - 32, bottom - 32, true, true);
    }

    private static void drawClasps(GraphicsContext g, int right, int bottom) {
        int sideY = gridFloor((18 + bottom) / 2.0) - 8;
        drawMatrix(g, CLASP_H, gridFloor((2 + right) / 2.0) - 10, bottom - 8, false, false);
        drawSideClasps(g, 0, right - 14, sideY);
    }

    static void drawSideClasps(GraphicsContext g, int leftX, int rightX, int y) {
        drawMatrix(g, CLASP_V, leftX, y, false, false);
        drawMatrix(g, CLASP_V, rightX, y, true, false);
    }

    private static void drawTitle(
            GraphicsContext g, int center, String title, String fontFamily, boolean jackpot) {
        Font font = Font.font(fontFamily, 22);
        Text text = new Text(title);
        text.setFont(font);
        int halfWidth = Math.clamp(gridFloor(Math.ceil(text.getLayoutBounds().getWidth() / 2) + 44), 116, 130);
        drawTitlePlate(g, center, halfWidth, jackpot);

        g.setFont(font);
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.setFill(K);
        g.fillText(title, center + 2, 28, 2 * halfWidth - 60);
        g.setFill(jackpot ? Y : PAPER);
        g.fillText(title, center, 26, 2 * halfWidth - 60);
    }

    static void drawTitlePlate(GraphicsContext g, int center, int halfWidth, boolean jackpot) {
        int left = center - halfWidth;
        int right = center + halfWidth;

        drawMatrix(g, WING_SCROLL, left - 22, 14, false, false);
        drawMatrix(g, WING_SCROLL, right - 6, 14, true, false);
        fillOctagon(g, left, 6, right, 46, 10, K);
        fillOctagon(g, left + 2, 8, right - 2, 44, 8, jackpot ? JACKPOT_GOLD : G);
        fillOctagon(g, left + 4, 10, right - 4, 42, 6, S);
        fillOctagon(g, left + 6, 12, right - 6, 40, 4, D);
        g.setFill(jackpot ? Y : L);
        g.fillRect(left + 12, 10, 2 * halfWidth - 24, PIXEL);

        drawMatrix(g, MINI_CROWN, center - 10, 0, false, false);
        drawDiamond(g, left + 22, 26, C);
        drawDiamond(g, right - 22, 26, C);
    }

    private static int gridFloor(double coordinate) {
        return ((int) coordinate / PIXEL) * PIXEL;
    }

    private static void drawMatrix(
            GraphicsContext g, String[] rows, int x, int y, boolean mirrorX, boolean mirrorY) {
        int rowCount = rows.length;
        int columnCount = rows[0].length();
        for (int row = 0; row < rowCount; row++) {
            int targetRow = mirrorY ? rowCount - 1 - row : row;
            for (int column = 0; column < columnCount; column++) {
                char pixel = rows[row].charAt(column);
                if (pixel == '.') continue;
                Color color = matrixColor(pixel);
                if (color == null) continue;
                int targetColumn = mirrorX ? columnCount - 1 - column : column;
                g.setFill(color);
                g.fillRect(x + targetColumn * PIXEL, y + targetRow * PIXEL, PIXEL, PIXEL);
            }
        }
    }

    private static Color matrixColor(char symbol) {
        return switch (symbol) {
            case 'K' -> K;
            case 'D' -> D;
            case 'g' -> DARK_GOLD;
            case 'G' -> G;
            case 'Y' -> Y;
            case 'c' -> DARK_CRYSTAL;
            case 'C' -> C;
            case 'N' -> N;
            case 'S' -> S;
            case 'M' -> M;
            case 'L' -> L;
            case 'W' -> W;
            case 'I' -> I;
            default -> null;
        };
    }

    static void drawDiamond(GraphicsContext g, int centerX, int centerY, Color color) {
        g.setFill(color);
        g.fillRect(centerX - 1, centerY - 3, PIXEL, 6);
        g.fillRect(centerX - 3, centerY - 1, 6, PIXEL);
    }
}
