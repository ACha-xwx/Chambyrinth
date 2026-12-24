package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Random;

/** Planar scatter plus a vertical ballistic arc, projected onto the pixel grid. */
final class DamageNumbers {
    private static final int LIMIT = 96;
    private static final Color OUTLINE=Color.web("#39272c"), CRITICAL=Color.web("#ff625a"),
            SHIELD=Color.web("#8be7ff"), HEALTH=Color.web("#ff9a77"), COIN=Color.web("#ffd467");
    private static final int[] GLYPHS = {
        0b111_101_101_101_111, 0b010_110_010_010_111, 0b111_001_111_100_111,
        0b111_001_111_001_111, 0b101_101_111_001_001, 0b111_100_111_001_111,
        0b111_100_111_101_111, 0b111_001_010_010_010, 0b111_101_111_101_111,
        0b111_101_111_001_111, 0b000_000_000_000_010, 0b000_000_111_000_000,
        0b010_010_111_010_010
    };
    private final Group layer;
    private final Random motion = new Random();
    private final ArrayList<Number> active = new ArrayList<>();
    private final ArrayDeque<Number> spare = new ArrayDeque<>();
    private double angle;

    DamageNumbers(Group layer) { this.layer = layer; angle = motion.nextDouble()*Math.PI*2; }

    static String format(double value) {
        double rounded = Math.round(value * 100) / 100.0;
        if (rounded == Math.rint(rounded)) return Long.toString(Math.round(rounded));
        String digits=String.format(Locale.ROOT, "%.2f", rounded);
        return digits.endsWith("0") ? digits.substring(0,digits.length()-1) : digits;
    }

    void emit(Point2D origin, double amount, boolean critical) {
        if (amount <= 0) return;
        emit(origin,format(amount),critical?CRITICAL:Color.WHITE,false);
    }

    void emitPlayer(Point2D origin,int shieldLost,int healthLost) {
        int loss=shieldLost+healthLost;
        if(loss<=0) return;
        emit(origin,"-"+loss,healthLost>0?HEALTH:SHIELD,true);
    }

    void emitCoinReward(Point2D origin,int amount) {
        if(amount>0) emit(origin,"+"+amount,COIN,false);
    }

    private void emit(Point2D origin,String label,Color color,boolean player) {
        Number n = active.size() == LIMIT ? active.removeFirst() : spare.pollFirst();
        if (n == null) n = new Number();
        if (n.canvas.getParent()==null) layer.getChildren().add(n.canvas);
        n.canvas.setId(player?"player-damage":null);
        n.canvas.setViewOrder(-2);
        angle += 2.399963 + motion.nextDouble(-.28,.28);
        double speed = motion.nextDouble(20,38);
        n.vx = Math.cos(angle) * speed;
        n.vy = Math.sin(angle) * speed * .62;
        n.lift = motion.nextDouble(46,65);
        n.life = motion.nextDouble(.60,.77);
        n.x = origin.getX() + 5*Math.cos(angle);
        n.y = origin.getY() - 4 + 3*Math.sin(angle);
        n.age = 0;
        n.draw(label,color);
        n.position();
        active.add(n);
    }

    void update(double dt) {
        for (int i=active.size()-1;i>=0;i--) {
            Number n=active.get(i);
            n.age+=dt;
            if (n.age < n.life) n.position();
            else {
                active.remove(i);
                layer.getChildren().remove(n.canvas);
                spare.addLast(n);
            }
        }
    }

    private static final class Number {
        final Canvas canvas = new Canvas();
        double age,life,x,y,vx,vy,lift;
        void draw(String value, Color tint) {
            int width = value.length()*4+1;
            canvas.setWidth(width);
            canvas.setHeight(7);
            var g=canvas.getGraphicsContext2D();
            g.clearRect(0,0,width,7);
            // A single shared silhouette keeps adjoining digits and decimal points readable over light grass.
            for (int pass=0;pass<2;pass++) {
                g.setFill(pass==0?OUTLINE:tint);
                for(int i=0;i<value.length();i++) {
                    char c=value.charAt(i);
                    int glyph=switch(c){case '.'->10;case '-'->11;case '+'->12;default->c-'0';};
                    int bits=GLYPHS[glyph];
                    for(int bit=0;bit<15;bit++) if((bits & (1<<(14-bit)))!=0) {
                        int px=1+i*4+bit%3, py=1+bit/3;
                        if(pass==0) g.fillRect(px-1,py-1,3,3);
                        else g.fillRect(px,py,1,1);
                    }
                }
            }
        }
        void position() {
            canvas.setTranslateX(Math.rint(x+vx*age-canvas.getWidth()/2));
            canvas.setTranslateY(Math.rint(y+vy*age-lift*age+150*age*age-7));
            canvas.setOpacity(Math.clamp((life-age)/.24,0,1));
        }
    }
}
