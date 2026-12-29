package com.chambyrinth;

import com.chambyrinth.PauseButton.Decoration;
import com.chambyrinth.PauseButton.Tier;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;

/** A conversation stays anchored below the two characters, without leaving the room. */
final class RiverDialogue extends PauseSubmenu {
    private final Label line = label("",23,"#FFF2CE");
    private final HBox choices = new HBox(16);
    private final Runnable leave;
    private final InputRouter router;
    private final java.util.List<MillStory.Topic> topics = new java.util.ArrayList<>();

    RiverDialogue(String font, MillStory story, MillStory.Page page, int stage, Runnable leave) {
        this(font,story,page,stage,leave,new InputRouter(null));
    }

    RiverDialogue(String font, MillStory story, MillStory.Page page, int stage, Runnable leave, InputRouter router) {
        super(1024,242,136,"老麦",font);
        this.leave = leave;
        this.router = router;
        var portrait = new Image(getClass().getResource("/art/story/miller.png").toExternalForm());
        g.setImageSmoothing(false);
        double scale = Math.min(148/portrait.getWidth(),168/portrait.getHeight());
        double w = portrait.getWidth()*scale, h = portrait.getHeight()*scale;
        g.drawImage(portrait,111-w/2,211-h,w,h);
        line.setWrapText(true);
        line.setAlignment(Pos.CENTER_LEFT);
        line.setLineSpacing(8);
        place(line,204,54,770,96);
        choices.setAlignment(Pos.CENTER_RIGHT);
        place(choices,193,164,783,48);
        focusArrows();
        addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED,e -> {
            if ((e.getCode()==KeyCode.LEFT || e.getCode()==KeyCode.RIGHT) && GameUi.moveFocus(this,e.getCode()==KeyCode.LEFT)) e.consume();
        });
        topics.add(new MillStory.Topic(story.question(stage,page),story.reply(stage,page)));
        topics.add(story.localTip(stage));
        topics.add(new MillStory.Topic("有什么危险？",story.warning(stage)));
        converse(story.greeting(stage));
    }

    void advance() {
        for (var node : choices.getChildren()) {
            if (node.isFocused()) { ((PauseButton)node).fire(); return; }
        }
        ((PauseButton)choices.getChildren().getFirst()).fire();
    }

    private void converse(String words) {
        line.setText(router.storyKeys(words));
        GameUi.reveal(line);
        choices.getChildren().clear();
        for (var topic : topics) {
            int width = Math.max(164,topic.question().length()*18+54);
            option(topic.question(),width,topic==topics.getFirst() ? Tier.BRASS : Tier.STANDARD,() -> {
                topics.remove(topic);
                converse(topic.answer());
            });
        }
        option("告辞",124,topics.isEmpty() ? Tier.PRIMARY : Tier.STANDARD,leave);
        GameUi.focusFirst(choices);
    }

    private void option(String text,int width,Tier tier,Runnable action) {
        choices.getChildren().add(new PauseButton(text,font,tier,width,46,Decoration.NONE,null,action));
    }
}
