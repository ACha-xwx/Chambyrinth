package cover;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

/** The title page uses the game's 1280 x 720 logical viewport. */
public final class TitleCover extends Pane {
    private static final int WIDTH = 1280;
    private static final int HEIGHT = 720;
    private static final int MARKER_GAP = 16;
    private final int firstY, rowStep, rowHeight;
    private static final Font MENU_FONT = loadPixelFont();
    private static final Font VERSION_FONT = Font.font(MENU_FONT.getFamily(), 12);
    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected-row");
    private static final Image BACKGROUND = load("title_bg_v2_1280x720.png");
    private static final Image HERO = load("title_hero_cutout.png");
    private static final Image LOGO = load("title_logo_fine_3x.png");
    private static final Image MARKER = markerImage();
    private static final Image FOOT_SHADOW = shadowImage();

    private final List<Button> buttons;
    private final TitleVfx vfx;
    private final ImageView diamond = sprite(MARKER, 0, 0, 14, 14);
    private final double[] markerX;
    private int selected;

    public TitleCover(Button start, Button settings, Button exit, String version) {
        this(List.of(start, settings, exit), version, Button::requestFocus);
    }

    public TitleCover(Button start, Button daily, Button settings, Button exit, String version) {
        this(start, daily, settings, exit, version, Button::requestFocus);
    }

    public TitleCover(Button start, Button daily, Button settings, Button exit, String version,
                      Consumer<Button> arrowFocus) {
        this(List.of(start, daily, settings, exit), version, arrowFocus);
    }

    public TitleCover(List<Button> menuButtons, String version, Consumer<Button> arrowFocus) {
        setPrefSize(WIDTH, HEIGHT);
        setClip(new Rectangle(WIDTH, HEIGHT));
        getStylesheets().add(Objects.requireNonNull(getClass().getResource("/art/title/cover.css")).toExternalForm());
        buttons = List.copyOf(menuButtons);
        markerX = new double[buttons.size()];
        if (buttons.size() < 3 || buttons.size() > 6) throw new IllegalArgumentException("Expected 3–6 rows");
        Button settings = buttons.get(buttons.size() - 2);
        firstY = switch (buttons.size()) { case 5 -> 418; case 6 -> 410; default -> 426; };
        rowStep = switch (buttons.size()) { case 5 -> 54; case 6 -> 48; default -> 56; };
        rowHeight = switch (buttons.size()) { case 5 -> 46; case 6 -> 44; default -> 48; };

        ImageView background = sprite(BACKGROUND, 0, 0, WIDTH, HEIGHT);
        TitleHeroAnimator hero = new TitleHeroAnimator(HERO);
        ImageView logo = sprite(LOGO, (WIDTH - 465) / 2.0, 34, 465, 322);
        ImageView shadow = sprite(FOOT_SHADOW, 188 - 64, TitleHeroAnimator.FOOT_Y - 8, 128, 16);
        ImageView subtitle = TitleSubtitleBadge.create(MENU_FONT);
        vfx = new TitleVfx(background, hero, shadow, logo, subtitle, diamond);
        Label versionLabel = new Label(version);
        versionLabel.setFont(VERSION_FONT);
        versionLabel.getStyleClass().add("cover-caption");
        versionLabel.setTextFill(Color.web("#b4c9e3"));
        versionLabel.setMouseTransparent(true);
        versionLabel.visibleProperty().bind(settings.focusedProperty());
        settings.setAccessibleHelp("Chambyrinth " + version);
        versionLabel.setAlignment(Pos.CENTER_RIGHT);
        place(versionLabel, 1110, 682, 144, 30);
        getChildren().addAll(background, vfx.backLayer(), shadow, hero.view(), logo, subtitle, versionLabel);

        diamond.setManaged(false);
        diamond.getStyleClass().add("cover-marker");
        for (int i = 0; i < buttons.size(); i++) {
            Button button = buttons.get(i);
            int row = i;
            button.getStyleClass().removeAll("game-action", "game-primary");
            button.getStyleClass().add("cover-action");
            button.setFont(MENU_FONT);
            button.setMnemonicParsing(false);
            button.setFocusTraversable(true);
            place(button, 300, firstY + i * rowStep, 680, rowHeight);
            Text measured = new Text(button.getText());
            measured.setFont(MENU_FONT);
            double textLeft = (WIDTH - measured.getLayoutBounds().getWidth()) / 2;
            markerX[i] = Math.round(textLeft - MARKER_GAP - MARKER.getWidth());
            button.focusedProperty().addListener((obs, old, focused) -> {
                if (focused) select(row);
            });
            button.setOnMouseEntered(event -> button.requestFocus());
            getChildren().add(button);
        }
        Canvas front = vfx.frontLayer();
        getChildren().addAll(diamond, front);
        select(0);
        addEventFilter(MouseEvent.MOUSE_MOVED, event ->
                vfx.aim(2 * event.getX() / WIDTH - 1, 2 * event.getY() / HEIGHT - 1));
        setOnMouseExited(event -> vfx.aim(0, 0));
        addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.UP || event.getCode() == KeyCode.DOWN) {
                int next = selected + (event.getCode() == KeyCode.UP ? -1 : 1);
                arrowFocus.accept(buttons.get(Math.floorMod(next, buttons.size())));
                event.consume();
            }
        });
        // Settings is shown over this pane. Freeze the backdrop as soon as a menu action fires.
        addEventFilter(ActionEvent.ACTION, event -> vfx.stop());
        vfx.start();
    }

    public TitleVfx effects() { return vfx; }

    private void select(int index) {
        buttons.get(selected).pseudoClassStateChanged(SELECTED, false);
        selected = index;
        buttons.get(index).pseudoClassStateChanged(SELECTED, true);
        diamond.setLayoutX(markerX[index]);
        diamond.setLayoutY(firstY + rowStep * index + (rowHeight - MARKER.getHeight()) / 2);
    }

    private static void place(javafx.scene.layout.Region node, double x, double y, double w, double h) {
        node.setManaged(false);
        node.resizeRelocate(x, y, w, h);
    }

    private static Font loadPixelFont() {
        String path = "/fonts/fusion-pixel-monospaced-zh-Hans-12px-square.ttf";
        try (InputStream stream = Objects.requireNonNull(TitleCover.class.getResourceAsStream(path), path)) {
            return Objects.requireNonNull(Font.loadFont(stream, 24), "Invalid title font: " + path);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static Image markerImage() {
        String[] rows = {"...#...", "..#+#..", ".#+oo#.", "#ooool#", ".#oll#.", "..#l#..", "...#..."};
        WritableImage image = new WritableImage(14, 14);
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                int argb = switch (rows[y].charAt(x)) {
                    case '#' -> 0xff08142e;
                    case '+' -> 0xfffff9dc;
                    case 'o' -> 0xffffd870;
                    case 'l' -> 0xffd99b38;
                    default -> 0;
                };
                block(image.getPixelWriter(), x * 2, y * 2, argb);
            }
        }
        return image;
    }

    private static Image shadowImage() {
        WritableImage image = new WritableImage(128, 16);
        for (int y = 0; y < 16; y += 2) {
            for (int x = 0; x < 128; x += 2) {
                double dx = (x + 1 - 64) / 64.0, dy = (y + 1 - 8) / 8.0;
                double radiusSquared = dx * dx + dy * dy;
                if (radiusSquared <= 1) {
                    block(image.getPixelWriter(), x, y, radiusSquared <= .50 ? 0x9e050a1c : 0x47050a1c);
                }
            }
        }
        return image;
    }

    private static void block(PixelWriter writer, int x, int y, int argb) {
        writer.setArgb(x, y, argb);
        writer.setArgb(x + 1, y, argb);
        writer.setArgb(x, y + 1, argb);
        writer.setArgb(x + 1, y + 1, argb);
    }

    private static Image load(String name) {
        return new Image(Objects.requireNonNull(TitleCover.class.getResource("/art/title/" + name)).toExternalForm());
    }

    private static ImageView sprite(Image image, double x, double y, double w, double h) {
        ImageView view = new ImageView(image);
        view.setFitWidth(w);
        view.setFitHeight(h);
        view.setSmooth(false);
        view.setX(x);
        view.setY(y);
        view.setMouseTransparent(true);
        return view;
    }
}
