package com.chambyrinth;

import javafx.geometry.VPos;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

/** Single payline. Spinning symbols are decorative, the stopped faces come from the actual roll. */
final class BattleSlotHud extends Group {
    private static final Color STEEL = Color.web("#3c5873"), GOLD = Color.web("#ffd27c"),
            WHITE = Color.web("#f4f7e9");
    private final Canvas reels = new Canvas(340,190);
    private final Rectangle shade;
    private final Font small, medium, heading;
    private int stopped;

    BattleSlotHud(String font, double width, double height) {
        setManaged(false);
        setMouseTransparent(true);
        small = Font.font(font,14);
        medium = Font.font(font,16);
        heading = Font.font(font,22);
        shade = new Rectangle(width,height,Color.web("#030917",.57));
        reels.relocate((width-reels.getWidth())/2,(height-reels.getHeight())/2);
        reels.setId("battle-slot-reels");
        getChildren().addAll(shade, reels);
        var g = reels.getGraphicsContext2D();
        g.setTextBaseline(VPos.CENTER);
        g.setImageSmoothing(false);
        shade.setVisible(false);
        reels.setVisible(false);
    }

    void render(BattleSlot slot) {
        boolean rolling = slot.spinning();
        shade.setVisible(rolling);
        reels.setVisible(rolling);
        if (rolling) drawReels(slot);
        else stopped = 0;
    }

    private void drawReels(BattleSlot slot) {
        double elapsed=slot.spinElapsed();
        var roll=slot.roll();
        var prize=roll.prize();
        var g=reels.getGraphicsContext2D();
        g.clearRect(0,0,340,190);
        PauseFramePainter.draw(g,340,190,92);
        g.setTextAlign(TextAlignment.CENTER);
        g.setFont(heading);
        g.setFill(GOLD);
        g.fillText("绝境老虎机",170,PauseFramePainter.TITLE_CENTER_Y);
        for (int i=0;i<3;i++) {
            int x=42+i*88;
            double stop=BattleSlot.STOP_FIRST+i*BattleSlot.STOP_GAP;
            double t=Math.clamp(elapsed/stop,0,1);
            boolean latched=t>=1;
            if (latched && stopped<=i) {
                stopped=i+1;
                GameSound.REEL_LATCH.play();
            }
            var face=roll.reel(i);
            var color=Color.web(face.theme.color);
            PauseFramePainter.drawRecessedBox(g,x,54,80,86,latched?color:STEEL);
            g.save();
            g.beginPath();
            g.rect(x+4,58,72,78);
            g.clip();
            double pos=(6+2*i)*Math.pow(1-t,1.5);
            int whole=(int)pos;
            for(int j=0;j<2;j++) {
                int y=97+(int)Math.round((j-pos+whole)*80);
                var symbol=BattleSlot.SYMBOLS.get(Math.floorMod(face.ordinal()+whole-j,4));
                g.drawImage(ModArt.themeIcon(symbol.theme),x+16,y-32,48,48);
                g.setFont(small);
                g.setFill(Color.web(symbol.theme.color));
                g.fillText(symbol.title,x+40,y+26);
            }
            g.restore();
        }
        String caption = stopped==3 ? prize.title+(prize==BattleSlot.Result.MIXED?"保底":"三连") : "摇奖中";
        g.setFont(medium);
        g.setFill(stopped==3?GOLD:WHITE);
        g.fillText(caption,170,160);
        if (stopped==3) {
            g.setFont(small);
            g.setFill(WHITE);
            g.fillText(prize.effect,170,178,300);
        }
        reels.setAccessibleText(stopped==3 ? roll.left().title+" · "+roll.center().title+" · "+roll.right().title+"  "+caption+"  "+prize.effect : "绝境老虎机摇奖中");
    }
}
