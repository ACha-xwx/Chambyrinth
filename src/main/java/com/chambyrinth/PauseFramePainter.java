package com.chambyrinth;

import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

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
    private static final Color KEYCAP_RIM = Color.web("#3C5C84");
    private static final Color KEYCAP_FACE = Color.web("#152538");
    private static final Color KEYCAP_SHADOW = Color.web("#0A1320");
    private static final Color KEYCAP_HI = Color.web("#7BA2CC");
    private static final Color GOLD_HI = Color.web("#FFE080");
    private static final Color CUE_TEXT = Color.web("#D6E8F8");
    private static final Color WHITE = Color.web("#FFFFFF");
    private static final double[] HALO_WEIGHTS = {0.04, 0.06, 0.09, 0.12};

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

    static int measureText(String text, Font font) {
        var measure = new Text(text);
        measure.setFont(font);
        return (int) Math.ceil(measure.getLayoutBounds().getWidth());
    }

    static int evenCeil(int value) {
        return (value + 1) / 2 * 2;
    }

    /** Crisp 2px forged keycap pill; returns the pixel width drawn. */
    static int drawKeyCap(GraphicsContext g, String key, String fontFamily, int x, int y) {
        var font = Font.font(fontFamily, 13);
        int textW = measureText(key, font);
        int w = Math.max(34, evenCeil(textW + 18));
        int h = 24;
        g.save();
        g.setImageSmoothing(false);
        WorkshopFramePainter.fillOctagon(g, x, y, x + w, y + h, 4, INK);
        WorkshopFramePainter.fillOctagon(g, x + 2, y + 2, x + w - 2, y + h - 2, 2, KEYCAP_RIM);
        g.setFill(KEYCAP_FACE);
        g.fillRect(x + 4, y + 4, w - 8, h - 10);
        g.setFill(KEYCAP_SHADOW);
        g.fillRect(x + 4, y + h - 6, w - 8, 2);
        g.setFill(KEYCAP_HI);
        g.fillRect(x + 4, y + 2, w - 8, 2);
        g.setFont(font);
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.setFill(INK);
        g.fillText(key, x + w / 2.0 + 1, y + h / 2.0);
        g.setFill(GOLD_HI);
        g.fillText(key, x + w / 2.0, y + h / 2.0 - 1);
        g.restore();
        return w;
    }

    /** Measures the exact horizontal advance of `drawKeyCue` without drawing. */
    static int measureKeyCue(String key, String caption, String fontFamily) {
        int capW = Math.max(34, evenCeil(measureText(key, Font.font(fontFamily, 13)) + 18));
        int textW = measureText(caption, Font.font(fontFamily, 14));
        return capW + 8 + textW;
    }

    /** Draws `[key] caption` on the 2px grid and returns total horizontal advance. */
    static int drawKeyCue(GraphicsContext g, String key, String caption, String fontFamily, int x, int y) {
        int capW = drawKeyCap(g, key, fontFamily, x, y);
        var font = Font.font(fontFamily, 14);
        int textW = measureText(caption, font);
        g.save();
        g.setFont(font);
        g.setTextAlign(TextAlignment.LEFT);
        g.setTextBaseline(VPos.CENTER);
        g.setFill(INK);
        g.fillText(caption, x + capW + 9, y + 13);
        g.setFill(CUE_TEXT);
        g.fillText(caption, x + capW + 8, y + 12);
        g.restore();
        return capW + 8 + textW;
    }

    /** Framed specimen bay with subtle radial spotlight, top glint, grounded shadow and brass rivets. */
    static void drawPortraitBay(GraphicsContext g, int x, int y, int width, int height,
                                Color rim, Color glowColor, boolean bossCrown) {
        drawRecessedBox(g, x, y, width, height, rim);
        g.save();
        g.setImageSmoothing(false);
        var glow = new RadialGradient(0, 0, x + width / 2.0, y + height * 0.42,
                Math.max(width, height) * 0.56, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.color(glowColor.getRed(), glowColor.getGreen(), glowColor.getBlue(), .24)),
                new Stop(.68, Color.color(glowColor.getRed(), glowColor.getGreen(), glowColor.getBlue(), .08)),
                new Stop(1, Color.TRANSPARENT));
        g.setFill(glow);
        g.fillRect(x + 4, y + 4, width - 8, height - 8);
        g.setFill(Color.color(glowColor.getRed(), glowColor.getGreen(), glowColor.getBlue(), .38));
        g.fillRect(x + 12, y + 4, Math.max(0, width - 24), 2);
        // Subtle grounded pedestal floor band near the bottom of the bay.
        int floorY = y + height - 14;
        if (height >= 56) {
            g.setFill(Color.web("#050B14", .72));
            g.fillOval(x + width * 0.16, floorY - 2, width * 0.68, 10);
            g.setFill(Color.web("#1C2F44", .65));
            g.fillRect(x + 10, floorY + 6, Math.max(0, width - 20), 2);
        }
        if (bossCrown) {
            int cx = x + width / 2;
            g.setFill(INK);
            g.fillRect(cx - 10, y - 2, 20, 8);
            g.setFill(Color.web("#FFE080"));
            g.fillRect(cx - 8, y, 2, 4);
            g.fillRect(cx - 1, y - 2, 2, 6);
            g.fillRect(cx + 6, y, 2, 4);
            g.setFill(BRASS);
            g.fillRect(cx - 8, y + 4, 16, 2);
            g.setFill(Color.web("#FF6B84"));
            g.fillRect(cx - 1, y + 2, 2, 2);
        }
        g.restore();
    }

    /** Right-aligned crisp 2px pixel badge pill; returns its left X coordinate. */
    static int drawTagPill(GraphicsContext g, String text, String fontFamily, int rightX, int y,
                           Color face, Color rim, Color textColor) {
        var font = Font.font(fontFamily, 12);
        int w = evenCeil(measureText(text, font) + 14);
        int h = 20;
        int x = rightX - w;
        g.save();
        g.setImageSmoothing(false);
        WorkshopFramePainter.fillOctagon(g, x, y, x + w, y + h, 4, INK);
        WorkshopFramePainter.fillOctagon(g, x + 2, y + 2, x + w - 2, y + h - 2, 2, rim);
        g.setFill(face);
        g.fillRect(x + 4, y + 4, w - 8, h - 8);
        g.setFont(font);
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.setFill(INK);
        g.fillText(text, x + w / 2.0 + 1, y + h / 2.0 + 1);
        g.setFill(textColor);
        g.fillText(text, x + w / 2.0, y + h / 2.0);
        g.restore();
        return x;
    }

    /** Forged brass L-brackets framing an inner illustration without covering artwork. */
    static void drawCornerBrackets(GraphicsContext g, int x, int y, int w, int h, Color color) {
        int arm = 10;
        g.save();
        g.setImageSmoothing(false);
        g.setFill(INK);
        g.fillRect(x - 2, y - 2, arm + 4, 4);
        g.fillRect(x - 2, y - 2, 4, arm + 4);
        g.fillRect(x + w - arm - 2, y - 2, arm + 4, 4);
        g.fillRect(x + w - 2, y - 2, 4, arm + 4);
        g.fillRect(x - 2, y + h - 2, arm + 4, 4);
        g.fillRect(x - 2, y + h - arm - 2, 4, arm + 4);
        g.fillRect(x + w - arm - 2, y + h - 2, arm + 4, 4);
        g.fillRect(x + w - 2, y + h - arm - 2, 4, arm + 4);

        g.setFill(color);
        g.fillRect(x, y, arm, 2);
        g.fillRect(x, y, 2, arm);
        g.fillRect(x + w - arm, y, arm, 2);
        g.fillRect(x + w - 2, y, 2, arm);
        g.fillRect(x, y + h - 2, arm, 2);
        g.fillRect(x, y + h - arm, 2, arm);
        g.fillRect(x + w - arm, y + h - 2, arm, 2);
        g.fillRect(x + w - 2, y + h - arm, 2, arm);
        g.restore();
    }

    /** Archival journal / parchment-slate folio inset with bookmark bar and optional folded corner. */
    static void drawFolioPaper(GraphicsContext g, int x, int y, int w, int h, Color stripe, boolean foldedCorner) {
        drawRecessedBox(g, x, y, w, h, Color.web("#2B445E"));
        g.save();
        g.setImageSmoothing(false);
        g.setFill(Color.web("#0E1A27"));
        g.fillRect(x + 4, y + 4, w - 8, h - 8);
        // Subtle warm left bookmark stripe.
        g.setFill(INK);
        g.fillRect(x + 6, y + 8, 6, h - 16);
        g.setFill(stripe);
        g.fillRect(x + 8, y + 8, 2, h - 16);
        g.setFill(Color.web("#FFE080", .20));
        g.fillRect(x + 14, y + 6, w - 28, 2);
        if (foldedCorner) {
            int fx = x + w - 18, fy = y + h - 18;
            g.setFill(INK);
            g.fillRect(fx, fy, 14, 14);
            for (int r = 0; r < 12; r += 2) {
                g.setFill(r == 0 ? Color.web("#FFE080") : Color.web("#B48238"));
                g.fillRect(fx + 2, fy + 2 + r, 12 - r, 2);
                g.setFill(Color.web("#060D16"));
                g.fillRect(fx + 14 - r, fy + 2 + r, r, 2);
            }
        }
        g.restore();
    }

    /** 2px pixel-snapped metallic glint travelling strictly along a horizontal trim rail (never washing interior text). */
    static void drawRailGlint(GraphicsContext g, int x, int y, int width, double progress, Color bright, Color mid) {
        if (!Double.isFinite(progress) || progress <= 0 || progress >= 1 || width < 16) return;
        int span = 24;
        int pos = x + 2 * (int) Math.round((-span + progress * (width + span * 2)) / 2.0);
        int left = Math.max(x, pos);
        int right = Math.min(x + width, pos + span);
        if (right <= left) return;
        g.save();
        g.setImageSmoothing(false);
        g.setFill(mid);
        g.fillRect(left, y, right - left, 2);
        int coreLeft = Math.max(x, pos + 6);
        int coreRight = Math.min(x + width, pos + span - 6);
        if (coreRight > coreLeft) {
            g.setFill(bright);
            g.fillRect(coreLeft, y, coreRight - coreLeft, 2);
        }
        g.restore();
    }

    /** Crisp 2px pixel-stepped concentric octagonal lantern halo (zero smooth gradient blur). */
    static void drawPixelLanternHalo(GraphicsContext g, int cx, int cy, int maxRadius, double intensity, Color color) {
        if (!Double.isFinite(intensity) || intensity <= 0 || maxRadius < 4) return;
        g.save();
        g.setImageSmoothing(false);
        for (int i = 0; i < HALO_WEIGHTS.length; i++) {
            int radius = (maxRadius * (4 - i)) / 4;
            int r = Math.max(4, (radius / 2) * 2);
            int cut = Math.max(4, (r / 3 / 2) * 2);
            double alpha = Math.clamp(HALO_WEIGHTS[i] * intensity, 0.0, 0.28);
            Color ring = Color.color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
            WorkshopFramePainter.fillOctagon(g, cx - r, cy - r, cx + r, cy + r, cut, ring);
        }
        g.restore();
    }

    /** Authentic 3-stage pixel twinkle star (dot -> tiny cross -> fade) with staggered timing. */
    static void drawPixelTwinkle(GraphicsContext g, int x, int y, double localProgress, Color core, Color halo) {
        if (!Double.isFinite(localProgress) || localProgress <= 0 || localProgress >= 1) return;
        g.save();
        g.setImageSmoothing(false);
        if (localProgress < 0.25 || localProgress > 0.78) {
            g.setFill(halo);
            g.fillRect(x, y, 2, 2);
        } else if (localProgress < 0.45 || localProgress > 0.62) {
            g.setFill(halo);
            g.fillRect(x - 2, y, 6, 2);
            g.fillRect(x, y - 2, 2, 6);
            g.setFill(core);
            g.fillRect(x, y, 2, 2);
        } else {
            g.setFill(halo);
            g.fillRect(x - 4, y, 10, 2);
            g.fillRect(x, y - 4, 2, 10);
            g.setFill(core);
            g.fillRect(x - 2, y, 6, 2);
            g.fillRect(x, y - 2, 2, 6);
            g.setFill(WHITE);
            g.fillRect(x, y, 2, 2);
        }
        g.restore();
    }
}
