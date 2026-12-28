package com.chambyrinth;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import static com.chambyrinth.WorkshopSlotView.*;
import static com.chambyrinth.StoryArt.box;

/** Strategy fittings in cabinet canvas pixels, independent of the moving reels and lamps. */
final class WorkshopBrass {
    private static final String EDGE = "#BC803B", GOLD = "#FFDA78", INK = "#182335";

    static void draw(GraphicsContext g, SlotMachine machine, String font, boolean busy,
                     int heat, int rebatesLeft) {
        var s = machine.strategy;
        g.save();
        g.setTextAlign(TextAlignment.CENTER);
        g.setFont(Font.font(font, 15));
        box(g, EDGE, 314, 18, 194, 65);
        box(g, INK, 317, 21, 188, 59);
        for (int x : new int[]{321, 497}) for (int y : new int[]{24, 72}) box(g, GOLD, x, y, 4, 4);
        g.setFill(Color.web(GOLD));
        g.fillText(s.condition().title + "   " + s.coins() + "G", 411, 37, 166);
        g.setFont(Font.font(font, 13));
        g.setFill(Color.web("#EEF2E8"));
        g.fillText(s.condition() == WorkshopStrategy.Condition.DOUBLE_LINE_REBATE
                ? "双线返券 · 剩 " + rebatesLeft + " 次" : s.condition().effect, 411, 55);
        String lock = s.lockCost() == 0 ? "锁格 " + s.nextLockCost() : "已锁 " + s.lockCost();
        g.fillText(lock + "G    拨轮 " + s.nudgeCost() + "G", 411, 74);
        box(g, EDGE, 428, 130, 72, 120);
        box(g, INK, 431, 133, 66, 114);
        for (int i = 0; i < 10; i++)
            box(g, heat >= (i+1)*10 ? i >= 8 ? GOLD : "#EF7541" : "#394052", 444, 219-i*7, 40, 5);
        g.setFill(Color.web(GOLD));
        g.fillText("炉温", 464, 149);
        g.fillText(heat == 100 ? "百搭就绪" : heat + "%", 464, 241);
        if (!busy && machine.spins() > 0) {
            for (int cell = 0; cell < 9; cell++) if (s.locked(cell)) {
                int x = cellCenterX(cell), y = cellCenterY(cell);
                for (int dx : new int[]{-1,1}) for (int dy : new int[]{-1,1}) {
                    box(g, EDGE, x + dx*32 - 8, y + dy*36 - 3, 16, 6);
                    box(g, GOLD, x + dx*37 - 3, y + dy*32 - 8, 6, 16);
                }
                box(g, INK, x-5, y-42, 10, 8);
                box(g, GOLD, x-3, y-40, 6, 5);
                box(g, EDGE, x-8, y-38, 16, 6);
                box(g, INK, x-1, y-37, 2, 4);
            }
            for (int x : new int[]{92,176,260}) {
                box(g, INK, x+4, 464, 72, 32);
                box(g, EDGE, x+39, 466, 2, 28);
                for (int i = 0; i < 6; i++) {
                    String color = s.canNudge() ? GOLD : "#817366";
                    box(g, color, x+19-i*2, 471+i*3, 2+i*4, 3);
                    box(g, color, x+59-i*2, 486-i*3, 2+i*4, 3);
                }
            }
        }
        g.restore();
    }

    static void wild(GraphicsContext g, int x, int y) {
        for (int i = 0; i < 14; i++) {
            int width = 4 * Math.min(i+1,14-i);
            box(g, "#733623", x+32-width, y+4+i*4, width*2, 4);
            if (width > 4) {
                box(g, GOLD, x+36-width, y+4+i*4, width-4, 4);
                box(g, "#EC9129", x+32, y+4+i*4, width-4, 4);
            }
        }
        box(g, "#FFFCE4", x+30, y+16, 4, 32);
        box(g, "#FFFCE4", x+18, y+30, 28, 4);
        box(g, "#FFFCE4", x+26, y+26, 12, 12);
    }
}
