package com.chambyrinth;

import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;

import java.util.List;

import static com.chambyrinth.PlayerProfile.Keepsake;
import static com.chambyrinth.PlayerProfile.Keepsake.*;
import static com.chambyrinth.StoryArt.box;

/** Positions are display centres. Only the windmill adds a floor footprint. */
final class HomeKeepsakes {
    static final int REACH = 48;
    record Display(Keepsake key, int x, int y, int width, int height, int depth,
                   String title, String memory, String condition) {
        SolidBounds solid() {
            return key == MINI_WINDMILL ? new SolidBounds(x - 8, y + 4, 16, 10) : null;
        }
    }

    static final List<Display> ALL = List.of(
            new Display(FLATBREAD, -216, 102, 20, 16, 128, "晒谷坪烤饼",
                    "晒谷坪的纸条还沾着麦芒。阿禾把新磨的面烙成饼，特意留了最热的那张。", "到过晒谷坪或完成一次冒险"),
            new Display(MINI_WINDMILL, -4, -132, 24, 28, -118, "迷你五轴风车",
                    "磨坊主的工单折了五折。推一推木轮，五轴院里的水声又响起来了。", "解开五轴场或击败逆流磨偶"),
            new Display(SLEEPING_CHEST, 148, -130, 24, 24, -118, "沉睡小宝箱",
                    "寻宝时，箱盖的一声鼾响露了馅。如今它睡在粮仓边，梦里还抱着金币。", "发现拟态箱或累计开箱十次"),
            new Display(MILL_RIBBON, 76, 106, 28, 24, 118, "磨偶红布",
                    "逆流磨偶停下的那一刻，水声忽然轻了。阿禾系在闸上的红布，还在风里招手。", "击败逆流磨偶"),
            new Display(TRI_CRYSTAL_KEY, 182, 108, 32, 26, 121, "三色结晶与铜钥匙",
                    "失形之心散成三点微光。地窖里那只白骨手，终于松开了紧攥的铜钥匙。", "一周目击败失形之心"),
            new Display(DAWN_CREST, 206, -78, 30, 28, -54, "二周目破晓徽记",
                    "第二次走出长夜，九格黄铜一齐映亮。村口的第一缕晨光，和你一起到了家。", "通关二周目"));

    static Canvas ledger() {
        var book = new Canvas(24, 18);
        var g = book.getGraphicsContext2D();
        g.setImageSmoothing(false);
        box(g, "#422332", 0, 2, 24, 16);
        box(g, "#995339", 1, 2, 22, 14);
        for (int x : new int[]{2, 12}) {
            box(g, "#D39956", x, 1, 10, 14);
            box(g, "#FFE4A0", x, 0, 9, 13);
            for (int i = 0; i < 3; i++) box(g, "#966242", x + 1, 3 + i * 3, 6 - i, 1);
        }
        box(g, "#BF3744", 11, 10, 2, 8);
        return book;
    }

    static ImageView sprite(Display d) {
        var canvas = new Canvas(d.width, d.height);
        var g = canvas.getGraphicsContext2D();
        g.setImageSmoothing(false);
        String wood = "#763E2D", brass = "#D58D43", light = "#FFE98B", dark = "#392337";
        switch (d.key) {
            case FLATBREAD -> {
                box(g, dark, 2, 8, 16, 8);
                box(g, wood, 0, 9, 20, 5);
                box(g, brass, 2, 7, 16, 6);
                box(g, "#FFBE52", 4, 5, 12, 7);
                box(g, light, 5, 5, 10, 2);
                for (int i = 0; i < 3; i++) {
                    box(g, wood, 5 + 4*i, 8 + i%2, 2, 1);
                    box(g, "#FFF5D0B0", 6 + 4*i, i%2, 1, 2);
                    box(g, "#FFF5D08A", 5 + 4*i, 3, 1, 1);
                }
            }
            case MINI_WINDMILL -> {
                box(g, dark, 3, 24, 18, 4);
                box(g, wood, 9, 10, 6, 15);
                box(g, brass, 10, 12, 2, 13);
                for (int i = 0; i < 5; i++) {
                    double angle = Math.PI * 2 * i / 5;
                    for (int r = 1; r <= 9; r++) {
                        int x = 12 + (int)Math.round(r * Math.sin(angle));
                        int y = 11 - (int)Math.round(r * Math.cos(angle));
                        box(g, dark, x - 2, y - 2, 5, 5);
                        box(g, r > 5 ? light : brass, x - 1, y - 1, 3, 3);
                    }
                }
                box(g, wood, 9, 8, 6, 6);
                box(g, light, 11, 10, 2, 2);
            }
            case SLEEPING_CHEST -> {
                g.drawImage(StoryArt.image("/art/meadow/reward-chests.png"), 0, 0, 36, 36, 0, 0, 24, 24);
                for (int s : new int[]{3, 5}) {
                    int x = s == 3 ? 13 : 18, y = s == 3 ? 5 : 0;
                    box(g, light, x, y, s, 1);
                    box(g, light, x, y+s-1, s, 1);
                    for (int i = 1; i < s-1; i++) box(g, light, x+s-1-i, y+i, 1, 1);
                }
            }
            case MILL_RIBBON -> {
                box(g, dark, 2, 20, 24, 4);
                box(g, wood, 11, 4, 6, 17);
                box(g, brass, 3, 19, 22, 2);
                g.drawImage(StoryArt.image("/art/story/brake.png"), 2, 0, 24, 21);
            }
            case TRI_CRYSTAL_KEY -> {
                box(g, wood, 1, 22, 30, 4);
                String[] colors = {"#64E6F0", "#C97EFF", "#FFD45E"};
                for (int i = 0; i < 3; i++) {
                    int x = 4 + 8*i, y = i == 1 ? 0 : 5;
                    box(g, dark, x, y+3, 8, 18-y);
                    box(g, colors[i], x+1, y+3, 6, 16-y);
                    box(g, colors[i], x+2, y+1, 4, 4);
                    box(g, "#FFFBD9", x+2, y+4, 1, 5);
                }
                // Crop the key itself out of the cellar scene, leaving the crystal tips visible.
                g.drawImage(StoryArt.image("/art/story/cellar-key.png"), 75, 55, 30, 15, 5, 13, 22, 11);
            }
            case DAWN_CREST -> {
                box(g, dark, 2, 3, 26, 23);
                box(g, brass, 4, 2, 22, 24);
                box(g, wood, 6, 4, 18, 20);
                box(g, light, 10, 6, 10, 8);
                box(g, light, 8, 9, 14, 5);
                box(g, brass, 0, 12, 30, 2);
                for (int i = 0; i < 9; i++) box(g, light, 10 + i%3*4, 15 + i/3*3, 2, 2);
            }
        }
        var params = new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        var view = new ImageView(canvas.snapshot(params, null));
        view.setSmooth(false);
        return view;
    }
}
