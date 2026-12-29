package com.chambyrinth;

import com.chambyrinth.PauseButton.Decoration;
import com.chambyrinth.PauseButton.Tier;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

/** The two story pages share the same destination and route. */
final class StoryPanel extends PauseSubmenu {
    StoryPanel(String font, int stage, Image river, MillStory.Page page, String question, String reply,
               Runnable depart, Runnable papers, int count, Runnable guide, Runnable props) {
        this(font,stage,river,page,question,reply,depart,papers,count,guide,props,new InputRouter(null));
    }

    StoryPanel(String font, int stage, Image river, MillStory.Page page, String question, String reply,
               Runnable depart, Runnable papers, int count, Runnable guide, Runnable props, InputRouter router) {
        super(1024, 594, 190, "运粮河手记   1-" + stage, font);
        setId("river-briefing");
        g.setImageSmoothing(false);
        recess(42,64,520,296);
        g.drawImage(river,46,68,512,288);
        g.setFill(Color.rgb(6,16,30,.82));
        g.fillRect(46,296,512,60);
        place(label(page.title(),28,"#FFE080"),66,302,390,46);
        for (int i=0;i<5;i++) {
            g.setFill(Color.web(i < stage ? "#FFE080" : "#587087"));
            g.fillRect(434+i*21,324,15,5);
        }
        var narrative = text(page.story(), 18, "#E2EEF8", 50, 372, 510, 98);
        place(label(page.landmark(),22,"#FFE080"),592,65,390,34);
        text(page.mission(),19,"#FFF2CE",592,101,390,36);
        text(router.storyKeys(page.route()),18,"#E2EEF8",592,142,390,60);
        rule(590,216,392);
        rule(42,482,940);
        var go = action("出发",Tier.PRIMARY,202,depart);
        go.setId("river-depart");
        place(go,772,513,202,48);
        var secondPage = new SimpleBooleanProperty(false);
        var turnPage = action("1/2  下一页",Tier.BRASS,152,() -> secondPage.set(!secondPage.get()));
        secondPage.addListener((obs,old,second) -> {
            narrative.setText(second ? "「" + question + "」\n老麦：" + router.storyKeys(reply) : page.story());
            narrative.setTextFill(Color.web(second ? "#FFE6A8" : "#E2EEF8"));
            turnPage.setText(second ? "2/2  上一页" : "1/2  下一页");
        });
        place(turnPage,48,513,152,48);
        var bag = action("纸条  " + count,Tier.STANDARD,154,papers);
        bag.setDisable(count == 0);
        place(bag,218,513,154,48);
        place(label("Esc 跳过    "+router.keyLabel(InputRouter.Action.STORY_JOURNAL)+" 重读手记",17,"#ADC5DA"),410,527,345,22);
        var newcomers = GrassRoster.introduced(stage);
        var art = new EnemyArt();
        int slots = newcomers.size() + (stage == 3 || stage == 5 ? 1 : 0);
        int size = slots >= 3 ? 100 : 108;
        int step = slots >= 3 ? 114 : 128;
        int x = slots == 1 ? 733 : slots == 2 ? 669 : 786 - (size + (slots - 1) * step) / 2;
        int y = slots >= 3 ? 255 : 251;
        for (var kind : newcomers) {
            BestiaryPanel.drawEnemy(g,art,kind,GrassEnemy.EliteType.NONE,x,y,size);
            x += step;
        }
        if (stage == 3 || stage == 5) BestiaryPanel.drawBoss(g,stage,x,y,size);
        place(action("查看新怪物",Tier.BRASS,182,guide),593,393,182,48);
        place(action("道具手记",Tier.BRASS,182,props),794,393,182,48);
        focusArrows();
    }

    private Label text(String value, int size, String color, int x,int y,int w,int h) {
        var line = label(value,size,color);
        line.setWrapText(true);
        line.setAlignment(Pos.CENTER_LEFT);
        line.setLineSpacing(7);
        place(line,x,y,w,h);
        return line;
    }
    private PauseButton action(String title,Tier tier,int w,Runnable callback) {
        return new PauseButton(title,font,tier,w,48,Decoration.NONE,null,callback);
    }
}
