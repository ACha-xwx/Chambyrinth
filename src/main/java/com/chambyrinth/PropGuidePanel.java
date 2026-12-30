package com.chambyrinth;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class PropGuidePanel extends FieldGuidePanel {
    private static final Color GLINT_BRIGHT = Color.web("#FFF8D4");
    private static final Color GLINT_MID = Color.web("#D6A03E");
    private record Section(String title, List<RiverProp> items) {}
    private final List<Section> sections;
    private final InputRouter router;
    private final Set<RiverProp> knownProps;
    private final Label emptyHint;
    private final Map<RiverProp, Image> propImages = new EnumMap<>(RiverProp.class);

    private static List<Section> sections(RiverProp.Guide props, MeadowStudyLayout room) {
        var tabs = new ArrayList<Section>();
        var local = List.copyOf(RiverProp.inRoom(room));
        if (!local.isEmpty()) tabs.add(new Section(room.title, local));
        if (!props.fresh().isEmpty() && !props.fresh().equals(local))
            tabs.add(new Section("本关新道具", props.fresh()));
        if (local.isEmpty() || !props.all().equals(local))
            tabs.add(new Section("全部道具", props.all()));
        return tabs;
    }

    PropGuidePanel(String font, int stage, RiverProp.Guide props, MeadowStudyLayout room, Runnable journal, Runnable depart) {
        this(font, stage, props, room, (Set<RiverProp>) null, journal, depart, new InputRouter(null));
    }

    PropGuidePanel(String font, int stage, RiverProp.Guide props, MeadowStudyLayout room, Runnable journal, Runnable depart, InputRouter router) {
        this(font, stage, props, room, (Set<RiverProp>) null, journal, depart, router);
    }

    PropGuidePanel(String font, int stage, RiverProp.Guide props, MeadowStudyLayout room, PlayerProfile profile,
                   Runnable journal, Runnable depart, InputRouter router) {
        this(font, stage, props, room, profile == null ? null : profile.props, journal, depart, router);
    }

    PropGuidePanel(String font, int stage, RiverProp.Guide props, MeadowStudyLayout room, Set<RiverProp> knownProps,
                   Runnable journal, Runnable depart, InputRouter router) {
        this(font, stage, sections(props, room), knownProps, journal, depart, router);
    }

    private PropGuidePanel(String font, int stage, List<Section> sections, Set<RiverProp> knownProps,
                           Runnable journal, Runnable depart, InputRouter router) {
        super(font, "道具图鉴   1-" + stage, journal, depart, sections.stream().map(Section::title).toArray(String[]::new));
        this.sections = sections;
        this.knownProps = knownProps;
        this.router = router;
        emptyHint = label("这一带没有特殊道具。", 22, "#FFE080");
        emptyHint.setAlignment(javafx.geometry.Pos.CENTER);
        emptyHint.setVisible(false);
        place(emptyHint, 362, 260, 300, 50);
        display(0);
    }

    private boolean isKnown(RiverProp item) {
        return knownProps == null || knownProps.contains(item);
    }

    @Override
    void populate(int tab) {
        var entries = sections.get(tab).items();
        emptyHint.setVisible(entries.isEmpty());
        for (int i = 0; i < entries.size(); i++) {
            var item = entries.get(i);
            int phaseIndex = i;
            if (isKnown(item)) {
                addCard(new MillStory.Entry(item.entry.name(), router.storyKeys(item.entry.advice())),
                        badgeFor(item),
                        portraitFor(item, phaseIndex));
            } else {
                addLockedCard("尚未遭遇，进入对应房间后自动解锁。", Badge.locked(),
                        (g, x, y, size) -> drawPropSilhouette(g, item, x, y, size));
            }
        }
    }

    static void drawItem(GraphicsContext g, RiverProp item, int x, int y, int size) {
        if (item == RiverProp.SPIKE) {
            var spike = new MeadowFx("nature/earth-spike", 96);
            spike.sample(.18);
            var frame = spike.view.getViewport();
            g.drawImage(spike.view.getImage(), frame.getMinX(), frame.getMinY(),
                    frame.getWidth(), frame.getHeight(), x, y, size, size);
            return;
        }
        var image = MeadowStudyRoom.image(item.image).getImage();
        drawFitted(g, image, x, y, size, .84);
    }

    static void drawPropSilhouette(GraphicsContext g, RiverProp item, int x, int y, int size) {
        if (item == RiverProp.SPIKE) {
            var spike = new MeadowFx("nature/earth-spike", 96);
            spike.sample(.18);
            var frame = spike.view.getViewport();
            var sil = darkSilhouette("prop:SPIKE", spike.view.getImage(),
                    (int) frame.getMinX(), (int) frame.getMinY(),
                    (int) frame.getWidth(), (int) frame.getHeight());
            drawFitted(g, sil, x, y, size, .84);
            return;
        }
        var image = MeadowStudyRoom.image(item.image).getImage();
        var sil = darkSilhouette("prop:" + item.name(), image, 0, 0,
                (int) Math.round(image.getWidth()), (int) Math.round(image.getHeight()));
        drawFitted(g, sil, x, y, size, .84);
    }

    private static Badge badgeFor(RiverProp item) {
        return switch (item) {
            case SPIKE, BLADE, FERRY, SHUTTLE, FIRE, POISON, MUSHROOM -> Badge.mechanism();
            default -> Badge.prop();
        };
    }

    private Portrait portraitFor(RiverProp item, int phaseIndex) {
        if (item == RiverProp.SPIKE) {
            var spike = new MeadowFx("nature/earth-spike", 96);
            return new Portrait() {
                @Override public void draw(GraphicsContext g, int x, int y, int size) {
                    drawAnimated(g, x, y, size, 0.18);
                }
                @Override public void drawAnimated(GraphicsContext g, int x, int y, int size, double clock) {
                    double safe = PauseSubmenu.sanitizeClock(clock);
                    double cycle = 0.12 + 0.14 * (0.5 + 0.5 * Math.sin(safe * 2.4));
                    spike.sample(cycle);
                    var frame = spike.view.getViewport();
                    g.drawImage(spike.view.getImage(), frame.getMinX(), frame.getMinY(),
                            frame.getWidth(), frame.getHeight(), x, y, size, size);
                }
                @Override public boolean animated() { return true; }
            };
        }
        var image = propImages.computeIfAbsent(item, k -> MeadowStudyRoom.image(k.image).getImage());
        return new Portrait() {
            @Override public void draw(GraphicsContext g, int x, int y, int size) {
                drawAnimated(g, x, y, size, 0);
            }
            @Override public void drawAnimated(GraphicsContext g, int x, int y, int size, double clock) {
                double scale = .84 * size / Math.max(image.getWidth(), image.getHeight());
                double w = scale * image.getWidth(), h = scale * image.getHeight();
                g.drawImage(image, x + (size - w) / 2, y + (size - h) / 2, w, h);
            }
            @Override public void drawBayAccent(GraphicsContext g, int bayW, int bayH, double clock) {
                double safe = PauseSubmenu.sanitizeClock(clock);
                double local = ((safe + phaseIndex * 0.65) % 3.8) / 0.42;
                if (local > 0 && local < 1) {
                    PauseFramePainter.drawRailGlint(g, 8, 4, bayW - 16, local, GLINT_BRIGHT, GLINT_MID);
                }
            }
            @Override public boolean animated() { return true; }
        };
    }
}
