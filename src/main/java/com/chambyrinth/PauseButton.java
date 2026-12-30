package com.chambyrinth;

import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.skin.ButtonSkin;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

final class PauseButton extends Button {
    private static final Color INK = Color.web("#050A14");
    private static final Color GOLD = Color.web("#FFE080");
    private static final Color CYAN = Color.web("#58E6FF");
    private static final Color ROSE = Color.web("#FF869C");
    private static final Color ICE = Color.web("#F4FCFF");
    private static final Color EMPTY_SLOT = Color.web("#344C68");
    private static final Color SLOT_INSET = Color.web("#101C2C");

    // TitleCover's seven-by-seven selection sprite on the shared 2px grid.
    private static final String[] CURSOR = {
            "...#...", "..#+#..", ".#+oo#.", "#ooool#", ".#oll#.", "..#l#..", "...#..."
    };

    enum Tier {
        PRIMARY(new Palette("#1B483E", "#D6A03E", "#845A20", "#3A8670", "#F6F0D4"),
                new Palette("#266153", "#FFE080", "#A4762A", "#5CB698", "#FFFCE4"), "#122E28"),
        STANDARD(new Palette("#122334", "#365280", "#182A48", "#4C709A", "#D7E8F6"),
                new Palette("#1C364E", "#FFE080", "#926B30", "#547899", "#EFF8FF"), "#0B1622"),
        INSTALL(STANDARD.rest, PRIMARY.focus, "#0B1622"),
        DEV(new Palette("#0E1B28", "#2A425E", "#182940", "#345272", "#9AB4CE"),
                new Palette("#162D42", "#58E6FF", "#285777", "#5898AB", "#E1F8FF"), "#09111C"),
        BRASS(new Palette("#2A2114", "#A4762A", "#50391E", "#BD8D41", "#FFE3A5"),
                new Palette("#48341B", "#FFE080", "#A4762A", "#D6A03E", "#FFF8D6"), "#1A150D"),
        OFFER(BRASS.rest, PRIMARY.focus, "#1A150D"),
        DANGER(new Palette("#1A1B2B", "#564460", "#2E2236", "#685474", "#D2C2CE"),
                new Palette("#421A2C", "#FF869C", "#A82C4A", "#FFA8BA", "#FFF0F4"), "#140E1C");

        private final Palette rest, focus;
        private final Color shadow;

        Tier(Palette rest, Palette focus, String shadow) {
            this.rest = rest;
            this.focus = focus;
            this.shadow = Color.web(shadow);
        }
    }

    enum Decoration { NONE, ESC, DEV, LAB, MODS }

    private static final Palette DISABLED = new Palette("#0D1722", "#26384F", "#131E2C", "#28394A", "#70859A");

    private record Palette(Color face, Color edge, Color bevel, Color shine, Color text) {
        Palette(String face, String edge, String bevel, String shine, String text) {
            this(Color.web(face), Color.web(edge), Color.web(bevel), Color.web(shine), Color.web(text));
        }
    }

    private final Canvas art;
    private final int artWidth, artHeight;
    private final Tier tier;
    private final Decoration decoration;
    private final WeaponState weapons;
    private final Font badgeFont;
    private final DropShadow textShadow = hardShadow(2, 2, 1);
    private final DropShadow restShadow = hardShadow(4, 4, .78);
    private final DropShadow pressedShadow = hardShadow(2, 2, .82);

    PauseButton(String text, String fontFamily, Tier tier, int width, int height,
                Decoration decoration, WeaponState weapons, Runnable action) {
        super(text);
        GameUi.bindActionSound(this);
        this.tier = tier;
        this.decoration = decoration;
        this.weapons = weapons;
        artWidth = width;
        artHeight = height;
        badgeFont = new Font(fontFamily, 10);

        setId("pause-action");
        setMinSize(width, height);
        setPrefSize(width, height);
        setMaxSize(width, height);
        setAlignment(Pos.CENTER);
        setFont(new Font(fontFamily, tier == Tier.DANGER ? 16 : 18));
        setMnemonicParsing(false);
        setFocusTraversable(true);
        String padding = decoration != Decoration.NONE && width <= 220 ? "0 32 0 8" : "0";
        setStyle("-fx-background-color: transparent; -fx-background-insets: 0; "
                + "-fx-border-color: transparent; -fx-border-width: 0; -fx-padding: " + padding + "; "
                + "-fx-focus-color: transparent; -fx-faint-focus-color: transparent; -fx-opacity: 1;");
        setOnAction(event -> action.run());

        art = new Canvas(width, height);
        art.setId(decoration == Decoration.MODS ? "pause-mod-slots" : "pause-button-art");
        art.setManaged(false);
        art.setMouseTransparent(true);
        art.setEffect(restShadow);
        art.getGraphicsContext2D().setImageSmoothing(false);
        setSkin(new ButtonSkin(this) {
            @Override protected void updateChildren() {
                super.updateChildren();
                getChildren().forEach(node -> {
                    if (node instanceof Text label) label.setEffect(textShadow);
                });
                getChildren().addFirst(art);
            }
        });

        setOnMouseEntered(event -> focusFromPointer());
        addEventHandler(MouseEvent.MOUSE_MOVED, event -> focusFromPointer());
        focusedProperty().addListener(observable -> paint());
        armedProperty().addListener(observable -> paint());
        disabledProperty().addListener(observable -> paint());
        sceneProperty().addListener(observable -> paint());
        paint();
    }

    private void focusFromPointer() {
        if (!isDisabled() && !isFocused()) requestFocus();
    }

    private void paint() {
        boolean disabled = isDisabled();
        boolean selected = isFocused() && !disabled;
        boolean pressed = isArmed() && !disabled;
        Palette palette = disabled ? DISABLED : selected ? tier.focus : tier.rest;
        setTextFill(palette.text());
        art.setEffect(pressed ? pressedShadow : restShadow);
        GraphicsContext g = art.getGraphicsContext2D();
        g.clearRect(0, 0, artWidth, artHeight);
        WorkshopFramePainter.fillOctagon(g, 0, 0, artWidth, artHeight, 4, INK);
        WorkshopFramePainter.fillOctagon(g, 2, 2, artWidth - 2, artHeight - 2, 4, palette.edge());
        WorkshopFramePainter.fillOctagon(g, 4, 4, artWidth - 4, artHeight - 4, 4, palette.bevel());
        Color face = pressed ? palette.face().interpolate(INK, .25) : palette.face();
        WorkshopFramePainter.fillOctagon(g, 6, 6, artWidth - 6, artHeight - 6, 2, face);
        // Flip top shine and bottom shade when pressed for crisp 2px mechanical depth.
        g.setFill(pressed ? tier.shadow : palette.shine());
        g.fillRect(8, 6, artWidth - 16, 2);
        g.setFill(pressed ? palette.bevel() : tier.shadow);
        g.fillRect(8, artHeight - 8, artWidth - 16, 2);

        int centerY = (artHeight / 2) & ~1;
        if (selected) {
            if (artWidth <= 72) {
                // On compact buttons (<=72px), draw corner accent ticks instead of a left cursor that collides with text.
                Color corner = tier == Tier.DEV ? CYAN : tier == Tier.DANGER ? ROSE : GOLD;
                g.setFill(corner);
                g.fillRect(6, 6, 4, 2);
                g.fillRect(artWidth - 10, 6, 4, 2);
                g.fillRect(6, artHeight - 8, 4, 2);
                g.fillRect(artWidth - 10, artHeight - 8, 4, 2);
            } else {
                int cursorX = artWidth <= 112 ? 4 : (decoration != Decoration.NONE && artWidth <= 200) ? 6 : 12;
                drawTierCursor(g, cursorX, centerY - 6);
            }
        }
        switch (decoration) {
            case ESC -> drawBadge(g, "ESC", centerY, "#102E28", "#60AE92", "#D4FAE8");
            case DEV -> drawBadge(g, "DEV", centerY, "#0A1420", "#2C425C", "#6A84A0");
            case LAB -> drawBadge(g, "LAB", centerY, "#0A1420", "#446489", "#A4C1DB");
            case MODS -> drawSlots(g, weapons, artWidth - 50, centerY);
            case NONE -> { }
        }
    }

    private void drawTierCursor(GraphicsContext g, int left, int top) {
        Color light = switch (tier) {
            case DEV -> CYAN;
            case DANGER -> ROSE;
            case PRIMARY, STANDARD, INSTALL, BRASS, OFFER -> GOLD;
        };
        Color dark = switch (tier) {
            case DEV -> Color.web("#2594B8");
            case DANGER -> Color.web("#BE3D59");
            case PRIMARY, STANDARD, INSTALL, BRASS, OFFER -> Color.web("#D6A03E");
        };
        drawCursor(g, left, top, light, dark);
    }

    static void drawCursor(GraphicsContext g, int left, int top, Color light, Color dark) {
        for (int y = 0; y < CURSOR.length; y++) {
            for (int x = 0; x < CURSOR[y].length(); x++) {
                Color color = switch (CURSOR[y].charAt(x)) {
                    case '#' -> INK;
                    case '+' -> ICE;
                    case 'o' -> light;
                    case 'l' -> dark;
                    default -> null;
                };
                if (color == null) continue;
                g.setFill(color);
                g.fillRect(left + x * 2, top + y * 2, 2, 2);
            }
        }
    }

    private void drawBadge(GraphicsContext g, String text, int centerY, String face, String rim, String ink) {
        int x = artWidth - 42;
        g.setFill(INK);
        g.fillRect(x, centerY - 10, 30, 20);
        g.setFill(Color.web(rim));
        g.fillRect(x + 2, centerY - 8, 26, 16);
        g.setFill(Color.web(face));
        g.fillRect(x + 4, centerY - 6, 22, 12);
        g.setFill(Color.web(ink));
        g.setFont(badgeFont);
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.fillText(text, x + 15, centerY);
    }

    static void drawSlots(GraphicsContext g, WeaponState weapons, int firstX, int y) {
        drawSlots(g, weapons, weapons.equipped(), firstX, y);
    }

    static void drawSlots(GraphicsContext g, WeaponState weapons, WeaponState.Profile gun, int firstX, int y) {
        int x = firstX;
        for (WeaponMod.Slot slot : WeaponMod.Slot.values()) {
            WeaponMod mod = weapons.installed(gun, slot);
            g.setFill(INK);
            g.fillRect(x - 2, y - 4, 4, 8);
            g.fillRect(x - 4, y - 2, 8, 4);
            g.setFill(mod == null ? EMPTY_SLOT : Color.web(mod.theme.color));
            g.fillRect(x - 2, y - 2, 4, 4);
            g.setFill(mod == null ? SLOT_INSET : ICE);
            g.fillRect(x, y - 2, 2, 2);
            x += 14;
        }
    }

    private static DropShadow hardShadow(int x, int y, double opacity) {
        return new DropShadow(BlurType.ONE_PASS_BOX, INK.deriveColor(0, 1, 1, opacity), 0, 0, x, y);
    }
}
