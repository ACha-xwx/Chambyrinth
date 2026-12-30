package com.chambyrinth;

import javafx.scene.canvas.Canvas;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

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

    private static final Map<Keepsake, WritableImage> CACHE = new EnumMap<>(Keepsake.class);

    static Image image(Display d) {
        return CACHE.computeIfAbsent(d.key, ignored -> render(d));
    }

    static ImageView sprite(Display d) {
        var view = new ImageView(image(d));
        view.setSmooth(false);
        return view;
    }

    private static WritableImage render(Display d) {
        var buf = new PixelBuffer(d.width, d.height);
        String wood = "#763E2D", brass = "#D58D43", light = "#FFE98B", dark = "#392337";
        switch (d.key) {
            case FLATBREAD -> {
                buf.box(dark, 2, 8, 16, 8);
                buf.box(wood, 0, 9, 20, 5);
                buf.box(brass, 2, 7, 16, 6);
                buf.box("#FFBE52", 4, 5, 12, 7);
                buf.box(light, 5, 5, 10, 2);
                for (int i = 0; i < 3; i++) {
                    buf.box(wood, 5 + 4*i, 8 + i%2, 2, 1);
                    buf.box("#FFF5D0B0", 6 + 4*i, i%2, 1, 2);
                    buf.box("#FFF5D08A", 5 + 4*i, 3, 1, 1);
                }
            }
            case MINI_WINDMILL -> {
                buf.box(dark, 3, 24, 18, 4);
                buf.box(wood, 9, 10, 6, 15);
                buf.box(brass, 10, 12, 2, 13);
                for (int i = 0; i < 5; i++) {
                    double angle = Math.PI * 2 * i / 5;
                    for (int r = 1; r <= 9; r++) {
                        int x = 12 + (int)Math.round(r * Math.sin(angle));
                        int y = 11 - (int)Math.round(r * Math.cos(angle));
                        buf.box(dark, x - 2, y - 2, 5, 5);
                        buf.box(r > 5 ? light : brass, x - 1, y - 1, 3, 3);
                    }
                }
                buf.box(wood, 9, 8, 6, 6);
                buf.box(light, 11, 10, 2, 2);
            }
            case SLEEPING_CHEST -> {
                buf.blit(StoryArt.image("/art/meadow/reward-chests.png"), 0, 0, 36, 36, 0, 0, 24, 24);
                for (int s : new int[]{3, 5}) {
                    int x = s == 3 ? 13 : 18, y = s == 3 ? 5 : 0;
                    buf.box(light, x, y, s, 1);
                    buf.box(light, x, y+s-1, s, 1);
                    for (int i = 1; i < s-1; i++) buf.box(light, x+s-1-i, y+i, 1, 1);
                }
            }
            case MILL_RIBBON -> {
                buf.box(dark, 2, 20, 24, 4);
                buf.box(wood, 11, 4, 6, 17);
                buf.box(brass, 3, 19, 22, 2);
                Image brake = StoryArt.image("/art/story/brake.png");
                buf.blit(brake, 0, 0, (int) Math.round(brake.getWidth()), (int) Math.round(brake.getHeight()), 2, 0, 24, 21);
            }
            case TRI_CRYSTAL_KEY -> {
                buf.box(wood, 1, 22, 30, 4);
                String[] colors = {"#64E6F0", "#C97EFF", "#FFD45E"};
                for (int i = 0; i < 3; i++) {
                    int x = 4 + 8*i, y = i == 1 ? 0 : 5;
                    buf.box(dark, x, y+3, 8, 18-y);
                    buf.box(colors[i], x+1, y+3, 6, 16-y);
                    buf.box(colors[i], x+2, y+1, 4, 4);
                    buf.box("#FFFBD9", x+2, y+4, 1, 5);
                }
                // Crop the key itself out of the cellar scene, leaving the crystal tips visible.
                buf.blit(StoryArt.image("/art/story/cellar-key.png"), 75, 55, 30, 15, 5, 13, 22, 11);
            }
            case DAWN_CREST -> {
                buf.box(dark, 2, 3, 26, 23);
                buf.box(brass, 4, 2, 22, 24);
                buf.box(wood, 6, 4, 18, 20);
                buf.box(light, 10, 6, 10, 8);
                buf.box(light, 8, 9, 14, 5);
                buf.box(brass, 0, 12, 30, 2);
                for (int i = 0; i < 9; i++) buf.box(light, 10 + i%3*4, 15 + i/3*3, 2, 2);
            }
        }
        return buf.toImage();
    }

    /** Pure-CPU pixel rasterizer so keepsake sprites never block the FX thread on Canvas.snapshot(). */
    private static final class PixelBuffer {
        private final int width, height;
        private final int[] pixels;

        PixelBuffer(int width, int height) {
            this.width = width;
            this.height = height;
            this.pixels = new int[width * height];
        }

        void box(String hex, int x, int y, int w, int h) {
            Color c = Color.web(hex);
            int a = (int) Math.round(c.getOpacity() * 255);
            int r = (int) Math.round(c.getRed() * 255);
            int g = (int) Math.round(c.getGreen() * 255);
            int b = (int) Math.round(c.getBlue() * 255);
            int argb = (a << 24) | (r << 16) | (g << 8) | b;
            int x0 = Math.max(0, x), y0 = Math.max(0, y);
            int x1 = Math.min(width, x + w), y1 = Math.min(height, y + h);
            for (int py = y0; py < y1; py++) {
                int row = py * width;
                for (int px = x0; px < x1; px++) {
                    pixels[row + px] = over(argb, pixels[row + px]);
                }
            }
        }

        void blit(Image src, int sx, int sy, int sw, int sh, int dx, int dy, int dw, int dh) {
            if (src == null || sw <= 0 || sh <= 0 || dw <= 0 || dh <= 0) return;
            PixelReader reader = src.getPixelReader();
            if (reader == null) return;
            int iw = (int) Math.round(src.getWidth()), ih = (int) Math.round(src.getHeight());
            if (iw <= 0 || ih <= 0) return;
            for (int py = 0; py < dh; py++) {
                int ty = dy + py;
                if (ty < 0 || ty >= height) continue;
                int srcY = Math.clamp(sy + (py * sh) / dh, 0, ih - 1);
                int row = ty * width;
                for (int px = 0; px < dw; px++) {
                    int tx = dx + px;
                    if (tx < 0 || tx >= width) continue;
                    int srcX = Math.clamp(sx + (px * sw) / dw, 0, iw - 1);
                    int argb = reader.getArgb(srcX, srcY);
                    if ((argb >>> 24) > 0) pixels[row + tx] = over(argb, pixels[row + tx]);
                }
            }
        }

        private static int over(int src, int dst) {
            int sa = (src >>> 24) & 0xFF;
            if (sa == 0) return dst;
            if (sa == 255) return src;
            int da = (dst >>> 24) & 0xFF;
            if (da == 0) return src;
            int invSa = 255 - sa;
            int outA = sa + (da * invSa + 127) / 255;
            if (outA == 0) return 0;
            int sr = (src >>> 16) & 0xFF, sg = (src >>> 8) & 0xFF, sb = src & 0xFF;
            int dr = (dst >>> 16) & 0xFF, dg = (dst >>> 8) & 0xFF, db = dst & 0xFF;
            int outR = Math.min(255, (sr * sa * 255 + dr * da * invSa) / (outA * 255));
            int outG = Math.min(255, (sg * sa * 255 + dg * da * invSa) / (outA * 255));
            int outB = Math.min(255, (sb * sa * 255 + db * da * invSa) / (outA * 255));
            return (outA << 24) | (outR << 16) | (outG << 8) | outB;
        }

        WritableImage toImage() {
            var out = new WritableImage(width, height);
            out.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
            return out;
        }
    }
}
