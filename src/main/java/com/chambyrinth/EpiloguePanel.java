package com.chambyrinth;

import com.chambyrinth.PauseButton.Decoration;
import com.chambyrinth.PauseButton.Tier;
import javafx.geometry.Pos;
import javafx.scene.image.Image;

/** In the cellar, the letter found under the lamp gains a second side. */
final class EpiloguePanel extends PauseSubmenu {
    final PauseButton back;
    private PauseButton share;

    EpiloguePanel(String font, MillStory story, Runnable close) {
        super(920, 492, 172, "第一章 · 初现转机", font);
        setId("mill-epilogue");
        recess(42,72,360,280);
        section("磨坊地窖   /   饼纸背面",434,66,440,"#FFE080");
        var letter = label("饼纸背面是阿禾的字：\n「爹，脏水从河底的铁门往外涌。我下去顶住插销，没想到门从里头锁死了。」\n\n走到石阶尽头，老麦掀开地窖的铁盖。一只白骨手伸出来，指了指他给阿禾留的饼。",19,"#FFE6B2");
        letter.setAlignment(Pos.TOP_LEFT);
        letter.setWrapText(true);
        letter.setLineSpacing(5);
        place(letter,448,105,420,252);
        rule(42,372,832);
        g.setImageSmoothing(false);
        var detail = label("",17,"#B4EAF7");
        detail.setWrapText(true);
        detail.setLineSpacing(5);
        place(detail,50,390,416,72);
        back = new PauseButton("返回结算",font,Tier.STANDARD,174,46,Decoration.ESC,null,close);
        Runnable draw = () -> {
            String id = story.shared ? "cellar-key" : "cellar";
            var art = new Image(getClass().getResource("/art/story/"+id+".png").toExternalForm());
            g.drawImage(art,46,76,352,272);
            if (story.shared) {
                letter.setText("白骨手接过半张饼，缩回铁盖底下。再伸出来时，手心里多了把铜钥匙。\n\n钥匙柄上刻着两行字：\n「白骨地牢\n  送餐请走侧门」");
                detail.setText("老麦把剩下的半张饼包好，塞进你手里。\n「带上转机。见着阿禾，记得让她趁热吃。」");
            } else {
                detail.setText("老麦瞅瞅那只手，又瞅瞅你。\n「你说，它认不认识去侧门的路？」");
            }
        };
        share = new PauseButton("分它半块",font,Tier.BRASS,188,46,Decoration.NONE,null,() -> {
            story.shared = true;
            GameSound.PICKUP.play();
            draw.run();
            share.setVisible(false);
            back.requestFocus();
        });
        share.setVisible(!story.shared);
        place(share,480,406,188,46);
        place(back,694,406,174,46);
        draw.run();
        focusArrows();
    }
}
