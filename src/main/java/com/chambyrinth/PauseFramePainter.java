package com.chambyrinth;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;

/** Shared midnight frame, inlays and rules for the pause menus. */
final class PauseFramePainter {
    static final int TITLE_CENTER_Y = 26;

    private static final Color SHADOW = Color.web("#02050C", .56);
    private static final Color INNER_RULE = Color.web("#263E52");
    private static final Color LINING = Color.web("#0C1822", .96);
    private static final Color INK = Color.web("#050A14");
    private static final Color BRASS = Color.web("#D6A03E");
    private static final Color RECESS_EDGE = Color.web("#243C54");
    private static final Color RECESS_FACE = Color.web("#08111B");

    private PauseFramePainter() {}

    static void draw(GraphicsContext g, int width, int height) {
        draw(g, width, height, 92);
    }

    static void draw(GraphicsContext g, int width, int height, int titleHalfWidth) {
        g.setImageSmoothing(false);
        g.clearRect(0, 0, width, height);
        g.save();
        int right = width - 2;
        int bottom = height - 8;
        WorkshopFramePainter.fillOctagon(g, 4, 22, right + 2, bottom + 4, 16, SHADOW);
        WorkshopFramePainter.drawFrame(g, right, bottom, false, INNER_RULE, LINING);
        var glow = new RadialGradient(0, 0, width / 2.0, 88, width * (192.0 / 448),
                false, CycleMethod.NO_CYCLE, new Stop(0, Color.web("#274858", .24)),
                new Stop(.72, Color.web("#274858", .12)), new Stop(1, Color.TRANSPARENT));
        WorkshopFramePainter.fillOctagon(g, 14, 30, right - 12, bottom - 12, 6, glow);
        WorkshopFramePainter.drawOrnaments(g, right, bottom);
        WorkshopFramePainter.drawTitlePlate(g, width / 2, titleHalfWidth, false);
        g.restore();
    }

    static void drawRecessedBox(GraphicsContext g, int x, int y, int width, int height) {
        drawRecessedBox(g, x, y, width, height, RECESS_EDGE);
    }

    static void drawRecessedBox(GraphicsContext g, int x, int y, int width, int height, Color edge) {
        int right = x + width, bottom = y + height;
        WorkshopFramePainter.fillOctagon(g, x, y, right, bottom, 6, INK);
        WorkshopFramePainter.fillOctagon(g, x + 2, y + 2, right - 2, bottom - 2, 4, edge);
        WorkshopFramePainter.fillOctagon(g, x + 4, y + 4, right - 4, bottom - 4, 2, RECESS_FACE);
        g.setFill(BRASS);
        for (int rivetX : new int[]{x + 8, right - 10}) {
            g.fillRect(rivetX, y + 8, 2, 2);
            g.fillRect(rivetX, bottom - 10, 2, 2);
        }
    }

    static void drawVerticalRule(GraphicsContext g, int x, int top, int bottom) {
        g.setFill(INNER_RULE);
        g.fillRect(x, top, 2, bottom - top);
        WorkshopFramePainter.drawDiamond(g, x + 1, top + 1, BRASS);
        WorkshopFramePainter.drawDiamond(g, x + 1, bottom + 1, BRASS);
    }

    static void drawRule(GraphicsContext g, int x, int y, int width) {
        g.setFill(INNER_RULE);
        g.fillRect(x, y, width, 2);
    }

    static void drawSection(GraphicsContext g, int x, int y, int width, int headingWidth, Color accent) {
        WorkshopFramePainter.drawDiamond(g, x + 5, y + 9, accent);
        drawRule(g, x + headingWidth, y + 8, width - headingWidth);
    }
}
