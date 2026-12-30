package com.chambyrinth;

import com.chambyrinth.PauseButton.Decoration;
import com.chambyrinth.PauseButton.Tier;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.util.Duration;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

import java.util.List;

/** A short page-turning scene, also used for the illustrated bridge between two floors. */
final class StoryScene extends PauseSubmenu {
    private final Canvas plate = new Canvas(512,288);
    private final Label title = label("",26,"#FFE080");
    private final Label scene = paragraph("#E2EEF8",124);
    private final Label words = paragraph("#FFE6B2",236);
    private final Label footer = label("",18,"#A7DFE7");
    private final PauseButton next;
    private int index;

    private StoryScene(String font, String heading, String cancel, Runnable leave, Runnable repeat) {
        super(1064,480,202,heading,font);
        recess(42,68,520,296);
        place(plate,46,72,512,288);
        place(title,594,72,430,40);
        rule(42,380,980);
        place(footer,48,398,384,48);
        next = new PauseButton("",font,Tier.PRIMARY,208,48,Decoration.NONE,null,()->{});
        place(next,812,398,208,48);
        if (repeat != null) place(new PauseButton("再转一轮",font,Tier.BRASS,160,48,Decoration.NONE,null,repeat),446,398,160,48);
        place(new PauseButton(cancel,font,Tier.STANDARD,170,48,Decoration.ESC,null,leave),624,398,170,48);
        focusArrows();
        addEventFilter(KeyEvent.KEY_PRESSED,e -> {
            if ((e.getCode()==KeyCode.LEFT || e.getCode()==KeyCode.RIGHT) && GameUi.moveFocus(this,e.getCode()==KeyCode.LEFT)) e.consume();
        });
    }

    private Label paragraph(String color,int y) {
        var line=label("",20,color);
        line.setWrapText(true);
        line.setLineSpacing(6);
        line.setAlignment(Pos.TOP_LEFT);
        place(line,594,y,424,116);
        return line;
    }

    static StoryScene workshop(String font, PixelArt art, Image player, int stage,
                               List<RunEconomy.Passive> choices, Runnable choose, Runnable leave) {
        return workshop(font,art,player,stage,choices,choose,leave,new InputRouter(null));
    }

    static StoryScene workshop(String font, PixelArt art, Image player, int stage,
                               List<RunEconomy.Passive> choices, Runnable choose, Runnable leave, InputRouter router) {
        return buildWorkshop(font, art, player, stage, choices, choose, leave, leave, "收起", null, null, router);
    }

    /** Opening background story shown inside the tutorial flow before entering the practice range. */
    static StoryScene trainingIntro(String font, PixelArt art, Image player,
                                    Runnable startTutorial, Runnable back, InputRouter router) {
        return buildWorkshop(font, art, player, 1, List.of(), startTutorial, startTutorial, back,
                "返回工坊", "跳过背景", "开始教程", router);
    }

    private static StoryScene buildWorkshop(String font, PixelArt art, Image player, int stage,
                                            List<RunEconomy.Passive> choices, Runnable choose,
                                            Runnable finish, Runnable cancelAction, String cancelText,
                                            String skipText, String finalActionText, InputRouter router) {
        var panel=new StoryScene(font,stage==1 ? "序幕  ·  转机" : "安全工坊  ·  老匠", cancelText, cancelAction, null);
        panel.setId("workshop-story");
        var beats=MillStory.workshop(stage, !choices.isEmpty());
        if (skipText != null) {
            panel.footer.setPrefWidth(232);
            panel.footer.setMaxWidth(232);
            panel.place(new PauseButton(skipText, font, Tier.STANDARD, 148, 48, Decoration.NONE, null, finish), 296, 398, 148, 48);
        }
        var previous=new PauseButton("上一页",font,Tier.STANDARD,148,48,Decoration.NONE,null,()->{});
        panel.place(previous,458,398,148,48);
        // Only the inset moves. Stop the clock on a fast page turn, Esc, or a scene change.
        var reels=new Timeline();
        for (int tick=1;tick<=12;tick++) {
            int frame=tick;
            reels.getKeyFrames().add(new KeyFrame(Duration.millis(64*tick), e->{
                var g=panel.plate.getGraphicsContext2D();
                g.save();
                g.translate(250,0);
                WorkshopSlotView.drawLessonReels(g,MillStory.Picture.LINE,frame);
                g.restore();
            }));
        }
        panel.sceneProperty().addListener((o,old,now)->{ if (now==null) reels.stop(); });
        Runnable turn=()->{
            reels.stop();
            var beat=beats.get(panel.index);
            previous.setVisible(panel.index>0);
            panel.title.setText(beat.title());
            panel.scene.setText(beat.scene());
            panel.words.setText(beat.words());
            panel.footer.setText((panel.index+1)+" / "+beats.size()+"   "+router.keyLabel(InputRouter.Action.INTERACT)+" 继续");
            boolean lastPage = panel.index + 1 == beats.size();
            panel.next.setText(lastPage && finalActionText != null ? finalActionText : beat.action());
            StoryArt.lesson(panel.plate.getGraphicsContext2D(),art,player,beat.picture(),font,choices,stage);
            if (beat.picture()==MillStory.Picture.LINE) reels.playFromStart();
            GameUi.reveal(panel.plate);
            panel.next.requestFocus();
        };
        previous.setOnAction(e->{ panel.index--; turn.run(); });
        panel.next.setOnAction(e->{
            if (panel.index+1<beats.size()) { panel.index++; turn.run(); }
            else if (beats.get(panel.index).picture()==MillStory.Picture.ABILITY) choose.run();
            else finish.run();
        });
        panel.plate.setOnMouseClicked(e->panel.next.fire());
        turn.run();
        return panel;
    }

    static StoryScene crossing(String font, int stage, MillStory.Crossing text, String destination,
                               Runnable travel, Runnable leave, Runnable repeat) {
        var panel=new StoryScene(font,"运粮河  ·  1-"+stage,"继续探索",leave,repeat);
        panel.setId("river-crossing");
        panel.title.setText(text.title());
        panel.scene.setText(text.scene());
        panel.words.setText(text.words());
        panel.footer.setText((stage==5 ? "下楼结算，或带装备去 2-1" : "前往" + destination) + "     改枪券 +1");
        panel.next.setText(stage==5 ? "沿石阶下去" : "确认传送");
        panel.next.setOnAction(e -> travel.run());
        StoryArt.crossing(panel.plate.getGraphicsContext2D(),stage);
        return panel;
    }

    void advance() {
        if (getScene()!=null && getScene().getFocusOwner() instanceof PauseButton button && button.getParent()==this)
            button.fire();
        else next.fire();
    }
}
