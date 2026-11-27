package com.chambyrinth;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

/** Draws the workshop's Boss-V3-inspired pixel frame beneath its controls. */
final class WorkshopFramePainter {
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
    private static final RadialGradient STAGE_GLOW = new RadialGradient(
            0, 0, 210, 328, 191, false, CycleMethod.NO_CYCLE,
            new Stop(0, Color.web("#376864", .48)),
            new Stop(.52, Color.web("#25504B", .26)),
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

    static void draw(GraphicsContext g, double width, double height, String title, String fontFamily, boolean jackpot) {
        g.setImageSmoothing(false);
        g.clearRect(0, 0, width, height);
        if (width < 300 || height < 170) return;

        g.save();
        int right = gridFloor(width) - PIXEL;
        int bottom = gridFloor(height) - 4;
        drawFrame(g, right, bottom, jackpot);
        drawDivider(g, 428, 104, bottom - 56);
        drawCorners(g, right, bottom);
        drawClasps(g, right, bottom);
        drawTitle(g, gridFloor(width / 2), title, fontFamily, jackpot);
        g.restore();
    }

    static Canvas partBadge(Color accent) {
        Canvas badge = new Canvas(48, 48);
        badge.setMouseTransparent(true);
        GraphicsContext g = badge.getGraphicsContext2D();
        g.setImageSmoothing(false);
        fillOctagon(g, 0, 0, 48, 48, 8, K);
        fillOctagon(g, 2, 2, 46, 46, 6, G);
        fillOctagon(g, 4, 4, 44, 44, 6, N);
        fillOctagon(g, 6, 6, 42, 42, 4, D);
        drawDiamond(g, 24, 4, accent);
        drawDiamond(g, 24, 44, accent);
        drawDiamond(g, 4, 24, accent);
        drawDiamond(g, 44, 24, accent);
        return badge;
    }

    private static void drawFrame(GraphicsContext g, int right, int bottom, boolean jackpot) {
        fillOctagon(g, 2, 18, right, bottom, 16, K);
        fillOctagon(g, 4, 20, right - 2, bottom - 2, 14, jackpot ? JACKPOT_GOLD : G);
        fillOctagon(g, 6, 22, right - 4, bottom - 4, 12, S);
        fillOctagon(g, 8, 24, right - 6, bottom - 6, 10, N);
        fillOctagon(g, 10, 26, right - 8, bottom - 8, 8, D);
        fillOctagon(g, 12, 28, right - 10, bottom - 10, 6, INNER_RULE);
        // Clear the underlying opaque border colors so the velvet retains its specified alpha.
        drawOctagonSpans(g, 14, 30, right - 12, bottom - 12, 6, true);
        fillOctagon(g, 14, 30, right - 12, bottom - 12, 6, V0);

        g.setFill(jackpot ? JACKPOT_GOLD : Y);
        g.fillRect(34, 20, right - 66, PIXEL);
        g.setFill(jackpot ? Y : L);
        g.fillRect(34, 22, right - 66, PIXEL);
        g.setFill(STAGE_GLOW);
        g.fillOval(18, 134, Math.min(384, right - 34), Math.min(388, bottom - 154));
    }

    private static void fillOctagon(
            GraphicsContext g, int left, int top, int right, int bottom, int cut, Color color) {
        g.setFill(color);
        drawOctagonSpans(g, left, top, right, bottom, cut, false);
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

    private static void drawCorners(GraphicsContext g, int right, int bottom) {
        drawMatrix(g, CORNER_FILIGREE, 2, 18, false, false);
        drawMatrix(g, CORNER_FILIGREE, right - 32, 18, true, false);
        drawMatrix(g, CORNER_FILIGREE, 2, bottom - 32, false, true);
        drawMatrix(g, CORNER_FILIGREE, right - 32, bottom - 32, true, true);
    }

    private static void drawClasps(GraphicsContext g, int right, int bottom) {
        int sideY = gridFloor((18 + bottom) / 2.0) - 8;
        drawMatrix(g, CLASP_H, gridFloor((2 + right) / 2.0) - 10, bottom - 8, false, false);
        drawMatrix(g, CLASP_V, 0, sideY, false, false);
        drawMatrix(g, CLASP_V, right - 14, sideY, true, false);
    }

    private static void drawTitle(
            GraphicsContext g, int center, String title, String fontFamily, boolean jackpot) {
        Font font = Font.font(fontFamily, 22);
        Text text = new Text(title);
        text.setFont(font);
        int halfWidth = Math.clamp(gridFloor(Math.ceil(text.getLayoutBounds().getWidth() / 2) + 44), 116, 130);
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

        g.setFont(font);
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.setFill(K);
        g.fillText(title, center + 2, 28, 2 * halfWidth - 60);
        g.setFill(jackpot ? Y : PAPER);
        g.fillText(title, center, 26, 2 * halfWidth - 60);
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

    private static void drawDiamond(GraphicsContext g, int centerX, int centerY, Color color) {
        g.setFill(color);
        g.fillRect(centerX - 1, centerY - 3, PIXEL, 6);
        g.fillRect(centerX - 3, centerY - 1, 6, PIXEL);
    }
}
