package com.chambyrinth;

import javafx.geometry.VPos;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

/** Single payline. Spinning symbols are decorative, the stopped faces come from the actual roll. */
final class BattleSlotHud extends Group {
    private static final Color BORDER_INK = Color.web("#050a14"), PANEL_BASE = Color.web("#0b1422",.94),
            PANEL_TOP = Color.web("#111f33",.96), TROUGH = Color.web("#070e1b"), STEEL = Color.web("#3c5873"),
            SHEEN = Color.web("#8eabc8"), BRASS = Color.web("#d6a03e"), GOLD = Color.web("#ffd27c"),
            GOLD_HI = Color.web("#fff4c2"), WHITE = Color.web("#f4f7e9"), MINT = Color.web("#70e3dc"),
            MINT_HI = Color.web("#c2fff9");
    private final Canvas gauge = new Canvas(196,46);
    private final Canvas reels = new Canvas(340,190);
    private final Rectangle shade;
    private final Font small, medium, heading;
    private int lastCharge = -1, stopped;
    private String lastStatus;
    private boolean lastReady;

    BattleSlotHud(String font, double width, double height) {
        setManaged(false);
        setMouseTransparent(true);
        small = Font.font(font,14);
        medium = Font.font(font,16);
        heading = Font.font(font,22);
        shade = new Rectangle(width,height,Color.web("#030917",.57));
        gauge.relocate(16,158);
        reels.relocate((width-reels.getWidth())/2,(height-reels.getHeight())/2);
        gauge.setId("battle-slot-meter");
        reels.setId("battle-slot-reels");
        getChildren().addAll(gauge,shade,reels);
        for (var canvas : new Canvas[]{gauge,reels}) {
            var g = canvas.getGraphicsContext2D();
            g.setTextBaseline(VPos.CENTER);
            g.setImageSmoothing(false);
        }
    }

    void render(BattleSlot slot, boolean inBattle) {
        boolean rolling = slot.spinning();
        shade.setVisible(rolling);
        reels.setVisible(rolling);
        gauge.setVisible(!rolling);
        if (rolling) {
            drawReels(slot);
            return;
        }
        stopped=0;
        boolean ready = slot.full() && inBattle;
        String status = ready ? "[R] 摇奖" : slot.charge()+" / 100";
        for (var prize:BattleSlot.SYMBOLS) {
            if (slot.active(prize)) {
                status = prize.title+"  "+(int)Math.ceil(slot.remaining(prize))+" 秒"+(ready?"  [R]":"");
                break;
            }
        }
        if (slot.showingResult()) status = slot.roll().prize().title+"  "+(slot.roll().prize()==BattleSlot.Result.MIXED?"保底":"三连");
        if (lastCharge==slot.charge() && lastReady==ready && status.equals(lastStatus)) return;
        lastStatus=status;
        lastReady=ready;
        lastCharge=slot.charge();
        var g = gauge.getGraphicsContext2D();
        g.clearRect(0,0,196,46);
        g.setFill(BORDER_INK);
        g.fillRect(0,0,196,46);
        g.setFill(slot.full()?BRASS:STEEL);
        g.fillRect(2,2,192,42);
        g.setFill(PANEL_BASE);
        g.fillRect(4,4,188,38);
        g.setFill(PANEL_TOP);
        g.fillRect(4,4,188,20);
        g.setFill(slot.full()?GOLD:SHEEN);
        g.fillRect(4,2,188,2);
        g.setFill(slot.full()?GOLD:MINT);
        g.setFont(small);
        g.setTextAlign(TextAlignment.LEFT);
        g.fillText("转机槽",10,16);
        g.setTextAlign(TextAlignment.RIGHT);
        g.setFill(ready || slot.showingResult() ? GOLD : WHITE);
        g.fillText(status,186,16,126);
        for(int i=0;i<10;i++) {
            int sx = 9+18*i;
            g.setFill(TROUGH);
            g.fillRect(sx-1,29,18,10);
            g.setFill(STEEL);
            g.fillRect(sx,30,16,8);
            int filled = Math.clamp(lastCharge-i*10,0,10);
            if (filled > 0) {
                int w = (int) Math.round(filled*1.6);
                g.setFill(slot.full()?GOLD:MINT);
                g.fillRect(sx,30,w,8);
                g.setFill(slot.full()?GOLD_HI:MINT_HI);
                g.fillRect(sx,30,w,2);
            }
        }
        gauge.setAccessibleText("转机槽 "+lastCharge+" / 100 "+status);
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
