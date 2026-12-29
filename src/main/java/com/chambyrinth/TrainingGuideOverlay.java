package com.chambyrinth;

import com.almasb.fxgl.app.scene.Viewport;
import javafx.beans.InvalidationListener;
import javafx.geometry.VPos;
import javafx.scene.AccessibleRole;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import static com.chambyrinth.GuidePrompts.*;
import static com.chambyrinth.WorkshopFramePainter.fillOctagon;

/** Projects the tutorial's world-space anchor without scaling its glyphs or applying the world blur. */
final class TrainingGuideOverlay extends Canvas {
    private static final int HEIGHT = 36;
    private static final Color EMERALD = Color.web("#15362F"), TEAL = Color.web("#0B2228");
    private static final Color COUNTER = Color.web("#08111B");
    private final Label marker;
    private final Viewport viewport;
    private final InvalidationListener cameraMoved = property -> project();
    private final Font body, keyFont;
    private Badge badge;
    private int left, top, bob, phase, paintedPhase;

    private enum Kind { DASH, SWITCH, SHOOT, INTERACT, PASSAGE, TARGET }

    private record Badge(Kind kind, String key, String text, int width) {
        static Badge parse(String raw, Font font) {
            if (raw.contains(" ＋ ") && raw.contains("   ")) {
                String chord = raw.substring(0,raw.lastIndexOf("   "));
                String[] keys = chord.split(" ＋ ",2);
                int width = 88 + Math.max(24,measure(font,keys[0])+8) + Math.max(44,measure(font,keys[1])+8);
                return new Badge(Kind.DASH,chord,raw.substring(raw.lastIndexOf(' ')+1),width);
            }
            if (raw.startsWith("按 ") && raw.lastIndexOf(' ') > 1) {
                int end = raw.endsWith(" 进入 1-1") ? raw.lastIndexOf(" 进入") : raw.lastIndexOf(' ');
                String action = raw.substring(end+1);
                String key = raw.substring(2,end);
                Kind kind = action.equals("换枪") ? Kind.SWITCH : Kind.INTERACT;
                return new Badge(kind,key,action,34+Math.max(26,measure(font,key)+8)+measure(font,action));
            }
            if (raw.equals("左键射击")) return new Badge(Kind.SHOOT, "", "射击", 76);
            if (raw.endsWith(" →")) {
                String direction = raw.substring(0, raw.length() - 2);
                return new Badge(Kind.PASSAGE, "", direction, 52 + measure(font, direction));
            }
            return new Badge(Kind.TARGET, "", raw, 28 + measure(font, raw));
        }
    }

    TrainingGuideOverlay(Label marker, Viewport viewport, String font) {
        super(1280, 720);
        this.marker = marker;
        this.viewport = viewport;
        body = new Font(font, 14);
        keyFont = new Font(font, 12);
        setMouseTransparent(true);
        setFocusTraversable(false);
        setVisible(false);
        setAccessibleRole(AccessibleRole.TEXT);
        var g = getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.setTextBaseline(VPos.CENTER);
        // FXGL can move the camera after the game tick, including when rebinding at a doorway.
        viewport.xProperty().addListener(cameraMoved);
        viewport.yProperty().addListener(cameraMoved);
        viewport.zoomProperty().addListener(cameraMoved);
    }

    void dispose() {
        viewport.xProperty().removeListener(cameraMoved);
        viewport.yProperty().removeListener(cameraMoved);
        viewport.zoomProperty().removeListener(cameraMoved);
    }

    void update(boolean playing, double clock) {
        setVisible(playing && marker.isVisible());
        if (!isVisible()) return;
        if (!marker.getText().equals(getAccessibleText())) {
            clearBadge();
            setAccessibleText(marker.getText());
            badge = Badge.parse(marker.getText(), body);
            paintedPhase = -1;
        }
        bob = 2 * (int) Math.round(Math.sin(clock * 4));
        phase = switch (badge.kind) {
            case INTERACT -> (int) Math.round(4 + 4 * Math.sin(clock * 4));
            case PASSAGE -> (int) (clock * 6) % 3;
            default -> 0;
        };
        project();
    }

    private static int even(double coordinate) {
        return 2 * (int) Math.round(coordinate / 2);
    }

    private void project() {
        if (!isVisible() || badge == null) return;
        double x = (marker.getLayoutX() - viewport.getX()) * viewport.getZoom();
        double y = (marker.getLayoutY() - viewport.getY()) * viewport.getZoom();
        int nextLeft = Math.clamp(even(x - badge.width / 2.0), 12, (int) getWidth() - badge.width - 12);
        // Leave room above the landing pad for the pointer and reserve the instruction/meter bands.
        int lift = switch (badge.kind) {
            case DASH -> 18;
            case INTERACT, SHOOT, TARGET -> 6;
            default -> 14;
        };
        int nextTop = Math.clamp(even(y) - lift + bob, 128, (int) getHeight() - 100 - HEIGHT);
        if (nextLeft == left && nextTop == top && paintedPhase == phase) return;
        clearBadge();
        left = nextLeft;
        top = nextTop;
        paintedPhase = phase;
        var g = getGraphicsContext2D();
        g.save();
        g.translate(left, top);
        paint(g);
        g.restore();
    }

    private void clearBadge() {
        if (badge != null && paintedPhase >= 0)
            getGraphicsContext2D().clearRect(left - 4, top - 4, badge.width + 8, HEIGHT + 12);
    }

    private void paint(GraphicsContext g) {
        int width = badge.width;
        Color pointer = SILVER;
        if (badge.kind == Kind.INTERACT) {
            g.setGlobalAlpha(.08 + phase * .012);
            fillOctagon(g, -4, -4, width + 4, HEIGHT + 4, 10, GOLD);
            g.setGlobalAlpha(.16 + phase * .02);
            fillOctagon(g, -2, -2, width + 2, HEIGHT + 2, 8, GOLD);
            g.setGlobalAlpha(1);
            frame(g, width, HEIGHT, BRASS, GOLD, EMERALD);
            fillOctagon(g, 4, 4, width - 4, HEIGHT - 4, 4, GOLD);
            fillOctagon(g, 6, 6, width - 6, HEIGHT - 6, 4, EMERALD);
            pointer = GOLD;
        } else if (badge.kind == Kind.PASSAGE) {
            frame(g, width, HEIGHT, CYAN, GREEN, TEAL);
            pointer = GREEN;
        } else {
            frame(g, width, HEIGHT, STEEL, SILVER, LINING);
        }
        int mid = even(width / 2.0);
        g.setFill(INK);
        g.fillRect(mid - 6, HEIGHT, 12, 2);
        g.fillRect(mid - 4, HEIGHT + 2, 8, 2);
        g.fillRect(mid - 2, HEIGHT + 4, 4, 2);
        g.setFill(pointer);
        g.fillRect(mid - 4, HEIGHT - 2, 6, 2);
        g.fillRect(mid - 2, HEIGHT, 2, 2);

        switch (badge.kind) {
            case DASH -> {
                String[] keys = badge.key.split(" ＋ ",2);
                int first = Math.max(24,measure(body,keys[0])+8);
                keycap(g,keyFont,keys[0],12,8,first,false);
                g.setFill(CYAN);
                g.fillRect(first+16,16,10,2);
                g.fillRect(first+20,12,2,10);
                keycap(g,keyFont,keys[1],first+30,8,width-88-first,false);
                fillOctagon(g,width-50,8,width-12,28,4,CYAN);
                fillOctagon(g,width-48,10,width-14,26,2,COUNTER);
                words(g,badge.text,keyFont,width-40,18,ICE);
            }
            case SWITCH, INTERACT -> {
                boolean primary = badge.kind == Kind.INTERACT;
                int keyWidth = Math.max(26,measure(body,badge.key)+8);
                keycap(g,keyFont,badge.key,14,8,keyWidth,primary);
                words(g, badge.text, body, 20+keyWidth, 18, primary ? GOLD : PAPER);
            }
            case SHOOT -> {
                fillOctagon(g, 12, 10, 26, 26, 4, INK);
                fillOctagon(g, 14, 12, 24, 24, 2, SILVER);
                g.setFill(GOLD);
                g.fillRect(14, 12, 4, 6);
                g.setFill(INK);
                g.fillRect(18, 12, 2, 6);
                g.fillRect(14, 18, 10, 2);
                words(g, badge.text, body, 34, 18, PAPER);
            }
            case PASSAGE -> {
                words(g, badge.text, body, 14, 18, ICE);
                for (int i = 0; i < 2; i++) {
                    g.setFill(phase == i ? ICE : GREEN);
                    for (int row = -2; row <= 2; row++)
                        g.fillRect(width - 28 + i * 8 - Math.abs(row) * 2, 18 + 2 * row, 4, 2);
                }
            }
            case TARGET -> words(g, badge.text, body, 14, 18, PAPER);
        }
    }
}
