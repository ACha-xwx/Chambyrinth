package com.chambyrinth;

import com.chambyrinth.PauseButton.Decoration;
import com.chambyrinth.PauseButton.Tier;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.text.TextAlignment;


abstract class FieldGuidePanel extends PauseSubmenu {
    final PauseButton back;
    private final javafx.scene.shape.Rectangle marker = new javafx.scene.shape.Rectangle(144,3,javafx.scene.paint.Color.web("#FFE080"));
    private final Pane cards = new Pane();
    private final PauseButton[] tabs;

    FieldGuidePanel(String font, String title, Runnable journal, Runnable depart, String... names) {
        super(1024,594,190,title,font);
        tabs = new PauseButton[names.length];
        place(cards,42,122,940,354);
        rule(42,482,940);
        back = button("回到手记",Tier.STANDARD,journal);
        place(back,48,513,202,48);
        place(button("出发",Tier.PRIMARY,depart),772,513,202,48);
        int start = 521 - 110*names.length;
        for (int i=0;i<tabs.length;i++) {
            int index = i;
            tabs[i] = button(names[i],Tier.BRASS,() -> display(index));
            place(tabs[i],start+i*220,60,202,48);
        }
        place(marker,start+29,113,144,3);
        focusArrows();
    }

    final PauseButton button(String text,Tier tier,Runnable action) {
        return new PauseButton(text,font,tier,202,48,Decoration.NONE,null,action);
    }

    final void display(int tab) {
        marker.setTranslateX(tab*220);
        for (int i=0;i<tabs.length;i++) tabs[i].setOpacity(i==tab ? 1 : .65);
        clearCards();
        populate(tab);
    }
    abstract void populate(int tab);
    final void clearCards() { cards.getChildren().clear(); }
    interface Portrait { void draw(GraphicsContext g,int x,int y,int size); }
    final void card(int total, MillStory.Entry entry, Portrait portrait) {
        int index = cards.getChildren().size();
        var tile = new Pane();
        boolean large = total<=2;
        boolean compact = total>6;
        int w = large ? 440 : 460, h = large ? 330 : compact ? 82 : 112;
        int x = total==1 ? 250 : (large ? 15 : 0) + index%2*480;
        int y = large ? 12 : compact ? index/2*88 : (3-(total+1)/2)*59 + index/2*118;
        tile.setManaged(false);
        tile.resizeRelocate(x,y,w,h);
        var face = new Canvas(w,h);
        var brush = face.getGraphicsContext2D();
        brush.setImageSmoothing(false);
        PauseFramePainter.drawRecessedBox(brush,0,0,w,h);
        int size = large ? 150 : compact ? 64 : 88;
        portrait.draw(brush,large ? 145 : compact ? 10 : 12,large ? 24 : compact ? 9 : 12,size);
        var name = label(entry.name(),large ? 26 : compact ? 18 : 21,"#FFE080");
        var hint = label(entry.advice(),large ? 21 : compact ? 15 : 18,"#E2EEF8");
        hint.setWrapText(true);
        hint.setLineSpacing(compact ? 3 : 5);
        if (large) {
            name.setAlignment(Pos.CENTER);
            hint.setAlignment(Pos.CENTER);
            hint.setTextAlignment(TextAlignment.CENTER);
        }
        name.setManaged(false);
        hint.setManaged(false);
        name.resizeRelocate(large ? 20 : compact ? 86 : 112,large ? 180 : compact ? 6 : 10,
                large ? 400 : compact ? 360 : 334,compact ? 26 : 36);
        hint.resizeRelocate(large ? 36 : compact ? 86 : 112,large ? 220 : compact ? 31 : 43,
                large ? 368 : compact ? 360 : 334,large ? 84 : compact ? 46 : 58);
        tile.getChildren().addAll(face,name,hint);
        cards.getChildren().add(tile);
    }

}
