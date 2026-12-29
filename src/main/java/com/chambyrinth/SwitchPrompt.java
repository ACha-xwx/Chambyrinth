package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

/** A compact prompt below the reticle. Only the other carried weapon is eligible. */
final class SwitchPrompt extends Canvas {
    private static final Color PERFECT = Color.web("#ffdc79"), QUICK = Color.web("#75edff");
    private static final Color INK = Color.web("#060f21", .90);
    SwitchPrompt(String font) {
        super(208, 24);
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
        var g = getGraphicsContext2D();
        g.setFont(Font.font(font, 13));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
    }
    void update(WeaponState guns, Point2D cursor, double width, double height) {
        update(guns,cursor,width,height,"Q");
    }

    void update(WeaponState guns, Point2D cursor, double width, double height, String switchKey) {
        var combo = guns.combos;
        var next = guns.nextUnlockedWeapon();
        var option = combo.preview(guns.equipped(), next);
        var move = option != null ? option : combo.active() != null ? combo.active() : combo.feedback();
        if (move == null) {
            setVisible(false);
            setAccessibleText(null);
            return;
        }
        String text = option != null ? "[" + switchKey + "] " + move.grade()
                : move.label() + (combo.active() == move && move.automaticRounds() == 0
                        ? move.sustained() ? "  生效中" : "  下一枪" : "");
        double w = option != null ? Math.min(getWidth(),108+10*(switchKey.length()-1)) : getWidth();
        var g = getGraphicsContext2D();
        g.clearRect(0,0,getWidth(),getHeight());
        g.setFill(INK);
        g.fillRoundRect((getWidth()-w)/2,0,w,getHeight(),6,6);
        g.setFill(move.perfect() ? PERFECT : QUICK);
        g.fillText(text,getWidth()/2,getHeight()/2,w-12);
        setAccessibleText(text);
        double x = Math.clamp(cursor.getX()-getWidth()/2,4,width-getWidth()-4);
        double y = cursor.getY() > height-80 ? cursor.getY()-48 : cursor.getY()+24;
        y = Math.clamp(y,4,height-getHeight()-32);
        // Leave the corner HUDs legible when aiming at the screen edges.
        if (x < CombatHudLayout.LEFT_STACK_RIGHT) y = Math.max(y, CombatHudLayout.LEFT_STACK_BOTTOM);
        if (x+getWidth() > width-CombatNavigationHud.MAP_WIDTH-24)
            y = Math.max(y,CombatNavigationHud.MAP_HEIGHT+24);
        if (y+getHeight() > height-CombatLoadoutHud.HEIGHT-24)
            x = Math.max(x,CombatLoadoutHud.WIDTH+24);
        relocate(x,y);
        setVisible(true);
    }

}
