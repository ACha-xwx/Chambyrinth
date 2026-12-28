package com.chambyrinth;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import java.util.EnumMap;

final class CombatModHint extends Canvas {
    private static final int WIDTH = 340;
    private static final double SHOW_TIME = 2.0;
    private static final int TEXT_X = 18;
    private static final Color INK = Color.web("#050a14");
    private final EnumMap<WeaponMod.Slot, WeaponMod> seen = new EnumMap<>(WeaponMod.Slot.class);
    private Color accent = Color.WHITE;
    private double remaining;
    private WeaponMod shown;
    private WeaponState.Profile gun;

    CombatModHint(String fontFamily, WeaponState weapons) {
        super(WIDTH, 20);
        setId("hud-mod-hint");
        setVisible(false);
        setAccessibleRole(javafx.scene.AccessibleRole.TEXT);
        var g = getGraphicsContext2D();
        g.setFont(Font.font(fontFamily, 12));
        g.setTextBaseline(VPos.TOP);
        g.setImageSmoothing(false);
        gun = weapons.equipped();
        for (var slot : WeaponMod.Slot.values()) seen.put(slot, weapons.installed(slot));
    }

    void update(double dt, WeaponState weapons) {
        if (gun!=weapons.equipped()) {
            gun=weapons.equipped();
            for (var slot : WeaponMod.Slot.values()) seen.put(slot, weapons.installed(slot));
            remaining=0;
            shown=null;
            setVisible(false);
            setAccessibleText(null);
            return;
        }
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
            shown = installed;
            String message = "已安装 " + installed.name+" · "+installed.theme.name+"流派";
            setAccessibleText(message + "，" + installed.detailsFor(gun));
            paint(message);
            remaining = SHOW_TIME;
            setOpacity(1);
            setVisible(true);
        } else if (remaining > 0) {
            remaining = weapons.installed(shown.slot) == shown ? Math.max(0, remaining - dt) : 0;
            setOpacity(Math.min(1, remaining / .25));
            if (remaining == 0) {
                setVisible(false);
                setAccessibleText(null);
                shown = null;
            }
        }
    }

    private void paint(String text) {
        var g = getGraphicsContext2D();
        g.clearRect(0, 0, getWidth(), getHeight());
        var measure = new javafx.scene.text.Text(text);
        measure.setFont(g.getFont());
        int w = Math.min((int) getWidth(), (int) Math.ceil((TEXT_X + measure.getLayoutBounds().getWidth() + 10) / 2) * 2);
        g.setFill(INK);
        g.fillRect(2, 2, w - 4, 16);
        g.fillRect(0, 4, w, 12);
        g.setFill(accent.interpolate(INK, .42));
        g.fillRect(4, 2, w - 8, 2);
        g.fillRect(4, 16, w - 8, 2);
        g.fillRect(2, 6, 2, 8);
        g.fillRect(w - 4, 6, 2, 8);
        g.setFill(accent);
        g.fillRect(8, 6, 4, 8);
        g.fillRect(6, 8, 8, 4);
        g.setFill(Color.web("#edf4fb"));
        g.fillRect(8, 8, 2, 2);
        double maxTextWidth = Math.max(0, w - TEXT_X - 8);
        g.setFill(INK);
        g.fillText(text, TEXT_X + 2, 5, maxTextWidth);
        g.setFill(Color.web("#edf4fb"));
        g.fillText(text, TEXT_X, 3, maxTextWidth);
    }
}
