package com.chambyrinth;

import com.chambyrinth.PauseButton.Decoration;
import com.chambyrinth.PauseButton.Tier;
import javafx.animation.AnimationTimer;
import javafx.animation.Interpolator;
import javafx.animation.TranslateTransition;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

/** Shared V3 field-guide shell with brass tab rail, smooth sliding pointer, shared pagination and animated specimen bays. */
abstract class FieldGuidePanel extends PauseSubmenu {
    static final int PAGE_SIZE = 6;
    private static final double ANIM_STEP_SECONDS = 0.08;

    record Badge(String label, Color face, Color rim, Color text, Color bayRim, Color bayGlow, boolean bossCrown) {
        static Badge normal() {
            return new Badge("普通", Color.web("#102030"), Color.web("#3E6288"), Color.web("#9AD2F0"),
                    Color.web("#3A5C82"), Color.web("#58AEE0"), false);
        }

        static Badge boss() {
            return new Badge("首领", Color.web("#2A121C"), Color.web("#D6A03E"), Color.web("#FF90A4"),
                    Color.web("#D6A03E"), Color.web("#E04E6C"), true);
        }

        static Badge elite() {
            return new Badge("精英", Color.web("#221430"), Color.web("#A858C8"), Color.web("#E6B4FF"),
                    Color.web("#9E54C2"), Color.web("#B06EF0"), false);
        }

        static Badge mechanism() {
            return new Badge("机关", Color.web("#122624"), Color.web("#48A88C"), Color.web("#96F2D6"),
                    Color.web("#3E8E78"), Color.web("#58E6C8"), false);
        }

        static Badge prop() {
            return new Badge("道具", Color.web("#162330"), Color.web("#5C86A8"), Color.web("#C2E6FF"),
                    Color.web("#486E90"), Color.web("#74BEE8"), false);
        }
    }

    @FunctionalInterface
    interface Portrait {
        void draw(GraphicsContext g, int x, int y, int size);

        default void drawAnimated(GraphicsContext g, int x, int y, int size, double clock) {
            draw(g, x, y, size);
        }

        /** Optional bay-local trim accent painted in bay coordinates (0..bayW, 0..bayH) without touching static bay frame. */
        default void drawBayAccent(GraphicsContext g, int bayW, int bayH, double clock) {}

        default boolean animated() {
            return false;
        }
    }

    private record CardSpec(MillStory.Entry entry, Badge badge, Portrait portrait) {}
    private record LiveSlot(Canvas canvas, Portrait portrait, int drawX, int drawY, int drawSize,
                            int bayW, int bayH) {}

    final PauseButton back;
    private final Canvas indicator = new Canvas(210, 56);
    private final Canvas pageDots = new Canvas(160, 14);
    private final Pane cards = new Pane();
    private final PauseButton[] tabs;
    private final PauseButton pageButton;
    private final List<CardSpec> allCards = new ArrayList<>();
    private final List<LiveSlot> liveSlots = new ArrayList<>();
    private final AnimationTimer portraitTimer;

    private int activeTab = -1;
    private int pageIndex;
    private TranslateTransition indicatorSlide;
    private long lastNanos = -1;
    private double clock;
    private double lastPaintedClock = -1;

    FieldGuidePanel(String font, String title, Runnable journal, Runnable depart, String... names) {
        super(1024, 594, 190, title, font);
        tabs = new PauseButton[names.length];

        // Subtle forged brass-trimmed index rail behind the tab row.
        g.setFill(Color.web("#08111B", .86));
        g.fillRect(42, 52, 940, 56);
        g.setFill(Color.web("#1C3147"));
        g.fillRect(42, 52, 940, 2);
        g.fillRect(42, 106, 940, 2);
        WorkshopFramePainter.drawDiamond(g, 48, 80, Color.web("#D6A03E"));
        WorkshopFramePainter.drawDiamond(g, 976, 80, Color.web("#D6A03E"));

        int pitch = 220;
        int start = 512 - (names.length * pitch - 18) / 2;
        for (int i = 0; i < tabs.length; i++) {
            int index = i;
            tabs[i] = new PauseButton(names[i], font, Tier.BRASS, 202, 42, Decoration.NONE, null, () -> display(index));
            place(tabs[i], start + i * pitch, 58, 202, 42);
        }

        paintIndicator();
        indicator.setMouseTransparent(true);
        place(indicator, start - 4, 54, 210, 56);

        place(cards, 42, 114, 940, 362);
        rule(42, 482, 940);

        pageDots.setMouseTransparent(true);
        place(pageDots, 432, 488, 160, 14);

        back = button("回到手记", Tier.STANDARD, journal);
        place(back, 48, 513, 202, 48);

        pageButton = button("1/2  下一页", Tier.BRASS, () -> {
            int pages = pageCount();
            if (pages <= 1) return;
            pageIndex = (pageIndex + 1) % pages;
            renderPage(true);
        });
        pageButton.setVisible(false);
        place(pageButton, 411, 513, 202, 48);

        place(button("出发", Tier.PRIMARY, depart), 772, 513, 202, 48);

        portraitTimer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (liveSlots.isEmpty()) return;
                if (lastNanos < 0) {
                    lastNanos = now;
                    return;
                }
                double dt = Math.min((now - lastNanos) / 1e9, 0.05);
                lastNanos = now;
                clock += dt;
                if (clock - lastPaintedClock >= ANIM_STEP_SECONDS) {
                    paintLiveSlots(clock);
                }
            }
        };
        bindAnimation(this, portraitTimer, () -> !liveSlots.isEmpty(),
                () -> lastNanos = -1,
                () -> { if (indicatorSlide != null) indicatorSlide.stop(); });

        focusArrows(true);
    }

    private void paintIndicator() {
        var ig = indicator.getGraphicsContext2D();
        ig.setImageSmoothing(false);
        ig.clearRect(0, 0, 210, 56);
        // Active tab forged brass top bracket & bright bottom gold-cyan pointer rail.
        ig.setFill(Color.web("#FFE080"));
        ig.fillRect(14, 0, 182, 2);
        ig.fillRect(0, 4, 2, 12);
        ig.fillRect(208, 4, 2, 12);
        WorkshopFramePainter.drawDiamond(ig, 105, 1, Color.web("#58E6FF"));

        ig.setFill(Color.web("#050A14"));
        ig.fillRect(18, 48, 174, 6);
        ig.setFill(Color.web("#D6A03E"));
        ig.fillRect(20, 50, 170, 2);
        ig.setFill(Color.web("#FFE080"));
        ig.fillRect(62, 50, 86, 2);
        WorkshopFramePainter.drawDiamond(ig, 105, 51, Color.web("#58E6FF"));
    }

    final PauseButton button(String text, Tier tier, Runnable action) {
        return new PauseButton(text, font, tier, 202, 48, Decoration.NONE, null, action);
    }

    final void display(int tab) {
        if (tab < 0 || tab >= tabs.length) return;
        double targetX = tab * 220.0;
        boolean liveWindow = getScene() != null && getScene().getWindow() != null && getScene().getWindow().isShowing();
        boolean animateSlide = activeTab >= 0 && activeTab != tab && liveWindow;
        activeTab = tab;
        if (indicatorSlide != null) indicatorSlide.stop();
        if (animateSlide) {
            indicatorSlide = new TranslateTransition(Duration.millis(150), indicator);
            indicatorSlide.setToX(targetX);
            indicatorSlide.setInterpolator(Interpolator.EASE_OUT);
            indicatorSlide.play();
        } else {
            indicator.setTranslateX(targetX);
        }
        for (int i = 0; i < tabs.length; i++) tabs[i].setOpacity(i == tab ? 1.0 : .54);
        if (getScene() != null) tabs[tab].requestFocus();
        pageIndex = 0;
        allCards.clear();
        clearCards();
        populate(tab);
        renderPage(animateSlide);
    }

    abstract void populate(int tab);

    final void clearCards() {
        cards.getChildren().clear();
        liveSlots.clear();
        portraitTimer.stop();
    }

    final void addCard(MillStory.Entry entry, Badge badge, Portrait portrait) {
        allCards.add(new CardSpec(entry, badge, portrait));
    }

    final int pageCount() {
        return Math.max(1, (allCards.size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    final int currentPage() {
        return pageIndex;
    }

    final void showPage(int page) {
        int pages = pageCount();
        pageIndex = Math.clamp(page, 0, pages - 1);
        renderPage(false);
    }

    private void renderPage(boolean fade) {
        clearCards();
        int pages = pageCount();
        pageIndex = Math.clamp(pageIndex, 0, pages - 1);
        boolean paginated = pages > 1;
        pageButton.setVisible(paginated);
        if (paginated) {
            boolean last = pageIndex == pages - 1;
            String nav = pages == 2 ? (last ? "  上一页" : "  下一页") : (last ? "  首页" : "  下一页");
            pageButton.setText((pageIndex + 1) + "/" + pages + nav);
        }
        paintPageDots(pages);

        int from = pageIndex * PAGE_SIZE;
        int to = Math.min(allCards.size(), from + PAGE_SIZE);
        int count = to - from;
        for (int i = 0; i < count; i++) {
            buildCardNode(i, count, allCards.get(from + i));
        }
        lastPaintedClock = clock;
        if (fade) GameUi.reveal(cards);
        var scene = getScene();
        var window = scene == null ? null : scene.getWindow();
        if (window != null && window.isShowing() && !liveSlots.isEmpty()) {
            lastNanos = -1;
            portraitTimer.start();
        }
    }

    private void paintPageDots(int pages) {
        var dg = pageDots.getGraphicsContext2D();
        dg.setImageSmoothing(false);
        dg.clearRect(0, 0, 160, 14);
        if (pages <= 1) return;
        int step = 20;
        int startX = 80 - ((pages - 1) * step) / 2;
        for (int i = 0; i < pages; i++) {
            int cx = startX + i * step;
            boolean current = i == pageIndex;
            WorkshopFramePainter.drawDiamond(dg, cx, 7, current ? Color.web("#FFE080") : Color.web("#35506C"));
            if (current) {
                dg.setFill(Color.web("#58E6FF"));
                dg.fillRect(cx - 1, 6, 2, 2);
            }
        }
    }

    private void buildCardNode(int index, int pageItems, CardSpec spec) {
        var tile = new Pane();
        boolean large = pageItems <= 2;
        int w = large ? 444 : 460;
        int h = large ? 342 : 114;
        int x = pageItems == 1 ? 248 : (large ? 14 : 0) + (index % 2) * (large ? 468 : 480);
        int rows = (pageItems + 1) / 2;
        int totalH = rows * h + Math.max(0, rows - 1) * 8;
        int topOffset = large ? 10 : Math.max(2, (362 - totalH) / 2);
        int y = topOffset + (index / 2) * (h + 8);

        tile.setManaged(false);
        tile.resizeRelocate(x, y, w, h);

        int bayX = large ? (w - 168) / 2 : 12;
        int bayY = large ? 22 : 11;
        int bayW = large ? 168 : 92;
        int bayH = large ? 168 : 92;
        int drawSize = large ? 130 : 72;
        int drawX = (bayW - drawSize) / 2;
        int drawY = large ? (bayH - drawSize) / 2 + 4 : (bayH - drawSize) / 2;

        var face = new Canvas(w, h);
        face.setMouseTransparent(true);
        paintCardFace(face.getGraphicsContext2D(), w, h, large, bayX, bayY, bayW, bayH, spec.badge(), false);

        var portraitCanvas = new Canvas(bayW, bayH);
        portraitCanvas.setManaged(false);
        portraitCanvas.setMouseTransparent(true);
        portraitCanvas.resizeRelocate(bayX, bayY, bayW, bayH);
        var slot = new LiveSlot(portraitCanvas, spec.portrait(), drawX, drawY, drawSize, bayW, bayH);
        paintSlot(slot, clock);
        if (spec.portrait().animated()) liveSlots.add(slot);

        var name = label(spec.entry().name(), large ? 25 : 19, "#FFE080");
        String advice = spec.entry().advice();
        int hintSize = large ? 18 : advice.length() > 34 ? 14 : 16;
        var hint = label(advice, hintSize, "#E2EEF8");
        hint.setWrapText(true);
        hint.setLineSpacing(large ? 6 : 3);
        if (large) {
            name.setAlignment(Pos.CENTER);
            hint.setAlignment(Pos.TOP_CENTER);
            hint.setTextAlignment(TextAlignment.CENTER);
        } else {
            name.setAlignment(Pos.CENTER_LEFT);
            hint.setAlignment(Pos.TOP_LEFT);
        }
        name.setManaged(false);
        hint.setManaged(false);
        if (large) {
            name.resizeRelocate(20, 198, w - 40, 34);
            hint.resizeRelocate(28, 244, w - 56, 86);
        } else {
            name.resizeRelocate(116, 8, 282, 28);
            hint.resizeRelocate(116, 42, 332, 66);
        }

        tile.hoverProperty().addListener((obs, oldHover, hovered) ->
                paintCardFace(face.getGraphicsContext2D(), w, h, large, bayX, bayY, bayW, bayH, spec.badge(), hovered));

        tile.getChildren().addAll(face, portraitCanvas, name, hint);
        cards.getChildren().add(tile);
    }

    private void paintCardFace(GraphicsContext brush, int w, int h, boolean large,
                               int bayX, int bayY, int bayW, int bayH, Badge badge, boolean hovered) {
        brush.setImageSmoothing(false);
        brush.clearRect(0, 0, w, h);
        Color rim = hovered ? Color.web("#D6A03E") : Color.web("#27405A");
        PauseFramePainter.drawRecessedBox(brush, 0, 0, w, h, rim);
        brush.setFill(Color.web("#0D1926"));
        brush.fillRect(4, 4, w - 8, h - 8);
        brush.setFill(hovered ? Color.web("#FFE080", .26) : Color.web("#3D6286", .22));
        brush.fillRect(12, 4, w - 24, 2);
        if (large) {
            brush.setFill(Color.web("#243C54"));
            brush.fillRect(36, 236, w - 72, 2);
            WorkshopFramePainter.drawDiamond(brush, w / 2, 237, Color.web("#D6A03E"));
        } else {
            brush.setFill(Color.web("#1D3348"));
            brush.fillRect(116, 37, w - 128, 2);
        }
        // Paint the static bay frame + boss crown on the card face so the crown's y-2 apex is never clipped and RadialGradient never allocates per frame.
        PauseFramePainter.drawPortraitBay(brush, bayX, bayY, bayW, bayH,
                badge.bayRim(), badge.bayGlow(), badge.bossCrown());
        PauseFramePainter.drawTagPill(brush, badge.label(), font, w - 12, large ? 12 : 10,
                badge.face(), badge.rim(), badge.text());
    }

    private void paintSlot(LiveSlot slot, double seconds) {
        var pg = slot.canvas().getGraphicsContext2D();
        pg.setImageSmoothing(false);
        pg.clearRect(0, 0, slot.bayW(), slot.bayH());
        pg.save();
        pg.beginPath();
        pg.rect(4, 4, slot.bayW() - 8, slot.bayH() - 8);
        pg.clip();
        slot.portrait().drawAnimated(pg, slot.drawX(), slot.drawY(), slot.drawSize(), seconds);
        slot.portrait().drawBayAccent(pg, slot.bayW(), slot.bayH(), seconds);
        pg.restore();
    }

    private void paintLiveSlots(double seconds) {
        double safe = sanitizeClock(seconds);
        clock = safe;
        lastPaintedClock = safe;
        for (var slot : liveSlots) {
            paintSlot(slot, safe);
        }
    }

    /** Deterministic animation update (also settles sliding tab indicator for instant snapshots/tests). */
    void renderAt(double seconds) {
        if (activeTab >= 0) {
            if (indicatorSlide != null) indicatorSlide.stop();
            indicator.setTranslateX(activeTab * 220.0);
        }
        paintLiveSlots(seconds);
    }
}
