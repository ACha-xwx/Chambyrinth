package com.chambyrinth;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

/** Fixed beside the reserve weapon, between the attachment slots and the potion. */
final class SwitchPrompt extends Canvas {
    private static final Color PERFECT = Color.web("#ffdc79"), QUICK = Color.web("#75edff");
    private static final Color INK = Color.web("#060f21", .90);
    SwitchPrompt(String font) {
        super(134, 36);
        relocate(58, 284);
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
        var g = getGraphicsContext2D();
        g.setImageSmoothing(false);
        g.setFont(Font.font(font, 12));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
    }
    void update(WeaponState guns) {
        update(guns,"Q");
    }

    void update(WeaponState guns, String switchKey) {
        var combo = guns.combos;
        var next = guns.nextUnlockedWeapon();
        var option = combo.preview(guns.equipped(), next);
        var move = option != null ? option : combo.active() != null ? combo.active() : combo.feedback();
        if (move == null) {
            setVisible(false);
            setAccessibleText(null);
            return;
        }
        String key = option != null ? "[" + switchKey + "] " : "";
        String state = "";
        if (option == null && combo.active() == move && move.automaticRounds() == 0)
            state = move.sustained() ? "  生效中" : "  下一枪";
        var skill = move.skill();
        var color = move.perfect() ? PERFECT : QUICK;
        var g = getGraphicsContext2D();
        g.clearRect(0,0,getWidth(),getHeight());
        g.setFill(INK);
        g.fillRect(0,0,getWidth(),getHeight());
        g.setFill(color);
        g.fillRect(0,2,2,getHeight()-4);
        g.fillText(key + move.grade() + state,68,9,126);
        if (skill.from == null) {
            g.save();
            g.translate(1,11);
            CombatManual.shield(g,color);
            g.restore();
        } else drawGun(skill.from, 19);
        g.fillRect(33,25,8,2);
        g.fillRect(37,23,2,6);
        drawGun(skill.to,56);
        g.setFill(Color.web("#EDF7FD"));
        g.fillText(skill.title,101,26,60);
        setAccessibleText(key + move.label() + state);
        setVisible(true);
    }
    private void drawGun(WeaponState.Profile gun,int x) {
        var image = PixelArt.weaponSprite(gun);
        double scale = Math.min(24/image.getWidth(),15/image.getHeight());
        int w = (int)Math.round(image.getWidth()*scale), h = (int)Math.round(image.getHeight()*scale);
        getGraphicsContext2D().drawImage(image,x-w/2,26-h/2,w,h);
    }
}
