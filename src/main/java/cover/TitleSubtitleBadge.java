package cover;

import javafx.application.Platform;
import javafx.geometry.VPos;
import javafx.scene.AccessibleRole;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontSmoothingType;

/** Bakes the lettering at the font's native 12px grid, then displays it at exactly 2x. */
final class TitleSubtitleBadge {
    private static final String TITLE = "CHAMBYRINTH";
    private static final int WIDTH = 218, HEIGHT = 17;
    private static final Color GOLD = Color.web("#FFD878");
    private static final Color INK = Color.web("#07142E");
    private static final Color CREAM = Color.web("#FFF6D6");
    private static final Color ICE = Color.web("#A6F4FF");
    private static final Color BLUE = Color.web("#4CC8FF");
    private static Image badge;

    private TitleSubtitleBadge() {}

    static ImageView create(Font pixelFont) {
        ImageView view = new ImageView();
        view.setSmooth(false);
        view.setFitWidth(WIDTH * 2);
        view.setFitHeight(HEIGHT * 2);
        view.setX(640 - WIDTH);
        view.setY(387 - HEIGHT);
        view.setManaged(false);
        view.setMouseTransparent(true);
        view.setAccessibleRole(AccessibleRole.TEXT);
        view.setAccessibleText(TITLE);
        // FXGL can construct its first title on a loading thread. Canvas snapshots belong on the FX thread.
        Runnable load = () -> {
            if (badge == null) badge = bake(pixelFont);
            view.setImage(badge);
        };
        if (Platform.isFxApplicationThread()) load.run();
        else Platform.runLater(load);
        return view;
    }

    private static WritableImage bake(Font pixelFont) {
        Canvas letters = new Canvas(WIDTH, HEIGHT);
        GraphicsContext gc = letters.getGraphicsContext2D();
        gc.setFont(Font.font(pixelFont.getFamily(), 12));
        gc.setFontSmoothingType(FontSmoothingType.GRAY);
        gc.setTextBaseline(VPos.BASELINE);
        gc.setFill(Color.WHITE);
        // Each Latin glyph takes six native pixels, followed by a space and two pixels of tracking.
        int advance = 14;
        int textLeft = (WIDTH - (6 + (TITLE.length() - 1) * advance)) / 2;
        for (int i = 0; i < TITLE.length(); i++) {
            gc.fillText(TITLE.substring(i, i + 1), textLeft + i * advance, 12);
        }
        SnapshotParameters transparent = new SnapshotParameters();
        transparent.setFill(Color.TRANSPARENT);
        PixelReader mask = letters.snapshot(transparent, null).getPixelReader();
        boolean[][] ink = new boolean[HEIGHT][WIDTH];
        int top = HEIGHT, bottom = 0;
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = textLeft; x < WIDTH - textLeft; x++) {
                if ((mask.getArgb(x, y) >>> 24) >= 128) {
                    ink[y][x] = true;
                    top = Math.min(top, y);
                    bottom = Math.max(bottom, y);
                }
            }
        }
        WritableImage image = new WritableImage(WIDTH, HEIGHT);
        PixelWriter pixels = image.getPixelWriter();
        Color shadow = Color.web("#040A1A", .92), glow = Color.web("#58E6FF", .16);
        for (int y = 0; y < HEIGHT; y++) {
            double t = Math.clamp((double) (y - top) / Math.max(1, bottom - top), 0, 1);
            Color fill = t <= .5 ? CREAM.interpolate(ICE, 2 * t) : ICE.interpolate(BLUE, 2 * t - 1);
            for (int x = textLeft - 2; x < WIDTH - textLeft + 2; x++) {
                if (ink[y][x]) pixels.setColor(x, y, fill);
                else if (hasInk(ink, x, y, 1)) pixels.setColor(x, y, INK);
                else if (hasInk(ink, x, y - 1, 1)) pixels.setColor(x, y, shadow);
                else if (hasInk(ink, x, y, 2)) pixels.setColor(x, y, glow);
            }
        }
        int gemX = textLeft - 7 - 3;
        int middle = HEIGHT / 2;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                int radius = Math.abs(dx) + Math.abs(dy);
                if (radius <= 1) mirror(pixels, gemX + 1 + dx, middle + dy, radius == 0 ? GOLD : INK);
            }
        }
        Color cyan = Color.web("#58E6FF");
        for (int i = 0; i < 22; i++) {
            double t = i / 21.0;
            Color color = GOLD.interpolate(cyan, t).deriveColor(0, 1, 1, 1 - t);
            mirror(pixels, gemX - 2 - i, middle, color);
        }
        // Bake the enlargement as well so the renderer never samples between native glyph pixels.
        WritableImage enlarged = new WritableImage(WIDTH * 2, HEIGHT * 2);
        PixelReader source = image.getPixelReader();
        PixelWriter output = enlarged.getPixelWriter();
        for (int y = 0; y < HEIGHT * 2; y++) {
            for (int x = 0; x < WIDTH * 2; x++) {
                output.setArgb(x, y, source.getArgb(x / 2, y / 2));
            }
        }
        return enlarged;
    }

    private static boolean hasInk(boolean[][] ink, int x, int y, int radius) {
        for (int row = Math.max(0, y - radius); row <= Math.min(HEIGHT - 1, y + radius); row++) {
            for (int col = x - radius; col <= x + radius; col++) {
                if (ink[row][col]) return true;
            }
        }
        return false;
    }

    private static void mirror(PixelWriter pixels, int x, int y, Color color) {
        pixels.setColor(x, y, color);
        pixels.setColor(WIDTH - 1 - x, y, color);
    }
}
