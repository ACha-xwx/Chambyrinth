package com.chambyrinth;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;

final class CombatModHint extends Canvas {
    private static final double PAGE_TIME = 2.8;
    private static final int TEXT_X = 18;
    private static final int TEXT_WIDTH = 226;
    private static final Color INK = Color.web("#050a14");
    private final EnumMap<WeaponMod.Slot, WeaponMod> seen = new EnumMap<>(WeaponMod.Slot.class);
    private final Text measure = new Text();
    private List<String> pages = List.of();
    private Color accent = Color.WHITE;
    private double age;
    private int drawnPage = -1;

    CombatModHint(String fontFamily, WeaponState weapons) {
        super(254, 20);
        setId("hud-mod-hint");
        setVisible(false);
        measure.setFont(Font.font(fontFamily, 12));
        var g = getGraphicsContext2D();
        g.setFont(measure.getFont());
        g.setTextBaseline(VPos.TOP);
        g.setImageSmoothing(false);
        for (var slot : WeaponMod.Slot.values()) seen.put(slot, weapons.installed(slot));
    }

    void update(double dt, WeaponState weapons) {
        WeaponMod installed = null;
        for (var slot : WeaponMod.Slot.values()) {
            WeaponMod next = weapons.installed(slot);
            if (next != seen.put(slot, next) && next != null) installed = next;
        }
        if (installed != null) {
            accent = switch (installed.theme) {
                case PRISM -> Color.web("#82eafb");
                case MIRROR -> Color.web("#c6dbff");
                case ARC -> Color.web("#ffdc7e");
                case MAGNET, FIRE, HIVE -> Color.web(installed.theme.color);
            };
            String effect = installed == WeaponMod.SHIELD_RESONANCE ? "满盾伤害/射速各 +20%"
                    : installed.descriptionFor(weapons.equipped());
            pages = paginate(installed.name + " · " + effect);
            age = 0;
            drawnPage = -1;
        } else {
            age += dt;
        }
        int page = (int) (age / PAGE_TIME);
        setVisible(page < pages.size());
        if (isVisible() && page != drawnPage) {
            paint(pages.get(page));
            drawnPage = page;
        }
    }

    private List<String> paginate(String message) {
        List<String> lines = new ArrayList<>();
        BreakIterator breaks = BreakIterator.getLineInstance(Locale.SIMPLIFIED_CHINESE);
        breaks.setText(message);
        int start = breaks.first();
        int accepted = start;
        for (int end = breaks.next(); end != BreakIterator.DONE; end = breaks.next()) {
            if (width(message.substring(start, end).strip()) > TEXT_WIDTH && accepted > start) {
                lines.add(message.substring(start, accepted).strip());
                start = accepted;
            }
            accepted = end;
        }
        if (start < message.length()) lines.add(message.substring(start).strip());
        return lines;
    }

    private double width(String text) {
        measure.setText(text);
        return measure.getLayoutBounds().getWidth();
    }

    private void paint(String text) {
        var g = getGraphicsContext2D();
        g.clearRect(0, 0, getWidth(), getHeight());
        int right = (int) Math.ceil((TEXT_X + width(text) + 6) / 2) * 2;
        g.setFill(INK);
        g.fillRect(2, 2, right, 16);
        g.fillRect(0, 4, right + 2, 12);
        g.setFill(accent.interpolate(INK, .42));
        g.fillRect(4, 2, right - 2, 2);
        g.fillRect(4, 16, right - 2, 2);
        g.fillRect(2, 6, 2, 8);
        g.fillRect(right, 6, 2, 8);
        g.setFill(accent);
        g.fillRect(8, 6, 4, 8);
        g.fillRect(6, 8, 8, 4);
        g.setFill(Color.web("#edf4fb"));
        g.fillRect(8, 8, 2, 2);
        g.setFill(INK);
        g.fillText(text, TEXT_X + 2, 5);
        g.setFill(Color.web("#edf4fb"));
        g.fillText(text, TEXT_X, 3);
    }
}
