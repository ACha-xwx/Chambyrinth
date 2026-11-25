package cover;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Objects;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

/** The title page uses the game's 1280 x 720 logical viewport. */
public final class TitleCover extends Pane {
    private static final int WIDTH = 1280;
    private static final int HEIGHT = 720;
    private static final int MARKER_GAP = 16;
    private static final Font MENU_FONT = loadPixelFont();
    private static final Font CAPTION_FONT = Font.font(MENU_FONT.getFamily(), 16);
    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected-row");
    private static final Image BACKGROUND = load("title_bg_v2_1280x720.png");
    private static final Image HERO = load("title_hero_cutout.png");
    private static final Image LOGO = load("title_logo_fine_3x.png");

    private final List<Button> buttons;
    private final TitleVfx vfx;
    private final Rectangle diamond = new Rectangle(10, 10, Color.web("#ffda77"));
    private final double[] markerX = new double[3];
    private int selected;

    public TitleCover(Button start, Button settings, Button exit, String version) {
        setPrefSize(WIDTH, HEIGHT);
        setClip(new Rectangle(WIDTH, HEIGHT));
        getStylesheets().add(Objects.requireNonNull(getClass().getResource("/art/title/cover.css")).toExternalForm());
        buttons = List.of(start, settings, exit);

        ImageView background = sprite(BACKGROUND, 0, 0, WIDTH, HEIGHT);
        TitleHeroAnimator hero = new TitleHeroAnimator(HERO);
        ImageView logo = sprite(LOGO, (WIDTH - 465) / 2.0, 42, 465, 322);
        Ellipse shadow = new Ellipse(188, TitleHeroAnimator.FOOT_Y, 64, 8);
        shadow.setFill(new RadialGradient(0, 0, .5, .5, .5, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.rgb(5, 10, 28, .55)), new Stop(1, Color.TRANSPARENT)));
        vfx = new TitleVfx(background, hero, shadow, logo);
        Label subtitle = caption("C H A M B Y R I N T H", "#adc7e9");
        place(subtitle, 0, 372, WIDTH, 32);
        Label versionLabel = caption(version, "#b4c9e3");
        versionLabel.setAlignment(Pos.CENTER_RIGHT);
        place(versionLabel, 1110, 682, 144, 30);
        getChildren().addAll(background, vfx.backLayer(), shadow, hero.view(), logo, subtitle, versionLabel);

        diamond.setManaged(false);
        diamond.setRotate(45);
        diamond.setMouseTransparent(true);
        double diamondRight = diamond.getBoundsInParent().getMaxX();
        for (int i = 0; i < buttons.size(); i++) {
            Button button = buttons.get(i);
            int row = i;
            button.getStyleClass().removeAll("game-action", "game-primary");
            button.getStyleClass().add("cover-action");
            button.setFont(MENU_FONT);
            button.setMnemonicParsing(false);
            button.setFocusTraversable(true);
            place(button, 300, 412 + i * 56, 680, 48);
            Text measured = new Text(button.getText());
            measured.setFont(MENU_FONT);
            double textLeft = (WIDTH - measured.getLayoutBounds().getWidth()) / 2;
            markerX[i] = Math.round(textLeft - MARKER_GAP - diamondRight);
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
                buttons.get(Math.floorMod(next, buttons.size())).requestFocus();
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
        diamond.setLayoutY(431 + 56 * index);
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

    private static Label caption(String text, String color) {
        Label label = new Label(text);
        label.setAlignment(Pos.CENTER);
        label.setFont(CAPTION_FONT);
        label.getStyleClass().add("cover-caption");
        label.setTextFill(Color.web(color));
        label.setMouseTransparent(true);
        return label;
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
