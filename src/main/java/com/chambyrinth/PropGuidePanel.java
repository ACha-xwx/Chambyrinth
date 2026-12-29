package com.chambyrinth;

import com.chambyrinth.PauseButton.Tier;
import javafx.scene.canvas.GraphicsContext;
import java.util.List;
import java.util.ArrayList;

final class PropGuidePanel extends FieldGuidePanel {
    private record Section(String title,List<RiverProp> items) {}
    private final List<Section> sections;
    private final PauseButton next;
    private List<RiverProp> entries;
    private final InputRouter router;
    private int offset;

    private static List<Section> sections(RiverProp.Guide props, MeadowStudyLayout room) {
        var tabs = new ArrayList<Section>();
        var local = List.copyOf(RiverProp.inRoom(room));
        if (!local.isEmpty()) tabs.add(new Section(room.title,local));
        if (!props.fresh().isEmpty() && !props.fresh().equals(local))
            tabs.add(new Section("本关新道具",props.fresh()));
        if (local.isEmpty() || !props.all().equals(local))
            tabs.add(new Section(tabs.isEmpty() ? "本关道具" : "本关全部",props.all()));
        return tabs;
    }

    PropGuidePanel(String font,int stage,RiverProp.Guide props,MeadowStudyLayout room,Runnable journal,Runnable depart) {
        this(font,stage,props,room,journal,depart,new InputRouter(null));
    }
    PropGuidePanel(String font,int stage,RiverProp.Guide props,MeadowStudyLayout room,Runnable journal,Runnable depart,InputRouter router) {
        this(font,stage,sections(props,room),journal,depart,router);
    }
    private PropGuidePanel(String font,int stage,List<Section> sections,Runnable journal,Runnable depart,InputRouter router) {
        super(font,"道具手记   1-"+stage,journal,depart,sections.stream().map(Section::title).toArray(String[]::new));
        this.sections = sections;
        this.router = router;
        next = button("下一页",Tier.BRASS,() -> {
            offset = offset+6 < entries.size() ? offset+6 : 0;
            drawPage();
        });
        place(next,411,513,202,48);
        if (sections.getFirst().items().isEmpty()) place(label("这一带没有特殊道具。",22,"#FFE080"),391,260,300,50);
        display(0);
    }

    @Override void populate(int tab) {
        entries = sections.get(tab).items();
        offset = 0;
        drawPage();
    }
    private void drawPage() {
        clearCards();
        int count = Math.min(6,entries.size()-offset);
        next.setVisible(entries.size()>6);
        next.setText(offset==0 ? "1/2  下一页" : "2/2  上一页");
        for (var item : entries.subList(offset,offset+count))
            card(count,new MillStory.Entry(item.entry.name(),router.storyKeys(item.entry.advice())),(g,x,y,size) -> drawItem(g,item,x,y,size));
    }
    private static void drawItem(GraphicsContext g,RiverProp item,int x,int y,int size) {
        if (item==RiverProp.SPIKE) {
            var spike = new MeadowFx("nature/earth-spike",size);
            spike.sample(.18);
            var frame = spike.view.getViewport();
            g.drawImage(spike.view.getImage(),frame.getMinX(),frame.getMinY(),frame.getWidth(),frame.getHeight(),x,y,size,size);
            return;
        }
        var image = MeadowStudyRoom.image(item.image).getImage();
        double scale = .86*size/Math.max(image.getWidth(),image.getHeight());
        double w = scale*image.getWidth(), h = scale*image.getHeight();
        g.drawImage(image,x+(size-w)/2,y+(size-h)/2,w,h);
    }
}
