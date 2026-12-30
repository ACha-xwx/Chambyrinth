package com.chambyrinth;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import java.util.EnumMap;

final class CombatModHint extends Canvas {
    static final int WIDTH = 340, HEIGHT = 24;
    private static final double SHOW_TIME = 2.0;
    private static final int ICON_X = 6, ICON_Y = 4, TEXT_X = 28;
    private static final Color INK = Color.web("#050A14");
    private static final Color FACE = Color.web("#0B1726", .95);
    private static final Color WELL = Color.web("#07101C");
    private static final Color PAPER = Color.web("#EDF4FB");
    private final EnumMap<WeaponMod.Slot, WeaponMod> seen = new EnumMap<>(WeaponMod.Slot.class);
    private double remaining;
    private WeaponMod shown;
    private WeaponState.Profile gun;

    CombatModHint(String fontFamily, WeaponState weapons) {
        super(WIDTH, HEIGHT);
        setId("hud-mod-hint");
        setVisible(false);
        setAccessibleRole(javafx.scene.AccessibleRole.TEXT);
        var g = getGraphicsContext2D();
        g.setFont(Font.font(fontFamily, 12));
        g.setTextBaseline(VPos.CENTER);
        g.setImageSmoothing(false);
        gun = weapons.equipped();
        for (var slot : WeaponMod.Slot.values()) seen.put(slot, weapons.installed(slot));
    }

    void update(double dt, WeaponState weapons) {
        if (gun != weapons.equipped()) {
            gun = weapons.equipped();
            for (var slot : WeaponMod.Slot.values()) seen.put(slot, weapons.installed(slot));
            remaining = 0;
            shown = null;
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
            Color accent = Color.web(installed.theme.color);
            shown = installed;
            String message = "已安装 " + installed.name + " · " + installed.theme.name + "流派";
            setAccessibleText(message + "，" + installed.detailsFor(gun));
            paint(installed, accent, message);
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

    private void paint(WeaponMod mod, Color accent, String text) {
        var g = getGraphicsContext2D();
        g.clearRect(0, 0, getWidth(), getHeight());
        var measure = new javafx.scene.text.Text(text);
        measure.setFont(g.getFont());
        int w = Math.min((int) getWidth(), (int) Math.ceil((TEXT_X + measure.getLayoutBounds().getWidth() + 12) / 2) * 2);

        // Stepped V3 cut-corner toast with 2px ink outline, theme rim, and 1:1 native 16x16 ModArt socket.
        WorkshopFramePainter.fillOctagon(g, 0, 0, w, HEIGHT, 4, INK);
        WorkshopFramePainter.fillOctagon(g, 2, 2, w - 2, HEIGHT - 2, 2, accent.interpolate(INK, .25));
        g.setFill(FACE);
        g.fillRect(4, 4, w - 8, HEIGHT - 8);
        g.setFill(accent);
        g.fillRect(6, 2, w - 12, 2);
        g.fillRect(2, 6, 2, HEIGHT - 12);

        // Left/right ink dividers framing the 16x16 native ModArt socket without eating into the 2px top/bottom frame.
        g.setFill(INK);
        g.fillRect(ICON_X - 1, ICON_Y, 18, 16);
        g.setFill(WELL);
        g.fillRect(ICON_X, ICON_Y, 16, 16);
        g.drawImage(ModArt.icon(mod), ICON_X, ICON_Y, 16, 16);

        double maxTextWidth = Math.max(0, w - TEXT_X - 8);
        g.setFill(INK);
        g.fillText(text, TEXT_X + 1, HEIGHT / 2.0 + 1, maxTextWidth);
        g.setFill(PAPER);
        g.fillText(text, TEXT_X, HEIGHT / 2.0, maxTextWidth);
    }
}
