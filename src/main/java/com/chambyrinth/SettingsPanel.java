package com.chambyrinth;

import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Slider;
import javafx.scene.control.skin.SliderSkin;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;

import java.util.List;

final class SettingsPanel extends PauseSubmenu {
    private static final int LEFT = 46, RIGHT = 412, COLUMN = 322;
    private static final String CYAN = "#4BE0F6", GOLD = "#E2AE48";

    SettingsPanel(String font, List<Slider> audio, List<Slider> visuals, CheckBox fullscreen, PauseButton back) {
        this(font,audio,visuals,fullscreen,back,null,null);
    }

    SettingsPanel(String font, List<Slider> audio, List<Slider> visuals, CheckBox fullscreen,
                  PauseButton back, CheckBox briefing, PauseButton bindings) {
        super(780, 528, 100, "设置", font);
        setId("pause-sub-settings");
        section("音量", LEFT, 56, COLUMN, CYAN);
        for (int i = 0; i < audio.size(); i++) addSlider(audio.get(i), LEFT, 90 + 58 * i, CYAN, "#DAFDFF");
        section("显示", LEFT, 322, COLUMN, CYAN);
        PauseToggle.style(fullscreen, font, COLUMN, 38);
        place(fullscreen, LEFT, 350, COLUMN, 38);
        if (briefing != null) {
            PauseToggle.style(briefing,font,COLUMN,38);
            place(briefing,LEFT,394,COLUMN,38);
        }
        fullscreen.setAccessibleHelp("F11 切换全屏");
        verticalRule(390, 64, 434);
        section("画面与特效", RIGHT, 56, COLUMN, GOLD);
        for (int i = 0; i < visuals.size(); i++) addSlider(visuals.get(i), RIGHT, 90 + 68 * i, GOLD, "#FFE898");
        rule(LEFT, 444, 688);
        guide("← → 调节    Tab 切换    空格开关", LEFT, 468, 350);
        if (bindings != null) place(bindings,408,456,154,42);
        place(back, 576, 456, 158, 42);
        focusArrows();
    }

    private void addSlider(Slider slider, int x, int y, String accent, String shine) {
        var title = label(slider.getAccessibleText(), 16, "#E2EEF8");
        var amount = label("", 14, "#B8CBE0");
        amount.setAlignment(Pos.CENTER);
        amount.textProperty().bind(Bindings.createStringBinding(
                () -> Math.round(slider.getValue() * 100) + "%", slider.valueProperty()));
        slider.setFocusTraversable(true);
        slider.addEventFilter(MouseEvent.MOUSE_RELEASED, event -> {
            if (!slider.isDisabled()) GameSound.MENU.play();
        });
        slider.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (slider.isDisabled()) return;
            switch (event.getCode()) {
                case LEFT, RIGHT, HOME, END -> GameSound.MENU.play();
                default -> { }
            }
        });
        slider.setStyle("-fx-background-color: transparent; -fx-padding: 0;"
                + "-fx-focus-color: transparent; -fx-faint-focus-color: transparent;");
        slider.setSkin(new MeterSkin(slider, Color.web(accent), Color.web(shine)));
        slider.addEventHandler(MouseEvent.MOUSE_ENTERED, event -> slider.requestFocus());
        var cursor = new Canvas(14, 14);
        cursor.setMouseTransparent(true);
        var brush = cursor.getGraphicsContext2D();
        brush.setImageSmoothing(false);
        PauseButton.drawCursor(brush, 0, 0, Color.web(accent), Color.web(shine).darker());
        cursor.visibleProperty().bind(slider.focusedProperty());
        Runnable style = () -> amount.setStyle("-fx-background-color: #08111B; -fx-border-width: 2;"
                + " -fx-border-color: " + (slider.isFocused() ? accent : "#243A54") + ";");
        slider.focusedProperty().addListener(observable -> style.run());
        style.run();
        place(cursor, x - 18, y + 2, 14, 14);
        place(title, x, y, COLUMN - 62, 20);
        place(amount, x + COLUMN - 54, y - 2, 54, 22);
        place(slider, x, y + 20, COLUMN, 24);
    }

    private static final class MeterSkin extends SliderSkin {
        private final Canvas art = new Canvas();
        private final Color accent, shine;
        private final Region track, thumb;

        MeterSkin(Slider control, Color accent, Color shine) {
            super(control);
            this.accent = accent;
            this.shine = shine;
            track = sliderPart("track", "-fx-pref-height: 10;");
            thumb = sliderPart("thumb", "-fx-pref-width: 14; -fx-pref-height: 18;");
            art.setManaged(false);
            art.setMouseTransparent(true);
            art.getGraphicsContext2D().setImageSmoothing(false);
            getChildren().add(art);
            control.valueProperty().addListener(observable -> paint());
        }

        private Region sliderPart(String name, String size) {
            var region = (Region) getChildren().stream().filter(node -> node.getStyleClass().contains(name))
                    .findFirst().orElseThrow();
            region.setStyle("-fx-background-color: transparent; -fx-padding: 0;" + size);
            return region;
        }

        @Override protected void layoutChildren(double x, double y, double width, double height) {
            super.layoutChildren(x, y, width, height);
            art.setWidth(getSkinnable().getWidth());
            art.setHeight(getSkinnable().getHeight());
            paint();
        }

        private void paint() {
            int width = (int) art.getWidth(), height = (int) art.getHeight();
            if (width == 0 || height == 0) return;
            int y = (height / 2 - 4) & ~1;
            int center = (int) Math.rint((thumb.getLayoutX() + thumb.getWidth() / 2) / 2) * 2;
            center = Math.clamp(center, 6, width - 8);
            var g = art.getGraphicsContext2D();
            g.clearRect(0, 0, width, height);
            g.setFill(Color.web("#08101A"));
            g.fillRect(0, y - 2, width, 12);
            g.setFill(Color.web("#243A54"));
            g.fillRect(2, y, width - 4, 8);
            g.setFill(Color.web("#0B1522"));
            g.fillRect(4, y + 2, width - 8, 4);
            if (getSkinnable().getValue() > 0) {
                g.setFill(accent);
                g.fillRect(4, y + 2, center - 4, 4);
                g.setFill(shine);
                g.fillRect(4, y + 2, center - 4, 2);
            }
            g.setFill(Color.web("#263E52"));
            for (int quarter = 1; quarter <= 3; quarter++) {
                int tick = ((int) (track.getLayoutX() + track.getWidth() * quarter / 4)) & ~1;
                g.fillRect(tick, y + 2, 2, 4);
            }
            int left = center - 6, right = center + 8;
            WorkshopFramePainter.fillOctagon(g, left, y - 6, right, y + 12, 4, Color.web("#050A14"));
            WorkshopFramePainter.fillOctagon(g, left + 2, y - 4, right - 2, y + 10, 2, Color.web("#E2AE48"));
            g.setFill(Color.web("#FFE898"));
            g.fillRect(left + 4, y - 2, 6, 8);
        }
    }
}
